# Entity handover

## Ownership and trigger

Non-player entities include mobs, items, projectiles, boats, and minecarts. A singleton's authoritative owner is the owner of the chunk containing its position, not every chunk touched by its bounding box. A connected non-player riding/leash group instead follows its lead's position as defined below; a trailing member can lie in another owner's chunk without changing the group's entity authority or that chunk's block ownership.

Use `floor(x / 16)` and `floor(z / 16)`, including negative coordinates. Each chunk includes its lower coordinate boundary and excludes its upper one. A position exactly at a shared edge belongs to the chunk beginning there. Moving between chunks with the same owner needs no handover; moving to a different owner does. Transfers between sub-servers route through the real server in v1.

## Tick ordering and state

The source finishes tick N, including movement into the destination chunk. At that boundary it stops ticking the transferred entity and sends its complete transferable state: full NBT plus position, rotation, velocity, health, AI state, and rider/passenger/leash relationships needed to continue it. Complete state means restoring the same entity, not spawning a fresh default mob with only its location copied.

The destination installs that final state before starting logical tick N+1. The old owner removes its authoritative entity instance and cannot publish further results for it. There must be no duplicate authoritative tick and no skipped logical tick. State may take wall-clock time to arrive; the transfer is small but a one-tick wall-clock latency bound is not guaranteed. Chunk handovers and generation validation follow [ownership handover](handover.md).

No entity prediction or shadow simulation is required. Velocity and rotation continue from the source instead of restarting movement from a standstill.

## Related entities and block references

Treat riding/passenger and leash links between non-player entities as undirected edges for group membership. Their transitive connected component is one transfer unit, even when members span differently owned chunks. Candidate leads are vehicles carrying non-player riders/passengers with no non-player vehicle parent, and non-player leash holders. Choose the candidate with the lowest UUID interpreted as an unsigned 128-bit integer. If a cyclic group has no candidate, use its lowest member UUID. A singleton leads itself. Preserve the directed relationships and meaningful passenger order; the undirected graph is only for membership.

The group travels as `coworld:entity_group_state`: the attempt, the dimension, the lead, the lead's position chunk, the completed tick and every member once, with its complete transferable state. The lead's chunk travels with the group because the destination authorises the install against the chunk ownership it holds, and the lead's UUID alone does not name a chunk. A member is left out of the chunk snapshot that covers its position, because the group is one transfer unit and a member carried in both would be installed twice. The group belongs to the owner of the lead's position chunk. A non-lead crossing alone does not transfer it. When the lead crosses to a different owner, stop every group member after the source's final tick N, send each member once with all links, and install the whole group before any member ticks at N+1. Do not duplicate a trailing member in the simulator of its physical chunk. Relationship creation/removal recomputes membership and lead at the completed-tick boundary; reconcile affected entities to the newly selected group owner through the same complete-state transfer before they resume. In v1, the real server coordinates these transfers and rejects superseded entity authority.

Players are not members, candidate leads, or graph bridges for this rule. Preserve references to player riders/leash holders as external references, but their authority follows [player border handover](player-border-handover.md). A player riding a horse is not silently transferred as a non-player passenger. Player actions and effects involving a separately owned group route through the real server as outside inputs.

AI references to blocks, such as a workstation or hive, retain their dimension and block positions. Those blocks do not move with the entity. This does not imply every cache has a current full world: nearby unowned state and outside inputs follow [delta sync](delta-sync.md); distant cached chunks must be checked before active reuse.

Repeated lead crossings can cause repeated small transfers. Exact-edge membership uses the same coordinate rule for the lead (or singleton), not an arbitrary owner choice.

## Status in v1

What the code does today, and what it does not yet do.

Implemented: the real server reconciles each completed tick for every level a session owns chunks in, resolves riding/leash groups, and detects a group whose lead chunk's committed owner changed. It reads the group's complete state once into one `coworld:entity_group_state` payload (`GroupPackets.EntityGroupState`: the attempt, dimension, lead, lead's chunk, generation, completed tick and every member's bytes), hands it to the destination owner's connection, and holds the group until that destination answers with `coworld:entity_group_installed` (`GroupPackets.GroupInstalled`: the attempt, boundary and verdict). The answer must name the attempt, the boundary and the destination that hold the group; a hold ends on that answer, on a 200-tick timeout, when the group's membership changed under it, when the lead chunk's committed generation moved to another owner while the payload was in flight, or when the level stopped being offloaded. A group whose destination is the real server moves authority with no payload and no hold. The destination installs the whole group at a paused tail, and a repeated attempt for a group the destination already holds answers installed instead of creating the members twice - at the cost of one presence lookup per member, no state capture. The reconcile is asked for a level only when the ledger's commit counter moved, and a member's settled owner is remembered for two transfer windows after the level last showed it, so a group missing from one boundary's roster keeps the authority its return is judged against.

Not yet done, and required by the sections above: the source stops nothing. No tick gate consults the hold, so a member of a group on its way keeps ticking where it is, and nothing removes the source's authoritative copy after the destination installs. Until that lands, a transfer is coordinated and recorded but not enforced, and the "no duplicate authoritative tick" rule above is not met.

Not done: a member's non-member passengers. The install writes a member's own state and the links between members, so a vehicle whose rider is a player arrives at the destination without that rider - the player stays where it was rather than being carried as an external reference. The section above requires the reference to be preserved; it is not yet.

Two properties of the code that are easy to "fix" wrongly. First, the destination's repeat check asks whether a member is present, not whether its bytes match the payload: a member installed by an earlier attempt has been ticking since, so its state has moved on, and comparing bytes would never match and would install the group a second time. Second, the roster drops a riding or leash link whose other end the level does not hold, which can make a group cross and cross back while the entity is briefly out of the level; that churn is cheaper than a level that cannot be reconciled at all.

The install answer is asserted by the destination's client, not proven: a client that answers installed for a group it did not install makes the real server move authority to it. That is accepted for v1 because a client already runs that simulation and can already report whatever it likes; it is the same trust the cycle and input paths extend, and it is worth revisiting with the anti-cheat work.
