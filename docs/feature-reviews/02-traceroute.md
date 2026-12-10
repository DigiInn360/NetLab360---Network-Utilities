# Traceroute – subagent reviews

## Agent A: improvements
1. Keep every router that answered a hop (ECMP): only the first IP is kept today.
2. Round sub-millisecond replies instead of truncating; show "<1 ms" instead of "0 ms".
3. Map redraws everything each frame for the head pulse; move the pulse to its own layer, respect reduced motion.
4. Latency colours, mono numbers and distance units should follow the theme and strings.xml.
5. Flag a router that repeats at non-adjacent hops (possible routing loop).

## Agent B: additions and user-friendliness
1. Hop actions (Copy IP, Ping, Ports, TLS) and Traceroute as a handoff target.
2. One-tap Rerun in the collapsed settings line.
3. "Where the delay starts" verdict in plain language; flag slow hops that later hops do not inherit.
4. Hop row accessibility: merged TalkBack reading, expanded state, text label next to the latency colour.
5. Idle state that teaches: example targets and a mini legend.

## Implemented in NetLab 360
- Hop times rounded rather than truncated.
- Rerun button in the settings summary.
- Next-step row (Ping, Ports, TLS) inside an expanded hop.
