# Graph Report - CoWorld  (2026-12-26)

## Corpus Check
- 270 files · ~161,136 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 4397 nodes · 15354 edges · 200 communities (105 shown, 95 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 1493 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `795084e8`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- .reason
- ClaimArbiterTest
- coremodel.md
- CoWorldServer
- path
- with
- BlockEntityCapture
- steps
- net.minecraft.nbt.CompoundTag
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
- ResidentOutputCycleFactsTest
- Ownership handover
- BrainCaptureTest
- org.spongepowered.asm.mixin.Mixin
- PingProber
- CoWorld
- net.minecraft.network.FriendlyByteBuf
- net.minecraft.world.entity.LivingEntity
- OneShotStateMixin
- SyncAttemptTest
- release_app.py
- .snapshotEnvelope
- Delta sync
- Offer
- net.minecraft.nbt.ListTag
- net.minecraft.server.level.ServerLevel
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- EntityCaptureTest
- Disconnect
- Server configuration
- Entity handover
- ClientSyncBridge
- ServerSyncCoordinator.java
- RedstoneSetGraphTest
- BrainCapture
- .get
- Scope
- VillagerBehaviorCapture
- ResidentChunkDeltaBindingTest
- TriggerGateMixin.java
- OneShotFixture
- Attempt
- ResidentChunkLightBoundary
- InputWatermark
- net.minecraft.world.entity.Entity
- ScheduledTickCapture
- .rejects
- .field
- RngCaptureTest
- ResidentChunkSourceOutputStagingTest
- .roots
- .prepare
- Header
- env
- SyncAttempt
- ServerSyncCoordinator
- SyncAdmission
- LedgerBackedArbitrationTest
- ReleaseAppTests
- ClientSyncReceiver
- NavigationCapture
- ChunkSectionRestoreTest
- net.minecraft.world.level.ChunkPos
- .project
- CachePublisher
- ChestInventoryRestore.java
- .stage
- CoWorldPacketsValidationTest
- .stagingPath
- SyncWireTest
- ChunkDeltaReceiver
- SnapshotEnvelopeBatch
- land
- ResidentChunkSourceDriver
- Snapshot adapter
- AdmittedDeltaTest
- AdapterManifestTest
- Limits
- CompletedCyclesTest
- CoWorld release App rollout
- BackgroundSyncQueueTest
- list
- .field
- plan
- stage
- SyncSendLedger
- at
- Bugs
- TokenBucketTest
- .checkStandaloneData
- DependencyRuleRegistry
- PiglinAiMixin.java
- BorderBandIndex
- AdapterManifestLoader
- BlockEventCapture
- .register
- .resolve
- CanonicalWriter
- MovementBehaviorCapture
- Hosted release App pilot proposal, not started
- SensingCapture
- CanonicalReader
- CompletedCycles
- CoWorld Handshake
- ManifestBuilder
- .stage
- .end
- SyncAllowance
- CycleResendHistory
- CanonicalNbtTest
- org.junit.jupiter.api.Test
- CompoundFrame
- assertequals
- .replaceAtPausedTickTail
- .stage
- Admission
- State
- RedstoneSetGraph
- .putInt
- Refusal
- OneShotAccess
- Technical Plan (Architecture)
- TpsGuardTest
- Status
- Summary
- ScheduledTickCaptureTest
- SnapshotEntityGraphTest
- .hash
- Alternatives Considered
- PathCapture
- CoWorldConfig
- .requireConsistent
- Handshake
- net.minecraft.world.level.chunk.LevelChunk
- .loadManifest
- testing.md
- .configuringEitherModuleSetsTheSharedDebugSwitch
- CoWorldLog
- .read
- NativeSchedulerEligibility
- TokenBucket
- .inspectExecutionFiles
- CoWorldLog
- Goal
- .WriteQueue
- Phase
- .capturesArmadilloMovementSinkSubclass
- `random` compound
- AdapterManifestException
- `extra.block_events`
- CachePinsTest

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 113 edges
2. `SyncManifest` - 94 edges
3. `ManifestEntry` - 83 edges
4. `TransferUnit` - 73 edges
5. `BrainCaptureTest` - 69 edges
6. `RuntimeArtifact` - 61 edges
7. `CompletedCycles` - 56 edges
8. `AdapterManifestTest` - 56 edges
9. `FieldAccessor` - 53 edges
10. `LedgerBackedArbitrationTest` - 52 edges

## Surprising Connections (you probably didn't know these)
- `Exchange` --references--> `CoWorldPackets`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Compatibility and cache validity` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Hello validation and cache handoff` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Packet and component responsibilities` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- ``subTickCount`` --references--> `TransferUnit`  [INFERRED]
  docs/adapter.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/types/TransferUnit.java

## Import Cycles
- None detected.

## Communities (200 total, 95 thin omitted)

### Community 0 - ".reason"
Cohesion: 0.16
Nodes (3): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest

### Community 1 - "ClaimArbiterTest"
Cohesion: 0.11
Nodes (15): ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner (+7 more)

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
Cohesion: 0.18
Nodes (3): IdentityStore, SyncIdentity, IdentityStoreTest

### Community 14 - "OwnershipLedgerTest"
Cohesion: 0.14
Nodes (9): Boundary, MemberView, Reservation, ReservationStatus, ACTIVE, CANCELING, EXPIRED_PENDING_RETIREMENT, UnitView (+1 more)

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
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Border-only connection detection"
Cohesion: 0.22
Nodes (9): Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Dependency-rule requirements, Minimum detector validation cases, Purpose, Redstone, Topology changes and moving machines (+1 more)

### Community 23 - "ResidentOutputCycleFactsTest"
Cohesion: 0.12
Nodes (7): Boundary, Changed, CheckedUnchanged, Output, ResidentOutputCycleFacts, Facts, ResidentOutputCycleFactsTest

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "BrainCaptureTest"
Cohesion: 0.16
Nodes (3): BrainCaptureTest, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, TestBrain

### Community 26 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.12
Nodes (10): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetWalkTargetFromBlockMemoryMixin, SetWalkTargetFromLookTargetMixin (+2 more)

### Community 27 - "PingProber"
Cohesion: 0.09
Nodes (10): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber, Echo (+2 more)

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 33 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.18
Nodes (3): VisibilityMemoryAccess, SetEntityLookTargetSometimesMixin, VisibilityMemoryMixin

### Community 34 - "OneShotStateMixin"
Cohesion: 0.12
Nodes (6): AcquirePoiMixin, OneShotStateMixin, SetClosestHomeAsWalkTargetMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 36 - "release_app.py"
Cohesion: 0.15
Nodes (32): api(), bump_subject(), candidate_plan(), checked_jar(), command(), existing_release(), git(), history() (+24 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 39 - "Offer"
Cohesion: 0.11
Nodes (19): OwnershipLedger, Abort, Attempt, Chunk, Commit, Committed, FinalState, Frontier (+11 more)

### Community 41 - "net.minecraft.server.level.ServerLevel"
Cohesion: 0.22
Nodes (5): ChunkSnapshotCapture, NativeTailCapture, Cancellation, Captured, Pending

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
Cohesion: 0.17
Nodes (5): ClientSyncBridge, Play, Retention, ClientSyncBridgeTest, Link

### Community 52 - "ServerSyncCoordinator.java"
Cohesion: 0.06
Nodes (8): ClientSettings, CoWorldDefaults, ProtocolVersion, SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart, CoWorldLog

### Community 53 - "RedstoneSetGraphTest"
Cohesion: 0.18
Nodes (6): Coverage, COMPLETE, PARTIAL, UNBOUNDED, Component, RedstoneSetGraphTest

### Community 54 - "BrainCapture"
Cohesion: 0.15
Nodes (3): BrainCapture, LiveMemories, Prepared

### Community 56 - "Scope"
Cohesion: 0.11
Nodes (6): ChunkCatchUp, Boundary, Delta, Scope, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 57 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.17
Nodes (4): ResidentChunkDeltaBinding, Change, ChunkCatchUpSession, ResidentChunkDeltaBindingTest

### Community 61 - "Attempt"
Cohesion: 0.09
Nodes (20): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+12 more)

### Community 62 - "ResidentChunkLightBoundary"
Cohesion: 0.06
Nodes (13): ChunkLightRestore, Layer, PublishedLightGate, Access, Busy, ResidentChunkLightBoundary, Access, View (+5 more)

### Community 63 - "InputWatermark"
Cohesion: 0.09
Nodes (16): InputDelivery, InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY (+8 more)

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.13
Nodes (5): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest

### Community 66 - ".rejects"
Cohesion: 0.10
Nodes (6): CacheDeclaration, ManifestEntry, CacheDeclarationTest, Check, ManifestEntryTest, 9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)

### Community 67 - ".field"
Cohesion: 0.05
Nodes (9): AdapterAccessor, MethodAccessor, Mismatch, GoalCoverage, GoalField, Timing, AdapterAccessorTest, Fixture (+1 more)

### Community 68 - "RngCaptureTest"
Cohesion: 0.05
Nodes (10): RngCapture, Partition, Partitions, PartitionState, PositionRandom, State, RngCaptureTest, LegacyRandomSource (+2 more)

### Community 70 - ".roots"
Cohesion: 0.18
Nodes (6): ExecutionRoot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 72 - "Header"
Cohesion: 0.19
Nodes (6): Candidate, Change, Group, Header, Pending, Target

### Community 73 - "env"
Cohesion: 0.13
Nodes (27): steps, steps, BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME (+19 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.11
Nodes (10): Pin, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE, COMMITTING, RETIRED (+2 more)

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.15
Nodes (3): ServerSyncCoordinator, Session, ServerSyncCoordinatorTest

### Community 76 - "SyncAdmission"
Cohesion: 0.11
Nodes (5): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, SyncFailure

### Community 77 - "LedgerBackedArbitrationTest"
Cohesion: 0.18
Nodes (5): LedgerBackedArbitration, MemberSample, Sample, SubServer, LedgerBackedArbitrationTest

### Community 78 - "ReleaseAppTests"
Cohesion: 0.15
Nodes (7): CheckedArtifact, Plan, stage_build(), stage_ref(), ReleaseAppTests, check(), invoke()

### Community 81 - "ChunkSectionRestoreTest"
Cohesion: 0.14
Nodes (5): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, ChunkSectionRestoreTest, HolderOwner<>

### Community 82 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.06
Nodes (9): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row, TransferUnit, View, INSTANCE, ChunkSnapshotCaptureTest (+1 more)

### Community 86 - ".stage"
Cohesion: 0.21
Nodes (6): BlockSnapshotRestore, BlockSnapshotRestoreTest, Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.14
Nodes (14): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED, ChunkDeltaReceiver (+6 more)

### Community 91 - "SnapshotEnvelopeBatch"
Cohesion: 0.18
Nodes (8): SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow, TickRows, `extra` chunk metadata

### Community 92 - "land"
Cohesion: 0.09
Nodes (26): needs, permissions, runs-on, timeout-minutes, concurrency, cancel-in-progress, group, if (+18 more)

### Community 93 - "ResidentChunkSourceDriver"
Cohesion: 0.14
Nodes (7): ResidentChunkSourceDriver, Attempt, Baseline, Pending, Sink, ResidentChunkSourceOutputStaging, Stage

### Community 94 - "Snapshot adapter"
Cohesion: 0.12
Nodes (17): Block entities and pistons, Fail-closed rules, Identity and versioning, Labels used in this document, Manifest structure, Mapping principles, Native scheduler and dispatcher eligibility, Native source capture entry point (+9 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 109 - "at"
Cohesion: 0.13
Nodes (5): CompositeBehaviorAccess, CompositeBehaviorMixin, ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 113 - "DependencyRuleRegistry"
Cohesion: 0.13
Nodes (14): DependencyRuleRegistry, Dependency, Identity, Kind, MOVEMENT, POTENTIAL_QC, SIGNAL, STRUCTURAL (+6 more)

### Community 119 - ".register"
Cohesion: 0.15
Nodes (3): ClientNetworkBridge, CoWorldClientClient, HelloSender

### Community 120 - ".resolve"
Cohesion: 0.15
Nodes (10): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+2 more)

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 126 - "CompletedCycles"
Cohesion: 0.15
Nodes (5): CompletedCycles, BaselineFence, Chunk, Frontier, History

### Community 128 - "CoWorld Handshake"
Cohesion: 0.17
Nodes (12): Additional Resources, CoWorld Handshake, Detailed Implementation Plan, Future Improvements, Goals, Non-Functional Requirements, Non-Goals, Open Questions (+4 more)

### Community 129 - "ManifestBuilder"
Cohesion: 0.08
Nodes (12): SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>, ExecutionSnapshot, ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<> (+4 more)

### Community 130 - ".stage"
Cohesion: 0.34
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 136 - "org.junit.jupiter.api.Test"
Cohesion: 0.07
Nodes (5): CycleResendHistoryTest, CanonicalWriterTest, ProtocolVersionTest, ChunkCatchUpSessionTest, SyncAdmissionTest

### Community 137 - "CompoundFrame"
Cohesion: 0.25
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 139 - ".replaceAtPausedTickTail"
Cohesion: 0.24
Nodes (3): ResidentChunkMetadataRestore, MapRows, ResidentChunkMetadataRestoreTest

### Community 140 - ".stage"
Cohesion: 0.26
Nodes (3): ChunkTerrainRestore, Staged, ChunkTerrainRestoreTest

### Community 141 - "Admission"
Cohesion: 0.15
Nodes (12): Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE, INVALID (+4 more)

### Community 142 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 143 - "RedstoneSetGraph"
Cohesion: 0.24
Nodes (5): Boundary, Chunk, Revision, RedstoneSetGraph, BorderRuleFixtures

### Community 145 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 146 - "OneShotAccess"
Cohesion: 0.15
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, SetHiddenStateMixin

### Community 147 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 149 - "Status"
Cohesion: 0.23
Nodes (8): Detection, Status, MISSING, RESOLVED, STALE, UNSUPPORTED, WORLD_UNSUPPORTED, Edge

### Community 150 - "Summary"
Cohesion: 0.20
Nodes (5): Bands, Position, Summary, UnsupportedDependency, Evidence

### Community 165 - "Alternatives Considered"
Cohesion: 0.33
Nodes (6): Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered

### Community 170 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 179 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.15
Nodes (5): ResidentChunkBlockRestore, ResidentChunkSnapshotInstall, ExpectedBaseline, ResidentChunkSourceTrack, Started

### Community 180 - ".loadManifest"
Cohesion: 0.29
Nodes (5): AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

### Community 186 - "NativeSchedulerEligibility"
Cohesion: 0.25
Nodes (6): NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS, NOT_RESIDENT, WRONG_THREAD

### Community 191 - "Goal"
Cohesion: 0.29
Nodes (6): Goal, Accessors and mixins, Entities and AI, Goal-class coverage, Persisted vs transient, V1 mob coverage

### Community 193 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 195 - "`random` compound"
Cohesion: 0.40
Nodes (5): Capture and restore, Exact encoding, Partition model, `random` compound, Tests

### Community 197 - "`extra.block_events`"
Cohesion: 0.50
Nodes (4): Boundary contract, Encoding and restore, `extra.block_events`, Verified native shape

## Knowledge Gaps
- **95 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+90 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 688 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **95 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `ClaimArbiterTest`, `OwnershipLedgerTest`, `.snapshotEnvelope`, `Offer`, `net.minecraft.server.level.ServerLevel`, `Attempt`, `LedgerBackedArbitrationTest`, `SnapshotEnvelopeBatch`, `Snapshot adapter`, `AdapterManifestTest`, `list`, `SnapshotEntityGraphTest`, `net.minecraft.world.level.chunk.LevelChunk`?**
  _High betweenness centrality (0.034) - this node is a cross-community bridge._
- **Are the 30 inferred relationships involving `CanonicalWriter` (e.g. with `.canonical()` and `.applyNextAtPausedTickTail()`) actually correct?**
  _`CanonicalWriter` has 30 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _95 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ClaimArbiterTest` be split into smaller, more focused modules?**
  _Cohesion score 0.11016949152542373 - nodes in this community are weakly interconnected._
- **Why does `CacheDeclaration` connect `.rejects` to `HelloTest`, `net.minecraft.network.FriendlyByteBuf`, `ServerSyncCoordinator.java`, `.register`, `assertequals`, `Technical Plan (Architecture)`, `Handshake`?**
  _High betweenness centrality (0.033) - this node is a cross-community bridge._
- **Should `CoWorldServer` be split into smaller, more focused modules?**
  _Cohesion score 0.10685483870967742 - nodes in this community are weakly interconnected._
- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldServer`, `.stage`, `SnapshotEnvelopeBatch`, `Goal`, ``random` compound`, ``extra.block_events``?**
  _High betweenness centrality (0.026) - this node is a cross-community bridge._