# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 371 files · ~233,599 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 6406 nodes · 24406 edges · 309 communities (141 shown, 168 thin omitted)
- Extraction: 91% EXTRACTED · 9% INFERRED · 0% AMBIGUOUS · INFERRED: 2297 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `44cc16a7`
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
- History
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
- net.minecraft.core.BlockPos
- PingProber
- CoWorld
- VanillaBandFacts
- net.minecraft.nbt.ListTag
- TopologyChangeDecisionTest
- SyncAttemptTest
- release_app.py
- Fact
- Delta sync
- WorldBootstrapStagingTest
- net.minecraft.world.level.ChunkPos
- Assignment
- WorldManifestTest
- Multi-client arbitration
- Player border handover
- Rejoin
- ManifestBuilder
- Disconnect
- Server configuration
- Entity handover
- OwnershipLedger
- VanillaDirectedSignalRuleTest
- .revisionId
- RngCaptureTest
- BrainCapture
- Raw
- .committedBytes
- .around
- ResidentChunkDeltaBindingTest
- net.minecraft.util.RandomSource
- net.minecraft.nbt.CompoundTag
- Attempt
- .loadOrCreate
- CycleEnvelopeCodec
- HandBackTrackerTest
- ScheduledTickCapture
- HistoryBoundary
- TransferUnit
- .project
- ConsolidationCancellationWorkTest
- .reason
- .field
- CycleEnvelopeCodecTest
- env
- SyncAttempt
- ServerSyncCoordinator
- CacheEvictionGuardTest
- AdapterManifestTest
- net.minecraft.world.level.chunk.LevelChunk
- SyncSendLedger
- .select
- InputWatermark
- ResidentOutputCycleFactsTest
- objects
- SyncAllowance
- Position
- CanonicalWriterTest
- .registry
- CachePublisher
- Boundary
- ChunkDeltaReceiver
- Classified
- land
- .stage
- Snapshot adapter
- AdmittedDeltaTest
- InputDelivery
- SyncManifest
- CompletedCycles
- CoWorld release App rollout
- BackgroundSyncQueueTest
- .rejects
- ResidentChunkLightBoundary.java
- ModStateVetoEvidenceTest
- plan
- stage
- .rootCompound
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
- .loadManifest
- OneShotStateMixin
- Hosted release App pilot proposal, not started
- SensingCapture
- VanillaObserverRearNotificationRuleTest
- RngCaptureTest.java
- .end
- CoWorld Handshake
- ExecutionSource
- .snapshotEnvelope
- .captureSelector
- .writeValue
- CycleResendAdmissionTest
- Chunk
- .installFirstAtPausedTickTail
- RedstoneSetGraphTest
- NavigationCapture
- FixedChunkCycleRetentionTest
- InputScope
- AdapterManifestLoader
- MultiBorderPreviewTest
- net.minecraft.world.level.LevelHeightAccessor
- Reader
- ExtraCapture
- arraylist
- RngCapture
- PublishedLightGate
- ConsolidationSourcePlannerTest
- ServerSyncCoordinator.java
- ChunkHashComparerTest
- org.junit.jupiter.api.Test
- OneShotFixture
- SubServer
- VanillaBandFactsTest
- CacheEvictionFlow
- Status
- .forSave
- TokenBucketTest
- InputFrontierBindingTest
- CanonicalNbtTest
- CoWorldPackets
- ChunkDeltaReceiverTest
- ConsolidationAttemptLedgerTest
- OneShotStateMixin.java
- CanonicalReader
- CompositeBehaviorMixin.java
- CoWorldServer.java
- ReleaseAppTests
- VanillaObserverRuleTest
- PathCapture
- .checkStandaloneData
- Answer
- testing.md
- SnapshotEntityGraph
- SnapshotEntityGraphTest
- UnknownRandomSource
- State
- CanonicalWriter
- .requireSamePlainMetadata
- CoWorldLog
- Handshake
- WorldBootstrapStaging
- SyncIdentity
- net.minecraft.world.entity.LivingEntity
- Offer
- Partition
- ChunkCatchUpSession
- ObservedStopProjectionTest
- Technical Plan (Architecture)
- .stage
- .nextPart
- ChunkSectionRestoreTest
- Query
- AdapterManifestException
- .replaceAtPausedTickTail
- ConsolidationStopProposalTest
- SourceHandoverFenceTest
- CompoundFrame
- .project
- EntityMemoryCapture
- .bind
- .requireConsistent
- Request
- Phase
- NativeSchedulerEligibility
- CancelStatus
- State
- Phase
- ReservationStatus

## God Nodes (most connected - your core abstractions)
1. `TransferUnit` - 180 edges
2. `Position` - 128 edges
3. `OwnershipLedger` - 127 edges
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
- `Hello validation and cache handoff` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Packet and component responsibilities` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java

## Import Cycles
- None detected.

## Communities (309 total, 168 thin omitted)

### Community 1 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.08
Nodes (15): OneShotAccess, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, PiglinAiMixin, RandomStrollMixin, SetEntityLookTargetMixin (+7 more)

### Community 3 - "CoWorldCommon"
Cohesion: 0.08
Nodes (21): CoWorldClientClient, CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server ownership tests (+13 more)

### Community 4 - "LedgerBackedArbitrationTest"
Cohesion: 0.05
Nodes (23): ArbitrationRoundReservations, Round, ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY (+15 more)

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.10
Nodes (5): BlockEntityCapture, PistonState, ChunkBlockEntityRestore, BlockEntityCaptureTest, ChunkBlockEntityRestoreTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "History"
Cohesion: 0.07
Nodes (15): BaselineFence, Boundary, Chunk, Frontier, Group, History, InstalledScope, FixedChunkCycleFacts (+7 more)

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
Cohesion: 0.16
Nodes (4): CacheUseIndex, AtomicMove, SpaceProbe, State

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.09
Nodes (9): InputSnapshotCodec, Decoded, Limits, ValueCodec, ValueCodec<Chunk>, InputSnapshotCodecTest, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String> (+1 more)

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
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Border-only connection detection"
Cohesion: 0.20
Nodes (10): Band facts, Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Dependency-rule requirements, Minimum detector validation cases, Purpose, Redstone (+2 more)

### Community 23 - "Owner"
Cohesion: 0.15
Nodes (14): ConsolidationAttempts, CancelEvidence, CommitPlan, Endpoint, Group, Id, NativeCommit, Progress (+6 more)

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "BrainCaptureTest"
Cohesion: 0.09
Nodes (5): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "net.minecraft.core.BlockPos"
Cohesion: 0.16
Nodes (4): BandFactCanary, Declaration, Drift, ProbeGetter

### Community 27 - "PingProber"
Cohesion: 0.11
Nodes (5): HandshakeHandler, PingProber, Echo, Pending, SessionManager

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - "VanillaBandFacts"
Cohesion: 0.10
Nodes (11): Face, DOWN, EAST, NORTH, SOUTH, UP, WEST, BandFactSource (+3 more)

### Community 33 - "net.minecraft.nbt.ListTag"
Cohesion: 0.14
Nodes (8): ResidentChunkBlockRestore, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow, TickRows

### Community 34 - "TopologyChangeDecisionTest"
Cohesion: 0.17
Nodes (8): Outcome, CLASSIFIED, INCOMPLETE_SAMPLE, RESERVED, STALE_SAMPLE, UNRESOLVED_TOPOLOGY, Result, TopologyChangeDecisionTest

### Community 35 - "SyncAttemptTest"
Cohesion: 0.13
Nodes (5): CachePins, WriteQueue, CacheEvictionOrderTest, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.15
Nodes (32): api(), bump_subject(), candidate_plan(), checked_jar(), command(), existing_release(), git(), history() (+24 more)

### Community 37 - "Fact"
Cohesion: 0.19
Nodes (3): Fact, UnreadableFacts, VanillaBandFactsReadTest

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 40 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.07
Nodes (11): Phase, ACTIVE, COMPLETE, GRACE, RECOVERY, RETURNING, Frontier, RealServer (+3 more)

### Community 41 - "Assignment"
Cohesion: 0.07
Nodes (14): CrossingPredictor, Assignment, OwnerLookup, Position, LedgerOwnerLookup, PlayerAuthorityTracker, StandbyChange, TickCompletion (+6 more)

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

### Community 50 - "OwnershipLedger"
Cohesion: 0.12
Nodes (12): Cancellation, ConsolidationCancellationWork, OwnershipLedger, Chunk, Committed, ConsolidationHold, ConsolidationOccupancy, ConsolidationStopProposal (+4 more)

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
Cohesion: 0.20
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "net.minecraft.util.RandomSource"
Cohesion: 0.09
Nodes (5): NativeScheduledRandom, Access, Claim, NativeScheduledRandomMixin, NativeScheduledRandomTest

### Community 60 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.08
Nodes (4): EntityCapture, CreeperSwelling, Overlay, EntityCaptureTest

### Community 61 - "Attempt"
Cohesion: 0.22
Nodes (6): SourceHandoverFence, Attempt, Boundary, Cancellation, Entry, Frontier

### Community 63 - "CycleEnvelopeCodec"
Cohesion: 0.12
Nodes (8): Candidate, Change, Header, Pending, Target, CycleEnvelopeCodec, Envelope, Limits

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.09
Nodes (6): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 66 - "HistoryBoundary"
Cohesion: 0.15
Nodes (7): ConsolidationReadiness, HistoryBoundary, Observation, PreparedRoster, Receipt, ConsolidationReadinessCompositionTest, ConsolidationReadinessTest

### Community 67 - "TransferUnit"
Cohesion: 0.14
Nodes (6): TransferUnit, MemberView, UnitView, TransferUnitTest, ConsolidationCornerReservationCompositionTest, ConsolidationReservationCompositionTest

### Community 69 - "ConsolidationCancellationWorkTest"
Cohesion: 0.29
Nodes (4): Disarmed, Resumed, ConsolidationCancellationWorkTest, Fixture

### Community 70 - ".reason"
Cohesion: 0.11
Nodes (8): ExecutionRoot, ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, SyncAdmissionTest, Fixture

### Community 71 - ".field"
Cohesion: 0.08
Nodes (6): AdapterAccessor, MethodAccessor, Mismatch, Timing, AdapterAccessorTest, Fixture

### Community 73 - "env"
Cohesion: 0.13
Nodes (27): steps, steps, BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME (+19 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.10
Nodes (12): Pin, ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE (+4 more)

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.15
Nodes (4): CoWorldServer, ServerSyncCoordinator, Session, ServerSyncCoordinatorTest

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.16
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 78 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.11
Nodes (8): ChunkSnapshotCapture, NativeScheduledTickBoundary, NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkSourceTrack, Started

### Community 79 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 82 - "ResidentOutputCycleFactsTest"
Cohesion: 0.06
Nodes (13): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+5 more)

### Community 85 - "Position"
Cohesion: 0.09
Nodes (13): Bands, Position, UnsupportedDependency, Dependency, Rule, VanillaDirectedSignalRule, Output, ACROSS (+5 more)

### Community 88 - "CachePublisher"
Cohesion: 0.14
Nodes (3): CachePublisher, SimpleFileVisitor<>, CachePublisherTest

### Community 89 - "Boundary"
Cohesion: 0.12
Nodes (6): ChunkCatchUp, Boundary, Delta, Scope, ChunkCatchUpSessionTest, ChunkCatchUpTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.19
Nodes (8): AdmittedDelta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt, Stalled

### Community 91 - "Classified"
Cohesion: 0.13
Nodes (15): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+7 more)

### Community 92 - "land"
Cohesion: 0.09
Nodes (26): needs, permissions, runs-on, timeout-minutes, concurrency, cancel-in-progress, group, if (+18 more)

### Community 93 - ".stage"
Cohesion: 0.14
Nodes (7): ChunkHeightmapRestore, Layer, ChunkTerrainRestore, Staged, ChunkHeightmapRestoreTest, ChunkTerrainRestoreTest, `extra` chunk metadata

### Community 94 - "Snapshot adapter"
Cohesion: 0.07
Nodes (27): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Encoding and restore, Entities and AI, `extra.block_events`, Fail-closed rules (+19 more)

### Community 96 - "InputDelivery"
Cohesion: 0.15
Nodes (11): InputDelivery, InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY (+3 more)

### Community 97 - "SyncManifest"
Cohesion: 0.11
Nodes (3): RuntimeArtifact, SyncManifest, SyncManifestTest

### Community 98 - "CompletedCycles"
Cohesion: 0.08
Nodes (14): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+6 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 103 - ".rejects"
Cohesion: 0.06
Nodes (6): CacheDeclaration, ManifestEntry, CacheDeclarationTest, Check, ManifestEntryTest, SyncWireTest

### Community 104 - "ResidentChunkLightBoundary.java"
Cohesion: 0.10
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

### Community 109 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 112 - "ClientSyncBridge"
Cohesion: 0.12
Nodes (6): ClientNetworkBridge, ClientSyncBridge, Play, Retention, ClientSyncBridgeTest, Link

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.16
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 115 - "State"
Cohesion: 0.11
Nodes (4): Partitions, PartitionState, State, ChunkSnapshotCaptureTest

### Community 116 - "BandFactsTest"
Cohesion: 0.16
Nodes (4): BandFacts, BlockEntityShape, ProposedCell, BandFactsTest

### Community 119 - "ConsolidationScopeProjectionTest"
Cohesion: 0.22
Nodes (4): Scope, ConsolidationScopeProjection, HeldMember, ConsolidationScopeProjectionTest

### Community 120 - ".resolve"
Cohesion: 0.10
Nodes (15): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+7 more)

### Community 121 - ".loadManifest"
Cohesion: 0.29
Nodes (5): AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

### Community 122 - "OneShotStateMixin"
Cohesion: 0.13
Nodes (6): AcquirePoiMixin, OneShotStateMixin, SetClosestHomeAsWalkTargetMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - "ExecutionSource"
Cohesion: 0.17
Nodes (3): ExecutionSource, FrozenExecutionSource, SyncFailure

### Community 131 - ".captureSelector"
Cohesion: 0.11
Nodes (3): GoalCoverage, GoalField, GoalCoverageTest

### Community 134 - "CycleResendAdmissionTest"
Cohesion: 0.19
Nodes (3): CycleResendHistory, Batch, CycleResendAdmissionTest

### Community 135 - "Chunk"
Cohesion: 0.10
Nodes (17): ConsolidationReservations, BorderBandIndex, Boundary, Chunk, Detection, Revision, Summary, ConsolidationSourcePlanner (+9 more)

### Community 136 - ".installFirstAtPausedTickTail"
Cohesion: 0.11
Nodes (8): ChestInventoryRestore, ResidentChunkSnapshotInstall, ExpectedBaseline, Level, Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks

### Community 137 - "RedstoneSetGraphTest"
Cohesion: 0.12
Nodes (5): Coverage, PARTIAL, UNBOUNDED, Component, RedstoneSetGraphTest

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.20
Nodes (3): FixedChunkCycleRetention, Result, FixedChunkCycleRetentionTest

### Community 140 - "InputScope"
Cohesion: 0.25
Nodes (3): InputScope, InputSequencer, Action

### Community 143 - "net.minecraft.world.level.LevelHeightAccessor"
Cohesion: 0.17
Nodes (4): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, HolderOwner<>

### Community 149 - "PublishedLightGate"
Cohesion: 0.13
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 163 - "ServerSyncCoordinator.java"
Cohesion: 0.04
Nodes (6): SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart, SimpleFileVisitor<>, SimpleFileVisitor<>

### Community 164 - "ChunkHashComparerTest"
Cohesion: 0.12
Nodes (11): ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP, Frontier (+3 more)

### Community 165 - "org.junit.jupiter.api.Test"
Cohesion: 0.05
Nodes (9): Footprint, Move, CycleResendHistoryTest, ProtocolVersionTest, CacheUseIndexTest, ExecutionSourceTest, NativePistonProposalAdapterTest, ResidentPositionCoverageTest (+1 more)

### Community 166 - "OneShotFixture"
Cohesion: 0.07
Nodes (3): DoorInteraction, OneShotCapture, OneShotFixture

### Community 167 - "SubServer"
Cohesion: 0.11
Nodes (16): HELD, Reservation, SubServer, RESOLVED, DependencyRuleRegistry, Identity, Kind, MOVEMENT (+8 more)

### Community 181 - "CacheEvictionFlow"
Cohesion: 0.31
Nodes (3): CacheEvictionFlow, Pass, Settlement

### Community 182 - "Status"
Cohesion: 0.11
Nodes (13): Status, MISSING, STALE, UNSUPPORTED, WORLD_UNSUPPORTED, NativePistonProposalAdapter, Proposal, ResidentPositionCoverage (+5 more)

### Community 187 - ".forSave"
Cohesion: 0.18
Nodes (3): WorldRoot, WorldRoots, WorldRootsTest

### Community 203 - "InputFrontierBindingTest"
Cohesion: 0.27
Nodes (4): InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest

### Community 207 - "ConsolidationAttemptLedgerTest"
Cohesion: 0.21
Nodes (3): Suppressed, Reclaim, ConsolidationAttemptLedgerTest

### Community 210 - "CompositeBehaviorMixin.java"
Cohesion: 0.11
Nodes (6): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 211 - "CoWorldServer.java"
Cohesion: 0.08
Nodes (5): ClientSettings, HelloSender, CoWorldDefaults, ProtocolVersion, CoWorldLog

### Community 212 - "ReleaseAppTests"
Cohesion: 0.15
Nodes (7): CheckedArtifact, Plan, stage_build(), stage_ref(), ReleaseAppTests, check(), invoke()

### Community 217 - "Answer"
Cohesion: 0.11
Nodes (6): Answer, Flag, Unknown, BandFactSource, BandFactSource, BandFactSource

### Community 239 - "SnapshotEntityGraph"
Cohesion: 0.33
Nodes (3): SnapshotEntityGraph, Member, Row

### Community 251 - "State"
Cohesion: 0.33
Nodes (6): State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 256 - "CoWorldLog"
Cohesion: 0.10
Nodes (10): CoWorldLog, CoWorldLog, CoWorldLogTest, Capture and restore, Exact encoding, Narrow native routing, Partition model, `random` compound (+2 more)

### Community 257 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 267 - "WorldBootstrapStaging"
Cohesion: 0.13
Nodes (5): WorldBootstrapStaging, AfterManifest, SaveGeneration, SimpleFileVisitor<>, WorldManifest

### Community 268 - "SyncIdentity"
Cohesion: 0.14
Nodes (6): CacheEvictionInventory, CacheEvictionOrder, Ranked, UseReader, SyncIdentity, CacheEvictionInventoryTest

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 279 - "Offer"
Cohesion: 0.11
Nodes (7): Abort, Attempt, Boundary, Commit, FinalState, Offer, OwnershipLedgerTest

### Community 281 - "ChunkCatchUpSession"
Cohesion: 0.17
Nodes (5): ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 284 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 287 - ".nextPart"
Cohesion: 0.14
Nodes (7): SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 289 - "Query"
Cohesion: 0.29
Nodes (5): Query, CONDUCTOR, DIRECT_SIGNAL, SIGNAL, SUPPORT

### Community 291 - ".replaceAtPausedTickTail"
Cohesion: 0.24
Nodes (3): ResidentChunkMetadataRestore, MapRows, ResidentChunkMetadataRestoreTest

### Community 294 - "CompoundFrame"
Cohesion: 0.21
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 295 - ".project"
Cohesion: 0.25
Nodes (3): StoppedReceipt, ObservedStopProjection, StopAttemptBinding

### Community 303 - "Phase"
Cohesion: 0.25
Nodes (8): Phase, ARMED, CANCEL_PENDING, CANCELED, OPEN, REVOKED, STOPPED, SUPPRESSED

### Community 304 - "NativeSchedulerEligibility"
Cohesion: 0.33
Nodes (6): NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS, NOT_RESIDENT, WRONG_THREAD

### Community 305 - "CancelStatus"
Cohesion: 0.40
Nodes (5): CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED, NEEDS_NATIVE

### Community 306 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 307 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, PREPARING, READY, STOP_REQUESTED, STOPPED

### Community 308 - "ReservationStatus"
Cohesion: 0.50
Nodes (4): ReservationStatus, ACTIVE, CANCELING, EXPIRED_PENDING_RETIREMENT

## Knowledge Gaps
- **122 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+117 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 843 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **168 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `TransferUnit` to `LedgerBackedArbitrationTest`, `Owner`, `net.minecraft.nbt.ListTag`, `TopologyChangeDecisionTest`, `net.minecraft.world.level.ChunkPos`, `Assignment`, `OwnershipLedger`, `Attempt`, `HandBackTrackerTest`, `HistoryBoundary`, `ConsolidationCancellationWorkTest`, `AdapterManifestTest`, `net.minecraft.world.level.chunk.LevelChunk`, `objects`, `Classified`, `Snapshot adapter`, `ModStateVetoEvidenceTest`, `ConsolidationScopeProjectionTest`, `.snapshotEnvelope`, `Chunk`, `.installFirstAtPausedTickTail`, `arraylist`, `ConsolidationSourcePlannerTest`, `ServerSyncCoordinator.java`, `SubServer`, `ConsolidationAttemptLedgerTest`, `SnapshotEntityGraph`, `SnapshotEntityGraphTest`, `Offer`, `ObservedStopProjectionTest`, `ConsolidationStopProposalTest`, `SourceHandoverFenceTest`, `.bind`?**
  _High betweenness centrality (0.050) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _122 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `org.spongepowered.asm.mixin.Mixin` be split into smaller, more focused modules?**
  _Cohesion score 0.08249496981891348 - nodes in this community are weakly interconnected._
- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldCommon`, `.stage`, `.installFirstAtPausedTickTail`, `CoWorldLog`?**
  _High betweenness centrality (0.031) - this node is a cross-community bridge._
- **Should `CoWorldCommon` be split into smaller, more focused modules?**
  _Cohesion score 0.07881773399014778 - nodes in this community are weakly interconnected._
- **Why does `SyncAdmission` connect `.nextPart` to `.reason`, `ServerSyncCoordinator`, `SyncManifest`, `ServerSyncCoordinator.java`?**
  _High betweenness centrality (0.020) - this node is a cross-community bridge._