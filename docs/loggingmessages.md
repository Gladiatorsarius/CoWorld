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
| `CoWorldServer` | `[handshake]` | `rejected player={} reason={}` | `require_coworld` refused a login that sent no Hello; no CoWorld client is present. |
| `CoWorldClient` | `[handshake]` | `accepted` | Client confirmation of an Accept payload. |
| `CoWorldClient` | `[handshake]` | `declined reason={}` | Client confirmation of a Decline payload. |
| `CoWorldClient` | `[handshake]` | `hello not sent address={} reason={}` | A multiplayer join did not start the handshake; the reason names the guard that refused it. |
| `CoWorldClient` | `[handshake]` | `hello not sent reason={}` | The same refusal on a join with no server address, so singleplayer stays quiet. |
| `CoWorldClient` | `[handshake]` | `hello dropped reason=play connection replaced` | The play listener was replaced between binding and the Hello, so nothing was sent. |
| `CoWorldClient` | `[handshake]` | `hello failed address={} error={}` | Building or sending Hello threw; the join would otherwise stay silent on both sides. |
| `CoWorldServer` | `[sync]` | `execution files admitted player={}` | The client verified and published the offered execution-file revision. |
| `CoWorldServer` | `[sync]` | `execution files admitted from cache player={}` | The client verified the existing revision without requesting transfers. |
| `CoWorldServer` | `[sync]` | `admission declined player={} reason={}` | The client refused the revision; no bytes were published there. |
| `CoWorldServer` | `[sync]` | `admission unavailable player={} reason={}` | No manifest could be offered: identity, root or artifact problem. |
| `CoWorldServer` | `[sync]` | `selected roots the installation does not have {}` | The installation has no `config/`, `versions/` or `libraries/` folder; those roots are skipped, not fatal. |
| `CoWorldServer` | `[ownership]` | `no client can be admitted reason=missing mods root {}; offloading stays off until it exists` | The installation has no `mods/` folder, so no mod set can be described and every session is declined. |
| `CoWorldServer` | `[sync]` | `admission aborted player={} reason={}` | The transfer stopped fail-closed; nothing is admitted. |
| `CoWorldServer` | `[sync]` | `manifest queue is full player={}` | The manifest worker could not take the new session. |
| `CoWorldServer` | `[sync]` | `read queue saturated; declining the session` | The read worker could not queue another batch, so admission stops. |
| `CoWorldServer` | `[sync]` | `declared cache not reusable player={} reason={}` | The client's declared revision is not the one this server would send; the ordinary manifest follows. |
| `CoWorldServer` | `[sync]` | `client accepted before the last part went out player={}` | The result is premature and cannot be accepted. |
| `CoWorldServer` | `[sync]` | `result before the session prepared player={}` | No prepared admission can apply the result. |
| `CoWorldClient` | `[sync]` | `repeated Accept for the same session; keeping the current attempt` | An Accept repeat does not replace or restart the attempt. |
| `CoWorldClient` | `[sync]` | `manifest for an unaccepted session; refusing it` | The offered revision is not bound to the accepted session. |
| `CoWorldClient` | `[sync]` | `manifest while an attempt is open; ignoring it` | A second offer cannot replace the attempt. |
| `CoWorldClient` | `[sync]` | `part without an open attempt` | A file part arrived without an active offer. |
| `CoWorldClient` | `[sync]` | `cache usage unavailable, refusing the offer detail={}` | Existing cache usage or usable space could not be established. |
| `CoWorldClient` | `[subserver]` | `link established port={}` | The client's loopback link to its sub-server process is up. |
| `CoWorldClient` | `[subserver]` | `handing back and shutting down` | Clean hand-back started; the child is stopped and the cache kept. |
| `CoWorldClient` | `[subserver]` | `handing back after a failure` | Hand-back started after a sub-server failure, so the log keeps the failure and the shutdown apart. |
| `CoWorldServer` | `[subserver]` | `link accepted` | The child accepted the link from the client that launched it. |
| `CoWorldServer` | `[subserver]` | `rejected player={}` | A player login was refused; a sub-server accepts none. |
| `CoWorldServer` | `[subserver]` | `stops captured count={}` | How many stops were frozen at this tail: its members' completed ticks and the bookkeeping their lanes held are taken once, and the lanes are dropped here, so the reply cannot report an action this child goes on to apply. |
| `CoWorldServer` | `[subserver]` | `units released count={}` | How many units a commit took away were dropped at this tail. The release is queued by the link reader and applied here, because the state it drops - lanes, boundaries, random partitions, the driver's track - belongs to the server thread. |
| `CoWorldServer` | `[subserver]` | `stop repeated attempt={}` | A retransmitted stop named an attempt already captured, so the capture in hand is the one that will be answered and no second stop tick is selected. |
| `CoWorldServer` | `[subserver]` | `stop reply refused attempt={} unit={} reason={}` | No final state was sent for a frozen stop, and why: a member with no completed boundary, a frontier that is not one tick past the stop, no completed tick after the stop for a member, or bookkeeping that does not fit the frame. The attempt leaves the book and its lanes are put back, and nothing retries the reply, so this is a warning rather than a debug line. |
| `CoWorldServer` | `[subserver]` | `stop lanes restored unit={} members={}` | A stop froze a unit's lanes and the unit stayed this child's - the attempt was aborted, or the reply could not be sent - so the lanes are back and the unit applies its outside inputs again. |
| `CoWorldServer` | `[subserver]` | `snapshot anchor refused chunk={} tick={} version={}` | An installed snapshot's boundary would not move the chunk forward, so the boundary keeps its older number and every stop reply for that chunk will refuse; the install itself still happened. |
| `CoWorldServer` | `[subserver]` | `stops answered count={}` | How many frozen stops were answered at this tail. |
| `CoWorldServer` | `[subserver]` | `stop dropped attempt={} reason=not this child's attempt` | `SubServerOwnership.stopped` refused the attempt: the same attempt id already named a different unit. The ownership does not check offers, so this line does not mean the offer was missing - a stop whose unit is not offered at all is admitted here and refused later by the capture, which reports it as a refused reply. |
| `CoWorldServer` | `[subserver]` | `stop dropped attempt={} reason=book full` | The stop book already holds its maximum of attempts, each holding a window and a frozen lane, so this one is refused rather than held. |
| `CoWorldServer` | `[subserver]` | `stop reported attempt={} unit={}` | The final marker for one stopped unit went to the real server. |
| `CoWorldClient` | `[subserver]` | `world bootstrap installed entries={} bytes={}` | The staged world copy was installed into the child's level directory before the process started. |
| `CoWorldClient` | `[subserver]` | `no integrated save to stage; the child generates its own world` | The join has no integrated save to copy, so the child starts on a world it generates; nothing of that world is ever treated as synced data. |
| `CoWorldClient` | `[rejoin]` | `no cached chunks asked for reason=child runs a generated world` | The child was launched without a staged copy of this world, so its chunks are not this world's and none are asked about or declared. |
| `CoWorldServer` | `[subserver]` | `input delivery result={}` | One outside input arrived on the link and what the owning lane did with it: accepted, duplicate, conflict, wrong scope, malformed, retired, frozen, unowned or not a delivery. A frozen chunk's lane waits for the stop attempt to be answered. |
| `CoWorldServer` | `[subserver]` | `link write failed reason={}` | A watermark frame could not be written to the real server; the reader reports the link ending. |
| `CoWorldServer` | `[subserver]` | `stopping reason={}` | The child is exiting and why. |
| `CoWorldServer` | `[entity]` | `group abandoned dimension={} lead={} reason={}` | A group was refused on its last allowed attempt and is left where it is; the reason names why it could not travel, and no more state is captured for it until the group or its destination changes. |
| `CoWorldServer` | `[entity]` | `reconcile failed dimension={} reason={}` | One tick's entity reconcile threw for a level, so that level was not reconciled this tick; the next tick retries it. Said at normal level at most once every 30 seconds per level, because one entity that cannot be described stops the whole level and would otherwise be invisible. |
| `CoWorldCommon` | `[adapter]` | `manifest invalid reason={}` | Manifest failed validation; the adapter declines every unit. |
| `CoWorldCommon` | `[adapter]` | `accessor mismatch site={} target={} member={}` | A required accessor target or member is missing or incompatible. |
| `CoWorldCommon` | `[adapter]` | `declined unit={} reason={}` | Terminal adapter decline for a unit, with the fail-closed reason. |

| `CoWorldCommon` | `[install]` | `section refused chunk={} section=terrain reason={}` | A snapshot's terrain rows were refused at the paused install tail; the chunk keeps what it had and the install reports `REFUSED_TERRAIN`. |
| `CoWorldCommon` | `[install]` | `section refused chunk={} section=metadata reason={}` | The metadata section was refused at the paused install tail, so the install stops before entities and reports `REFUSED_METADATA`. |
| `CoWorldCommon` | `[install]` | `section refused chunk={} section=scheduled reason={}` | The scheduled-tick queues were refused at the paused install tail, so the install reports `REFUSED_SCHEDULED`. |
| `CoWorldCommon` | `[install]` | `section refused chunk={} section=block-events reason={}` | The boundary block-event queue was refused at the paused install tail, so the install reports `REFUSED_BLOCK_EVENTS`: terrain, metadata and schedules are already the snapshot's, the block events are not, and the chunk is left neither its old state nor the snapshot's. |
| `CoWorldCommon` | `[install]` | `section failed chunk={} section=block-events reason={}` | Replacing the boundary block-event queue threw for a reason other than the snapshot's own rows being refused, so the install reports `REFUSED_BLOCK_EVENTS`: terrain, metadata and schedules are the snapshot's, and whether the queue ended up the snapshot's, the old one or between them is not known here - which is why the caller keeps the chunk paused. |
| `CoWorldCommon` | `[install]` | `section refused chunk={} section=light reason={}` | Restoring the light threw at the paused install tail, so the install reports `REFUSED_LIGHT`. |
| `CoWorldCommon` | `[install]` | `section refused chunk={} section=entities reason={}` | The entity restore threw at the paused install tail, so the install reports `REFUSED_ENTITIES`. |
| `CoWorldCommon` | `[install]` | `entities refused chunk={} reason={} detail={}` | The entity restore reported a refusal outcome, with the outcome and the detail it carried. |
| `CoWorldCommon` | `[install]` | `entities refused chunk={} detail={}` | The chunk's recaptured entity list is not the snapshot's, at the one tail where the two can be compared; the differing entities are named. |
| `CoWorldCommon` | `[install]` | `entities refused chunk={} reason={}` | Comparing the recaptured entities with the snapshot threw, so the install reports `REFUSED_ENTITIES`. |
| `CoWorldCommon` | `[install]` | `light refused chunk={} reason={}` | The light the engine published is not the snapshot's, and waiting for a later tail cannot change that. |
| `CoWorldCommon` | `[install]` | `recapture differs chunk={} fields={} sub_tick expected={} captured={}` | The recapture at the verification tail disagrees with the snapshot: which fields differ, and the expected and captured sub-tick counts. |
| `CoWorldCommon` | `[install]` | `light requeue refused chunk={} reason={}` | The deferred verification found the published light different from the snapshot's and re-queuing the snapshot's rows threw, so the install reports `REFUSED_LIGHT` instead of waiting for another tail. |
| `CoWorldCommon` | `[install]` | `light refused chunk={} reason={} requeues={}` | The published light still differs after the bounded re-queues, so the difference is the destination's own and the install reports `REFUSED_LIGHT`. |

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
| `CoWorldServer` | `[handshake]` | `required client missing player={} deadline_tick={} tick={}` | The Hello window closed with no Hello while `require_coworld` is on, with the deadline that fired. |
| `CoWorldServer` | `[handshake]` | `discarded player={} reason=disconnect` | Connection closed; active and retired probe IDs are cleared. |
| `CoWorldServer` | `[handshake]` | `echo consumed after discard player={} id={}` | Late or duplicate echo canceled instead of reaching vanilla. |
| `CoWorldServer` | `[handshake]` | `echo forwarded to vanilla player={} id={}` | Unknown keepalive ID left to vanilla handling. |
| `CoWorldServer` | `[simdistance]` | `accepted player={} distance={} radius={} sequence={}` | An accepted post-Accept distance change with the recomputed requested radius. |
| `CoWorldServer` | `[simdistance]` | `ignored player={} reason={} distance={} sequence={}` | A distance update refused for its session, sequence or range; nothing changed. |
| `CoWorldServer` | `[simdistance]` | `ignored player={} reason=malformed` | An unreadable distance update was dropped without changing the session. |
| `CoWorldServer` | `[simdistance]` | `ignored player={} reason=wrong session sequence={}` | A distance update for a session other than the active one was dropped. |
| `CoWorldServer` | `[ping]` | `probe sent player={} id={} tick={}` | A post-Accept ping sample probe was sent. |
| `CoWorldServer` | `[ping]` | `sample player={} rtt_ms={} ticks_above={}/{}` | A completed post-Accept RTT sample and the counter it produced. |
| `CoWorldServer` | `[ping]` | `sample timed out player={} id={}` | The probe was never echoed; the sample is dropped instead of guessed. |
| `CoWorldServer` | `[ping]` | `probe echo without write player={} id={}` | An echo arrived before its write timestamp; no sample. |
| `CoWorldServer` | `[ping]` | `hand-back requested player={} rtt_ms={} ticks_above={} threshold={}` | Sustained high ping reached the threshold and the hand-back request was raised. |
| `CoWorldServer` | `[redstone]` | `band facts verified certified={}` | The startup canary verified the certified set against the running artifact. |
| `CoWorldServer` | `[redstone]` | `band rules incomplete coverage={} missing={}` | The dependency rule registry does not cover every family this mod set needs, so every boundary of that dimension stays server-owned. |
| `CoWorldServer` | `[redstone]` | `rule registry game={} mods={} rule_version={} coverage={} entries={} elapsed_us={}` | The server's one dependency-rule registry was built from the rule set and the execution manifest's mod-set identity, with the time the mods root took to hash. |
| `CoWorldServer` | `[redstone]` | `bands captured count={} refused={} queued={} elapsed_us={}` | One tick's border capture pass, with the bands it captured, the ones it could not, and what is still queued. |
| `CoWorldServer` | `[redstone]` | `band capture refused dimension={} boundary={} chunk={}` | A boundary side could not be read at the completed tail; nothing is published for it. |
| `CoWorldServer` | `[redstone]` | `band evaluated dimension={} boundary={} status={}` | A boundary's status changed after a capture, with the dependency-rule verdict for it. |
| `CoWorldServer` | `[sync]` | `chunk snapshot chain ready` | The server built its one chunk snapshot chain and installed the change marks it watches with. |
| `CoWorldServer` | `[sync]` | `chunk snapshot queued session={} dimension={} chunk={},{} tick={} version={}` | One session's snapshot was queued for its paced part send, with the boundary it names. |
| `CoWorldServer` | `[sync]` | `chunk snapshot not queued session={}` | The snapshot could not be queued for that session: no connection, no live snapshot session, or a limit that cannot pay for one part. |
| `CoWorldServer` | `[sync]` | `chunk snapshot dropped session={} reason=no connection` | A snapshot was ready for a session whose player is no longer connected; nothing was sent. |
| `CoWorldServer` | `[sync]` | `chunk snapshots failed reason={}` | One tick's snapshot pass threw; the tick continues and the next one retries. |
| `CoWorldServer` | `[sync]` | `no world manifest offered player={} peer_protocol={}` | The peer announced a wire version below the one that carries the world transfer (V3, the version this build announces), so it is offered no manifest and stages nothing. |
| `CoWorldServer` | `[sync]` | `world have-list ignored session={} reason=unknown revision` | A client's have-list named a revision this session was not sent, so no parts are planned from a world the server has moved past. |
| `CoWorldServer` | `[sync]` | `world have-list ignored session={} reason=answered too recently` | A client repeated its have-list inside the answer interval, so it is refused rather than reading and sending part of the save on the server thread again. |
| `CoWorldServer` | `[sync]` | `world parts sent session={} held={} parts={} bytes={} remaining={}` | One answer to a have-list: how many entries the client's answer named, how many parts and bytes this answer carried, and how many parts the next answer still owes. |
| `CoWorldClient` | `[sync]` | `world manifest offered revision={} held={} of {}` | The offered world revision, how many of its entries this client already holds, and how many it has. |
| `CoWorldClient` | `[sync]` | `world part ignored entry={} status={}` | A world part was not written: it named another revision, or the transfer it belongs to is no longer receiving because it was refused or already installed, which the status names. |
| `CoWorldClient` | `[sync]` | `world transfer complete revision={}` | Every entry of the offered revision is here, by arrival or by reuse, so the install may run. |
| `CoWorldClient` | `[sync]` | `world transfer asked again revision={} held={} of {}` | The client repeated its have-list for a transfer that is still owed parts, with what it holds now, so the answer resumes it. |
| `CoWorldClient` | `[sync]` | `world transfer ask failed reason={}` | The repeated have-list could not be sent; the next retry asks again. |
| `CoWorldClient` | `[subserver]` | `world transfer installed into the child level directory replaced={}` | The world the real server sent is in the level directory the child will run, so the launch may go ahead on it. `replaced` says the directory held nothing of this revision and the whole world replaced it instead of completing it. |
| `CoWorldServer` | `[ownership]` | `spine ready max_set_chunks={} release_distance={} offer_timeout_ticks={}` | The real server built its one ownership ledger, claim arbiter and TPS guard from the server config. |
| `CoWorldServer` | `[ownership]` | `attempts expired count={}` | Expired handover attempts were retired on this tick; applying the abort to a peer belongs to the transport. |
| `CoWorldServer` | `[ownership]` | `session bound player={} session={}` | A player's accepted session became their owner; a later bind replaces it, so a rejoin gets a new owner. |
| `CoWorldServer` | `[ownership]` | `session unbound player={} session={}` | A player left; the owner they had is reported so a later hand-back can act on it. |
| `CoWorldServer` | `[playerborder]` | `standby player={} previous={} destination={} horizon_ticks={}` | A predicted crossing at or within the configured horizon changed the player's warm standby: the destination that replaced it, and the horizon it was predicted over. |
| `CoWorldServer` | `[playerborder]` | `standby cancelled player={} previous={}` | A standby was cancelled without changing authority, because the player turned away or a teleport ended the prediction. |
| `CoWorldServer` | `[playerborder]` | `crossing player={} from={} to={} generation={} tick={} teleport={}` | A player's authoritative chunk changed hands: the source and destination simulator, the destination generation, the completed tick that produced the position, and whether a teleport rather than a walk crossed it. The transfer it names is owed until a player-state transfer installs it. |
| `CoWorldServer` | `[playerborder]` | `authority follows ledger player={} from={} to={} reason={}` | The authority view took the ledger's committed owner again because the transfer it recorded cannot be installed yet; the reason names the crossing or the uninstalled ticket. |
| `CoWorldServer` | `[playerborder]` | `state did not reach the child player={} session={} why={}` | A state that was read could not be sent down: the freeze is lifted, the player keeps publishing from here, and the reason is named. The crossing is not retried - the player is back where they were before it. |
| `CoWorldServer` | `[playerborder]` | `crossing refused, player frozen for another child player={} held_by={} asked_for={}` | A player frozen for one child crossed into another child's unit. The child that holds them keeps them - it has the only copy of their state - so the crossing changes nothing and no state is read. |
| `CoWorldServer` | `[playerborder]` | `crossing refused, child already holds a player player={} session={}` | A player crossed into a child that is already simulating someone else. A child holds one player, so the crossing changes nothing and the player keeps publishing from here. |
| `CoWorldServer` | `[playerborder]` | `crossing moves nothing player={} crossing={}` | A crossing was handed on but named no unit to move the player between - the position is not covered by any unit on either side, or it did not leave the unit it was in. Nothing was frozen and no state went down. |
| `CoWorldServer` | `[playerborder]` | `release for a lifted freeze failed player={} session={} reason={} why={}` | Telling a child to stop publishing a player threw on that player's connection. The lift still happened and the other players in the same session are still reported; the child in question is left to its own deadline. |
| `CoWorldServer` | `[playerborder]` | `second freeze refused player={} held_by={} asked_for={}` | A player already frozen for one child was asked to freeze for another: the first child holds the only copy of their state, so the crossing is refused and the player stays with the child that holds them. |
| `CoWorldServer` | `[playerborder]` | `freezes lifted for a session session={} lifted={} reason={}` | A child session ended or was reclaimed while it still held frozen players: the session, how many players were lifted, and why. This is the only record a reclaim or a disconnect lift leaves, because the per-player line is written by the single lift path and these do not go through it. |
| `CoWorldServer` | `[playerborder]` | `freezes reclaimed lifted={} reason={}` | Every freeze was dropped at once - a shutdown, or a failure that left nobody to lift them one by one: how many were dropped and why. |
| `CoWorldServer` | `[playerborder]` | `freeze lifted player={} session={} reason={}` | A freeze ended, with why: `returned` the player came home, `child_gone` the child went away, `timeout` the crossing's deadline passed, `disconnected` the player's connection ended, `died` they died while frozen and respawned, `left_dimension` they came back through the end portal while frozen, or `reclaimed` the session was dropped because the state it carried was lost. A reclaim unfreezes the player without their state coming back, so this line is the only record that it happened. |
| `CoWorldServer` | `[playerborder]` | `returned state player={} result={} unfrozen={}` | A state arrived back from the child that was publishing the player: the install's result and whether that lifted the freeze. A refusal is logged with its own result, so a state this server never sent reads as a refusal rather than as a stale one. |
| `CoWorldServer` | `[playerborder]` | `returned state could not be applied player={} why={}` | A returned state could not be read or installed: the freeze stays and the deadline is what recovers the player, because a throw here would come out of a packet handler. |
| `CoWorldServer` | `[playerborder]` | `release did not reach the child player={} session={} why={}` | Telling a child to stop publishing a player threw on that player's connection - usual during a disconnect or a shutdown. The freeze was lifted anyway and the child is left to its own deadline. |
| `CoWorldServer` | `[playerborder]` | `returned state for another player dropped player={} from={}` | A returned state named a different player than the connection it arrived on, so nothing was read and nothing installed. |
| `CoWorldServer` | `[playerborder]` | `position dropped player={} reason={}` | A position frame from a child was refused before it moved anybody: the player it named and the reason the relay refused it. |
| `CoWorldServer` | `[playerborder]` | `position for another player dropped player={} from={}` | A position frame named a different player than the connection it arrived on, so it was dropped. |
| `CoWorldServer` | `[rejoin]` | `declared hashes session={} dimension={} declared={} kept={}` | A session declared the chunks it already holds: how many it named and how many the exchange kept for comparison. |
| `CoWorldServer` | `[rejoin]` | `declared hashes refused session={} held={} declared={}` | A declaration was dropped whole because the session already holds as many declared chunks as it may. |
| `CoWorldServer` | `[rejoin]` | `answered session={} chunk={},{} decision={} bytes={}` | One capture was settled against a declared hash and the client was told the outcome, so it knows whether its copy stands. |
| `CoWorldServer` | `[rejoin]` | `answer not sent session={} chunk={},{} reason=budget` | The decision stands but the answer could not be afforded this tick; a replaced chunk still arrives as its snapshot. |
| `CoWorldServer` | `[rejoin]` | `child hash refused chunk={},{} reason=held` | A child was asked about a chunk it cannot take on because it already holds as many as it may. |
| `CoWorldServer` | `[rejoin]` | `child hash gave up chunk={},{} reason=unprobed` | A child never learned whether the chunk exists, so the chunk is left out of the answer rather than loaded on a guess. |
| `CoWorldServer` | `[rejoin]` | `child hash released chunk={},{} reason=timeout` | A held chunk was not produced within the hold window and its hold ended, so the chunk is left out of the answer. |
| `CoWorldServer` | `[rejoin]` | `child hash question dimension={} asked={} held={}` | A child took a client's rejoin question: what it was asked for and how much of it it can answer. |
| `CoWorldServer` | `[rejoin]` | `child hash answered dimension={} chunks={}` | A child sent one dimension's answer: how many chunks it could still produce for the client. |
| `CoWorldServer` | `[rejoin]` | `child hash unreadable chunk={},{} reason={}` | A child could not read its own region file for a chunk, so the chunk is left out rather than assumed present. |
| `CoWorldServer` | `[rejoin]` | `child hash capture refused chunk={},{} reason={}` | A held chunk could not be captured at the tail, so the hold continues until its timeout and the chunk is left out. |
| `CoWorldServer` | `[rejoin]` | `child hash capture refused chunk={},{} reason=size` | A held chunk's capture was larger than the canonical limits allow, so it is left out of the answer. |
| `CoWorldClient` | `[rejoin]` | `asked child for cached chunks messages={} radius={}` | The client asked its own child which cached chunks it can still produce, and how wide the area was. |
| `CoWorldClient` | `[rejoin]` | `child answered cached chunks dimension={} chunks={}` | The child answered for one dimension: how many chunks it can still produce for this client. |
| `CoWorldServer` | `[handover]` | `offer attempt={} dimension={} chunks={} source={} destination={} tick={}` | A transfer attempt was reserved and is being offered to both roles. |
| `CoWorldServer` | `[handover]` | `stop attempt={} tick={}` | Readiness was accepted, eligibility rechecked and the stop sent to the source. |
| `CoWorldServer` | `[handover]` | `final marker attempt={} tick={}` | The source's exact stop was accepted and relayed to the destination. |
| `CoWorldServer` | `[handover]` | `commit attempt={} owner={} generation={} tick={}` | The destination installed the final state and the new owner generation is published. |
| `CoWorldServer` | `[handover]` | `abort attempt={} cancel_stop={} tick={}` | The attempt was retired without a new owner; the old owner keeps authority. |
| `CoWorldServer` | `[handover]` | `abort applied attempt={} tick={}` | The old owner confirmed it fenced the stop and resumed if it had stopped. |
| `CoWorldServer` | `[handover]` | `abort retry attempt={} tick={}` | An abort the old owner has not confirmed was sent again. |
| `CoWorldServer` | `[handover]` | `abort abandoned attempt={} source={}` | The caller established that the source session is gone; retries stop and disconnect recovery owns the fence. |
| `CoWorldServer` | `[handover]` | `shadow started attempt={} members={} compared={} until={}` | Optional verification: a commit this server sourced started a shadow, with how many members it has, how many of them the server could hash as its baseline, and the tick it stops being verified at. |
| `CoWorldServer` | `[handover]` | `shadow matched attempt={} compared={}` | Every member the server could hash agreed with the state the commit installed, and how many of them were compared. |
| `CoWorldServer` | `[handover]` | `shadow mismatch detected, recovery not live attempt={} member={} boundary={}` | A member differed at the compared boundary. Detection only: the recovery that installs the former owner's state is not wired, so nothing moves and this is a warning. |
| `CoWorldServer` | `[handover]` | `shadow report refused attempt={} reporter={}` | A report arrived for an attempt with no live shadow, from a role the shadow does not name, or covering a different set of members. The shadow is kept, so a damaged message cannot spend the comparison. |
| `CoWorldServer` | `[handover]` | `shadow compared nothing attempt={}` | The report covered the unit but the server could hash no member of it, so nothing was compared and this is not a match. |
| `CoWorldServer` | `[handover]` | `shadow expired attempt={}` | The verification window passed without an answer; nothing was compared. |
| `CoWorldServer` | `[handover]` | `commit listener failed attempt={} reason={}` | A listener on the commit hook threw; the commit itself was announced as usual. |
| `CoWorldServer` | `[handover]` | `shadow request dropped attempt={} tick={}` | The destination could not answer a shadow request: its boundary had passed, or a member could not be captured. |
| `CoWorldServer` | `[handover]` | `shadow answered attempt={} members={}` | The destination answered a shadow request with one digest per member. |
| `CoWorldServer` | `[handover]` | `hand-back started session={} attempts={} skipped={} remaining={} tick={}` | A trigger's request was drained: the attempts this tick began for that session, the chunks it could not turn into an attempt, and how many of its units are still to begin on a later tick. |
| `CoWorldServer` | `[handover]` | `refused attempt={} reason={}` | One inbound step was refused, or a delivery failed and aborted that attempt; nothing else changed. |
| `CoWorldCommon` | `[adapter]` | `manifest loaded schema={}:{} entries={}` | Validated manifest identity and entry count at startup. |
| `CoWorldCommon` | `[adapter]` | `accessors active sites={}` | Accessor sites enabled for this run. |
| `CoWorldCommon` | `[adapter]` | `capture start unit={} tick={}` | Capture began for a unit. |
| `CoWorldCommon` | `[adapter]` | `capture end unit={} tick={} blocks={} block_entities={} entities={} block_ticks={} fluid_ticks={} elapsed_us={}` | Capture finished with field counts and elapsed time. |
| `CoWorldCommon` | `[adapter]` | `restore start unit={} tick={}` | Restore began for a unit. |
| `CoWorldCommon` | `[adapter]` | `restore end unit={} tick={} blocks={} block_entities={} entities={} block_ticks={} fluid_ticks={} elapsed_us={}` | Restore finished with field counts and elapsed time. |
| `CoWorldCommon` | `[adapter]` | `manifest entry used kind={} target={}` | A manifest entry was exercised. |
| `CoWorldCommon` | `[adapter]` | `goal coverage miss goal_class={} entity_type={}` | A goal class had neither certified nor shared coverage. |
| `CoWorldCommon` | `[adapter]` | `rng routing tick={} routed={} unscoped={}` | Per-tick RNG partition routing counts. |
| `CoWorldCommon` | `[adapter]` | `native tail capture declined: light publication busy` | A one-shot capture yielded to an active native publication pass without bytes or retry. |
| `CoWorldCommon` | `[adapter]` | `native tail capture declined: neighbor updates pending stack={} addedThisLayer={} count={}` | The one-shot capture declined this unit because the level's neighbor-update queue was not empty at the completed boundary, with what the read saw. The request is consumed either way, so the caller re-arms for another try. |
| `CoWorldClient` | `[cache]` | `evicted bytes={} directories={} credited={}` | The cache worker freed room for an offered revision. |
| `CoWorldClient` | `[cache]` | `recorded revision={} entries={}` | An accepted revision's compatibility record was written for the next join. |
| `CoWorldClient` | `[cache]` | `cached revision not declared reason={}` | The record no longer matches its files, so the join will sync in full. |
| `CoWorldClient` | `[handover]` | `no child to relay to` | A handover message arrived from the real server while this client runs no child; it is dropped, not queued. |
| `CoWorldClient` | `[handover]` | `relay to the child failed reason={}` | The loopback link refused the frame; the real server's attempt times out on its own. |
| `CoWorldServer` | `[deltasync]` | `cycle without a committed unit session={} sequence={}` | A cycle arrived from a session that owns nothing; there is no frontier it could continue. |
| `CoWorldServer` | `[deltasync]` | `cycle session={} sequence={} admission={} install={} refused={}` | What one reported cycle was admitted as, what its install decided, and which step refused it. |
| `CoWorldServer` | `[deltasync]` | `player action not forwarded chunk={},{} decision={}` | A player action wrote a block in a chunk that has an owner, but the input path did not forward it, so the real server applied it itself. |
| `CoWorldServer` | `[deltasync]` | `input forwarded session={} chunk={},{} sequence={} bytes={}` | An action on an owned chunk went to that chunk's owner as its sequenced delivery. |
| `CoWorldServer` | `[deltasync]` | `input drop confirmed player={} pos={},{},{}` | A break the real server forwarded was confirmed by the owner's cycle, so the drop the player was owed was produced from the confirmed state. |
| `CoWorldServer` | `[deltasync]` | `input resent session={} chunk={},{} sequence={} bytes={}` | An action the owner had not acknowledged went out again, with the sequence and cause it was first given. |
| `CoWorldServer` | `[deltasync]` | `prediction reverted player={} dimension={} position={}` | A prediction this server gave up on was corrected at that position with the real server's own block state. |
| `CoWorldServer` | `[deltasync]` | `input not sent session={} bytes={} reason=budget` | The owner's transfer budget could not pay for the delivery, so it was not sent. |
| `CoWorldServer` | `[deltasync]` | `watermark session={} chunk={},{},{} sequence={} accepted={}` | An owner acknowledged the last input sequence it applied on one target, and whether the real server took it. |
| `CoWorldServer` | `[deltasync]` | `relay session={} chunks={} bytes={}` | An installed cycle went to another session whose view holds a chunk it changed. |
| `CoWorldServer` | `[deltasync]` | `relay not sent session={} bytes={} reason=budget` | The receiving session's transfer budget could not pay for the relayed cycle, so it was not sent. |
| `CoWorldClient` | `[deltasync]` | `relayed cycle applied={} dropped={}` | A relayed cycle from another owner was applied to this client's level copy, with the records it had to drop. |
| `CoWorldClient` | `[deltasync]` | `child cycle dropped reason={}` | A frame the child sent as a completed cycle did not decode as one; it was dropped and the real server simply does not get that heartbeat. |
| `CoWorldClient` | `[handover]` | `relay from the child failed reason={}` | A frame from the child did not decode and was dropped without taking the link down. |
| `CoWorldClient` | `[subserver]` | `{child line}` | One stdout or stderr line of the child process. |
| `CoWorldClient` | `[subserver]` | `child exited` | The child process ended. |
| `CoWorldClient` | `[subserver]` | `child exited before its link was ready code={}` | The child died before announcing its port; the launch fails with that exit code. |
| `CoWorldClient` | `[subserver]` | `child still running after a forced kill` | Even a forced kill did not end the child. |
| `CoWorldClient` | `[subserver]` | `dropped {} child lines` | The bounded pump lost lines rather than stalling a chatty child. |
| `CoWorldClient` | `[subserver]` | `output closed: {}` | One child output stream ended; the pump stops reading it. |
| `CoWorldClient` | `[subserver]` | `revision pin not released: {}` | Releasing the revision retention pin failed: during shutdown, or where the host closes a lifecycle because it refuses a launch. |
| `CoWorldClient` | `[subserver]` | `launch timed out after {} ms` | The child never announced its link port within the start timeout. |
| `CoWorldClient` | `[subserver]` | `failed reason={}` | The sub-server failed; the client keeps running and the real server reclaims. |
| `CoWorldClient` | `[subserver]` | `inbound frame bytes={}` | One frame arrived on the client's link to the child. |
| `CoWorldServer` | `[subserver]` | `role started radius_cap={}` | The child took the sub-server role with this ownership radius cap. |
| `CoWorldServer` | `[subserver]` | `link listening port={}` | The loopback link socket is bound and announced. |
| `CoWorldServer` | `[subserver]` | `snapshot received chunk={} version={} bytes={}` | One chunk snapshot arrived for this child: its coordinates, the version the boundary carries and the canonical byte count. It waits for the next paused tail. |
| `CoWorldServer` | `[subserver]` | `snapshot dropped reason={}` | A snapshot frame did not decode; it is dropped and the child keeps running. |
| `CoWorldClient` | `[subserver]` | `no child to send a frame to` | A frame arrived from the real server while this client runs no child; it is dropped rather than queued. |
| `CoWorldClient` | `[subserver]` | `frame to the child failed reason={}` | The loopback link refused a frame; the child asks for it again with a fresh attempt. |
| `CoWorldServer` | `[subserver]` | `session accepted session={}` | The client told the child which session the real server accepted, so a commit can be attributed to this child rather than to the other sub-server of a sub-to-sub handover. |
| `CoWorldServer` | `[subserver]` | `frame dropped bytes={} reason={}` | A frame the client relayed did not decode as a handover message; it is dropped and the link stays up. |
| `CoWorldServer` | `[subserver]` | `stop attempt={} unit={}` | The real server asked this child to stop this unit for an attempt; the unit is remembered for its commit and nothing is loaded yet. |
| `CoWorldServer` | `[subserver]` | `commit attempt={} generation={} owned={}` | The real server committed an attempt this child was stopped for; the unit is owned at that generation and its chunks are retained, or handed back if the commit names the real server. |
| `CoWorldServer` | `[subserver]` | `abort attempt={}` | The attempt ended without a commit; the child owns nothing from it. |
| `CoWorldServer` | `[subserver]` | `offer attempt={} held={}` | The real server offered this child a unit to prepare before its commit; held is false when the offer names another session or the attempt is already known or retired. |
| `CoWorldServer` | `[subserver]` | `snapshot refused chunk={} reason={}` | A relayed snapshot was not installed and why: another session, the intake is full, not authorized at this generation, or the install's own outcome. |
| `CoWorldServer` | `[subserver]` | `snapshot installed chunk={} tick={} version={} generation={}` | A relayed snapshot was installed into this child's chunk; tick is the child level's own completed tick the chunk continues from. |
| `CoWorldServer` | `[subserver]` | `cycle sent sequence={} histories={} records={}` | One completed cycle went to the link for the client to relay: its sequence, how many logical histories its frontier names and how many changed records it carries. |
| `CoWorldServer` | `[subserver]` | `chunk tracking refused chunk={} reason={}` | An installed chunk is not produced: the level is not loaded, or the baseline the producer captured did not verify. |
| `CoWorldServer` | `[subserver]` | `handover step ignored kind={}` | A handover message this child has no use for arrived; it changed nothing. |

| `CoWorldServer` | `[ownership]` | `offer held back by a child failure offer={} session={} failures={} unit={}` | A won claim was not offered to a destination whose child recently failed; the cooldown count and the unit are named, so a failing chunk cannot loop. |
| `CoWorldServer` | `[disconnect]` | `offers held back session={} failures={} until={}` | A session's child failed, so it takes no new offers until the named tick; the failure count it carries is named with it. |
| `CoWorldServer` | `[disconnect]` | `session timed out session={} reclaimed={} kept={}` | A session's completed-cycle liveness timer expired: how many chunks went back to the real server and how many a live attempt still fenced. |
| `CoWorldServer` | `[subserver]` | `snapshot pending verification chunk={} tick={}` | The install is correct so far but the engine has not published the light it queued yet, so the chunk waits at the given snapshot tick. |
| `CoWorldServer` | `[subserver]` | `snapshot verified chunk={} tick={} version={}` | The install verified at the given tail, and the chunk's version anchor was published with the completed tick and version. |
| `CoWorldServer` | `[subserver]` | `snapshot install threw chunk={} reason={}` | The install seam threw instead of returning an outcome, so the attempt is reported failed and the chunk is released to the real server with the rest of the cycle; the snapshots behind it still install. Distinct from `snapshot install failed`, which is the one-slot installer's own catch at warn level. |
| `CoWorldClient` | `[rejoin]` | `declared cached chunks count={} radius={} view={}` | The client declared its cached chunks for this join: how many it sent, the radius it covered and its view radius. |
| `CoWorldClient` | `[subserver]` | `snapshot part for another session refused` | A snapshot part named a session this client does not serve, so it was dropped instead of relayed. |
| `CoWorldClient` | `[subserver]` | `snapshot part refused reason={}` | The snapshot reassembler refused a part and names why. |
| `CoWorldServer` | `[entity]` | `group sent dimension={} lead={} members={} tick={} attempt={}` | A group's lead crossed to another owner: the whole group's complete state was handed to that owner's connection, and every member is held until the install is reported. |
| `CoWorldServer` | `[entity]` | `group not sent dimension={} lead={} reason=incomplete` | The source no longer holds every member, so the group cannot travel whole; it is planned again at the next completed tick. |
| `CoWorldServer` | `[entity]` | `group not sent dimension={} lead={} reason=no connection` | The destination owner has no live connection, or the send itself threw because the connection was closing, so nothing was sent and the group stays where it is. |
| `CoWorldServer` | `[entity]` | `source copies dropped dimension={} removed={} requested={}` | The destination answered installed, so the source removed its own copies of the group's members; the counts differ when a member was not in the level at that moment, and only the members that left have their authority moved. |
| `CoWorldServer` | `[entity]` | `group not sent dimension={} lead={} reason=player passenger` | A member of the group carries a player as a passenger. The install does not carry that passenger yet, so the group is not sent at all and stays where it is; sending it would leave the source unable to drop its copy and two owners of one entity. |
| `CoWorldServer` | `[entity]` | `source copy kept member={} reason=player passenger` | Safety net on the drop itself: a member that turns out to carry a player passenger is not removed, so a vehicle is never deleted out from under the player riding it. The plan path already refuses to send such a group. |
| `CoWorldServer` | `[entity]` | `group partly kept dimension={} lead={} removed={} members={}` | The destination installed the group but the source still holds some of its members, so only the removed ones changed owner; the member that stayed keeps the authority it had and its group is planned again from what the level still holds at the next boundary. |
| `CoWorldServer` | `[entity]` | `group released dimension={} lead={} reason=no install` | A group stayed held past the transfer timeout without the destination reporting the install, so the hold ended and the group stays with the owner it has; the next attempt waits the backoff. |
| `CoWorldServer` | `[entity]` | `install report refused lead={} attempt={} installed={}` | A destination's answer named an attempt the server is not holding, or came from a player with no accepted session, so no hold ended and no authority moved. |
| `CoWorldServer` | `[entity]` | `group not sent dimension={} lead={} reason=too large` | The group's encoded payload is larger than one loopback link frame carries, so it could never be installed; nothing was held and the next attempt waits the backoff. |
| `CoWorldServer` | `[entity]` | `group not sent dimension={} lead={} reason=member held` | Another group already holds one of this group's members, so nothing was sent and nothing was held; the next attempt waits the backoff. |
| `CoWorldServer` | `[entity]` | `group released dimension={} lead={} reason=members changed` | The group's membership changed while its payload was in flight, so the payload can no longer describe the group; the hold ended and the group is planned again after the backoff. |
| `CoWorldServer` | `[entity]` | `group released dimension={} lead={} reason=destination moved` | The lead chunk's committed ownership moved while the group's payload was in flight, so the destination it was sent to no longer owns that chunk; the hold ended here instead of waiting out the transfer window, and the group is planned again at the next boundary. |
| `CoWorldServer` | `[entity]` | `group released dimension={} lead={} reason=no longer offloaded` | The level stopped being offloaded, so the reconcile no longer runs for it and the hold it carried ended here; the group stays with the owner it has and nothing is retried. |
| `CoWorldServer` | `[entity]` | `group kept dimension={} lead={} reason=real server` | The group's destination is the real server, which already holds it: its authority moved and no payload was built and nobody was held. |
| `CoWorldServer` | `[subserver]` | `entity group dropped reason={}` | A relayed entity group frame did not decode; it is dropped and the child keeps running. |
| `CoWorldServer` | `[subserver]` | `entity group refused lead={} reason=intake full` | The group intake has no room for another group waiting for a tail, so this one is refused and answered failed at once: the real server ends its hold now and counts the attempt, instead of waiting out the transfer window for an answer that was never sent. |
| `CoWorldServer` | `[subserver]` | `entity group received dimension={} lead={} members={} generation={}` | One entity group arrived on the link and waits for this child's next paused tail: its dimension, lead, member count and the generation its lead chunk must be owned at. |
| `CoWorldServer` | `[subserver]` | `entity group install failed lead={} reason={}` | The install threw at the tail; the child answers the group failed before the failure is recorded, so the real server ends its hold at once instead of timing it out, and the group behind it still installs. |
| `CoWorldServer` | `[subserver]` | `entity group not installed outcome={}` | A relayed group was not installed and the outcome names why: this child does not own the lead chunk at that generation, there was no paused tail, or the install itself failed. |
| `CoWorldServer` | `[subserver]` | `install answer not sent lead={} reason={}` | The child's answer to a group install could not be written to the link; the real server times the hold out instead. |
| `CoWorldClient` | `[entity]` | `child install answer dropped reason={}` | The child's answer to a group install did not decode, so it is not relayed to the real server. |
| `CoWorldCommon` | `[install]` | `verification deferred chunk={} reason={}` | The deferred verification could not take a light read at this tail (the worker holds the publication gate, or a queued section is not published yet); the chunk stays pending and a later tail reads it. |
| `CoWorldServer` | `[sync]` | `snapshot capture declined: light publication busy` | The engine's worker held the publication gate, so this column's capture was declined for this tick. The gate's normal one-shot refusal, which the sender retries on a later tick. |
| `CoWorldServer` | `[sync]` | `snapshot capture declined: neighbor updates pending stack={} addedThisLayer={} count={}` | The level's neighbor-update queue was not empty at the completed boundary, so this unit's capture was declined before any section was written and the tick's capture budget is given back. |
| `CoWorldServer` | `[sync]` | `capture refused eligibility={} dimension={} chunk={}` | The native scheduler reported no running simulation behind the chunk - a capture off the server thread, a chunk the level no longer holds, or a level not running scheduled ticks - so this tick's capture was declined and the sender sends no packet for it. |
| `CoWorldServer` | `[subserver]` | `snapshot deferred before reading chunk={} reason={}` | The snapshot's first capture met a column the engine has not published, so nothing was written and the snapshot goes back to the front of the intake for a later tail. |
| `CoWorldServer` | `[subserver]` | `snapshot deferred chunk={} tick={}` | The same snapshot was offered again at this tail; the count behind it is bounded like the verification wait. |
| `CoWorldCommon` | `[install]` | `flag restore deferred chunk={} reason={}` | The engine published between this verification's own read and the flag restore's, so a layer the snapshot carries is queued again. A later tail reads it. |

## Warnings and errors (always shown)

| Logger | Tag | Message | Purpose |
|---|---|---|---|
| `CoWorldServer` | `[config]` | `invalid CoWorld server config {}: {}` | Server config could not be read or validated. |
| `CoWorldServer` | `[config]` | `could not write CoWorld server config {}` | Server default config could not be written. |
| `CoWorldServer` | `[redstone]` | `band facts canary drift target={} member={} reason={}` | The certified band-fact set no longer matches the running artifact; every band fact is refused. |
| `CoWorldServer` | `[redstone]` | `rule registry unavailable reason={}` | No dependency-rule registry could be built from this server's mod set, so every boundary stays unresolved. |
| `CoWorldServer` | `[redstone]` | `band capture threw dimension={} boundary={} chunk={} error={}` | A band capture threw instead of refusing, with the stack; the boundary is refused and the line is written once per boundary, side, exception class and mod frame with its line; a successful capture of that side re-arms its record. A throw counts in both the captured and refused counters of the tick line. |
| `CoWorldClient` | `[handshake]` | `accept refused version={} announced={}` | An Accept named a protocol version this client did not announce, so no session is established; the client keeps its normal play connection. |
| `CoWorldClient` | `[cache]` | `eviction unavailable detail={}` | The cache could not be ranked or evicted; admission continues with the allowance it can compute. |
| `CoWorldClient` | `[cache]` | `metadata write failed detail={}` | The compatibility record could not be written; the next join syncs in full. |
| `CoWorldClient` | `[cache]` | `declared cache unavailable detail={}` | The cache record could not be read, so nothing is declared. |
| `CoWorldClient` | `[config]` | `invalid CoWorld client config {}; offloading disabled` | Client config failed closed. |
| `CoWorldClient` | `[config]` | `could not write CoWorld client config {}` | Client default config could not be written. |
| `CoWorldCommon` | `[adapter]` | `native tail capture failed in capture or its callback` | A native capture or its result callback threw unexpectedly. |
| `CoWorldCommon` | `[adapter]` | `native tail capture declined: {}` | A capture declined because a column's light has not settled: a section the engine has queued but not published, or a publication that moved under the read. At warn, because a column that stays queued would otherwise decline every tail silently. |
| `CoWorldServer` | `[subserver]` | `owned chunk ticket failed: {}` | Forcing or releasing an owned chunk threw; the failure is reported to the client. |
| `CoWorldServer` | `[subserver]` | `loopback bind failed: {}` | The child could not bind its loopback link socket. |
| `CoWorldServer` | `[subserver]` | `link refused reason={}` | A connection failed the link handshake and was dropped; the listener keeps waiting for the real client until its accept deadline. |
| `CoWorldServer` | `[subserver]` | `failure report could not be sent reason={}` | A failure report could not reach the client; the child still stops. |
| `CoWorldServer` | `[subserver]` | `cannot serve its client reason={}` | Fatal child start failure; the process exits. |
| `CoWorldServer` | `[ownership]` | `no client can be admitted reason=missing selected roots {}; offloading stays off until they exist. ...` | A start-up check found one or more of the four selected execution roots missing, so no manifest can be built and nothing is offloaded. A directory that has never run this server has none of them yet. |
| `CoWorldServer` | `[ownership]` | `offload level={} away claims={}` | The configured `offload_level` was applied to the claim path, and whether that level lets a clear-ping session claim units away from itself. |
| `CoWorldServer` | `[ownership]` | `claim round tick={} seeds={} offers={} complete={}` | One claim round was ranked over the tracked topology: how many seeds it sampled, how many offers it reserved, and whether the capture queue had drained so the sample could be attested complete. |
| `ClientNetworkBridge` | `[subserver]` | `child handed back on disconnect` | The connection to the real server ended and this client's child was handed back on the hand-back thread: the link is dropped and the child stopped, so a later frame finds no child instead of a dead link. |
| `ClientNetworkBridge` | `[subserver]` | `child launch failed reason={}` | The client could not prepare or start its child for an accepted revision; the client keeps playing without one. |
| `ClientSubServerLane` | `[subserver]` | `launch refused verdict={}` | A launch was refused because the server's mod-state verdict did not permit it: unverified evidence and a veto both refuse. |
| `BorderBandCaptureDriver` | `[redstone]` | `band refused dimension={} min_y={} height={} level_min_y={} level_height={}` | A band was requested at a height the resident capture cannot read, so it was refused instead of publishing an unusable summary. |
| `ConsolidationDriver` | `[redstone]` | `consolidation held unit={} owners={} members={} granted_at={}` | A resulting set spanning owners was reserved, so the triggering operation stays deferred. The expiry is the ledger's (`handover_offer_timeout_ticks`), not this driver's, so the line names the tick the hold was granted at instead of inventing an end. |
| `PistonProposalHold` | `[redstone]` | `piston proposal holds boundaries cells={} marks={} until={}` | A piston move resolved and the bands it is about to change are held unresolved until the move is over: how many cells the proposal touches, how many boundary marks that set, and the tick the hold expires at. |
| `BorderTopology` | `[redstone]` | `set change listener failed boundary={} error={}` | A set-change listener threw while a boundary's verdict was being reported. The verdict is already stored and a listener that throws must not take the capture pass down with it, so the cost is one late reaction; the line carries the throw's own stack. |
| `CoWorldServer` | `[ownership]` | `claim adopted offer={} unit={}` | A won claim passed eligibility again and was adopted as a handover attempt. |
| `CoWorldServer` | `[ownership]` | `child state session={} running={} sequence={}` | A client attested whether its child runs. The claim path ranks a session only while its child runs, so this line is how a session becomes, or stops being, a claim destination. |
| `CoWorldServer` | `[disconnect]` | `child failed session={} reason={} reclaimed={} kept={}` | A client reported that its child failed: the session it was attributed to, the child's reason, how many chunks went back to the real server and how many a live attempt still fenced. |
| `CoWorldServer` | `[disconnect]` | `hand-back session={} owned={} retired_attempts={} reclaimed={} kept={} tick={}` | A disconnected session's grace is over: how many chunks it still held, how many attempts of its own were retired so their fences no longer pin a member, how many chunks went back to the real server and how many could not (a generation already at the newest the ledger can represent). |
| `CoWorldServer` | `[handover]` | `hand-back chunk accepted session={} chunk={},{},{} attempt={} stored={} complete={}` | A child sent one chunk state back for a hand-back attempt it sources, and the gate accepted it: the session, the chunk, the attempt it was admitted against, what the buffer did with the payload (stored, complete, duplicate, mixed boundary, too large) and whether that member is now complete for the install seam. |
| `CoWorldClient` | `[disconnect]` | `holding the close until the real server answers` | A menu disconnect was deferred because this client has a child to hand back: the connection stays up while the world is already gone, and the wait is bounded. |
| `CoWorldClient` | `[disconnect]` | `left received` | The real server answered that this session's return is done, so the held close runs. Normal level on purpose: the client gametest that proves a held leave resumes reads this line. |
| `CoWorldClient` | `[disconnect]` | `leaving not sent reason={}` | The real server could not be told this client is leaving, so nothing is waited for and the connection closes at once: why the send failed. |
| `CoWorldServer` | `[disconnect]` | `leaving session={} player={}` | A client asked for its chunks back before closing: the session behind that connection and its player. |
| `CoWorldServer` | `[disconnect]` | `left sent player={} session={}` | The session's return is done, so the client that was waiting may close: the player and the session it is answered for, when that same connection is still bound to it. |
| `HandBackInstalls` | `[handover]` | `hand-back member installed chunk={},{},{} attempt={} tick={} version={} ready={}` | A hand-back member was written into the real server's own chunk and attested to the destination role: the chunk, the attempt, the boundary it installed at, and whether that report was the unit's readiness. |
| `HandBackInstalls` | `[handover]` | `hand-back member final chunk={},{},{} attempt={} tick={} version={}` | A member's state landed at the completed tick the attempt's final marker named, so the destination attested the installation the coordinator commits on. |
| `HandBackInstalls` | `[handover]` | `hand-back member not installed chunk={},{},{} attempt={} reason={}` | A member the gate accepted was not written: no level for its dimension, a chunk that is not resident, a state the adapter refused, a light that never published within the wait bound, an attempt that ended before the write, or a seam already holding its bound. The reason is the install's own outcome and its own text, so the refusal is diagnosable from the line. Nothing is attested for it and the source has to send a fresh state. |
| `HandBackMemberInstall` | `[handover]` | `hand-back member install refused chunk={},{} reason={}` | A hand-back member could not be written into the real server's chunk: the chunk, and why (another dimension, a state that does not decode, or the general install's own refusal). Nothing is attested for a member that did not install. |
| `CoWorldServer` | `[handover]` | `hand-back part accepted session={} chunk={},{},{} attempt={} stored={} complete={}` | One part of a chunk state arrived and was accepted: the same fields as the chunk form, with the part buffered until the member is complete. |
| `CoWorldServer` | `[handover]` | `hand-back part refused session={} chunk={},{},{} reason={}` | A serverbound snapshot payload was refused before it could write a real world chunk: the session, the chunk it named and the gate's reason (foreign session, no live attempt, not a member of the attempt's unit, wrong generation, over the unit's byte budget). |
| `CoWorldServer` | `[tps]` | `window session={} completed_ticks={} elapsed_ms={} reduction={} radius={} failed={}` | One TPS window closed for a session that owns something: the completed sub-server ticks it advanced, the wall-clock time it took, the radius reduction the session now holds, the effective ownership radius it leaves the session with, and whether this window fell below `min_subserver_tps`. |
| `CoWorldServer` | `[tps]` | `reach exhausted sessions={} queued for the next hand-back drain` | One or more sessions closed a TPS window with no reach left; their units are queued on the same queue the ping trigger uses, for the next tick's drain. |
| `CoWorldServer` | `[ownership]` | `occupied release distance={} threshold={} members={}` | A won claim's unit was pinned by an unmodded player, but every occupied member is farther than the configured release distance from the old owner's player, so the distance exception released it: the farthest occupied member's chunk distance, the threshold, and how many members were occupied. |
| `CoWorldServer` | `[handshake]` | `mod-state evidence entries={} mods={} verdict={}` | Startup: how many curated entries the table holds, how many mod files were hashed, and the launch verdict they produce. |
| `CoWorldServer` | `[handshake]` | `mod-state evidence unavailable reason={}` | The table or the mods root could not be read, so no evidence exists and every child launch is refused. |

| `CoWorldClient` | `[subserver]` | `hand-back failed reason={}` | A queued hand-back threw on the hand-back thread; the failure is logged and the thread keeps draining. |
| `CoWorldServer` | `[subserver]` | `chunk abandoned after an unverified install chunk={}` | A snapshot whose install never verified is dropped rather than kept as if it had. |
| `CoWorldServer` | `[subserver]` | `input delivery dropped reason={}` | One input frame on the child's link threw and was dropped; the link stays open. |
| `CoWorldServer` | `[subserver]` | `player state arrived player={} tick={}` | A player state reached this child from the real server: who it is for and the tick it was completed at. It becomes a player at the next tick tail. |
| `CoWorldServer` | `[subserver]` | `player state for an unloaded dimension player={} dimension={}` | A player state arrived for a dimension this child does not have loaded, so no player was made for it. The real server's freeze is what recovers that player. |
| `CoWorldServer` | `[subserver]` | `player state did not read player={}` | A player state arrived and could not be read, so no player was made. Nothing half-built is ever spawned from a state that does not read. |
| `CoWorldServer` | `[subserver]` | `release arrived player={}` | A release reached this child from the real server and was queued for the tick tail, where the player is taken out of the level. |
| `CoWorldServer` | `[subserver]` | `released player={} session={}` | The child stopped simulating a player because the real server said they are home: the player and the session the release named. |
| `CoWorldServer` | `[subserver]` | `release names another player ignored player={} simulating={}` | A release named a player this child is not simulating, so it was ignored: the player it named and the one this child actually simulates. |
| `CoWorldServer` | `[subserver]` | `release names another session ignored session={} simulating={}` | A release named a session this child is not simulating, so it was ignored: a message for an earlier session cannot stop the current one. |
| `CoWorldServer` | `[subserver]` | `release ignored because nobody is simulated player={}` | A release arrived while this child simulates nobody, so there was nothing to stop. |
| `CoWorldServer` | `[subserver]` | `state for a released player did not read player={} reason={}` | A child took a simulated player out of its level on release and could not read or frame their state to send home: nothing is sent, the real server keeps its freeze and its deadline recovers the player. |
| `CoWorldServer` | `[subserver]` | `snapshot install failed chunk={} reason={}` | The snapshot install threw; the chunk is not installed and the reason is kept. |
| `CoWorldServer` | `[subserver]` | `chunk abandoned after {} tails without a published light chunk={}` | The engine never published the light the install queued within the tail budget, so the chunk is dropped instead of waiting forever. |
| `CoWorldServer` | `[sync]` | `snapshot refused: the session limit cannot pay for one part` | The session's sync bucket cannot fund a single snapshot part, so no snapshot is queued for it. |
| `CoWorldServer` | `[sync]` | `world manifest unavailable player={} reason={}` | The world manifest could not be built, so the client is offered none and stages nothing; the reason names the failure. |
| `CoWorldServer` | `[sync]` | `world transfer stopped session={} reason={}` | A world answer stopped on a read failure or a refused have-list; the client keeps what arrived and asks again for the rest. |
| `CoWorldClient` | `[sync]` | `world transfer refused reason={}` | This client's world transfer cannot finish, so the launch is refused rather than started on a world the server did not finish giving it. |
| `CoWorldClient` | `[subserver]` | `child launch refused reason={} waited_ticks={}` | The launch was refused because the world transfer was refused or made no progress inside the deadline, with the ticks it went without progress. |
| `CoWorldServer` | `[handshake]` | `server properties unreadable path={} reason={}` | The server's own `server.properties` could not be read, so the gameplay settings it carries stay at their defaults; the path and the reason are named. |
| `CoWorldServer` | `[ownership]` | `state-domains.json failed closed: {}` | The mod state-domain declaration could not be read or was malformed, so every modded chunk is pinned to the real server for this run: the parse or read failure. |
| `CoWorldCommon` | `[install]` | `comparison failed chunk={} reason={} at={}` | The install tail's comparison threw instead of answering; the frame that threw is named and the install reports `FAILED`. |
| `CoWorldCommon` | `[install]` | `verification failed chunk={} reason={} at={}` | The deferred verification threw instead of answering, including on its first light read; the frame that threw is named and the install reports `FAILED`. |
| `CoWorldServer` | `[sync]` | `snapshot capture declined chunk={},{} reason={}` | A column's snapshot capture was declined because its light has not settled; named once per column. The tick's capture budget is given back only when the attempt read nothing: this one had already written the chunk. |
| `CoWorldServer` | `[subserver]` | `snapshot abandoned after {} tails without a readable chunk={}` | A chunk the engine never made readable was abandoned after the deferral bound, rather than cycling for the life of the session. |

| `CoWorldServer` | `[deltasync]` | `prediction correction queued out player={} position={}` | A given-up prediction could not be queued because the player's correction queue was already full, so that correction is dropped rather than deferred: the queue drains over later ticks but this entry is not in it, so the client keeps the prediction until it relinks. Only queue room at the time it was given up would have let it through. |