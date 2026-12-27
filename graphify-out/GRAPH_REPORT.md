# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 349 files · ~214,645 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 5939 nodes · 22480 edges · 285 communities (130 shown, 155 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 2154 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `4b995d4b`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- Limits
- org.spongepowered.asm.mixin.injection.Inject
- coremodel.md
- CoWorldCommon
- LedgerBackedArbitrationTest
- with
- BlockEntityCapture
- steps
- net.minecraft.nbt.CompoundTag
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
- AdapterManifestTest
- PingProber
- CoWorld
- ClientSyncBridge
- OwnershipLedger
- TopologyChangeDecisionTest
- SyncAttemptTest
- release_app.py
- Technical Plan (Architecture)
- Delta sync
- CycleEnvelopeCodec
- list
- Assignment
- .rejects
- Multi-client arbitration
- Player border handover
- Rejoin
- uuid
- Disconnect
- Server configuration
- Entity handover
- .revisionId
- VanillaDirectedSignalRuleTest
- org.apache.commons.lang3.mutable.MutableInt
- RngCaptureTest
- net.minecraft.world.entity.Entity
- CanonicalWriter
- .committedBytes
- .around
- ResidentChunkDeltaBindingTest
- FixedChunkCycleFactsTest
- org.spongepowered.asm.mixin.Mixin
- Attempt
- assertequals
- .stage
- HandBackTrackerTest
- ScheduledTickCapture
- .loadOrCreate
- .project
- Chunk
- .roots
- FieldAccessor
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
- OneShotFixture
- ResidentChunkSourceTrack
- Position
- ConsolidationCornerReservationCompositionTest
- FixedChunkCycleEnvelopeTest
- CachePublisher
- ObservedStopProjectionTest
- ChunkDeltaReceiver
- Classified
- release.yml
- CompletedCyclesTest
- Snapshot adapter
- AdmittedDeltaTest
- InputReplayWindow
- SyncManifest
- History
- CoWorld release App rollout
- BackgroundSyncQueueTest
- ExtraCapture
- ResidentChunkLightBoundary.java
- ModStateVetoEvidenceTest
- plan
- stage
- CoWorldLog
- Refusal
- Bugs
- MultiBorderPreviewTest
- ClientSyncBridgeTest
- SourceHandoverFenceTest
- VillagerBehaviorCapture
- AdapterManifestLoader.java
- Raw
- BlockEventCapture
- ConsolidationScopeProjectionTest
- .resolve
- ConsolidationStopProposalTest
- net.minecraft.world.level.ChunkPos
- Hosted release App pilot proposal, not started
- SensingCaptureTest.java
- Ownership
- NativeTailCapture
- OneShotAccess
- CoWorld Handshake
- ExecutionSource
- .project
- .field
- .writeValue
- CycleResendAdmissionTest
- VanillaObserverRearNotificationRuleTest
- .register
- RedstoneSetGraphTest
- NavigationCapture
- FixedChunkCycleRetentionTest
- InputScope
- .loadManifest
- .vetoes
- ChunkSectionRestoreTest
- Reader
- .checkStandaloneData
- .read
- .installFirstAtPausedTickTail
- ConsolidationSourcePlannerTest
- CoWorldPackets
- ManifestBuilder
- ChunkHashComparerTest
- org.junit.jupiter.api.Test
- CompositeBehaviorMixin.java
- SnapshotArmorStandRestore.java
- Phase
- ConsolidationCancellationWorkTest
- NativePistonProposalAdapter.java
- CancelStatus
- TokenBucketTest
- Chunk
- CanonicalNbtTest
- ConnectionSendMixin.java
- ResidentBorderBandCaptureTest
- .prepare
- net.minecraft.world.level.chunk.LevelChunk
- CoWorldServer
- PiglinAiMixin.java
- Boundary
- VanillaObserverRuleTest
- PathCapture
- Handshake
- SyncWireTest
- SessionManager
- HistoryBoundary
- TokenBucket
- State
- .bind
- .add
- AdapterManifestException
- .requireConsistent
- env
- SyncIdentity
- net.minecraft.world.entity.LivingEntity
- check
- .view
- SnapshotEntityGraphTest
- .applyNextAtPausedTickTail
- land
- Phase
- ConsolidationHold

## God Nodes (most connected - your core abstractions)
1. `TransferUnit` - 180 edges
2. `OwnershipLedger` - 127 edges
3. `CanonicalWriter` - 113 edges
4. `SyncManifest` - 94 edges
5. `ManifestEntry` - 83 edges
6. `Chunk` - 82 edges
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

## Communities (285 total, 155 thin omitted)

### Community 0 - "Limits"
Cohesion: 0.13
Nodes (3): CanonicalReader, Limits, CanonicalReaderTest

### Community 1 - "org.spongepowered.asm.mixin.injection.Inject"
Cohesion: 0.17
Nodes (4): AcquirePoiMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 2 - "coremodel.md"
Cohesion: 0.33
Nodes (3): How a test looks, Testing, CoWorld

### Community 3 - "CoWorldCommon"
Cohesion: 0.09
Nodes (19): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Server ownership tests, Server package, Shared tests (+11 more)

### Community 4 - "LedgerBackedArbitrationTest"
Cohesion: 0.05
Nodes (23): ArbitrationRoundReservations, Round, ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY (+15 more)

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.07
Nodes (7): BlockEntityCapture, PistonState, ChestInventoryRestore, ChunkBlockEntityRestore, BlockEntityCaptureTest, ChestInventoryRestoreTest, ChunkBlockEntityRestoreTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.10
Nodes (4): EntityCapture, CreeperSwelling, Overlay, EntityCaptureTest

### Community 9 - "Single implementation list"
Cohesion: 0.09
Nodes (22): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+14 more)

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
Cohesion: 0.13
Nodes (5): CacheUseIndex, AtomicMove, SpaceProbe, State, SyncAllowance

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.10
Nodes (8): InputSnapshotCodec, Decoded, Limits, ValueCodec, InputSnapshotCodecTest, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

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
Cohesion: 0.22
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

### Community 23 - "Owner"
Cohesion: 0.17
Nodes (13): ConsolidationAttempts, CommitPlan, Endpoint, Group, Id, NativeCommit, Progress, Source (+5 more)

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "BrainCaptureTest"
Cohesion: 0.09
Nodes (6): Prepared, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 27 - "PingProber"
Cohesion: 0.14
Nodes (4): HandshakeHandler, PingProber, Echo, Pending

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - "ClientSyncBridge"
Cohesion: 0.18
Nodes (4): ClientNetworkBridge, ClientSyncBridge, Play, Retention

### Community 33 - "OwnershipLedger"
Cohesion: 0.15
Nodes (15): OwnershipLedger, Abort, Attempt, Boundary, Chunk, Commit, Committed, Fence (+7 more)

### Community 34 - "TopologyChangeDecisionTest"
Cohesion: 0.16
Nodes (8): Outcome, CLASSIFIED, INCOMPLETE_SAMPLE, RESERVED, STALE_SAMPLE, UNRESOLVED_TOPOLOGY, Result, TopologyChangeDecisionTest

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
Cohesion: 0.14
Nodes (6): Change, Group, Target, CycleEnvelopeCodec, Envelope, Limits

### Community 41 - "Assignment"
Cohesion: 0.07
Nodes (14): CrossingPredictor, Assignment, OwnerLookup, Position, LedgerOwnerLookup, PlayerAuthorityTracker, StandbyChange, TickCompletion (+6 more)

### Community 42 - ".rejects"
Cohesion: 0.10
Nodes (4): CacheDeclaration, ManifestEntry, CacheDeclarationTest, ManifestEntryTest

### Community 43 - "Multi-client arbitration"
Cohesion: 0.33
Nodes (6): Distance and simultaneous claims, Eligible claims, How it interacts with the rest, Multi-client arbitration, The rule, What it's for

### Community 44 - "Player border handover"
Cohesion: 0.33
Nodes (6): Crossing tick, Ownership borders, Player border handover, Preparation, Teleport, What players see

### Community 45 - "Rejoin"
Cohesion: 0.33
Nodes (6): Active area and hashes, Canonical chunk hash, format 1, Compatibility, Purpose, Rejoin, Snapshot adapter schema status

### Community 46 - "uuid"
Cohesion: 0.03
Nodes (9): CoWorldDefaults, ProtocolVersion, SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart, SimpleFileVisitor<>, SyncAdmission (+1 more)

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
Cohesion: 0.09
Nodes (4): CoWorldConfig, CoWorldConfigTest, Setting, VanillaDirectedSignalRuleTest

### Community 52 - "org.apache.commons.lang3.mutable.MutableInt"
Cohesion: 0.18
Nodes (3): DoorInteraction, InteractWithDoorMixin, SetHiddenStateMixin

### Community 53 - "RngCaptureTest"
Cohesion: 0.05
Nodes (10): RngCapture, Partition, Partitions, PartitionState, PositionRandom, State, RngCaptureTest, LegacyRandomSource (+2 more)

### Community 54 - "net.minecraft.world.entity.Entity"
Cohesion: 0.11
Nodes (4): BrainCapture, LiveMemories, EntityMemoryCapture, Binding

### Community 55 - "CanonicalWriter"
Cohesion: 0.10
Nodes (3): BlockCapture, CanonicalWriter, BlockCaptureTest

### Community 56 - ".committedBytes"
Cohesion: 0.14
Nodes (4): CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsageTest

### Community 57 - ".around"
Cohesion: 0.16
Nodes (3): TpsGuard, TpsGuardTest, ActiveCacheAreaTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.19
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "FixedChunkCycleFactsTest"
Cohesion: 0.14
Nodes (3): Boundary, Facts, FixedChunkCycleFactsTest

### Community 60 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.11
Nodes (11): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetWalkTargetFromBlockMemoryMixin, SetWalkTargetFromLookTargetMixin (+3 more)

### Community 61 - "Attempt"
Cohesion: 0.22
Nodes (6): SourceHandoverFence, Attempt, Boundary, Cancellation, Entry, Frontier

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.08
Nodes (7): ChunkSnapshotCapture, NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 69 - "Chunk"
Cohesion: 0.10
Nodes (21): ConsolidationReservations, BorderBandIndex, Boundary, Chunk, Detection, Revision, Status, MISSING (+13 more)

### Community 70 - ".roots"
Cohesion: 0.14
Nodes (7): ExecutionRoot, ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 71 - "FieldAccessor"
Cohesion: 0.07
Nodes (8): AdapterAccessor, FieldAccessor, MethodAccessor, Mismatch, MovementBehaviorCapture, Timing, AdapterAccessorTest, Fixture

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.10
Nodes (12): Pin, ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE (+4 more)

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.18
Nodes (3): ServerSyncCoordinator, Session, ServerSyncCoordinatorTest

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.16
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 79 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 80 - ".reason"
Cohesion: 0.10
Nodes (4): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest, SyncAdmissionTest

### Community 82 - "ResidentOutputCycleFactsTest"
Cohesion: 0.06
Nodes (13): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+5 more)

### Community 85 - "Position"
Cohesion: 0.09
Nodes (10): Bands, Position, UnsupportedDependency, Dependency, Rule, VanillaDirectedSignalRule, VanillaObserverRearNotificationRule, VanillaObserverRule (+2 more)

### Community 88 - "CachePublisher"
Cohesion: 0.15
Nodes (3): CachePublisher, SimpleFileVisitor<>, CachePublisherTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.11
Nodes (14): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED, ChunkDeltaReceiver (+6 more)

### Community 91 - "Classified"
Cohesion: 0.17
Nodes (13): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+5 more)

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
Cohesion: 0.13
Nodes (3): RuntimeArtifact, SyncManifest, SyncManifestTest

### Community 98 - "History"
Cohesion: 0.07
Nodes (26): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+18 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 104 - "ResidentChunkLightBoundary.java"
Cohesion: 0.06
Nodes (13): ChunkLightRestore, Layer, PublishedLightGate, Access, Busy, ResidentChunkLightBoundary, Access, View (+5 more)

### Community 105 - "ModStateVetoEvidenceTest"
Cohesion: 0.26
Nodes (4): ModStateVetoEvidence, Applicability, Scope, ModStateVetoEvidenceTest

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - "CoWorldLog"
Cohesion: 0.09
Nodes (9): CoWorldLog, CoWorldLog, CoWorldLogTest, Capture and restore, Exact encoding, Partition model, `random` compound, Tests (+1 more)

### Community 109 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 119 - "ConsolidationScopeProjectionTest"
Cohesion: 0.22
Nodes (4): Scope, ConsolidationScopeProjection, HeldMember, ConsolidationScopeProjectionTest

### Community 120 - ".resolve"
Cohesion: 0.11
Nodes (13): EntityGroupMath, Component, Leash, Node, Position, Riding, Topology, EntityOwnershipTracker (+5 more)

### Community 122 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.05
Nodes (34): TransferUnit, Phase, ACTIVE, COMPLETE, GRACE, RECOVERY, RETURNING, CancelEvidence (+26 more)

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - "Ownership"
Cohesion: 0.20
Nodes (4): Suppressed, Reclaim, Ownership, ConsolidationAttemptLedgerTest

### Community 126 - "NativeTailCapture"
Cohesion: 0.30
Nodes (4): NativeTailCapture, Cancellation, Captured, Pending

### Community 127 - "OneShotAccess"
Cohesion: 0.15
Nodes (3): OneShotAccess, OneShotStateMixin, SetClosestHomeAsWalkTargetMixin

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - "ExecutionSource"
Cohesion: 0.12
Nodes (4): ExecutionSource, FrozenExecutionSource, PartSource, SyncFailure

### Community 130 - ".project"
Cohesion: 0.25
Nodes (3): StoppedReceipt, ObservedStopProjection, StopAttemptBinding

### Community 131 - ".field"
Cohesion: 0.09
Nodes (3): GoalCoverage, GoalField, GoalCoverageTest

### Community 134 - "CycleResendAdmissionTest"
Cohesion: 0.18
Nodes (3): CycleResendHistory, Batch, CycleResendAdmissionTest

### Community 136 - ".register"
Cohesion: 0.23
Nodes (4): CoWorldClientClient, ClientSettings, HelloSender, Notes

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.19
Nodes (3): FixedChunkCycleRetention, Result, FixedChunkCycleRetentionTest

### Community 140 - "InputScope"
Cohesion: 0.23
Nodes (4): InputDelivery, InputScope, InputSequencer, Action

### Community 141 - ".loadManifest"
Cohesion: 0.28
Nodes (5): AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

### Community 143 - "ChunkSectionRestoreTest"
Cohesion: 0.06
Nodes (15): ChunkHeightmapRestore, Layer, ChunkSectionRestore, ChunkTerrainRestore, Staged, ResidentChunkBiomeRestore, Change, ResidentChunkMetadataRestore (+7 more)

### Community 149 - ".installFirstAtPausedTickTail"
Cohesion: 0.24
Nodes (6): ResidentChunkSnapshotInstall, ExpectedBaseline, Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks

### Community 161 - "CoWorldPackets"
Cohesion: 0.07
Nodes (3): CoWorldPackets, Check, CoWorldPacketsValidationTest

### Community 163 - "ManifestBuilder"
Cohesion: 0.15
Nodes (7): ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher, Stamp, UnsupportedEntryException

### Community 164 - "ChunkHashComparerTest"
Cohesion: 0.18
Nodes (10): ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP, Frontier (+2 more)

### Community 165 - "org.junit.jupiter.api.Test"
Cohesion: 0.05
Nodes (6): CycleResendHistoryTest, CanonicalWriterTest, ProtocolVersionTest, CacheUseIndexTest, SyncAllowanceTest, NativePistonProposalAdapterTest

### Community 166 - "CompositeBehaviorMixin.java"
Cohesion: 0.14
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 167 - "SnapshotArmorStandRestore.java"
Cohesion: 0.16
Nodes (4): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row

### Community 180 - "Phase"
Cohesion: 0.25
Nodes (8): Phase, ARMED, CANCEL_PENDING, CANCELED, OPEN, REVOKED, STOPPED, SUPPRESSED

### Community 181 - "ConsolidationCancellationWorkTest"
Cohesion: 0.29
Nodes (4): Disarmed, Resumed, ConsolidationCancellationWorkTest, Fixture

### Community 182 - "NativePistonProposalAdapter.java"
Cohesion: 0.07
Nodes (12): NativePistonProposalAdapter, Proposal, ResidentPositionCoverage, Candidate, Proof, VanillaPistonMoveFootprint, Footprint, Move (+4 more)

### Community 187 - "CancelStatus"
Cohesion: 0.40
Nodes (5): CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED, NEEDS_NATIVE

### Community 203 - "Chunk"
Cohesion: 0.20
Nodes (6): Chunk, InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest, ValueCodec<Chunk>

### Community 207 - "ResidentBorderBandCaptureTest"
Cohesion: 0.21
Nodes (3): ResidentBorderBandCapture, Request, ResidentBorderBandCaptureTest

### Community 209 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.06
Nodes (14): ResidentChunkBlockRestore, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow, TickRows (+6 more)

### Community 212 - "Boundary"
Cohesion: 0.10
Nodes (11): ChunkCatchUp, Boundary, Delta, Scope, ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED (+3 more)

### Community 215 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 239 - "HistoryBoundary"
Cohesion: 0.16
Nodes (7): ConsolidationReadiness, HistoryBoundary, Observation, PreparedRoster, Receipt, ConsolidationReadinessCompositionTest, ConsolidationReadinessTest

### Community 250 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 254 - ".add"
Cohesion: 0.09
Nodes (4): CanonicalNbt, CompoundFrame, Frame, ListFrame

### Community 267 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 268 - "SyncIdentity"
Cohesion: 0.13
Nodes (6): CacheEvictionInventory, CacheEvictionOrder, Ranked, UseReader, SyncIdentity, CacheEvictionInventoryTest

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.20
Nodes (3): VisibilityMemoryAccess, SetEntityLookTargetSometimesMixin, VisibilityMemoryMixin

### Community 278 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 279 - ".view"
Cohesion: 0.13
Nodes (10): ConsolidationOccupancy, MemberView, Reservation, ReservationStatus, ACTIVE, CANCELING, EXPIRED_PENDING_RETIREMENT, ReservationView (+2 more)

### Community 283 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 284 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 287 - "ConsolidationHold"
Cohesion: 0.11
Nodes (6): Cancellation, ConsolidationCancellationWork, ConsolidationHold, ConsolidationStopProposal, ReadinessBinding, ConsolidationReservationCompositionTest

## Knowledge Gaps
- **109 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+104 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 821 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **155 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `LedgerBackedArbitrationTest`, `AdapterManifestTest`, `OwnershipLedger`, `TopologyChangeDecisionTest`, `list`, `Assignment`, `uuid`, `Attempt`, `assertequals`, `HandBackTrackerTest`, `Chunk`, `.snapshotEnvelope`, `ConsolidationCornerReservationCompositionTest`, `ObservedStopProjectionTest`, `Classified`, `Snapshot adapter`, `ModStateVetoEvidenceTest`, `SourceHandoverFenceTest`, `ConsolidationScopeProjectionTest`, `ConsolidationStopProposalTest`, `Ownership`, `.vetoes`, `net.minecraft.nbt.Tag`, `.installFirstAtPausedTickTail`, `ConsolidationSourcePlannerTest`, `SnapshotArmorStandRestore.java`, `ConsolidationCancellationWorkTest`, `net.minecraft.world.level.chunk.LevelChunk`, `HistoryBoundary`, `.bind`, `.view`, `SnapshotEntityGraphTest`, `.applyNextAtPausedTickTail`, `ConsolidationHold`?**
  _High betweenness centrality (0.043) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _109 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Limits` be split into smaller, more focused modules?**
  _Cohesion score 0.1337126600284495 - nodes in this community are weakly interconnected._
- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldCommon`, `CoWorldLog`, `ChunkSectionRestoreTest`, `.installFirstAtPausedTickTail`?**
  _High betweenness centrality (0.037) - this node is a cross-community bridge._
- **Should `CoWorldCommon` be split into smaller, more focused modules?**
  _Cohesion score 0.09486166007905138 - nodes in this community are weakly interconnected._
- **Why does `CacheDeclaration` connect `.rejects` to `Single implementation list`, `net.minecraft.network.FriendlyByteBuf`, `Technical Plan (Architecture)`, `uuid`, `.register`, `CoWorldPackets`, `Handshake`?**
  _High betweenness centrality (0.028) - this node is a cross-community bridge._