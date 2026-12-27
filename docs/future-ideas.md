# Future ideas

Ideas that were understood and deliberately left out. Nothing here is part of the contract: no code
implements it, no config reads it, and each idea needs its own design and decision before it becomes
a doc of its own. Parts of the real design that are only deferred keep their status line in their
own doc instead, such as the [simulation distance update](coremodel.md#simulation-distance-update)
and `offload_level` in [configs](configs.md#admission-and-ownership).

## Half server

Status: idea only. Decided 2026-12-27 to keep it here and not implement it.

A player whose ping is above `max_ping` is declined today and plays through the real server
([handshake](handshake.md)). A half server would let that player help instead of sitting out: the
client simulates only the chunks no other player is near, so its slow connection delays nobody
else. When another player comes near, the shared chunks go to that player if their ping is good,
otherwise to the real server. When the slow player is alone again, the chunks come back.

Costs and open points:

- Normal chunk [handover](handover.md) has to work first; a half server rides on it.
- The handover has to start a few chunks early, because with high ping it completes slowly.
- Fast movement such as elytra makes those early handovers late, so the prediction window has to
  grow with the ping.
- Two players near the same border could pass chunks back and forth, so it needs a buffer distance
  that stops the ping-pong.
- The player above `max_ping` also has the least reliable session: if the connection drops, the last
  seconds of their own simulation can roll back.

The settled behavior for now stays as it is: a login above `max_ping` is declined and plays through
the real server.

## Direct client-to-client connection

Status: idea only, kept as a later idea on 2026-12-27. It was dropped on 2026-11-22 with the old v2
wording and is back as an idea, not as a plan.

Today every input and result goes through the real server, which relays both directions and stores
the accepted results ([delta-sync](delta-sync.md)). A direct connection would carry the same payloads
between two players' clients, with the server still authoritative and still storing the changes, and
the relay as the fallback whenever the direct path does not exist or fails. It would be opt-in per
player.

Costs and open points:

- NAT traversal: most players sit behind NAT, so a direct path needs hole punching with a discovery
  service, plus the relay for the pairs where that fails. A QUIC carrier with connection migration is
  the realistic option, and building transport, congestion control, migration and fallback is the
  bulk of the work.
- Home IP exposure: a direct connection tells each peer the other's address, which the relay never
  does. That is why it can only be opt-in, and a server that allows it has to say so.
- Ordering and failure: inputs and results already carry sequences and are applied by the owner
  ([delta-sync](delta-sync.md)). A direct path must keep the same order guarantees and fall back to
  the relay mid-tick instead of dropping a result.
- Small gain: it saves one hop of latency and the server's bandwidth for that traffic. The server
  keeps storing, arbitrating and answering for the world either way.

## Cheat detection

Status: idea only, a later idea by decision on 2026-12-27. Cheat prevention was deferred on
2026-11-21, and the model has carried none since.

An owner's client publishes the results the server stores, so a modified client can publish blocks
and entity state the world never had. Detection rests on a property the design already has: every
chunk gets its own random generator keyed by dimension and chunk position ([adapter](adapter.md)), so
a correct result is reproducible instead of arbitrary. The real server could re-simulate a sampled
chunk from its stored state plus the ordered inputs that owner had, compare the canonical chunk hash
it already computes, and revoke that client's ownership on a mismatch, optionally kicking it.
Inventory, XP and container contents would stay validated by the real server inside client-owned
chunks; that part is cheap and can come first.

Costs and open points:

- Re-simulation spends exactly the server CPU this mod exists to save, so it has to be sampled and
  bounded, and the sample rate is a real tradeoff.
- It needs the exact ordered inputs, RNG keys and scheduled-tick order the owner had. Handover
  already captures that state, so the pieces exist.
- A mismatch can also be a mod bug, so a failure must fail closed, keep its evidence and be
  diagnosable before it kicks anyone.
- Anti-cheat is adversarial and never finished. It is only worth it on servers that do not trust
  their players.
