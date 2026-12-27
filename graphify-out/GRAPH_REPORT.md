# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 375 files · ~241,083 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 6586 nodes · 25181 edges · 298 communities (130 shown, 168 thin omitted)
- Extraction: 91% EXTRACTED · 9% INFERRED · 0% AMBIGUOUS · INFERRED: 2336 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `8438792d`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- ResidentBorderBandCaptureTest
- org.spongepowered.asm.mixin.Mixin
- coremodel.md
- CoWorldCommon
- ClaimArbiterTest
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
- net.minecraft.network.FriendlyByteBuf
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
- BandFactCanary
- PingProber
- CoWorld
- VanillaConductorRuleTest
- VanillaQuasiConnectivityRuleTest
- TopologyChangeDecisionTest
- SyncAttemptTest
- release_app.py
- Fact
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
- net.minecraft.core.BlockPos
- VanillaDirectedSignalRuleTest
- .revisionId
- RngCaptureTest
- BrainCapture
- Raw
- .committedBytes
- .around
- ResidentChunkDeltaBindingTest
- .dispatch
- EntityCapture
- Attempt
- .loadOrCreate
- CycleEnvelopeCodec
- HandBackTrackerTest
- ScheduledTickCapture
- ConsolidationHold
- ConsolidationCornerReservationCompositionTest
- .project
- LedgerBackedArbitrationTest
- .reason
- java.util.function.BooleanSupplier
- CycleEnvelopeCodecTest
- with
- SyncAttempt
- ServerSyncCoordinator
- CacheEvictionGuardTest
- EntityCaptureTest
- net.minecraft.world.level.chunk.LevelChunk
- SyncSendLedger
- .select
- InputWatermark
- ResidentOutputCycleFactsTest
- Chunk
- SyncAllowance
- Position
- CanonicalWriterTest
- .view
- CachePublisher
- Boundary
- ChunkDeltaReceiver
- Classified
- release.yml
- net.minecraft.nbt.ListTag
- Snapshot adapter
- AdmittedDeltaTest
- InputReplayWindow
- SyncManifest
- CompletedCycles
- CoWorld release App rollout
- BackgroundSyncQueueTest
- SyncFilePart
- .refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished
- ModStateVetoEvidenceTest
- plan
- stage
- .applyNextAtPausedTickTail
- Refusal
- Bugs
- FixedChunkCycleEnvelopeTest
- ClientSyncBridge
- CacheEvictionFlowTest
- VillagerBehaviorCapture
- State
- BandFactsTest
- BlockEventCapture
- ConsolidationScopeProjectionTest
- .resolve
- History
- .hash
- Hosted release App pilot proposal, not started
- SensingCapture
- VanillaObserverRearNotificationRuleTest
- CanonicalChunkHasher
- CanonicalWriter
- CoWorld Handshake
- SyncAdmission
- AdapterManifestTest
- .field
- .writeValue
- CycleResendAdmissionTest
- Boundary
- CoWorldPackets
- RedstoneSetGraphTest
- NavigationCapture
- FixedChunkCycleRetentionTest
- InputScope
- ResidentPositionCoverageTest.java
- MultiBorderPreviewTest
- .collect
- Reader
- ExtraCapture
- net.minecraft.nbt.CompoundTag
- .get
- NativeScheduledRandomMixin.java
- ConsolidationSourcePlannerTest
- list
- assertequals
- ChunkHashComparerTest.java
- Footprint
- OneShotFixture
- .requireSamePlainMetadata
- VanillaBandFactsTest
- java.nio.file.SecureDirectoryStream
- GoalCoverage
- WorldRoots
- TokenBucketTest
- InputFrontierBindingTest
- CanonicalNbtTest
- Logging
- AdapterAccessorTest
- Ownership
- ResidentBorderBandCaptureTest.java
- CanonicalReader
- CompositeBehaviorMixin.java
- ResidentChunkLightBoundary
- PositionRandom
- .registry
- PathCapture
- ServerSyncCoordinator.java
- env
- check
- .checkStandaloneData
- SnapshotEntityGraphTest
- UnknownRandomSource
- .add
- org.junit.jupiter.api.Test
- State
- WorldBootstrapStaging
- SyncIdentity
- net.minecraft.world.entity.LivingEntity
- Offer
- land
- State
- .captureAtTickTail
- Technical Plan (Architecture)
- ScheduledTickCapture.java
- ChunkSectionRestoreTest
- Query
- PlannedFact

## God Nodes (most connected - your core abstractions)
1. `TransferUnit` - 180 edges
2. `Position` - 162 edges
3. `OwnershipLedger` - 127 edges
4. `CanonicalWriter` - 113 edges
5. `Chunk` - 95 edges
6. `SyncManifest` - 94 edges
7. `Boundary` - 87 edges
8. `ManifestEntry` - 82 edges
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

## Communities (298 total, 168 thin omitted)

### Community 1 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.06
Nodes (21): OneShotAccess, AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithDoorMixin, InteractWithMixin, PiglinAiMixin (+13 more)

### Community 3 - "CoWorldCommon"
Cohesion: 0.14
Nodes (13): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Server ownership tests, Server package, Shared tests (+5 more)

### Community 4 - "ClaimArbiterTest"
Cohesion: 0.10
Nodes (15): ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner (+7 more)

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.09
Nodes (7): BlockEntityCapture, PistonState, ChunkBlockEntityRestore, Level, BlockEntityCaptureTest, ChunkBlockEntityRestoreTest, Block entities: canonical data hygiene

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "FixedChunkCycleFactsTest"
Cohesion: 0.14
Nodes (3): Boundary, Facts, FixedChunkCycleFactsTest

### Community 9 - "Single implementation list"
Cohesion: 0.10
Nodes (21): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+13 more)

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
Cohesion: 0.18
Nodes (4): CacheUseIndex, AtomicMove, SpaceProbe, State

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.15
Nodes (5): InputSnapshotCodec, Decoded, Limits, ValueCodec, InputSnapshotCodecTest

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
Cohesion: 0.13
Nodes (4): CompositeBehaviorCapture, TimedBehaviorCapture, Slot, Timing

### Community 20 - "Decline"
Cohesion: 0.13
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Border-only connection detection"
Cohesion: 0.18
Nodes (11): Band facts, Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Conductor status in 26.3, Dependency-rule requirements, Minimum detector validation cases, Purpose (+3 more)

### Community 23 - "OwnershipLedger"
Cohesion: 0.09
Nodes (19): ConsolidationAttempts, Cancellation, CommitPlan, Endpoint, Group, Id, NativeCommit, Progress (+11 more)

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "BrainCaptureTest"
Cohesion: 0.12
Nodes (6): Prepared, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "BandFactCanary"
Cohesion: 0.08
Nodes (14): Face, DOWN, EAST, NORTH, SOUTH, UP, WEST, BandFactCanary (+6 more)

### Community 27 - "PingProber"
Cohesion: 0.09
Nodes (10): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber, Echo (+2 more)

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 35 - "SyncAttemptTest"
Cohesion: 0.12
Nodes (5): CachePins, WriteQueue, CacheEvictionOrderTest, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 37 - "Fact"
Cohesion: 0.11
Nodes (9): Answer, Flag, Unknown, BlockEntityShape, Fact, ProposedCell, BandFactSource, BandFactSource (+1 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 40 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.06
Nodes (40): SnapshotEntityGraph, Member, Row, TransferUnit, Phase, ACTIVE, COMPLETE, GRACE (+32 more)

### Community 41 - "Assignment"
Cohesion: 0.08
Nodes (11): CrossingPredictor, Assignment, OwnerLookup, Position, PlayerAuthorityTracker, StandbyChange, TickCompletion, TickStart (+3 more)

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

### Community 50 - "net.minecraft.core.BlockPos"
Cohesion: 0.07
Nodes (10): ChestInventoryRestore, ResidentChunkBlockRestore, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow (+2 more)

### Community 51 - "VanillaDirectedSignalRuleTest"
Cohesion: 0.07
Nodes (4): CoWorldConfig, CoWorldConfigTest, Setting, VanillaDirectedSignalRuleTest

### Community 53 - "RngCaptureTest"
Cohesion: 0.19
Nodes (3): RngCaptureTest, LegacyRandomSource, LegacyRandomSource

### Community 54 - "BrainCapture"
Cohesion: 0.12
Nodes (3): BrainCapture, LiveMemories, MovementBehaviorCapture

### Community 56 - ".committedBytes"
Cohesion: 0.14
Nodes (4): CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsageTest

### Community 57 - ".around"
Cohesion: 0.16
Nodes (3): TpsGuard, TpsGuardTest, ActiveCacheAreaTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.17
Nodes (4): ResidentChunkDeltaBinding, Change, ChunkCatchUpSession, ResidentChunkDeltaBindingTest

### Community 59 - ".dispatch"
Cohesion: 0.17
Nodes (4): NativeScheduledRandom, Access, Claim, NativeScheduledRandomTest

### Community 61 - "Attempt"
Cohesion: 0.06
Nodes (23): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+15 more)

### Community 63 - "CycleEnvelopeCodec"
Cohesion: 0.13
Nodes (8): Candidate, Change, Header, Pending, Target, CycleEnvelopeCodec, Envelope, Limits

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.08
Nodes (6): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 66 - "ConsolidationHold"
Cohesion: 0.07
Nodes (13): ConsolidationReadiness, HistoryBoundary, Observation, PreparedRoster, Receipt, ConsolidationHold, ConsolidationStopProposal, HeldMember (+5 more)

### Community 69 - "LedgerBackedArbitrationTest"
Cohesion: 0.15
Nodes (5): LedgerBackedArbitration, MemberSample, Sample, View, LedgerBackedArbitrationTest

### Community 70 - ".reason"
Cohesion: 0.09
Nodes (9): ExecutionRoot, ExecutionSnapshot, SelectedRoots, ExecutionSourceTest, Setup, Fixtures, ManifestBuilderTest, SyncAdmissionTest (+1 more)

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.09
Nodes (12): Pin, ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE (+4 more)

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.11
Nodes (5): TokenBucket, CoWorldServer, ServerSyncCoordinator, Session, ServerSyncCoordinatorTest

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.14
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 78 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.05
Nodes (17): EntityMemoryCapture, Binding, NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkMetadataRestore, MapRows (+9 more)

### Community 79 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 82 - "ResidentOutputCycleFactsTest"
Cohesion: 0.06
Nodes (13): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+5 more)

### Community 83 - "Chunk"
Cohesion: 0.12
Nodes (14): ConsolidationReservations, Chunk, Revision, ConsolidationSourcePlanner, Plan, BorderProposal, TopologyChangeDecision, Outcome (+6 more)

### Community 85 - "Position"
Cohesion: 0.10
Nodes (12): Bands, Position, UnsupportedDependency, Dependency, VanillaConductorRule, Output, DIRECT, NONE (+4 more)

### Community 87 - ".view"
Cohesion: 0.22
Nodes (3): ArbitrationRoundReservations, Round, ArbitrationRoundReservationsTest

### Community 88 - "CachePublisher"
Cohesion: 0.12
Nodes (4): CachePublisher, SimpleFileVisitor<>, SyncFailure, CachePublisherTest

### Community 89 - "Boundary"
Cohesion: 0.11
Nodes (5): Boundary, Delta, Scope, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.18
Nodes (8): AdmittedDelta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt, Stalled

### Community 91 - "Classified"
Cohesion: 0.12
Nodes (15): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+7 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "net.minecraft.nbt.ListTag"
Cohesion: 0.09
Nodes (8): ChunkHeightmapRestore, Layer, ChunkTerrainRestore, Staged, BlockSnapshotRestoreTest, ChunkHeightmapRestoreTest, ChunkTerrainRestoreTest, `extra` chunk metadata

### Community 94 - "Snapshot adapter"
Cohesion: 0.07
Nodes (27): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Encoding and restore, Entities and AI, `extra.block_events`, Fail-closed rules (+19 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.14
Nodes (10): InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY, RETIRED (+2 more)

### Community 97 - "SyncManifest"
Cohesion: 0.06
Nodes (8): CacheDeclaration, ManifestEntry, RuntimeArtifact, SyncManifest, CacheDeclarationTest, ManifestEntryTest, SyncManifestTest, 9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)

### Community 98 - "CompletedCycles"
Cohesion: 0.08
Nodes (15): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+7 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 103 - "SyncFilePart"
Cohesion: 0.14
Nodes (3): SyncCacheStatus, SyncFilePart, SyncWireTest

### Community 104 - ".refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished"
Cohesion: 0.18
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

### Community 109 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 112 - "ClientSyncBridge"
Cohesion: 0.11
Nodes (8): ClientNetworkBridge, ClientSyncBridge, Play, Retention, ClientSettings, HelloSender, ClientSyncBridgeTest, Link

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 115 - "State"
Cohesion: 0.10
Nodes (5): Partition, Partitions, PartitionState, State, ChunkSnapshotCaptureTest

### Community 119 - "ConsolidationScopeProjectionTest"
Cohesion: 0.22
Nodes (3): Scope, ConsolidationScopeProjection, ConsolidationScopeProjectionTest

### Community 120 - ".resolve"
Cohesion: 0.09
Nodes (15): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+7 more)

### Community 121 - "History"
Cohesion: 0.17
Nodes (7): Chunk, Frontier, Group, History, InstalledScope, Result, ValueCodec<Chunk>

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 128 - "CoWorld Handshake"
Cohesion: 0.09
Nodes (20): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+12 more)

### Community 129 - "SyncAdmission"
Cohesion: 0.12
Nodes (9): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+1 more)

### Community 130 - "AdapterManifestTest"
Cohesion: 0.05
Nodes (9): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, SnapshotAdapter, Envelope (+1 more)

### Community 134 - "CycleResendAdmissionTest"
Cohesion: 0.18
Nodes (3): CycleResendHistory, Batch, CycleResendAdmissionTest

### Community 135 - "Boundary"
Cohesion: 0.11
Nodes (14): BorderBandIndex, Boundary, Detection, Status, MISSING, STALE, UNSUPPORTED, WORLD_UNSUPPORTED (+6 more)

### Community 136 - "CoWorldPackets"
Cohesion: 0.07
Nodes (10): CoWorldPackets, CoWorldPacketsValidationTest, Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines (+2 more)

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.20
Nodes (3): FixedChunkCycleRetention, Result, FixedChunkCycleRetentionTest

### Community 140 - "InputScope"
Cohesion: 0.32
Nodes (4): InputDelivery, InputScope, InputSequencer, Action

### Community 141 - "ResidentPositionCoverageTest.java"
Cohesion: 0.18
Nodes (6): NativePistonProposalAdapter, Proposal, Proof, VanillaPistonMoveFootprint, Refused, Result

### Community 143 - ".collect"
Cohesion: 0.31
Nodes (5): VanillaDirectedSignalRule, Output, ACROSS, NONE, UNMODELLED

### Community 149 - "NativeScheduledRandomMixin.java"
Cohesion: 0.09
Nodes (6): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, NativeScheduledRandomMixin, PublishedLightGateTest

### Community 161 - "list"
Cohesion: 0.05
Nodes (10): FixedChunkCycleFacts, ScopeState, CHANGING, FIXED_ACTIVE, PAUSED, ResidentChunkDeltaInstall, ChunkCatchUp, InputSnapshotCodec.ValueCodec<String> (+2 more)

### Community 163 - "assertequals"
Cohesion: 0.04
Nodes (3): SyncPackets, SyncAdmissionResult, SimpleFileVisitor<>

### Community 164 - "ChunkHashComparerTest.java"
Cohesion: 0.17
Nodes (10): ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP, Frontier (+2 more)

### Community 165 - "Footprint"
Cohesion: 0.12
Nodes (4): Footprint, Move, NativePistonProposalAdapterTest, VanillaPistonMoveFootprintTest

### Community 181 - "java.nio.file.SecureDirectoryStream"
Cohesion: 0.19
Nodes (4): CacheEvictionFlow, Pass, Settlement, CacheEvictionInventory

### Community 187 - "WorldRoots"
Cohesion: 0.17
Nodes (3): WorldRoot, WorldRoots, WorldRootsTest

### Community 203 - "InputFrontierBindingTest"
Cohesion: 0.23
Nodes (4): InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest

### Community 205 - "Logging"
Cohesion: 0.29
Nodes (6): Levels, Logging, One logger per module, Rules, What goes at debug, What goes at normal

### Community 206 - "AdapterAccessorTest"
Cohesion: 0.11
Nodes (5): AdapterAccessor, MethodAccessor, Mismatch, AdapterAccessorTest, Fixture

### Community 207 - "Ownership"
Cohesion: 0.14
Nodes (9): CancelEvidence, Disarmed, Resumed, Suppressed, Reclaim, Ownership, ConsolidationAttemptLedgerTest, ConsolidationCancellationWorkTest (+1 more)

### Community 210 - "CompositeBehaviorMixin.java"
Cohesion: 0.10
Nodes (6): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 211 - "ResidentChunkLightBoundary"
Cohesion: 0.25
Nodes (3): ResidentChunkLightBoundary, Access, View

### Community 215 - "ServerSyncCoordinator.java"
Cohesion: 0.05
Nodes (14): CoWorldClientClient, CoWorldLog, CoWorldDefaults, ProtocolVersion, CoWorldLog, CoWorldLogTest, Capture and restore, Exact encoding (+6 more)

### Community 217 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 220 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 254 - ".add"
Cohesion: 0.08
Nodes (4): CanonicalNbt, CompoundFrame, Frame, ListFrame

### Community 255 - "org.junit.jupiter.api.Test"
Cohesion: 0.05
Nodes (9): ResidentPositionCoverage, Candidate, CycleResendHistoryTest, NativeScheduledTickBoundaryTest, ResidentChunkMetadataRestoreTest, ProtocolVersionTest, CacheUseIndexTest, ChunkCatchUpSessionTest (+1 more)

### Community 256 - "State"
Cohesion: 0.33
Nodes (6): State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 267 - "WorldBootstrapStaging"
Cohesion: 0.12
Nodes (6): WorldBootstrapStaging, AfterManifest, SimpleFileVisitor<>, SaveGeneration, SimpleFileVisitor<>, WorldManifest

### Community 268 - "SyncIdentity"
Cohesion: 0.17
Nodes (5): CacheEvictionOrder, Ranked, UseReader, SyncIdentity, CacheEvictionInventoryTest

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 279 - "Offer"
Cohesion: 0.07
Nodes (20): Attempt, Commit, Fence, FinalState, Offer, Owner, Phase, PREPARING (+12 more)

### Community 280 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 281 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 283 - ".captureAtTickTail"
Cohesion: 0.14
Nodes (7): BlockCapture, ChunkSnapshotCapture, ResidentChunkSnapshotInstall, ExpectedBaseline, Blocks restore staging, Root field mapping, Scheduled ticks

### Community 284 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 288 - "ChunkSectionRestoreTest"
Cohesion: 0.14
Nodes (5): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, ChunkSectionRestoreTest, HolderOwner<>

### Community 289 - "Query"
Cohesion: 0.29
Nodes (5): Query, CONDUCTOR, DIRECT_SIGNAL, SIGNAL, SUPPORT

### Community 301 - "PlannedFact"
Cohesion: 0.19
Nodes (5): BandFactSource, PlannedFact, UnreadableFacts, ResidentBorderBandCapture, Request

## Knowledge Gaps
- **125 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+120 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 873 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **168 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `ClaimArbiterTest`, `OwnershipLedger`, `TopologyChangeDecisionTest`, `net.minecraft.core.BlockPos`, `Attempt`, `HandBackTrackerTest`, `ConsolidationHold`, `ConsolidationCornerReservationCompositionTest`, `LedgerBackedArbitrationTest`, `Chunk`, `.view`, `Classified`, `Snapshot adapter`, `ModStateVetoEvidenceTest`, `.applyNextAtPausedTickTail`, `ConsolidationScopeProjectionTest`, `AdapterManifestTest`, `net.minecraft.nbt.CompoundTag`, `ConsolidationSourcePlannerTest`, `list`, `Ownership`, `.checkStandaloneData`, `SnapshotEntityGraphTest`, `Offer`, `.captureAtTickTail`?**
  _High betweenness centrality (0.054) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _125 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `org.spongepowered.asm.mixin.Mixin` be split into smaller, more focused modules?**
  _Cohesion score 0.06411049268192125 - nodes in this community are weakly interconnected._
- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldCommon`, `net.minecraft.nbt.ListTag`, `ServerSyncCoordinator.java`, `.captureAtTickTail`?**
  _High betweenness centrality (0.036) - this node is a cross-community bridge._
- **Should `CoWorldCommon` be split into smaller, more focused modules?**
  _Cohesion score 0.14166666666666666 - nodes in this community are weakly interconnected._
- **Why does ``subTickCount`` connect `Snapshot adapter` to `net.minecraft.world.level.ChunkPos`?**
  _High betweenness centrality (0.022) - this node is a cross-community bridge._