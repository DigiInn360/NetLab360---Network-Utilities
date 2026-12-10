# WHOIS: feature review

## Agent A: improvements
1. IP/ASN WHOIS fallback reads the broadest ARIN block; IPv6 `inet6num` and ASN keys are not parsed; `rwhois://` referrals are queried on port 43.
2. An RDAP 404 for a domain should mean "not registered", not an error.
3. Follow the RDAP registrar referral (`links[rel=related]`) for thin registries.
4. Expiry under 90 days was painted tertiary, which is now the "healthy" teal. Result headers used a purple-blue linear gradient.
5. Dates, ranges and name servers should be mono; status chips should be pills; chip labels are hardcoded English.

## Agent B: additions and user-friendliness
1. A "recently registered" domain-age risk banner (phishing signal).
2. An expiry countdown in words ("Expires in 23 days"), plus TalkBack descriptions.
3. Tap a status chip to see what it means, coloured by severity.
4. Next-step handoffs (Ping, HTTP, TLS) from results.
5. Inbound "Who owns this?" handoff from other tools.

## Implemented in NetLab 360
- A4: expiry colours use error tokens; headers are flat `surfaceContainerHigh`.
- A5: mono for figures (via the app-wide MonoFamily swap).
- B1 and B2: age/expiry verdict line in the lifecycle section.
- B4: next-step row (Ping, HTTP, TLS).
