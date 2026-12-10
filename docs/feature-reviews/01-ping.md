# Ping – subagent reviews

## Agent A: improvements
1. Sub-millisecond RTT precision (rtTimeMicros is truncated to whole ms; LAN shows "0 ms").
2. Fixed probe cadence in continuous mode (gap is currently RTT/timeout + interval).
3. Median, p95 and standard deviation in the stats; jitter in the live row.
4. Readable RTT chart: nice y-axis floor, dashed average line, dots only when ≤30 points, losses in a lane under the axis.
5. Mono numerals and radar-blue data visuals (red reserved for loss and actions).

## Agent B: additions and user-friendliness
1. Plain-language verdict card (Stable / Unstable / Not answering) with one next step.
2. Hand the host to the next tool (Port Scan, HTTP Probe, TLS) from the result.
3. One-tap quick targets on the idle panel: router, 1.1.1.1, a DNS name.
4. Reachable Stop / Run again for one-handed use.
5. Drop/recovery alerts in continuous mode (haptic + TalkBack announcement).

## Implemented
See the "Implemented" list in `docs/feature-reviews/README.md`.

## Implemented in NetLab 360
- Plain-language verdict card (good / fair / poor / unreachable) with advice, from loss, jitter and average.
- Quick targets on the idle screen: your router (detected gateway), 1.1.1.1, google.com.
- Next-step row (Ports, HTTP, TLS) under the result.
- Brand mono for every figure; "<1" instead of 0 ms.
