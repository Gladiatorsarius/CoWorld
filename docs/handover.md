# Ownership handover

## Purpose

Move chunk simulation between the real server and a sub-server, or between two sub-servers through the real server. Each chunk has one authoritative owner. Optional shadow simulation never publishes a second set of results.

The requested region is an inclusive square of chunk coordinates around the player's current chunk. Its radius is `min(client simulation distance, max_ownership_radius)`. Only synced, eligible chunks can move. At `offload_level=maximum` a session at or below `max_ping` may also claim a tracked unit that lies outside its square when no modded session's square reaches it ([configs](configs.md#admission-and-ownership)). Existing claims follow [arbitration](multi-client-arbitration.md); connected [redstone sets](redstone.md) move as whole units.

## State and readiness

A snapshot is the complete state after a finished tick N: blocks, block entities, entities and their full transferable state, scheduled block/fluid ticks, redstone state, and random state needed to continue simulation. It carries the chunk identity, version, owner generation, and tick number. A chunk identity includes its dimension and chunk X/Z coordinates.

The source keeps ticking while the destination loads this snapshot and applies subsequent ordered deltas. Ready means the destination has the snapshot and every delta through an explicitly identified completed tick/version, not merely that a download finished or a local queue is empty.

## Complete-state scope

Capture persistent and transient state needed to continue the same simulation at the selected completed boundary, not only native saved NBT. Include blocks and block entities, entities and group links, inventories and AI continuation, scheduled block/fluid ticks and their order, queued block events/neighbor updates that survive the boundary, piston/redstone continuation, random-generator state, chunk metadata and every required mod attachment or runtime queue. Capture the input watermark, pending inputs and deduplication state with that same snapshot. References to server-owned global state are explicit references, not independent writable copies.

A mod must declare every relevant world/chunk/block-entity/entity/player state domain as transferable, server-owned shared state, or unsupported. Transferable state needs capture, restore and delta behavior that covers transient as well as persistent values. Preserve meaningful list/queue order and entity identity. An install never creates a second entity under an identity the level already knows: when the level's identity guard refuses a member's copy because the level knows that identity, and the level's own lookup cannot find the copy it knows - an entity that has moved into another chunk whose move the manager has not registered yet - the install refuses the chunk as `REFUSED_IDENTITY_UNREACHABLE` instead. That refusal is retryable and not terminal: the unit stays offerable, the child drops that chunk because its removal step already ran, and a later attempt can relocate the copy once the lookup can see it. A field being omitted by a normal save or client-update packet is not evidence that it is irrelevant. Derived state may be rebuilt only if the shared schema defines a deterministic reconstruction before the next tick.

Shared world-global state stays authoritative on the real server and is accessed through ordered owner inputs/results unless the mod provides an explicit partition and transfer contract. Do not give every sub-server a separately writable scoreboard, global mod counter or dimension-wide queue. Unknown required behavior/state pins the affected chunks to the real server; if its scope cannot be bounded, decline offloading for that world. Matching files alone does not prove runtime-state support.

`config/coworld/state-domains.json` is where a mod says it: one entry per mod id, each listing its state domains as `transferable`, `server_owned` or `unsupported`. Vanilla and CoWorld need no entry, because the adapter covers vanilla and a mod does not declare itself. A chunk holding a block, block entity or entity from a mod that declared nothing, or declared an unsupported domain, is pinned to the real server. A `server_owned` domain does not pin: that state stays authoritative on the real server and is reached through owner inputs. A malformed file fails closed, so every modded chunk pins and the reason is logged once at startup. The [native snapshot-adapter mapping](rejoin.md#snapshot-adapter-schema-status) remains a separate prerequisite, not something the word complete defines automatically.

Preparation before the commit is authorized by the offer, not by ownership: `SubServerOffers` keeps the offers this child has been made and answers, for one attempt, one chunk and one source generation, whether that is exactly what was offered. An attempt this child never received, an offer for another session, a chunk outside the offered unit and a chunk whose offered source generation is not the one named are each a distinct refusal, and a stopped, aborted, committed or failed attempt authorizes nothing afterwards. It decides authorization only: it installs nothing and proves nothing about whether a snapshot matches the offered source.

## Transfer

1. The real server coordinates one transfer at a time for the chunk or redstone set. The current owner sends its end-of-tick snapshot and keeps ticking and sending deltas.
2. The destination acknowledges readiness at a specified tick/version. This is preparation, not an ownership change, and does not require the source to stop at a tick that has already passed.
3. After receiving readiness, the real server sends the source a stop request identifying the attempt and transfer unit. The source selects M as its next completed simulation tick after receiving that request, then stops authoritative ticking for the transfer unit - it stops being the authority for those chunks, not its tick loop: the child goes on completing ticks past M, which is why the state it reports names a frontier one tick past M rather than M itself. It sends the remaining deltas through M and a final marker identifying M and that exact state to the real server, which relays them to the destination. If the real server is the source or destination, the same steps occur locally. The source reports the actual completed M; the coordinator and destination never infer it from arrival time or assume that readiness tick was M.
4. The destination applies everything through M and confirms that final state is installed. When the real server is
   the destination, the source's state at M travels as one more complete state per member: the seam writes the state at
   the completed tick the final marker names as the installation, and every state at an earlier tick of that member
   as the preparation, so the
   confirmation describes the state the coordinator commits on and never a mix of one tick's blocks with another's
   entities or random state. The state is captured at the stop tick M itself - the last tick the member completed -
   and not at the stopped boundary, which is one tick past it and exists for continuation; the child's stop reply
   already names both, so a sender that captures at the boundary would send a state the marker cannot describe. Only then does the real server commit the new owner generation and authorize the destination to begin with logical tick M+1. The source cannot resume or publish late results under its old generation after that commit.
5. Preparation does the large state transfer while the source is still running. Only the final catch-up and commit sit on the paused path. Logical ticks are contiguous, but network delay can cause a short wall-clock pause; there is no zero-latency promise.

The client tells its child which session the real server accepted as soon as the link is up, because a sub-to-sub handover sends the same commit to both children and the source would otherwise claim the unit it just lost; a child that has not been told its session refuses every commit. A child takes its ownership from those messages and from nothing else: it remembers the unit a stop named - and, where it prepared that unit as the destination and no stop reaches it, the unit its own offer named - owns that unit only from the commit that names it, at the generation that commit carries, and drops it when a commit names the real server or the attempt aborts. It loads a stopped unit's chunks only at its commit, because the final state travels as state and a chunk held loaded without ownership is a ticket nobody asked for. The source's [outside-input bookkeeping](delta-sync.md#inputs-from-outside) must match the exact state being installed. A decoded input snapshot still names the source target, session and generation. An [exact-frontier candidate](delta-sync.md#inputs-from-outside) checks equality against a caller-certified source observation. Neither that pairing nor decoding claims installation or authorizes acknowledgement, retirement or replay. Pending inputs may be rebound only after the caller verifies the matching installed state and the coordinator commits the authenticated destination generation.

The child reports its intake room at a tick tail: a change at once, and an unchanged number on a slow beat. The client holds every snapshot until it hears a room, so a first report that is lost on the way up may not leave it waiting for a number that never changes.

The room is a level, not a budget. A report says what the intake has free at that moment; it says nothing about the frames still in the link that the child has not read yet, and a child that drains its queue at every tail reports the same room many times a second. So the client spends the room against two cumulative counts for the whole life of one child - the snapshot frames it has sent and the frames the child has read, whatever it did with them - and may send only `capacity - waiting - unread` (`IntakeCredit`). A frame the child refused or dropped still counts as read: credit the client is never told about never comes back, and a client out of credit stops sending for good. Both counts start again for a new child.

Without that, the client's send rate is the room times the report rate. Run 53175099615's second attempt measured the result: 308 frames read by a 64-slot intake in about a second, 101 of them refused, and the unit being prepared queued behind the view chunks that filled it.

The child's intake gives a preparing unit the same precedence from its own side: a snapshot of a chunk this child is being offered is never refused for room, and takes the place of the oldest queued snapshot that belongs to no offer, because the whole attempt waits on that unit's snapshot while a view chunk can simply be sent again. The client's hold admits a preparing unit first. It relays snapshots down the loopback link and holds them while the child reports no room, and a unit that waited behind the view square in that hold lost its turn to snapshots the child refuses, so the hold takes the unit's chunks before anything else and lets a view chunk through only when the unit has nothing waiting. The view square is not dropped: a child that is preparing nothing still receives it.

A destination is offered only as many units as it can be snapshotted for. The snapshot plan starts with the chunks of a session's active offers (`SessionChunkSets`), so an offer turns into a prepare within a tick or two instead of waiting behind the view square; and the claim round starts at most four units per destination, handing a reservation it will not start straight back to the ledger rather than letting it hold the chunk until it times out. An offer created and never started is the worst of both: it reserves a chunk nobody can claim and it prepares nothing.

The offer timeout starts when the real server creates the attempt and sends its first offer, before snapshot preparation or destination readiness. Retransmission and repeated readiness/stop messages do not reset it or select a second M; messages identify the same attempt. The offer timeout is counted in real-server ticks, independently of snapshot tick N and stop tick M. Before commitment, `handover_offer_timeout_ticks` (default 100 ticks, 5 seconds at 20 TPS) aborts a stalled attempt. The old owner retains ownership and, if already stopped, resumes from its final state. The real server serializes abort versus commit so both cannot succeed. Late messages for an aborted transfer are ignored. A destination session the real server establishes is gone aborts its attempts at once rather than waiting for the timeout: it can never install the state it prepared, the attempt's reservation fences the unit until the abort, and a marker relayed to a session that no longer exists is a stop the chain would wait on forever. The abort still goes to the source, which confirms it, and the unit is offered again. A later attempt starts from current state. One class of refusal is not retried at all: the destination answers `coworld:handover_install_refused` when it can never install the unit - a chunk that is not a plain level chunk, or snapshot bytes that are unusable - and the real server ends the attempt on that answer instead of waiting out the offer timeout, and does not offer that unit to that destination again in the session, at any state. Retrying cannot change that answer, and the deadline it would burn belongs to the caller waiting on the transfer; the unit stays simulated by its current owner, which is the safe side of the choice. A refusal a later attempt can clear is not reported this way and keeps the rule above: a write that could not be verified drops the chunk and leaves the unit offerable, because the next attempt at a later state installs. The reason travels with the refusal and is logged once on each side. A chunk whose own state the adapter's mapping cannot describe at all is the same class of refusal, and it is the case the frame was built for: the capture that the install and its verification both need throws a structural refusal - a behavior with no bridge into this build's tables, an entry that is not a behavior, a random source kind the mapping does not name, or a snapshot whose shape and entries this build could not have written - and that refusal is its own type, `AdapterStateUnmapped`, which the install reports as `REFUSED_UNREADABLE_STATE` rather than an unverified write. None of those is a property of the tick, so the refusal is terminal and the attempt ends on it. Two refusals are deliberately not that one. A child the mapping has no entry for that is running at that tail is refused for that tail only: an idle child with no entry is skipped rather than refused, so the next tail may carry the chunk, and that refusal keeps the ordinary `IllegalStateException` and leaves the unit offerable. The capture taken before anything is written reads the destination's own state at that tail, which can change, and it still reports `FAILED`, so a unit refused there runs to the deadline. Every other read failure stays what it was: the containment that wraps a capture's throws in `CaptureUnavailable` keeps its cause, and only the structural type is read as permanent, so a chunk the level no longer holds, a tick the level is not at or a queued neighbour update still leave the unit offerable. The paths that produce a cycle for the real server do not read the new type at all - `ResidentChunkSourceTrack` wraps every throw from its capture in `CaptureUnavailable` - so a structural refusal met there is still retried, and so is one met by the hand-back member install. After commitment, failure follows the new owner's [disconnect/recovery rules](disconnect.md), not an obsolete offer.

## Role collapse

Source and destination name simulation roles, not necessarily remote machines. When the real server is source, its local simulation supplies the snapshot/final marker and stops at M - the in-process source takes the stop the coordinator sends, names the tick its own simulation had completed and the frontier one tick past it, and answers with the final marker exactly as a sub-server source does; the remote destination still confirms installation before commitment. When it is destination, it installs the source state locally and records readiness/final installation itself before committing and starting M+1. Between two sub-servers, it relays both sides. Local calls replace self-addressed packets, not readiness, stop, generation checks or the serialized commit/abort decision. A chunk already owned by the intended destination needs no ownership transfer.

## The child's destination role

The offer authorizes preparation and `SubServerOffers` answers exactly that; what it cannot answer is whether the
state is here. `SubServerDestination` holds the offer the child was made and records the boundary each member of the
unit was installed at, and readiness goes out once every member has one: at most once per attempt, naming every
member or not sent at all, and attesting nothing for a member outside the unit, a member of another dimension, a
member at a generation the offer did not name, or a boundary that would move a member back. The commit and the abort
end it, so an aborted attempt - which is what the offer timeout produces - attests nothing afterwards, and a member
installed late cannot revive it.

The boundary readiness names is the one the install anchored the chunk to, which is the state this child actually
holds from the source. The ledger accepts it when it is at or after the frontier the chunk's committed state carries,
which is the boundary the last commit installed - for a chunk the real server has always owned, the zero frontier -
and not the tick the source has reached, so a fresh install anchor is enough for readiness. What catch-up is needed
for is the installation that follows the stop: the destination attests the source's state through the stop tick M, and
a destination that only holds a snapshot at N does not have it. When the source is the real server it produces those deltas itself: it captures each unit chunk at every completed
tick, from the bytes the snapshot that carried the unit to the destination held, and sends one cycle per tick down the
client's link to the child, which applies it as its own preparation before it answers installation. A tick that
changed more than one slot in a chunk cannot travel as a cycle record, and the relay stops there rather than send half
of it: the destination then needs a fresh snapshot at that tick, the same recovery [delta sync](delta-sync.md) states
for a version it can no longer replay.

The installation that follows the stop is the same role's second answer. The client relays the final marker down the
link the way it relays the offer and the stop, and the child attests the installation once it holds every member of the
unit at or after the stop the marker names - all of it or none of it, since the coordinator commits on this answer
and a commit it takes is a simulation this child would then run from a state it does not have. What it holds is what
`SubServerCatchUp` has applied for it, not what a snapshot once anchored it to, so the attestation is only as good as
the results the child has followed. The marker's frontier is M+1, because the child completes ticks past M, while what
the child reports is the last tick it applied: the comparison is therefore against M, which the marker carries beside
its frontier, and a copy that applied M itself is current. The version it compares is the one the frontier the source's
relay last sent carries for that member, which is the version the destination was sent; the source's own version store
counts changes the relay never carried and is no measure of a destination's copy. The bookkeeping the marker carries is
the source's and is not echoed.

## Messages

Eight payloads carry one attempt: `coworld:handover_offer` (attempt ID, unit, both roles, per-member
source generations), `coworld:handover_ready` (attempt ID, installed boundary), `coworld:handover_stop`
(attempt ID, unit), `coworld:handover_final` (attempt ID, the last completed tick per member at the
stop - the tick that member actually reached, taken from the boundary its own cycles advertised, never the
tick an install anchored it to - the stopped boundary one tick past it, the state ID, and per member the
bounded input bookkeeping its lane held when the stop froze it), `coworld:handover_installed` (the
same stop ticks, boundary and state ID without the bookkeeping: the destination attests the numbers
the coordinator commits on, and the bookkeeping is the source's to send),
`coworld:handover_commit` (attempt ID, new owner, new generation), `coworld:handover_abort` (attempt
ID, whether a stop must be cancelled, the stopped state to resume from when known) and
`coworld:handover_abort_applied` (attempt ID), `coworld:handover_install_refused` (attempt ID, dimension, chunk, generation, reason).
`coworld:handover_snapshot_refused` (dimension, chunk, the snapshot's completed tick, and the reason the
child's intake gave) is the one message in the set that is not about the attempt: it is a destination
saying it dropped one of the snapshots the real server sent it.

A snapshot the real server sends is re-offered to a preparing session only when something says it has to
be. The chain cannot tell a destination that refused one from a destination that installed it, so its
twenty-tick window used to re-capture and re-send a preparing unit's chunk for as long as the attempt
prepared - and each of those sends installed at a newer boundary and moved the destination's readiness
past the baseline of the relay carrying the same chunk, until the source's final marker was refused as
`frontier-behind-ready` and the destination waited out its whole chain for a marker already thrown away.
Two rules replace the timer. A chunk a session's catch-up relay already carries is never offered again on
it: the relay is that chunk's carrier, and its own recovery asks for a fresh snapshot through the same
re-send path when it cannot state a tick. And a destination that drops a snapshot it can still be sent -
its intake full, or a chunk it could not read - says so with `coworld:handover_snapshot_refused`, and the
real server clears that one chunk's delivery record so it goes out again on the next tick. The report is
advisory: it clears nothing unless the session was actually sent that chunk, one report clears one record,
and two reports for the same chunk inside the resend window clear one between them. The spacing bounds one
chunk; a session is bounded as well, because a child that refuses every chunk it is sent would otherwise
drive a capture for each of them and spend the capture budget the other sessions' snapshots come out of:
one resend window's worth of reports per session is the cap, four refusal-driven captures, and a report past
it clears nothing and waits for the next window, so the chunk it named keeps its delivery record and is
offered again on the ordinary resend path.

The real server sends the offer to both roles, the destination answers with readiness, readiness is
answered with the stop, the source's final marker is relayed to the destination, the destination
confirms installation, and the commit goes to both roles. Abort goes to both roles; only the source
confirms it. `coworld:handover_final` is the only payload that travels in both directions.

The messages above carry no world state, so a hand-back whose destination is the real server adds one
more kind of payload on the same link: `coworld:chunk_snapshot`, one per member for the preparation,
captured at the tail it is taken at, and one per member at the completed tick the stop named for it,
captured at the tail that froze the stop. A member is not sent twice at the same boundary, and a
preparation capture that refuses - a busy light gate, a queued neighbour update, a chunk briefly
unloaded - keeps the unit queued for the next tail rather than costing the attempt. A column whose
own light the engine has queued and not published is not such a refusal: it is read by the install
that replaces that light, so the unit's chunk takes the general install instead of waiting for a tail
that a chunk the child generated itself may never reach ([delta sync](delta-sync.md)). The state at the
stop is captured once: a refusal there is not retried, because the stop has already been answered and
no later tail asks again. A state too large for one link frame travels as the parts of the payload the
real server's gate reassembles, each naming the same boundary, the same generation and the state's own
id: the gate refuses a repeated index, a missing one and a total past its own bound, so nothing is
truncated.

Every payload names its attempt, and none asks a receiver to infer M, a generation or a version from
arrival time. A unit travels as its dimension and its members sorted by chunk X and then Z; a boundary
travels per member in that same order as completed tick and version. A payload that is not canonical,
repeats a member, exceeds the wire bounds (1024 members, a 256-byte dimension identifier) or leaves
trailing bytes is refused whole. A payload carries no sender identity: the receiver takes the reporter
from the authenticated connection, never from a field.

A local role is not a packet. When the real server is the source or the destination, its peer handles
the same payload in process, and readiness, stop, generation checks and the serialized commit/abort
decision stay unchanged. Between two sub-servers the real server relays every payload; no sub-server
addresses another one.

The messages carry no timer. The offer timeout, the eligibility recheck and retransmission stay on the
real server, and a repeated message never selects a second M.

An attempt may also be reserved by another real-server producer, such as an arbitration round that
reserves several units in one batch. It enters the same coordinator through the same offer payload and
follows the same phases; the producer keeps its batch and its ID budget.

The round's evidence for an attempt is kept for exactly as long as the attempt: it is dropped when the
attempt commits, aborts or expires, and when a win is declined instead of offered. Readiness arrives
some ticks after the offer, and the rounds in between rank and decline far more wins than any fixed
window would hold, so a window that dropped a live attempt's evidence would make its stop
unanswerable and stall the destination forever.

Readiness does not always lead to a stop at once. When the eligibility recheck still refuses, the
attempt stays ready and the recheck is repeated on later ticks until the offer timeout, because the
prepared destination state is the expensive part and a transient occupant can pass. The recheck names
the clause that refused - a forgotten win, no live facts, a destination that is no longer a candidate,
a dimension the topology no longer holds, an occupied member still pinned, or one member that no longer
rechecks - because a stop that is never requested is otherwise a silent stall for the whole chain. A member
rechecks while the unit is still the same resolved component and that member's band is not behind the sample:
the source keeps ticking the unit until the stop, so a redstone change inside a member - and the capture that
follows it - moves that member's revision a tick or two after every round, and demanding the exact sampled
revision there refused every retry and let the attempt expire without ever asking the source to stop. An abort the old
owner has not confirmed is re-sent every 20 real-server ticks, and its reservation stays fenced until
that confirmation or until the caller establishes the session is gone. The integration must report a
torn-down session so its retries stop; reclaiming a vanished source is [disconnect
recovery](disconnect.md), not an invented confirmation. The retry is never dropped, however long it goes
unanswered: the ledger keeps the attempt canceling and its fences reserved until the abort is applied, so
dropping one would leave those chunks unofferable, a stopped source never resumed and a shutdown unable to
re-send it. What is bounded is the silence - after 60 retries the operator is told once, at normal level,
with the attempt, the unit, both roles and the reason the last delivery refused for. The role that answers is
the source, and when the real server is the source that answer is its own: its in-process source applies the
abort and reports `coworld:handover_abort_applied` back to the coordinator. A source that consumes an abort
without answering it leaves the coordinator retrying a confirmation that was already earned.

## Triggers

- Join: start the sub-server without ownership, then transfer eligible synced chunks.
- Movement: entering chunks sync first, with movement direction prioritized; leaving chunks return through the same protocol.
- Simulation-distance changes: recompute the requested radius and transfer the affected eligible chunks.
- Overload or sustained high ping: reduce offloading using the same protocol. `high_ping_ticks` counts consecutive readings above `max_ping` after Accept; a reading at or below the cap resets the count, and reaching the threshold starts hand-back. `PingMonitor` records the session off the tick thread and the server tick drains it, so every reservation and
offer still happens on the serialized thread, at most eight units per session per tick, and a session with more units
than that is queued again for the next tick until it has none left to begin. Returning a session's units is the reduction it makes; it does not by itself lower the radius the session may
claim next, which is the TPS guard's reduction. The same queue carries
the zero-reach request: a session whose TPS window closed with no reach left owns nothing it can keep, and it is
recorded again on each window that closes while it still owns something, so the hand-back converges instead of
stopping after one batch.
- Clean logout: wait the disconnect grace period, then keep trying until hand-back is confirmed. Individual preparation attempts may time out; clean shutdown has no overall deadline.

Routine handovers in either direction must not move a chunk containing an unmodded player, moving or stationary. Check the player's occupied chunk, not a protection radius around them. Recheck eligibility before the final stop, not only when an offer starts. One occupied member pins an indivisible redstone set.

The four exceptions are clean owner shutdown, failure recovery, required conflicting-redstone consolidation, and transfer when the old sub-server owner's player has moved more than `vanilla_player_handover_release_distance` chunks away from the occupied chunk. That last transfer can go to the real server or to another eligible sub-server; distance is measured from the old owner's player, never the incoming owner's player. Use `max(abs(dx), abs(dz))` between the old player's chunk and the occupied chunk in the same dimension. The default is 12: exactly 12 stays protected, and 13 or more permits transfer. The real server has no owning player position, so a server-owned chunk cannot qualify through this distance exception alone. For a set, every occupied member must satisfy the distance exception before that exception releases the whole set. Required shutdown/recovery rules are in [disconnect](disconnect.md) and [redstone](redstone.md).

The distance exception releases the old claim; it does not grant the incoming sub-server ownership before sync, readiness, and the coordinated commit. Eligibility is decided again before the stop, against the facts at that moment: the exception has to hold for every occupied member then too, with the unit's committed owner as the one sub-server measured from. Resolve competing eligible new claimants through [arbitration](multi-client-arbitration.md).

## Optional verification

`handover_verification_ticks` defaults to 0, off. Above 0, the former owner keeps a non-authoritative shadow for that many logical ticks after commitment, using the same inputs. Compare blocks, block entities, and scheduled ticks at matching completed ticks, not network arrival times. Entity-position jitter alone is not a failure.

Comparison names its boundary. The real server asks the new owner for the canonical digest of every member as of the completed tick and version the commit installed (`coworld:handover_shadow_hashes`: the attempt, the unit and one boundary per member), and the new owner answers with one SHA-256 digest per member (`coworld:handover_shadow_report`). The destination hashes each member at its own tick tail for exactly that boundary, so both sides compare the same tick; a digest taken when a message arrives is not that state and cannot be compared. Only digests travel while the shadow is compared. A mismatch selects the recovery described below, which is its own message (`coworld:handover_shadow_recovery`): the compared boundary is not a source's stop tick, so a recovery cannot travel as a hand-back. The shadow messages belong to protocol V3. Nothing gates them on a peer's announced version: as far as the version goes, the Hello exchange only checks that the announced one is in the accepted range, so acceptance is not a capability.

What the real server compares against is the state it held for the unit at the commit, hashed once at that moment: a
digest kept is what makes a later change to that copy unable to turn an agreeing destination into a mismatch. That
baseline exists only where the real server was the source, so a hand-back or a sub-to-sub transfer is not verified:
the former owner holds the authoritative state there, and comparing two states the real server cannot vouch for would
be worse than not comparing at all. The hash names the completed tick behind the boundary, which is the state the
commit installed; a side that cannot capture that tick - the level has moved past it, the chunk is not loaded, or its
light column is still queued - answers nothing, and a shadow that is never answered expires without a verdict instead
of comparing two different ticks.

A shadow keeps the state it compared, not only its digest: the capture the baseline is hashed from is kept whole for
the live window, because a digest cannot be installed. That is why the shadow is a debug mode with a real cost, and
why it stays off by default.

A detected mismatch selects the recovery below. The real server tells the current owner that its generation for the
unit is revoked (`coworld:handover_shadow_recovery`, naming the compared boundary per member), and the owner drops the
unit, so nothing it publishes afterwards can reach the restored copy. At the next paused tick tail the real server
installs the state it kept, member by member, at the completed tick one past the compared one and at a version newer
than the member published before the recovery, then moves the ownership back to itself at a generation newer than the
revoked one. Only a unit whose every member has a kept state is recovered: a member the server could not capture at the
compared boundary would make the restore a mix of two ticks, so that mismatch keeps the older behaviour and is
reported at warn with nothing moved. A member that cannot be installed (its chunk is not resident, or the level is
mid-tick) keeps its unit where it is and is tried again at the next tail; the ownership moves only once every member
landed.

What this does not do yet: the other caches are not handed a replacement snapshot at the new version, so a cache that
held the diverged copy learns about the recovery the way it learns about any other change, from the owner's next
cycles; and no in-game test proves a recovery end to end, because the mode needs a real mismatch between a real
destination and the real server's own copy.

The selected recovery installs the former owner's complete transfer-unit shadow snapshot at the compared completed tick K, not only the fields used to detect mismatch: blocks, block entities, entities and relationships, scheduled ticks, redstone/random continuation state, mod/extra state, and the outside-input watermark/pending queue from that same boundary, because the install writes the whole captured state at once. It never combines old blocks with the current owner's entities or RNG.

The real server coordinates recovery: it revokes the current authority's generation and the authority drops the unit, it installs the selected complete snapshot in its own stored copy, and then it commits ownership back to itself at a fresh generation. The owner's stop is not waited for: the generation is what refuses its later results, so the restore does not race a simulation it has already cut off. Assign fresh chunk versions greater than any previously published versions, even though simulation content rolled back; old versions and generations cannot be reused. Resume authoritative simulation at logical tick K+1 only after installation and commitment. Other caches receive a replacement snapshot at the new version, not deltas against the discarded branch. The former shadow is non-authoritative until this recovery commits. If the selected former owner is unavailable, use [failure recovery](disconnect.md), not an unacknowledged authority grant.

This can roll back already published results inside the transfer unit. It does not globally undo effects already published outside that unit. Input bookkeeping is restored with the snapshot so inputs represented there are not applied twice; later pending inputs follow the restored ordered stream. Shadow output is never published unless selected during recovery. This is a debug-only exception, not normal conflict resolution. The mode doubles simulation work for affected chunks and stays off in normal operation. It is also a per-tick cost
when it runs: one unit may name up to 1024 members, and the real server hashes all of them at the commit and the
destination hashes all of them at its tail, in one tick each. That is acceptable for a debug-only mode and is the
reason it stays off by default.
