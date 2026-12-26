# Graph Report - CoWorld  (2026-12-26)

## Corpus Check
- 281 files · ~170,767 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 4680 nodes · 16648 edges · 210 communities (103 shown, 107 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 1664 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `125d6464`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- .reason
- TransferUnit
- coremodel.md
- CoWorldCommon
- OneShotStateMixin
- with
- BlockEntityCapture
- steps
- net.minecraft.nbt.CompoundTag
- Single implementation list
- Client server bootstrap
- ResidentChunkDeltaBindingTest.java
- Core model: live chunk simulation offloading
- .loadOrCreate
- Offer
- HelloTest
- AGENTS.md
- pull_request_template.md
- Syncing order
- .get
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
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- SyncAttemptTest
- release_app.py
- AdapterManifestTest
- Delta sync
- FixedChunkCycleEnvelopeTest
- net.minecraft.world.level.chunk.LevelChunk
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
- ArbitrationRoundReservationsTest.java
- BrainCapture
- ExtraCapture
- Scope
- VillagerBehaviorCapture
- ResidentChunkDeltaBindingTest
- FixedChunkCycleFactsTest
- OneShotFixture
- Attempt
- ChunkSectionRestoreTest
- .project
- GoalCoverage
- ScheduledTickCapture
- .rejects
- .captureSelector
- Partitions
- ResidentChunkSourceOutputStagingTest
- .roots
- .prepare
- CycleEnvelopeCodecTest
- with
- SyncAttempt
- ServerSyncCoordinator
- ExecutionSource
- LedgerBackedArbitrationTest
- .put
- ClientSyncReceiver
- NavigationCapture
- PublishedLightGate
- .checkStandaloneData
- RngCaptureTest
- CachePublisher
- .installFirstAtPausedTickTail
- State
- CoWorldPacketsValidationTest
- .stagingPath
- ServerSyncCoordinator.java
- ChunkDeltaReceiver
- net.minecraft.core.BlockPos
- release.yml
- ResidentChunkSourceDriver
- Snapshot adapter
- AdmittedDeltaTest
- .buildManifest
- Limits
- CompletedCyclesTest
- CoWorld release App rollout
- net.minecraft.world.level.ChunkPos
- uuid
- Admission
- plan
- stage
- SyncSendLedger
- org.spongepowered.asm.mixin.Mixin
- Bugs
- net.minecraft.world.entity.ai.Brain
- SyncWireTest
- .field
- CanonicalReader
- Alternatives Considered
- Raw
- BlockEventCapture
- Phase
- .resolve
- CanonicalWriter
- State
- Hosted release App pilot proposal, not started
- SensingCapture
- ChunkDeltaReceiverTest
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
- ResidentChunkSourceTrack
- .declinesUnknownLegacySubclass
- Initial sync
- Reader
- State
- OneShotAccess
- Technical Plan (Architecture)
- TpsGuardTest
- .requireSamePlainMetadata
- SetEntityLookTargetSometimesMixin.java
- SnapshotEntityGraphTest
- .hash
- net.minecraft.world.entity.Entity
- PathCapture
- CoWorldConfig
- testing.md
- .register
- CachePins
- TokenBucketTest
- `random` compound
- UnknownRandomSource
- CoWorldLog
- RngCapture
- Handshake
- FieldAccessor
- State
- Publication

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
- `9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Hello validation and cache handoff` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Packet and component responsibilities` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java

## Import Cycles
- None detected.

## Communities (210 total, 107 thin omitted)

### Community 0 - ".reason"
Cohesion: 0.10
Nodes (4): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest, SyncAdmissionTest

### Community 1 - "TransferUnit"
Cohesion: 0.09
Nodes (17): TransferUnit, ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE (+9 more)

### Community 3 - "CoWorldCommon"
Cohesion: 0.09
Nodes (19): CoWorldClientClient, CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server package (+11 more)

### Community 4 - "OneShotStateMixin"
Cohesion: 0.14
Nodes (3): TriggerGateAccess, OneShotStateMixin, TriggerGateMixin

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.10
Nodes (5): BlockEntityCapture, PistonState, ChunkBlockEntityRestore, BlockEntityCaptureTest, ChunkBlockEntityRestoreTest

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
Cohesion: 0.09
Nodes (19): SlotState, ANDESITE, STONE, Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT (+11 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 14 - "Offer"
Cohesion: 0.07
Nodes (30): OwnershipLedger, Abort, Attempt, Boundary, Chunk, Commit, Committed, FinalState (+22 more)

### Community 15 - "HelloTest"
Cohesion: 0.08
Nodes (3): Hello, HelloTest, Wire

### Community 16 - "AGENTS.md"
Cohesion: 0.17
Nodes (10): Build and test, Commits, branches, pull requests, Design docs are the contract, Graphify code graph, Logging, Performance first, Project overview, Repository layout (+2 more)

### Community 17 - "pull_request_template.md"
Cohesion: 0.25
Nodes (7): Changes, Checklist, Linked issue, Performance, Summary, Testing, Type

### Community 18 - "Syncing order"
Cohesion: 0.18
Nodes (11): 1. Manifest and validation, 2. Runtime first, 3. Server setup, 4. World bootstrap and all player data, 5. Required chunk snapshots and catch-up, 6. Commit before ticking, 7. Background sync, 8. Continuous simulation cycle (+3 more)

### Community 19 - ".get"
Cohesion: 0.17
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

### Community 20 - "Decline"
Cohesion: 0.12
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
Cohesion: 0.14
Nodes (5): Prepared, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, TestBrain

### Community 27 - "PingProber"
Cohesion: 0.14
Nodes (4): HandshakeHandler, PingProber, Echo, Pending

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 33 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 34 - "net.minecraft.world.entity.ai.behavior.BehaviorControl"
Cohesion: 0.14
Nodes (5): AcquirePoiMixin, SetClosestHomeAsWalkTargetMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 37 - "AdapterManifestTest"
Cohesion: 0.05
Nodes (9): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, SnapshotAdapter, Envelope (+1 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 41 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.12
Nodes (11): ChunkSnapshotCapture, NativeTailCapture, Cancellation, Captured, Pending, NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH (+3 more)

### Community 42 - "SyncManifest"
Cohesion: 0.11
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
Cohesion: 0.22
Nodes (3): ArbitrationRoundReservations, Round, ArbitrationRoundReservationsTest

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
Cohesion: 0.14
Nodes (5): ClientSyncBridge, Play, Retention, ClientSyncBridgeTest, Link

### Community 52 - "java.nio.file.FileVisitResult"
Cohesion: 0.21
Nodes (4): SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>

### Community 53 - "ArbitrationRoundReservationsTest.java"
Cohesion: 0.05
Nodes (40): BorderBandIndex, Bands, Boundary, Chunk, Detection, Position, Revision, Status (+32 more)

### Community 56 - "Scope"
Cohesion: 0.16
Nodes (7): ChunkCatchUp, Boundary, Delta, Scope, ChunkCatchUpSession, Pending, ChunkCatchUpTest

### Community 57 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.21
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "FixedChunkCycleFactsTest"
Cohesion: 0.12
Nodes (3): ResidentOutputCycleFacts, Facts, FixedChunkCycleFactsTest

### Community 61 - "Attempt"
Cohesion: 0.06
Nodes (23): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+15 more)

### Community 62 - "ChunkSectionRestoreTest"
Cohesion: 0.05
Nodes (16): ChunkHeightmapRestore, Layer, ChunkLightRestore, Layer, ChunkTerrainRestore, Staged, ResidentChunkLightBoundary, Access (+8 more)

### Community 63 - ".project"
Cohesion: 0.05
Nodes (32): InputDelivery, InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY (+24 more)

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.06
Nodes (10): BlockSnapshotRestore, NativeScheduledQueueRestore, OrderKey, NativeScheduledTickBoundary, ScheduledTickCapture, TickIdentity, BlockSnapshotRestoreTest, NativeScheduledQueueRestoreTest (+2 more)

### Community 66 - ".rejects"
Cohesion: 0.10
Nodes (5): CacheDeclaration, ManifestEntry, CacheDeclarationTest, Check, ManifestEntryTest

### Community 68 - "Partitions"
Cohesion: 0.14
Nodes (4): Partition, Partitions, PartitionState, PositionRandom

### Community 70 - ".roots"
Cohesion: 0.14
Nodes (8): ExecutionRoot, ExecutionSnapshot, SelectedRoots, SyncAdmission, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 72 - "CycleEnvelopeCodecTest"
Cohesion: 0.14
Nodes (6): Change, Target, CycleEnvelopeCodec, Envelope, Limits, CycleEnvelopeCodecTest

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.12
Nodes (7): Pin, SyncAttempt, Guard, PreparedRevision, Transport, VerifiedRevision, WriteQueue

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.18
Nodes (3): CoWorldServer, ServerSyncCoordinator, Session

### Community 76 - "ExecutionSource"
Cohesion: 0.13
Nodes (4): ExecutionSource, FrozenExecutionSource, PartSource, SyncFailure

### Community 77 - "LedgerBackedArbitrationTest"
Cohesion: 0.18
Nodes (4): LedgerBackedArbitration, MemberSample, Sample, LedgerBackedArbitrationTest

### Community 81 - "PublishedLightGate"
Cohesion: 0.13
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 85 - ".installFirstAtPausedTickTail"
Cohesion: 0.16
Nodes (7): ChestInventoryRestore, ResidentChunkSnapshotInstall, ExpectedBaseline, Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks

### Community 89 - "ServerSyncCoordinator.java"
Cohesion: 0.05
Nodes (7): CoWorldDefaults, ProtocolVersion, SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart, CoWorldLog

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.16
Nodes (7): AdmittedDelta, ChunkDeltaReceiver, Claim, Decision, Entry, Receipt, Stalled

### Community 91 - "net.minecraft.core.BlockPos"
Cohesion: 0.06
Nodes (13): BlockCapture, ChunkSectionRestore, ResidentChunkBiomeRestore, Change, ResidentChunkBlockRestore, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows (+5 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "ResidentChunkSourceDriver"
Cohesion: 0.13
Nodes (10): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+2 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.07
Nodes (27): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Encoding and restore, Entities and AI, `extra.block_events`, Fail-closed rules (+19 more)

### Community 96 - ".buildManifest"
Cohesion: 0.11
Nodes (3): SyncIdentity, SessionManager, ServerSyncCoordinatorTest

### Community 97 - "Limits"
Cohesion: 0.12
Nodes (3): CanonicalNbt, Limits, CanonicalReaderTest

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.15
Nodes (8): SnapshotEntityGraph, Member, Row, View, BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest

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

### Community 109 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.07
Nodes (15): CompositeBehaviorAccess, BabyFollowAdultMixin, CompositeBehaviorMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin (+7 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 113 - ".field"
Cohesion: 0.09
Nodes (5): MethodAccessor, Mismatch, Timing, AdapterAccessorTest, Fixture

### Community 115 - "Alternatives Considered"
Cohesion: 0.33
Nodes (6): Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered

### Community 119 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 120 - ".resolve"
Cohesion: 0.15
Nodes (10): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+2 more)

### Community 122 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 126 - "CompletedCycles"
Cohesion: 0.08
Nodes (16): CompletedCycles, BaselineFence, Boundary, Candidate, Chunk, Frontier, Group, Header (+8 more)

### Community 127 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 128 - "CoWorld Handshake"
Cohesion: 0.17
Nodes (12): Additional Resources, CoWorld Handshake, Detailed Implementation Plan, Future Improvements, Goals, Non-Functional Requirements, Non-Goals, Open Questions (+4 more)

### Community 129 - "ManifestBuilder"
Cohesion: 0.17
Nodes (7): ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher, Stamp, UnsupportedEntryException

### Community 130 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 134 - "CycleResendAdmissionTest"
Cohesion: 0.18
Nodes (3): CycleResendHistory, Batch, CycleResendAdmissionTest

### Community 136 - "org.junit.jupiter.api.Test"
Cohesion: 0.09
Nodes (4): CycleResendHistoryTest, CanonicalWriterTest, ProtocolVersionTest, ChunkCatchUpSessionTest

### Community 137 - "CompoundFrame"
Cohesion: 0.23
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 139 - ".replaceAtPausedTickTail"
Cohesion: 0.24
Nodes (3): ResidentChunkMetadataRestore, MapRows, ResidentChunkMetadataRestoreTest

### Community 140 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 143 - "Initial sync"
Cohesion: 0.20
Nodes (10): Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync, Mod-state policy, Mods, config, runtime and world scope, Order, Purpose (+2 more)

### Community 145 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 146 - "OneShotAccess"
Cohesion: 0.19
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, SetHiddenStateMixin

### Community 147 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 183 - ".register"
Cohesion: 0.31
Nodes (3): ClientNetworkBridge, ClientSettings, HelloSender

### Community 184 - "CachePins"
Cohesion: 0.18
Nodes (4): CachePins, ExecutionFileInspection, Details, CachePinsTest

### Community 206 - "`random` compound"
Cohesion: 0.40
Nodes (5): Capture and restore, Exact encoding, Partition model, `random` compound, Tests

### Community 211 - "CoWorldLog"
Cohesion: 0.11
Nodes (4): CoWorldLog, CoWorldLog, CoWorldLogTest, Verified native shape

### Community 217 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 220 - "State"
Cohesion: 0.33
Nodes (6): State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 224 - "Publication"
Cohesion: 0.50
Nodes (4): Publication, ACTIVE, COMMITTING, RETIRED

## Knowledge Gaps
- **97 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+92 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 715 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **107 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `CanonicalWriter` connect `CanonicalWriter` to `net.minecraft.world.level.chunk.LevelChunk`, `ExtraCapture`, `ChunkSectionRestoreTest`, `ScheduledTickCapture`, `.put`, `State`, `Limits`, `uuid`, `BlockEventCapture`, `.end`, `org.junit.jupiter.api.Test`, `CompoundFrame`?**
  _High betweenness centrality (0.023) - this node is a cross-community bridge._
- **Are the 30 inferred relationships involving `CanonicalWriter` (e.g. with `.canonical()` and `.applyNextAtPausedTickTail()`) actually correct?**
  _`CanonicalWriter` has 30 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _97 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `.reason` be split into smaller, more focused modules?**
  _Cohesion score 0.09915966386554621 - nodes in this community are weakly interconnected._
- **Why does `TransferUnit` connect `TransferUnit` to `Offer`, `AdapterManifestTest`, `net.minecraft.nbt.ListTag`, `net.minecraft.world.level.chunk.LevelChunk`, `ArbitrationRoundReservationsTest`, `ArbitrationRoundReservationsTest.java`, `Attempt`, `LedgerBackedArbitrationTest`, `.checkStandaloneData`, `.installFirstAtPausedTickTail`, `ServerSyncCoordinator.java`, `net.minecraft.core.BlockPos`, `Snapshot adapter`, `net.minecraft.world.level.ChunkPos`, `uuid`, `list`, `SnapshotEntityGraphTest`?**
  _High betweenness centrality (0.022) - this node is a cross-community bridge._
- **Should `TransferUnit` be split into smaller, more focused modules?**
  _Cohesion score 0.08792792792792793 - nodes in this community are weakly interconnected._
- **Why does `CacheDeclaration` connect `.rejects` to `Single implementation list`, `HelloTest`, `net.minecraft.network.FriendlyByteBuf`, `ServerSyncCoordinator.java`, `Technical Plan (Architecture)`, `.register`, `Handshake`?**
  _High betweenness centrality (0.021) - this node is a cross-community bridge._