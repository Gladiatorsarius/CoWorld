# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 332 files · ~202,659 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 5604 nodes · 20772 edges · 277 communities (123 shown, 154 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 2027 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `89ff32b8`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- .applyNextAtPausedTickTail
- Frontier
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
- HelloTest
- AGENTS.md
- pull_request_template.md
- Syncing order
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- Decline
- dry_run
- Border-only connection detection
- Offer
- Ownership handover
- BrainCaptureTest
- ResidentBorderBandCaptureTest
- PingProber
- CoWorld
- TopologyChangeDecisionTest
- OwnershipLedgerTest
- HistoryBoundary
- SyncAttemptTest
- release_app.py
- AdapterAccessorTest
- Delta sync
- CycleEnvelopeCodec
- Assignment
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- RngCaptureTest.java
- Disconnect
- Server configuration
- Entity handover
- GoalCoverage.java
- ConsolidationHold
- Kind
- RngCaptureTest
- BrainCapture
- ExtraCaptureTest
- Boundary
- .put
- ResidentChunkDeltaBindingTest
- FixedChunkCycleFactsTest
- ManifestBuilder
- Attempt
- org.junit.jupiter.params.ParameterizedTest
- CompositeBehaviorMixin.java
- HandBackTrackerTest
- ScheduledTickCapture
- ManifestEntry
- net.minecraft.world.level.ChunkPos
- .project
- Boundary
- .reason
- NativeTailCapture
- CycleEnvelopeCodecTest
- with
- SyncAttempt
- CoWorldServer.java
- SyncAdmission
- .snapshotEnvelope
- AdapterManifestTest
- .select
- .loadOrCreate
- InputWatermark
- net.minecraft.network.FriendlyByteBuf
- State
- ServerSyncCoordinator.java
- VanillaDirectedSignalRuleTest
- Dependency
- FixedChunkCycleEnvelopeTest
- CachePublisher
- OwnershipLedger
- ChunkDeltaReceiver
- .classify
- release.yml
- ResidentOutputCycleFactsTest
- Snapshot adapter
- AdmittedDeltaTest
- InputReplayWindow
- Position
- History
- CoWorld release App rollout
- BackgroundSyncQueueTest
- ChunkSectionRestoreTest
- list
- net.minecraft.world.entity.Entity
- plan
- stage
- SyncSendLedger
- org.spongepowered.asm.mixin.Mixin
- Bugs
- MultiBorderPreviewTest
- .revisionId
- org.junit.jupiter.api.Test
- VillagerBehaviorCapture
- ConsolidationStopProposalTest
- Raw
- BlockEventCapture
- ResidentChunkLightBoundary.java
- .resolve
- CanonicalWriter
- .loadManifest
- Hosted release App pilot proposal, not started
- SensingCapture
- .get
- OneShotStateMixin
- ConnectionSendMixin.java
- CoWorld Handshake
- AdmittedDelta
- .add
- .field
- net.minecraft.world.entity.LivingEntity
- CycleResendAdmissionTest
- CanonicalNbtTest
- CanonicalWriterTest
- RedstoneSetGraphTest
- .registry
- NavigationCapture
- InputScope
- Refusal
- uuid
- ClientSyncReceiver
- Reader
- CompletedCyclesTest
- .checkStandaloneData
- .stage
- CoWorldLog
- ConsolidationSourcePlannerTest
- .accepts
- OneShotFixture
- ChunkHashComparerTest
- ObservedStopProjectionTest
- AdapterManifestLoader
- SnapshotEnvelopeBatch
- CanonicalReader
- ReservationStatus
- InputSnapshotCodec
- RngCapture
- SourceHandoverFenceTest
- Chunk
- .inspectExecutionFiles
- java.io.DataOutput
- Phase
- .project
- .bind
- Phase
- Technical Plan (Architecture)
- SnapshotEntityGraphTest
- env
- .accept
- Handshake
- AdapterManifestException
- FieldAccessor
- VanillaObserverRearNotificationRuleTest
- .requireSamePlainMetadata
- UnknownRandomSource
- check
- land
- Partitions
- CancelStatus
- CachePinsTest
- State

## God Nodes (most connected - your core abstractions)
1. `TransferUnit` - 147 edges
2. `OwnershipLedger` - 123 edges
3. `CanonicalWriter` - 113 edges
4. `SyncManifest` - 94 edges
5. `ManifestEntry` - 83 edges
6. `Boundary` - 71 edges
7. `BrainCaptureTest` - 69 edges
8. `History` - 68 edges
9. `CompletedCycles` - 66 edges
10. `Chunk` - 65 edges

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

## Communities (277 total, 154 thin omitted)

### Community 0 - ".applyNextAtPausedTickTail"
Cohesion: 0.10
Nodes (8): Limits, ResidentChunkSnapshotInstall, ExpectedBaseline, CanonicalReaderTest, Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks

### Community 1 - "Frontier"
Cohesion: 0.17
Nodes (9): Boundary, Frontier, CancelEvidence, Disarmed, Resumed, Suppressed, Reclaim, Scope (+1 more)

### Community 2 - "coremodel.md"
Cohesion: 0.33
Nodes (3): How a test looks, Testing, CoWorld

### Community 3 - "CoWorldCommon"
Cohesion: 0.10
Nodes (17): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Server package, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create), Levels (+9 more)

### Community 4 - "LedgerBackedArbitrationTest"
Cohesion: 0.05
Nodes (22): ArbitrationRoundReservations, Round, ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY (+14 more)

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.10
Nodes (5): BlockEntityCapture, PistonState, ChunkBlockEntityRestore, BlockEntityCaptureTest, ChunkBlockEntityRestoreTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.09
Nodes (4): EntityCapture, CreeperSwelling, Overlay, EntityCaptureTest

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

### Community 13 - "CacheUseIndex"
Cohesion: 0.13
Nodes (6): CacheEvictionOrder, Ranked, CacheUseIndex, State, SyncIdentity, CacheUseIndexTest

### Community 15 - "HelloTest"
Cohesion: 0.08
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
Cohesion: 0.13
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Border-only connection detection"
Cohesion: 0.22
Nodes (9): Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Dependency-rule requirements, Minimum detector validation cases, Purpose, Redstone, Topology changes and moving machines (+1 more)

### Community 23 - "Offer"
Cohesion: 0.19
Nodes (7): Attempt, Boundary, Commit, FinalState, Offer, Owner, LedgerOwnerLookupTest

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "BrainCaptureTest"
Cohesion: 0.09
Nodes (6): Prepared, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "ResidentBorderBandCaptureTest"
Cohesion: 0.20
Nodes (3): ResidentBorderBandCapture, Request, ResidentBorderBandCaptureTest

### Community 27 - "PingProber"
Cohesion: 0.07
Nodes (10): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber, Echo (+2 more)

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - "TopologyChangeDecisionTest"
Cohesion: 0.14
Nodes (10): TopologyChangeDecision, Outcome, CLASSIFIED, INCOMPLETE_SAMPLE, RESERVED, STALE_SAMPLE, UNRESOLVED_TOPOLOGY, Result (+2 more)

### Community 34 - "HistoryBoundary"
Cohesion: 0.21
Nodes (5): HistoryBoundary, Observation, Receipt, ConsolidationReadinessCompositionTest, ConsolidationReadinessTest

### Community 35 - "SyncAttemptTest"
Cohesion: 0.15
Nodes (4): CachePins, WriteQueue, CacheEvictionOrderTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 37 - "AdapterAccessorTest"
Cohesion: 0.11
Nodes (5): AdapterAccessor, MethodAccessor, Mismatch, AdapterAccessorTest, Fixture

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 39 - "CycleEnvelopeCodec"
Cohesion: 0.17
Nodes (5): Change, Target, CycleEnvelopeCodec, Envelope, Limits

### Community 41 - "Assignment"
Cohesion: 0.08
Nodes (13): CrossingPredictor, Assignment, OwnerLookup, Position, LedgerOwnerLookup, PlayerAuthorityTracker, StandbyChange, TickCompletion (+5 more)

### Community 42 - "SyncManifest"
Cohesion: 0.09
Nodes (4): RuntimeArtifact, SyncManifest, SyncManifestTest, SyncWireTest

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

### Community 51 - "ConsolidationHold"
Cohesion: 0.16
Nodes (7): ConsolidationReadiness, PreparedRoster, ConsolidationHold, ConsolidationStopProposal, Fence, ReadinessBinding, ConsolidationReservationCompositionTest

### Community 52 - "Kind"
Cohesion: 0.33
Nodes (6): Kind, MOVEMENT, POTENTIAL_QC, SIGNAL, STRUCTURAL, UPDATE

### Community 56 - "Boundary"
Cohesion: 0.09
Nodes (5): Boundary, Scope, ChunkCatchUpSession, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.19
Nodes (4): ResidentChunkDeltaBinding, Change, Receipt, ResidentChunkDeltaBindingTest

### Community 59 - "FixedChunkCycleFactsTest"
Cohesion: 0.06
Nodes (14): CycleResendHistory, Batch, FixedChunkCycleRetention, Result, FixedChunkCycleFacts, Result, ScopeState, CHANGING (+6 more)

### Community 60 - "ManifestBuilder"
Cohesion: 0.08
Nodes (14): SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, ExecutionRoot, ExecutionSnapshot, ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<> (+6 more)

### Community 61 - "Attempt"
Cohesion: 0.22
Nodes (6): SourceHandoverFence, Attempt, Boundary, Cancellation, Entry, Frontier

### Community 62 - "org.junit.jupiter.params.ParameterizedTest"
Cohesion: 0.15
Nodes (3): CoWorldConfig, CoWorldConfigTest, Setting

### Community 63 - "CompositeBehaviorMixin.java"
Cohesion: 0.13
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.09
Nodes (6): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 66 - "ManifestEntry"
Cohesion: 0.10
Nodes (4): CacheDeclaration, ManifestEntry, CacheDeclarationTest, ManifestEntryTest

### Community 67 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.05
Nodes (23): Group, Ownership, TransferUnit, View, Phase, ACTIVE, COMPLETE, GRACE (+15 more)

### Community 68 - ".project"
Cohesion: 0.19
Nodes (6): BaselineInputFloors, Expectation, Projected, Refused, Result, BaselineInputFloorsTest

### Community 69 - "Boundary"
Cohesion: 0.11
Nodes (18): BorderBandIndex, Boundary, Chunk, Detection, Revision, Status, MISSING, RESOLVED (+10 more)

### Community 70 - ".reason"
Cohesion: 0.08
Nodes (7): ClientSyncReceiverTest, ExecutionSourceTest, Setup, Fixtures, ManifestBuilderTest, SyncAdmissionTest, Fixture

### Community 71 - "NativeTailCapture"
Cohesion: 0.14
Nodes (5): NativeTailCapture, Cancellation, Captured, Pending, CoWorldLog

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.11
Nodes (10): Pin, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE, COMMITTING, RETIRED (+2 more)

### Community 75 - "CoWorldServer.java"
Cohesion: 0.12
Nodes (5): TokenBucket, CoWorldServer, CoWorldLog, ServerSyncCoordinator, Session

### Community 76 - "SyncAdmission"
Cohesion: 0.09
Nodes (10): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+2 more)

### Community 84 - "ServerSyncCoordinator.java"
Cohesion: 0.04
Nodes (6): CoWorldDefaults, ProtocolVersion, SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart

### Community 86 - "Dependency"
Cohesion: 0.12
Nodes (12): Bands, UnsupportedDependency, Dependency, Node, NodeType, BLOCK, VIRTUAL_QC, Rule (+4 more)

### Community 88 - "CachePublisher"
Cohesion: 0.11
Nodes (5): CachePublisher, SimpleFileVisitor<>, SimpleFileVisitor<>, CachePublisherTest, CacheUsageTest

### Community 89 - "OwnershipLedger"
Cohesion: 0.13
Nodes (17): ConsolidationAttempts, Cancellation, CommitPlan, Endpoint, Group, Id, NativeCommit, Progress (+9 more)

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.29
Nodes (7): Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Stalled

### Community 91 - ".classify"
Cohesion: 0.22
Nodes (13): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+5 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "ResidentOutputCycleFactsTest"
Cohesion: 0.05
Nodes (14): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+6 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.07
Nodes (27): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Encoding and restore, Entities and AI, `extra.block_events`, Fail-closed rules (+19 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.15
Nodes (10): InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY, RETIRED (+2 more)

### Community 97 - "Position"
Cohesion: 0.25
Nodes (7): Position, VanillaPistonMoveFootprint, Footprint, Move, Refused, Result, VanillaPistonMoveFootprintTest

### Community 98 - "History"
Cohesion: 0.07
Nodes (19): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+11 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 103 - "ChunkSectionRestoreTest"
Cohesion: 0.06
Nodes (15): ChunkHeightmapRestore, Layer, ChunkSectionRestore, ChunkTerrainRestore, Staged, ResidentChunkBiomeRestore, Change, ResidentChunkMetadataRestore (+7 more)

### Community 105 - "net.minecraft.world.entity.Entity"
Cohesion: 0.17
Nodes (4): EntityMemoryCapture, Binding, VisibilityMemoryCapture, VisibilityMemoryCaptureTest

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 109 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.08
Nodes (17): OneShotAccess, AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetClosestHomeAsWalkTargetMixin (+9 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 112 - ".revisionId"
Cohesion: 0.15
Nodes (6): ClientNetworkBridge, ClientSyncBridge, Play, Retention, ClientSyncBridgeTest, Link

### Community 113 - "org.junit.jupiter.api.Test"
Cohesion: 0.06
Nodes (7): TpsGuard, CycleResendHistoryTest, ProtocolVersionTest, ChunkCatchUpSessionTest, TokenBucketTest, TpsGuardTest, ActiveCacheAreaTest

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.16
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 119 - "ResidentChunkLightBoundary.java"
Cohesion: 0.06
Nodes (13): ChunkLightRestore, Layer, PublishedLightGate, Access, Busy, ResidentChunkLightBoundary, Access, View (+5 more)

### Community 120 - ".resolve"
Cohesion: 0.11
Nodes (13): EntityGroupMath, Component, Leash, Node, Position, Riding, Topology, EntityOwnershipTracker (+5 more)

### Community 121 - "CanonicalWriter"
Cohesion: 0.13
Nodes (4): BlockCapture, CanonicalWriter, ExtraCapture, BlockCaptureTest

### Community 122 - ".loadManifest"
Cohesion: 0.28
Nodes (5): AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 126 - "OneShotStateMixin"
Cohesion: 0.13
Nodes (3): DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 127 - "ConnectionSendMixin.java"
Cohesion: 0.23
Nodes (3): ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - "AdmittedDelta"
Cohesion: 0.18
Nodes (7): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 130 - ".add"
Cohesion: 0.08
Nodes (4): CanonicalNbt, CompoundFrame, Frame, ListFrame

### Community 132 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.13
Nodes (4): VisibilityMemoryAccess, PiglinAiMixin, SetEntityLookTargetSometimesMixin, VisibilityMemoryMixin

### Community 137 - "RedstoneSetGraphTest"
Cohesion: 0.11
Nodes (5): Coverage, PARTIAL, UNBOUNDED, Component, RedstoneSetGraphTest

### Community 140 - "InputScope"
Cohesion: 0.29
Nodes (4): InputDelivery, InputScope, InputSequencer, Action

### Community 141 - "Refusal"
Cohesion: 0.20
Nodes (10): Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET, MISSING_EXPECTATION, MISSING_WATERMARK, REUSED_TARGET (+2 more)

### Community 142 - "uuid"
Cohesion: 0.07
Nodes (8): ResidentChunkBlockRestore, NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS, NOT_RESIDENT, WRONG_THREAD, ChunkCatchUp

### Community 143 - "ClientSyncReceiver"
Cohesion: 0.12
Nodes (3): ClientSyncReceiver, SyncAllowance, SyncAllowanceTest

### Community 149 - "CoWorldLog"
Cohesion: 0.07
Nodes (12): CoWorldClientClient, ClientSettings, HelloSender, CoWorldLog, CoWorldLogTest, Capture and restore, Exact encoding, Partition model (+4 more)

### Community 150 - "ConsolidationSourcePlannerTest"
Cohesion: 0.25
Nodes (4): ConsolidationReservations, Plan, UnitSources, ConsolidationSourcePlannerTest

### Community 164 - "ChunkHashComparerTest"
Cohesion: 0.11
Nodes (11): ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP, Frontier (+3 more)

### Community 167 - "SnapshotEnvelopeBatch"
Cohesion: 0.14
Nodes (10): SnapshotEntityGraph, Member, Row, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata (+2 more)

### Community 181 - "ReservationStatus"
Cohesion: 0.25
Nodes (8): ConsolidationOccupancy, HELD, Reservation, ReservationStatus, ACTIVE, CANCELING, EXPIRED_PENDING_RETIREMENT, ReservationView

### Community 182 - "InputSnapshotCodec"
Cohesion: 0.20
Nodes (4): InputSnapshotCodec, CappedBytes, Decoded, ValueCodec

### Community 203 - "Chunk"
Cohesion: 0.21
Nodes (6): Chunk, InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest, ValueCodec<Chunk>

### Community 205 - "java.io.DataOutput"
Cohesion: 0.17
Nodes (3): InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

### Community 206 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, PREPARING, READY, STOP_REQUESTED, STOPPED

### Community 207 - ".project"
Cohesion: 0.25
Nodes (3): StoppedReceipt, ObservedStopProjection, StopAttemptBinding

### Community 209 - "Phase"
Cohesion: 0.25
Nodes (8): Phase, ARMED, CANCEL_PENDING, CANCELED, OPEN, REVOKED, STOPPED, SUPPRESSED

### Community 210 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 213 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 215 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 220 - "FieldAccessor"
Cohesion: 0.08
Nodes (4): FieldAccessor, ChestInventoryRestore, NativeScheduledTickBoundary, NativeScheduledTickBoundaryTest

### Community 254 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 255 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 256 - "Partitions"
Cohesion: 0.14
Nodes (4): Partition, Partitions, PartitionState, PositionRandom

### Community 257 - "CancelStatus"
Cohesion: 0.40
Nodes (5): CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED, NEEDS_NATIVE

### Community 268 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

## Knowledge Gaps
- **110 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+105 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 814 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **154 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `.applyNextAtPausedTickTail`, `Frontier`, `LedgerBackedArbitrationTest`, `Offer`, `TopologyChangeDecisionTest`, `OwnershipLedgerTest`, `HistoryBoundary`, `arraylist`, `Assignment`, `RngCaptureTest.java`, `ConsolidationHold`, `Attempt`, `HandBackTrackerTest`, `.snapshotEnvelope`, `AdapterManifestTest`, `OwnershipLedger`, `.classify`, `Snapshot adapter`, `list`, `ConsolidationStopProposalTest`, `uuid`, `.checkStandaloneData`, `ConsolidationSourcePlannerTest`, `ObservedStopProjectionTest`, `SnapshotEnvelopeBatch`, `SourceHandoverFenceTest`, `.bind`, `SnapshotEntityGraphTest`?**
  _High betweenness centrality (0.034) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _110 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `.applyNextAtPausedTickTail` be split into smaller, more focused modules?**
  _Cohesion score 0.10121951219512196 - nodes in this community are weakly interconnected._
- **Why does `CacheDeclaration` connect `ManifestEntry` to `Single implementation list`, `HelloTest`, `net.minecraft.network.FriendlyByteBuf`, `ServerSyncCoordinator.java`, `CoWorldLog`, `Technical Plan (Architecture)`, `Handshake`?**
  _High betweenness centrality (0.028) - this node is a cross-community bridge._
- **Should `CoWorldCommon` be split into smaller, more focused modules?**
  _Cohesion score 0.10476190476190476 - nodes in this community are weakly interconnected._
- **Why does `Snapshot adapter` connect `Snapshot adapter` to `.applyNextAtPausedTickTail`, `coremodel.md`, `CoWorldCommon`, `ChunkSectionRestoreTest`, `CoWorldLog`?**
  _High betweenness centrality (0.028) - this node is a cross-community bridge._