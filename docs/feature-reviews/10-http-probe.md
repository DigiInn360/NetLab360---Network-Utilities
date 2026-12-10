# HTTP Probe: feature review

## Agent A: improvements
1. Response time includes the time spent on the redirect approval prompt.
2. Per-hop redirect timing and a final-destination row.
3. Brand fonts: replace `FontFamily.Monospace`, the hardcoded "ms" string and the hex gradient bar.
4. Timing bar segments that can be told apart.
5. Base the latency colour on the final hop.

## Agent B: additions and user-friendliness
1. Security grade A+ to F, with a "Fix first" line.
2. Recommended header values with Copy.
3. A plain-language meaning for the status code (HTTP/2 has an empty reason phrase).
4. Next-step handoffs (Ports, TLS).
5. Tappable examples in the idle card.

## Implemented in NetLab 360
- A1: approval wait excluded from the response time.
- A3: mono type and a solid status bar instead of the hex gradient.
- B3: status meaning line.
- B4: next-step row (Ping, Ports, TLS).
- B5: idle example chips.
