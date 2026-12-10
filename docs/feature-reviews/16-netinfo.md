# Network Info: feature review

## Agent A: improvements
1. Mono typography was inverted (labels mono, values proportional).
2. The whole local block re-animated on every snapshot.
3. Public IP check offered with no network.
4. Refresh feedback and staleness.
5. Long-press copy invisible to TalkBack; signal has no meaning.

## Agent B: additions and user-friendliness
1. Gateway and DNS handoffs to Ping, Ports and HTTP.
2. "What this means" lines (signal quality, carrier NAT, metered).
3. A quick health summary.
4. A privacy note when the public IP is shown or shared.
5. Accessibility.

## Implemented in NetLab 360
- A1: mono values.
- A2: contentKey on the animated block.
- B1: gateway next-step row.
- B2: signal quality label.
