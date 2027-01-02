# Cukup Sampai Gajian

Android app that tells students and young workers the day their money runs out before the next payday, and what to cut so it lasts. Built for the Artificial Intelligence course (IMT01307503), Class B Team 09, Universitas Ciputra Surabaya.

Spending comes from bank and e-wallet notifications, manual entries, or a Telegram message such as `makan 25rb`. Linear regression predicts the run-out day, a greedy planner picks which variable spending to cut, and Gen AI words suggestions for the chosen cuts.

## Features

Features are added one pull request at a time, each from its own `feat/<feature-name>` branch.

| Feature | Where | Status |
| --- | --- | --- |
| Repository skeleton, ownership and commit rules | Gradle files, `app/` | Builds not verified yet |
| Design system and theme (light and dark, Rupiah and date helpers) | `ui/theme/`, `utils/` | Unit tests for helpers, not built yet |
| Theme redesign (teal and amber palette, Plus Jakarta Sans, shape scale) | `ui/theme/`, `res/font/` | Unit tests only, not checked on a phone |
| Notification access permission flow (detect, open system settings) | `data/service/NotificationAccessHelper.kt` | Unit tests for the detection logic, not tested on a phone |
| Notification listener service (allow list, capture toggle, hands text to a handler off the main thread) | `data/service/SpendingNotificationListenerService.kt`, `NotificationFilter.kt`, `NotificationPipeline.kt` | Unit tests for the filter and dispatch, not tested on a phone |
| Room cache and transaction repository (add, update, soft delete, restore, observe by pay cycle) | `data/local/`, `data/repository/TransactionRepository.kt` | Unit tests with a fake DAO; Room queries not run on a device |
| Bank and e-wallet notification parser (outgoing amount, merchant or category, Jakarta date, source app) | `notifications/` | BCA Financial Diary wording taken from real notifications, other apps use invented texts, not checked on a phone |
| Save notification spending, skipping pending payments and repeats of the same notification within 2 minutes | `notifications/`, `CukupSampaiGajianApp.kt` | Unit tests with a fake repository, not checked on a phone |
| Gradle wrapper (`./gradlew`, Gradle 8.11.1) | `gradlew`, `gradlew.bat`, `gradle/wrapper/` | `./gradlew testDebugUnitTest assembleDebug lintDebug` passes locally |
| Spending categories and fixed costs | `budget/` | Unit tests added, awaiting Docker check |
| Daily spending aggregation | `budget/` | Unit tests added, awaiting Docker check |
| Regression forecast | `forecast/` | Unit tests added, awaiting Docker check |
| Cold start blending | `forecast/` | Unit tests added, awaiting Docker check |
| Greedy cut planner | `planner/` | Unit tests added, awaiting Docker check |
| Floors, caps and fixed cost exclusion | `planner/` | Unit tests added, awaiting Docker check |
| Evaluation harness and baselines | `evaluation/` | Simulated pay cycles only; results in `evaluation/results/results.md` |
| Run-out day and shortfall | `forecast/` | Unit tests added, awaiting Docker check |
| Supabase project config and email/password sign in with local fallback (L01) | `supabase/`, `data/remote/`, `data/local/`, `data/repository/` | Unit tests, assembleDebug and lintDebug passed |
| Transactions schema, RLS policies and table DTOs (L02) | `supabase/migrations/`, `data/dto/`, `data/repository/AuthProfileRepository.kt` | Unit tests, assembleDebug and lintDebug passed; verified on live Supabase |
| Two-way Supabase sync with last-write-wins, background sync and manual refresh (L04) | `data/remote/TransactionSyncEngine.kt`, `data/local/AppDaos.kt` | Unit tests, assembleDebug and lintDebug passed |
| Gen AI suggestion edge function and remote client with timeout/fallback (L05) | `supabase/functions/suggest/`, `data/dto/SuggestDtos.kt`, `data/remote/SuggestionService.kt` | Edge function deployed; assembleDebug, unit tests and lintDebug passed |
| Telegram bot webhook and one-click linking service (B07) | `supabase/functions/telegram/`, `data/dto/TelegramLinkDtos.kt`, `data/remote/TelegramLinkService.kt` | assembleDebug, unit tests and lintDebug passed |
| App navigation and screen shells (four tabs, sign in route, loading, empty and error states) | `ui/navigation/`, `ui/screens/`, `ui/components/` | Not built or run yet, awaiting Docker check |
| Onboarding and payday setup (email sign in, payday, income, daily estimate, fixed costs, notification access step) | `ui/screens/signin/`, `ui/screens/onboarding/` | Not built or run yet, awaiting Docker check |
| Transaction list for the current pay cycle, grouped by day, with source label and category filter | `ui/screens/transactions/` | Not built or run yet, awaiting Docker check |

## Setup

Build with `./gradlew assembleDebug`. Run tests with `./gradlew testDebugUnitTest lintDebug`.

If Android Studio shows `Unresolved reference: R` or a missing `app_name`, the Gradle sync failed and the resources were never generated. Use JDK 17 (Settings, Build Tools, Gradle, Gradle JDK), make sure the Android SDK path is set (`sdk.dir` in `local.properties`), then run File, Sync Project with Gradle Files and Build, Make Project.

## Contributors

| Name | Area |
| --- | --- |
| Life | Skeleton, design system, data layer, Room cache and sync, evaluation, merging |
| Bryan | Supabase, notifications, Telegram bot, greedy planner |
| Kenneth | Categories, forecast, savings, emergency fund |
| Dave | Navigation and screens |
