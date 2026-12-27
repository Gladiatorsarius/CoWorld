# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 422 files · ~280,883 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 7652 nodes · 29523 edges · 364 communities (155 shown, 209 thin omitted)
- Extraction: 91% EXTRACTED · 9% INFERRED · 0% AMBIGUOUS · INFERRED: 2788 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `2ea39e4a`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- ResidentBorderBandCaptureTest
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- coremodel.md
- assertequals
- net.minecraft.network.FriendlyByteBuf
- with
- BlockEntityCapture
- steps
- Frontier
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
- .get
- Decline
- dry_run
- BandFactCanary
- path
- Ownership handover
- BrainCaptureTest
- Offer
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
- net.minecraft.server.level.ServerLevel
- VanillaDirectedSignalRuleTest
- SyncFilePart
- .rejects
- BrainCapture
- CoWorldServer.java
- Family
- .around
- ResidentChunkDeltaBindingTest
- .requireConsistent
- VanillaRepeaterComparatorRuleTest
- Attempt
- .loadOrCreate
- CacheDeclaration
- HandBackTrackerTest
- ScheduledTickCapture
- History
- ExtraCaptureTest
- .project
- HandoverCoordinatorTest
- .write
- ResidentOutputCycleFactsTest.java
- ManifestEntry
- env
- SyncAttempt
- ServerSyncCoordinator
- CacheEvictionGuardTest
- Frontier
- ResidentOutputCycleFactsTest
- SyncSendLedger
- .reason
- InputWatermark
- .committedBytes
- .prepare
- CacheUseIndexTest
- Position
- org.junit.jupiter.api.Test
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
- CompletedCycles
- CoWorld release App rollout
- BackgroundSyncQueueTest
- VanillaNeighborNotificationRuleTest
- ResidentChunkLightBoundary.java
- ModStateVetoEvidenceTest
- plan
- stage
- .applyNextAtPausedTickTail
- Refusal
- Bugs
- FixedChunkCycleEnvelopeTest
- ClientSyncBridge
- CacheEvictionFlowTest
- VillagerBehaviorCapture
- SubServerLifecycleTest
- BandFactsTest
- SnapshotEnvelopeBatch
- ConsolidationScopeProjectionTest
- .resolve
- .loadManifest
- HandoverCoordinator
- Hosted release App pilot proposal, not started
- SensingCapture
- net.minecraft.nbt.CompoundTag
- Fact
- CanonicalWriter
- CoWorld Handshake
- org.spongepowered.asm.mixin.Mixin
- .snapshotEnvelope
- .field
- InputSnapshotCodec
- SyncIdentity
- .replaceAtPausedTickTail
- Handshake
- RedstoneSetGraphTest
- ClientSettings
- FixedChunkCycleRetentionTest
- CoWorldServer
- Partitions
- MultiBorderPreviewTest
- .of
- RngCapture
- ConsolidationReservationCompositionTest
- net.minecraft.core.BlockPos
- CanonicalReader
- PublishedLightGate
- ConsolidationSourcePlannerTest
- CycleEnvelopeCodecTest
- .unsupported
- ChunkHashComparerTest
- VanillaPistonMoveRuleTest
- SnapshotEntityGraphTest
- OneShotAccess
- SubServerAgent
- CacheEvictionFlow
- Boundary
- WorldRootsTest
- CacheDirectoryManager
- Chunk
- .writeFrame
- ConsolidationCornerReservationCompositionTest
- AdapterAccessorTest
- .prepare
- .requireSamePlainMetadata
- CoWorldConfig
- CompositeBehaviorMixin.java
- .fail
- GatedStream
- ChunkSectionRestoreTest
- PathCapture
- CoWorldLog
- VanillaDustRuleTest
- State
- InputScope
- UnknownRandomSource
- net.minecraft.world.level.ChunkPos
- ReleaseAppTests
- CanonicalNbtTest
- Revision
- OwnedChunkTickets
- .read
- net.minecraft.world.entity.LivingEntity
- SubServerLauncherTest
- OwnershipLedger
- CanonicalWriterTest
- AdapterManifestTest
- ResidentChunkSourceOutputStagingTest
- CoWorldPackets
- ObservedStopProjectionTest
- RngCaptureTest
- AdapterManifestLoader
- VanillaObserverRearNotificationRuleTest
- OneShotFixture
- SyncCacheStatus
- NavigationCapture
- .reserve
- java.util.function.BooleanSupplier
- ConsolidationStopProposalTest
- FakeChild
- SubServerLifecycle
- SourceHandoverFenceTest
- DependencyRuleRegistryTest
- SubServerTransport
- ExecutionSource
- .project
- EntityMemoryCapture
- ConsolidationCancellationWorkTest
- .bind
- SubServerProcess
- .read
- ConnectionSendMixin.java
- .restore
- Initial sync
- Stage
- .hash
- VanillaObserverRuleTest
- .checkStandaloneData
- CacheEvictionOrder
- PiglinAiMixin.java
- net.minecraft.world.level.block.state.BlockState
- Phase
- ProtocolVersionTest
- Query
- CancelStatus
- Phase
- SnapshotArmorStandRestore.java
- Phase
- .stage
- AdapterManifestException
- State
- State
- State
- NodeType

## God Nodes (most connected - your core abstractions)
1. `Position` - 204 edges
2. `TransferUnit` - 202 edges
3. `OwnershipLedger` - 136 edges
4. `CanonicalWriter` - 113 edges
5. `SyncManifest` - 106 edges
6. `ManifestEntry` - 101 edges
7. `Boundary` - 101 edges
8. `Chunk` - 100 edges
9. `Bands` - 82 edges
10. `History` - 79 edges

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

## Communities (364 total, 209 thin omitted)

### Community 0 - "ResidentBorderBandCaptureTest"
Cohesion: 0.12
Nodes (4): ResidentBorderBandCapture, Request, ResidentBorderBandCaptureTest, BandFactSource

### Community 1 - "net.minecraft.world.entity.ai.behavior.BehaviorControl"
Cohesion: 0.13
Nodes (6): AcquirePoiMixin, SetClosestHomeAsWalkTargetMixin, SetHiddenStateMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 2 - "coremodel.md"
Cohesion: 0.33
Nodes (3): How a test looks, Testing, CoWorld

### Community 4 - "net.minecraft.network.FriendlyByteBuf"
Cohesion: 0.10
Nodes (5): HandoverPackets, Boundary, FinalState, Frontier, OwnerRef

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.10
Nodes (5): BlockEntityCapture, PistonState, ChunkBlockEntityRestore, BlockEntityCaptureTest, ChunkBlockEntityRestoreTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "Frontier"
Cohesion: 0.09
Nodes (12): Boundary, Frontier, InstalledScope, FixedChunkCycleRetention, FixedChunkCycleFacts, Result, ScopeState, CHANGING (+4 more)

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
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - "CacheUseIndex"
Cohesion: 0.15
Nodes (4): CacheUseIndex, AtomicMove, SpaceProbe, State

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.12
Nodes (6): Limits, ValueCodec, InputSnapshotCodecTest, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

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

### Community 19 - ".get"
Cohesion: 0.18
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

### Community 20 - "Decline"
Cohesion: 0.14
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "BandFactCanary"
Cohesion: 0.09
Nodes (6): UnreadableFacts, BandFactCanary, Declaration, Drift, ProbeGetter, VanillaBandFactsReadTest

### Community 23 - "path"
Cohesion: 0.05
Nodes (8): CoWorldDefaults, SyncPackets, SyncAdmissionResult, SimpleFileVisitor<>, ExecutionRoot, SyncFailure, SimpleFileVisitor<>, ServerSyncCoordinatorTest

### Community 24 - "Ownership handover"
Cohesion: 0.22
Nodes (9): Complete-state scope, Messages, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer (+1 more)

### Community 25 - "BrainCaptureTest"
Cohesion: 0.09
Nodes (5): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "Offer"
Cohesion: 0.12
Nodes (7): Abort, Attempt, Boundary, Commit, FinalState, Offer, OwnershipLedgerTest

### Community 27 - "PingProber"
Cohesion: 0.09
Nodes (10): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber, Echo (+2 more)

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 35 - "CachePins"
Cohesion: 0.14
Nodes (5): CachePins, WriteQueue, CacheEvictionOrderTest, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.15
Nodes (32): api(), bump_subject(), candidate_plan(), checked_jar(), command(), existing_release(), git(), history() (+24 more)

### Community 37 - "net.minecraft.network.protocol.common.custom.CustomPacketPayload"
Cohesion: 0.09
Nodes (7): Abort, AbortApplied, Commit, Installed, Offer, Stop, HandoverWireTest

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 40 - "LedgerBackedArbitrationTest"
Cohesion: 0.06
Nodes (18): ClaimArbiter, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner, Position (+10 more)

### Community 41 - "Assignment"
Cohesion: 0.07
Nodes (14): CrossingPredictor, Assignment, OwnerLookup, Position, LedgerOwnerLookup, PlayerAuthorityTracker, StandbyChange, TickCompletion (+6 more)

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
Cohesion: 0.12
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

### Community 50 - "net.minecraft.server.level.ServerLevel"
Cohesion: 0.10
Nodes (13): NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkSourceTrack, Started, NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED (+5 more)

### Community 52 - "SyncFilePart"
Cohesion: 0.17
Nodes (3): SyncFilePart, ClientSyncReceiver, ClientSyncReceiverTest

### Community 53 - ".rejects"
Cohesion: 0.06
Nodes (4): Check, CoWorldPacketsValidationTest, HandoverPacketsTest, SyncWireTest

### Community 54 - "BrainCapture"
Cohesion: 0.12
Nodes (4): BrainCapture, LiveMemories, Prepared, MovementBehaviorCapture

### Community 55 - "CoWorldServer.java"
Cohesion: 0.05
Nodes (4): ProtocolVersion, SubServerLink, LinkException, CoWorldLog

### Community 56 - "Family"
Cohesion: 0.05
Nodes (32): Family, CONDUCTORS, DUST, MODS_NONLOCAL, PISTONS_MOVING_BLOCKS, QUASI_CONNECTIVITY, REPEATERS_COMPARATORS, SIGNAL (+24 more)

### Community 57 - ".around"
Cohesion: 0.16
Nodes (3): TpsGuard, TpsGuardTest, ActiveCacheAreaTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.18
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 61 - "Attempt"
Cohesion: 0.22
Nodes (6): SourceHandoverFence, Attempt, Boundary, Cancellation, Entry, Frontier

### Community 63 - "CacheDeclaration"
Cohesion: 0.08
Nodes (27): CacheDeclaration, CacheCompatibilityValidator, Decision, Expectation, Reason, MATCH, NO_CACHE, OTHER_CACHE_FORMAT (+19 more)

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.08
Nodes (9): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest, Blocks restore staging, Root field mapping (+1 more)

### Community 66 - "History"
Cohesion: 0.15
Nodes (8): History, ConsolidationReadiness, HistoryBoundary, Observation, PreparedRoster, Receipt, ConsolidationReadinessCompositionTest, ConsolidationReadinessTest

### Community 69 - "HandoverCoordinatorTest"
Cohesion: 0.22
Nodes (3): FinalMarker, Ready, HandoverCoordinatorTest

### Community 70 - ".write"
Cohesion: 0.13
Nodes (7): ExecutionSnapshot, SelectedRoots, SyncAdmission, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 71 - "ResidentOutputCycleFactsTest.java"
Cohesion: 0.13
Nodes (11): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+3 more)

### Community 72 - "ManifestEntry"
Cohesion: 0.09
Nodes (4): ManifestEntry, ModSetIdentity, CacheDeclarationTest, ManifestEntryTest

### Community 73 - "env"
Cohesion: 0.13
Nodes (27): steps, steps, BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME (+19 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.11
Nodes (11): ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE, COMMITTING (+3 more)

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.16
Nodes (3): TokenBucket, ServerSyncCoordinator, Session

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.17
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 77 - "Frontier"
Cohesion: 0.20
Nodes (4): Suppressed, Reclaim, Frontier, ConsolidationAttemptLedgerTest

### Community 79 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 80 - ".reason"
Cohesion: 0.10
Nodes (4): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest, SyncAdmissionTest

### Community 82 - ".committedBytes"
Cohesion: 0.14
Nodes (4): CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsageTest

### Community 83 - ".prepare"
Cohesion: 0.07
Nodes (3): SubServerRuntime, Plan, SubServerRuntimeTest

### Community 85 - "Position"
Cohesion: 0.07
Nodes (16): BandSteps, Bands, Position, UnsupportedDependency, Dependency, Node, VanillaConductorRule, Output (+8 more)

### Community 86 - "org.junit.jupiter.api.Test"
Cohesion: 0.05
Nodes (6): SubServerTpsMeterTest, CycleResendHistoryTest, BandTokensTest, ChunkCatchUpSessionTest, TokenBucketTest, BorderBandIndexTest

### Community 87 - ".view"
Cohesion: 0.22
Nodes (4): ArbitrationRoundReservations, Round, Claimant, ArbitrationRoundReservationsTest

### Community 88 - "CachePublisher"
Cohesion: 0.13
Nodes (3): CachePublisher, SimpleFileVisitor<>, CachePublisherTest

### Community 89 - "Boundary"
Cohesion: 0.09
Nodes (6): Boundary, Delta, Scope, ChunkCatchUpSession, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.18
Nodes (8): AdmittedDelta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt, Stalled

### Community 91 - "Classified"
Cohesion: 0.13
Nodes (15): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+7 more)

### Community 92 - "land"
Cohesion: 0.09
Nodes (26): needs, permissions, runs-on, timeout-minutes, concurrency, cancel-in-progress, group, if (+18 more)

### Community 93 - "SubServerLinkTest"
Cohesion: 0.09
Nodes (3): Hello, SubServerLinkTest, FlushRecorder

### Community 94 - "Snapshot adapter"
Cohesion: 0.07
Nodes (27): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Encoding and restore, Entities and AI, `extra.block_events`, `extra` chunk metadata (+19 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.15
Nodes (10): InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY, RETIRED (+2 more)

### Community 97 - "SyncManifest"
Cohesion: 0.12
Nodes (3): RuntimeArtifact, SyncManifest, SyncManifestTest

### Community 98 - "CompletedCycles"
Cohesion: 0.06
Nodes (15): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+7 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.26
Nodes (4): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest

### Community 104 - "ResidentChunkLightBoundary.java"
Cohesion: 0.10
Nodes (8): ChunkLightRestore, Layer, ResidentChunkLightBoundary, Access, View, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 105 - "ModStateVetoEvidenceTest"
Cohesion: 0.26
Nodes (4): ModStateVetoEvidence, Applicability, Scope, ModStateVetoEvidenceTest

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - ".applyNextAtPausedTickTail"
Cohesion: 0.10
Nodes (6): CanonicalNbt, Limits, ResidentChunkDeltaInstall, ResidentChunkSnapshotInstall, ExpectedBaseline, CanonicalReaderTest

### Community 109 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 112 - "ClientSyncBridge"
Cohesion: 0.11
Nodes (7): ClientNetworkBridge, ClientSyncBridge, Offer, Play, Retention, ClientSyncBridgeTest, Link

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 116 - "BandFactsTest"
Cohesion: 0.15
Nodes (5): BandFacts, BlockEntityShape, ProposedCell, Rule, BandFactsTest

### Community 117 - "SnapshotEnvelopeBatch"
Cohesion: 0.07
Nodes (12): BlockEventCapture, ChestInventoryRestore, ResidentChunkBlockRestore, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata (+4 more)

### Community 119 - "ConsolidationScopeProjectionTest"
Cohesion: 0.22
Nodes (4): Scope, ConsolidationScopeProjection, HeldMember, ConsolidationScopeProjectionTest

### Community 120 - ".resolve"
Cohesion: 0.10
Nodes (15): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+7 more)

### Community 121 - ".loadManifest"
Cohesion: 0.28
Nodes (5): AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

### Community 122 - "HandoverCoordinator"
Cohesion: 0.16
Nodes (7): HandoverCoordinator, Inbound, Outbound, Peer, PendingAbort, StopEligibility, Unconfirmed

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.09
Nodes (4): EntityCapture, CreeperSwelling, Overlay, EntityCaptureTest

### Community 126 - "Fact"
Cohesion: 0.06
Nodes (19): Answer, Flag, Unknown, Face, DOWN, EAST, NORTH, SOUTH (+11 more)

### Community 127 - "CanonicalWriter"
Cohesion: 0.06
Nodes (8): BlockCapture, CanonicalWriter, CompoundFrame, Frame, ListFrame, ChunkSnapshotCapture, ExtraCapture, BlockCaptureTest

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.10
Nodes (11): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetWalkTargetFromBlockMemoryMixin, SetWalkTargetFromLookTargetMixin (+3 more)

### Community 131 - ".field"
Cohesion: 0.09
Nodes (4): GoalCoverage, GoalField, Timing, GoalCoverageTest

### Community 132 - "InputSnapshotCodec"
Cohesion: 0.21
Nodes (3): InputSnapshotCodec, CappedBytes, Decoded

### Community 134 - "SyncIdentity"
Cohesion: 0.14
Nodes (5): CacheEvictor, Result, SyncAllowance, SyncIdentity, CacheEvictorTest

### Community 135 - ".replaceAtPausedTickTail"
Cohesion: 0.09
Nodes (9): ChunkHeightmapRestore, Layer, ChunkTerrainRestore, Staged, ResidentChunkMetadataRestore, MapRows, ChunkHeightmapRestoreTest, ChunkTerrainRestoreTest (+1 more)

### Community 136 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 138 - "ClientSettings"
Cohesion: 0.17
Nodes (3): ClientSettings, HelloSender, ClientSettingsTest

### Community 140 - "CoWorldServer"
Cohesion: 0.08
Nodes (22): CoWorldClientClient, CoWorldCommon, CoWorldServer, Logging plan, Client package, Common package, Folder structure, Notes (+14 more)

### Community 141 - "Partitions"
Cohesion: 0.12
Nodes (6): NativeScheduledRandom, Access, Claim, Partition, Partitions, NativeScheduledRandomTest

### Community 149 - "PublishedLightGate"
Cohesion: 0.10
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, NativeScheduledRandomMixin

### Community 150 - "ConsolidationSourcePlannerTest"
Cohesion: 0.21
Nodes (6): ReservationStatus, ACTIVE, CANCELING, EXPIRED_PENDING_RETIREMENT, UnitSources, ConsolidationSourcePlannerTest

### Community 161 - "CycleEnvelopeCodecTest"
Cohesion: 0.05
Nodes (15): Candidate, Change, Group, Header, Pending, Target, CycleEnvelopeCodec, Envelope (+7 more)

### Community 163 - ".unsupported"
Cohesion: 0.11
Nodes (6): WorldBootstrapStaging, AfterManifest, SaveGeneration, SimpleFileVisitor<>, WorldManifest, WorldRoots

### Community 164 - "ChunkHashComparerTest"
Cohesion: 0.18
Nodes (10): ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP, Frontier (+2 more)

### Community 165 - "VanillaPistonMoveRuleTest"
Cohesion: 0.05
Nodes (18): NativePistonProposalAdapter, Proposal, ResidentPositionCoverage, Candidate, Proof, VanillaPistonMoveFootprint, Footprint, Move (+10 more)

### Community 167 - "OneShotAccess"
Cohesion: 0.14
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 181 - "CacheEvictionFlow"
Cohesion: 0.18
Nodes (4): CacheEvictionFlow, Pass, Settlement, CacheEvictionInventory

### Community 182 - "Boundary"
Cohesion: 0.12
Nodes (15): BorderBandIndex, Boundary, Chunk, Detection, Status, MISSING, STALE, UNSUPPORTED (+7 more)

### Community 201 - "CacheDirectoryManager"
Cohesion: 0.12
Nodes (3): CacheDirectoryManager, Pin, CacheDirectoryManagerTest

### Community 203 - "Chunk"
Cohesion: 0.20
Nodes (6): Chunk, InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest, ValueCodec<Chunk>

### Community 206 - "AdapterAccessorTest"
Cohesion: 0.10
Nodes (5): AdapterAccessor, MethodAccessor, Mismatch, AdapterAccessorTest, Fixture

### Community 209 - "CoWorldConfig"
Cohesion: 0.16
Nodes (3): CoWorldConfig, CoWorldConfigTest, Setting

### Community 210 - "CompositeBehaviorMixin.java"
Cohesion: 0.15
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 213 - "ChunkSectionRestoreTest"
Cohesion: 0.15
Nodes (5): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, ChunkSectionRestoreTest, HolderOwner<>

### Community 215 - "CoWorldLog"
Cohesion: 0.09
Nodes (10): CoWorldLog, CoWorldLog, CoWorldLogTest, Capture and restore, Exact encoding, Narrow native routing, Partition model, `random` compound (+2 more)

### Community 239 - "State"
Cohesion: 0.15
Nodes (3): PartitionState, State, ChunkSnapshotCaptureTest

### Community 243 - "InputScope"
Cohesion: 0.23
Nodes (4): InputDelivery, InputScope, InputSequencer, Action

### Community 251 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.05
Nodes (22): TransferUnit, Proposal, Phase, ACTIVE, COMPLETE, GRACE, RECOVERY, RETURNING (+14 more)

### Community 254 - "ReleaseAppTests"
Cohesion: 0.15
Nodes (7): CheckedArtifact, Plan, stage_build(), stage_ref(), ReleaseAppTests, check(), invoke()

### Community 256 - "Revision"
Cohesion: 0.15
Nodes (13): ConsolidationReservations, Revision, Plan, BorderProposal, TopologyChangeDecision, Outcome, CLASSIFIED, INCOMPLETE_SAMPLE (+5 more)

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.20
Nodes (3): VisibilityMemoryAccess, SetEntityLookTargetSometimesMixin, VisibilityMemoryMixin

### Community 278 - "SubServerLauncherTest"
Cohesion: 0.19
Nodes (3): SubServerLauncher, SubServerLauncherTest, ChildMain

### Community 279 - "OwnershipLedger"
Cohesion: 0.09
Nodes (22): ConsolidationAttempts, Cancellation, CommitPlan, Endpoint, Group, Id, NativeCommit, Progress (+14 more)

### Community 288 - "RngCaptureTest"
Cohesion: 0.19
Nodes (3): RngCaptureTest, LegacyRandomSource, LegacyRandomSource

### Community 306 - "java.util.function.BooleanSupplier"
Cohesion: 0.08
Nodes (15): DependencyRuleRegistry, Coverage, PARTIAL, UNBOUNDED, Identity, Kind, MOVEMENT, POTENTIAL_QC (+7 more)

### Community 309 - "SubServerLifecycle"
Cohesion: 0.13
Nodes (5): SubServerLifecycle, LinkFactory, Log, SubServerTpsMeter, Sample

### Community 313 - "ExecutionSource"
Cohesion: 0.17
Nodes (3): ExecutionSource, FrozenExecutionSource, PartSource

### Community 314 - ".project"
Cohesion: 0.25
Nodes (3): StoppedReceipt, ObservedStopProjection, StopAttemptBinding

### Community 321 - "ConsolidationCancellationWorkTest"
Cohesion: 0.31
Nodes (5): CancelEvidence, Disarmed, Resumed, ConsolidationCancellationWorkTest, Fixture

### Community 323 - "SubServerProcess"
Cohesion: 0.13
Nodes (5): SubServerProcess, Launcher, Limits, Waiter, SubServerProcessTest

### Community 334 - "Initial sync"
Cohesion: 0.20
Nodes (10): Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync, Mod-state policy, Mods, config, runtime and world scope, Order, Purpose (+2 more)

### Community 335 - "Stage"
Cohesion: 0.22
Nodes (9): Stage, ACTIVE, CLOSED, FAILED, HAND_BACK_SHUTDOWN, HANDOVER, NEGOTIATION, STARTUP_WITHOUT_OWNERSHIP (+1 more)

### Community 341 - "CacheEvictionOrder"
Cohesion: 0.33
Nodes (3): CacheEvictionOrder, Ranked, UseReader

### Community 345 - "net.minecraft.world.level.block.state.BlockState"
Cohesion: 0.09
Nodes (8): BandTokens, LinkedHashMap<>, VanillaDirectedSignalRule, Output, ACROSS, NONE, UNMODELLED, VanillaRepeaterComparatorRule

### Community 347 - "Phase"
Cohesion: 0.25
Nodes (8): Phase, ARMED, CANCEL_PENDING, CANCELED, OPEN, REVOKED, STOPPED, SUPPRESSED

### Community 349 - "Query"
Cohesion: 0.29
Nodes (5): Query, CONDUCTOR, DIRECT_SIGNAL, SIGNAL, SUPPORT

### Community 350 - "CancelStatus"
Cohesion: 0.40
Nodes (5): CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED, NEEDS_NATIVE

### Community 351 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 352 - "SnapshotArmorStandRestore.java"
Cohesion: 0.16
Nodes (4): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row

### Community 353 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, PREPARING, READY, STOP_REQUESTED, STOPPED

### Community 356 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 357 - "State"
Cohesion: 0.33
Nodes (6): State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 358 - "State"
Cohesion: 0.40
Nodes (5): State, LAUNCHING, NEW, STARTED, STOPPED

### Community 359 - "NodeType"
Cohesion: 0.67
Nodes (3): NodeType, BLOCK, VIRTUAL_QC

## Knowledge Gaps
- **159 isolated node(s):** `NEGOTIATION`, `SYNC_REVALIDATION`, `STARTUP_WITHOUT_OWNERSHIP`, `HANDOVER`, `ACTIVE` (+154 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 976 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **209 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Position` connect `Position` to `ResidentBorderBandCaptureTest`, `BandFactCanary`, `VanillaConductorRuleTest`, `VanillaQuasiConnectivityRuleTest`, `TopologyChangeDecisionTest`, `LedgerBackedArbitrationTest`, `VanillaDirectedSignalRuleTest`, `Family`, `VanillaRepeaterComparatorRuleTest`, `VanillaNeighborNotificationRuleTest`, `BandFactsTest`, `Fact`, `RedstoneSetGraphTest`, `MultiBorderPreviewTest`, `ConsolidationReservationCompositionTest`, `net.minecraft.core.BlockPos`, `ConsolidationSourcePlannerTest`, `VanillaPistonMoveRuleTest`, `Boundary`, `ConsolidationCornerReservationCompositionTest`, `.fail`, `list`, `VanillaDustRuleTest`, `net.minecraft.world.level.ChunkPos`, `Revision`, `VanillaObserverRearNotificationRuleTest`, `java.util.function.BooleanSupplier`, `VanillaObserverRuleTest`, `net.minecraft.world.level.block.state.BlockState`?**
  _High betweenness centrality (0.028) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `NEGOTIATION`, `SYNC_REVALIDATION`, `STARTUP_WITHOUT_OWNERSHIP` to the rest of the system?**
  _159 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ResidentBorderBandCaptureTest` be split into smaller, more focused modules?**
  _Cohesion score 0.12470588235294118 - nodes in this community are weakly interconnected._
- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `net.minecraft.network.FriendlyByteBuf`, `Offer`, `TopologyChangeDecisionTest`, `net.minecraft.network.protocol.common.custom.CustomPacketPayload`, `LedgerBackedArbitrationTest`, `Assignment`, `.rejects`, `CoWorldServer.java`, `Attempt`, `HandBackTrackerTest`, `History`, `HandoverCoordinatorTest`, `Frontier`, `.view`, `Classified`, `Snapshot adapter`, `ModStateVetoEvidenceTest`, `.applyNextAtPausedTickTail`, `SnapshotEnvelopeBatch`, `ConsolidationScopeProjectionTest`, `.snapshotEnvelope`, `ConsolidationReservationCompositionTest`, `net.minecraft.core.BlockPos`, `ConsolidationSourcePlannerTest`, `VanillaPistonMoveRuleTest`, `SnapshotEntityGraphTest`, `ConsolidationCornerReservationCompositionTest`, `list`, `Revision`, `OwnershipLedger`, `AdapterManifestTest`, `ObservedStopProjectionTest`, `ConsolidationStopProposalTest`, `SourceHandoverFenceTest`, `ConsolidationCancellationWorkTest`, `.bind`, `SnapshotArmorStandRestore.java`?**
  _High betweenness centrality (0.025) - this node is a cross-community bridge._
- **Should `net.minecraft.world.entity.ai.behavior.BehaviorControl` be split into smaller, more focused modules?**
  _Cohesion score 0.13140096618357489 - nodes in this community are weakly interconnected._
- **Why does `SyncIdentity` connect `SyncIdentity` to `CacheUseIndex`, `path`, `CachePins`, `WorldBootstrapStagingTest`, `.loadOrCreate`, `CacheDeclaration`, `ServerSyncCoordinator`, `CacheEvictionGuardTest`, `CacheUseIndexTest`, `SyncManifest`, `ModStateVetoEvidenceTest`, `ClientSyncBridge`, `CacheEvictionFlowTest`, `.unsupported`, `CacheEvictionFlow`, `CacheDirectoryManager`, `net.minecraft.world.level.ChunkPos`, `.read`, `CacheEvictionOrder`?**
  _High betweenness centrality (0.022) - this node is a cross-community bridge._