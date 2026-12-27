# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 467 files · ~303,020 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 8200 nodes · 31713 edges · 381 communities (170 shown, 211 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 3035 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `a6341af7`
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
- Reader
- dry_run
- StateResolver
- path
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
- .replaceAtPausedTickTail
- VanillaDirectedSignalRuleTest
- BandFactsTest
- CoWorldPackets
- net.minecraft.nbt.Tag
- LedgerBackedArbitrationTest
- Family
- .around
- ResidentChunkDeltaBindingTest
- CacheMetadata
- VanillaRepeaterComparatorRuleTest
- Attempt
- .loadOrCreate
- SyncIdentity
- HandBackTrackerTest
- ScheduledTickCapture
- ClientSyncReceiver
- PlannedFact
- .project
- HandoverCoordinatorTest
- .write
- RngCaptureTest
- ManifestValidatorTest
- with
- SyncAttempt
- SyncAdmissionResult
- CacheEvictionGuardTest
- ExecutionSource
- OwnershipSessions
- net.minecraft.world.level.block.state.BlockState
- .reason
- Chunk
- .committedBytes
- .prepare
- CompositeBehaviorMixin.java
- Position
- FixedChunkCycleEnvelopeTest
- uuid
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
- CompletedCyclesTest
- CoWorld release App rollout
- BackgroundSyncQueueTest
- VanillaNeighborNotificationRuleTest
- .refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished
- .acceptSession
- plan
- stage
- Limits
- ResidentOutputCycleFactsTest
- Bugs
- ChunkSectionRestoreTest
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
- Partitions
- AdapterManifestTest
- .field
- org.junit.jupiter.api.Test
- .create
- net.minecraft.world.level.biome.Biome
- Border-only connection detection
- RedstoneSetGraphTest
- .register
- FixedChunkCycleRetentionTest
- CoWorldCommon
- net.minecraft.util.RandomSource
- MultiBorderPreviewTest
- .of
- SyncAdmissionTest
- .view
- java.io.DataOutput
- PublishedLightGate
- ConsolidationSourcePlannerTest
- .get
- .accepts
- CanonicalWriterTest
- VanillaPistonMoveRuleTest
- SnapshotEntityGraphTest
- ResidentChunkSourceTrack
- SubServerAgent
- CacheEvictionFlow
- InputScope
- TokenBucketTest
- CacheDirectoryManager
- .stage
- SubServerTransport
- SnapshotEnvelopeBatch
- FieldAccessor
- Fact
- ChunkCatchUpSession
- Phase
- .debug
- .fail
- CycleEnvelopeCodec
- OwnershipSpine
- PathCapture
- CoWorldLog
- net.minecraft.world.level.ChunkPos
- VanillaDustRuleTest
- Technical Plan (Architecture)
- .stage
- UnknownRandomSource
- State
- InputFrontierBindingTest
- CanonicalNbtTest
- InputWatermark
- OwnedChunkTickets
- .read
- net.minecraft.world.entity.LivingEntity
- OneShotStateMixin
- SimulationDistanceUpdateTest
- env
- ExtraCapture
- DeltaProducerTest
- .requireFullHeightmaps
- NavigationCapture
- Refusal
- AdapterManifestLoader.java
- VanillaObserverRearNotificationRuleTest
- .unsupported
- .tick
- check
- SnapshotAdapter
- ChunkHashComparerTest
- .stage
- ConsolidationReadinessCompositionTest
- FakeChild
- Stage
- Raw
- InputApplierTest
- ConsolidationCornerReservationCompositionTest
- SyncAdmission
- SyncFilePart
- CycleResendAdmissionTest
- SubServerProcess
- .add
- HeartbeatEmitterTest
- PingMonitor
- History
- .replaceAtPausedTickTail
- VanillaObserverRuleTest
- land
- .collect
- .rejection
- list
- SnapshotEntityGraph
- ResultBroadcasterTest
- .requireConsistent
- DeltaProducer
- ResidentChunkLightBoundary
- CanonicalReader
- NativeTailCapture
- Future ideas
- CacheEvictionOrder
- State
- .restore
- ServerSyncCoordinator.java
- Query
- RemoteChunkApplierTest
- .applyNextAtPausedTickTail
- Logging
- Session
- .bounded
- ReservationStatus
- CycleInstallerTest
- NodeType
- java.nio.file.FileVisitResult
- NativeSchedulerEligibility
- UpdateResult
- ChildMain
- Testing

## God Nodes (most connected - your core abstractions)
1. `Position` - 204 edges
2. `TransferUnit` - 202 edges
3. `OwnershipLedger` - 142 edges
4. `ManifestEntry` - 119 edges
5. `Chunk` - 117 edges
6. `CanonicalWriter` - 115 edges
7. `Boundary` - 115 edges
8. `SyncManifest` - 112 edges
9. `History` - 98 edges
10. `SubServer` - 90 edges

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

## Communities (381 total, 211 thin omitted)

### Community 0 - "ResidentBorderBandCaptureTest"
Cohesion: 0.12
Nodes (4): ResidentBorderBandCapture, Request, ResidentBorderBandCaptureTest, BandFactSource

### Community 1 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.06
Nodes (22): OneShotAccess, AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithDoorMixin, InteractWithMixin, PiglinAiMixin (+14 more)

### Community 4 - "net.minecraft.network.FriendlyByteBuf"
Cohesion: 0.08
Nodes (3): HandoverPackets, OwnerRef, SimulationDistanceUpdate

### Community 5 - "with"
Cohesion: 0.06
Nodes (43): defaults, runs-on, steps, defaults, runs-on, steps, run, defaults (+35 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.14
Nodes (3): BlockEntityCapture, PistonState, BlockEntityCaptureTest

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
Cohesion: 0.11
Nodes (16): Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT, WRONG_SCOPE, Kind, ALREADY_APPLIED (+8 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.25
Nodes (8): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Deferred ideas, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - "CacheUseIndex"
Cohesion: 0.19
Nodes (4): CacheUseIndex, AtomicMove, SpaceProbe, State

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.17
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

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "StateResolver"
Cohesion: 0.07
Nodes (14): Face, DOWN, EAST, NORTH, SOUTH, UP, WEST, VanillaBandFacts (+6 more)

### Community 23 - "path"
Cohesion: 0.05
Nodes (4): SyncPackets, ModSetIdentity, ExecutionRoot, SyncFailure

### Community 24 - "Ownership handover"
Cohesion: 0.22
Nodes (9): Complete-state scope, Messages, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer (+1 more)

### Community 25 - "BrainCaptureTest"
Cohesion: 0.09
Nodes (6): Prepared, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "Offer"
Cohesion: 0.11
Nodes (4): Abort, Attempt, Offer, OwnershipLedgerTest

### Community 27 - "Decline"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 35 - "CachePins"
Cohesion: 0.14
Nodes (5): CachePins, WriteQueue, CacheEvictionOrderTest, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 37 - "net.minecraft.network.protocol.common.custom.CustomPacketPayload"
Cohesion: 0.09
Nodes (8): Abort, AbortApplied, Boundary, Commit, Frontier, Installed, Stop, HandoverWireTest

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 39 - "WorldBootstrapStagingTest"
Cohesion: 0.10
Nodes (5): WorldBootstrapStaging, AfterManifest, SaveGeneration, SimpleFileVisitor<>, WorldBootstrapStagingTest

### Community 40 - "ClaimArbiter"
Cohesion: 0.11
Nodes (13): ClaimArbiter, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner, Position (+5 more)

### Community 41 - "Assignment"
Cohesion: 0.07
Nodes (12): CrossingPredictor, Assignment, OwnerLookup, Position, PlayerAuthorityTracker, StandbyChange, TickCompletion, TickStart (+4 more)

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

### Community 50 - ".replaceAtPausedTickTail"
Cohesion: 0.17
Nodes (4): ChestInventoryRestore, Level, ChestInventoryRestoreTest, Block entities: canonical data hygiene

### Community 51 - "VanillaDirectedSignalRuleTest"
Cohesion: 0.06
Nodes (4): CoWorldConfig, CoWorldConfigTest, Setting, VanillaDirectedSignalRuleTest

### Community 52 - "BandFactsTest"
Cohesion: 0.16
Nodes (3): BlockEntityShape, ProposedCell, BandFactsTest

### Community 53 - "CoWorldPackets"
Cohesion: 0.08
Nodes (11): CoWorldPackets, CoWorldPacketsValidationTest, Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines (+3 more)

### Community 54 - "net.minecraft.nbt.Tag"
Cohesion: 0.09
Nodes (5): BrainCapture, LiveMemories, EntityMemoryCapture, Binding, MovementBehaviorCapture

### Community 55 - "LedgerBackedArbitrationTest"
Cohesion: 0.15
Nodes (5): LedgerBackedArbitration, MemberSample, Sample, View, LedgerBackedArbitrationTest

### Community 56 - "Family"
Cohesion: 0.07
Nodes (14): Family, CONDUCTORS, DUST, MODS_NONLOCAL, PISTONS_MOVING_BLOCKS, QUASI_CONNECTIVITY, REPEATERS_COMPARATORS, SIGNAL (+6 more)

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.20
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "CacheMetadata"
Cohesion: 0.11
Nodes (3): CacheMetadata, Header, CacheMetadataTest

### Community 61 - "Attempt"
Cohesion: 0.05
Nodes (24): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+16 more)

### Community 63 - "SyncIdentity"
Cohesion: 0.08
Nodes (19): CacheDeclaration, ProtocolVersion, SyncIdentity, CacheCompatibilityValidator, Decision, Expectation, Reason, MATCH (+11 more)

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.08
Nodes (10): ChunkSnapshotCapture, NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest, Blocks restore staging (+2 more)

### Community 67 - "PlannedFact"
Cohesion: 0.11
Nodes (4): PlannedFact, BandFactSource, BandFactSource, VanillaBandFactsTest

### Community 69 - "HandoverCoordinatorTest"
Cohesion: 0.22
Nodes (3): FinalMarker, Ready, HandoverCoordinatorTest

### Community 70 - ".write"
Cohesion: 0.20
Nodes (6): ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 72 - "ManifestValidatorTest"
Cohesion: 0.10
Nodes (10): ManifestValidator, Reason, INTACT, MISSING_FILE, NO_RECORD, OTHER_DIRECTORY, UNREADABLE, WRONG_LENGTH (+2 more)

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.09
Nodes (12): Pin, ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE (+4 more)

### Community 75 - "SyncAdmissionResult"
Cohesion: 0.09
Nodes (6): SyncAdmissionResult, CoWorldServer, Rejection, RedstoneRuleGate, ServerSyncCoordinator, Session

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.16
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 78 - "OwnershipSessions"
Cohesion: 0.16
Nodes (5): Peer, HandoverPeers, OwnershipSessions, HandoverPeersTest, OwnershipSessionsTest

### Community 79 - "net.minecraft.world.level.block.state.BlockState"
Cohesion: 0.03
Nodes (15): BlockCapture, ChunkTerrainRestore, Staged, ResidentChunkBlockRestore, SelectedBlockEntityRow, BandTokens, ChunkCatchUp, NativePistonProposalAdapter (+7 more)

### Community 80 - ".reason"
Cohesion: 0.14
Nodes (3): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest

### Community 81 - "Chunk"
Cohesion: 0.04
Nodes (56): ConsolidationReservations, HELD, BorderBandIndex, Boundary, Chunk, Revision, Status, MISSING (+48 more)

### Community 83 - ".prepare"
Cohesion: 0.08
Nodes (3): SubServerRuntime, Plan, SubServerRuntimeTest

### Community 84 - "CompositeBehaviorMixin.java"
Cohesion: 0.11
Nodes (5): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, ConnectionSendMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 85 - "Position"
Cohesion: 0.07
Nodes (17): BandSteps, Bands, Position, UnsupportedDependency, Dependency, Node, VanillaConductorRule, Output (+9 more)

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

### Community 93 - "SubServerLinkTest"
Cohesion: 0.07
Nodes (5): SubServerLink, Hello, LinkException, SubServerLinkTest, FlushRecorder

### Community 94 - "Snapshot adapter"
Cohesion: 0.06
Nodes (34): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Capture and restore, Encoding and restore, Entities and AI, Exact encoding (+26 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.10
Nodes (15): InputApplier, Outcome, APPLIED, RETIRED, TICK_NOT_ADVANCING, InputReplayWindow, CausePage, Offer (+7 more)

### Community 97 - "ManifestEntry"
Cohesion: 0.06
Nodes (6): ManifestEntry, RuntimeArtifact, SyncManifest, CacheDeclarationTest, ManifestEntryTest, SyncManifestTest

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 104 - ".refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished"
Cohesion: 0.18
Nodes (5): ChunkLightRestore, Layer, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - "Limits"
Cohesion: 0.13
Nodes (4): Limits, ResidentChunkSnapshotInstall, ExpectedBaseline, CanonicalReaderTest

### Community 109 - "ResidentOutputCycleFactsTest"
Cohesion: 0.06
Nodes (12): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+4 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 112 - "ClientSyncBridge"
Cohesion: 0.11
Nodes (6): ClientSyncBridge, Offer, Play, Retention, ClientSyncBridgeTest, Link

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.16
Nodes (8): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST

### Community 115 - "SubServerLifecycle"
Cohesion: 0.13
Nodes (4): SubServerLifecycle, LinkFactory, SubServerLifecycleTest, java.io.InputStream

### Community 116 - "AdmittedDelta"
Cohesion: 0.10
Nodes (13): RemoteChunkApplier, Outcome, APPLIED, FAILED, NOTHING_PENDING, RETIRED, AdmittedDelta, State (+5 more)

### Community 119 - "ConsolidationScopeProjectionTest"
Cohesion: 0.08
Nodes (18): ConsolidationAttempts, Suppressed, CommitPlan, Endpoint, Group, Id, NativeCommit, Progress (+10 more)

### Community 120 - ".resolve"
Cohesion: 0.11
Nodes (13): EntityGroupMath, Component, Leash, Node, Position, Riding, Topology, EntityOwnershipTracker (+5 more)

### Community 121 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 122 - "HandoverCoordinator"
Cohesion: 0.15
Nodes (6): HandoverCoordinator, Inbound, Outbound, PendingAbort, StopEligibility, Unconfirmed

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.09
Nodes (4): EntityCapture, CreeperSwelling, Overlay, EntityCaptureTest

### Community 126 - "Boundary"
Cohesion: 0.08
Nodes (5): Boundary, Scope, ChunkCatchUpSessionTest, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 127 - "CanonicalWriter"
Cohesion: 0.09
Nodes (3): CanonicalNbt, CanonicalWriter, BlockCaptureTest

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - "Partitions"
Cohesion: 0.21
Nodes (3): Partition, Partitions, NativeScheduledRandomTest

### Community 131 - ".field"
Cohesion: 0.10
Nodes (3): GoalCoverage, GoalField, GoalCoverageTest

### Community 132 - "org.junit.jupiter.api.Test"
Cohesion: 0.06
Nodes (6): ClientSettingsTest, ResendHistoryTest, CycleResendHistoryTest, ProtocolVersionTest, BandTokensTest, CacheUseIndexTest

### Community 134 - ".create"
Cohesion: 0.18
Nodes (3): CacheEvictor, Result, CacheEvictorTest

### Community 135 - "net.minecraft.world.level.biome.Biome"
Cohesion: 0.27
Nodes (3): ResidentChunkBiomeRestore, Change, HolderOwner<>

### Community 136 - "Border-only connection detection"
Cohesion: 0.11
Nodes (18): Band facts, Band state tokens in 26.3, Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Conductor status in 26.3, Dependency-rule requirements, Dust status in 26.3 (+10 more)

### Community 138 - ".register"
Cohesion: 0.14
Nodes (5): ClientNetworkBridge, ClientSettings, HelloSender, SimulationDistanceSender, SimulationDistanceSenderTest

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.20
Nodes (3): FixedChunkCycleRetention, Result, FixedChunkCycleRetentionTest

### Community 140 - "CoWorldCommon"
Cohesion: 0.14
Nodes (13): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Server ownership tests, Server package, Shared tests (+5 more)

### Community 141 - "net.minecraft.util.RandomSource"
Cohesion: 0.12
Nodes (4): NativeScheduledRandom, Access, Claim, NativeScheduledRandomMixin

### Community 144 - "SyncAdmissionTest"
Cohesion: 0.12
Nodes (6): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncAdmissionTest, SyncSendLedgerTest

### Community 145 - ".view"
Cohesion: 0.22
Nodes (4): ArbitrationRoundReservations, Round, Claimant, ArbitrationRoundReservationsTest

### Community 147 - "java.io.DataOutput"
Cohesion: 0.11
Nodes (5): CappedBytes, ValueCodec<Chunk>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

### Community 149 - "PublishedLightGate"
Cohesion: 0.16
Nodes (4): PublishedLightGate, Access, Busy, NativeLightPublicationMixin

### Community 163 - ".accepts"
Cohesion: 0.14
Nodes (4): FinalState, Offer, Check, HandoverPacketsTest

### Community 165 - "VanillaPistonMoveRuleTest"
Cohesion: 0.07
Nodes (10): Footprint, Move, Deferral, DeferralOutcome, DEFER, PROCEED, UNRESOLVED, NativePistonProposalAdapterTest (+2 more)

### Community 181 - "CacheEvictionFlow"
Cohesion: 0.26
Nodes (3): CacheEvictionFlow, Pass, Settlement

### Community 182 - "InputScope"
Cohesion: 0.26
Nodes (4): InputDelivery, InputScope, InputSequencer, Action

### Community 203 - ".stage"
Cohesion: 0.34
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 204 - "SubServerTransport"
Cohesion: 0.20
Nodes (3): SubServerTransport, SubServerTransportSocketTest, SubServerTransportTest

### Community 205 - "SnapshotEnvelopeBatch"
Cohesion: 0.20
Nodes (7): SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, TickRows, `extra` chunk metadata

### Community 206 - "FieldAccessor"
Cohesion: 0.07
Nodes (8): AdapterAccessor, FieldAccessor, MethodAccessor, Mismatch, Timing, Member, AdapterAccessorTest, Fixture

### Community 207 - "Fact"
Cohesion: 0.09
Nodes (10): Answer, Flag, Unknown, Fact, UnreadableFacts, BandFactCanary, Declaration, Drift (+2 more)

### Community 208 - "ChunkCatchUpSession"
Cohesion: 0.20
Nodes (5): ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 209 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, PREPARING, READY, STOP_REQUESTED, STOPPED

### Community 210 - ".debug"
Cohesion: 0.12
Nodes (4): HandshakeHandler, PingProber, Echo, Pending

### Community 211 - ".fail"
Cohesion: 0.09
Nodes (3): PublishedLightGateTest, BorderBandIndexTest, ResidentPositionCoverageTest

### Community 212 - "CycleEnvelopeCodec"
Cohesion: 0.09
Nodes (12): Candidate, Change, Target, CycleEnvelopeCodec, Envelope, Limits, Outcome, FAILED (+4 more)

### Community 213 - "OwnershipSpine"
Cohesion: 0.25
Nodes (3): TpsGuard, OwnershipSpine, OwnershipSpineTest

### Community 215 - "CoWorldLog"
Cohesion: 0.15
Nodes (4): CoWorldClientClient, CoWorldLog, CoWorldLogTest, Notes

### Community 217 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.04
Nodes (51): Frontier, TransferUnit, Proposal, Phase, ACTIVE, COMPLETE, GRACE, RECOVERY (+43 more)

### Community 239 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 251 - "State"
Cohesion: 0.13
Nodes (3): PartitionState, State, ChunkSnapshotCaptureTest

### Community 254 - "InputFrontierBindingTest"
Cohesion: 0.21
Nodes (5): InputFrontierBinding, Candidate, CompletedState, Decoded, InputFrontierBindingTest

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 278 - "OneShotStateMixin"
Cohesion: 0.06
Nodes (4): DoorInteraction, OneShotCapture, OneShotStateMixin, OneShotFixture

### Community 280 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 288 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 289 - "AdapterManifestLoader.java"
Cohesion: 0.16
Nodes (5): DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader

### Community 294 - ".unsupported"
Cohesion: 0.16
Nodes (3): WorldRoot, WorldRoots, WorldRootsTest

### Community 300 - ".tick"
Cohesion: 0.23
Nodes (3): SubServerTpsMeter, Sample, SubServerTpsMeterTest

### Community 302 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 304 - "SnapshotAdapter"
Cohesion: 0.26
Nodes (3): SnapshotCaptureGameTest, AdapterManifest, SnapshotAdapter

### Community 305 - "ChunkHashComparerTest"
Cohesion: 0.18
Nodes (10): ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP, Frontier (+2 more)

### Community 307 - "ConsolidationReadinessCompositionTest"
Cohesion: 0.14
Nodes (13): Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE, INVALID (+5 more)

### Community 309 - "Stage"
Cohesion: 0.22
Nodes (9): Stage, ACTIVE, CLOSED, FAILED, HAND_BACK_SHUTDOWN, HANDOVER, NEGOTIATION, STARTUP_WITHOUT_OWNERSHIP (+1 more)

### Community 313 - "SyncAdmission"
Cohesion: 0.12
Nodes (8): FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 314 - "SyncFilePart"
Cohesion: 0.10
Nodes (3): SyncCacheStatus, SyncFilePart, SyncWireTest

### Community 323 - "SubServerProcess"
Cohesion: 0.08
Nodes (9): SubServerLauncher, SubServerProcess, Launcher, Limits, Log, Waiter, SubServerLauncherTest, SubServerProcessTest (+1 more)

### Community 324 - ".add"
Cohesion: 0.12
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 325 - "HeartbeatEmitterTest"
Cohesion: 0.27
Nodes (3): HeartbeatEmitter, Emitted, HeartbeatEmitterTest

### Community 334 - "PingMonitor"
Cohesion: 0.13
Nodes (4): PingMonitor, HandBackRequest, SustainedPingCounter, SustainedPingCounterTest

### Community 335 - "History"
Cohesion: 0.08
Nodes (19): CompletedCycles, BaselineFence, Boundary, Chunk, Frontier, Group, Header, History (+11 more)

### Community 336 - ".replaceAtPausedTickTail"
Cohesion: 0.24
Nodes (3): ResidentChunkMetadataRestore, MapRows, ResidentChunkMetadataRestoreTest

### Community 340 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 341 - ".collect"
Cohesion: 0.27
Nodes (5): VanillaDirectedSignalRule, Output, ACROSS, NONE, UNMODELLED

### Community 345 - "list"
Cohesion: 0.04
Nodes (3): CoWorldLog, BandFacts, BandFactSource

### Community 348 - "SnapshotEntityGraph"
Cohesion: 0.18
Nodes (5): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row, SnapshotArmorStandRestoreTest

### Community 349 - "ResultBroadcasterTest"
Cohesion: 0.41
Nodes (4): ResultBroadcaster, Plan, Subscriber, ResultBroadcasterTest

### Community 352 - "DeltaProducer"
Cohesion: 0.14
Nodes (5): DeltaProducer, Produced, ResendHistory, CycleResendHistory, Batch

### Community 353 - "ResidentChunkLightBoundary"
Cohesion: 0.27
Nodes (3): ResidentChunkLightBoundary, Access, View

### Community 355 - "NativeTailCapture"
Cohesion: 0.14
Nodes (5): NativeTailCapture, Cancellation, Captured, Pending, CoWorldLog

### Community 356 - "Future ideas"
Cohesion: 0.50
Nodes (4): Cheat detection, Direct client-to-client connection, Future ideas, Half server

### Community 357 - "CacheEvictionOrder"
Cohesion: 0.33
Nodes (3): CacheEvictionOrder, Ranked, UseReader

### Community 358 - "State"
Cohesion: 0.40
Nodes (5): State, LAUNCHING, NEW, STARTED, STOPPED

### Community 362 - "Query"
Cohesion: 0.29
Nodes (5): Query, CONDUCTOR, DIRECT_SIGNAL, SIGNAL, SUPPORT

### Community 364 - ".applyNextAtPausedTickTail"
Cohesion: 0.12
Nodes (6): CanonicalChunkHasher, ResidentChunkDeltaInstall, SlotState, ANDESITE, STONE, CanonicalChunkHasherTest

### Community 368 - "Logging"
Cohesion: 0.29
Nodes (6): Levels, Logging, One logger per module, Rules, What goes at debug, What goes at normal

### Community 371 - "ReservationStatus"
Cohesion: 0.50
Nodes (4): ReservationStatus, ACTIVE, CANCELING, EXPIRED_PENDING_RETIREMENT

### Community 373 - "NodeType"
Cohesion: 0.67
Nodes (3): NodeType, BLOCK, VIRTUAL_QC

### Community 378 - "java.nio.file.FileVisitResult"
Cohesion: 0.16
Nodes (5): SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>

### Community 380 - "NativeSchedulerEligibility"
Cohesion: 0.33
Nodes (6): NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS, NOT_RESIDENT, WRONG_THREAD

### Community 382 - "UpdateResult"
Cohesion: 0.40
Nodes (5): UpdateResult, ACCEPTED, OUT_OF_RANGE, STALE_SEQUENCE, UNKNOWN_SESSION

### Community 386 - "Testing"
Cohesion: 0.67
Nodes (3): How a test looks, In-game tests, Testing

## Knowledge Gaps
- **176 isolated node(s):** `INTACT`, `NO_RECORD`, `UNREADABLE`, `OTHER_DIRECTORY`, `MISSING_FILE` (+171 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 1035 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **211 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `net.minecraft.network.FriendlyByteBuf`, `Offer`, `TopologyChangeDecisionTest`, `net.minecraft.network.protocol.common.custom.CustomPacketPayload`, `ClaimArbiter`, `Assignment`, `LedgerBackedArbitrationTest`, `Attempt`, `HandBackTrackerTest`, `HandoverCoordinatorTest`, `net.minecraft.world.level.block.state.BlockState`, `Chunk`, `uuid`, `ModStateVetoEvidenceTest`, `Snapshot adapter`, `Limits`, `ConsolidationScopeProjectionTest`, `AdapterManifestTest`, `.view`, `BrainCapture.java`, `ConsolidationSourcePlannerTest`, `.accepts`, `VanillaPistonMoveRuleTest`, `SnapshotEntityGraphTest`, `SnapshotEnvelopeBatch`, `ConsolidationReadinessCompositionTest`, `ConsolidationCornerReservationCompositionTest`, `list`, `SnapshotEntityGraph`, `.applyNextAtPausedTickTail`?**
  _High betweenness centrality (0.036) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `INTACT`, `NO_RECORD`, `UNREADABLE` to the rest of the system?**
  _176 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ResidentBorderBandCaptureTest` be split into smaller, more focused modules?**
  _Cohesion score 0.11756168359941944 - nodes in this community are weakly interconnected._
- **Why does `CacheDeclaration` connect `SyncIdentity` to `net.minecraft.network.FriendlyByteBuf`, `Single implementation list`, `HelloTest`, `path`, `CoWorldPackets`, `CacheMetadata`, `SyncAdmissionResult`, `ManifestEntry`, `ClientSyncBridge`, `.register`, `.debug`, `Technical Plan (Architecture)`, `list`, `ServerSyncCoordinator.java`?**
  _High betweenness centrality (0.020) - this node is a cross-community bridge._
- **Should `org.spongepowered.asm.mixin.Mixin` be split into smaller, more focused modules?**
  _Cohesion score 0.062376237623762376 - nodes in this community are weakly interconnected._
- **Why does `Chunk` connect `History` to `Facts`, `Reader`, `FixedChunkCycleEnvelopeTest`, `uuid`, `CycleEnvelopeCodecTest`, `CompletedCyclesTest`, `ResidentOutputCycleFactsTest`, `ConsolidationScopeProjectionTest`, `org.junit.jupiter.api.Test`, `FixedChunkCycleRetentionTest`, `java.io.DataOutput`, `CycleEnvelopeCodec`, `net.minecraft.world.level.ChunkPos`, `InputFrontierBindingTest`, `DeltaProducerTest`, `ConsolidationReadinessCompositionTest`, `Raw`, `CycleResendAdmissionTest`, `HeartbeatEmitterTest`, `list`, `ResultBroadcasterTest`, `DeltaProducer`, `CycleInstallerTest`?**
  _High betweenness centrality (0.017) - this node is a cross-community bridge._