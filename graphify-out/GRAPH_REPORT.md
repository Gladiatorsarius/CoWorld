# Graph Report - CoWorld  (2026-12-26)

## Corpus Check
- 275 files · ~167,851 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 4567 nodes · 16196 edges · 211 communities (100 shown, 111 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 1652 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `8f6b72fc`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- .select
- ClaimArbiterTest
- coremodel.md
- CoWorldCommon
- ClientNetworkBridge.java
- with
- BlockEntityCapture
- steps
- net.minecraft.nbt.CompoundTag
- Single implementation list
- Client server bootstrap
- ResidentChunkDeltaBindingTest.java
- Core model: live chunk simulation offloading
- .loadOrCreate
- OwnershipLedger
- net.minecraft.network.FriendlyByteBuf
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
- org.spongepowered.asm.mixin.Mixin
- PingProber
- CoWorld
- HelloTest
- net.minecraft.world.entity.LivingEntity
- AdapterAccessorTest
- SyncAttemptTest
- release_app.py
- AdapterManifestTest
- Delta sync
- Phase
- net.minecraft.nbt.Tag
- net.minecraft.server.level.ServerLevel
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- ArbitrationRoundReservationsTest
- Disconnect
- Server configuration
- Entity handover
- ClientSyncBridgeTest
- .stage
- ArbitrationRoundReservationsTest.java
- BrainCapture
- ExtraCapture
- Boundary
- VillagerBehaviorCapture
- ResidentChunkDeltaBindingTest
- ServerSyncCoordinator.java
- .replaceAtPausedTickTail
- Attempt
- ResidentChunkLightBoundary.java
- .project
- GoalCoverage
- NativeScheduledQueueRestoreTest
- .rejects
- .captureSelector
- RngCaptureTest
- ResidentChunkSourceOutputStagingTest
- .roots
- OneShotFixture
- CycleEnvelopeCodecTest
- with
- CachePins
- ServerSyncCoordinator
- ExecutionSource
- LedgerBackedArbitrationTest
- TransferUnit
- .reason
- NavigationCapture
- ChunkSectionRestoreTest
- SnapshotEntityGraph
- State
- CachePublisher
- .replaceAtPausedTickTail
- Offer
- CoWorldPackets
- .stagingPath
- SyncWireTest
- ChunkDeltaReceiver
- SnapshotEnvelopeBatch
- release.yml
- ResidentChunkSourceDriver
- Snapshot adapter
- AdmittedDeltaTest
- CycleEnvelopeCodec
- .applyNextAtPausedTickTail
- CompletedCyclesTest
- CoWorld release App rollout
- BackgroundSyncQueueTest
- net.minecraft.world.level.ChunkPos
- EntityCaptureTest
- plan
- stage
- SyncSendLedger
- CompositeBehaviorMixin.java
- Bugs
- .get
- .checkStandaloneData
- SyncAttempt
- .stage
- UnknownRandomSource
- Raw
- BlockEventCapture
- Partition
- .resolve
- CanonicalWriter
- ClientSyncBridge
- Hosted release App pilot proposal, not started
- SensingCapture
- CanonicalReader
- CompletedCycles
- env
- CoWorld Handshake
- ManifestBuilder
- check
- .end
- SyncAllowance
- CycleResendAdmissionTest
- CanonicalNbtTest
- org.junit.jupiter.api.Test
- CompoundFrame
- .replaceAtPausedTickTail
- land
- .stage
- ChunkCatchUpSession
- .stage
- Reader
- State
- OneShotStateMixin
- Technical Plan (Architecture)
- TpsGuardTest
- ScheduledTickCaptureTest
- CoWorldServer.java
- SnapshotEntityGraphTest
- .hash
- .rootCompound
- PathCapture
- CoWorldConfig
- PingProber.java
- Handshake
- net.minecraft.world.level.chunk.LevelChunk
- .requireSamePlainMetadata
- testing.md
- CoWorldLog
- SyncAdmission
- TokenBucketTest
- .installFirstAtPausedTickTail
- ScheduledTickCapture
- LedgerBackedArbitration.java
- net.minecraft.world.level.block.Block
- .putString
- Alternatives Considered

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 113 edges
2. `SyncManifest` - 94 edges
3. `ManifestEntry` - 83 edges
4. `TransferUnit` - 78 edges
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
- `9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Hello validation and cache handoff` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Packet and component responsibilities` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java

## Import Cycles
- None detected.

## Communities (211 total, 111 thin omitted)

### Community 1 - "ClaimArbiterTest"
Cohesion: 0.12
Nodes (13): ClaimArbiter, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner, Position (+5 more)

### Community 3 - "CoWorldCommon"
Cohesion: 0.09
Nodes (19): CoWorldClientClient, CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server package (+11 more)

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.13
Nodes (3): BlockEntityCapture, PistonState, BlockEntityCaptureTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 9 - "Single implementation list"
Cohesion: 0.09
Nodes (22): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+14 more)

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
Cohesion: 0.18
Nodes (3): IdentityStore, SyncIdentity, IdentityStoreTest

### Community 14 - "OwnershipLedger"
Cohesion: 0.11
Nodes (16): OwnershipLedger, Abort, Attempt, Boundary, Chunk, Commit, Committed, FinalState (+8 more)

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
Cohesion: 0.19
Nodes (4): CompositeBehaviorCapture, TimedBehaviorCapture, Slot, Timing

### Community 20 - "Decline"
Cohesion: 0.13
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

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
Nodes (6): Prepared, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.06
Nodes (20): OneShotAccess, AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, PiglinAiMixin, RandomStrollMixin (+12 more)

### Community 27 - "PingProber"
Cohesion: 0.11
Nodes (5): HandshakeHandler, PingProber, Echo, Pending, SessionManager

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - "HelloTest"
Cohesion: 0.14
Nodes (3): Hello, Check, HelloTest

### Community 33 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.19
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 34 - "AdapterAccessorTest"
Cohesion: 0.10
Nodes (5): AdapterAccessor, MethodAccessor, Mismatch, AdapterAccessorTest, Fixture

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 37 - "AdapterManifestTest"
Cohesion: 0.05
Nodes (9): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, SnapshotAdapter, Envelope (+1 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 39 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, PREPARING, READY, STOP_REQUESTED, STOPPED

### Community 41 - "net.minecraft.server.level.ServerLevel"
Cohesion: 0.24
Nodes (4): NativeTailCapture, Cancellation, Captured, Pending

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
Cohesion: 0.19
Nodes (5): ArbitrationRoundReservations, Round, Claimant, SubServer, ArbitrationRoundReservationsTest

### Community 47 - "Disconnect"
Cohesion: 0.40
Nodes (5): Cache reconciliation, Clean shutdown, Disconnect, Mid-transfer ownership, Ungraceful loss

### Community 48 - "Server configuration"
Cohesion: 0.50
Nodes (4): Admission and ownership, Performance and verification, Server configuration, Transfer and liveness

### Community 49 - "Entity handover"
Cohesion: 0.50
Nodes (4): Entity handover, Ownership and trigger, Related entities and block references, Tick ordering and state

### Community 53 - "ArbitrationRoundReservationsTest.java"
Cohesion: 0.05
Nodes (40): BorderBandIndex, Bands, Boundary, Chunk, Detection, Position, Revision, Status (+32 more)

### Community 54 - "BrainCapture"
Cohesion: 0.09
Nodes (5): BrainCapture, LiveMemories, EntityMemoryCapture, Binding, MovementBehaviorCapture

### Community 56 - "Boundary"
Cohesion: 0.11
Nodes (4): Boundary, Delta, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 57 - "VillagerBehaviorCapture"
Cohesion: 0.16
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.19
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "ServerSyncCoordinator.java"
Cohesion: 0.05
Nodes (5): SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart, CacheUsage

### Community 61 - "Attempt"
Cohesion: 0.09
Nodes (20): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+12 more)

### Community 62 - "ResidentChunkLightBoundary.java"
Cohesion: 0.06
Nodes (13): ChunkLightRestore, Layer, PublishedLightGate, Access, Busy, ResidentChunkLightBoundary, Access, View (+5 more)

### Community 63 - ".project"
Cohesion: 0.05
Nodes (32): InputDelivery, InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY (+24 more)

### Community 66 - ".rejects"
Cohesion: 0.11
Nodes (4): CacheDeclaration, ManifestEntry, CacheDeclarationTest, ManifestEntryTest

### Community 69 - "ResidentChunkSourceOutputStagingTest"
Cohesion: 0.17
Nodes (7): Attempt, Changed, CheckedUnchanged, Output, ResidentChunkSourceOutputStaging, Stage, ResidentChunkSourceOutputStagingTest

### Community 70 - ".roots"
Cohesion: 0.18
Nodes (7): ExecutionRoot, ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "CachePins"
Cohesion: 0.16
Nodes (4): CachePins, ExecutionFileInspection, Details, CachePinsTest

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.19
Nodes (3): ServerSyncCoordinator, Session, ServerSyncCoordinatorTest

### Community 76 - "ExecutionSource"
Cohesion: 0.14
Nodes (4): ExecutionSource, FrozenExecutionSource, PartSource, SyncFailure

### Community 77 - "LedgerBackedArbitrationTest"
Cohesion: 0.16
Nodes (5): LedgerBackedArbitration, MemberSample, Sample, View, LedgerBackedArbitrationTest

### Community 78 - "TransferUnit"
Cohesion: 0.20
Nodes (3): TransferUnit, Ranked, TransferUnitTest

### Community 81 - "ChunkSectionRestoreTest"
Cohesion: 0.14
Nodes (5): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, ChunkSectionRestoreTest, HolderOwner<>

### Community 82 - "SnapshotEntityGraph"
Cohesion: 0.57
Nodes (3): SnapshotEntityGraph, Member, Row

### Community 86 - "Offer"
Cohesion: 0.28
Nodes (3): Offer, StopAttemptBinding, StopAttemptBindingTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.12
Nodes (14): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED, ChunkDeltaReceiver (+6 more)

### Community 91 - "SnapshotEnvelopeBatch"
Cohesion: 0.13
Nodes (8): ResidentChunkBlockRestore, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow, TickRows

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.06
Nodes (33): NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS, NOT_RESIDENT, WRONG_THREAD, Goal, Accessors and mixins (+25 more)

### Community 96 - "CycleEnvelopeCodec"
Cohesion: 0.15
Nodes (5): Change, Group, Target, CycleEnvelopeCodec, Limits

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.15
Nodes (13): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+5 more)

### Community 104 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.07
Nodes (3): ResidentChunkDeltaInstall, INSTANCE, ChunkSnapshotCaptureTest

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 109 - "CompositeBehaviorMixin.java"
Cohesion: 0.13
Nodes (5): CompositeBehaviorAccess, CompositeBehaviorMixin, ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 113 - "SyncAttempt"
Cohesion: 0.09
Nodes (11): Pin, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE, COMMITTING, RETIRED (+3 more)

### Community 114 - ".stage"
Cohesion: 0.34
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 120 - ".resolve"
Cohesion: 0.15
Nodes (10): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+2 more)

### Community 122 - "ClientSyncBridge"
Cohesion: 0.13
Nodes (6): ClientNetworkBridge, ClientSyncBridge, Play, Retention, ClientSettings, HelloSender

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 126 - "CompletedCycles"
Cohesion: 0.07
Nodes (24): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+16 more)

### Community 127 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 128 - "CoWorld Handshake"
Cohesion: 0.17
Nodes (12): Additional Resources, CoWorld Handshake, Detailed Implementation Plan, Future Improvements, Goals, Non-Functional Requirements, Non-Goals, Open Questions (+4 more)

### Community 129 - "ManifestBuilder"
Cohesion: 0.09
Nodes (11): SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>, ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget (+3 more)

### Community 130 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 134 - "CycleResendAdmissionTest"
Cohesion: 0.19
Nodes (3): CycleResendHistory, Batch, CycleResendAdmissionTest

### Community 136 - "org.junit.jupiter.api.Test"
Cohesion: 0.05
Nodes (7): CycleResendHistoryTest, CanonicalWriterTest, NativeScheduledTickBoundaryTest, ProtocolVersionTest, ChunkCatchUpSessionTest, ExecutionSourceTest, SyncAdmissionTest

### Community 137 - "CompoundFrame"
Cohesion: 0.17
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 139 - ".replaceAtPausedTickTail"
Cohesion: 0.24
Nodes (3): ResidentChunkMetadataRestore, MapRows, ResidentChunkMetadataRestoreTest

### Community 140 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 141 - ".stage"
Cohesion: 0.24
Nodes (4): ChunkTerrainRestore, Staged, ChunkTerrainRestoreTest, `extra` chunk metadata

### Community 142 - "ChunkCatchUpSession"
Cohesion: 0.18
Nodes (5): ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 145 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 146 - "OneShotStateMixin"
Cohesion: 0.12
Nodes (4): DoorInteraction, TriggerGateAccess, InteractWithDoorMixin, OneShotStateMixin

### Community 147 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 170 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 179 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.13
Nodes (8): Baseline, Pending, Sink, ResidentChunkSourceTrack, Started, Partitions, ChunkCatchUp, Scope

### Community 183 - "CoWorldLog"
Cohesion: 0.09
Nodes (10): CoWorldLog, CoWorldLog, CoWorldLog, CoWorldLogTest, Capture and restore, Exact encoding, Partition model, `random` compound (+2 more)

### Community 184 - "SyncAdmission"
Cohesion: 0.18
Nodes (6): SyncAdmission, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 202 - ".installFirstAtPausedTickTail"
Cohesion: 0.22
Nodes (7): ResidentChunkSnapshotInstall, ExpectedBaseline, Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks, Snapshot and delta ordering

### Community 205 - "LedgerBackedArbitration.java"
Cohesion: 0.25
Nodes (4): ReservationStatus, ACTIVE, CANCELING, EXPIRED_PENDING_RETIREMENT

### Community 208 - "Alternatives Considered"
Cohesion: 0.33
Nodes (6): Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered

## Knowledge Gaps
- **95 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+90 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 702 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **111 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `CanonicalWriter` connect `CanonicalWriter` to `ExtraCapture`, `ResidentChunkLightBoundary.java`, `State`, `.applyNextAtPausedTickTail`, `net.minecraft.world.level.ChunkPos`, `BlockEventCapture`, `.end`, `org.junit.jupiter.api.Test`, `CompoundFrame`, `.rootCompound`, `net.minecraft.world.level.chunk.LevelChunk`, `ScheduledTickCapture`, `.putString`?**
  _High betweenness centrality (0.028) - this node is a cross-community bridge._
- **Are the 30 inferred relationships involving `CanonicalWriter` (e.g. with `.canonical()` and `.applyNextAtPausedTickTail()`) actually correct?**
  _`CanonicalWriter` has 30 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _95 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ClaimArbiterTest` be split into smaller, more focused modules?**
  _Cohesion score 0.12188552188552189 - nodes in this community are weakly interconnected._
- **Why does `TransferUnit` connect `TransferUnit` to `ClaimArbiterTest`, `OwnershipLedger`, `AdapterManifestTest`, `ArbitrationRoundReservationsTest`, `ArbitrationRoundReservationsTest.java`, `Attempt`, `LedgerBackedArbitrationTest`, `SnapshotEntityGraph`, `Offer`, `SnapshotEnvelopeBatch`, `Snapshot adapter`, `.applyNextAtPausedTickTail`, `net.minecraft.world.level.ChunkPos`, `.checkStandaloneData`, `assertequals`, `SnapshotEntityGraphTest`, `net.minecraft.world.level.chunk.LevelChunk`, `.installFirstAtPausedTickTail`, `LedgerBackedArbitration.java`?**
  _High betweenness centrality (0.021) - this node is a cross-community bridge._
- **Should `CoWorldCommon` be split into smaller, more focused modules?**
  _Cohesion score 0.08547008547008547 - nodes in this community are weakly interconnected._
- **Why does `FieldAccessor` connect `net.minecraft.nbt.Tag` to `BlockEntityCapture`, `net.minecraft.nbt.CompoundTag`, `net.minecraft.world.entity.ai.behavior.BehaviorControl`, `AdapterAccessorTest`, `GoalCoverage.java`, `BrainCapture`, `ExtraCapture`, `VillagerBehaviorCapture`, `ResidentChunkLightBoundary.java`, `GoalCoverage`, `OneShotFixture`, `NavigationCapture`, `.replaceAtPausedTickTail`, `net.minecraft.nbt.ListTag`, `net.minecraft.world.level.ChunkPos`, `.get`, `BlockEventCapture`, `SensingCapture`, `TimedBehaviorCapture.java`, `PingProber.java`, `ScheduledTickCapture`, `.field`?**
  _High betweenness centrality (0.020) - this node is a cross-community bridge._