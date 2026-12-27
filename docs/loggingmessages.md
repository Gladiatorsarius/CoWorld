# Logging messages

Every log message that exists, and what it is for. The logger names the module; the tag names the component inside that module.

## Normal

| Logger | Tag | Message | Purpose |
|---|---|---|---|
| `CoWorldCommon` | — | `Common loading` | Confirm the shared protocol initialized. |
| `CoWorldClient` | — | `Client loading` | Confirm the client entrypoint initialized. |
| `CoWorldServer` | — | `Server loading` | Confirm the dedicated server entrypoint initialized. |
| `CoWorldServer` | `[handshake]` | `accepted player={} radius={}` | Server terminal result for an accepted handshake. |
| `CoWorldServer` | `[handshake]` | `declined player={} reason={}` | Server terminal result for a declined handshake. |
| `CoWorldClient` | `[handshake]` | `accepted` | Client confirmation of an Accept payload. |
| `CoWorldClient` | `[handshake]` | `declined reason={}` | Client confirmation of a Decline payload. |
| `CoWorldServer` | `[sync]` | `execution files admitted player={}` | The client verified and published the offered execution-file revision. |
| `CoWorldServer` | `[sync]` | `execution files admitted from cache player={}` | The client verified the existing revision without requesting transfers. |
| `CoWorldServer` | `[sync]` | `admission declined player={} reason={}` | The client refused the revision; no bytes were published there. |
| `CoWorldServer` | `[sync]` | `admission unavailable player={} reason={}` | No manifest could be offered: identity, root or artifact problem. |
| `CoWorldServer` | `[sync]` | `admission aborted player={} reason={}` | The transfer stopped fail-closed; nothing is admitted. |
| `CoWorldServer` | `[sync]` | `manifest queue is full player={}` | The manifest worker could not take the new session. |
| `CoWorldServer` | `[sync]` | `read queue saturated; declining the session` | The read worker could not queue another batch, so admission stops. |
| `CoWorldServer` | `[sync]` | `client accepted before the last part went out player={}` | The result is premature and cannot be accepted. |
| `CoWorldServer` | `[sync]` | `result before the session prepared player={}` | No prepared admission can apply the result. |
| `CoWorldClient` | `[sync]` | `repeated Accept for the same session; keeping the current attempt` | An Accept repeat does not replace or restart the attempt. |
| `CoWorldClient` | `[sync]` | `manifest for an unaccepted session; refusing it` | The offered revision is not bound to the accepted session. |
| `CoWorldClient` | `[sync]` | `manifest while an attempt is open; ignoring it` | A second offer cannot replace the attempt. |
| `CoWorldClient` | `[sync]` | `part without an open attempt` | A file part arrived without an active offer. |
| `CoWorldClient` | `[sync]` | `cache usage unavailable, refusing the offer detail={}` | Existing cache usage or usable space could not be established. |
| `CoWorldCommon` | `[adapter]` | `manifest invalid reason={}` | Manifest failed validation; the adapter declines every unit. |
| `CoWorldCommon` | `[adapter]` | `accessor mismatch site={} target={} member={}` | A required accessor target or member is missing or incompatible. |
| `CoWorldCommon` | `[adapter]` | `declined unit={} reason={}` | Terminal adapter decline for a unit, with the fail-closed reason. |

## Debug

| Logger | Tag | Message | Purpose |
|---|---|---|---|
| `CoWorldServer` | `[handshake]` | `hello accepted player={} radius={} schema={}:{} protocol={}` | Hello validation inputs and requested radius. |
| `CoWorldServer` | `[handshake]` | `probe queued player={} sequence={} id={} queued_ns={}` | Keepalive probe queued for sending. |
| `CoWorldServer` | `[handshake]` | `probe written player={} sequence={} id={} delay_ms={}` | Network-thread write and queue-to-write delay. |
| `CoWorldServer` | `[handshake]` | `probe echoed player={} sequence={} id={} echo_ns={}` | Network-thread echo timestamp. |
| `CoWorldServer` | `[handshake]` | `probe rejected player={} sequence={} reason=unexpected sequence` | Echo sequence mismatch. |
| `CoWorldServer` | `[handshake]` | `probe echo without write player={} sequence={} id={}` | Echo observed before its write timestamp. |
| `CoWorldServer` | `[handshake]` | `probe accepted player={} sequence={} id={} rtt_ms={} samples={}/3` | Accepted RTT sample and progress. |
| `CoWorldServer` | `[handshake]` | `decision player={} samples_ms={} median_ms={} max_ping_ms={} result={}` | Final samples, median, cap, and result. |
| `CoWorldServer` | `[handshake]` | `probe deadline expired player={} sequence={} tick={}` | Per-probe timeout. |
| `CoWorldServer` | `[handshake]` | `decline player={} reason={}` | Decline reason on a terminal path. |
| `CoWorldServer` | `[handshake]` | `discarded player={} reason=disconnect` | Connection closed; active and retired probe IDs are cleared. |
| `CoWorldServer` | `[handshake]` | `echo consumed after discard player={} id={}` | Late or duplicate echo canceled instead of reaching vanilla. |
| `CoWorldServer` | `[handshake]` | `echo forwarded to vanilla player={} id={}` | Unknown keepalive ID left to vanilla handling. |
| `CoWorldServer` | `[redstone]` | `band facts verified certified={}` | The startup canary verified the certified set against the running artifact. |
| `CoWorldServer` | `[handover]` | `offer attempt={} dimension={} chunks={} source={} destination={} tick={}` | A transfer attempt was reserved and is being offered to both roles. |
| `CoWorldServer` | `[handover]` | `stop attempt={} tick={}` | Readiness was accepted, eligibility rechecked and the stop sent to the source. |
| `CoWorldServer` | `[handover]` | `final marker attempt={} tick={}` | The source's exact stop was accepted and relayed to the destination. |
| `CoWorldServer` | `[handover]` | `commit attempt={} owner={} generation={} tick={}` | The destination installed the final state and the new owner generation is published. |
| `CoWorldServer` | `[handover]` | `abort attempt={} cancel_stop={} tick={}` | The attempt was retired without a new owner; the old owner keeps authority. |
| `CoWorldServer` | `[handover]` | `abort applied attempt={} tick={}` | The old owner confirmed it fenced the stop and resumed if it had stopped. |
| `CoWorldServer` | `[handover]` | `abort retry attempt={} tick={}` | An abort the old owner has not confirmed was sent again. |
| `CoWorldServer` | `[handover]` | `abort abandoned attempt={} source={}` | The caller established that the source session is gone; retries stop and disconnect recovery owns the fence. |
| `CoWorldServer` | `[handover]` | `refused attempt={} reason={}` | One inbound step was refused, or a delivery failed and aborted that attempt; nothing else changed. |
| `CoWorldCommon` | `[adapter]` | `manifest loaded schema={}:{} entries={}` | Validated manifest identity and entry count at startup. |
| `CoWorldCommon` | `[adapter]` | `accessors active sites={}` | Accessor sites enabled for this run. |
| `CoWorldCommon` | `[adapter]` | `capture start unit={} tick={}` | Capture began for a unit. |
| `CoWorldCommon` | `[adapter]` | `capture end unit={} tick={} blocks={} block_entities={} entities={} block_ticks={} fluid_ticks={} elapsed_us={}` | Capture finished with field counts and elapsed time. |
| `CoWorldCommon` | `[adapter]` | `restore start unit={} tick={}` | Restore began for a unit. |
| `CoWorldCommon` | `[adapter]` | `restore end unit={} tick={} blocks={} block_entities={} entities={} block_ticks={} fluid_ticks={} elapsed_us={}` | Restore finished with field counts and elapsed time. |
| `CoWorldCommon` | `[adapter]` | `boundary block_events={} reschedule={} neighbor_updater_empty={} ticks_consistent={}` | Empty-at-boundary invariants checked for a captured unit. |
| `CoWorldCommon` | `[adapter]` | `manifest entry used kind={} target={}` | A manifest entry was exercised. |
| `CoWorldCommon` | `[adapter]` | `goal coverage miss goal_class={} entity_type={}` | A goal class had neither certified nor shared coverage. |
| `CoWorldCommon` | `[adapter]` | `rng routing tick={} routed={} unscoped={}` | Per-tick RNG partition routing counts. |
| `CoWorldCommon` | `[adapter]` | `native tail capture declined: light publication busy` | A one-shot capture yielded to an active native publication pass without bytes or retry. |

## Warnings and errors (always shown)

| Logger | Tag | Message | Purpose |
|---|---|---|---|
| `CoWorldServer` | `[config]` | `invalid CoWorld server config {}: {}` | Server config could not be read or validated. |
| `CoWorldServer` | `[config]` | `could not write CoWorld server config {}` | Server default config could not be written. |
| `CoWorldServer` | `[redstone]` | `band facts canary drift target={} member={} reason={}` | The certified band-fact set no longer matches the running artifact; every band fact is refused. |
| `CoWorldClient` | `[config]` | `invalid CoWorld client config {}; offloading disabled` | Client config failed closed. |
| `CoWorldClient` | `[config]` | `could not write CoWorld client config {}` | Client default config could not be written. |
| `CoWorldCommon` | `[adapter]` | `native tail capture failed in capture or its callback` | A native capture or its result callback threw unexpectedly. |
