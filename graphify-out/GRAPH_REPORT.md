# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 410 files · ~273,402 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 7420 nodes · 28624 edges · 362 communities (153 shown, 209 thin omitted)
- Extraction: 91% EXTRACTED · 9% INFERRED · 0% AMBIGUOUS · INFERRED: 2681 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `1dde96fa`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- ResidentBorderBandCaptureTest
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- coremodel.md
- net.minecraft.resources.Identifier
- OwnershipLedger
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
- HelloTest
- AGENTS.md
- pull_request_template.md
- Syncing order
- .prepare
- Decline
- dry_run
- Border-only connection detection
- set
- Ownership handover
- BrainCaptureTest
- Offer
- HandshakeHandler
- CoWorld
- VanillaConductorRuleTest
- VanillaQuasiConnectivityRuleTest
- TopologyChangeDecisionTest
- SyncAttemptTest
- release_app.py
- net.minecraft.network.FriendlyByteBuf
- Delta sync
- WorldBootstrapStagingTest
- TransferUnit
- Assignment
- WorldManifestTest
- Multi-client arbitration
- Player border handover
- Rejoin
- ManifestBuilder
- Disconnect
- Server configuration
- Entity handover
- net.minecraft.core.BlockPos
- VanillaDirectedSignalRuleTest
- SyncFilePart
- .accepts
- net.minecraft.world.entity.Entity
- Raw
- .planVerified
- .around
- ResidentChunkDeltaBindingTest
- Partitions
- VanillaRepeaterComparatorRuleTest
- Attempt
- .loadOrCreate
- CycleEnvelopeCodec
- HandBackTrackerTest.java
- ScheduledTickCapture
- History
- CanonicalWriter
- .project
- HandoverCoordinatorTest
- .write
- ResidentOutputCycleFactsTest
- CacheDeclarationTest
- env
- SyncAttempt
- ServerSyncCoordinator
- CacheEvictionGuardTest
- LedgerBackedArbitrationTest
- org.spongepowered.asm.mixin.Mixin
- SyncSendLedger
- .reason
- InputWatermark
- ResidentChunkSourceDriver
- .prepare
- SyncAllowance
- Position
- org.junit.jupiter.api.Test
- .view
- .stagingPath
- ChunkDeltaReceiverTest
- ChunkDeltaReceiver
- ModStateVetoEvidenceTest
- land
- SubServerLinkTest
- Snapshot adapter
- AdmittedDeltaTest
- InputReplayWindow
- .rejects
- CompletedCycles
- CoWorld release App rollout
- BackgroundSyncQueueTest
- VanillaNeighborNotificationRuleTest
- .refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished
- CompletedCyclesTest
- plan
- stage
- Limits
- Refusal
- Bugs
- FixedChunkCycleEnvelopeTest
- ClientSyncBridge
- CacheEvictionFlowTest
- VillagerBehaviorCapture
- SubServerLifecycle
- BandFactsTest
- BlockEventCapture
- ConsolidationScopeProjectionTest
- .resolve
- Boundary
- HandoverCoordinator
- Hosted release App pilot proposal, not started
- SensingCapture
- net.minecraft.nbt.CompoundTag
- BandFactCanary
- .add
- CoWorld Handshake
- ReleaseAppTests
- .snapshotEnvelope
- .get
- InputSnapshotCodec
- CycleResendAdmissionTest
- arraylist
- CoWorldPackets
- RedstoneSetGraphTest
- ClientSettings
- FixedChunkCycleRetentionTest
- CoWorldServer
- AdapterManifestTest
- MultiBorderPreviewTest
- ChildMain
- .put
- OneShotFixture
- net.minecraft.nbt.ListTag
- .stage
- PublishedLightGate
- ConsolidationSourcePlannerTest
- CycleEnvelopeCodecTest
- path
- ChunkHashComparerTest
- VanillaPistonMoveRuleTest
- SnapshotEntityGraphTest
- .replaceAtPausedTickTail
- SubServerAgent
- CacheEvictionFlow
- Boundary
- .forSave
- TokenBucketTest
- Chunk
- SubServerTransport
- ConsolidationCornerReservationCompositionTest
- AdapterAccessorTest
- .prepare
- FakeChild
- PingProber
- CompositeBehaviorMixin.java
- .fail
- AdapterManifestLoader
- .stage
- PathCapture
- CoWorldLog
- list
- VanillaDustRuleTest
- State
- InputScope
- UnknownRandomSource
- ConsolidationReservationCompositionTest.java
- ResidentChunkSourceOutputStagingTest
- CanonicalNbtTest
- CacheEvictionGuard
- OwnedChunkTickets
- SyncIdentity
- net.minecraft.world.entity.LivingEntity
- .requireConsistent
- Owner
- SetEntityLookTargetSometimesMixin.java
- NavigationCapture
- ExtraCapture
- ResidentChunkLightBoundary.java
- ConnectionSendMixin.java
- RngCaptureTest
- .tick
- VanillaObserverRearNotificationRuleTest
- .preflight
- SyncCacheStatus
- RngCapture
- .stage
- RedstoneSetGraph
- .loadManifest
- .bind
- Stage
- ConsolidationCancellationWorkTest
- ConsolidationReservationCompositionTest
- Handshake
- ExecutionSource
- .hash
- testing.md
- MovementBehaviorCapture
- .requireSamePlainMetadata
- SubServerProcess
- Query
- Partition
- .receiveHello
- Reader
- Fact
- VanillaObserverRuleTest
- SyncFailure
- GatedStream
- OneShotAccess
- .unsupported
- NativePistonProposalAdapterTest
- SnapshotEnvelopeBatch
- TokenBucket
- CachePublisher
- Logging
- net.minecraft.world.level.ChunkPos
- Phase
- net.minecraft.world.level.block.Block
- .checkStandaloneData
- State
- State
- AdapterManifestException

## God Nodes (most connected - your core abstractions)
1. `Position` - 204 edges
2. `TransferUnit` - 202 edges
3. `OwnershipLedger` - 136 edges
4. `CanonicalWriter` - 113 edges
5. `SyncManifest` - 104 edges
6. `Boundary` - 101 edges
7. `Chunk` - 100 edges
8. `ManifestEntry` - 88 edges
9. `Bands` - 81 edges
10. `History` - 79 edges

## Surprising Connections (you probably didn't know these)
- `Exchange` --references--> `CoWorldPackets`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Compatibility and cache validity` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- ``subTickCount`` --references--> `TransferUnit`  [INFERRED]
  docs/adapter.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/types/TransferUnit.java
- `Dust status in 26.3` --references--> `VanillaDustRule`  [INFERRED]
  docs/redstone.md → CoWorld/src/main/java/gladiatorsarius/coworld/server/redstone/VanillaDustRule.java
- `Notes` --references--> `CoWorldClientClient`  [INFERRED]
  docs/folder-structure.md → CoWorld/src/client/java/gladiatorsarius/coworld/client/CoWorldClientClient.java

## Import Cycles
- None detected.

## Communities (362 total, 209 thin omitted)

### Community 0 - "ResidentBorderBandCaptureTest"
Cohesion: 0.12
Nodes (5): BandFactSource, UnreadableFacts, ResidentBorderBandCapture, Request, ResidentBorderBandCaptureTest

### Community 1 - "net.minecraft.world.entity.ai.behavior.BehaviorControl"
Cohesion: 0.13
Nodes (6): AcquirePoiMixin, InteractWithMixin, SetHiddenStateMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 4 - "OwnershipLedger"
Cohesion: 0.11
Nodes (14): ConsolidationCancellationWork, OwnershipLedger, Abort, Chunk, Committed, ConsolidationHold, ConsolidationOccupancy, ConsolidationStopProposal (+6 more)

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
Nodes (5): Boundary, Result, ResidentOutputCycleFacts, Facts, FixedChunkCycleFactsTest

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
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - "CacheUseIndex"
Cohesion: 0.20
Nodes (4): CacheUseIndex, AtomicMove, SpaceProbe, State

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.14
Nodes (5): Limits, InputSnapshotCodecTest, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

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
Nodes (4): CompositeBehaviorCapture, TimedBehaviorCapture, Slot, Timing

### Community 20 - "Decline"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Border-only connection detection"
Cohesion: 0.13
Nodes (15): Band facts, Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Conductor status in 26.3, Dependency-rule requirements, Dust status in 26.3, Minimum detector validation cases (+7 more)

### Community 23 - "set"
Cohesion: 0.05
Nodes (8): Frontier, FixedChunkCycleFacts, ScopeState, CHANGING, FIXED_ACTIVE, PAUSED, ResidentChunkDeltaInstall, ChunkCatchUp

### Community 24 - "Ownership handover"
Cohesion: 0.22
Nodes (9): Complete-state scope, Messages, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer (+1 more)

### Community 25 - "BrainCaptureTest"
Cohesion: 0.08
Nodes (5): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "Offer"
Cohesion: 0.08
Nodes (16): Attempt, Commit, Offer, Phase, PREPARING, READY, STOP_REQUESTED, STOPPED (+8 more)

### Community 27 - "HandshakeHandler"
Cohesion: 0.12
Nodes (7): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, SessionManager

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 34 - "TopologyChangeDecisionTest"
Cohesion: 0.17
Nodes (8): Outcome, CLASSIFIED, INCOMPLETE_SAMPLE, RESERVED, STALE_SAMPLE, UNRESOLVED_TOPOLOGY, Result, TopologyChangeDecisionTest

### Community 35 - "SyncAttemptTest"
Cohesion: 0.13
Nodes (5): CachePins, WriteQueue, CacheEvictionOrderTest, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.15
Nodes (32): api(), bump_subject(), candidate_plan(), checked_jar(), command(), existing_release(), git(), history() (+24 more)

### Community 37 - "net.minecraft.network.FriendlyByteBuf"
Cohesion: 0.06
Nodes (9): HandoverPackets, Abort, AbortApplied, Boundary, Commit, Frontier, OwnerRef, Stop (+1 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 39 - "WorldBootstrapStagingTest"
Cohesion: 0.11
Nodes (5): WorldBootstrapStaging, AfterManifest, SaveGeneration, SimpleFileVisitor<>, WorldBootstrapStagingTest

### Community 40 - "TransferUnit"
Cohesion: 0.09
Nodes (18): TransferUnit, ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE (+10 more)

### Community 41 - "Assignment"
Cohesion: 0.08
Nodes (12): CrossingPredictor, Assignment, OwnerLookup, Position, LedgerOwnerLookup, PlayerAuthorityTracker, StandbyChange, TickCompletion (+4 more)

### Community 42 - "WorldManifestTest"
Cohesion: 0.13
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
Cohesion: 0.06
Nodes (18): NativeScheduledTickBoundary, NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkBlockRestore, ResidentChunkSnapshotInstall, ExpectedBaseline (+10 more)

### Community 51 - "VanillaDirectedSignalRuleTest"
Cohesion: 0.07
Nodes (4): CoWorldConfig, CoWorldConfigTest, Setting, VanillaDirectedSignalRuleTest

### Community 52 - "SyncFilePart"
Cohesion: 0.18
Nodes (3): SyncFilePart, ClientSyncReceiver, ClientSyncReceiverTest

### Community 53 - ".accepts"
Cohesion: 0.13
Nodes (4): FinalState, Offer, Check, HandoverPacketsTest

### Community 54 - "net.minecraft.world.entity.Entity"
Cohesion: 0.11
Nodes (5): BrainCapture, LiveMemories, Prepared, EntityMemoryCapture, Binding

### Community 57 - ".around"
Cohesion: 0.14
Nodes (4): TpsGuard, ActiveCacheArea, TpsGuardTest, ActiveCacheAreaTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.20
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "Partitions"
Cohesion: 0.12
Nodes (5): NativeScheduledRandom, Access, Claim, Partitions, NativeScheduledRandomTest

### Community 61 - "Attempt"
Cohesion: 0.06
Nodes (23): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+15 more)

### Community 63 - "CycleEnvelopeCodec"
Cohesion: 0.15
Nodes (5): Change, Target, CycleEnvelopeCodec, Envelope, Limits

### Community 64 - "HandBackTrackerTest.java"
Cohesion: 0.13
Nodes (8): HandBackTracker, Phase, ACTIVE, COMPLETE, GRACE, RECOVERY, RETURNING, HandBackTrackerTest

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.09
Nodes (6): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 66 - "History"
Cohesion: 0.10
Nodes (10): History, ConsolidationReadiness, HistoryBoundary, Observation, PreparedRoster, Receipt, SubServer, ConsolidationReadinessCompositionTest (+2 more)

### Community 67 - "CanonicalWriter"
Cohesion: 0.14
Nodes (3): BlockCapture, CanonicalWriter, BlockCaptureTest

### Community 69 - "HandoverCoordinatorTest"
Cohesion: 0.21
Nodes (4): FinalMarker, Installed, Ready, HandoverCoordinatorTest

### Community 70 - ".write"
Cohesion: 0.14
Nodes (8): ExecutionRoot, ExecutionSnapshot, SelectedRoots, SyncAdmission, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 71 - "ResidentOutputCycleFactsTest"
Cohesion: 0.13
Nodes (3): Changed, Output, ResidentOutputCycleFactsTest

### Community 72 - "CacheDeclarationTest"
Cohesion: 0.09
Nodes (14): CacheDeclaration, CacheDeclarationTest, 9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create), Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities (+6 more)

### Community 73 - "env"
Cohesion: 0.13
Nodes (27): steps, steps, BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME (+19 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.09
Nodes (12): Pin, ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE (+4 more)

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.17
Nodes (3): ServerSyncCoordinator, Session, ServerSyncCoordinatorTest

### Community 77 - "LedgerBackedArbitrationTest"
Cohesion: 0.16
Nodes (4): LedgerBackedArbitration, MemberSample, Sample, LedgerBackedArbitrationTest

### Community 78 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.09
Nodes (10): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, NativeScheduledRandomMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetWalkTargetFromBlockMemoryMixin, SetWalkTargetFromLookTargetMixin (+2 more)

### Community 79 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 80 - ".reason"
Cohesion: 0.09
Nodes (4): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest, SyncAdmissionTest

### Community 82 - "ResidentChunkSourceDriver"
Cohesion: 0.15
Nodes (7): ResidentChunkSourceDriver, Attempt, Baseline, Pending, Sink, ResidentChunkSourceOutputStaging, Stage

### Community 85 - "Position"
Cohesion: 0.07
Nodes (25): BandSteps, Bands, Position, Dependency, Node, Rule, VanillaConductorRule, Output (+17 more)

### Community 86 - "org.junit.jupiter.api.Test"
Cohesion: 0.07
Nodes (4): CycleResendHistoryTest, CanonicalWriterTest, CacheUseIndexTest, ChunkCatchUpSessionTest

### Community 87 - ".view"
Cohesion: 0.21
Nodes (3): ArbitrationRoundReservations, Round, ArbitrationRoundReservationsTest

### Community 88 - ".stagingPath"
Cohesion: 0.11
Nodes (5): CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, CachePublisherTest, CacheUsageTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.19
Nodes (9): AdmittedDelta, Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt (+1 more)

### Community 91 - "ModStateVetoEvidenceTest"
Cohesion: 0.09
Nodes (19): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+11 more)

### Community 92 - "land"
Cohesion: 0.09
Nodes (26): needs, permissions, runs-on, timeout-minutes, concurrency, cancel-in-progress, group, if (+18 more)

### Community 93 - "SubServerLinkTest"
Cohesion: 0.09
Nodes (3): SubServerLinkTest, FlushRecorder, SubServerAgentTest

### Community 94 - "Snapshot adapter"
Cohesion: 0.07
Nodes (28): Block entities and pistons, Blocks restore staging, Boundary contract, Capture and restore, Encoding and restore, Exact encoding, `extra.block_events`, Fail-closed rules (+20 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.14
Nodes (10): InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY, RETIRED (+2 more)

### Community 97 - ".rejects"
Cohesion: 0.07
Nodes (6): ManifestEntry, RuntimeArtifact, SyncManifest, ManifestEntryTest, SyncManifestTest, SyncWireTest

### Community 98 - "CompletedCycles"
Cohesion: 0.08
Nodes (20): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+12 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 104 - ".refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished"
Cohesion: 0.17
Nodes (5): ChunkLightRestore, Layer, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - "Limits"
Cohesion: 0.14
Nodes (3): CanonicalReader, Limits, CanonicalReaderTest

### Community 109 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 112 - "ClientSyncBridge"
Cohesion: 0.13
Nodes (6): ClientNetworkBridge, ClientSyncBridge, Play, Retention, ClientSyncBridgeTest, Link

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 115 - "SubServerLifecycle"
Cohesion: 0.12
Nodes (4): SubServerLifecycle, LinkFactory, SubServerLifecycleTest, java.io.InputStream

### Community 120 - ".resolve"
Cohesion: 0.10
Nodes (15): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+7 more)

### Community 121 - "Boundary"
Cohesion: 0.14
Nodes (8): Boundary, Scope, ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED, RETIRED, ChunkCatchUpTest

### Community 122 - "HandoverCoordinator"
Cohesion: 0.14
Nodes (7): HandoverCoordinator, Inbound, Outbound, Peer, PendingAbort, StopEligibility, Unconfirmed

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.09
Nodes (4): EntityCapture, CreeperSwelling, Overlay, EntityCaptureTest

### Community 126 - "BandFactCanary"
Cohesion: 0.07
Nodes (13): Face, DOWN, EAST, NORTH, SOUTH, UP, WEST, BandFactCanary (+5 more)

### Community 127 - ".add"
Cohesion: 0.08
Nodes (4): CanonicalNbt, CompoundFrame, Frame, ListFrame

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - "ReleaseAppTests"
Cohesion: 0.15
Nodes (7): CheckedArtifact, Plan, stage_build(), stage_ref(), ReleaseAppTests, check(), invoke()

### Community 131 - ".get"
Cohesion: 0.07
Nodes (7): AdapterAccessor, GoalCoverage, GoalField, GoalCoverageTest, Goal, Accessors and mixins, Goal-class coverage

### Community 132 - "InputSnapshotCodec"
Cohesion: 0.24
Nodes (3): InputSnapshotCodec, CappedBytes, ValueCodec

### Community 134 - "CycleResendAdmissionTest"
Cohesion: 0.18
Nodes (3): CycleResendHistory, Batch, CycleResendAdmissionTest

### Community 135 - "arraylist"
Cohesion: 0.05
Nodes (5): ProtocolVersion, Hello, SyncPackets, SyncAdmissionResult, CoWorldLog

### Community 138 - "ClientSettings"
Cohesion: 0.17
Nodes (3): ClientSettings, HelloSender, ClientSettingsTest

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.19
Nodes (3): FixedChunkCycleRetention, Result, FixedChunkCycleRetentionTest

### Community 140 - "CoWorldServer"
Cohesion: 0.12
Nodes (16): CoWorldCommon, CoWorldServer, Logging plan, Client package, Common package, Folder structure, Notes, Server ownership tests (+8 more)

### Community 147 - ".stage"
Cohesion: 0.14
Nodes (6): ChunkHeightmapRestore, Layer, ChunkTerrainRestore, Staged, ChunkHeightmapRestoreTest, ChunkTerrainRestoreTest

### Community 149 - "PublishedLightGate"
Cohesion: 0.16
Nodes (4): PublishedLightGate, Access, Busy, NativeLightPublicationMixin

### Community 163 - "path"
Cohesion: 0.05
Nodes (5): CoWorldDefaults, SubServerLink, LinkException, SimpleFileVisitor<>, SimpleFileVisitor<>

### Community 164 - "ChunkHashComparerTest"
Cohesion: 0.18
Nodes (10): ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP, Frontier (+2 more)

### Community 165 - "VanillaPistonMoveRuleTest"
Cohesion: 0.11
Nodes (5): Footprint, Move, Deferral, VanillaPistonMoveFootprintTest, VanillaPistonMoveRuleTest

### Community 167 - ".replaceAtPausedTickTail"
Cohesion: 0.26
Nodes (3): ChestInventoryRestore, Level, Block entities: canonical data hygiene

### Community 181 - "CacheEvictionFlow"
Cohesion: 0.31
Nodes (3): CacheEvictionFlow, Pass, Settlement

### Community 182 - "Boundary"
Cohesion: 0.13
Nodes (13): ConsolidationReservations, Boundary, Chunk, Revision, Summary, ConsolidationSourcePlanner, Plan, Identity (+5 more)

### Community 187 - ".forSave"
Cohesion: 0.17
Nodes (3): WorldRoot, WorldRoots, WorldRootsTest

### Community 203 - "Chunk"
Cohesion: 0.21
Nodes (6): Chunk, InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest, ValueCodec<Chunk>

### Community 204 - "SubServerTransport"
Cohesion: 0.12
Nodes (3): SubServerTransport, SubServerTransportSocketTest, SubServerTransportTest

### Community 206 - "AdapterAccessorTest"
Cohesion: 0.12
Nodes (4): MethodAccessor, Mismatch, AdapterAccessorTest, Fixture

### Community 209 - "PingProber"
Cohesion: 0.22
Nodes (3): PingProber, Echo, Pending

### Community 210 - "CompositeBehaviorMixin.java"
Cohesion: 0.15
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 211 - ".fail"
Cohesion: 0.09
Nodes (3): PublishedLightGateTest, BorderBandIndexTest, ResidentPositionCoverageTest

### Community 213 - ".stage"
Cohesion: 0.11
Nodes (6): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, BlockSnapshotRestoreTest, ChunkSectionRestoreTest, HolderOwner<>

### Community 215 - "CoWorldLog"
Cohesion: 0.10
Nodes (5): CoWorldClientClient, CoWorldLog, CoWorldLog, CoWorldLogTest, Verified native shape

### Community 239 - "State"
Cohesion: 0.12
Nodes (3): PartitionState, State, ChunkSnapshotCaptureTest

### Community 243 - "InputScope"
Cohesion: 0.21
Nodes (5): InputDelivery, InputScope, InputSequencer, Action, Decoded

### Community 251 - "ConsolidationReservationCompositionTest.java"
Cohesion: 0.12
Nodes (12): HELD, INSTANCE, RESOLVED, Coverage, PARTIAL, UNBOUNDED, Kind, MOVEMENT (+4 more)

### Community 256 - "CacheEvictionGuard"
Cohesion: 0.18
Nodes (4): CacheEvictionGuard, Candidate, Keys, CacheEvictionInventory

### Community 268 - "SyncIdentity"
Cohesion: 0.16
Nodes (5): CacheEvictionOrder, Ranked, UseReader, SyncIdentity, CacheEvictionInventoryTest

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 279 - "Owner"
Cohesion: 0.08
Nodes (24): ConsolidationAttempts, CancelEvidence, Suppressed, Cancellation, CommitPlan, Endpoint, Group, Id (+16 more)

### Community 284 - "ResidentChunkLightBoundary.java"
Cohesion: 0.20
Nodes (3): ResidentChunkLightBoundary, Access, View

### Community 286 - "ConnectionSendMixin.java"
Cohesion: 0.23
Nodes (3): ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 289 - ".tick"
Cohesion: 0.23
Nodes (3): SubServerTpsMeter, Sample, SubServerTpsMeterTest

### Community 300 - ".preflight"
Cohesion: 0.17
Nodes (8): NativePistonProposalAdapter, Proposal, ResidentPositionCoverage, Candidate, Proof, VanillaPistonMoveFootprint, Refused, Result

### Community 306 - "RedstoneSetGraph"
Cohesion: 0.11
Nodes (14): BorderBandIndex, Detection, Status, MISSING, STALE, UNSUPPORTED, WORLD_UNSUPPORTED, DependencyRuleRegistry (+6 more)

### Community 307 - ".loadManifest"
Cohesion: 0.29
Nodes (5): AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

### Community 309 - "Stage"
Cohesion: 0.22
Nodes (9): Stage, ACTIVE, CLOSED, FAILED, HAND_BACK_SHUTDOWN, HANDOVER, NEGOTIATION, STARTUP_WITHOUT_OWNERSHIP (+1 more)

### Community 310 - "ConsolidationCancellationWorkTest"
Cohesion: 0.29
Nodes (4): Disarmed, Resumed, ConsolidationCancellationWorkTest, Fixture

### Community 312 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 313 - "ExecutionSource"
Cohesion: 0.17
Nodes (3): ExecutionSource, FrozenExecutionSource, PartSource

### Community 323 - "SubServerProcess"
Cohesion: 0.09
Nodes (9): SubServerLauncher, SubServerProcess, Launcher, Limits, Log, Waiter, Plan, SubServerLauncherTest (+1 more)

### Community 324 - "Query"
Cohesion: 0.22
Nodes (5): Query, CONDUCTOR, DIRECT_SIGNAL, SIGNAL, SUPPORT

### Community 336 - "Fact"
Cohesion: 0.09
Nodes (9): Answer, Flag, Unknown, Fact, PlannedFact, BandFactSource, BandFactSource, BandFactSource (+1 more)

### Community 344 - "OneShotAccess"
Cohesion: 0.13
Nodes (5): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin, SetClosestHomeAsWalkTargetMixin

### Community 345 - ".unsupported"
Cohesion: 0.11
Nodes (8): BlockEntityShape, UnsupportedDependency, VanillaPistonMoveRule, DeferralOutcome, DEFER, PROCEED, UNRESOLVED, IncompleteProposal

### Community 347 - "SnapshotEnvelopeBatch"
Cohesion: 0.11
Nodes (11): ResidentChunkMetadataRestore, MapRows, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow (+3 more)

### Community 351 - "Logging"
Cohesion: 0.33
Nodes (5): Levels, Logging, Rules, What goes at debug, What goes at normal

### Community 352 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.20
Nodes (6): SnapshotEntityGraph, Member, Row, Entities and AI, Persisted vs transient, V1 mob coverage

### Community 353 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 357 - "State"
Cohesion: 0.33
Nodes (6): State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 358 - "State"
Cohesion: 0.40
Nodes (5): State, LAUNCHING, NEW, STARTED, STOPPED

## Knowledge Gaps
- **139 isolated node(s):** `NEGOTIATION`, `SYNC_REVALIDATION`, `STARTUP_WITHOUT_OWNERSHIP`, `HANDOVER`, `ACTIVE` (+134 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 946 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **209 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `TransferUnit` to `net.minecraft.resources.Identifier`, `OwnershipLedger`, `set`, `Offer`, `TopologyChangeDecisionTest`, `net.minecraft.network.FriendlyByteBuf`, `net.minecraft.core.BlockPos`, `.accepts`, `Attempt`, `HandBackTrackerTest.java`, `History`, `HandoverCoordinatorTest`, `LedgerBackedArbitrationTest`, `.view`, `ModStateVetoEvidenceTest`, `Snapshot adapter`, `ConsolidationScopeProjectionTest`, `.snapshotEnvelope`, `arraylist`, `AdapterManifestTest`, `net.minecraft.nbt.ListTag`, `ConsolidationSourcePlannerTest`, `VanillaPistonMoveRuleTest`, `SnapshotEntityGraphTest`, `Boundary`, `ConsolidationCornerReservationCompositionTest`, `list`, `ConsolidationReservationCompositionTest.java`, `Owner`, `.bind`, `ConsolidationCancellationWorkTest`, `ConsolidationReservationCompositionTest`, `SnapshotEnvelopeBatch`, `net.minecraft.world.level.ChunkPos`?**
  _High betweenness centrality (0.041) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `NEGOTIATION`, `SYNC_REVALIDATION`, `STARTUP_WITHOUT_OWNERSHIP` to the rest of the system?**
  _139 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ResidentBorderBandCaptureTest` be split into smaller, more focused modules?**
  _Cohesion score 0.1229260935143288 - nodes in this community are weakly interconnected._
- **Why does `Position` connect `Position` to `ResidentBorderBandCaptureTest`, `set`, `VanillaConductorRuleTest`, `VanillaQuasiConnectivityRuleTest`, `TopologyChangeDecisionTest`, `VanillaDirectedSignalRuleTest`, `.planVerified`, `VanillaRepeaterComparatorRuleTest`, `LedgerBackedArbitrationTest`, `VanillaNeighborNotificationRuleTest`, `BandFactsTest`, `BandFactCanary`, `RedstoneSetGraphTest`, `MultiBorderPreviewTest`, `ConsolidationSourcePlannerTest`, `VanillaPistonMoveRuleTest`, `Boundary`, `ConsolidationCornerReservationCompositionTest`, `.fail`, `list`, `VanillaDustRuleTest`, `ConsolidationReservationCompositionTest.java`, `VanillaObserverRearNotificationRuleTest`, `.preflight`, `RedstoneSetGraph`, `ConsolidationReservationCompositionTest`, `Query`, `Fact`, `VanillaObserverRuleTest`, `.unsupported`, `ResidentPositionCoverage.java`?**
  _High betweenness centrality (0.024) - this node is a cross-community bridge._
- **Should `net.minecraft.world.entity.ai.behavior.BehaviorControl` be split into smaller, more focused modules?**
  _Cohesion score 0.13333333333333333 - nodes in this community are weakly interconnected._
- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `net.minecraft.core.BlockPos`, `.get`, `CoWorldServer`, `SnapshotEnvelopeBatch`, `net.minecraft.world.level.ChunkPos`?**
  _High betweenness centrality (0.020) - this node is a cross-community bridge._