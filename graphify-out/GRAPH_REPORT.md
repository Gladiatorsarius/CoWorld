# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 341 files · ~207,486 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 5743 nodes · 21463 edges · 285 communities (126 shown, 159 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 2048 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `2dfa255f`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- .applyNextAtPausedTickTail
- SnapshotEnvelopeBatch
- coremodel.md
- CoWorldCommon
- ClaimArbiterTest
- with
- BlockEntityCapture
- steps
- net.minecraft.nbt.CompoundTag
- Single implementation list
- Client server bootstrap
- ResidentChunkDeltaBindingTest.java
- Core model: live chunk simulation offloading
- SyncIdentity
- InputSnapshotCodecTest
- net.minecraft.network.FriendlyByteBuf
- AGENTS.md
- pull_request_template.md
- Syncing order
- .get
- Decline
- dry_run
- Border-only connection detection
- OwnershipLedger
- Ownership handover
- BrainCaptureTest
- ResidentBorderBandCaptureTest
- PingProber
- CoWorld
- ResidentOutputCycleFactsTest
- Offer
- TopologyChangeDecisionTest
- SyncAttemptTest
- release_app.py
- LedgerBackedArbitrationTest
- Delta sync
- CycleEnvelopeCodec
- Assignment
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- Disconnect
- Server configuration
- Entity handover
- FieldAccessor
- .end
- ConsolidationHold
- RngCaptureTest
- net.minecraft.nbt.Tag
- ExtraCapture
- Boundary
- .around
- ResidentChunkDeltaBindingTest
- FixedChunkCycleFactsTest
- org.spongepowered.asm.mixin.Mixin
- Attempt
- ResidentChunkSourceDriver
- Refusal
- HandBackTrackerTest
- net.minecraft.nbt.ListTag
- ReleaseAppTests
- .loadOrCreate
- .project
- Boundary
- .roots
- ChestInventoryRestore.java
- CycleEnvelopeCodecTest
- env
- SyncAttempt
- CoWorldServer.java
- Partitions
- AdapterManifestTest
- OneShotFixture
- org.junit.jupiter.params.ParameterizedTest
- .reason
- InputWatermark
- CompletedCyclesTest
- .stage
- ServerSyncCoordinator.java
- VanillaDirectedSignalRuleTest
- Position
- FixedChunkCycleEnvelopeTest
- CachePublisher
- ConsolidationAttemptLedgerTest
- ChunkDeltaReceiver
- Classified
- land
- ResidentChunkSourceOutputStagingTest
- Snapshot adapter
- AdmittedDeltaTest
- InputReplayWindow
- NativePistonProposalAdapterTest
- CompletedCycles
- CoWorld release App rollout
- BackgroundSyncQueueTest
- VanillaObserverRuleTest
- net.minecraft.world.level.ChunkPos
- .stage
- plan
- stage
- SyncSendLedger
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- Bugs
- MultiBorderPreviewTest
- ClientSyncBridge
- .revisionId
- VillagerBehaviorCapture
- History
- Raw
- BlockEventCapture
- ConsolidationScopeProjectionTest
- .resolve
- .view
- ResidentChunkLightBoundary.java
- Hosted release App pilot proposal, not started
- SensingCaptureTest.java
- .replaceAtPausedTickTail
- OneShotAccess
- CompositeBehaviorMixin.java
- CoWorld Handshake
- ManifestBuilder
- CanonicalWriter
- GoalCoverage.java
- ObservedStopProjectionTest
- CycleResendAdmissionTest
- CanonicalNbtTest
- org.junit.jupiter.api.Test
- RedstoneSetGraphTest
- NavigationCapture
- FixedChunkCycleRetentionTest
- InputScope
- net.minecraft.server.level.ServerLevel
- .configuringEitherModuleSetsTheSharedDebugSwitch
- ChunkSectionRestoreTest
- Reader
- org.junit.jupiter.api.BeforeAll
- ConnectionSendMixin.java
- ConsolidationStopProposalTest
- ConsolidationSourcePlannerTest
- CoWorldPackets
- .prepare
- ChunkHashComparerTest.java
- ChunkDeltaReceiverTest
- State
- SourceHandoverFenceTest
- CanonicalReader
- list
- PositionRandom
- .stage
- TokenBucketTest
- Chunk
- net.minecraft.world.level.chunk.LevelChunk
- VanillaObserverRearNotificationRuleTest
- .writeValue
- ChunkSectionRestoreTest.java
- ScheduledTickCaptureTest
- CoWorldLog
- .stage
- State
- State
- Stage
- PathCapture
- Handshake
- SyncFilePart
- .project
- ConsolidationReservationCompositionTest.java
- SyncAdmission
- PiglinAiMixin.java
- .bind
- Phase
- .captureAtTickTail
- SnapshotEntityGraphTest
- CompoundFrame
- UnknownRandomSource
- net.minecraft.world.entity.LivingEntity
- CancelStatus
- .committedBytes
- Phase
- ReservationStatus
- View
- RngCapture

## God Nodes (most connected - your core abstractions)
1. `TransferUnit` - 163 edges
2. `OwnershipLedger` - 124 edges
3. `CanonicalWriter` - 113 edges
4. `SyncManifest` - 94 edges
5. `ManifestEntry` - 83 edges
6. `Boundary` - 76 edges
7. `History` - 75 edges
8. `CompletedCycles` - 72 edges
9. `Chunk` - 72 edges
10. `SubServer` - 71 edges

## Surprising Connections (you probably didn't know these)
- `Exchange` --references--> `CoWorldPackets`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Compatibility and cache validity` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- ``subTickCount`` --references--> `TransferUnit`  [INFERRED]
  docs/adapter.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/types/TransferUnit.java
- `Server package` --references--> `CoWorldServer`  [INFERRED]
  docs/folder-structure.md → CoWorld/src/main/java/gladiatorsarius/coworld/server/CoWorldServer.java
- `Logging plan` --references--> `CoWorldCommon`  [INFERRED]
  docs/adapter.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java

## Import Cycles
- None detected.

## Communities (285 total, 159 thin omitted)

### Community 0 - ".applyNextAtPausedTickTail"
Cohesion: 0.10
Nodes (5): CanonicalNbt, Limits, ResidentChunkSnapshotInstall, ExpectedBaseline, CanonicalReaderTest

### Community 1 - "SnapshotEnvelopeBatch"
Cohesion: 0.13
Nodes (11): SnapshotEntityGraph, Member, Row, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata (+3 more)

### Community 2 - "coremodel.md"
Cohesion: 0.33
Nodes (3): How a test looks, Testing, CoWorld

### Community 3 - "CoWorldCommon"
Cohesion: 0.11
Nodes (17): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Server package, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create), Levels (+9 more)

### Community 4 - "ClaimArbiterTest"
Cohesion: 0.11
Nodes (14): ClaimArbiter, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner, Position (+6 more)

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.13
Nodes (3): BlockEntityCapture, PistonState, BlockEntityCaptureTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.07
Nodes (6): EntityCapture, CreeperSwelling, Overlay, SnapshotArmorStandRestore, EntityCaptureTest, SnapshotArmorStandRestoreTest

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

### Community 13 - "SyncIdentity"
Cohesion: 0.11
Nodes (7): CacheEvictionInventory, CacheEvictionOrder, Ranked, CacheUseIndex, State, SyncIdentity, CacheEvictionInventoryTest

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.12
Nodes (7): InputSnapshotCodec, Limits, ValueCodec, InputSnapshotCodecTest, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

### Community 15 - "net.minecraft.network.FriendlyByteBuf"
Cohesion: 0.07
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
Cohesion: 0.13
Nodes (4): CompositeBehaviorCapture, MovementBehaviorCapture, TimedBehaviorCapture, Slot

### Community 20 - "Decline"
Cohesion: 0.07
Nodes (10): ClientNetworkBridge, ClientSettings, HelloSender, CoWorldLog, CoWorldDefaults, Accept, Decline, ProtocolVersion (+2 more)

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Border-only connection detection"
Cohesion: 0.22
Nodes (9): Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Dependency-rule requirements, Minimum detector validation cases, Purpose, Redstone, Topology changes and moving machines (+1 more)

### Community 23 - "OwnershipLedger"
Cohesion: 0.12
Nodes (17): ConsolidationAttempts, CancelEvidence, Disarmed, Resumed, Cancellation, CommitPlan, Endpoint, Group (+9 more)

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "BrainCaptureTest"
Cohesion: 0.10
Nodes (5): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 27 - "PingProber"
Cohesion: 0.09
Nodes (10): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber, Echo (+2 more)

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 33 - "Offer"
Cohesion: 0.11
Nodes (8): Abort, Attempt, Boundary, Commit, FinalState, Offer, Owner, OwnershipLedgerTest

### Community 34 - "TopologyChangeDecisionTest"
Cohesion: 0.17
Nodes (8): Outcome, CLASSIFIED, INCOMPLETE_SAMPLE, RESERVED, STALE_SAMPLE, UNRESOLVED_TOPOLOGY, Result, TopologyChangeDecisionTest

### Community 35 - "SyncAttemptTest"
Cohesion: 0.14
Nodes (6): CachePins, ExecutionFileInspection, Details, CacheEvictionOrderTest, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.15
Nodes (32): api(), bump_subject(), candidate_plan(), checked_jar(), command(), existing_release(), git(), history() (+24 more)

### Community 37 - "LedgerBackedArbitrationTest"
Cohesion: 0.17
Nodes (4): LedgerBackedArbitration, MemberSample, Sample, LedgerBackedArbitrationTest

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 39 - "CycleEnvelopeCodec"
Cohesion: 0.12
Nodes (7): Change, Group, Target, CycleEnvelopeCodec, Envelope, Limits, FixedChunkCycleEnvelope

### Community 41 - "Assignment"
Cohesion: 0.07
Nodes (14): CrossingPredictor, Assignment, OwnerLookup, Position, LedgerOwnerLookup, PlayerAuthorityTracker, StandbyChange, TickCompletion (+6 more)

### Community 42 - "SyncManifest"
Cohesion: 0.05
Nodes (20): CacheDeclaration, ManifestEntry, RuntimeArtifact, SyncManifest, CacheDeclarationTest, Check, ManifestEntryTest, SyncManifestTest (+12 more)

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

### Community 50 - "FieldAccessor"
Cohesion: 0.08
Nodes (7): AdapterAccessor, FieldAccessor, MethodAccessor, Mismatch, Timing, AdapterAccessorTest, Fixture

### Community 52 - "ConsolidationHold"
Cohesion: 0.12
Nodes (10): ConsolidationReadiness, PreparedRoster, Chunk, Committed, ConsolidationHold, ConsolidationStopProposal, Fence, HeldMember (+2 more)

### Community 54 - "net.minecraft.nbt.Tag"
Cohesion: 0.09
Nodes (7): BrainCapture, LiveMemories, Prepared, EntityMemoryCapture, Binding, VisibilityMemoryCapture, VisibilityMemoryCaptureTest

### Community 56 - "Boundary"
Cohesion: 0.16
Nodes (6): ChunkCatchUp, Boundary, Delta, Scope, ChunkCatchUpSession, ChunkCatchUpTest

### Community 57 - ".around"
Cohesion: 0.16
Nodes (3): TpsGuard, TpsGuardTest, ActiveCacheAreaTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.20
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "FixedChunkCycleFactsTest"
Cohesion: 0.13
Nodes (5): Boundary, FixedChunkCycleFacts, Result, Facts, FixedChunkCycleFactsTest

### Community 60 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.11
Nodes (11): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetHiddenStateMixin, SetWalkTargetFromBlockMemoryMixin (+3 more)

### Community 61 - "Attempt"
Cohesion: 0.22
Nodes (6): SourceHandoverFence, Attempt, Boundary, Cancellation, Entry, Frontier

### Community 62 - "ResidentChunkSourceDriver"
Cohesion: 0.18
Nodes (8): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink

### Community 63 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 65 - "net.minecraft.nbt.ListTag"
Cohesion: 0.11
Nodes (5): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest

### Community 66 - "ReleaseAppTests"
Cohesion: 0.15
Nodes (7): CheckedArtifact, Plan, stage_build(), stage_ref(), ReleaseAppTests, check(), invoke()

### Community 69 - "Boundary"
Cohesion: 0.07
Nodes (27): ConsolidationReservations, MemberView, BorderBandIndex, Boundary, Chunk, Detection, Revision, Status (+19 more)

### Community 70 - ".roots"
Cohesion: 0.14
Nodes (8): ExecutionRoot, ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture, ServerSyncCoordinatorTest

### Community 73 - "env"
Cohesion: 0.13
Nodes (27): steps, steps, BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME (+19 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.08
Nodes (11): Pin, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE, COMMITTING, RETIRED (+3 more)

### Community 75 - "CoWorldServer.java"
Cohesion: 0.11
Nodes (5): TokenBucket, CoWorldServer, CoWorldLog, ServerSyncCoordinator, Session

### Community 76 - "Partitions"
Cohesion: 0.19
Nodes (3): Partition, Partitions, PartitionState

### Community 77 - "AdapterManifestTest"
Cohesion: 0.06
Nodes (9): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, SnapshotAdapter, Envelope (+1 more)

### Community 79 - "org.junit.jupiter.params.ParameterizedTest"
Cohesion: 0.16
Nodes (3): CoWorldConfig, CoWorldConfigTest, Setting

### Community 80 - ".reason"
Cohesion: 0.09
Nodes (4): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest, SyncAdmissionTest

### Community 81 - "InputWatermark"
Cohesion: 0.17
Nodes (3): Decoded, InputWatermark, OutsideInputsTest

### Community 84 - "ServerSyncCoordinator.java"
Cohesion: 0.04
Nodes (5): SyncPackets, SyncAdmissionResult, SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>

### Community 85 - "VanillaDirectedSignalRuleTest"
Cohesion: 0.09
Nodes (8): Bands, UnsupportedDependency, Rule, VanillaDirectedSignalRule, VanillaObserverRearNotificationRule, VanillaObserverRule, StateResolver, VanillaDirectedSignalRuleTest

### Community 86 - "Position"
Cohesion: 0.11
Nodes (9): Position, NativePistonProposalAdapter, VanillaPistonMoveFootprint, Footprint, Move, Refused, Result, ConsolidationCornerReservationCompositionTest (+1 more)

### Community 88 - "CachePublisher"
Cohesion: 0.15
Nodes (3): CachePublisher, SimpleFileVisitor<>, CachePublisherTest

### Community 89 - "ConsolidationAttemptLedgerTest"
Cohesion: 0.21
Nodes (5): Suppressed, Reclaim, Scope, Frontier, ConsolidationAttemptLedgerTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.18
Nodes (8): AdmittedDelta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt, Stalled

### Community 91 - "Classified"
Cohesion: 0.13
Nodes (15): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+7 more)

### Community 92 - "land"
Cohesion: 0.09
Nodes (26): needs, permissions, runs-on, timeout-minutes, concurrency, cancel-in-progress, group, if (+18 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.08
Nodes (26): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Encoding and restore, Entities and AI, `extra.block_events`, Fail-closed rules (+18 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.15
Nodes (10): InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY, RETIRED (+2 more)

### Community 98 - "CompletedCycles"
Cohesion: 0.07
Nodes (19): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+11 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 104 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.06
Nodes (17): Group, Ownership, TransferUnit, Phase, ACTIVE, COMPLETE, GRACE, RECOVERY (+9 more)

### Community 105 - ".stage"
Cohesion: 0.19
Nodes (6): BlockSnapshotRestore, BlockSnapshotRestoreTest, Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 109 - "net.minecraft.world.entity.ai.behavior.BehaviorControl"
Cohesion: 0.16
Nodes (4): AcquirePoiMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 112 - "ClientSyncBridge"
Cohesion: 0.13
Nodes (7): CoWorldClientClient, ClientSyncBridge, Play, Retention, ClientSyncBridgeTest, Link, Notes

### Community 113 - ".revisionId"
Cohesion: 0.11
Nodes (4): ClientSyncReceiver, SyncAllowance, ClientSyncReceiverTest, SyncAllowanceTest

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 115 - "History"
Cohesion: 0.21
Nodes (6): History, HistoryBoundary, Observation, Receipt, ConsolidationReadinessCompositionTest, ConsolidationReadinessTest

### Community 120 - ".resolve"
Cohesion: 0.11
Nodes (13): EntityGroupMath, Component, Leash, Node, Position, Riding, Topology, EntityOwnershipTracker (+5 more)

### Community 121 - ".view"
Cohesion: 0.23
Nodes (4): ArbitrationRoundReservations, Round, Claimant, ArbitrationRoundReservationsTest

### Community 122 - "ResidentChunkLightBoundary.java"
Cohesion: 0.06
Nodes (13): ChunkLightRestore, Layer, PublishedLightGate, Access, Busy, ResidentChunkLightBoundary, Access, View (+5 more)

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - ".replaceAtPausedTickTail"
Cohesion: 0.24
Nodes (3): ResidentChunkMetadataRestore, MapRows, ResidentChunkMetadataRestoreTest

### Community 126 - "OneShotAccess"
Cohesion: 0.13
Nodes (5): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin, SetClosestHomeAsWalkTargetMixin

### Community 127 - "CompositeBehaviorMixin.java"
Cohesion: 0.13
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - "ManifestBuilder"
Cohesion: 0.07
Nodes (11): ExecutionSource, FrozenExecutionSource, ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher, Stamp (+3 more)

### Community 131 - "GoalCoverage.java"
Cohesion: 0.06
Nodes (3): GoalCoverage, GoalField, GoalCoverageTest

### Community 134 - "CycleResendAdmissionTest"
Cohesion: 0.18
Nodes (3): CycleResendHistory, Batch, CycleResendAdmissionTest

### Community 136 - "org.junit.jupiter.api.Test"
Cohesion: 0.07
Nodes (5): CycleResendHistoryTest, CanonicalWriterTest, ProtocolVersionTest, CacheUseIndexTest, ChunkCatchUpSessionTest

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.14
Nodes (7): FixedChunkCycleRetention, Result, ScopeState, CHANGING, FIXED_ACTIVE, PAUSED, FixedChunkCycleRetentionTest

### Community 140 - "InputScope"
Cohesion: 0.23
Nodes (4): InputDelivery, InputScope, InputSequencer, Action

### Community 141 - "net.minecraft.server.level.ServerLevel"
Cohesion: 0.16
Nodes (11): NativeTailCapture, Cancellation, Captured, Pending, NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS (+3 more)

### Community 142 - ".configuringEitherModuleSetsTheSharedDebugSwitch"
Cohesion: 0.14
Nodes (7): CoWorldLogTest, Capture and restore, Exact encoding, Partition model, `random` compound, Tests, Verified native shape

### Community 147 - "ConnectionSendMixin.java"
Cohesion: 0.23
Nodes (3): ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 164 - "ChunkHashComparerTest.java"
Cohesion: 0.10
Nodes (12): CanonicalChunkHasher, ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP (+4 more)

### Community 187 - ".stage"
Cohesion: 0.18
Nodes (3): ChunkTerrainRestore, Staged, ChunkTerrainRestoreTest

### Community 203 - "Chunk"
Cohesion: 0.20
Nodes (6): Chunk, InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest, ValueCodec<Chunk>

### Community 204 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.17
Nodes (3): ResidentChunkBlockRestore, ResidentChunkSourceTrack, Started

### Community 207 - "ChunkSectionRestoreTest.java"
Cohesion: 0.13
Nodes (4): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, HolderOwner<>

### Community 210 - ".stage"
Cohesion: 0.24
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 211 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 212 - "State"
Cohesion: 0.33
Nodes (6): State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 215 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 217 - "SyncFilePart"
Cohesion: 0.10
Nodes (3): SyncCacheStatus, SyncFilePart, SyncWireTest

### Community 220 - ".project"
Cohesion: 0.25
Nodes (3): StoppedReceipt, ObservedStopProjection, StopAttemptBinding

### Community 239 - "ConsolidationReservationCompositionTest.java"
Cohesion: 0.07
Nodes (22): ConsolidationOccupancy, HELD, Reservation, ReservationView, RESOLVED, DependencyRuleRegistry, Coverage, PARTIAL (+14 more)

### Community 243 - "SyncAdmission"
Cohesion: 0.20
Nodes (6): SyncAdmission, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 255 - "Phase"
Cohesion: 0.25
Nodes (8): Phase, ARMED, CANCEL_PENDING, CANCELED, OPEN, REVOKED, STOPPED, SUPPRESSED

### Community 267 - "CompoundFrame"
Cohesion: 0.23
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.20
Nodes (3): VisibilityMemoryAccess, SetEntityLookTargetSometimesMixin, VisibilityMemoryMixin

### Community 278 - "CancelStatus"
Cohesion: 0.40
Nodes (5): CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED, NEEDS_NATIVE

### Community 280 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, PREPARING, READY, STOP_REQUESTED, STOPPED

### Community 281 - "ReservationStatus"
Cohesion: 0.50
Nodes (4): ReservationStatus, ACTIVE, CANCELING, EXPIRED_PENDING_RETIREMENT

## Knowledge Gaps
- **109 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+104 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 819 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **159 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `CacheDeclaration` connect `SyncManifest` to `net.minecraft.network.FriendlyByteBuf`, `Decline`, `CoWorldPackets`, `list`, `Handshake`?**
  _High betweenness centrality (0.023) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _109 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `.applyNextAtPausedTickTail` be split into smaller, more focused modules?**
  _Cohesion score 0.0975609756097561 - nodes in this community are weakly interconnected._
- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `.applyNextAtPausedTickTail`, `SnapshotEnvelopeBatch`, `ClaimArbiterTest`, `net.minecraft.nbt.CompoundTag`, `OwnershipLedger`, `Offer`, `TopologyChangeDecisionTest`, `LedgerBackedArbitrationTest`, `Assignment`, `assertthrows`, `ConsolidationHold`, `Attempt`, `HandBackTrackerTest`, `Boundary`, `AdapterManifestTest`, `Position`, `ConsolidationAttemptLedgerTest`, `Classified`, `Snapshot adapter`, `History`, `.view`, `ObservedStopProjectionTest`, `ConsolidationStopProposalTest`, `ConsolidationSourcePlannerTest`, `SourceHandoverFenceTest`, `list`, `ConsolidationReservationCompositionTest.java`, `.bind`, `SnapshotEntityGraphTest`, `View`?**
  _High betweenness centrality (0.022) - this node is a cross-community bridge._
- **Should `SnapshotEnvelopeBatch` be split into smaller, more focused modules?**
  _Cohesion score 0.13105413105413105 - nodes in this community are weakly interconnected._
- **Why does `CanonicalWriter` connect `CanonicalWriter` to `.applyNextAtPausedTickTail`, `BlockEntityCapture`, `.end`, `ExtraCapture`, `net.minecraft.nbt.ListTag`, `BlockEventCapture`, `ResidentChunkLightBoundary.java`, `org.junit.jupiter.api.Test`, `State`, `list`, `net.minecraft.world.level.chunk.LevelChunk`, `.captureAtTickTail`, `CompoundFrame`?**
  _High betweenness centrality (0.020) - this node is a cross-community bridge._