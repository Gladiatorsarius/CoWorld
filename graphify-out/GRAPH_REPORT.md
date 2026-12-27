# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 343 files · ~209,398 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 5789 nodes · 21702 edges · 282 communities (126 shown, 156 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 2072 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `3b969bd6`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- .applyNextAtPausedTickTail
- net.minecraft.world.level.block.state.BlockState
- coremodel.md
- CoWorldServer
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
- net.minecraft.network.FriendlyByteBuf
- AGENTS.md
- pull_request_template.md
- Syncing order
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- Decline
- dry_run
- Border-only connection detection
- ConsolidationAttemptLedgerTest
- Ownership handover
- BrainCaptureTest
- ResidentBorderBandCaptureTest
- PingProber
- CoWorld
- ResidentOutputCycleFactsTest
- OwnershipLedger
- TopologyChangeDecisionTest
- SyncAttemptTest
- release_app.py
- CacheDeclarationTest
- Delta sync
- CycleEnvelopeCodec
- net.minecraft.nbt.Tag
- Assignment
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- list
- Disconnect
- Server configuration
- Entity handover
- AdapterAccessorTest
- org.junit.jupiter.params.ParameterizedTest
- ConsolidationHold
- RngCaptureTest
- BrainCapture
- ExtraCapture
- uuid
- .around
- ResidentChunkDeltaBindingTest
- FixedChunkCycleFactsTest
- org.spongepowered.asm.mixin.Mixin
- Attempt
- ServerSyncCoordinator.java
- CanonicalWriterTest
- HandBackTrackerTest
- ScheduledTickCapture
- .loadOrCreate
- .project
- Chunk
- .reason
- .end
- CycleEnvelopeCodecTest
- with
- SyncAttempt
- ServerSyncCoordinator
- Partitions
- AdapterManifestTest
- ChunkCatchUpSession
- .load
- .select
- InputWatermark
- CompletedCyclesTest
- .stage
- Position
- ConsolidationCornerReservationCompositionTest
- FixedChunkCycleEnvelopeTest
- CachePublisher
- GoalCoverage
- ChunkDeltaReceiver
- Classified
- release.yml
- ResidentChunkSourceOutputStagingTest
- Snapshot adapter
- AdmittedDeltaTest
- InputReplayWindow
- Footprint
- CompletedCycles
- CoWorld release App rollout
- BackgroundSyncQueueTest
- ResidentChunkLightBoundary.java
- PublishedLightGate
- ClientNetworkBridge.java
- plan
- stage
- CachePins
- Refusal
- Bugs
- MultiBorderPreviewTest
- ClientSyncBridge
- AdmittedDelta
- VillagerBehaviorCapture
- History
- Raw
- BlockEventCapture
- ConsolidationScopeProjectionTest
- .resolve
- ArbitrationRoundReservationsTest
- .refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished
- Hosted release App pilot proposal, not started
- SensingCapture
- .replaceAtPausedTickTail
- OneShotStateMixin
- CompositeBehaviorMixin.java
- CoWorld Handshake
- ExecutionSource
- CanonicalWriter
- .field
- InputSnapshotCodec.java
- CycleResendAdmissionTest
- CanonicalNbtTest
- org.junit.jupiter.api.Test
- RedstoneSetGraphTest
- NavigationCapture
- FixedChunkCycleRetentionTest
- InputScope
- .installFirstAtPausedTickTail
- CoWorldLog
- .captureAtTickTail
- Reader
- .checkStandaloneData
- net.minecraft.nbt.ListTag
- SyncAllowance
- .hash
- .view
- CoWorldPackets
- OneShotFixture
- ChunkHashComparerTest.java
- Boundary
- State
- SnapshotEntityGraph
- CanonicalReader
- net.minecraft.world.level.ChunkPos
- NativePistonProposalAdapter.java
- .stage
- TokenBucketTest
- InputFrontierBindingTest
- net.minecraft.world.level.chunk.LevelChunk
- VanillaObserverRearNotificationRuleTest
- .encode
- ChunkSectionRestoreTest
- ResidentChunkDeltaInstall.java
- .requireSamePlainMetadata
- .stage
- Logging
- env
- ResidentOutputCycleFactsTest.java
- PathCapture
- Handshake
- SyncWireTest
- NativeSchedulerEligibility
- SubServer
- Phase
- Publication
- .bind
- check
- land
- State
- SnapshotEntityGraphTest
- CompoundFrame
- UnknownRandomSource
- net.minecraft.world.entity.LivingEntity
- testing.md
- ManifestBuilder
- .get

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
- `Logging plan` --references--> `CoWorldCommon`  [INFERRED]
  docs/adapter.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java
- `11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create)` --references--> `CoWorldCommon`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java
- `Exchange` --references--> `CoWorldPackets`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Compatibility and cache validity` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- ``subTickCount`` --references--> `TransferUnit`  [INFERRED]
  docs/adapter.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/types/TransferUnit.java

## Import Cycles
- None detected.

## Communities (282 total, 156 thin omitted)

### Community 0 - ".applyNextAtPausedTickTail"
Cohesion: 0.13
Nodes (3): CanonicalNbt, Limits, CanonicalReaderTest

### Community 1 - "net.minecraft.world.level.block.state.BlockState"
Cohesion: 0.09
Nodes (9): ChestInventoryRestore, ResidentChunkBlockRestore, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow (+1 more)

### Community 3 - "CoWorldServer"
Cohesion: 0.16
Nodes (12): CoWorldCommon, CoWorldServer, Client package, Common package, Folder structure, Notes, Server package, One logger per module (+4 more)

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

### Community 8 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.09
Nodes (4): EntityCapture, CreeperSwelling, Overlay, EntityCaptureTest

### Community 9 - "Single implementation list"
Cohesion: 0.09
Nodes (22): 10. Probe echo in `ClientNetworkBridge.java`, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create), 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present) (+14 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Same-process mod environment, Start conditions, TPS guard

### Community 11 - "ResidentChunkDeltaBindingTest.java"
Cohesion: 0.10
Nodes (16): Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT, WRONG_SCOPE, Kind, ALREADY_APPLIED (+8 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - "SyncIdentity"
Cohesion: 0.11
Nodes (7): CacheEvictionInventory, CacheEvictionOrder, Ranked, CacheUseIndex, State, SyncIdentity, CacheEvictionInventoryTest

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.15
Nodes (5): InputSnapshotCodec, Decoded, Limits, ValueCodec, InputSnapshotCodecTest

### Community 15 - "net.minecraft.network.FriendlyByteBuf"
Cohesion: 0.06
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
Cohesion: 0.19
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

### Community 23 - "ConsolidationAttemptLedgerTest"
Cohesion: 0.09
Nodes (20): ConsolidationAttempts, CancelEvidence, Disarmed, Resumed, Suppressed, CommitPlan, Endpoint, Group (+12 more)

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "BrainCaptureTest"
Cohesion: 0.09
Nodes (6): Prepared, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "ResidentBorderBandCaptureTest"
Cohesion: 0.21
Nodes (3): ResidentBorderBandCapture, Request, ResidentBorderBandCaptureTest

### Community 27 - "PingProber"
Cohesion: 0.12
Nodes (5): HandshakeHandler, PingProber, Echo, Pending, SessionManager

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 33 - "OwnershipLedger"
Cohesion: 0.09
Nodes (19): OwnershipLedger, Abort, Attempt, Boundary, Chunk, Commit, Committed, Fence (+11 more)

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 37 - "CacheDeclarationTest"
Cohesion: 0.09
Nodes (14): CacheDeclaration, CacheDeclarationTest, 9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create), Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities (+6 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 39 - "CycleEnvelopeCodec"
Cohesion: 0.17
Nodes (4): Change, Target, CycleEnvelopeCodec, Limits

### Community 41 - "Assignment"
Cohesion: 0.08
Nodes (11): CrossingPredictor, Assignment, OwnerLookup, Position, PlayerAuthorityTracker, StandbyChange, TickCompletion, TickStart (+3 more)

### Community 42 - "SyncManifest"
Cohesion: 0.09
Nodes (5): ManifestEntry, RuntimeArtifact, SyncManifest, ManifestEntryTest, SyncManifestTest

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
Cohesion: 0.13
Nodes (4): MethodAccessor, Mismatch, AdapterAccessorTest, Fixture

### Community 52 - "ConsolidationHold"
Cohesion: 0.11
Nodes (9): Cancellation, ConsolidationReadiness, PreparedRoster, ConsolidationHold, ConsolidationStopProposal, HeldMember, Ownership, ReadinessBinding (+1 more)

### Community 54 - "BrainCapture"
Cohesion: 0.09
Nodes (5): BrainCapture, LiveMemories, EntityMemoryCapture, Binding, MovementBehaviorCapture

### Community 56 - "uuid"
Cohesion: 0.09
Nodes (5): SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart, SyncAdmission

### Community 57 - ".around"
Cohesion: 0.16
Nodes (3): TpsGuard, TpsGuardTest, ActiveCacheAreaTest

### Community 59 - "FixedChunkCycleFactsTest"
Cohesion: 0.14
Nodes (3): Boundary, Facts, FixedChunkCycleFactsTest

### Community 60 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.06
Nodes (20): OneShotAccess, AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, PiglinAiMixin, RandomStrollMixin (+12 more)

### Community 61 - "Attempt"
Cohesion: 0.06
Nodes (24): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+16 more)

### Community 62 - "ServerSyncCoordinator.java"
Cohesion: 0.06
Nodes (4): CoWorldDefaults, NativeScheduledTickBoundary, ProtocolVersion, CoWorldLog

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.09
Nodes (6): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 69 - "Chunk"
Cohesion: 0.09
Nodes (30): ConsolidationReservations, BorderBandIndex, Boundary, Chunk, Detection, Revision, Status, MISSING (+22 more)

### Community 70 - ".reason"
Cohesion: 0.08
Nodes (10): ClientSyncReceiver, ExecutionRoot, ExecutionSnapshot, SelectedRoots, ClientSyncReceiverTest, ExecutionSourceTest, Setup, Fixtures (+2 more)

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.12
Nodes (7): Pin, SyncAttempt, Guard, PreparedRevision, Transport, VerifiedRevision, WriteQueue

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.18
Nodes (3): ServerSyncCoordinator, Session, ServerSyncCoordinatorTest

### Community 76 - "Partitions"
Cohesion: 0.15
Nodes (4): Partition, Partitions, PartitionState, PositionRandom

### Community 77 - "AdapterManifestTest"
Cohesion: 0.05
Nodes (9): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, SnapshotAdapter, Envelope (+1 more)

### Community 78 - "ChunkCatchUpSession"
Cohesion: 0.14
Nodes (6): ResidentChunkDeltaBinding, ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 79 - ".load"
Cohesion: 0.17
Nodes (3): CoWorldConfig, CoWorldConfigTest, Setting

### Community 85 - "Position"
Cohesion: 0.07
Nodes (11): Bands, Position, UnsupportedDependency, Dependency, Rule, VanillaDirectedSignalRule, VanillaObserverRearNotificationRule, VanillaObserverRule (+3 more)

### Community 87 - "FixedChunkCycleEnvelopeTest"
Cohesion: 0.11
Nodes (7): FixedChunkCycleEnvelope, FixedChunkCycleFacts, ScopeState, CHANGING, FIXED_ACTIVE, PAUSED, FixedChunkCycleEnvelopeTest

### Community 88 - "CachePublisher"
Cohesion: 0.10
Nodes (3): CachePublisher, CachePublisherTest, CacheUsageTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.29
Nodes (8): Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt, Stalled

### Community 91 - "Classified"
Cohesion: 0.08
Nodes (20): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+12 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.07
Nodes (28): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Encoding and restore, Entities and AI, `extra.block_events`, Fail-closed rules (+20 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.18
Nodes (10): InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY, RETIRED (+2 more)

### Community 97 - "Footprint"
Cohesion: 0.12
Nodes (4): Footprint, Move, NativePistonProposalAdapterTest, VanillaPistonMoveFootprintTest

### Community 98 - "CompletedCycles"
Cohesion: 0.06
Nodes (24): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+16 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 103 - "ResidentChunkLightBoundary.java"
Cohesion: 0.19
Nodes (3): ResidentChunkLightBoundary, Access, View

### Community 104 - "PublishedLightGate"
Cohesion: 0.14
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 105 - "ClientNetworkBridge.java"
Cohesion: 0.16
Nodes (3): ClientNetworkBridge, ClientSettings, HelloSender

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - "CachePins"
Cohesion: 0.17
Nodes (5): CachePins, ExecutionFileInspection, Details, CacheEvictionOrderTest, CachePinsTest

### Community 109 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 112 - "ClientSyncBridge"
Cohesion: 0.15
Nodes (5): ClientSyncBridge, Play, Retention, ClientSyncBridgeTest, Link

### Community 113 - "AdmittedDelta"
Cohesion: 0.16
Nodes (7): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 115 - "History"
Cohesion: 0.14
Nodes (7): History, HistoryBoundary, Observation, Receipt, ConsolidationReadinessCompositionTest, ConsolidationReadinessTest, ConsolidationStopProposalTest

### Community 120 - ".resolve"
Cohesion: 0.09
Nodes (15): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+7 more)

### Community 121 - "ArbitrationRoundReservationsTest"
Cohesion: 0.19
Nodes (3): ArbitrationRoundReservations, Round, ArbitrationRoundReservationsTest

### Community 122 - ".refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished"
Cohesion: 0.18
Nodes (5): ChunkLightRestore, Layer, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - ".replaceAtPausedTickTail"
Cohesion: 0.24
Nodes (3): ResidentChunkMetadataRestore, MapRows, ResidentChunkMetadataRestoreTest

### Community 126 - "OneShotStateMixin"
Cohesion: 0.13
Nodes (3): DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 127 - "CompositeBehaviorMixin.java"
Cohesion: 0.10
Nodes (6): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - "ExecutionSource"
Cohesion: 0.12
Nodes (4): ExecutionSource, FrozenExecutionSource, PartSource, SyncFailure

### Community 132 - "InputSnapshotCodec.java"
Cohesion: 0.13
Nodes (3): InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

### Community 134 - "CycleResendAdmissionTest"
Cohesion: 0.18
Nodes (3): CycleResendHistory, Batch, CycleResendAdmissionTest

### Community 136 - "org.junit.jupiter.api.Test"
Cohesion: 0.07
Nodes (6): CycleResendHistoryTest, NativeScheduledTickBoundaryTest, ProtocolVersionTest, CacheUseIndexTest, ChunkCatchUpSessionTest, SyncAdmissionTest

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.19
Nodes (3): FixedChunkCycleRetention, Result, FixedChunkCycleRetentionTest

### Community 140 - "InputScope"
Cohesion: 0.19
Nodes (4): InputDelivery, InputScope, InputSequencer, Action

### Community 141 - ".installFirstAtPausedTickTail"
Cohesion: 0.22
Nodes (6): ResidentChunkSnapshotInstall, ExpectedBaseline, Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks

### Community 142 - "CoWorldLog"
Cohesion: 0.09
Nodes (10): CoWorldClientClient, CoWorldLog, CoWorldLog, CoWorldLogTest, Capture and restore, Exact encoding, Partition model, `random` compound (+2 more)

### Community 161 - "CoWorldPackets"
Cohesion: 0.07
Nodes (3): CoWorldPackets, Check, CoWorldPacketsValidationTest

### Community 164 - "ChunkHashComparerTest.java"
Cohesion: 0.17
Nodes (10): ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP, Frontier (+2 more)

### Community 165 - "Boundary"
Cohesion: 0.11
Nodes (4): Boundary, Scope, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 167 - "SnapshotEntityGraph"
Cohesion: 0.42
Nodes (3): SnapshotEntityGraph, Member, Row

### Community 181 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.07
Nodes (6): TransferUnit, RealServer, LedgerOwnerLookup, ActiveCacheArea, ChunkSnapshotCaptureTest, TransferUnitTest

### Community 182 - "NativePistonProposalAdapter.java"
Cohesion: 0.10
Nodes (9): NativePistonProposalAdapter, Proposal, ResidentPositionCoverage, Candidate, Proof, VanillaPistonMoveFootprint, Refused, Result (+1 more)

### Community 187 - ".stage"
Cohesion: 0.24
Nodes (4): ChunkTerrainRestore, Staged, ChunkTerrainRestoreTest, `extra` chunk metadata

### Community 203 - "InputFrontierBindingTest"
Cohesion: 0.25
Nodes (4): InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest

### Community 204 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.15
Nodes (6): NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkSourceTrack, Started

### Community 207 - "ChunkSectionRestoreTest"
Cohesion: 0.12
Nodes (5): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, ChunkSectionRestoreTest, HolderOwner<>

### Community 208 - "ResidentChunkDeltaInstall.java"
Cohesion: 0.25
Nodes (4): ResidentChunkDeltaInstall, SlotState, ANDESITE, STONE

### Community 210 - ".stage"
Cohesion: 0.34
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 211 - "Logging"
Cohesion: 0.33
Nodes (5): Levels, Logging, Rules, What goes at debug, What goes at normal

### Community 212 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 213 - "ResidentOutputCycleFactsTest.java"
Cohesion: 0.11
Nodes (12): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+4 more)

### Community 215 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 220 - "NativeSchedulerEligibility"
Cohesion: 0.25
Nodes (6): NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS, NOT_RESIDENT, WRONG_THREAD

### Community 239 - "SubServer"
Cohesion: 0.06
Nodes (34): Phase, ACTIVE, COMPLETE, GRACE, RECOVERY, RETURNING, ConsolidationOccupancy, HELD (+26 more)

### Community 243 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 250 - "Publication"
Cohesion: 0.50
Nodes (4): Publication, ACTIVE, COMMITTING, RETIRED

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
Cohesion: 0.21
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 279 - "ManifestBuilder"
Cohesion: 0.08
Nodes (12): SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<> (+4 more)

## Knowledge Gaps
- **109 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+104 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 819 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **156 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `.applyNextAtPausedTickTail`, `net.minecraft.world.level.block.state.BlockState`, `LedgerBackedArbitrationTest`, `ConsolidationAttemptLedgerTest`, `OwnershipLedger`, `TopologyChangeDecisionTest`, `ConsolidationHold`, `Attempt`, `ServerSyncCoordinator.java`, `HandBackTrackerTest`, `Chunk`, `AdapterManifestTest`, `assertequals`, `ConsolidationCornerReservationCompositionTest`, `Classified`, `Snapshot adapter`, `History`, `ArbitrationRoundReservationsTest`, `.installFirstAtPausedTickTail`, `.checkStandaloneData`, `.view`, `SnapshotEntityGraph`, `net.minecraft.world.level.chunk.LevelChunk`, `ResidentChunkDeltaInstall.java`, `SubServer`, `.bind`, `SnapshotEntityGraphTest`?**
  _High betweenness centrality (0.033) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _109 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `.applyNextAtPausedTickTail` be split into smaller, more focused modules?**
  _Cohesion score 0.13068181818181818 - nodes in this community are weakly interconnected._
- **Why does `Initial sync` connect `BackgroundSyncQueueTest` to `coremodel.md`?**
  _High betweenness centrality (0.022) - this node is a cross-community bridge._
- **Should `net.minecraft.world.level.block.state.BlockState` be split into smaller, more focused modules?**
  _Cohesion score 0.08773784355179703 - nodes in this community are weakly interconnected._
- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `.installFirstAtPausedTickTail`, `CoWorldLog`, `.stage`?**
  _High betweenness centrality (0.020) - this node is a cross-community bridge._