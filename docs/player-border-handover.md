# Player border handover

## Ownership borders

A player's authoritative simulator is the owner of the chunk containing their position. Use `chunk_x = floor(x / 16)` and `chunk_z = floor(z / 16)`, including negative coordinates. A chunk covers `[16*x, 16*(x+1))` on each horizontal axis: a position exactly at a boundary belongs to the chunk beginning there, not the one ending there. Position, not bounding-box overlap or camera position, breaks ties.

An ownership border separates chunks with different authoritative owners, including two sub-servers. A bubble edge means the boundary of actual assigned chunks, not simply a radius: overlapping claims clip the shape and whole redstone sets can extend it.

An unmodded player remains connected to the real server and can enter an already offloaded chunk. This transfers their player authority, not ownership of the chunk beneath them. Their occupied chunk blocks routine chunk handovers in either direction, moving or stationary. This does not protect a surrounding radius of empty chunks. The [four handover exceptions](handover.md#triggers) include clean shutdown, failure recovery, required redstone consolidation, and transfer to the real server or another eligible sub-server after the old owner's player moves strictly more than the configured default 12 chunks away. The incoming owner's distance is not the release condition. For this exception, take the old sub-server owner's current player chunk and the occupied chunk in the same dimension, then measure `max(abs(dx), abs(dz))` in chunk coordinates. Exactly 12 remains protected at the default threshold; 13 or more qualifies. Use floor division by 16 for both positions, including negative coordinates. The real server has no owner-player position and cannot use this distance exception.

## Preparation

The real server tracks player speed and direction. A predicted crossing at or within `player_handover_prediction_ticks` (default 40 simulation ticks, about 2 seconds at 20 TPS) starts a warm standby on the destination owner.

Both sides receive the same player inputs and current player state, including position, rotation, velocity, health, inventory, and effects. The standby also receives nearby world results through the delta stream. Only the current owner publishes authoritative results. Standby simulation is a specific player-transfer exception, not general client prediction or a second authoritative simulation of the destination chunk.

The complete player state a transfer carries is the player's own saved data, which is what vanilla writes for that player and so covers inventory, experience, food and saturation, the selected slot, the ender chest and everything else it saves, plus what that data omits and a transfer needs: at least the cursor stack and the velocity. A transfer is whole or it is refused. A slot or field that cannot be encoded or decoded rejects the entire transfer rather than sending part of it, and the encoded form is bounded in size.

If the player turns away, cancel the unused standby without changing authority.

## Crossing tick

The current owner finishes tick N, including the movement that places the player in the destination chunk. It remains the sole player authority for that complete tick. The destination begins with N+1 after applying the final authoritative player state through N. Do not tick the player again merely because its position changed chunks partway through tick N.

A prepared standby keeps the final transfer small. It is not permission to publish speculative divergent state. If it is late or not prepared, wait for final state before starting N+1 rather than double-ticking or inventing missing state; a short wall-clock pause remains possible.

## Teleport

A teleport is a synchronization point, not a predictable continuous crossing. Send the destination owner the complete final player state at the teleport boundary, including the destination position and relevant dimension. Authority changes at the next tick boundary only after that state is installed. No warmup distance is required, but destination readiness still is. If ownership is unchanged, no simulator transfer is needed.

## What players see

Inputs continue through the real server to the current owner, and results return through the relay. The ordinary prepared crossing aims to avoid visible interruption, including for elytra flight, but cannot promise zero network delay. Required owner shutdown/failure recovery follows [disconnect](disconnect.md), independently of routine occupancy protection.

This is the design, not the current state: **player input does not yet reach a child**. The child side applies one tick's input to the player it simulates (`ChildPlayerInput`), and nothing calls it in production: `PlayerInput` is not a registered payload and no relay tag carries it, while the real server cancels the frozen player's own movement packets. With `player_freeze_enabled` on, a player standing in a child-owned chunk is therefore pinned rather than simulated. That is why the flag stays off, and it is the one thing that has to exist before the feature can be turned on.

The state a frozen player's child simulates is sent down as `PlayerStatePackets.Transfer` (link tag `PLAYER_STATE` = 11, additive in protocol V1) and comes home the same way: it carries the player's own saved data whole plus the cursor stack, with the session, the completed tick and the owner generation that let the receiver match it to the freeze. The real server installs one only if it is frozen for that session and sent that transfer itself, so a client cannot install a state the server never produced.

The position a frozen player's client is shown comes from the child simulating them (`PlayerPosition`, link tag `PLAYER_POSITION` = 12, additive in protocol V1). It carries where the player is and which way they face - position and rotation - and nothing else: no velocity, no on-ground flag, no inventory, no health, no effects. Velocity was in the format and nothing read it, and a field nobody reads is a claim about behaviour the mod does not have. Inventory, health and effects still come home whole with the state transfer, which is the only thing that moves authority. The real server takes it only for a player it has actually frozen, only from the session that freeze names, and only forward in time: a message for an unfrozen player is dropped, a message from another session is dropped, and a message that is not newer than the one already applied is dropped rather than queued, because a position is worth nothing late. Non-finite values and coordinates outside any world are refused by the payload rather than clamped. The relay writes nothing itself; the caller says how the position reaches that player's client, and the freeze itself stays off by default until the whole round trip is proven.

A child simulates one player. While a player is frozen for a child, the real server refuses to freeze a second player for the same child: the second keeps publishing from the real server, which is where they were before the crossing. A crossing that cannot be served because the child already holds a player changes nothing rather than moving the player somewhere nothing simulates them.

A child stops simulating a player when the real server tells it to (`PlayerRelease`, link tag `PLAYER_RELEASE` = 13, additive in protocol V1). It carries the session and the player, and a child acts on it only when both are the ones it is simulating, so a message meant for a previous session cannot stop the current one. The real server sends it when a frozen player crosses back onto a server that owns them, and again whenever a freeze ends for any other reason. The order matters: the release is what asks the child to hand the player back, so their state comes home before the freeze ends. Lifting the freeze first would leave the returning state refused - nobody is frozen for it any more - while the child still removed its copy, and the player would come home as they were before the crossing with everything they did in the child lost. Authority comes home when the state installs; a crossing whose deadline passes without a state is what recovers a child that never answers.

A death is the one case where the freeze ends first, on purpose. A player who dies while frozen respawns at the real server's spawn point, so the child's copy is of a player who no longer exists at the position it holds: the freeze is lifted as the respawn goes through, the child is told to stop, and its copy is discarded rather than transferred. The player comes back with what the real server last knew, which is the same outcome as any other lift without a return. Only a real death does this - the same client command carries a return through the end portal, and that player is not dead, so their freeze stands. On the child, the release takes the player out of its level before forgetting it.
