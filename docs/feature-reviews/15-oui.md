# MAC (OUI) Lookup: feature review

## Agent A: improvements
1. `FontFamily.Monospace` replaced by brand mono.
2. Space-separated MACs (`B8 27 EB 11 22 33`) were split into six rejected entries.
3. `0x` prefix and quote/bracket wrappers were rejected.
4. A 3-byte `FF:FF:FF` prefix was labelled Broadcast.
5. Thin explanation for randomized and multicast addresses.

## Agent B: additions and user-friendliness
1. Example chips in the idle state.
2. A plain-language verdict line per result.
3. Expandable "What does this mean?" per field.
4. Accessibility: merged rows, live regions.
5. Auto-lookup on paste.

## Implemented in NetLab 360
- A1: brand mono.
- B1: idle example chips.
