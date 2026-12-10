# Port Scanner – subagent reviews

## Agent B: additions and user-friendliness
1. "Why this matters" exposure notes on risky open ports (Telnet, SMB, RDP, VNC, Docker API, open databases).
2. Tap an open port to hand off to TLS / HTTP, or copy host:port.
3. "Risky exposures" preset, and show which ports each preset covers.
4. Idle state that teaches (open / filtered / closed) plus an "only scan hosts you are authorised to test" reminder.
5. TalkBack: merged row descriptions; announce open ports as they appear.

## Agent A: improvements
1. Show closed/filtered ports as compact ranges instead of thousands of cards; send only live open ports from the ViewModel.
2. Report "no route to host" / "network unreachable" as Unreachable, not Filtered, and explain it.
3. Retry filtered ports once when the time budget allows.
4. DESIGN.md styling: Mono figures, distinct closed/filtered dots, live closed/filtered counts.
5. Localise and rebrand the shared report.

## Implemented in NetLab 360
- REVIEW badge plus a plain note on risky open ports (FTP, Telnet, SMB, RDP, VNC, databases, Docker API, Redis and similar).
- Filtered ports drawn as a hollow ring so colour is not the only cue.
- Idle legend for open / closed / filtered, and an authorised-use reminder.
