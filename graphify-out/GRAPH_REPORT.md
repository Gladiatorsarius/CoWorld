# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 405 files · ~268,072 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 7310 nodes · 28131 edges · 340 communities (143 shown, 197 thin omitted)
- Extraction: 91% EXTRACTED · 9% INFERRED · 0% AMBIGUOUS · INFERRED: 2654 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `cb9410cc`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- ResidentBorderBandCaptureTest
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- coremodel.md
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
- HelloTest
- AGENTS.md
- pull_request_template.md
- Syncing order
- .prepare
- Decline
- dry_run
- Border-only connection detection
- .unsupported
- Ownership handover
- BrainCaptureTest
- Offer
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
- net.minecraft.world.level.ChunkPos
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
- SyncFilePart
- net.minecraft.nbt.Tag
- Raw
- .committedBytes
- .around
- ResidentChunkDeltaBindingTest
- net.minecraft.util.RandomSource
- OwnershipLedger
- Attempt
- .loadOrCreate
- CycleEnvelopeCodec
- HandBackTrackerTest.java
- ScheduledTickCapture
- History
- ConsolidationCornerReservationCompositionTest
- .project
- HandoverCoordinatorTest
- .write
- ResidentOutputCycleFactsTest
- CacheDeclarationTest
- env
- SyncAttempt
- ServerSyncCoordinator
- CacheEvictionGuardTest
- net.minecraft.nbt.CompoundTag
- SyncSendLedger
- .reason
- InputWatermark
- ResidentOutputCycleFactsTest.java
- .prepare
- SyncAllowance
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
- InputDelivery
- SyncManifest
- CompletedCycles
- CoWorld release App rollout
- BackgroundSyncQueueTest
- net.minecraft.network.FriendlyByteBuf
- ResidentChunkLightBoundary.java
- SyncIdentity
- plan
- stage
- Limits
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
- GoalCoverage.java
- HandoverCoordinator
- Hosted release App pilot proposal, not started
- SensingCapture
- VanillaObserverRearNotificationRuleTest
- net.minecraft.core.BlockPos
- CanonicalWriter
- CoWorld Handshake
- ServerSyncCoordinator.java
- AdapterManifestTest
- .field
- .writeValue
- CycleResendAdmissionTest
- Chunk
- .rejects
- RedstoneSetGraphTest
- ClientSettings
- FixedChunkCycleRetentionTest
- org.spongepowered.asm.mixin.Mixin
- SubServerLink
- MultiBorderPreviewTest
- SubServerLifecycle
- org.junit.jupiter.params.ParameterizedTest
- OneShotAccess
- .replaceAtPausedTickTail
- PublishedLightGate
- ConsolidationSourcePlannerTest
- CycleEnvelopeCodecTest
- path
- ChunkHashComparerTest.java
- VanillaPistonMoveRuleTest
- SnapshotEntityGraphTest
- .requireSamePlainMetadata
- SubServerAgent
- java.nio.file.SecureDirectoryStream
- Revision
- WorldRootsTest
- TokenBucketTest
- Chunk
- SubServerTransport
- ReleaseAppTests
- FieldAccessor
- OneShotFixture
- SetEntityLookTargetSometimesMixin.java
- CompletedCyclesTest
- CompositeBehaviorMixin.java
- .fail
- .checkStandaloneData
- net.minecraft.nbt.ListTag
- PathCapture
- CoWorldLog
- VanillaDustRuleTest
- Partitions
- CachePins
- UnknownRandomSource
- ConsolidationCornerReservationCompositionTest.java
- ResidentChunkSourceOutputStagingTest
- CanonicalNbtTest
- State
- OwnedChunkTickets
- .read
- net.minecraft.world.entity.LivingEntity
- BandFactCanary.java
- Owner
- ObservedStopProjectionTest
- NavigationCapture
- ExtraCaptureTest
- InputScope
- .stage
- RngCaptureTest
- .requireConsistent
- NativePistonProposalAdapterTest
- Footprint
- ConsolidationStopProposalTest
- .get
- .tick
- State
- SourceHandoverFenceTest
- StopAttemptBindingTest.java
- Stage
- .project
- CanonicalReader
- CycleResendHistory
- ExecutionSource
- testing.md
- State
- Phase
- SubServerProcessTest
- .receiveHello
- PositionRandom
- CancelStatus
- Reader
- Fact
- VanillaObserverRuleTest

## God Nodes (most connected - your core abstractions)
1. `TransferUnit` - 202 edges
2. `Position` - 186 edges
3. `OwnershipLedger` - 136 edges
4. `CanonicalWriter` - 113 edges
5. `SyncManifest` - 104 edges
6. `Chunk` - 99 edges
7. `Boundary` - 96 edges
8. `ManifestEntry` - 88 edges
9. `History` - 79 edges
10. `SubServer` - 79 edges

## Surprising Connections (you probably didn't know these)
- `Exchange` --references--> `CoWorldPackets`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- ``subTickCount`` --references--> `TransferUnit`  [INFERRED]
  docs/adapter.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/types/TransferUnit.java
- `Dust status in 26.3` --references--> `VanillaDustRule`  [INFERRED]
  docs/redstone.md → CoWorld/src/main/java/gladiatorsarius/coworld/server/redstone/VanillaDustRule.java
- `Logging plan` --references--> `CoWorldCommon`  [INFERRED]
  docs/adapter.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java
- `Common package` --references--> `CoWorldCommon`  [INFERRED]
  docs/folder-structure.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java

## Import Cycles
- None detected.

## Communities (340 total, 197 thin omitted)

### Community 0 - "ResidentBorderBandCaptureTest"
Cohesion: 0.13
Nodes (5): BandFactSource, UnreadableFacts, ResidentBorderBandCapture, Request, ResidentBorderBandCaptureTest

### Community 1 - "net.minecraft.world.entity.ai.behavior.BehaviorControl"
Cohesion: 0.11
Nodes (5): AcquirePoiMixin, SetClosestHomeAsWalkTargetMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 4 - "LedgerBackedArbitrationTest"
Cohesion: 0.17
Nodes (4): LedgerBackedArbitration, MemberSample, Sample, LedgerBackedArbitrationTest

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.10
Nodes (5): BlockEntityCapture, PistonState, ChunkBlockEntityRestore, BlockEntityCaptureTest, ChunkBlockEntityRestoreTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "FixedChunkCycleFactsTest"
Cohesion: 0.10
Nodes (8): FixedChunkCycleFacts, Result, ScopeState, CHANGING, FIXED_ACTIVE, PAUSED, Facts, FixedChunkCycleFactsTest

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
Cohesion: 0.08
Nodes (5): CacheUseIndex, AtomicMove, SpaceProbe, State, CacheUseIndexTest

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.11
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

### Community 19 - ".prepare"
Cohesion: 0.11
Nodes (4): CompositeBehaviorCapture, OneShotCapture, TimedBehaviorCapture, Slot

### Community 20 - "Decline"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Border-only connection detection"
Cohesion: 0.15
Nodes (13): Band facts, Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Conductor status in 26.3, Dependency-rule requirements, Dust status in 26.3, Minimum detector validation cases (+5 more)

### Community 23 - ".unsupported"
Cohesion: 0.13
Nodes (5): WorldBootstrapStaging, AfterManifest, SaveGeneration, SimpleFileVisitor<>, WorldRoots

### Community 24 - "Ownership handover"
Cohesion: 0.22
Nodes (9): Complete-state scope, Messages, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer (+1 more)

### Community 25 - "BrainCaptureTest"
Cohesion: 0.10
Nodes (5): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "Offer"
Cohesion: 0.09
Nodes (13): Abort, Attempt, Boundary, Commit, FinalState, Offer, Phase, PREPARING (+5 more)

### Community 27 - "PingProber"
Cohesion: 0.07
Nodes (13): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber, Echo (+5 more)

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 36 - "release_app.py"
Cohesion: 0.15
Nodes (32): api(), bump_subject(), candidate_plan(), checked_jar(), command(), existing_release(), git(), history() (+24 more)

### Community 37 - "net.minecraft.network.protocol.common.custom.CustomPacketPayload"
Cohesion: 0.08
Nodes (7): Abort, AbortApplied, Boundary, Commit, Frontier, Stop, HandoverWireTest

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 40 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.07
Nodes (22): SnapshotEntityGraph, Member, Row, TransferUnit, ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN (+14 more)

### Community 41 - "Assignment"
Cohesion: 0.08
Nodes (13): CrossingPredictor, Assignment, OwnerLookup, Position, LedgerOwnerLookup, PlayerAuthorityTracker, StandbyChange, TickCompletion (+5 more)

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

### Community 50 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.05
Nodes (22): ChunkSnapshotCapture, NativeScheduledTickBoundary, NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkSnapshotInstall, ExpectedBaseline (+14 more)

### Community 53 - "SyncFilePart"
Cohesion: 0.06
Nodes (10): SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart, SyncAdmission, Phase, ABORTED, ADMITTED (+2 more)

### Community 54 - "net.minecraft.nbt.Tag"
Cohesion: 0.10
Nodes (6): BrainCapture, LiveMemories, Prepared, EntityMemoryCapture, Binding, MovementBehaviorCapture

### Community 56 - ".committedBytes"
Cohesion: 0.13
Nodes (4): CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsageTest

### Community 57 - ".around"
Cohesion: 0.16
Nodes (3): TpsGuard, TpsGuardTest, ActiveCacheAreaTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.19
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "net.minecraft.util.RandomSource"
Cohesion: 0.09
Nodes (5): NativeScheduledRandom, Access, Claim, NativeScheduledRandomMixin, NativeScheduledRandomTest

### Community 60 - "OwnershipLedger"
Cohesion: 0.08
Nodes (21): Cancellation, ConsolidationCancellationWork, OwnershipLedger, Chunk, Committed, ConsolidationHold, ConsolidationOccupancy, HELD (+13 more)

### Community 61 - "Attempt"
Cohesion: 0.22
Nodes (6): SourceHandoverFence, Attempt, Boundary, Cancellation, Entry, Frontier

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
Cohesion: 0.08
Nodes (15): Boundary, Frontier, History, InstalledScope, ConsolidationReadiness, HistoryBoundary, Observation, PreparedRoster (+7 more)

### Community 69 - "HandoverCoordinatorTest"
Cohesion: 0.21
Nodes (4): FinalMarker, Installed, Ready, HandoverCoordinatorTest

### Community 70 - ".write"
Cohesion: 0.19
Nodes (6): ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 72 - "CacheDeclarationTest"
Cohesion: 0.07
Nodes (22): CacheDeclaration, CacheDeclarationTest, Compatibility and cache validity, 9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create), Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging (+14 more)

### Community 73 - "env"
Cohesion: 0.13
Nodes (27): steps, steps, BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME (+19 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.11
Nodes (10): SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE, COMMITTING, RETIRED, Transport (+2 more)

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.07
Nodes (24): CoWorldClientClient, CoWorldCommon, CoWorldServer, ServerSyncCoordinator, Session, Logging plan, Client package, Common package (+16 more)

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.17
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 77 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.09
Nodes (4): EntityCapture, CreeperSwelling, Overlay, EntityCaptureTest

### Community 79 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 80 - ".reason"
Cohesion: 0.16
Nodes (3): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest

### Community 81 - "InputWatermark"
Cohesion: 0.15
Nodes (4): InputSnapshotCodec, Decoded, InputWatermark, OutsideInputsTest

### Community 82 - "ResidentOutputCycleFactsTest.java"
Cohesion: 0.12
Nodes (10): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+2 more)

### Community 83 - ".prepare"
Cohesion: 0.07
Nodes (3): SubServerRuntime, Plan, SubServerRuntimeTest

### Community 85 - "Position"
Cohesion: 0.06
Nodes (24): Bands, Position, UnsupportedDependency, Dependency, Node, Rule, VanillaConductorRule, Output (+16 more)

### Community 86 - "org.junit.jupiter.api.Test"
Cohesion: 0.07
Nodes (4): CycleResendHistoryTest, CanonicalWriterTest, SyncAdmissionTest, VanillaPistonMoveFootprintTest

### Community 87 - ".view"
Cohesion: 0.23
Nodes (3): ArbitrationRoundReservations, Round, ArbitrationRoundReservationsTest

### Community 88 - "CachePublisher"
Cohesion: 0.14
Nodes (3): CachePublisher, SimpleFileVisitor<>, CachePublisherTest

### Community 89 - "Boundary"
Cohesion: 0.07
Nodes (5): Boundary, Scope, ChunkCatchUpSessionTest, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.19
Nodes (10): AdmittedDelta, ChunkCatchUp, Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending (+2 more)

### Community 91 - "Classified"
Cohesion: 0.12
Nodes (15): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+7 more)

### Community 92 - "land"
Cohesion: 0.09
Nodes (26): needs, permissions, runs-on, timeout-minutes, concurrency, cancel-in-progress, group, if (+18 more)

### Community 93 - "SubServerLinkTest"
Cohesion: 0.08
Nodes (3): SubServerTransportTest, SubServerLinkTest, FlushRecorder

### Community 94 - "Snapshot adapter"
Cohesion: 0.07
Nodes (27): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Encoding and restore, Entities and AI, `extra.block_events`, Fail-closed rules (+19 more)

### Community 96 - "InputDelivery"
Cohesion: 0.15
Nodes (11): InputDelivery, InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY (+3 more)

### Community 97 - "SyncManifest"
Cohesion: 0.09
Nodes (5): ManifestEntry, RuntimeArtifact, SyncManifest, ManifestEntryTest, SyncManifestTest

### Community 98 - "CompletedCycles"
Cohesion: 0.07
Nodes (18): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+10 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 103 - "net.minecraft.network.FriendlyByteBuf"
Cohesion: 0.08
Nodes (3): CoWorldPackets, HandoverPackets, OwnerRef

### Community 104 - "ResidentChunkLightBoundary.java"
Cohesion: 0.10
Nodes (8): ChunkLightRestore, Layer, ResidentChunkLightBoundary, Access, View, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 105 - "SyncIdentity"
Cohesion: 0.14
Nodes (8): CacheEvictionOrder, Ranked, UseReader, SyncIdentity, ModStateVetoEvidence, Applicability, Scope, ModStateVetoEvidenceTest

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

### Community 112 - "ClientSyncBridge"
Cohesion: 0.13
Nodes (6): ClientNetworkBridge, ClientSyncBridge, Play, Retention, ClientSyncBridgeTest, Link

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 115 - "SubServerLifecycleTest"
Cohesion: 0.09
Nodes (4): FakeChild, Stdin, SubServerLifecycleTest, java.io.InputStream

### Community 117 - "SnapshotEnvelopeBatch"
Cohesion: 0.06
Nodes (11): BlockEventCapture, ChestInventoryRestore, ResidentChunkBlockRestore, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata (+3 more)

### Community 119 - "ConsolidationScopeProjectionTest"
Cohesion: 0.22
Nodes (4): Scope, ConsolidationScopeProjection, HeldMember, ConsolidationScopeProjectionTest

### Community 120 - ".resolve"
Cohesion: 0.09
Nodes (15): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+7 more)

### Community 122 - "HandoverCoordinator"
Cohesion: 0.15
Nodes (7): HandoverCoordinator, Inbound, Outbound, Peer, PendingAbort, StopEligibility, Unconfirmed

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 126 - "net.minecraft.core.BlockPos"
Cohesion: 0.08
Nodes (7): BandFactCanary, Declaration, Drift, ProbeGetter, VanillaBandFacts, BandFactCanaryTest, VanillaBandFactsReadTest

### Community 127 - "CanonicalWriter"
Cohesion: 0.06
Nodes (8): BlockCapture, CanonicalNbt, CanonicalWriter, CompoundFrame, Frame, ListFrame, ExtraCapture, BlockCaptureTest

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - "ServerSyncCoordinator.java"
Cohesion: 0.10
Nodes (4): CoWorldDefaults, ProtocolVersion, Hello, CoWorldLog

### Community 130 - "AdapterManifestTest"
Cohesion: 0.05
Nodes (9): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, SnapshotAdapter, Envelope (+1 more)

### Community 131 - ".field"
Cohesion: 0.09
Nodes (3): GoalCoverage, GoalField, GoalCoverageTest

### Community 135 - "Chunk"
Cohesion: 0.10
Nodes (15): BorderBandIndex, Boundary, Chunk, Detection, Status, MISSING, STALE, UNSUPPORTED (+7 more)

### Community 136 - ".rejects"
Cohesion: 0.06
Nodes (6): FinalState, Offer, Check, CoWorldPacketsValidationTest, HandoverPacketsTest, SyncWireTest

### Community 138 - "ClientSettings"
Cohesion: 0.17
Nodes (3): ClientSettings, HelloSender, ClientSettingsTest

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.20
Nodes (3): FixedChunkCycleRetention, Result, FixedChunkCycleRetentionTest

### Community 140 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.11
Nodes (11): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetHiddenStateMixin, SetWalkTargetFromBlockMemoryMixin (+3 more)

### Community 143 - "SubServerLifecycle"
Cohesion: 0.09
Nodes (9): SubServerLauncher, SubServerLifecycle, LinkFactory, SubServerProcess, Launcher, Log, Waiter, SubServerLauncherTest (+1 more)

### Community 144 - "org.junit.jupiter.params.ParameterizedTest"
Cohesion: 0.14
Nodes (3): CoWorldConfig, CoWorldConfigTest, Setting

### Community 145 - "OneShotAccess"
Cohesion: 0.14
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 147 - ".replaceAtPausedTickTail"
Cohesion: 0.11
Nodes (7): ChunkTerrainRestore, Staged, ResidentChunkMetadataRestore, MapRows, ChunkTerrainRestoreTest, ResidentChunkMetadataRestoreTest, `extra` chunk metadata

### Community 149 - "PublishedLightGate"
Cohesion: 0.16
Nodes (4): PublishedLightGate, Access, Busy, NativeLightPublicationMixin

### Community 163 - "path"
Cohesion: 0.08
Nodes (4): SimpleFileVisitor<>, ExecutionRoot, SimpleFileVisitor<>, ServerSyncCoordinatorTest

### Community 164 - "ChunkHashComparerTest.java"
Cohesion: 0.10
Nodes (13): CanonicalChunkHasher, ResidentChunkDeltaInstall, ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT (+5 more)

### Community 165 - "VanillaPistonMoveRuleTest"
Cohesion: 0.15
Nodes (7): Move, Deferral, DeferralOutcome, DEFER, PROCEED, UNRESOLVED, VanillaPistonMoveRuleTest

### Community 181 - "java.nio.file.SecureDirectoryStream"
Cohesion: 0.19
Nodes (4): CacheEvictionFlow, Pass, Settlement, CacheEvictionInventory

### Community 182 - "Revision"
Cohesion: 0.15
Nodes (13): ConsolidationReservations, Revision, ConsolidationSourcePlanner, Plan, BorderProposal, TopologyChangeDecision, Outcome, CLASSIFIED (+5 more)

### Community 203 - "Chunk"
Cohesion: 0.21
Nodes (6): Chunk, InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest, ValueCodec<Chunk>

### Community 205 - "ReleaseAppTests"
Cohesion: 0.15
Nodes (7): CheckedArtifact, Plan, stage_build(), stage_ref(), ReleaseAppTests, check(), invoke()

### Community 206 - "FieldAccessor"
Cohesion: 0.08
Nodes (7): AdapterAccessor, FieldAccessor, MethodAccessor, Mismatch, Timing, AdapterAccessorTest, Fixture

### Community 210 - "CompositeBehaviorMixin.java"
Cohesion: 0.15
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 211 - ".fail"
Cohesion: 0.10
Nodes (3): PublishedLightGateTest, BorderBandIndexTest, ResidentPositionCoverageTest

### Community 213 - "net.minecraft.nbt.ListTag"
Cohesion: 0.10
Nodes (8): ChunkHeightmapRestore, Layer, ChunkSectionRestore, ResidentChunkBiomeRestore, Change, ChunkHeightmapRestoreTest, ChunkSectionRestoreTest, HolderOwner<>

### Community 215 - "CoWorldLog"
Cohesion: 0.10
Nodes (9): CoWorldLog, CoWorldLogTest, Capture and restore, Exact encoding, Narrow native routing, Partition model, `random` compound, Tests (+1 more)

### Community 239 - "Partitions"
Cohesion: 0.19
Nodes (3): Partition, Partitions, PartitionState

### Community 243 - "CachePins"
Cohesion: 0.14
Nodes (6): CachePins, Pin, ExecutionFileInspection, Details, CacheEvictionOrderTest, CachePinsTest

### Community 251 - "ConsolidationCornerReservationCompositionTest.java"
Cohesion: 0.13
Nodes (15): RESOLVED, DependencyRuleRegistry, Coverage, PARTIAL, UNBOUNDED, Identity, Kind, MOVEMENT (+7 more)

### Community 256 - "State"
Cohesion: 0.33
Nodes (6): State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 278 - "BandFactCanary.java"
Cohesion: 0.08
Nodes (7): Face, DOWN, EAST, NORTH, SOUTH, UP, WEST

### Community 279 - "Owner"
Cohesion: 0.08
Nodes (22): ConsolidationAttempts, CancelEvidence, Disarmed, Resumed, Suppressed, CommitPlan, Endpoint, Group (+14 more)

### Community 284 - "InputScope"
Cohesion: 0.25
Nodes (3): InputScope, InputSequencer, Action

### Community 286 - ".stage"
Cohesion: 0.27
Nodes (6): Level, BlockSnapshotRestoreTest, Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks

### Community 300 - "Footprint"
Cohesion: 0.14
Nodes (9): NativePistonProposalAdapter, Proposal, ResidentPositionCoverage, Candidate, Proof, VanillaPistonMoveFootprint, Footprint, Refused (+1 more)

### Community 305 - ".tick"
Cohesion: 0.23
Nodes (3): SubServerTpsMeter, Sample, SubServerTpsMeterTest

### Community 309 - "Stage"
Cohesion: 0.22
Nodes (9): Stage, ACTIVE, CLOSED, FAILED, HAND_BACK_SHUTDOWN, HANDOVER, NEGOTIATION, STARTUP_WITHOUT_OWNERSHIP (+1 more)

### Community 310 - ".project"
Cohesion: 0.25
Nodes (3): StoppedReceipt, ObservedStopProjection, StopAttemptBinding

### Community 313 - "ExecutionSource"
Cohesion: 0.12
Nodes (4): ExecutionSource, FrozenExecutionSource, PartSource, SyncFailure

### Community 321 - "State"
Cohesion: 0.40
Nodes (5): State, LAUNCHING, NEW, STARTED, STOPPED

### Community 322 - "Phase"
Cohesion: 0.25
Nodes (8): Phase, ARMED, CANCEL_PENDING, CANCELED, OPEN, REVOKED, STOPPED, SUPPRESSED

### Community 323 - "SubServerProcessTest"
Cohesion: 0.17
Nodes (3): Limits, SubServerProcessTest, GatedStream

### Community 334 - "CancelStatus"
Cohesion: 0.40
Nodes (5): CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED, NEEDS_NATIVE

### Community 336 - "Fact"
Cohesion: 0.08
Nodes (17): BandFacts, Answer, Flag, Unknown, BlockEntityShape, Fact, ProposedCell, Query (+9 more)

## Knowledge Gaps
- **139 isolated node(s):** `NEGOTIATION`, `SYNC_REVALIDATION`, `STARTUP_WITHOUT_OWNERSHIP`, `HANDOVER`, `ACTIVE` (+134 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 941 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **197 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `uuid`, `LedgerBackedArbitrationTest`, `Offer`, `TopologyChangeDecisionTest`, `net.minecraft.network.protocol.common.custom.CustomPacketPayload`, `Assignment`, `net.minecraft.world.level.chunk.LevelChunk`, `OwnershipLedger`, `Attempt`, `HandBackTrackerTest.java`, `History`, `ConsolidationCornerReservationCompositionTest`, `HandoverCoordinatorTest`, `.view`, `Classified`, `Snapshot adapter`, `net.minecraft.network.FriendlyByteBuf`, `SyncIdentity`, `SnapshotEnvelopeBatch`, `ConsolidationScopeProjectionTest`, `AdapterManifestTest`, `.rejects`, `ConsolidationSourcePlannerTest`, `VanillaPistonMoveRuleTest`, `SnapshotEntityGraphTest`, `Revision`, `.checkStandaloneData`, `list`, `ConsolidationCornerReservationCompositionTest.java`, `Owner`, `ObservedStopProjectionTest`, `ConsolidationStopProposalTest`, `SourceHandoverFenceTest`, `StopAttemptBindingTest.java`?**
  _High betweenness centrality (0.038) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `NEGOTIATION`, `SYNC_REVALIDATION`, `STARTUP_WITHOUT_OWNERSHIP` to the rest of the system?**
  _139 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ResidentBorderBandCaptureTest` be split into smaller, more focused modules?**
  _Cohesion score 0.13142857142857142 - nodes in this community are weakly interconnected._
- **Why does `Position` connect `Position` to `ResidentBorderBandCaptureTest`, `LedgerBackedArbitrationTest`, `VanillaConductorRuleTest`, `VanillaQuasiConnectivityRuleTest`, `TopologyChangeDecisionTest`, `VanillaDirectedSignalRuleTest`, `OwnershipLedger`, `History`, `ConsolidationCornerReservationCompositionTest`, `ResidentBorderBandCaptureTest.java`, `org.junit.jupiter.api.Test`, `BandFactsTest`, `VanillaObserverRearNotificationRuleTest`, `net.minecraft.core.BlockPos`, `Chunk`, `RedstoneSetGraphTest`, `MultiBorderPreviewTest`, `ConsolidationSourcePlannerTest`, `VanillaPistonMoveRuleTest`, `.fail`, `list`, `VanillaDustRuleTest`, `ConsolidationCornerReservationCompositionTest.java`, `BandFactCanary.java`, `Footprint`, `.summary`, `Fact`, `VanillaObserverRuleTest`?**
  _High betweenness centrality (0.025) - this node is a cross-community bridge._
- **Should `net.minecraft.world.entity.ai.behavior.BehaviorControl` be split into smaller, more focused modules?**
  _Cohesion score 0.1111111111111111 - nodes in this community are weakly interconnected._
- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `ServerSyncCoordinator`, `.replaceAtPausedTickTail`, `CoWorldLog`, `.stage`?**
  _High betweenness centrality (0.023) - this node is a cross-community bridge._