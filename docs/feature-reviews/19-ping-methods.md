# Ping methods (ICMP, TCP, HTTP) – subagent reviews

TCP and HTTP ping were added after the PingTools comparison (see [17-competitor-gap.md](17-competitor-gap.md)).

## Agent A: improvements
1. Continuous HTTP mode retried HEAD then GET on every probe against servers that reject HEAD.
2. HTTP time included a fresh DNS lookup; TCP did not, so the methods were not comparable.
3. TCP timer started before coroutine setup and could include a blocking DNS lookup.
4. Verdict thresholds were tuned for ICMP and judged HTTP unfairly; a server answering 503 got "Good".
5. Raw output floored sub-millisecond times to 0 ms and did not name the URL or HTTP method.
6. Refused TCP connections count as loss (kept; the advice says "port closed or filtered").
7. Missing tests: HTTP cancellation, IPv6 TCP, IDN hosts in URLs.
8. IDN hosts inside URLs were rejected (deferred).
9. Payload and TTL limits were still checked for TCP and HTTP.
10. KDoc accuracy.

## Agent B: additions and user-friendliness
1. Port chips 80 / 443 / 22 / 53 under the port field.
2. Plain-language "which should I use?" hints and a short chooser sheet.
3. Suggest TCP 443 when ICMP gets 100% loss; suggest HTTP when a web port fails.
4. HTTP status codes with a meaning and a colour per class; status mix in the stats.
5. Host field adapts per method; "host:port" paste splits the port.
6. Method and port shown on the result; stale line when the method changes.
7. Move the "ICMP only" note next to the controls it describes.
8. Handoffs that carry the port and URL (deferred).
9. Motion and accessibility polish.
10. "Test all three" comparison run (deferred).

## Picked for implementation
A1–A5, A9; B1–B6.
