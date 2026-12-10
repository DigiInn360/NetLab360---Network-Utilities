# Wake-on-LAN: feature review

## Agent A: improvements
1. Default to the subnet-directed broadcast instead of 255.255.255.255.
2. Success wording overclaims: UDP only confirms the packet left the phone.
3. Design system: vertical gradient, primary used for success, system mono.
4. Offer ports 9 and 7 as chips.
5. SecureOn password support.

## Agent B: additions and user-friendliness
1. A "Did it wake?" ping check (needs a saved IP).
2. Live MAC formatting and paste cleanup.
3. A troubleshooting checklist (BIOS, Windows NIC power settings, ethtool, macOS).
4. Last-woken time and Wake all.
5. Accessibility pass.

## Implemented in NetLab 360
- A2: "Magic packet sent" wording.
- A3: flat background, teal success, brand mono.
- B3: troubleshooting checklist.
