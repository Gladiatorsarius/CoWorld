# Handshake

## Purpose

Immediately after normal login, negotiate CoWorld over custom packets on the existing Minecraft connection. This requires no separate account or connection. Declining CoWorld means normal play, not a kick, and does not bypass the server's other mod requirements. Accept is followed by the execution-file admission exchange described below; neither Accept nor admission starts ticking, transfers world or player data, or grants chunk ownership.

## Exchange

The concrete V1 handshake payload IDs are `coworld:hello`, `coworld:accept`, and
`coworld:decline`. Their encodings and bounds are implemented once in
`CoWorldPackets` in the common package. RTT probes use vanilla keepalive packets instead
of a CoWorld payload, so no client-mod probe handler is needed.

1. The client sends Hello: CoWorld version, protocol version, offloading preference, disk allowance, client simulation distance, and the live snapshot schema identity/version. The shared codec also defines a cache declaration, but the client sends no cache declaration on this branch; `HelloSender.build(settings, cache)` accepts one, yet the join path always uses the overload that passes `null`.
2. The real server sends three vanilla `ClientboundKeepAlivePacket`s in sequence, each with a negative ID that cannot equal a pending vanilla millisecond challenge. The client echoes each ID immediately through vanilla networking; the server records send and echo timestamps on the Netty network thread, cancels its own echoes before vanilla sees them, and takes the median RTT. A missing, duplicate, stale, or late reply, or a probe deadline expiring, declines offloading with `failed negotiation`. All three replies are required.
3. Accept supplies the agreed protocol, requested ownership radius in chunks, sync speed limit, and a new session ID. The radius is `min(client simulation distance, max_ownership_radius)`. On this branch the client only logs the result; Accept does not start sync, rejoin, ticking, or ownership.
4. Decline supplies a reason: offloading disabled, client opted out, capacity reached, ping above the cap, incompatible versions, or failed negotiation. The client logs the reason and continues normal play. No Decline is sent for a missing Hello or a disconnect.
5. No cache metadata is exchanged inside the handshake, and no rejoin path is selected. The execution-file admission exchange follows Accept (see below); it transfers only the selected execution files, never chunks. The declared cache fields and the [rejoin](rejoin.md) / world [sync](sync.md) flows remain future work.

## Compatibility and cache validity

The protocol version is a wire-format compatibility identifier, separate from the CoWorld release version. V1 requires matching CoWorld and protocol versions. There is no implicit downgrade or selection based only on the lowest version number. An unsupported live protocol/version declines offloading.

Both endpoints take the live schema identity and version from `ProtocolVersion.V1_SCHEMA_ID` and `ProtocolVersion.V1_SCHEMA_VERSION`; the server entrypoint always configures those constants and requires an exact match before probing, so a Hello with no schema or a mismatch declines with `incompatible versions`. The snapshot adapter schema represented beyond these constants is not defined, and there is no versioned adapter manifest or adapter-readiness gate on this branch.

`CoWorldPackets.CacheDeclaration` defines the server/world UUIDs, cached CoWorld and Minecraft versions, cache-format and hash-format versions, schema identity/version, and a bounded execution manifest with per-file hashes. The client never populates this declaration, the server performs no cache validation after Accept, and no per-chunk hashes are exchanged here. Consequently there is no rejoin-vs-initial-sync routing and no chunk-hash replacement path in this implementation.

## Disk allowance

Hello's disk allowance is a signed 64-bit integer number of bytes (Java `long`), not an unsigned amount: values above `Long.MAX_VALUE` are not representable and decode as negative. The `Hello` constructor rejects negative values, and the server declines offloading for zero or negative allowance. The client turns an invalid or negative configured allowance into zero; zero provides no cache budget and never means unlimited.

The handshake only transmits and checks the allowance. The execution-file admission exchange that follows Accept reserves each revision's full stored size against that allowance before the first byte and releases it on any failure, but it does not evict anything and does not implement the [eviction and insufficient-space](sync.md#eviction-and-insufficient-space) policy beyond refusing a revision that does not fit.

## Ping and deadlines

`max_ping` is in milliseconds, default 70. The handshake checks only the three keepalive RTTs: a median equal to the cap passes; above it declines offloading. Because vanilla keepalive echoes do not wait for a client or server tick, these RTTs are independent of TPS; a frozen client window can still delay the echo and inflate RTT. V1 does not monitor ping after Accept and has no high-ping threshold or hand-back behavior.

`handshake_hello_timeout_ticks` and `ping_probe_timeout_ticks` both default to 100 real-server ticks, about 5 seconds at 20 TPS. The first starts at login; the second applies separately to each outstanding probe. Missing Hello means normal non-offloading play with no Decline; an expired probe deadline sends `Decline(failed negotiation)`. CoWorld timeout or version failure must not itself crash or kick the player. A connection that ends mid-handshake has changed no chunk ownership.

## Session state

Every join runs a fresh handshake. Pending probes and negotiation state are connection-scoped and discarded on disconnect. The accepted session ID is a random UUID for the live session; it is not a persistent cache key and is not resumed after reconnect. Accept's requested radius is only carried to the client; no candidate area is allocated and no ownership decision is made from it.

Simulation distance is read once when the client joins and sent in Hello. The client does not report later changes, the server does not recompute the requested radius, and no [handover](handover.md) is started for a mid-session change. Future world/mod caches are intended to persist under stable server and world identities as described in [sync](sync.md); this branch does not create or validate them.

## Execution-file admission

After Accept the server offers exactly one execution-file revision on the same connection: a `coworld:sync_manifest` payload followed by `coworld:sync_part` payloads, and the client answers once with `coworld:sync_admission`. The manifest carries the stable server and world UUIDs, the CoWorld/Minecraft/cache/hash/schema versions, one separately identified server runtime artifact, and the bounded four-root manifest of `mods/`, `config/`, `versions/` and `libraries/`. Every payload is bound to the accepted session ID and the revision ID, and the revision ID is the SHA-256 of the manifest's canonical encoding, so a part or result that does not belong to this session and revision is refused.

The server builds the manifest off the tick thread, from the real server directory and the artifact its version metadata selects. A missing selected root, an unsupported layout, a symlink, a special file, a path collision, or a file that changes while it is hashed fails closed: no manifest is sent and no bytes are transferred. Parts are bounded to 32 KiB and debited from one token bucket that applies the negotiated `sync_speed_limit` with fractional credit.

The client reserves the whole revision against its declared disk allowance before accepting any byte, stages files inside an isolated `coworld-cache/<server UUID>/<world UUID>` directory, verifies every file against its declared length and SHA-256 as it completes, and publishes the revision with one atomic directory move only when the whole set matches and contains nothing extra. A rejection, a mismatch, an over-allowance revision or a write failure discards the staging directory, releases the reservation, and reports the reason; nothing is published, loaded or executed.

This step does not boot a sub-server, copy world or player data, request chunks, or change ownership. The declared runtime artifact is verified on the server and published into the revision's `runtime/` directory; selecting and isolating it in a same-process loader remains [bootstrap](client-server-bootstrap.md) work. Whole-folder copy means the operator must treat these four roots as disclosed to every accepted client, because files inside them are transferred byte for byte and are not sanitized.
