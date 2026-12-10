# Competitor gap: PingTools Network Utilities

PingTools (StreamSoft) is a widely used Android network toolkit. We used its public feature list as a reference for what users of this category expect, not as a design source.

## Their tools against ours

| PingTools | NetLab 360 | Decision |
|-----------|------------|----------|
| Info (local, gateway, public IP, ISP) | Network Info (with ASN) | Already covered |
| Watcher: continuous monitoring of remote hosts | none | **Added: Watcher** |
| Local-area network, Subnet scanner | LAN Scanner | Already covered |
| Ping: ICMP, TCP, HTTP | ICMP only | **Added: TCP and HTTP methods** |
| Traceroute and visual traceroute | Traceroute with map | Already covered |
| Port scanner | Port Scanner with exposure notes | Already covered |
| Whois | WHOIS / RDAP | Already covered |
| UPnP / DLNA scanner | none | **Added: UPnP Scanner** |
| Bonjour browser | mDNS Browser | Already covered |
| Wi-Fi scanner | Wi-Fi Scanner | Already covered |
| DNS lookup | DNS Lookup | Already covered |
| Wake on LAN | Wake-on-LAN | Already covered |
| IP calculator | Subnet Calculator | Already covered |
| Speed test | Speed Test with verdicts | Already covered |
| Black theme for OLED screens | none | **Added: Black theme** |
| GeoPing (availability from worldwide probes) | none | Not now: depends on a third-party probe network and sends user targets to it |
| iPerf client and server | none | Not now: a full iperf3 protocol implementation is large |
| Per-app network usage | none | Not now: needs the Usage Access special permission, which Google Play reviews closely |

## What reviewers ask for (and how we respond)
- Alerts when a server goes down: Watcher notifies only on a state change (down or back up), never on every check.
- Darker, calmer colours: the Black theme.
- The UI hanging when the network drops: every new tool uses bounded timeouts and cancellable scans.

## Sources
- MajorGeeks listing of PingTools for Android
- BlueStacks listing of PingTools Network Utilities
- AllBestApps summary of PingTools features and reviews
