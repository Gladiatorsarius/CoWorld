# Folder structure

The repository contains one Fabric mod project, `CoWorld/`, next to the design docs. It is a complete, independently buildable Fabric mod for Minecraft 26.3, generated with the [Fabric template generator](https://fabricmc.net/develop/template/). Build it with its own wrapper: `./gradlew build` inside `CoWorld/`. One jar ships all three roles; Loom's `splitEnvironmentSourceSets()` separates `src/main` (no Minecraft client classes) from `src/client` (client-only classes).

The `common` package holds the shared language both endpoints must agree on byte for byte: the wire protocol, the canonical chunk hash, the execution-manifest format, shared identity/version types, and the configuration defaults. Shared behavior stays in the package that performs it. `server` holds real-server logic; `client` holds player-side logic, and only genuinely client-only classes go into `src/client`.

## Common package

`CoWorld/src/main/java/gladiatorsarius/coworld/common/`, loaded on both endpoints. `CoWorldCommon` is the single `main` entrypoint and registers the three handshake payload codecs once for both sides.

```
common/
├── CoWorldCommon.java                  # mod entrypoint, shared payload registration
├── protocol/                           # wire format, one definition for both sides
│   ├── CoWorldPackets.java             # handshake payloads and the shared cache declaration types
│   ├── HandoverPackets.java            # offer, readiness, stop, final marker, installation, commit and abort payloads
│   ├── HandoverShadowPackets.java      # optional verification: the boundary-named hash request and its per-member report
│   ├── InputPackets.java               # sequenced input delivery and the owner's applied watermark
│   ├── InputRelay.java                 # link frames for one delivery and one applied watermark
│   ├── PartAssemblies.java             # the shared part assemblies behind SnapshotParts and SnapshotRelay
│   ├── RedstonePackets.java            # one captured border-band side as a bounded payload
│   └── ProtocolVersion.java            # wire-format version, must match (handshake.md)
├── simdistance/                        # coremodel.md simulation-distance update
│   └── SimulationDistanceUpdate.java   # post-Accept session-bound distance and sequence payload
├── inputsync/                          # outside-input sequencing and replay (delta-sync.md)
│   ├── InputDelivery.java              # sequenced scoped action and payload
│   ├── InputFrontierBinding.java       # detached input bookkeeping paired with one completed chunk observation
│   ├── InputReplayWindow.java          # ordered apply buffer and exact cause deduplication
│   ├── InputScope.java                 # target, owner session and generation
│   ├── InputSequencer.java             # target-local assignment and retained unacknowledged actions
│   ├── InputSnapshotCodec.java         # bounded detached snapshot of scoped input bookkeeping
│   └── InputWatermark.java             # last applied sequence for one scope
├── hash/                               # rejoin.md format 1, adapter.md
│   ├── AdapterAccessor.java            # narrow startup-verified field/method accessor
│   ├── AdapterManifest.java            # parsed adapter manifest model
│   ├── AdapterManifestException.java   # fail-closed manifest validation reason
│   ├── AdapterManifestLoader.java      # JSON parse and startup validation
│   ├── BlockCapture.java               # blocks root list, canonical (y, z, x) order
│   ├── BlockEntityCapture.java         # block_entities root list, data hygiene, piston overlay
│   ├── BlockEventCapture.java          # extra.block_events boundary queue, site category 3
│   ├── BlockSnapshotRestore.java       # exact blocks list -> detached native block-state palettes
│   ├── BrainCapture.java               # mob brain activities and sensor countdowns, site 10
│   ├── CanonicalBlocksMember.java      # one root member compared in a root's own bytes, without decoding it
│   ├── CanonicalChunkHasher.java       # SHA-256 and lowercase hex of format-1 bytes
│   ├── CanonicalNbt.java               # vanilla NBT -> format-1 canonical values
│   ├── CanonicalReader.java            # bounded format-1 compound decoding to detached NBT
│   ├── CanonicalWriter.java            # canonical tagged-value writer, sorted compound keys
│   ├── ChestInventoryRestore.java     # saved slots of one closed live vanilla chest at a paused tail
│   ├── ChunkBlockEntityRestore.java    # detached block entities with native re-save validation
│   ├── ChunkHeightmapRestore.java      # detached native packed heightmaps for the destination height
│   ├── ChunkLightRestore.java          # detached packed light layers for a destination light engine
│   ├── ChunkSectionRestore.java        # native sections from staged blocks and exact biome palettes
│   ├── ChunkTerrainRestore.java        # unregistered native chunk shell from staged terrain and tick queues
│   ├── ChunkSnapshotCapture.java       # format-1 root bytes from one loaded chunk at a caller-established tick tail
│   ├── NativeTailCapture.java          # one-shot loaded chunk capture at the exact Fabric level tail
│   ├── PublishedLightGate.java         # nonblocking source read vs. native block/sky publication
│   ├── CompositeBehaviorAccess.java   # vanilla child order retained by the composite mixin
│   ├── CompositeBehaviorCapture.java  # gate continuation, child ordering and shuffle RNG
│   ├── EntityCapture.java              # entities root, base overlay and navigation speed, sites 7 and 10
│   ├── EntityMemoryCapture.java       # live entity-reference sensor memory overlays
│   ├── ExtraCapture.java               # extra metadata, biomes, light, heightmaps, site 2
│   ├── GoalCoverage.java               # goal registry and ordered selector state, site 9
│   ├── MovementBehaviorCapture.java    # movement behavior state and shared path reference, site 10
│   ├── NavigationCapture.java          # native navigation timers and stuck state, site 10
│   ├── PathCapture.java                # ordered vanilla path waypoints for brain memory
│   ├── OneShotAccess.java              # vanilla factory identity and optional live cooldown holder
│   ├── OneShotCapture.java             # status and cooldown for declared one-shot factories
│   ├── NativeScheduledRandom.java      # one explicitly authorized native scheduled RNG route
│   ├── RngCapture.java                 # native RNG partition capture/restore, site category 1
│   ├── ResidentChunkBlockRestore.java # one supported native block slot in a paused resident singleton
│   ├── ResidentChunkDeltaBinding.java # keep the exact resident payload admitted by each receipt
│   ├── ResidentChunkDeltaInstall.java # replay one admitted native block result and acknowledge after verification
│   ├── ResidentChunkGeneralInstall.java # installs a snapshot into a chunk that never held it, then verifies
│   ├── ResidentChunkTerrainInstall.java # sections and block entities written into a live paused chunk
│   ├── SnapshotEntityRestore.java     # replaces one chunk's entity set with the snapshot's, vehicle first
│   ├── ResidentChunkSnapshotInstall.java # verify/install a restricted resident baseline before receiver publication
│   ├── ResidentChangeRecord.java       # canonical payload of one single-slot change, and its cycle record
│   ├── PlainSlotState.java             # the plain states one block write may carry, and the pairs it may not
│   ├── ResidentChunkSourceDriver.java # pair a resident baseline and tracked tail results within one source attempt
│   ├── ResidentChunkSourceOutputStaging.java # return one valid resident output only after its own driver call succeeds
│   ├── ResidentChunkSourceTrack.java  # restricted full-capture proof for one source slot
│   ├── ScheduledTickClock.java        # moves scheduled due times between the source's clock and the child's
│   ├── ResidentOutputCycleFacts.java  # validate one accepted output as candidate cycle facts
│   ├── FixedChunkCycleFacts.java     # collect candidate frontiers for a fixed active chunk-only scope
│   ├── ResidentChunkLightBoundary.java # exact published native layers before restoring the light flag
│   ├── ResidentChunkMetadataRestore.java # packed heightmaps and inhabited time of a paused resident singleton
│   ├── NativeScheduledQueueRestore.java # replace two native registered queues on a paused singleton
│   ├── NativeScheduledTickBoundary.java # read-only native scheduler consistency gate, site 5
│   ├── ScheduledTickCapture.java       # capture and rebuild scheduled tick containers in drain order
│   ├── SensingCapture.java             # UUID-backed visibility cache, site 10
│   ├── TimedBehaviorCapture.java       # running state for declared timed brain behaviors, site 10
│   ├── TriggerGateAccess.java         # live shuffle list and original order from the TriggerGate factory
│   ├── VillagerBehaviorCapture.java  # exact native jump, trade, gift and farm continuation fields
│   ├── VisibilityMemoryAccess.java    # access to the vanilla visibility cache retained by the mixin
│   ├── VisibilityMemoryCapture.java   # nearby entities and evaluated visibility results
│   ├── SnapshotAdapter.java            # native state -> format-1 root, per adapter.md
│   ├── SnapshotArmorStandRestore.java # native unregistered standalone armor-stand load and exact re-save
│   ├── SnapshotEntityGraph.java        # detached closed non-player mount graph preflight
│   └── SnapshotEnvelopeBatch.java      # exact-unit envelope staging with private root copies
├── handover/                           # handover.md shared endpoint control
│   └── control/
│       └── SourceHandoverFence.java    # exact-attempt source stop/cancel bookkeeping and observed-stop receipts
├── simulation/                         # adapter.md native simulation observations
│   └── NativeSchedulerEligibility.java # exact resident native scheduled-dispatch predicate (not pause authority)
├── sync/                               # sync.md shared snapshot and transfer behavior
│   ├── CacheEvictionFlow.java          # delete an admitted whole cache directory and credit the counted bytes it confirmed
│   ├── CacheEvictionGuard.java         # bind and recheck one oldest unpinned whole-cache candidate for a scoped operation
│   ├── ChunkCatchUp.java               # installed single-chunk changed-version cursor
│   ├── WorldBootstrapStaging.java      # one completed save generation's world files as a published, verified private copy
│   ├── WorldBootstrapInstall.java     # the staged world written into a level directory, all or none
│   ├── WorldBootstrapGeneration.java  # a save generation computed from the selected files themselves
│   ├── WorldManifest.java              # one world/player bootstrap revision: entries, absent roots, stored bytes
│   ├── WorldManifestEntry.java         # world root kind, path, byte length, SHA-256
│   ├── WorldRoot.java                  # one selected world save part: whole directory or named top-level entries
│   └── WorldRoots.java                 # validated five-root world selection and the vanilla save layout factory
├── manifest/                           # sync.md execution manifests
│   ├── ExecutionManifest.java          # root kind, path, byte length, SHA-256, canonical sort
│   ├── ManifestCodec.java              # serialize/parse manifests
│   └── SafePathValidator.java          # rejects absolute paths, "..", symlinks, escapes
├── types/                              # shared identities and version records
│   ├── ChunkId.java                    # dimension + chunk x/z, floor(x/16) math
│   ├── ChunkVersion.java               # chunk version per completed tick's change set
│   ├── OwnerGeneration.java            # owner generation, changes on handover
│   ├── TransferUnit.java               # chunk or whole redstone set identity
│   ├── SessionId.java                  # accepted offloading session identity
│   └── CycleFrontier.java              # per-unit completed-tick/version progress
├── cyclesync/                          # completed-cycle admission, retained batches and envelope framing
│   ├── UnitHistory.java                # the logical history a transfer unit's cycles report under, derived from the unit
│   ├── CompletedCycles.java            # per-session header admission, heartbeat liveness and exact-install receipts
│   ├── CycleResendHistory.java         # one producing session's retained complete batches
│   ├── CycleEnvelopeCodec.java         # detached bounded header/record/marker envelope codec
│   ├── FixedChunkCycleEnvelope.java    # assemble bounded envelope bytes from fixed chunk facts and opaque records
│   ├── FixedChunkCycleRetention.java   # assemble one fixed chunk cycle and retain its exact bytes for resend
│   └── BatchCompression.java           # one cycle's batch deflated at the fastest level, decoded only within a bound
├── log/
│   └── CoWorldLog.java                 # CoWorldCommon logger and shared debug switch
├── config/
│   ├── CoWorldDefaults.java            # every default from configs.md in one place
│   └── OffloadLevel.java               # offload_level's two documented spellings, and their parse
├── entityhandover/
│   └── EntityGroupMath.java            # group membership; lowest unsigned eligible lead, or lowest member if none
└── redstone/
    ├── BandSummary.java                # two-column border-band summary record + codec
    ├── BandTokens.java                 # canonical band state token writer and reader
    └── ModSetIdentity.java             # registry mod-set identity from the execution manifest
```

## Server package

`CoWorld/src/main/java/gladiatorsarius/coworld/server/`. `CoWorldServer` is the `server` entrypoint, so it runs only on a dedicated server.

```
server/
├── CoWorldServer.java                  # server entrypoint, wires everything
├── config/                             # configs.md
│   ├── CoWorldConfig.java              # loads and validates all server settings
│   └── SyncTokenBucket.java            # per-client sync_speed_limit token bucket
├── handshake/                          # handshake.md
│   ├── HandshakeHandler.java           # Hello/Accept/Decline exchange, timeouts, probe drain
│   ├── PingMonitor.java                # post-Accept RTT sampling on one probe ID per connection, hand-back request
│   ├── PingProber.java                 # three vanilla keepalive probes, network-thread RTT, median
│   ├── Rejection.java                  # a login refused before any handshake outcome (require_coworld)
│   ├── RequiredClient.java             # require_coworld decision and disconnect message
│   ├── SessionManager.java             # accepted sessions, distance updates, requested radius
│   └── SustainedPingCounter.java       # consecutive ticks above max_ping, reset on a good sample
├── log/                                # configs.md log_level
│   └── CoWorldLog.java                 # CoWorldServer logger, shared debug switch
├── mixin/                              # network-thread keepalive interception
│   ├── ConnectionSendMixin.java        # records send time at the Netty write
│   └── ServerKeepAliveMixin.java       # consumes owned echoes, forwards other IDs to vanilla
├── sync/                               # sync.md
│   ├── ServerWorldIdentity.java        # creates and persists server/world UUIDs
│   ├── ExecutionManifestBuilder.java   # hashed manifests of versions/libraries/mods/config
│   ├── FileSyncSender.java             # streams folder files, safe paths, throttled
│   ├── WorldDataSender.java            # world metadata, datapacks, all player data
│   ├── ChunkSnapshotter.java           # end-of-tick snapshots, starts delta tracking
│   ├── ModStateClassifier.java         # mod-state policy per required mod
│   └── ModStateVetoEvidence.java       # detached mod-state veto for the exact server/world, execution revision and applicable policy
├── syncorder/                          # syncing-order.md
│   ├── SessionSyncCoordinator.java     # drives phases 1-9 per accepted session
│   └── BackgroundSyncQueue.java        # deterministic ring/movement chunk order
├── ownership/                          # coremodel.md
│   ├── OwnershipSpine.java             # the real server's one ledger, arbiter and TPS guard, built from the config
│   ├── OwnershipSessions.java          # which accepted session, and so which owner, stands behind a connected player
│   ├── OwnershipLedger.java            # committed owner + generation per chunk
│   ├── ConsolidationReservations.java  # detached whole-set reservation from exact redstone evidence
│   ├── ConsolidationReadiness.java     # detached preparation evidence bound to a live consolidation hold
│   ├── ConsolidationAttempts.java      # exact source attempts and evidence for a timed whole-hold transfer
│   ├── ConsolidationCancellationWork.java # retain exact timed-hold cancel work until ledger-accepted evidence
│   ├── ConsolidationScopeProjection.java # exact history scope candidates for every held source owner
│   ├── ClaimRounds.java                # one claim round sampled from the live topology, reserved through the arbiter
│   ├── ClaimEligibility.java           # whether a won claim may still be handed over when the stop arrives
│   ├── LiveClaimFacts.java             # the round's facts from a running server: standing players, sessions, occupancy
│   ├── SessionReadiness.java           # whether one session holds the unit a claim needs, answered by the sync lane
│   ├── OwnershipSquare.java            # radius math, TPS reduction, claim clipping
│   ├── StopAttemptBinding.java         # exact ledger offer to typed endpoint stop attempt
│   └── ObservedStopProjection.java    # detached final-state value from the exact bound stop receipt
├── bootstrap/                          # client-server-bootstrap.md, server side
│   ├── SubServerRegistry.java          # live sub-servers, max_sub_servers cap
│   └── TpsGuard.java                   # windowed TPS check, radius reduction
├── subserver/                          # client-server-bootstrap.md, the child process's own role
│   ├── SubServerAgent.java             # role switch, loopback link, login rejection, failure report
│   ├── OwnedChunkTickets.java          # owned chunk set per dimension as forced tickets, no player needed
│   ├── SubServerChunkVersions.java     # produced boundary and install anchor of every chunk this child owns
│   ├── SubServerChunkRandoms.java      # the random partitions this child owns, one per installed baseline
│   ├── SubServerChunkDigests.java      # the digest of the state this child exchanged for each chunk, which a rejoin is answered with
│   ├── SubServerCycleDriver.java       # one restricted source per owned chunk and one heartbeat per tick
│   ├── SubServerCatchUp.java           # the source's relayed results applied to the unit this child is preparing
│   ├── SubServerDestination.java       # the child's destination role: the boundary each member was installed at, and the readiness that follows
│   ├── SubServerInputChannel.java      # the child's input lanes: a delivery frame in, watermarks out
│   ├── ChildChunkSource.java           # the child's own chunk source: what a child can serve a rejoin from
│   ├── ChildChunkHashes.java           # cached-chunk digests for a rejoin, captured inside a per-tick budget
│   ├── LevelBlockEdit.java             # where an applied input lands: one block in one owned chunk
│   ├── OwnedChunkLanes.java            # this child's ownership answering for one chunk's input lane
│   ├── SubServerInputLane.java         # one owned chunk's outside inputs, from the wire to the world edit
│   ├── SubServerOffers.java            # the offers this child is preparing, and what they authorize
│   ├── SubServerOwnership.java         # this child's committed units, sessions, generations and attempts
│   ├── SubServerReleases.java          # units a commit took away, waiting for the tail that drops their state
│   ├── SubServerStops.java             # the stops this child holds: captured at one tail, answered at the next
│   ├── SubServerHandBackStates.java    # the child's hand-back states: captured at the tail, sent up the link
│   ├── SubServerStopReport.java        # one answer to one frozen stop: build the state, send it, restore on refusal
│   ├── SubServerStopReply.java         # the final state a stop reply carries, and the frame budget it spends
│   ├── ShadowHashAnswers.java          # the digests a shadow request asks for, hashed at the tail that owns the boundary
│   └── SubServerSnapshotInstall.java   # refuses or installs one chunk snapshot at a paused tail
├── deltasync/                          # delta-sync.md
│   ├── InputRouting.java               # real-server side: per-target sequencing, forwarding, acknowledged floors
│   ├── ServerInputForwarding.java      # one external action: leave it to the real server or send it to its owner
│   ├── InputSequencer.java             # per-chunk input sequences, action IDs, dedup
│   ├── BaselineInputFloors.java        # project acknowledged input floors for a baseline
│   ├── ChunkSnapshotSender.java        # one session's next chunk snapshot: order, boundary, packet
│   ├── ServerChunkRandoms.java         # the real server's own random partitions, one per captured chunk
│   ├── ServerChunkCaptures.java        # one real-server chunk captured at a completed tick, or nothing
│   ├── ServerChunkVersions.java        # the version and completed tick of every chunk being snapshotted
│   ├── ServerChunkTracking.java        # the in-flight chunks whose versions advance while they travel
│   ├── ServerChunkBoundaries.java      # the tick, version and generation one snapshot names
│   ├── ServerChunkEntities.java        # the entities that belong to one chunk, by exact membership
│   ├── ServerChunkSeeds.java           # the server-owned seed for one chunk's random partition
│   ├── SessionChunkSets.java           # one session's ownership and view chunk sets at one centre
│   ├── SessionSnapshots.java           # at most one chunk snapshot per session per tick
│   ├── ServerChunkSnapshotChain.java   # the chain built once per server start: marks, versions, captures, boundaries, sender, tracking, stepper
│   ├── CycleInstaller.java             # validates and atomically installs one cycle
│   ├── ServerCycleLane.java            # one session's live cycle lane: admission, install and liveness
│   ├── ServerCycleLanes.java           # the live lanes, opened at ownership commits and ticked for liveness
│   ├── ServerInputLanes.java           # one input routing per session, and the floors its next cycle has to carry
│   ├── ServerInputPath.java            # one action's way to its owner: committed owner, that owner's routing, and the acknowledgement back
│   ├── PredictionReverts.java          # the predictions a given-up action left behind, corrected a few per tick
│   ├── ServerChunkInstall.java         # where an accepted cycle lands: one silent write per record and its boundary
│   └── ResultBroadcaster.java          # relays owner results to other players
├── handover/                           # handover.md
│   ├── HandoverCoordinator.java        # offer and adopt driver: readiness, stop, marker, install, commit, abort and its retry
│   ├── LocalDestination.java           # the real server's own destination role: holds the offer, attests readiness and installation
│   ├── HandBackMemberInstall.java      # writes one hand-back member into the real server's chunk and verifies it
│   ├── HandBackInstalls.java           # the real server's hand-back install seam: write at a paused tail, attest to the destination role
│   ├── HandBackRequests.java           # the hand-backs a trigger asked for, recorded off the tick thread and drained on it
│   ├── RequestedHandBacks.java         # the tick that drains them: one session once, bounded attempts per tick
│   ├── SessionHandBack.java            # begins the attempts that return everything one session owns, whole units only
│   ├── ZeroReachHandBacks.java         # a TPS window that closed with no reach left records a hand-back
│   ├── HandoverPeers.java              # the connection each simulation role is reached through, in process for the real server
│   ├── HandoverRelay.java              # the loopback frame format for one handover message between a client and its child
│   ├── TransferReservation.java        # reserves a unit during an attempt
│   ├── HandoverShadowVerification.java # optional post-commit comparison of the installed state with the new owner's digests
│   ├── ShadowDigests.java              # the real server's baseline digest of one member at the committed frontier
│   └── VerificationShadowManager.java  # planned: the shadow simulation the comparison will eventually read
├── entity/                             # entity-handover.md
│   ├── EntityOwnershipTracker.java     # entity/group to chunk-owner mapping
│   ├── EntityGroupOrder.java           # the order one group's members are written in
│   ├── EntityGroupInstall.java         # installs one group's members into a chunk's entity slots
│   ├── EntityGroupInstalls.java        # the groups mid-transfer, and which members are held
│   ├── EntityGroupStateProducer.java   # reads one group's complete state for a payload
│   ├── EntityGroupTransfers.java       # which group is on its way where, at which attempt
│   ├── EntityTransferCoordinator.java  # one dimension's group reconcile at a completed tick
│   ├── ServerEntityGroupDelivery.java  # routes a group payload to the destination session's connection
│   ├── ServerEntityGroupSlots.java     # the entity slots an install reads and writes
│   ├── ServerEntityRoster.java         # one dimension's entities at a completed boundary
│   └── ServerEntityStates.java         # one member's complete state, read out of the level
├── playerborder/                       # player-border-handover.md
│   ├── PlayerAuthorityTracker.java     # which simulator owns each player
│   ├── CrossingPredictor.java          # speed/direction prediction, warm standby trigger
│   ├── LedgerOwnerLookup.java          # committed chunk owner and generation for player policy
│   ├── PlayerBorderCoordinator.java    # the crossing decision and the standing set it is taken over
│   ├── PlayerBorderCrossingFeed.java   # the crossings a tick produced, handed on once
│   ├── PlayerBorderFreezes.java        # freeze on a crossing in, lift on a crossing home
│   ├── PlayerBorderMoves.java          # a player's movement between ticks, as a crossing sees it
│   ├── PlayerFreeze.java               # this server's one freeze table, its sessions and its counters
│   ├── PlayerStateRead.java            # a transfer read back whole, or refused
│   ├── PlayerStateInstall.java         # the whole-or-refuse apply, with rollback
│   ├── PlayerStateReturn.java          # the state coming home: ownership, install, unfreeze
│   ├── ServerPlayerStateTransfer.java  # the real player's state, read and sent down; what was sent
│   ├── ServerPlayerTarget.java         # a real player as the install sees them
│   ├── ServerPlayerPositionTarget.java # a real player as the position relay sees them
│   ├── PlayerPositionRelay.java        # a child's position for a frozen player, session-checked
│   ├── PlayerPositionApplier.java      # one position applied forward in time
│   ├── ChildSidePlayer.java            # the player a child simulates, and its simulation step
│   ├── ChildPlayerInput.java           # one tick's input onto that player
│   ├── ChildPlayerArrivals.java        # states that arrived, drained on the server thread
│   ├── ChildPlayerRelease.java         # what a release means for the player being simulated
│   ├── ChildPositionPublisher.java     # one position frame per tick, no repeats
│   ├── ChildPositionSender.java        # the child's join to the link: publish, and send the state home
│   └── SimulatedPlayerConnection.java  # the connection that goes nowhere
├── mixin/                              # the injections this mod needs, registered in coworld.mixins.json
│   ├── ServerPlayerFreezeMixin.java    # a frozen player's own tick
│   ├── ServerLevelFrozenPlayerMixin.java # a frozen player at the level's per-entity tick
│   ├── ServerPlayerMoveFreezeMixin.java # a frozen player's movement and world-changing packets
│   └── ServerPlayerInputMixin.java     # the marks the input path treats as external actions
├── redstone/                           # redstone.md
│   ├── BandFacts.java                  # captured native predicate answers, block-entity shapes and proposal facts
│   ├── BandFactSource.java             # version-specific fact plan, reader and shapes for one band
│   ├── BorderBandIndex.java            # versioned band summaries per boundary
│   ├── BorderTopology.java             # per-dimension index, chunk revisions and the accepted summary of each boundary side
│   ├── BandSummaryCodec.java           # packs one captured side into its wire form and back
│   ├── BandSteps.java                  # the one face-adjacent step inside the paired bands, shared by the rule families
│   ├── DependencyRuleRegistry.java     # versioned rule families per MC/mod set
│   ├── VanillaRuleRegistry.java        # the vanilla rule set and the registry built from it, with its rule version
│   ├── RedstoneRuleGate.java           # the server's one bound registry, built at start from the execution manifest's mod-set identity
│   ├── VanillaObserverRule.java        # partial vanilla observer watched-face update rule
│   ├── VanillaObserverRearNotificationRule.java # partial vanilla observer rear update paths
│   ├── VanillaDirectedSignalRule.java  # partial vanilla signal edges into diode inputs (incl. dust rear, comparator side), plus a torch's or redstone block's edge into any other receiver; the rest unresolved
│   ├── VanillaQuasiConnectivityRule.java # partial vanilla QC node above piston/sticky piston/dispenser/dropper, its eligible reads and separate notifications
│   ├── VanillaConductorRule.java       # partial vanilla conductor paths: a source's direct signal into a conductor, its weak power into dust, mechanisms and diode rear inputs, wall-attached support changes
│   ├── VanillaDustRule.java            # partial vanilla dust links: the horizontal link and the one-up/one-down links through the corner beside a wire
│   ├── VanillaPistonMoveFootprint.java # detached projection of a resolved piston proposal onto the border bands
│   ├── VanillaPistonMoveRule.java      # partial vanilla piston move: base/head, pushed and pulled cells, stationary observer inputs, cross-owner deferral
│   ├── VanillaNeighborNotificationRule.java # partial vanilla one-step neighbour notifications into reacting redstone components
│   ├── VanillaRepeaterComparatorRule.java # partial vanilla repeater/comparator paths: analog rear read, through-one-conductor analog read, side locking and comparison inputs, forward output
│   ├── RedstoneSetGraph.java           # connected components, set membership, size cap
│   ├── TopologyChangeDecision.java     # read-only consolidation classification for one proposed boundary
│   ├── ConsolidationSourcePlanner.java # groups consolidation members by committed source role
│   ├── capture/
│   │   ├── BandChangeTrigger.java      # marks a boundary dirty when a cell inside one of its bands changed
│   │   ├── BorderBandCaptureDriver.java # captures dirty border bands at the completed tick tail within a per-tick budget
│   │   ├── ResidentBorderBandCapture.java # reads one completed resident chunk's two-column band and its facts
│   │   ├── BandFactCanary.java        # startup pin of the certified predicate and accessor set against the running artifact
│   │   ├── ProbeGetter.java           # block getter over one fact's cells that fails on any other read
│   │   ├── VanillaBandFacts.java       # partial 26.3 band facts: certified blocks, shapes, dust shape-check cells
│   │   ├── NativePistonProposalAdapter.java # shares native proposal validation across detached and resident preflight
│   │   └── ResidentPositionCoverage.java # no-load coverage for one operation, corroborated by the updating holder
│   └── ConsolidationCoordinator.java   # merge/split/oversize consolidation onto server
├── rejoin/                             # rejoin.md
│   ├── ActiveCacheArea.java            # current-dimension cache coverage before TPS reduction
│   ├── CacheCompatibilityValidator.java # cache metadata vs versions/manifest hashes
│   └── ChunkHashComparer.java          # client hashes vs authoritative state
├── disconnect/                         # disconnect.md
│   ├── HeartbeatWatchdog.java          # disconnect_timeout_ticks from last heartbeat
│   ├── OwnershipReclaimer.java         # grace, then returns a disconnected owner's chunks
│   └── HandBackTracker.java            # confirms clean hand-back after grace ticks
└── arbitration/                        # multi-client-arbitration.md
    ├── ClaimArbiter.java               # first-come-first-served, nearer-player tiebreak
    ├── SessionTpsWindows.java         # non-overlapping sub-server TPS windows feeding the radius reduction
    ├── LedgerBackedArbitration.java   # detached complete-unit claim ranking and exact-offer eligibility recheck
    └── ArbitrationRoundReservations.java # detached end-of-tick ranking and ledger reservation
```

`CoWorld/src/main/resources/coworld.mixins.json` registers the two server keepalive mixins. The mod's one `fabric.mod.json` lists it with `"environment": "server"`. The common `coworld.adapter.mixins.json` registers the visibility-cache, composite-order and declared behavior-factory mixins under `common.mixin` for site 10. The single adapter manifest is `CoWorld/src/main/resources/coworld/adapter-manifest.json`.

## Client package

`CoWorld/src/main/java/gladiatorsarius/coworld/client/` (src/main sources, no client-only classes) and `CoWorld/src/client/java/gladiatorsarius/coworld/client/` (client-only). The `client` entrypoint runs only on the client.

```
client/                                 # src/main
├── config/
│   └── ClientSettings.java             # loads disk allowance, offloading preference and log level
├── log/
│   └── CoWorldLog.java                 # CoWorldClient logger, shared debug switch
├── handshake/                          # handshake.md
│   ├── HelloSender.java                # builds Hello with versions, allowance, cache metadata
│   └── SimulationDistanceSender.java   # reports a changed simulation distance after Accept, once per change
├── cache/                              # sync.md storage/identity, rejoin.md
│   ├── CacheDirectoryManager.java      # per server/world UUID cache dirs, pins
│   ├── CacheMetadata.java              # one cache dir's compatibility record: address, versions, revision, manifest
│   ├── ManifestValidator.java          # revalidates cached files against manifest hashes
│   ├── FileSyncReceiver.java           # safe-path atomic writes into the cache
│   └── CacheEvictor.java               # LRU eviction, use counters, disk allowance
├── sync/                               # sync.md, syncing-order.md client side
│   ├── SyncOrchestrator.java           # client side of phases 1-9
│   ├── ChunkInstallPipeline.java       # installs snapshot, then ordered deltas
│   └── BackgroundSyncManager.java      # view/background chunks, pauses on disk pressure
├── subserver/                          # client-server-bootstrap.md
│   ├── SubServerRuntime.java           # launch plan from the verified revision, mods, config, scaffold, token
│   ├── SubServerProcess.java           # child process, [subserver] log pump, start timeout, stop then kill
│   ├── SubServerLauncher.java          # production launcher: the plan in the cache directory, pipes for the pump
│   ├── SubServerTransport.java         # loopback link, launch-token handshake, framed payloads
│   ├── SubServerLifecycle.java         # documented stages, link reader, frame send, hand-back and shutdown
│   ├── ClientSubServerHost.java        # the client's one child: start, send, commit, hand back, close
│   ├── ClientSubServerLane.java        # starts the child for an accepted revision and installs its link
│   ├── ClientHandBacks.java            # hands the child back once per connection, off the client thread
│   ├── CleanShutdown.java              # holds a leave's connection close until the real server says the session owns nothing
│   ├── CleanShutdownGate.java          # the one place a close asks whether it may happen now
│   ├── SubServerHandoverRelay.java     # carries handover messages between the real server and this client's child
│   └── SubServerTpsMeter.java          # own completed ticks per elapsed second
├── deltasync/                          # delta-sync.md
│   ├── DeltaProducer.java              # per-tick change records with versions/generation
│   ├── HeartbeatEmitter.java           # exactly one heartbeat per completed cycle
│   ├── InputApplier.java               # applies sequenced outside inputs at tick boundary
│   ├── RemoteChunkApplier.java         # applies other owners' results to cached chunks
│   └── ResendHistory.java              # bounded retained cycles indexed by chunk version for resend
├── handover/                           # handover.md
│   ├── HandoverParticipant.java        # source/destination roles, readiness, final stop
│   └── ShadowVerifier.java             # optional non-authoritative shadow after commit
├── entity/                             # entity-handover.md
│   ├── EntityGroupTracker.java         # local membership/lead recompute (common math)
│   └── EntityTransferHandler.java      # captures/installs complete entity state
├── playerborder/                       # player-border-handover.md
│   ├── PlayerStandbySimulator.java     # warm standby for predicted crossings
│   └── PlayerAuthorityHandler.java     # sole-authority ticking, final-state handoff
└── redstone/                           # redstone.md
    └── BandSummaryProducer.java        # produces band summaries from owned chunks

client/                                 # src/client
├── CoWorldClientClient.java            # client entrypoint
├── ClientNetworkBridge.java            # client networking to the shared protocol
├── mixin/
│   ├── ClientLeaveHoldMixin.java       # holds the connection close a menu disconnect ends in, for the clean shutdown
│   └── ClientLeftDeliveryMixin.java    # lets the held leave's one answer past the closed packet listener
└── ShutdownProgressOverlay.java        # keeps the game open until hand-back confirms
```

## Server ownership tests

`CoWorld/src/test/java/gladiatorsarius/coworld/server/ownership/`:

- `ClaimEligibilityTest.java`: an unwon offer, an occupied member, missing facts, an untracked unit and a forgotten win all refuse.
- `LiveClaimFactsTest.java`: candidates, occupancy and owner positions from a sampled set of standing players, with readiness delegated to its seam.
- `ClaimRoundsTest.java`: a round over the live topology: the resolved component becomes the unit, an unresolved boundary or an uncaught-up session ranks nothing, and a reserved claim leaves the committed owner in place.
- `ConsolidationCancellationWorkTest.java`: detached timed-hold expiry, retry identity and terminal evidence.

## Shared tests

`CoWorld/src/test/java/gladiatorsarius/coworld/common/sync/CacheEvictionFlowTest.java` covers whole-directory eviction through the guard and the confirmed-byte credit, with temp cache directories.
`CoWorld/src/test/java/gladiatorsarius/coworld/common/sync/CacheEvictionGuardTest.java` covers whole-cache admission with temp directories and fake operations, without deleting cache data.
`CoWorld/src/test/java/gladiatorsarius/coworld/common/sync/WorldBootstrapStagingTest.java` covers the staged world copy, its frozen bytes, the save-generation, entry-set and source-symlink refusals, the store and allowance guards, the staged read-back refusal, and the open guards, with temp save and store directories.

## Notes

- `protocol/` and `hash/` exist only in the common package. The server and client packages import them, so packet formats and the canonical chunk hash cannot drift apart.
- The client side of the sub-server lives in the client package's `src/main`: it launches and supervises the child process and never touches client-only classes. The child runs the same jar as a real dedicated server, so its own role lives in the server package (`server/subserver`), which the dedicated server entrypoint selects through the reserved `coworld.role=subserver` property. Only the thin `ClientNetworkBridge` sits in `src/client`, because Fabric's client networking API is client-only.
- One `fabric.mod.json` with environment `*` declares three entrypoints: `main` (`CoWorldCommon`), `server` (`CoWorldServer`) and `client` (`CoWorldClientClient`). Separate mixin configs hold the server keepalive mixins, the common snapshot accessor and the client's leave hold (`coworld.client.mixins.json`, environment `client`).
- `CoWorld/` carries the template's own `README.md`, `LICENSE` (CC0), `.gitignore`, and `.gitattributes`, local to the project.
- The build needs JDK 25 (`./gradlew build` in `CoWorld/`). Template placeholders (description, authors, contact links) are unchanged from the generator.
- GitHub Actions workflows live in the repository root's `.github/workflows/`; CI invokes the `CoWorld/` wrapper from there.
