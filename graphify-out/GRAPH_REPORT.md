# Graph Report - CoWorld  (2026-12-26)

## Corpus Check
- 266 files · ~159,384 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 4333 nodes · 15058 edges · 185 communities (105 shown, 80 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 1489 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `c93ce8c6`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- .reason
- ClaimArbiterTest
- coremodel.md
- CoWorldServer
- AdapterManifestLoader
- with
- BlockEntityCapture
- steps
- net.minecraft.world.entity.Entity
- Single implementation list
- Client server bootstrap
- ResidentChunkDeltaBindingTest.java
- Core model: live chunk simulation offloading
- .loadOrCreate
- OwnershipLedgerTest
- HelloTest
- AGENTS.md
- pull_request_template.md
- Syncing order
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- Decline
- dry_run
- Border-only connection detection
- EntityCaptureTest
- Ownership handover
- BrainCaptureTest
- org.spongepowered.asm.mixin.Mixin
- PingProber
- CoWorld
- net.minecraft.network.FriendlyByteBuf
- net.minecraft.world.entity.LivingEntity
- org.spongepowered.asm.mixin.injection.Inject
- SyncAttemptTest
- release_app.py
- .snapshotEnvelope
- Delta sync
- .project
- net.minecraft.nbt.CompoundTag
- net.minecraft.server.level.ServerLevel
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- SnapshotEntityGraphTest
- Disconnect
- Server configuration
- Entity handover
- ClientSyncBridge
- uuid
- CoWorldLog
- BrainCapture
- ExtraCapture
- ChunkDeltaReceiverTest
- VillagerBehaviorCapture
- ResidentChunkDeltaBindingTest
- CompositeBehaviorMixin.java
- OneShotFixture
- SourceHandoverFence
- ResidentChunkLightBoundary.java
- InputWatermark
- EntityMemoryCapture
- ScheduledTickCapture
- ManifestEntry
- .field
- RngCaptureTest
- ResidentChunkSourceOutputStagingTest
- .roots
- .prepare
- CompletedCycles
- with
- SyncAttempt
- ServerSyncCoordinator
- SyncAdmission
- LedgerBackedArbitrationTest
- SyncFilePart
- NavigationCapture
- ChunkSectionRestoreTest
- net.minecraft.world.level.ChunkPos
- AdapterManifestTest
- CachePublisher
- .replaceAtPausedTickTail
- .stage
- .rejects
- .stagingPath
- .put
- ChunkDeltaReceiver
- SnapshotEnvelopeBatch
- release.yml
- net.minecraft.world.level.chunk.LevelChunk
- Snapshot adapter
- AdmittedDeltaTest
- ClientNetworkBridge.java
- Limits
- CompletedCyclesTest
- CoWorld release App rollout
- BackgroundSyncQueueTest
- plan
- stage
- SyncSendLedger
- ConnectionSendMixin.java
- Bugs
- TokenBucketTest
- .checkStandaloneData
- BorderBandIndex
- SetEntityLookTargetSometimesMixin.java
- env
- CachePins
- BlockEventCapture
- check
- .resolve
- CanonicalWriter
- .get
- Hosted release App pilot proposal, not started
- SensingCapture
- CanonicalReader
- History
- land
- CoWorld Handshake
- ManifestBuilder
- Boundary
- .end
- SyncAllowance
- CycleResendHistory
- CanonicalNbtTest
- org.junit.jupiter.api.Test
- CompoundFrame
- .replaceAtPausedTickTail
- Refusal
- Admission
- ChunkCatchUpSession
- LedgerBackedArbitration.java
- .writeEntry
- ServerSyncCoordinator.java
- OneShotAccess
- Technical Plan (Architecture)
- TpsGuardTest
- SetClosestHomeAsWalkTargetMixin.java
- .loadManifest
- State
- .capturesArmadilloMovementSinkSubclass
- .applyNextAtPausedTickTail
- CoWorldClientClient.java
- PathCapture
- CoWorldConfig
- .requireConsistent
- Handshake
- .installFirstAtPausedTickTail
- State
- Phase
- Publication
- AdapterManifestException

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 113 edges
2. `SyncManifest` - 94 edges
3. `ManifestEntry` - 83 edges
4. `TransferUnit` - 70 edges
5. `BrainCaptureTest` - 69 edges
6. `RuntimeArtifact` - 61 edges
7. `AdapterManifestTest` - 56 edges
8. `CompletedCycles` - 55 edges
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

## Communities (185 total, 80 thin omitted)

### Community 0 - ".reason"
Cohesion: 0.15
Nodes (3): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest

### Community 1 - "ClaimArbiterTest"
Cohesion: 0.11
Nodes (15): ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner (+7 more)

### Community 2 - "coremodel.md"
Cohesion: 0.32
Nodes (3): How a test looks, Testing, CoWorld

### Community 3 - "CoWorldServer"
Cohesion: 0.11
Nodes (19): CoWorldCommon, CoWorldServer, Logging plan, Client package, Common package, Folder structure, Notes, Server package (+11 more)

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

### Community 14 - "OwnershipLedgerTest"
Cohesion: 0.12
Nodes (19): OwnershipLedger, Abort, Attempt, Boundary, Chunk, Commit, Committed, FinalState (+11 more)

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

### Community 19 - "net.minecraft.world.entity.ai.behavior.BehaviorControl"
Cohesion: 0.21
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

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
Cohesion: 0.14
Nodes (5): Prepared, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, TestBrain

### Community 26 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.13
Nodes (9): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetWalkTargetFromBlockMemoryMixin, SetWalkTargetFromLookTargetMixin (+1 more)

### Community 27 - "PingProber"
Cohesion: 0.11
Nodes (5): HandshakeHandler, PingProber, Echo, Pending, SessionManager

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 33 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 34 - "org.spongepowered.asm.mixin.injection.Inject"
Cohesion: 0.13
Nodes (5): AcquirePoiMixin, SocializeAtBellMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 41 - "net.minecraft.server.level.ServerLevel"
Cohesion: 0.16
Nodes (11): NativeTailCapture, Cancellation, Captured, Pending, NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS (+3 more)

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

### Community 52 - "uuid"
Cohesion: 0.06
Nodes (4): SyncPackets, SyncAdmissionResult, SyncCacheStatus, CacheUsage

### Community 53 - "CoWorldLog"
Cohesion: 0.12
Nodes (4): CoWorldLog, CoWorldLog, CoWorldLogTest, Verified native shape

### Community 57 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.20
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "CompositeBehaviorMixin.java"
Cohesion: 0.14
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 61 - "SourceHandoverFence"
Cohesion: 0.08
Nodes (20): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+12 more)

### Community 62 - "ResidentChunkLightBoundary.java"
Cohesion: 0.06
Nodes (13): ChunkLightRestore, Layer, PublishedLightGate, Access, Busy, ResidentChunkLightBoundary, Access, View (+5 more)

### Community 63 - "InputWatermark"
Cohesion: 0.09
Nodes (16): InputDelivery, InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY (+8 more)

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.09
Nodes (6): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 66 - "ManifestEntry"
Cohesion: 0.10
Nodes (4): CacheDeclaration, ManifestEntry, CacheDeclarationTest, ManifestEntryTest

### Community 67 - ".field"
Cohesion: 0.05
Nodes (9): AdapterAccessor, MethodAccessor, Mismatch, GoalCoverage, GoalField, Timing, AdapterAccessorTest, Fixture (+1 more)

### Community 68 - "RngCaptureTest"
Cohesion: 0.05
Nodes (11): RngCapture, Partition, Partitions, PartitionState, PositionRandom, State, ChunkSnapshotCaptureTest, RngCaptureTest (+3 more)

### Community 69 - "ResidentChunkSourceOutputStagingTest"
Cohesion: 0.18
Nodes (6): Changed, CheckedUnchanged, Output, Sink, Stage, ResidentChunkSourceOutputStagingTest

### Community 70 - ".roots"
Cohesion: 0.16
Nodes (7): ExecutionRoot, ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 72 - "CompletedCycles"
Cohesion: 0.12
Nodes (8): CompletedCycles, Boundary, Candidate, Change, Group, Header, Pending, Target

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.12
Nodes (7): Pin, SyncAttempt, Guard, PreparedRevision, Transport, VerifiedRevision, WriteQueue

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.15
Nodes (4): SyncIdentity, ServerSyncCoordinator, Session, ServerSyncCoordinatorTest

### Community 76 - "SyncAdmission"
Cohesion: 0.11
Nodes (9): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+1 more)

### Community 77 - "LedgerBackedArbitrationTest"
Cohesion: 0.17
Nodes (4): LedgerBackedArbitration, MemberSample, Sample, LedgerBackedArbitrationTest

### Community 79 - "SyncFilePart"
Cohesion: 0.17
Nodes (3): SyncFilePart, ClientSyncReceiver, ClientSyncReceiverTest

### Community 81 - "ChunkSectionRestoreTest"
Cohesion: 0.07
Nodes (12): ChunkHeightmapRestore, Layer, ChunkSectionRestore, ChunkTerrainRestore, Staged, ResidentChunkBiomeRestore, Change, ChunkHeightmapRestoreTest (+4 more)

### Community 82 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.12
Nodes (7): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row, TransferUnit, View, TransferUnitTest

### Community 87 - ".rejects"
Cohesion: 0.07
Nodes (3): Check, CoWorldPacketsValidationTest, SyncWireTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.16
Nodes (8): AdmittedDelta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt, Stalled

### Community 91 - "SnapshotEnvelopeBatch"
Cohesion: 0.15
Nodes (8): ResidentChunkBlockRestore, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow, TickRows

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.13
Nodes (8): ResidentChunkSourceDriver, Attempt, Baseline, Pending, ResidentChunkSourceOutputStaging, ResidentChunkSourceTrack, Started, Scope

### Community 94 - "Snapshot adapter"
Cohesion: 0.06
Nodes (31): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Capture and restore, Encoding and restore, Entities and AI, Exact encoding (+23 more)

### Community 96 - "ClientNetworkBridge.java"
Cohesion: 0.22
Nodes (3): ClientNetworkBridge, ClientSettings, HelloSender

### Community 97 - "Limits"
Cohesion: 0.14
Nodes (3): CanonicalNbt, Limits, CanonicalReaderTest

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.28
Nodes (4): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest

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

### Community 113 - "BorderBandIndex"
Cohesion: 0.05
Nodes (40): BorderBandIndex, Bands, Boundary, Chunk, Detection, Position, Revision, Status (+32 more)

### Community 115 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 116 - "CachePins"
Cohesion: 0.17
Nodes (4): CachePins, ExecutionFileInspection, Details, CachePinsTest

### Community 119 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 120 - ".resolve"
Cohesion: 0.13
Nodes (10): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+2 more)

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 126 - "History"
Cohesion: 0.28
Nodes (4): BaselineFence, Chunk, Frontier, History

### Community 127 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - "ManifestBuilder"
Cohesion: 0.10
Nodes (11): SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>, ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget (+3 more)

### Community 130 - "Boundary"
Cohesion: 0.25
Nodes (4): ChunkCatchUp, Boundary, Delta, ChunkCatchUpTest

### Community 136 - "org.junit.jupiter.api.Test"
Cohesion: 0.07
Nodes (5): CycleResendHistoryTest, CanonicalWriterTest, ProtocolVersionTest, ChunkCatchUpSessionTest, SyncAdmissionTest

### Community 137 - "CompoundFrame"
Cohesion: 0.23
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 139 - ".replaceAtPausedTickTail"
Cohesion: 0.24
Nodes (3): ResidentChunkMetadataRestore, MapRows, ResidentChunkMetadataRestoreTest

### Community 140 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 141 - "Admission"
Cohesion: 0.15
Nodes (12): Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE, INVALID (+4 more)

### Community 142 - "ChunkCatchUpSession"
Cohesion: 0.22
Nodes (5): ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 143 - "LedgerBackedArbitration.java"
Cohesion: 0.25
Nodes (4): ReservationStatus, ACTIVE, CANCELING, EXPIRED_PENDING_RETIREMENT

### Community 145 - "ServerSyncCoordinator.java"
Cohesion: 0.07
Nodes (3): CoWorldDefaults, ProtocolVersion, CoWorldLog

### Community 146 - "OneShotAccess"
Cohesion: 0.13
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 147 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 150 - ".loadManifest"
Cohesion: 0.28
Nodes (5): AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

### Community 153 - "State"
Cohesion: 0.33
Nodes (6): State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 164 - ".applyNextAtPausedTickTail"
Cohesion: 0.18
Nodes (3): CanonicalChunkHasher, ResidentChunkDeltaInstall, CanonicalChunkHasherTest

### Community 170 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 179 - ".installFirstAtPausedTickTail"
Cohesion: 0.11
Nodes (16): ResidentChunkSnapshotInstall, ExpectedBaseline, Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks, Deterministic chunk order, Eviction and insufficient space (+8 more)

### Community 180 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 181 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, PREPARING, READY, STOP_REQUESTED, STOPPED

### Community 184 - "Publication"
Cohesion: 0.50
Nodes (4): Publication, ACTIVE, COMMITTING, RETIRED

## Knowledge Gaps
- **95 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+90 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 685 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **80 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `ClaimArbiterTest`, `OwnershipLedgerTest`, `.snapshotEnvelope`, `SnapshotEntityGraphTest`, `SourceHandoverFence`, `LedgerBackedArbitrationTest`, `AdapterManifestTest`, `SnapshotEnvelopeBatch`, `Snapshot adapter`, `list`, `assertequals`, `LedgerBackedArbitration.java`, `ServerSyncCoordinator.java`, `.applyNextAtPausedTickTail`, `.installFirstAtPausedTickTail`?**
  _High betweenness centrality (0.035) - this node is a cross-community bridge._
- **Are the 30 inferred relationships involving `CanonicalWriter` (e.g. with `.canonical()` and `.applyNextAtPausedTickTail()`) actually correct?**
  _`CanonicalWriter` has 30 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _95 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ClaimArbiterTest` be split into smaller, more focused modules?**
  _Cohesion score 0.11299435028248588 - nodes in this community are weakly interconnected._
- **Why does `CacheDeclaration` connect `ManifestEntry` to `Single implementation list`, `HelloTest`, `net.minecraft.network.FriendlyByteBuf`, `ClientNetworkBridge.java`, `assertequals`, `Technical Plan (Architecture)`, `Handshake`?**
  _High betweenness centrality (0.028) - this node is a cross-community bridge._
- **Should `CoWorldServer` be split into smaller, more focused modules?**
  _Cohesion score 0.10685483870967742 - nodes in this community are weakly interconnected._
- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldServer`, `net.minecraft.server.level.ServerLevel`, `ChunkSectionRestoreTest`, `.installFirstAtPausedTickTail`?**
  _High betweenness centrality (0.027) - this node is a cross-community bridge._