# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 499 files · ~322,130 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 8666 nodes · 33463 edges · 412 communities (160 shown, 252 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 3185 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `036b2524`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- ResidentBorderBandCaptureTest
- RngCaptureTest
- coremodel.md
- ConsolidationHold
- net.minecraft.network.protocol.common.custom.CustomPacketPayload
- with
- BlockEntityCapture
- steps
- DeltaProducerTest
- Single implementation list
- Client server bootstrap
- ResidentChunkDeltaBindingTest.java
- ResidentChunkSourceDriver
- SyncAllowance
- InputSnapshotCodecTest
- HelloTest
- AGENTS.md
- pull_request_template.md
- Syncing order
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- SyncFilePart
- dry_run
- OwnershipLedger
- ioexception
- Ownership handover
- BrainCaptureTest
- .ready
- Accept
- CoWorld
- org.junit.jupiter.api.Test
- VanillaQuasiConnectivityRuleTest
- TopologyChangeDecisionTest
- CachePins
- release_app.py
- VanillaConductorRuleTest
- Delta sync
- WorldBootstrapStagingTest
- ConsolidationAttemptLedgerTest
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
- ReleaseAppTests
- ResidentChunkSourceOutputStagingTest
- Chunk
- .around
- ResidentChunkDeltaBindingTest
- ClientSyncBridge
- VanillaRepeaterComparatorRuleTest
- Attempt
- .loadOrCreate
- CacheCompatibilityValidatorTest
- HandBackTrackerTest
- ScheduledTickCapture
- OneShotAccess
- Revision
- .project
- HandoverCoordinatorTest
- .reason
- ConsolidationReadinessTest
- ClientNetworkBridge
- env
- Publication
- .onInitializeServer
- CacheEvictionGuardTest
- BrainCaptureTest.java
- .band
- ResidentOutputCycleFactsTest
- BandTokensTest
- CacheUseIndex
- .prepare
- ManifestValidatorTest
- Position
- SnapshotEntityGraph
- ChunkDeltaReceiver
- CachePublisher
- SnapshotAdapter
- AdmittedDelta
- Classified
- land
- SubServerLinkTest
- Snapshot adapter
- AdmittedDeltaTest
- InputReplayWindow
- SyncManifest
- Facts
- CoWorld release App rollout
- ChunkOwnershipTest
- Position
- ResidentChunkLightBoundary.java
- .acceptSession
- plan
- stage
- CanonicalReaderTest
- CanonicalWriter
- Bugs
- SyncIdentity
- AdapterManifestLoader
- CacheEvictionFlowTest
- VillagerBehaviorCapture
- .announcing
- org.spongepowered.asm.mixin.Mixin
- BlockEventCapture
- ConsolidationScopeProjectionTest
- .resolve
- BrainCapture
- HandoverCoordinator
- Hosted release App pilot proposal, not started
- SensingCapture
- net.minecraft.nbt.CompoundTag
- CompletedCycles
- net.minecraft.network.FriendlyByteBuf
- CoWorld Handshake
- Candidate
- AdapterManifestTest
- .field
- LedgerBackedArbitrationTest
- .create
- CanonicalWriterTest
- HandoverRelayTest
- RedstoneSetGraphTest
- ClientSettings
- net.minecraft.core.BlockPos
- CoWorldCommon
- CacheEvictionFlow
- MultiBorderPreviewTest
- .of
- ChunkHashComparerTest
- net.minecraft.world.level.ChunkPos
- ClientSubServerHost
- Family
- PublishedLightGate
- ConsolidationSourcePlannerTest
- .stage
- ModStateVetoEvidenceTest
- History
- VanillaPistonMoveRuleTest
- .view
- SubServerLifecycle
- SubServerAgent
- CoWorldServer
- ResidentPositionCoverage.java
- OwnedChunkTickets
- CacheDirectoryManager
- SustainedPingCounterTest
- Admission
- .rejects
- AdapterAccessorTest
- SubServerProcess
- OwnershipSessions
- CacheMetadata
- CanonicalNbtTest
- .registry
- CacheMetadataTest
- CycleEnvelopeCodec
- .startHandshake
- ClaimArbiter
- NavigationCapture
- VanillaDustRuleTest
- VanillaObserverRearNotificationRuleTest
- EntityMemoryCapture
- CoWorldLog
- InputFrontierBindingTest
- TokenBucketTest
- InputWatermark
- .vetoes
- ResendHistoryTest
- net.minecraft.world.entity.LivingEntity
- ModStateVerdict
- VanillaObserverRuleTest
- FixedChunkCycleEnvelopeTest
- FieldAccessor
- Fact
- FixedChunkCycleRetentionTest
- HeartbeatEmitterTest
- Refusal
- Claimant
- Boundary
- HandshakeHandler
- SnapshotEntityGraphTest
- PingMonitor
- .stage
- BandSummary
- .select
- InputScope
- Reason
- .stage
- CycleInstallerTest
- SnapshotEnvelopeBatch
- CompositeBehaviorMixin.java
- uuid
- ConsolidationCornerReservationCompositionTest
- .read
- BandSummaryCodec
- SyncCacheStatus
- HandshakeClientGameTest.java
- .requireSamePlainMetadata
- Handshake
- VanillaBandFactsTest
- Reason
- .rejection
- .poll
- Face
- net.minecraft.world.level.chunk.LevelChunk
- ConsolidationStopProposalTest
- PingProber
- testing.md
- Future ideas
- SyncSendLedger
- .rankClaims
- ExecutionSource
- BaselineFence
- TokenBucket
- .receiveSimulationDistance
- Border-only connection detection
- Standing
- Phase
- State
- UpdateResult
- PathCapture
- SubServerTransport
- .checkStandaloneData
- ChunkHashComparerTest.java
- State
- InputApplierTest
- .receiveHello
- ReservationStatus
- Offer
- CacheDeclaration
- .writeValue
- UnknownRandomSource
- .tick
- Core model: live chunk simulation offloading

## God Nodes (most connected - your core abstractions)
1. `TransferUnit` - 232 edges
2. `Position` - 216 edges
3. `OwnershipLedger` - 152 edges
4. `Chunk` - 135 edges
5. `Boundary` - 129 edges
6. `SyncManifest` - 121 edges
7. `ManifestEntry` - 119 edges
8. `CanonicalWriter` - 115 edges
9. `History` - 98 edges
10. `SubServer` - 95 edges

## Surprising Connections (you probably didn't know these)
- `Compatibility and cache validity` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Band state tokens in 26.3` --references--> `BandTokens`  [INFERRED]
  docs/redstone.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/redstone/BandTokens.java
- ``subTickCount`` --references--> `TransferUnit`  [INFERRED]
  docs/adapter.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/types/TransferUnit.java
- `Server package` --references--> `CoWorldServer`  [INFERRED]
  docs/folder-structure.md → CoWorld/src/main/java/gladiatorsarius/coworld/server/CoWorldServer.java
- `Simulation distance update` --references--> `SimulationDistanceSender`  [INFERRED]
  docs/coremodel.md → CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/SimulationDistanceSender.java

## Import Cycles
- None detected.

## Communities (412 total, 252 thin omitted)

### Community 0 - "ResidentBorderBandCaptureTest"
Cohesion: 0.11
Nodes (5): BandFactSource, ResidentBorderBandCapture, Request, ResidentBorderBandCaptureTest, BandFactSource

### Community 1 - "RngCaptureTest"
Cohesion: 0.06
Nodes (10): RngCapture, Partition, Partitions, PartitionState, PositionRandom, State, ChunkSnapshotCaptureTest, RngCaptureTest (+2 more)

### Community 3 - "ConsolidationHold"
Cohesion: 0.12
Nodes (7): Cancellation, ConsolidationCancellationWork, Abort, ConsolidationHold, ConsolidationStopProposal, ReadinessBinding, ConsolidationReservationCompositionTest

### Community 4 - "net.minecraft.network.protocol.common.custom.CustomPacketPayload"
Cohesion: 0.06
Nodes (11): Abort, AbortApplied, Boundary, Commit, Frontier, Stop, RedstonePackets, Band (+3 more)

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
Cohesion: 0.10
Nodes (21): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+13 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.25
Nodes (8): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Start conditions, Sub-server process, TPS guard, Who starts the child

### Community 11 - "ResidentChunkDeltaBindingTest.java"
Cohesion: 0.08
Nodes (20): ResidentChunkDeltaInstall, SlotState, ANDESITE, STONE, Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY (+12 more)

### Community 12 - "ResidentChunkSourceDriver"
Cohesion: 0.19
Nodes (6): ResidentChunkSourceDriver, Attempt, Baseline, Pending, Sink, ResidentChunkSourceOutputStaging

### Community 13 - "SyncAllowance"
Cohesion: 0.10
Nodes (3): SyncAllowance, CacheUseIndexTest, SyncAllowanceTest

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
Cohesion: 0.19
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

### Community 20 - "SyncFilePart"
Cohesion: 0.08
Nodes (4): SyncFilePart, ClientSyncReceiver, SyncWireTest, ClientSyncReceiverTest

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "OwnershipLedger"
Cohesion: 0.14
Nodes (17): ConsolidationAttempts, CommitPlan, Endpoint, Group, Id, NativeCommit, Progress, Source (+9 more)

### Community 23 - "ioexception"
Cohesion: 0.03
Nodes (9): SubServerLauncher, CoWorldDefaults, ProtocolVersion, SubServerLink, Hello, LinkException, ExecutionRoot, SyncFailure (+1 more)

### Community 24 - "Ownership handover"
Cohesion: 0.22
Nodes (9): Complete-state scope, Messages, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer (+1 more)

### Community 25 - "BrainCaptureTest"
Cohesion: 0.10
Nodes (4): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, TestBrain

### Community 27 - "Accept"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - "org.junit.jupiter.api.Test"
Cohesion: 0.06
Nodes (7): Candidate, CycleResendHistoryTest, RedstonePacketsTest, SimulationDistanceUpdateTest, ChunkCatchUpSessionTest, NativePistonProposalAdapterTest, ResidentPositionCoverageTest

### Community 35 - "CachePins"
Cohesion: 0.08
Nodes (12): CachePins, ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Transport, VerifiedRevision (+4 more)

### Community 36 - "release_app.py"
Cohesion: 0.15
Nodes (32): api(), bump_subject(), candidate_plan(), checked_jar(), command(), existing_release(), git(), history() (+24 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 39 - "WorldBootstrapStagingTest"
Cohesion: 0.10
Nodes (5): WorldBootstrapStaging, AfterManifest, SaveGeneration, SimpleFileVisitor<>, WorldBootstrapStagingTest

### Community 40 - "ConsolidationAttemptLedgerTest"
Cohesion: 0.22
Nodes (3): Disarmed, Suppressed, ConsolidationAttemptLedgerTest

### Community 41 - "Assignment"
Cohesion: 0.07
Nodes (14): CrossingPredictor, Assignment, OwnerLookup, Position, LedgerOwnerLookup, PlayerAuthorityTracker, StandbyChange, TickCompletion (+6 more)

### Community 42 - ".forSave"
Cohesion: 0.09
Nodes (5): WorldManifestEntry, WorldRoot, WorldRoots, WorldManifestTest, WorldRootsTest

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
Cohesion: 0.07
Nodes (11): SimpleFileVisitor<>, ManifestBuilder, ChangedDuringBuildException, EntryBudget, EntrySink, FileHasher, Stamp, UnsupportedEntryException (+3 more)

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
Cohesion: 0.08
Nodes (13): Fixture, BorderTopology, Band, DimensionStore, BorderBandCaptureDriver, BandCapture, BuildHeight, ChunkReadiness (+5 more)

### Community 51 - "VanillaDirectedSignalRuleTest"
Cohesion: 0.05
Nodes (7): TpsGuard, CoWorldConfig, OwnershipSpine, CoWorldConfigTest, Setting, OwnershipSpineTest, VanillaDirectedSignalRuleTest

### Community 52 - "BandFactsTest"
Cohesion: 0.09
Nodes (9): BandFacts, Answer, Flag, Unknown, BlockEntityShape, ProposedCell, BandFactsTest, BandFactSource (+1 more)

### Community 54 - "ReleaseAppTests"
Cohesion: 0.15
Nodes (7): CheckedArtifact, Plan, stage_build(), stage_ref(), ReleaseAppTests, check(), invoke()

### Community 55 - "ResidentChunkSourceOutputStagingTest"
Cohesion: 0.21
Nodes (5): Changed, CheckedUnchanged, Output, Stage, ResidentChunkSourceOutputStagingTest

### Community 56 - "Chunk"
Cohesion: 0.08
Nodes (17): BorderBandIndex, Boundary, Chunk, Detection, Status, MISSING, STALE, UNSUPPORTED (+9 more)

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.19
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "ClientSyncBridge"
Cohesion: 0.16
Nodes (4): ClientSyncBridge, Offer, Play, Retention

### Community 61 - "Attempt"
Cohesion: 0.06
Nodes (24): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+16 more)

### Community 63 - "CacheCompatibilityValidatorTest"
Cohesion: 0.20
Nodes (4): CacheCompatibilityValidator, Decision, Expectation, CacheCompatibilityValidatorTest

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.09
Nodes (6): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 66 - "OneShotAccess"
Cohesion: 0.07
Nodes (6): OneShotAccess, DoorInteraction, OneShotCapture, InteractWithDoorMixin, OneShotStateMixin, OneShotFixture

### Community 67 - "Revision"
Cohesion: 0.14
Nodes (14): ConsolidationReservations, Revision, ConsolidationSourcePlanner, Plan, BorderProposal, TopologyChangeDecision, Outcome, CLASSIFIED (+6 more)

### Community 69 - "HandoverCoordinatorTest"
Cohesion: 0.21
Nodes (4): FinalMarker, Installed, Ready, HandoverCoordinatorTest

### Community 70 - ".reason"
Cohesion: 0.08
Nodes (9): ExecutionSnapshot, SelectedRoots, SyncAdmission, ExecutionSourceTest, Setup, Fixtures, ManifestBuilderTest, SyncAdmissionTest (+1 more)

### Community 73 - "env"
Cohesion: 0.13
Nodes (27): steps, steps, BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME (+19 more)

### Community 74 - "Publication"
Cohesion: 0.50
Nodes (4): Publication, ACTIVE, COMMITTING, RETIRED

### Community 75 - ".onInitializeServer"
Cohesion: 0.14
Nodes (3): RedstoneRuleGate, ServerSyncCoordinator, Session

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.14
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 78 - ".band"
Cohesion: 0.22
Nodes (5): Fact, Proposed, Shape, BandSummaryTest, BandSummaryCodecTest

### Community 82 - "CacheUseIndex"
Cohesion: 0.17
Nodes (4): CacheUseIndex, AtomicMove, SpaceProbe, State

### Community 84 - "ManifestValidatorTest"
Cohesion: 0.16
Nodes (3): ManifestValidator, Verdict, ManifestValidatorTest

### Community 85 - "Position"
Cohesion: 0.06
Nodes (22): BandSteps, Bands, Position, UnsupportedDependency, Dependency, VanillaConductorRule, Output, DIRECT (+14 more)

### Community 86 - "SnapshotEntityGraph"
Cohesion: 0.42
Nodes (3): SnapshotEntityGraph, Member, Row

### Community 87 - "ChunkDeltaReceiver"
Cohesion: 0.21
Nodes (8): Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt, Stalled

### Community 88 - "CachePublisher"
Cohesion: 0.09
Nodes (6): CachePublisher, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, CachePublisherTest, CacheUsageTest

### Community 89 - "SnapshotAdapter"
Cohesion: 0.14
Nodes (3): SnapshotCaptureGameTest, SnapshotAdapter, NativeScheduledTickBoundaryTest

### Community 90 - "AdmittedDelta"
Cohesion: 0.08
Nodes (14): RemoteChunkApplier, Outcome, APPLIED, FAILED, NOTHING_PENDING, RETIRED, AdmittedDelta, State (+6 more)

### Community 91 - "Classified"
Cohesion: 0.15
Nodes (15): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+7 more)

### Community 92 - "land"
Cohesion: 0.09
Nodes (26): needs, permissions, runs-on, timeout-minutes, concurrency, cancel-in-progress, group, if (+18 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.06
Nodes (33): Level, Block entities and pistons, Block entities: canonical data hygiene, Blocks restore staging, Boundary contract, Capture and restore, Encoding and restore, Exact encoding (+25 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.09
Nodes (15): InputApplier, Outcome, APPLIED, RETIRED, TICK_NOT_ADVANCING, InputReplayWindow, CausePage, Offer (+7 more)

### Community 97 - "SyncManifest"
Cohesion: 0.08
Nodes (6): ManifestEntry, RuntimeArtifact, SyncManifest, SimpleFileVisitor<>, ManifestEntryTest, SyncManifestTest

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "ChunkOwnershipTest"
Cohesion: 0.10
Nodes (16): ChunkOwnership, BackgroundSyncQueue, Chunk, PlayerSample, ChunkOwnershipTest, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space (+8 more)

### Community 103 - "Position"
Cohesion: 0.12
Nodes (11): HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner, Position, State (+3 more)

### Community 104 - "ResidentChunkLightBoundary.java"
Cohesion: 0.07
Nodes (12): ChunkLightRestore, Layer, ChunkTerrainRestore, Staged, ResidentChunkLightBoundary, Access, View, ChunkLightRestoreTest (+4 more)

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 109 - "CanonicalWriter"
Cohesion: 0.06
Nodes (7): BlockCapture, CanonicalNbt, CanonicalWriter, CompoundFrame, Frame, ListFrame, BlockCaptureTest

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 111 - "SyncIdentity"
Cohesion: 0.15
Nodes (5): CacheEvictionOrder, Ranked, UseReader, SyncIdentity, CacheEvictionInventoryTest

### Community 112 - "AdapterManifestLoader"
Cohesion: 0.18
Nodes (6): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 115 - ".announcing"
Cohesion: 0.10
Nodes (4): FakeChild, Stdin, SubServerLifecycleTest, java.io.InputStream

### Community 116 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.08
Nodes (17): AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetClosestHomeAsWalkTargetMixin, SetEntityLookTargetMixin (+9 more)

### Community 119 - "ConsolidationScopeProjectionTest"
Cohesion: 0.22
Nodes (4): Scope, ConsolidationScopeProjection, HeldMember, ConsolidationScopeProjectionTest

### Community 120 - ".resolve"
Cohesion: 0.10
Nodes (15): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+7 more)

### Community 121 - "BrainCapture"
Cohesion: 0.17
Nodes (3): BrainCapture, LiveMemories, Prepared

### Community 122 - "HandoverCoordinator"
Cohesion: 0.15
Nodes (6): HandoverCoordinator, Inbound, Outbound, PendingAbort, StopEligibility, Unconfirmed

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.08
Nodes (4): EntityCapture, CreeperSwelling, Overlay, EntityCaptureTest

### Community 127 - "net.minecraft.network.FriendlyByteBuf"
Cohesion: 0.08
Nodes (3): CoWorldPackets, HandoverPackets, OwnerRef

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - "Candidate"
Cohesion: 0.15
Nodes (8): Candidate, CycleInstaller, Outcome, FAILED, INSTALLED, NOTHING_READY, REFUSED_INPUT_FLOOR, REFUSED_PAYLOAD

### Community 131 - ".field"
Cohesion: 0.09
Nodes (4): GoalCoverage, GoalField, Timing, GoalCoverageTest

### Community 132 - "LedgerBackedArbitrationTest"
Cohesion: 0.15
Nodes (5): LedgerBackedArbitration, MemberSample, Sample, View, LedgerBackedArbitrationTest

### Community 134 - ".create"
Cohesion: 0.18
Nodes (3): CacheEvictor, Result, CacheEvictorTest

### Community 139 - "net.minecraft.core.BlockPos"
Cohesion: 0.08
Nodes (8): NativeScheduledRandom, Access, Claim, NativeScheduledRandomMixin, LevelBlockEventMixin, LevelChunkSetBlockStateMixin, BandChangeTrigger, NativeScheduledRandomTest

### Community 140 - "CoWorldCommon"
Cohesion: 0.09
Nodes (19): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Server ownership tests, Server package, Shared tests (+11 more)

### Community 141 - "CacheEvictionFlow"
Cohesion: 0.20
Nodes (4): CacheEvictionFlow, Pass, Settlement, CacheEvictionInventory

### Community 144 - "ChunkHashComparerTest"
Cohesion: 0.12
Nodes (11): ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP, Frontier (+3 more)

### Community 145 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.03
Nodes (49): TransferUnit, Proposal, Phase, ACTIVE, COMPLETE, GRACE, RECOVERY, RETURNING (+41 more)

### Community 146 - "ClientSubServerHost"
Cohesion: 0.10
Nodes (10): ClientSubServerHost, ProcessFactory, ClientSubServerLane, Planner, Link, Plan, ClientSubServerHostTest, InputStream (+2 more)

### Community 147 - "Family"
Cohesion: 0.05
Nodes (20): BandTokens, LinkedHashMap<>, Family, CONDUCTORS, DUST, MODS_NONLOCAL, PISTONS_MOVING_BLOCKS, QUASI_CONNECTIVITY (+12 more)

### Community 149 - "PublishedLightGate"
Cohesion: 0.13
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 163 - "ModStateVetoEvidenceTest"
Cohesion: 0.26
Nodes (4): ModStateVetoEvidence, Applicability, Scope, ModStateVetoEvidenceTest

### Community 164 - "History"
Cohesion: 0.06
Nodes (25): DeltaProducer, Produced, HeartbeatEmitter, Emitted, Boundary, Change, Chunk, Frontier (+17 more)

### Community 165 - "VanillaPistonMoveRuleTest"
Cohesion: 0.08
Nodes (11): Footprint, Move, VanillaPistonMoveRule, Deferral, DeferralOutcome, DEFER, PROCEED, UNRESOLVED (+3 more)

### Community 167 - "SubServerLifecycle"
Cohesion: 0.11
Nodes (12): SubServerLifecycle, LinkFactory, Stage, ACTIVE, CLOSED, FAILED, HAND_BACK_SHUTDOWN, HANDOVER (+4 more)

### Community 182 - "ResidentPositionCoverage.java"
Cohesion: 0.12
Nodes (7): NativePistonProposalAdapter, Proposal, ResidentPositionCoverage, Proof, VanillaPistonMoveFootprint, Refused, Result

### Community 201 - "CacheDirectoryManager"
Cohesion: 0.13
Nodes (3): CacheDirectoryManager, Pin, CacheDirectoryManagerTest

### Community 204 - "Admission"
Cohesion: 0.12
Nodes (12): Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE, INVALID (+4 more)

### Community 205 - ".rejects"
Cohesion: 0.05
Nodes (6): FinalState, Offer, CacheDeclarationTest, Check, CoWorldPacketsValidationTest, HandoverPacketsTest

### Community 206 - "AdapterAccessorTest"
Cohesion: 0.11
Nodes (5): AdapterAccessor, MethodAccessor, Mismatch, AdapterAccessorTest, Fixture

### Community 207 - "SubServerProcess"
Cohesion: 0.09
Nodes (8): SubServerProcess, Launcher, Limits, Waiter, SubServerLauncherTest, ChildMain, SubServerProcessTest, GatedStream

### Community 208 - "OwnershipSessions"
Cohesion: 0.06
Nodes (15): Peer, HandoverPeers, LiveClaimFacts, Standing, OwnershipSessions, SessionReadiness, HandoverPeersTest, LiveClaimFactsTest (+7 more)

### Community 213 - "CycleEnvelopeCodec"
Cohesion: 0.05
Nodes (14): ResendHistory, Target, CycleEnvelopeCodec, Envelope, Reader, CycleResendHistory, Batch, ResultBroadcaster (+6 more)

### Community 214 - ".startHandshake"
Cohesion: 0.19
Nodes (5): JoinOutcome, BOUND, NOT_LIVE, NOT_PAIRED, HelloSender

### Community 215 - "ClaimArbiter"
Cohesion: 0.18
Nodes (5): ClaimArbiter, Ranked, ClaimEligibility, Won, ClaimEligibilityTest

### Community 250 - "CoWorldLog"
Cohesion: 0.14
Nodes (4): CoWorldClientClient, CoWorldLog, CoWorldLogTest, Notes

### Community 254 - "InputFrontierBindingTest"
Cohesion: 0.21
Nodes (5): InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest, ValueCodec<Chunk>

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.13
Nodes (4): VisibilityMemoryAccess, PiglinAiMixin, SetEntityLookTargetSometimesMixin, VisibilityMemoryMixin

### Community 278 - "ModStateVerdict"
Cohesion: 0.18
Nodes (6): ModStateVerdict, COMPATIBLE, UNVERIFIED, VETOED, ModStateEvidence, Exchange

### Community 281 - "FieldAccessor"
Cohesion: 0.08
Nodes (4): FieldAccessor, ChestInventoryRestore, ExtraCapture, ExtraCaptureTest

### Community 283 - "Fact"
Cohesion: 0.05
Nodes (17): Face, DOWN, EAST, NORTH, SOUTH, UP, WEST, Fact (+9 more)

### Community 288 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 289 - "Claimant"
Cohesion: 0.12
Nodes (10): ClaimRoundGameTest, FixedFacts, ArbitrationRoundReservations, Round, Claimant, ClaimRounds, Facts, Seed (+2 more)

### Community 291 - "Boundary"
Cohesion: 0.09
Nodes (5): Boundary, Scope, ChunkCatchUpSession, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 294 - "HandshakeHandler"
Cohesion: 0.17
Nodes (6): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 304 - ".stage"
Cohesion: 0.09
Nodes (7): BlockSnapshotRestore, ChunkSectionRestore, ResidentChunkBiomeRestore, Change, BlockSnapshotRestoreTest, ChunkSectionRestoreTest, HolderOwner<>

### Community 305 - "BandSummary"
Cohesion: 0.14
Nodes (6): BandSummary, Query, CONDUCTOR, DIRECT_SIGNAL, SIGNAL, SUPPORT

### Community 307 - "InputScope"
Cohesion: 0.20
Nodes (4): InputDelivery, InputScope, InputSequencer, Action

### Community 308 - "Reason"
Cohesion: 0.18
Nodes (11): Reason, MATCH, NO_CACHE, OTHER_CACHE_FORMAT, OTHER_CONTENT, OTHER_COWORLD_VERSION, OTHER_HASH_FORMAT, OTHER_MINECRAFT_VERSION (+3 more)

### Community 309 - ".stage"
Cohesion: 0.34
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 311 - "SnapshotEnvelopeBatch"
Cohesion: 0.12
Nodes (10): ResidentChunkMetadataRestore, MapRows, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow (+2 more)

### Community 312 - "CompositeBehaviorMixin.java"
Cohesion: 0.10
Nodes (6): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 323 - "BandSummaryCodec"
Cohesion: 0.24
Nodes (5): AnswerKind, FLAG, LEVEL, UNKNOWN, BandSummaryCodec

### Community 337 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Execution-file admission, Handshake, Ping and deadlines, Purpose, Required client, Session state

### Community 341 - "Reason"
Cohesion: 0.29
Nodes (7): Reason, INTACT, MISSING_FILE, NO_RECORD, OTHER_DIRECTORY, UNREADABLE, WRONG_LENGTH

### Community 349 - "Face"
Cohesion: 0.29
Nodes (7): Face, DOWN, EAST, NORTH, SOUTH, UP, WEST

### Community 351 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.06
Nodes (19): Limits, ChunkSnapshotCapture, NativeScheduledTickBoundary, NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkBlockRestore (+11 more)

### Community 353 - "PingProber"
Cohesion: 0.21
Nodes (3): PingProber, Echo, Pending

### Community 355 - "testing.md"
Cohesion: 0.33
Nodes (3): How a test looks, In-game tests, Testing

### Community 356 - "Future ideas"
Cohesion: 0.50
Nodes (4): Cheat detection, Direct client-to-client connection, Future ideas, Half server

### Community 358 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 362 - "ExecutionSource"
Cohesion: 0.17
Nodes (3): ExecutionSource, FrozenExecutionSource, PartSource

### Community 379 - "Border-only connection detection"
Cohesion: 0.08
Nodes (20): Query, CONDUCTOR, DIRECT_SIGNAL, SIGNAL, SUPPORT, VanillaDustRule, Band facts, Band state tokens in 26.3 (+12 more)

### Community 382 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 383 - "State"
Cohesion: 0.40
Nodes (5): State, LAUNCHING, NEW, STARTED, STOPPED

### Community 384 - "UpdateResult"
Cohesion: 0.40
Nodes (5): UpdateResult, ACCEPTED, OUT_OF_RANGE, STALE_SEQUENCE, UNKNOWN_SESSION

### Community 386 - "SubServerTransport"
Cohesion: 0.18
Nodes (3): SubServerTransport, SubServerTransportSocketTest, SubServerTransportTest

### Community 387 - ".checkStandaloneData"
Cohesion: 0.14
Nodes (8): SnapshotArmorStandRestore, Goal, SnapshotArmorStandRestoreTest, Accessors and mixins, Entities and AI, Goal-class coverage, Persisted vs transient, V1 mob coverage

### Community 389 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 392 - "ReservationStatus"
Cohesion: 0.50
Nodes (4): ReservationStatus, ACTIVE, CANCELING, EXPIRED_PENDING_RETIREMENT

### Community 393 - "Offer"
Cohesion: 0.13
Nodes (10): Attempt, Commit, Fence, Offer, Phase, PREPARING, READY, STOP_REQUESTED (+2 more)

### Community 394 - "CacheDeclaration"
Cohesion: 0.13
Nodes (14): CacheDeclaration, ServerSyncCoordinatorTest, 9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create), Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities (+6 more)

### Community 398 - ".tick"
Cohesion: 0.22
Nodes (3): SubServerTpsMeter, Sample, SubServerTpsMeterTest

### Community 400 - "Core model: live chunk simulation offloading"
Cohesion: 0.25
Nodes (8): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Deferred ideas, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

## Knowledge Gaps
- **195 isolated node(s):** `BOUND`, `NOT_PAIRED`, `NOT_LIVE`, `INTACT`, `NO_RECORD` (+190 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 1124 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **252 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Position` connect `Position` to `ResidentBorderBandCaptureTest`, `ConsolidationHold`, `org.junit.jupiter.api.Test`, `VanillaQuasiConnectivityRuleTest`, `TopologyChangeDecisionTest`, `VanillaConductorRuleTest`, `BorderTopology`, `VanillaDirectedSignalRuleTest`, `BandFactsTest`, `Chunk`, `VanillaRepeaterComparatorRuleTest`, `.band`, `LedgerBackedArbitrationTest`, `RedstoneSetGraphTest`, `net.minecraft.core.BlockPos`, `MultiBorderPreviewTest`, `net.minecraft.world.level.ChunkPos`, `ConsolidationSourcePlannerTest`, `VanillaPistonMoveRuleTest`, `.view`, `ResidentPositionCoverage.java`, `.registry`, `VanillaDustRuleTest`, `VanillaObserverRearNotificationRuleTest`, `VanillaObserverRuleTest`, `Fact`, `ConsolidationCornerReservationCompositionTest`, `VanillaBandFactsTest`, `Border-only connection detection`, `list`?**
  _High betweenness centrality (0.023) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `BOUND`, `NOT_PAIRED`, `NOT_LIVE` to the rest of the system?**
  _195 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ResidentBorderBandCaptureTest` be split into smaller, more focused modules?**
  _Cohesion score 0.11103896103896103 - nodes in this community are weakly interconnected._
- **Why does `Chunk` connect `History` to `DeltaProducerTest`, `ioexception`, `ResidentOutputCycleFactsTest`, `Facts`, `ConsolidationScopeProjectionTest`, `CompletedCycles`, `Candidate`, `net.minecraft.world.level.ChunkPos`, `CycleEnvelopeCodec`, `InputFrontierBindingTest`, `ResendHistoryTest`, `FixedChunkCycleEnvelopeTest`, `FixedChunkCycleRetentionTest`, `HeartbeatEmitterTest`, `CycleInstallerTest`, `uuid`?**
  _High betweenness centrality (0.023) - this node is a cross-community bridge._
- **Are the 3 inferred relationships involving `Position` (e.g. with `.pack()` and `.unpack()`) actually correct?**
  _`Position` has 3 INFERRED edges - model-reasoned connections that need verification._
- **Should `RngCaptureTest` be split into smaller, more focused modules?**
  _Cohesion score 0.06426182513139035 - nodes in this community are weakly interconnected._