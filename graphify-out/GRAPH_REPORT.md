# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 462 files · ~301,627 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 8172 nodes · 31549 edges · 384 communities (172 shown, 212 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 3007 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `40c16abe`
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
- .prepare
- Reader
- dry_run
- Fact
- arraylist
- Ownership handover
- BrainCaptureTest
- Offer
- Decline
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
- .requireSamePlainMetadata
- VanillaDirectedSignalRuleTest
- BandFactsTest
- Handshake
- net.minecraft.nbt.Tag
- OwnershipLedger
- Family
- .around
- ResidentChunkDeltaBindingTest
- CacheMetadata
- VanillaRepeaterComparatorRuleTest
- Attempt
- .loadOrCreate
- CacheCompatibilityValidatorTest
- HandBackTrackerTest
- ScheduledTickCapture
- SyncFilePart
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- .project
- HandoverCoordinatorTest
- .write
- ConsolidationHold
- SyncIdentity
- with
- SyncAttempt
- ServerSyncCoordinator
- CacheEvictionGuardTest
- Revision
- BorderTopology
- ResidentPositionCoverage.java
- .reason
- Chunk
- .committedBytes
- .prepare
- CompositeBehaviorMixin.java
- Position
- CompletedCyclesTest
- list
- CachePublisher
- CycleEnvelopeCodec
- ChunkDeltaReceiver
- Classified
- release.yml
- SubServerLinkTest
- Snapshot adapter
- AdmittedDeltaTest
- InputDelivery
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
- ResidentChunkSourceDriver
- Bugs
- ChunkSectionRestoreTest
- .revisionId
- CacheEvictionFlowTest
- VillagerBehaviorCapture
- SubServerLifecycle
- State
- BlockEventCapture
- ConsolidationScopeProjectionTest
- .resolve
- HandshakeHandler
- HandoverCoordinator
- Hosted release App pilot proposal, not started
- SensingCapture
- net.minecraft.nbt.CompoundTag
- ChunkDeltaReceiverTest
- CanonicalWriter
- CoWorld Handshake
- OneShotAccess
- AdapterManifestTest
- .get
- BandTokens
- .create
- RngCaptureTest
- Border-only connection detection
- RedstoneSetGraphTest
- ClientNetworkBridge.java
- FixedChunkCycleRetentionTest
- CoWorldCommon
- net.minecraft.util.RandomSource
- MultiBorderPreviewTest
- .of
- SyncSendLedger
- .view
- assertequals
- .encode
- PublishedLightGate
- ConsolidationSourcePlannerTest
- ResidentOutputCycleFactsTest
- .rejects
- CanonicalWriterTest
- VanillaPistonMoveRuleTest
- SnapshotEntityGraphTest
- Partitions
- SubServerAgent
- CacheEvictionFlow
- ModStateVetoEvidenceTest
- TokenBucketTest
- CacheDirectoryManager
- SubServerTransport
- SnapshotEnvelopeBatch
- FieldAccessor
- net.minecraft.world.level.block.state.BlockState
- Boundary
- .bind
- SnapshotEntityGraph
- .fail
- FixedChunkCycleEnvelopeTest
- SyncAdmission
- PathCapture
- CoWorldLog
- net.minecraft.world.level.ChunkPos
- VanillaDustRuleTest
- CacheDeclaration
- OneShotFixture
- UnknownRandomSource
- State
- InputFrontierBindingTest
- CanonicalNbtTest
- InputWatermark
- OwnedChunkTickets
- .read
- net.minecraft.world.entity.LivingEntity
- .prepare
- SimulationDistanceUpdateTest
- env
- ExtraCapture
- DeltaProducerTest
- Ownership
- NavigationCapture
- Refusal
- AdapterManifestLoader
- org.junit.jupiter.api.Test
- WorldRoots
- ObservedStopProjectionTest
- check
- SnapshotAdapter
- ChunkHashComparerTest
- .stage
- HistoryBoundary
- FakeChild
- Stage
- Raw
- InputApplierTest
- ConsolidationCornerReservationCompositionTest
- ExecutionSource
- SyncCacheStatus
- CycleResendAdmissionTest
- SubServerProcess
- CoWorldServer
- HeartbeatEmitterTest
- SustainedPingCounterTest
- HandshakeClientGameTest.java
- .replaceAtPausedTickTail
- VanillaObserverRuleTest
- land
- .stage
- .rejection
- net.minecraft.nbt.ListTag
- .checkStandaloneData
- ResultBroadcasterTest
- CycleResendHistory
- RngCapture
- CanonicalReader
- net.minecraft.core.BlockPos
- Future ideas
- .vanillaFamilies
- .project
- ConsolidationCancellationWorkTest
- CoWorldServer.java
- Face
- RemoteChunkApplierTest
- PiglinAiMixin.java
- SourceHandoverFenceTest
- Query
- ConsolidationStopProposalTest
- ResendHistoryTest
- `random` compound
- Reason
- Initial sync
- Phase
- Phase
- NodeType
- CancelStatus
- DeferralOutcome
- ChildMain
- Testing

## God Nodes (most connected - your core abstractions)
1. `Position` - 204 edges
2. `TransferUnit` - 202 edges
3. `OwnershipLedger` - 136 edges
4. `ManifestEntry` - 119 edges
5. `Chunk` - 117 edges
6. `CanonicalWriter` - 115 edges
7. `Boundary` - 115 edges
8. `SyncManifest` - 112 edges
9. `History` - 98 edges
10. `SyncIdentity` - 88 edges

## Surprising Connections (you probably didn't know these)
- `Exchange` --references--> `CoWorldPackets`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Compatibility and cache validity` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Band state tokens in 26.3` --references--> `BandTokens`  [INFERRED]
  docs/redstone.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/redstone/BandTokens.java
- ``subTickCount`` --references--> `TransferUnit`  [INFERRED]
  docs/adapter.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/types/TransferUnit.java
- `Server package` --references--> `CoWorldServer`  [INFERRED]
  docs/folder-structure.md → CoWorld/src/main/java/gladiatorsarius/coworld/server/CoWorldServer.java

## Import Cycles
- None detected.

## Communities (384 total, 212 thin omitted)

### Community 0 - "ResidentBorderBandCaptureTest"
Cohesion: 0.12
Nodes (4): ResidentBorderBandCapture, Request, ResidentBorderBandCaptureTest, BandFactSource

### Community 1 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.11
Nodes (10): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetWalkTargetFromBlockMemoryMixin, SetWalkTargetFromLookTargetMixin (+2 more)

### Community 3 - "SyncAllowance"
Cohesion: 0.09
Nodes (3): SyncAllowance, CacheUseIndexTest, SyncAllowanceTest

### Community 5 - "with"
Cohesion: 0.06
Nodes (47): defaults, runs-on, steps, defaults, runs-on, steps, defaults, runs-on (+39 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.10
Nodes (5): BlockEntityCapture, PistonState, ChunkBlockEntityRestore, BlockEntityCaptureTest, ChunkBlockEntityRestoreTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "Facts"
Cohesion: 0.14
Nodes (3): Boundary, Facts, FixedChunkCycleFactsTest

### Community 9 - "Single implementation list"
Cohesion: 0.10
Nodes (21): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+13 more)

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
Cohesion: 0.17
Nodes (4): CacheUseIndex, AtomicMove, SpaceProbe, State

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

### Community 19 - ".prepare"
Cohesion: 0.18
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Fact"
Cohesion: 0.06
Nodes (12): Answer, Flag, Unknown, Fact, BandFactSource, PlannedFact, UnreadableFacts, VanillaBandFacts (+4 more)

### Community 23 - "arraylist"
Cohesion: 0.04
Nodes (7): CoWorldDefaults, SyncPackets, SyncAdmissionResult, ModSetIdentity, SimpleFileVisitor<>, ExecutionRoot, SyncFailure

### Community 24 - "Ownership handover"
Cohesion: 0.22
Nodes (9): Complete-state scope, Messages, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer (+1 more)

### Community 25 - "BrainCaptureTest"
Cohesion: 0.10
Nodes (5): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "Offer"
Cohesion: 0.11
Nodes (6): Abort, Attempt, Boundary, Commit, Offer, OwnershipLedgerTest

### Community 27 - "Decline"
Cohesion: 0.11
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 35 - "CachePins"
Cohesion: 0.13
Nodes (5): CachePins, WriteQueue, CacheEvictionOrderTest, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 37 - "net.minecraft.network.protocol.common.custom.CustomPacketPayload"
Cohesion: 0.09
Nodes (7): Abort, AbortApplied, Boundary, Commit, Frontier, Stop, HandoverWireTest

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 39 - "WorldBootstrapStagingTest"
Cohesion: 0.09
Nodes (6): WorldBootstrapStaging, AfterManifest, SimpleFileVisitor<>, SaveGeneration, SimpleFileVisitor<>, WorldBootstrapStagingTest

### Community 40 - "LedgerBackedArbitrationTest"
Cohesion: 0.07
Nodes (20): ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner (+12 more)

### Community 41 - "Assignment"
Cohesion: 0.07
Nodes (14): CrossingPredictor, Assignment, OwnerLookup, Position, LedgerOwnerLookup, PlayerAuthorityTracker, StandbyChange, TickCompletion (+6 more)

### Community 42 - ".forSave"
Cohesion: 0.15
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

### Community 51 - "VanillaDirectedSignalRuleTest"
Cohesion: 0.06
Nodes (4): CoWorldConfig, CoWorldConfigTest, Setting, VanillaDirectedSignalRuleTest

### Community 52 - "BandFactsTest"
Cohesion: 0.16
Nodes (3): BlockEntityShape, ProposedCell, BandFactsTest

### Community 53 - "Handshake"
Cohesion: 0.22
Nodes (9): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Required client (+1 more)

### Community 54 - "net.minecraft.nbt.Tag"
Cohesion: 0.09
Nodes (6): BrainCapture, LiveMemories, Prepared, EntityMemoryCapture, Binding, MovementBehaviorCapture

### Community 55 - "OwnershipLedger"
Cohesion: 0.10
Nodes (24): ConsolidationAttempts, CancelEvidence, CommitPlan, Endpoint, Group, Id, NativeCommit, Progress (+16 more)

### Community 56 - "Family"
Cohesion: 0.05
Nodes (22): Family, CONDUCTORS, DUST, MODS_NONLOCAL, PISTONS_MOVING_BLOCKS, QUASI_CONNECTIVITY, REPEATERS_COMPARATORS, SIGNAL (+14 more)

### Community 57 - ".around"
Cohesion: 0.16
Nodes (3): TpsGuard, TpsGuardTest, ActiveCacheAreaTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.19
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "CacheMetadata"
Cohesion: 0.14
Nodes (3): CacheMetadata, Header, CacheMetadataTest

### Community 61 - "Attempt"
Cohesion: 0.22
Nodes (6): SourceHandoverFence, Attempt, Boundary, Cancellation, Entry, Frontier

### Community 63 - "CacheCompatibilityValidatorTest"
Cohesion: 0.20
Nodes (4): CacheCompatibilityValidator, Decision, Expectation, CacheCompatibilityValidatorTest

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.10
Nodes (6): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 66 - "SyncFilePart"
Cohesion: 0.14
Nodes (3): SyncFilePart, ClientSyncReceiver, ClientSyncReceiverTest

### Community 67 - "net.minecraft.world.entity.ai.behavior.BehaviorControl"
Cohesion: 0.11
Nodes (7): AcquirePoiMixin, SetClosestHomeAsWalkTargetMixin, SetEntityLookTargetSometimesMixin, SetHiddenStateMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 69 - "HandoverCoordinatorTest"
Cohesion: 0.21
Nodes (4): FinalMarker, Installed, Ready, HandoverCoordinatorTest

### Community 70 - ".write"
Cohesion: 0.19
Nodes (6): ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 71 - "ConsolidationHold"
Cohesion: 0.10
Nodes (10): Cancellation, ConsolidationCancellationWork, ConsolidationReadiness, PreparedRoster, ConsolidationHold, ConsolidationStopProposal, Fence, MemberView (+2 more)

### Community 72 - "SyncIdentity"
Cohesion: 0.10
Nodes (14): ManifestValidator, Reason, INTACT, MISSING_FILE, NO_RECORD, OTHER_DIRECTORY, UNREADABLE, WRONG_LENGTH (+6 more)

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.10
Nodes (11): ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE, COMMITTING (+3 more)

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.14
Nodes (3): RedstoneRuleGate, ServerSyncCoordinator, Session

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.14
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 77 - "Revision"
Cohesion: 0.15
Nodes (13): ConsolidationReservations, Revision, ConsolidationSourcePlanner, Plan, BorderProposal, TopologyChangeDecision, Outcome, CLASSIFIED (+5 more)

### Community 78 - "BorderTopology"
Cohesion: 0.10
Nodes (11): BorderTopology, Band, DimensionStore, BorderBandCaptureDriver, BandCapture, BuildHeight, Outcome, Request (+3 more)

### Community 79 - "ResidentPositionCoverage.java"
Cohesion: 0.14
Nodes (7): NativePistonProposalAdapter, Proposal, ResidentPositionCoverage, Proof, VanillaPistonMoveFootprint, Refused, Result

### Community 80 - ".reason"
Cohesion: 0.14
Nodes (3): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest

### Community 81 - "Chunk"
Cohesion: 0.11
Nodes (15): BorderBandIndex, Boundary, Chunk, Detection, Status, MISSING, STALE, UNSUPPORTED (+7 more)

### Community 82 - ".committedBytes"
Cohesion: 0.13
Nodes (4): CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsageTest

### Community 84 - "CompositeBehaviorMixin.java"
Cohesion: 0.15
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 85 - "Position"
Cohesion: 0.07
Nodes (17): BandSteps, Bands, Position, UnsupportedDependency, Dependency, Node, VanillaConductorRule, Output (+9 more)

### Community 87 - "list"
Cohesion: 0.06
Nodes (8): Change, FixedChunkCycleEnvelope, FixedChunkCycleFacts, ScopeState, CHANGING, FIXED_ACTIVE, PAUSED, ResidentChunkDeltaInstall

### Community 88 - "CachePublisher"
Cohesion: 0.15
Nodes (3): CachePublisher, SimpleFileVisitor<>, CachePublisherTest

### Community 89 - "CycleEnvelopeCodec"
Cohesion: 0.13
Nodes (5): Target, CycleEnvelopeCodec, Envelope, Limits, CycleEnvelopeCodecTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.15
Nodes (8): AdmittedDelta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt, Stalled

### Community 91 - "Classified"
Cohesion: 0.13
Nodes (15): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+7 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "SubServerLinkTest"
Cohesion: 0.09
Nodes (3): Hello, SubServerLinkTest, FlushRecorder

### Community 94 - "Snapshot adapter"
Cohesion: 0.08
Nodes (26): Level, Block entities and pistons, Block entities: canonical data hygiene, Blocks restore staging, Boundary contract, Encoding and restore, `extra.block_events`, Fail-closed rules (+18 more)

### Community 96 - "InputDelivery"
Cohesion: 0.09
Nodes (16): InputApplier, Outcome, APPLIED, RETIRED, TICK_NOT_ADVANCING, InputDelivery, InputReplayWindow, CausePage (+8 more)

### Community 97 - "ManifestEntry"
Cohesion: 0.07
Nodes (6): ManifestEntry, RuntimeArtifact, SyncManifest, ManifestEntryTest, SyncManifestTest, SyncWireTest

### Community 98 - "History"
Cohesion: 0.04
Nodes (33): DeltaProducer, Produced, CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL (+25 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.26
Nodes (4): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest

### Community 104 - "ResidentChunkLightBoundary.java"
Cohesion: 0.10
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
Cohesion: 0.13
Nodes (4): Limits, ResidentChunkSnapshotInstall, ExpectedBaseline, CanonicalReaderTest

### Community 109 - "ResidentChunkSourceDriver"
Cohesion: 0.10
Nodes (11): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+3 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 111 - "ChunkSectionRestoreTest"
Cohesion: 0.14
Nodes (5): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, ChunkSectionRestoreTest, HolderOwner<>

### Community 112 - ".revisionId"
Cohesion: 0.11
Nodes (6): ClientSyncBridge, Offer, Play, Retention, ClientSyncBridgeTest, Link

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.15
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 115 - "SubServerLifecycle"
Cohesion: 0.11
Nodes (6): SubServerLifecycle, LinkFactory, SubServerTpsMeter, Sample, SubServerLifecycleTest, java.io.InputStream

### Community 116 - "State"
Cohesion: 0.33
Nodes (6): State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 119 - "ConsolidationScopeProjectionTest"
Cohesion: 0.22
Nodes (4): Scope, ConsolidationScopeProjection, HeldMember, ConsolidationScopeProjectionTest

### Community 120 - ".resolve"
Cohesion: 0.10
Nodes (15): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+7 more)

### Community 121 - "HandshakeHandler"
Cohesion: 0.06
Nodes (14): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingMonitor, HandBackRequest (+6 more)

### Community 122 - "HandoverCoordinator"
Cohesion: 0.15
Nodes (7): HandoverCoordinator, Inbound, Outbound, Peer, PendingAbort, StopEligibility, Unconfirmed

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.09
Nodes (4): EntityCapture, CreeperSwelling, Overlay, EntityCaptureTest

### Community 127 - "CanonicalWriter"
Cohesion: 0.06
Nodes (7): BlockCapture, CanonicalNbt, CanonicalWriter, CompoundFrame, Frame, ListFrame, BlockCaptureTest

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - "OneShotAccess"
Cohesion: 0.15
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 131 - ".get"
Cohesion: 0.10
Nodes (3): GoalCoverage, GoalField, GoalCoverageTest

### Community 132 - "BandTokens"
Cohesion: 0.10
Nodes (3): BandTokens, LinkedHashMap<>, BandTokensTest

### Community 134 - ".create"
Cohesion: 0.18
Nodes (3): CacheEvictor, Result, CacheEvictorTest

### Community 136 - "Border-only connection detection"
Cohesion: 0.11
Nodes (18): Band facts, Band state tokens in 26.3, Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Conductor status in 26.3, Dependency-rule requirements, Dust status in 26.3 (+10 more)

### Community 138 - "ClientNetworkBridge.java"
Cohesion: 0.12
Nodes (5): ClientNetworkBridge, ClientSettings, HelloSender, SimulationDistanceSender, SimulationDistanceSenderTest

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.20
Nodes (3): FixedChunkCycleRetention, Result, FixedChunkCycleRetentionTest

### Community 140 - "CoWorldCommon"
Cohesion: 0.09
Nodes (19): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Server ownership tests, Server package, Shared tests (+11 more)

### Community 141 - "net.minecraft.util.RandomSource"
Cohesion: 0.15
Nodes (4): NativeScheduledRandom, Access, Claim, NativeScheduledRandomTest

### Community 144 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 145 - ".view"
Cohesion: 0.20
Nodes (3): ArbitrationRoundReservations, Round, ArbitrationRoundReservationsTest

### Community 149 - "PublishedLightGate"
Cohesion: 0.12
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, NativeScheduledRandomMixin

### Community 163 - ".rejects"
Cohesion: 0.06
Nodes (7): FinalState, Offer, OwnerRef, CacheDeclarationTest, Check, CoWorldPacketsValidationTest, HandoverPacketsTest

### Community 165 - "VanillaPistonMoveRuleTest"
Cohesion: 0.08
Nodes (6): Footprint, Move, Deferral, NativePistonProposalAdapterTest, VanillaPistonMoveFootprintTest, VanillaPistonMoveRuleTest

### Community 167 - "Partitions"
Cohesion: 0.16
Nodes (3): Partition, Partitions, PositionRandom

### Community 181 - "CacheEvictionFlow"
Cohesion: 0.28
Nodes (3): CacheEvictionFlow, Pass, Settlement

### Community 182 - "ModStateVetoEvidenceTest"
Cohesion: 0.26
Nodes (4): ModStateVetoEvidence, Applicability, Scope, ModStateVetoEvidenceTest

### Community 201 - "CacheDirectoryManager"
Cohesion: 0.12
Nodes (3): CacheDirectoryManager, Pin, CacheDirectoryManagerTest

### Community 204 - "SubServerTransport"
Cohesion: 0.20
Nodes (3): SubServerTransport, SubServerTransportSocketTest, SubServerTransportTest

### Community 205 - "SnapshotEnvelopeBatch"
Cohesion: 0.11
Nodes (8): ChestInventoryRestore, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow, TickRows

### Community 206 - "FieldAccessor"
Cohesion: 0.07
Nodes (7): AdapterAccessor, FieldAccessor, MethodAccessor, Mismatch, Timing, AdapterAccessorTest, Fixture

### Community 207 - "net.minecraft.world.level.block.state.BlockState"
Cohesion: 0.13
Nodes (5): BandFactCanary, Declaration, Drift, ProbeGetter, BandFactCanaryTest

### Community 208 - "Boundary"
Cohesion: 0.13
Nodes (10): ChunkCatchUp, Boundary, Delta, Scope, ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED (+2 more)

### Community 210 - "SnapshotEntityGraph"
Cohesion: 0.17
Nodes (9): SnapshotEntityGraph, Member, Row, Goal, Accessors and mixins, Entities and AI, Goal-class coverage, Persisted vs transient (+1 more)

### Community 211 - ".fail"
Cohesion: 0.18
Nodes (3): Candidate, PublishedLightGateTest, ResidentPositionCoverageTest

### Community 213 - "SyncAdmission"
Cohesion: 0.14
Nodes (7): SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 215 - "CoWorldLog"
Cohesion: 0.11
Nodes (4): CoWorldClientClient, CoWorldLog, CoWorldLogTest, Notes

### Community 217 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.04
Nodes (35): TransferUnit, Phase, ACTIVE, COMPLETE, GRACE, RECOVERY, RETURNING, HELD (+27 more)

### Community 239 - "CacheDeclaration"
Cohesion: 0.14
Nodes (14): CacheDeclaration, ServerSyncCoordinatorTest, 9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create), Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities (+6 more)

### Community 254 - "InputFrontierBindingTest"
Cohesion: 0.17
Nodes (6): InputFrontierBinding, Candidate, CompletedState, Decoded, InputFrontierBindingTest, ValueCodec<Chunk>

### Community 256 - "InputWatermark"
Cohesion: 0.14
Nodes (5): InputScope, InputSequencer, Action, InputWatermark, OutsideInputsTest

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 280 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 284 - "Ownership"
Cohesion: 0.18
Nodes (4): Suppressed, Reclaim, Ownership, ConsolidationAttemptLedgerTest

### Community 288 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 289 - "AdapterManifestLoader"
Cohesion: 0.19
Nodes (6): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader

### Community 291 - "org.junit.jupiter.api.Test"
Cohesion: 0.05
Nodes (8): ClientSettingsTest, SubServerTpsMeterTest, CycleResendHistoryTest, ProtocolVersionTest, ChunkCatchUpSessionTest, SyncAdmissionTest, BorderBandIndexTest, VanillaObserverRearNotificationRuleTest

### Community 294 - "WorldRoots"
Cohesion: 0.21
Nodes (3): WorldRoot, WorldRoots, WorldRootsTest

### Community 302 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 304 - "SnapshotAdapter"
Cohesion: 0.14
Nodes (3): SnapshotCaptureGameTest, SnapshotAdapter, NativeScheduledTickBoundaryTest

### Community 305 - "ChunkHashComparerTest"
Cohesion: 0.12
Nodes (11): ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP, Frontier (+3 more)

### Community 307 - "HistoryBoundary"
Cohesion: 0.22
Nodes (5): HistoryBoundary, Observation, Receipt, ConsolidationReadinessCompositionTest, ConsolidationReadinessTest

### Community 308 - "FakeChild"
Cohesion: 0.11
Nodes (3): FakeChild, Stdin, GatedStream

### Community 309 - "Stage"
Cohesion: 0.22
Nodes (9): Stage, ACTIVE, CLOSED, FAILED, HAND_BACK_SHUTDOWN, HANDOVER, NEGOTIATION, STARTUP_WITHOUT_OWNERSHIP (+1 more)

### Community 323 - "SubServerProcess"
Cohesion: 0.08
Nodes (14): SubServerLauncher, SubServerProcess, Launcher, Limits, Log, State, LAUNCHING, NEW (+6 more)

### Community 325 - "HeartbeatEmitterTest"
Cohesion: 0.27
Nodes (3): HeartbeatEmitter, Emitted, HeartbeatEmitterTest

### Community 336 - ".replaceAtPausedTickTail"
Cohesion: 0.11
Nodes (7): ChunkTerrainRestore, Staged, ResidentChunkMetadataRestore, MapRows, ChunkTerrainRestoreTest, ResidentChunkMetadataRestoreTest, `extra` chunk metadata

### Community 340 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 341 - ".stage"
Cohesion: 0.34
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 349 - "ResultBroadcasterTest"
Cohesion: 0.41
Nodes (4): ResultBroadcaster, Plan, Subscriber, ResultBroadcasterTest

### Community 352 - "CycleResendHistory"
Cohesion: 0.21
Nodes (3): ResendHistory, CycleResendHistory, Batch

### Community 355 - "net.minecraft.core.BlockPos"
Cohesion: 0.07
Nodes (16): ChunkSnapshotCapture, NativeScheduledTickBoundary, NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkBlockRestore, ResidentChunkSourceTrack (+8 more)

### Community 356 - "Future ideas"
Cohesion: 0.50
Nodes (4): Cheat detection, Direct client-to-client connection, Future ideas, Half server

### Community 358 - ".project"
Cohesion: 0.25
Nodes (3): StoppedReceipt, ObservedStopProjection, StopAttemptBinding

### Community 359 - "ConsolidationCancellationWorkTest"
Cohesion: 0.29
Nodes (4): Disarmed, Resumed, ConsolidationCancellationWorkTest, Fixture

### Community 361 - "CoWorldServer.java"
Cohesion: 0.08
Nodes (5): ProtocolVersion, SubServerLink, LinkException, SimulationDistanceUpdate, CoWorldLog

### Community 362 - "Face"
Cohesion: 0.22
Nodes (7): Face, DOWN, EAST, NORTH, SOUTH, UP, WEST

### Community 363 - "RemoteChunkApplierTest"
Cohesion: 0.15
Nodes (7): RemoteChunkApplier, Outcome, APPLIED, FAILED, NOTHING_PENDING, RETIRED, RemoteChunkApplierTest

### Community 369 - "Query"
Cohesion: 0.29
Nodes (5): Query, CONDUCTOR, DIRECT_SIGNAL, SIGNAL, SUPPORT

### Community 372 - "`random` compound"
Cohesion: 0.29
Nodes (7): Capture and restore, Exact encoding, Narrow native routing, Partition model, `random` compound, Tests, Verified native shape

### Community 373 - "Reason"
Cohesion: 0.18
Nodes (11): Reason, MATCH, NO_CACHE, OTHER_CACHE_FORMAT, OTHER_CONTENT, OTHER_COWORLD_VERSION, OTHER_HASH_FORMAT, OTHER_MINECRAFT_VERSION (+3 more)

### Community 374 - "Initial sync"
Cohesion: 0.20
Nodes (10): Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync, Mod-state policy, Mods, config, runtime and world scope, Order, Purpose (+2 more)

### Community 375 - "Phase"
Cohesion: 0.25
Nodes (8): Phase, ARMED, CANCEL_PENDING, CANCELED, OPEN, REVOKED, STOPPED, SUPPRESSED

### Community 377 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, PREPARING, READY, STOP_REQUESTED, STOPPED

### Community 378 - "NodeType"
Cohesion: 0.67
Nodes (3): NodeType, BLOCK, VIRTUAL_QC

### Community 381 - "CancelStatus"
Cohesion: 0.40
Nodes (5): CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED, NEEDS_NATIVE

### Community 383 - "DeferralOutcome"
Cohesion: 0.50
Nodes (4): DeferralOutcome, DEFER, PROCEED, UNRESOLVED

### Community 386 - "Testing"
Cohesion: 0.67
Nodes (3): How a test looks, In-game tests, Testing

## Knowledge Gaps
- **176 isolated node(s):** `INTACT`, `NO_RECORD`, `UNREADABLE`, `OTHER_DIRECTORY`, `MISSING_FILE` (+171 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 1038 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **212 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `net.minecraft.network.FriendlyByteBuf`, `arraylist`, `Offer`, `TopologyChangeDecisionTest`, `net.minecraft.network.protocol.common.custom.CustomPacketPayload`, `LedgerBackedArbitrationTest`, `Assignment`, `OwnershipLedger`, `Attempt`, `HandBackTrackerTest`, `HandoverCoordinatorTest`, `ConsolidationHold`, `Revision`, `list`, `Classified`, `Snapshot adapter`, `Limits`, `ConsolidationScopeProjectionTest`, `AdapterManifestTest`, `.view`, `assertequals`, `ConsolidationSourcePlannerTest`, `.rejects`, `VanillaPistonMoveRuleTest`, `SnapshotEntityGraphTest`, `ModStateVetoEvidenceTest`, `SnapshotEnvelopeBatch`, `.bind`, `SnapshotEntityGraph`, `Ownership`, `ObservedStopProjectionTest`, `HistoryBoundary`, `ConsolidationCornerReservationCompositionTest`, `net.minecraft.core.BlockPos`, `ConsolidationCancellationWorkTest`, `SourceHandoverFenceTest`, `ConsolidationStopProposalTest`?**
  _High betweenness centrality (0.023) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `INTACT`, `NO_RECORD`, `UNREADABLE` to the rest of the system?**
  _176 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ResidentBorderBandCaptureTest` be split into smaller, more focused modules?**
  _Cohesion score 0.12470588235294118 - nodes in this community are weakly interconnected._
- **Why does `ManifestEntry` connect `ManifestEntry` to `net.minecraft.network.FriendlyByteBuf`, `HelloTest`, `arraylist`, `ManifestBuilder`, `CacheMetadata`, `CacheCompatibilityValidatorTest`, `SyncFilePart`, `.write`, `SyncIdentity`, `.prepare`, `list`, `CachePublisher`, `.of`, `assertequals`, `.rejects`, `CacheDeclaration`?**
  _High betweenness centrality (0.020) - this node is a cross-community bridge._
- **Should `org.spongepowered.asm.mixin.Mixin` be split into smaller, more focused modules?**
  _Cohesion score 0.10756302521008404 - nodes in this community are weakly interconnected._
- **Why does `CacheDeclaration` connect `CacheDeclaration` to `net.minecraft.network.FriendlyByteBuf`, `HelloTest`, `arraylist`, `Handshake`, `CacheMetadata`, `CacheCompatibilityValidatorTest`, `ServerSyncCoordinator`, `list`, `ManifestEntry`, `.revisionId`, `HandshakeHandler`, `ClientNetworkBridge.java`, `.rejects`, `CoWorldServer`, `CoWorldServer.java`?**
  _High betweenness centrality (0.014) - this node is a cross-community bridge._