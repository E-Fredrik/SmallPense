# Cukup Sampai Gajian

Android app that tells students and young workers the day their money runs out before the next payday, and what to cut so it lasts. Built for the Artificial Intelligence course (IMT01307503), Class B Team 09, Universitas Ciputra Surabaya.

Spending comes from bank and e-wallet notifications, manual entries, or a WhatsApp message such as `makan 25rb`. Linear regression predicts the run-out day, a greedy planner picks which variable spending to cut, and Gen AI words suggestions for the chosen cuts.

## Features

Status is based on reading the code on `staging`. Nothing here has been verified on a device yet.

| Feature | Where | Status |
| --- | --- | --- |
| Sign in with Supabase Auth | `data/repository/AuthProfileRepository.kt` | In code, not tested |
| Payday and monthly income setup | `ui/view/pages/onboarding/` | In code, not tested |
| Add, edit, delete a transaction with offline cache and sync | `data/repository/TransactionRepository.kt` | In code, not tested |
| Notification capture (BCA, Livin, GoPay, OVO, DANA, ShopeePay) | `data/service/NotificationParserService.kt` | Unit tests only, not tested on a phone |
| Regression forecast with cold start and run-out day | `data/service/SpendingForecasterService.kt` | Unit tests, simulated evaluation in `ForecastEvaluationTest` |
| Greedy cut planner with floors, caps, fixed costs and reject | `data/service/GreedyCutPlannerService.kt` | Unit tests |
| Gen AI suggestions | `supabase/functions/suggest/` | Deployed, output not reviewed |
| Savings target and emergency fund | `data/repository/SavingsRepository.kt` | In code, not tested |
| WhatsApp bot (`LINK`, log spending, `sisa`, `hari ini`) | `supabase/functions/whatsapp/` | Deployed, not tested with a real number |
| Telegram bot with one-tap link from the app (replaces WhatsApp, lecturer approval per Bryan) | `supabase/functions/telegram/` | Not built yet |

## Setup

1. Copy `.env.example` to `.env` and fill in the values. Never commit `.env`.
2. Put `SUPABASE_URL` and the publishable key in `local.properties` or the environment as the build expects.
3. Build with `./gradlew assembleDebug`. Run tests with `./gradlew testDebugUnitTest lintDebug`.

The forecast evaluation writes `app/build/evaluation/forecast_eval.csv` when the unit tests run.

## Contributors

| Name | Area |
| --- | --- |
| Life | Data layer, Room cache and sync, design system, evaluation, merging |
| Bryan | Supabase, notifications, WhatsApp bot, greedy planner |
| Kenneth | Categories, forecast, savings, emergency fund |
| Dave | Navigation and screens |
