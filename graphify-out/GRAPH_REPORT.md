# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 457 files · ~299,053 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 8110 nodes · 31289 edges · 367 communities (163 shown, 204 thin omitted)
- Extraction: 91% EXTRACTED · 9% INFERRED · 0% AMBIGUOUS · INFERRED: 2965 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `d0a1eaa8`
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
- Fact
- SyncIdentity
- Ownership handover
- BrainCaptureTest
- TransferUnit
- Decline
- CoWorld
- VanillaConductorRuleTest
- VanillaQuasiConnectivityRuleTest
- TopologyChangeDecisionTest
- .revisionId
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
- net.minecraft.core.BlockPos
- VanillaDirectedSignalRuleTest
- BandFactsTest
- CoWorldPackets
- net.minecraft.nbt.Tag
- .register
- DependencyRuleRegistry
- .around
- ResidentChunkDeltaBindingTest
- CacheMetadata
- VanillaRepeaterComparatorRuleTest
- Attempt
- .loadOrCreate
- CacheDeclaration
- HandBackTrackerTest
- ScheduledTickCapture
- SyncFilePart
- ExtraCapture
- .project
- HandoverCoordinatorTest
- .write
- CycleInstallerTest
- ManifestValidatorTest
- with
- SyncAttempt
- ServerSyncCoordinator
- CacheEvictionGuardTest
- .unsupported
- BorderTopologyTest
- ResidentPositionCoverage.java
- .reason
- Boundary
- .committedBytes
- .prepare
- net.minecraft.network.protocol.common.custom.CustomPacketPayload
- Position
- org.junit.jupiter.api.Test
- ManifestEntry
- CachePublisher
- CycleEnvelopeCodecTest
- ChunkDeltaReceiver
- ModStateVetoEvidenceTest
- release.yml
- SubServerLinkTest
- Snapshot adapter
- AdmittedDeltaTest
- InputReplayWindow
- SyncManifest
- CompletedCycles
- CoWorld release App rollout
- BackgroundSyncQueueTest
- VanillaNeighborNotificationRuleTest
- ResidentChunkLightBoundary.java
- .acceptSession
- plan
- stage
- Limits
- ResidentOutputCycleFactsTest
- Bugs
- CachePins
- ClientSyncBridge
- CacheEvictionFlowTest
- VillagerBehaviorCapture
- SubServerLifecycle
- AdmittedDelta
- BlockEventCapture
- ConsolidationScopeProjectionTest
- .resolve
- State
- HandoverCoordinator
- Hosted release App pilot proposal, not started
- SensingCapture.java
- net.minecraft.nbt.CompoundTag
- Boundary
- CanonicalWriter
- CoWorld Handshake
- java.util.function.BooleanSupplier
- AdapterManifestTest
- .field
- BandTokensTest
- .create
- .replaceAtPausedTickTail
- Border-only connection detection
- RedstoneSetGraphTest
- ClientSettings
- FixedChunkCycleRetentionTest
- CoWorldCommon.java
- Partitions
- MultiBorderPreviewTest
- .of
- SyncSendLedger
- .view
- FieldAccessor
- .writeValue
- NativeScheduledRandomMixin.java
- ConsolidationSourcePlannerTest
- Reader
- .rejects
- ChunkHashComparerTest
- VanillaPistonMoveRuleTest
- SnapshotEntityGraphTest
- Technical Plan (Architecture)
- SubServerAgent
- CacheEvictionFlow
- InputScope
- TokenBucketTest
- CacheDirectoryManager
- SubServerTransport
- ConsolidationCornerReservationCompositionTest
- AdapterAccessorTest
- CompositeBehaviorMixin.java
- ChunkCatchUpSession
- .requireFullHeightmaps
- HandshakeHandler
- .fail
- FixedChunkCycleEnvelopeTest
- HandBackTrackerTest.java
- PathCapture
- CoWorldLog
- list
- VanillaDustRuleTest
- RngCaptureTest
- ChunkCatchUpTest.java
- UnknownRandomSource
- State
- Chunk
- CanonicalNbtTest
- InputWatermark
- OwnedChunkTickets
- .read
- net.minecraft.world.entity.LivingEntity
- OneShotFixture
- EntityOwnershipTrackerTest.java
- env
- RngCapture
- DeltaProducerTest
- CycleResendHistory
- NavigationCapture
- Refusal
- .loadManifest
- VanillaObserverRearNotificationRuleTest
- Partition
- .tick
- check
- .receiveHello
- .receiveSimulationDistance
- StateResolver
- net.minecraft.world.level.ChunkPos
- FakeChild
- Stage
- Raw
- InputApplierTest
- Kind
- ExecutionSource
- CycleResendAdmissionTest
- SubServerProcess
- PingProber
- Phase
- SustainedPingCounterTest
- DeltaProducer
- net.minecraft.nbt.ListTag
- VanillaObserverRuleTest
- land
- Output
- .rejection
- org.junit.jupiter.api.BeforeAll
- VanillaBandFactsTest
- ResultBroadcasterTest
- SnapshotEntityGraph
- ResendHistoryTest
- CanonicalReader
- net.minecraft.world.level.chunk.LevelChunk
- Future ideas
- State
- RemoteChunkApplierTest
- UpdateResult
- Redstone
- ChildMain

## God Nodes (most connected - your core abstractions)
1. `Position` - 204 edges
2. `TransferUnit` - 202 edges
3. `OwnershipLedger` - 136 edges
4. `ManifestEntry` - 119 edges
5. `CanonicalWriter` - 113 edges
6. `SyncManifest` - 112 edges
7. `Boundary` - 109 edges
8. `Chunk` - 108 edges
9. `History` - 98 edges
10. `SyncIdentity` - 88 edges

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

## Communities (367 total, 204 thin omitted)

### Community 0 - "ResidentBorderBandCaptureTest"
Cohesion: 0.08
Nodes (9): BlockEntityShape, BandFactSource, PlannedFact, ResidentBorderBandCapture, Request, ResidentBorderBandCaptureTest, BandFactSource, BandFactSource (+1 more)

### Community 1 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.07
Nodes (20): OneShotAccess, AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithDoorMixin, InteractWithMixin, PiglinAiMixin (+12 more)

### Community 2 - "coremodel.md"
Cohesion: 0.33
Nodes (3): How a test looks, Testing, CoWorld

### Community 4 - "net.minecraft.network.FriendlyByteBuf"
Cohesion: 0.09
Nodes (7): HandoverPackets, Boundary, FinalState, Frontier, OwnerRef, Stop, SimulationDistanceUpdate

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.09
Nodes (5): BlockEntityCapture, PistonState, ChunkBlockEntityRestore, BlockEntityCaptureTest, ChunkBlockEntityRestoreTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "Facts"
Cohesion: 0.10
Nodes (9): FixedChunkCycleEnvelope, FixedChunkCycleFacts, Result, ScopeState, CHANGING, FIXED_ACTIVE, PAUSED, Facts (+1 more)

### Community 9 - "Single implementation list"
Cohesion: 0.09
Nodes (22): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+14 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Start conditions, Sub-server process, TPS guard

### Community 11 - "ResidentChunkDeltaBindingTest.java"
Cohesion: 0.12
Nodes (13): SlotState, ANDESITE, STONE, Kind, ALREADY_APPLIED, ALREADY_BUFFERED, BLOCKED, BUFFERED (+5 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.25
Nodes (8): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Deferred ideas, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - "CacheUseIndex"
Cohesion: 0.10
Nodes (7): CacheEvictionOrder, Ranked, UseReader, CacheUseIndex, AtomicMove, SpaceProbe, State

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.11
Nodes (7): InputSnapshotCodec, Limits, ValueCodec, InputSnapshotCodecTest, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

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
Cohesion: 0.20
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

### Community 20 - "CycleEnvelopeCodec"
Cohesion: 0.11
Nodes (8): Candidate, Change, Header, Pending, Target, CycleEnvelopeCodec, Envelope, Limits

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Fact"
Cohesion: 0.07
Nodes (15): Face, DOWN, EAST, NORTH, SOUTH, UP, WEST, Fact (+7 more)

### Community 23 - "SyncIdentity"
Cohesion: 0.04
Nodes (12): CoWorldDefaults, ProtocolVersion, SyncPackets, SyncAdmissionResult, SyncCacheStatus, ModSetIdentity, SimpleFileVisitor<>, ExecutionRoot (+4 more)

### Community 24 - "Ownership handover"
Cohesion: 0.22
Nodes (9): Complete-state scope, Messages, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer (+1 more)

### Community 25 - "BrainCaptureTest"
Cohesion: 0.09
Nodes (6): Prepared, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "TransferUnit"
Cohesion: 0.04
Nodes (53): TransferUnit, ConsolidationAttempts, CancelEvidence, Disarmed, Resumed, Suppressed, Cancellation, CommitPlan (+45 more)

### Community 27 - "Decline"
Cohesion: 0.13
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - "VanillaConductorRuleTest"
Cohesion: 0.08
Nodes (4): Answer, Flag, Unknown, VanillaConductorRuleTest

### Community 34 - "TopologyChangeDecisionTest"
Cohesion: 0.17
Nodes (8): Outcome, CLASSIFIED, INCOMPLETE_SAMPLE, RESERVED, STALE_SAMPLE, UNRESOLVED_TOPOLOGY, Result, TopologyChangeDecisionTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 39 - "WorldBootstrapStagingTest"
Cohesion: 0.09
Nodes (6): WorldBootstrapStaging, AfterManifest, SaveGeneration, SimpleFileVisitor<>, WorldManifest, WorldBootstrapStagingTest

### Community 40 - "LedgerBackedArbitrationTest"
Cohesion: 0.07
Nodes (18): ClaimArbiter, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner, Position (+10 more)

### Community 41 - "Assignment"
Cohesion: 0.07
Nodes (12): CrossingPredictor, Assignment, OwnerLookup, Position, PlayerAuthorityTracker, StandbyChange, TickCompletion, TickStart (+4 more)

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
Cohesion: 0.13
Nodes (4): ChestInventoryRestore, Level, ChestInventoryRestoreTest, Block entities: canonical data hygiene

### Community 51 - "VanillaDirectedSignalRuleTest"
Cohesion: 0.06
Nodes (4): CoWorldConfig, CoWorldConfigTest, Setting, VanillaDirectedSignalRuleTest

### Community 53 - "CoWorldPackets"
Cohesion: 0.09
Nodes (10): CoWorldPackets, Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose (+2 more)

### Community 54 - "net.minecraft.nbt.Tag"
Cohesion: 0.08
Nodes (7): BrainCapture, LiveMemories, EntityMemoryCapture, Binding, MovementBehaviorCapture, VisibilityMemoryCapture, VisibilityMemoryCaptureTest

### Community 55 - ".register"
Cohesion: 0.25
Nodes (3): ClientNetworkBridge, SimulationDistanceSender, SimulationDistanceSenderTest

### Community 56 - "DependencyRuleRegistry"
Cohesion: 0.05
Nodes (25): BandTokens, LinkedHashMap<>, DependencyRuleRegistry, Family, CONDUCTORS, DUST, MODS_NONLOCAL, PISTONS_MOVING_BLOCKS (+17 more)

### Community 57 - ".around"
Cohesion: 0.16
Nodes (3): TpsGuard, TpsGuardTest, ActiveCacheAreaTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.20
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "CacheMetadata"
Cohesion: 0.13
Nodes (3): CacheMetadata, Header, CacheMetadataTest

### Community 61 - "Attempt"
Cohesion: 0.05
Nodes (24): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+16 more)

### Community 63 - "CacheDeclaration"
Cohesion: 0.10
Nodes (17): CacheDeclaration, CacheCompatibilityValidator, Decision, Expectation, Reason, MATCH, NO_CACHE, OTHER_CACHE_FORMAT (+9 more)

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.09
Nodes (6): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 66 - "SyncFilePart"
Cohesion: 0.14
Nodes (3): SyncFilePart, ClientSyncReceiver, ClientSyncReceiverTest

### Community 67 - "ExtraCapture"
Cohesion: 0.11
Nodes (5): ExtraCapture, ResidentChunkBiomeRestore, Change, ExtraCaptureTest, HolderOwner<>

### Community 69 - "HandoverCoordinatorTest"
Cohesion: 0.21
Nodes (4): FinalMarker, Installed, Ready, HandoverCoordinatorTest

### Community 70 - ".write"
Cohesion: 0.17
Nodes (6): ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 71 - "CycleInstallerTest"
Cohesion: 0.12
Nodes (8): CycleInstaller, Outcome, FAILED, INSTALLED, NOTHING_READY, REFUSED_INPUT_FLOOR, REFUSED_PAYLOAD, CycleInstallerTest

### Community 72 - "ManifestValidatorTest"
Cohesion: 0.12
Nodes (10): ManifestValidator, Reason, INTACT, MISSING_FILE, NO_RECORD, OTHER_DIRECTORY, UNREADABLE, WRONG_LENGTH (+2 more)

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.12
Nodes (10): Pin, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE, COMMITTING, RETIRED (+2 more)

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.14
Nodes (3): CoWorldServer, ServerSyncCoordinator, Session

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.17
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 77 - ".unsupported"
Cohesion: 0.14
Nodes (3): WorldRoot, WorldRoots, WorldRootsTest

### Community 78 - "BorderTopologyTest"
Cohesion: 0.24
Nodes (4): BorderTopology, Band, DimensionStore, BorderTopologyTest

### Community 79 - "ResidentPositionCoverage.java"
Cohesion: 0.13
Nodes (8): NativePistonProposalAdapter, Proposal, ResidentPositionCoverage, Candidate, Proof, VanillaPistonMoveFootprint, Refused, Result

### Community 80 - ".reason"
Cohesion: 0.15
Nodes (3): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest

### Community 81 - "Boundary"
Cohesion: 0.09
Nodes (19): BorderBandIndex, Boundary, Chunk, Detection, Revision, Status, MISSING, STALE (+11 more)

### Community 82 - ".committedBytes"
Cohesion: 0.13
Nodes (4): CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsageTest

### Community 84 - "net.minecraft.network.protocol.common.custom.CustomPacketPayload"
Cohesion: 0.19
Nodes (4): Abort, AbortApplied, Commit, Offer

### Community 85 - "Position"
Cohesion: 0.06
Nodes (19): BandSteps, Bands, Position, UnsupportedDependency, Dependency, Node, VanillaConductorRule, Output (+11 more)

### Community 86 - "org.junit.jupiter.api.Test"
Cohesion: 0.05
Nodes (7): CycleResendHistoryTest, CanonicalWriterTest, NativeScheduledTickBoundaryTest, SimulationDistanceUpdateTest, CacheUseIndexTest, ChunkCatchUpSessionTest, SyncAdmissionTest

### Community 87 - "ManifestEntry"
Cohesion: 0.09
Nodes (3): ManifestEntry, CacheDeclarationTest, ManifestEntryTest

### Community 88 - "CachePublisher"
Cohesion: 0.14
Nodes (3): CachePublisher, SimpleFileVisitor<>, CachePublisherTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.18
Nodes (9): RemoteChunkApplier, Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt (+1 more)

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
Cohesion: 0.06
Nodes (34): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Capture and restore, Encoding and restore, Entities and AI, Exact encoding (+26 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.15
Nodes (10): InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY, RETIRED (+2 more)

### Community 97 - "SyncManifest"
Cohesion: 0.09
Nodes (3): RuntimeArtifact, SyncManifest, SyncManifestTest

### Community 98 - "CompletedCycles"
Cohesion: 0.07
Nodes (17): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+9 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 104 - "ResidentChunkLightBoundary.java"
Cohesion: 0.09
Nodes (9): ChunkLightRestore, Layer, ResidentChunkLightBoundary, Access, View, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter (+1 more)

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - "Limits"
Cohesion: 0.10
Nodes (4): Limits, ResidentChunkSourceTrack, Started, CanonicalReaderTest

### Community 109 - "ResidentOutputCycleFactsTest"
Cohesion: 0.06
Nodes (13): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+5 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 111 - "CachePins"
Cohesion: 0.16
Nodes (5): CachePins, ExecutionFileInspection, Details, CacheEvictionOrderTest, CachePinsTest

### Community 112 - "ClientSyncBridge"
Cohesion: 0.11
Nodes (6): ClientSyncBridge, Offer, Play, Retention, ClientSyncBridgeTest, Link

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.15
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 115 - "SubServerLifecycle"
Cohesion: 0.11
Nodes (6): SubServerLifecycle, LinkFactory, SubServerTpsMeter, Sample, SubServerLifecycleTest, java.io.InputStream

### Community 116 - "AdmittedDelta"
Cohesion: 0.12
Nodes (12): Outcome, APPLIED, FAILED, NOTHING_PENDING, RETIRED, AdmittedDelta, State, ACKNOWLEDGED (+4 more)

### Community 119 - "ConsolidationScopeProjectionTest"
Cohesion: 0.22
Nodes (3): Scope, ConsolidationScopeProjection, ConsolidationScopeProjectionTest

### Community 120 - ".resolve"
Cohesion: 0.11
Nodes (13): EntityGroupMath, Component, Leash, Node, Position, Riding, Topology, EntityOwnershipTracker (+5 more)

### Community 121 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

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
Cohesion: 0.11
Nodes (4): Boundary, Scope, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 127 - "CanonicalWriter"
Cohesion: 0.06
Nodes (7): BlockCapture, CanonicalNbt, CanonicalWriter, CompoundFrame, Frame, ListFrame, BlockCaptureTest

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - "java.util.function.BooleanSupplier"
Cohesion: 0.12
Nodes (3): TriggerGateAccess, OneShotStateMixin, SetClosestHomeAsWalkTargetMixin

### Community 131 - ".field"
Cohesion: 0.09
Nodes (4): GoalCoverage, GoalField, Timing, GoalCoverageTest

### Community 134 - ".create"
Cohesion: 0.18
Nodes (3): CacheEvictor, Result, CacheEvictorTest

### Community 135 - ".replaceAtPausedTickTail"
Cohesion: 0.24
Nodes (3): ResidentChunkMetadataRestore, MapRows, ResidentChunkMetadataRestoreTest

### Community 136 - "Border-only connection detection"
Cohesion: 0.13
Nodes (15): VanillaDustRule, Band facts, Band state tokens in 26.3, Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Conductor status in 26.3, Dependency-rule requirements (+7 more)

### Community 138 - "ClientSettings"
Cohesion: 0.17
Nodes (3): ClientSettings, HelloSender, ClientSettingsTest

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.19
Nodes (3): FixedChunkCycleRetention, Result, FixedChunkCycleRetentionTest

### Community 140 - "CoWorldCommon.java"
Cohesion: 0.08
Nodes (21): CoWorldClientClient, CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server ownership tests (+13 more)

### Community 141 - "Partitions"
Cohesion: 0.12
Nodes (5): NativeScheduledRandom, Access, Claim, Partitions, NativeScheduledRandomTest

### Community 144 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 145 - ".view"
Cohesion: 0.22
Nodes (4): ArbitrationRoundReservations, Round, Claimant, ArbitrationRoundReservationsTest

### Community 149 - "NativeScheduledRandomMixin.java"
Cohesion: 0.10
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, NativeScheduledRandomMixin

### Community 163 - ".rejects"
Cohesion: 0.06
Nodes (4): Check, CoWorldPacketsValidationTest, HandoverPacketsTest, SyncWireTest

### Community 164 - "ChunkHashComparerTest"
Cohesion: 0.11
Nodes (12): CanonicalChunkHasher, ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP (+4 more)

### Community 165 - "VanillaPistonMoveRuleTest"
Cohesion: 0.07
Nodes (10): Footprint, Move, Deferral, DeferralOutcome, DEFER, PROCEED, UNRESOLVED, NativePistonProposalAdapterTest (+2 more)

### Community 167 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 181 - "CacheEvictionFlow"
Cohesion: 0.18
Nodes (4): CacheEvictionFlow, Pass, Settlement, CacheEvictionInventory

### Community 182 - "InputScope"
Cohesion: 0.18
Nodes (5): InputDelivery, InputScope, InputSequencer, Action, Decoded

### Community 204 - "SubServerTransport"
Cohesion: 0.13
Nodes (3): SubServerTransport, SubServerTransportSocketTest, SubServerTransportTest

### Community 206 - "AdapterAccessorTest"
Cohesion: 0.10
Nodes (5): AdapterAccessor, MethodAccessor, Mismatch, AdapterAccessorTest, Fixture

### Community 207 - "CompositeBehaviorMixin.java"
Cohesion: 0.12
Nodes (5): CompositeBehaviorAccess, CompositeBehaviorMixin, ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 208 - "ChunkCatchUpSession"
Cohesion: 0.14
Nodes (5): ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 209 - ".requireFullHeightmaps"
Cohesion: 0.24
Nodes (3): ChunkTerrainRestore, Staged, ChunkTerrainRestoreTest

### Community 210 - "HandshakeHandler"
Cohesion: 0.12
Nodes (3): HandshakeHandler, PingMonitor, HandBackRequest

### Community 211 - ".fail"
Cohesion: 0.09
Nodes (3): PublishedLightGateTest, BorderBandIndexTest, ResidentPositionCoverageTest

### Community 213 - "HandBackTrackerTest.java"
Cohesion: 0.25
Nodes (6): Phase, ACTIVE, COMPLETE, GRACE, RECOVERY, RETURNING

### Community 215 - "CoWorldLog"
Cohesion: 0.11
Nodes (4): CoWorldLog, CoWorldLog, CoWorldLog, CoWorldLogTest

### Community 217 - "list"
Cohesion: 0.04
Nodes (15): Boundary, ResidentChunkDeltaInstall, ChunkCatchUp, Proposal, ConsolidationReservations, HELD, RESOLVED, ConsolidationSourcePlanner (+7 more)

### Community 243 - "ChunkCatchUpTest.java"
Cohesion: 0.29
Nodes (6): Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT, WRONG_SCOPE

### Community 254 - "Chunk"
Cohesion: 0.20
Nodes (6): Chunk, InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest, ValueCodec<Chunk>

### Community 278 - "OneShotFixture"
Cohesion: 0.08
Nodes (3): DoorInteraction, OneShotCapture, OneShotFixture

### Community 280 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 284 - "CycleResendHistory"
Cohesion: 0.23
Nodes (3): ResendHistory, CycleResendHistory, Batch

### Community 288 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 289 - ".loadManifest"
Cohesion: 0.10
Nodes (7): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, SnapshotAdapter

### Community 302 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 306 - "StateResolver"
Cohesion: 0.14
Nodes (4): VanillaObserverRearNotificationRule, VanillaObserverRule, StateResolver, BandFactCanaryTest

### Community 307 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.06
Nodes (20): History, Frontier, ConsolidationReadiness, HistoryBoundary, Observation, PreparedRoster, Receipt, ConsolidationHold (+12 more)

### Community 309 - "Stage"
Cohesion: 0.22
Nodes (9): Stage, ACTIVE, CLOSED, FAILED, HAND_BACK_SHUTDOWN, HANDOVER, NEGOTIATION, STARTUP_WITHOUT_OWNERSHIP (+1 more)

### Community 311 - "InputApplierTest"
Cohesion: 0.13
Nodes (6): InputApplier, Outcome, APPLIED, RETIRED, TICK_NOT_ADVANCING, InputApplierTest

### Community 312 - "Kind"
Cohesion: 0.33
Nodes (6): Kind, MOVEMENT, POTENTIAL_QC, SIGNAL, STRUCTURAL, UPDATE

### Community 313 - "ExecutionSource"
Cohesion: 0.15
Nodes (3): ExecutionSource, FrozenExecutionSource, PartSource

### Community 323 - "SubServerProcess"
Cohesion: 0.08
Nodes (10): SubServerLauncher, SubServerProcess, Launcher, Limits, Log, Waiter, Plan, SubServerLauncherTest (+2 more)

### Community 324 - "PingProber"
Cohesion: 0.26
Nodes (3): PingProber, Echo, Pending

### Community 325 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 335 - "DeltaProducer"
Cohesion: 0.15
Nodes (5): DeltaProducer, Produced, HeartbeatEmitter, Emitted, HeartbeatEmitterTest

### Community 336 - "net.minecraft.nbt.ListTag"
Cohesion: 0.08
Nodes (8): BlockSnapshotRestore, ChunkHeightmapRestore, Layer, ChunkSectionRestore, SelectedBlockEntityRow, BlockSnapshotRestoreTest, ChunkHeightmapRestoreTest, ChunkSectionRestoreTest

### Community 340 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 341 - "Output"
Cohesion: 0.50
Nodes (4): Output, ACROSS, NONE, UNMODELLED

### Community 344 - ".rejection"
Cohesion: 0.24
Nodes (3): Rejection, RequiredClient, RequiredClientTest

### Community 345 - "org.junit.jupiter.api.BeforeAll"
Cohesion: 0.05
Nodes (6): BandFacts, Query, CONDUCTOR, DIRECT_SIGNAL, SIGNAL, SUPPORT

### Community 349 - "ResultBroadcasterTest"
Cohesion: 0.41
Nodes (4): ResultBroadcaster, Plan, Subscriber, ResultBroadcasterTest

### Community 351 - "SnapshotEntityGraph"
Cohesion: 0.18
Nodes (5): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row, SnapshotArmorStandRestoreTest

### Community 355 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.05
Nodes (24): ChunkSnapshotCapture, NativeScheduledTickBoundary, NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkBlockRestore, ResidentChunkSnapshotInstall (+16 more)

### Community 356 - "Future ideas"
Cohesion: 0.50
Nodes (4): Cheat detection, Direct client-to-client connection, Future ideas, Half server

### Community 358 - "State"
Cohesion: 0.40
Nodes (5): State, LAUNCHING, NEW, STARTED, STOPPED

### Community 377 - "UpdateResult"
Cohesion: 0.40
Nodes (5): UpdateResult, ACCEPTED, OUT_OF_RANGE, STALE_SEQUENCE, UNKNOWN_SESSION

### Community 380 - "Redstone"
Cohesion: 0.50
Nodes (4): Purpose, Redstone, Topology changes and moving machines, Whole-set ownership

## Knowledge Gaps
- **176 isolated node(s):** `INTACT`, `NO_RECORD`, `UNREADABLE`, `OTHER_DIRECTORY`, `MISSING_FILE` (+171 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 1028 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **204 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `TransferUnit` to `net.minecraft.network.FriendlyByteBuf`, `SyncIdentity`, `TopologyChangeDecisionTest`, `HandoverWireTest`, `LedgerBackedArbitrationTest`, `Assignment`, `Attempt`, `HandBackTrackerTest`, `HandoverCoordinatorTest`, `Boundary`, `net.minecraft.network.protocol.common.custom.CustomPacketPayload`, `ModStateVetoEvidenceTest`, `Snapshot adapter`, `ConsolidationScopeProjectionTest`, `AdapterManifestTest`, `.view`, `ConsolidationSourcePlannerTest`, `.rejects`, `VanillaPistonMoveRuleTest`, `SnapshotEntityGraphTest`, `ConsolidationCornerReservationCompositionTest`, `HandBackTrackerTest.java`, `list`, `net.minecraft.world.level.ChunkPos`, `SnapshotEntityGraph`, `net.minecraft.world.level.chunk.LevelChunk`, `uuid`?**
  _High betweenness centrality (0.041) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `INTACT`, `NO_RECORD`, `UNREADABLE` to the rest of the system?**
  _176 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ResidentBorderBandCaptureTest` be split into smaller, more focused modules?**
  _Cohesion score 0.07902973395931143 - nodes in this community are weakly interconnected._
- **Why does `Position` connect `Position` to `ResidentBorderBandCaptureTest`, `Fact`, `VanillaConductorRuleTest`, `VanillaQuasiConnectivityRuleTest`, `TopologyChangeDecisionTest`, `LedgerBackedArbitrationTest`, `VanillaDirectedSignalRuleTest`, `BandFactsTest`, `VanillaRepeaterComparatorRuleTest`, `ResidentPositionCoverage.java`, `Boundary`, `VanillaNeighborNotificationRuleTest`, `Border-only connection detection`, `RedstoneSetGraphTest`, `MultiBorderPreviewTest`, `ConsolidationSourcePlannerTest`, `VanillaPistonMoveRuleTest`, `ConsolidationCornerReservationCompositionTest`, `.fail`, `list`, `VanillaDustRuleTest`, `VanillaObserverRearNotificationRuleTest`, `StateResolver`, `net.minecraft.world.level.ChunkPos`, `VanillaObserverRuleTest`, `org.junit.jupiter.api.BeforeAll`, `VanillaBandFactsTest`?**
  _High betweenness centrality (0.022) - this node is a cross-community bridge._
- **Should `org.spongepowered.asm.mixin.Mixin` be split into smaller, more focused modules?**
  _Cohesion score 0.06786114221724523 - nodes in this community are weakly interconnected._
- **Why does `CacheDeclaration` connect `CacheDeclaration` to `Single implementation list`, `HelloTest`, `SyncIdentity`, `CoWorldPackets`, `ManifestValidatorTest`, `ServerSyncCoordinator`, `ManifestEntry`, `ClientSettings`, `Technical Plan (Architecture)`, `HandshakeHandler`?**
  _High betweenness centrality (0.019) - this node is a cross-community bridge._