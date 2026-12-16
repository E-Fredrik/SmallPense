from datetime import date, timedelta
from typing import List, Optional

import numpy as np
from fastapi import FastAPI
from pydantic import BaseModel, Field
from sklearn.linear_model import Ridge

app = FastAPI(title="Cukup Sampai Gajian Forecast Service")


class DailySpend(BaseModel):
    date: date
    amount: int = Field(ge=0)


class ForecastRequest(BaseModel):
    cycle_start: date
    payday_date: date
    today: date
    monthly_income: int = Field(ge=0)
    fixed_spend: int = Field(ge=0, default=0)
    planned_savings: int = Field(ge=0, default=0)
    estimated_daily_spend: int = Field(ge=1)
    daily_totals: List[DailySpend] = Field(default_factory=list)
    confirmed_zero_dates: List[date] = Field(default_factory=list)


class ForecastResponse(BaseModel):
    run_out_date: date
    payday_date: date
    projected_total_spend: int
    remaining_budget: int
    gap_to_payday: int
    daily_burn_rate: int
    low_confidence: bool
    observed_days: int
    model: str
    outliers_capped: int


def cap_outliers(amounts: List[int]) -> tuple[List[float], int]:
    non_zero = [float(a) for a in amounts if a > 0]
    if len(non_zero) < 3:
        return [float(a) for a in amounts], 0
    q1, q3 = np.percentile(non_zero, [25, 75])
    iqr = q3 - q1
    median = float(np.median(non_zero))
    iqr_cap = q3 + 1.5 * iqr if iqr > 0 else median * 3.0
    cap = max(median * 3.0, iqr_cap, 1.0)
    capped: List[float] = []
    count = 0
    for a in amounts:
        if a > cap:
            capped.append(cap)
            count += 1
        else:
            capped.append(float(a))
    return capped, count


@app.get("/health")
def health():
    return {"status": "ok", "model": "ridge_multiple_linear_regression"}


@app.post("/forecast", response_model=ForecastResponse)
def forecast(req: ForecastRequest) -> ForecastResponse:
    elapsed_days = max(1, (req.today - req.cycle_start).days + 1)
    total_cycle_days = max(1, (req.payday_date - req.cycle_start).days)
    remaining_days = max(0, (req.payday_date - req.today).days)

    spend_by_day = {item.date: item.amount for item in req.daily_totals}
    confirmed_zeros = set(req.confirmed_zero_dates)
    days: List[date] = [req.cycle_start + timedelta(days=i) for i in range(elapsed_days)]
    observed_amounts: List[Optional[int]] = [
        0 if (d in confirmed_zeros and d not in spend_by_day) else spend_by_day.get(d)
        for d in days
    ]
    variable_spend_so_far = sum(a for a in observed_amounts if a is not None)
    observed_days = sum(1 for a in observed_amounts if a is not None and a > 0)
    low_confidence = elapsed_days < 7 or observed_days < 3

    non_null_amounts = [a for a in observed_amounts if a is not None]
    capped_non_null, outliers_capped = cap_outliers(non_null_amounts)
    capped_iter = iter(capped_non_null)
    capped_amounts: List[float] = []
    fallback_median = float(np.median([a for a in capped_non_null if a > 0])) if any(a > 0 for a in capped_non_null) else float(max(1, req.estimated_daily_spend))
    for obs in observed_amounts:
        if obs is not None:
            capped_amounts.append(next(capped_iter))
        elif capped_amounts:
            window = capped_amounts[-3:]
            capped_amounts.append(float(np.mean(window)))
        else:
            capped_amounts.append(fallback_median)

    weight = min(1.0, elapsed_days / 7.0)
    user_est = float(max(1, req.estimated_daily_spend))

    model_name = "cold_start_estimate"
    ridge_model: Optional[Ridge] = None
    if observed_days >= 5 and len(days) >= 5:
        features = []
        targets = []
        for idx, d in enumerate(days):
            prev_spend = capped_amounts[idx - 1] if idx > 0 else user_est
            is_weekend = 1.0 if d.weekday() >= 5 else 0.0
            features.append([float(idx + 1), is_weekend, prev_spend])
            targets.append(capped_amounts[idx])
        ridge_model = Ridge(alpha=1.0)
        ridge_model.fit(np.array(features, dtype=float), np.array(targets, dtype=float))
        model_name = "ridge_multiple_linear_regression"

    def predict_day(day_index: int, target_date: date, prev_spend: float) -> float:
        if ridge_model is None:
            observed_mean = float(np.mean(capped_amounts)) if capped_amounts else user_est
            return max(1.0, weight * observed_mean + (1.0 - weight) * user_est)
        is_weekend = 1.0 if target_date.weekday() >= 5 else 0.0
        raw_pred = float(ridge_model.predict(np.array([[float(day_index), is_weekend, prev_spend]]))[0])
        blended = weight * max(0.0, raw_pred) + (1.0 - weight) * user_est
        return max(1.0, blended)

    projected_additional = 0.0
    prev_val = capped_amounts[-1] if capped_amounts else user_est
    future_preds: List[float] = []
    for i in range(1, remaining_days + 1):
        future_day = req.today + timedelta(days=i)
        pred = predict_day(elapsed_days + i, future_day, prev_val)
        projected_additional += pred
        future_preds.append(pred)
        prev_val = pred

    daily_burn_rate = int(round(np.mean(future_preds))) if future_preds else int(round(user_est))
    daily_burn_rate = max(1, daily_burn_rate)

    total_spent_so_far = req.fixed_spend + variable_spend_so_far
    projected_total_spend = int(round(total_spent_so_far + projected_additional + req.planned_savings))
    remaining_budget = max(0, req.monthly_income - total_spent_so_far - req.planned_savings)
    gap_to_payday = max(0, projected_total_spend - req.monthly_income)

    if remaining_budget <= 0:
        run_out_date = req.today
    else:
        balance = float(remaining_budget)
        cursor = req.today
        steps = 0
        sim_prev = capped_amounts[-1] if capped_amounts else user_est
        while balance > 0 and steps < total_cycle_days + 30:
            cursor = cursor + timedelta(days=1)
            steps += 1
            day_rate = predict_day(elapsed_days + steps, cursor, sim_prev)
            balance -= day_rate
            sim_prev = day_rate
        run_out_date = req.payday_date if cursor > req.payday_date else cursor

    return ForecastResponse(
        run_out_date=run_out_date,
        payday_date=req.payday_date,
        projected_total_spend=projected_total_spend,
        remaining_budget=remaining_budget,
        gap_to_payday=gap_to_payday,
        daily_burn_rate=daily_burn_rate,
        low_confidence=low_confidence,
        observed_days=observed_days,
        model=model_name,
        outliers_capped=outliers_capped,
    )
