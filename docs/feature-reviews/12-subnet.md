# Subnet Calculator: feature review

## Agent B: additions and user-friendliness
1. Tap to copy individual values (mask, broadcast, split CIDRs).
2. Quick prefix chips (/8 to /32), with the CIDR-to-mask meaning read by TalkBack.
3. A plain-language "What this means" card (block size, magic number).
4. Callouts for /31 and /32, plus a one-tap fix for misaligned input.
5. Accessibility: merged header, section headings, 48dp chips.

## Agent A: improvements
1. A stale membership verdict after recalculating (real bug).
2. Range mode silently over-covers the requested range.
3. Design system: linear header gradient, system mono, teal used for host bits.
4. The alignment warning was styled as an error.
5. A misleading error for `10.0.0.1 24` input.

## Implemented in NetLab 360
- A1: membership is re-checked after every recalculation.
- A4: neutral styling for the alignment note.
- A3: brand mono.
