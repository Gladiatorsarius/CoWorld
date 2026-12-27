# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 343 files · ~209,730 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 5808 nodes · 21790 edges · 280 communities (120 shown, 160 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 2072 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `2eb6cdbf`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- Limits
- SnapshotEnvelopeBatch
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
- SyncIdentity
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
- SubServer
- PingProber
- CoWorld
- ConsolidationAttemptLedgerTest
- Offer
- TopologyChangeDecisionTest
- SyncAttemptTest
- release_app.py
- Technical Plan (Architecture)
- Delta sync
- CycleEnvelopeCodec
- Assignment
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- EntityCaptureTest
- Disconnect
- Server configuration
- Entity handover
- AdapterAccessorTest
- VanillaDirectedSignalRuleTest
- net.minecraft.world.level.ChunkPos
- RngCaptureTest
- BrainCapture
- ExtraCapture
- .committedBytes
- .around
- ResidentChunkDeltaBindingTest
- FixedChunkCycleFactsTest
- org.spongepowered.asm.mixin.Mixin
- Attempt
- FieldAccessor
- CanonicalWriterTest
- HandBackTrackerTest
- ScheduledTickCapture
- .loadOrCreate
- .project
- Chunk
- .reason
- .field
- CycleEnvelopeCodecTest
- with
- SyncAttempt
- ServerSyncCoordinator
- ObservedStopProjectionTest
- AdapterManifestTest
- ChunkCatchUpSession
- SyncSendLedger
- .select
- InputWatermark
- CompletedCyclesTest
- .stage
- uuid
- Dependency
- ConsolidationCornerReservationCompositionTest
- FixedChunkCycleEnvelopeTest
- CachePublisher
- GoalCoverage
- ChunkDeltaReceiver
- Classified
- release.yml
- RuntimeArtifactSelectionTest.java
- Snapshot adapter
- AdmittedDeltaTest
- InputReplayWindow
- NativePistonProposalAdapterTest
- History
- CoWorld release App rollout
- BackgroundSyncQueueTest
- ResidentChunkLightBoundary.java
- PublishedLightGate
- ConsolidationStopProposalTest
- plan
- stage
- SourceHandoverFenceTest
- Refusal
- Bugs
- MultiBorderPreviewTest
- ClientSyncBridge
- AdmittedDelta
- VillagerBehaviorCapture
- HistoryBoundary
- Raw
- BlockEventCapture
- ConsolidationScopeProjectionTest
- .resolve
- .view
- .refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished
- Hosted release App pilot proposal, not started
- SensingCapture
- VanillaObserverRuleTest
- OneShotStateMixin.java
- CompositeBehaviorMixin.java
- CoWorld Handshake
- ExecutionSource
- CanonicalWriter
- .captureSelector
- java.io.DataOutput
- CycleResendAdmissionTest
- CanonicalNbtTest
- .requireConsistent
- RedstoneSetGraphTest
- NavigationCapture
- FixedChunkCycleRetentionTest
- InputScope
- .project
- CoWorldLog
- .capture
- Reader
- .checkStandaloneData
- net.minecraft.core.BlockPos
- SyncAllowance
- CycleResendHistory
- ConsolidationSourcePlannerTest
- net.minecraft.network.FriendlyByteBuf
- OneShotFixture
- ChunkHashComparerTest.java
- org.junit.jupiter.api.Test
- Phase
- SnapshotEntityGraph
- CanonicalReader
- Position
- .stage
- TokenBucketTest
- InputFrontierBindingTest
- net.minecraft.world.level.chunk.LevelChunk
- VanillaObserverRearNotificationRuleTest
- ObservedStopProjectionTest.java
- ResidentBorderBandCaptureTest
- .replaceAtPausedTickTail
- .stage
- LightChunkGetter
- env
- ResidentOutputCycleFactsTest
- PathCapture
- Handshake
- SyncWireTest
- Phase
- TransferUnit
- Phase
- `random` compound
- .bind
- check
- land
- State
- SnapshotEntityGraphTest
- CompoundFrame
- net.minecraft.world.entity.LivingEntity
- testing.md
- ManifestBuilder

## God Nodes (most connected - your core abstractions)
1. `TransferUnit` - 167 edges
2. `OwnershipLedger` - 124 edges
3. `CanonicalWriter` - 113 edges
4. `SyncManifest` - 94 edges
5. `ManifestEntry` - 83 edges
6. `Chunk` - 82 edges
7. `Boundary` - 78 edges
8. `History` - 75 edges
9. `Position` - 75 edges
10. `CompletedCycles` - 72 edges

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

## Communities (280 total, 160 thin omitted)

### Community 0 - "Limits"
Cohesion: 0.10
Nodes (8): Limits, ResidentChunkSnapshotInstall, ExpectedBaseline, CanonicalReaderTest, Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks

### Community 1 - "SnapshotEnvelopeBatch"
Cohesion: 0.10
Nodes (11): ResidentChunkBlockRestore, ResidentChunkMetadataRestore, MapRows, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata (+3 more)

### Community 3 - "CoWorldCommon"
Cohesion: 0.09
Nodes (19): CoWorldClientClient, CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server package (+11 more)

### Community 4 - "LedgerBackedArbitrationTest"
Cohesion: 0.07
Nodes (20): ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner (+12 more)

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
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Same-process mod environment, Start conditions, TPS guard

### Community 11 - "ResidentChunkDeltaBindingTest.java"
Cohesion: 0.08
Nodes (19): SlotState, ANDESITE, STONE, Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT (+11 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - "SyncIdentity"
Cohesion: 0.09
Nodes (8): CacheEvictionInventory, CacheEvictionOrder, Ranked, CacheUseIndex, State, SyncIdentity, CacheEvictionInventoryTest, CacheUseIndexTest

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.14
Nodes (5): InputSnapshotCodec, Decoded, Limits, ValueCodec, InputSnapshotCodecTest

### Community 15 - "HelloTest"
Cohesion: 0.07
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
Cohesion: 0.11
Nodes (18): ConsolidationAttempts, CancelEvidence, Disarmed, Resumed, Cancellation, CommitPlan, Endpoint, Group (+10 more)

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "BrainCaptureTest"
Cohesion: 0.09
Nodes (5): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "SubServer"
Cohesion: 0.13
Nodes (12): Phase, ACTIVE, COMPLETE, GRACE, RECOVERY, RETURNING, Boundary, Owner (+4 more)

### Community 27 - "PingProber"
Cohesion: 0.11
Nodes (5): HandshakeHandler, PingProber, Echo, Pending, SessionManager

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - "ConsolidationAttemptLedgerTest"
Cohesion: 0.20
Nodes (5): Suppressed, Reclaim, Scope, Frontier, ConsolidationAttemptLedgerTest

### Community 33 - "Offer"
Cohesion: 0.13
Nodes (6): Abort, Attempt, Commit, FinalState, Offer, OwnershipLedgerTest

### Community 34 - "TopologyChangeDecisionTest"
Cohesion: 0.17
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

### Community 41 - "Assignment"
Cohesion: 0.08
Nodes (12): CrossingPredictor, Assignment, OwnerLookup, Position, LedgerOwnerLookup, PlayerAuthorityTracker, StandbyChange, TickCompletion (+4 more)

### Community 42 - "SyncManifest"
Cohesion: 0.06
Nodes (7): CacheDeclaration, ManifestEntry, RuntimeArtifact, SyncManifest, CacheDeclarationTest, ManifestEntryTest, SyncManifestTest

### Community 43 - "Multi-client arbitration"
Cohesion: 0.33
Nodes (6): Distance and simultaneous claims, Eligible claims, How it interacts with the rest, Multi-client arbitration, The rule, What it's for

### Community 44 - "Player border handover"
Cohesion: 0.33
Nodes (6): Crossing tick, Ownership borders, Player border handover, Preparation, Teleport, What players see

### Community 45 - "Rejoin"
Cohesion: 0.33
Nodes (6): Active area and hashes, Canonical chunk hash, format 1, Compatibility, Purpose, Rejoin, Snapshot adapter schema status

### Community 47 - "Disconnect"
Cohesion: 0.40
Nodes (5): Cache reconciliation, Clean shutdown, Disconnect, Mid-transfer ownership, Ungraceful loss

### Community 48 - "Server configuration"
Cohesion: 0.50
Nodes (4): Admission and ownership, Performance and verification, Server configuration, Transfer and liveness

### Community 49 - "Entity handover"
Cohesion: 0.50
Nodes (4): Entity handover, Ownership and trigger, Related entities and block references, Tick ordering and state

### Community 50 - "AdapterAccessorTest"
Cohesion: 0.16
Nodes (3): MethodAccessor, AdapterAccessorTest, Fixture

### Community 51 - "VanillaDirectedSignalRuleTest"
Cohesion: 0.08
Nodes (4): CoWorldConfig, CoWorldConfigTest, Setting, VanillaDirectedSignalRuleTest

### Community 52 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.12
Nodes (10): ConsolidationReadiness, PreparedRoster, Chunk, Committed, ConsolidationHold, ConsolidationStopProposal, HeldMember, Ownership (+2 more)

### Community 53 - "RngCaptureTest"
Cohesion: 0.05
Nodes (11): RngCapture, Partition, Partitions, PartitionState, PositionRandom, State, ChunkSnapshotCaptureTest, RngCaptureTest (+3 more)

### Community 54 - "BrainCapture"
Cohesion: 0.09
Nodes (6): BrainCapture, LiveMemories, Prepared, EntityMemoryCapture, Binding, MovementBehaviorCapture

### Community 56 - ".committedBytes"
Cohesion: 0.14
Nodes (4): CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsageTest

### Community 57 - ".around"
Cohesion: 0.17
Nodes (3): TpsGuard, TpsGuardTest, ActiveCacheAreaTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.20
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 60 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.06
Nodes (21): OneShotAccess, AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, OneShotStateMixin, PiglinAiMixin (+13 more)

### Community 61 - "Attempt"
Cohesion: 0.22
Nodes (6): SourceHandoverFence, Attempt, Boundary, Cancellation, Entry, Frontier

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.09
Nodes (6): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 69 - "Chunk"
Cohesion: 0.09
Nodes (18): BorderBandIndex, Boundary, Chunk, Detection, Revision, Summary, Request, ConsolidationSourcePlanner (+10 more)

### Community 70 - ".reason"
Cohesion: 0.09
Nodes (10): ClientSyncReceiver, ExecutionRoot, ExecutionSnapshot, SelectedRoots, ClientSyncReceiverTest, ExecutionSourceTest, Setup, Fixtures (+2 more)

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.08
Nodes (12): Pin, ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE (+4 more)

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.15
Nodes (4): CoWorldServer, ServerSyncCoordinator, Session, ServerSyncCoordinatorTest

### Community 77 - "AdapterManifestTest"
Cohesion: 0.05
Nodes (9): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, SnapshotAdapter, Envelope (+1 more)

### Community 78 - "ChunkCatchUpSession"
Cohesion: 0.17
Nodes (5): ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 79 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 84 - "uuid"
Cohesion: 0.04
Nodes (8): CoWorldDefaults, ProtocolVersion, SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart, SimpleFileVisitor<>, SyncAdmission

### Community 85 - "Dependency"
Cohesion: 0.09
Nodes (9): Bands, UnsupportedDependency, Dependency, Rule, VanillaDirectedSignalRule, VanillaObserverRearNotificationRule, VanillaObserverRule, StateResolver (+1 more)

### Community 88 - "CachePublisher"
Cohesion: 0.14
Nodes (3): CachePublisher, SimpleFileVisitor<>, CachePublisherTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.26
Nodes (9): ChunkCatchUp, Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt (+1 more)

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

### Community 97 - "NativePistonProposalAdapterTest"
Cohesion: 0.11
Nodes (3): Move, NativePistonProposalAdapterTest, VanillaPistonMoveFootprintTest

### Community 98 - "History"
Cohesion: 0.05
Nodes (36): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+28 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 103 - "ResidentChunkLightBoundary.java"
Cohesion: 0.20
Nodes (3): ResidentChunkLightBoundary, Access, View

### Community 104 - "PublishedLightGate"
Cohesion: 0.13
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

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
Cohesion: 0.11
Nodes (8): ClientNetworkBridge, ClientSyncBridge, Play, Retention, ClientSettings, HelloSender, ClientSyncBridgeTest, Link

### Community 113 - "AdmittedDelta"
Cohesion: 0.18
Nodes (7): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.16
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 115 - "HistoryBoundary"
Cohesion: 0.22
Nodes (5): HistoryBoundary, Observation, Receipt, ConsolidationReadinessCompositionTest, ConsolidationReadinessTest

### Community 120 - ".resolve"
Cohesion: 0.09
Nodes (15): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+7 more)

### Community 121 - ".view"
Cohesion: 0.21
Nodes (3): ArbitrationRoundReservations, Round, ArbitrationRoundReservationsTest

### Community 122 - ".refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished"
Cohesion: 0.31
Nodes (4): ChunkLightRestore, Layer, ChunkLightRestoreTest, LightChunkGetter

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 127 - "CompositeBehaviorMixin.java"
Cohesion: 0.11
Nodes (6): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - "ExecutionSource"
Cohesion: 0.12
Nodes (4): ExecutionSource, FrozenExecutionSource, PartSource, SyncFailure

### Community 130 - "CanonicalWriter"
Cohesion: 0.08
Nodes (3): CanonicalNbt, CanonicalWriter, BlockCaptureTest

### Community 132 - "java.io.DataOutput"
Cohesion: 0.13
Nodes (4): CappedBytes, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

### Community 140 - "InputScope"
Cohesion: 0.26
Nodes (4): InputDelivery, InputScope, InputSequencer, Action

### Community 141 - ".project"
Cohesion: 0.25
Nodes (3): StoppedReceipt, ObservedStopProjection, StopAttemptBinding

### Community 142 - "CoWorldLog"
Cohesion: 0.11
Nodes (5): CoWorldLog, CoWorldLog, CoWorldLog, CoWorldLogTest, Verified native shape

### Community 163 - "OneShotFixture"
Cohesion: 0.07
Nodes (3): DoorInteraction, OneShotCapture, OneShotFixture

### Community 164 - "ChunkHashComparerTest.java"
Cohesion: 0.10
Nodes (13): CanonicalChunkHasher, ResidentChunkDeltaInstall, ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT (+5 more)

### Community 165 - "org.junit.jupiter.api.Test"
Cohesion: 0.06
Nodes (8): Boundary, Scope, CycleResendHistoryTest, ProtocolVersionTest, ChunkCatchUpSessionTest, ChunkCatchUpTest, ChunkDeltaReceiverTest, SyncAdmissionTest

### Community 166 - "Phase"
Cohesion: 0.25
Nodes (8): Phase, ARMED, CANCEL_PENDING, CANCELED, OPEN, REVOKED, STOPPED, SUPPRESSED

### Community 167 - "SnapshotEntityGraph"
Cohesion: 0.27
Nodes (3): SnapshotEntityGraph, Member, Row

### Community 182 - "Position"
Cohesion: 0.11
Nodes (16): Position, Status, MISSING, STALE, UNSUPPORTED, WORLD_UNSUPPORTED, NativePistonProposalAdapter, Proposal (+8 more)

### Community 187 - ".stage"
Cohesion: 0.24
Nodes (4): ChunkTerrainRestore, Staged, ChunkTerrainRestoreTest, `extra` chunk metadata

### Community 203 - "InputFrontierBindingTest"
Cohesion: 0.27
Nodes (4): InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest

### Community 204 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.10
Nodes (13): ChunkSnapshotCapture, NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkSourceTrack, Started, NativeSchedulerEligibility (+5 more)

### Community 206 - "ObservedStopProjectionTest.java"
Cohesion: 0.29
Nodes (5): CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED, NEEDS_NATIVE

### Community 207 - "ResidentBorderBandCaptureTest"
Cohesion: 0.07
Nodes (8): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, ResidentBorderBandCapture, BlockSnapshotRestoreTest, ChunkSectionRestoreTest, HolderOwner<>, ResidentBorderBandCaptureTest

### Community 210 - ".stage"
Cohesion: 0.34
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 212 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 213 - "ResidentOutputCycleFactsTest"
Cohesion: 0.06
Nodes (12): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+4 more)

### Community 215 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 220 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, PREPARING, READY, STOP_REQUESTED, STOPPED

### Community 239 - "TransferUnit"
Cohesion: 0.06
Nodes (31): TransferUnit, ConsolidationReservations, ConsolidationOccupancy, HELD, MemberView, INSTANCE, Reservation, ReservationStatus (+23 more)

### Community 243 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 250 - "`random` compound"
Cohesion: 0.40
Nodes (5): Capture and restore, Exact encoding, Partition model, `random` compound, Tests

### Community 254 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 255 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 256 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 267 - "CompoundFrame"
Cohesion: 0.23
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 279 - "ManifestBuilder"
Cohesion: 0.15
Nodes (7): ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher, Stamp, UnsupportedEntryException

## Knowledge Gaps
- **109 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+104 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 820 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **160 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `TransferUnit` to `Limits`, `SnapshotEnvelopeBatch`, `LedgerBackedArbitrationTest`, `OwnershipLedger`, `SubServer`, `ConsolidationAttemptLedgerTest`, `Offer`, `TopologyChangeDecisionTest`, `assertequals`, `net.minecraft.world.level.ChunkPos`, `Attempt`, `HandBackTrackerTest`, `Chunk`, `ObservedStopProjectionTest`, `AdapterManifestTest`, `uuid`, `ConsolidationCornerReservationCompositionTest`, `Classified`, `Snapshot adapter`, `ConsolidationStopProposalTest`, `SourceHandoverFenceTest`, `HistoryBoundary`, `.view`, `ConsolidationSourcePlannerTest`, `SnapshotEntityGraph`, `list`, `net.minecraft.world.level.chunk.LevelChunk`, `ObservedStopProjectionTest.java`, `.bind`, `SnapshotEntityGraphTest`?**
  _High betweenness centrality (0.032) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _109 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Limits` be split into smaller, more focused modules?**
  _Cohesion score 0.0975609756097561 - nodes in this community are weakly interconnected._
- **Why does `Snapshot adapter` connect `Snapshot adapter` to `Limits`, `coremodel.md`, `CoWorldCommon`, `.stage`, ``random` compound`?**
  _High betweenness centrality (0.027) - this node is a cross-community bridge._
- **Should `SnapshotEnvelopeBatch` be split into smaller, more focused modules?**
  _Cohesion score 0.0953058321479374 - nodes in this community are weakly interconnected._
- **Why does `CanonicalWriter` connect `CanonicalWriter` to `Limits`, `RngCaptureTest`, `CanonicalWriterTest`, `ScheduledTickCapture`, `RuntimeArtifactSelectionTest.java`, `ResidentChunkLightBoundary.java`, `BlockEventCapture`, `.refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished`, `.capture`, `net.minecraft.world.level.chunk.LevelChunk`, `CompoundFrame`?**
  _High betweenness centrality (0.022) - this node is a cross-community bridge._