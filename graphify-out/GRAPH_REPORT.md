# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 444 files · ~292,496 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 7946 nodes · 30693 edges · 367 communities (156 shown, 211 thin omitted)
- Extraction: 91% EXTRACTED · 9% INFERRED · 0% AMBIGUOUS · INFERRED: 2855 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `c4a63470`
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
- History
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
- net.minecraft.core.BlockPos
- list
- Ownership handover
- BrainCaptureTest
- OwnershipLedger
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
- net.minecraft.world.level.chunk.LevelChunk
- VanillaDirectedSignalRuleTest
- ClientSyncReceiver
- Handshake
- net.minecraft.nbt.Tag
- ServerSyncCoordinator.java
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
- net.minecraft.world.level.ChunkPos
- .set
- .project
- HandoverCoordinatorTest
- .write
- ChunkCatchUp
- ModSetIdentity
- with
- SyncAttempt
- ServerSyncCoordinator
- CacheEvictionGuardTest
- SyncFilePart
- ResidentOutputCycleFactsTest
- SyncIdentity
- .reason
- .load
- .committedBytes
- .prepare
- Owner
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
- CompletedCycles
- CoWorld release App rollout
- BackgroundSyncQueueTest
- VanillaNeighborNotificationRuleTest
- ResidentChunkLightBoundary.java
- VanillaPistonMoveRule
- plan
- stage
- .applyNextAtPausedTickTail
- ResidentChunkSourceOutputStagingTest
- Bugs
- java.util.function.BooleanSupplier
- ClientSyncBridge
- CacheEvictionFlowTest
- VillagerBehaviorCapture
- SubServerLifecycle
- BandFactsTest
- BlockEventCapture
- ConsolidationScopeProjectionTest
- .resolve
- .loadManifest
- HandoverCoordinator
- Hosted release App pilot proposal, not started
- SensingCapture
- net.minecraft.nbt.CompoundTag
- Boundary
- CanonicalWriter
- CoWorld Handshake
- org.spongepowered.asm.mixin.Mixin
- .snapshotEnvelope
- .get
- ObservedStopProjectionTest
- .create
- .replaceAtPausedTickTail
- Face
- RedstoneSetGraphTest
- ClientSettings
- FixedChunkCycleRetentionTest
- CoWorldCommon
- net.minecraft.util.RandomSource
- MultiBorderPreviewTest
- .of
- SyncSendLedger
- .view
- BrainCapture.java
- .encode
- PublishedLightGate
- ConsolidationSourcePlannerTest
- CycleEnvelopeCodec
- .accepts
- ChunkHashComparerTest
- VanillaPistonMoveRuleTest
- SnapshotEntityGraphTest
- .prepare
- SubServerAgent
- CacheEvictionFlow
- Boundary
- CacheDirectoryManager
- SourceHandoverFenceTest
- SubServerTransport
- ConsolidationCornerReservationCompositionTest
- FieldAccessor
- CompositeBehaviorMixin.java
- Partitions
- .project
- net.minecraft.world.level.block.Block
- .fail
- .restore
- net.minecraft.nbt.ListTag
- PathCapture
- .configuringEitherModuleSetsTheSharedDebugSwitch
- net.minecraft.core.Direction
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
- ConsolidationReservationCompositionTest
- CanonicalWriterTest
- AdapterManifestTest
- Phase
- InputScope
- NavigationCapture
- Refusal
- AdapterManifestLoader
- VanillaObserverRearNotificationRuleTest
- CoWorldLog
- CancelStatus
- SetEntityLookTargetSometimesMixin.java
- CoWorldLog
- .unsupported
- Position
- ConsolidationStopProposalTest
- FakeChild
- Stage
- Raw
- InputApplierTest
- HandBackTrackerTest.java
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
- RngCapture
- .receiveHello
- .rejection
- net.minecraft.world.level.block.state.BlockState
- land
- TokenBucketTest
- Kind
- Header
- ConsolidationReadinessTest
- testing.md
- SnapshotEntityGraph
- Reader
- AdapterManifestException
- .declinesUnknownLegacySubclass
- Future ideas
- State
- DeltaProducerTest
- CacheDeclaration
- Reason
- RemoteChunkApplierTest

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
- `Band state tokens in 26.3` --references--> `BandTokens`  [INFERRED]
  docs/redstone.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/redstone/BandTokens.java
- ``subTickCount`` --references--> `TransferUnit`  [INFERRED]
  docs/adapter.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/types/TransferUnit.java

## Import Cycles
- None detected.

## Communities (367 total, 211 thin omitted)

### Community 0 - "ResidentBorderBandCaptureTest"
Cohesion: 0.11
Nodes (5): BandFactSource, ResidentBorderBandCapture, Request, ResidentBorderBandCaptureTest, BandFactSource

### Community 1 - "net.minecraft.world.entity.ai.behavior.BehaviorControl"
Cohesion: 0.09
Nodes (8): AcquirePoiMixin, GoToClosestVillageMixin, InteractWithMixin, SetClosestHomeAsWalkTargetMixin, SetHiddenStateMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 3 - "SyncAllowance"
Cohesion: 0.09
Nodes (3): SyncAllowance, CacheUseIndexTest, SyncAllowanceTest

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.09
Nodes (5): BlockEntityCapture, PistonState, ChunkBlockEntityRestore, BlockEntityCaptureTest, ChunkBlockEntityRestoreTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "History"
Cohesion: 0.07
Nodes (18): DeltaProducer, Produced, HeartbeatEmitter, Emitted, Boundary, Chunk, Frontier, History (+10 more)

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
Cohesion: 0.16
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

### Community 19 - ".prepare"
Cohesion: 0.11
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

### Community 20 - "Decline"
Cohesion: 0.13
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "net.minecraft.core.BlockPos"
Cohesion: 0.06
Nodes (14): Answer, Flag, Unknown, Fact, PlannedFact, UnreadableFacts, BandFactCanary, Declaration (+6 more)

### Community 23 - "list"
Cohesion: 0.03
Nodes (4): SyncPackets, SyncAdmissionResult, ExecutionRoot, SyncFailure

### Community 24 - "Ownership handover"
Cohesion: 0.22
Nodes (9): Complete-state scope, Messages, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer (+1 more)

### Community 25 - "BrainCaptureTest"
Cohesion: 0.12
Nodes (6): Prepared, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "OwnershipLedger"
Cohesion: 0.08
Nodes (20): OwnershipLedger, Abort, Attempt, Boundary, Commit, Fence, Offer, Phase (+12 more)

### Community 27 - "PingProber"
Cohesion: 0.08
Nodes (10): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber, Echo (+2 more)

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 34 - "TopologyChangeDecisionTest"
Cohesion: 0.17
Nodes (8): Outcome, CLASSIFIED, INCOMPLETE_SAMPLE, RESERVED, STALE_SAMPLE, UNRESOLVED_TOPOLOGY, Result, TopologyChangeDecisionTest

### Community 35 - "CachePins"
Cohesion: 0.13
Nodes (4): CachePins, CacheEvictionOrderTest, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 37 - "net.minecraft.network.protocol.common.custom.CustomPacketPayload"
Cohesion: 0.08
Nodes (7): Abort, AbortApplied, Boundary, Commit, Frontier, Stop, HandoverWireTest

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 40 - "LedgerBackedArbitrationTest"
Cohesion: 0.07
Nodes (19): ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner (+11 more)

### Community 41 - "Assignment"
Cohesion: 0.08
Nodes (11): CrossingPredictor, Assignment, OwnerLookup, Position, PlayerAuthorityTracker, StandbyChange, TickCompletion, TickStart (+3 more)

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
Cohesion: 0.10
Nodes (11): SimpleFileVisitor<>, SimpleFileVisitor<>, ManifestBuilder, ChangedDuringBuildException, EntryBudget, EntrySink, FileHasher, Stamp (+3 more)

### Community 47 - "Disconnect"
Cohesion: 0.40
Nodes (5): Cache reconciliation, Clean shutdown, Disconnect, Mid-transfer ownership, Ungraceful loss

### Community 48 - "Server configuration"
Cohesion: 0.50
Nodes (4): Admission and ownership, Performance and verification, Server configuration, Transfer and liveness

### Community 49 - "Entity handover"
Cohesion: 0.50
Nodes (4): Entity handover, Ownership and trigger, Related entities and block references, Tick ordering and state

### Community 50 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.07
Nodes (15): NativeScheduledTickBoundary, NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkSourceTrack, Started, NativeSchedulerEligibility (+7 more)

### Community 53 - "Handshake"
Cohesion: 0.22
Nodes (9): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Required client (+1 more)

### Community 54 - "net.minecraft.nbt.Tag"
Cohesion: 0.09
Nodes (4): BrainCapture, LiveMemories, EntityMemoryCapture, Binding

### Community 55 - "ServerSyncCoordinator.java"
Cohesion: 0.05
Nodes (5): CoWorldDefaults, ProtocolVersion, SubServerLink, LinkException, CoWorldLog

### Community 56 - "DependencyRuleRegistry"
Cohesion: 0.07
Nodes (18): DependencyRuleRegistry, Family, CONDUCTORS, DUST, MODS_NONLOCAL, PISTONS_MOVING_BLOCKS, QUASI_CONNECTIVITY, REPEATERS_COMPARATORS (+10 more)

### Community 57 - ".around"
Cohesion: 0.16
Nodes (3): TpsGuard, TpsGuardTest, ActiveCacheAreaTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.19
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "CacheMetadata"
Cohesion: 0.11
Nodes (3): CacheMetadata, Header, CacheMetadataTest

### Community 61 - "Attempt"
Cohesion: 0.22
Nodes (6): SourceHandoverFence, Attempt, Boundary, Cancellation, Entry, Frontier

### Community 63 - "CacheCompatibilityValidatorTest"
Cohesion: 0.20
Nodes (4): CacheCompatibilityValidator, Decision, Expectation, CacheCompatibilityValidatorTest

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.08
Nodes (10): ChunkSnapshotCapture, NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest, Blocks restore staging (+2 more)

### Community 66 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.04
Nodes (40): Group, Ownership, TransferUnit, Proposal, EntityOwnershipTracker, Plan, TransferCandidate, ConsolidationReadiness (+32 more)

### Community 69 - "HandoverCoordinatorTest"
Cohesion: 0.21
Nodes (4): FinalMarker, Installed, Ready, HandoverCoordinatorTest

### Community 70 - ".write"
Cohesion: 0.20
Nodes (6): ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 71 - "ChunkCatchUp"
Cohesion: 0.13
Nodes (10): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+2 more)

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.10
Nodes (12): ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE, COMMITTING (+4 more)

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.14
Nodes (4): CoWorldServer, Rejection, ServerSyncCoordinator, Session

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.14
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 77 - "SyncFilePart"
Cohesion: 0.10
Nodes (3): SyncCacheStatus, SyncFilePart, SyncWireTest

### Community 79 - "SyncIdentity"
Cohesion: 0.11
Nodes (11): ManifestValidator, Reason, INTACT, MISSING_FILE, NO_RECORD, OTHER_DIRECTORY, UNREADABLE, WRONG_LENGTH (+3 more)

### Community 80 - ".reason"
Cohesion: 0.16
Nodes (3): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest

### Community 81 - ".load"
Cohesion: 0.13
Nodes (3): CoWorldConfig, CoWorldConfigTest, Setting

### Community 82 - ".committedBytes"
Cohesion: 0.13
Nodes (4): CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsageTest

### Community 84 - "Owner"
Cohesion: 0.08
Nodes (21): ConsolidationAttempts, CancelEvidence, Disarmed, Resumed, Suppressed, Cancellation, CommitPlan, Endpoint (+13 more)

### Community 85 - "Bands"
Cohesion: 0.06
Nodes (21): BandSteps, Bands, UnsupportedDependency, Dependency, Rule, VanillaConductorRule, Output, DIRECT (+13 more)

### Community 86 - "org.junit.jupiter.api.Test"
Cohesion: 0.06
Nodes (6): ResendHistoryTest, SubServerTpsMeterTest, CycleResendHistoryTest, BandTokensTest, ChunkCatchUpSessionTest, SyncAdmissionTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.08
Nodes (21): RemoteChunkApplier, Outcome, APPLIED, FAILED, NOTHING_PENDING, RETIRED, AdmittedDelta, State (+13 more)

### Community 91 - "ModStateVetoEvidenceTest"
Cohesion: 0.09
Nodes (19): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+11 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "SubServerLinkTest"
Cohesion: 0.08
Nodes (3): Hello, SubServerLinkTest, FlushRecorder

### Community 94 - "Snapshot adapter"
Cohesion: 0.08
Nodes (26): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Encoding and restore, Entities and AI, `extra.block_events`, Fail-closed rules (+18 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.11
Nodes (15): InputApplier, Outcome, APPLIED, RETIRED, TICK_NOT_ADVANCING, InputReplayWindow, CausePage, Offer (+7 more)

### Community 97 - "ManifestEntry"
Cohesion: 0.06
Nodes (6): ManifestEntry, RuntimeArtifact, SyncManifest, CacheDeclarationTest, ManifestEntryTest, SyncManifestTest

### Community 98 - "CompletedCycles"
Cohesion: 0.05
Nodes (24): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+16 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 104 - "ResidentChunkLightBoundary.java"
Cohesion: 0.10
Nodes (8): ChunkLightRestore, Layer, ResidentChunkLightBoundary, Access, View, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 105 - "VanillaPistonMoveRule"
Cohesion: 0.20
Nodes (7): VanillaPistonMoveRule, Deferral, DeferralOutcome, DEFER, PROCEED, UNRESOLVED, IncompleteProposal

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - ".applyNextAtPausedTickTail"
Cohesion: 0.10
Nodes (5): CanonicalReader, Limits, ResidentChunkSnapshotInstall, ExpectedBaseline, CanonicalReaderTest

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 111 - "java.util.function.BooleanSupplier"
Cohesion: 0.19
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 112 - "ClientSyncBridge"
Cohesion: 0.10
Nodes (7): ClientNetworkBridge, ClientSyncBridge, Offer, Play, Retention, ClientSyncBridgeTest, Link

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 115 - "SubServerLifecycle"
Cohesion: 0.10
Nodes (6): SubServerLifecycle, LinkFactory, SubServerTpsMeter, Sample, SubServerLifecycleTest, java.io.InputStream

### Community 116 - "BandFactsTest"
Cohesion: 0.16
Nodes (3): BlockEntityShape, ProposedCell, BandFactsTest

### Community 119 - "ConsolidationScopeProjectionTest"
Cohesion: 0.22
Nodes (3): Scope, ConsolidationScopeProjection, ConsolidationScopeProjectionTest

### Community 120 - ".resolve"
Cohesion: 0.12
Nodes (10): EntityGroupMath, Component, Leash, Node, Position, Riding, Topology, CompletedGroup (+2 more)

### Community 121 - ".loadManifest"
Cohesion: 0.28
Nodes (5): AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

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
Cohesion: 0.09
Nodes (9): Boundary, Scope, ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED, RETIRED, ChunkCatchUpTest (+1 more)

### Community 127 - "CanonicalWriter"
Cohesion: 0.06
Nodes (8): CanonicalNbt, CanonicalWriter, CompoundFrame, Frame, ListFrame, ExtraCapture, BlockCaptureTest, ExtraCaptureTest

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.09
Nodes (11): BabyFollowAdultMixin, InsideBrownianWalkMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetWalkTargetFromBlockMemoryMixin, SetWalkTargetFromLookTargetMixin, SocializeAtBellMixin, VillageBoundRandomStrollMixin (+3 more)

### Community 131 - ".get"
Cohesion: 0.09
Nodes (3): GoalCoverage, GoalField, GoalCoverageTest

### Community 134 - ".create"
Cohesion: 0.20
Nodes (3): CacheEvictor, Result, CacheEvictorTest

### Community 135 - ".replaceAtPausedTickTail"
Cohesion: 0.09
Nodes (10): ChunkHeightmapRestore, Layer, ChunkTerrainRestore, Staged, ResidentChunkMetadataRestore, MapRows, ChunkHeightmapRestoreTest, ChunkTerrainRestoreTest (+2 more)

### Community 136 - "Face"
Cohesion: 0.13
Nodes (9): Face, DOWN, EAST, NORTH, SOUTH, UP, WEST, VanillaQuasiConnectivityRule (+1 more)

### Community 137 - "RedstoneSetGraphTest"
Cohesion: 0.12
Nodes (5): Coverage, PARTIAL, UNBOUNDED, Component, RedstoneSetGraphTest

### Community 138 - "ClientSettings"
Cohesion: 0.17
Nodes (3): ClientSettings, HelloSender, ClientSettingsTest

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.11
Nodes (6): ResendHistory, CycleResendHistory, Batch, FixedChunkCycleRetention, Result, FixedChunkCycleRetentionTest

### Community 140 - "CoWorldCommon"
Cohesion: 0.09
Nodes (19): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Server ownership tests, Server package, Shared tests (+11 more)

### Community 141 - "net.minecraft.util.RandomSource"
Cohesion: 0.14
Nodes (4): NativeScheduledRandom, Access, Claim, NativeScheduledRandomTest

### Community 144 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 145 - ".view"
Cohesion: 0.22
Nodes (3): ArbitrationRoundReservations, Round, ArbitrationRoundReservationsTest

### Community 147 - ".encode"
Cohesion: 0.10
Nodes (5): CappedBytes, ValueCodec<Chunk>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

### Community 149 - "PublishedLightGate"
Cohesion: 0.11
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, NativeScheduledRandomMixin

### Community 161 - "CycleEnvelopeCodec"
Cohesion: 0.09
Nodes (6): Change, Target, CycleEnvelopeCodec, Envelope, Limits, FixedChunkCycleEnvelopeTest

### Community 163 - ".accepts"
Cohesion: 0.08
Nodes (6): FinalState, Offer, OwnerRef, Check, CoWorldPacketsValidationTest, HandoverPacketsTest

### Community 164 - "ChunkHashComparerTest"
Cohesion: 0.10
Nodes (13): CanonicalChunkHasher, ResidentChunkDeltaInstall, ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT (+5 more)

### Community 165 - "VanillaPistonMoveRuleTest"
Cohesion: 0.08
Nodes (5): Footprint, Move, NativePistonProposalAdapterTest, VanillaPistonMoveFootprintTest, VanillaPistonMoveRuleTest

### Community 181 - "CacheEvictionFlow"
Cohesion: 0.20
Nodes (4): CacheEvictionFlow, Pass, Settlement, CacheEvictionInventory

### Community 182 - "Boundary"
Cohesion: 0.09
Nodes (21): BorderBandIndex, Boundary, Chunk, Detection, Revision, Status, MISSING, STALE (+13 more)

### Community 201 - "CacheDirectoryManager"
Cohesion: 0.12
Nodes (3): CacheDirectoryManager, Pin, CacheDirectoryManagerTest

### Community 204 - "SubServerTransport"
Cohesion: 0.20
Nodes (3): SubServerTransport, SubServerTransportSocketTest, SubServerTransportTest

### Community 206 - "FieldAccessor"
Cohesion: 0.08
Nodes (7): AdapterAccessor, FieldAccessor, MethodAccessor, Mismatch, Timing, AdapterAccessorTest, Fixture

### Community 207 - "CompositeBehaviorMixin.java"
Cohesion: 0.15
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 208 - "Partitions"
Cohesion: 0.18
Nodes (3): Partition, Partitions, PositionRandom

### Community 209 - ".project"
Cohesion: 0.25
Nodes (3): StoppedReceipt, ObservedStopProjection, StopAttemptBinding

### Community 213 - "net.minecraft.nbt.ListTag"
Cohesion: 0.08
Nodes (13): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, ResidentChunkBlockRestore, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows (+5 more)

### Community 215 - ".configuringEitherModuleSetsTheSharedDebugSwitch"
Cohesion: 0.17
Nodes (8): CoWorldLogTest, Capture and restore, Exact encoding, Narrow native routing, Partition model, `random` compound, Tests, Verified native shape

### Community 217 - "net.minecraft.core.Direction"
Cohesion: 0.05
Nodes (6): BandFacts, Query, CONDUCTOR, DIRECT_SIGNAL, SIGNAL, SUPPORT

### Community 239 - "RngCaptureTest"
Cohesion: 0.13
Nodes (4): PartitionState, State, ChunkSnapshotCaptureTest, RngCaptureTest

### Community 243 - "ChestInventoryRestore.java"
Cohesion: 0.14
Nodes (4): ChestInventoryRestore, Level, ChestInventoryRestoreTest, Block entities: canonical data hygiene

### Community 254 - "InputFrontierBindingTest"
Cohesion: 0.27
Nodes (4): InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 283 - "Phase"
Cohesion: 0.25
Nodes (8): Phase, ARMED, CANCEL_PENDING, CANCELED, OPEN, REVOKED, STOPPED, SUPPRESSED

### Community 284 - "InputScope"
Cohesion: 0.20
Nodes (4): InputDelivery, InputScope, InputSequencer, Action

### Community 288 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 294 - "CoWorldLog"
Cohesion: 0.28
Nodes (3): CoWorldClientClient, CoWorldLog, Notes

### Community 300 - "CancelStatus"
Cohesion: 0.40
Nodes (5): CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED, NEEDS_NATIVE

### Community 305 - ".unsupported"
Cohesion: 0.12
Nodes (5): WorldBootstrapStaging, AfterManifest, SaveGeneration, SimpleFileVisitor<>, WorldManifest

### Community 306 - "Position"
Cohesion: 0.11
Nodes (11): Position, NativePistonProposalAdapter, Proposal, ResidentPositionCoverage, Candidate, Proof, VanillaPistonMoveFootprint, Refused (+3 more)

### Community 309 - "Stage"
Cohesion: 0.22
Nodes (9): Stage, ACTIVE, CLOSED, FAILED, HAND_BACK_SHUTDOWN, HANDOVER, NEGOTIATION, STARTUP_WITHOUT_OWNERSHIP (+1 more)

### Community 312 - "HandBackTrackerTest.java"
Cohesion: 0.25
Nodes (6): Phase, ACTIVE, COMPLETE, GRACE, RECOVERY, RETURNING

### Community 313 - "SyncAdmission"
Cohesion: 0.10
Nodes (9): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+1 more)

### Community 314 - "Redstone"
Cohesion: 0.50
Nodes (4): Purpose, Redstone, Topology changes and moving machines, Whole-set ownership

### Community 323 - "SubServerProcess"
Cohesion: 0.07
Nodes (11): SubServerLauncher, SubServerProcess, Launcher, Limits, Log, Waiter, Plan, SubServerLauncherTest (+3 more)

### Community 324 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 325 - "Border-only connection detection"
Cohesion: 0.13
Nodes (15): VanillaDustRule, Band facts, Band state tokens in 26.3, Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Conductor status in 26.3, Dependency-rule requirements (+7 more)

### Community 334 - "CacheEvictionOrder"
Cohesion: 0.33
Nodes (3): CacheEvictionOrder, Ranked, UseReader

### Community 336 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 345 - "net.minecraft.world.level.block.state.BlockState"
Cohesion: 0.10
Nodes (4): BlockCapture, BandTokens, LinkedHashMap<>, BandFactCanaryTest

### Community 346 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 348 - "Kind"
Cohesion: 0.33
Nodes (6): Kind, MOVEMENT, POTENTIAL_QC, SIGNAL, STRUCTURAL, UPDATE

### Community 349 - "Header"
Cohesion: 0.32
Nodes (6): Header, Pending, ResultBroadcaster, Plan, Subscriber, ResultBroadcasterTest

### Community 352 - "SnapshotEntityGraph"
Cohesion: 0.20
Nodes (4): SnapshotEntityGraph, Member, Row, SnapshotArmorStandRestoreTest

### Community 358 - "State"
Cohesion: 0.40
Nodes (5): State, LAUNCHING, NEW, STARTED, STOPPED

### Community 363 - "CacheDeclaration"
Cohesion: 0.14
Nodes (13): CacheDeclaration, ServerSyncCoordinatorTest, Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema (+5 more)

### Community 364 - "Reason"
Cohesion: 0.18
Nodes (11): Reason, MATCH, NO_CACHE, OTHER_CACHE_FORMAT, OTHER_CONTENT, OTHER_COWORLD_VERSION, OTHER_HASH_FORMAT, OTHER_MINECRAFT_VERSION (+3 more)

## Knowledge Gaps
- **172 isolated node(s):** `INTACT`, `NO_RECORD`, `UNREADABLE`, `OTHER_DIRECTORY`, `MISSING_FILE` (+167 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 1013 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **211 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Position` connect `Position` to `ResidentBorderBandCaptureTest`, `net.minecraft.core.BlockPos`, `list`, `VanillaConductorRuleTest`, `VanillaQuasiConnectivityRuleTest`, `TopologyChangeDecisionTest`, `LedgerBackedArbitrationTest`, `VanillaDirectedSignalRuleTest`, `VanillaRepeaterComparatorRuleTest`, `net.minecraft.world.level.ChunkPos`, `Bands`, `VanillaNeighborNotificationRuleTest`, `VanillaPistonMoveRule`, `BandFactsTest`, `Face`, `RedstoneSetGraphTest`, `MultiBorderPreviewTest`, `BrainCapture.java`, `ConsolidationSourcePlannerTest`, `VanillaPistonMoveRuleTest`, `Boundary`, `ConsolidationCornerReservationCompositionTest`, `.fail`, `net.minecraft.core.Direction`, `VanillaDustRuleTest`, `ConsolidationReservationCompositionTest`, `VanillaObserverRearNotificationRuleTest`, `Border-only connection detection`, `VanillaObserverRuleTest`, `net.minecraft.world.level.block.state.BlockState`?**
  _High betweenness centrality (0.026) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `INTACT`, `NO_RECORD`, `UNREADABLE` to the rest of the system?**
  _172 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ResidentBorderBandCaptureTest` be split into smaller, more focused modules?**
  _Cohesion score 0.10714285714285714 - nodes in this community are weakly interconnected._
- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `net.minecraft.network.FriendlyByteBuf`, `list`, `OwnershipLedger`, `TopologyChangeDecisionTest`, `net.minecraft.network.protocol.common.custom.CustomPacketPayload`, `LedgerBackedArbitrationTest`, `ServerSyncCoordinator.java`, `Attempt`, `HandBackTrackerTest`, `HandoverCoordinatorTest`, `Owner`, `ModStateVetoEvidenceTest`, `Snapshot adapter`, `CompletedCycles`, `VanillaPistonMoveRule`, `.applyNextAtPausedTickTail`, `ConsolidationScopeProjectionTest`, `.snapshotEnvelope`, `ObservedStopProjectionTest`, `.view`, `ConsolidationSourcePlannerTest`, `.accepts`, `VanillaPistonMoveRuleTest`, `SnapshotEntityGraphTest`, `Boundary`, `SourceHandoverFenceTest`, `ConsolidationCornerReservationCompositionTest`, `net.minecraft.nbt.ListTag`, `.bind`, `ConsolidationReservationCompositionTest`, `AdapterManifestTest`, `ConsolidationStopProposalTest`, `HandBackTrackerTest.java`, `ConsolidationReadinessTest`, `SnapshotEntityGraph`?**
  _High betweenness centrality (0.025) - this node is a cross-community bridge._
- **Should `net.minecraft.world.entity.ai.behavior.BehaviorControl` be split into smaller, more focused modules?**
  _Cohesion score 0.09285714285714286 - nodes in this community are weakly interconnected._
- **Why does `SyncAdmission` connect `SyncAdmission` to `list`, `CachePins`, `ServerSyncCoordinator.java`, `.write`, `ServerSyncCoordinator`, `ManifestEntry`?**
  _High betweenness centrality (0.020) - this node is a cross-community bridge._