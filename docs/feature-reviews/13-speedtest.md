# Speed Test: feature review

## Agent B: additions and user-friendliness
1. A plain-language verdict card (4K, HD video, video calls, gaming, bufferbloat).
2. A data-usage warning on mobile data before the test starts.
3. Accessibility: gauge live region, stepper semantics.
4. Idle state that explains the test and its duration.
5. Result history.

## Agent A: improvements
1. Design system: four gradients and no mono numbers.
2. The average is biased low by TCP slow-start; the peak is a single noisy sample.
3. No data-usage warning or metered-network guard.
4. The gauge needle follows raw 200 ms samples and jitters.
5. Locale-dependent number formatting; starved streams not flagged.

## Implemented in NetLab 360
- B1: verdict card.
- B2: mobile data warning.
