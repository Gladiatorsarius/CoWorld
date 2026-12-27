# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 444 files · ~293,050 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 7948 nodes · 30697 edges · 375 communities (154 shown, 221 thin omitted)
- Extraction: 91% EXTRACTED · 9% INFERRED · 0% AMBIGUOUS · INFERRED: 2855 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `55d0f67e`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- ResidentBorderBandCaptureTest
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- coremodel.md
- SyncAllowance
- net.minecraft.network.FriendlyByteBuf
- with
- BlockEntityCapture
- steps
- Facts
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
- .prepare
- Decline
- dry_run
- Fact
- arraylist
- Ownership handover
- BrainCaptureTest
- Offer
- PingProber
- CoWorld
- VanillaConductorRuleTest
- VanillaQuasiConnectivityRuleTest
- TopologyChangeDecisionTest
- CachePins
- release_app.py
- net.minecraft.network.protocol.common.custom.CustomPacketPayload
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
- net.minecraft.core.BlockPos
- VanillaDirectedSignalRuleTest
- ClientSyncReceiver
- Handshake
- net.minecraft.nbt.Tag
- ServerSyncCoordinator.java
- Family
- .around
- ResidentChunkDeltaBindingTest
- SyncIdentity
- VanillaRepeaterComparatorRuleTest
- Attempt
- .loadOrCreate
- CacheDeclaration
- HandBackTrackerTest
- ScheduledTickCapture
- net.minecraft.world.level.ChunkPos
- ExtraCapture
- .project
- HandoverCoordinatorTest
- .write
- Boundary
- ModSetIdentity
- with
- SyncAttempt
- ServerSyncCoordinator
- CacheEvictionGuardTest
- SyncCacheStatus
- ResidentOutputCycleFactsTest
- assertequals
- .reason
- org.junit.jupiter.params.ParameterizedTest
- .committedBytes
- .prepare
- OwnershipLedger
- Bands
- org.junit.jupiter.api.Test
- CompletedCyclesTest
- CachePublisher
- CycleEnvelopeCodecTest
- ChunkDeltaReceiver
- ModStateVetoEvidenceTest
- release.yml
- SubServerLinkTest
- Snapshot adapter
- AdmittedDeltaTest
- InputReplayWindow
- ManifestEntry
- History
- CoWorld release App rollout
- BackgroundSyncQueueTest
- VanillaNeighborNotificationRuleTest
- .refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished
- VanillaPistonMoveRule
- plan
- stage
- .rootCompound
- ResidentChunkSourceOutputStagingTest
- Bugs
- OneShotAccess
- ClientSyncBridge
- CacheEvictionFlowTest
- VillagerBehaviorCapture
- SubServerLifecycle
- BandFactsTest
- SnapshotEnvelopeBatch
- ConsolidationScopeProjectionTest
- .resolve
- CoWorldPackets
- HandoverCoordinator
- Hosted release App pilot proposal, not started
- SensingCapture.java
- net.minecraft.nbt.CompoundTag
- ChunkDeltaReceiverTest
- CanonicalWriter
- CoWorld Handshake
- org.spongepowered.asm.mixin.Mixin
- AdapterManifestTest
- .get
- ObservedStopProjectionTest
- .create
- .replaceAtPausedTickTail
- StateResolver
- RedstoneSetGraphTest
- ClientSettings
- FixedChunkCycleRetentionTest
- CoWorldCommon.java
- .dispatch
- MultiBorderPreviewTest
- .of
- SyncSendLedger
- .view
- .encode
- PublishedLightGate
- ConsolidationSourcePlannerTest
- CycleEnvelopeCodec
- .rejects
- ChunkHashComparerTest
- VanillaPistonMoveRuleTest
- SnapshotEntityGraphTest
- .end
- SubServerAgent
- CacheEvictionFlow
- Boundary
- CacheDirectoryManager
- SourceHandoverFenceTest
- SubServerTransport
- ConsolidationCornerReservationCompositionTest
- FieldAccessor
- CompositeBehaviorMixin.java
- ResidentChunkLightBoundary.java
- .project
- .stage
- .fail
- FixedChunkCycleEnvelopeTest
- ExtraCapture.java
- PathCapture
- CoWorldLog
- org.junit.jupiter.api.BeforeAll
- VanillaDustRuleTest
- RngCaptureTest
- ChestInventoryRestore.java
- UnknownRandomSource
- .bind
- InputFrontierBindingTest
- CanonicalNbtTest
- InputWatermark
- OwnedChunkTickets
- .read
- net.minecraft.world.entity.LivingEntity
- OneShotFixture
- .stage
- CanonicalWriterTest
- WorldRootsTest
- Phase
- InputScope
- NavigationCapture
- Refusal
- AdapterManifestLoader.java
- VanillaObserverRearNotificationRuleTest
- CycleResendHistory
- CancelStatus
- SetEntityLookTargetSometimesMixin.java
- .loadManifest
- .unsupported
- Position
- SubServer
- FakeChild
- Stage
- Raw
- InputApplierTest
- ConsolidationReservationCompositionTest.java
- SyncAdmission
- Redstone
- CycleResendAdmissionTest
- SubServerProcess
- env
- Border-only connection detection
- CacheEvictionOrder
- HeartbeatEmitterTest
- check
- VanillaObserverRuleTest
- CacheUseIndexTest
- ResidentPositionCoverage.java
- .rejection
- net.minecraft.world.level.block.state.BlockState
- land
- .stage
- VanillaBandFactsTest
- ResultBroadcasterTest
- CompoundFrame
- Testing
- ResendHistoryTest
- Reader
- CanonicalReader
- ExecutionSource
- Future ideas
- Request
- State
- java.nio.file.FileVisitResult
- ConnectionSendMixin.java
- Logging
- State
- State
- Output
- GatedStream
- RemoteChunkApplierTest
- ChildMain

## God Nodes (most connected - your core abstractions)
1. `Position` - 204 edges
2. `TransferUnit` - 202 edges
3. `OwnershipLedger` - 136 edges
4. `ManifestEntry` - 116 edges
5. `CanonicalWriter` - 113 edges
6. `SyncManifest` - 112 edges
7. `Boundary` - 101 edges
8. `Chunk` - 100 edges
9. `History` - 98 edges
10. `SyncIdentity` - 88 edges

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

## Communities (375 total, 221 thin omitted)

### Community 1 - "net.minecraft.world.entity.ai.behavior.BehaviorControl"
Cohesion: 0.14
Nodes (5): AcquirePoiMixin, SetClosestHomeAsWalkTargetMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.12
Nodes (3): BlockEntityCapture, PistonState, BlockEntityCaptureTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "Facts"
Cohesion: 0.10
Nodes (4): ResidentOutputCycleFacts, Facts, DeltaProducerTest, FixedChunkCycleFactsTest

### Community 9 - "Single implementation list"
Cohesion: 0.08
Nodes (24): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+16 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Start conditions, Sub-server process, TPS guard

### Community 11 - "ResidentChunkDeltaBindingTest.java"
Cohesion: 0.09
Nodes (19): SlotState, ANDESITE, STONE, Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT (+11 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.25
Nodes (8): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Deferred ideas, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - "CacheUseIndex"
Cohesion: 0.15
Nodes (4): CacheUseIndex, AtomicMove, SpaceProbe, State

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.11
Nodes (8): InputSnapshotCodec, Limits, ValueCodec, ValueCodec<Chunk>, InputSnapshotCodecTest, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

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

### Community 19 - ".prepare"
Cohesion: 0.10
Nodes (5): CompositeBehaviorCapture, OneShotCapture, TimedBehaviorCapture, Slot, Timing

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Fact"
Cohesion: 0.08
Nodes (13): Face, DOWN, EAST, NORTH, SOUTH, UP, WEST, Fact (+5 more)

### Community 23 - "arraylist"
Cohesion: 0.05
Nodes (5): SyncPackets, SyncAdmissionResult, SyncFilePart, ExecutionRoot, SyncFailure

### Community 24 - "Ownership handover"
Cohesion: 0.22
Nodes (9): Complete-state scope, Messages, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer (+1 more)

### Community 25 - "BrainCaptureTest"
Cohesion: 0.10
Nodes (6): Prepared, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "Offer"
Cohesion: 0.09
Nodes (14): Abort, Attempt, Boundary, Chunk, Commit, FinalState, Offer, Phase (+6 more)

### Community 27 - "PingProber"
Cohesion: 0.08
Nodes (10): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber, Echo (+2 more)

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 34 - "TopologyChangeDecisionTest"
Cohesion: 0.16
Nodes (8): Outcome, CLASSIFIED, INCOMPLETE_SAMPLE, RESERVED, STALE_SAMPLE, UNRESOLVED_TOPOLOGY, Result, TopologyChangeDecisionTest

### Community 35 - "CachePins"
Cohesion: 0.13
Nodes (5): CachePins, WriteQueue, CacheEvictionOrderTest, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 37 - "net.minecraft.network.protocol.common.custom.CustomPacketPayload"
Cohesion: 0.08
Nodes (10): Abort, AbortApplied, Boundary, Commit, FinalState, Frontier, Offer, OwnerRef (+2 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 40 - "LedgerBackedArbitrationTest"
Cohesion: 0.07
Nodes (18): ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner (+10 more)

### Community 41 - "Assignment"
Cohesion: 0.08
Nodes (10): CrossingPredictor, Assignment, Position, PlayerAuthorityTracker, StandbyChange, TickCompletion, TickStart, Transfer (+2 more)

### Community 43 - "Multi-client arbitration"
Cohesion: 0.33
Nodes (6): Distance and simultaneous claims, Eligible claims, How it interacts with the rest, Multi-client arbitration, The rule, What it's for

### Community 44 - "Player border handover"
Cohesion: 0.33
Nodes (6): Crossing tick, Ownership borders, Player border handover, Preparation, Teleport, What players see

### Community 45 - "Rejoin"
Cohesion: 0.29
Nodes (7): Active area and hashes, Canonical chunk hash, format 1, Compatibility, Purpose, Rejoin, Snapshot adapter schema status, What the client reports, and how it is keyed

### Community 46 - "ManifestBuilder"
Cohesion: 0.14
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

### Community 50 - "net.minecraft.core.BlockPos"
Cohesion: 0.07
Nodes (14): ChunkSnapshotCapture, NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkBlockRestore, ResidentChunkSnapshotInstall, ExpectedBaseline (+6 more)

### Community 53 - "Handshake"
Cohesion: 0.22
Nodes (9): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Required client (+1 more)

### Community 54 - "net.minecraft.nbt.Tag"
Cohesion: 0.08
Nodes (7): BrainCapture, LiveMemories, EntityMemoryCapture, Binding, MovementBehaviorCapture, VisibilityMemoryCapture, VisibilityMemoryCaptureTest

### Community 55 - "ServerSyncCoordinator.java"
Cohesion: 0.08
Nodes (4): CoWorldDefaults, ProtocolVersion, Rejection, CoWorldLog

### Community 56 - "Family"
Cohesion: 0.08
Nodes (15): Family, CONDUCTORS, DUST, MODS_NONLOCAL, PISTONS_MOVING_BLOCKS, QUASI_CONNECTIVITY, REPEATERS_COMPARATORS, SIGNAL (+7 more)

### Community 57 - ".around"
Cohesion: 0.16
Nodes (3): TpsGuard, TpsGuardTest, ActiveCacheAreaTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.17
Nodes (4): ResidentChunkDeltaBinding, Change, ChunkCatchUpSession, ResidentChunkDeltaBindingTest

### Community 59 - "SyncIdentity"
Cohesion: 0.07
Nodes (14): CacheMetadata, Header, ManifestValidator, Reason, INTACT, MISSING_FILE, NO_RECORD, OTHER_DIRECTORY (+6 more)

### Community 61 - "Attempt"
Cohesion: 0.22
Nodes (6): SourceHandoverFence, Attempt, Boundary, Cancellation, Entry, Frontier

### Community 63 - "CacheDeclaration"
Cohesion: 0.10
Nodes (17): CacheDeclaration, CacheCompatibilityValidator, Decision, Expectation, Reason, MATCH, NO_CACHE, OTHER_CACHE_FORMAT (+9 more)

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.09
Nodes (6): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 66 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.05
Nodes (15): Group, Ownership, ResidentChunkDeltaInstall, SnapshotEntityGraph, Member, Row, TransferUnit, Proposal (+7 more)

### Community 68 - ".project"
Cohesion: 0.20
Nodes (6): BaselineInputFloors, Expectation, Projected, Refused, Result, BaselineInputFloorsTest

### Community 69 - "HandoverCoordinatorTest"
Cohesion: 0.21
Nodes (4): FinalMarker, Installed, Ready, HandoverCoordinatorTest

### Community 70 - ".write"
Cohesion: 0.21
Nodes (6): ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 71 - "Boundary"
Cohesion: 0.19
Nodes (5): ChunkCatchUp, Boundary, Delta, Scope, ChunkCatchUpTest

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.11
Nodes (11): ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE, COMMITTING (+3 more)

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.13
Nodes (4): TokenBucket, CoWorldServer, ServerSyncCoordinator, Session

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.14
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 78 - "ResidentOutputCycleFactsTest"
Cohesion: 0.13
Nodes (3): Changed, Output, ResidentOutputCycleFactsTest

### Community 79 - "assertequals"
Cohesion: 0.08
Nodes (3): RealServer, OwnerLookup, LedgerOwnerLookup

### Community 80 - ".reason"
Cohesion: 0.14
Nodes (3): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest

### Community 81 - "org.junit.jupiter.params.ParameterizedTest"
Cohesion: 0.12
Nodes (3): CoWorldConfig, CoWorldConfigTest, Setting

### Community 82 - ".committedBytes"
Cohesion: 0.13
Nodes (4): CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsageTest

### Community 84 - "OwnershipLedger"
Cohesion: 0.06
Nodes (29): ConsolidationAttempts, CancelEvidence, Disarmed, Resumed, Suppressed, Cancellation, CommitPlan, Endpoint (+21 more)

### Community 85 - "Bands"
Cohesion: 0.07
Nodes (14): BandSteps, Bands, UnsupportedDependency, Dependency, VanillaConductorRule, Output, DIRECT, NONE (+6 more)

### Community 86 - "org.junit.jupiter.api.Test"
Cohesion: 0.05
Nodes (7): SubServerTpsMeterTest, CycleResendHistoryTest, ProtocolVersionTest, BandTokensTest, ChunkCatchUpSessionTest, SyncAdmissionTest, TokenBucketTest

### Community 88 - "CachePublisher"
Cohesion: 0.13
Nodes (3): CachePublisher, SimpleFileVisitor<>, CachePublisherTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.13
Nodes (9): RemoteChunkApplier, AdmittedDelta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt (+1 more)

### Community 91 - "ModStateVetoEvidenceTest"
Cohesion: 0.09
Nodes (19): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+11 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "SubServerLinkTest"
Cohesion: 0.08
Nodes (5): SubServerLink, Hello, LinkException, SubServerLinkTest, FlushRecorder

### Community 94 - "Snapshot adapter"
Cohesion: 0.05
Nodes (39): NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS, NOT_RESIDENT, WRONG_THREAD, Level, Goal (+31 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.08
Nodes (20): InputApplier, Outcome, APPLIED, RETIRED, TICK_NOT_ADVANCING, Outcome, APPLIED, FAILED (+12 more)

### Community 97 - "ManifestEntry"
Cohesion: 0.08
Nodes (5): ManifestEntry, RuntimeArtifact, SyncManifest, ManifestEntryTest, SyncManifestTest

### Community 98 - "History"
Cohesion: 0.04
Nodes (38): DeltaProducer, Produced, HeartbeatEmitter, Emitted, CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED (+30 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 104 - ".refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished"
Cohesion: 0.17
Nodes (5): ChunkLightRestore, Layer, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 105 - "VanillaPistonMoveRule"
Cohesion: 0.22
Nodes (7): VanillaPistonMoveRule, Deferral, DeferralOutcome, DEFER, PROCEED, UNRESOLVED, IncompleteProposal

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 109 - "ResidentChunkSourceOutputStagingTest"
Cohesion: 0.17
Nodes (5): Attempt, CheckedUnchanged, ResidentChunkSourceOutputStaging, Stage, ResidentChunkSourceOutputStagingTest

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 111 - "OneShotAccess"
Cohesion: 0.12
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 112 - "ClientSyncBridge"
Cohesion: 0.10
Nodes (7): ClientNetworkBridge, ClientSyncBridge, Offer, Play, Retention, ClientSyncBridgeTest, Link

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 115 - "SubServerLifecycle"
Cohesion: 0.11
Nodes (7): SubServerLifecycle, LinkFactory, Log, SubServerTpsMeter, Sample, SubServerLifecycleTest, java.io.InputStream

### Community 116 - "BandFactsTest"
Cohesion: 0.16
Nodes (3): BlockEntityShape, ProposedCell, BandFactsTest

### Community 117 - "SnapshotEnvelopeBatch"
Cohesion: 0.09
Nodes (9): BlockEventCapture, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow, TickRows (+1 more)

### Community 120 - ".resolve"
Cohesion: 0.11
Nodes (13): EntityGroupMath, Component, Leash, Node, Position, Riding, Topology, EntityOwnershipTracker (+5 more)

### Community 122 - "HandoverCoordinator"
Cohesion: 0.16
Nodes (7): HandoverCoordinator, Inbound, Outbound, Peer, PendingAbort, StopEligibility, Unconfirmed

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.07
Nodes (6): EntityCapture, CreeperSwelling, Overlay, SnapshotArmorStandRestore, EntityCaptureTest, SnapshotArmorStandRestoreTest

### Community 128 - "CoWorld Handshake"
Cohesion: 0.07
Nodes (27): Accept and Decline behavior, Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered (+19 more)

### Community 129 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.11
Nodes (11): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetWalkTargetFromBlockMemoryMixin, SetWalkTargetFromLookTargetMixin (+3 more)

### Community 131 - ".get"
Cohesion: 0.06
Nodes (3): GoalCoverage, GoalField, GoalCoverageTest

### Community 134 - ".create"
Cohesion: 0.18
Nodes (3): CacheEvictor, Result, CacheEvictorTest

### Community 135 - ".replaceAtPausedTickTail"
Cohesion: 0.09
Nodes (6): ChunkTerrainRestore, Staged, ResidentChunkMetadataRestore, MapRows, ChunkTerrainRestoreTest, ResidentChunkMetadataRestoreTest

### Community 136 - "StateResolver"
Cohesion: 0.15
Nodes (5): VanillaNeighborNotificationRule, States, VanillaObserverRearNotificationRule, VanillaObserverRule, StateResolver

### Community 138 - "ClientSettings"
Cohesion: 0.17
Nodes (3): ClientSettings, HelloSender, ClientSettingsTest

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.20
Nodes (3): FixedChunkCycleRetention, Result, FixedChunkCycleRetentionTest

### Community 140 - "CoWorldCommon.java"
Cohesion: 0.13
Nodes (13): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Server ownership tests, Server package, Shared tests (+5 more)

### Community 141 - ".dispatch"
Cohesion: 0.09
Nodes (5): NativeScheduledRandom, Access, Claim, NativeScheduledRandomMixin, NativeScheduledRandomTest

### Community 144 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 145 - ".view"
Cohesion: 0.20
Nodes (3): ArbitrationRoundReservations, Round, ArbitrationRoundReservationsTest

### Community 149 - "PublishedLightGate"
Cohesion: 0.16
Nodes (4): PublishedLightGate, Access, Busy, NativeLightPublicationMixin

### Community 161 - "CycleEnvelopeCodec"
Cohesion: 0.12
Nodes (9): Candidate, Change, Group, Header, Pending, Target, CycleEnvelopeCodec, Envelope (+1 more)

### Community 163 - ".rejects"
Cohesion: 0.05
Nodes (6): Accept, AcceptTest, CacheDeclarationTest, Check, CoWorldPacketsValidationTest, HandoverPacketsTest

### Community 164 - "ChunkHashComparerTest"
Cohesion: 0.11
Nodes (12): CanonicalChunkHasher, ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP (+4 more)

### Community 165 - "VanillaPistonMoveRuleTest"
Cohesion: 0.06
Nodes (10): NativePistonProposalAdapter, Proposal, VanillaPistonMoveFootprint, Footprint, Move, Refused, Result, NativePistonProposalAdapterTest (+2 more)

### Community 181 - "CacheEvictionFlow"
Cohesion: 0.29
Nodes (3): CacheEvictionFlow, Pass, Settlement

### Community 182 - "Boundary"
Cohesion: 0.10
Nodes (20): BorderBandIndex, Boundary, Chunk, Detection, Revision, Status, MISSING, STALE (+12 more)

### Community 201 - "CacheDirectoryManager"
Cohesion: 0.12
Nodes (3): CacheDirectoryManager, Pin, CacheDirectoryManagerTest

### Community 204 - "SubServerTransport"
Cohesion: 0.14
Nodes (3): SubServerTransport, SubServerTransportSocketTest, SubServerTransportTest

### Community 206 - "FieldAccessor"
Cohesion: 0.08
Nodes (6): AdapterAccessor, FieldAccessor, MethodAccessor, Mismatch, AdapterAccessorTest, Fixture

### Community 207 - "CompositeBehaviorMixin.java"
Cohesion: 0.14
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 208 - "ResidentChunkLightBoundary.java"
Cohesion: 0.20
Nodes (3): ResidentChunkLightBoundary, Access, View

### Community 209 - ".project"
Cohesion: 0.25
Nodes (3): StoppedReceipt, ObservedStopProjection, StopAttemptBinding

### Community 213 - "ExtraCapture.java"
Cohesion: 0.11
Nodes (5): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, ChunkSectionRestoreTest, HolderOwner<>

### Community 215 - "CoWorldLog"
Cohesion: 0.10
Nodes (11): CoWorldClientClient, CoWorldLog, CoWorldLogTest, Capture and restore, Exact encoding, Narrow native routing, Partition model, `random` compound (+3 more)

### Community 239 - "RngCaptureTest"
Cohesion: 0.07
Nodes (9): RngCapture, Partition, Partitions, PartitionState, PositionRandom, State, RngCaptureTest, LegacyRandomSource (+1 more)

### Community 254 - "InputFrontierBindingTest"
Cohesion: 0.17
Nodes (5): InputFrontierBinding, Candidate, CompletedState, Decoded, InputFrontierBindingTest

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.30
Nodes (3): VisibilityMemoryAccess, SetHiddenStateMixin, VisibilityMemoryMixin

### Community 283 - "Phase"
Cohesion: 0.25
Nodes (8): Phase, ARMED, CANCEL_PENDING, CANCELED, OPEN, REVOKED, STOPPED, SUPPRESSED

### Community 284 - "InputScope"
Cohesion: 0.21
Nodes (4): InputDelivery, InputScope, InputSequencer, Action

### Community 288 - "Refusal"
Cohesion: 0.20
Nodes (10): Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET, MISSING_EXPECTATION, MISSING_WATERMARK, REUSED_TARGET (+2 more)

### Community 289 - "AdapterManifestLoader.java"
Cohesion: 0.16
Nodes (6): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader

### Community 294 - "CycleResendHistory"
Cohesion: 0.21
Nodes (3): ResendHistory, CycleResendHistory, Batch

### Community 300 - "CancelStatus"
Cohesion: 0.40
Nodes (5): CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED, NEEDS_NATIVE

### Community 304 - ".loadManifest"
Cohesion: 0.08
Nodes (4): NativeScheduledTickBoundary, SnapshotAdapter, CoWorldLog, NativeScheduledTickBoundaryTest

### Community 305 - ".unsupported"
Cohesion: 0.11
Nodes (6): WorldBootstrapStaging, AfterManifest, SaveGeneration, SimpleFileVisitor<>, WorldManifest, WorldRoots

### Community 306 - "Position"
Cohesion: 0.08
Nodes (12): Answer, Flag, Unknown, BandFactSource, PlannedFact, UnreadableFacts, Position, VanillaBandFacts (+4 more)

### Community 307 - "SubServer"
Cohesion: 0.07
Nodes (15): ConsolidationReadiness, HistoryBoundary, Observation, PreparedRoster, Receipt, ConsolidationHold, ConsolidationStopProposal, Fence (+7 more)

### Community 309 - "Stage"
Cohesion: 0.22
Nodes (9): Stage, ACTIVE, CLOSED, FAILED, HAND_BACK_SHUTDOWN, HANDOVER, NEGOTIATION, STARTUP_WITHOUT_OWNERSHIP (+1 more)

### Community 312 - "ConsolidationReservationCompositionTest.java"
Cohesion: 0.07
Nodes (33): Phase, ACTIVE, COMPLETE, GRACE, RECOVERY, RETURNING, ConsolidationOccupancy, HELD (+25 more)

### Community 313 - "SyncAdmission"
Cohesion: 0.11
Nodes (8): FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 314 - "Redstone"
Cohesion: 0.50
Nodes (4): Purpose, Redstone, Topology changes and moving machines, Whole-set ownership

### Community 323 - "SubServerProcess"
Cohesion: 0.09
Nodes (8): SubServerLauncher, SubServerProcess, Launcher, Limits, Waiter, Plan, SubServerLauncherTest, SubServerProcessTest

### Community 324 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 325 - "Border-only connection detection"
Cohesion: 0.08
Nodes (20): Query, CONDUCTOR, DIRECT_SIGNAL, SIGNAL, SUPPORT, VanillaDustRule, Band facts, Band state tokens in 26.3 (+12 more)

### Community 334 - "CacheEvictionOrder"
Cohesion: 0.33
Nodes (3): CacheEvictionOrder, Ranked, UseReader

### Community 336 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 341 - "ResidentPositionCoverage.java"
Cohesion: 0.20
Nodes (3): ResidentPositionCoverage, Candidate, Proof

### Community 345 - "net.minecraft.world.level.block.state.BlockState"
Cohesion: 0.11
Nodes (3): BlockSnapshotRestore, BandTokens, LinkedHashMap<>

### Community 346 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 347 - ".stage"
Cohesion: 0.30
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 349 - "ResultBroadcasterTest"
Cohesion: 0.41
Nodes (4): ResultBroadcaster, Plan, Subscriber, ResultBroadcasterTest

### Community 350 - "CompoundFrame"
Cohesion: 0.21
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 356 - "Future ideas"
Cohesion: 0.50
Nodes (4): Cheat detection, Direct client-to-client connection, Future ideas, Half server

### Community 358 - "State"
Cohesion: 0.40
Nodes (5): State, LAUNCHING, NEW, STARTED, STOPPED

### Community 363 - "Logging"
Cohesion: 0.29
Nodes (6): Levels, Logging, One logger per module, Rules, What goes at debug, What goes at normal

### Community 364 - "State"
Cohesion: 0.33
Nodes (6): State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 368 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 369 - "Output"
Cohesion: 0.50
Nodes (4): Output, ACROSS, NONE, UNMODELLED

## Knowledge Gaps
- **172 isolated node(s):** `INTACT`, `NO_RECORD`, `UNREADABLE`, `OTHER_DIRECTORY`, `MISSING_FILE` (+167 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 1015 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **221 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `net.minecraft.network.FriendlyByteBuf`, `arraylist`, `Offer`, `TopologyChangeDecisionTest`, `net.minecraft.network.protocol.common.custom.CustomPacketPayload`, `LedgerBackedArbitrationTest`, `net.minecraft.core.BlockPos`, `Attempt`, `HandBackTrackerTest`, `HandoverCoordinatorTest`, `assertequals`, `OwnershipLedger`, `ModStateVetoEvidenceTest`, `Snapshot adapter`, `History`, `VanillaPistonMoveRule`, `SnapshotEnvelopeBatch`, `ConsolidationScopeProjectionTest`, `net.minecraft.nbt.CompoundTag`, `AdapterManifestTest`, `ObservedStopProjectionTest`, `.view`, `ConsolidationSourcePlannerTest`, `.rejects`, `VanillaPistonMoveRuleTest`, `SnapshotEntityGraphTest`, `Boundary`, `SourceHandoverFenceTest`, `ConsolidationCornerReservationCompositionTest`, `org.junit.jupiter.api.BeforeAll`, `.bind`, `SubServer`, `ConsolidationReservationCompositionTest.java`?**
  _High betweenness centrality (0.025) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `INTACT`, `NO_RECORD`, `UNREADABLE` to the rest of the system?**
  _172 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `net.minecraft.world.entity.ai.behavior.BehaviorControl` be split into smaller, more focused modules?**
  _Cohesion score 0.13526570048309178 - nodes in this community are weakly interconnected._
- **Why does `Position` connect `Position` to `ResidentBorderBandCaptureTest`, `Fact`, `VanillaConductorRuleTest`, `VanillaQuasiConnectivityRuleTest`, `TopologyChangeDecisionTest`, `LedgerBackedArbitrationTest`, `VanillaDirectedSignalRuleTest`, `VanillaRepeaterComparatorRuleTest`, `net.minecraft.world.level.ChunkPos`, `assertequals`, `Bands`, `VanillaNeighborNotificationRuleTest`, `VanillaPistonMoveRule`, `BandFactsTest`, `StateResolver`, `RedstoneSetGraphTest`, `MultiBorderPreviewTest`, `.view`, `ConsolidationSourcePlannerTest`, `VanillaPistonMoveRuleTest`, `Boundary`, `VanillaNeighborNotificationRule.java`, `ConsolidationCornerReservationCompositionTest`, `.fail`, `org.junit.jupiter.api.BeforeAll`, `VanillaDustRuleTest`, `VanillaObserverRearNotificationRuleTest`, `SubServer`, `ConsolidationReservationCompositionTest.java`, `Border-only connection detection`, `VanillaObserverRuleTest`, `ResidentPositionCoverage.java`, `VanillaBandFactsTest`, `Request`, `.summary`?**
  _High betweenness centrality (0.025) - this node is a cross-community bridge._
- **Should `net.minecraft.network.FriendlyByteBuf` be split into smaller, more focused modules?**
  _Cohesion score 0.11382113821138211 - nodes in this community are weakly interconnected._
- **Why does `SyncAdmission` connect `SyncAdmission` to `arraylist`, `CachePins`, `ServerSyncCoordinator.java`, `.write`, `ServerSyncCoordinator`, `ManifestEntry`?**
  _High betweenness centrality (0.020) - this node is a cross-community bridge._