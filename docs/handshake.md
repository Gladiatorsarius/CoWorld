# Handshake

## Purpose

Immediately after normal login, negotiate CoWorld over custom packets on the existing Minecraft connection. This requires no separate account or connection. Declining CoWorld means normal play, not a kick, and does not bypass the server's other mod requirements. A server can separately require the client mod with `require_coworld` ([configs](configs.md#admission-and-ownership)); that rule rejects a login that sends no Hello at all and changes no Decline reason. Accept is followed by the execution-file admission exchange described below; neither Accept nor admission starts ticking, transfers world or player data, or grants chunk ownership.

## Exchange

The concrete V1 handshake payload IDs are `coworld:hello`, `coworld:accept`, and
`coworld:decline`. Their encodings and bounds are implemented once in
`CoWorldPackets` in the common package. RTT probes use vanilla keepalive packets instead
of a CoWorld payload, so no client-mod probe handler is needed.

1. The client sends Hello: CoWorld version, protocol version, offloading preference, disk allowance, client simulation distance, and the live snapshot schema identity/version. The shared codec also defines a cache declaration, but the client sends no cache declaration on this branch; `HelloSender.build(settings, cache)` accepts one, yet the join path always uses the overload that passes `null`.
2. The real server sends three vanilla `ClientboundKeepAlivePacket`s in sequence, each with a negative ID that cannot equal a pending vanilla millisecond challenge. The client echoes each ID immediately through vanilla networking; the server records send and echo timestamps on the Netty network thread, cancels its own echoes before vanilla sees them, and takes the median RTT. A missing, duplicate, stale, or late reply, or a probe deadline expiring, declines offloading with `failed negotiation`. All three replies are required.
3. Accept supplies the agreed protocol, requested ownership radius in chunks, sync speed limit, a new session ID, and the server's mod-state verdict for a child launch: `UNVERIFIED`, `COMPATIBLE` or `VETOED`. Only `COMPATIBLE` permits a client to launch a child; unverified evidence refuses, so a launch is never permitted by the absence of a veto. This handshake derives no mod-state evidence yet, so it sends `UNVERIFIED` and no child launches from it. The radius is `min(client simulation distance, max_ownership_radius)`. Accept binds an execution-file admission attempt to that session. It does not start world sync, rejoin, ticking, or ownership.
4. Decline supplies a reason: offloading disabled, client opted out, capacity reached, ping above the cap, incompatible versions, or failed negotiation. The client logs the reason and continues normal play. No Decline is sent for a missing Hello or a disconnect.
5. No cache metadata is exchanged inside the handshake, and no rejoin path is selected. The execution-file admission exchange follows Accept (see below); it transfers only the selected execution files, never chunks. The declared cache fields and the [rejoin](rejoin.md) / world [sync](sync.md) flows remain future work.
6. After Accept, a changed client simulation distance is reported as a separate `coworld:simulation_distance_update` payload ([coremodel](coremodel.md#simulation-distance-update)). It is not part of the handshake, carries no result and grants no ownership.

## Compatibility and cache validity

The protocol version is a wire-format compatibility identifier, separate from the CoWorld release version. V1 requires matching CoWorld and protocol versions. There is no implicit downgrade or selection based only on the lowest version number. An unsupported live protocol/version declines offloading.

Both endpoints take the live schema identity and version from `ProtocolVersion.V1_SCHEMA_ID` and `ProtocolVersion.V1_SCHEMA_VERSION`; the server entrypoint always configures those constants and requires an exact match before probing, so a Hello with no schema or a mismatch declines with `incompatible versions`. The snapshot adapter schema represented beyond these constants is not defined, and there is no versioned adapter manifest or adapter-readiness gate on this branch.

`CoWorldPackets.CacheDeclaration` defines the server/world UUIDs, cached CoWorld and Minecraft versions, cache-format and hash-format versions, schema identity/version, and a bounded execution manifest with per-file hashes. The client does not populate this Hello declaration. After Accept it verifies an exact complete execution-file cache revision against the server's offer and reports a revision-bound hit or miss. No per-chunk hashes are exchanged, so this does not choose a world rejoin path or replace chunk hashes.

## Disk allowance

Hello's disk allowance is a signed 64-bit integer number of bytes (Java `long`), not an unsigned amount: values above `Long.MAX_VALUE` are not representable and decode as negative. The `Hello` constructor rejects negative values, and the server declines offloading for zero or negative allowance. The client turns an invalid or negative configured allowance into zero; zero provides no cache budget and never means unlimited.

The handshake only transmits and checks the allowance. The execution-file admission exchange that follows Accept reserves the full stored size only on a cache miss, before requesting file bytes. The ledger accounts for existing files and checks usable space. A verified hit adds no files and takes no reservation. On failure it discards staging and releases the reservation after successful deletion; deletion errors can leave bytes counted on a later attempt. The execution-file slice does not evict anything.

## Ping and deadlines

`max_ping` is in milliseconds, default 70. The handshake checks only the three keepalive RTTs: a median equal to the cap passes; above it declines offloading. Because vanilla keepalive echoes do not wait for a client or server tick, these RTTs are independent of TPS; a frozen client window can still delay the echo and inflate RTT. After Accept, `PingMonitor` keeps sampling the same RTT once per 20 real-server ticks on one probe ID per connection and counts consecutive ticks above the cap against [`high_ping_ticks`](configs.md#transfer-and-liveness); reaching it raises a hand-back request that the not-yet-live ownership path will consume. One probe ID per connection is deliberate: vanilla disconnects a player whose echoed keepalive ID is not its own pending challenge, so every echo of our ID must keep being consumed for the connection's life, and a fresh ID per sample would either leak a registry entry per second or let a late echo reach vanilla.

`handshake_hello_timeout_ticks` and `ping_probe_timeout_ticks` both default to 100 real-server ticks, about 5 seconds at 20 TPS. The first starts at login; the second applies separately to each outstanding probe. Missing Hello means normal non-offloading play with no Decline, unless `require_coworld` rejects the login (see [required client](#required-client)); an expired probe deadline sends `Decline(failed negotiation)`. CoWorld timeout or version failure must not itself crash or kick the player, with the one exception of the `require_coworld` rejection above. A connection that ends mid-handshake has changed no chunk ownership.

## Required client

`require_coworld` is a server admission rule, off by default ([configs](configs.md#admission-and-ownership)). When a server turns it on, a login that sends no Hello before `handshake_hello_timeout_ticks` expires is disconnected with a message naming the CoWorld mod, instead of continuing as a normal non-offloading client.

The check is the absence of a Hello, not a handshake outcome. A CoWorld client that opts out, fails version or schema validation, or exceeds `max_ping` receives its usual Decline and plays normally, and every Decline reason keeps its meaning. The rule adds no payload, reason code, or protocol version, and a login that ends before the window expires is never rejected.

Because the rule waits for the Hello window, an unmodded player is removed a few seconds after joining rather than at login. Lower `handshake_hello_timeout_ticks` to shorten that wait. In-game verification is manual: a vanilla client is removed once the window closes, a modded client stays.

## Session state

Every join runs a fresh handshake. Pending probes and negotiation state are connection-scoped and discarded on disconnect. The accepted session ID is a random UUID for the live session; it is not a persistent cache key and is not resumed after reconnect. Accept's requested radius is only carried to the client; no candidate area is allocated and no ownership decision is made from it.

Simulation distance is sent in Hello and reported again after Accept whenever it changes, as a [simulation-distance update](coremodel.md#simulation-distance-update) bound to the accepted session. The server records the new requested radius on that session; no [handover](handover.md) is started for a mid-session change yet, because the ownership path that consumes the radius is not live. Execution-file caches persist under stable server and world identities as described in [sync](sync.md), independently of the session ID. World and player caches are not part of this step.

## Execution-file admission

After Accept the server offers exactly one execution-file revision on the same connection: a `coworld:sync_manifest` payload. The client sends `coworld:sync_cache_status` after checking the exact revision. A verified hit ends admission without file payloads. A miss requests `coworld:sync_part` payloads, followed by the client's `coworld:sync_admission` result. The client can instead decline the offer with `coworld:sync_admission` before requesting parts. The manifest carries the stable server and world UUIDs, the CoWorld/Minecraft/cache/hash/schema versions, one separately identified server runtime artifact, and the bounded four-root manifest of `mods/`, `config/`, `versions/` and `libraries/`. Every payload is bound to the accepted session ID and the revision ID, and the revision ID is the SHA-256 of the manifest's canonical encoding, so a part or result that does not belong to this session and revision is refused.

The server builds the manifest off the tick thread, from the real server directory and the artifact its version metadata selects. A missing selected root, an unsupported layout, a symlink, a special file, a path collision, or a file that changes while it is hashed fails closed: no manifest is sent and no bytes are transferred. The complete encoded manifest, including all metadata and the entry count, is capped at 8 MiB, or one second of a smaller positive sync limit. Collection stops before hashing an entry that would breach either that size or the entry count. Parts carry at most 32 KiB of data, with the full encoded size debited from the negotiated token bucket.

On a miss, the client reserves the whole revision against its declared disk allowance before requesting file bytes, stages files inside an isolated `coworld-cache/<server UUID>/<world UUID>` directory, verifies every file against its declared length and SHA-256 as it completes, and publishes the revision with one atomic directory move only when the whole set matches and contains nothing extra. A rejection, mismatch, over-allowance revision or write failure is reported, without publishing, loading or executing a revision. The worker attempts to discard any staging and releases its reservation after successful cleanup. If cleanup fails, leftover staging is not usable and still counts against disk usage.

This step does not boot a sub-server, copy world or player data, request chunks, or change ownership. The declared runtime artifact is verified on the server and published into the revision's `runtime/` directory; selecting and isolating it in a same-process loader remains [bootstrap](client-server-bootstrap.md) work. Whole-folder copy means the operator must treat these four roots as disclosed to every accepted client, because files inside them are transferred byte for byte and are not sanitized.
