# Evaluation

Replays simulated pay cycles through the app's own forecast and planner classes.

Run with `./gradlew testDebugUnitTest`. The tables are written to `results/results.md`.

- Forecast: run-out day and payday spend error of the ridge regression against a naive baseline (average daily spend so far), after 3, 7, 14 and 21 known days. The regression runs without the user's daily estimate, so cold start is not applied.
- A cycle whose money never runs out counts as day 30.
- Planner: greedy planner against a brute force over every subset of categories, with the 25 percent cap and the floors.

Limits: all data is simulated with a weekend effect and random spikes, so the numbers say nothing about real users. The seed is fixed, so reruns give the same tables.
