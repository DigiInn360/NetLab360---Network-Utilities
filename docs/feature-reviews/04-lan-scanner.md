# LAN Scanner – subagent reviews

## Agent B: additions and user-friendliness
1. "New since last scan" badge and filter (device keys stored per subnet in DataStore).
2. TalkBack on device cards: merged summary, expanded/collapsed state, click labels.
3. Name a device and mark it as known.
4. Idle and empty states that teach, plus "Raise timeout and scan again".
5. Re-scan / back-to-top pill within thumb reach on long lists.

## Agent A: improvements
1. Probe the 16 quick ports per device concurrently (fan-out 4) instead of one after another.
2. Look up NetBIOS / mDNS names for devices found by ping or TCP when reverse DNS returns nothing.
3. Animate devices into the live list (`animateItem`).
4. Turn the map grid into a radar scope (gateway at centre, bearing from last octet, ring from latency).
5. Visual pass: Mono numbers, pill tags, progress sweep, expanded card surface.

## Implemented in NetLab 360
- Host cards animate in, out and on reorder (`animateItem`).
- Idle state teaches the three steps.
- Brand mono for addresses.
