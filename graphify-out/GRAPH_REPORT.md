# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 486 files · ~313,733 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 8474 nodes · 32686 edges · 381 communities (156 shown, 225 thin omitted)
- Extraction: 91% EXTRACTED · 9% INFERRED · 0% AMBIGUOUS · INFERRED: 3103 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `b81026aa`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- ResidentBorderBandCaptureTest
- HeartbeatEmitterTest
- coremodel.md
- CacheUseIndexTest
- HandoverPackets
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
- net.minecraft.network.FriendlyByteBuf
- AGENTS.md
- pull_request_template.md
- Syncing order
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- OneShotAccess
- dry_run
- Fact
- assertequals
- Ownership handover
- BrainCaptureTest
- Offer
- Accept
- CoWorld
- VanillaConductorRuleTest
- VanillaQuasiConnectivityRuleTest
- TopologyChangeDecisionTest
- CachePins
- release_app.py
- HandoverWireTest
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
- ClientSyncBridge
- BrainCaptureTest.java
- OwnershipLedger
- DependencyRuleRegistry
- .around
- ResidentChunkDeltaBindingTest
- .stage
- VanillaRepeaterComparatorRuleTest
- Attempt
- .loadOrCreate
- CacheCompatibilityValidatorTest
- HandBackTrackerTest
- ScheduledTickCapture
- ClientSyncReceiver
- org.spongepowered.asm.mixin.Mixin
- .project
- HandoverCoordinatorTest
- .reason
- ConsolidationHold
- CacheMetadata
- with
- SyncAttempt
- ServerSyncCoordinator
- CacheEvictionGuardTest
- .onInitializeServer
- BandSummary
- net.minecraft.nbt.ListTag
- .select
- Chunk
- .committedBytes
- .prepare
- ManifestValidatorTest
- Position
- OwnershipSessions
- RngCaptureTest
- CachePublisher
- CycleEnvelopeCodec
- ChunkDeltaReceiver
- ModStateVetoEvidenceTest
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
- ClientSyncBridgeTest
- CacheEvictionFlowTest
- net.minecraft.nbt.Tag
- SubServerLifecycle
- AdmittedDelta
- SnapshotEnvelopeBatch
- ConsolidationScopeProjectionTest
- .resolve
- CompositeBehaviorMixin.java
- HandoverCoordinator
- Hosted release App pilot proposal, not started
- SensingCapture.java
- net.minecraft.nbt.CompoundTag
- ClaimRoundsTest
- CanonicalWriter
- CoWorld Handshake
- CompletedCyclesTest
- AdapterManifestTest
- .field
- ManifestValidator.java
- SyncAllowance
- CanonicalWriterTest
- net.minecraft.network.protocol.common.custom.CustomPacketPayload
- RedstoneSetGraphTest
- ClientSettings
- FixedChunkCycleRetentionTest
- CoWorldCommon
- net.minecraft.core.BlockPos
- MultiBorderPreviewTest
- .of
- .band
- .startHandshake
- .writeValue
- PublishedLightGate
- ConsolidationSourcePlannerTest
- ResidentOutputCycleFactsTest
- .rejects
- org.junit.jupiter.api.Test
- VanillaPistonMoveRuleTest
- .view
- CoWorldPackets
- SubServerAgent
- CacheEvictionFlow
- ResidentPositionCoverage.java
- TokenBucketTest
- CacheDirectoryManager
- SubServerTransport
- ChestInventoryRestore.java
- AdapterAccessorTest
- SubServerLauncherTest
- Answer
- ChunkHashComparerTest
- SyncSendLedger
- .fail
- CacheMetadataTest
- .stage
- PathCapture
- SnapshotAdapter
- .unsupported
- VanillaDustRuleTest
- SimulationDistanceUpdateTest
- ConsolidationReadinessTest
- .poll
- .reserve
- InputFrontierBindingTest
- CanonicalNbtTest
- InputWatermark
- OwnedChunkTickets
- .read
- net.minecraft.world.entity.LivingEntity
- OneShotFixture
- DeltaProducerTest
- env
- ExtraCapture
- HandBackTrackerTest.java
- ManifestValidator
- NavigationCapture
- Refusal
- ChunkOwnershipTest
- Boundary
- SyncAdmission
- SyncIdentity
- check
- CycleResendHistory
- .configuringEitherModuleSetsTheSharedDebugSwitch
- Reason
- HistoryBoundary
- FakeChild
- Stage
- Face
- InputApplierTest
- ConsolidationCornerReservationCompositionTest
- Query
- SyncCacheStatus
- JoinOutcome
- SubServerProcess
- SnapshotEntityGraph
- HandshakeClientGameTest.java
- .replaceAtPausedTickTail
- VanillaObserverRuleTest
- land
- Technical Plan (Architecture)
- .rejection
- net.minecraft.world.level.block.state.BlockState
- ResultBroadcasterTest
- net.minecraft.world.level.ChunkPos
- VanillaObserverRearNotificationRuleTest
- HandshakeHandler
- net.minecraft.world.level.chunk.LevelChunk
- Future ideas
- .tick
- CanonicalReader
- CacheEvictionOrder
- Testing
- Handshake
- ChunkCatchUpSession
- Redstone

## God Nodes (most connected - your core abstractions)
1. `TransferUnit` - 216 edges
2. `Position` - 216 edges
3. `OwnershipLedger` - 148 edges
4. `Chunk` - 128 edges
5. `Boundary` - 126 edges
6. `ManifestEntry` - 119 edges
7. `CanonicalWriter` - 115 edges
8. `SyncManifest` - 112 edges
9. `History` - 98 edges
10. `SubServer` - 93 edges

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

## Communities (381 total, 225 thin omitted)

### Community 0 - "ResidentBorderBandCaptureTest"
Cohesion: 0.08
Nodes (9): BlockEntityShape, BandFactSource, UnreadableFacts, ResidentBorderBandCapture, Request, ResidentBorderBandCaptureTest, BandFactSource, BandFactSource (+1 more)

### Community 4 - "HandoverPackets"
Cohesion: 0.10
Nodes (3): HandoverPackets, Commit, OwnerRef

### Community 5 - "with"
Cohesion: 0.06
Nodes (52): defaults, runs-on, steps, defaults, env, runs-on, steps, timeout-minutes (+44 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.08
Nodes (5): BlockEntityCapture, PistonState, ChunkBlockEntityRestore, BlockEntityCaptureTest, ChunkBlockEntityRestoreTest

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
Cohesion: 0.09
Nodes (19): SlotState, ANDESITE, STONE, Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT (+11 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.25
Nodes (8): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Deferred ideas, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - "CacheUseIndex"
Cohesion: 0.15
Nodes (4): CacheUseIndex, AtomicMove, SpaceProbe, State

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.11
Nodes (8): InputSnapshotCodec, Limits, ValueCodec, ValueCodec<Chunk>, InputSnapshotCodecTest, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

### Community 15 - "net.minecraft.network.FriendlyByteBuf"
Cohesion: 0.06
Nodes (4): Hello, HelloTest, RedstonePacketsTest, Wire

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
Cohesion: 0.20
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

### Community 20 - "OneShotAccess"
Cohesion: 0.14
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Fact"
Cohesion: 0.05
Nodes (10): Fact, PlannedFact, BandFactCanary, Declaration, Drift, ProbeGetter, VanillaBandFacts, BandFactCanaryTest (+2 more)

### Community 23 - "assertequals"
Cohesion: 0.04
Nodes (8): SubServerLink, LinkException, SyncPackets, SyncAdmissionResult, SyncFilePart, ModSetIdentity, SimpleFileVisitor<>, ExecutionRoot

### Community 24 - "Ownership handover"
Cohesion: 0.22
Nodes (9): Complete-state scope, Messages, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer (+1 more)

### Community 25 - "BrainCaptureTest"
Cohesion: 0.09
Nodes (5): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "Offer"
Cohesion: 0.07
Nodes (13): Abort, Attempt, Commit, Fence, Offer, Phase, PREPARING, READY (+5 more)

### Community 27 - "Accept"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 33 - "VanillaQuasiConnectivityRuleTest"
Cohesion: 0.10
Nodes (8): Face, DOWN, EAST, NORTH, SOUTH, UP, WEST, VanillaQuasiConnectivityRuleTest

### Community 35 - "CachePins"
Cohesion: 0.14
Nodes (5): CachePins, WriteQueue, CacheEvictionOrderTest, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 39 - "WorldBootstrapStagingTest"
Cohesion: 0.08
Nodes (7): WorldBootstrapStaging, AfterManifest, SimpleFileVisitor<>, SaveGeneration, SimpleFileVisitor<>, WorldManifest, WorldBootstrapStagingTest

### Community 40 - "LedgerBackedArbitrationTest"
Cohesion: 0.06
Nodes (22): ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner (+14 more)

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

### Community 51 - "VanillaDirectedSignalRuleTest"
Cohesion: 0.06
Nodes (4): CoWorldConfig, CoWorldConfigTest, Setting, VanillaDirectedSignalRuleTest

### Community 53 - "ClientSyncBridge"
Cohesion: 0.16
Nodes (4): ClientSyncBridge, Offer, Play, Retention

### Community 54 - "BrainCaptureTest.java"
Cohesion: 0.08
Nodes (4): BrainCapture, LiveMemories, Prepared, MovementBehaviorCapture

### Community 55 - "OwnershipLedger"
Cohesion: 0.08
Nodes (20): ConsolidationAttempts, Suppressed, Cancellation, CommitPlan, Endpoint, Group, Id, NativeCommit (+12 more)

### Community 56 - "DependencyRuleRegistry"
Cohesion: 0.03
Nodes (44): BlockCapture, BlockSnapshotRestore, BandTokens, LinkedHashMap<>, DependencyRuleRegistry, Coverage, PARTIAL, UNBOUNDED (+36 more)

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.21
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - ".stage"
Cohesion: 0.17
Nodes (4): ChunkHeightmapRestore, Layer, BlockSnapshotRestoreTest, ChunkHeightmapRestoreTest

### Community 61 - "Attempt"
Cohesion: 0.06
Nodes (23): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+15 more)

### Community 63 - "CacheCompatibilityValidatorTest"
Cohesion: 0.14
Nodes (13): Decision, Reason, MATCH, NO_CACHE, OTHER_CACHE_FORMAT, OTHER_CONTENT, OTHER_COWORLD_VERSION, OTHER_HASH_FORMAT (+5 more)

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.09
Nodes (6): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 67 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.07
Nodes (20): AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetClosestHomeAsWalkTargetMixin, SetEntityLookTargetMixin (+12 more)

### Community 69 - "HandoverCoordinatorTest"
Cohesion: 0.21
Nodes (4): FinalMarker, Installed, Ready, HandoverCoordinatorTest

### Community 70 - ".reason"
Cohesion: 0.08
Nodes (8): ExecutionSnapshot, SelectedRoots, ExecutionSourceTest, Setup, Fixtures, ManifestBuilderTest, SyncAdmissionTest, Fixture

### Community 71 - "ConsolidationHold"
Cohesion: 0.12
Nodes (7): ConsolidationReservations, Chunk, Committed, ConsolidationHold, ConsolidationStopProposal, ReadinessBinding, BorderProposal

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.10
Nodes (12): Pin, ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE (+4 more)

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.15
Nodes (3): TokenBucket, ServerSyncCoordinator, Session

### Community 77 - ".onInitializeServer"
Cohesion: 0.16
Nodes (3): CoWorldServer, Rejection, RedstoneRuleGate

### Community 81 - "Chunk"
Cohesion: 0.04
Nodes (38): BorderBandIndex, Boundary, Chunk, Detection, Revision, Status, MISSING, RESOLVED (+30 more)

### Community 82 - ".committedBytes"
Cohesion: 0.13
Nodes (4): CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsageTest

### Community 85 - "Position"
Cohesion: 0.05
Nodes (30): BandSteps, Bands, Position, UnsupportedDependency, Dependency, VanillaConductorRule, Output, DIRECT (+22 more)

### Community 86 - "OwnershipSessions"
Cohesion: 0.15
Nodes (4): HandoverPeers, OwnershipSessions, HandoverPeersTest, OwnershipSessionsTest

### Community 87 - "RngCaptureTest"
Cohesion: 0.05
Nodes (10): RngCapture, Partition, Partitions, PartitionState, PositionRandom, State, RngCaptureTest, LegacyRandomSource (+2 more)

### Community 88 - "CachePublisher"
Cohesion: 0.15
Nodes (3): CachePublisher, SimpleFileVisitor<>, CachePublisherTest

### Community 89 - "CycleEnvelopeCodec"
Cohesion: 0.07
Nodes (6): CycleEnvelopeCodec, Limits, Reader, CycleEnvelopeCodecTest, Raw, CycleResendAdmissionTest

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
Cohesion: 0.05
Nodes (39): Level, Goal, Accessors and mixins, Block entities and pistons, Block entities: canonical data hygiene, Blocks restore staging, Boundary contract, Capture and restore (+31 more)

### Community 96 - "InputDelivery"
Cohesion: 0.09
Nodes (16): InputApplier, Outcome, APPLIED, RETIRED, TICK_NOT_ADVANCING, InputDelivery, InputReplayWindow, CausePage (+8 more)

### Community 97 - "ManifestEntry"
Cohesion: 0.06
Nodes (6): ManifestEntry, RuntimeArtifact, SyncManifest, ManifestEntryTest, SyncManifestTest, ServerSyncCoordinatorTest

### Community 98 - "History"
Cohesion: 0.03
Nodes (51): DeltaProducer, Produced, HeartbeatEmitter, Emitted, CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED (+43 more)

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
Cohesion: 0.14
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
Cohesion: 0.12
Nodes (10): ResidentChunkSourceDriver, Attempt, Baseline, CheckedUnchanged, Output, Pending, Sink, ResidentChunkSourceOutputStaging (+2 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 111 - "ChunkSectionRestoreTest"
Cohesion: 0.12
Nodes (5): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, ChunkSectionRestoreTest, HolderOwner<>

### Community 114 - "net.minecraft.nbt.Tag"
Cohesion: 0.11
Nodes (11): EntityMemoryCapture, Binding, VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION (+3 more)

### Community 115 - "SubServerLifecycle"
Cohesion: 0.12
Nodes (4): SubServerLifecycle, LinkFactory, SubServerLifecycleTest, java.io.InputStream

### Community 116 - "AdmittedDelta"
Cohesion: 0.10
Nodes (13): RemoteChunkApplier, Outcome, APPLIED, FAILED, NOTHING_PENDING, RETIRED, AdmittedDelta, State (+5 more)

### Community 117 - "SnapshotEnvelopeBatch"
Cohesion: 0.08
Nodes (10): BlockEventCapture, ResidentChunkBlockRestore, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow (+2 more)

### Community 119 - "ConsolidationScopeProjectionTest"
Cohesion: 0.22
Nodes (4): Scope, ConsolidationScopeProjection, HeldMember, ConsolidationScopeProjectionTest

### Community 120 - ".resolve"
Cohesion: 0.11
Nodes (13): EntityGroupMath, Component, Leash, Node, Position, Riding, Topology, EntityOwnershipTracker (+5 more)

### Community 121 - "CompositeBehaviorMixin.java"
Cohesion: 0.07
Nodes (5): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, PiglinAiMixin, SetEntityLookTargetSometimesMixin

### Community 122 - "HandoverCoordinator"
Cohesion: 0.15
Nodes (7): HandoverCoordinator, Inbound, Outbound, Peer, PendingAbort, StopEligibility, Unconfirmed

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.09
Nodes (4): EntityCapture, CreeperSwelling, Overlay, EntityCaptureTest

### Community 126 - "ClaimRoundsTest"
Cohesion: 0.19
Nodes (5): ClaimRounds, Facts, Seed, ClaimRoundsTest, FakeFacts

### Community 127 - "CanonicalWriter"
Cohesion: 0.06
Nodes (6): CanonicalNbt, CanonicalWriter, CompoundFrame, Frame, ListFrame, BlockCaptureTest

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 130 - "AdapterManifestTest"
Cohesion: 0.06
Nodes (8): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, Envelope, AdapterManifestTest

### Community 131 - ".field"
Cohesion: 0.08
Nodes (4): AdapterAccessor, GoalCoverage, GoalField, GoalCoverageTest

### Community 134 - "SyncAllowance"
Cohesion: 0.17
Nodes (4): CacheEvictor, Result, SyncAllowance, CacheEvictorTest

### Community 136 - "net.minecraft.network.protocol.common.custom.CustomPacketPayload"
Cohesion: 0.04
Nodes (12): HandoverRelay, Abort, AbortApplied, Boundary, Frontier, Stop, RedstonePackets, Band (+4 more)

### Community 138 - "ClientSettings"
Cohesion: 0.17
Nodes (3): ClientSettings, HelloSender, ClientSettingsTest

### Community 140 - "CoWorldCommon"
Cohesion: 0.09
Nodes (21): CoWorldClientClient, CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server ownership tests (+13 more)

### Community 141 - "net.minecraft.core.BlockPos"
Cohesion: 0.07
Nodes (8): NativeScheduledRandom, Access, Claim, NativeScheduledRandomMixin, LevelBlockEventMixin, LevelChunkSetBlockStateMixin, BandChangeTrigger, NativeScheduledRandomTest

### Community 144 - ".band"
Cohesion: 0.21
Nodes (8): AnswerKind, FLAG, LEVEL, UNKNOWN, Fact, Proposed, Shape, BandSummaryTest

### Community 145 - ".startHandshake"
Cohesion: 0.18
Nodes (3): ClientNetworkBridge, SubServerHandoverRelay, Link

### Community 149 - "PublishedLightGate"
Cohesion: 0.16
Nodes (4): PublishedLightGate, Access, Busy, NativeLightPublicationMixin

### Community 150 - "ConsolidationSourcePlannerTest"
Cohesion: 0.20
Nodes (8): ReservationStatus, ACTIVE, CANCELING, EXPIRED_PENDING_RETIREMENT, ConsolidationSourcePlanner, Plan, UnitSources, ConsolidationSourcePlannerTest

### Community 163 - ".rejects"
Cohesion: 0.07
Nodes (6): FinalState, Offer, CacheDeclarationTest, Check, CoWorldPacketsValidationTest, HandoverPacketsTest

### Community 164 - "org.junit.jupiter.api.Test"
Cohesion: 0.05
Nodes (6): ResendHistoryTest, CycleResendHistoryTest, FixedChunkCycleEnvelopeTest, ProtocolVersionTest, BandTokensTest, ChunkCatchUpSessionTest

### Community 165 - "VanillaPistonMoveRuleTest"
Cohesion: 0.08
Nodes (5): Footprint, Move, NativePistonProposalAdapterTest, VanillaPistonMoveFootprintTest, VanillaPistonMoveRuleTest

### Community 166 - ".view"
Cohesion: 0.21
Nodes (3): ArbitrationRoundReservations, Round, ArbitrationRoundReservationsTest

### Community 181 - "CacheEvictionFlow"
Cohesion: 0.16
Nodes (6): CacheEvictionFlow, Pass, Settlement, CacheEvictionGuard, Candidate, Keys

### Community 182 - "ResidentPositionCoverage.java"
Cohesion: 0.13
Nodes (7): NativePistonProposalAdapter, Proposal, ResidentPositionCoverage, Proof, VanillaPistonMoveFootprint, Refused, Result

### Community 204 - "SubServerTransport"
Cohesion: 0.21
Nodes (3): SubServerTransport, SubServerTransportSocketTest, SubServerTransportTest

### Community 206 - "AdapterAccessorTest"
Cohesion: 0.11
Nodes (4): MethodAccessor, Mismatch, AdapterAccessorTest, Fixture

### Community 207 - "SubServerLauncherTest"
Cohesion: 0.17
Nodes (4): SubServerLauncher, Launcher, SubServerLauncherTest, ChildMain

### Community 208 - "Answer"
Cohesion: 0.21
Nodes (5): Answer, Flag, Unknown, BandSummaryCodec, BandSummaryCodecTest

### Community 209 - "ChunkHashComparerTest"
Cohesion: 0.11
Nodes (12): CanonicalChunkHasher, ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP (+4 more)

### Community 210 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 211 - ".fail"
Cohesion: 0.09
Nodes (4): Candidate, PublishedLightGateTest, BorderBandIndexTest, ResidentPositionCoverageTest

### Community 213 - ".stage"
Cohesion: 0.22
Nodes (4): ChunkTerrainRestore, Staged, ChunkTerrainRestoreTest, `extra` chunk metadata

### Community 215 - "SnapshotAdapter"
Cohesion: 0.12
Nodes (3): SnapshotCaptureGameTest, SnapshotAdapter, CoWorldLog

### Community 254 - "InputFrontierBindingTest"
Cohesion: 0.18
Nodes (5): InputFrontierBinding, Candidate, CompletedState, Decoded, InputFrontierBindingTest

### Community 256 - "InputWatermark"
Cohesion: 0.14
Nodes (5): InputScope, InputSequencer, Action, InputWatermark, OutsideInputsTest

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 280 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 283 - "HandBackTrackerTest.java"
Cohesion: 0.23
Nodes (6): Phase, ACTIVE, COMPLETE, GRACE, RECOVERY, RETURNING

### Community 288 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 291 - "Boundary"
Cohesion: 0.08
Nodes (5): Boundary, Scope, RemoteChunkApplierTest, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 294 - "SyncAdmission"
Cohesion: 0.08
Nodes (8): ExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 300 - "SyncIdentity"
Cohesion: 0.05
Nodes (11): CoWorldLog, CoWorldDefaults, ResidentChunkDeltaInstall, CacheDeclaration, ProtocolVersion, Hello, SyncFailure, SyncIdentity (+3 more)

### Community 302 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 304 - "CycleResendHistory"
Cohesion: 0.21
Nodes (3): ResendHistory, CycleResendHistory, Batch

### Community 306 - "Reason"
Cohesion: 0.29
Nodes (7): Reason, INTACT, MISSING_FILE, NO_RECORD, OTHER_DIRECTORY, UNREADABLE, WRONG_LENGTH

### Community 307 - "HistoryBoundary"
Cohesion: 0.13
Nodes (8): ConsolidationReadiness, HistoryBoundary, Observation, PreparedRoster, Receipt, Fixture, ConsolidationReadinessCompositionTest, ConsolidationStopProposalTest

### Community 309 - "Stage"
Cohesion: 0.22
Nodes (9): Stage, ACTIVE, CLOSED, FAILED, HAND_BACK_SHUTDOWN, HANDOVER, NEGOTIATION, STARTUP_WITHOUT_OWNERSHIP (+1 more)

### Community 310 - "Face"
Cohesion: 0.29
Nodes (7): Face, DOWN, EAST, NORTH, SOUTH, UP, WEST

### Community 312 - "ConsolidationCornerReservationCompositionTest"
Cohesion: 0.15
Nodes (10): MemberView, TopologyChangeDecision, Outcome, CLASSIFIED, INCOMPLETE_SAMPLE, RESERVED, STALE_SAMPLE, UNRESOLVED_TOPOLOGY (+2 more)

### Community 313 - "Query"
Cohesion: 0.40
Nodes (5): Query, CONDUCTOR, DIRECT_SIGNAL, SIGNAL, SUPPORT

### Community 321 - "JoinOutcome"
Cohesion: 0.50
Nodes (4): JoinOutcome, BOUND, NOT_LIVE, NOT_PAIRED

### Community 323 - "SubServerProcess"
Cohesion: 0.09
Nodes (12): SubServerProcess, Limits, Log, State, LAUNCHING, NEW, STARTED, STOPPED (+4 more)

### Community 325 - "SnapshotEntityGraph"
Cohesion: 0.11
Nodes (6): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row, SnapshotArmorStandRestoreTest, SnapshotEntityGraphTest

### Community 336 - ".replaceAtPausedTickTail"
Cohesion: 0.20
Nodes (3): ResidentChunkMetadataRestore, MapRows, ResidentChunkMetadataRestoreTest

### Community 340 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 341 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 345 - "net.minecraft.world.level.block.state.BlockState"
Cohesion: 0.05
Nodes (6): BandFacts, Query, CONDUCTOR, DIRECT_SIGNAL, SIGNAL, SUPPORT

### Community 349 - "ResultBroadcasterTest"
Cohesion: 0.50
Nodes (3): ResultBroadcaster, Subscriber, ResultBroadcasterTest

### Community 351 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.04
Nodes (23): Group, Ownership, TransferUnit, Proposal, CancelEvidence, Disarmed, Resumed, Reclaim (+15 more)

### Community 353 - "HandshakeHandler"
Cohesion: 0.05
Nodes (13): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingMonitor, HandBackRequest (+5 more)

### Community 355 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.07
Nodes (15): ChunkSnapshotCapture, NativeScheduledTickBoundary, NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkSourceTrack, Started (+7 more)

### Community 356 - "Future ideas"
Cohesion: 0.50
Nodes (4): Cheat detection, Direct client-to-client connection, Future ideas, Half server

### Community 358 - ".tick"
Cohesion: 0.23
Nodes (3): SubServerTpsMeter, Sample, SubServerTpsMeterTest

### Community 362 - "CacheEvictionOrder"
Cohesion: 0.29
Nodes (3): CacheEvictionOrder, Ranked, UseReader

### Community 363 - "Testing"
Cohesion: 0.67
Nodes (3): How a test looks, In-game tests, Testing

### Community 369 - "Handshake"
Cohesion: 0.22
Nodes (9): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Required client (+1 more)

### Community 375 - "ChunkCatchUpSession"
Cohesion: 0.15
Nodes (5): ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 379 - "Redstone"
Cohesion: 0.40
Nodes (5): Claim rounds over the topology, Purpose, Redstone, Topology changes and moving machines, Whole-set ownership

## Knowledge Gaps
- **192 isolated node(s):** `BOUND`, `NOT_PAIRED`, `NOT_LIVE`, `INTACT`, `NO_RECORD` (+187 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 1088 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **225 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `HandoverPackets`, `Offer`, `TopologyChangeDecisionTest`, `HandoverWireTest`, `LedgerBackedArbitrationTest`, `Assignment`, `OwnershipLedger`, `Attempt`, `HandBackTrackerTest`, `HandoverCoordinatorTest`, `ConsolidationHold`, `Chunk`, `Position`, `ModStateVetoEvidenceTest`, `Snapshot adapter`, `History`, `Limits`, `SnapshotEnvelopeBatch`, `ConsolidationScopeProjectionTest`, `ClaimRoundsTest`, `AdapterManifestTest`, `net.minecraft.network.protocol.common.custom.CustomPacketPayload`, `ConsolidationSourcePlannerTest`, `.rejects`, `VanillaPistonMoveRuleTest`, `.view`, `ConsolidationReadinessTest`, `HandBackTrackerTest.java`, `ChunkOwnershipTest`, `SyncIdentity`, `HistoryBoundary`, `ConsolidationCornerReservationCompositionTest`, `SnapshotEntityGraph`, `net.minecraft.world.level.chunk.LevelChunk`?**
  _High betweenness centrality (0.026) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `BOUND`, `NOT_PAIRED`, `NOT_LIVE` to the rest of the system?**
  _192 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ResidentBorderBandCaptureTest` be split into smaller, more focused modules?**
  _Cohesion score 0.07885763000852515 - nodes in this community are weakly interconnected._
- **Why does `Position` connect `Position` to `ResidentBorderBandCaptureTest`, `Fact`, `VanillaConductorRuleTest`, `VanillaQuasiConnectivityRuleTest`, `TopologyChangeDecisionTest`, `LedgerBackedArbitrationTest`, `VanillaDirectedSignalRuleTest`, `BandFactsTest`, `DependencyRuleRegistry`, `VanillaRepeaterComparatorRuleTest`, `Chunk`, `VanillaNeighborNotificationRuleTest`, `net.minecraft.core.BlockPos`, `MultiBorderPreviewTest`, `VanillaPistonMoveRuleTest`, `ResidentPositionCoverage.java`, `Answer`, `.fail`, `VanillaDustRuleTest`, `ConsolidationCornerReservationCompositionTest`, `VanillaObserverRuleTest`, `net.minecraft.world.level.block.state.BlockState`, `net.minecraft.world.level.ChunkPos`, `VanillaObserverRearNotificationRuleTest`?**
  _High betweenness centrality (0.019) - this node is a cross-community bridge._
- **Are the 3 inferred relationships involving `Position` (e.g. with `.pack()` and `.unpack()`) actually correct?**
  _`Position` has 3 INFERRED edges - model-reasoned connections that need verification._
- **Should `HandoverPackets` be split into smaller, more focused modules?**
  _Cohesion score 0.1021021021021021 - nodes in this community are weakly interconnected._