# Wi-Fi Scanner – subagent reviews

## Agent B: additions and user-friendliness
1. Security warnings for weak networks (Open / WEP = insecure, WPA / WPA+WPA2 = weak) with a "why" line and an "Insecure only" filter.
2. Explain the location permission before asking; "Open app settings" after a permanent denial.
3. Best channel on the default All tab, plus a 5 GHz recommendation.
4. "Find this AP" signal meter.
5. Idle and scanning states that explain the screen; merged TalkBack descriptions.

## Agent A: improvements
1. Security parser: normalise FT/, -SHA256, SAE_EXT_KEY, FILS so 802.11r and WPA3 networks stop reading as Unknown.
2. Throttle-aware refresh (Android allows 4 scans per 2 minutes) with a "next fresh scan" note.
3. Count the full channel width in congestion; draw 80+80 networks as two spans.
4. Cache the spectrum drawing and animate peaks between scans.
5. Spectrum palette without violet or red, one per theme; Mono axis and dBm text.

## Implemented in NetLab 360
- Open and WEP networks marked in error colour with a plain-language warning; WPA/TKIP flagged as weak (was teal, the healthy colour).
- Brand mono for figures.
