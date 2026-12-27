# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 324 files · ~196,640 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 5422 nodes · 20024 edges · 263 communities (117 shown, 146 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 1985 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `9b190cd0`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- ClientSyncReceiver
- net.minecraft.world.level.ChunkPos
- coremodel.md
- CoWorldCommon.java
- LedgerBackedArbitrationTest
- with
- BlockEntityCapture
- steps
- net.minecraft.nbt.CompoundTag
- Single implementation list
- Client server bootstrap
- ResidentChunkDeltaBindingTest.java
- Core model: live chunk simulation offloading
- .loadOrCreate
- InputSnapshotCodecTest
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
- ResidentBorderBandCaptureTest
- PingProber
- CoWorld
- TopologyChangeDecisionTest
- OwnershipLedger
- VanillaDirectedSignalRuleTest
- SyncAttemptTest
- release_app.py
- .set
- Delta sync
- CycleEnvelopeCodec
- arraylist
- Assignment
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- org.spongepowered.asm.mixin.Mixin
- Disconnect
- Server configuration
- Entity handover
- ClientSyncBridge
- ConsolidationReservationCompositionTest.java
- RngCaptureTest
- net.minecraft.nbt.Tag
- ExtraCapture
- Boundary
- CanonicalWriter
- ResidentChunkDeltaBindingTest
- FixedChunkCycleFactsTest
- ServerSyncCoordinator.java
- Attempt
- org.junit.jupiter.params.ParameterizedTest
- CompositeBehaviorMixin.java
- HandBackTrackerTest
- ScheduledTickCapture
- CacheDeclarationTest
- SubServer
- .project
- Boundary
- .roots
- OneShotFixture
- CycleEnvelopeCodecTest
- env
- SyncAttempt
- CoWorldServer.java
- ExecutionSource
- AdapterManifestTest
- .loadManifest
- .reason
- ResidentChunkLightBoundary.java
- InputWatermark
- net.minecraft.network.FriendlyByteBuf
- State
- CoWorldLog
- ReleaseAppTests
- Position
- FixedChunkCycleEnvelopeTest
- CachePublisher
- ResidentChunkSourceOutputStagingTest
- ChunkDeltaReceiver
- net.minecraft.world.level.chunk.LevelChunk
- land
- ResidentChunkSourceDriver
- Snapshot adapter
- AdmittedDeltaTest
- InputReplayWindow
- .preflight
- CompletedCycles
- CoWorld release App rollout
- BackgroundSyncQueueTest
- net.minecraft.nbt.ListTag
- list
- net.minecraft.world.level.block.state.BlockState
- plan
- stage
- SyncSendLedger
- org.spongepowered.asm.mixin.injection.Inject
- Bugs
- MultiBorderPreviewTest
- History
- .around
- VillagerBehaviorCapture
- TokenBucketTest
- Raw
- BlockEventCapture
- AdapterManifestLoader.java
- .resolve
- .end
- .replaceAtPausedTickTail
- Hosted release App pilot proposal, not started
- SensingCapture.java
- .get
- OneShotAccess
- ChunkCatchUpSession
- CoWorld Handshake
- SyncWireTest
- CompoundFrame
- .captureSelector
- net.minecraft.world.entity.LivingEntity
- CycleResendAdmissionTest
- CanonicalNbtTest
- org.junit.jupiter.api.Test
- RedstoneSetGraphTest
- VanillaObserverRuleTest
- NavigationCapture
- InputScope
- Refusal
- net.minecraft.server.level.ServerLevel
- SyncAllowance
- Reader
- ScheduledTickCaptureTest
- SnapshotArmorStandRestore.java
- Limits
- ManifestBuilder
- ConsolidationSourcePlannerTest
- .stage
- .prepare
- ChunkHashComparerTest
- CanonicalReader
- NativeScheduledTickBoundary.java
- .requireFullHeightmaps
- PiglinAiMixin.java
- .writeValue
- RngCapture
- .stage
- InputFrontierBindingTest
- FixedChunkCycleRetentionTest
- .field
- HandshakeHandler
- .bind
- .installFirstAtPausedTickTail
- AdmittedDelta
- CoWorldLog
- Admission
- SnapshotEntityGraphTest
- State
- PathCapture
- Handshake
- HandBackTrackerTest.java
- ChestInventoryRestore.java
- VanillaObserverRearNotificationRuleTest
- testing.md
- UnknownRandomSource
- Receipt
- Partitions
- `random` compound
- AdapterManifestException
- `extra.block_events`

## God Nodes (most connected - your core abstractions)
1. `TransferUnit` - 132 edges
2. `CanonicalWriter` - 113 edges
3. `SyncManifest` - 94 edges
4. `OwnershipLedger` - 92 edges
5. `ManifestEntry` - 83 edges
6. `Boundary` - 71 edges
7. `BrainCaptureTest` - 69 edges
8. `Chunk` - 65 edges
9. `CompletedCycles` - 64 edges
10. `RedstoneSetGraph` - 63 edges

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

## Communities (263 total, 146 thin omitted)

### Community 1 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.11
Nodes (10): SnapshotEntityGraph, Member, Row, TransferUnit, OwnerLookup, LedgerOwnerLookup, TopologyChangeDecision, ActiveCacheArea (+2 more)

### Community 3 - "CoWorldCommon.java"
Cohesion: 0.09
Nodes (19): CoWorldClientClient, CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server package (+11 more)

### Community 4 - "LedgerBackedArbitrationTest"
Cohesion: 0.05
Nodes (22): ArbitrationRoundReservations, Round, ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY (+14 more)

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

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.12
Nodes (7): InputSnapshotCodec, Limits, ValueCodec, InputSnapshotCodecTest, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

### Community 15 - "HelloTest"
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

### Community 19 - "net.minecraft.world.entity.ai.behavior.BehaviorControl"
Cohesion: 0.22
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

### Community 20 - "Decline"
Cohesion: 0.08
Nodes (6): CoWorldDefaults, Accept, Decline, ProtocolVersion, AcceptTest, DeclineTest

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
Cohesion: 0.10
Nodes (5): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 27 - "PingProber"
Cohesion: 0.21
Nodes (3): PingProber, Echo, Pending

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - "TopologyChangeDecisionTest"
Cohesion: 0.16
Nodes (8): Outcome, CLASSIFIED, INCOMPLETE_SAMPLE, RESERVED, STALE_SAMPLE, UNRESOLVED_TOPOLOGY, Result, TopologyChangeDecisionTest

### Community 33 - "OwnershipLedger"
Cohesion: 0.09
Nodes (20): OwnershipLedger, Abort, Attempt, Boundary, Chunk, Commit, Committed, Fence (+12 more)

### Community 35 - "SyncAttemptTest"
Cohesion: 0.15
Nodes (4): CachePins, WriteQueue, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.15
Nodes (32): api(), bump_subject(), candidate_plan(), checked_jar(), command(), existing_release(), git(), history() (+24 more)

### Community 37 - ".set"
Cohesion: 0.11
Nodes (4): AdapterAccessor, MethodAccessor, AdapterAccessorTest, Fixture

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 39 - "CycleEnvelopeCodec"
Cohesion: 0.10
Nodes (8): Candidate, Change, Header, Pending, Target, CycleEnvelopeCodec, Envelope, Limits

### Community 41 - "Assignment"
Cohesion: 0.08
Nodes (10): CrossingPredictor, Assignment, Position, PlayerAuthorityTracker, StandbyChange, TickCompletion, TickStart, Transfer (+2 more)

### Community 42 - "SyncManifest"
Cohesion: 0.08
Nodes (5): ManifestEntry, RuntimeArtifact, SyncManifest, ManifestEntryTest, SyncManifestTest

### Community 43 - "Multi-client arbitration"
Cohesion: 0.33
Nodes (6): Distance and simultaneous claims, Eligible claims, How it interacts with the rest, Multi-client arbitration, The rule, What it's for

### Community 44 - "Player border handover"
Cohesion: 0.33
Nodes (6): Crossing tick, Ownership borders, Player border handover, Preparation, Teleport, What players see

### Community 45 - "Rejoin"
Cohesion: 0.33
Nodes (6): Active area and hashes, Canonical chunk hash, format 1, Compatibility, Purpose, Rejoin, Snapshot adapter schema status

### Community 46 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.08
Nodes (13): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetWalkTargetFromBlockMemoryMixin, SetWalkTargetFromLookTargetMixin (+5 more)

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
Cohesion: 0.11
Nodes (8): ClientNetworkBridge, ClientSyncBridge, Play, Retention, ClientSettings, HelloSender, ClientSyncBridgeTest, Link

### Community 52 - "ConsolidationReservationCompositionTest.java"
Cohesion: 0.08
Nodes (21): Proposal, ConsolidationOccupancy, HELD, Frontier, MemberView, INSTANCE, Reservation, ReservationStatus (+13 more)

### Community 54 - "net.minecraft.nbt.Tag"
Cohesion: 0.07
Nodes (8): BrainCapture, LiveMemories, Prepared, EntityMemoryCapture, Binding, MovementBehaviorCapture, VisibilityMemoryCapture, VisibilityMemoryCaptureTest

### Community 56 - "Boundary"
Cohesion: 0.11
Nodes (3): Boundary, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 59 - "FixedChunkCycleFactsTest"
Cohesion: 0.13
Nodes (4): Boundary, ResidentOutputCycleFacts, Facts, FixedChunkCycleFactsTest

### Community 60 - "ServerSyncCoordinator.java"
Cohesion: 0.05
Nodes (8): SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart, SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>

### Community 61 - "Attempt"
Cohesion: 0.06
Nodes (22): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+14 more)

### Community 62 - "org.junit.jupiter.params.ParameterizedTest"
Cohesion: 0.15
Nodes (3): CoWorldConfig, CoWorldConfigTest, Setting

### Community 63 - "CompositeBehaviorMixin.java"
Cohesion: 0.13
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.10
Nodes (6): ChunkSnapshotCapture, NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest

### Community 66 - "CacheDeclarationTest"
Cohesion: 0.10
Nodes (14): CacheDeclaration, CacheDeclarationTest, 9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create), Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities (+6 more)

### Community 67 - "SubServer"
Cohesion: 0.09
Nodes (15): ConsolidationReadiness, HistoryBoundary, Observation, PreparedRoster, Receipt, ConsolidationReservations, ConsolidationHold, ConsolidationStopProposal (+7 more)

### Community 69 - "Boundary"
Cohesion: 0.10
Nodes (21): BorderBandIndex, Boundary, Chunk, Detection, Revision, Status, MISSING, RESOLVED (+13 more)

### Community 70 - ".roots"
Cohesion: 0.15
Nodes (8): ExecutionRoot, ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture, ServerSyncCoordinatorTest

### Community 73 - "env"
Cohesion: 0.13
Nodes (27): steps, steps, BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME (+19 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.09
Nodes (12): Pin, ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE (+4 more)

### Community 75 - "CoWorldServer.java"
Cohesion: 0.08
Nodes (11): SyncAdmission, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING, SyncIdentity, CoWorldServer (+3 more)

### Community 76 - "ExecutionSource"
Cohesion: 0.12
Nodes (4): ExecutionSource, FrozenExecutionSource, PartSource, SyncFailure

### Community 79 - ".reason"
Cohesion: 0.09
Nodes (4): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest, SyncAdmissionTest

### Community 80 - "ResidentChunkLightBoundary.java"
Cohesion: 0.06
Nodes (13): ChunkLightRestore, Layer, PublishedLightGate, Access, Busy, ResidentChunkLightBoundary, Access, View (+5 more)

### Community 82 - "net.minecraft.network.FriendlyByteBuf"
Cohesion: 0.06
Nodes (3): ResidentChunkDeltaInstall, CoWorldPackets, CoWorldPacketsValidationTest

### Community 84 - "CoWorldLog"
Cohesion: 0.17
Nodes (3): CoWorldLog, CoWorldLogTest, Verified native shape

### Community 85 - "ReleaseAppTests"
Cohesion: 0.15
Nodes (7): CheckedArtifact, Plan, stage_build(), stage_ref(), ReleaseAppTests, check(), invoke()

### Community 86 - "Position"
Cohesion: 0.08
Nodes (14): Bands, Position, UnsupportedDependency, Dependency, Node, NodeType, BLOCK, VIRTUAL_QC (+6 more)

### Community 88 - "CachePublisher"
Cohesion: 0.12
Nodes (4): CachePublisher, SimpleFileVisitor<>, CachePublisherTest, CacheUsageTest

### Community 89 - "ResidentChunkSourceOutputStagingTest"
Cohesion: 0.31
Nodes (3): CheckedUnchanged, Output, ResidentChunkSourceOutputStagingTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.26
Nodes (7): Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Stalled

### Community 91 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.19
Nodes (5): Baseline, Pending, ResidentChunkSourceTrack, Started, Scope

### Community 92 - "land"
Cohesion: 0.09
Nodes (26): needs, permissions, runs-on, timeout-minutes, concurrency, cancel-in-progress, group, if (+18 more)

### Community 93 - "ResidentChunkSourceDriver"
Cohesion: 0.18
Nodes (6): ResidentChunkSourceDriver, Attempt, Changed, Sink, ResidentChunkSourceOutputStaging, Stage

### Community 94 - "Snapshot adapter"
Cohesion: 0.09
Nodes (22): Goal, Accessors and mixins, Block entities and pistons, Entities and AI, Fail-closed rules, Goal-class coverage, Identity and versioning, Labels used in this document (+14 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.15
Nodes (10): InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY, RETIRED (+2 more)

### Community 97 - ".preflight"
Cohesion: 0.26
Nodes (6): VanillaPistonMoveFootprint, Footprint, Move, Refused, Result, VanillaPistonMoveFootprintTest

### Community 98 - "CompletedCycles"
Cohesion: 0.12
Nodes (3): CompletedCycles, BaselineFence, CompletedCyclesTest

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.26
Nodes (4): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest

### Community 103 - "net.minecraft.nbt.ListTag"
Cohesion: 0.07
Nodes (5): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, ChunkSectionRestoreTest, HolderOwner<>

### Community 104 - "list"
Cohesion: 0.05
Nodes (3): Frontier, ChunkCatchUp, RealServer

### Community 105 - "net.minecraft.world.level.block.state.BlockState"
Cohesion: 0.14
Nodes (8): ResidentChunkBlockRestore, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow, TickRows

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 109 - "org.spongepowered.asm.mixin.injection.Inject"
Cohesion: 0.12
Nodes (5): AcquirePoiMixin, SetClosestHomeAsWalkTargetMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 112 - "History"
Cohesion: 0.16
Nodes (10): Chunk, Frontier, Group, History, FixedChunkCycleFacts, Result, ScopeState, CHANGING (+2 more)

### Community 113 - ".around"
Cohesion: 0.16
Nodes (3): TpsGuard, TpsGuardTest, ActiveCacheAreaTest

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.16
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 119 - "AdapterManifestLoader.java"
Cohesion: 0.20
Nodes (4): DefaultValue, Entry, Field, AdapterManifestLoader

### Community 120 - ".resolve"
Cohesion: 0.09
Nodes (15): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+7 more)

### Community 122 - ".replaceAtPausedTickTail"
Cohesion: 0.20
Nodes (3): ResidentChunkMetadataRestore, MapRows, ResidentChunkMetadataRestoreTest

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 126 - "OneShotAccess"
Cohesion: 0.15
Nodes (5): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin, SetHiddenStateMixin

### Community 127 - "ChunkCatchUpSession"
Cohesion: 0.17
Nodes (5): ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 130 - "CompoundFrame"
Cohesion: 0.17
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 132 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.20
Nodes (3): VisibilityMemoryAccess, SetEntityLookTargetSometimesMixin, VisibilityMemoryMixin

### Community 136 - "org.junit.jupiter.api.Test"
Cohesion: 0.08
Nodes (4): CycleResendHistoryTest, CanonicalWriterTest, ProtocolVersionTest, ChunkCatchUpSessionTest

### Community 137 - "RedstoneSetGraphTest"
Cohesion: 0.12
Nodes (5): Coverage, PARTIAL, UNBOUNDED, Component, RedstoneSetGraphTest

### Community 140 - "InputScope"
Cohesion: 0.18
Nodes (5): InputDelivery, InputScope, InputSequencer, Action, Decoded

### Community 141 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 142 - "net.minecraft.server.level.ServerLevel"
Cohesion: 0.16
Nodes (11): NativeTailCapture, Cancellation, Captured, Pending, NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS (+3 more)

### Community 149 - "ManifestBuilder"
Cohesion: 0.16
Nodes (7): ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher, Stamp, UnsupportedEntryException

### Community 150 - "ConsolidationSourcePlannerTest"
Cohesion: 0.25
Nodes (4): ConsolidationSourcePlanner, Plan, UnitSources, ConsolidationSourcePlannerTest

### Community 164 - "ChunkHashComparerTest"
Cohesion: 0.10
Nodes (12): CanonicalChunkHasher, ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP (+4 more)

### Community 201 - ".stage"
Cohesion: 0.19
Nodes (6): ChunkHeightmapRestore, Layer, ChunkTerrainRestore, Staged, ChunkHeightmapRestoreTest, `extra` chunk metadata

### Community 203 - "InputFrontierBindingTest"
Cohesion: 0.20
Nodes (5): InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest, ValueCodec<Chunk>

### Community 204 - "FixedChunkCycleRetentionTest"
Cohesion: 0.13
Nodes (5): CycleResendHistory, Batch, FixedChunkCycleRetention, Result, FixedChunkCycleRetentionTest

### Community 208 - ".installFirstAtPausedTickTail"
Cohesion: 0.15
Nodes (12): ResidentChunkSnapshotInstall, ExpectedBaseline, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync, Mod-state policy, Mods, config, runtime and world scope (+4 more)

### Community 209 - "AdmittedDelta"
Cohesion: 0.18
Nodes (7): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 211 - "Admission"
Cohesion: 0.17
Nodes (12): Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE, INVALID (+4 more)

### Community 213 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 215 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 217 - "HandBackTrackerTest.java"
Cohesion: 0.25
Nodes (6): Phase, ACTIVE, COMPLETE, GRACE, RECOVERY, RETURNING

### Community 220 - "ChestInventoryRestore.java"
Cohesion: 0.12
Nodes (6): ChestInventoryRestore, ChestInventoryRestoreTest, Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks

### Community 256 - "Partitions"
Cohesion: 0.14
Nodes (4): Partition, Partitions, PartitionState, PositionRandom

### Community 257 - "`random` compound"
Cohesion: 0.40
Nodes (5): Capture and restore, Exact encoding, Partition model, `random` compound, Tests

### Community 259 - "`extra.block_events`"
Cohesion: 0.50
Nodes (4): Boundary contract, Encoding and restore, `extra.block_events`, Verified native shape

## Knowledge Gaps
- **103 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+98 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 776 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **146 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldCommon.java`, `net.minecraft.server.level.ServerLevel`, `.stage`, `ChestInventoryRestore.java`, ``random` compound`, ``extra.block_events``?**
  _High betweenness centrality (0.032) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _103 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `net.minecraft.world.level.ChunkPos` be split into smaller, more focused modules?**
  _Cohesion score 0.11153846153846154 - nodes in this community are weakly interconnected._
- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `LedgerBackedArbitrationTest`, `TopologyChangeDecisionTest`, `OwnershipLedger`, `ConsolidationReservationCompositionTest.java`, `CanonicalWriter`, `Attempt`, `HandBackTrackerTest`, `SubServer`, `Boundary`, `AdapterManifestTest`, `Snapshot adapter`, `list`, `net.minecraft.world.level.block.state.BlockState`, `SnapshotArmorStandRestore.java`, `ConsolidationSourcePlannerTest`, `.bind`, `.installFirstAtPausedTickTail`, `SnapshotEntityGraphTest`, `HandBackTrackerTest.java`?**
  _High betweenness centrality (0.027) - this node is a cross-community bridge._
- **Should `CoWorldCommon.java` be split into smaller, more focused modules?**
  _Cohesion score 0.08831908831908832 - nodes in this community are weakly interconnected._
- **Why does `CanonicalWriter` connect `CanonicalWriter` to `ExtraCapture`, `ScheduledTickCapture`, `ResidentChunkLightBoundary.java`, `net.minecraft.world.level.chunk.LevelChunk`, `list`, `BlockEventCapture`, `.end`, `CompoundFrame`, `org.junit.jupiter.api.Test`, `ScheduledTickCaptureTest`, `Limits`?**
  _High betweenness centrality (0.020) - this node is a cross-community bridge._