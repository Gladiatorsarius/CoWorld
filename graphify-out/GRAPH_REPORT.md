# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 416 files · ~277,222 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 7535 nodes · 28996 edges · 331 communities (140 shown, 191 thin omitted)
- Extraction: 91% EXTRACTED · 9% INFERRED · 0% AMBIGUOUS · INFERRED: 2726 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `d2627785`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- ResidentBorderBandCaptureTest
- org.spongepowered.asm.mixin.Mixin
- coremodel.md
- net.minecraft.network.FriendlyByteBuf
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
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- Decline
- dry_run
- Border-only connection detection
- path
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
- net.minecraft.core.BlockPos
- VanillaDirectedSignalRuleTest
- .revisionId
- CoWorldPackets
- BrainCapture
- SubServerLink
- Family
- .around
- ResidentChunkDeltaBindingTest
- .dispatch
- VanillaRepeaterComparatorRuleTest
- Attempt
- .loadOrCreate
- list
- HandBackTrackerTest.java
- ScheduledTickCapture.java
- HistoryBoundary
- .end
- .project
- HandoverCoordinatorTest
- .reason
- ResidentChunkSourceDriver
- CacheDeclarationTest
- with
- SyncAttempt
- ServerSyncCoordinator
- CacheEvictionGuardTest
- Frontier
- ResidentOutputCycleFactsTest
- SyncSendLedger
- .select
- InputWatermark
- .committedBytes
- .prepare
- SyncAllowance
- Position
- org.junit.jupiter.api.Test
- .view
- CachePublisher
- Boundary
- ChunkDeltaReceiver
- Classified
- release.yml
- SubServerLinkTest
- Snapshot adapter
- AdmittedDeltaTest
- InputReplayWindow
- .rejects
- History
- CoWorld release App rollout
- BackgroundSyncQueueTest
- VanillaNeighborNotificationRuleTest
- .refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished
- SyncIdentity
- plan
- stage
- .rootCompound
- Refusal
- Bugs
- FixedChunkCycleEnvelopeTest
- ClientSyncBridge
- CacheEvictionFlowTest
- VillagerBehaviorCapture
- SubServerLifecycleTest
- BandFactsTest
- BlockEventCapture
- ConsolidationScopeProjectionTest
- .resolve
- SnapshotEnvelopeBatch
- HandoverCoordinator
- Hosted release App pilot proposal, not started
- SensingCapture
- net.minecraft.nbt.CompoundTag
- Fact
- CanonicalWriter
- CoWorld Handshake
- .unsupported
- AdapterManifestTest
- .get
- .writeValue
- CompletedCyclesTest
- .stage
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
- CanonicalReader
- PublishedLightGate
- ConsolidationSourcePlannerTest
- CycleEnvelopeCodecTest
- WorldBootstrapStaging
- ChunkHashComparerTest.java
- VanillaPistonMoveRuleTest
- SnapshotEntityGraphTest
- CompoundFrame
- SubServerAgent
- java.nio.file.SecureDirectoryStream
- Boundary
- WorldRootsTest
- TokenBucketTest
- InputFrontierBindingTest
- SubServerTransport
- ConsolidationCornerReservationCompositionTest
- FieldAccessor
- OneShotFixture
- .requireSamePlainMetadata
- Goal
- CompositeBehaviorMixin.java
- .fail
- GatedStream
- net.minecraft.nbt.ListTag
- PathCapture
- ClientSyncBridge.java
- net.minecraft.core.Direction
- VanillaDustRuleTest
- State
- InputScope
- net.minecraft.util.RandomSource
- net.minecraft.world.level.ChunkPos
- env
- CanonicalNbtTest
- check
- OwnedChunkTickets
- .read
- net.minecraft.world.entity.LivingEntity
- ChildMain
- OwnershipLedger
- ResidentChunkLightBoundary.java
- land
- RngCaptureTest
- VanillaObserverRearNotificationRuleTest
- ResidentPositionCoverage.java
- SyncFilePart
- ConsolidationCornerReservationCompositionTest.java
- SubServerLifecycle
- .nextPart
- SubServerProcess
- Partition
- .registry
- net.minecraft.world.level.block.state.BlockState
- NativePistonProposalAdapterTest
- SnapshotEntityGraph
- .stage
- AdmittedDelta
- State

## God Nodes (most connected - your core abstractions)
1. `Position` - 204 edges
2. `TransferUnit` - 202 edges
3. `OwnershipLedger` - 136 edges
4. `CanonicalWriter` - 113 edges
5. `SyncManifest` - 104 edges
6. `Boundary` - 101 edges
7. `Chunk` - 100 edges
8. `ManifestEntry` - 93 edges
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

## Communities (331 total, 191 thin omitted)

### Community 0 - "ResidentBorderBandCaptureTest"
Cohesion: 0.10
Nodes (7): BlockEntityShape, BandFactSource, UnreadableFacts, ResidentBorderBandCapture, Request, ResidentBorderBandCaptureTest, BandFactSource

### Community 1 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.05
Nodes (22): OneShotAccess, AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithDoorMixin, InteractWithMixin, OneShotStateMixin (+14 more)

### Community 2 - "coremodel.md"
Cohesion: 0.33
Nodes (3): How a test looks, Testing, CoWorld

### Community 4 - "net.minecraft.network.FriendlyByteBuf"
Cohesion: 0.10
Nodes (3): HandoverPackets, Commit, OwnerRef

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.09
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
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - "CacheUseIndex"
Cohesion: 0.16
Nodes (4): CacheUseIndex, AtomicMove, SpaceProbe, State

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.14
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
Cohesion: 0.21
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

### Community 20 - "Decline"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Border-only connection detection"
Cohesion: 0.11
Nodes (18): Band facts, Band state tokens in 26.3, Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Conductor status in 26.3, Dependency-rule requirements, Dust status in 26.3 (+10 more)

### Community 23 - "path"
Cohesion: 0.09
Nodes (3): CoWorldDefaults, SimpleFileVisitor<>, SimpleFileVisitor<>

### Community 24 - "Ownership handover"
Cohesion: 0.22
Nodes (9): Complete-state scope, Messages, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer (+1 more)

### Community 25 - "BrainCaptureTest"
Cohesion: 0.10
Nodes (5): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "Offer"
Cohesion: 0.07
Nodes (18): Attempt, Boundary, Commit, FinalState, Offer, Phase, PREPARING, READY (+10 more)

### Community 27 - "PingProber"
Cohesion: 0.07
Nodes (11): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber, Echo (+3 more)

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 34 - "TopologyChangeDecisionTest"
Cohesion: 0.16
Nodes (8): Outcome, CLASSIFIED, INCOMPLETE_SAMPLE, RESERVED, STALE_SAMPLE, UNRESOLVED_TOPOLOGY, Result, TopologyChangeDecisionTest

### Community 35 - "SyncAttemptTest"
Cohesion: 0.13
Nodes (5): CachePins, WriteQueue, CacheEvictionOrderTest, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 37 - "net.minecraft.network.protocol.common.custom.CustomPacketPayload"
Cohesion: 0.06
Nodes (10): Abort, AbortApplied, Boundary, FinalState, Frontier, Offer, Stop, Check (+2 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 40 - "LedgerBackedArbitrationTest"
Cohesion: 0.07
Nodes (20): ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner (+12 more)

### Community 41 - "Assignment"
Cohesion: 0.08
Nodes (13): CrossingPredictor, Assignment, OwnerLookup, Position, LedgerOwnerLookup, PlayerAuthorityTracker, StandbyChange, TickCompletion (+5 more)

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

### Community 50 - "net.minecraft.core.BlockPos"
Cohesion: 0.06
Nodes (18): ChunkSnapshotCapture, NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkBlockRestore, ResidentChunkDeltaInstall, ResidentChunkSnapshotInstall (+10 more)

### Community 51 - "VanillaDirectedSignalRuleTest"
Cohesion: 0.07
Nodes (4): CoWorldConfig, CoWorldConfigTest, Setting, VanillaDirectedSignalRuleTest

### Community 54 - "BrainCapture"
Cohesion: 0.09
Nodes (6): BrainCapture, LiveMemories, Prepared, EntityMemoryCapture, Binding, MovementBehaviorCapture

### Community 55 - "SubServerLink"
Cohesion: 0.07
Nodes (6): SubServerLink, LinkException, ValueCodec<Chunk>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

### Community 56 - "Family"
Cohesion: 0.11
Nodes (10): Family, CONDUCTORS, DUST, MODS_NONLOCAL, PISTONS_MOVING_BLOCKS, QUASI_CONNECTIVITY, REPEATERS_COMPARATORS, SIGNAL (+2 more)

### Community 57 - ".around"
Cohesion: 0.16
Nodes (3): TpsGuard, TpsGuardTest, ActiveCacheAreaTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.19
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - ".dispatch"
Cohesion: 0.06
Nodes (12): NativeScheduledRandom, Access, Claim, NativeScheduledTickBoundary, NativeScheduledRandomMixin, NativeScheduledTickBoundaryTest, Capture and restore, Exact encoding (+4 more)

### Community 61 - "Attempt"
Cohesion: 0.06
Nodes (23): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+15 more)

### Community 64 - "HandBackTrackerTest.java"
Cohesion: 0.13
Nodes (8): HandBackTracker, Phase, ACTIVE, COMPLETE, GRACE, RECOVERY, RETURNING, HandBackTrackerTest

### Community 65 - "ScheduledTickCapture.java"
Cohesion: 0.08
Nodes (6): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 66 - "HistoryBoundary"
Cohesion: 0.11
Nodes (8): ConsolidationReadiness, HistoryBoundary, Observation, PreparedRoster, Receipt, ConsolidationReadinessCompositionTest, ConsolidationReadinessTest, ConsolidationStopProposalTest

### Community 67 - ".end"
Cohesion: 0.09
Nodes (4): BlockCapture, ExtraCapture, BlockCaptureTest, ExtraCaptureTest

### Community 69 - "HandoverCoordinatorTest"
Cohesion: 0.21
Nodes (4): FinalMarker, Installed, Ready, HandoverCoordinatorTest

### Community 70 - ".reason"
Cohesion: 0.09
Nodes (8): ExecutionSnapshot, SelectedRoots, ExecutionSourceTest, Setup, Fixtures, ManifestBuilderTest, SyncAdmissionTest, Fixture

### Community 71 - "ResidentChunkSourceDriver"
Cohesion: 0.11
Nodes (11): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+3 more)

### Community 72 - "CacheDeclarationTest"
Cohesion: 0.09
Nodes (13): CacheDeclaration, CacheDeclarationTest, Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema (+5 more)

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.12
Nodes (10): Pin, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE, COMMITTING, RETIRED (+2 more)

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.17
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 77 - "Frontier"
Cohesion: 0.16
Nodes (6): Disarmed, Resumed, Suppressed, Frontier, ConsolidationAttemptLedgerTest, ConsolidationCancellationWorkTest

### Community 79 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 82 - ".committedBytes"
Cohesion: 0.13
Nodes (4): CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsageTest

### Community 84 - "SyncAllowance"
Cohesion: 0.09
Nodes (3): SyncAllowance, CacheUseIndexTest, SyncAllowanceTest

### Community 85 - "Position"
Cohesion: 0.05
Nodes (28): BandSteps, Bands, Position, UnsupportedDependency, Dependency, Node, Rule, VanillaConductorRule (+20 more)

### Community 86 - "org.junit.jupiter.api.Test"
Cohesion: 0.06
Nodes (5): SubServerTpsMeterTest, CycleResendHistoryTest, CanonicalWriterTest, BandTokensTest, ChunkCatchUpSessionTest

### Community 87 - ".view"
Cohesion: 0.18
Nodes (3): ArbitrationRoundReservations, Round, ArbitrationRoundReservationsTest

### Community 88 - "CachePublisher"
Cohesion: 0.15
Nodes (3): CachePublisher, SimpleFileVisitor<>, CachePublisherTest

### Community 89 - "Boundary"
Cohesion: 0.11
Nodes (4): Boundary, Scope, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.29
Nodes (8): Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt, Stalled

### Community 91 - "Classified"
Cohesion: 0.12
Nodes (15): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+7 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "SubServerLinkTest"
Cohesion: 0.11
Nodes (3): Hello, SubServerLinkTest, FlushRecorder

### Community 94 - "Snapshot adapter"
Cohesion: 0.06
Nodes (30): NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS, NOT_RESIDENT, WRONG_THREAD, Block entities and pistons, Blocks restore staging (+22 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.15
Nodes (10): InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY, RETIRED (+2 more)

### Community 97 - ".rejects"
Cohesion: 0.07
Nodes (6): ManifestEntry, RuntimeArtifact, SyncManifest, ManifestEntryTest, SyncManifestTest, SyncWireTest

### Community 98 - "History"
Cohesion: 0.05
Nodes (36): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+28 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 104 - ".refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished"
Cohesion: 0.18
Nodes (5): ChunkLightRestore, Layer, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 105 - "SyncIdentity"
Cohesion: 0.14
Nodes (8): CacheEvictionOrder, Ranked, UseReader, SyncIdentity, ModStateVetoEvidence, Applicability, Scope, ModStateVetoEvidenceTest

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - ".rootCompound"
Cohesion: 0.15
Nodes (3): CanonicalNbt, Limits, CanonicalReaderTest

### Community 109 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 112 - "ClientSyncBridge"
Cohesion: 0.10
Nodes (8): ClientNetworkBridge, ClientSyncBridge, Play, Retention, ExecutionFileInspection, Details, ClientSyncBridgeTest, Link

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 115 - "SubServerLifecycleTest"
Cohesion: 0.10
Nodes (4): FakeChild, Stdin, SubServerLifecycleTest, java.io.InputStream

### Community 119 - "ConsolidationScopeProjectionTest"
Cohesion: 0.22
Nodes (4): Scope, ConsolidationScopeProjection, HeldMember, ConsolidationScopeProjectionTest

### Community 120 - ".resolve"
Cohesion: 0.06
Nodes (13): EntityGroupMath, Component, Leash, Node, Position, Riding, MethodAccessor, Mismatch (+5 more)

### Community 121 - "SnapshotEnvelopeBatch"
Cohesion: 0.11
Nodes (11): ResidentChunkMetadataRestore, MapRows, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow (+3 more)

### Community 122 - "HandoverCoordinator"
Cohesion: 0.15
Nodes (7): HandoverCoordinator, Inbound, Outbound, Peer, PendingAbort, StopEligibility, Unconfirmed

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.06
Nodes (8): EntityCapture, CreeperSwelling, Overlay, NavigationCapture, Field, SnapshotArmorStandRestore, EntityCaptureTest, SnapshotArmorStandRestoreTest

### Community 126 - "Fact"
Cohesion: 0.04
Nodes (22): Answer, Flag, Unknown, Face, DOWN, EAST, NORTH, SOUTH (+14 more)

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 130 - "AdapterManifestTest"
Cohesion: 0.05
Nodes (8): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, Envelope, AdapterManifestTest

### Community 131 - ".get"
Cohesion: 0.08
Nodes (5): AdapterAccessor, GoalCoverage, GoalField, Timing, GoalCoverageTest

### Community 135 - ".stage"
Cohesion: 0.14
Nodes (6): ChunkHeightmapRestore, Layer, ChunkTerrainRestore, Staged, ChunkHeightmapRestoreTest, ChunkTerrainRestoreTest

### Community 136 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 138 - "ClientSettings"
Cohesion: 0.17
Nodes (3): ClientSettings, HelloSender, ClientSettingsTest

### Community 140 - "CoWorldServer"
Cohesion: 0.08
Nodes (22): CoWorldClientClient, CoWorldCommon, CoWorldServer, Logging plan, Client package, Common package, Folder structure, Notes (+14 more)

### Community 149 - "PublishedLightGate"
Cohesion: 0.16
Nodes (4): PublishedLightGate, Access, Busy, NativeLightPublicationMixin

### Community 161 - "CycleEnvelopeCodecTest"
Cohesion: 0.06
Nodes (8): CycleEnvelopeCodec, Limits, Reader, CycleResendHistory, Batch, CycleEnvelopeCodecTest, Raw, CycleResendAdmissionTest

### Community 163 - "WorldBootstrapStaging"
Cohesion: 0.13
Nodes (6): WorldBootstrapStaging, AfterManifest, SaveGeneration, SimpleFileVisitor<>, WorldManifest, WorldRoots

### Community 164 - "ChunkHashComparerTest.java"
Cohesion: 0.11
Nodes (12): CanonicalChunkHasher, ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP (+4 more)

### Community 165 - "VanillaPistonMoveRuleTest"
Cohesion: 0.10
Nodes (9): Footprint, Move, Deferral, DeferralOutcome, DEFER, PROCEED, UNRESOLVED, VanillaPistonMoveFootprintTest (+1 more)

### Community 167 - "CompoundFrame"
Cohesion: 0.21
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 181 - "java.nio.file.SecureDirectoryStream"
Cohesion: 0.19
Nodes (4): CacheEvictionFlow, Pass, Settlement, CacheEvictionInventory

### Community 182 - "Boundary"
Cohesion: 0.09
Nodes (23): ConsolidationReservations, BorderBandIndex, Boundary, Chunk, Detection, Revision, Status, MISSING (+15 more)

### Community 203 - "InputFrontierBindingTest"
Cohesion: 0.27
Nodes (4): InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest

### Community 204 - "SubServerTransport"
Cohesion: 0.14
Nodes (3): SubServerTransport, SubServerTransportSocketTest, SubServerTransportTest

### Community 206 - "FieldAccessor"
Cohesion: 0.12
Nodes (4): FieldAccessor, ChestInventoryRestore, Level, Block entities: canonical data hygiene

### Community 207 - "OneShotFixture"
Cohesion: 0.07
Nodes (3): DoorInteraction, OneShotCapture, OneShotFixture

### Community 209 - "Goal"
Cohesion: 0.29
Nodes (6): Goal, Accessors and mixins, Entities and AI, Goal-class coverage, Persisted vs transient, V1 mob coverage

### Community 210 - "CompositeBehaviorMixin.java"
Cohesion: 0.11
Nodes (6): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 213 - "net.minecraft.nbt.ListTag"
Cohesion: 0.10
Nodes (5): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, ChunkSectionRestoreTest, HolderOwner<>

### Community 215 - "ClientSyncBridge.java"
Cohesion: 0.06
Nodes (6): CoWorldLog, SnapshotAdapter, ProtocolVersion, CoWorldLog, CoWorldLogTest, Verified native shape

### Community 217 - "net.minecraft.core.Direction"
Cohesion: 0.05
Nodes (7): BandFacts, Query, CONDUCTOR, DIRECT_SIGNAL, SIGNAL, SUPPORT, PARTIAL

### Community 239 - "State"
Cohesion: 0.14
Nodes (3): PartitionState, State, ChunkSnapshotCaptureTest

### Community 243 - "InputScope"
Cohesion: 0.23
Nodes (4): InputDelivery, InputScope, InputSequencer, Action

### Community 251 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.07
Nodes (15): Group, Ownership, Topology, Frontier, TransferUnit, EntityOwnershipTracker, Plan, TransferCandidate (+7 more)

### Community 254 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 256 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 279 - "OwnershipLedger"
Cohesion: 0.07
Nodes (29): ConsolidationAttempts, CancelEvidence, Cancellation, CommitPlan, Endpoint, Group, Id, NativeCommit (+21 more)

### Community 284 - "ResidentChunkLightBoundary.java"
Cohesion: 0.18
Nodes (3): ResidentChunkLightBoundary, Access, View

### Community 286 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 300 - "ResidentPositionCoverage.java"
Cohesion: 0.14
Nodes (8): NativePistonProposalAdapter, Proposal, ResidentPositionCoverage, Candidate, Proof, VanillaPistonMoveFootprint, Refused, Result

### Community 302 - "SyncFilePart"
Cohesion: 0.08
Nodes (5): SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart, ModSetIdentity

### Community 306 - "ConsolidationCornerReservationCompositionTest.java"
Cohesion: 0.09
Nodes (18): HELD, RESOLVED, DependencyRuleRegistry, Coverage, UNBOUNDED, Kind, MOVEMENT, POTENTIAL_QC (+10 more)

### Community 309 - "SubServerLifecycle"
Cohesion: 0.10
Nodes (14): SubServerLifecycle, LinkFactory, Stage, ACTIVE, CLOSED, FAILED, HAND_BACK_SHUTDOWN, HANDOVER (+6 more)

### Community 313 - ".nextPart"
Cohesion: 0.08
Nodes (10): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+2 more)

### Community 323 - "SubServerProcess"
Cohesion: 0.10
Nodes (7): SubServerLauncher, SubServerProcess, Launcher, Limits, Waiter, SubServerLauncherTest, SubServerProcessTest

### Community 337 - ".registry"
Cohesion: 0.07
Nodes (3): BorderBandIndexTest, DependencyRuleRegistryTest, VanillaObserverRuleTest

### Community 352 - "SnapshotEntityGraph"
Cohesion: 0.42
Nodes (3): SnapshotEntityGraph, Member, Row

### Community 357 - "AdmittedDelta"
Cohesion: 0.16
Nodes (7): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 358 - "State"
Cohesion: 0.40
Nodes (5): State, LAUNCHING, NEW, STARTED, STOPPED

## Knowledge Gaps
- **149 isolated node(s):** `NEGOTIATION`, `SYNC_REVALIDATION`, `STARTUP_WITHOUT_OWNERSHIP`, `HANDOVER`, `ACTIVE` (+144 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 960 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **191 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Position` connect `Position` to `ResidentBorderBandCaptureTest`, `uuid`, `VanillaConductorRuleTest`, `VanillaQuasiConnectivityRuleTest`, `TopologyChangeDecisionTest`, `LedgerBackedArbitrationTest`, `VanillaDirectedSignalRuleTest`, `VanillaRepeaterComparatorRuleTest`, `.view`, `VanillaNeighborNotificationRuleTest`, `BandFactsTest`, `Fact`, `RedstoneSetGraphTest`, `MultiBorderPreviewTest`, `ConsolidationReservationCompositionTest`, `ConsolidationSourcePlannerTest`, `VanillaPistonMoveRuleTest`, `Boundary`, `ConsolidationCornerReservationCompositionTest`, `.fail`, `net.minecraft.core.Direction`, `VanillaDustRuleTest`, `net.minecraft.world.level.ChunkPos`, `VanillaObserverRearNotificationRuleTest`, `ResidentPositionCoverage.java`, `ConsolidationCornerReservationCompositionTest.java`, `.registry`?**
  _High betweenness centrality (0.041) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `NEGOTIATION`, `SYNC_REVALIDATION`, `STARTUP_WITHOUT_OWNERSHIP` to the rest of the system?**
  _149 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ResidentBorderBandCaptureTest` be split into smaller, more focused modules?**
  _Cohesion score 0.10286382232612508 - nodes in this community are weakly interconnected._
- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `uuid`, `net.minecraft.network.FriendlyByteBuf`, `Offer`, `TopologyChangeDecisionTest`, `net.minecraft.network.protocol.common.custom.CustomPacketPayload`, `LedgerBackedArbitrationTest`, `Assignment`, `net.minecraft.core.BlockPos`, `Attempt`, `list`, `HandBackTrackerTest.java`, `HistoryBoundary`, `HandoverCoordinatorTest`, `Frontier`, `.view`, `Classified`, `Snapshot adapter`, `History`, `SyncIdentity`, `ConsolidationScopeProjectionTest`, `SnapshotEnvelopeBatch`, `net.minecraft.nbt.CompoundTag`, `AdapterManifestTest`, `ConsolidationReservationCompositionTest`, `ConsolidationSourcePlannerTest`, `VanillaPistonMoveRuleTest`, `SnapshotEntityGraphTest`, `Boundary`, `ConsolidationCornerReservationCompositionTest`, `ClientSyncBridge.java`, `net.minecraft.core.Direction`, `OwnershipLedger`, `ConsolidationCornerReservationCompositionTest.java`, `SnapshotEntityGraph`?**
  _High betweenness centrality (0.022) - this node is a cross-community bridge._
- **Should `org.spongepowered.asm.mixin.Mixin` be split into smaller, more focused modules?**
  _Cohesion score 0.05167322834645669 - nodes in this community are weakly interconnected._
- **Why does `CanonicalWriter` connect `CanonicalWriter` to `net.minecraft.core.BlockPos`, `list`, `ScheduledTickCapture.java`, `.end`, `org.junit.jupiter.api.Test`, `.refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished`, `.rootCompound`, `BlockEventCapture`, `CompoundFrame`, `ResidentChunkLightBoundary.java`?**
  _High betweenness centrality (0.017) - this node is a cross-community bridge._