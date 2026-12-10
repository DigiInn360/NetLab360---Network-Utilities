# UPnP Scanner – subagent reviews

New tool, added after the PingTools comparison (see [17-competitor-gap.md](17-competitor-gap.md)).

## Agent A: improvements
1. A device's LOCATION was not tied to the address that answered, so any LAN host could make the phone fetch an arbitrary LAN URL.
2. Device names and SERVER headers were not cleaned of control and bidi characters.
3. A null WifiManager (Ethernet-only devices) crashed the scan; same in mDNS.
4. One failed M-SEARCH send after the first round threw away every device found.
5. Descriptions without a charset header ignored the XML prolog encoding and BOM.
6. The early category depended on reply order.
7. Socket fetcher tests (deferred).
8. The response reader rescanned the whole buffer on every read.
9. IPv6 LOCATION with a zone id was untested.
10. NOTIFY announcements and IPv6 SSDP are not heard (deferred).

## Agent B: additions and user-friendliness
1. Copy and Share of the device list, plus per-device copy.
2. Search across name, maker, model, IP and services.
3. Port-mapping warning that says what to do, with a button to open the router page.
4. Better fallback names and human device-type labels; no endless shimmer.
5. Stable sorting by name and numeric IP, port-mapping routers first.
6. "Scanned at" time and "Scan again".
7. Empty-state links to mDNS and Network Info (deferred).
8. Accessibility: click labels, security state read by TalkBack, headings.
9. Collapsible sticky category headers (deferred).
10. Plain-language service captions (deferred).

## Picked for implementation
A1–A6, A8, A9; B1–B6, B8.
