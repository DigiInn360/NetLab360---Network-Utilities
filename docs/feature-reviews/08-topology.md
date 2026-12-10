# Network Topology – subagent reviews

## Agent B: additions and user-friendliness
1. Plain-language failure hints (no response / unresolved / agent error) with a "Check SNMP settings" action; raw text under "Technical details".
2. Suggest the gateway as the seed.
3. Idle state that teaches (3 steps) and a v1 / v2c / v3 hint under the version selector.
4. Hand a node to other tools from its detail sheet; copy IP; "Use as new seed".
5. Accessible Map / List toggle for the node graph.

## Agent A: improvements
1. Neighbour following stops after 3 devices: the per-device worst-case budget is too pessimistic; let the deadline bound the run.
2. Skip the rest of a neighbour's queries when sysDescr and sysName both fail; run them concurrently.
3. Canvas colours: primary for links and nodes, brand colour only as the seed ring, Mono labels.
4. De-duplicate LLDP/CDP and A-B/B-A edges.
5. Fit after layout size is known, pinch zoom about the centroid, labels positioned in layout.

## Implemented in NetLab 360
- Brand mono for labels; theme now keeps brand red out of status colours.
