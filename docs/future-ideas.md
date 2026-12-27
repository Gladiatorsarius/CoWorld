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
