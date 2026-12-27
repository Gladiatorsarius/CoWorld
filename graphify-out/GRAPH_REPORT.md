# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 497 files · ~319,889 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 8631 nodes · 33270 edges · 405 communities (162 shown, 243 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 3175 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `be9e63a1`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- ResidentBorderBandCaptureTest
- RngCaptureTest
- coremodel.md
- CoWorldLog
- net.minecraft.network.protocol.common.custom.CustomPacketPayload
- with
- BlockEntityCapture
- steps
- DeltaProducerTest
- Single implementation list
- Client server bootstrap
- ResidentChunkDeltaBindingTest.java
- ResidentChunkSourceDriver
- Family
- InputSnapshotCodecTest
- HelloTest
- AGENTS.md
- pull_request_template.md
- Syncing order
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- SyncFilePart
- dry_run
- BandFactCanary
- list
- Ownership handover
- BrainCaptureTest
- Offer
- Accept
- CoWorld
- VanillaConductorRuleTest
- VanillaQuasiConnectivityRuleTest
- TopologyChangeDecisionTest
- CachePins
- release_app.py
- ClientSyncBridge
- Delta sync
- .reason
- net.minecraft.network.FriendlyByteBuf
- Assignment
- .forSave
- Multi-client arbitration
- Player border handover
- Rejoin
- ManifestBuilder
- Disconnect
- Server configuration
- Entity handover
- BorderTopology
- VanillaDirectedSignalRuleTest
- BandFactsTest
- ClientSyncBridgeTest
- BrainCaptureTest.java
- ResidentChunkSourceOutputStagingTest
- RedstoneSetGraph
- .around
- ResidentChunkDeltaBindingTest
- net.minecraft.world.level.block.state.BlockState
- VanillaRepeaterComparatorRuleTest
- Attempt
- .loadOrCreate
- CacheDeclaration
- HandBackTrackerTest
- ScheduledTickCapture
- OneShotStateMixin
- Chunk
- .project
- HandoverCoordinatorTest
- .write
- ConsolidationReadinessTest
- CacheMetadata
- with
- java.util.function.BooleanSupplier
- .onInitializeServer
- CacheEvictionGuardTest
- .touched
- BandSummary
- arraylist
- ResidentOutputCycleFactsTest
- DeltaProducer
- java.nio.file.FileVisitResult
- .prepare
- SyncIdentity
- Position
- SnapshotEntityGraph
- GoalCoverage
- CachePublisher
- CycleResendAdmissionTest
- ChunkDeltaReceiver
- Classified
- release.yml
- SubServerLinkTest
- Snapshot adapter
- AdmittedDeltaTest
- InputReplayWindow
- SyncManifest
- Facts
- CoWorld release App rollout
- BackgroundSyncQueueTest
- Position
- ResidentChunkLightBoundary.java
- .acceptSession
- plan
- stage
- Limits
- CanonicalWriter
- Bugs
- ChunkSectionRestoreTest
- SnapshotAdapter
- CacheEvictionFlowTest
- VillagerBehaviorCapture
- SubServerLifecycle
- org.spongepowered.asm.mixin.Mixin
- BlockEventCaptureTest
- ConsolidationScopeProjectionTest
- .resolve
- .startHandshake
- HandoverCoordinator
- Hosted release App pilot proposal, not started
- SensingCapture
- net.minecraft.nbt.CompoundTag
- CompletedCycles
- .capture
- CoWorld Handshake
- CycleInstallerTest
- AdapterManifestTest
- .field
- LedgerBackedArbitrationTest
- SyncAllowance
- CanonicalWriterTest
- HandoverRelayTest
- RedstoneSetGraphTest
- .fromProperties
- net.minecraft.core.BlockPos
- CoWorldCommon
- net.minecraft.world.level.block.Block
- MultiBorderPreviewTest
- .of
- ChunkHashComparerTest
- map
- ClientSubServerHost
- org.junit.jupiter.api.Test
- PublishedLightGate
- ConsolidationSourcePlannerTest
- .stage
- .accepts
- CycleEnvelopeCodec
- VanillaPistonMoveRuleTest
- .view
- Stage
- SubServerAgent
- .restore
- .preflight
- Partitions
- CacheDirectoryManager
- PingMonitor
- SyncAdmission
- SnapshotEnvelopeBatch
- AdapterAccessorTest
- SubServerProcess
- LiveClaimFacts
- NativePistonProposalAdapterTest
- CanonicalNbtTest
- .registry
- CacheUseIndex
- CycleEnvelopeCodecTest
- PathCapture
- ClientNetworkBridge
- NavigationCapture
- VanillaDustRuleTest
- VanillaObserverRearNotificationRuleTest
- net.minecraft.world.entity.Entity
- .register
- .reserve
- Chunk
- TokenBucketTest
- InputWatermark
- OwnedChunkTickets
- OwnershipSessions
- net.minecraft.world.entity.LivingEntity
- Raw
- VanillaObserverRuleTest
- Change
- ExtraCapture
- Fact
- FixedChunkCycleRetentionTest
- HeartbeatEmitterTest
- Refusal
- Claimant
- Boundary
- ClaimRoundsTest
- SnapshotEntityGraphTest
- net.minecraft.util.RandomSource
- SourceHandoverFenceTest
- Partition
- .fixture
- CacheEvictionOrder
- .read
- .stage
- .vanillaFamilies
- .checkStandaloneData
- CompositeBehaviorMixin.java
- assertequals
- ConsolidationCornerReservationCompositionTest
- .stage
- FakeChild
- EntityOwnershipTrackerTest.java
- HandshakeClientGameTest.java
- .requireSamePlainMetadata
- SimulationDistanceUpdateTest
- RngCapture
- Handshake
- .rejection
- net.minecraft.world.level.ChunkPos
- ResultBroadcasterTest
- net.minecraft.world.level.chunk.LevelChunk
- ConsolidationStopProposalTest
- .debug
- Testing
- Future ideas
- Query
- RemoteChunkApplierTest
- env
- Reader
- .declinesUnknownLegacySubclass
- State
- Border-only connection detection
- .replaceAtPausedTickTail
- State
- check
- SubServerTransport
- Reason
- Initial sync
- land
- .writeValue
- UnknownRandomSource
- CanonicalReader
- objects
- Phase
- State

## God Nodes (most connected - your core abstractions)
1. `TransferUnit` - 228 edges
2. `Position` - 216 edges
3. `OwnershipLedger` - 150 edges
4. `Chunk` - 131 edges
5. `Boundary` - 129 edges
6. `SyncManifest` - 121 edges
7. `ManifestEntry` - 119 edges
8. `CanonicalWriter` - 115 edges
9. `History` - 98 edges
10. `SubServer` - 93 edges

## Surprising Connections (you probably didn't know these)
- `Compatibility and cache validity` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Hello validation and cache handoff` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Packet and component responsibilities` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Band state tokens in 26.3` --references--> `BandTokens`  [INFERRED]
  docs/redstone.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/redstone/BandTokens.java

## Import Cycles
- None detected.

## Communities (405 total, 243 thin omitted)

### Community 0 - "ResidentBorderBandCaptureTest"
Cohesion: 0.13
Nodes (4): ResidentBorderBandCapture, Request, ResidentBorderBandCaptureTest, BandFactSource

### Community 1 - "RngCaptureTest"
Cohesion: 0.14
Nodes (4): PartitionState, State, ChunkSnapshotCaptureTest, RngCaptureTest

### Community 3 - "CoWorldLog"
Cohesion: 0.13
Nodes (4): CoWorldClientClient, CoWorldLog, CoWorldLogTest, Notes

### Community 4 - "net.minecraft.network.protocol.common.custom.CustomPacketPayload"
Cohesion: 0.06
Nodes (10): Abort, AbortApplied, Boundary, Commit, Frontier, Stop, RedstonePackets, Band (+2 more)

### Community 5 - "with"
Cohesion: 0.06
Nodes (52): defaults, runs-on, steps, defaults, env, runs-on, steps, timeout-minutes (+44 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.14
Nodes (3): BlockEntityCapture, PistonState, BlockEntityCaptureTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 9 - "Single implementation list"
Cohesion: 0.08
Nodes (24): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+16 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.25
Nodes (8): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Start conditions, Sub-server process, TPS guard, Who starts the child

### Community 11 - "ResidentChunkDeltaBindingTest.java"
Cohesion: 0.08
Nodes (19): SlotState, ANDESITE, STONE, Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT (+11 more)

### Community 12 - "ResidentChunkSourceDriver"
Cohesion: 0.14
Nodes (9): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+1 more)

### Community 13 - "Family"
Cohesion: 0.05
Nodes (19): BandTokens, LinkedHashMap<>, Family, CONDUCTORS, DUST, MODS_NONLOCAL, PISTONS_MOVING_BLOCKS, QUASI_CONNECTIVITY (+11 more)

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.10
Nodes (9): InputSnapshotCodec, Decoded, Limits, ValueCodec, ValueCodec<Chunk>, InputSnapshotCodecTest, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String> (+1 more)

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
Cohesion: 0.16
Nodes (4): CompositeBehaviorCapture, TimedBehaviorCapture, Slot, Timing

### Community 20 - "SyncFilePart"
Cohesion: 0.14
Nodes (3): SyncFilePart, ClientSyncReceiver, ClientSyncReceiverTest

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "BandFactCanary"
Cohesion: 0.16
Nodes (4): BandFactCanary, Declaration, Drift, ProbeGetter

### Community 23 - "list"
Cohesion: 0.03
Nodes (12): SubServerLauncher, CoWorldDefaults, ProtocolVersion, SubServerLink, LinkException, SyncPackets, SyncAdmissionResult, SyncCacheStatus (+4 more)

### Community 24 - "Ownership handover"
Cohesion: 0.22
Nodes (9): Complete-state scope, Messages, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer (+1 more)

### Community 25 - "BrainCaptureTest"
Cohesion: 0.09
Nodes (5): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "Offer"
Cohesion: 0.11
Nodes (4): Abort, Attempt, Offer, OwnershipLedgerTest

### Community 27 - "Accept"
Cohesion: 0.10
Nodes (5): Accept, Decline, AcceptTest, DeclineTest, RedstonePacketsTest

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 33 - "VanillaQuasiConnectivityRuleTest"
Cohesion: 0.11
Nodes (8): Face, DOWN, EAST, NORTH, SOUTH, UP, WEST, VanillaQuasiConnectivityRuleTest

### Community 34 - "TopologyChangeDecisionTest"
Cohesion: 0.16
Nodes (8): Outcome, CLASSIFIED, INCOMPLETE_SAMPLE, RESERVED, STALE_SAMPLE, UNRESOLVED_TOPOLOGY, Result, TopologyChangeDecisionTest

### Community 35 - "CachePins"
Cohesion: 0.14
Nodes (5): CachePins, WriteQueue, CacheEvictionOrderTest, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 37 - "ClientSyncBridge"
Cohesion: 0.15
Nodes (4): ClientSyncBridge, Offer, Play, Retention

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 39 - ".reason"
Cohesion: 0.12
Nodes (3): RuntimeArtifactSelection, RuntimeArtifactSelectionTest, WorldBootstrapStagingTest

### Community 40 - "net.minecraft.network.FriendlyByteBuf"
Cohesion: 0.06
Nodes (3): CoWorldPackets, HandoverPackets, SimulationDistanceUpdate

### Community 41 - "Assignment"
Cohesion: 0.07
Nodes (12): CrossingPredictor, Assignment, OwnerLookup, Position, PlayerAuthorityTracker, StandbyChange, TickCompletion, TickStart (+4 more)

### Community 42 - ".forSave"
Cohesion: 0.06
Nodes (10): WorldBootstrapStaging, AfterManifest, SaveGeneration, SimpleFileVisitor<>, WorldManifest, WorldManifestEntry, WorldRoot, WorldRoots (+2 more)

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

### Community 50 - "BorderTopology"
Cohesion: 0.10
Nodes (11): BorderTopology, Band, DimensionStore, BorderBandCaptureDriver, BandCapture, BuildHeight, Outcome, Request (+3 more)

### Community 51 - "VanillaDirectedSignalRuleTest"
Cohesion: 0.05
Nodes (7): TpsGuard, CoWorldConfig, OwnershipSpine, CoWorldConfigTest, Setting, OwnershipSpineTest, VanillaDirectedSignalRuleTest

### Community 52 - "BandFactsTest"
Cohesion: 0.16
Nodes (4): BandFacts, BlockEntityShape, ProposedCell, BandFactsTest

### Community 54 - "BrainCaptureTest.java"
Cohesion: 0.08
Nodes (4): BrainCapture, LiveMemories, Prepared, MovementBehaviorCapture

### Community 56 - "RedstoneSetGraph"
Cohesion: 0.11
Nodes (11): BorderBandIndex, Detection, Status, MISSING, STALE, UNSUPPORTED, WORLD_UNSUPPORTED, RedstoneSetGraph (+3 more)

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.19
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "net.minecraft.world.level.block.state.BlockState"
Cohesion: 0.16
Nodes (6): VanillaDirectedSignalRule, Output, ACROSS, NONE, UNMODELLED, VanillaRepeaterComparatorRule

### Community 61 - "Attempt"
Cohesion: 0.06
Nodes (24): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+16 more)

### Community 63 - "CacheDeclaration"
Cohesion: 0.14
Nodes (6): CacheDeclaration, CacheCompatibilityValidator, Decision, Expectation, CacheCompatibilityValidatorTest, ServerSyncCoordinatorTest

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.08
Nodes (10): ChunkSnapshotCapture, NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest, Blocks restore staging (+2 more)

### Community 66 - "OneShotStateMixin"
Cohesion: 0.06
Nodes (5): DoorInteraction, OneShotCapture, InteractWithDoorMixin, OneShotStateMixin, OneShotFixture

### Community 67 - "Chunk"
Cohesion: 0.16
Nodes (9): Fixture, Boundary, Chunk, Revision, Summary, Plan, BorderProposal, Sample (+1 more)

### Community 68 - ".project"
Cohesion: 0.19
Nodes (6): BaselineInputFloors, Expectation, Projected, Refused, Result, BaselineInputFloorsTest

### Community 69 - "HandoverCoordinatorTest"
Cohesion: 0.20
Nodes (4): FinalMarker, Installed, Ready, HandoverCoordinatorTest

### Community 70 - ".write"
Cohesion: 0.18
Nodes (6): ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 72 - "CacheMetadata"
Cohesion: 0.13
Nodes (3): CacheMetadata, Header, CacheMetadataTest

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "java.util.function.BooleanSupplier"
Cohesion: 0.12
Nodes (11): ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE, COMMITTING (+3 more)

### Community 75 - ".onInitializeServer"
Cohesion: 0.11
Nodes (5): CoWorldServer, Rejection, RedstoneRuleGate, ServerSyncCoordinator, Session

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.16
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 78 - "BandSummary"
Cohesion: 0.07
Nodes (22): BandSummary, AnswerKind, FLAG, LEVEL, UNKNOWN, Face, DOWN, EAST (+14 more)

### Community 81 - "DeltaProducer"
Cohesion: 0.13
Nodes (5): DeltaProducer, Produced, ResendHistory, CycleResendHistory, Batch

### Community 82 - "java.nio.file.FileVisitResult"
Cohesion: 0.14
Nodes (5): SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>

### Community 84 - "SyncIdentity"
Cohesion: 0.12
Nodes (11): ManifestValidator, Reason, INTACT, MISSING_FILE, NO_RECORD, OTHER_DIRECTORY, UNREADABLE, WRONG_LENGTH (+3 more)

### Community 85 - "Position"
Cohesion: 0.07
Nodes (16): BandSteps, Bands, Position, UnsupportedDependency, Dependency, VanillaConductorRule, Output, DIRECT (+8 more)

### Community 86 - "SnapshotEntityGraph"
Cohesion: 0.17
Nodes (9): SnapshotEntityGraph, Member, Row, Goal, Accessors and mixins, Entities and AI, Goal-class coverage, Persisted vs transient (+1 more)

### Community 88 - "CachePublisher"
Cohesion: 0.10
Nodes (4): CachePublisher, SimpleFileVisitor<>, CachePublisherTest, CacheUsageTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.10
Nodes (16): RemoteChunkApplier, Outcome, APPLIED, FAILED, NOTHING_PENDING, RETIRED, AdmittedDelta, ChunkCatchUp (+8 more)

### Community 91 - "Classified"
Cohesion: 0.06
Nodes (26): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+18 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "SubServerLinkTest"
Cohesion: 0.11
Nodes (3): Hello, SubServerLinkTest, FlushRecorder

### Community 94 - "Snapshot adapter"
Cohesion: 0.07
Nodes (27): NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS, NOT_RESIDENT, WRONG_THREAD, Block entities and pistons, Boundary contract (+19 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.08
Nodes (15): InputApplier, Outcome, APPLIED, RETIRED, TICK_NOT_ADVANCING, InputReplayWindow, CausePage, Offer (+7 more)

### Community 97 - "SyncManifest"
Cohesion: 0.05
Nodes (7): ManifestEntry, RuntimeArtifact, SyncManifest, CacheDeclarationTest, ManifestEntryTest, SyncManifestTest, SyncWireTest

### Community 98 - "Facts"
Cohesion: 0.12
Nodes (3): ResidentOutputCycleFacts, Facts, FixedChunkCycleFactsTest

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.26
Nodes (4): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest

### Community 103 - "Position"
Cohesion: 0.11
Nodes (13): ClaimArbiter, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner, Position (+5 more)

### Community 104 - "ResidentChunkLightBoundary.java"
Cohesion: 0.09
Nodes (8): ChunkLightRestore, Layer, ResidentChunkLightBoundary, Access, View, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 105 - ".acceptSession"
Cohesion: 0.13
Nodes (8): SessionManager, Session, UpdateResult, ACCEPTED, OUT_OF_RANGE, STALE_SEQUENCE, UNKNOWN_SESSION, SessionManagerTest

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 109 - "CanonicalWriter"
Cohesion: 0.06
Nodes (8): BlockCapture, BlockEventCapture, CanonicalNbt, CanonicalWriter, CompoundFrame, Frame, ListFrame, BlockCaptureTest

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 111 - "ChunkSectionRestoreTest"
Cohesion: 0.14
Nodes (5): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, ChunkSectionRestoreTest, HolderOwner<>

### Community 112 - "SnapshotAdapter"
Cohesion: 0.11
Nodes (7): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, SnapshotAdapter

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 115 - "SubServerLifecycle"
Cohesion: 0.12
Nodes (3): SubServerLifecycle, SubServerLifecycleTest, java.io.InputStream

### Community 116 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.06
Nodes (23): OneShotAccess, AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, PiglinAiMixin, RandomStrollMixin (+15 more)

### Community 119 - "ConsolidationScopeProjectionTest"
Cohesion: 0.22
Nodes (3): ConsolidationScopeProjection, HeldMember, ConsolidationScopeProjectionTest

### Community 120 - ".resolve"
Cohesion: 0.12
Nodes (11): EntityGroupMath, Component, Leash, Node, Position, Riding, Topology, CompletedGroup (+3 more)

### Community 121 - ".startHandshake"
Cohesion: 0.15
Nodes (6): JoinOutcome, BOUND, NOT_LIVE, NOT_PAIRED, ClientSettings, HelloSender

### Community 122 - "HandoverCoordinator"
Cohesion: 0.15
Nodes (6): HandoverCoordinator, Inbound, Outbound, PendingAbort, StopEligibility, Unconfirmed

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.09
Nodes (4): EntityCapture, CreeperSwelling, Overlay, EntityCaptureTest

### Community 126 - "CompletedCycles"
Cohesion: 0.08
Nodes (16): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+8 more)

### Community 128 - "CoWorld Handshake"
Cohesion: 0.07
Nodes (27): Accept and Decline behavior, Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered (+19 more)

### Community 129 - "CycleInstallerTest"
Cohesion: 0.11
Nodes (9): Candidate, CycleInstaller, Outcome, FAILED, INSTALLED, NOTHING_READY, REFUSED_INPUT_FLOOR, REFUSED_PAYLOAD (+1 more)

### Community 132 - "LedgerBackedArbitrationTest"
Cohesion: 0.15
Nodes (5): LedgerBackedArbitration, MemberSample, Sample, View, LedgerBackedArbitrationTest

### Community 134 - "SyncAllowance"
Cohesion: 0.10
Nodes (7): CacheEvictor, Result, CacheEvictionFlow, Pass, Settlement, SyncAllowance, CacheEvictorTest

### Community 140 - "CoWorldCommon"
Cohesion: 0.07
Nodes (27): CoWorldCommon, Logging plan, Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Deferred ideas, Disconnect and cache, Joining, Networking and conflicts (+19 more)

### Community 141 - "net.minecraft.world.level.block.Block"
Cohesion: 0.07
Nodes (10): NativeScheduledRandom, NativeScheduledTickBoundary, NativeScheduledTickBoundaryTest, Capture and restore, Exact encoding, Narrow native routing, Partition model, `random` compound (+2 more)

### Community 144 - "ChunkHashComparerTest"
Cohesion: 0.11
Nodes (12): ResidentChunkDeltaInstall, ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP (+4 more)

### Community 145 - "map"
Cohesion: 0.05
Nodes (13): Boundary, Frontier, History, InstalledScope, FixedChunkCycleEnvelope, FixedChunkCycleFacts, Result, ScopeState (+5 more)

### Community 146 - "ClientSubServerHost"
Cohesion: 0.12
Nodes (9): ClientSubServerHost, ProcessFactory, LinkFactory, Log, Plan, SubServerTpsMeter, Sample, ClientSubServerHostTest (+1 more)

### Community 147 - "org.junit.jupiter.api.Test"
Cohesion: 0.05
Nodes (8): ResendHistoryTest, SubServerTpsMeterTest, CycleResendHistoryTest, ProtocolVersionTest, BandTokensTest, CacheUseIndexTest, ChunkCatchUpSessionTest, ExecutionSourceTest

### Community 149 - "PublishedLightGate"
Cohesion: 0.15
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 150 - "ConsolidationSourcePlannerTest"
Cohesion: 0.21
Nodes (6): ReservationStatus, ACTIVE, CANCELING, EXPIRED_PENDING_RETIREMENT, UnitSources, ConsolidationSourcePlannerTest

### Community 163 - ".accepts"
Cohesion: 0.08
Nodes (6): FinalState, Offer, OwnerRef, Check, CoWorldPacketsValidationTest, HandoverPacketsTest

### Community 164 - "CycleEnvelopeCodec"
Cohesion: 0.16
Nodes (5): Group, Target, CycleEnvelopeCodec, Envelope, Limits

### Community 165 - "VanillaPistonMoveRuleTest"
Cohesion: 0.10
Nodes (9): Footprint, Move, Deferral, DeferralOutcome, DEFER, PROCEED, UNRESOLVED, VanillaPistonMoveFootprintTest (+1 more)

### Community 166 - ".view"
Cohesion: 0.22
Nodes (3): ArbitrationRoundReservations, Round, ArbitrationRoundReservationsTest

### Community 167 - "Stage"
Cohesion: 0.14
Nodes (13): ClientSubServerLane, Planner, Stage, ACTIVE, CLOSED, FAILED, HAND_BACK_SHUTDOWN, HANDOVER (+5 more)

### Community 182 - ".preflight"
Cohesion: 0.17
Nodes (8): NativePistonProposalAdapter, Proposal, ResidentPositionCoverage, Candidate, Proof, VanillaPistonMoveFootprint, Refused, Result

### Community 201 - "CacheDirectoryManager"
Cohesion: 0.12
Nodes (3): CacheDirectoryManager, Pin, CacheDirectoryManagerTest

### Community 203 - "PingMonitor"
Cohesion: 0.13
Nodes (4): PingMonitor, HandBackRequest, SustainedPingCounter, SustainedPingCounterTest

### Community 204 - "SyncAdmission"
Cohesion: 0.08
Nodes (9): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+1 more)

### Community 205 - "SnapshotEnvelopeBatch"
Cohesion: 0.10
Nodes (10): ChestInventoryRestore, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow, TickRows (+2 more)

### Community 206 - "AdapterAccessorTest"
Cohesion: 0.11
Nodes (4): MethodAccessor, Mismatch, AdapterAccessorTest, Fixture

### Community 207 - "SubServerProcess"
Cohesion: 0.08
Nodes (8): SubServerProcess, Launcher, Limits, Waiter, SubServerLauncherTest, ChildMain, SubServerProcessTest, GatedStream

### Community 208 - "LiveClaimFacts"
Cohesion: 0.08
Nodes (7): LiveClaimFacts.Standing, LiveClaimFacts, Standing, SessionReadiness, LiveClaimFactsTest, Standing, Standing

### Community 212 - "CacheUseIndex"
Cohesion: 0.17
Nodes (4): CacheUseIndex, AtomicMove, SpaceProbe, State

### Community 215 - "ClientNetworkBridge"
Cohesion: 0.19
Nodes (3): ClientNetworkBridge, SubServerHandoverRelay, Link

### Community 254 - "Chunk"
Cohesion: 0.17
Nodes (6): BaselineFence, Chunk, InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest

### Community 256 - "InputWatermark"
Cohesion: 0.11
Nodes (7): InputDelivery, Snapshot, InputScope, InputSequencer, Action, InputWatermark, OutsideInputsTest

### Community 268 - "OwnershipSessions"
Cohesion: 0.16
Nodes (5): Peer, HandoverPeers, OwnershipSessions, HandoverPeersTest, OwnershipSessionsTest

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 283 - "Fact"
Cohesion: 0.04
Nodes (14): Answer, Flag, Unknown, Fact, BandFactSource, PlannedFact, UnreadableFacts, BandSummaryCodec (+6 more)

### Community 284 - "FixedChunkCycleRetentionTest"
Cohesion: 0.20
Nodes (3): FixedChunkCycleRetention, Result, FixedChunkCycleRetentionTest

### Community 286 - "HeartbeatEmitterTest"
Cohesion: 0.29
Nodes (3): HeartbeatEmitter, Emitted, HeartbeatEmitterTest

### Community 288 - "Refusal"
Cohesion: 0.20
Nodes (10): Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET, MISSING_EXPECTATION, MISSING_WATERMARK, REUSED_TARGET (+2 more)

### Community 289 - "Claimant"
Cohesion: 0.15
Nodes (6): ClaimRoundGameTest, FixedFacts, SnapshotCaptureGameTest, Claimant, Facts, FakeFacts

### Community 291 - "Boundary"
Cohesion: 0.09
Nodes (5): Boundary, Scope, ChunkCatchUpSession, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 294 - "ClaimRoundsTest"
Cohesion: 0.30
Nodes (4): ClaimRounds, Seed, Won, ClaimRoundsTest

### Community 307 - "CacheEvictionOrder"
Cohesion: 0.33
Nodes (3): CacheEvictionOrder, Ranked, UseReader

### Community 309 - ".stage"
Cohesion: 0.34
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 312 - "CompositeBehaviorMixin.java"
Cohesion: 0.13
Nodes (5): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, ConnectionSendMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 313 - "assertequals"
Cohesion: 0.05
Nodes (7): CanonicalChunkHasher, Phase, ACTIVE, COMPLETE, GRACE, RECOVERY, RETURNING

### Community 341 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Execution-file admission, Handshake, Ping and deadlines, Purpose, Required client, Session state

### Community 345 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.03
Nodes (83): TransferUnit, Proposal, Plan, ChunkOwnership, ConsolidationAttempts, CancelEvidence, Disarmed, Resumed (+75 more)

### Community 349 - "ResultBroadcasterTest"
Cohesion: 0.41
Nodes (4): ResultBroadcaster, Plan, Subscriber, ResultBroadcasterTest

### Community 351 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.08
Nodes (10): NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkBlockRestore, ResidentChunkSnapshotInstall, ExpectedBaseline, ResidentChunkSourceTrack (+2 more)

### Community 353 - ".debug"
Cohesion: 0.07
Nodes (15): ModStateVerdict, COMPATIBLE, UNVERIFIED, VETOED, HandshakeHandler, State, ACCEPTED, NORMAL_PLAY (+7 more)

### Community 355 - "Testing"
Cohesion: 0.67
Nodes (3): How a test looks, In-game tests, Testing

### Community 356 - "Future ideas"
Cohesion: 0.50
Nodes (4): Cheat detection, Direct client-to-client connection, Future ideas, Half server

### Community 358 - "Query"
Cohesion: 0.29
Nodes (5): Query, CONDUCTOR, DIRECT_SIGNAL, SIGNAL, SUPPORT

### Community 362 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 375 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 379 - "Border-only connection detection"
Cohesion: 0.11
Nodes (19): Band facts, Band state tokens in 26.3, Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Claim rounds over the topology, Conductor status in 26.3, Dependency-rule requirements (+11 more)

### Community 382 - ".replaceAtPausedTickTail"
Cohesion: 0.11
Nodes (7): ChunkTerrainRestore, Staged, ResidentChunkMetadataRestore, MapRows, ChunkTerrainRestoreTest, ResidentChunkMetadataRestoreTest, `extra` chunk metadata

### Community 383 - "State"
Cohesion: 0.40
Nodes (5): State, LAUNCHING, NEW, STARTED, STOPPED

### Community 384 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 386 - "SubServerTransport"
Cohesion: 0.12
Nodes (3): SubServerTransport, SubServerTransportSocketTest, SubServerTransportTest

### Community 388 - "Reason"
Cohesion: 0.18
Nodes (11): Reason, MATCH, NO_CACHE, OTHER_CACHE_FORMAT, OTHER_CONTENT, OTHER_COWORLD_VERSION, OTHER_HASH_FORMAT, OTHER_MINECRAFT_VERSION (+3 more)

### Community 390 - "Initial sync"
Cohesion: 0.20
Nodes (10): Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync, Mod-state policy, Mods, config, runtime and world scope, Order, Purpose (+2 more)

### Community 391 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 404 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, PREPARING, READY, STOP_REQUESTED, STOPPED

### Community 412 - "State"
Cohesion: 0.33
Nodes (6): State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

## Knowledge Gaps
- **195 isolated node(s):** `BOUND`, `NOT_PAIRED`, `NOT_LIVE`, `INTACT`, `NO_RECORD` (+190 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 1122 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **243 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `net.minecraft.network.protocol.common.custom.CustomPacketPayload`, `list`, `Offer`, `TopologyChangeDecisionTest`, `net.minecraft.network.FriendlyByteBuf`, `Assignment`, `Attempt`, `HandBackTrackerTest`, `Chunk`, `HandoverCoordinatorTest`, `ConsolidationReadinessTest`, `arraylist`, `SnapshotEntityGraph`, `Classified`, `Snapshot adapter`, `Position`, `ConsolidationScopeProjectionTest`, `AdapterManifestTest`, `LedgerBackedArbitrationTest`, `HandoverRelayTest`, `map`, `ConsolidationSourcePlannerTest`, `.accepts`, `VanillaPistonMoveRuleTest`, `.view`, `SnapshotEnvelopeBatch`, `LiveClaimFacts`, `Claimant`, `ClaimRoundsTest`, `SnapshotEntityGraphTest`, `SourceHandoverFenceTest`, `assertequals`, `ConsolidationCornerReservationCompositionTest`, `net.minecraft.world.level.chunk.LevelChunk`, `ConsolidationStopProposalTest`, `objects`?**
  _High betweenness centrality (0.027) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `BOUND`, `NOT_PAIRED`, `NOT_LIVE` to the rest of the system?**
  _195 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ResidentBorderBandCaptureTest` be split into smaller, more focused modules?**
  _Cohesion score 0.12653061224489795 - nodes in this community are weakly interconnected._
- **Why does `ChunkCatchUpSession` connect `Boundary` to `ResidentChunkDeltaBindingTest.java`, `ResidentChunkDeltaBindingTest`, `ChunkDeltaReceiver`, `map`, `net.minecraft.world.level.chunk.LevelChunk`, `State`, `objects`?**
  _High betweenness centrality (0.020) - this node is a cross-community bridge._
- **Are the 3 inferred relationships involving `Position` (e.g. with `.pack()` and `.unpack()`) actually correct?**
  _`Position` has 3 INFERRED edges - model-reasoned connections that need verification._
- **Should `RngCaptureTest` be split into smaller, more focused modules?**
  _Cohesion score 0.13949579831932774 - nodes in this community are weakly interconnected._