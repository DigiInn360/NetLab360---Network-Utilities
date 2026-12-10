# TLS Inspector – subagent reviews

## Agent B: additions and user-friendliness
1. Expiry summary at the top: "Leaf expires in 82 days"; warn when an intermediate expires first.
2. Findings that name the affected certificate and say what to do.
3. Idle example chips and next-step handoffs.
4. Hide advanced inputs behind a disclosure; copy the SHA-256 fingerprint or use it as the expected pin.
5. Accessibility: non-clickable verdict heading, merged certificate header, announce the verdict.

## Agent A: improvements
1. Detect a missing intermediate (server fault) instead of blaming the device's trust store.
2. Scope findings: expired cross-signs only block when the chain is untrusted; skip weak-signature on roots; tie findings to certificates.
3. DESIGN.md fixes: no brand colour as status, no gradient strip, Mono technical values, Info icon for advisories.
4. Protocol support as one compact strip; legacy protocols as a finding.
5. Consistent expiry days (round up, inspection time) and "Expired N days ago".

## Implemented in NetLab 360
- Next-step row (Ping, Ports, HTTP) under the chain.
- Brand mono for technical values.
