# Watcher – subagent reviews

New tool, added after the PingTools comparison (see [17-competitor-gap.md](17-competitor-gap.md)).

## Agent A: improvements
1. Flap protection: one failed TCP/HTTP check raised a DOWN alert. Re-check once before recording down.
2. Overall deadline per check, so a slow-drip server or a hung DNS lookup cannot stall the worker.
3. Edit race: a result could be recorded against a target edited while its check was in flight.
4. Default interval of 5 min promised more than background work can do (15 min floor); LAN targets checked from cellular gave false DOWN alerts.
5. Notifications: open the Watcher screen, group several alerts, alert once, dedicated status-bar icon.
6. Batch DataStore writes during "Check all" (deferred).
7. A corrupt stored list must not be overwritten with an empty one.
8. Reject URLs that carry a user name and password.
9. Tests for notifier, worker, data store and scheduler (deferred, need Robolectric).
10. Surface transitions missed while alerts were off (deferred).

## Agent B: additions and user-friendliness
1. "Watch this" handoff from other tools' results.
2. One-tap presets in the add form (Cloudflare DNS, Google DNS, google.com, your router).
3. Check a new target at once and say so; match "not checked yet" wording between strip and card.
4. Honest battery note with a shortcut to battery settings.
5. Per-target alerts toggle and a link to the channel's sound and vibration settings.
6. Confirm before alerting (merged with A1).
7. Uptime timeline strip and "down since" (deferred).
8. Plain-language failure reasons with a link to the matching tool (deferred).
9. Pause all for an hour (deferred).
10. Copy and accessibility polish ("Add host or site", "Port check", click labels, live region).

## Picked for implementation
A1–A5, A7, A8; B1–B5, B10.
