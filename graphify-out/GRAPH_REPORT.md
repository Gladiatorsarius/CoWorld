# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 462 files · ~301,955 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 8183 nodes · 31580 edges · 377 communities (171 shown, 206 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 3008 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `c3f12320`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- ResidentBorderBandCaptureTest
- History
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
- InputDelivery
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
- ClaimArbiterTest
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
- LedgerBackedArbitrationTest
- BrainCaptureTest.java
- OwnershipLedger
- Family
- .around
- ResidentChunkDeltaBindingTest
- .end
- VanillaRepeaterComparatorRuleTest
- Attempt
- .loadOrCreate
- CacheCompatibilityValidatorTest
- HandBackTrackerTest
- ScheduledTickCapture
- SyncFilePart
- org.spongepowered.asm.mixin.Mixin
- .project
- HandoverCoordinatorTest
- .write
- EntityOwnershipTrackerTest.java
- CacheMetadata
- with
- SyncAttempt
- ServerSyncCoordinator
- CacheEvictionGuardTest
- CycleEnvelopeCodec
- BorderBandCaptureDriver
- Status
- .reason
- Chunk
- .committedBytes
- .prepare
- ManifestValidatorTest
- Position
- .load
- State
- CachePublisher
- CycleEnvelopeCodecTest
- ChunkDeltaReceiver
- Classified
- release.yml
- SubServerLinkTest
- Snapshot adapter
- AdmittedDeltaTest
- InputReplayWindow
- ManifestEntry
- CompletedCycles
- CoWorld release App rollout
- BackgroundSyncQueueTest
- VanillaNeighborNotificationRuleTest
- .refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished
- .acceptSession
- plan
- stage
- .rootCompound
- ResidentChunkSourceDriver
- Bugs
- ChunkSectionRestoreTest
- .revisionId
- CacheEvictionFlowTest
- net.minecraft.nbt.Tag
- SubServerLifecycle
- AdmittedDelta
- BlockEventCapture
- ConsolidationScopeProjectionTest
- .resolve
- CompositeBehaviorMixin.java
- HandoverCoordinator
- Hosted release App pilot proposal, not started
- SensingCapture.java
- net.minecraft.nbt.CompoundTag
- ResidentChunkLightBoundary.java
- CanonicalWriter
- CoWorld Handshake
- OneShotStateMixin.java
- AdapterManifestTest
- .field
- net.minecraft.world.level.block.state.BlockState
- .create
- RngCaptureTest
- Border-only connection detection
- RedstoneSetGraphTest
- ClientNetworkBridge.java
- FixedChunkCycleRetentionTest
- CoWorldServer
- Partitions
- MultiBorderPreviewTest
- .of
- CompletedCyclesTest
- InputScope
- .writeValue
- PublishedLightGate
- ConsolidationSourcePlannerTest
- ResidentOutputCycleFactsTest
- .rejects
- CanonicalWriterTest
- VanillaPistonMoveRuleTest
- .view
- CoWorldPackets
- SubServerAgent
- CacheEvictionFlow
- ChunkTerrainRestore.java
- TokenBucketTest
- CacheDirectoryManager
- SubServerTransport
- ChestInventoryRestore.java
- FieldAccessor
- BandFactCanary
- Boundary
- ChunkDeltaReceiverTest
- SnapshotEntityGraph
- .fail
- FixedChunkCycleEnvelopeTest
- PathCapture
- CoWorldLog
- NodeType
- Answer
- CacheDeclaration
- BorderTopology
- UnknownRandomSource
- RngCapture
- InputFrontierBindingTest
- CanonicalNbtTest
- InputWatermark
- OwnedChunkTickets
- SyncIdentity
- net.minecraft.world.entity.LivingEntity
- OneShotFixture
- ModStateVetoEvidenceTest
- env
- ExtraCapture
- SimulationDistanceUpdateTest
- ConsolidationAttemptLedgerTest
- NavigationCapture
- Refusal
- SyncSendLedger
- org.junit.jupiter.api.Test
- SyncAdmission
- PingProber
- check
- InputApplierTest.java
- ChunkHashComparerTest
- net.minecraft.nbt.ListTag
- net.minecraft.world.level.ChunkPos
- SubServerProcessTest
- Stage
- Raw
- InputApplierTest
- ConsolidationCornerReservationCompositionTest
- ExecutionSource
- SyncCacheStatus
- CycleResendAdmissionTest
- SubServerProcess
- CompoundFrame
- .hash
- SustainedPingCounterTest
- HandshakeClientGameTest.java
- SnapshotEnvelopeBatch
- VanillaObserverRuleTest
- land
- .stage
- .rejection
- list
- NativeScheduledTickBoundary.java
- ResultBroadcasterTest
- VanillaObserverRearNotificationRuleTest
- PingMonitor
- ResendHistoryTest
- net.minecraft.core.BlockPos
- Future ideas
- .vanillaFamilies
- .tick
- EntityMemoryCapture
- HandshakeHandler
- Reason
- Initial sync
- CycleInstallerTest
- CacheEvictionOrderTest
- Logging
- RedstoneRuleGate
- UpdateResult
- Output
- Phase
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
- `11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create)` --references--> `CoWorldCommon`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java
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

## Communities (377 total, 206 thin omitted)

### Community 1 - "History"
Cohesion: 0.11
Nodes (12): Boundary, Chunk, Frontier, History, InstalledScope, FixedChunkCycleEnvelope, FixedChunkCycleFacts, Result (+4 more)

### Community 3 - "SyncAllowance"
Cohesion: 0.09
Nodes (3): SyncAllowance, CacheUseIndexTest, SyncAllowanceTest

### Community 4 - "net.minecraft.network.FriendlyByteBuf"
Cohesion: 0.09
Nodes (3): HandoverPackets, OwnerRef, Wire

### Community 5 - "with"
Cohesion: 0.06
Nodes (51): defaults, runs-on, steps, defaults, env, runs-on, steps, timeout-minutes (+43 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.10
Nodes (5): BlockEntityCapture, PistonState, ChunkBlockEntityRestore, BlockEntityCaptureTest, ChunkBlockEntityRestoreTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "Facts"
Cohesion: 0.05
Nodes (12): DeltaProducer, Produced, HeartbeatEmitter, Emitted, ResendHistory, CycleResendHistory, Batch, ResidentOutputCycleFacts (+4 more)

### Community 9 - "Single implementation list"
Cohesion: 0.09
Nodes (23): 10. Probe echo in `ClientNetworkBridge.java`, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create), 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present) (+15 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Start conditions, Sub-server process, TPS guard

### Community 11 - "ResidentChunkDeltaBindingTest.java"
Cohesion: 0.09
Nodes (19): SlotState, ANDESITE, STONE, Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT (+11 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.14
Nodes (9): Session, Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Deferred ideas, Disconnect and cache, Joining, Networking and conflicts, Ownership (+1 more)

### Community 13 - "CacheUseIndex"
Cohesion: 0.14
Nodes (4): CacheUseIndex, AtomicMove, SpaceProbe, State

### Community 14 - "InputDelivery"
Cohesion: 0.10
Nodes (9): InputDelivery, InputSnapshotCodec, Decoded, Limits, ValueCodec, InputSnapshotCodecTest, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String> (+1 more)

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
Cohesion: 0.14
Nodes (4): CompositeBehaviorCapture, TimedBehaviorCapture, Slot, Timing

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Fact"
Cohesion: 0.08
Nodes (11): Fact, Query, CONDUCTOR, DIRECT_SIGNAL, SIGNAL, SUPPORT, PlannedFact, BandFactCanaryTest (+3 more)

### Community 23 - "uuid"
Cohesion: 0.03
Nodes (12): CoWorldDefaults, ProtocolVersion, SubServerLink, LinkException, SyncPackets, SyncAdmissionResult, ModSetIdentity, SimpleFileVisitor<> (+4 more)

### Community 24 - "Ownership handover"
Cohesion: 0.22
Nodes (9): Complete-state scope, Messages, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer (+1 more)

### Community 25 - "BrainCaptureTest"
Cohesion: 0.11
Nodes (5): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "Offer"
Cohesion: 0.08
Nodes (7): Abort, Attempt, Commit, Fence, Offer, OwnershipLedgerTest, StopAttemptBindingTest

### Community 27 - "Decline"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 33 - "VanillaQuasiConnectivityRuleTest"
Cohesion: 0.12
Nodes (9): Face, DOWN, EAST, NORTH, SOUTH, UP, WEST, Detection (+1 more)

### Community 35 - "CachePins"
Cohesion: 0.15
Nodes (4): CachePins, WriteQueue, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 37 - "net.minecraft.network.protocol.common.custom.CustomPacketPayload"
Cohesion: 0.07
Nodes (8): Abort, AbortApplied, Boundary, Commit, Frontier, Stop, SimulationDistanceUpdate, HandoverWireTest

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 39 - "WorldBootstrapStagingTest"
Cohesion: 0.09
Nodes (6): WorldBootstrapStaging, AfterManifest, SaveGeneration, SimpleFileVisitor<>, WorldManifest, WorldBootstrapStagingTest

### Community 40 - "ClaimArbiterTest"
Cohesion: 0.11
Nodes (14): ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner (+6 more)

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
Cohesion: 0.16
Nodes (3): BlockEntityShape, ProposedCell, BandFactsTest

### Community 53 - "LedgerBackedArbitrationTest"
Cohesion: 0.17
Nodes (4): LedgerBackedArbitration, MemberSample, Sample, LedgerBackedArbitrationTest

### Community 54 - "BrainCaptureTest.java"
Cohesion: 0.08
Nodes (4): BrainCapture, LiveMemories, Prepared, MovementBehaviorCapture

### Community 55 - "OwnershipLedger"
Cohesion: 0.11
Nodes (18): ConsolidationAttempts, Cancellation, CommitPlan, Endpoint, Group, Id, Progress, Source (+10 more)

### Community 56 - "Family"
Cohesion: 0.08
Nodes (13): Family, CONDUCTORS, DUST, MODS_NONLOCAL, PISTONS_MOVING_BLOCKS, QUASI_CONNECTIVITY, REPEATERS_COMPARATORS, SIGNAL (+5 more)

### Community 57 - ".around"
Cohesion: 0.16
Nodes (3): TpsGuard, TpsGuardTest, ActiveCacheAreaTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.20
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 61 - "Attempt"
Cohesion: 0.06
Nodes (24): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+16 more)

### Community 63 - "CacheCompatibilityValidatorTest"
Cohesion: 0.21
Nodes (4): CacheCompatibilityValidator, Decision, Expectation, CacheCompatibilityValidatorTest

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.09
Nodes (6): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 66 - "SyncFilePart"
Cohesion: 0.14
Nodes (3): SyncFilePart, ClientSyncReceiver, ClientSyncReceiverTest

### Community 67 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.07
Nodes (20): OneShotAccess, AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, OneShotStateMixin, PiglinAiMixin (+12 more)

### Community 69 - "HandoverCoordinatorTest"
Cohesion: 0.21
Nodes (4): FinalMarker, Installed, Ready, HandoverCoordinatorTest

### Community 70 - ".write"
Cohesion: 0.20
Nodes (6): ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 72 - "CacheMetadata"
Cohesion: 0.13
Nodes (3): CacheMetadata, Header, CacheMetadataTest

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.11
Nodes (11): ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE, COMMITTING (+3 more)

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.14
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 77 - "CycleEnvelopeCodec"
Cohesion: 0.11
Nodes (10): Candidate, Change, Group, Header, Pending, Target, CycleEnvelopeCodec, Envelope (+2 more)

### Community 78 - "BorderBandCaptureDriver"
Cohesion: 0.17
Nodes (6): BorderBandCaptureDriver, BandCapture, BuildHeight, Outcome, Tracked, BorderBandCaptureDriverTest

### Community 79 - "Status"
Cohesion: 0.11
Nodes (13): Status, MISSING, STALE, UNSUPPORTED, WORLD_UNSUPPORTED, NativePistonProposalAdapter, Proposal, ResidentPositionCoverage (+5 more)

### Community 80 - ".reason"
Cohesion: 0.14
Nodes (3): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest

### Community 81 - "Chunk"
Cohesion: 0.04
Nodes (43): ConsolidationReservations, BandFactSource, BorderBandIndex, Boundary, Chunk, Revision, RESOLVED, Summary (+35 more)

### Community 82 - ".committedBytes"
Cohesion: 0.13
Nodes (4): CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsageTest

### Community 83 - ".prepare"
Cohesion: 0.08
Nodes (3): SubServerRuntime, Plan, SubServerRuntimeTest

### Community 84 - "ManifestValidatorTest"
Cohesion: 0.13
Nodes (10): ManifestValidator, Reason, INTACT, MISSING_FILE, NO_RECORD, OTHER_DIRECTORY, UNREADABLE, WRONG_LENGTH (+2 more)

### Community 85 - "Position"
Cohesion: 0.07
Nodes (17): BandSteps, Bands, Position, UnsupportedDependency, Dependency, Node, VanillaConductorRule, Output (+9 more)

### Community 86 - ".load"
Cohesion: 0.15
Nodes (3): CoWorldConfig, CoWorldConfigTest, Setting

### Community 87 - "State"
Cohesion: 0.13
Nodes (3): PartitionState, State, ChunkSnapshotCaptureTest

### Community 88 - "CachePublisher"
Cohesion: 0.15
Nodes (3): CachePublisher, SimpleFileVisitor<>, CachePublisherTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.18
Nodes (10): RemoteChunkApplier, ChunkCatchUp, Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending (+2 more)

### Community 91 - "Classified"
Cohesion: 0.13
Nodes (15): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+7 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "SubServerLinkTest"
Cohesion: 0.08
Nodes (3): Hello, SubServerLinkTest, FlushRecorder

### Community 94 - "Snapshot adapter"
Cohesion: 0.06
Nodes (34): NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS, NOT_RESIDENT, WRONG_THREAD, Block entities and pistons, Boundary contract (+26 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.10
Nodes (11): InputApplier, InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY (+3 more)

### Community 97 - "ManifestEntry"
Cohesion: 0.08
Nodes (5): ManifestEntry, RuntimeArtifact, SyncManifest, ManifestEntryTest, SyncManifestTest

### Community 98 - "CompletedCycles"
Cohesion: 0.08
Nodes (14): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+6 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.26
Nodes (4): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest

### Community 104 - ".refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished"
Cohesion: 0.17
Nodes (5): ChunkLightRestore, Layer, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 109 - "ResidentChunkSourceDriver"
Cohesion: 0.11
Nodes (11): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+3 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 111 - "ChunkSectionRestoreTest"
Cohesion: 0.13
Nodes (5): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, ChunkSectionRestoreTest, HolderOwner<>

### Community 112 - ".revisionId"
Cohesion: 0.12
Nodes (6): ClientSyncBridge, Offer, Play, Retention, ClientSyncBridgeTest, Link

### Community 114 - "net.minecraft.nbt.Tag"
Cohesion: 0.14
Nodes (10): CanonicalReader, VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION (+2 more)

### Community 115 - "SubServerLifecycle"
Cohesion: 0.12
Nodes (4): SubServerLifecycle, LinkFactory, SubServerLifecycleTest, java.io.InputStream

### Community 116 - "AdmittedDelta"
Cohesion: 0.13
Nodes (8): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED, RemoteChunkApplierTest

### Community 119 - "ConsolidationScopeProjectionTest"
Cohesion: 0.22
Nodes (4): Scope, ConsolidationScopeProjection, HeldMember, ConsolidationScopeProjectionTest

### Community 120 - ".resolve"
Cohesion: 0.11
Nodes (13): EntityGroupMath, Component, Leash, Node, Position, Riding, Topology, EntityOwnershipTracker (+5 more)

### Community 121 - "CompositeBehaviorMixin.java"
Cohesion: 0.09
Nodes (6): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 122 - "HandoverCoordinator"
Cohesion: 0.15
Nodes (7): HandoverCoordinator, Inbound, Outbound, Peer, PendingAbort, StopEligibility, Unconfirmed

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.09
Nodes (4): EntityCapture, CreeperSwelling, Overlay, EntityCaptureTest

### Community 126 - "ResidentChunkLightBoundary.java"
Cohesion: 0.20
Nodes (3): ResidentChunkLightBoundary, Access, View

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 130 - "AdapterManifestTest"
Cohesion: 0.05
Nodes (10): SnapshotCaptureGameTest, AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, SnapshotAdapter (+2 more)

### Community 131 - ".field"
Cohesion: 0.09
Nodes (3): GoalCoverage, GoalField, GoalCoverageTest

### Community 132 - "net.minecraft.world.level.block.state.BlockState"
Cohesion: 0.08
Nodes (7): BandTokens, LinkedHashMap<>, VanillaNeighborNotificationRule, States, VanillaObserverRearNotificationRule, VanillaObserverRule, StateResolver

### Community 134 - ".create"
Cohesion: 0.18
Nodes (3): CacheEvictor, Result, CacheEvictorTest

### Community 135 - "RngCaptureTest"
Cohesion: 0.19
Nodes (3): RngCaptureTest, LegacyRandomSource, LegacyRandomSource

### Community 136 - "Border-only connection detection"
Cohesion: 0.11
Nodes (18): Band facts, Band state tokens in 26.3, Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Conductor status in 26.3, Dependency-rule requirements, Dust status in 26.3 (+10 more)

### Community 138 - "ClientNetworkBridge.java"
Cohesion: 0.10
Nodes (9): ClientNetworkBridge, JoinOutcome, BOUND, NOT_LIVE, NOT_PAIRED, ClientSettings, HelloSender, SimulationDistanceSender (+1 more)

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.20
Nodes (3): FixedChunkCycleRetention, Result, FixedChunkCycleRetentionTest

### Community 140 - "CoWorldServer"
Cohesion: 0.13
Nodes (14): CoWorldCommon, CoWorldServer, Logging plan, Client package, Common package, Folder structure, Server ownership tests, Server package (+6 more)

### Community 141 - "Partitions"
Cohesion: 0.08
Nodes (6): NativeScheduledRandom, Access, Claim, Partitions, NativeScheduledRandomMixin, NativeScheduledRandomTest

### Community 145 - "InputScope"
Cohesion: 0.32
Nodes (3): InputScope, InputSequencer, Action

### Community 149 - "PublishedLightGate"
Cohesion: 0.16
Nodes (4): PublishedLightGate, Access, Busy, NativeLightPublicationMixin

### Community 150 - "ConsolidationSourcePlannerTest"
Cohesion: 0.23
Nodes (6): ReservationStatus, ACTIVE, CANCELING, EXPIRED_PENDING_RETIREMENT, UnitSources, ConsolidationSourcePlannerTest

### Community 163 - ".rejects"
Cohesion: 0.06
Nodes (6): FinalState, Offer, CacheDeclarationTest, Check, CoWorldPacketsValidationTest, HandoverPacketsTest

### Community 165 - "VanillaPistonMoveRuleTest"
Cohesion: 0.10
Nodes (9): Footprint, Move, Deferral, DeferralOutcome, DEFER, PROCEED, UNRESOLVED, VanillaPistonMoveFootprintTest (+1 more)

### Community 166 - ".view"
Cohesion: 0.22
Nodes (3): ArbitrationRoundReservations, Round, ArbitrationRoundReservationsTest

### Community 167 - "CoWorldPackets"
Cohesion: 0.10
Nodes (10): CoWorldPackets, Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose (+2 more)

### Community 181 - "CacheEvictionFlow"
Cohesion: 0.20
Nodes (4): CacheEvictionFlow, Pass, Settlement, CacheEvictionInventory

### Community 182 - "ChunkTerrainRestore.java"
Cohesion: 0.16
Nodes (3): ChunkTerrainRestore, Staged, ChunkTerrainRestoreTest

### Community 201 - "CacheDirectoryManager"
Cohesion: 0.12
Nodes (3): CacheDirectoryManager, Pin, CacheDirectoryManagerTest

### Community 204 - "SubServerTransport"
Cohesion: 0.19
Nodes (3): SubServerTransport, SubServerTransportSocketTest, SubServerTransportTest

### Community 205 - "ChestInventoryRestore.java"
Cohesion: 0.15
Nodes (6): ChestInventoryRestore, Level, Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks

### Community 206 - "FieldAccessor"
Cohesion: 0.08
Nodes (6): AdapterAccessor, FieldAccessor, MethodAccessor, Mismatch, AdapterAccessorTest, Fixture

### Community 207 - "BandFactCanary"
Cohesion: 0.08
Nodes (7): UnreadableFacts, BandFactCanary, Declaration, Drift, ProbeGetter, VanillaBandFacts, VanillaBandFactsReadTest

### Community 208 - "Boundary"
Cohesion: 0.13
Nodes (8): Boundary, Scope, ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED, RETIRED, ChunkCatchUpTest

### Community 210 - "SnapshotEntityGraph"
Cohesion: 0.11
Nodes (11): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row, Goal, SnapshotArmorStandRestoreTest, Accessors and mixins, Entities and AI (+3 more)

### Community 211 - ".fail"
Cohesion: 0.09
Nodes (3): PublishedLightGateTest, BorderBandIndexTest, ResidentPositionCoverageTest

### Community 215 - "CoWorldLog"
Cohesion: 0.14
Nodes (4): CoWorldClientClient, CoWorldLog, CoWorldLogTest, Notes

### Community 217 - "NodeType"
Cohesion: 0.67
Nodes (3): NodeType, BLOCK, VIRTUAL_QC

### Community 220 - "Answer"
Cohesion: 0.17
Nodes (4): Answer, Flag, Unknown, VanillaDustRuleTest

### Community 239 - "CacheDeclaration"
Cohesion: 0.14
Nodes (13): CacheDeclaration, ServerSyncCoordinatorTest, Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema (+5 more)

### Community 243 - "BorderTopology"
Cohesion: 0.24
Nodes (4): BorderTopology, Band, DimensionStore, BorderTopologyTest

### Community 251 - "RngCapture"
Cohesion: 0.14
Nodes (3): RngCapture, Partition, PositionRandom

### Community 254 - "InputFrontierBindingTest"
Cohesion: 0.23
Nodes (5): InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest, ValueCodec<Chunk>

### Community 268 - "SyncIdentity"
Cohesion: 0.16
Nodes (5): CacheEvictionOrder, Ranked, UseReader, SyncIdentity, CacheEvictionInventoryTest

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 278 - "OneShotFixture"
Cohesion: 0.07
Nodes (3): DoorInteraction, OneShotCapture, OneShotFixture

### Community 279 - "ModStateVetoEvidenceTest"
Cohesion: 0.26
Nodes (4): ModStateVetoEvidence, Applicability, Scope, ModStateVetoEvidenceTest

### Community 280 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 284 - "ConsolidationAttemptLedgerTest"
Cohesion: 0.17
Nodes (7): CancelEvidence, Disarmed, Resumed, Suppressed, NativeCommit, Reclaim, ConsolidationAttemptLedgerTest

### Community 288 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 289 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 291 - "org.junit.jupiter.api.Test"
Cohesion: 0.05
Nodes (7): ClientSettingsTest, CycleResendHistoryTest, ProtocolVersionTest, BandTokensTest, ChunkCatchUpSessionTest, SyncAdmissionTest, NativePistonProposalAdapterTest

### Community 294 - "SyncAdmission"
Cohesion: 0.15
Nodes (7): SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 300 - "PingProber"
Cohesion: 0.26
Nodes (3): PingProber, Echo, Pending

### Community 302 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 304 - "InputApplierTest.java"
Cohesion: 0.18
Nodes (9): Outcome, APPLIED, RETIRED, TICK_NOT_ADVANCING, Outcome, APPLIED, FAILED, NOTHING_PENDING (+1 more)

### Community 305 - "ChunkHashComparerTest"
Cohesion: 0.18
Nodes (10): ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP, Frontier (+2 more)

### Community 306 - "net.minecraft.nbt.ListTag"
Cohesion: 0.15
Nodes (3): BlockSnapshotRestore, BlockSnapshotRestoreTest, SnapshotEntityGraphTest

### Community 307 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.04
Nodes (38): TransferUnit, Proposal, View, Phase, ACTIVE, COMPLETE, GRACE, RECOVERY (+30 more)

### Community 308 - "SubServerProcessTest"
Cohesion: 0.10
Nodes (4): FakeChild, Stdin, SubServerProcessTest, GatedStream

### Community 309 - "Stage"
Cohesion: 0.22
Nodes (9): Stage, ACTIVE, CLOSED, FAILED, HAND_BACK_SHUTDOWN, HANDOVER, NEGOTIATION, STARTUP_WITHOUT_OWNERSHIP (+1 more)

### Community 323 - "SubServerProcess"
Cohesion: 0.08
Nodes (13): SubServerLauncher, SubServerProcess, Launcher, Limits, Log, State, LAUNCHING, NEW (+5 more)

### Community 324 - "CompoundFrame"
Cohesion: 0.21
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 325 - ".hash"
Cohesion: 0.21
Nodes (3): CanonicalChunkHasher, ResidentChunkDeltaInstall, CanonicalChunkHasherTest

### Community 336 - "SnapshotEnvelopeBatch"
Cohesion: 0.11
Nodes (11): ResidentChunkMetadataRestore, MapRows, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow (+3 more)

### Community 340 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 341 - ".stage"
Cohesion: 0.34
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 344 - ".rejection"
Cohesion: 0.24
Nodes (3): Rejection, RequiredClient, RequiredClientTest

### Community 349 - "ResultBroadcasterTest"
Cohesion: 0.50
Nodes (3): ResultBroadcaster, Subscriber, ResultBroadcasterTest

### Community 355 - "net.minecraft.core.BlockPos"
Cohesion: 0.08
Nodes (11): ChunkSnapshotCapture, NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkBlockRestore, ResidentChunkSnapshotInstall, ExpectedBaseline (+3 more)

### Community 356 - "Future ideas"
Cohesion: 0.50
Nodes (4): Cheat detection, Direct client-to-client connection, Future ideas, Half server

### Community 358 - ".tick"
Cohesion: 0.24
Nodes (3): SubServerTpsMeter, Sample, SubServerTpsMeterTest

### Community 361 - "HandshakeHandler"
Cohesion: 0.13
Nodes (6): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 362 - "Reason"
Cohesion: 0.18
Nodes (11): Reason, MATCH, NO_CACHE, OTHER_CACHE_FORMAT, OTHER_CONTENT, OTHER_COWORLD_VERSION, OTHER_HASH_FORMAT, OTHER_MINECRAFT_VERSION (+3 more)

### Community 363 - "Initial sync"
Cohesion: 0.20
Nodes (10): Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync, Mod-state policy, Mods, config, runtime and world scope, Order, Purpose (+2 more)

### Community 364 - "CycleInstallerTest"
Cohesion: 0.13
Nodes (8): CycleInstaller, Outcome, FAILED, INSTALLED, NOTHING_READY, REFUSED_INPUT_FLOOR, REFUSED_PAYLOAD, CycleInstallerTest

### Community 370 - "Logging"
Cohesion: 0.33
Nodes (5): Levels, Logging, Rules, What goes at debug, What goes at normal

### Community 372 - "UpdateResult"
Cohesion: 0.40
Nodes (5): UpdateResult, ACCEPTED, OUT_OF_RANGE, STALE_SEQUENCE, UNKNOWN_SESSION

### Community 373 - "Output"
Cohesion: 0.50
Nodes (4): Output, ACROSS, NONE, UNMODELLED

### Community 374 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, PREPARING, READY, STOP_REQUESTED, STOPPED

### Community 386 - "Testing"
Cohesion: 0.67
Nodes (3): How a test looks, In-game tests, Testing

## Knowledge Gaps
- **179 isolated node(s):** `BOUND`, `NOT_PAIRED`, `NOT_LIVE`, `INTACT`, `NO_RECORD` (+174 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 1042 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **206 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `History`, `net.minecraft.network.FriendlyByteBuf`, `uuid`, `Offer`, `TopologyChangeDecisionTest`, `net.minecraft.network.protocol.common.custom.CustomPacketPayload`, `ClaimArbiterTest`, `Assignment`, `LedgerBackedArbitrationTest`, `OwnershipLedger`, `Attempt`, `HandBackTrackerTest`, `HandoverCoordinatorTest`, `Chunk`, `Classified`, `Snapshot adapter`, `ConsolidationScopeProjectionTest`, `AdapterManifestTest`, `assertequals`, `ConsolidationSourcePlannerTest`, `.rejects`, `VanillaPistonMoveRuleTest`, `.view`, `SnapshotEntityGraph`, `ModStateVetoEvidenceTest`, `ConsolidationAttemptLedgerTest`, `net.minecraft.nbt.ListTag`, `ConsolidationCornerReservationCompositionTest`, `SnapshotEnvelopeBatch`, `list`, `net.minecraft.core.BlockPos`?**
  _High betweenness centrality (0.028) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `BOUND`, `NOT_PAIRED`, `NOT_LIVE` to the rest of the system?**
  _179 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `History` be split into smaller, more focused modules?**
  _Cohesion score 0.10784313725490197 - nodes in this community are weakly interconnected._
- **Why does `Boundary` connect `Chunk` to `ResidentBorderBandCaptureTest`, `VanillaConductorRuleTest`, `VanillaQuasiConnectivityRuleTest`, `TopologyChangeDecisionTest`, `VanillaDirectedSignalRuleTest`, `BandFactsTest`, `VanillaRepeaterComparatorRuleTest`, `BorderBandCaptureDriver`, `Status`, `Position`, `VanillaNeighborNotificationRuleTest`, `RedstoneSetGraphTest`, `MultiBorderPreviewTest`, `ConsolidationSourcePlannerTest`, `VanillaPistonMoveRuleTest`, `.fail`, `Answer`, `BorderTopology`, `net.minecraft.world.level.ChunkPos`, `ConsolidationCornerReservationCompositionTest`, `VanillaObserverRuleTest`, `list`, `VanillaObserverRearNotificationRuleTest`, `.summary`?**
  _High betweenness centrality (0.020) - this node is a cross-community bridge._
- **Should `SyncAllowance` be split into smaller, more focused modules?**
  _Cohesion score 0.09146341463414634 - nodes in this community are weakly interconnected._
- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldServer`, `ChestInventoryRestore.java`, `SnapshotEntityGraph`, `SnapshotEnvelopeBatch`?**
  _High betweenness centrality (0.017) - this node is a cross-community bridge._