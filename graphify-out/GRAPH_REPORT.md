# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 364 files · ~228,554 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 6289 nodes · 23924 edges · 290 communities (129 shown, 161 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 2287 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `160f89e5`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- ResidentBorderBandCaptureTest
- org.spongepowered.asm.mixin.Mixin
- coremodel.md
- CoWorldCommon
- .view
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
- ResidentOutputCycleFactsTest
- PingProber
- CoWorld
- Fact
- WorldBootstrapStaging
- TopologyChangeDecisionTest
- SyncAttemptTest
- release_app.py
- Ownership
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
- SyncFilePart
- VanillaDirectedSignalRuleTest
- ClientSyncReceiver
- RngCaptureTest
- BrainCapture
- Raw
- .committedBytes
- .around
- ResidentChunkDeltaBindingTest
- SyncAttempt
- net.minecraft.world.entity.Entity
- Attempt
- .loadOrCreate
- CycleEnvelopeCodec
- HandBackTrackerTest
- ScheduledTickCapture
- CompletedCyclesTest
- ConsolidationCornerReservationCompositionTest
- .project
- EntityCaptureTest
- .write
- .set
- CycleEnvelopeCodecTest
- with
- CachePins
- ServerSyncCoordinator
- CacheEvictionGuardTest
- AdapterManifestTest
- net.minecraft.world.level.chunk.LevelChunk
- SyncSendLedger
- .reason
- InputWatermark
- java.util.function.BooleanSupplier
- list
- SyncAllowance
- Position
- ObservedStopProjectionTest
- ConsolidationReservationCompositionTest
- CachePublisher
- Footprint
- ChunkDeltaReceiver
- Classified
- release.yml
- .stage
- Snapshot adapter
- AdmittedDeltaTest
- InputDelivery
- SyncManifest
- History
- CoWorld release App rollout
- BackgroundSyncQueueTest
- .end
- .refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished
- ModStateVetoEvidenceTest
- plan
- stage
- ScheduledTickCaptureTest
- Refusal
- Bugs
- ResidentChunkLightBoundary
- ClientSyncBridge
- CacheEvictionFlowTest
- VillagerBehaviorCapture
- SourceHandoverFenceTest
- BandFacts
- BlockEventCapture
- ConsolidationScopeProjectionTest
- .resolve
- ScheduledTickCapture.java
- .stage
- Hosted release App pilot proposal, not started
- SensingCapture
- VanillaObserverRearNotificationRuleTest
- .hash
- .stage
- CoWorld Handshake
- ExecutionSource
- .get
- .field
- .writeValue
- CycleResendAdmissionTest
- Chunk
- RedstoneSetGraphTest
- NavigationCapture
- FixedChunkCycleRetentionTest
- InputScope
- HistoryBoundary
- MultiBorderPreviewTest
- ChunkSectionRestoreTest
- Reader
- ExtraCapture
- net.minecraft.nbt.CompoundTag
- ConsolidationStopProposalTest
- PublishedLightGate
- ConsolidationSourcePlannerTest
- net.minecraft.nbt.ListTag
- path
- ChunkHashComparerTest.java
- org.junit.jupiter.api.Test
- OneShotFixture
- .stage
- java.nio.file.SecureDirectoryStream
- .capture
- .project
- TokenBucketTest
- InputFrontierBindingTest
- CanonicalNbtTest
- net.minecraft.network.FriendlyByteBuf
- Boundary
- EntityMemoryCapture
- OneShotStateMixin
- .bind
- CompositeBehaviorMixin.java
- .register
- ConsolidationCancellationWorkTest
- .registry
- PathCapture
- .checkStandaloneData
- CompoundFrame
- testing.md
- SnapshotEntityGraph
- SnapshotEntityGraphTest
- Phase
- State
- CanonicalWriter
- .requireSamePlainMetadata
- ServerSyncCoordinator.java
- Handshake
- env
- SyncIdentity
- net.minecraft.world.entity.LivingEntity
- check
- Offer
- LightChunkGetter
- .applyNextAtPausedTickTail
- land
- CancelStatus
- Phase
- OwnershipLedger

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
- `Exchange` --references--> `CoWorldPackets`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Compatibility and cache validity` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- ``subTickCount`` --references--> `TransferUnit`  [INFERRED]
  docs/adapter.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/types/TransferUnit.java
- `Server package` --references--> `CoWorldServer`  [INFERRED]
  docs/folder-structure.md → CoWorld/src/main/java/gladiatorsarius/coworld/server/CoWorldServer.java

## Import Cycles
- None detected.

## Communities (290 total, 161 thin omitted)

### Community 1 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.06
Nodes (21): OneShotAccess, AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithDoorMixin, InteractWithMixin, PiglinAiMixin (+13 more)

### Community 3 - "CoWorldCommon"
Cohesion: 0.09
Nodes (21): CoWorldClientClient, CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server ownership tests (+13 more)

### Community 4 - ".view"
Cohesion: 0.05
Nodes (22): ArbitrationRoundReservations, Round, ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY (+14 more)

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.13
Nodes (3): BlockEntityCapture, PistonState, BlockEntityCaptureTest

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
Cohesion: 0.08
Nodes (19): SlotState, ANDESITE, STONE, Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT (+11 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - "CacheUseIndex"
Cohesion: 0.19
Nodes (4): CacheUseIndex, AtomicMove, SpaceProbe, State

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.09
Nodes (9): InputSnapshotCodec, Decoded, Limits, ValueCodec, ValueCodec<Chunk>, InputSnapshotCodecTest, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String> (+1 more)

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
Cohesion: 0.21
Nodes (4): CompositeBehaviorCapture, TimedBehaviorCapture, Slot, Timing

### Community 20 - "Decline"
Cohesion: 0.13
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Border-only connection detection"
Cohesion: 0.20
Nodes (10): Band facts, Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Dependency-rule requirements, Minimum detector validation cases, Purpose, Redstone (+2 more)

### Community 23 - "Owner"
Cohesion: 0.16
Nodes (13): ConsolidationAttempts, CommitPlan, Endpoint, Group, Id, NativeCommit, Progress, Source (+5 more)

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "BrainCaptureTest"
Cohesion: 0.09
Nodes (5): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 27 - "PingProber"
Cohesion: 0.09
Nodes (10): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber, Echo (+2 more)

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - "Fact"
Cohesion: 0.07
Nodes (13): Answer, Flag, Unknown, Fact, BandFactSource, PlannedFact, UnreadableFacts, ResidentBorderBandCapture (+5 more)

### Community 33 - "WorldBootstrapStaging"
Cohesion: 0.13
Nodes (5): WorldBootstrapStaging, AfterManifest, SaveGeneration, SimpleFileVisitor<>, WorldManifest

### Community 34 - "TopologyChangeDecisionTest"
Cohesion: 0.17
Nodes (8): Outcome, CLASSIFIED, INCOMPLETE_SAMPLE, RESERVED, STALE_SAMPLE, UNRESOLVED_TOPOLOGY, Result, TopologyChangeDecisionTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 37 - "Ownership"
Cohesion: 0.20
Nodes (5): Suppressed, Reclaim, Frontier, Ownership, ConsolidationAttemptLedgerTest

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 40 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.04
Nodes (37): TransferUnit, Proposal, Phase, ACTIVE, COMPLETE, GRACE, RECOVERY, RETURNING (+29 more)

### Community 41 - "Assignment"
Cohesion: 0.07
Nodes (14): CrossingPredictor, Assignment, OwnerLookup, Position, LedgerOwnerLookup, PlayerAuthorityTracker, StandbyChange, TickCompletion (+6 more)

### Community 42 - ".forSave"
Cohesion: 0.10
Nodes (5): WorldManifestEntry, WorldRoot, WorldRoots, WorldManifestTest, WorldRootsTest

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

### Community 50 - "SyncFilePart"
Cohesion: 0.10
Nodes (3): SyncCacheStatus, SyncFilePart, SyncWireTest

### Community 51 - "VanillaDirectedSignalRuleTest"
Cohesion: 0.06
Nodes (11): CoWorldConfig, Face, DOWN, EAST, NORTH, SOUTH, UP, WEST (+3 more)

### Community 53 - "RngCaptureTest"
Cohesion: 0.05
Nodes (10): RngCapture, Partition, Partitions, PartitionState, PositionRandom, State, RngCaptureTest, LegacyRandomSource (+2 more)

### Community 54 - "BrainCapture"
Cohesion: 0.12
Nodes (4): BrainCapture, LiveMemories, Prepared, MovementBehaviorCapture

### Community 57 - ".around"
Cohesion: 0.16
Nodes (3): TpsGuard, TpsGuardTest, ActiveCacheAreaTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.20
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "SyncAttempt"
Cohesion: 0.15
Nodes (8): SyncAttempt, Guard, Publication, ACTIVE, COMMITTING, RETIRED, Transport, WriteQueue

### Community 61 - "Attempt"
Cohesion: 0.22
Nodes (6): SourceHandoverFence, Attempt, Boundary, Cancellation, Entry, Frontier

### Community 63 - "CycleEnvelopeCodec"
Cohesion: 0.08
Nodes (7): Change, Target, CycleEnvelopeCodec, Envelope, Limits, FixedChunkCycleEnvelope, FixedChunkCycleEnvelopeTest

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.16
Nodes (3): ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest

### Community 70 - ".write"
Cohesion: 0.20
Nodes (6): ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 71 - ".set"
Cohesion: 0.09
Nodes (5): AdapterAccessor, MethodAccessor, Mismatch, AdapterAccessorTest, Fixture

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "CachePins"
Cohesion: 0.11
Nodes (8): CachePins, Pin, ExecutionFileInspection, Details, PreparedRevision, VerifiedRevision, CacheEvictionOrderTest, CachePinsTest

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.08
Nodes (12): ExecutionRoot, SyncAdmission, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING, TokenBucket (+4 more)

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.15
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 77 - "AdapterManifestTest"
Cohesion: 0.05
Nodes (9): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, SnapshotAdapter, Envelope (+1 more)

### Community 78 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.04
Nodes (28): BlockCapture, ChestInventoryRestore, ChunkSnapshotCapture, NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkBlockRestore (+20 more)

### Community 79 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 80 - ".reason"
Cohesion: 0.14
Nodes (3): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest

### Community 82 - "java.util.function.BooleanSupplier"
Cohesion: 0.06
Nodes (16): CanonicalReader, Limits, ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output (+8 more)

### Community 85 - "Position"
Cohesion: 0.09
Nodes (13): Bands, Position, UnsupportedDependency, Dependency, Rule, VanillaDirectedSignalRule, Output, ACROSS (+5 more)

### Community 88 - "CachePublisher"
Cohesion: 0.15
Nodes (3): CachePublisher, SimpleFileVisitor<>, CachePublisherTest

### Community 89 - "Footprint"
Cohesion: 0.12
Nodes (4): Footprint, Move, NativePistonProposalAdapterTest, VanillaPistonMoveFootprintTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.18
Nodes (8): AdmittedDelta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt, Stalled

### Community 91 - "Classified"
Cohesion: 0.12
Nodes (15): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+7 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - ".stage"
Cohesion: 0.24
Nodes (3): ChunkTerrainRestore, Staged, ChunkTerrainRestoreTest

### Community 94 - "Snapshot adapter"
Cohesion: 0.07
Nodes (27): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Encoding and restore, Entities and AI, `extra.block_events`, Fail-closed rules (+19 more)

### Community 96 - "InputDelivery"
Cohesion: 0.15
Nodes (11): InputDelivery, InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY (+3 more)

### Community 97 - "SyncManifest"
Cohesion: 0.05
Nodes (18): CacheDeclaration, ManifestEntry, RuntimeArtifact, SyncManifest, CacheDeclarationTest, ManifestEntryTest, SyncManifestTest, Accept and Decline behavior (+10 more)

### Community 98 - "History"
Cohesion: 0.08
Nodes (23): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+15 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 104 - ".refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished"
Cohesion: 0.28
Nodes (5): ChunkLightRestore, Layer, ChunkLightRestoreTest, LightChunkGetter, `extra` chunk metadata

### Community 105 - "ModStateVetoEvidenceTest"
Cohesion: 0.26
Nodes (4): ModStateVetoEvidence, Applicability, Scope, ModStateVetoEvidenceTest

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

### Community 111 - "ResidentChunkLightBoundary"
Cohesion: 0.28
Nodes (3): ResidentChunkLightBoundary, Access, View

### Community 112 - "ClientSyncBridge"
Cohesion: 0.14
Nodes (5): ClientSyncBridge, Play, Retention, ClientSyncBridgeTest, Link

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 116 - "BandFacts"
Cohesion: 0.14
Nodes (9): BandFacts, BlockEntityShape, ProposedCell, Query, CONDUCTOR, DIRECT_SIGNAL, SIGNAL, SUPPORT (+1 more)

### Community 119 - "ConsolidationScopeProjectionTest"
Cohesion: 0.22
Nodes (4): Scope, ConsolidationScopeProjection, HeldMember, ConsolidationScopeProjectionTest

### Community 120 - ".resolve"
Cohesion: 0.10
Nodes (15): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+7 more)

### Community 121 - "ScheduledTickCapture.java"
Cohesion: 0.08
Nodes (5): BlockSnapshotRestore, NativeScheduledQueueRestore, OrderKey, NativeScheduledTickBoundary, NativeScheduledTickBoundaryTest

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 127 - ".stage"
Cohesion: 0.34
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - "ExecutionSource"
Cohesion: 0.12
Nodes (4): ExecutionSource, FrozenExecutionSource, PartSource, SyncFailure

### Community 134 - "CycleResendAdmissionTest"
Cohesion: 0.18
Nodes (3): CycleResendHistory, Batch, CycleResendAdmissionTest

### Community 135 - "Chunk"
Cohesion: 0.09
Nodes (22): ConsolidationReservations, BorderBandIndex, Boundary, Chunk, Detection, Revision, Status, MISSING (+14 more)

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.16
Nodes (7): FixedChunkCycleRetention, Result, ScopeState, CHANGING, FIXED_ACTIVE, PAUSED, FixedChunkCycleRetentionTest

### Community 140 - "InputScope"
Cohesion: 0.25
Nodes (3): InputScope, InputSequencer, Action

### Community 141 - "HistoryBoundary"
Cohesion: 0.16
Nodes (7): ConsolidationReadiness, HistoryBoundary, Observation, PreparedRoster, Receipt, ConsolidationReadinessCompositionTest, ConsolidationReadinessTest

### Community 145 - "ExtraCapture"
Cohesion: 0.12
Nodes (3): ExtraCapture, ExtraCaptureTest, HolderOwner<>

### Community 149 - "PublishedLightGate"
Cohesion: 0.14
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 161 - "net.minecraft.nbt.ListTag"
Cohesion: 0.07
Nodes (4): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, BiomeRows

### Community 163 - "path"
Cohesion: 0.05
Nodes (6): SyncPackets, SyncAdmissionResult, SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>

### Community 164 - "ChunkHashComparerTest.java"
Cohesion: 0.17
Nodes (10): ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP, Frontier (+2 more)

### Community 165 - "org.junit.jupiter.api.Test"
Cohesion: 0.05
Nodes (7): CycleResendHistoryTest, CanonicalWriterTest, ResidentChunkMetadataRestoreTest, ProtocolVersionTest, CacheUseIndexTest, ChunkCatchUpSessionTest, SyncAdmissionTest

### Community 167 - ".stage"
Cohesion: 0.23
Nodes (4): ChunkBlockEntityRestore, Level, ChunkBlockEntityRestoreTest, Block entities: canonical data hygiene

### Community 181 - "java.nio.file.SecureDirectoryStream"
Cohesion: 0.19
Nodes (4): CacheEvictionFlow, Pass, Settlement, CacheEvictionInventory

### Community 182 - ".capture"
Cohesion: 0.10
Nodes (9): NativePistonProposalAdapter, Proposal, ResidentPositionCoverage, Candidate, Proof, VanillaPistonMoveFootprint, Refused, Result (+1 more)

### Community 187 - ".project"
Cohesion: 0.25
Nodes (3): StoppedReceipt, ObservedStopProjection, StopAttemptBinding

### Community 203 - "InputFrontierBindingTest"
Cohesion: 0.25
Nodes (4): InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest

### Community 206 - "Boundary"
Cohesion: 0.11
Nodes (5): Boundary, Delta, Scope, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 210 - "CompositeBehaviorMixin.java"
Cohesion: 0.09
Nodes (6): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 211 - ".register"
Cohesion: 0.31
Nodes (3): ClientNetworkBridge, ClientSettings, HelloSender

### Community 212 - "ConsolidationCancellationWorkTest"
Cohesion: 0.27
Nodes (5): CancelEvidence, Disarmed, Resumed, ConsolidationCancellationWorkTest, Fixture

### Community 217 - "CompoundFrame"
Cohesion: 0.21
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 239 - "SnapshotEntityGraph"
Cohesion: 0.26
Nodes (4): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row

### Community 250 - "Phase"
Cohesion: 0.25
Nodes (8): Phase, ARMED, CANCEL_PENDING, CANCELED, OPEN, REVOKED, STOPPED, SUPPRESSED

### Community 251 - "State"
Cohesion: 0.33
Nodes (6): State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 256 - "ServerSyncCoordinator.java"
Cohesion: 0.05
Nodes (11): CoWorldLog, CoWorldDefaults, ProtocolVersion, CoWorldLog, CoWorldLogTest, Capture and restore, Exact encoding, Partition model (+3 more)

### Community 257 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 267 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 268 - "SyncIdentity"
Cohesion: 0.17
Nodes (5): CacheEvictionOrder, Ranked, UseReader, SyncIdentity, CacheEvictionInventoryTest

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 278 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 279 - "Offer"
Cohesion: 0.10
Nodes (11): Abort, Attempt, Boundary, Commit, FinalState, Offer, ReservationStatus, ACTIVE (+3 more)

### Community 281 - ".applyNextAtPausedTickTail"
Cohesion: 0.15
Nodes (6): ResidentChunkDeltaInstall, ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 283 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 284 - "CancelStatus"
Cohesion: 0.40
Nodes (5): CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED, NEEDS_NATIVE

### Community 286 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, PREPARING, READY, STOP_REQUESTED, STOPPED

### Community 287 - "OwnershipLedger"
Cohesion: 0.14
Nodes (9): Cancellation, ConsolidationCancellationWork, OwnershipLedger, Chunk, Committed, ConsolidationHold, ConsolidationStopProposal, Fence (+1 more)

## Knowledge Gaps
- **122 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+117 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 840 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **161 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `.view`, `Owner`, `TopologyChangeDecisionTest`, `Ownership`, `Assignment`, `Attempt`, `HandBackTrackerTest`, `ConsolidationCornerReservationCompositionTest`, `AdapterManifestTest`, `net.minecraft.world.level.chunk.LevelChunk`, `list`, `ObservedStopProjectionTest`, `ConsolidationReservationCompositionTest`, `Classified`, `Snapshot adapter`, `ModStateVetoEvidenceTest`, `SourceHandoverFenceTest`, `ConsolidationScopeProjectionTest`, `Chunk`, `HistoryBoundary`, `net.minecraft.nbt.CompoundTag`, `ConsolidationStopProposalTest`, `ConsolidationSourcePlannerTest`, `net.minecraft.nbt.ListTag`, `.bind`, `ConsolidationCancellationWorkTest`, `SnapshotEntityGraph`, `SnapshotEntityGraphTest`, `Offer`, `.applyNextAtPausedTickTail`, `OwnershipLedger`?**
  _High betweenness centrality (0.037) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _122 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `org.spongepowered.asm.mixin.Mixin` be split into smaller, more focused modules?**
  _Cohesion score 0.06480117820324006 - nodes in this community are weakly interconnected._
- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldCommon`, `net.minecraft.world.level.chunk.LevelChunk`, `.refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished`, `ServerSyncCoordinator.java`?**
  _High betweenness centrality (0.020) - this node is a cross-community bridge._
- **Should `CoWorldCommon` be split into smaller, more focused modules?**
  _Cohesion score 0.08547008547008547 - nodes in this community are weakly interconnected._
- **Why does `CanonicalWriter` connect `CanonicalWriter` to `BlockEntityCapture`, `RngCaptureTest`, `net.minecraft.world.entity.Entity`, `ScheduledTickCapture`, `AdapterManifestTest`, `net.minecraft.world.level.chunk.LevelChunk`, `java.util.function.BooleanSupplier`, `list`, `.end`, `.refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished`, `ResidentChunkLightBoundary`, `BlockEventCapture`, `ExtraCapture`, `org.junit.jupiter.api.Test`, `.stage`, `CanonicalNbtTest`, `CompoundFrame`, `.applyNextAtPausedTickTail`?**
  _High betweenness centrality (0.020) - this node is a cross-community bridge._