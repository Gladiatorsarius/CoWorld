# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 407 files · ~270,075 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 7355 nodes · 28327 edges · 337 communities (143 shown, 194 thin omitted)
- Extraction: 91% EXTRACTED · 9% INFERRED · 0% AMBIGUOUS · INFERRED: 2671 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `a23da8df`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- ResidentBorderBandCaptureTest
- org.spongepowered.asm.mixin.Mixin
- coremodel.md
- SubServerLifecycle
- .prepare
- with
- BlockEntityCapture
- steps
- FixedChunkCycleFactsTest
- Single implementation list
- Client server bootstrap
- ResidentChunkDeltaBindingTest.java
- Core model: live chunk simulation offloading
- CacheUseIndex
- InputSnapshotCodecTest
- HelloTest
- AGENTS.md
- pull_request_template.md
- Syncing order
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- Decline
- dry_run
- Border-only connection detection
- ServerSyncCoordinator
- Ownership handover
- BrainCaptureTest
- OwnershipLedger
- PingProber
- CoWorld
- VanillaConductorRuleTest
- VanillaQuasiConnectivityRuleTest
- TopologyChangeDecisionTest
- SyncAttemptTest
- release_app.py
- net.minecraft.network.FriendlyByteBuf
- Delta sync
- WorldBootstrapStagingTest
- LedgerBackedArbitrationTest
- Assignment
- .forSave
- Multi-client arbitration
- Player border handover
- Rejoin
- ManifestBuilder
- Disconnect
- Server configuration
- Entity handover
- net.minecraft.world.level.chunk.LevelChunk
- VanillaDirectedSignalRuleTest
- SyncFilePart
- SyncCacheStatus
- net.minecraft.nbt.Tag
- Raw
- .committedBytes
- .around
- ResidentChunkDeltaBindingTest
- net.minecraft.core.BlockPos
- SnapshotEnvelopeBatch
- Attempt
- .loadOrCreate
- CycleEnvelopeCodec
- HandBackTrackerTest
- ScheduledTickCapture
- net.minecraft.world.level.ChunkPos
- ConsolidationCornerReservationCompositionTest
- .project
- HandoverCoordinatorTest
- .write
- ResidentOutputCycleFactsTest
- .rejects
- with
- SyncAttempt
- CoWorldCommon
- CacheEvictionGuardTest
- net.minecraft.nbt.CompoundTag
- SyncSendLedger
- .reason
- InputWatermark
- ResidentOutputCycleFactsTest.java
- .prepare
- SyncAllowance
- Position
- org.junit.jupiter.api.Test
- .view
- CachePublisher
- Boundary
- ChunkDeltaReceiver
- ModStateVetoEvidenceTest
- release.yml
- SubServerLinkTest
- Snapshot adapter
- AdmittedDeltaTest
- InputDelivery
- SyncManifest
- History
- CoWorld release App rollout
- BackgroundSyncQueueTest
- ResidentChunkLightBoundary
- .refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished
- SyncIdentity
- plan
- stage
- Limits
- Refusal
- Bugs
- FixedChunkCycleEnvelopeTest
- .revisionId
- CacheEvictionFlowTest
- VillagerBehaviorCapture
- SubServerLifecycleTest
- BandFactsTest
- BlockEventCapture
- ConsolidationScopeProjectionTest
- .resolve
- net.minecraft.world.level.block.state.BlockState
- HandoverCoordinator
- Hosted release App pilot proposal, not started
- SensingCapture.java
- VanillaObserverRearNotificationRuleTest
- Fact
- CanonicalWriter
- CoWorld Handshake
- GoalCoverageTest.java
- AdapterManifestTest
- .field
- .writeValue
- CycleResendAdmissionTest
- Chunk
- CoWorldPackets
- RedstoneSetGraphTest
- ClientSettings
- FixedChunkCycleRetentionTest
- CacheUseIndexTest
- VanillaNeighborNotificationRuleTest
- MultiBorderPreviewTest
- SubServerLauncherTest
- CoWorldConfig
- java.util.function.BooleanSupplier
- FieldAccessor
- .replaceAtPausedTickTail
- PublishedLightGate
- ConsolidationSourcePlannerTest
- CycleEnvelopeCodecTest
- assertequals
- ChunkHashComparerTest
- VanillaPistonMoveRuleTest
- SnapshotEntityGraphTest
- ChestInventoryRestore.java
- SubServerAgent
- java.nio.file.SecureDirectoryStream
- Revision
- .writeFrame
- TokenBucketTest
- InputFrontierBindingTest
- SubServerTransport
- FakeChild
- AdapterAccessorTest
- OneShotFixture
- SetEntityLookTargetSometimesMixin.java
- CompletedCyclesTest
- ConnectionSendMixin.java
- .fail
- .checkStandaloneData
- net.minecraft.nbt.ListTag
- PathCapture
- AdapterManifestLoader.java
- list
- VanillaDustRuleTest
- State
- CacheEvictionOrderTest
- UnknownRandomSource
- net.minecraft.resources.Identifier
- ResidentChunkSourceOutputStagingTest
- CanonicalNbtTest
- .stage
- OwnedChunkTickets
- CoWorldServer
- net.minecraft.world.entity.LivingEntity
- CompoundFrame
- ConsolidationAttemptLedgerTest
- env
- NavigationCapture
- ExtraCapture
- check
- Handshake
- RngCaptureTest
- Query
- Footprint
- land
- ResidentPositionCoverage.java
- DeferralOutcome
- RngCapture
- .tick
- GatedStream
- CachePinsTest
- Stage
- CanonicalReader
- SyncAdmission
- testing.md
- State
- SubServerProcess
- .receiveHello
- Partition
- Reader
- PlannedFact
- VanillaObserverRuleTest

## God Nodes (most connected - your core abstractions)
1. `TransferUnit` - 202 edges
2. `Position` - 196 edges
3. `OwnershipLedger` - 136 edges
4. `CanonicalWriter` - 113 edges
5. `SyncManifest` - 104 edges
6. `Chunk` - 100 edges
7. `Boundary` - 99 edges
8. `ManifestEntry` - 88 edges
9. `History` - 79 edges
10. `SubServer` - 79 edges

## Surprising Connections (you probably didn't know these)
- `Exchange` --references--> `CoWorldPackets`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Compatibility and cache validity` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- ``subTickCount`` --references--> `TransferUnit`  [INFERRED]
  docs/adapter.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/types/TransferUnit.java
- `Server package` --references--> `CoWorldServer`  [INFERRED]
  docs/folder-structure.md → CoWorld/src/main/java/gladiatorsarius/coworld/server/CoWorldServer.java
- `Dust status in 26.3` --references--> `VanillaDustRule`  [INFERRED]
  docs/redstone.md → CoWorld/src/main/java/gladiatorsarius/coworld/server/redstone/VanillaDustRule.java

## Import Cycles
- None detected.

## Communities (337 total, 194 thin omitted)

### Community 0 - "ResidentBorderBandCaptureTest"
Cohesion: 0.11
Nodes (6): BandFactSource, UnreadableFacts, ResidentBorderBandCapture, Request, ResidentBorderBandCaptureTest, BandFactSource

### Community 1 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.08
Nodes (17): AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetClosestHomeAsWalkTargetMixin, SetEntityLookTargetMixin (+9 more)

### Community 3 - "SubServerLifecycle"
Cohesion: 0.13
Nodes (5): SubServerLifecycle, LinkFactory, Log, SubServerTpsMeter, Sample

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.10
Nodes (5): BlockEntityCapture, PistonState, ChunkBlockEntityRestore, BlockEntityCaptureTest, ChunkBlockEntityRestoreTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "FixedChunkCycleFactsTest"
Cohesion: 0.14
Nodes (3): Boundary, Facts, FixedChunkCycleFactsTest

### Community 9 - "Single implementation list"
Cohesion: 0.10
Nodes (21): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+13 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Start conditions, Sub-server process, TPS guard

### Community 11 - "ResidentChunkDeltaBindingTest.java"
Cohesion: 0.08
Nodes (20): ResidentChunkDeltaInstall, SlotState, ANDESITE, STONE, Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY (+12 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - "CacheUseIndex"
Cohesion: 0.16
Nodes (4): CacheUseIndex, AtomicMove, SpaceProbe, State

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.10
Nodes (8): InputSnapshotCodec, Decoded, Limits, ValueCodec, InputSnapshotCodecTest, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

### Community 15 - "HelloTest"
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
Cohesion: 0.14
Nodes (14): Band facts, Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Conductor status in 26.3, Dependency-rule requirements, Dust status in 26.3, Minimum detector validation cases (+6 more)

### Community 24 - "Ownership handover"
Cohesion: 0.22
Nodes (9): Complete-state scope, Messages, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer (+1 more)

### Community 25 - "BrainCaptureTest"
Cohesion: 0.09
Nodes (5): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "OwnershipLedger"
Cohesion: 0.07
Nodes (24): OwnershipLedger, Abort, Attempt, Chunk, Commit, Committed, Fence, Offer (+16 more)

### Community 27 - "PingProber"
Cohesion: 0.09
Nodes (10): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber, Echo (+2 more)

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - "VanillaConductorRuleTest"
Cohesion: 0.08
Nodes (4): Answer, Flag, Unknown, VanillaConductorRuleTest

### Community 35 - "SyncAttemptTest"
Cohesion: 0.16
Nodes (3): CachePins, WriteQueue, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 37 - "net.minecraft.network.FriendlyByteBuf"
Cohesion: 0.06
Nodes (9): HandoverPackets, Abort, AbortApplied, Boundary, Commit, Frontier, OwnerRef, Stop (+1 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 39 - "WorldBootstrapStagingTest"
Cohesion: 0.09
Nodes (7): WorldBootstrapStaging, AfterManifest, SimpleFileVisitor<>, SaveGeneration, SimpleFileVisitor<>, WorldManifest, WorldBootstrapStagingTest

### Community 40 - "LedgerBackedArbitrationTest"
Cohesion: 0.07
Nodes (19): ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner (+11 more)

### Community 41 - "Assignment"
Cohesion: 0.07
Nodes (11): CrossingPredictor, Assignment, Position, PlayerAuthorityTracker, StandbyChange, TickCompletion, TickStart, Transfer (+3 more)

### Community 42 - ".forSave"
Cohesion: 0.10
Nodes (5): WorldManifestEntry, WorldRoot, WorldRoots, WorldManifestTest, WorldRootsTest

### Community 43 - "Multi-client arbitration"
Cohesion: 0.33
Nodes (6): Distance and simultaneous claims, Eligible claims, How it interacts with the rest, Multi-client arbitration, The rule, What it's for

### Community 44 - "Player border handover"
Cohesion: 0.33
Nodes (6): Crossing tick, Ownership borders, Player border handover, Preparation, Teleport, What players see

### Community 45 - "Rejoin"
Cohesion: 0.33
Nodes (6): Active area and hashes, Canonical chunk hash, format 1, Compatibility, Purpose, Rejoin, Snapshot adapter schema status

### Community 46 - "ManifestBuilder"
Cohesion: 0.16
Nodes (8): ManifestBuilder, ChangedDuringBuildException, EntryBudget, EntrySink, FileHasher, Stamp, UnsupportedEntryException, SimpleFileVisitor<>

### Community 47 - "Disconnect"
Cohesion: 0.40
Nodes (5): Cache reconciliation, Clean shutdown, Disconnect, Mid-transfer ownership, Ungraceful loss

### Community 48 - "Server configuration"
Cohesion: 0.50
Nodes (4): Admission and ownership, Performance and verification, Server configuration, Transfer and liveness

### Community 49 - "Entity handover"
Cohesion: 0.50
Nodes (4): Entity handover, Ownership and trigger, Related entities and block references, Tick ordering and state

### Community 50 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.08
Nodes (15): BlockCapture, ChunkSnapshotCapture, NativeScheduledTickBoundary, NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkSourceTrack (+7 more)

### Community 52 - "SyncFilePart"
Cohesion: 0.14
Nodes (3): SyncFilePart, ClientSyncReceiver, ClientSyncReceiverTest

### Community 54 - "net.minecraft.nbt.Tag"
Cohesion: 0.09
Nodes (6): BrainCapture, LiveMemories, Prepared, EntityMemoryCapture, Binding, MovementBehaviorCapture

### Community 56 - ".committedBytes"
Cohesion: 0.14
Nodes (4): CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsageTest

### Community 57 - ".around"
Cohesion: 0.16
Nodes (3): TpsGuard, TpsGuardTest, ActiveCacheAreaTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.19
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "net.minecraft.core.BlockPos"
Cohesion: 0.09
Nodes (5): NativeScheduledRandom, Access, Claim, NativeScheduledRandomMixin, NativeScheduledRandomTest

### Community 60 - "SnapshotEnvelopeBatch"
Cohesion: 0.15
Nodes (8): ResidentChunkBlockRestore, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow, TickRows

### Community 61 - "Attempt"
Cohesion: 0.06
Nodes (23): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+15 more)

### Community 63 - "CycleEnvelopeCodec"
Cohesion: 0.17
Nodes (4): Change, Target, CycleEnvelopeCodec, Limits

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.09
Nodes (6): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 66 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.04
Nodes (19): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row, TransferUnit, ConsolidationReadiness, HistoryBoundary, Observation (+11 more)

### Community 69 - "HandoverCoordinatorTest"
Cohesion: 0.21
Nodes (4): FinalMarker, Installed, Ready, HandoverCoordinatorTest

### Community 70 - ".write"
Cohesion: 0.20
Nodes (6): ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 72 - ".rejects"
Cohesion: 0.07
Nodes (18): CacheDeclaration, FinalState, Offer, CacheDeclarationTest, Check, HandoverPacketsTest, 9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create), Accept and Decline behavior (+10 more)

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.09
Nodes (12): Pin, ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE (+4 more)

### Community 75 - "CoWorldCommon"
Cohesion: 0.09
Nodes (21): CoWorldClientClient, CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server ownership tests (+13 more)

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.17
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 77 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.09
Nodes (4): EntityCapture, CreeperSwelling, Overlay, EntityCaptureTest

### Community 79 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 80 - ".reason"
Cohesion: 0.14
Nodes (3): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest

### Community 81 - "InputWatermark"
Cohesion: 0.15
Nodes (5): InputScope, InputSequencer, Action, InputWatermark, OutsideInputsTest

### Community 82 - "ResidentOutputCycleFactsTest.java"
Cohesion: 0.11
Nodes (12): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+4 more)

### Community 83 - ".prepare"
Cohesion: 0.07
Nodes (3): SubServerRuntime, Plan, SubServerRuntimeTest

### Community 85 - "Position"
Cohesion: 0.08
Nodes (16): Bands, Position, UnsupportedDependency, Dependency, Node, VanillaConductorRule, Output, DIRECT (+8 more)

### Community 86 - "org.junit.jupiter.api.Test"
Cohesion: 0.06
Nodes (6): CycleResendHistoryTest, CanonicalWriterTest, NativeScheduledTickBoundaryTest, ChunkCatchUpSessionTest, SyncAdmissionTest, VanillaPistonMoveFootprintTest

### Community 87 - ".view"
Cohesion: 0.22
Nodes (3): ArbitrationRoundReservations, Round, ArbitrationRoundReservationsTest

### Community 88 - "CachePublisher"
Cohesion: 0.14
Nodes (3): CachePublisher, SimpleFileVisitor<>, CachePublisherTest

### Community 89 - "Boundary"
Cohesion: 0.08
Nodes (10): Boundary, Delta, Scope, ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED, RETIRED (+2 more)

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.11
Nodes (14): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED, ChunkDeltaReceiver (+6 more)

### Community 91 - "ModStateVetoEvidenceTest"
Cohesion: 0.09
Nodes (19): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+11 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "SubServerLinkTest"
Cohesion: 0.09
Nodes (3): Hello, SubServerLinkTest, FlushRecorder

### Community 94 - "Snapshot adapter"
Cohesion: 0.06
Nodes (32): ResidentChunkSnapshotInstall, ExpectedBaseline, Goal, Accessors and mixins, Block entities and pistons, Blocks restore staging, Boundary contract, Encoding and restore (+24 more)

### Community 96 - "InputDelivery"
Cohesion: 0.14
Nodes (11): InputDelivery, InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY (+3 more)

### Community 97 - "SyncManifest"
Cohesion: 0.08
Nodes (5): ManifestEntry, RuntimeArtifact, SyncManifest, ManifestEntryTest, SyncManifestTest

### Community 98 - "History"
Cohesion: 0.06
Nodes (30): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+22 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 103 - "ResidentChunkLightBoundary"
Cohesion: 0.26
Nodes (3): ResidentChunkLightBoundary, Access, View

### Community 104 - ".refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished"
Cohesion: 0.17
Nodes (5): ChunkLightRestore, Layer, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 105 - "SyncIdentity"
Cohesion: 0.17
Nodes (5): CacheEvictionOrder, Ranked, UseReader, SyncIdentity, CacheEvictionInventoryTest

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 109 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 112 - ".revisionId"
Cohesion: 0.13
Nodes (6): ClientNetworkBridge, ClientSyncBridge, Play, Retention, ClientSyncBridgeTest, Link

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.15
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 116 - "BandFactsTest"
Cohesion: 0.16
Nodes (5): BandFacts, BlockEntityShape, ProposedCell, Rule, BandFactsTest

### Community 119 - "ConsolidationScopeProjectionTest"
Cohesion: 0.22
Nodes (4): Scope, ConsolidationScopeProjection, HeldMember, ConsolidationScopeProjectionTest

### Community 120 - ".resolve"
Cohesion: 0.11
Nodes (13): EntityGroupMath, Component, Leash, Node, Position, Riding, Topology, EntityOwnershipTracker (+5 more)

### Community 121 - "net.minecraft.world.level.block.state.BlockState"
Cohesion: 0.10
Nodes (10): VanillaDirectedSignalRule, Output, ACROSS, NONE, UNMODELLED, VanillaNeighborNotificationRule, States, VanillaObserverRule (+2 more)

### Community 122 - "HandoverCoordinator"
Cohesion: 0.14
Nodes (7): HandoverCoordinator, Inbound, Outbound, Peer, PendingAbort, StopEligibility, Unconfirmed

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 126 - "Fact"
Cohesion: 0.07
Nodes (14): Face, DOWN, EAST, NORTH, SOUTH, UP, WEST, Fact (+6 more)

### Community 127 - "CanonicalWriter"
Cohesion: 0.08
Nodes (3): CanonicalNbt, CanonicalWriter, BlockCaptureTest

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - "GoalCoverageTest.java"
Cohesion: 0.05
Nodes (3): CoWorldDefaults, ProtocolVersion, CoWorldLog

### Community 131 - ".field"
Cohesion: 0.08
Nodes (5): AdapterAccessor, GoalCoverage, GoalField, Timing, GoalCoverageTest

### Community 135 - "Chunk"
Cohesion: 0.08
Nodes (21): BorderBandIndex, Boundary, Chunk, Detection, Status, MISSING, STALE, UNSUPPORTED (+13 more)

### Community 137 - "RedstoneSetGraphTest"
Cohesion: 0.12
Nodes (5): Coverage, PARTIAL, UNBOUNDED, Component, RedstoneSetGraphTest

### Community 138 - "ClientSettings"
Cohesion: 0.15
Nodes (3): ClientSettings, HelloSender, ClientSettingsTest

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.13
Nodes (5): CycleResendHistory, Batch, FixedChunkCycleRetention, Result, FixedChunkCycleRetentionTest

### Community 143 - "SubServerLauncherTest"
Cohesion: 0.19
Nodes (3): SubServerLauncher, SubServerLauncherTest, ChildMain

### Community 144 - "CoWorldConfig"
Cohesion: 0.14
Nodes (3): CoWorldConfig, CoWorldConfigTest, Setting

### Community 145 - "java.util.function.BooleanSupplier"
Cohesion: 0.14
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 147 - ".replaceAtPausedTickTail"
Cohesion: 0.11
Nodes (7): ChunkTerrainRestore, Staged, ResidentChunkMetadataRestore, MapRows, ChunkTerrainRestoreTest, ResidentChunkMetadataRestoreTest, `extra` chunk metadata

### Community 149 - "PublishedLightGate"
Cohesion: 0.16
Nodes (4): PublishedLightGate, Access, Busy, NativeLightPublicationMixin

### Community 163 - "assertequals"
Cohesion: 0.03
Nodes (7): SubServerLink, LinkException, SyncPackets, SyncAdmissionResult, SimpleFileVisitor<>, ExecutionRoot, ServerSyncCoordinatorTest

### Community 164 - "ChunkHashComparerTest"
Cohesion: 0.12
Nodes (11): ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP, Frontier (+3 more)

### Community 165 - "VanillaPistonMoveRuleTest"
Cohesion: 0.17
Nodes (3): Move, Deferral, VanillaPistonMoveRuleTest

### Community 167 - "ChestInventoryRestore.java"
Cohesion: 0.13
Nodes (4): ChestInventoryRestore, Level, ChestInventoryRestoreTest, Block entities: canonical data hygiene

### Community 181 - "java.nio.file.SecureDirectoryStream"
Cohesion: 0.18
Nodes (4): CacheEvictionFlow, Pass, Settlement, CacheEvictionInventory

### Community 182 - "Revision"
Cohesion: 0.14
Nodes (13): ConsolidationReservations, Revision, ConsolidationSourcePlanner, Plan, BorderProposal, TopologyChangeDecision, Outcome, CLASSIFIED (+5 more)

### Community 203 - "InputFrontierBindingTest"
Cohesion: 0.23
Nodes (4): InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest

### Community 206 - "AdapterAccessorTest"
Cohesion: 0.11
Nodes (4): MethodAccessor, Mismatch, AdapterAccessorTest, Fixture

### Community 207 - "OneShotFixture"
Cohesion: 0.08
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, OneShotFixture

### Community 210 - "ConnectionSendMixin.java"
Cohesion: 0.23
Nodes (3): ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 211 - ".fail"
Cohesion: 0.10
Nodes (3): PublishedLightGateTest, BorderBandIndexTest, ResidentPositionCoverageTest

### Community 213 - "net.minecraft.nbt.ListTag"
Cohesion: 0.06
Nodes (7): BlockSnapshotRestore, ChunkSectionRestore, ResidentChunkBiomeRestore, Change, BlockSnapshotRestoreTest, ChunkSectionRestoreTest, HolderOwner<>

### Community 215 - "AdapterManifestLoader.java"
Cohesion: 0.05
Nodes (17): CoWorldLog, AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, SnapshotAdapter (+9 more)

### Community 217 - "list"
Cohesion: 0.05
Nodes (3): Group, Ownership, Proposal

### Community 239 - "State"
Cohesion: 0.12
Nodes (4): Partitions, PartitionState, State, ChunkSnapshotCaptureTest

### Community 251 - "net.minecraft.resources.Identifier"
Cohesion: 0.07
Nodes (27): CanonicalChunkHasher, Phase, ACTIVE, COMPLETE, GRACE, RECOVERY, RETURNING, Boundary (+19 more)

### Community 256 - ".stage"
Cohesion: 0.34
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 278 - "CompoundFrame"
Cohesion: 0.25
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 279 - "ConsolidationAttemptLedgerTest"
Cohesion: 0.07
Nodes (22): ConsolidationAttempts, CancelEvidence, Disarmed, Resumed, Suppressed, Cancellation, CommitPlan, Endpoint (+14 more)

### Community 280 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 284 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 286 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 289 - "Query"
Cohesion: 0.29
Nodes (5): Query, CONDUCTOR, DIRECT_SIGNAL, SIGNAL, SUPPORT

### Community 294 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 300 - "ResidentPositionCoverage.java"
Cohesion: 0.14
Nodes (8): NativePistonProposalAdapter, Proposal, ResidentPositionCoverage, Candidate, Proof, VanillaPistonMoveFootprint, Refused, Result

### Community 302 - "DeferralOutcome"
Cohesion: 0.50
Nodes (4): DeferralOutcome, DEFER, PROCEED, UNRESOLVED

### Community 309 - "Stage"
Cohesion: 0.22
Nodes (9): Stage, ACTIVE, CLOSED, FAILED, HAND_BACK_SHUTDOWN, HANDOVER, NEGOTIATION, STARTUP_WITHOUT_OWNERSHIP (+1 more)

### Community 313 - "SyncAdmission"
Cohesion: 0.07
Nodes (10): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+2 more)

### Community 321 - "State"
Cohesion: 0.40
Nodes (5): State, LAUNCHING, NEW, STARTED, STOPPED

### Community 323 - "SubServerProcess"
Cohesion: 0.13
Nodes (5): SubServerProcess, Launcher, Limits, Waiter, SubServerProcessTest

### Community 336 - "PlannedFact"
Cohesion: 0.13
Nodes (4): PlannedFact, BandFactSource, BandFactSource, VanillaBandFactsTest

## Knowledge Gaps
- **139 isolated node(s):** `NEGOTIATION`, `SYNC_REVALIDATION`, `STARTUP_WITHOUT_OWNERSHIP`, `HANDOVER`, `ACTIVE` (+134 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 942 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **194 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `OwnershipLedger`, `TopologyChangeDecisionTest`, `net.minecraft.network.FriendlyByteBuf`, `LedgerBackedArbitrationTest`, `Assignment`, `net.minecraft.world.level.chunk.LevelChunk`, `SnapshotEnvelopeBatch`, `Attempt`, `HandBackTrackerTest`, `ConsolidationCornerReservationCompositionTest`, `HandoverCoordinatorTest`, `.rejects`, `.view`, `ModStateVetoEvidenceTest`, `Snapshot adapter`, `ConsolidationScopeProjectionTest`, `GoalCoverageTest.java`, `AdapterManifestTest`, `Chunk`, `ConsolidationSourcePlannerTest`, `assertequals`, `VanillaPistonMoveRuleTest`, `SnapshotEntityGraphTest`, `Revision`, `list`, `net.minecraft.resources.Identifier`, `ConsolidationAttemptLedgerTest`?**
  _High betweenness centrality (0.034) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `NEGOTIATION`, `SYNC_REVALIDATION`, `STARTUP_WITHOUT_OWNERSHIP` to the rest of the system?**
  _139 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ResidentBorderBandCaptureTest` be split into smaller, more focused modules?**
  _Cohesion score 0.11038961038961038 - nodes in this community are weakly interconnected._
- **Why does `CacheDeclaration` connect `.rejects` to `HelloTest`, `SyncManifest`, `GoalCoverageTest.java`, `CoWorldPackets`, `ClientSettings`, `assertequals`, `Handshake`?**
  _High betweenness centrality (0.031) - this node is a cross-community bridge._
- **Should `org.spongepowered.asm.mixin.Mixin` be split into smaller, more focused modules?**
  _Cohesion score 0.08024691358024691 - nodes in this community are weakly interconnected._
- **Why does `Position` connect `Position` to `ResidentBorderBandCaptureTest`, `VanillaConductorRuleTest`, `VanillaQuasiConnectivityRuleTest`, `TopologyChangeDecisionTest`, `LedgerBackedArbitrationTest`, `VanillaDirectedSignalRuleTest`, `ConsolidationCornerReservationCompositionTest`, `ResidentBorderBandCaptureTest.java`, `org.junit.jupiter.api.Test`, `BandFactsTest`, `net.minecraft.world.level.block.state.BlockState`, `VanillaObserverRearNotificationRuleTest`, `Fact`, `Chunk`, `RedstoneSetGraphTest`, `VanillaNeighborNotificationRuleTest`, `MultiBorderPreviewTest`, `ConsolidationSourcePlannerTest`, `VanillaPistonMoveRuleTest`, `Revision`, `.fail`, `list`, `VanillaDustRuleTest`, `net.minecraft.resources.Identifier`, `Footprint`, `ResidentPositionCoverage.java`, `.summary`, `PlannedFact`, `VanillaObserverRuleTest`?**
  _High betweenness centrality (0.029) - this node is a cross-community bridge._