# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 486 files · ~313,734 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 8476 nodes · 32691 edges · 385 communities (166 shown, 219 thin omitted)
- Extraction: 91% EXTRACTED · 9% INFERRED · 0% AMBIGUOUS · INFERRED: 3104 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `c892f153`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- ResidentBorderBandCaptureTest
- HeartbeatEmitterTest
- coremodel.md
- CacheUseIndexTest
- net.minecraft.network.FriendlyByteBuf
- with
- BlockEntityCapture
- steps
- Facts
- Single implementation list
- Client server bootstrap
- ResidentChunkDeltaBindingTest.java
- Core model: live chunk simulation offloading
- Family
- InputSnapshotCodecTest
- HelloTest
- AGENTS.md
- pull_request_template.md
- Syncing order
- .get
- OneShotAccess
- dry_run
- Fact
- uuid
- Ownership handover
- BrainCaptureTest
- .ready
- Accept
- CoWorld
- VanillaConductorRuleTest
- VanillaQuasiConnectivityRuleTest
- TopologyChangeDecisionTest
- CachePins
- release_app.py
- net.minecraft.network.protocol.common.custom.CustomPacketPayload
- Delta sync
- WorldBootstrapStagingTest
- ClaimArbiter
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
- ClientSyncBridge
- net.minecraft.world.entity.Entity
- OwnershipLedger
- ConsolidationCornerReservationCompositionTest.java
- .around
- ResidentChunkDeltaBindingTest
- .stage
- VanillaRepeaterComparatorRuleTest
- Attempt
- .loadOrCreate
- CacheCompatibilityValidatorTest
- HandBackTrackerTest
- net.minecraft.world.level.block.Block
- org.spongepowered.asm.mixin.Mixin
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- .project
- HandoverCoordinatorTest
- .reason
- ConsolidationHold
- CacheMetadata
- env
- Publication
- ServerSyncCoordinator
- CacheEvictionGuardTest
- BandChangeTrigger
- BandSummary
- net.minecraft.nbt.ListTag
- .select
- Chunk
- .committedBytes
- .prepare
- ManifestValidatorTest
- Position
- OwnershipSessions
- RngCaptureTest
- CachePublisher
- CycleEnvelopeCodec
- ChunkDeltaReceiver
- Classified
- land
- SubServerLinkTest
- Snapshot adapter
- AdmittedDeltaTest
- InputReplayWindow
- ManifestEntry
- History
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
- .stage
- ClientSyncBridgeTest
- CacheEvictionFlowTest
- VillagerBehaviorCapture
- SubServerLifecycle
- AdmittedDelta
- SnapshotEnvelopeBatch
- ConsolidationScopeProjectionTest
- .resolve
- CompositeBehaviorMixin.java
- HandoverCoordinator
- Hosted release App pilot proposal, not started
- SensingCapture
- net.minecraft.nbt.CompoundTag
- ClaimRoundsTest
- CanonicalWriter
- CoWorld Handshake
- CompletedCyclesTest
- AdapterManifestTest
- .field
- LedgerBackedArbitrationTest
- SyncAllowance
- CanonicalWriterTest
- HandoverRelayTest
- RedstoneSetGraphTest
- .startHandshake
- FixedChunkCycleRetentionTest
- CoWorldCommon
- net.minecraft.core.BlockPos
- MultiBorderPreviewTest
- .of
- .band
- .declaredCache
- assertequals
- ConsolidationAttemptLedgerTest
- PublishedLightGate
- ConsolidationSourcePlannerTest
- ReleaseAppTests
- .rejects
- org.junit.jupiter.api.Test
- VanillaPistonMoveRuleTest
- .view
- CoWorldPackets
- SubServerAgent
- CacheEvictionFlow
- NativePistonProposalAdapter.java
- TokenBucketTest
- CacheDirectoryManager
- PingMonitor
- SubServerTransport
- ChestInventoryRestore.java
- FieldAccessor
- ChildMain
- Answer
- ChunkHashComparerTest
- SyncSendLedger
- .fail
- net.minecraft.world.level.block.state.BlockState
- AdapterManifestLoader
- PathCapture
- SnapshotAdapter
- Offer
- VanillaDustRuleTest
- SimulationDistanceUpdateTest
- .applyNextAtPausedTickTail
- .register
- .reserve
- InputFrontierBindingTest
- CanonicalNbtTest
- InputWatermark
- OwnedChunkTickets
- SyncIdentity
- net.minecraft.world.entity.LivingEntity
- .prepare
- DeltaProducerTest
- FixedChunkCycleEnvelopeTest
- ExtraCapture
- ModStateVetoEvidenceTest
- OneShotFixture
- NavigationCapture
- Refusal
- .commitTo
- Boundary
- SyncAdmission
- CoWorldServer.java
- InputScope
- SetEntityLookTargetSometimesMixin.java
- CoWorldLog
- Reason
- ConsolidationStopProposalTest
- FakeChild
- Stage
- Face
- InputApplierTest
- ConsolidationCornerReservationCompositionTest
- Query
- SyncFilePart
- OwnershipSpine
- SubServerProcess
- SnapshotEntityGraphTest
- HandshakeClientGameTest.java
- .replaceAtPausedTickTail
- VanillaObserverRuleTest
- .vanillaFamilies
- CacheDeclaration
- .rejection
- ResultBroadcasterTest
- net.minecraft.world.level.ChunkPos
- VanillaObserverRearNotificationRuleTest
- HandshakeHandler
- net.minecraft.world.level.chunk.LevelChunk
- Future ideas
- Reason
- RemoteChunkApplierTest
- .checkStandaloneData
- Testing
- Handshake
- State
- Border-only connection detection
- `random` compound
- State
- GatedStream

## God Nodes (most connected - your core abstractions)
1. `TransferUnit` - 216 edges
2. `Position` - 216 edges
3. `OwnershipLedger` - 148 edges
4. `Chunk` - 128 edges
5. `Boundary` - 126 edges
6. `ManifestEntry` - 119 edges
7. `CanonicalWriter` - 115 edges
8. `SyncManifest` - 112 edges
9. `History` - 98 edges
10. `SubServer` - 93 edges

## Surprising Connections (you probably didn't know these)
- `Exchange` --references--> `CoWorldPackets`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Compatibility and cache validity` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Band state tokens in 26.3` --references--> `BandTokens`  [INFERRED]
  docs/redstone.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/redstone/BandTokens.java
- ``subTickCount`` --references--> `TransferUnit`  [INFERRED]
  docs/adapter.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/types/TransferUnit.java

## Import Cycles
- None detected.

## Communities (385 total, 219 thin omitted)

### Community 0 - "ResidentBorderBandCaptureTest"
Cohesion: 0.10
Nodes (6): BandFactSource, UnreadableFacts, ResidentBorderBandCapture, Request, ResidentBorderBandCaptureTest, BandFactSource

### Community 5 - "with"
Cohesion: 0.06
Nodes (52): defaults, runs-on, steps, defaults, env, runs-on, steps, timeout-minutes (+44 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.10
Nodes (5): BlockEntityCapture, PistonState, ChunkBlockEntityRestore, BlockEntityCaptureTest, ChunkBlockEntityRestoreTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 9 - "Single implementation list"
Cohesion: 0.09
Nodes (22): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+14 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Start conditions, Sub-server process, TPS guard

### Community 11 - "ResidentChunkDeltaBindingTest.java"
Cohesion: 0.10
Nodes (16): Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT, WRONG_SCOPE, Kind, ALREADY_APPLIED (+8 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.25
Nodes (8): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Deferred ideas, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - "Family"
Cohesion: 0.06
Nodes (22): Family, CONDUCTORS, DUST, MODS_NONLOCAL, PISTONS_MOVING_BLOCKS, QUASI_CONNECTIVITY, REPEATERS_COMPARATORS, SIGNAL (+14 more)

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.10
Nodes (8): InputSnapshotCodec, CappedBytes, Limits, ValueCodec, InputSnapshotCodecTest, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

### Community 15 - "HelloTest"
Cohesion: 0.06
Nodes (4): Hello, HelloTest, RedstonePacketsTest, Wire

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
Cohesion: 0.14
Nodes (4): CompositeBehaviorCapture, MovementBehaviorCapture, TimedBehaviorCapture, Slot

### Community 20 - "OneShotAccess"
Cohesion: 0.13
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Fact"
Cohesion: 0.05
Nodes (10): Fact, PlannedFact, BandFactCanary, Declaration, Drift, ProbeGetter, VanillaBandFacts, BandFactCanaryTest (+2 more)

### Community 23 - "uuid"
Cohesion: 0.05
Nodes (5): SyncPackets, SyncAdmissionResult, ModSetIdentity, ExecutionRoot, SyncFailure

### Community 24 - "Ownership handover"
Cohesion: 0.22
Nodes (9): Complete-state scope, Messages, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer (+1 more)

### Community 25 - "BrainCaptureTest"
Cohesion: 0.09
Nodes (6): Prepared, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 27 - "Accept"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 33 - "VanillaQuasiConnectivityRuleTest"
Cohesion: 0.12
Nodes (8): Face, DOWN, EAST, NORTH, SOUTH, UP, WEST, VanillaQuasiConnectivityRuleTest

### Community 34 - "TopologyChangeDecisionTest"
Cohesion: 0.14
Nodes (8): TopologyChangeDecision, Outcome, INCOMPLETE_SAMPLE, RESERVED, STALE_SAMPLE, UNRESOLVED_TOPOLOGY, Result, TopologyChangeDecisionTest

### Community 35 - "CachePins"
Cohesion: 0.10
Nodes (10): CachePins, ExecutionFileInspection, Details, SyncAttempt, Guard, Transport, WriteQueue, CacheEvictionOrderTest (+2 more)

### Community 36 - "release_app.py"
Cohesion: 0.15
Nodes (32): api(), bump_subject(), candidate_plan(), checked_jar(), command(), existing_release(), git(), history() (+24 more)

### Community 37 - "net.minecraft.network.protocol.common.custom.CustomPacketPayload"
Cohesion: 0.07
Nodes (9): Abort, AbortApplied, Boundary, Commit, Frontier, Stop, Band, HandoverWireTest (+1 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 39 - "WorldBootstrapStagingTest"
Cohesion: 0.09
Nodes (5): WorldBootstrapStaging, AfterManifest, SaveGeneration, SimpleFileVisitor<>, WorldBootstrapStagingTest

### Community 40 - "ClaimArbiter"
Cohesion: 0.11
Nodes (14): ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner (+6 more)

### Community 41 - "Assignment"
Cohesion: 0.07
Nodes (14): CrossingPredictor, Assignment, OwnerLookup, Position, LedgerOwnerLookup, PlayerAuthorityTracker, StandbyChange, TickCompletion (+6 more)

### Community 42 - ".forSave"
Cohesion: 0.10
Nodes (6): WorldManifest, WorldManifestEntry, WorldRoot, WorldRoots, WorldManifestTest, WorldRootsTest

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
Cohesion: 0.15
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
Nodes (5): CoWorldConfig, CoWorldConfigTest, Setting, ConsolidationReadinessTest, VanillaDirectedSignalRuleTest

### Community 52 - "BandFactsTest"
Cohesion: 0.12
Nodes (9): BandFacts, BlockEntityShape, ProposedCell, Query, CONDUCTOR, DIRECT_SIGNAL, SIGNAL, SUPPORT (+1 more)

### Community 53 - "ClientSyncBridge"
Cohesion: 0.15
Nodes (4): ClientSyncBridge, Offer, Play, Retention

### Community 54 - "net.minecraft.world.entity.Entity"
Cohesion: 0.11
Nodes (4): BrainCapture, LiveMemories, EntityMemoryCapture, Binding

### Community 55 - "OwnershipLedger"
Cohesion: 0.08
Nodes (23): ConsolidationAttempts, Cancellation, CommitPlan, Endpoint, Group, Id, NativeCommit, Progress (+15 more)

### Community 56 - "ConsolidationCornerReservationCompositionTest.java"
Cohesion: 0.06
Nodes (20): RESOLVED, DependencyRuleRegistry, Identity, Kind, MOVEMENT, POTENTIAL_QC, SIGNAL, STRUCTURAL (+12 more)

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.19
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - ".stage"
Cohesion: 0.34
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 61 - "Attempt"
Cohesion: 0.06
Nodes (24): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+16 more)

### Community 63 - "CacheCompatibilityValidatorTest"
Cohesion: 0.20
Nodes (4): CacheCompatibilityValidator, Decision, Expectation, CacheCompatibilityValidatorTest

### Community 65 - "net.minecraft.world.level.block.Block"
Cohesion: 0.08
Nodes (10): ChunkSnapshotCapture, NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest, Blocks restore staging (+2 more)

### Community 66 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.08
Nodes (14): BabyFollowAdultMixin, GoToClosestVillageMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetWalkTargetFromBlockMemoryMixin, SetWalkTargetFromLookTargetMixin, SocializeAtBellMixin (+6 more)

### Community 67 - "net.minecraft.world.entity.ai.behavior.BehaviorControl"
Cohesion: 0.13
Nodes (6): AcquirePoiMixin, InsideBrownianWalkMixin, SetClosestHomeAsWalkTargetMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 69 - "HandoverCoordinatorTest"
Cohesion: 0.21
Nodes (4): FinalMarker, Installed, Ready, HandoverCoordinatorTest

### Community 70 - ".reason"
Cohesion: 0.06
Nodes (10): ClientSyncReceiver, ExecutionSnapshot, SelectedRoots, ClientSyncReceiverTest, ExecutionSourceTest, Setup, Fixtures, ManifestBuilderTest (+2 more)

### Community 71 - "ConsolidationHold"
Cohesion: 0.15
Nodes (5): ConsolidationReservations, ConsolidationHold, ConsolidationStopProposal, ReadinessBinding, ConsolidationReservationCompositionTest

### Community 72 - "CacheMetadata"
Cohesion: 0.14
Nodes (3): CacheMetadata, Header, CacheMetadataTest

### Community 73 - "env"
Cohesion: 0.13
Nodes (27): steps, steps, BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME (+19 more)

### Community 74 - "Publication"
Cohesion: 0.50
Nodes (4): Publication, ACTIVE, COMMITTING, RETIRED

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.10
Nodes (5): TokenBucket, CoWorldServer, RedstoneRuleGate, ServerSyncCoordinator, Session

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.17
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 78 - "BandSummary"
Cohesion: 0.12
Nodes (8): BandSummary, AnswerKind, FLAG, LEVEL, UNKNOWN, Fact, Proposed, Shape

### Community 81 - "Chunk"
Cohesion: 0.09
Nodes (20): BorderBandIndex, Boundary, Chunk, Detection, Revision, Status, MISSING, STALE (+12 more)

### Community 82 - ".committedBytes"
Cohesion: 0.09
Nodes (6): SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsageTest

### Community 84 - "ManifestValidatorTest"
Cohesion: 0.17
Nodes (3): ManifestValidator, Verdict, ManifestValidatorTest

### Community 85 - "Position"
Cohesion: 0.08
Nodes (13): BandSteps, Bands, Position, UnsupportedDependency, Dependency, Node, VanillaConductorRule, Output (+5 more)

### Community 86 - "OwnershipSessions"
Cohesion: 0.17
Nodes (4): HandoverPeers, OwnershipSessions, HandoverPeersTest, OwnershipSessionsTest

### Community 87 - "RngCaptureTest"
Cohesion: 0.06
Nodes (10): RngCapture, Partition, PartitionState, PositionRandom, State, ChunkSnapshotCaptureTest, RngCaptureTest, LegacyRandomSource (+2 more)

### Community 88 - "CachePublisher"
Cohesion: 0.13
Nodes (3): CachePublisher, SimpleFileVisitor<>, CachePublisherTest

### Community 89 - "CycleEnvelopeCodec"
Cohesion: 0.06
Nodes (9): ResendHistory, CycleEnvelopeCodec, Limits, Reader, CycleResendHistory, Batch, CycleEnvelopeCodecTest, Raw (+1 more)

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.24
Nodes (8): Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt, Stalled

### Community 91 - "Classified"
Cohesion: 0.12
Nodes (15): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+7 more)

### Community 92 - "land"
Cohesion: 0.09
Nodes (26): needs, permissions, runs-on, timeout-minutes, concurrency, cancel-in-progress, group, if (+18 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.08
Nodes (26): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Encoding and restore, Entities and AI, `extra.block_events`, Fail-closed rules (+18 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.10
Nodes (15): InputApplier, Outcome, APPLIED, RETIRED, TICK_NOT_ADVANCING, InputReplayWindow, CausePage, Offer (+7 more)

### Community 97 - "ManifestEntry"
Cohesion: 0.08
Nodes (5): ManifestEntry, RuntimeArtifact, SyncManifest, ManifestEntryTest, SyncManifestTest

### Community 98 - "History"
Cohesion: 0.04
Nodes (49): DeltaProducer, Produced, HeartbeatEmitter, Emitted, CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED (+41 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 104 - "ResidentChunkLightBoundary.java"
Cohesion: 0.09
Nodes (8): ChunkLightRestore, Layer, ResidentChunkLightBoundary, Access, View, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 105 - ".acceptSession"
Cohesion: 0.12
Nodes (8): SessionManager, Session, UpdateResult, ACCEPTED, OUT_OF_RANGE, STALE_SEQUENCE, UNKNOWN_SESSION, SessionManagerTest

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - "Limits"
Cohesion: 0.10
Nodes (5): CanonicalReader, Limits, ResidentChunkSnapshotInstall, ExpectedBaseline, CanonicalReaderTest

### Community 109 - "ResidentOutputCycleFactsTest"
Cohesion: 0.06
Nodes (11): ResidentChunkSourceDriver, Attempt, Baseline, CheckedUnchanged, Output, Pending, Sink, ResidentChunkSourceOutputStaging (+3 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 111 - ".stage"
Cohesion: 0.09
Nodes (7): BlockSnapshotRestore, ChunkSectionRestore, ResidentChunkBiomeRestore, Change, BlockSnapshotRestoreTest, ChunkSectionRestoreTest, HolderOwner<>

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 115 - "SubServerLifecycle"
Cohesion: 0.09
Nodes (7): SubServerLifecycle, LinkFactory, Log, SubServerTpsMeter, Sample, SubServerLifecycleTest, java.io.InputStream

### Community 116 - "AdmittedDelta"
Cohesion: 0.10
Nodes (13): RemoteChunkApplier, Outcome, APPLIED, FAILED, NOTHING_PENDING, RETIRED, AdmittedDelta, State (+5 more)

### Community 117 - "SnapshotEnvelopeBatch"
Cohesion: 0.08
Nodes (10): BlockEventCapture, ResidentChunkBlockRestore, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow (+2 more)

### Community 119 - "ConsolidationScopeProjectionTest"
Cohesion: 0.22
Nodes (4): Scope, ConsolidationScopeProjection, HeldMember, ConsolidationScopeProjectionTest

### Community 120 - ".resolve"
Cohesion: 0.11
Nodes (13): EntityGroupMath, Component, Leash, Node, Position, Riding, Topology, EntityOwnershipTracker (+5 more)

### Community 121 - "CompositeBehaviorMixin.java"
Cohesion: 0.15
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 122 - "HandoverCoordinator"
Cohesion: 0.15
Nodes (7): HandoverCoordinator, Inbound, Outbound, Peer, PendingAbort, StopEligibility, Unconfirmed

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.08
Nodes (4): EntityCapture, CreeperSwelling, Overlay, EntityCaptureTest

### Community 126 - "ClaimRoundsTest"
Cohesion: 0.20
Nodes (5): ClaimRounds, Facts, Seed, ClaimRoundsTest, FakeFacts

### Community 127 - "CanonicalWriter"
Cohesion: 0.06
Nodes (7): BlockCapture, CanonicalNbt, CanonicalWriter, CompoundFrame, Frame, ListFrame, BlockCaptureTest

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 131 - ".field"
Cohesion: 0.09
Nodes (3): GoalCoverage, GoalField, GoalCoverageTest

### Community 132 - "LedgerBackedArbitrationTest"
Cohesion: 0.17
Nodes (4): LedgerBackedArbitration, MemberSample, Sample, LedgerBackedArbitrationTest

### Community 134 - "SyncAllowance"
Cohesion: 0.09
Nodes (8): CacheEvictor, Result, CacheUseIndex, AtomicMove, SpaceProbe, State, SyncAllowance, CacheEvictorTest

### Community 136 - "HandoverRelayTest"
Cohesion: 0.08
Nodes (3): HandoverRelay, SubServerHandoverRelayTest, HandoverRelayTest

### Community 137 - "RedstoneSetGraphTest"
Cohesion: 0.12
Nodes (5): Coverage, PARTIAL, UNBOUNDED, Component, RedstoneSetGraphTest

### Community 138 - ".startHandshake"
Cohesion: 0.14
Nodes (6): JoinOutcome, BOUND, NOT_LIVE, NOT_PAIRED, ClientSettings, HelloSender

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.20
Nodes (3): FixedChunkCycleRetention, Result, FixedChunkCycleRetentionTest

### Community 140 - "CoWorldCommon"
Cohesion: 0.09
Nodes (19): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Server ownership tests, Server package, Shared tests (+11 more)

### Community 141 - "net.minecraft.core.BlockPos"
Cohesion: 0.08
Nodes (6): NativeScheduledRandom, Access, Claim, Partitions, NativeScheduledRandomMixin, NativeScheduledRandomTest

### Community 145 - ".declaredCache"
Cohesion: 0.22
Nodes (3): ClientNetworkBridge, SubServerHandoverRelay, Link

### Community 147 - "ConsolidationAttemptLedgerTest"
Cohesion: 0.15
Nodes (5): CancelEvidence, Disarmed, Resumed, Suppressed, ConsolidationAttemptLedgerTest

### Community 149 - "PublishedLightGate"
Cohesion: 0.16
Nodes (4): PublishedLightGate, Access, Busy, NativeLightPublicationMixin

### Community 161 - "ReleaseAppTests"
Cohesion: 0.15
Nodes (7): CheckedArtifact, Plan, stage_build(), stage_ref(), ReleaseAppTests, check(), invoke()

### Community 163 - ".rejects"
Cohesion: 0.08
Nodes (5): FinalState, Offer, CacheDeclarationTest, Check, HandoverPacketsTest

### Community 164 - "org.junit.jupiter.api.Test"
Cohesion: 0.05
Nodes (7): ClientSettingsTest, ResendHistoryTest, SubServerTpsMeterTest, CycleResendHistoryTest, BandTokensTest, ChunkCatchUpSessionTest, NativePistonProposalAdapterTest

### Community 165 - "VanillaPistonMoveRuleTest"
Cohesion: 0.08
Nodes (11): Footprint, Move, VanillaPistonMoveRule, Deferral, DeferralOutcome, DEFER, PROCEED, UNRESOLVED (+3 more)

### Community 166 - ".view"
Cohesion: 0.13
Nodes (13): ArbitrationRoundReservations, Round, ConsolidationOccupancy, HELD, MemberView, Reservation, ReservationStatus, ACTIVE (+5 more)

### Community 181 - "CacheEvictionFlow"
Cohesion: 0.18
Nodes (4): CacheEvictionFlow, Pass, Settlement, CacheEvictionInventory

### Community 182 - "NativePistonProposalAdapter.java"
Cohesion: 0.28
Nodes (5): NativePistonProposalAdapter, Proposal, VanillaPistonMoveFootprint, Refused, Result

### Community 201 - "CacheDirectoryManager"
Cohesion: 0.09
Nodes (5): CacheDirectoryManager, Pin, PreparedRevision, VerifiedRevision, CacheDirectoryManagerTest

### Community 203 - "PingMonitor"
Cohesion: 0.12
Nodes (4): PingMonitor, HandBackRequest, SustainedPingCounter, SustainedPingCounterTest

### Community 204 - "SubServerTransport"
Cohesion: 0.14
Nodes (3): SubServerTransport, SubServerTransportSocketTest, SubServerTransportTest

### Community 205 - "ChestInventoryRestore.java"
Cohesion: 0.14
Nodes (4): ChestInventoryRestore, Level, ChestInventoryRestoreTest, Block entities: canonical data hygiene

### Community 206 - "FieldAccessor"
Cohesion: 0.08
Nodes (7): AdapterAccessor, FieldAccessor, MethodAccessor, Mismatch, Timing, AdapterAccessorTest, Fixture

### Community 208 - "Answer"
Cohesion: 0.11
Nodes (6): Answer, Flag, Unknown, BandSummaryCodec, BandFactSource, BandFactSource

### Community 209 - "ChunkHashComparerTest"
Cohesion: 0.18
Nodes (10): ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP, Frontier (+2 more)

### Community 210 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 211 - ".fail"
Cohesion: 0.09
Nodes (3): PublishedLightGateTest, BorderBandIndexTest, ResidentPositionCoverageTest

### Community 213 - "AdapterManifestLoader"
Cohesion: 0.19
Nodes (6): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader

### Community 215 - "SnapshotAdapter"
Cohesion: 0.10
Nodes (4): SnapshotCaptureGameTest, NativeScheduledTickBoundary, SnapshotAdapter, NativeScheduledTickBoundaryTest

### Community 217 - "Offer"
Cohesion: 0.16
Nodes (9): Attempt, Fence, Offer, Phase, PREPARING, READY, STOP_REQUESTED, STOPPED (+1 more)

### Community 243 - ".applyNextAtPausedTickTail"
Cohesion: 0.12
Nodes (6): CanonicalChunkHasher, ResidentChunkDeltaInstall, SlotState, ANDESITE, STONE, CanonicalChunkHasherTest

### Community 254 - "InputFrontierBindingTest"
Cohesion: 0.21
Nodes (5): InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest, ValueCodec<Chunk>

### Community 256 - "InputWatermark"
Cohesion: 0.16
Nodes (3): Decoded, InputWatermark, OutsideInputsTest

### Community 268 - "SyncIdentity"
Cohesion: 0.14
Nodes (5): CacheEvictionOrder, Ranked, UseReader, SyncIdentity, CacheEvictionInventoryTest

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.18
Nodes (5): VisibilityMemoryAccess, VisibilityMemoryCapture, SetHiddenStateMixin, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 283 - "ModStateVetoEvidenceTest"
Cohesion: 0.26
Nodes (4): ModStateVetoEvidence, Applicability, Scope, ModStateVetoEvidenceTest

### Community 288 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 291 - "Boundary"
Cohesion: 0.10
Nodes (5): Boundary, Scope, ChunkCatchUpSession, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 294 - "SyncAdmission"
Cohesion: 0.09
Nodes (9): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+1 more)

### Community 300 - "CoWorldServer.java"
Cohesion: 0.06
Nodes (6): CoWorldDefaults, ProtocolVersion, RedstonePackets, Hello, SimulationDistanceUpdate, CoWorldLog

### Community 302 - "InputScope"
Cohesion: 0.18
Nodes (4): InputDelivery, InputScope, InputSequencer, Action

### Community 305 - "CoWorldLog"
Cohesion: 0.09
Nodes (5): CoWorldClientClient, CoWorldLog, CoWorldLog, CoWorldLogTest, Notes

### Community 306 - "Reason"
Cohesion: 0.29
Nodes (7): Reason, INTACT, MISSING_FILE, NO_RECORD, OTHER_DIRECTORY, UNREADABLE, WRONG_LENGTH

### Community 309 - "Stage"
Cohesion: 0.22
Nodes (9): Stage, ACTIVE, CLOSED, FAILED, HAND_BACK_SHUTDOWN, HANDOVER, NEGOTIATION, STARTUP_WITHOUT_OWNERSHIP (+1 more)

### Community 310 - "Face"
Cohesion: 0.29
Nodes (7): Face, DOWN, EAST, NORTH, SOUTH, UP, WEST

### Community 313 - "Query"
Cohesion: 0.40
Nodes (5): Query, CONDUCTOR, DIRECT_SIGNAL, SIGNAL, SUPPORT

### Community 314 - "SyncFilePart"
Cohesion: 0.11
Nodes (3): SyncCacheStatus, SyncFilePart, SyncWireTest

### Community 321 - "OwnershipSpine"
Cohesion: 0.25
Nodes (3): TpsGuard, OwnershipSpine, OwnershipSpineTest

### Community 323 - "SubServerProcess"
Cohesion: 0.09
Nodes (8): SubServerLauncher, SubServerProcess, Launcher, Limits, Waiter, Plan, SubServerLauncherTest, SubServerProcessTest

### Community 336 - ".replaceAtPausedTickTail"
Cohesion: 0.11
Nodes (7): ChunkTerrainRestore, Staged, ResidentChunkMetadataRestore, MapRows, ChunkTerrainRestoreTest, ResidentChunkMetadataRestoreTest, `extra` chunk metadata

### Community 341 - "CacheDeclaration"
Cohesion: 0.14
Nodes (13): CacheDeclaration, ServerSyncCoordinatorTest, Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema (+5 more)

### Community 344 - ".rejection"
Cohesion: 0.24
Nodes (3): Rejection, RequiredClient, RequiredClientTest

### Community 349 - "ResultBroadcasterTest"
Cohesion: 0.41
Nodes (4): ResultBroadcaster, Plan, Subscriber, ResultBroadcasterTest

### Community 351 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.05
Nodes (29): Group, Ownership, SnapshotEntityGraph, Member, Row, TransferUnit, Proposal, View (+21 more)

### Community 353 - "HandshakeHandler"
Cohesion: 0.08
Nodes (10): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber, Echo (+2 more)

### Community 355 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.09
Nodes (16): NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkSourceTrack, Started, NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED (+8 more)

### Community 356 - "Future ideas"
Cohesion: 0.50
Nodes (4): Cheat detection, Direct client-to-client connection, Future ideas, Half server

### Community 358 - "Reason"
Cohesion: 0.18
Nodes (11): Reason, MATCH, NO_CACHE, OTHER_CACHE_FORMAT, OTHER_CONTENT, OTHER_COWORLD_VERSION, OTHER_HASH_FORMAT, OTHER_MINECRAFT_VERSION (+3 more)

### Community 363 - "Testing"
Cohesion: 0.67
Nodes (3): How a test looks, In-game tests, Testing

### Community 369 - "Handshake"
Cohesion: 0.22
Nodes (9): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Required client (+1 more)

### Community 375 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 379 - "Border-only connection detection"
Cohesion: 0.11
Nodes (18): Band facts, Band state tokens in 26.3, Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Claim rounds over the topology, Conductor status in 26.3, Dependency-rule requirements (+10 more)

### Community 382 - "`random` compound"
Cohesion: 0.29
Nodes (7): Capture and restore, Exact encoding, Narrow native routing, Partition model, `random` compound, Tests, Verified native shape

### Community 383 - "State"
Cohesion: 0.40
Nodes (5): State, LAUNCHING, NEW, STARTED, STOPPED

## Knowledge Gaps
- **192 isolated node(s):** `BOUND`, `NOT_PAIRED`, `NOT_LIVE`, `INTACT`, `NO_RECORD` (+187 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 1087 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **219 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `net.minecraft.network.FriendlyByteBuf`, `.ready`, `TopologyChangeDecisionTest`, `net.minecraft.network.protocol.common.custom.CustomPacketPayload`, `ClaimArbiter`, `Assignment`, `VanillaDirectedSignalRuleTest`, `OwnershipLedger`, `ConsolidationCornerReservationCompositionTest.java`, `Attempt`, `HandBackTrackerTest`, `HandoverCoordinatorTest`, `ConsolidationHold`, `net.minecraft.nbt.ListTag`, `Chunk`, `Classified`, `Snapshot adapter`, `History`, `Limits`, `SnapshotEnvelopeBatch`, `ConsolidationScopeProjectionTest`, `net.minecraft.nbt.CompoundTag`, `ClaimRoundsTest`, `AdapterManifestTest`, `LedgerBackedArbitrationTest`, `HandoverRelayTest`, `ConsolidationAttemptLedgerTest`, `ConsolidationSourcePlannerTest`, `.rejects`, `VanillaPistonMoveRuleTest`, `.view`, `Offer`, `.applyNextAtPausedTickTail`, `ModStateVetoEvidenceTest`, `ConsolidationStopProposalTest`, `ConsolidationCornerReservationCompositionTest`, `SnapshotEntityGraphTest`, `list`?**
  _High betweenness centrality (0.023) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `BOUND`, `NOT_PAIRED`, `NOT_LIVE` to the rest of the system?**
  _192 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ResidentBorderBandCaptureTest` be split into smaller, more focused modules?**
  _Cohesion score 0.10465819721718088 - nodes in this community are weakly interconnected._
- **Why does `SyncManifest` connect `ManifestEntry` to `net.minecraft.network.FriendlyByteBuf`, `uuid`, `CachePins`, `net.minecraft.network.protocol.common.custom.CustomPacketPayload`, `ClientSyncBridge`, `.reason`, `ServerSyncCoordinator`, `.prepare`, `CachePublisher`, `ClientSyncBridgeTest`, `assertequals`, `CoWorldPackets`, `CacheDirectoryManager`, `SyncAdmission`, `SyncFilePart`, `CacheDeclaration`, `net.minecraft.world.level.ChunkPos`?**
  _High betweenness centrality (0.018) - this node is a cross-community bridge._
- **Are the 3 inferred relationships involving `Position` (e.g. with `.pack()` and `.unpack()`) actually correct?**
  _`Position` has 3 INFERRED edges - model-reasoned connections that need verification._
- **Should `CacheUseIndexTest` be split into smaller, more focused modules?**
  _Cohesion score 0.13970588235294118 - nodes in this community are weakly interconnected._