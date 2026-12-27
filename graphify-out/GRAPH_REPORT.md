# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 477 files · ~308,506 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 8337 nodes · 32141 edges · 393 communities (169 shown, 224 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 3056 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `9c296db5`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- ResidentBorderBandCaptureTest
- org.spongepowered.asm.mixin.Mixin
- coremodel.md
- SyncAllowance
- BandChangeTrigger
- with
- BlockEntityCapture
- steps
- Facts
- Single implementation list
- Client server bootstrap
- ResidentChunkDeltaBindingTest.java
- Core model: live chunk simulation offloading
- BandSummary
- InputSnapshotCodecTest
- net.minecraft.network.FriendlyByteBuf
- AGENTS.md
- pull_request_template.md
- Syncing order
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- CycleEnvelopeCodec
- dry_run
- net.minecraft.core.BlockPos
- assertthrows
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
- HandoverWireTest
- Delta sync
- .forSave
- LedgerBackedArbitrationTest
- Assignment
- optional
- Multi-client arbitration
- Player border handover
- Rejoin
- ManifestBuilder
- Disconnect
- Server configuration
- Entity handover
- ChestInventoryRestore.java
- VanillaDirectedSignalRuleTest
- BandFactsTest
- CoWorldPackets
- net.minecraft.world.entity.Entity
- ConsolidationAttemptLedgerTest
- Family
- .around
- ResidentChunkDeltaBindingTest
- CacheMetadata
- VanillaRepeaterComparatorRuleTest
- Attempt
- .loadOrCreate
- CacheDeclaration
- HandBackTrackerTest
- ScheduledTickCapture
- net.minecraft.world.level.block.state.BlockState
- CanonicalWriter
- .project
- net.minecraft.network.protocol.common.custom.CustomPacketPayload
- .write
- HistoryBoundary
- SyncIdentity
- env
- SyncAttempt
- ServerSyncCoordinator
- CacheEvictionFlow
- .preflight
- OwnershipLedger
- net.minecraft.world.level.ChunkPos
- .reason
- BorderBandCaptureDriver
- SyncAdmission
- .prepare
- OwnershipSessions
- Position
- RedstoneSetGraph
- CachePublisher
- CycleEnvelopeCodecTest
- ChunkDeltaReceiver
- Classified
- land
- SubServerLinkTest
- Snapshot adapter
- AdmittedDeltaTest
- InputReplayWindow
- ManifestEntry
- WorldBootstrapStagingTest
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
- ChunkSectionRestoreTest
- ClientSyncBridge
- CacheEvictionFlowTest
- VillagerBehaviorCapture
- SubServerLifecycle
- AdmittedDelta
- BlockEventCapture
- ConsolidationScopeProjectionTest
- .resolve
- org.junit.jupiter.api.Test
- HandoverCoordinator
- Hosted release App pilot proposal, not started
- SensingCapture
- net.minecraft.nbt.CompoundTag
- Boundary
- SyncFilePart
- CoWorld Handshake
- OneShotAccess
- AdapterManifestTest
- .field
- .committedBytes
- CacheUseIndex
- CompositeBehaviorMixin.java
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
- Owner
- PublishedLightGate
- ConsolidationSourcePlannerTest
- Revision
- .rejects
- CanonicalWriterTest
- VanillaPistonMoveRuleTest
- ReleaseAppTests
- .unsupported
- SubServerAgent
- RngCaptureTest
- Answer
- TokenBucketTest
- CacheDirectoryManager
- arrays
- SubServerTransport
- SnapshotEnvelopeBatch
- FieldAccessor
- .requireFullHeightmaps
- ClientSettings
- .bind
- HandshakeHandler
- .fail
- ModStateVetoEvidenceTest
- Reader
- PathCapture
- net.minecraft.world.level.chunk.LevelChunk
- DependencyRuleRegistry
- VanillaDustRuleTest
- FixedChunkCycleEnvelopeTest
- .stage
- ObservedStopProjectionTest
- State
- InputFrontierBindingTest
- CanonicalNbtTest
- InputWatermark
- OwnedChunkTickets
- .read
- net.minecraft.world.entity.LivingEntity
- OneShotFixture
- SimulationDistanceUpdateTest
- ConsolidationCornerReservationCompositionTest
- ExtraCapture
- Partitions
- VanillaBandFactsTest
- NavigationCapture
- Refusal
- InputScope
- VanillaObserverRearNotificationRuleTest
- WorldRootsTest
- ConsolidationReadinessTest
- .get
- SnapshotAdapter
- ChunkHashComparerTest
- Chunk
- CompletedCycles
- FakeChild
- Stage
- Raw
- InputApplierTest
- .stage
- Partition
- SyncCacheStatus
- CycleResendAdmissionTest
- SubServerProcess
- ChunkCatchUpSession
- SourceHandoverFenceTest
- PingMonitor
- History
- SetEntityLookTargetSometimesMixin.java
- VanillaObserverRuleTest
- ConsolidationCancellationWorkTest
- DeltaProducerTest
- .rejection
- SnapshotArmorStandRestore.java
- Chunk
- CoWorldLog
- .checkStandaloneData
- .planVerified
- .hash
- Future ideas
- Folder structure
- State
- CacheEvictionOrderTest
- UnknownRandomSource
- .project
- RemoteChunkApplierTest
- Phase
- Output
- Phase
- ResendHistoryTest
- NodeType
- java.io.DataOutput
- CachePinsTest
- CancelStatus
- Redstone
- testing.md

## God Nodes (most connected - your core abstractions)
1. `Position` - 215 edges
2. `TransferUnit` - 202 edges
3. `OwnershipLedger` - 142 edges
4. `Chunk` - 124 edges
5. `Boundary` - 123 edges
6. `ManifestEntry` - 119 edges
7. `CanonicalWriter` - 115 edges
8. `SyncManifest` - 112 edges
9. `History` - 98 edges
10. `SubServer` - 90 edges

## Surprising Connections (you probably didn't know these)
- `Common package` --references--> `CoWorldCommon`  [INFERRED]
  docs/folder-structure.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java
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

## Communities (393 total, 224 thin omitted)

### Community 0 - "ResidentBorderBandCaptureTest"
Cohesion: 0.10
Nodes (7): BandFactSource, PlannedFact, UnreadableFacts, ResidentBorderBandCapture, Request, ResidentBorderBandCaptureTest, BandFactSource

### Community 1 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.08
Nodes (18): AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetClosestHomeAsWalkTargetMixin, SetEntityLookTargetMixin (+10 more)

### Community 3 - "SyncAllowance"
Cohesion: 0.09
Nodes (3): SyncAllowance, CacheUseIndexTest, SyncAllowanceTest

### Community 5 - "with"
Cohesion: 0.06
Nodes (43): defaults, runs-on, steps, defaults, runs-on, steps, run, defaults (+35 more)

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

### Community 13 - "BandSummary"
Cohesion: 0.06
Nodes (23): BandSummary, AnswerKind, FLAG, LEVEL, UNKNOWN, Face, DOWN, EAST (+15 more)

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.17
Nodes (4): InputSnapshotCodec, Limits, ValueCodec, InputSnapshotCodecTest

### Community 15 - "net.minecraft.network.FriendlyByteBuf"
Cohesion: 0.04
Nodes (6): Hello, HandoverPackets, RedstonePackets, Band, HelloTest, Wire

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
Nodes (8): Candidate, Change, Header, Pending, Target, CycleEnvelopeCodec, Envelope, Limits

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "net.minecraft.core.BlockPos"
Cohesion: 0.08
Nodes (7): Fact, BandFactCanary, Declaration, Drift, ProbeGetter, VanillaBandFacts, VanillaBandFactsReadTest

### Community 23 - "assertthrows"
Cohesion: 0.03
Nodes (10): CoWorldDefaults, ProtocolVersion, SubServerLink, LinkException, SyncPackets, SyncAdmissionResult, ModSetIdentity, ExecutionRoot (+2 more)

### Community 24 - "Ownership handover"
Cohesion: 0.22
Nodes (9): Complete-state scope, Messages, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer (+1 more)

### Community 25 - "BrainCaptureTest"
Cohesion: 0.09
Nodes (6): Prepared, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "Offer"
Cohesion: 0.11
Nodes (7): Abort, Attempt, Boundary, Commit, FinalState, Offer, OwnershipLedgerTest

### Community 27 - "Decline"
Cohesion: 0.13
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 33 - "VanillaQuasiConnectivityRuleTest"
Cohesion: 0.13
Nodes (8): Face, DOWN, EAST, NORTH, SOUTH, UP, WEST, VanillaQuasiConnectivityRuleTest

### Community 35 - "CachePins"
Cohesion: 0.16
Nodes (3): CachePins, WriteQueue, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.15
Nodes (32): api(), bump_subject(), candidate_plan(), checked_jar(), command(), existing_release(), git(), history() (+24 more)

### Community 37 - "HandoverWireTest"
Cohesion: 0.11
Nodes (6): Abort, Boundary, Commit, Frontier, Stop, HandoverWireTest

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 39 - ".forSave"
Cohesion: 0.15
Nodes (3): WorldManifest, WorldManifestEntry, WorldManifestTest

### Community 40 - "LedgerBackedArbitrationTest"
Cohesion: 0.06
Nodes (21): ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner (+13 more)

### Community 41 - "Assignment"
Cohesion: 0.07
Nodes (14): CrossingPredictor, Assignment, OwnerLookup, Position, LedgerOwnerLookup, PlayerAuthorityTracker, StandbyChange, TickCompletion (+6 more)

### Community 42 - "optional"
Cohesion: 0.05
Nodes (3): CanonicalChunkHasher, Changed, ChunkCatchUp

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

### Community 50 - "ChestInventoryRestore.java"
Cohesion: 0.14
Nodes (4): ChestInventoryRestore, Level, ChestInventoryRestoreTest, Block entities: canonical data hygiene

### Community 51 - "VanillaDirectedSignalRuleTest"
Cohesion: 0.06
Nodes (4): CoWorldConfig, CoWorldConfigTest, Setting, VanillaDirectedSignalRuleTest

### Community 52 - "BandFactsTest"
Cohesion: 0.16
Nodes (4): BandFacts, BlockEntityShape, ProposedCell, BandFactsTest

### Community 53 - "CoWorldPackets"
Cohesion: 0.09
Nodes (10): CoWorldPackets, Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose (+2 more)

### Community 54 - "net.minecraft.world.entity.Entity"
Cohesion: 0.11
Nodes (4): BrainCapture, LiveMemories, EntityMemoryCapture, Binding

### Community 55 - "ConsolidationAttemptLedgerTest"
Cohesion: 0.21
Nodes (3): Suppressed, Reclaim, ConsolidationAttemptLedgerTest

### Community 56 - "Family"
Cohesion: 0.07
Nodes (16): Family, CONDUCTORS, DUST, MODS_NONLOCAL, PISTONS_MOVING_BLOCKS, QUASI_CONNECTIVITY, REPEATERS_COMPARATORS, SIGNAL (+8 more)

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.20
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "CacheMetadata"
Cohesion: 0.13
Nodes (3): CacheMetadata, Header, CacheMetadataTest

### Community 61 - "Attempt"
Cohesion: 0.22
Nodes (6): SourceHandoverFence, Attempt, Boundary, Cancellation, Entry, Frontier

### Community 63 - "CacheDeclaration"
Cohesion: 0.07
Nodes (28): CacheDeclaration, CacheCompatibilityValidator, Decision, Expectation, Reason, MATCH, NO_CACHE, OTHER_CACHE_FORMAT (+20 more)

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.09
Nodes (7): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest, `extra` chunk metadata

### Community 66 - "net.minecraft.world.level.block.state.BlockState"
Cohesion: 0.10
Nodes (4): BandTokens, LinkedHashMap<>, VanillaRuleRegistry, VanillaRuleRegistryTest

### Community 67 - "CanonicalWriter"
Cohesion: 0.06
Nodes (7): BlockCapture, CanonicalNbt, CanonicalWriter, CompoundFrame, Frame, ListFrame, BlockCaptureTest

### Community 69 - "net.minecraft.network.protocol.common.custom.CustomPacketPayload"
Cohesion: 0.17
Nodes (5): AbortApplied, FinalMarker, Installed, Ready, HandoverCoordinatorTest

### Community 70 - ".write"
Cohesion: 0.20
Nodes (6): ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 71 - "HistoryBoundary"
Cohesion: 0.13
Nodes (7): ConsolidationReadiness, HistoryBoundary, Observation, PreparedRoster, Receipt, ConsolidationReadinessCompositionTest, ConsolidationStopProposalTest

### Community 72 - "SyncIdentity"
Cohesion: 0.09
Nodes (14): ManifestValidator, Reason, INTACT, MISSING_FILE, NO_RECORD, OTHER_DIRECTORY, UNREADABLE, WRONG_LENGTH (+6 more)

### Community 73 - "env"
Cohesion: 0.13
Nodes (27): steps, steps, BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME (+19 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.10
Nodes (11): ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE, COMMITTING (+3 more)

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.11
Nodes (4): CoWorldServer, RedstoneRuleGate, ServerSyncCoordinator, Session

### Community 76 - "CacheEvictionFlow"
Cohesion: 0.11
Nodes (8): CacheEvictionFlow, Pass, Settlement, CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 77 - ".preflight"
Cohesion: 0.17
Nodes (8): NativePistonProposalAdapter, Proposal, ResidentPositionCoverage, Candidate, Proof, VanillaPistonMoveFootprint, Refused, Result

### Community 78 - "OwnershipLedger"
Cohesion: 0.09
Nodes (19): Cancellation, ConsolidationCancellationWork, OwnershipLedger, Chunk, Committed, ConsolidationHold, ConsolidationOccupancy, ConsolidationStopProposal (+11 more)

### Community 79 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.05
Nodes (21): SimulationDistanceUpdate, TransferUnit, Proposal, View, Phase, ACTIVE, COMPLETE, GRACE (+13 more)

### Community 80 - ".reason"
Cohesion: 0.14
Nodes (3): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest

### Community 81 - "BorderBandCaptureDriver"
Cohesion: 0.10
Nodes (10): BorderTopology, Band, DimensionStore, BorderBandCaptureDriver, BandCapture, BuildHeight, Outcome, Tracked (+2 more)

### Community 82 - "SyncAdmission"
Cohesion: 0.11
Nodes (9): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+1 more)

### Community 83 - ".prepare"
Cohesion: 0.07
Nodes (3): SubServerRuntime, Plan, SubServerRuntimeTest

### Community 84 - "OwnershipSessions"
Cohesion: 0.17
Nodes (5): Peer, HandoverPeers, OwnershipSessions, HandoverPeersTest, OwnershipSessionsTest

### Community 85 - "Position"
Cohesion: 0.06
Nodes (18): BandSteps, Bands, Position, UnsupportedDependency, Dependency, Node, VanillaConductorRule, Output (+10 more)

### Community 87 - "RedstoneSetGraph"
Cohesion: 0.13
Nodes (12): BorderBandIndex, Detection, Status, MISSING, STALE, UNSUPPORTED, WORLD_UNSUPPORTED, RedstoneSetGraph (+4 more)

### Community 88 - "CachePublisher"
Cohesion: 0.14
Nodes (3): CachePublisher, SimpleFileVisitor<>, CachePublisherTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.18
Nodes (9): RemoteChunkApplier, Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt (+1 more)

### Community 91 - "Classified"
Cohesion: 0.12
Nodes (15): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+7 more)

### Community 92 - "land"
Cohesion: 0.09
Nodes (26): needs, permissions, runs-on, timeout-minutes, concurrency, cancel-in-progress, group, if (+18 more)

### Community 93 - "SubServerLinkTest"
Cohesion: 0.11
Nodes (3): Hello, SubServerLinkTest, FlushRecorder

### Community 94 - "Snapshot adapter"
Cohesion: 0.06
Nodes (34): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Capture and restore, Encoding and restore, Entities and AI, Exact encoding (+26 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.10
Nodes (15): InputApplier, Outcome, APPLIED, RETIRED, TICK_NOT_ADVANCING, InputReplayWindow, CausePage, Offer (+7 more)

### Community 97 - "ManifestEntry"
Cohesion: 0.08
Nodes (5): ManifestEntry, RuntimeArtifact, SyncManifest, ManifestEntryTest, SyncManifestTest

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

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
Cohesion: 0.16
Nodes (3): CanonicalReader, Limits, CanonicalReaderTest

### Community 109 - "ResidentOutputCycleFactsTest"
Cohesion: 0.06
Nodes (12): ResidentChunkSourceDriver, Attempt, Baseline, CheckedUnchanged, Output, Pending, Sink, ResidentChunkSourceOutputStaging (+4 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 111 - "ChunkSectionRestoreTest"
Cohesion: 0.12
Nodes (5): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, ChunkSectionRestoreTest, HolderOwner<>

### Community 112 - "ClientSyncBridge"
Cohesion: 0.12
Nodes (6): ClientSyncBridge, Offer, Play, Retention, ClientSyncBridgeTest, Link

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 115 - "SubServerLifecycle"
Cohesion: 0.10
Nodes (6): SubServerLifecycle, LinkFactory, SubServerTpsMeter, Sample, SubServerLifecycleTest, java.io.InputStream

### Community 116 - "AdmittedDelta"
Cohesion: 0.12
Nodes (12): Outcome, APPLIED, FAILED, NOTHING_PENDING, RETIRED, AdmittedDelta, State, ACKNOWLEDGED (+4 more)

### Community 119 - "ConsolidationScopeProjectionTest"
Cohesion: 0.22
Nodes (4): Scope, ConsolidationScopeProjection, HeldMember, ConsolidationScopeProjectionTest

### Community 120 - ".resolve"
Cohesion: 0.10
Nodes (15): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+7 more)

### Community 121 - "org.junit.jupiter.api.Test"
Cohesion: 0.05
Nodes (8): Footprint, SubServerTpsMeterTest, CycleResendHistoryTest, NativeScheduledTickBoundaryTest, BandTokensTest, SyncAdmissionTest, NativePistonProposalAdapterTest, VanillaPistonMoveFootprintTest

### Community 122 - "HandoverCoordinator"
Cohesion: 0.14
Nodes (6): HandoverCoordinator, Inbound, Outbound, PendingAbort, StopEligibility, Unconfirmed

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.10
Nodes (4): EntityCapture, CreeperSwelling, Overlay, EntityCaptureTest

### Community 126 - "Boundary"
Cohesion: 0.08
Nodes (5): Boundary, Scope, ChunkCatchUpSessionTest, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 127 - "SyncFilePart"
Cohesion: 0.15
Nodes (3): SyncFilePart, ClientSyncReceiver, ClientSyncReceiverTest

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - "OneShotAccess"
Cohesion: 0.14
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 130 - "AdapterManifestTest"
Cohesion: 0.05
Nodes (9): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, Envelope, AdapterManifestTest (+1 more)

### Community 131 - ".field"
Cohesion: 0.11
Nodes (3): GoalCoverage, GoalField, GoalCoverageTest

### Community 132 - ".committedBytes"
Cohesion: 0.10
Nodes (6): SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsageTest

### Community 134 - "CacheUseIndex"
Cohesion: 0.09
Nodes (7): CacheEvictor, Result, CacheUseIndex, AtomicMove, SpaceProbe, State, CacheEvictorTest

### Community 135 - "CompositeBehaviorMixin.java"
Cohesion: 0.18
Nodes (3): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin

### Community 136 - "Border-only connection detection"
Cohesion: 0.08
Nodes (20): Query, CONDUCTOR, DIRECT_SIGNAL, SIGNAL, SUPPORT, VanillaDustRule, Band facts, Band state tokens in 26.3 (+12 more)

### Community 138 - ".register"
Cohesion: 0.19
Nodes (3): ClientNetworkBridge, SimulationDistanceSender, SimulationDistanceSenderTest

### Community 140 - "CoWorldCommon"
Cohesion: 0.14
Nodes (13): CoWorldCommon, Logging plan, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create), Levels, Logging, One logger per module, Rules, What goes at debug (+5 more)

### Community 141 - "net.minecraft.util.RandomSource"
Cohesion: 0.10
Nodes (4): NativeScheduledRandom, Access, Claim, NativeScheduledRandomMixin

### Community 144 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 145 - ".view"
Cohesion: 0.21
Nodes (3): ArbitrationRoundReservations, Round, ArbitrationRoundReservationsTest

### Community 147 - "Owner"
Cohesion: 0.17
Nodes (14): ConsolidationAttempts, CancelEvidence, CommitPlan, Endpoint, Group, Id, NativeCommit, Progress (+6 more)

### Community 149 - "PublishedLightGate"
Cohesion: 0.16
Nodes (4): PublishedLightGate, Access, Busy, NativeLightPublicationMixin

### Community 161 - "Revision"
Cohesion: 0.15
Nodes (13): ConsolidationReservations, Revision, ConsolidationSourcePlanner, Plan, BorderProposal, TopologyChangeDecision, Outcome, CLASSIFIED (+5 more)

### Community 163 - ".rejects"
Cohesion: 0.06
Nodes (7): FinalState, Offer, OwnerRef, CacheDeclarationTest, Check, CoWorldPacketsValidationTest, HandoverPacketsTest

### Community 165 - "VanillaPistonMoveRuleTest"
Cohesion: 0.14
Nodes (7): Move, Deferral, DeferralOutcome, DEFER, PROCEED, UNRESOLVED, VanillaPistonMoveRuleTest

### Community 166 - "ReleaseAppTests"
Cohesion: 0.15
Nodes (7): CheckedArtifact, Plan, stage_build(), stage_ref(), ReleaseAppTests, check(), invoke()

### Community 167 - ".unsupported"
Cohesion: 0.11
Nodes (6): WorldBootstrapStaging, AfterManifest, SaveGeneration, SimpleFileVisitor<>, WorldRoot, WorldRoots

### Community 182 - "Answer"
Cohesion: 0.12
Nodes (6): Answer, Flag, Unknown, BandSummaryCodec, BandFactSource, BandFactSource

### Community 201 - "CacheDirectoryManager"
Cohesion: 0.13
Nodes (3): CacheDirectoryManager, Pin, CacheDirectoryManagerTest

### Community 204 - "SubServerTransport"
Cohesion: 0.13
Nodes (3): SubServerTransport, SubServerTransportSocketTest, SubServerTransportTest

### Community 205 - "SnapshotEnvelopeBatch"
Cohesion: 0.09
Nodes (11): ResidentChunkBlockRestore, ResidentChunkMetadataRestore, MapRows, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata (+3 more)

### Community 206 - "FieldAccessor"
Cohesion: 0.06
Nodes (8): AdapterAccessor, FieldAccessor, MethodAccessor, Mismatch, MovementBehaviorCapture, Timing, AdapterAccessorTest, Fixture

### Community 207 - ".requireFullHeightmaps"
Cohesion: 0.24
Nodes (3): ChunkTerrainRestore, Staged, ChunkTerrainRestoreTest

### Community 208 - "ClientSettings"
Cohesion: 0.17
Nodes (3): ClientSettings, HelloSender, ClientSettingsTest

### Community 210 - "HandshakeHandler"
Cohesion: 0.06
Nodes (13): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber, Echo (+5 more)

### Community 211 - ".fail"
Cohesion: 0.09
Nodes (3): PublishedLightGateTest, BorderBandIndexTest, ResidentPositionCoverageTest

### Community 212 - "ModStateVetoEvidenceTest"
Cohesion: 0.26
Nodes (4): ModStateVetoEvidence, Applicability, Scope, ModStateVetoEvidenceTest

### Community 215 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.08
Nodes (19): ChunkSnapshotCapture, NativeScheduledTickBoundary, NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkSnapshotInstall, ExpectedBaseline (+11 more)

### Community 217 - "DependencyRuleRegistry"
Cohesion: 0.13
Nodes (13): DependencyRuleRegistry, Coverage, PARTIAL, UNBOUNDED, Kind, MOVEMENT, POTENTIAL_QC, SIGNAL (+5 more)

### Community 243 - ".stage"
Cohesion: 0.34
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 254 - "InputFrontierBindingTest"
Cohesion: 0.21
Nodes (5): InputFrontierBinding, Candidate, CompletedState, Decoded, InputFrontierBindingTest

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 288 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 289 - "InputScope"
Cohesion: 0.26
Nodes (4): InputDelivery, InputScope, InputSequencer, Action

### Community 304 - "SnapshotAdapter"
Cohesion: 0.13
Nodes (3): SnapshotCaptureGameTest, SnapshotAdapter, CoWorldLog

### Community 305 - "ChunkHashComparerTest"
Cohesion: 0.18
Nodes (10): ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP, Frontier (+2 more)

### Community 306 - "Chunk"
Cohesion: 0.14
Nodes (8): Boundary, Chunk, Summary, Request, Identity, ConsolidationReservationCompositionTest, BorderRuleFixtures, BandChangeTriggerTest

### Community 307 - "CompletedCycles"
Cohesion: 0.06
Nodes (22): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+14 more)

### Community 308 - "FakeChild"
Cohesion: 0.11
Nodes (3): FakeChild, Stdin, GatedStream

### Community 309 - "Stage"
Cohesion: 0.22
Nodes (9): Stage, ACTIVE, CLOSED, FAILED, HAND_BACK_SHUTDOWN, HANDOVER, NEGOTIATION, STARTUP_WITHOUT_OWNERSHIP (+1 more)

### Community 323 - "SubServerProcess"
Cohesion: 0.09
Nodes (9): SubServerLauncher, SubServerProcess, Launcher, Limits, Log, Waiter, SubServerLauncherTest, ChildMain (+1 more)

### Community 324 - "ChunkCatchUpSession"
Cohesion: 0.20
Nodes (5): ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 334 - "PingMonitor"
Cohesion: 0.12
Nodes (4): PingMonitor, HandBackRequest, SustainedPingCounter, SustainedPingCounterTest

### Community 335 - "History"
Cohesion: 0.07
Nodes (17): DeltaProducer, Produced, HeartbeatEmitter, Emitted, Frontier, History, InstalledScope, FixedChunkCycleEnvelope (+9 more)

### Community 340 - "ConsolidationCancellationWorkTest"
Cohesion: 0.29
Nodes (4): Disarmed, Resumed, ConsolidationCancellationWorkTest, Fixture

### Community 344 - ".rejection"
Cohesion: 0.24
Nodes (3): Rejection, RequiredClient, RequiredClientTest

### Community 348 - "SnapshotArmorStandRestore.java"
Cohesion: 0.18
Nodes (4): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row

### Community 349 - "Chunk"
Cohesion: 0.15
Nodes (8): ResendHistory, Chunk, CycleResendHistory, Batch, ResultBroadcaster, Plan, Subscriber, ResultBroadcasterTest

### Community 351 - "CoWorldLog"
Cohesion: 0.12
Nodes (4): CoWorldClientClient, CoWorldLog, CoWorldLogTest, Notes

### Community 356 - "Future ideas"
Cohesion: 0.50
Nodes (4): Cheat detection, Direct client-to-client connection, Future ideas, Half server

### Community 357 - "Folder structure"
Cohesion: 0.29
Nodes (6): Client package, Common package, Folder structure, Server ownership tests, Server package, Shared tests

### Community 358 - "State"
Cohesion: 0.40
Nodes (5): State, LAUNCHING, NEW, STARTED, STOPPED

### Community 362 - ".project"
Cohesion: 0.25
Nodes (3): StoppedReceipt, ObservedStopProjection, StopAttemptBinding

### Community 364 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, PREPARING, READY, STOP_REQUESTED, STOPPED

### Community 369 - "Output"
Cohesion: 0.50
Nodes (4): Output, ACROSS, NONE, UNMODELLED

### Community 370 - "Phase"
Cohesion: 0.25
Nodes (8): Phase, ARMED, CANCEL_PENDING, CANCELED, OPEN, REVOKED, STOPPED, SUPPRESSED

### Community 372 - "NodeType"
Cohesion: 0.67
Nodes (3): NodeType, BLOCK, VIRTUAL_QC

### Community 373 - "java.io.DataOutput"
Cohesion: 0.11
Nodes (5): CappedBytes, ValueCodec<Chunk>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

### Community 379 - "CancelStatus"
Cohesion: 0.40
Nodes (5): CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED, NEEDS_NATIVE

### Community 380 - "Redstone"
Cohesion: 0.50
Nodes (4): Purpose, Redstone, Topology changes and moving machines, Whole-set ownership

### Community 386 - "testing.md"
Cohesion: 0.33
Nodes (3): How a test looks, In-game tests, Testing

## Knowledge Gaps
- **189 isolated node(s):** `INTACT`, `NO_RECORD`, `UNREADABLE`, `OTHER_DIRECTORY`, `MISSING_FILE` (+184 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 1067 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **224 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `net.minecraft.network.FriendlyByteBuf`, `Offer`, `TopologyChangeDecisionTest`, `HandoverWireTest`, `LedgerBackedArbitrationTest`, `Assignment`, `optional`, `ConsolidationAttemptLedgerTest`, `Attempt`, `HandBackTrackerTest`, `net.minecraft.network.protocol.common.custom.CustomPacketPayload`, `HistoryBoundary`, `OwnershipLedger`, `Classified`, `Snapshot adapter`, `ConsolidationScopeProjectionTest`, `AdapterManifestTest`, `.view`, `arraylist`, `ConsolidationSourcePlannerTest`, `Revision`, `.rejects`, `VanillaPistonMoveRuleTest`, `arrays`, `SnapshotEnvelopeBatch`, `.bind`, `ModStateVetoEvidenceTest`, `net.minecraft.world.level.chunk.LevelChunk`, `ObservedStopProjectionTest`, `ConsolidationCornerReservationCompositionTest`, `ConsolidationReadinessTest`, `Chunk`, `SourceHandoverFenceTest`, `ConsolidationCancellationWorkTest`, `list`, `SnapshotArmorStandRestore.java`?**
  _High betweenness centrality (0.024) - this node is a cross-community bridge._
- **Are the 3 inferred relationships involving `Position` (e.g. with `.pack()` and `.unpack()`) actually correct?**
  _`Position` has 3 INFERRED edges - model-reasoned connections that need verification._
- **What connects `INTACT`, `NO_RECORD`, `UNREADABLE` to the rest of the system?**
  _189 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ResidentBorderBandCaptureTest` be split into smaller, more focused modules?**
  _Cohesion score 0.09730301427815971 - nodes in this community are weakly interconnected._
- **Why does `CacheDeclaration` connect `CacheDeclaration` to `Single implementation list`, `net.minecraft.network.FriendlyByteBuf`, `assertthrows`, `CoWorldPackets`, `CacheMetadata`, `ServerSyncCoordinator`, `ManifestEntry`, `ClientSyncBridge`, `.rejects`, `arrays`, `ClientSettings`, `HandshakeHandler`, `list`?**
  _High betweenness centrality (0.022) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **Should `org.spongepowered.asm.mixin.Mixin` be split into smaller, more focused modules?**
  _Cohesion score 0.07721518987341772 - nodes in this community are weakly interconnected._