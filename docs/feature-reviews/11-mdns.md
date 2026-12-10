# mDNS Browser: feature review

## Agent B: additions and user-friendliness
1. Next-step row on each service (Ping, Ports, TLS), and an HTTPS probe for `_https._tcp`.
2. Plain names and one-line meanings for common service types (HomeKit, ADB, SMB), with risky types flagged.
3. Idle and empty states that explain themselves (same Wi-Fi, guest isolation, VPN), plus a Scan again button.
4. Decode common TXT keys (model, firmware, friendly name).
5. Accessibility: click labels, merged rows, 48dp chips.

## Agent A: improvements
1. A second service on a shared host never gets its IPs (address cache per hostname).
2. Lost SRV/TXT/A queries are never retried.
3. Rescan leaves stale devices with no marker; TTL=0 goodbyes ignored.
4. Design system: linear hero gradient, system mono, a hardcoded English fallback.
5. O(n) regrouping work on every update.

## Implemented in NetLab 360
- A1: per-host address cache so every service on a host gets its IPs.
- A4: brand mono.
- B3: empty-state checklist.
