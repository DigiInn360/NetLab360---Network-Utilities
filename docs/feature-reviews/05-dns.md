# DNS Lookup – subagent reviews

## Agent B: additions and user-friendliness
1. Next steps under results (hand a found host to Ping / Ports / HTTP / TLS).
2. Email security check: SPF, DMARC, MX, CAA in one run with pass / warn / missing.
3. Plain-language notes under records (SPF, DMARC, CAA, TTL); move hardcoded SOA labels to strings.xml.
4. Compare resolvers (System, Google, Cloudflare, Quad9, OpenDNS) and flag differences.
5. Idle state with one-tap examples (MX, _dmarc TXT, PTR 8.8.8.8).

## Agent A: improvements
1. Set the AD flag on queries so DNSSEC-validated answers show as authenticated.
2. Real resolver failover: split the time budget per endpoint and use the secondary addresses.
3. Consistent values: strip the MX trailing dot; show the SOA responsible person as an email.
4. Theme styling: no error/brand-red colours on normal record types; Mono values.
5. SOA labels into strings.xml and readable timers ("86400 (1d)").

## Implemented in NetLab 360
- Next-step row (Ping, Ports, HTTP, TLS) under results.
- Brand mono for record values.
