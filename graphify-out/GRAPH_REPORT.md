# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 459 files · ~300,730 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 8143 nodes · 31473 edges · 368 communities (152 shown, 216 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 2999 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `fa3eb1e4`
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
- TransferUnit
- Decline
- CoWorld
- VanillaConductorRuleTest
- VanillaQuasiConnectivityRuleTest
- TopologyChangeDecisionTest
- .revisionId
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
- BrainCapture
- ConsolidationAttemptLedgerTest
- Family
- .around
- ResidentChunkDeltaBindingTest
- CacheMetadata
- VanillaRepeaterComparatorRuleTest
- Attempt
- .loadOrCreate
- CacheCompatibilityValidatorTest
- HandBackTrackerTest
- .get
- ClientSyncReceiver
- .end
- .project
- HandoverCoordinatorTest
- .write
- ConsolidationHold
- ManifestValidatorTest
- with
- SyncAttempt
- ServerSyncCoordinator
- CacheEvictionGuardTest
- .unsupported
- BorderTopology
- .preflight
- .reason
- Chunk
- .committedBytes
- .prepare
- OneShotFixture
- Position
- org.junit.jupiter.api.Test
- .load
- CachePublisher
- CycleEnvelopeCodecTest
- ChunkDeltaReceiver
- ModStateVetoEvidenceTest
- release.yml
- SubServerLinkTest
- Snapshot adapter
- AdmittedDeltaTest
- InputDelivery
- ManifestEntry
- CompletedCycles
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
- SensingCapture
- EntityCapture
- Boundary
- CanonicalWriter
- CoWorld Handshake
- OneShotStateMixin
- .snapshotEnvelope
- .captureSelector
- BandTokensTest
- .create
- EntityCaptureTest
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
- net.minecraft.nbt.CompoundTag
- java.io.DataOutput
- NativeScheduledRandomMixin.java
- ConsolidationSourcePlannerTest
- Reader
- .rejects
- CanonicalWriterTest
- VanillaPistonMoveRuleTest
- SnapshotEntityGraphTest
- AdapterManifestTest
- SubServerAgent
- CacheEvictionFlow
- InputScope
- TokenBucketTest
- CacheDirectoryManager
- SubServerTransport
- GoalCoverage
- .field
- ConnectionSendMixin.java
- ChunkCatchUpSession
- Partitions
- HandshakeHandler
- .fail
- FixedChunkCycleEnvelopeTest
- SyncWireTest
- PathCapture
- CoWorldLog
- net.minecraft.world.level.ChunkPos
- VanillaDustRuleTest
- RngCaptureTest
- .stage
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
- .declinesUnknownLegacySubclass
- DeltaProducerTest
- VanillaRuleRegistry
- NavigationCapture
- Refusal
- AdapterManifestLoader
- VanillaObserverRearNotificationRuleTest
- Partition
- .tick
- check
- .loadManifest
- ScheduledTickCaptureTest
- .stage
- HistoryBoundary
- FakeChild
- Stage
- .awaitLink
- InputApplierTest
- .installFirstAtPausedTickTail
- SyncAdmission
- BandTokens
- CycleResendAdmissionTest
- SubServerProcess
- CompoundFrame
- HeartbeatEmitterTest
- SustainedPingCounterTest
- History
- ChunkSectionRestoreTest
- VanillaObserverRuleTest
- land
- Output
- .rejection
- list
- .checkStandaloneData
- ResultBroadcasterTest
- SnapshotEntityGraph
- CacheEvictionOrder
- `random` compound
- CanonicalReader
- objects
- Future ideas
- TokenBucket
- State
- BlockSnapshotRestore
- CoWorldServer.java
- AdapterManifestException
- RemoteChunkApplierTest

## God Nodes (most connected - your core abstractions)
1. `Position` - 204 edges
2. `TransferUnit` - 202 edges
3. `OwnershipLedger` - 136 edges
4. `ManifestEntry` - 119 edges
5. `Chunk` - 117 edges
6. `Boundary` - 115 edges
7. `CanonicalWriter` - 113 edges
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

## Communities (368 total, 216 thin omitted)

### Community 0 - "ResidentBorderBandCaptureTest"
Cohesion: 0.12
Nodes (4): ResidentBorderBandCapture, Request, ResidentBorderBandCaptureTest, BandFactSource

### Community 1 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.06
Nodes (20): OneShotAccess, AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, PiglinAiMixin, RandomStrollMixin (+12 more)

### Community 2 - "coremodel.md"
Cohesion: 0.33
Nodes (3): How a test looks, Testing, CoWorld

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
Cohesion: 0.14
Nodes (3): Boundary, Facts, FixedChunkCycleFactsTest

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
Cohesion: 0.17
Nodes (4): CacheUseIndex, AtomicMove, SpaceProbe, State

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.19
Nodes (4): InputSnapshotCodec, Limits, ValueCodec, InputSnapshotCodecTest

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
Cohesion: 0.22
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

### Community 20 - "CycleEnvelopeCodec"
Cohesion: 0.11
Nodes (9): Candidate, Change, Group, Header, Pending, Target, CycleEnvelopeCodec, Envelope (+1 more)

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "net.minecraft.core.BlockPos"
Cohesion: 0.04
Nodes (29): Answer, Flag, Unknown, Face, DOWN, EAST, NORTH, SOUTH (+21 more)

### Community 23 - "uuid"
Cohesion: 0.03
Nodes (15): CoWorldDefaults, CacheDeclaration, ProtocolVersion, Hello, SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart (+7 more)

### Community 24 - "Ownership handover"
Cohesion: 0.22
Nodes (9): Complete-state scope, Messages, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer (+1 more)

### Community 25 - "BrainCaptureTest"
Cohesion: 0.09
Nodes (5): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "TransferUnit"
Cohesion: 0.07
Nodes (29): TransferUnit, OwnershipLedger, Abort, Attempt, Boundary, Chunk, Commit, Committed (+21 more)

### Community 27 - "Decline"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 34 - "TopologyChangeDecisionTest"
Cohesion: 0.17
Nodes (8): Outcome, CLASSIFIED, INCOMPLETE_SAMPLE, RESERVED, STALE_SAMPLE, UNRESOLVED_TOPOLOGY, Result, TopologyChangeDecisionTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 37 - "net.minecraft.network.protocol.common.custom.CustomPacketPayload"
Cohesion: 0.09
Nodes (7): Abort, AbortApplied, Boundary, Commit, Frontier, Stop, HandoverWireTest

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 40 - "LedgerBackedArbitrationTest"
Cohesion: 0.06
Nodes (20): ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner (+12 more)

### Community 41 - "Assignment"
Cohesion: 0.07
Nodes (13): CrossingPredictor, Assignment, OwnerLookup, Position, LedgerOwnerLookup, PlayerAuthorityTracker, StandbyChange, TickCompletion (+5 more)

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

### Community 52 - "BandFactsTest"
Cohesion: 0.16
Nodes (3): BlockEntityShape, ProposedCell, BandFactsTest

### Community 53 - "Handshake"
Cohesion: 0.22
Nodes (9): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Required client (+1 more)

### Community 54 - "BrainCapture"
Cohesion: 0.09
Nodes (6): BrainCapture, LiveMemories, Prepared, EntityMemoryCapture, Binding, MovementBehaviorCapture

### Community 55 - "ConsolidationAttemptLedgerTest"
Cohesion: 0.07
Nodes (20): ConsolidationAttempts, CancelEvidence, Disarmed, Resumed, Suppressed, CommitPlan, Endpoint, Group (+12 more)

### Community 56 - "Family"
Cohesion: 0.09
Nodes (13): Family, CONDUCTORS, DUST, MODS_NONLOCAL, PISTONS_MOVING_BLOCKS, QUASI_CONNECTIVITY, REPEATERS_COMPARATORS, SIGNAL (+5 more)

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

### Community 63 - "CacheCompatibilityValidatorTest"
Cohesion: 0.06
Nodes (27): CanonicalChunkHasher, CacheCompatibilityValidator, Decision, Expectation, Reason, MATCH, NO_CACHE, OTHER_CACHE_FORMAT (+19 more)

### Community 65 - ".get"
Cohesion: 0.10
Nodes (3): ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest

### Community 67 - ".end"
Cohesion: 0.08
Nodes (5): BlockCapture, ChunkSnapshotCapture, ExtraCapture, BlockCaptureTest, ExtraCaptureTest

### Community 69 - "HandoverCoordinatorTest"
Cohesion: 0.21
Nodes (4): FinalMarker, Installed, Ready, HandoverCoordinatorTest

### Community 70 - ".write"
Cohesion: 0.18
Nodes (6): ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 71 - "ConsolidationHold"
Cohesion: 0.11
Nodes (8): Cancellation, ConsolidationCancellationWork, ConsolidationReadiness, PreparedRoster, ConsolidationHold, ConsolidationStopProposal, ReadinessBinding, ConsolidationReservationCompositionTest

### Community 72 - "ManifestValidatorTest"
Cohesion: 0.13
Nodes (10): ManifestValidator, Reason, INTACT, MISSING_FILE, NO_RECORD, OTHER_DIRECTORY, UNREADABLE, WRONG_LENGTH (+2 more)

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.11
Nodes (11): Pin, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE, COMMITTING, RETIRED (+3 more)

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.12
Nodes (4): CoWorldServer, RedstoneRuleGate, ServerSyncCoordinator, Session

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.14
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 77 - ".unsupported"
Cohesion: 0.11
Nodes (5): WorldBootstrapStaging, AfterManifest, SaveGeneration, SimpleFileVisitor<>, WorldManifest

### Community 78 - "BorderTopology"
Cohesion: 0.13
Nodes (8): BorderTopology, BorderBandCaptureDriver, BandCapture, BuildHeight, Outcome, Tracked, BorderTopologyTest, BorderBandCaptureDriverTest

### Community 79 - ".preflight"
Cohesion: 0.17
Nodes (8): NativePistonProposalAdapter, Proposal, ResidentPositionCoverage, Candidate, Proof, VanillaPistonMoveFootprint, Refused, Result

### Community 80 - ".reason"
Cohesion: 0.14
Nodes (3): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest

### Community 81 - "Chunk"
Cohesion: 0.08
Nodes (17): ConsolidationReservations, Boundary, Chunk, Revision, Summary, Band, DimensionStore, Request (+9 more)

### Community 82 - ".committedBytes"
Cohesion: 0.13
Nodes (4): CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsageTest

### Community 83 - ".prepare"
Cohesion: 0.08
Nodes (3): SubServerRuntime, Plan, SubServerRuntimeTest

### Community 84 - "OneShotFixture"
Cohesion: 0.09
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, OneShotFixture

### Community 85 - "Position"
Cohesion: 0.07
Nodes (17): BandSteps, Bands, Position, UnsupportedDependency, Dependency, VanillaConductorRule, Output, DIRECT (+9 more)

### Community 86 - "org.junit.jupiter.api.Test"
Cohesion: 0.05
Nodes (7): ResendHistoryTest, CycleResendHistoryTest, NativeScheduledTickBoundaryTest, ProtocolVersionTest, CacheUseIndexTest, SyncAdmissionTest, NativePistonProposalAdapterTest

### Community 87 - ".load"
Cohesion: 0.16
Nodes (3): CoWorldConfig, CoWorldConfigTest, Setting

### Community 88 - "CachePublisher"
Cohesion: 0.13
Nodes (3): CachePublisher, SimpleFileVisitor<>, CachePublisherTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.25
Nodes (8): Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt, Stalled

### Community 91 - "ModStateVetoEvidenceTest"
Cohesion: 0.09
Nodes (19): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+11 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.07
Nodes (27): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Encoding and restore, Entities and AI, `extra.block_events`, Fail-closed rules (+19 more)

### Community 96 - "InputDelivery"
Cohesion: 0.08
Nodes (17): InputApplier, Outcome, APPLIED, RETIRED, TICK_NOT_ADVANCING, InputDelivery, InputReplayWindow, CausePage (+9 more)

### Community 97 - "ManifestEntry"
Cohesion: 0.09
Nodes (5): ManifestEntry, RuntimeArtifact, SyncManifest, SyncManifestTest, ServerSyncCoordinatorTest

### Community 98 - "CompletedCycles"
Cohesion: 0.06
Nodes (22): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+14 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 104 - "ResidentChunkLightBoundary"
Cohesion: 0.12
Nodes (6): ResidentChunkLightBoundary, Access, View, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 105 - ".acceptSession"
Cohesion: 0.12
Nodes (8): SessionManager, Session, UpdateResult, ACCEPTED, OUT_OF_RANGE, STALE_SEQUENCE, UNKNOWN_SESSION, SessionManagerTest

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 109 - "ResidentOutputCycleFactsTest"
Cohesion: 0.05
Nodes (15): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+7 more)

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
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 115 - "SubServerLifecycle"
Cohesion: 0.11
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

### Community 121 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 122 - "HandoverCoordinator"
Cohesion: 0.15
Nodes (7): HandoverCoordinator, Inbound, Outbound, Peer, PendingAbort, StopEligibility, Unconfirmed

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 126 - "Boundary"
Cohesion: 0.08
Nodes (5): Boundary, Scope, ChunkCatchUpSessionTest, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 128 - "CoWorld Handshake"
Cohesion: 0.07
Nodes (27): Accept and Decline behavior, Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered (+19 more)

### Community 129 - "OneShotStateMixin"
Cohesion: 0.13
Nodes (3): DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 134 - ".create"
Cohesion: 0.18
Nodes (3): CacheEvictor, Result, CacheEvictorTest

### Community 136 - "Border-only connection detection"
Cohesion: 0.12
Nodes (17): Band facts, Band state tokens in 26.3, Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Conductor status in 26.3, Dependency-rule requirements, Dust status in 26.3 (+9 more)

### Community 138 - ".register"
Cohesion: 0.11
Nodes (6): ClientNetworkBridge, ClientSettings, HelloSender, SimulationDistanceSender, ClientSettingsTest, SimulationDistanceSenderTest

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.11
Nodes (6): ResendHistory, CycleResendHistory, Batch, FixedChunkCycleRetention, Result, FixedChunkCycleRetentionTest

### Community 140 - "CoWorldCommon"
Cohesion: 0.09
Nodes (19): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Server ownership tests, Server package, Shared tests (+11 more)

### Community 141 - "net.minecraft.util.RandomSource"
Cohesion: 0.17
Nodes (4): NativeScheduledRandom, Access, Claim, NativeScheduledRandomTest

### Community 144 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 145 - ".view"
Cohesion: 0.13
Nodes (5): ArbitrationRoundReservations, Round, MemberView, ArbitrationRoundReservationsTest, ConsolidationCornerReservationCompositionTest

### Community 146 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.03
Nodes (3): FieldAccessor, ChunkLightRestore, Layer

### Community 147 - "java.io.DataOutput"
Cohesion: 0.11
Nodes (5): CappedBytes, ValueCodec<Chunk>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

### Community 149 - "NativeScheduledRandomMixin.java"
Cohesion: 0.09
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, NativeScheduledRandomMixin

### Community 163 - ".rejects"
Cohesion: 0.05
Nodes (8): FinalState, Offer, OwnerRef, CacheDeclarationTest, Check, CoWorldPacketsValidationTest, HandoverPacketsTest, ManifestEntryTest

### Community 165 - "VanillaPistonMoveRuleTest"
Cohesion: 0.09
Nodes (10): Footprint, Move, Deferral, DeferralOutcome, DEFER, PROCEED, UNRESOLVED, IncompleteProposal (+2 more)

### Community 181 - "CacheEvictionFlow"
Cohesion: 0.20
Nodes (4): CacheEvictionFlow, Pass, Settlement, CacheEvictionInventory

### Community 182 - "InputScope"
Cohesion: 0.25
Nodes (3): InputScope, InputSequencer, Action

### Community 204 - "SubServerTransport"
Cohesion: 0.20
Nodes (3): SubServerTransport, SubServerTransportSocketTest, SubServerTransportTest

### Community 206 - ".field"
Cohesion: 0.08
Nodes (6): AdapterAccessor, MethodAccessor, Mismatch, Timing, AdapterAccessorTest, Fixture

### Community 207 - "ConnectionSendMixin.java"
Cohesion: 0.22
Nodes (3): ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 208 - "ChunkCatchUpSession"
Cohesion: 0.20
Nodes (5): ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 209 - "Partitions"
Cohesion: 0.17
Nodes (3): Partitions, PartitionState, ChunkSnapshotCaptureTest

### Community 210 - "HandshakeHandler"
Cohesion: 0.09
Nodes (6): HandshakeHandler, PingMonitor, HandBackRequest, PingProber, Echo, Pending

### Community 211 - ".fail"
Cohesion: 0.07
Nodes (4): PublishedLightGateTest, BorderBandIndexTest, ResidentPositionCoverageTest, DependencyRuleRegistryTest

### Community 215 - "CoWorldLog"
Cohesion: 0.10
Nodes (5): CoWorldClientClient, CoWorldLog, CoWorldLog, CoWorldLogTest, Notes

### Community 217 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.04
Nodes (35): Frontier, Phase, ACTIVE, COMPLETE, GRACE, RECOVERY, RETURNING, HELD (+27 more)

### Community 254 - "InputFrontierBindingTest"
Cohesion: 0.25
Nodes (4): InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 280 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 288 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 300 - ".tick"
Cohesion: 0.24
Nodes (3): SubServerTpsMeter, Sample, SubServerTpsMeterTest

### Community 302 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 304 - ".loadManifest"
Cohesion: 0.21
Nodes (5): AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

### Community 307 - "HistoryBoundary"
Cohesion: 0.13
Nodes (6): HistoryBoundary, Observation, Receipt, ConsolidationReadinessCompositionTest, ConsolidationReadinessTest, ConsolidationStopProposalTest

### Community 309 - "Stage"
Cohesion: 0.22
Nodes (9): Stage, ACTIVE, CLOSED, FAILED, HAND_BACK_SHUTDOWN, HANDOVER, NEGOTIATION, STARTUP_WITHOUT_OWNERSHIP (+1 more)

### Community 312 - ".installFirstAtPausedTickTail"
Cohesion: 0.19
Nodes (7): ResidentChunkSnapshotInstall, ExpectedBaseline, Level, Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks

### Community 313 - "SyncAdmission"
Cohesion: 0.11
Nodes (9): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+1 more)

### Community 323 - "SubServerProcess"
Cohesion: 0.08
Nodes (10): SubServerLauncher, SubServerProcess, Launcher, Limits, Log, Waiter, SubServerLauncherTest, ChildMain (+2 more)

### Community 324 - "CompoundFrame"
Cohesion: 0.23
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 335 - "History"
Cohesion: 0.10
Nodes (10): DeltaProducer, Produced, HeartbeatEmitter, Emitted, Chunk, Frontier, History, InstalledScope (+2 more)

### Community 336 - "ChunkSectionRestoreTest"
Cohesion: 0.06
Nodes (15): ChunkHeightmapRestore, Layer, ChunkSectionRestore, ChunkTerrainRestore, Staged, ResidentChunkBiomeRestore, Change, ResidentChunkMetadataRestore (+7 more)

### Community 340 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 341 - "Output"
Cohesion: 0.50
Nodes (4): Output, ACROSS, NONE, UNMODELLED

### Community 344 - ".rejection"
Cohesion: 0.24
Nodes (3): Rejection, RequiredClient, RequiredClientTest

### Community 345 - "list"
Cohesion: 0.04
Nodes (11): FixedChunkCycleEnvelope, FixedChunkCycleFacts, ScopeState, CHANGING, FIXED_ACTIVE, PAUSED, BandFacts, BandFactSource (+3 more)

### Community 349 - "ResultBroadcasterTest"
Cohesion: 0.41
Nodes (4): ResultBroadcaster, Plan, Subscriber, ResultBroadcasterTest

### Community 351 - "SnapshotEntityGraph"
Cohesion: 0.26
Nodes (4): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row

### Community 352 - "CacheEvictionOrder"
Cohesion: 0.33
Nodes (3): CacheEvictionOrder, Ranked, UseReader

### Community 353 - "`random` compound"
Cohesion: 0.29
Nodes (7): Capture and restore, Exact encoding, Narrow native routing, Partition model, `random` compound, Tests, Verified native shape

### Community 355 - "objects"
Cohesion: 0.03
Nodes (29): ChestInventoryRestore, NativeScheduledQueueRestore, OrderKey, NativeScheduledTickBoundary, NativeTailCapture, Cancellation, Captured, Pending (+21 more)

### Community 356 - "Future ideas"
Cohesion: 0.50
Nodes (4): Cheat detection, Direct client-to-client connection, Future ideas, Half server

### Community 358 - "State"
Cohesion: 0.40
Nodes (5): State, LAUNCHING, NEW, STARTED, STOPPED

### Community 361 - "CoWorldServer.java"
Cohesion: 0.07
Nodes (3): SubServerLink, LinkException, SimulationDistanceUpdate

## Knowledge Gaps
- **176 isolated node(s):** `INTACT`, `NO_RECORD`, `UNREADABLE`, `OTHER_DIRECTORY`, `MISSING_FILE` (+171 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 1031 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **216 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `TransferUnit` to `net.minecraft.network.FriendlyByteBuf`, `uuid`, `TopologyChangeDecisionTest`, `net.minecraft.network.protocol.common.custom.CustomPacketPayload`, `LedgerBackedArbitrationTest`, `Assignment`, `ConsolidationAttemptLedgerTest`, `Attempt`, `HandBackTrackerTest`, `HandoverCoordinatorTest`, `ConsolidationHold`, `Chunk`, `ModStateVetoEvidenceTest`, `Snapshot adapter`, `.applyNextAtPausedTickTail`, `ConsolidationScopeProjectionTest`, `.snapshotEnvelope`, `.view`, `net.minecraft.nbt.CompoundTag`, `ConsolidationSourcePlannerTest`, `.rejects`, `VanillaPistonMoveRuleTest`, `SnapshotEntityGraphTest`, `AdapterManifestTest`, `net.minecraft.world.level.ChunkPos`, `HistoryBoundary`, `.installFirstAtPausedTickTail`, `list`, `SnapshotEntityGraph`, `objects`?**
  _High betweenness centrality (0.027) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `INTACT`, `NO_RECORD`, `UNREADABLE` to the rest of the system?**
  _176 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ResidentBorderBandCaptureTest` be split into smaller, more focused modules?**
  _Cohesion score 0.11530398322851153 - nodes in this community are weakly interconnected._
- **Why does `Position` connect `Position` to `ResidentBorderBandCaptureTest`, `net.minecraft.core.BlockPos`, `VanillaConductorRuleTest`, `VanillaQuasiConnectivityRuleTest`, `TopologyChangeDecisionTest`, `LedgerBackedArbitrationTest`, `VanillaDirectedSignalRuleTest`, `BandFactsTest`, `Family`, `VanillaRepeaterComparatorRuleTest`, `ConsolidationHold`, `.preflight`, `Chunk`, `VanillaNeighborNotificationRuleTest`, `RedstoneSetGraphTest`, `MultiBorderPreviewTest`, `.view`, `ConsolidationSourcePlannerTest`, `VanillaPistonMoveRuleTest`, `.fail`, `net.minecraft.world.level.ChunkPos`, `VanillaDustRuleTest`, `VanillaObserverRearNotificationRuleTest`, `VanillaObserverRuleTest`, `list`, `objects`, `CoWorldServer.java`?**
  _High betweenness centrality (0.021) - this node is a cross-community bridge._
- **Should `org.spongepowered.asm.mixin.Mixin` be split into smaller, more focused modules?**
  _Cohesion score 0.06357388316151202 - nodes in this community are weakly interconnected._
- **Why does `CompletedCycles` connect `CompletedCycles` to `Facts`, `CycleEnvelopeCodec`, `TransferUnit`, `.project`, `ResidentOutputCycleFactsTest`, `ConsolidationScopeProjectionTest`, `net.minecraft.world.level.ChunkPos`, `HistoryBoundary`, `CycleResendAdmissionTest`, `History`, `list`, `objects`?**
  _High betweenness centrality (0.014) - this node is a cross-community bridge._