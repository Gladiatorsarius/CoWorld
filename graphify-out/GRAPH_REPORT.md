# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 357 files · ~220,431 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 6077 nodes · 23079 edges · 287 communities (128 shown, 159 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 2224 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `d4391843`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- Limits
- org.spongepowered.asm.mixin.Mixin
- coremodel.md
- CoWorldServer
- LedgerBackedArbitrationTest
- with
- BlockEntityCapture
- steps
- java.io.DataOutput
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
- Decline
- dry_run
- Border-only connection detection
- Owner
- Ownership handover
- BrainCaptureTest
- ResidentOutputCycleFactsTest
- PingProber
- CoWorld
- ManifestBuilder
- OwnershipLedger
- TopologyChangeDecisionTest
- SyncAttemptTest
- release_app.py
- Technical Plan (Architecture)
- Delta sync
- FinalState
- net.minecraft.world.level.ChunkPos
- Assignment
- .accepts
- Multi-client arbitration
- Player border handover
- Rejoin
- .forSave
- Disconnect
- Server configuration
- Entity handover
- SyncWireTest
- VanillaDirectedSignalRuleTest
- OneShotStateMixin.java
- RngCaptureTest
- BrainCapture
- Frontier
- .committedBytes
- .around
- ResidentChunkDeltaBindingTest
- Frontier
- net.minecraft.nbt.CompoundTag
- Attempt
- assertequals
- CycleEnvelopeCodec
- HandBackTrackerTest
- ScheduledTickCapture
- CompletedCyclesTest
- .loadOrCreate
- .project
- EntityCaptureTest
- .reason
- .field
- CycleEnvelopeCodecTest
- with
- SyncAttempt
- ServerSyncCoordinator
- CacheEvictionGuardTest
- AdapterManifestTest
- Boundary
- SyncSendLedger
- .select
- InputWatermark
- ResidentChunkSourceDriver
- list
- CoWorldPackets
- Position
- ConsolidationCornerReservationCompositionTest
- ResidentBorderBandCaptureTest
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
- History
- CoWorld release App rollout
- BackgroundSyncQueueTest
- .end
- .refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished
- SyncIdentity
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
- Raw
- BlockEventCapture
- ConsolidationScopeProjectionTest
- .resolve
- org.junit.jupiter.api.Test
- CacheEvictionFlowTest
- Hosted release App pilot proposal, not started
- SensingCapture
- VanillaObserverRearNotificationRuleTest
- net.minecraft.world.level.chunk.LevelChunk
- net.minecraft.core.BlockPos
- CoWorld Handshake
- SyncAdmission
- GoalCoverage
- .captureSelector
- .writeValue
- CycleResendAdmissionTest
- Chunk
- .requireSamePlainMetadata
- RedstoneSetGraphTest
- NavigationCapture
- FixedChunkCycleRetentionTest
- InputScope
- .registry
- MultiBorderPreviewTest
- .stage
- Reader
- .loadManifest
- arraylist
- AdapterManifestLoader
- PublishedLightGate
- ConsolidationSourcePlannerTest
- ServerSyncCoordinator.java
- ChunkHashComparerTest
- CanonicalWriterTest
- CompositeBehaviorMixin.java
- .stage
- java.nio.file.SecureDirectoryStream
- .preflight
- .stage
- TokenBucketTest
- InputFrontierBindingTest
- CanonicalNbtTest
- .replaceAtPausedTickTail
- .checkStandaloneData
- TransferUnit
- OneShotFixture
- ConsolidationStopProposalTest
- .stage
- State
- ConsolidationReadinessTest
- VanillaObserverRuleTest
- PathCapture
- Handshake
- CompoundFrame
- testing.md
- SnapshotEntityGraph
- SnapshotEntityGraphTest
- ChunkCatchUpSessionTest
- AdmittedDelta
- CanonicalWriter
- ResidentChunkDeltaInstall
- NativeScheduledTickBoundary.java
- NativeSchedulerEligibility
- env
- .read
- net.minecraft.world.entity.LivingEntity
- check
- .view
- .capture
- State
- land
- CanonicalReader
- ConsolidationHold

## God Nodes (most connected - your core abstractions)
1. `TransferUnit` - 180 edges
2. `OwnershipLedger` - 127 edges
3. `CanonicalWriter` - 113 edges
4. `SyncManifest` - 94 edges
5. `Chunk` - 83 edges
6. `ManifestEntry` - 82 edges
7. `History` - 79 edges
8. `Boundary` - 78 edges
9. `CompletedCycles` - 75 edges
10. `SubServer` - 75 edges

## Surprising Connections (you probably didn't know these)
- `Exchange` --references--> `CoWorldPackets`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Compatibility and cache validity` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Hello validation and cache handoff` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Packet and component responsibilities` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- ``subTickCount`` --references--> `TransferUnit`  [INFERRED]
  docs/adapter.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/types/TransferUnit.java

## Import Cycles
- None detected.

## Communities (287 total, 159 thin omitted)

### Community 0 - "Limits"
Cohesion: 0.13
Nodes (3): CanonicalNbt, Limits, CanonicalReaderTest

### Community 1 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.06
Nodes (20): OneShotAccess, AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, OneShotStateMixin, PiglinAiMixin (+12 more)

### Community 3 - "CoWorldServer"
Cohesion: 0.09
Nodes (22): CoWorldClientClient, CoWorldCommon, CoWorldServer, Logging plan, Client package, Common package, Folder structure, Notes (+14 more)

### Community 4 - "LedgerBackedArbitrationTest"
Cohesion: 0.05
Nodes (23): ArbitrationRoundReservations, Round, ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY (+15 more)

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.13
Nodes (3): BlockEntityCapture, PistonState, BlockEntityCaptureTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "java.io.DataOutput"
Cohesion: 0.14
Nodes (4): ValueCodec<Chunk>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

### Community 9 - "Single implementation list"
Cohesion: 0.10
Nodes (21): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+13 more)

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
Cohesion: 0.17
Nodes (4): CacheUseIndex, AtomicMove, SpaceProbe, State

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.16
Nodes (5): InputSnapshotCodec, Decoded, Limits, ValueCodec, InputSnapshotCodecTest

### Community 15 - "net.minecraft.network.FriendlyByteBuf"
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
Cohesion: 0.20
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

### Community 20 - "Decline"
Cohesion: 0.13
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Border-only connection detection"
Cohesion: 0.22
Nodes (9): Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Dependency-rule requirements, Minimum detector validation cases, Purpose, Redstone, Topology changes and moving machines (+1 more)

### Community 23 - "Owner"
Cohesion: 0.15
Nodes (15): ConsolidationAttempts, CancelEvidence, CommitPlan, Endpoint, Group, Id, NativeCommit, Progress (+7 more)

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

### Community 32 - "ManifestBuilder"
Cohesion: 0.10
Nodes (12): SimpleFileVisitor<>, SimpleFileVisitor<>, ManifestBuilder, ChangedDuringBuildException, EntryBudget, EntrySink, FileHasher, Stamp (+4 more)

### Community 33 - "OwnershipLedger"
Cohesion: 0.08
Nodes (22): Cancellation, ConsolidationCancellationWork, OwnershipLedger, Abort, Attempt, Chunk, Commit, ConsolidationOccupancy (+14 more)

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

### Community 39 - "FinalState"
Cohesion: 0.15
Nodes (6): Disarmed, Resumed, Boundary, FinalState, ConsolidationCancellationWorkTest, LedgerOwnerLookupTest

### Community 40 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.05
Nodes (26): Group, Ownership, Phase, ACTIVE, COMPLETE, GRACE, RECOVERY, RETURNING (+18 more)

### Community 41 - "Assignment"
Cohesion: 0.08
Nodes (13): CrossingPredictor, Assignment, OwnerLookup, Position, LedgerOwnerLookup, PlayerAuthorityTracker, StandbyChange, TickCompletion (+5 more)

### Community 42 - ".accepts"
Cohesion: 0.11
Nodes (4): CacheDeclaration, CacheDeclarationTest, Check, 9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)

### Community 43 - "Multi-client arbitration"
Cohesion: 0.33
Nodes (6): Distance and simultaneous claims, Eligible claims, How it interacts with the rest, Multi-client arbitration, The rule, What it's for

### Community 44 - "Player border handover"
Cohesion: 0.33
Nodes (6): Crossing tick, Ownership borders, Player border handover, Preparation, Teleport, What players see

### Community 45 - "Rejoin"
Cohesion: 0.33
Nodes (6): Active area and hashes, Canonical chunk hash, format 1, Compatibility, Purpose, Rejoin, Snapshot adapter schema status

### Community 46 - ".forSave"
Cohesion: 0.12
Nodes (4): WorldRoot, WorldRoots, WorldManifestTest, WorldRootsTest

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
Cohesion: 0.07
Nodes (4): CoWorldConfig, CoWorldConfigTest, Setting, VanillaDirectedSignalRuleTest

### Community 53 - "RngCaptureTest"
Cohesion: 0.05
Nodes (11): RngCapture, Partition, Partitions, PartitionState, PositionRandom, State, ChunkSnapshotCaptureTest, RngCaptureTest (+3 more)

### Community 54 - "BrainCapture"
Cohesion: 0.09
Nodes (5): BrainCapture, LiveMemories, EntityMemoryCapture, Binding, MovementBehaviorCapture

### Community 55 - "Frontier"
Cohesion: 0.19
Nodes (4): Suppressed, Scope, Frontier, ConsolidationAttemptLedgerTest

### Community 56 - ".committedBytes"
Cohesion: 0.13
Nodes (4): CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsageTest

### Community 57 - ".around"
Cohesion: 0.16
Nodes (3): TpsGuard, TpsGuardTest, ActiveCacheAreaTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.18
Nodes (5): ResidentChunkDeltaBinding, Change, Claim, Receipt, ResidentChunkDeltaBindingTest

### Community 59 - "Frontier"
Cohesion: 0.11
Nodes (7): Boundary, Chunk, Frontier, Result, ResidentOutputCycleFacts, Facts, FixedChunkCycleFactsTest

### Community 61 - "Attempt"
Cohesion: 0.06
Nodes (24): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+16 more)

### Community 63 - "CycleEnvelopeCodec"
Cohesion: 0.15
Nodes (4): Change, Target, CycleEnvelopeCodec, Limits

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.10
Nodes (6): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 70 - ".reason"
Cohesion: 0.08
Nodes (10): ClientSyncReceiver, ExecutionRoot, ExecutionSnapshot, SelectedRoots, ClientSyncReceiverTest, Setup, Fixtures, ManifestBuilderTest (+2 more)

### Community 71 - ".field"
Cohesion: 0.08
Nodes (6): AdapterAccessor, MethodAccessor, Mismatch, Timing, AdapterAccessorTest, Fixture

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.09
Nodes (12): Pin, ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE (+4 more)

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.19
Nodes (3): ServerSyncCoordinator, Session, ServerSyncCoordinatorTest

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.16
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 78 - "Boundary"
Cohesion: 0.09
Nodes (5): Boundary, Scope, ChunkCatchUpSession, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 79 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 82 - "ResidentChunkSourceDriver"
Cohesion: 0.13
Nodes (10): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+2 more)

### Community 85 - "Position"
Cohesion: 0.10
Nodes (17): Bands, Position, UnsupportedDependency, Dependency, Node, NodeType, BLOCK, VIRTUAL_QC (+9 more)

### Community 87 - "ResidentBorderBandCaptureTest"
Cohesion: 0.20
Nodes (3): ResidentBorderBandCapture, Request, ResidentBorderBandCaptureTest

### Community 89 - "Footprint"
Cohesion: 0.12
Nodes (4): Footprint, Move, NativePistonProposalAdapterTest, VanillaPistonMoveFootprintTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.31
Nodes (7): ChunkCatchUp, Delta, ChunkDeltaReceiver, Decision, Entry, Pending, Stalled

### Community 91 - "Classified"
Cohesion: 0.12
Nodes (15): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+7 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.07
Nodes (27): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Encoding and restore, Entities and AI, `extra.block_events`, Fail-closed rules (+19 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.15
Nodes (10): InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY, RETIRED (+2 more)

### Community 97 - "SyncManifest"
Cohesion: 0.10
Nodes (5): ManifestEntry, RuntimeArtifact, SyncManifest, ManifestEntryTest, SyncManifestTest

### Community 98 - "History"
Cohesion: 0.08
Nodes (21): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+13 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 103 - ".end"
Cohesion: 0.10
Nodes (3): ExtraCapture, BlockCaptureTest, ExtraCaptureTest

### Community 104 - ".refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished"
Cohesion: 0.18
Nodes (5): ChunkLightRestore, Layer, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 105 - "SyncIdentity"
Cohesion: 0.15
Nodes (8): CacheEvictionOrder, Ranked, UseReader, SyncIdentity, ModStateVetoEvidence, Applicability, Scope, ModStateVetoEvidenceTest

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - "CoWorldLog"
Cohesion: 0.11
Nodes (9): CoWorldLog, CoWorldLog, CoWorldLogTest, Capture and restore, Exact encoding, Partition model, `random` compound, Tests (+1 more)

### Community 109 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 111 - "ResidentChunkLightBoundary.java"
Cohesion: 0.19
Nodes (3): ResidentChunkLightBoundary, Access, View

### Community 112 - "ClientSyncBridge"
Cohesion: 0.10
Nodes (8): ClientNetworkBridge, ClientSyncBridge, Play, Retention, ClientSettings, HelloSender, ClientSyncBridgeTest, Link

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 119 - "ConsolidationScopeProjectionTest"
Cohesion: 0.22
Nodes (3): ConsolidationScopeProjection, HeldMember, ConsolidationScopeProjectionTest

### Community 120 - ".resolve"
Cohesion: 0.11
Nodes (13): EntityGroupMath, Component, Leash, Node, Position, Riding, Topology, EntityOwnershipTracker (+5 more)

### Community 121 - "org.junit.jupiter.api.Test"
Cohesion: 0.06
Nodes (6): CycleResendHistoryTest, NativeScheduledTickBoundaryTest, ProtocolVersionTest, CacheUseIndexTest, ExecutionSourceTest, ResidentPositionCoverageTest

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 126 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.10
Nodes (7): NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkSourceTrack, Started, CoWorldLog

### Community 127 - "net.minecraft.core.BlockPos"
Cohesion: 0.08
Nodes (16): ChestInventoryRestore, ResidentChunkBlockRestore, ResidentChunkSnapshotInstall, ExpectedBaseline, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows (+8 more)

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - "SyncAdmission"
Cohesion: 0.09
Nodes (10): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+2 more)

### Community 134 - "CycleResendAdmissionTest"
Cohesion: 0.18
Nodes (3): CycleResendHistory, Batch, CycleResendAdmissionTest

### Community 135 - "Chunk"
Cohesion: 0.09
Nodes (27): ConsolidationReservations, BorderBandIndex, Boundary, Chunk, Detection, Revision, Status, MISSING (+19 more)

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.16
Nodes (7): FixedChunkCycleRetention, Result, ScopeState, CHANGING, FIXED_ACTIVE, PAUSED, FixedChunkCycleRetentionTest

### Community 140 - "InputScope"
Cohesion: 0.23
Nodes (4): InputDelivery, InputScope, InputSequencer, Action

### Community 143 - ".stage"
Cohesion: 0.11
Nodes (6): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, BlockSnapshotRestoreTest, ChunkSectionRestoreTest, HolderOwner<>

### Community 145 - ".loadManifest"
Cohesion: 0.13
Nodes (5): AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

### Community 146 - "arraylist"
Cohesion: 0.03
Nodes (3): FieldAccessor, BlockSnapshotRestore, SnapshotArmorStandRestore

### Community 149 - "PublishedLightGate"
Cohesion: 0.14
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 163 - "ServerSyncCoordinator.java"
Cohesion: 0.04
Nodes (6): CoWorldDefaults, ProtocolVersion, SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart

### Community 164 - "ChunkHashComparerTest"
Cohesion: 0.12
Nodes (11): ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP, Frontier (+3 more)

### Community 166 - "CompositeBehaviorMixin.java"
Cohesion: 0.09
Nodes (6): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 181 - "java.nio.file.SecureDirectoryStream"
Cohesion: 0.19
Nodes (4): CacheEvictionFlow, Pass, Settlement, CacheEvictionInventory

### Community 182 - ".preflight"
Cohesion: 0.17
Nodes (8): NativePistonProposalAdapter, Proposal, ResidentPositionCoverage, Candidate, Proof, VanillaPistonMoveFootprint, Refused, Result

### Community 187 - ".stage"
Cohesion: 0.20
Nodes (3): ChunkTerrainRestore, Staged, ChunkTerrainRestoreTest

### Community 203 - "InputFrontierBindingTest"
Cohesion: 0.25
Nodes (4): InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest

### Community 205 - ".replaceAtPausedTickTail"
Cohesion: 0.24
Nodes (3): ResidentChunkMetadataRestore, MapRows, ResidentChunkMetadataRestoreTest

### Community 207 - "TransferUnit"
Cohesion: 0.23
Nodes (4): TransferUnit, Committed, Ownership, TransferUnitTest

### Community 208 - "OneShotFixture"
Cohesion: 0.07
Nodes (3): DoorInteraction, OneShotCapture, OneShotFixture

### Community 210 - ".stage"
Cohesion: 0.34
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 211 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 215 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 217 - "CompoundFrame"
Cohesion: 0.21
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 239 - "SnapshotEntityGraph"
Cohesion: 0.31
Nodes (3): SnapshotEntityGraph, Member, Row

### Community 251 - "AdmittedDelta"
Cohesion: 0.16
Nodes (7): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 255 - "ResidentChunkDeltaInstall"
Cohesion: 0.29
Nodes (4): ResidentChunkDeltaInstall, SlotState, ANDESITE, STONE

### Community 257 - "NativeSchedulerEligibility"
Cohesion: 0.33
Nodes (6): NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS, NOT_RESIDENT, WRONG_THREAD

### Community 267 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 278 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 279 - ".view"
Cohesion: 0.17
Nodes (3): MemberView, UnitView, OwnershipLedgerTest

### Community 281 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 283 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 287 - "ConsolidationHold"
Cohesion: 0.12
Nodes (11): ConsolidationReadiness, HistoryBoundary, Observation, PreparedRoster, Receipt, ConsolidationHold, ConsolidationStopProposal, ReadinessBinding (+3 more)

## Knowledge Gaps
- **112 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+107 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 824 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **159 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `TransferUnit` to `LedgerBackedArbitrationTest`, `Owner`, `OwnershipLedger`, `TopologyChangeDecisionTest`, `FinalState`, `net.minecraft.world.level.ChunkPos`, `Assignment`, `Frontier`, `Attempt`, `assertequals`, `HandBackTrackerTest`, `AdapterManifestTest`, `list`, `ConsolidationCornerReservationCompositionTest`, `Classified`, `Snapshot adapter`, `SyncIdentity`, `ConsolidationScopeProjectionTest`, `net.minecraft.world.level.chunk.LevelChunk`, `net.minecraft.core.BlockPos`, `Chunk`, `arraylist`, `ConsolidationSourcePlannerTest`, `ConsolidationStopProposalTest`, `ConsolidationReadinessTest`, `SnapshotEntityGraph`, `SnapshotEntityGraphTest`, `.view`, `ConsolidationHold`?**
  _High betweenness centrality (0.032) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _112 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Limits` be split into smaller, more focused modules?**
  _Cohesion score 0.13118279569892474 - nodes in this community are weakly interconnected._
- **Why does `CacheDeclaration` connect `.accepts` to `net.minecraft.network.FriendlyByteBuf`, `Technical Plan (Architecture)`, `assertequals`, `CoWorldPackets`, `SyncManifest`, `ClientSyncBridge`, `Handshake`?**
  _High betweenness centrality (0.022) - this node is a cross-community bridge._
- **Should `org.spongepowered.asm.mixin.Mixin` be split into smaller, more focused modules?**
  _Cohesion score 0.062454212454212454 - nodes in this community are weakly interconnected._
- **Why does `CanonicalWriter` connect `CanonicalWriter` to `Limits`, `RngCaptureTest`, `ScheduledTickCapture`, `list`, `.end`, `.refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished`, `ResidentChunkLightBoundary.java`, `net.minecraft.world.level.chunk.LevelChunk`, `CanonicalWriterTest`, `CompoundFrame`, `.capture`?**
  _High betweenness centrality (0.019) - this node is a cross-community bridge._