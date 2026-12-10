# DESIGN.md – NetLab 360

## Concept card

| | |
|---|---|
| Idea | Every tool is a sweep of the same radar: you aim it at a host or a network and it reports back what it sees. |
| Metaphor | A security operations console: a radar scope, bearings in degrees, contacts that light up. |
| Signature | The home hero: a live radar scope whose sweep runs while the network is up and freezes red when it drops. The current connection (Wi-Fi/cellular, local IP) is printed as the contact under the sweep. |
| Emotion | Calm control. A professional instrument, not a toy. |
| Motion verb | "Lock on": things settle fast and precisely (strong ease-out), never bounce. |
| Screenshot | Dark home: radar scope with sweep, "NetLab 360" in Sora, the 16 tools as a bearing-indexed list in four sectors. |

Concepts considered: (1) radar console (picked: anchored in DigiInn360's own compass markers,
feasible in Canvas, scores high on fit); (2) circuit-board traces linking tools (portable to any
tech brand); (3) "packet as a letter" postal metaphor (charming but wrong register for a security
firm).

## Palette (roles)

Dark is the primary theme (matches digiinn360.com). Light exists for daylight field use.

| Role | Dark | Light |
|---|---|---|
| ground (background) | #050A14 | #F4F7FB |
| surface | #0B1422 | #FFFFFF |
| surface high (cards) | #111D30 | #EAF0F7 |
| ink | #EEF3F9 | #0B1422 |
| muted | #9AA8BA | #4A5A70 |
| line | #24344D | #C9D3DF |
| radar (M3 primary: data, controls, selection) | #5AA2FF | #2F6FE0 |
| signal teal (M3 tertiary: third data accent, healthy states) | #4FD8C4 | #00796B |
| signal red (`MaterialTheme.brandAccent`, not an M3 role: mark, sweep, bearings) | #FF3341 | #DB000A |
| error (its own red, never used for healthy data) | #FF6B72 | #B3000A |

Decision (after the Ping review): red as M3 primary would paint every healthy latency chart
and button in alarm red. So the radar blue is the working colour and DigiInn360's signal red is
the brand accent: the radar sweep, sector bearings, the kicker and the launcher mark. The red
lives outside the M3 scheme (`brandAccent`) because the inherited screens use `tertiary` for
healthy states in about 50 places.

Dynamic colour is off by default so the brand reads; a Settings toggle can turn it on.
No violet, no purple-blue gradient. Gradients only as radial "glow" behind the radar mark.

## Type

- **Sora** (Google Fonts, OFL): display, headlines, titles. Tracking -0.5 to -1% on display.
- **JetBrains Mono** (OFL): every number, IP, MAC, port, latency, and labelSmall metadata.
- Body and labels: Sora at 14–16sp, line height 1.45–1.5.

## Shape, spacing

One radius rule: 14dp cards, 10dp inner tiles, pill for chips and primary buttons. Spacing on a
4dp grid; screen padding 16dp (20dp on wide).

## Motion language

- ease-out `CubicBezier(0.23, 1, 0.32, 1)` for enter and state changes, 200–280ms.
- ease-in-out `CubicBezier(0.77, 0, 0.175, 1)` for on-screen movement.
- Exit faster than enter (180ms vs 260ms). Never from scale 0; cards enter from 0.96 + fade.
- Press: every tappable card scales to 0.97 over 120ms.
- Stagger 30–60ms, one entrance per container, only on first appearance.
- Repeated actions (Run, Stop, tab switches) do not animate their trigger.
- Reduced motion (animator scale 0): sweep stops, entrances become fades.
- Idle: the radar sweep turns once every 4s on the home hero only.
