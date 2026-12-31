# Server configuration

Time windows use real-server ticks and `_ticks` names. Seconds below assume 20 TPS; lag can lengthen wall-clock waits. Packet simulation tick numbers are separate from these timeout counters. Positive integer windows are required except where 0 explicitly disables a feature. MB means 1,000,000 bytes throughout these settings. Zero is not an unlimited value unless the setting explicitly says so.

## Server install layout

The server directory must contain all four execution roots: `mods/`, `config/`, `versions/` and `libraries/`. The server offers them as one manifest and the child is launched from the `versions/` and `libraries/` entries, so a missing root is not a warning to work around: no manifest is built, no client is admitted, and nothing is offloaded. A dedicated Fabric server has all four once it has been started once: running the server jar unpacks `libraries/` and `versions/<version>/server-<version>.jar` into the working directory before it stops at the EULA, and the executable server launcher does the same beside its own copies under `.fabric/server/`. `mods/` is created by the server as well. `config/` is the one that may be absent, because nothing creates it until a mod writes a config. A server that has never been started has none of them yet, which is what a test harness has to create before it expects an admission. The server names every root it is missing at start.

## Admission and ownership

Server settings may be overridden in `config/coworld-server.properties`:
`offload_enabled`, `require_coworld`, `max_sub_servers`, `max_ping`,
`max_ownership_radius`, `sync_speed_limit`, `handshake_hello_timeout_ticks`,
`ping_probe_timeout_ticks`, `high_ping_ticks`, and `log_level`. Integer values must be
nonnegative and boolean values must be `true` or `false`; malformed files fail at
server startup. Client settings may be set in
`config/coworld-client.properties` with `offloading=true|false`,
`disk_allowance=<nonnegative bytes>`, `subserver_max_heap_mb=<integer, 256..1048576>`
and `log_level=normal|debug` (any other value is treated as `normal`). A malformed client config fails closed
by disabling offloading for that connection.

If a file is absent, CoWorld writes the documented defaults on first startup.
Sanity limits: `max_sub_servers` 10,000, `max_ping` 60,000 ms,
`max_ownership_radius` 512 chunks, `sync_speed_limit` 1,000,000,000,000
bytes/s, handshake timeouts 1,000,000 ticks, and `log_level` exactly `normal`
or `debug`; an unknown client `log_level` falls back to `normal`. `high_ping_ticks`
is capped at 1,000,000 ticks too. Out-of-range or malformed
values reject startup for the server. A malformed client config fails closed by
disabling offloading; an invalid client `log_level` only falls back to `normal`.

- `offload_enabled`: Boolean master switch. When false, decline new offloading and request normal hand-back from existing owners; players continue through the real server. Transfers still obey the occupied-chunk and failure rules. **Default:** true.
- `require_coworld`: Boolean admission rule. When true, a login that sends no CoWorld Hello
  within `handshake_hello_timeout_ticks` is disconnected with a message naming the required mod,
  instead of continuing as a normal non-offloading client. Only a missing client is rejected: a
  CoWorld client that opts out, fails version or schema validation, or exceeds `max_ping` gets its
  usual Decline and plays normally. The wait is the Hello window, so an unmodded player is removed a
  few seconds after joining; lower `handshake_hello_timeout_ticks` to shorten it. **Default:** false.
- `max_sub_servers`: Maximum simultaneous sub-server instances, including startup and hand-back. A new instance at the cap is declined, without kicking its player. **Unit:** instances. **Default:** 20.
- `max_ping`: Maximum accepted round-trip time. Handshake uses the median of three completed vanilla keepalive probes, measured on the network thread without a tick wait, so 70 ms is a realistic cap rather than a tick-inflated one. A value equal to the limit passes; only a larger value fails. A frozen client window can inflate RTT. Ping is not re-checked as an admission rule after Accept; `high_ping_ticks` counts the post-Accept samples. **Unit:** milliseconds. **Default:** 70 ms.
- `log_level`: `normal` logs only important events such as handshake results; `debug` adds timings, state changes, decisions with their inputs, and probe IDs. Warnings and errors are always shown. Component lines carry a tag such as `[handshake]`; the loading line is identified by its logger. **Default:** `normal`.
- `high_ping_ticks`: Number of consecutive real-server ticks a monitored ping must exceed `max_ping` before a hand-back request is raised; a measurement at or below the limit resets the counter. After Accept, the server samples the same vanilla keepalive RTT once per 20 real-server ticks and each completed sample above the cap adds one sample interval, so 100 is five consecutive seconds of high ping. A sample that is never written or never echoed is dropped, not guessed. Reaching the threshold raises one request per stretch of high ping, not one per later sample. The server tick drains the request and begins the session's hand-back on the serialized thread, at most eight units per session per tick, and queues the session again while it still has units left. **Unit:** ticks. **Default:** 100.
- `max_ownership_radius`: Nonnegative integer cap, in chunks. Requested radius is the minimum of this cap and client simulation distance. The square includes offsets satisfying `abs(dx) <= radius` and `abs(dz) <= radius`. A radius of 0 disables offloading for that client. Claims, unmodded-player occupied-chunk rule, and whole-redstone-set rules constrain actual ownership; redstone sets may extend beyond the square. **Default:** 8.
- `offload_level`: `default` or `maximum`, spelled exactly so. `default` is the rule above: the client
  simulates only its requested square. `maximum` also lets a client simulate tracked chunks that are
  not near it, such as chunks held by chunk loaders, chunks around players without the mod, and chunks
  a thrown pearl keeps loaded. A unit is only claimable away from a player when no modded session's
  square reaches any of its members, so a chunk another client stands near is never handed to a client
  that does not stand near it. Only a client whose ping is at or below `max_ping` may simulate chunks
  away from itself, because a high-ping client already carries its own connection's delay and must not
  add other players' chunks to it: the claim needs a completed post-Accept sample at or below the cap
  with no high-ping stretch running, which is the same keepalive sample `high_ping_ticks` counts. A
  client that has failed a `min_subserver_tps` window takes nothing new away from itself until a new
  session, which is its own TPS floor, and the sustained-high-ping trigger returns everything it owns,
  the away chunks included. Both halves of that evidence are asked again before the final stop, so a
  ping that rose above the cap or a TPS window that failed after the round refuses the handover. An
  away claim stays in the claimant's own dimension: a square only reaches chunks of its own dimension,
  and a session simulates the world its player is in. One session is offered at most eight away units
  per round, the same shape as the hand-back drain's per-tick bound, and the next round continues with
  the rest, so one round never starts an attempt for every far chunk at once. A pearl-loaded chunk is
  one of those away chunks: at `default` it stays on the real server, and only at `maximum` may a
  client at or below `max_ping` simulate it. Only a chunk the server tracks with a resolved component
  can be claimed at all, which the completed band capture is what makes possible. **Default:**
  `default`.
- `vanilla_player_handover_release_distance`: Positive integer distance, in chunks, for releasing an unmodded-player-occupied chunk when its old sub-server owner's player moves away. Measure `max(abs(dx), abs(dz))` from that old owner's player chunk to the occupied chunk in the same dimension, not from a prospective new owner. Strictly greater than the threshold permits transfer to the real server or another eligible sub-server; equality remains protected. The real server has no owner-player position and cannot qualify through this distance exception alone. Moving and stationary occupants have the same rule. One occupied member pins a whole redstone set unless every occupied member qualifies for release. Clean shutdown, failure reclaim, and required redstone consolidation remain exceptions. **Default:** 12.
- `redstone_takeover_max_chunks`: Maximum number of distinct chunks in a transferable redstone set. Equality is allowed; larger sets stay entirely server-owned. **Unit:** chunks. **Default:** 64.
- `redstone_claim_radius_chunks`: How far from a member chunk a session's player may stand and still claim that member in a claim round. The round only reserves, so this decides no ownership by itself. **Unit:** chunks. **Default:** 8.

- `forward_player_input`: Whether a player action that writes a block in a chunk a child owns leaves the real server as that owner's sequenced input instead of being applied here. Off, every player action is applied by the real server exactly as it is today. **Unit:** boolean. **Default:** false.
- `player_freeze_enabled`: Whether the real server may stop publishing a player whose chunk a child owns, so the
  child's simulated position is the one the player sees. Off by default: the freeze is only safe once the whole round
  trip exists - input reaches the child, the child's position reaches the real client, and the state comes back - and
  switching it on before then leaves a player standing in a child-owned chunk pinned instead of simulated. See
  [player border handover](player-border-handover.md). **Unit:** boolean. **Default:** false.
- `player_position_correction_threshold`: How far a frozen player's client may drift from the child's position before
  it is corrected. Small enough that a player does not see themselves somewhere else, large enough not to fight the
  client's own prediction every tick. Valid values are 0.001 to 1,000. **Unit:** blocks. **Default:** 0.5.
- `subserver_property_carry`: Extra `server.properties` keys, comma-separated, whose values a child inherits on top of the four settings it always carries (`difficulty`, `hardcore`, `max-chained-neighbor-updates`, `max-tick-time`). A listed key is copied only when this server's own `server.properties` has a value for it. Secrets and network/login settings are never carried even when listed - `rcon`, `query`, `server-ip`, `server-port`, `online-mode`, `management-server-*`, resource-pack keys, whitelist and status keys and their families - and the settings the child derives or pins itself (`server-ip`, `server-port`, `online-mode`, `level-name`, `pause-when-empty-seconds`) cannot be overridden through this list. **Unit:** comma-separated key names. **Default:** empty.

## Transfer and liveness

- `sync_speed_limit`: Nonnegative integer cap in bytes/second per client for combined mods/config/runtime/player/world sync traffic, including snapshot/resync data. 0 disables throttling; negative or noninteger values are invalid configuration. Count the uncompressed encoded payload size of every sync packet, measured before transmission, not stored file sizes. This is an encoded-payload limit, not a physical-wire limit. The networking API does not expose compressed frame sizes before transmission, so CoWorld takes no credit for compression. Packet framing and compression overhead are outside this figure. If an indivisible manifest cannot fit within one second of allowance, execution-file admission is declined. All sync streams share one token bucket per client: for a positive limit L, capacity and initial balance are L bytes, and refill is L bytes per elapsed monotonic second, capped at L. Debit bytes before transmission, retaining fractional refill credit. Split large transfers into budget-sized parts; no packet bypasses the cap or drives the balance negative. This allows at most one second of saved allowance, not a fixed calendar-second window. Gameplay inputs, live deltas, and heartbeats bypass this sync bucket. Sent in Accept. **Default:** 10,000,000 bytes/s (10 MB/s).
- `handshake_hello_timeout_ticks`: Wait from login for Hello before treating the connection as a normal non-offloading client. **Default:** 100 (5 seconds).
- `ping_probe_timeout_ticks`: Maximum wait for each of the three handshake probe replies. An expired or invalid probe declines offloading; do not invent a ping sample or continue with fewer than three. **Default:** 100 (5 seconds).
- `handover_offer_timeout_ticks`: Maximum time for one uncommitted handover attempt. The real server starts the counter when it creates the attempt and sends its first offer; receipt, readiness, retransmissions, and repeated messages do not reset it. At expiry, an uncommitted attempt aborts and the old owner retains authority. A fresh attempt has a fresh counter. Clean disconnect retries indefinitely while the connection survives, with no attempt-count limit or overall shutdown deadline. Each fresh attempt has its own timeout; an expired attempt never discards unconfirmed state. Connection loss follows [disconnect recovery](disconnect.md). **Default:** 100 (5 seconds).
- `disconnect_grace_ticks`: Wait after player inputs are cut before clean hand-back starts. The sub-server continues its owned simulation during this wait. A client that asked to leave with `coworld:leaving` starts this grace while its connection is still up, and waits at most 100 client ticks (5 seconds) for the answer; a grace above that means the answer is sent after the client has already closed, so the client never sees `left`; the return still runs on the grace the `leaving` started, and only the reply is lost. See [disconnect](disconnect.md). **Default:** 20 (1 second).
- `resend_history_ticks`: Maximum age of retained complete result batches, measured in real-server ticks from retention insertion. Evict a batch when its age reaches the limit. **Default:** 200.
- `resend_history_bytes`: Maximum retained encoded result-batch bytes per producing simulator across all its chunks, including bookkeeping needed to resend them. Evict oldest complete batches before exceeding this bound. A batch larger than the bound is not retained. Both history limits apply; either can remove a batch. The real server announces its tick counter for remote retention accounting; remote producers use the latest observed counter and still enforce the byte bound without new announcements. Missing history always falls back to a snapshot. **Default:** 64,000,000 bytes (64 MB).
- `disconnect_timeout_ticks`: Real-server ticks since the last valid advancing completed-cycle heartbeat before reclaiming a vanished owner's chunks. Start counting at the first ownership commit; only a valid advancing heartbeat resets the counter. See the [heartbeat contract](delta-sync.md#heartbeats-and-completed-cycles). Reclaim occurs when the counter reaches the limit. **Default:** 600 (30 seconds).

- `entity_group_hold_ticks` (fixed, not configured): how long the real server holds an entity group after sending it before it treats the destination's silence as a failed attempt. **Value:** 200 ticks (10 seconds). A longer window would keep a group's members waiting on a destination that has gone; a shorter one would retry a transfer that is merely slow.
- `entity_group_retry_ticks` (fixed, not configured): how long a group waits after a refusal that will not change by waiting - too large for one frame, a destination that answers it did not install, a hold that timed out - before the next attempt. **Value:** 20 ticks (1 second).
- `entity_group_max_attempts` (fixed, not configured): how many such refusals a group is worth before the real server leaves it where it is and says so once at normal level. **Value:** 5. A group the source cannot read whole gets 15 attempts instead, because a member's chunk may only be unloaded for a moment; a temporary refusal (no connection, a member another group holds) is never abandoned, it backs off from 20 ticks up to 320.

## Performance and verification

- `subserver_max_heap_mb`: Heap cap, in MB, of the sub-server process this client launches. It is a client setting because the client owns that process. A value below 256, above 1,048,576 or malformed keeps the default instead of guessing; 256 is the validation floor. **Unit:** megabytes. **Default:** 1024.
- `min_subserver_tps`: Minimum completed sub-server ticks per elapsed second over the measurement window. Equality passes; below the threshold fails. **Unit:** ticks/second. **Default:** 20.
- `subserver_tps_window_ticks`: Non-overlapping observation windows of this many real-server ticks. TPS is completed sub-server ticks divided by the window's actual elapsed seconds, not an assumption that the window lasted five seconds. Each failed window adds one chunk of session-local radius reduction. Successful windows do not remove that reduction. Effective requested radius is `max(0, min(client simulation distance, max_ownership_radius) - reduction)`; changing either distance does not clear the reduction. Reset it to zero only on a new accepted offloading session. At zero, hand back remaining ownership. Actual transfers obey the occupied-chunk and whole-set rules. **Default:** 100 (5 seconds at 20 server TPS).
- `player_handover_prediction_ticks`: Predicted time-to-crossing threshold, in simulation ticks. A crossing at or within the threshold starts player warm standby. **Default:** 40 (2 seconds).
- `handover_verification_ticks`: Logical ticks of post-transfer shadow comparison. 0 disables it. A mismatch is logged at warn and nothing moves: the former owner's complete transfer-unit shadow snapshot and the coordinated recovery with fresh versions/generation that would return authority are the planned answer, and they stay planned until the recovery install seam exists. See [handover](handover.md#optional-verification). **Default:** 0.

Resend history is bounded by both configured limits above. Correctness never depends on a retained delta; a full snapshot is the fallback. See [delta sync](delta-sync.md).
