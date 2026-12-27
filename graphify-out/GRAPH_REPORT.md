# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 380 files · ~248,835 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 6802 nodes · 26250 edges · 320 communities (142 shown, 178 thin omitted)
- Extraction: 91% EXTRACTED · 9% INFERRED · 0% AMBIGUOUS · INFERRED: 2412 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `565b9fa1`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- ResidentBorderBandCaptureTest
- org.spongepowered.asm.mixin.Mixin
- coremodel.md
- CoWorldCommon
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
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- Decline
- dry_run
- Border-only connection detection
- Owner
- Ownership handover
- BrainCaptureTest
- Fact
- PingProber
- CoWorld
- VanillaConductorRuleTest
- VanillaQuasiConnectivityRuleTest
- TopologyChangeDecisionTest
- SyncAttemptTest
- release_app.py
- HandoverWireTest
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
- RngCaptureTest
- BrainCapture
- Raw
- .committedBytes
- .around
- ResidentChunkDeltaBindingTest
- net.minecraft.core.BlockPos
- net.minecraft.world.level.block.state.BlockState
- Attempt
- .loadOrCreate
- CycleEnvelopeCodec
- HandBackTrackerTest
- ScheduledTickCapture
- ConsolidationHold
- ConsolidationCornerReservationCompositionTest
- .project
- HandoverCoordinatorTest
- .write
- State
- CycleEnvelopeCodecTest
- with
- SyncAttempt
- ServerSyncCoordinator
- CacheEvictionGuardTest
- net.minecraft.nbt.CompoundTag
- PlannedFact
- SyncSendLedger
- .reason
- InputWatermark
- ResidentOutputCycleFactsTest
- .field
- SyncAllowance
- Position
- CanonicalWriterTest
- .view
- CachePublisher
- Boundary
- ChunkDeltaReceiver
- Classified
- release.yml
- AdapterManifestLoader.java
- Snapshot adapter
- AdmittedDeltaTest
- InputDelivery
- SyncManifest
- CompletedCyclesTest
- CoWorld release App rollout
- BackgroundSyncQueueTest
- net.minecraft.network.FriendlyByteBuf
- ResidentChunkLightBoundary
- ModStateVetoEvidenceTest
- plan
- stage
- Limits
- Refusal
- Bugs
- FixedChunkCycleEnvelopeTest
- ClientSyncBridge
- CacheEvictionFlowTest
- VillagerBehaviorCapture
- Partitions
- BandFactsTest
- BlockEventCapture
- ConsolidationScopeProjectionTest
- .resolve
- History
- HandoverCoordinator
- Hosted release App pilot proposal, not started
- SensingCaptureTest.java
- VanillaObserverRearNotificationRuleTest
- BandFactCanary
- CanonicalWriter
- CoWorld Handshake
- ExecutionSource
- .snapshotEnvelope
- .captureSelector
- .writeValue
- CycleResendAdmissionTest
- Chunk
- .rejects
- RedstoneSetGraphTest
- CoWorldServer.java
- FixedChunkCycleRetentionTest
- ChunkDeltaReceiverTest
- ResidentPositionCoverage.java
- MultiBorderPreviewTest
- GoalCoverage
- Reader
- CoWorldPackets
- arraylist
- RngCapture
- PublishedLightGate
- ConsolidationSourcePlannerTest
- assertequals
- ChunkHashComparerTest
- Footprint
- OneShotStateMixin
- .requireSamePlainMetadata
- net.minecraft.network.protocol.common.custom.CustomPacketPayload
- CacheEvictionFlow
- SyncWireTest
- WorldRootsTest
- TokenBucketTest
- InputFrontierBindingTest
- AdapterManifestTest
- ResidentChunkSourceTrack
- AdapterAccessorTest
- Frontier
- CanonicalReader
- CompositeBehaviorMixin.java
- .registry
- SnapshotArmorStandRestore.java
- VanillaObserverRuleTest
- PathCapture
- CoWorldLog
- env
- check
- .checkStandaloneData
- SnapshotEntityGraphTest
- UnknownRandomSource
- VanillaBandFactsTest
- CompoundFrame
- org.junit.jupiter.api.Test
- AdmittedDelta
- WorldBootstrapStaging
- SyncIdentity
- net.minecraft.world.entity.LivingEntity
- OwnershipLedgerTest
- land
- .applyNextAtPausedTickTail
- .end
- CacheDeclarationTest
- Kind
- .stage
- .loadManifest
- HistoryBoundary
- ConsolidationStopProposalTest
- .installFirstAtPausedTickTail
- HandBackTrackerTest.java
- EntityMemoryCapture
- Technical Plan (Architecture)
- ConsolidationCancellationWorkTest
- InputSnapshotCodec.ValueCodec<String>
- Query
- Handshake
- CacheEvictionOrderTest
- AdapterManifestException
- State
- CachePinsTest
- SyncAdmission
- OwnershipLedger
- testing.md

## God Nodes (most connected - your core abstractions)
1. `TransferUnit` - 197 edges
2. `Position` - 162 edges
3. `OwnershipLedger` - 132 edges
4. `CanonicalWriter` - 113 edges
5. `Chunk` - 95 edges
6. `SyncManifest` - 94 edges
7. `Boundary` - 87 edges
8. `ManifestEntry` - 82 edges
9. `History` - 79 edges
10. `SubServer` - 76 edges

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

## Communities (320 total, 178 thin omitted)

### Community 1 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.07
Nodes (20): OneShotAccess, AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, PiglinAiMixin, RandomStrollMixin (+12 more)

### Community 3 - "CoWorldCommon"
Cohesion: 0.08
Nodes (21): CoWorldClientClient, CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server ownership tests (+13 more)

### Community 4 - "LedgerBackedArbitrationTest"
Cohesion: 0.07
Nodes (17): ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Position (+9 more)

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.06
Nodes (10): BlockEntityCapture, PistonState, ChunkHeightmapRestore, Layer, ChunkTerrainRestore, Staged, BlockEntityCaptureTest, ChunkBlockEntityRestoreTest (+2 more)

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "FixedChunkCycleFactsTest"
Cohesion: 0.14
Nodes (3): Boundary, Facts, FixedChunkCycleFactsTest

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
Cohesion: 0.17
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
Cohesion: 0.15
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

### Community 20 - "Decline"
Cohesion: 0.13
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Border-only connection detection"
Cohesion: 0.18
Nodes (11): Band facts, Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Conductor status in 26.3, Dependency-rule requirements, Minimum detector validation cases, Purpose (+3 more)

### Community 23 - "Owner"
Cohesion: 0.14
Nodes (17): ConsolidationAttempts, CancelEvidence, Resumed, CommitPlan, Endpoint, Group, Id, NativeCommit (+9 more)

### Community 24 - "Ownership handover"
Cohesion: 0.22
Nodes (9): Complete-state scope, Messages, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer (+1 more)

### Community 25 - "BrainCaptureTest"
Cohesion: 0.11
Nodes (5): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "Fact"
Cohesion: 0.11
Nodes (8): Answer, Flag, Unknown, Fact, VanillaBandFacts, BandFactSource, BandFactSource, VanillaBandFactsReadTest

### Community 27 - "PingProber"
Cohesion: 0.09
Nodes (10): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber, Echo (+2 more)

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 34 - "TopologyChangeDecisionTest"
Cohesion: 0.16
Nodes (8): Outcome, CLASSIFIED, INCOMPLETE_SAMPLE, RESERVED, STALE_SAMPLE, UNRESOLVED_TOPOLOGY, Result, TopologyChangeDecisionTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 37 - "HandoverWireTest"
Cohesion: 0.11
Nodes (4): Boundary, FinalState, Frontier, HandoverWireTest

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 40 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.05
Nodes (27): Group, Ownership, Topology, Frontier, ChunkCatchUp, TransferUnit, Owner, Proposal (+19 more)

### Community 41 - "Assignment"
Cohesion: 0.07
Nodes (14): CrossingPredictor, Assignment, OwnerLookup, Position, LedgerOwnerLookup, PlayerAuthorityTracker, StandbyChange, TickCompletion (+6 more)

### Community 42 - ".forSave"
Cohesion: 0.14
Nodes (4): WorldManifest, WorldManifestEntry, WorldRoots, WorldManifestTest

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
Cohesion: 0.15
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
Cohesion: 0.04
Nodes (27): ChestInventoryRestore, NativeScheduledTickBoundary, NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkBiomeRestore, Change (+19 more)

### Community 51 - "VanillaDirectedSignalRuleTest"
Cohesion: 0.07
Nodes (4): CoWorldConfig, CoWorldConfigTest, Setting, VanillaDirectedSignalRuleTest

### Community 54 - "BrainCapture"
Cohesion: 0.11
Nodes (4): BrainCapture, LiveMemories, Prepared, MovementBehaviorCapture

### Community 56 - ".committedBytes"
Cohesion: 0.14
Nodes (4): CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsageTest

### Community 57 - ".around"
Cohesion: 0.16
Nodes (3): TpsGuard, TpsGuardTest, ActiveCacheAreaTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.19
Nodes (4): ResidentChunkDeltaBinding, Change, Receipt, ResidentChunkDeltaBindingTest

### Community 59 - "net.minecraft.core.BlockPos"
Cohesion: 0.12
Nodes (5): NativeScheduledRandom, Access, Claim, NativeScheduledRandomMixin, NativeScheduledRandomTest

### Community 60 - "net.minecraft.world.level.block.state.BlockState"
Cohesion: 0.09
Nodes (21): Face, DOWN, EAST, NORTH, SOUTH, UP, WEST, Rule (+13 more)

### Community 61 - "Attempt"
Cohesion: 0.05
Nodes (24): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+16 more)

### Community 63 - "CycleEnvelopeCodec"
Cohesion: 0.17
Nodes (5): Change, Target, CycleEnvelopeCodec, Envelope, Limits

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.07
Nodes (8): BlockCapture, ChunkSnapshotCapture, NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 66 - "ConsolidationHold"
Cohesion: 0.10
Nodes (10): ConsolidationReadiness, PreparedRoster, Chunk, Committed, ConsolidationHold, ConsolidationStopProposal, HeldMember, Ownership (+2 more)

### Community 68 - ".project"
Cohesion: 0.20
Nodes (6): BaselineInputFloors, Expectation, Projected, Refused, Result, BaselineInputFloorsTest

### Community 69 - "HandoverCoordinatorTest"
Cohesion: 0.22
Nodes (3): FinalMarker, Ready, HandoverCoordinatorTest

### Community 70 - ".write"
Cohesion: 0.17
Nodes (8): ExecutionRoot, ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture, ServerSyncCoordinatorTest

### Community 71 - "State"
Cohesion: 0.13
Nodes (3): PartitionState, State, ChunkSnapshotCaptureTest

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.08
Nodes (13): Pin, ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE (+5 more)

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.17
Nodes (3): CoWorldServer, ServerSyncCoordinator, Session

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.16
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 77 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.07
Nodes (6): EntityCapture, CreeperSwelling, Overlay, NavigationCapture, Field, EntityCaptureTest

### Community 78 - "PlannedFact"
Cohesion: 0.13
Nodes (6): BandFactSource, PlannedFact, UnreadableFacts, ResidentBorderBandCapture, Request, BandFactCanaryTest

### Community 79 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 80 - ".reason"
Cohesion: 0.14
Nodes (3): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest

### Community 81 - "InputWatermark"
Cohesion: 0.15
Nodes (5): InputScope, InputSequencer, Action, InputWatermark, OutsideInputsTest

### Community 82 - "ResidentOutputCycleFactsTest"
Cohesion: 0.06
Nodes (13): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+5 more)

### Community 83 - ".field"
Cohesion: 0.12
Nodes (3): AdapterAccessor, Mismatch, Timing

### Community 85 - "Position"
Cohesion: 0.11
Nodes (10): Bands, Position, UnsupportedDependency, Dependency, Node, NodeType, BLOCK, VIRTUAL_QC (+2 more)

### Community 87 - ".view"
Cohesion: 0.22
Nodes (3): ArbitrationRoundReservations, Round, ArbitrationRoundReservationsTest

### Community 88 - "CachePublisher"
Cohesion: 0.14
Nodes (3): CachePublisher, SimpleFileVisitor<>, CachePublisherTest

### Community 89 - "Boundary"
Cohesion: 0.10
Nodes (5): Boundary, Scope, ChunkCatchUpSession, ChunkCatchUpSessionTest, ChunkCatchUpTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.29
Nodes (7): Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Stalled

### Community 91 - "Classified"
Cohesion: 0.13
Nodes (15): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+7 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "AdapterManifestLoader.java"
Cohesion: 0.20
Nodes (4): DefaultValue, Entry, Field, AdapterManifestLoader

### Community 94 - "Snapshot adapter"
Cohesion: 0.06
Nodes (32): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Capture and restore, Encoding and restore, Entities and AI, Exact encoding (+24 more)

### Community 96 - "InputDelivery"
Cohesion: 0.13
Nodes (11): InputDelivery, InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY (+3 more)

### Community 97 - "SyncManifest"
Cohesion: 0.09
Nodes (5): ManifestEntry, RuntimeArtifact, SyncManifest, ManifestEntryTest, SyncManifestTest

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 104 - "ResidentChunkLightBoundary"
Cohesion: 0.11
Nodes (8): ChunkLightRestore, Layer, ResidentChunkLightBoundary, Access, View, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 105 - "ModStateVetoEvidenceTest"
Cohesion: 0.26
Nodes (4): ModStateVetoEvidence, Applicability, Scope, ModStateVetoEvidenceTest

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - "Limits"
Cohesion: 0.14
Nodes (3): CanonicalNbt, Limits, CanonicalReaderTest

### Community 109 - "Refusal"
Cohesion: 0.20
Nodes (10): Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET, MISSING_EXPECTATION, MISSING_WATERMARK, REUSED_TARGET (+2 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 112 - "ClientSyncBridge"
Cohesion: 0.11
Nodes (8): ClientNetworkBridge, ClientSyncBridge, Play, Retention, ClientSettings, HelloSender, ClientSyncBridgeTest, Link

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.16
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 115 - "Partitions"
Cohesion: 0.17
Nodes (3): Partition, Partitions, PositionRandom

### Community 116 - "BandFactsTest"
Cohesion: 0.16
Nodes (4): BandFacts, BlockEntityShape, ProposedCell, BandFactsTest

### Community 119 - "ConsolidationScopeProjectionTest"
Cohesion: 0.22
Nodes (3): Scope, ConsolidationScopeProjection, ConsolidationScopeProjectionTest

### Community 120 - ".resolve"
Cohesion: 0.11
Nodes (12): EntityGroupMath, Component, Leash, Node, Position, Riding, EntityOwnershipTracker, CompletedGroup (+4 more)

### Community 121 - "History"
Cohesion: 0.06
Nodes (29): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+21 more)

### Community 122 - "HandoverCoordinator"
Cohesion: 0.15
Nodes (7): HandoverCoordinator, Inbound, Outbound, Peer, PendingAbort, StopEligibility, Unconfirmed

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 126 - "BandFactCanary"
Cohesion: 0.15
Nodes (4): BandFactCanary, Declaration, Drift, ProbeGetter

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - "ExecutionSource"
Cohesion: 0.15
Nodes (3): ExecutionSource, FrozenExecutionSource, SyncFailure

### Community 134 - "CycleResendAdmissionTest"
Cohesion: 0.18
Nodes (3): CycleResendHistory, Batch, CycleResendAdmissionTest

### Community 135 - "Chunk"
Cohesion: 0.08
Nodes (22): ConsolidationReservations, BorderBandIndex, Boundary, Chunk, Detection, Revision, Status, MISSING (+14 more)

### Community 136 - ".rejects"
Cohesion: 0.08
Nodes (3): Check, CoWorldPacketsValidationTest, HandoverPacketsTest

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.20
Nodes (3): FixedChunkCycleRetention, Result, FixedChunkCycleRetentionTest

### Community 141 - "ResidentPositionCoverage.java"
Cohesion: 0.12
Nodes (8): NativePistonProposalAdapter, Proposal, ResidentPositionCoverage, Candidate, Proof, VanillaPistonMoveFootprint, Refused, Result

### Community 146 - "arraylist"
Cohesion: 0.03
Nodes (3): FieldAccessor, ChunkBlockEntityRestore, ChunkSectionRestore

### Community 149 - "PublishedLightGate"
Cohesion: 0.13
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 163 - "assertequals"
Cohesion: 0.03
Nodes (6): CanonicalChunkHasher, SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart, SimpleFileVisitor<>

### Community 164 - "ChunkHashComparerTest"
Cohesion: 0.18
Nodes (10): ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP, Frontier (+2 more)

### Community 165 - "Footprint"
Cohesion: 0.12
Nodes (4): Footprint, Move, NativePistonProposalAdapterTest, VanillaPistonMoveFootprintTest

### Community 166 - "OneShotStateMixin"
Cohesion: 0.06
Nodes (5): DoorInteraction, OneShotCapture, InteractWithDoorMixin, OneShotStateMixin, OneShotFixture

### Community 180 - "net.minecraft.network.protocol.common.custom.CustomPacketPayload"
Cohesion: 0.23
Nodes (6): Abort, AbortApplied, Commit, Installed, Offer, Stop

### Community 181 - "CacheEvictionFlow"
Cohesion: 0.38
Nodes (3): CacheEvictionFlow, Pass, Settlement

### Community 203 - "InputFrontierBindingTest"
Cohesion: 0.23
Nodes (4): InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest

### Community 206 - "AdapterAccessorTest"
Cohesion: 0.16
Nodes (3): MethodAccessor, AdapterAccessorTest, Fixture

### Community 207 - "Frontier"
Cohesion: 0.21
Nodes (3): Suppressed, Frontier, ConsolidationAttemptLedgerTest

### Community 210 - "CompositeBehaviorMixin.java"
Cohesion: 0.11
Nodes (6): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 212 - "SnapshotArmorStandRestore.java"
Cohesion: 0.18
Nodes (4): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row

### Community 215 - "CoWorldLog"
Cohesion: 0.11
Nodes (5): CoWorldLog, CoWorldLog, CoWorldLog, CoWorldLogTest, Verified native shape

### Community 217 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 220 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 254 - "CompoundFrame"
Cohesion: 0.21
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 255 - "org.junit.jupiter.api.Test"
Cohesion: 0.05
Nodes (8): CycleResendHistoryTest, CanonicalNbtTest, NativeScheduledTickBoundaryTest, ResidentChunkMetadataRestoreTest, ProtocolVersionTest, CacheUseIndexTest, SyncAdmissionTest, ResidentPositionCoverageTest

### Community 256 - "AdmittedDelta"
Cohesion: 0.18
Nodes (7): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 267 - "WorldBootstrapStaging"
Cohesion: 0.12
Nodes (5): WorldBootstrapStaging, AfterManifest, SimpleFileVisitor<>, SaveGeneration, SimpleFileVisitor<>

### Community 268 - "SyncIdentity"
Cohesion: 0.12
Nodes (6): CacheEvictionInventory, CacheEvictionOrder, Ranked, UseReader, SyncIdentity, CacheEvictionInventoryTest

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 280 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 283 - ".end"
Cohesion: 0.10
Nodes (3): ExtraCapture, BlockCaptureTest, ExtraCaptureTest

### Community 286 - "Kind"
Cohesion: 0.33
Nodes (6): Kind, MOVEMENT, POTENTIAL_QC, SIGNAL, STRUCTURAL, UPDATE

### Community 288 - ".stage"
Cohesion: 0.16
Nodes (3): BlockSnapshotRestore, BlockSnapshotRestoreTest, ChunkSectionRestoreTest

### Community 291 - "HistoryBoundary"
Cohesion: 0.22
Nodes (5): HistoryBoundary, Observation, Receipt, ConsolidationReadinessCompositionTest, ConsolidationReadinessTest

### Community 294 - ".installFirstAtPausedTickTail"
Cohesion: 0.21
Nodes (7): ResidentChunkSnapshotInstall, ExpectedBaseline, Level, Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks

### Community 300 - "HandBackTrackerTest.java"
Cohesion: 0.25
Nodes (6): Phase, ACTIVE, COMPLETE, GRACE, RECOVERY, RETURNING

### Community 302 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 303 - "ConsolidationCancellationWorkTest"
Cohesion: 0.21
Nodes (5): Disarmed, Cancellation, ConsolidationCancellationWork, ConsolidationCancellationWorkTest, Fixture

### Community 304 - "InputSnapshotCodec.ValueCodec<String>"
Cohesion: 0.17
Nodes (3): InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

### Community 306 - "Query"
Cohesion: 0.29
Nodes (5): Query, CONDUCTOR, DIRECT_SIGNAL, SIGNAL, SUPPORT

### Community 307 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 310 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 313 - "SyncAdmission"
Cohesion: 0.14
Nodes (7): SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 314 - "OwnershipLedger"
Cohesion: 0.14
Nodes (15): OwnershipLedger, Abort, Attempt, Commit, Fence, Offer, Phase, PREPARING (+7 more)

## Knowledge Gaps
- **125 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+120 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 883 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **178 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `LedgerBackedArbitrationTest`, `Owner`, `TopologyChangeDecisionTest`, `HandoverWireTest`, `Assignment`, `net.minecraft.world.level.chunk.LevelChunk`, `Attempt`, `HandBackTrackerTest`, `ConsolidationHold`, `ConsolidationCornerReservationCompositionTest`, `HandoverCoordinatorTest`, `.view`, `Classified`, `Snapshot adapter`, `net.minecraft.network.FriendlyByteBuf`, `ModStateVetoEvidenceTest`, `ConsolidationScopeProjectionTest`, `.snapshotEnvelope`, `Chunk`, `.rejects`, `CoWorldServer.java`, `arraylist`, `ConsolidationSourcePlannerTest`, `assertequals`, `net.minecraft.network.protocol.common.custom.CustomPacketPayload`, `AdapterManifestTest`, `Frontier`, `SnapshotArmorStandRestore.java`, `SnapshotEntityGraphTest`, `OwnershipLedgerTest`, `.applyNextAtPausedTickTail`, `HistoryBoundary`, `ConsolidationStopProposalTest`, `.installFirstAtPausedTickTail`, `HandBackTrackerTest.java`, `ConsolidationCancellationWorkTest`, `OwnershipLedger`?**
  _High betweenness centrality (0.030) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _125 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `org.spongepowered.asm.mixin.Mixin` be split into smaller, more focused modules?**
  _Cohesion score 0.0662280701754386 - nodes in this community are weakly interconnected._
- **Why does `CacheDeclaration` connect `CacheDeclarationTest` to `Single implementation list`, `HelloTest`, `SyncManifest`, `net.minecraft.network.FriendlyByteBuf`, `ClientSyncBridge`, `CoWorldServer.java`, `CoWorldPackets`, `Technical Plan (Architecture)`, `Handshake`?**
  _High betweenness centrality (0.026) - this node is a cross-community bridge._
- **Should `CoWorldCommon` be split into smaller, more focused modules?**
  _Cohesion score 0.07881773399014778 - nodes in this community are weakly interconnected._
- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldCommon`, `net.minecraft.world.level.chunk.LevelChunk`, `.installFirstAtPausedTickTail`?**
  _High betweenness centrality (0.025) - this node is a cross-community bridge._