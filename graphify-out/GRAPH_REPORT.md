# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 465 files · ~302,275 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 8181 nodes · 31636 edges · 368 communities (159 shown, 209 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 3009 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `4099c7bb`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- ResidentBorderBandCaptureTest
- org.spongepowered.asm.mixin.Mixin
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
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- CycleEnvelopeCodec
- dry_run
- net.minecraft.core.BlockPos
- uuid
- Ownership handover
- BrainCaptureTest
- .ready
- Decline
- CoWorld
- VanillaConductorRuleTest
- VanillaQuasiConnectivityRuleTest
- TopologyChangeDecisionTest
- CachePins
- release_app.py
- HandoverWireTest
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
- .replaceAtPausedTickTail
- VanillaDirectedSignalRuleTest
- BandFactsTest
- CoWorldPackets
- net.minecraft.world.entity.Entity
- OwnershipLedger
- DependencyRuleRegistry
- .around
- ResidentChunkDeltaBindingTest
- CacheMetadata
- VanillaRepeaterComparatorRuleTest
- Attempt
- .loadOrCreate
- CacheCompatibilityValidatorTest
- HandBackTrackerTest
- ScheduledTickCapture
- .revisionId
- CanonicalWriter
- .project
- HandoverCoordinatorTest
- .reason
- ConsolidationHold
- ManifestValidatorTest
- env
- SyncAttempt
- ServerSyncCoordinator
- CacheEvictionGuardTest
- WorldBootstrapStaging
- BorderBandCaptureDriver
- assertequals
- .select
- Chunk
- .committedBytes
- .prepare
- Revision
- Position
- net.minecraft.network.protocol.common.custom.CustomPacketPayload
- net.minecraft.world.level.chunk.LevelChunk
- CachePublisher
- CycleEnvelopeCodecTest
- ChunkDeltaReceiver
- ModStateVetoEvidenceTest
- land
- SubServerLinkTest
- Snapshot adapter
- AdmittedDeltaTest
- InputReplayWindow
- ManifestEntry
- CompletedCyclesTest
- CoWorld release App rollout
- BackgroundSyncQueueTest
- VanillaNeighborNotificationRuleTest
- ResidentChunkLightBoundary
- .acceptSession
- plan
- stage
- .applyNextAtPausedTickTail
- ResidentOutputCycleFactsTest
- Bugs
- .stage
- ClientSyncBridge
- CacheEvictionFlowTest
- VillagerBehaviorCapture
- SubServerLifecycle
- AdmittedDelta
- BlockEventCapture
- ConsolidationScopeProjectionTest
- .resolve
- HandshakeHandler
- HandoverCoordinator
- Hosted release App pilot proposal, not started
- SensingCapture
- net.minecraft.nbt.CompoundTag
- Boundary
- .add
- CoWorld Handshake
- OneShotAccess
- AdapterManifestTest
- .get
- ReleaseAppTests
- .create
- .unsupported
- Border-only connection detection
- RedstoneSetGraphTest
- .register
- FixedChunkCycleRetentionTest
- CoWorldCommon
- net.minecraft.util.RandomSource
- MultiBorderPreviewTest
- .of
- SyncSendLedger
- .view
- BandChangeTrigger
- PublishedLightGate
- ConsolidationSourcePlannerTest
- CoWorldServer
- .rejects
- CanonicalWriterTest
- VanillaPistonMoveRuleTest
- SnapshotEntityGraphTest
- SubServerAgent
- CacheEvictionFlow
- InputScope
- TokenBucketTest
- CacheDirectoryManager
- SubServerTransport
- SnapshotEnvelopeBatch
- FieldAccessor
- .stage
- ChunkCatchUpSession
- Offer
- PingProber
- org.junit.jupiter.api.Test
- FixedChunkCycleEnvelopeTest
- Reader
- PathCapture
- NativeTailCapture
- net.minecraft.world.level.ChunkPos
- VanillaDustRuleTest
- Technical Plan (Architecture)
- .stage
- PingMonitor
- RngCaptureTest
- InputFrontierBindingTest
- CanonicalNbtTest
- InputWatermark
- OwnedChunkTickets
- .read
- net.minecraft.world.entity.LivingEntity
- OneShotFixture
- SimulationDistanceUpdateTest
- CacheEvictionOrder
- ExtraCapture
- Handshake
- ConsolidationAttemptLedgerTest
- NavigationCapture
- Refusal
- AdapterManifestLoader
- VanillaObserverRearNotificationRuleTest
- WorldRoots
- .tick
- SnapshotAdapter
- ChunkHashComparerTest
- .touched
- ConsolidationReadinessCompositionTest
- FakeChild
- Stage
- Raw
- InputApplierTest
- ConsolidationCornerReservationCompositionTest
- .planVerified
- SyncCacheStatus
- CycleResendAdmissionTest
- SubServerProcess
- SustainedPingCounterTest
- History
- .replaceAtPausedTickTail
- VanillaObserverRuleTest
- Output
- .rejection
- .checkStandaloneData
- Header
- CycleResendHistory
- CanonicalReader
- ResidentChunkSourceTrack
- Future ideas
- State
- RemoteChunkApplierTest
- ConsolidationStopProposalTest
- ResendHistoryTest
- CycleInstallerTest
- Reason
- java.nio.file.FileVisitResult
- NativeSchedulerEligibility
- GatedStream
- SubServerLauncherTest
- Testing

## God Nodes (most connected - your core abstractions)
1. `Position` - 210 edges
2. `TransferUnit` - 202 edges
3. `OwnershipLedger` - 136 edges
4. `Chunk` - 122 edges
5. `Boundary` - 120 edges
6. `ManifestEntry` - 119 edges
7. `CanonicalWriter` - 115 edges
8. `SyncManifest` - 112 edges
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

## Communities (368 total, 209 thin omitted)

### Community 0 - "ResidentBorderBandCaptureTest"
Cohesion: 0.08
Nodes (8): BandFactSource, PlannedFact, ResidentBorderBandCapture, Request, ResidentBorderBandCaptureTest, BandFactSource, BandFactSource, BandFactSource

### Community 1 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.06
Nodes (21): AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, PiglinAiMixin, RandomStrollMixin, SetClosestHomeAsWalkTargetMixin (+13 more)

### Community 3 - "SyncAllowance"
Cohesion: 0.09
Nodes (3): SyncAllowance, CacheUseIndexTest, SyncAllowanceTest

### Community 5 - "with"
Cohesion: 0.06
Nodes (43): defaults, runs-on, steps, defaults, runs-on, steps, run, defaults (+35 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.10
Nodes (5): BlockEntityCapture, PistonState, ChunkBlockEntityRestore, BlockEntityCaptureTest, ChunkBlockEntityRestoreTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "Facts"
Cohesion: 0.08
Nodes (5): ResidentOutputCycleFacts, Facts, DeltaProducerTest, HeartbeatEmitterTest, FixedChunkCycleFactsTest

### Community 9 - "Single implementation list"
Cohesion: 0.09
Nodes (22): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+14 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Start conditions, Sub-server process, TPS guard

### Community 11 - "ResidentChunkDeltaBindingTest.java"
Cohesion: 0.08
Nodes (19): SlotState, ANDESITE, STONE, Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT (+11 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.25
Nodes (8): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Deferred ideas, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - "CacheUseIndex"
Cohesion: 0.15
Nodes (4): CacheUseIndex, AtomicMove, SpaceProbe, State

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.10
Nodes (8): InputSnapshotCodec, CappedBytes, Limits, ValueCodec, InputSnapshotCodecTest, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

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

### Community 20 - "CycleEnvelopeCodec"
Cohesion: 0.17
Nodes (5): Group, Target, CycleEnvelopeCodec, Envelope, Limits

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "net.minecraft.core.BlockPos"
Cohesion: 0.05
Nodes (13): ResidentChunkBlockRestore, Answer, Flag, Unknown, Fact, UnreadableFacts, BandFactCanary, Declaration (+5 more)

### Community 23 - "uuid"
Cohesion: 0.03
Nodes (14): CoWorldDefaults, CacheDeclaration, ProtocolVersion, SubServerLink, Hello, LinkException, SyncPackets, SyncAdmissionResult (+6 more)

### Community 24 - "Ownership handover"
Cohesion: 0.22
Nodes (9): Complete-state scope, Messages, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer (+1 more)

### Community 25 - "BrainCaptureTest"
Cohesion: 0.10
Nodes (5): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 27 - "Decline"
Cohesion: 0.09
Nodes (5): Accept, Decline, AcceptTest, DeclineTest, ProtocolVersionTest

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 33 - "VanillaQuasiConnectivityRuleTest"
Cohesion: 0.11
Nodes (8): Face, DOWN, EAST, NORTH, SOUTH, UP, WEST, VanillaQuasiConnectivityRuleTest

### Community 35 - "CachePins"
Cohesion: 0.14
Nodes (5): CachePins, WriteQueue, CacheEvictionOrderTest, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.15
Nodes (32): api(), bump_subject(), candidate_plan(), checked_jar(), command(), existing_release(), git(), history() (+24 more)

### Community 37 - "HandoverWireTest"
Cohesion: 0.13
Nodes (3): Boundary, Frontier, HandoverWireTest

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 40 - "LedgerBackedArbitrationTest"
Cohesion: 0.07
Nodes (18): ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner (+10 more)

### Community 41 - "Assignment"
Cohesion: 0.07
Nodes (14): CrossingPredictor, Assignment, OwnerLookup, Position, LedgerOwnerLookup, PlayerAuthorityTracker, StandbyChange, TickCompletion (+6 more)

### Community 42 - ".forSave"
Cohesion: 0.14
Nodes (3): WorldManifest, WorldManifestEntry, WorldManifestTest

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
Cohesion: 0.05
Nodes (17): ExecutionSource, FrozenExecutionSource, ManifestBuilder, ChangedDuringBuildException, EntryBudget, EntrySink, FileHasher, Stamp (+9 more)

### Community 47 - "Disconnect"
Cohesion: 0.40
Nodes (5): Cache reconciliation, Clean shutdown, Disconnect, Mid-transfer ownership, Ungraceful loss

### Community 48 - "Server configuration"
Cohesion: 0.50
Nodes (4): Admission and ownership, Performance and verification, Server configuration, Transfer and liveness

### Community 49 - "Entity handover"
Cohesion: 0.50
Nodes (4): Entity handover, Ownership and trigger, Related entities and block references, Tick ordering and state

### Community 50 - ".replaceAtPausedTickTail"
Cohesion: 0.14
Nodes (7): ChestInventoryRestore, Level, ChestInventoryRestoreTest, Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks

### Community 51 - "VanillaDirectedSignalRuleTest"
Cohesion: 0.06
Nodes (4): CoWorldConfig, CoWorldConfigTest, Setting, VanillaDirectedSignalRuleTest

### Community 52 - "BandFactsTest"
Cohesion: 0.12
Nodes (9): BandFacts, BlockEntityShape, ProposedCell, Query, CONDUCTOR, DIRECT_SIGNAL, SIGNAL, SUPPORT (+1 more)

### Community 54 - "net.minecraft.world.entity.Entity"
Cohesion: 0.09
Nodes (6): BrainCapture, LiveMemories, Prepared, EntityMemoryCapture, Binding, MovementBehaviorCapture

### Community 55 - "OwnershipLedger"
Cohesion: 0.08
Nodes (24): ConsolidationAttempts, Cancellation, CommitPlan, Endpoint, Group, Id, NativeCommit, Progress (+16 more)

### Community 56 - "DependencyRuleRegistry"
Cohesion: 0.04
Nodes (26): BandTokens, LinkedHashMap<>, DependencyRuleRegistry, Family, CONDUCTORS, DUST, MODS_NONLOCAL, PISTONS_MOVING_BLOCKS (+18 more)

### Community 57 - ".around"
Cohesion: 0.16
Nodes (3): TpsGuard, TpsGuardTest, ActiveCacheAreaTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.19
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "CacheMetadata"
Cohesion: 0.13
Nodes (3): CacheMetadata, Header, CacheMetadataTest

### Community 61 - "Attempt"
Cohesion: 0.06
Nodes (23): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+15 more)

### Community 63 - "CacheCompatibilityValidatorTest"
Cohesion: 0.17
Nodes (4): Decision, Expectation, CacheCompatibilityValidatorTest, ServerSyncCoordinatorTest

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.09
Nodes (7): ChunkSnapshotCapture, NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 66 - ".revisionId"
Cohesion: 0.14
Nodes (3): SyncFilePart, ClientSyncReceiver, ClientSyncReceiverTest

### Community 67 - "CanonicalWriter"
Cohesion: 0.10
Nodes (3): BlockCapture, CanonicalWriter, BlockCaptureTest

### Community 69 - "HandoverCoordinatorTest"
Cohesion: 0.21
Nodes (5): FinalMarker, FinalState, Installed, Ready, HandoverCoordinatorTest

### Community 70 - ".reason"
Cohesion: 0.09
Nodes (8): ExecutionSnapshot, SelectedRoots, ExecutionSourceTest, Setup, Fixtures, ManifestBuilderTest, SyncAdmissionTest, Fixture

### Community 71 - "ConsolidationHold"
Cohesion: 0.10
Nodes (11): ConsolidationReadiness, HistoryBoundary, Observation, PreparedRoster, Receipt, ConsolidationHold, ConsolidationStopProposal, ReadinessBinding (+3 more)

### Community 72 - "ManifestValidatorTest"
Cohesion: 0.12
Nodes (10): ManifestValidator, Reason, INTACT, MISSING_FILE, NO_RECORD, OTHER_DIRECTORY, UNREADABLE, WRONG_LENGTH (+2 more)

### Community 73 - "env"
Cohesion: 0.13
Nodes (27): steps, steps, BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME (+19 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.11
Nodes (11): ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE, COMMITTING (+3 more)

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.15
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 77 - "WorldBootstrapStaging"
Cohesion: 0.15
Nodes (4): WorldBootstrapStaging, AfterManifest, SaveGeneration, SimpleFileVisitor<>

### Community 78 - "BorderBandCaptureDriver"
Cohesion: 0.13
Nodes (10): BorderTopology, Band, DimensionStore, BorderBandCaptureDriver, BandCapture, BuildHeight, Outcome, Tracked (+2 more)

### Community 81 - "Chunk"
Cohesion: 0.10
Nodes (16): BorderBandIndex, Boundary, Chunk, Detection, Status, MISSING, STALE, UNSUPPORTED (+8 more)

### Community 84 - "Revision"
Cohesion: 0.14
Nodes (13): ConsolidationReservations, Revision, ConsolidationSourcePlanner, Plan, BorderProposal, TopologyChangeDecision, Outcome, CLASSIFIED (+5 more)

### Community 85 - "Position"
Cohesion: 0.06
Nodes (22): BandSteps, Bands, Position, UnsupportedDependency, Dependency, VanillaConductorRule, Output, DIRECT (+14 more)

### Community 86 - "net.minecraft.network.protocol.common.custom.CustomPacketPayload"
Cohesion: 0.14
Nodes (6): Abort, AbortApplied, Commit, Offer, Stop, SimulationDistanceUpdate

### Community 88 - "CachePublisher"
Cohesion: 0.12
Nodes (3): CachePublisher, SimpleFileVisitor<>, CachePublisherTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.25
Nodes (8): Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt, Stalled

### Community 91 - "ModStateVetoEvidenceTest"
Cohesion: 0.09
Nodes (19): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+11 more)

### Community 92 - "land"
Cohesion: 0.09
Nodes (26): needs, permissions, runs-on, timeout-minutes, concurrency, cancel-in-progress, group, if (+18 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.06
Nodes (34): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Capture and restore, Encoding and restore, Entities and AI, Exact encoding (+26 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.10
Nodes (15): InputApplier, Outcome, APPLIED, RETIRED, TICK_NOT_ADVANCING, InputReplayWindow, CausePage, Offer (+7 more)

### Community 97 - "ManifestEntry"
Cohesion: 0.09
Nodes (5): ManifestEntry, RuntimeArtifact, SyncManifest, ManifestEntryTest, SyncManifestTest

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 104 - "ResidentChunkLightBoundary"
Cohesion: 0.10
Nodes (9): ChunkLightRestore, Layer, ResidentChunkLightBoundary, Access, View, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter (+1 more)

### Community 105 - ".acceptSession"
Cohesion: 0.14
Nodes (8): SessionManager, Session, UpdateResult, ACCEPTED, OUT_OF_RANGE, STALE_SEQUENCE, UNKNOWN_SESSION, SessionManagerTest

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - ".applyNextAtPausedTickTail"
Cohesion: 0.14
Nodes (3): Limits, ResidentChunkDeltaInstall, CanonicalReaderTest

### Community 109 - "ResidentOutputCycleFactsTest"
Cohesion: 0.06
Nodes (12): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+4 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 111 - ".stage"
Cohesion: 0.09
Nodes (7): BlockSnapshotRestore, ChunkSectionRestore, ResidentChunkBiomeRestore, Change, BlockSnapshotRestoreTest, ChunkSectionRestoreTest, HolderOwner<>

### Community 112 - "ClientSyncBridge"
Cohesion: 0.10
Nodes (7): ClientSyncBridge, Offer, Play, Retention, CoWorldLog, ClientSyncBridgeTest, Link

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 115 - "SubServerLifecycle"
Cohesion: 0.12
Nodes (4): SubServerLifecycle, LinkFactory, SubServerLifecycleTest, java.io.InputStream

### Community 116 - "AdmittedDelta"
Cohesion: 0.10
Nodes (13): RemoteChunkApplier, Outcome, APPLIED, FAILED, NOTHING_PENDING, RETIRED, AdmittedDelta, State (+5 more)

### Community 119 - "ConsolidationScopeProjectionTest"
Cohesion: 0.22
Nodes (4): Scope, ConsolidationScopeProjection, HeldMember, ConsolidationScopeProjectionTest

### Community 120 - ".resolve"
Cohesion: 0.10
Nodes (15): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+7 more)

### Community 121 - "HandshakeHandler"
Cohesion: 0.14
Nodes (6): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 122 - "HandoverCoordinator"
Cohesion: 0.15
Nodes (7): HandoverCoordinator, Inbound, Outbound, Peer, PendingAbort, StopEligibility, Unconfirmed

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.09
Nodes (4): EntityCapture, CreeperSwelling, Overlay, EntityCaptureTest

### Community 126 - "Boundary"
Cohesion: 0.08
Nodes (5): Boundary, Scope, ChunkCatchUpSessionTest, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 127 - ".add"
Cohesion: 0.09
Nodes (4): CanonicalNbt, CompoundFrame, Frame, ListFrame

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - "OneShotAccess"
Cohesion: 0.08
Nodes (5): OneShotAccess, DoorInteraction, OneShotCapture, InteractWithDoorMixin, OneShotStateMixin

### Community 131 - ".get"
Cohesion: 0.10
Nodes (3): GoalCoverage, GoalField, GoalCoverageTest

### Community 132 - "ReleaseAppTests"
Cohesion: 0.15
Nodes (7): CheckedArtifact, Plan, stage_build(), stage_ref(), ReleaseAppTests, check(), invoke()

### Community 134 - ".create"
Cohesion: 0.18
Nodes (3): CacheEvictor, Result, CacheEvictorTest

### Community 136 - "Border-only connection detection"
Cohesion: 0.11
Nodes (18): Band facts, Band state tokens in 26.3, Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Conductor status in 26.3, Dependency-rule requirements, Dust status in 26.3 (+10 more)

### Community 138 - ".register"
Cohesion: 0.16
Nodes (5): ClientNetworkBridge, CoWorldClientClient, SimulationDistanceSender, SimulationDistanceSenderTest, Notes

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.20
Nodes (3): FixedChunkCycleRetention, Result, FixedChunkCycleRetentionTest

### Community 140 - "CoWorldCommon"
Cohesion: 0.09
Nodes (19): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Server ownership tests, Server package, Shared tests (+11 more)

### Community 141 - "net.minecraft.util.RandomSource"
Cohesion: 0.07
Nodes (5): NativeScheduledRandom, Access, Claim, NativeScheduledRandomMixin, UnknownRandomSource

### Community 144 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 145 - ".view"
Cohesion: 0.20
Nodes (3): ArbitrationRoundReservations, Round, ArbitrationRoundReservationsTest

### Community 147 - "BandChangeTrigger"
Cohesion: 0.13
Nodes (4): ConnectionSendMixin, LevelBlockEventMixin, BandChangeTrigger, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 149 - "PublishedLightGate"
Cohesion: 0.16
Nodes (4): PublishedLightGate, Access, Busy, NativeLightPublicationMixin

### Community 150 - "ConsolidationSourcePlannerTest"
Cohesion: 0.21
Nodes (6): ReservationStatus, ACTIVE, CANCELING, EXPIRED_PENDING_RETIREMENT, UnitSources, ConsolidationSourcePlannerTest

### Community 163 - ".rejects"
Cohesion: 0.05
Nodes (5): CacheDeclarationTest, Check, CoWorldPacketsValidationTest, HandoverPacketsTest, SyncWireTest

### Community 165 - "VanillaPistonMoveRuleTest"
Cohesion: 0.05
Nodes (18): NativePistonProposalAdapter, Proposal, ResidentPositionCoverage, Candidate, Proof, VanillaPistonMoveFootprint, Footprint, Move (+10 more)

### Community 181 - "CacheEvictionFlow"
Cohesion: 0.20
Nodes (4): CacheEvictionFlow, Pass, Settlement, CacheEvictionInventory

### Community 182 - "InputScope"
Cohesion: 0.18
Nodes (4): InputDelivery, InputScope, InputSequencer, Action

### Community 201 - "CacheDirectoryManager"
Cohesion: 0.12
Nodes (3): CacheDirectoryManager, Pin, CacheDirectoryManagerTest

### Community 204 - "SubServerTransport"
Cohesion: 0.13
Nodes (3): SubServerTransport, SubServerTransportSocketTest, SubServerTransportTest

### Community 205 - "SnapshotEnvelopeBatch"
Cohesion: 0.16
Nodes (8): SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, Envelope, LightRows, ResidentMetadata, SelectedBlockEntityRow, TickRows

### Community 206 - "FieldAccessor"
Cohesion: 0.07
Nodes (7): AdapterAccessor, FieldAccessor, MethodAccessor, Mismatch, Timing, AdapterAccessorTest, Fixture

### Community 207 - ".stage"
Cohesion: 0.24
Nodes (3): ChunkTerrainRestore, Staged, ChunkTerrainRestoreTest

### Community 208 - "ChunkCatchUpSession"
Cohesion: 0.14
Nodes (7): ResidentChunkSnapshotInstall, ExpectedBaseline, ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 209 - "Offer"
Cohesion: 0.25
Nodes (4): Fence, Offer, StopAttemptBinding, StopAttemptBindingTest

### Community 210 - "PingProber"
Cohesion: 0.22
Nodes (3): PingProber, Echo, Pending

### Community 211 - "org.junit.jupiter.api.Test"
Cohesion: 0.06
Nodes (6): CycleResendHistoryTest, NativeScheduledTickBoundaryTest, PublishedLightGateTest, BandTokensTest, BorderBandIndexTest, ResidentPositionCoverageTest

### Community 215 - "NativeTailCapture"
Cohesion: 0.06
Nodes (9): ClientSettings, HelloSender, NativeTailCapture, Cancellation, Captured, Pending, CoWorldLog, ClientSettingsTest (+1 more)

### Community 217 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.04
Nodes (44): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row, TransferUnit, Proposal, View, Phase (+36 more)

### Community 239 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 243 - ".stage"
Cohesion: 0.34
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 251 - "RngCaptureTest"
Cohesion: 0.06
Nodes (10): RngCapture, Partition, Partitions, PartitionState, PositionRandom, State, NativeScheduledRandomTest, RngCaptureTest (+2 more)

### Community 254 - "InputFrontierBindingTest"
Cohesion: 0.21
Nodes (5): InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest, ValueCodec<Chunk>

### Community 256 - "InputWatermark"
Cohesion: 0.16
Nodes (3): Decoded, InputWatermark, OutsideInputsTest

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 278 - "OneShotFixture"
Cohesion: 0.08
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, OneShotFixture

### Community 280 - "CacheEvictionOrder"
Cohesion: 0.33
Nodes (3): CacheEvictionOrder, Ranked, UseReader

### Community 283 - "Handshake"
Cohesion: 0.22
Nodes (9): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Required client (+1 more)

### Community 284 - "ConsolidationAttemptLedgerTest"
Cohesion: 0.17
Nodes (6): CancelEvidence, Disarmed, Resumed, Suppressed, Reclaim, ConsolidationAttemptLedgerTest

### Community 288 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 294 - "WorldRoots"
Cohesion: 0.19
Nodes (3): WorldRoot, WorldRoots, WorldRootsTest

### Community 300 - ".tick"
Cohesion: 0.20
Nodes (4): Log, SubServerTpsMeter, Sample, SubServerTpsMeterTest

### Community 304 - "SnapshotAdapter"
Cohesion: 0.18
Nodes (6): SnapshotCaptureGameTest, AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

### Community 305 - "ChunkHashComparerTest"
Cohesion: 0.18
Nodes (10): ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP, Frontier (+2 more)

### Community 307 - "ConsolidationReadinessCompositionTest"
Cohesion: 0.14
Nodes (13): Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE, INVALID (+5 more)

### Community 309 - "Stage"
Cohesion: 0.22
Nodes (9): Stage, ACTIVE, CLOSED, FAILED, HAND_BACK_SHUTDOWN, HANDOVER, NEGOTIATION, STARTUP_WITHOUT_OWNERSHIP (+1 more)

### Community 323 - "SubServerProcess"
Cohesion: 0.13
Nodes (5): SubServerProcess, Launcher, Limits, Waiter, SubServerProcessTest

### Community 335 - "History"
Cohesion: 0.05
Nodes (26): DeltaProducer, Produced, HeartbeatEmitter, Emitted, CompletedCycles, BaselineFence, Boundary, Change (+18 more)

### Community 336 - ".replaceAtPausedTickTail"
Cohesion: 0.24
Nodes (3): ResidentChunkMetadataRestore, MapRows, ResidentChunkMetadataRestoreTest

### Community 341 - "Output"
Cohesion: 0.50
Nodes (4): Output, ACROSS, NONE, UNMODELLED

### Community 344 - ".rejection"
Cohesion: 0.24
Nodes (3): Rejection, RequiredClient, RequiredClientTest

### Community 349 - "Header"
Cohesion: 0.21
Nodes (7): Candidate, Header, Pending, ResultBroadcaster, Plan, Subscriber, ResultBroadcasterTest

### Community 352 - "CycleResendHistory"
Cohesion: 0.21
Nodes (3): ResendHistory, CycleResendHistory, Batch

### Community 355 - "ResidentChunkSourceTrack"
Cohesion: 0.15
Nodes (3): ResidentChunkSourceTrack, Started, CanonicalChunkHasherTest

### Community 356 - "Future ideas"
Cohesion: 0.50
Nodes (4): Cheat detection, Direct client-to-client connection, Future ideas, Half server

### Community 358 - "State"
Cohesion: 0.40
Nodes (5): State, LAUNCHING, NEW, STARTED, STOPPED

### Community 373 - "Reason"
Cohesion: 0.18
Nodes (11): Reason, MATCH, NO_CACHE, OTHER_CACHE_FORMAT, OTHER_CONTENT, OTHER_COWORLD_VERSION, OTHER_HASH_FORMAT, OTHER_MINECRAFT_VERSION (+3 more)

### Community 378 - "java.nio.file.FileVisitResult"
Cohesion: 0.16
Nodes (5): SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>

### Community 380 - "NativeSchedulerEligibility"
Cohesion: 0.33
Nodes (6): NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS, NOT_RESIDENT, WRONG_THREAD

### Community 385 - "SubServerLauncherTest"
Cohesion: 0.20
Nodes (3): SubServerLauncher, SubServerLauncherTest, ChildMain

### Community 386 - "Testing"
Cohesion: 0.67
Nodes (3): How a test looks, In-game tests, Testing

## Knowledge Gaps
- **176 isolated node(s):** `INTACT`, `NO_RECORD`, `UNREADABLE`, `OTHER_DIRECTORY`, `MISSING_FILE` (+171 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 1033 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **209 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `ManifestEntry` connect `ManifestEntry` to `net.minecraft.network.FriendlyByteBuf`, `HelloTest`, `uuid`, `ManifestBuilder`, `CoWorldPackets`, `CacheMetadata`, `CacheCompatibilityValidatorTest`, `.revisionId`, `.reason`, `ManifestValidatorTest`, `assertequals`, `.prepare`, `CachePublisher`, `.unsupported`, `.of`, `.rejects`?**
  _High betweenness centrality (0.020) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `INTACT`, `NO_RECORD`, `UNREADABLE` to the rest of the system?**
  _176 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ResidentBorderBandCaptureTest` be split into smaller, more focused modules?**
  _Cohesion score 0.08428446005267778 - nodes in this community are weakly interconnected._
- **Why does `Position` connect `Position` to `ResidentBorderBandCaptureTest`, `net.minecraft.core.BlockPos`, `VanillaConductorRuleTest`, `VanillaQuasiConnectivityRuleTest`, `TopologyChangeDecisionTest`, `LedgerBackedArbitrationTest`, `VanillaDirectedSignalRuleTest`, `BandFactsTest`, `DependencyRuleRegistry`, `VanillaRepeaterComparatorRuleTest`, `ConsolidationHold`, `assertequals`, `Chunk`, `net.minecraft.world.level.chunk.LevelChunk`, `VanillaNeighborNotificationRuleTest`, `RedstoneSetGraphTest`, `MultiBorderPreviewTest`, `.view`, `BandChangeTrigger`, `ConsolidationSourcePlannerTest`, `VanillaPistonMoveRuleTest`, `org.junit.jupiter.api.Test`, `net.minecraft.world.level.ChunkPos`, `VanillaDustRuleTest`, `VanillaObserverRearNotificationRuleTest`, `.touched`, `ConsolidationCornerReservationCompositionTest`, `.planVerified`, `VanillaObserverRuleTest`, `list`?**
  _High betweenness centrality (0.019) - this node is a cross-community bridge._
- **Should `org.spongepowered.asm.mixin.Mixin` be split into smaller, more focused modules?**
  _Cohesion score 0.05898989898989899 - nodes in this community are weakly interconnected._
- **Why does `ManifestBuilder` connect `ManifestBuilder` to `uuid`, `.forSave`, `.reason`, `ServerSyncCoordinator`, `ManifestEntry`?**
  _High betweenness centrality (0.019) - this node is a cross-community bridge._