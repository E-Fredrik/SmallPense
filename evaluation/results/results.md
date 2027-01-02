# Evaluation results

Simulated data: 500 pay cycles of 30 days, seed 2027. No real user data.

## Forecast error against the naive baseline (lower is better)

| Days known | Method | Cycles | Run-out day MAE (days) | Payday spend MAE (Rp) |
| --- | --- | --- | --- | --- |
| 3 | Ridge regression | 500 | 5.61 | 13,895,501,900,567 |
| 3 | Naive average | 500 | 2.66 | 395,713 |
| 7 | Ridge regression | 500 | 4.38 | 2,799,895 |
| 7 | Naive average | 500 | 1.58 | 217,167 |
| 14 | Ridge regression | 500 | 1.75 | 802,095 |
| 14 | Naive average | 500 | 0.82 | 125,074 |
| 21 | Ridge regression | 493 | 0.60 | 134,256 |
| 21 | Naive average | 493 | 0.41 | 77,937 |

## Greedy planner against brute force

| Cases | Same covered or not | Coverable cases | Same number of categories cut |
| --- | --- | --- | --- |
| 1000 | 1000 | 650 | 650 |
