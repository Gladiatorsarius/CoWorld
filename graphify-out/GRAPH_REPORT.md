# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 462 files · ~302,252 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 8186 nodes · 31588 edges · 375 communities (165 shown, 210 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 3008 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `1619a4db`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- ResidentBorderBandCaptureTest
- HeartbeatEmitterTest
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
- Reader
- dry_run
- Fact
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
- net.minecraft.network.protocol.common.custom.CustomPacketPayload
- Delta sync
- .reason
- LedgerBackedArbitrationTest
- Assignment
- WorldManifestTest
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
- ManifestEntry
- BrainCapture
- OwnershipLedger
- Family
- .around
- ResidentChunkDeltaBindingTest
- .end
- VanillaRepeaterComparatorRuleTest
- Offer
- .loadOrCreate
- CacheCompatibilityValidatorTest
- HandBackTrackerTest.java
- ScheduledTickCapture
- ClientSyncReceiver
- org.spongepowered.asm.mixin.Mixin
- .project
- HandoverCoordinatorTest
- .write
- TransferUnit
- CacheMetadata
- with
- SyncAttempt
- ServerSyncCoordinator
- CacheEvictionGuardTest
- StateResolver
- BorderTopology
- .select
- Position
- .committedBytes
- .prepare
- ManifestValidatorTest
- Bands
- org.junit.jupiter.params.ParameterizedTest
- RngCaptureTest
- CachePublisher
- CycleEnvelopeCodec
- ChunkDeltaReceiver
- ModStateVetoEvidenceTest
- release.yml
- SubServerLinkTest
- Snapshot adapter
- AdmittedDeltaTest
- InputReplayWindow
- SyncManifest
- History
- CoWorld release App rollout
- BackgroundSyncQueueTest
- VanillaNeighborNotificationRuleTest
- .refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished
- .acceptSession
- plan
- stage
- CanonicalReaderTest
- ResidentChunkSourceDriver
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
- CompositeBehaviorMixin.java
- HandoverCoordinator
- Hosted release App pilot proposal, not started
- SensingCapture
- net.minecraft.nbt.CompoundTag
- ResidentChunkLightBoundary.java
- CanonicalWriter
- CoWorld Handshake
- CompletedCyclesTest
- AdapterManifestTest
- .field
- net.minecraft.world.level.block.state.BlockState
- .create
- CanonicalWriterTest
- Border-only connection detection
- RedstoneSetGraphTest
- .startHandshake
- FixedChunkCycleRetentionTest
- CoWorldCommon
- net.minecraft.world.level.block.Block
- MultiBorderPreviewTest
- .of
- ConsolidationReservationCompositionTest.java
- InputScope
- net.minecraft.resources.Identifier
- .encode
- PublishedLightGate
- ConsolidationSourcePlannerTest
- ResidentOutputCycleFactsTest
- .rejects
- BandTokensTest
- VanillaPistonMoveRuleTest
- .view
- CoWorldPackets
- SubServerAgent
- CacheEvictionFlow
- SubServerLink
- TokenBucketTest
- CacheDirectoryManager
- SubServerTransport
- ChestInventoryRestore.java
- FieldAccessor
- BandFactCanary
- GoalCoverage
- ChunkHashComparerTest
- .checkStandaloneData
- .fail
- Change
- .stage
- PathCapture
- CoWorldLog
- .forSave
- VanillaDustRuleTest
- SimulationDistanceUpdateTest
- LedgerBackedArbitration.java
- UnknownRandomSource
- .hash
- InputFrontierBindingTest
- CanonicalNbtTest
- InputWatermark
- OwnedChunkTickets
- .read
- net.minecraft.world.entity.LivingEntity
- OneShotStateMixin
- ConsolidationStopProposalTest
- env
- ExtraCapture
- Admission
- net.minecraft.world.level.ChunkPos
- NavigationCapture
- Refusal
- SnapshotEntityGraph
- org.junit.jupiter.api.Test
- SyncAdmission
- ServerSyncCoordinator.java
- check
- DeltaProducerTest
- EntityMemoryCapture
- ConsolidationCancellationWorkTest
- SubServer
- FakeChild
- Stage
- Raw
- InputApplierTest
- ConsolidationCornerReservationCompositionTest
- RemoteChunkApplierTest
- SyncCacheStatus
- CycleResendAdmissionTest
- SubServerProcess
- CompoundFrame
- SnapshotEntityGraphTest
- SustainedPingCounterTest
- HandshakeClientGameTest.java
- SnapshotEnvelopeBatch
- VanillaObserverRuleTest
- land
- Technical Plan (Architecture)
- .rejection
- org.junit.jupiter.api.BeforeAll
- NativeScheduledTickBoundary.java
- ResultBroadcasterTest
- list
- VanillaObserverRearNotificationRuleTest
- HandshakeHandler
- java.nio.file.FileVisitResult
- net.minecraft.core.BlockPos
- Future ideas
- SnapshotArmorStandRestore.java
- .tick
- CanonicalReader
- Logging
- CacheEvictionOrder
- Testing
- Handshake
- NativeSchedulerEligibility
- State
- State
- VanillaPistonMoveRule
- Redstone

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
- `9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Hello validation and cache handoff` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Packet and component responsibilities` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java

## Import Cycles
- None detected.

## Communities (375 total, 210 thin omitted)

### Community 0 - "ResidentBorderBandCaptureTest"
Cohesion: 0.12
Nodes (4): ResidentBorderBandCapture, Request, ResidentBorderBandCaptureTest, BandFactSource

### Community 1 - "HeartbeatEmitterTest"
Cohesion: 0.29
Nodes (3): HeartbeatEmitter, Emitted, HeartbeatEmitterTest

### Community 3 - "SyncAllowance"
Cohesion: 0.08
Nodes (3): SyncAllowance, CacheUseIndexTest, SyncAllowanceTest

### Community 5 - "with"
Cohesion: 0.06
Nodes (52): defaults, runs-on, steps, defaults, env, runs-on, steps, timeout-minutes (+44 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.13
Nodes (3): BlockEntityCapture, PistonState, BlockEntityCaptureTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "Facts"
Cohesion: 0.12
Nodes (3): ResidentOutputCycleFacts, Facts, FixedChunkCycleFactsTest

### Community 9 - "Single implementation list"
Cohesion: 0.09
Nodes (22): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+14 more)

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
Cohesion: 0.15
Nodes (5): InputSnapshotCodec, Decoded, Limits, ValueCodec, InputSnapshotCodecTest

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
Cohesion: 0.15
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Fact"
Cohesion: 0.08
Nodes (8): Answer, Flag, Unknown, Fact, BandFactSource, BandFactSource, VanillaBandFactsReadTest, VanillaBandFactsTest

### Community 23 - "uuid"
Cohesion: 0.06
Nodes (8): SyncPackets, SyncAdmissionResult, SyncFilePart, ModSetIdentity, ExecutionRoot, SyncFailure, SyncIdentity, Expectation

### Community 24 - "Ownership handover"
Cohesion: 0.22
Nodes (9): Complete-state scope, Messages, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer (+1 more)

### Community 25 - "BrainCaptureTest"
Cohesion: 0.11
Nodes (5): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - ".ready"
Cohesion: 0.11
Nodes (10): Abort, Attempt, Boundary, FinalState, Phase, PREPARING, READY, STOP_REQUESTED (+2 more)

### Community 27 - "Decline"
Cohesion: 0.13
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 34 - "TopologyChangeDecisionTest"
Cohesion: 0.14
Nodes (9): TopologyChangeDecision, Outcome, CLASSIFIED, INCOMPLETE_SAMPLE, RESERVED, STALE_SAMPLE, UNRESOLVED_TOPOLOGY, Result (+1 more)

### Community 35 - "CachePins"
Cohesion: 0.13
Nodes (5): CachePins, WriteQueue, CacheEvictionOrderTest, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 37 - "net.minecraft.network.protocol.common.custom.CustomPacketPayload"
Cohesion: 0.08
Nodes (9): Abort, AbortApplied, Boundary, Commit, FinalState, Frontier, Offer, Stop (+1 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 39 - ".reason"
Cohesion: 0.10
Nodes (5): WorldBootstrapStaging, AfterManifest, SaveGeneration, SimpleFileVisitor<>, WorldBootstrapStagingTest

### Community 40 - "LedgerBackedArbitrationTest"
Cohesion: 0.06
Nodes (20): ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner (+12 more)

### Community 41 - "Assignment"
Cohesion: 0.06
Nodes (15): RealServer, CrossingPredictor, Assignment, OwnerLookup, Position, LedgerOwnerLookup, PlayerAuthorityTracker, StandbyChange (+7 more)

### Community 42 - "WorldManifestTest"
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

### Community 52 - "BandFactsTest"
Cohesion: 0.15
Nodes (4): BandFacts, BlockEntityShape, ProposedCell, BandFactsTest

### Community 53 - "ManifestEntry"
Cohesion: 0.08
Nodes (4): ManifestEntry, CacheDeclarationTest, ManifestEntryTest, ServerSyncCoordinatorTest

### Community 54 - "BrainCapture"
Cohesion: 0.11
Nodes (4): BrainCapture, LiveMemories, Prepared, MovementBehaviorCapture

### Community 55 - "OwnershipLedger"
Cohesion: 0.12
Nodes (17): ConsolidationAttempts, CancelEvidence, Cancellation, CommitPlan, Endpoint, Group, Id, NativeCommit (+9 more)

### Community 56 - "Family"
Cohesion: 0.07
Nodes (13): Family, CONDUCTORS, DUST, MODS_NONLOCAL, PISTONS_MOVING_BLOCKS, QUASI_CONNECTIVITY, REPEATERS_COMPARATORS, SIGNAL (+5 more)

### Community 57 - ".around"
Cohesion: 0.17
Nodes (3): TpsGuard, TpsGuardTest, ActiveCacheAreaTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.19
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 61 - "Offer"
Cohesion: 0.05
Nodes (27): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+19 more)

### Community 63 - "CacheCompatibilityValidatorTest"
Cohesion: 0.14
Nodes (13): Decision, Reason, MATCH, NO_CACHE, OTHER_CACHE_FORMAT, OTHER_CONTENT, OTHER_COWORLD_VERSION, OTHER_HASH_FORMAT (+5 more)

### Community 64 - "HandBackTrackerTest.java"
Cohesion: 0.12
Nodes (8): HandBackTracker, Phase, ACTIVE, COMPLETE, GRACE, RECOVERY, RETURNING, HandBackTrackerTest

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.09
Nodes (6): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 67 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.06
Nodes (21): OneShotAccess, AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithDoorMixin, InteractWithMixin, PiglinAiMixin (+13 more)

### Community 69 - "HandoverCoordinatorTest"
Cohesion: 0.21
Nodes (4): FinalMarker, Installed, Ready, HandoverCoordinatorTest

### Community 70 - ".write"
Cohesion: 0.20
Nodes (6): ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 71 - "TransferUnit"
Cohesion: 0.14
Nodes (7): TransferUnit, ConsolidationReservations, ConsolidationHold, ConsolidationStopProposal, MemberView, TransferUnitTest, ConsolidationReservationCompositionTest

### Community 72 - "CacheMetadata"
Cohesion: 0.13
Nodes (3): CacheMetadata, Header, CacheMetadataTest

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.11
Nodes (11): ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE, COMMITTING (+3 more)

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.12
Nodes (5): CoWorldServer, Rejection, RedstoneRuleGate, ServerSyncCoordinator, Session

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.16
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 77 - "StateResolver"
Cohesion: 0.08
Nodes (13): Face, DOWN, EAST, NORTH, SOUTH, UP, WEST, BandFactSource (+5 more)

### Community 78 - "BorderTopology"
Cohesion: 0.13
Nodes (10): BorderTopology, Band, DimensionStore, BorderBandCaptureDriver, BandCapture, BuildHeight, Outcome, Tracked (+2 more)

### Community 81 - "Position"
Cohesion: 0.09
Nodes (22): BorderBandIndex, Boundary, Chunk, Detection, Position, Revision, Status, MISSING (+14 more)

### Community 82 - ".committedBytes"
Cohesion: 0.13
Nodes (4): CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsageTest

### Community 83 - ".prepare"
Cohesion: 0.07
Nodes (3): SubServerRuntime, Plan, SubServerRuntimeTest

### Community 84 - "ManifestValidatorTest"
Cohesion: 0.12
Nodes (10): ManifestValidator, Reason, INTACT, MISSING_FILE, NO_RECORD, OTHER_DIRECTORY, UNREADABLE, WRONG_LENGTH (+2 more)

### Community 85 - "Bands"
Cohesion: 0.06
Nodes (18): BandSteps, Bands, UnsupportedDependency, Dependency, VanillaConductorRule, Output, DIRECT, NONE (+10 more)

### Community 86 - "org.junit.jupiter.params.ParameterizedTest"
Cohesion: 0.15
Nodes (3): CoWorldConfig, CoWorldConfigTest, Setting

### Community 87 - "RngCaptureTest"
Cohesion: 0.06
Nodes (10): RngCapture, Partition, Partitions, PartitionState, PositionRandom, State, ChunkSnapshotCaptureTest, RngCaptureTest (+2 more)

### Community 88 - "CachePublisher"
Cohesion: 0.14
Nodes (3): CachePublisher, SimpleFileVisitor<>, CachePublisherTest

### Community 89 - "CycleEnvelopeCodec"
Cohesion: 0.13
Nodes (5): Target, CycleEnvelopeCodec, Envelope, Limits, CycleEnvelopeCodecTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.25
Nodes (8): Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt, Stalled

### Community 91 - "ModStateVetoEvidenceTest"
Cohesion: 0.06
Nodes (24): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+16 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.06
Nodes (34): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Capture and restore, Encoding and restore, Entities and AI, Exact encoding (+26 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.11
Nodes (15): InputApplier, Outcome, APPLIED, RETIRED, TICK_NOT_ADVANCING, InputReplayWindow, CausePage, Offer (+7 more)

### Community 97 - "SyncManifest"
Cohesion: 0.11
Nodes (3): RuntimeArtifact, SyncManifest, SyncManifestTest

### Community 98 - "History"
Cohesion: 0.07
Nodes (20): CompletedCycles, BaselineFence, Boundary, Candidate, Chunk, Frontier, Group, Header (+12 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 104 - ".refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished"
Cohesion: 0.18
Nodes (5): ChunkLightRestore, Layer, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 105 - ".acceptSession"
Cohesion: 0.12
Nodes (8): SessionManager, Session, UpdateResult, ACCEPTED, OUT_OF_RANGE, STALE_SEQUENCE, UNKNOWN_SESSION, SessionManagerTest

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 109 - "ResidentChunkSourceDriver"
Cohesion: 0.11
Nodes (9): ResidentChunkSourceDriver, Attempt, Baseline, CheckedUnchanged, Pending, Sink, ResidentChunkSourceOutputStaging, Stage (+1 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 111 - ".stage"
Cohesion: 0.06
Nodes (14): BlockSnapshotRestore, ChunkHeightmapRestore, Layer, ChunkSectionRestore, ChunkTerrainRestore, Staged, ResidentChunkBiomeRestore, Change (+6 more)

### Community 112 - "ClientSyncBridge"
Cohesion: 0.11
Nodes (10): ClientSyncBridge, JoinOutcome, BOUND, NOT_LIVE, NOT_PAIRED, Offer, Play, Retention (+2 more)

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.18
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

### Community 121 - "CompositeBehaviorMixin.java"
Cohesion: 0.14
Nodes (5): CompositeBehaviorAccess, CompositeBehaviorMixin, ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 122 - "HandoverCoordinator"
Cohesion: 0.16
Nodes (7): HandoverCoordinator, Inbound, Outbound, Peer, PendingAbort, StopEligibility, Unconfirmed

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.09
Nodes (4): EntityCapture, CreeperSwelling, Overlay, EntityCaptureTest

### Community 126 - "ResidentChunkLightBoundary.java"
Cohesion: 0.18
Nodes (3): ResidentChunkLightBoundary, Access, View

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 130 - "AdapterManifestTest"
Cohesion: 0.05
Nodes (10): SnapshotCaptureGameTest, AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, SnapshotAdapter (+2 more)

### Community 132 - "net.minecraft.world.level.block.state.BlockState"
Cohesion: 0.14
Nodes (4): BandTokens, LinkedHashMap<>, VanillaNeighborNotificationRule, States

### Community 134 - ".create"
Cohesion: 0.18
Nodes (3): CacheEvictor, Result, CacheEvictorTest

### Community 136 - "Border-only connection detection"
Cohesion: 0.08
Nodes (20): Query, CONDUCTOR, DIRECT_SIGNAL, SIGNAL, SUPPORT, VanillaDustRule, Band facts, Band state tokens in 26.3 (+12 more)

### Community 137 - "RedstoneSetGraphTest"
Cohesion: 0.13
Nodes (4): Coverage, UNBOUNDED, Component, RedstoneSetGraphTest

### Community 138 - ".startHandshake"
Cohesion: 0.09
Nodes (6): ClientNetworkBridge, ClientSettings, HelloSender, SimulationDistanceSender, ClientSettingsTest, SimulationDistanceSenderTest

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.20
Nodes (3): FixedChunkCycleRetention, Result, FixedChunkCycleRetentionTest

### Community 140 - "CoWorldCommon"
Cohesion: 0.12
Nodes (13): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Server ownership tests, Server package, Shared tests (+5 more)

### Community 141 - "net.minecraft.world.level.block.Block"
Cohesion: 0.09
Nodes (5): NativeScheduledRandom, Access, Claim, NativeScheduledRandomMixin, NativeScheduledRandomTest

### Community 144 - "ConsolidationReservationCompositionTest.java"
Cohesion: 0.06
Nodes (21): HELD, RESOLVED, DependencyRuleRegistry, Identity, Kind, MOVEMENT, POTENTIAL_QC, SIGNAL (+13 more)

### Community 145 - "InputScope"
Cohesion: 0.20
Nodes (4): InputDelivery, InputScope, InputSequencer, Action

### Community 147 - ".encode"
Cohesion: 0.10
Nodes (5): CappedBytes, ValueCodec<Chunk>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

### Community 149 - "PublishedLightGate"
Cohesion: 0.13
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 161 - "ResidentOutputCycleFactsTest"
Cohesion: 0.13
Nodes (3): Changed, Output, ResidentOutputCycleFactsTest

### Community 163 - ".rejects"
Cohesion: 0.06
Nodes (4): Check, CoWorldPacketsValidationTest, HandoverPacketsTest, SyncWireTest

### Community 165 - "VanillaPistonMoveRuleTest"
Cohesion: 0.06
Nodes (13): NativePistonProposalAdapter, Proposal, ResidentPositionCoverage, Candidate, Proof, VanillaPistonMoveFootprint, Footprint, Move (+5 more)

### Community 166 - ".view"
Cohesion: 0.22
Nodes (3): ArbitrationRoundReservations, Round, ArbitrationRoundReservationsTest

### Community 181 - "CacheEvictionFlow"
Cohesion: 0.26
Nodes (3): CacheEvictionFlow, Pass, Settlement

### Community 201 - "CacheDirectoryManager"
Cohesion: 0.12
Nodes (3): CacheDirectoryManager, Pin, CacheDirectoryManagerTest

### Community 204 - "SubServerTransport"
Cohesion: 0.13
Nodes (3): SubServerTransport, SubServerTransportSocketTest, SubServerTransportTest

### Community 205 - "ChestInventoryRestore.java"
Cohesion: 0.15
Nodes (6): ChestInventoryRestore, Level, Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks

### Community 206 - "FieldAccessor"
Cohesion: 0.08
Nodes (7): AdapterAccessor, FieldAccessor, MethodAccessor, Mismatch, Timing, AdapterAccessorTest, Fixture

### Community 207 - "BandFactCanary"
Cohesion: 0.16
Nodes (4): BandFactCanary, Declaration, Drift, ProbeGetter

### Community 209 - "ChunkHashComparerTest"
Cohesion: 0.18
Nodes (10): ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP, Frontier (+2 more)

### Community 215 - "CoWorldLog"
Cohesion: 0.12
Nodes (5): CoWorldClientClient, CoWorldLog, CoWorldLog, CoWorldLogTest, Notes

### Community 217 - ".forSave"
Cohesion: 0.18
Nodes (3): WorldRoot, WorldRoots, WorldRootsTest

### Community 243 - "LedgerBackedArbitration.java"
Cohesion: 0.14
Nodes (9): ConsolidationOccupancy, ReadinessBinding, Reservation, ReservationStatus, ACTIVE, CANCELING, EXPIRED_PENDING_RETIREMENT, ReservationView (+1 more)

### Community 251 - ".hash"
Cohesion: 0.19
Nodes (3): CanonicalChunkHasher, ResidentChunkDeltaInstall, CanonicalChunkHasherTest

### Community 254 - "InputFrontierBindingTest"
Cohesion: 0.27
Nodes (4): InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 278 - "OneShotStateMixin"
Cohesion: 0.06
Nodes (5): DoorInteraction, OneShotCapture, TriggerGateAccess, OneShotStateMixin, OneShotFixture

### Community 280 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 283 - "Admission"
Cohesion: 0.15
Nodes (12): Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE, INVALID (+4 more)

### Community 284 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.15
Nodes (8): Suppressed, Reclaim, Chunk, Commit, Committed, Frontier, Ownership, ConsolidationAttemptLedgerTest

### Community 288 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 289 - "SnapshotEntityGraph"
Cohesion: 0.33
Nodes (3): SnapshotEntityGraph, Member, Row

### Community 291 - "org.junit.jupiter.api.Test"
Cohesion: 0.05
Nodes (10): Boundary, Scope, ResendHistoryTest, CycleResendHistoryTest, ProtocolVersionTest, ChunkCatchUpSessionTest, ChunkCatchUpTest, ChunkDeltaReceiverTest (+2 more)

### Community 294 - "SyncAdmission"
Cohesion: 0.09
Nodes (9): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+1 more)

### Community 300 - "ServerSyncCoordinator.java"
Cohesion: 0.06
Nodes (7): CoWorldDefaults, CacheDeclaration, ProtocolVersion, Hello, SimulationDistanceUpdate, CoWorldLog, CacheCompatibilityValidator

### Community 302 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 304 - "DeltaProducerTest"
Cohesion: 0.12
Nodes (6): DeltaProducer, Produced, ResendHistory, CycleResendHistory, Batch, DeltaProducerTest

### Community 306 - "ConsolidationCancellationWorkTest"
Cohesion: 0.29
Nodes (4): Disarmed, Resumed, ConsolidationCancellationWorkTest, Fixture

### Community 307 - "SubServer"
Cohesion: 0.10
Nodes (10): ConsolidationReadiness, HistoryBoundary, Observation, PreparedRoster, Receipt, INSTANCE, SubServer, COMPLETE (+2 more)

### Community 309 - "Stage"
Cohesion: 0.22
Nodes (9): Stage, ACTIVE, CLOSED, FAILED, HAND_BACK_SHUTDOWN, HANDOVER, NEGOTIATION, STARTUP_WITHOUT_OWNERSHIP (+1 more)

### Community 323 - "SubServerProcess"
Cohesion: 0.08
Nodes (10): SubServerLauncher, SubServerProcess, Launcher, Limits, Log, Waiter, SubServerLauncherTest, ChildMain (+2 more)

### Community 324 - "CompoundFrame"
Cohesion: 0.23
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 336 - "SnapshotEnvelopeBatch"
Cohesion: 0.11
Nodes (10): ResidentChunkMetadataRestore, MapRows, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow (+2 more)

### Community 340 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 341 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 349 - "ResultBroadcasterTest"
Cohesion: 0.41
Nodes (4): ResultBroadcaster, Plan, Subscriber, ResultBroadcasterTest

### Community 351 - "list"
Cohesion: 0.04
Nodes (6): FixedChunkCycleEnvelope, FixedChunkCycleFacts, ScopeState, CHANGING, FIXED_ACTIVE, PAUSED

### Community 353 - "HandshakeHandler"
Cohesion: 0.07
Nodes (11): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingMonitor, HandBackRequest (+3 more)

### Community 355 - "net.minecraft.core.BlockPos"
Cohesion: 0.07
Nodes (14): Limits, ChunkSnapshotCapture, NativeScheduledTickBoundary, NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkBlockRestore (+6 more)

### Community 356 - "Future ideas"
Cohesion: 0.50
Nodes (4): Cheat detection, Direct client-to-client connection, Future ideas, Half server

### Community 358 - ".tick"
Cohesion: 0.24
Nodes (3): SubServerTpsMeter, Sample, SubServerTpsMeterTest

### Community 361 - "Logging"
Cohesion: 0.29
Nodes (6): Levels, Logging, One logger per module, Rules, What goes at debug, What goes at normal

### Community 362 - "CacheEvictionOrder"
Cohesion: 0.33
Nodes (3): CacheEvictionOrder, Ranked, UseReader

### Community 363 - "Testing"
Cohesion: 0.67
Nodes (3): How a test looks, In-game tests, Testing

### Community 369 - "Handshake"
Cohesion: 0.22
Nodes (9): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Required client (+1 more)

### Community 370 - "NativeSchedulerEligibility"
Cohesion: 0.33
Nodes (6): NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS, NOT_RESIDENT, WRONG_THREAD

### Community 372 - "State"
Cohesion: 0.40
Nodes (5): State, LAUNCHING, NEW, STARTED, STOPPED

### Community 375 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 377 - "VanillaPistonMoveRule"
Cohesion: 0.20
Nodes (7): VanillaPistonMoveRule, Deferral, DeferralOutcome, DEFER, PROCEED, UNRESOLVED, IncompleteProposal

### Community 379 - "Redstone"
Cohesion: 0.50
Nodes (4): Purpose, Redstone, Topology changes and moving machines, Whole-set ownership

## Knowledge Gaps
- **179 isolated node(s):** `BOUND`, `NOT_PAIRED`, `NOT_LIVE`, `INTACT`, `NO_RECORD` (+174 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 1043 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **210 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `TransferUnit` to `net.minecraft.network.FriendlyByteBuf`, `uuid`, `.ready`, `TopologyChangeDecisionTest`, `net.minecraft.network.protocol.common.custom.CustomPacketPayload`, `LedgerBackedArbitrationTest`, `Assignment`, `OwnershipLedger`, `Offer`, `HandBackTrackerTest.java`, `HandoverCoordinatorTest`, `Position`, `ModStateVetoEvidenceTest`, `Snapshot adapter`, `History`, `ConsolidationScopeProjectionTest`, `AdapterManifestTest`, `ConsolidationReservationCompositionTest.java`, `net.minecraft.resources.Identifier`, `ConsolidationSourcePlannerTest`, `.rejects`, `VanillaPistonMoveRuleTest`, `.view`, `LedgerBackedArbitration.java`, `ConsolidationStopProposalTest`, `net.minecraft.world.level.ChunkPos`, `SnapshotEntityGraph`, `ConsolidationCancellationWorkTest`, `SubServer`, `ConsolidationCornerReservationCompositionTest`, `SnapshotEntityGraphTest`, `SnapshotEnvelopeBatch`, `org.junit.jupiter.api.BeforeAll`, `list`, `net.minecraft.core.BlockPos`, `VanillaPistonMoveRule`?**
  _High betweenness centrality (0.021) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `BOUND`, `NOT_PAIRED`, `NOT_LIVE` to the rest of the system?**
  _179 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ResidentBorderBandCaptureTest` be split into smaller, more focused modules?**
  _Cohesion score 0.11611030478955008 - nodes in this community are weakly interconnected._
- **Why does `FieldAccessor` connect `FieldAccessor` to `BlockEntityCapture`, `net.minecraft.world.entity.ai.behavior.BehaviorControl`, `BrainCapture`, `ScheduledTickCapture`, `TimedBehaviorCapture.java`, `RngCaptureTest`, `VillagerBehaviorCapture`, `BlockEventCapture`, `SensingCapture`, `net.minecraft.nbt.CompoundTag`, `ResidentChunkLightBoundary.java`, `.field`, `GoalCoverage.java`, `ChestInventoryRestore.java`, `GoalCoverage`, `OneShotStateMixin`, `ExtraCapture`, `NavigationCapture`, `NativeScheduledTickBoundary.java`, `list`, `net.minecraft.core.BlockPos`?**
  _High betweenness centrality (0.014) - this node is a cross-community bridge._
- **Should `SyncAllowance` be split into smaller, more focused modules?**
  _Cohesion score 0.08170731707317073 - nodes in this community are weakly interconnected._
- **Why does `ManifestEntry` connect `ManifestEntry` to `net.minecraft.network.FriendlyByteBuf`, `HelloTest`, `uuid`, `ManifestBuilder`, `CacheCompatibilityValidatorTest`, `ClientSyncReceiver`, `.write`, `CacheMetadata`, `.committedBytes`, `.prepare`, `ManifestValidatorTest`, `CachePublisher`, `SyncManifest`, `.of`, `net.minecraft.resources.Identifier`, `CoWorldPackets`, `ServerSyncCoordinator.java`?**
  _High betweenness centrality (0.014) - this node is a cross-community bridge._