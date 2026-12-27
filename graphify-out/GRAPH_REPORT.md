# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 455 files · ~297,967 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 8081 nodes · 31156 edges · 372 communities (166 shown, 206 thin omitted)
- Extraction: 91% EXTRACTED · 9% INFERRED · 0% AMBIGUOUS · INFERRED: 2944 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `d04a3bc7`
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
- LedgerBackedArbitrationTest
- dry_run
- net.minecraft.core.BlockPos
- ManifestEntry
- Ownership handover
- BrainCaptureTest
- OwnershipLedger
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
- SnapshotEnvelopeBatch
- VanillaDirectedSignalRuleTest
- BandFactsTest
- SyncFilePart
- net.minecraft.world.entity.Entity
- ServerSyncCoordinator.java
- Family
- .around
- ResidentChunkDeltaBindingTest
- CacheMetadata
- VanillaRepeaterComparatorRuleTest
- Attempt
- .loadOrCreate
- CacheCompatibilityValidatorTest
- HandBackTrackerTest.java
- ScheduledTickCapture
- ConsolidationHold
- .get
- .project
- HandoverCoordinatorTest
- .write
- CycleInstallerTest
- ManifestValidatorTest
- with
- SyncAttempt
- ServerSyncCoordinator
- CacheEvictionGuardTest
- .unsupported
- SubServerLink
- .preflight
- .reason
- Boundary
- .committedBytes
- .prepare
- Frontier
- Position
- org.junit.jupiter.api.Test
- CacheDeclarationTest
- CachePublisher
- CycleEnvelopeCodec
- ChunkDeltaReceiver
- ModStateVetoEvidenceTest
- release.yml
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
- .acceptSession
- plan
- stage
- Limits
- ResidentOutputCycleFactsTest
- Bugs
- Chunk
- .revisionId
- CacheEvictionFlowTest
- VillagerBehaviorCapture
- SubServerLifecycle
- AdmittedDelta
- BlockEventCapture
- ConsolidationScopeProjectionTest
- .resolve
- HandshakeHandler
- HandoverCoordinator
- Hosted release App pilot proposal, not started
- SensingCapture
- net.minecraft.nbt.CompoundTag
- Boundary
- CanonicalWriter
- CoWorld Handshake
- OneShotStateMixin.java
- AdapterManifestTest
- .field
- BandTokensTest
- .create
- .replaceAtPausedTickTail
- CacheUseIndexTest
- RedstoneSetGraphTest
- .register
- FixedChunkCycleRetentionTest
- CoWorldCommon
- Partitions
- MultiBorderPreviewTest
- .of
- SyncSendLedger
- .view
- arraylist
- java.io.DataOutput
- NativeScheduledRandomMixin.java
- ConsolidationSourcePlannerTest
- Reader
- .accepts
- ChunkHashComparerTest
- VanillaPistonMoveRuleTest
- SnapshotEntityGraphTest
- Technical Plan (Architecture)
- SubServerAgent
- CacheEvictionFlow
- InputScope
- TokenBucketTest
- CacheDirectoryManager
- SubServerTransport
- ConsolidationCornerReservationCompositionTest
- AdapterAccessorTest
- CompositeBehaviorMixin.java
- Plan
- CoWorldServer
- PingMonitor
- .fail
- Change
- .vanillaFamilies
- PathCapture
- CoWorldLog
- list
- VanillaDustRuleTest
- RngCaptureTest
- .requireSamePlainMetadata
- UnknownRandomSource
- State
- InputFrontierBindingTest
- CanonicalNbtTest
- InputWatermark
- OwnedChunkTickets
- .read
- net.minecraft.world.entity.LivingEntity
- OneShotFixture
- .stage
- env
- RngCapture
- DeltaProducerTest
- CycleResendHistory
- NavigationCapture
- Refusal
- AdapterManifestLoader
- VanillaObserverRearNotificationRuleTest
- Partition
- Handshake
- check
- .loadManifest
- Reason
- net.minecraft.world.level.block.state.BlockState
- History
- FakeChild
- Stage
- Raw
- InputApplierTest
- ConsolidationReservationCompositionTest.java
- SyncAdmission
- .stage
- CycleResendAdmissionTest
- SubServerProcess
- PingProber
- CacheEvictionOrder
- SustainedPingCounterTest
- HeartbeatEmitterTest
- ChunkSectionRestoreTest
- VanillaObserverRuleTest
- land
- Output
- .rejection
- DeferralOutcome
- .stage
- VanillaBandFactsTest
- ResultBroadcasterTest
- SnapshotEntityGraph
- ResendHistoryTest
- Initial sync
- CanonicalReader
- net.minecraft.world.level.chunk.LevelChunk
- Future ideas
- State
- net.minecraft.resources.Identifier
- .bind
- RemoteChunkApplierTest
- .reuseDecision
- Query
- UpdateResult
- GatedStream
- Redstone
- NodeType
- ChildMain

## God Nodes (most connected - your core abstractions)
1. `Position` - 204 edges
2. `TransferUnit` - 202 edges
3. `OwnershipLedger` - 136 edges
4. `ManifestEntry` - 119 edges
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
- `Hello validation and cache handoff` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Packet and component responsibilities` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java

## Import Cycles
- None detected.

## Communities (372 total, 206 thin omitted)

### Community 0 - "ResidentBorderBandCaptureTest"
Cohesion: 0.08
Nodes (10): BlockEntityShape, BandFactSource, PlannedFact, UnreadableFacts, ResidentBorderBandCapture, Request, ResidentBorderBandCaptureTest, BandFactSource (+2 more)

### Community 1 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.06
Nodes (20): OneShotAccess, AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, OneShotStateMixin, PiglinAiMixin (+12 more)

### Community 2 - "coremodel.md"
Cohesion: 0.33
Nodes (3): How a test looks, Testing, CoWorld

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.13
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
Cohesion: 0.09
Nodes (19): SlotState, ANDESITE, STONE, Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT (+11 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.14
Nodes (9): Session, Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Deferred ideas, Disconnect and cache, Joining, Networking and conflicts, Ownership (+1 more)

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
Cohesion: 0.21
Nodes (4): CompositeBehaviorCapture, TimedBehaviorCapture, Slot, Timing

### Community 20 - "LedgerBackedArbitrationTest"
Cohesion: 0.16
Nodes (4): LedgerBackedArbitration, MemberSample, Sample, LedgerBackedArbitrationTest

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "net.minecraft.core.BlockPos"
Cohesion: 0.09
Nodes (10): Answer, Flag, Unknown, Fact, BandFactCanary, Declaration, Drift, ProbeGetter (+2 more)

### Community 23 - "ManifestEntry"
Cohesion: 0.06
Nodes (8): CacheDeclaration, ManifestEntry, ModSetIdentity, SimpleFileVisitor<>, ExecutionRoot, SyncFailure, SyncIdentity, SimpleFileVisitor<>

### Community 24 - "Ownership handover"
Cohesion: 0.22
Nodes (9): Complete-state scope, Messages, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer (+1 more)

### Community 25 - "BrainCaptureTest"
Cohesion: 0.09
Nodes (6): Prepared, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "OwnershipLedger"
Cohesion: 0.08
Nodes (21): OwnershipLedger, Abort, Attempt, Boundary, Chunk, Commit, Committed, Fence (+13 more)

### Community 27 - "Decline"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 33 - "VanillaQuasiConnectivityRuleTest"
Cohesion: 0.13
Nodes (8): Face, DOWN, EAST, NORTH, SOUTH, UP, WEST, VanillaQuasiConnectivityRuleTest

### Community 35 - "CachePins"
Cohesion: 0.13
Nodes (5): CachePins, WriteQueue, CacheEvictionOrderTest, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 37 - "net.minecraft.network.protocol.common.custom.CustomPacketPayload"
Cohesion: 0.08
Nodes (6): Abort, AbortApplied, Boundary, Commit, Frontier, HandoverWireTest

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 39 - "WorldBootstrapStagingTest"
Cohesion: 0.09
Nodes (5): WorldBootstrapStaging, AfterManifest, SaveGeneration, SimpleFileVisitor<>, WorldBootstrapStagingTest

### Community 40 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.08
Nodes (18): TransferUnit, ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE (+10 more)

### Community 41 - "Assignment"
Cohesion: 0.08
Nodes (12): CrossingPredictor, Assignment, OwnerLookup, Position, LedgerOwnerLookup, PlayerAuthorityTracker, StandbyChange, TickCompletion (+4 more)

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

### Community 50 - "SnapshotEnvelopeBatch"
Cohesion: 0.11
Nodes (8): ChestInventoryRestore, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow, TickRows

### Community 51 - "VanillaDirectedSignalRuleTest"
Cohesion: 0.07
Nodes (4): CoWorldConfig, CoWorldConfigTest, Setting, VanillaDirectedSignalRuleTest

### Community 52 - "BandFactsTest"
Cohesion: 0.17
Nodes (3): BandFacts, ProposedCell, BandFactsTest

### Community 53 - "SyncFilePart"
Cohesion: 0.06
Nodes (6): ResidentChunkDeltaInstall, CoWorldPackets, SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart

### Community 54 - "net.minecraft.world.entity.Entity"
Cohesion: 0.09
Nodes (5): BrainCapture, LiveMemories, EntityMemoryCapture, Binding, MovementBehaviorCapture

### Community 55 - "ServerSyncCoordinator.java"
Cohesion: 0.06
Nodes (5): CoWorldDefaults, ProtocolVersion, Hello, SimulationDistanceUpdate, CoWorldLog

### Community 56 - "Family"
Cohesion: 0.04
Nodes (29): BandTokens, LinkedHashMap<>, Family, CONDUCTORS, DUST, MODS_NONLOCAL, PISTONS_MOVING_BLOCKS, QUASI_CONNECTIVITY (+21 more)

### Community 57 - ".around"
Cohesion: 0.17
Nodes (3): TpsGuard, TpsGuardTest, ActiveCacheAreaTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.19
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "CacheMetadata"
Cohesion: 0.13
Nodes (3): CacheMetadata, Header, CacheMetadataTest

### Community 61 - "Attempt"
Cohesion: 0.06
Nodes (23): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+15 more)

### Community 63 - "CacheCompatibilityValidatorTest"
Cohesion: 0.22
Nodes (4): CacheCompatibilityValidator, Decision, Expectation, CacheCompatibilityValidatorTest

### Community 64 - "HandBackTrackerTest.java"
Cohesion: 0.13
Nodes (8): HandBackTracker, Phase, ACTIVE, COMPLETE, GRACE, RECOVERY, RETURNING, HandBackTrackerTest

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.09
Nodes (6): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 66 - "ConsolidationHold"
Cohesion: 0.10
Nodes (9): Cancellation, ConsolidationCancellationWork, ConsolidationReadiness, PreparedRoster, ConsolidationHold, ConsolidationStopProposal, ReadinessBinding, Fixture (+1 more)

### Community 67 - ".get"
Cohesion: 0.08
Nodes (5): ExtraCapture, ResidentChunkBiomeRestore, Change, ExtraCaptureTest, HolderOwner<>

### Community 69 - "HandoverCoordinatorTest"
Cohesion: 0.21
Nodes (4): FinalMarker, Installed, Ready, HandoverCoordinatorTest

### Community 70 - ".write"
Cohesion: 0.10
Nodes (8): ClientSyncReceiver, ExecutionSnapshot, SelectedRoots, ClientSyncReceiverTest, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 71 - "CycleInstallerTest"
Cohesion: 0.10
Nodes (9): Candidate, CycleInstaller, Outcome, FAILED, INSTALLED, NOTHING_READY, REFUSED_INPUT_FLOOR, REFUSED_PAYLOAD (+1 more)

### Community 72 - "ManifestValidatorTest"
Cohesion: 0.12
Nodes (10): ManifestValidator, Reason, INTACT, MISSING_FILE, NO_RECORD, OTHER_DIRECTORY, UNREADABLE, WRONG_LENGTH (+2 more)

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.12
Nodes (11): ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE, COMMITTING (+3 more)

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.16
Nodes (3): RedstoneRuleGate, ServerSyncCoordinator, Session

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.16
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 77 - ".unsupported"
Cohesion: 0.16
Nodes (3): WorldRoot, WorldRoots, WorldRootsTest

### Community 79 - ".preflight"
Cohesion: 0.17
Nodes (8): NativePistonProposalAdapter, Proposal, ResidentPositionCoverage, Candidate, Proof, VanillaPistonMoveFootprint, Refused, Result

### Community 80 - ".reason"
Cohesion: 0.14
Nodes (3): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest

### Community 81 - "Boundary"
Cohesion: 0.09
Nodes (19): ConsolidationReservations, BorderBandIndex, Boundary, Chunk, Detection, Revision, Status, MISSING (+11 more)

### Community 82 - ".committedBytes"
Cohesion: 0.13
Nodes (4): CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsageTest

### Community 83 - ".prepare"
Cohesion: 0.07
Nodes (3): SubServerRuntime, Plan, SubServerRuntimeTest

### Community 84 - "Frontier"
Cohesion: 0.09
Nodes (19): ConsolidationAttempts, CancelEvidence, Disarmed, Resumed, Suppressed, CommitPlan, Endpoint, Group (+11 more)

### Community 85 - "Position"
Cohesion: 0.07
Nodes (17): BandSteps, Bands, Position, UnsupportedDependency, Dependency, Node, VanillaConductorRule, Output (+9 more)

### Community 86 - "org.junit.jupiter.api.Test"
Cohesion: 0.06
Nodes (6): SubServerTpsMeterTest, CycleResendHistoryTest, CanonicalWriterTest, ProtocolVersionTest, SimulationDistanceUpdateTest, SyncAdmissionTest

### Community 88 - "CachePublisher"
Cohesion: 0.13
Nodes (3): CachePublisher, SimpleFileVisitor<>, CachePublisherTest

### Community 89 - "CycleEnvelopeCodec"
Cohesion: 0.14
Nodes (5): Target, CycleEnvelopeCodec, Envelope, Limits, CycleEnvelopeCodecTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.17
Nodes (8): RemoteChunkApplier, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt, Stalled

### Community 91 - "ModStateVetoEvidenceTest"
Cohesion: 0.09
Nodes (19): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+11 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.04
Nodes (46): NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS, NOT_RESIDENT, WRONG_THREAD, Level, Goal (+38 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.10
Nodes (15): InputApplier, Outcome, APPLIED, RETIRED, TICK_NOT_ADVANCING, InputReplayWindow, CausePage, Offer (+7 more)

### Community 97 - "SyncManifest"
Cohesion: 0.06
Nodes (5): RuntimeArtifact, SyncManifest, ManifestEntryTest, SyncManifestTest, SyncWireTest

### Community 98 - "CompletedCycles"
Cohesion: 0.08
Nodes (16): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+8 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.26
Nodes (4): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest

### Community 104 - "ResidentChunkLightBoundary.java"
Cohesion: 0.10
Nodes (8): ChunkLightRestore, Layer, ResidentChunkLightBoundary, Access, View, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 109 - "ResidentOutputCycleFactsTest"
Cohesion: 0.06
Nodes (14): Boundary, ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending (+6 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 111 - "Chunk"
Cohesion: 0.17
Nodes (6): BaselineFence, Chunk, Frontier, Group, InstalledScope, Result

### Community 112 - ".revisionId"
Cohesion: 0.12
Nodes (6): ClientSyncBridge, Offer, Play, Retention, ClientSyncBridgeTest, Link

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 115 - "SubServerLifecycle"
Cohesion: 0.10
Nodes (7): SubServerLifecycle, LinkFactory, Log, SubServerTpsMeter, Sample, SubServerLifecycleTest, java.io.InputStream

### Community 116 - "AdmittedDelta"
Cohesion: 0.12
Nodes (12): Outcome, APPLIED, FAILED, NOTHING_PENDING, RETIRED, AdmittedDelta, State, ACKNOWLEDGED (+4 more)

### Community 119 - "ConsolidationScopeProjectionTest"
Cohesion: 0.19
Nodes (4): Scope, ConsolidationScopeProjection, HeldMember, ConsolidationScopeProjectionTest

### Community 120 - ".resolve"
Cohesion: 0.10
Nodes (15): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+7 more)

### Community 121 - "HandshakeHandler"
Cohesion: 0.12
Nodes (6): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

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
Cohesion: 0.07
Nodes (11): Boundary, Delta, Scope, ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED, RETIRED (+3 more)

### Community 127 - "CanonicalWriter"
Cohesion: 0.06
Nodes (8): BlockCapture, CanonicalNbt, CanonicalWriter, CompoundFrame, Frame, ListFrame, BlockCaptureTest, ChunkSnapshotCaptureTest

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 131 - ".field"
Cohesion: 0.10
Nodes (3): GoalCoverage, GoalField, GoalCoverageTest

### Community 134 - ".create"
Cohesion: 0.18
Nodes (3): CacheEvictor, Result, CacheEvictorTest

### Community 135 - ".replaceAtPausedTickTail"
Cohesion: 0.12
Nodes (6): ChunkTerrainRestore, Staged, ResidentChunkMetadataRestore, MapRows, ChunkTerrainRestoreTest, ResidentChunkMetadataRestoreTest

### Community 138 - ".register"
Cohesion: 0.11
Nodes (6): ClientNetworkBridge, ClientSettings, HelloSender, SimulationDistanceSender, ClientSettingsTest, SimulationDistanceSenderTest

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.20
Nodes (3): FixedChunkCycleRetention, Result, FixedChunkCycleRetentionTest

### Community 140 - "CoWorldCommon"
Cohesion: 0.09
Nodes (19): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Server ownership tests, Server package, Shared tests (+11 more)

### Community 141 - "Partitions"
Cohesion: 0.12
Nodes (5): NativeScheduledRandom, Access, Claim, Partitions, NativeScheduledRandomTest

### Community 144 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 145 - ".view"
Cohesion: 0.19
Nodes (3): ArbitrationRoundReservations, Round, ArbitrationRoundReservationsTest

### Community 147 - "java.io.DataOutput"
Cohesion: 0.11
Nodes (5): CappedBytes, ValueCodec<Chunk>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

### Community 149 - "NativeScheduledRandomMixin.java"
Cohesion: 0.10
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, NativeScheduledRandomMixin

### Community 163 - ".accepts"
Cohesion: 0.07
Nodes (6): FinalState, Offer, OwnerRef, Check, CoWorldPacketsValidationTest, HandoverPacketsTest

### Community 164 - "ChunkHashComparerTest"
Cohesion: 0.12
Nodes (11): ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP, Frontier (+3 more)

### Community 165 - "VanillaPistonMoveRuleTest"
Cohesion: 0.08
Nodes (6): Footprint, Move, Deferral, NativePistonProposalAdapterTest, VanillaPistonMoveFootprintTest, VanillaPistonMoveRuleTest

### Community 167 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 181 - "CacheEvictionFlow"
Cohesion: 0.26
Nodes (3): CacheEvictionFlow, Pass, Settlement

### Community 182 - "InputScope"
Cohesion: 0.26
Nodes (4): InputDelivery, InputScope, InputSequencer, Action

### Community 201 - "CacheDirectoryManager"
Cohesion: 0.12
Nodes (3): CacheDirectoryManager, Pin, CacheDirectoryManagerTest

### Community 204 - "SubServerTransport"
Cohesion: 0.14
Nodes (3): SubServerTransport, SubServerTransportSocketTest, SubServerTransportTest

### Community 206 - "AdapterAccessorTest"
Cohesion: 0.09
Nodes (5): AdapterAccessor, MethodAccessor, Mismatch, AdapterAccessorTest, Fixture

### Community 207 - "CompositeBehaviorMixin.java"
Cohesion: 0.10
Nodes (6): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 208 - "Plan"
Cohesion: 0.23
Nodes (9): Plan, TopologyChangeDecision, Outcome, CLASSIFIED, INCOMPLETE_SAMPLE, RESERVED, STALE_SAMPLE, UNRESOLVED_TOPOLOGY (+1 more)

### Community 211 - ".fail"
Cohesion: 0.08
Nodes (3): PublishedLightGateTest, BorderBandIndexTest, ResidentPositionCoverageTest

### Community 215 - "CoWorldLog"
Cohesion: 0.13
Nodes (4): CoWorldClientClient, CoWorldLog, CoWorldLogTest, Notes

### Community 217 - "list"
Cohesion: 0.05
Nodes (8): FixedChunkCycleEnvelope, Frontier, FixedChunkCycleFacts, ScopeState, CHANGING, FIXED_ACTIVE, PAUSED, ChunkCatchUp

### Community 254 - "InputFrontierBindingTest"
Cohesion: 0.21
Nodes (5): InputFrontierBinding, Candidate, CompletedState, Decoded, InputFrontierBindingTest

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 278 - "OneShotFixture"
Cohesion: 0.07
Nodes (3): DoorInteraction, OneShotCapture, OneShotFixture

### Community 280 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 283 - "DeltaProducerTest"
Cohesion: 0.23
Nodes (3): DeltaProducer, Produced, DeltaProducerTest

### Community 284 - "CycleResendHistory"
Cohesion: 0.23
Nodes (3): ResendHistory, CycleResendHistory, Batch

### Community 288 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 289 - "AdapterManifestLoader"
Cohesion: 0.18
Nodes (6): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader

### Community 300 - "Handshake"
Cohesion: 0.22
Nodes (9): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Required client (+1 more)

### Community 302 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 304 - ".loadManifest"
Cohesion: 0.11
Nodes (4): NativeScheduledTickBoundary, SnapshotAdapter, CoWorldLog, NativeScheduledTickBoundaryTest

### Community 305 - "Reason"
Cohesion: 0.18
Nodes (11): Reason, MATCH, NO_CACHE, OTHER_CACHE_FORMAT, OTHER_CONTENT, OTHER_COWORLD_VERSION, OTHER_HASH_FORMAT, OTHER_MINECRAFT_VERSION (+3 more)

### Community 306 - "net.minecraft.world.level.block.state.BlockState"
Cohesion: 0.08
Nodes (6): VanillaNeighborNotificationRule, VanillaObserverRearNotificationRule, VanillaObserverRule, StateResolver, VanillaRepeaterComparatorRule, BandFactCanaryTest

### Community 307 - "History"
Cohesion: 0.11
Nodes (9): History, HistoryBoundary, Observation, Receipt, SubServer, ConsolidationCancellationWorkTest, ConsolidationReadinessCompositionTest, ConsolidationReadinessTest (+1 more)

### Community 309 - "Stage"
Cohesion: 0.22
Nodes (9): Stage, ACTIVE, CLOSED, FAILED, HAND_BACK_SHUTDOWN, HANDOVER, NEGOTIATION, STARTUP_WITHOUT_OWNERSHIP (+1 more)

### Community 312 - "ConsolidationReservationCompositionTest.java"
Cohesion: 0.07
Nodes (29): ConsolidationOccupancy, HELD, MemberView, INSTANCE, Reservation, ReservationStatus, ACTIVE, CANCELING (+21 more)

### Community 313 - "SyncAdmission"
Cohesion: 0.10
Nodes (9): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+1 more)

### Community 323 - "SubServerProcess"
Cohesion: 0.10
Nodes (7): SubServerLauncher, SubServerProcess, Launcher, Limits, Waiter, SubServerLauncherTest, SubServerProcessTest

### Community 324 - "PingProber"
Cohesion: 0.24
Nodes (3): PingProber, Echo, Pending

### Community 325 - "CacheEvictionOrder"
Cohesion: 0.43
Nodes (3): CacheEvictionOrder, Ranked, UseReader

### Community 335 - "HeartbeatEmitterTest"
Cohesion: 0.27
Nodes (3): HeartbeatEmitter, Emitted, HeartbeatEmitterTest

### Community 340 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 341 - "Output"
Cohesion: 0.50
Nodes (4): Output, ACROSS, NONE, UNMODELLED

### Community 344 - ".rejection"
Cohesion: 0.24
Nodes (3): Rejection, RequiredClient, RequiredClientTest

### Community 346 - "DeferralOutcome"
Cohesion: 0.50
Nodes (4): DeferralOutcome, DEFER, PROCEED, UNRESOLVED

### Community 347 - ".stage"
Cohesion: 0.34
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 349 - "ResultBroadcasterTest"
Cohesion: 0.41
Nodes (4): ResultBroadcaster, Plan, Subscriber, ResultBroadcasterTest

### Community 351 - "SnapshotEntityGraph"
Cohesion: 0.18
Nodes (5): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row, SnapshotArmorStandRestoreTest

### Community 353 - "Initial sync"
Cohesion: 0.20
Nodes (10): Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync, Mod-state policy, Mods, config, runtime and world scope, Order, Purpose (+2 more)

### Community 355 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.08
Nodes (10): ChunkSnapshotCapture, NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkBlockRestore, ResidentChunkSnapshotInstall, ExpectedBaseline (+2 more)

### Community 356 - "Future ideas"
Cohesion: 0.50
Nodes (4): Cheat detection, Direct client-to-client connection, Future ideas, Half server

### Community 358 - "State"
Cohesion: 0.40
Nodes (5): State, LAUNCHING, NEW, STARTED, STOPPED

### Community 372 - "Query"
Cohesion: 0.29
Nodes (5): Query, CONDUCTOR, DIRECT_SIGNAL, SIGNAL, SUPPORT

### Community 377 - "UpdateResult"
Cohesion: 0.40
Nodes (5): UpdateResult, ACCEPTED, OUT_OF_RANGE, STALE_SEQUENCE, UNKNOWN_SESSION

### Community 380 - "Redstone"
Cohesion: 0.50
Nodes (4): Purpose, Redstone, Topology changes and moving machines, Whole-set ownership

### Community 381 - "NodeType"
Cohesion: 0.67
Nodes (3): NodeType, BLOCK, VIRTUAL_QC

## Knowledge Gaps
- **176 isolated node(s):** `INTACT`, `NO_RECORD`, `UNREADABLE`, `OTHER_DIRECTORY`, `MISSING_FILE` (+171 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 1025 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **206 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `net.minecraft.network.FriendlyByteBuf`, `LedgerBackedArbitrationTest`, `OwnershipLedger`, `TopologyChangeDecisionTest`, `net.minecraft.network.protocol.common.custom.CustomPacketPayload`, `SnapshotEnvelopeBatch`, `Attempt`, `HandBackTrackerTest.java`, `ConsolidationHold`, `HandoverCoordinatorTest`, `Boundary`, `Frontier`, `Position`, `ModStateVetoEvidenceTest`, `Snapshot adapter`, `ConsolidationScopeProjectionTest`, `AdapterManifestTest`, `.view`, `arraylist`, `ConsolidationSourcePlannerTest`, `.accepts`, `VanillaPistonMoveRuleTest`, `SnapshotEntityGraphTest`, `ConsolidationCornerReservationCompositionTest`, `Plan`, `list`, `History`, `ConsolidationReservationCompositionTest.java`, `SnapshotEntityGraph`, `net.minecraft.world.level.chunk.LevelChunk`, `net.minecraft.resources.Identifier`, `.bind`?**
  _High betweenness centrality (0.034) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `INTACT`, `NO_RECORD`, `UNREADABLE` to the rest of the system?**
  _176 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ResidentBorderBandCaptureTest` be split into smaller, more focused modules?**
  _Cohesion score 0.07686453576864535 - nodes in this community are weakly interconnected._
- **Why does `Position` connect `Position` to `ResidentBorderBandCaptureTest`, `LedgerBackedArbitrationTest`, `net.minecraft.core.BlockPos`, `VanillaConductorRuleTest`, `VanillaQuasiConnectivityRuleTest`, `TopologyChangeDecisionTest`, `VanillaDirectedSignalRuleTest`, `BandFactsTest`, `SyncFilePart`, `Family`, `VanillaRepeaterComparatorRuleTest`, `ConsolidationHold`, `.preflight`, `Boundary`, `VanillaNeighborNotificationRuleTest`, `RedstoneSetGraphTest`, `MultiBorderPreviewTest`, `ConsolidationSourcePlannerTest`, `VanillaPistonMoveRuleTest`, `ConsolidationCornerReservationCompositionTest`, `.fail`, `list`, `VanillaDustRuleTest`, `VanillaObserverRearNotificationRuleTest`, `net.minecraft.world.level.block.state.BlockState`, `ConsolidationReservationCompositionTest.java`, `VanillaObserverRuleTest`, `org.junit.jupiter.api.BeforeAll`, `VanillaBandFactsTest`?**
  _High betweenness centrality (0.027) - this node is a cross-community bridge._
- **Should `org.spongepowered.asm.mixin.Mixin` be split into smaller, more focused modules?**
  _Cohesion score 0.06415381686655244 - nodes in this community are weakly interconnected._
- **Why does `CacheDeclaration` connect `ManifestEntry` to `net.minecraft.network.FriendlyByteBuf`, `Single implementation list`, `HelloTest`, `SyncFilePart`, `ServerSyncCoordinator.java`, `CacheMetadata`, `CacheCompatibilityValidatorTest`, `ManifestValidatorTest`, `ServerSyncCoordinator`, `CacheDeclarationTest`, `HandshakeHandler`, `.register`, `Technical Plan (Architecture)`, `CoWorldServer`, `Handshake`, `.reuseDecision`?**
  _High betweenness centrality (0.025) - this node is a cross-community bridge._