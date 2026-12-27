# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 364 files · ~228,185 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 6278 nodes · 23884 edges · 296 communities (127 shown, 169 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 2275 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `225e83c9`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- Limits
- org.spongepowered.asm.mixin.Mixin
- coremodel.md
- CoWorldCommon
- TransferUnit
- with
- BlockEntityCapture
- steps
- LedgerBackedArbitrationTest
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
- Accept
- dry_run
- Border-only connection detection
- Owner
- Ownership handover
- BrainCaptureTest
- ResidentOutputCycleFactsTest
- PingProber
- CoWorld
- Position
- WorldBootstrapStaging
- TopologyChangeDecisionTest
- SyncAttemptTest
- release_app.py
- Technical Plan (Architecture)
- Delta sync
- WorldBootstrapStagingTest
- net.minecraft.world.level.ChunkPos
- Assignment
- WorldRoots
- Multi-client arbitration
- Player border handover
- Rejoin
- ManifestBuilder
- Disconnect
- Server configuration
- Entity handover
- SyncWireTest
- VanillaDirectedSignalRuleTest
- .forSave
- RngCaptureTest
- BrainCapture
- Raw
- .committedBytes
- TpsGuardTest
- ResidentChunkDeltaBindingTest
- .field
- EntityCapture
- Attempt
- .loadOrCreate
- CycleEnvelopeCodec
- HandBackTrackerTest.java
- ScheduledTickCapture
- CompletedCyclesTest
- ConsolidationCornerReservationCompositionTest
- .project
- EntityCaptureTest
- .reason
- AdapterAccessorTest
- CycleEnvelopeCodecTest
- with
- SyncAttempt
- ServerSyncCoordinator
- CacheEvictionGuardTest
- AdapterManifestTest
- net.minecraft.world.level.chunk.LevelChunk
- SyncSendLedger
- .select
- InputWatermark
- ResidentOutputCycleFactsTest.java
- list
- Bands
- .view
- AdapterManifestLoader
- CachePublisher
- Footprint
- ChunkDeltaReceiver
- Classified
- release.yml
- FixedChunkCycleEnvelopeTest
- Snapshot adapter
- AdmittedDeltaTest
- InputReplayWindow
- SyncManifest
- CompletedCycles
- CoWorld release App rollout
- BackgroundSyncQueueTest
- CanonicalWriter
- .refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished
- ModStateVetoEvidenceTest
- plan
- stage
- CoWorldLog
- Refusal
- Bugs
- ResidentChunkLightBoundary.java
- ClientSyncBridge
- SyncAllowance
- VillagerBehaviorCapture
- ResidentChunkSourceOutputStagingTest
- BandFacts
- BlockEventCapture
- ConsolidationScopeProjectionTest
- .resolve
- NativeScheduledTickBoundary.java
- .replaceAtPausedTickTail
- Hosted release App pilot proposal, not started
- SensingCapture.java
- VanillaObserverRearNotificationRuleTest
- net.minecraft.core.BlockPos
- SnapshotEnvelopeBatch
- CoWorld Handshake
- SyncAdmission
- GoalCoverage
- .captureSelector
- .writeValue
- CycleResendAdmissionTest
- Chunk
- LedgerOwnerLookupTest
- RedstoneSetGraphTest
- NavigationCapture
- FixedChunkCycleRetentionTest
- InputScope
- ConsolidationReadinessTest
- MultiBorderPreviewTest
- .stage
- Reader
- .end
- net.minecraft.nbt.CompoundTag
- ConsolidationStopProposalTest
- PublishedLightGate
- ConsolidationSourcePlannerTest
- net.minecraft.nbt.ListTag
- assertequals
- ChunkHashComparerTest.java
- org.junit.jupiter.api.Test
- OneShotFixture
- .stage
- CacheEvictionFlow
- ResidentPositionCoverage.java
- NativePistonProposalAdapterTest
- TokenBucketTest
- Chunk
- CanonicalNbtTest
- CoWorldPackets
- Boundary
- Envelope
- OneShotAccess
- CoWorldServer
- ConnectionSendMixin.java
- .loadManifest
- ConsolidationCancellationWorkTest
- VanillaObserverRuleTest
- PathCapture
- .checkStandaloneData
- CompoundFrame
- testing.md
- SnapshotEntityGraph
- SnapshotEntityGraphTest
- PiglinAiMixin.java
- AdmittedDelta
- .put
- .replaceAtPausedTickTail
- ServerSyncCoordinator.java
- env
- SyncIdentity
- net.minecraft.world.entity.LivingEntity
- check
- Offer
- ChunkCatchUpSession
- land
- CanonicalReader
- OwnershipLedger
- SessionManager
- AdapterManifestException
- .capture
- Goal
- CachePinsTest

## God Nodes (most connected - your core abstractions)
1. `TransferUnit` - 180 edges
2. `OwnershipLedger` - 127 edges
3. `Position` - 119 edges
4. `CanonicalWriter` - 113 edges
5. `SyncManifest` - 94 edges
6. `Chunk` - 92 edges
7. `ManifestEntry` - 82 edges
8. `Boundary` - 81 edges
9. `History` - 79 edges
10. `CompletedCycles` - 75 edges

## Surprising Connections (you probably didn't know these)
- `Compatibility and cache validity` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Hello validation and cache handoff` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Packet and component responsibilities` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- ``subTickCount`` --references--> `TransferUnit`  [INFERRED]
  docs/adapter.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/types/TransferUnit.java
- `Server package` --references--> `CoWorldServer`  [INFERRED]
  docs/folder-structure.md → CoWorld/src/main/java/gladiatorsarius/coworld/server/CoWorldServer.java

## Import Cycles
- None detected.

## Communities (296 total, 169 thin omitted)

### Community 1 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.07
Nodes (18): AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetClosestHomeAsWalkTargetMixin, SetEntityLookTargetMixin (+10 more)

### Community 3 - "CoWorldCommon"
Cohesion: 0.09
Nodes (21): CoWorldClientClient, CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server ownership tests (+13 more)

### Community 4 - "TransferUnit"
Cohesion: 0.08
Nodes (17): TransferUnit, ClaimArbiter, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner (+9 more)

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.12
Nodes (3): BlockEntityCapture, PistonState, BlockEntityCaptureTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "LedgerBackedArbitrationTest"
Cohesion: 0.16
Nodes (5): LedgerBackedArbitration, MemberSample, Sample, View, LedgerBackedArbitrationTest

### Community 9 - "Single implementation list"
Cohesion: 0.10
Nodes (21): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+13 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Same-process mod environment, Start conditions, TPS guard

### Community 11 - "ResidentChunkDeltaBindingTest.java"
Cohesion: 0.09
Nodes (19): SlotState, ANDESITE, STONE, Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT (+11 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - "CacheUseIndex"
Cohesion: 0.17
Nodes (4): CacheUseIndex, AtomicMove, SpaceProbe, State

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.10
Nodes (8): InputSnapshotCodec, Decoded, Limits, ValueCodec, InputSnapshotCodecTest, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

### Community 15 - "net.minecraft.network.FriendlyByteBuf"
Cohesion: 0.06
Nodes (4): Hello, Check, HelloTest, Wire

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
Cohesion: 0.18
Nodes (4): CompositeBehaviorCapture, TimedBehaviorCapture, Slot, Timing

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Border-only connection detection"
Cohesion: 0.20
Nodes (10): Band facts, Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Dependency-rule requirements, Minimum detector validation cases, Purpose, Redstone (+2 more)

### Community 23 - "Owner"
Cohesion: 0.09
Nodes (18): ConsolidationAttempts, CancelEvidence, Resumed, Suppressed, CommitPlan, Endpoint, Group, Id (+10 more)

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "BrainCaptureTest"
Cohesion: 0.09
Nodes (5): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "ResidentOutputCycleFactsTest"
Cohesion: 0.06
Nodes (11): Boundary, FixedChunkCycleFacts, Result, ScopeState, CHANGING, FIXED_ACTIVE, PAUSED, ResidentOutputCycleFacts (+3 more)

### Community 27 - "PingProber"
Cohesion: 0.11
Nodes (9): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber, Echo (+1 more)

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - "Position"
Cohesion: 0.06
Nodes (16): Answer, Flag, Unknown, BlockEntityShape, Fact, PlannedFact, UnreadableFacts, Position (+8 more)

### Community 33 - "WorldBootstrapStaging"
Cohesion: 0.13
Nodes (6): WorldBootstrapStaging, AfterManifest, SaveGeneration, SimpleFileVisitor<>, WorldManifest, WorldManifestEntry

### Community 34 - "TopologyChangeDecisionTest"
Cohesion: 0.17
Nodes (8): Outcome, CLASSIFIED, INCOMPLETE_SAMPLE, RESERVED, STALE_SAMPLE, UNRESOLVED_TOPOLOGY, Result, TopologyChangeDecisionTest

### Community 35 - "SyncAttemptTest"
Cohesion: 0.15
Nodes (4): CachePins, WriteQueue, CacheEvictionOrderTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 37 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 40 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.09
Nodes (20): History, Scope, ConsolidationReadiness, HistoryBoundary, Observation, PreparedRoster, Receipt, Boundary (+12 more)

### Community 41 - "Assignment"
Cohesion: 0.09
Nodes (10): CrossingPredictor, Assignment, Position, PlayerAuthorityTracker, StandbyChange, TickCompletion, TickStart, Transfer (+2 more)

### Community 42 - "WorldRoots"
Cohesion: 0.19
Nodes (3): WorldRoot, WorldRoots, WorldRootsTest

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
Cohesion: 0.16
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
Nodes (11): CoWorldConfig, Face, DOWN, EAST, NORTH, SOUTH, UP, WEST (+3 more)

### Community 53 - "RngCaptureTest"
Cohesion: 0.06
Nodes (9): RngCapture, Partition, PartitionState, PositionRandom, State, RngCaptureTest, LegacyRandomSource, LegacyRandomSource (+1 more)

### Community 54 - "BrainCapture"
Cohesion: 0.09
Nodes (6): BrainCapture, LiveMemories, Prepared, EntityMemoryCapture, Binding, MovementBehaviorCapture

### Community 56 - ".committedBytes"
Cohesion: 0.14
Nodes (4): CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsageTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.20
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 61 - "Attempt"
Cohesion: 0.06
Nodes (24): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+16 more)

### Community 63 - "CycleEnvelopeCodec"
Cohesion: 0.13
Nodes (6): Change, Group, Target, CycleEnvelopeCodec, Envelope, Limits

### Community 64 - "HandBackTrackerTest.java"
Cohesion: 0.13
Nodes (8): HandBackTracker, Phase, ACTIVE, COMPLETE, GRACE, RECOVERY, RETURNING, HandBackTrackerTest

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.09
Nodes (6): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 70 - ".reason"
Cohesion: 0.08
Nodes (10): ClientSyncReceiver, ExecutionRoot, ExecutionSnapshot, SelectedRoots, ClientSyncReceiverTest, ExecutionSourceTest, Setup, Fixtures (+2 more)

### Community 71 - "AdapterAccessorTest"
Cohesion: 0.18
Nodes (3): MethodAccessor, AdapterAccessorTest, Fixture

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.08
Nodes (12): Pin, ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE (+4 more)

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.16
Nodes (3): TokenBucket, ServerSyncCoordinator, Session

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.16
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 78 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.09
Nodes (13): NativeTailCapture, Cancellation, Captured, Pending, CoWorldLog, NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH (+5 more)

### Community 79 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 82 - "ResidentOutputCycleFactsTest.java"
Cohesion: 0.12
Nodes (10): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+2 more)

### Community 85 - "Bands"
Cohesion: 0.07
Nodes (23): Bands, UnsupportedDependency, DependencyRuleRegistry, Dependency, Kind, MOVEMENT, POTENTIAL_QC, SIGNAL (+15 more)

### Community 86 - ".view"
Cohesion: 0.22
Nodes (4): ArbitrationRoundReservations, Round, Claimant, ArbitrationRoundReservationsTest

### Community 88 - "CachePublisher"
Cohesion: 0.14
Nodes (3): CachePublisher, SimpleFileVisitor<>, CachePublisherTest

### Community 89 - "Footprint"
Cohesion: 0.18
Nodes (4): VanillaPistonMoveFootprint, Footprint, Move, VanillaPistonMoveFootprintTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.29
Nodes (8): Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt, Stalled

### Community 91 - "Classified"
Cohesion: 0.12
Nodes (15): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+7 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.08
Nodes (25): Level, Block entities and pistons, Block entities: canonical data hygiene, Blocks restore staging, Boundary contract, Encoding and restore, `extra.block_events`, Fail-closed rules (+17 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.15
Nodes (10): InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY, RETIRED (+2 more)

### Community 97 - "SyncManifest"
Cohesion: 0.06
Nodes (8): CacheDeclaration, ManifestEntry, RuntimeArtifact, SyncManifest, CacheDeclarationTest, ManifestEntryTest, SyncManifestTest, 9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)

### Community 98 - "CompletedCycles"
Cohesion: 0.07
Nodes (19): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+11 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 104 - ".refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished"
Cohesion: 0.17
Nodes (5): ChunkLightRestore, Layer, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 105 - "ModStateVetoEvidenceTest"
Cohesion: 0.25
Nodes (4): ModStateVetoEvidence, Applicability, Scope, ModStateVetoEvidenceTest

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - "CoWorldLog"
Cohesion: 0.11
Nodes (8): CoWorldLog, CoWorldLogTest, Capture and restore, Exact encoding, Partition model, `random` compound, Tests, Verified native shape

### Community 109 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 111 - "ResidentChunkLightBoundary.java"
Cohesion: 0.22
Nodes (3): ResidentChunkLightBoundary, Access, View

### Community 112 - "ClientSyncBridge"
Cohesion: 0.11
Nodes (8): ClientNetworkBridge, ClientSyncBridge, Play, Retention, ClientSettings, HelloSender, ClientSyncBridgeTest, Link

### Community 113 - "SyncAllowance"
Cohesion: 0.12
Nodes (4): Result, SyncAllowance, CacheEvictionFlowTest, SyncAllowanceTest

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.16
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 116 - "BandFacts"
Cohesion: 0.09
Nodes (9): BandFacts, ProposedCell, Query, CONDUCTOR, DIRECT_SIGNAL, SIGNAL, SUPPORT, BandFactsTest (+1 more)

### Community 120 - ".resolve"
Cohesion: 0.09
Nodes (15): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+7 more)

### Community 122 - ".replaceAtPausedTickTail"
Cohesion: 0.24
Nodes (3): ResidentChunkMetadataRestore, MapRows, ResidentChunkMetadataRestoreTest

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 126 - "net.minecraft.core.BlockPos"
Cohesion: 0.13
Nodes (6): ChunkSnapshotCapture, ResidentChunkSnapshotInstall, ExpectedBaseline, ResidentChunkSourceTrack, Started, Partitions

### Community 127 - "SnapshotEnvelopeBatch"
Cohesion: 0.14
Nodes (9): ResidentChunkBlockRestore, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow, TickRows (+1 more)

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - "SyncAdmission"
Cohesion: 0.09
Nodes (10): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+2 more)

### Community 134 - "CycleResendAdmissionTest"
Cohesion: 0.19
Nodes (3): CycleResendHistory, Batch, CycleResendAdmissionTest

### Community 135 - "Chunk"
Cohesion: 0.08
Nodes (24): ConsolidationReservations, BorderBandIndex, Boundary, Chunk, Detection, Revision, Status, MISSING (+16 more)

### Community 136 - "LedgerOwnerLookupTest"
Cohesion: 0.24
Nodes (3): OwnerLookup, LedgerOwnerLookup, LedgerOwnerLookupTest

### Community 137 - "RedstoneSetGraphTest"
Cohesion: 0.12
Nodes (5): Coverage, PARTIAL, UNBOUNDED, Component, RedstoneSetGraphTest

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.20
Nodes (3): FixedChunkCycleRetention, Result, FixedChunkCycleRetentionTest

### Community 140 - "InputScope"
Cohesion: 0.23
Nodes (4): InputDelivery, InputScope, InputSequencer, Action

### Community 143 - ".stage"
Cohesion: 0.06
Nodes (12): ChunkHeightmapRestore, Layer, ChunkSectionRestore, ChunkTerrainRestore, Staged, ResidentChunkBiomeRestore, Change, BlockSnapshotRestoreTest (+4 more)

### Community 149 - "PublishedLightGate"
Cohesion: 0.13
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 163 - "assertequals"
Cohesion: 0.04
Nodes (3): SimpleFileVisitor<>, SimpleFileVisitor<>, ServerSyncCoordinatorTest

### Community 164 - "ChunkHashComparerTest.java"
Cohesion: 0.10
Nodes (12): CanonicalChunkHasher, ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP (+4 more)

### Community 165 - "org.junit.jupiter.api.Test"
Cohesion: 0.04
Nodes (9): CycleResendHistoryTest, CanonicalWriterTest, NativeScheduledTickBoundaryTest, DeclineTest, ProtocolVersionTest, CacheUseIndexTest, ChunkCatchUpSessionTest, ResidentPositionCoverageTest (+1 more)

### Community 166 - "OneShotFixture"
Cohesion: 0.08
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, OneShotFixture

### Community 181 - "CacheEvictionFlow"
Cohesion: 0.35
Nodes (3): CacheEvictionFlow, Pass, Settlement

### Community 182 - "ResidentPositionCoverage.java"
Cohesion: 0.18
Nodes (7): NativePistonProposalAdapter, Proposal, ResidentPositionCoverage, Candidate, Proof, Refused, Result

### Community 203 - "Chunk"
Cohesion: 0.20
Nodes (6): Chunk, InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest, ValueCodec<Chunk>

### Community 205 - "CoWorldPackets"
Cohesion: 0.06
Nodes (10): CoWorldPackets, CoWorldPacketsValidationTest, Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines (+2 more)

### Community 206 - "Boundary"
Cohesion: 0.11
Nodes (4): Boundary, Scope, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 208 - "OneShotAccess"
Cohesion: 0.08
Nodes (5): OneShotAccess, DoorInteraction, OneShotCapture, InteractWithDoorMixin, OneShotStateMixin

### Community 210 - "ConnectionSendMixin.java"
Cohesion: 0.23
Nodes (3): ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 211 - ".loadManifest"
Cohesion: 0.29
Nodes (5): AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

### Community 212 - "ConsolidationCancellationWorkTest"
Cohesion: 0.33
Nodes (3): Disarmed, ConsolidationCancellationWorkTest, Fixture

### Community 217 - "CompoundFrame"
Cohesion: 0.21
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 239 - "SnapshotEntityGraph"
Cohesion: 0.18
Nodes (7): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row, Entities and AI, Persisted vs transient, V1 mob coverage

### Community 251 - "AdmittedDelta"
Cohesion: 0.18
Nodes (7): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 256 - "ServerSyncCoordinator.java"
Cohesion: 0.05
Nodes (8): CoWorldDefaults, Decline, ProtocolVersion, SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart, CoWorldLog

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

### Community 279 - "Offer"
Cohesion: 0.07
Nodes (19): Abort, Attempt, Commit, FinalState, MemberView, Offer, Phase, PREPARING (+11 more)

### Community 281 - "ChunkCatchUpSession"
Cohesion: 0.14
Nodes (5): ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 283 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 287 - "OwnershipLedger"
Cohesion: 0.11
Nodes (11): Cancellation, ConsolidationCancellationWork, OwnershipLedger, Chunk, Committed, ConsolidationHold, ConsolidationStopProposal, Fence (+3 more)

### Community 291 - "Goal"
Cohesion: 0.50
Nodes (3): Goal, Accessors and mixins, Goal-class coverage

## Knowledge Gaps
- **122 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+117 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 839 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **169 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `TransferUnit` to `LedgerBackedArbitrationTest`, `Owner`, `TopologyChangeDecisionTest`, `net.minecraft.world.level.ChunkPos`, `Attempt`, `HandBackTrackerTest.java`, `ConsolidationCornerReservationCompositionTest`, `AdapterManifestTest`, `net.minecraft.world.level.chunk.LevelChunk`, `list`, `.snapshotEnvelope`, `.view`, `Classified`, `Snapshot adapter`, `ModStateVetoEvidenceTest`, `ConsolidationScopeProjectionTest`, `net.minecraft.core.BlockPos`, `SnapshotEnvelopeBatch`, `Chunk`, `LedgerOwnerLookupTest`, `ConsolidationReadinessTest`, `net.minecraft.nbt.CompoundTag`, `ConsolidationStopProposalTest`, `ConsolidationSourcePlannerTest`, `Envelope`, `ConsolidationCancellationWorkTest`, `SnapshotEntityGraph`, `ServerSyncCoordinator.java`, `Offer`, `OwnershipLedger`?**
  _High betweenness centrality (0.030) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _122 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `org.spongepowered.asm.mixin.Mixin` be split into smaller, more focused modules?**
  _Cohesion score 0.06856187290969899 - nodes in this community are weakly interconnected._
- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldCommon`, `net.minecraft.world.level.chunk.LevelChunk`, `CoWorldLog`, `SnapshotEnvelopeBatch`, `SnapshotEntityGraph`, `Goal`?**
  _High betweenness centrality (0.020) - this node is a cross-community bridge._
- **Should `CoWorldCommon` be split into smaller, more focused modules?**
  _Cohesion score 0.08547008547008547 - nodes in this community are weakly interconnected._
- **Why does `ReservationStatus` connect `Offer` to `TransferUnit`, `net.minecraft.world.level.ChunkPos`, `ConsolidationSourcePlannerTest`, `OwnershipLedger`?**
  _High betweenness centrality (0.019) - this node is a cross-community bridge._