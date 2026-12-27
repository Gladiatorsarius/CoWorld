# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 349 files · ~215,153 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 5949 nodes · 22512 edges · 293 communities (132 shown, 161 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 2154 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `7132eb38`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- .applyNextAtPausedTickTail
- org.spongepowered.asm.mixin.Mixin
- coremodel.md
- CoWorldCommon
- LedgerBackedArbitrationTest
- with
- BlockEntityCapture
- steps
- EntityCapture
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
- OwnershipLedger
- Ownership handover
- BrainCaptureTest
- AdapterManifestTest
- PingProber
- CoWorld
- CoWorldServer.java
- Offer
- TopologyChangeDecisionTest
- SyncAttemptTest
- release_app.py
- Technical Plan (Architecture)
- Delta sync
- CycleEnvelopeCodec
- map
- Assignment
- CacheDeclarationTest
- Multi-client arbitration
- Player border handover
- Rejoin
- ServerSyncCoordinator.java
- Disconnect
- Server configuration
- Entity handover
- .revisionId
- VanillaDirectedSignalRuleTest
- org.apache.commons.lang3.mutable.MutableInt
- RngCaptureTest
- BrainCapture
- .end
- .committedBytes
- .around
- ResidentChunkDeltaBindingTest
- FixedChunkCycleFactsTest
- Attempt
- .stage
- HandBackTrackerTest
- ScheduledTickCapture
- .loadOrCreate
- .project
- RedstoneSetGraph
- .roots
- .field
- CycleEnvelopeCodecTest
- with
- SyncAttempt
- ServerSyncCoordinator
- CacheEvictionGuardTest
- .snapshotEnvelope
- ChunkDeltaReceiverTest
- SyncSendLedger
- .reason
- InputWatermark
- ResidentOutputCycleFactsTest
- ResidentBorderBandCaptureTest.java
- net.minecraft.network.FriendlyByteBuf
- Position
- ConsolidationCornerReservationCompositionTest
- FixedChunkCycleEnvelopeTest
- CachePublisher
- Footprint
- ChunkDeltaReceiver
- Classified
- release.yml
- CompletedCyclesTest
- Snapshot adapter
- AdmittedDeltaTest
- InputDelivery
- SyncManifest
- History
- CoWorld release App rollout
- BackgroundSyncQueueTest
- ExtraCapture
- .refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished
- ModStateVetoEvidenceTest
- plan
- stage
- .configuringEitherModuleSetsTheSharedDebugSwitch
- Refusal
- Bugs
- MultiBorderPreviewTest
- ClientSyncBridge
- SyncAllowance
- VillagerBehaviorCapture
- AdapterManifestLoader
- Raw
- BlockEventCapture
- ConsolidationScopeProjectionTest
- .resolve
- ConsolidationStopProposalTest
- TransferUnit
- Hosted release App pilot proposal, not started
- SensingCapture.java
- ConsolidationAttemptLedgerTest
- net.minecraft.server.level.ServerLevel
- net.minecraft.world.level.chunk.LevelChunk
- CoWorld Handshake
- ManifestBuilder
- .view
- .captureSelector
- .writeValue
- CycleResendAdmissionTest
- Chunk
- ChestInventoryRestore.java
- RedstoneSetGraphTest
- NavigationCapture
- FixedChunkCycleRetentionTest
- InputScope
- .loadManifest
- .vetoes
- ChunkSectionRestoreTest
- Reader
- .checkStandaloneData
- net.minecraft.nbt.CompoundTag
- net.minecraft.world.entity.Entity
- PublishedLightGate
- ConsolidationSourcePlannerTest
- .accepts
- CacheUseIndex.java
- ChunkHashComparerTest
- org.junit.jupiter.api.Test
- CompositeBehaviorMixin.java
- SnapshotEntityGraph
- .capture
- ConsolidationCancellationWorkTest
- ResidentPositionCoverage.java
- ResidentChunkLightBoundary.java
- TokenBucketTest
- InputFrontierBindingTest
- CanonicalNbtTest
- net.minecraft.nbt.ListTag
- ConnectionSendMixin.java
- ResidentBorderBandCaptureTest
- OneShotFixture
- net.minecraft.core.BlockPos
- CoWorldServer
- PiglinAiMixin.java
- Boundary
- VanillaObserverRuleTest
- PathCapture
- Handshake
- SyncWireTest
- .stage
- HistoryBoundary
- java.io.DataOutput
- State
- AdmittedDelta
- CanonicalWriter
- AdapterManifestException
- .requireConsistent
- CoWorldLog
- env
- SyncIdentity
- net.minecraft.world.entity.LivingEntity
- check
- FinalState
- SnapshotEntityGraphTest
- .hash
- land
- CanonicalReader
- CompoundFrame
- net.minecraft.world.level.ChunkPos
- LedgerOwnerLookupTest
- ResidentChunkDeltaInstall
- ProtocolVersionTest
- State

## God Nodes (most connected - your core abstractions)
1. `TransferUnit` - 180 edges
2. `OwnershipLedger` - 127 edges
3. `CanonicalWriter` - 113 edges
4. `SyncManifest` - 94 edges
5. `ManifestEntry` - 83 edges
6. `Chunk` - 83 edges
7. `History` - 79 edges
8. `Boundary` - 78 edges
9. `CompletedCycles` - 75 edges
10. `SubServer` - 75 edges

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

## Communities (293 total, 161 thin omitted)

### Community 1 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.07
Nodes (18): OneShotAccess, AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, OneShotStateMixin, RandomStrollMixin (+10 more)

### Community 2 - "coremodel.md"
Cohesion: 0.33
Nodes (3): How a test looks, Testing, CoWorld

### Community 3 - "CoWorldCommon"
Cohesion: 0.09
Nodes (19): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Server ownership tests, Server package, Shared tests (+11 more)

### Community 4 - "LedgerBackedArbitrationTest"
Cohesion: 0.07
Nodes (20): ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner (+12 more)

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.10
Nodes (5): BlockEntityCapture, PistonState, ChunkBlockEntityRestore, BlockEntityCaptureTest, ChunkBlockEntityRestoreTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "EntityCapture"
Cohesion: 0.08
Nodes (4): EntityCapture, CreeperSwelling, Overlay, EntityCaptureTest

### Community 9 - "Single implementation list"
Cohesion: 0.09
Nodes (22): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+14 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Same-process mod environment, Start conditions, TPS guard

### Community 11 - "ResidentChunkDeltaBindingTest.java"
Cohesion: 0.10
Nodes (16): Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT, WRONG_SCOPE, Kind, ALREADY_APPLIED (+8 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - "CacheUseIndex"
Cohesion: 0.19
Nodes (4): CacheUseIndex, AtomicMove, SpaceProbe, State

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.16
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
Cohesion: 0.22
Nodes (9): Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Dependency-rule requirements, Minimum detector validation cases, Purpose, Redstone, Topology changes and moving machines (+1 more)

### Community 23 - "OwnershipLedger"
Cohesion: 0.08
Nodes (24): ConsolidationAttempts, Cancellation, CommitPlan, Endpoint, Group, Id, NativeCommit, Progress (+16 more)

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "BrainCaptureTest"
Cohesion: 0.09
Nodes (6): Prepared, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 27 - "PingProber"
Cohesion: 0.11
Nodes (5): HandshakeHandler, PingProber, Echo, Pending, SessionManager

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - "CoWorldServer.java"
Cohesion: 0.07
Nodes (3): CoWorldDefaults, ProtocolVersion, CoWorldLog

### Community 33 - "Offer"
Cohesion: 0.17
Nodes (9): Attempt, Fence, Offer, Phase, PREPARING, READY, STOP_REQUESTED, STOPPED (+1 more)

### Community 35 - "SyncAttemptTest"
Cohesion: 0.13
Nodes (5): CachePins, WriteQueue, CacheEvictionOrderTest, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 37 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 39 - "CycleEnvelopeCodec"
Cohesion: 0.16
Nodes (5): Change, Target, CycleEnvelopeCodec, Envelope, Limits

### Community 41 - "Assignment"
Cohesion: 0.09
Nodes (10): CrossingPredictor, Assignment, Position, PlayerAuthorityTracker, StandbyChange, TickCompletion, TickStart, Transfer (+2 more)

### Community 43 - "Multi-client arbitration"
Cohesion: 0.33
Nodes (6): Distance and simultaneous claims, Eligible claims, How it interacts with the rest, Multi-client arbitration, The rule, What it's for

### Community 44 - "Player border handover"
Cohesion: 0.33
Nodes (6): Crossing tick, Ownership borders, Player border handover, Preparation, Teleport, What players see

### Community 45 - "Rejoin"
Cohesion: 0.33
Nodes (6): Active area and hashes, Canonical chunk hash, format 1, Compatibility, Purpose, Rejoin, Snapshot adapter schema status

### Community 46 - "ServerSyncCoordinator.java"
Cohesion: 0.08
Nodes (4): SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart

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
Cohesion: 0.08
Nodes (4): CoWorldConfig, CoWorldConfigTest, Setting, VanillaDirectedSignalRuleTest

### Community 53 - "RngCaptureTest"
Cohesion: 0.05
Nodes (11): RngCapture, Partition, Partitions, PartitionState, PositionRandom, State, ChunkSnapshotCaptureTest, RngCaptureTest (+3 more)

### Community 54 - "BrainCapture"
Cohesion: 0.12
Nodes (3): BrainCapture, LiveMemories, MovementBehaviorCapture

### Community 55 - ".end"
Cohesion: 0.12
Nodes (3): BlockCapture, ChunkSnapshotCapture, BlockCaptureTest

### Community 57 - ".around"
Cohesion: 0.16
Nodes (3): TpsGuard, TpsGuardTest, ActiveCacheAreaTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.19
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "FixedChunkCycleFactsTest"
Cohesion: 0.14
Nodes (3): Boundary, Facts, FixedChunkCycleFactsTest

### Community 61 - "Attempt"
Cohesion: 0.06
Nodes (24): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+16 more)

### Community 63 - ".stage"
Cohesion: 0.21
Nodes (6): BlockSnapshotRestore, BlockSnapshotRestoreTest, Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.09
Nodes (6): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 69 - "RedstoneSetGraph"
Cohesion: 0.15
Nodes (11): BorderBandIndex, Detection, Status, MISSING, STALE, UNSUPPORTED, WORLD_UNSUPPORTED, RedstoneSetGraph (+3 more)

### Community 70 - ".roots"
Cohesion: 0.12
Nodes (13): ExecutionRoot, ExecutionSnapshot, SelectedRoots, SyncAdmission, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+5 more)

### Community 71 - ".field"
Cohesion: 0.08
Nodes (6): AdapterAccessor, MethodAccessor, Mismatch, Timing, AdapterAccessorTest, Fixture

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.10
Nodes (12): Pin, ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE (+4 more)

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.13
Nodes (4): TokenBucket, ServerSyncCoordinator, Session, ServerSyncCoordinatorTest

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.16
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 79 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 80 - ".reason"
Cohesion: 0.16
Nodes (3): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest

### Community 82 - "ResidentOutputCycleFactsTest"
Cohesion: 0.07
Nodes (12): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+4 more)

### Community 83 - "ResidentBorderBandCaptureTest.java"
Cohesion: 0.09
Nodes (7): DependencyRuleRegistry, Kind, MOVEMENT, POTENTIAL_QC, SIGNAL, STRUCTURAL, UPDATE

### Community 85 - "Position"
Cohesion: 0.07
Nodes (15): Bands, Position, UnsupportedDependency, Dependency, Node, NodeType, BLOCK, VIRTUAL_QC (+7 more)

### Community 88 - "CachePublisher"
Cohesion: 0.14
Nodes (3): CachePublisher, SimpleFileVisitor<>, CachePublisherTest

### Community 89 - "Footprint"
Cohesion: 0.12
Nodes (4): Footprint, Move, NativePistonProposalAdapterTest, VanillaPistonMoveFootprintTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.27
Nodes (9): ChunkCatchUp, Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt (+1 more)

### Community 91 - "Classified"
Cohesion: 0.17
Nodes (13): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+5 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.07
Nodes (27): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Encoding and restore, Entities and AI, `extra.block_events`, Fail-closed rules (+19 more)

### Community 96 - "InputDelivery"
Cohesion: 0.14
Nodes (11): InputDelivery, InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY (+3 more)

### Community 97 - "SyncManifest"
Cohesion: 0.09
Nodes (5): ManifestEntry, RuntimeArtifact, SyncManifest, ManifestEntryTest, SyncManifestTest

### Community 98 - "History"
Cohesion: 0.07
Nodes (24): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+16 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 104 - ".refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished"
Cohesion: 0.18
Nodes (5): ChunkLightRestore, Layer, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 105 - "ModStateVetoEvidenceTest"
Cohesion: 0.26
Nodes (4): ModStateVetoEvidence, Applicability, Scope, ModStateVetoEvidenceTest

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - ".configuringEitherModuleSetsTheSharedDebugSwitch"
Cohesion: 0.17
Nodes (7): CoWorldLogTest, Capture and restore, Exact encoding, Partition model, `random` compound, Tests, Verified native shape

### Community 109 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 112 - "ClientSyncBridge"
Cohesion: 0.09
Nodes (11): ClientNetworkBridge, CoWorldClientClient, ClientSyncBridge, Play, Retention, ClientSettings, HelloSender, CoWorldLog (+3 more)

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 119 - "ConsolidationScopeProjectionTest"
Cohesion: 0.22
Nodes (3): Scope, ConsolidationScopeProjection, ConsolidationScopeProjectionTest

### Community 120 - ".resolve"
Cohesion: 0.09
Nodes (14): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+6 more)

### Community 122 - "TransferUnit"
Cohesion: 0.09
Nodes (19): TransferUnit, Phase, ACTIVE, COMPLETE, GRACE, RECOVERY, RETURNING, Boundary (+11 more)

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - "ConsolidationAttemptLedgerTest"
Cohesion: 0.20
Nodes (3): Suppressed, Reclaim, ConsolidationAttemptLedgerTest

### Community 126 - "net.minecraft.server.level.ServerLevel"
Cohesion: 0.17
Nodes (6): NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkSourceTrack, Started

### Community 127 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.13
Nodes (9): ResidentChunkMetadataRestore, MapRows, NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS, NOT_RESIDENT, WRONG_THREAD (+1 more)

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - "ManifestBuilder"
Cohesion: 0.08
Nodes (11): ExecutionSource, FrozenExecutionSource, ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher, Stamp (+3 more)

### Community 130 - ".view"
Cohesion: 0.22
Nodes (3): ArbitrationRoundReservations, Round, ArbitrationRoundReservationsTest

### Community 131 - ".captureSelector"
Cohesion: 0.13
Nodes (3): GoalCoverage, GoalField, GoalCoverageTest

### Community 134 - "CycleResendAdmissionTest"
Cohesion: 0.18
Nodes (3): CycleResendHistory, Batch, CycleResendAdmissionTest

### Community 135 - "Chunk"
Cohesion: 0.09
Nodes (23): ConsolidationReservations, HELD, MemberView, Boundary, Chunk, Revision, RESOLVED, Summary (+15 more)

### Community 137 - "RedstoneSetGraphTest"
Cohesion: 0.12
Nodes (5): Coverage, PARTIAL, UNBOUNDED, Component, RedstoneSetGraphTest

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.15
Nodes (7): FixedChunkCycleRetention, Result, ScopeState, CHANGING, FIXED_ACTIVE, PAUSED, FixedChunkCycleRetentionTest

### Community 140 - "InputScope"
Cohesion: 0.32
Nodes (3): InputScope, InputSequencer, Action

### Community 141 - ".loadManifest"
Cohesion: 0.22
Nodes (5): AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

### Community 143 - "ChunkSectionRestoreTest"
Cohesion: 0.14
Nodes (5): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, ChunkSectionRestoreTest, HolderOwner<>

### Community 149 - "PublishedLightGate"
Cohesion: 0.13
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 163 - "CacheUseIndex.java"
Cohesion: 0.09
Nodes (3): SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>

### Community 164 - "ChunkHashComparerTest"
Cohesion: 0.18
Nodes (10): ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP, Frontier (+2 more)

### Community 165 - "org.junit.jupiter.api.Test"
Cohesion: 0.06
Nodes (5): CycleResendHistoryTest, CanonicalWriterTest, CacheUseIndexTest, ChunkCatchUpSessionTest, SyncAdmissionTest

### Community 166 - "CompositeBehaviorMixin.java"
Cohesion: 0.12
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 167 - "SnapshotEntityGraph"
Cohesion: 0.23
Nodes (4): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row

### Community 181 - "ConsolidationCancellationWorkTest"
Cohesion: 0.33
Nodes (4): CancelEvidence, Disarmed, Resumed, ConsolidationCancellationWorkTest

### Community 182 - "ResidentPositionCoverage.java"
Cohesion: 0.14
Nodes (7): NativePistonProposalAdapter, Proposal, ResidentPositionCoverage, Proof, VanillaPistonMoveFootprint, Refused, Result

### Community 187 - "ResidentChunkLightBoundary.java"
Cohesion: 0.21
Nodes (3): ResidentChunkLightBoundary, Access, View

### Community 203 - "InputFrontierBindingTest"
Cohesion: 0.27
Nodes (4): InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest

### Community 205 - "net.minecraft.nbt.ListTag"
Cohesion: 0.08
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 206 - "ConnectionSendMixin.java"
Cohesion: 0.26
Nodes (3): ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 208 - "OneShotFixture"
Cohesion: 0.07
Nodes (3): DoorInteraction, OneShotCapture, OneShotFixture

### Community 209 - "net.minecraft.core.BlockPos"
Cohesion: 0.11
Nodes (11): ResidentChunkBlockRestore, ResidentChunkSnapshotInstall, ExpectedBaseline, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata (+3 more)

### Community 212 - "Boundary"
Cohesion: 0.16
Nodes (4): Boundary, Scope, ChunkCatchUpSession, ChunkCatchUpTest

### Community 215 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 220 - ".stage"
Cohesion: 0.24
Nodes (3): ChunkTerrainRestore, Staged, ChunkTerrainRestoreTest

### Community 239 - "HistoryBoundary"
Cohesion: 0.23
Nodes (5): HistoryBoundary, Observation, Receipt, ConsolidationReadinessCompositionTest, ConsolidationReadinessTest

### Community 243 - "java.io.DataOutput"
Cohesion: 0.14
Nodes (4): ValueCodec<Chunk>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

### Community 250 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 251 - "AdmittedDelta"
Cohesion: 0.16
Nodes (7): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 267 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 268 - "SyncIdentity"
Cohesion: 0.12
Nodes (6): CacheEvictionInventory, CacheEvictionOrder, Ranked, UseReader, SyncIdentity, CacheEvictionInventoryTest

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 278 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 283 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 285 - "CompoundFrame"
Cohesion: 0.23
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 287 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.11
Nodes (12): Plan, ConsolidationReadiness, PreparedRoster, Chunk, Commit, Committed, ConsolidationHold, ConsolidationStopProposal (+4 more)

### Community 289 - "ResidentChunkDeltaInstall"
Cohesion: 0.25
Nodes (4): ResidentChunkDeltaInstall, SlotState, ANDESITE, STONE

### Community 292 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

## Knowledge Gaps
- **109 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+104 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 820 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **161 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `TransferUnit` to `.applyNextAtPausedTickTail`, `LedgerBackedArbitrationTest`, `OwnershipLedger`, `AdapterManifestTest`, `CoWorldServer.java`, `Offer`, `TopologyChangeDecisionTest`, `map`, `Attempt`, `list`, `HandBackTrackerTest`, `.snapshotEnvelope`, `ConsolidationCornerReservationCompositionTest`, `Classified`, `Snapshot adapter`, `ModStateVetoEvidenceTest`, `ConsolidationScopeProjectionTest`, `ConsolidationStopProposalTest`, `ConsolidationAttemptLedgerTest`, `.view`, `Chunk`, `.vetoes`, `net.minecraft.nbt.CompoundTag`, `ConsolidationSourcePlannerTest`, `SnapshotEntityGraph`, `ConsolidationCancellationWorkTest`, `net.minecraft.core.BlockPos`, `HistoryBoundary`, `FinalState`, `SnapshotEntityGraphTest`, `net.minecraft.world.level.ChunkPos`, `LedgerOwnerLookupTest`?**
  _High betweenness centrality (0.036) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _109 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `.applyNextAtPausedTickTail` be split into smaller, more focused modules?**
  _Cohesion score 0.1265597147950089 - nodes in this community are weakly interconnected._
- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldCommon`, `.stage`, `.configuringEitherModuleSetsTheSharedDebugSwitch`, `net.minecraft.core.BlockPos`?**
  _High betweenness centrality (0.027) - this node is a cross-community bridge._
- **Should `org.spongepowered.asm.mixin.Mixin` be split into smaller, more focused modules?**
  _Cohesion score 0.07189249720044792 - nodes in this community are weakly interconnected._
- **Why does `SyncManifest` connect `SyncManifest` to `SyncAttemptTest`, `ServerSyncCoordinator.java`, `.revisionId`, `list`, `.roots`, `SyncAttempt`, `ServerSyncCoordinator`, `net.minecraft.network.FriendlyByteBuf`, `ClientSyncBridge`, `TransferUnit`, `ManifestBuilder`, `CacheUseIndex.java`?**
  _High betweenness centrality (0.025) - this node is a cross-community bridge._