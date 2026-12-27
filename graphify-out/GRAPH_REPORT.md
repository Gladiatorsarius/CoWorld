# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 401 files · ~262,590 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 7208 nodes · 27640 edges · 333 communities (148 shown, 185 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 2626 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `30776893`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- ResidentBorderBandCaptureTest
- org.spongepowered.asm.mixin.Mixin
- coremodel.md
- CoWorldCommon
- LedgerBackedArbitrationTest
- with
- BlockEntityCapture
- steps
- FixedChunkCycleFactsTest
- Single implementation list
- Client server bootstrap
- ResidentChunkDeltaBindingTest.java
- Core model: live chunk simulation offloading
- CacheUseIndex
- InputSnapshotCodecTest
- org.junit.jupiter.api.Test
- AGENTS.md
- pull_request_template.md
- Syncing order
- .prepare
- Decline
- dry_run
- Border-only connection detection
- Ownership
- Ownership handover
- BrainCaptureTest
- Fact
- PingProber
- CoWorld
- VanillaConductorRuleTest
- VanillaQuasiConnectivityRuleTest
- TopologyChangeDecisionTest
- SyncAttemptTest
- release_app.py
- net.minecraft.network.protocol.common.custom.CustomPacketPayload
- Delta sync
- WorldBootstrapStagingTest
- list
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
- .reason
- RngCaptureTest
- BrainCapture
- Raw
- .committedBytes
- .around
- ResidentChunkDeltaBindingTest
- .dispatch
- Face
- Attempt
- .loadOrCreate
- CycleEnvelopeCodec
- HandBackTrackerTest
- ScheduledTickCapture
- SubServer
- ConsolidationCornerReservationCompositionTest
- .project
- HandoverCoordinatorTest
- .write
- CycleEnvelopeCodecTest
- env
- SyncAttempt
- ServerSyncCoordinator
- CacheEvictionGuardTest
- net.minecraft.nbt.CompoundTag
- Position
- SyncSendLedger
- .select
- InputWatermark
- ResidentChunkSourceDriver
- .prepare
- SyncAllowance
- Bands
- CanonicalWriterTest
- .view
- CachePublisher
- Boundary
- ChunkDeltaReceiver
- Classified
- land
- SubServerLinkTest
- Snapshot adapter
- AdmittedDeltaTest
- InputReplayWindow
- SyncManifest
- CompletedCyclesTest
- CoWorld release App rollout
- BackgroundSyncQueueTest
- net.minecraft.network.FriendlyByteBuf
- .refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished
- ModStateVetoEvidenceTest
- plan
- stage
- CanonicalReaderTest
- Refusal
- Bugs
- Change
- .revisionId
- CacheEvictionFlowTest
- VillagerBehaviorCapture
- SubServerLifecycle
- BandFactsTest
- BlockEventCapture
- ConsolidationScopeProjectionTest
- .resolve
- History
- HandoverCoordinator
- Hosted release App pilot proposal, not started
- SensingCapture
- VanillaObserverRearNotificationRuleTest
- net.minecraft.world.level.block.state.BlockState
- CanonicalWriter
- CoWorld Handshake
- ExecutionSource
- AdapterManifestTest
- GoalCoverage.java
- InputSnapshotCodec
- CycleResendAdmissionTest
- Chunk
- .rejects
- RedstoneSetGraphTest
- ClientNetworkBridge.java
- FixedChunkCycleRetentionTest
- ResidentOutputCycleFactsTest
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- MultiBorderPreviewTest
- SubServerProcess
- org.junit.jupiter.params.ParameterizedTest
- CoWorldPackets
- SnapshotEnvelopeBatch
- PublishedLightGate
- ConsolidationSourcePlannerTest
- ResidentChunkLightBoundary.java
- path
- ChunkHashComparerTest
- .fail
- OneShotAccess
- .requireSamePlainMetadata
- SubServerAgent
- java.nio.file.SecureDirectoryStream
- SyncFilePart
- .unsupported
- TokenBucketTest
- InputFrontierBindingTest
- SubServerTransport
- ReleaseAppTests
- FieldAccessor
- .prepare
- ResidentBorderBandCaptureTest.java
- CanonicalReader
- CompositeBehaviorMixin.java
- .registry
- SnapshotEntityGraph
- net.minecraft.world.level.biome.Biome
- PathCapture
- CoWorldLog
- OneShotFixture
- SubServerLauncherTest
- net.minecraft.nbt.ListTag
- UnknownRandomSource
- .stage
- .add
- CanonicalNbtTest
- AdmittedDelta
- OwnedChunkTickets
- SyncIdentity
- net.minecraft.world.entity.LivingEntity
- ChestInventoryRestore.java
- OwnershipLedger
- ChunkSectionRestoreTest
- NavigationCapture
- ExtraCapture
- InputScope
- net.minecraft.world.level.ChunkPos
- .stage
- .loadManifest
- net.minecraft.world.level.LevelHeightAccessor
- .stage
- FakeChild
- HandBackTrackerTest.java
- EntityMemoryCapture
- Technical Plan (Architecture)
- SetEntityLookTargetSometimesMixin.java
- ConnectionSendMixin.java
- .tick
- Query
- Handshake
- ChunkCatchUpSessionTest
- Stage
- State
- .inspectExecutionFiles
- SyncAdmission
- NativeSchedulerEligibility
- testing.md
- State
- Phase
- GatedStream
- NodeType
- ChunkSnapshotCapture

## God Nodes (most connected - your core abstractions)
1. `TransferUnit` - 197 edges
2. `Position` - 162 edges
3. `OwnershipLedger` - 132 edges
4. `CanonicalWriter` - 113 edges
5. `SyncManifest` - 104 edges
6. `Chunk` - 95 edges
7. `ManifestEntry` - 88 edges
8. `Boundary` - 87 edges
9. `History` - 79 edges
10. `SubServer` - 76 edges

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

## Communities (333 total, 185 thin omitted)

### Community 0 - "ResidentBorderBandCaptureTest"
Cohesion: 0.13
Nodes (4): ResidentBorderBandCapture, Request, ResidentBorderBandCaptureTest, BandFactSource

### Community 1 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.10
Nodes (13): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetClosestHomeAsWalkTargetMixin, SetEntityLookTargetMixin, SetHiddenStateMixin (+5 more)

### Community 3 - "CoWorldCommon"
Cohesion: 0.09
Nodes (21): CoWorldClientClient, CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server ownership tests (+13 more)

### Community 4 - "LedgerBackedArbitrationTest"
Cohesion: 0.09
Nodes (7): Claimant, Position, LedgerBackedArbitration, MemberSample, Sample, ClaimArbiterTest, LedgerBackedArbitrationTest

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.13
Nodes (3): BlockEntityCapture, PistonState, BlockEntityCaptureTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "FixedChunkCycleFactsTest"
Cohesion: 0.13
Nodes (3): Boundary, Facts, FixedChunkCycleFactsTest

### Community 9 - "Single implementation list"
Cohesion: 0.09
Nodes (22): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+14 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Start conditions, Sub-server process, TPS guard

### Community 11 - "ResidentChunkDeltaBindingTest.java"
Cohesion: 0.08
Nodes (20): ResidentChunkDeltaInstall, SlotState, ANDESITE, STONE, Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY (+12 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - "CacheUseIndex"
Cohesion: 0.17
Nodes (4): CacheUseIndex, AtomicMove, SpaceProbe, State

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.12
Nodes (6): Limits, ValueCodec<Chunk>, InputSnapshotCodecTest, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

### Community 15 - "org.junit.jupiter.api.Test"
Cohesion: 0.05
Nodes (7): Hello, CycleResendHistoryTest, HelloTest, Wire, CachePinsTest, CacheUseIndexTest, ExecutionSourceTest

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
Cohesion: 0.19
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

### Community 20 - "Decline"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Border-only connection detection"
Cohesion: 0.18
Nodes (11): Band facts, Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Conductor status in 26.3, Dependency-rule requirements, Minimum detector validation cases, Purpose (+3 more)

### Community 23 - "Ownership"
Cohesion: 0.07
Nodes (25): ConsolidationAttempts, CancelEvidence, Disarmed, Resumed, Suppressed, Cancellation, CommitPlan, Endpoint (+17 more)

### Community 24 - "Ownership handover"
Cohesion: 0.22
Nodes (9): Complete-state scope, Messages, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer (+1 more)

### Community 25 - "BrainCaptureTest"
Cohesion: 0.10
Nodes (5): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "Fact"
Cohesion: 0.11
Nodes (7): Answer, Flag, Unknown, Fact, BandFactSource, VanillaBandFactsReadTest, VanillaBandFactsTest

### Community 27 - "PingProber"
Cohesion: 0.08
Nodes (10): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber, Echo (+2 more)

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 35 - "SyncAttemptTest"
Cohesion: 0.15
Nodes (4): CachePins, WriteQueue, CacheEvictionOrderTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.15
Nodes (32): api(), bump_subject(), candidate_plan(), checked_jar(), command(), existing_release(), git(), history() (+24 more)

### Community 37 - "net.minecraft.network.protocol.common.custom.CustomPacketPayload"
Cohesion: 0.09
Nodes (7): Abort, AbortApplied, Commit, Installed, Offer, Stop, HandoverWireTest

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 39 - "WorldBootstrapStagingTest"
Cohesion: 0.10
Nodes (5): WorldBootstrapStaging, AfterManifest, SaveGeneration, SimpleFileVisitor<>, WorldBootstrapStagingTest

### Community 41 - "Assignment"
Cohesion: 0.08
Nodes (10): CrossingPredictor, Assignment, Position, PlayerAuthorityTracker, StandbyChange, TickCompletion, TickStart, Transfer (+2 more)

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
Cohesion: 0.33
Nodes (6): Active area and hashes, Canonical chunk hash, format 1, Compatibility, Purpose, Rejoin, Snapshot adapter schema status

### Community 46 - "ManifestBuilder"
Cohesion: 0.11
Nodes (9): ManifestBuilder, ChangedDuringBuildException, EntryBudget, EntrySink, FileHasher, Stamp, UnsupportedEntryException, SimpleFileVisitor<> (+1 more)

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
Cohesion: 0.09
Nodes (11): Limits, NativeScheduledTickBoundary, NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkBlockRestore, ResidentChunkSnapshotInstall (+3 more)

### Community 52 - ".reason"
Cohesion: 0.11
Nodes (3): ClientSyncReceiver, ClientSyncReceiverTest, SyncAdmissionTest

### Community 53 - "RngCaptureTest"
Cohesion: 0.07
Nodes (9): RngCapture, Partition, Partitions, PartitionState, PositionRandom, State, RngCaptureTest, LegacyRandomSource (+1 more)

### Community 54 - "BrainCapture"
Cohesion: 0.11
Nodes (4): BrainCapture, LiveMemories, Prepared, MovementBehaviorCapture

### Community 56 - ".committedBytes"
Cohesion: 0.14
Nodes (4): CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsageTest

### Community 57 - ".around"
Cohesion: 0.16
Nodes (3): TpsGuard, TpsGuardTest, ActiveCacheAreaTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.18
Nodes (5): ResidentChunkDeltaBinding, Change, Claim, Receipt, ResidentChunkDeltaBindingTest

### Community 59 - ".dispatch"
Cohesion: 0.08
Nodes (5): NativeScheduledRandom, Access, Claim, NativeScheduledRandomMixin, NativeScheduledRandomTest

### Community 60 - "Face"
Cohesion: 0.25
Nodes (7): Face, DOWN, EAST, NORTH, SOUTH, UP, WEST

### Community 61 - "Attempt"
Cohesion: 0.05
Nodes (24): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+16 more)

### Community 63 - "CycleEnvelopeCodec"
Cohesion: 0.14
Nodes (4): Target, CycleEnvelopeCodec, Limits, Reader

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.09
Nodes (6): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 66 - "SubServer"
Cohesion: 0.07
Nodes (15): ConsolidationReadiness, HistoryBoundary, Observation, PreparedRoster, Receipt, ConsolidationHold, ConsolidationStopProposal, HeldMember (+7 more)

### Community 69 - "HandoverCoordinatorTest"
Cohesion: 0.22
Nodes (3): FinalMarker, Ready, HandoverCoordinatorTest

### Community 70 - ".write"
Cohesion: 0.20
Nodes (6): ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 73 - "env"
Cohesion: 0.13
Nodes (27): steps, steps, BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME (+19 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.10
Nodes (10): Pin, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE, COMMITTING, RETIRED (+2 more)

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.17
Nodes (3): CoWorldServer, ServerSyncCoordinator, Session

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.15
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 77 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.09
Nodes (4): EntityCapture, CreeperSwelling, Overlay, EntityCaptureTest

### Community 78 - "Position"
Cohesion: 0.12
Nodes (7): BandFactSource, PlannedFact, UnreadableFacts, Position, VanillaBandFacts, BandFactCanaryTest, BandFactSource

### Community 79 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 82 - "ResidentChunkSourceDriver"
Cohesion: 0.11
Nodes (11): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+3 more)

### Community 83 - ".prepare"
Cohesion: 0.08
Nodes (3): SubServerRuntime, Plan, SubServerRuntimeTest

### Community 85 - "Bands"
Cohesion: 0.07
Nodes (20): Bands, UnsupportedDependency, Dependency, Node, Rule, VanillaConductorRule, Output, DIRECT (+12 more)

### Community 87 - ".view"
Cohesion: 0.20
Nodes (3): ArbitrationRoundReservations, Round, ArbitrationRoundReservationsTest

### Community 88 - "CachePublisher"
Cohesion: 0.14
Nodes (3): CachePublisher, SimpleFileVisitor<>, CachePublisherTest

### Community 89 - "Boundary"
Cohesion: 0.09
Nodes (5): Boundary, Scope, ChunkCatchUpSession, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.31
Nodes (7): ChunkCatchUp, Delta, ChunkDeltaReceiver, Decision, Entry, Pending, Stalled

### Community 91 - "Classified"
Cohesion: 0.13
Nodes (15): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+7 more)

### Community 92 - "land"
Cohesion: 0.09
Nodes (26): needs, permissions, runs-on, timeout-minutes, concurrency, cancel-in-progress, group, if (+18 more)

### Community 93 - "SubServerLinkTest"
Cohesion: 0.08
Nodes (5): SubServerLink, Hello, LinkException, SubServerLinkTest, FlushRecorder

### Community 94 - "Snapshot adapter"
Cohesion: 0.08
Nodes (26): Level, Block entities and pistons, Block entities: canonical data hygiene, Blocks restore staging, Boundary contract, Encoding and restore, `extra.block_events`, Fail-closed rules (+18 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.14
Nodes (10): InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY, RETIRED (+2 more)

### Community 97 - "SyncManifest"
Cohesion: 0.08
Nodes (5): ManifestEntry, RuntimeArtifact, SyncManifest, ManifestEntryTest, SyncManifestTest

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 103 - "net.minecraft.network.FriendlyByteBuf"
Cohesion: 0.10
Nodes (5): HandoverPackets, Boundary, FinalState, Frontier, OwnerRef

### Community 104 - ".refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished"
Cohesion: 0.18
Nodes (5): ChunkLightRestore, Layer, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 105 - "ModStateVetoEvidenceTest"
Cohesion: 0.27
Nodes (4): ModStateVetoEvidence, Applicability, Scope, ModStateVetoEvidenceTest

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 109 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 112 - ".revisionId"
Cohesion: 0.13
Nodes (6): ClientNetworkBridge, ClientSyncBridge, Play, Retention, ClientSyncBridgeTest, Link

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 115 - "SubServerLifecycle"
Cohesion: 0.12
Nodes (5): SubServerLifecycle, LinkFactory, Log, SubServerLifecycleTest, java.io.InputStream

### Community 116 - "BandFactsTest"
Cohesion: 0.16
Nodes (4): BandFacts, BlockEntityShape, ProposedCell, BandFactsTest

### Community 120 - ".resolve"
Cohesion: 0.10
Nodes (15): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+7 more)

### Community 121 - "History"
Cohesion: 0.06
Nodes (30): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+22 more)

### Community 122 - "HandoverCoordinator"
Cohesion: 0.15
Nodes (7): HandoverCoordinator, Inbound, Outbound, Peer, PendingAbort, StopEligibility, Unconfirmed

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 126 - "net.minecraft.world.level.block.state.BlockState"
Cohesion: 0.15
Nodes (4): BandFactCanary, Declaration, Drift, ProbeGetter

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 130 - "AdapterManifestTest"
Cohesion: 0.06
Nodes (8): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, Envelope, AdapterManifestTest

### Community 131 - "GoalCoverage.java"
Cohesion: 0.06
Nodes (3): GoalCoverage, GoalField, GoalCoverageTest

### Community 132 - "InputSnapshotCodec"
Cohesion: 0.19
Nodes (4): InputSnapshotCodec, CappedBytes, Decoded, ValueCodec

### Community 134 - "CycleResendAdmissionTest"
Cohesion: 0.18
Nodes (3): CycleResendHistory, Batch, CycleResendAdmissionTest

### Community 135 - "Chunk"
Cohesion: 0.11
Nodes (16): BorderBandIndex, Boundary, Chunk, Detection, Status, MISSING, STALE, UNSUPPORTED (+8 more)

### Community 136 - ".rejects"
Cohesion: 0.06
Nodes (5): CacheDeclaration, CacheDeclarationTest, Check, CoWorldPacketsValidationTest, HandoverPacketsTest

### Community 138 - "ClientNetworkBridge.java"
Cohesion: 0.08
Nodes (5): ClientSettings, HelloSender, ProtocolVersion, ClientSettingsTest, ProtocolVersionTest

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.20
Nodes (3): FixedChunkCycleRetention, Result, FixedChunkCycleRetentionTest

### Community 141 - "net.minecraft.world.entity.ai.behavior.BehaviorControl"
Cohesion: 0.19
Nodes (4): AcquirePoiMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 143 - "SubServerProcess"
Cohesion: 0.14
Nodes (4): SubServerProcess, Limits, Waiter, SubServerProcessTest

### Community 144 - "org.junit.jupiter.params.ParameterizedTest"
Cohesion: 0.13
Nodes (3): CoWorldConfig, CoWorldConfigTest, Setting

### Community 147 - "SnapshotEnvelopeBatch"
Cohesion: 0.11
Nodes (11): ResidentChunkMetadataRestore, MapRows, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow (+3 more)

### Community 149 - "PublishedLightGate"
Cohesion: 0.13
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 161 - "ResidentChunkLightBoundary.java"
Cohesion: 0.18
Nodes (3): ResidentChunkLightBoundary, Access, View

### Community 163 - "path"
Cohesion: 0.04
Nodes (7): CoWorldDefaults, SyncPackets, SyncAdmissionResult, SimpleFileVisitor<>, ExecutionRoot, SimpleFileVisitor<>, ServerSyncCoordinatorTest

### Community 164 - "ChunkHashComparerTest"
Cohesion: 0.11
Nodes (12): CanonicalChunkHasher, ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP (+4 more)

### Community 165 - ".fail"
Cohesion: 0.06
Nodes (13): NativePistonProposalAdapter, Proposal, ResidentPositionCoverage, Candidate, Proof, VanillaPistonMoveFootprint, Footprint, Move (+5 more)

### Community 166 - "OneShotAccess"
Cohesion: 0.13
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 181 - "java.nio.file.SecureDirectoryStream"
Cohesion: 0.22
Nodes (4): CacheEvictionFlow, Pass, Settlement, CacheEvictionInventory

### Community 182 - "SyncFilePart"
Cohesion: 0.10
Nodes (3): SyncCacheStatus, SyncFilePart, SyncWireTest

### Community 187 - ".unsupported"
Cohesion: 0.14
Nodes (3): WorldRoot, WorldRoots, WorldRootsTest

### Community 203 - "InputFrontierBindingTest"
Cohesion: 0.25
Nodes (4): InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest

### Community 204 - "SubServerTransport"
Cohesion: 0.13
Nodes (3): SubServerTransport, SubServerTransportSocketTest, SubServerTransportTest

### Community 205 - "ReleaseAppTests"
Cohesion: 0.15
Nodes (7): CheckedArtifact, Plan, stage_build(), stage_ref(), ReleaseAppTests, check(), invoke()

### Community 206 - "FieldAccessor"
Cohesion: 0.08
Nodes (7): AdapterAccessor, FieldAccessor, MethodAccessor, Mismatch, Timing, AdapterAccessorTest, Fixture

### Community 210 - "CompositeBehaviorMixin.java"
Cohesion: 0.18
Nodes (3): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin

### Community 212 - "SnapshotEntityGraph"
Cohesion: 0.11
Nodes (11): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row, Goal, SnapshotArmorStandRestoreTest, Accessors and mixins, Entities and AI (+3 more)

### Community 213 - "net.minecraft.world.level.biome.Biome"
Cohesion: 0.21
Nodes (4): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, HolderOwner<>

### Community 215 - "CoWorldLog"
Cohesion: 0.09
Nodes (11): CoWorldLog, CoWorldLog, CoWorldLog, CoWorldLogTest, Capture and restore, Exact encoding, Narrow native routing, Partition model (+3 more)

### Community 239 - "SubServerLauncherTest"
Cohesion: 0.16
Nodes (4): SubServerLauncher, Launcher, SubServerLauncherTest, ChildMain

### Community 254 - ".add"
Cohesion: 0.10
Nodes (4): CanonicalNbt, CompoundFrame, Frame, ListFrame

### Community 256 - "AdmittedDelta"
Cohesion: 0.16
Nodes (7): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 268 - "SyncIdentity"
Cohesion: 0.15
Nodes (5): CacheEvictionOrder, Ranked, UseReader, SyncIdentity, CacheEvictionInventoryTest

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 279 - "OwnershipLedger"
Cohesion: 0.07
Nodes (29): OwnershipLedger, Abort, Attempt, Boundary, Chunk, Commit, Committed, ConsolidationOccupancy (+21 more)

### Community 284 - "InputScope"
Cohesion: 0.23
Nodes (4): InputDelivery, InputScope, InputSequencer, Action

### Community 286 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.04
Nodes (44): TransferUnit, ClaimArbiter, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner (+36 more)

### Community 291 - "net.minecraft.world.level.LevelHeightAccessor"
Cohesion: 0.31
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 292 - ".stage"
Cohesion: 0.24
Nodes (3): ChunkTerrainRestore, Staged, ChunkTerrainRestoreTest

### Community 300 - "HandBackTrackerTest.java"
Cohesion: 0.25
Nodes (6): Phase, ACTIVE, COMPLETE, GRACE, RECOVERY, RETURNING

### Community 302 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 304 - "ConnectionSendMixin.java"
Cohesion: 0.23
Nodes (3): ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 305 - ".tick"
Cohesion: 0.23
Nodes (3): SubServerTpsMeter, Sample, SubServerTpsMeterTest

### Community 306 - "Query"
Cohesion: 0.29
Nodes (5): Query, CONDUCTOR, DIRECT_SIGNAL, SIGNAL, SUPPORT

### Community 307 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 309 - "Stage"
Cohesion: 0.22
Nodes (9): Stage, ACTIVE, CLOSED, FAILED, HAND_BACK_SHUTDOWN, HANDOVER, NEGOTIATION, STARTUP_WITHOUT_OWNERSHIP (+1 more)

### Community 310 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 313 - "SyncAdmission"
Cohesion: 0.19
Nodes (3): FrozenExecutionSource, SyncAdmission, PartSource

### Community 314 - "NativeSchedulerEligibility"
Cohesion: 0.33
Nodes (6): NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS, NOT_RESIDENT, WRONG_THREAD

### Community 321 - "State"
Cohesion: 0.40
Nodes (5): State, LAUNCHING, NEW, STARTED, STOPPED

### Community 322 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 324 - "NodeType"
Cohesion: 0.67
Nodes (3): NodeType, BLOCK, VIRTUAL_QC

## Knowledge Gaps
- **137 isolated node(s):** `NEGOTIATION`, `SYNC_REVALIDATION`, `STARTUP_WITHOUT_OWNERSHIP`, `HANDOVER`, `ACTIVE` (+132 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 932 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **185 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `LedgerBackedArbitrationTest`, `Ownership`, `TopologyChangeDecisionTest`, `net.minecraft.network.protocol.common.custom.CustomPacketPayload`, `list`, `net.minecraft.core.BlockPos`, `Attempt`, `HandBackTrackerTest`, `SubServer`, `ConsolidationCornerReservationCompositionTest`, `HandoverCoordinatorTest`, `assertequals`, `.view`, `Classified`, `Snapshot adapter`, `net.minecraft.network.FriendlyByteBuf`, `ModStateVetoEvidenceTest`, `ConsolidationScopeProjectionTest`, `AdapterManifestTest`, `.rejects`, `SnapshotEnvelopeBatch`, `ConsolidationSourcePlannerTest`, `SnapshotEntityGraph`, `net.minecraft.nbt.ListTag`, `OwnershipLedger`, `HandBackTrackerTest.java`?**
  _High betweenness centrality (0.033) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `NEGOTIATION`, `SYNC_REVALIDATION`, `STARTUP_WITHOUT_OWNERSHIP` to the rest of the system?**
  _137 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ResidentBorderBandCaptureTest` be split into smaller, more focused modules?**
  _Cohesion score 0.12897959183673469 - nodes in this community are weakly interconnected._
- **Why does `SyncManifest` connect `SyncManifest` to `SyncAttemptTest`, `net.minecraft.network.protocol.common.custom.CustomPacketPayload`, `.reason`, `.write`, `assertequals`, `SyncAttempt`, `ServerSyncCoordinator`, `.prepare`, `CachePublisher`, `net.minecraft.network.FriendlyByteBuf`, `.revisionId`, `ExecutionSource`, `CoWorldPackets`, `path`, `SyncFilePart`, `net.minecraft.world.level.ChunkPos`, `SyncAdmission`?**
  _High betweenness centrality (0.020) - this node is a cross-community bridge._
- **Should `org.spongepowered.asm.mixin.Mixin` be split into smaller, more focused modules?**
  _Cohesion score 0.10401002506265664 - nodes in this community are weakly interconnected._
- **Why does `Position` connect `Position` to `ResidentBorderBandCaptureTest`, `LedgerBackedArbitrationTest`, `Fact`, `VanillaConductorRuleTest`, `VanillaQuasiConnectivityRuleTest`, `TopologyChangeDecisionTest`, `list`, `VanillaDirectedSignalRuleTest`, `SubServer`, `ConsolidationCornerReservationCompositionTest`, `assertequals`, `Bands`, `.view`, `BandFactsTest`, `VanillaObserverRearNotificationRuleTest`, `net.minecraft.world.level.block.state.BlockState`, `Chunk`, `RedstoneSetGraphTest`, `MultiBorderPreviewTest`, `ConsolidationSourcePlannerTest`, `.fail`, `ResidentBorderBandCaptureTest.java`, `.registry`, `VanillaConductorRule.java`, `net.minecraft.world.level.ChunkPos`?**
  _High betweenness centrality (0.018) - this node is a cross-community bridge._