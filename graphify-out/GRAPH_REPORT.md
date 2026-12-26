# Graph Report - CoWorld  (2026-12-26)

## Corpus Check
- 270 files · ~161,661 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 4426 nodes · 15473 edges · 190 communities (109 shown, 81 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 1493 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `af790558`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- .select
- ClaimArbiterTest
- coremodel.md
- CoWorldCommon
- ServerSyncCoordinator.java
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
- net.minecraft.network.FriendlyByteBuf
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
- org.spongepowered.asm.mixin.injection.Inject
- PingProber
- CoWorld
- CoWorldPackets
- net.minecraft.world.entity.LivingEntity
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- SyncAttemptTest
- release_app.py
- .snapshotEnvelope
- Delta sync
- FixedChunkCycleFactsTest
- net.minecraft.world.level.chunk.LevelChunk
- org.junit.jupiter.api.Test
- Multi-client arbitration
- Player border handover
- Rejoin
- ClientSyncBridgeTest
- Disconnect
- Server configuration
- Entity handover
- ClientSyncBridge
- SyncFilePart
- RedstoneSetGraphTest
- BrainCapture
- .end
- Scope
- VillagerBehaviorCapture
- ResidentChunkDeltaBindingTest
- CompositeBehaviorMixin.java
- OneShotFixture
- SourceHandoverFence
- PublishedLightGate
- .project
- EntityMemoryCapture
- ScheduledTickCapture
- AdapterManifestTest
- .field
- RngCaptureTest
- ResidentChunkSourceOutputStagingTest
- .roots
- .prepare
- AdapterManifestLoader.java
- with
- SyncAttempt
- ServerSyncCoordinator
- ExecutionSource
- LedgerBackedArbitrationTest
- ClientSyncReceiver
- NavigationCapture
- ExtraCapture.java
- net.minecraft.world.level.ChunkPos
- Partitions
- .reason
- FieldAccessor
- Frontier
- .refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished
- CachePublisher
- State
- ChunkDeltaReceiver
- .loadManifest
- release.yml
- ResidentChunkSourceDriver
- Snapshot adapter
- AdmittedDeltaTest
- RedstoneSetGraph
- Limits
- CompletedCyclesTest
- CoWorld release App rollout
- BackgroundSyncQueueTest
- map
- plan
- stage
- SyncSendLedger
- org.spongepowered.asm.mixin.Mixin
- Bugs
- TokenBucketTest
- .checkStandaloneData
- BorderBandIndexTest
- SetEntityLookTargetSometimesMixin.java
- env
- UnknownRandomSource
- BlockEventCapture
- check
- .resolve
- CanonicalWriter
- MovementBehaviorCapture
- Hosted release App pilot proposal, not started
- SensingCapture
- CanonicalReader
- CompletedCycles
- land
- CoWorld Handshake
- ManifestBuilder
- .stage
- ResidentChunkLightBoundary.java
- SyncAllowance
- CycleResendHistory
- CanonicalNbtTest
- CanonicalWriterTest
- CompoundFrame
- SnapshotEnvelopeBatch
- .requireFullHeightmaps
- SnapshotEntityGraphTest
- State
- BorderBandIndex
- ChunkTerrainRestore.java
- CoWorldLog
- OneShotAccess
- Technical Plan (Architecture)
- TpsGuardTest
- Partition
- Summary
- CoWorldServer
- Initial sync
- .hash
- Alternatives Considered
- PathCapture
- HandshakeHandler
- .register
- Handshake
- RngCapture
- .stage
- testing.md
- ScopeState
- Kind
- Phase
- Phase
- AdapterManifestException
- ReservationStatus
- .declinesUnknownLegacySubclass

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 113 edges
2. `SyncManifest` - 94 edges
3. `ManifestEntry` - 83 edges
4. `TransferUnit` - 70 edges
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
- `9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Hello validation and cache handoff` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Packet and component responsibilities` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java

## Import Cycles
- None detected.

## Communities (190 total, 81 thin omitted)

### Community 1 - "ClaimArbiterTest"
Cohesion: 0.16
Nodes (7): Claimant, Owner, Position, Proposal, State, ClaimArbiterTest, Fixture

### Community 3 - "CoWorldCommon"
Cohesion: 0.09
Nodes (18): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server package, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create) (+10 more)

### Community 4 - "ServerSyncCoordinator.java"
Cohesion: 0.04
Nodes (11): CoWorldDefaults, ProtocolVersion, SyncPackets, SyncAdmissionResult, SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<> (+3 more)

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.09
Nodes (5): BlockEntityCapture, PistonState, ChunkBlockEntityRestore, BlockEntityCaptureTest, ChunkBlockEntityRestoreTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.09
Nodes (4): EntityCapture, CreeperSwelling, Overlay, EntityCaptureTest

### Community 9 - "Single implementation list"
Cohesion: 0.09
Nodes (22): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+14 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Same-process mod environment, Start conditions, TPS guard

### Community 11 - "ResidentChunkDeltaBindingTest.java"
Cohesion: 0.08
Nodes (20): ResidentChunkDeltaInstall, SlotState, ANDESITE, STONE, Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY (+12 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 14 - "OwnershipLedgerTest"
Cohesion: 0.12
Nodes (19): OwnershipLedger, Abort, Attempt, Boundary, Chunk, Commit, Committed, FinalState (+11 more)

### Community 15 - "net.minecraft.network.FriendlyByteBuf"
Cohesion: 0.07
Nodes (4): Hello, Check, HelloTest, Wire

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
Cohesion: 0.09
Nodes (5): Accept, Decline, AcceptTest, DeclineTest, ProtocolVersionTest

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
Cohesion: 0.12
Nodes (6): Prepared, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "org.spongepowered.asm.mixin.injection.Inject"
Cohesion: 0.16
Nodes (6): RandomStrollMixin, SetEntityLookTargetMixin, SetWalkTargetFromBlockMemoryMixin, SetWalkTargetFromLookTargetMixin, SocializeAtBellMixin, VillageBoundRandomStrollMixin

### Community 27 - "PingProber"
Cohesion: 0.15
Nodes (3): PingProber, Echo, Pending

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - "CoWorldPackets"
Cohesion: 0.08
Nodes (3): CoWorldPackets, CacheDeclaration, CoWorldPacketsValidationTest

### Community 33 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 34 - "net.minecraft.world.entity.ai.behavior.BehaviorControl"
Cohesion: 0.15
Nodes (6): AcquirePoiMixin, SetClosestHomeAsWalkTargetMixin, SetHiddenStateMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 35 - "SyncAttemptTest"
Cohesion: 0.15
Nodes (4): CachePins, WriteQueue, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 39 - "FixedChunkCycleFactsTest"
Cohesion: 0.14
Nodes (3): Boundary, Facts, FixedChunkCycleFactsTest

### Community 41 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.08
Nodes (16): NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkBlockRestore, ResidentChunkSnapshotInstall, ExpectedBaseline, ResidentChunkSourceTrack (+8 more)

### Community 42 - "org.junit.jupiter.api.Test"
Cohesion: 0.06
Nodes (8): ManifestEntry, RuntimeArtifact, SyncManifest, CycleResendHistoryTest, CacheDeclarationTest, ManifestEntryTest, SyncManifestTest, SyncWireTest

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
Cohesion: 0.15
Nodes (5): ClientNetworkBridge, CoWorldClientClient, ClientSyncBridge, Play, Retention

### Community 53 - "RedstoneSetGraphTest"
Cohesion: 0.18
Nodes (6): Coverage, COMPLETE, PARTIAL, UNBOUNDED, Component, RedstoneSetGraphTest

### Community 55 - ".end"
Cohesion: 0.10
Nodes (3): ExtraCapture, BlockCaptureTest, ExtraCaptureTest

### Community 56 - "Scope"
Cohesion: 0.08
Nodes (5): Boundary, Scope, ChunkCatchUpSessionTest, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 57 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.16
Nodes (4): ResidentChunkDeltaBinding, Change, ChunkCatchUpSession, ResidentChunkDeltaBindingTest

### Community 59 - "CompositeBehaviorMixin.java"
Cohesion: 0.14
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 61 - "SourceHandoverFence"
Cohesion: 0.08
Nodes (20): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+12 more)

### Community 62 - "PublishedLightGate"
Cohesion: 0.13
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 63 - ".project"
Cohesion: 0.05
Nodes (32): InputDelivery, InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY (+24 more)

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.06
Nodes (8): NativeScheduledQueueRestore, OrderKey, NativeScheduledTickBoundary, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, NativeScheduledTickBoundaryTest, ScheduledTickCaptureTest

### Community 67 - ".field"
Cohesion: 0.05
Nodes (9): AdapterAccessor, MethodAccessor, Mismatch, GoalCoverage, GoalField, Timing, AdapterAccessorTest, Fixture (+1 more)

### Community 69 - "ResidentChunkSourceOutputStagingTest"
Cohesion: 0.27
Nodes (4): Changed, CheckedUnchanged, Output, ResidentChunkSourceOutputStagingTest

### Community 70 - ".roots"
Cohesion: 0.14
Nodes (8): ExecutionRoot, ExecutionSnapshot, SelectedRoots, SyncAdmission, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 72 - "AdapterManifestLoader.java"
Cohesion: 0.20
Nodes (4): DefaultValue, Entry, Field, AdapterManifestLoader

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.09
Nodes (12): Pin, ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE (+4 more)

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.19
Nodes (3): ServerSyncCoordinator, Session, ServerSyncCoordinatorTest

### Community 76 - "ExecutionSource"
Cohesion: 0.13
Nodes (4): ExecutionSource, FrozenExecutionSource, PartSource, SyncFailure

### Community 77 - "LedgerBackedArbitrationTest"
Cohesion: 0.19
Nodes (4): LedgerBackedArbitration, MemberSample, Sample, LedgerBackedArbitrationTest

### Community 81 - "ExtraCapture.java"
Cohesion: 0.13
Nodes (5): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, ChunkSectionRestoreTest, HolderOwner<>

### Community 82 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.07
Nodes (15): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row, TransferUnit, ClaimArbiter, HandBackReason, CLEAN_SHUTDOWN (+7 more)

### Community 83 - "Partitions"
Cohesion: 0.15
Nodes (4): ChunkSnapshotCapture, Partitions, PartitionState, ChunkSnapshotCaptureTest

### Community 85 - "FieldAccessor"
Cohesion: 0.12
Nodes (3): FieldAccessor, ChestInventoryRestore, ChestInventoryRestoreTest

### Community 86 - "Frontier"
Cohesion: 0.23
Nodes (5): Chunk, Frontier, History, Result, ResidentOutputCycleFacts

### Community 87 - ".refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished"
Cohesion: 0.22
Nodes (3): ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 88 - "CachePublisher"
Cohesion: 0.11
Nodes (4): CachePublisher, SimpleFileVisitor<>, CachePublisherTest, CacheUsageTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.12
Nodes (16): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED, ChunkCatchUp (+8 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "ResidentChunkSourceDriver"
Cohesion: 0.14
Nodes (7): ResidentChunkSourceDriver, Attempt, Baseline, Pending, Sink, ResidentChunkSourceOutputStaging, Stage

### Community 94 - "Snapshot adapter"
Cohesion: 0.06
Nodes (37): BlockSnapshotRestore, BlockSnapshotRestoreTest, Goal, Accessors and mixins, Block entities and pistons, Block entities: canonical data hygiene, Blocks restore staging, Boundary contract (+29 more)

### Community 96 - "RedstoneSetGraph"
Cohesion: 0.35
Nodes (4): Boundary, Chunk, Revision, RedstoneSetGraph

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.26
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

### Community 109 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.13
Nodes (7): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 113 - "BorderBandIndexTest"
Cohesion: 0.13
Nodes (9): Dependency, Identity, Node, NodeType, BLOCK, VIRTUAL_QC, Rule, BorderBandIndexTest (+1 more)

### Community 115 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 119 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 120 - ".resolve"
Cohesion: 0.13
Nodes (10): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+2 more)

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 126 - "CompletedCycles"
Cohesion: 0.07
Nodes (20): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+12 more)

### Community 127 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 128 - "CoWorld Handshake"
Cohesion: 0.17
Nodes (12): Additional Resources, CoWorld Handshake, Detailed Implementation Plan, Future Improvements, Goals, Non-Functional Requirements, Non-Goals, Open Questions (+4 more)

### Community 129 - "ManifestBuilder"
Cohesion: 0.21
Nodes (5): ManifestBuilder, ChangedDuringBuildException, EntryBudget, FileHasher, Stamp

### Community 130 - ".stage"
Cohesion: 0.34
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 131 - "ResidentChunkLightBoundary.java"
Cohesion: 0.22
Nodes (3): ResidentChunkLightBoundary, Access, View

### Community 137 - "CompoundFrame"
Cohesion: 0.21
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 139 - "SnapshotEnvelopeBatch"
Cohesion: 0.11
Nodes (10): ResidentChunkMetadataRestore, MapRows, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow (+2 more)

### Community 140 - ".requireFullHeightmaps"
Cohesion: 0.27
Nodes (3): ChunkTerrainRestore, Staged, ChunkTerrainRestoreTest

### Community 142 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 143 - "BorderBandIndex"
Cohesion: 0.20
Nodes (9): BorderBandIndex, Detection, Status, MISSING, RESOLVED, STALE, UNSUPPORTED, WORLD_UNSUPPORTED (+1 more)

### Community 145 - "CoWorldLog"
Cohesion: 0.12
Nodes (5): CoWorldLog, CoWorldLog, CoWorldLog, CoWorldLogTest, Verified native shape

### Community 146 - "OneShotAccess"
Cohesion: 0.14
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 147 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 150 - "Summary"
Cohesion: 0.20
Nodes (5): Bands, Position, Summary, UnsupportedDependency, Evidence

### Community 163 - "Initial sync"
Cohesion: 0.20
Nodes (10): Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync, Mod-state policy, Mods, config, runtime and world scope, Order, Purpose (+2 more)

### Community 165 - "Alternatives Considered"
Cohesion: 0.33
Nodes (6): Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered

### Community 167 - "HandshakeHandler"
Cohesion: 0.10
Nodes (8): CoWorldConfig, HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, SessionManager

### Community 170 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 180 - ".stage"
Cohesion: 0.38
Nodes (3): ChunkLightRestore, Layer, `extra` chunk metadata

### Community 182 - "ScopeState"
Cohesion: 0.33
Nodes (5): FixedChunkCycleFacts, ScopeState, CHANGING, FIXED_ACTIVE, PAUSED

### Community 183 - "Kind"
Cohesion: 0.33
Nodes (6): Kind, MOVEMENT, POTENTIAL_QC, SIGNAL, STRUCTURAL, UPDATE

### Community 184 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 185 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, PREPARING, READY, STOP_REQUESTED, STOPPED

### Community 187 - "ReservationStatus"
Cohesion: 0.50
Nodes (4): ReservationStatus, ACTIVE, CANCELING, EXPIRED_PENDING_RETIREMENT

## Knowledge Gaps
- **98 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+93 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 692 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **81 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `ClaimArbiterTest`, `ServerSyncCoordinator.java`, `OwnershipLedgerTest`, `.snapshotEnvelope`, `net.minecraft.nbt.ListTag`, `net.minecraft.world.level.chunk.LevelChunk`, `ResidentChunkDeltaBindingTest`, `SourceHandoverFence`, `AdapterManifestTest`, `LedgerBackedArbitrationTest`, `Snapshot adapter`, `map`, `list`, `SnapshotEnvelopeBatch`, `SnapshotEntityGraphTest`?**
  _High betweenness centrality (0.035) - this node is a cross-community bridge._
- **Are the 30 inferred relationships involving `CanonicalWriter` (e.g. with `.canonical()` and `.applyNextAtPausedTickTail()`) actually correct?**
  _`CanonicalWriter` has 30 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _98 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `CoWorldCommon` be split into smaller, more focused modules?**
  _Cohesion score 0.09420289855072464 - nodes in this community are weakly interconnected._
- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldCommon`, `net.minecraft.world.level.chunk.LevelChunk`, `.stage`?**
  _High betweenness centrality (0.021) - this node is a cross-community bridge._
- **Should `ServerSyncCoordinator.java` be split into smaller, more focused modules?**
  _Cohesion score 0.038838709677419356 - nodes in this community are weakly interconnected._
- **Why does `Scope` connect `Scope` to `ResidentOutputCycleFactsTest`, `net.minecraft.world.level.chunk.LevelChunk`, `ResidentChunkDeltaBindingTest`, `ResidentChunkSourceOutputStagingTest`, `net.minecraft.world.level.ChunkPos`, `Frontier`, `ChunkDeltaReceiver`, `ResidentChunkSourceDriver`, `AdmittedDeltaTest`, `Initial sync`?**
  _High betweenness centrality (0.017) - this node is a cross-community bridge._