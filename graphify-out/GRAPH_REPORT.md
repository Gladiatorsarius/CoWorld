# Graph Report - CoWorld  (2026-12-26)

## Corpus Check
- 283 files · ~171,649 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 4710 nodes · 16744 edges · 228 communities (108 shown, 120 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 1665 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `be844af6`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- .reason
- net.minecraft.world.level.ChunkPos
- coremodel.md
- CoWorldCommon
- CompositeBehaviorMixin.java
- with
- .stage
- steps
- net.minecraft.world.entity.Entity
- Single implementation list
- Client server bootstrap
- ResidentChunkDeltaBindingTest.java
- Core model: live chunk simulation offloading
- .loadOrCreate
- OwnershipLedgerTest
- .decode
- AGENTS.md
- pull_request_template.md
- Syncing order
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- Decline
- dry_run
- Border-only connection detection
- ResidentOutputCycleFactsTest
- Ownership handover
- BrainCaptureTest
- EntityCaptureTest
- PingProber
- CoWorld
- net.minecraft.network.FriendlyByteBuf
- net.minecraft.world.entity.LivingEntity
- org.spongepowered.asm.mixin.Mixin
- SyncAttemptTest
- release_app.py
- AdapterManifestTest
- Delta sync
- FixedChunkCycleEnvelopeTest
- net.minecraft.server.level.ServerLevel
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- ArbitrationRoundReservationsTest
- Disconnect
- Server configuration
- Entity handover
- ClientSyncBridge
- java.nio.file.FileVisitResult
- BorderBandIndex
- BrainCapture
- ExtraCapture
- VillagerBehaviorCapture
- ResidentChunkDeltaBindingTest
- FixedChunkCycleFactsTest
- OneShotFixture
- Attempt
- ResidentChunkLightBoundary.java
- .project
- GoalCoverage
- ScheduledTickCapture
- CacheDeclarationTest
- .captureSelector
- ClaimArbiterTest
- ResidentChunkSourceOutputStagingTest
- .roots
- .prepare
- CycleEnvelopeCodecTest
- with
- SyncAttempt
- ServerSyncCoordinator
- SyncAdmission
- LedgerBackedArbitrationTest
- CoWorldServer.java
- SyncFilePart
- NavigationCapture
- CycleEnvelopeCodec
- .checkStandaloneData
- RngCaptureTest
- CachePublisher
- ChestInventoryRestore.java
- Offer
- .accepts
- .stagingPath
- assertequals
- ChunkDeltaReceiver
- ChunkSectionRestoreTest
- release.yml
- ResidentChunkSourceDriver
- Snapshot adapter
- AdmittedDeltaTest
- .executionRoots
- .rootCompound
- CompletedCyclesTest
- CoWorld release App rollout
- BackgroundSyncQueueTest
- HelloTest
- list
- Admission
- plan
- stage
- SyncSendLedger
- ConnectionSendMixin.java
- Bugs
- FixedChunkCycleRetentionTest
- .rejects
- AdapterAccessorTest
- AdapterManifestLoader
- .loadManifest
- Raw
- BlockEventCapture
- ObservedStopProjectionTest
- .resolve
- CanonicalWriter
- State
- Hosted release App pilot proposal, not started
- SensingCapture
- Scope
- CompletedCycles
- env
- CoWorld Handshake
- ClientSyncBridgeTest
- check
- .end
- SyncAllowance
- CycleResendAdmissionTest
- CanonicalNbtTest
- org.junit.jupiter.api.Test
- CompoundFrame
- net.minecraft.world.level.chunk.LevelChunk
- .replaceAtPausedTickTail
- land
- BlockEntityCapture
- ManifestEntry
- Initial sync
- Reader
- net.minecraft.network.protocol.common.custom.CustomPacketPayload
- OneShotAccess
- SourceHandoverFenceTest
- TpsGuardTest
- BlockEntityCaptureTest
- SetEntityLookTargetSometimesMixin.java
- SnapshotEntityGraphTest
- .hash
- EntityMemoryCapture
- PathCapture
- HandshakeHandler
- .stage
- testing.md
- .stage
- ClientNetworkBridge.java
- TokenBucketTest
- .stage
- Accept
- .project
- .select
- `random` compound
- .bind
- NativeSchedulerEligibility
- Phase
- .requireConsistent
- CoWorldLog
- Goal
- .preJoinDisconnectCancelsBindingEvenIfTheLiveProbeStillPasses
- CancelStatus
- BlockSnapshotRestore
- Root field mapping
- Handshake
- FieldAccessor
- `extra.block_events`
- CoWorldClientClient.java

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 113 edges
2. `SyncManifest` - 94 edges
3. `ManifestEntry` - 83 edges
4. `TransferUnit` - 80 edges
5. `BrainCaptureTest` - 69 edges
6. `CompletedCycles` - 61 edges
7. `RuntimeArtifact` - 61 edges
8. `AdapterManifestTest` - 56 edges
9. `FieldAccessor` - 53 edges
10. `LedgerBackedArbitrationTest` - 52 edges

## Surprising Connections (you probably didn't know these)
- `Exchange` --references--> `CoWorldPackets`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Compatibility and cache validity` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- ``subTickCount`` --references--> `TransferUnit`  [INFERRED]
  docs/adapter.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/types/TransferUnit.java
- `Server package` --references--> `CoWorldServer`  [INFERRED]
  docs/folder-structure.md → CoWorld/src/main/java/gladiatorsarius/coworld/server/CoWorldServer.java
- `Deterministic chunk order` --references--> `BackgroundSyncQueue`  [INFERRED]
  docs/sync.md → CoWorld/src/main/java/gladiatorsarius/coworld/server/syncorder/BackgroundSyncQueue.java

## Import Cycles
- None detected.

## Communities (228 total, 120 thin omitted)

### Community 1 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.06
Nodes (26): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows (+18 more)

### Community 3 - "CoWorldCommon"
Cohesion: 0.10
Nodes (18): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server package, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create) (+10 more)

### Community 4 - "CompositeBehaviorMixin.java"
Cohesion: 0.12
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 9 - "Single implementation list"
Cohesion: 0.10
Nodes (21): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+13 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Same-process mod environment, Start conditions, TPS guard

### Community 11 - "ResidentChunkDeltaBindingTest.java"
Cohesion: 0.08
Nodes (19): SlotState, ANDESITE, STONE, Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT (+11 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - ".loadOrCreate"
Cohesion: 0.17
Nodes (3): IdentityStore, SyncIdentity, IdentityStoreTest

### Community 14 - "OwnershipLedgerTest"
Cohesion: 0.14
Nodes (8): MemberView, Reservation, ReservationStatus, ACTIVE, CANCELING, EXPIRED_PENDING_RETIREMENT, UnitView, OwnershipLedgerTest

### Community 16 - "AGENTS.md"
Cohesion: 0.17
Nodes (10): Build and test, Commits, branches, pull requests, Design docs are the contract, Graphify code graph, Logging, Performance first, Project overview, Repository layout (+2 more)

### Community 17 - "pull_request_template.md"
Cohesion: 0.25
Nodes (7): Changes, Checklist, Linked issue, Performance, Summary, Testing, Type

### Community 18 - "Syncing order"
Cohesion: 0.18
Nodes (11): 1. Manifest and validation, 2. Runtime first, 3. Server setup, 4. World bootstrap and all player data, 5. Required chunk snapshots and catch-up, 6. Commit before ticking, 7. Background sync, 8. Continuous simulation cycle (+3 more)

### Community 19 - "net.minecraft.world.entity.ai.behavior.BehaviorControl"
Cohesion: 0.22
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Border-only connection detection"
Cohesion: 0.22
Nodes (9): Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Dependency-rule requirements, Minimum detector validation cases, Purpose, Redstone, Topology changes and moving machines (+1 more)

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "BrainCaptureTest"
Cohesion: 0.09
Nodes (5): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 27 - "PingProber"
Cohesion: 0.16
Nodes (4): PingProber, Echo, Pending, CoWorldLog

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 33 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 34 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.08
Nodes (16): AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetClosestHomeAsWalkTargetMixin, SetEntityLookTargetMixin (+8 more)

### Community 35 - "SyncAttemptTest"
Cohesion: 0.15
Nodes (3): CachePins, WriteQueue, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 41 - "net.minecraft.server.level.ServerLevel"
Cohesion: 0.15
Nodes (6): NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkSourceTrack, Started

### Community 42 - "SyncManifest"
Cohesion: 0.12
Nodes (3): RuntimeArtifact, SyncManifest, SyncManifestTest

### Community 43 - "Multi-client arbitration"
Cohesion: 0.33
Nodes (6): Distance and simultaneous claims, Eligible claims, How it interacts with the rest, Multi-client arbitration, The rule, What it's for

### Community 44 - "Player border handover"
Cohesion: 0.33
Nodes (6): Crossing tick, Ownership borders, Player border handover, Preparation, Teleport, What players see

### Community 45 - "Rejoin"
Cohesion: 0.33
Nodes (6): Active area and hashes, Canonical chunk hash, format 1, Compatibility, Purpose, Rejoin, Snapshot adapter schema status

### Community 46 - "ArbitrationRoundReservationsTest"
Cohesion: 0.21
Nodes (4): ArbitrationRoundReservations, Round, SubServer, ArbitrationRoundReservationsTest

### Community 47 - "Disconnect"
Cohesion: 0.40
Nodes (5): Cache reconciliation, Clean shutdown, Disconnect, Mid-transfer ownership, Ungraceful loss

### Community 48 - "Server configuration"
Cohesion: 0.50
Nodes (4): Admission and ownership, Performance and verification, Server configuration, Transfer and liveness

### Community 49 - "Entity handover"
Cohesion: 0.50
Nodes (4): Entity handover, Ownership and trigger, Related entities and block references, Tick ordering and state

### Community 51 - "ClientSyncBridge"
Cohesion: 0.17
Nodes (3): ClientSyncBridge, Play, Retention

### Community 52 - "java.nio.file.FileVisitResult"
Cohesion: 0.15
Nodes (6): SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>, UnsupportedEntryException

### Community 53 - "BorderBandIndex"
Cohesion: 0.05
Nodes (39): BorderBandIndex, Bands, Boundary, Chunk, Detection, Position, Revision, Status (+31 more)

### Community 54 - "BrainCapture"
Cohesion: 0.11
Nodes (4): BrainCapture, LiveMemories, Prepared, MovementBehaviorCapture

### Community 57 - "VillagerBehaviorCapture"
Cohesion: 0.18
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.20
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "FixedChunkCycleFactsTest"
Cohesion: 0.12
Nodes (3): ResidentOutputCycleFacts, Facts, FixedChunkCycleFactsTest

### Community 61 - "Attempt"
Cohesion: 0.22
Nodes (6): SourceHandoverFence, Attempt, Boundary, Cancellation, Entry, Frontier

### Community 62 - "ResidentChunkLightBoundary.java"
Cohesion: 0.06
Nodes (14): ChunkLightRestore, Layer, PublishedLightGate, Access, Busy, ResidentChunkLightBoundary, Access, View (+6 more)

### Community 63 - ".project"
Cohesion: 0.05
Nodes (32): InputDelivery, InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY (+24 more)

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.09
Nodes (6): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 66 - "CacheDeclarationTest"
Cohesion: 0.09
Nodes (14): CacheDeclaration, CacheDeclarationTest, 9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create), Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities (+6 more)

### Community 68 - "ClaimArbiterTest"
Cohesion: 0.19
Nodes (3): Claimant, Position, ClaimArbiterTest

### Community 70 - ".roots"
Cohesion: 0.11
Nodes (12): ExecutionRoot, ExecutionSnapshot, ManifestBuilder, ChangedDuringBuildException, EntryBudget, FileHasher, Stamp, SelectedRoots (+4 more)

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.10
Nodes (12): Pin, ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE (+4 more)

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.17
Nodes (3): CoWorldServer, ServerSyncCoordinator, Session

### Community 76 - "SyncAdmission"
Cohesion: 0.10
Nodes (9): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+1 more)

### Community 77 - "LedgerBackedArbitrationTest"
Cohesion: 0.17
Nodes (4): LedgerBackedArbitration, MemberSample, Sample, LedgerBackedArbitrationTest

### Community 79 - "SyncFilePart"
Cohesion: 0.15
Nodes (3): SyncFilePart, ClientSyncReceiver, ClientSyncReceiverTest

### Community 81 - "CycleEnvelopeCodec"
Cohesion: 0.14
Nodes (3): Change, CycleEnvelopeCodec, Limits

### Community 83 - "RngCaptureTest"
Cohesion: 0.05
Nodes (11): RngCapture, Partition, Partitions, PartitionState, PositionRandom, State, ChunkSnapshotCaptureTest, RngCaptureTest (+3 more)

### Community 84 - "CachePublisher"
Cohesion: 0.16
Nodes (3): CachePublisher, SimpleFileVisitor<>, SyncFailure

### Community 86 - "Offer"
Cohesion: 0.18
Nodes (18): OwnershipLedger, Abort, Attempt, Boundary, Chunk, Commit, Committed, FinalState (+10 more)

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.14
Nodes (15): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED, Delta (+7 more)

### Community 91 - "ChunkSectionRestoreTest"
Cohesion: 0.14
Nodes (5): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, ChunkSectionRestoreTest, HolderOwner<>

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "ResidentChunkSourceDriver"
Cohesion: 0.14
Nodes (9): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Pending, Sink, ResidentChunkSourceOutputStaging (+1 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.12
Nodes (16): Block entities and pistons, Fail-closed rules, Identity and versioning, Labels used in this document, Manifest structure, Mapping principles, Native source capture entry point, Neighbor updates (+8 more)

### Community 97 - ".rootCompound"
Cohesion: 0.12
Nodes (3): CanonicalReader, Limits, CanonicalReaderTest

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.26
Nodes (4): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest

### Community 105 - "Admission"
Cohesion: 0.15
Nodes (12): Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE, INVALID (+4 more)

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 109 - "ConnectionSendMixin.java"
Cohesion: 0.26
Nodes (3): ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 111 - "FixedChunkCycleRetentionTest"
Cohesion: 0.15
Nodes (7): FixedChunkCycleRetention, Result, ScopeState, CHANGING, FIXED_ACTIVE, PAUSED, FixedChunkCycleRetentionTest

### Community 113 - "AdapterAccessorTest"
Cohesion: 0.16
Nodes (3): MethodAccessor, AdapterAccessorTest, Fixture

### Community 114 - "AdapterManifestLoader"
Cohesion: 0.19
Nodes (5): DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader

### Community 120 - ".resolve"
Cohesion: 0.17
Nodes (10): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+2 more)

### Community 122 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - "Scope"
Cohesion: 0.08
Nodes (7): ResidentChunkSnapshotInstall, ExpectedBaseline, Boundary, Scope, ChunkCatchUpSession, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 126 - "CompletedCycles"
Cohesion: 0.11
Nodes (14): CompletedCycles, BaselineFence, Boundary, Candidate, Chunk, Frontier, Group, Header (+6 more)

### Community 127 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 130 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 131 - ".end"
Cohesion: 0.13
Nodes (3): BlockCapture, ChunkSnapshotCapture, BlockCaptureTest

### Community 134 - "CycleResendAdmissionTest"
Cohesion: 0.18
Nodes (3): CycleResendHistory, Batch, CycleResendAdmissionTest

### Community 136 - "org.junit.jupiter.api.Test"
Cohesion: 0.07
Nodes (5): CycleResendHistoryTest, CanonicalWriterTest, ProtocolVersionTest, CachePinsTest, ChunkCatchUpSessionTest

### Community 137 - "CompoundFrame"
Cohesion: 0.23
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 138 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.06
Nodes (3): ResidentChunkBlockRestore, ResidentChunkDeltaInstall, ChunkCatchUp

### Community 139 - ".replaceAtPausedTickTail"
Cohesion: 0.24
Nodes (3): ResidentChunkMetadataRestore, MapRows, ResidentChunkMetadataRestoreTest

### Community 140 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 143 - "Initial sync"
Cohesion: 0.20
Nodes (10): Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync, Mod-state policy, Mods, config, runtime and world scope, Order, Purpose (+2 more)

### Community 146 - "OneShotAccess"
Cohesion: 0.11
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 167 - "HandshakeHandler"
Cohesion: 0.09
Nodes (8): CoWorldConfig, HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, SessionManager

### Community 180 - ".stage"
Cohesion: 0.34
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 182 - ".stage"
Cohesion: 0.26
Nodes (3): ChunkTerrainRestore, Staged, ChunkTerrainRestoreTest

### Community 183 - "ClientNetworkBridge.java"
Cohesion: 0.16
Nodes (3): ClientNetworkBridge, ClientSettings, HelloSender

### Community 204 - ".project"
Cohesion: 0.25
Nodes (3): StoppedReceipt, ObservedStopProjection, StopAttemptBinding

### Community 206 - "`random` compound"
Cohesion: 0.40
Nodes (5): Capture and restore, Exact encoding, Partition model, `random` compound, Tests

### Community 208 - "NativeSchedulerEligibility"
Cohesion: 0.22
Nodes (7): NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS, NOT_RESIDENT, WRONG_THREAD, Native scheduler and dispatcher eligibility

### Community 209 - "Phase"
Cohesion: 0.25
Nodes (8): Phase, ARMED, CANCEL_PENDING, CANCELED, OPEN, REVOKED, STOPPED, SUPPRESSED

### Community 211 - "CoWorldLog"
Cohesion: 0.12
Nodes (4): CoWorldLog, CoWorldLog, CoWorldLogTest, Verified native shape

### Community 212 - "Goal"
Cohesion: 0.29
Nodes (6): Goal, Accessors and mixins, Entities and AI, Goal-class coverage, Persisted vs transient, V1 mob coverage

### Community 214 - "CancelStatus"
Cohesion: 0.40
Nodes (5): CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED, NEEDS_NATIVE

### Community 216 - "Root field mapping"
Cohesion: 0.50
Nodes (4): Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks

### Community 217 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 218 - "FieldAccessor"
Cohesion: 0.10
Nodes (5): AdapterAccessor, FieldAccessor, Mismatch, NativeScheduledTickBoundary, Timing

### Community 219 - "`extra.block_events`"
Cohesion: 0.50
Nodes (4): Boundary contract, Encoding and restore, `extra.block_events`, Verified native shape

## Knowledge Gaps
- **97 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+92 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 722 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **120 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `CanonicalWriter` connect `CanonicalWriter` to `net.minecraft.server.level.ServerLevel`, `ExtraCapture`, `ResidentChunkLightBoundary.java`, `ScheduledTickCapture`, `RngCaptureTest`, `.rootCompound`, `list`, `BlockEventCapture`, `.end`, `org.junit.jupiter.api.Test`, `CompoundFrame`?**
  _High betweenness centrality (0.029) - this node is a cross-community bridge._
- **Are the 30 inferred relationships involving `CanonicalWriter` (e.g. with `.canonical()` and `.applyNextAtPausedTickTail()`) actually correct?**
  _`CanonicalWriter` has 30 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _97 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `.reason` be split into smaller, more focused modules?**
  _Cohesion score 0.13 - nodes in this community are weakly interconnected._
- **Why does `CacheDeclaration` connect `CacheDeclarationTest` to `net.minecraft.network.FriendlyByteBuf`, `assertequals`, `HelloTest`, `ManifestEntry`, `ClientNetworkBridge.java`, `Handshake`?**
  _High betweenness centrality (0.022) - this node is a cross-community bridge._
- **Should `net.minecraft.world.level.ChunkPos` be split into smaller, more focused modules?**
  _Cohesion score 0.05898876404494382 - nodes in this community are weakly interconnected._
- **Why does `SyncAttempt` connect `SyncAttempt` to `SyncAttemptTest`, `SyncManifest`, `ClientSyncBridge`, `SyncFilePart`, `assertequals`, `ClientSyncBridgeTest`, `SyncAllowance`, `net.minecraft.network.protocol.common.custom.CustomPacketPayload`?**
  _High betweenness centrality (0.021) - this node is a cross-community bridge._