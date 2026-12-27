# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 373 files · ~237,235 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 6474 nodes · 24731 edges · 303 communities (137 shown, 166 thin omitted)
- Extraction: 91% EXTRACTED · 9% INFERRED · 0% AMBIGUOUS · INFERRED: 2315 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `3c811e9a`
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
- HelloTest
- AGENTS.md
- pull_request_template.md
- Syncing order
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- net.minecraft.network.protocol.common.custom.CustomPacketPayload
- dry_run
- Border-only connection detection
- OwnershipLedger.java
- Ownership handover
- BrainCaptureTest
- BandFactCanary
- PingProber
- CoWorld
- Face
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
- OwnershipLedger
- VanillaDirectedSignalRuleTest
- SyncFilePart
- RngCaptureTest
- net.minecraft.world.entity.Entity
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
- ConsolidationCornerReservationCompositionTest
- .project
- ConsolidationCancellationWorkTest
- .reason
- .field
- CycleEnvelopeCodecTest
- with
- SyncAttempt
- ServerSyncCoordinator
- CacheEvictionGuardTest
- AdapterManifestTest
- net.minecraft.core.BlockPos
- SyncSendLedger
- .select
- InputWatermark
- ResidentOutputCycleFactsTest
- TransferUnit
- SyncAllowance
- Position
- org.junit.jupiter.api.Test
- .view
- CachePublisher
- Boundary
- ChunkDeltaReceiver
- Classified
- release.yml
- .stage
- Snapshot adapter
- AdmittedDeltaTest
- InputDelivery
- SyncManifest
- CompletedCycles
- CoWorld release App rollout
- BackgroundSyncQueueTest
- .rejects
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
- Partitions
- BandFactsTest
- BlockEventCapture
- ConsolidationScopeProjectionTest
- .resolve
- .loadManifest
- ResidentChunkSourceTrack
- Hosted release App pilot proposal, not started
- SensingCapture
- VanillaObserverRearNotificationRuleTest
- RngCaptureTest.java
- .end
- CoWorld Handshake
- .nextPart
- .snapshotEnvelope
- .captureSelector
- .writeValue
- CycleResendAdmissionTest
- Chunk
- CoWorldPacketsValidationTest
- RedstoneSetGraphTest
- NavigationCapture
- FixedChunkCycleRetentionTest
- InputScope
- AdapterManifestLoader
- MultiBorderPreviewTest
- net.minecraft.world.level.biome.Biome
- Reader
- ExtraCapture
- arraylist
- State
- PublishedLightGate
- ConsolidationSourcePlannerTest
- list
- assertthrows
- ChunkHashComparerTest
- .capture
- OneShotStateMixin
- ConsolidationReservationCompositionTest.java
- VanillaBandFactsTest
- java.nio.file.SecureDirectoryStream
- GoalCoverage
- WorldRoots
- TokenBucketTest
- InputFrontierBindingTest
- CanonicalNbtTest
- net.minecraft.network.FriendlyByteBuf
- AdapterAccessorTest
- Frontier
- CanonicalReader
- CompositeBehaviorMixin.java
- ResidentChunkLightBoundary
- .stage
- VanillaObserverRuleTest
- PathCapture
- CoWorldServer
- env
- check
- SnapshotArmorStandRestore.java
- SnapshotEntityGraphTest
- UnknownRandomSource
- CanonicalWriter
- ProtocolVersionTest
- .planVerified
- Handshake
- WorldBootstrapStaging
- SyncIdentity
- net.minecraft.world.entity.LivingEntity
- Offer
- land
- ChunkCatchUpSession
- .capture
- Technical Plan (Architecture)
- .stage
- ChunkSectionRestoreTest
- Query
- AdapterManifestException
- .replaceAtPausedTickTail
- ConsolidationStopProposalTest
- CompoundFrame
- Request
- HandshakeHandler
- ReservationStatus

## God Nodes (most connected - your core abstractions)
1. `TransferUnit` - 180 edges
2. `Position` - 144 edges
3. `OwnershipLedger` - 127 edges
4. `CanonicalWriter` - 113 edges
5. `Chunk` - 95 edges
6. `SyncManifest` - 94 edges
7. `Boundary` - 85 edges
8. `ManifestEntry` - 82 edges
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

## Communities (303 total, 166 thin omitted)

### Community 1 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.06
Nodes (21): OneShotAccess, AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, PiglinAiMixin, RandomStrollMixin (+13 more)

### Community 2 - "coremodel.md"
Cohesion: 0.33
Nodes (3): How a test looks, Testing, CoWorld

### Community 3 - "CoWorldCommon"
Cohesion: 0.09
Nodes (20): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server ownership tests, Server package (+12 more)

### Community 4 - "LedgerBackedArbitrationTest"
Cohesion: 0.07
Nodes (20): ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner (+12 more)

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.06
Nodes (9): BlockEntityCapture, PistonState, ChestInventoryRestore, ChunkBlockEntityRestore, Level, BlockEntityCaptureTest, ChestInventoryRestoreTest, ChunkBlockEntityRestoreTest (+1 more)

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "History"
Cohesion: 0.08
Nodes (14): Boundary, Chunk, Frontier, Group, History, InstalledScope, FixedChunkCycleFacts, Result (+6 more)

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
Cohesion: 0.09
Nodes (9): InputSnapshotCodec, Decoded, Limits, ValueCodec, ValueCodec<Chunk>, InputSnapshotCodecTest, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String> (+1 more)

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
Nodes (4): CompositeBehaviorCapture, MovementBehaviorCapture, TimedBehaviorCapture, Slot

### Community 20 - "net.minecraft.network.protocol.common.custom.CustomPacketPayload"
Cohesion: 0.09
Nodes (5): Accept, Decline, SyncCacheStatus, AcceptTest, DeclineTest

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Border-only connection detection"
Cohesion: 0.20
Nodes (10): Band facts, Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Dependency-rule requirements, Minimum detector validation cases, Purpose, Redstone (+2 more)

### Community 23 - "OwnershipLedger.java"
Cohesion: 0.18
Nodes (11): ConsolidationAttempts, CommitPlan, Group, Id, NativeCommit, Progress, Source, Stopped (+3 more)

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "BrainCaptureTest"
Cohesion: 0.09
Nodes (6): Prepared, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "BandFactCanary"
Cohesion: 0.17
Nodes (4): BandFactCanary, Declaration, Drift, ProbeGetter

### Community 27 - "PingProber"
Cohesion: 0.21
Nodes (3): PingProber, Echo, Pending

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - "Face"
Cohesion: 0.22
Nodes (7): Face, DOWN, EAST, NORTH, SOUTH, UP, WEST

### Community 35 - "SyncAttemptTest"
Cohesion: 0.13
Nodes (5): CachePins, WriteQueue, CacheEvictionOrderTest, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 37 - "Fact"
Cohesion: 0.07
Nodes (11): Answer, Flag, Unknown, Fact, BandFactSource, PlannedFact, UnreadableFacts, VanillaBandFacts (+3 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 40 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.06
Nodes (13): Frontier, Phase, ACTIVE, COMPLETE, GRACE, RECOVERY, RETURNING, RealServer (+5 more)

### Community 41 - "Assignment"
Cohesion: 0.07
Nodes (14): CrossingPredictor, Assignment, OwnerLookup, Position, LedgerOwnerLookup, PlayerAuthorityTracker, StandbyChange, TickCompletion (+6 more)

### Community 42 - ".forSave"
Cohesion: 0.16
Nodes (3): WorldManifest, WorldManifestEntry, WorldManifestTest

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
Cohesion: 0.11
Nodes (15): Cancellation, ConsolidationCancellationWork, OwnershipLedger, Chunk, Committed, ConsolidationHold, ConsolidationStopProposal, Fence (+7 more)

### Community 51 - "VanillaDirectedSignalRuleTest"
Cohesion: 0.07
Nodes (4): CoWorldConfig, CoWorldConfigTest, Setting, VanillaDirectedSignalRuleTest

### Community 52 - "SyncFilePart"
Cohesion: 0.13
Nodes (3): SyncFilePart, ClientSyncReceiver, ClientSyncReceiverTest

### Community 53 - "RngCaptureTest"
Cohesion: 0.20
Nodes (3): RngCaptureTest, LegacyRandomSource, LegacyRandomSource

### Community 54 - "net.minecraft.world.entity.Entity"
Cohesion: 0.11
Nodes (4): BrainCapture, LiveMemories, EntityMemoryCapture, Binding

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
Cohesion: 0.11
Nodes (5): NativeScheduledRandom, Access, Claim, NativeScheduledRandomMixin, NativeScheduledRandomTest

### Community 60 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.08
Nodes (5): EntityCapture, CreeperSwelling, Overlay, EntityCaptureTest, SnapshotArmorStandRestoreTest

### Community 61 - "Attempt"
Cohesion: 0.05
Nodes (24): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+16 more)

### Community 63 - "CycleEnvelopeCodec"
Cohesion: 0.15
Nodes (5): Change, Target, CycleEnvelopeCodec, Envelope, Limits

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.08
Nodes (10): ChunkSnapshotCapture, NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest, Blocks restore staging (+2 more)

### Community 66 - "HistoryBoundary"
Cohesion: 0.15
Nodes (7): ConsolidationReadiness, HistoryBoundary, Observation, PreparedRoster, Receipt, ConsolidationReadinessCompositionTest, ConsolidationReadinessTest

### Community 70 - ".reason"
Cohesion: 0.12
Nodes (8): ExecutionRoot, ExecutionSnapshot, SelectedRoots, ExecutionSourceTest, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 71 - ".field"
Cohesion: 0.14
Nodes (3): AdapterAccessor, Mismatch, Timing

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.10
Nodes (12): Pin, ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE (+4 more)

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.16
Nodes (3): ServerSyncCoordinator, Session, ServerSyncCoordinatorTest

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.17
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 78 - "net.minecraft.core.BlockPos"
Cohesion: 0.04
Nodes (19): NativeScheduledTickBoundary, NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkBlockRestore, SnapshotEnvelopeBatch, BiomeRows (+11 more)

### Community 79 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 82 - "ResidentOutputCycleFactsTest"
Cohesion: 0.06
Nodes (13): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+5 more)

### Community 83 - "TransferUnit"
Cohesion: 0.13
Nodes (15): TransferUnit, ConsolidationReservations, Revision, ConsolidationSourcePlanner, Plan, BorderProposal, TopologyChangeDecision, Outcome (+7 more)

### Community 84 - "SyncAllowance"
Cohesion: 0.08
Nodes (3): SyncAllowance, CacheUseIndexTest, SyncAllowanceTest

### Community 85 - "Position"
Cohesion: 0.09
Nodes (15): Bands, Position, UnsupportedDependency, Dependency, Rule, VanillaDirectedSignalRule, Output, ACROSS (+7 more)

### Community 86 - "org.junit.jupiter.api.Test"
Cohesion: 0.07
Nodes (5): CycleResendHistoryTest, CanonicalWriterTest, NativeScheduledTickBoundaryTest, ChunkCatchUpSessionTest, SyncAdmissionTest

### Community 87 - ".view"
Cohesion: 0.18
Nodes (3): ArbitrationRoundReservations, Round, ArbitrationRoundReservationsTest

### Community 88 - "CachePublisher"
Cohesion: 0.14
Nodes (3): CachePublisher, SimpleFileVisitor<>, CachePublisherTest

### Community 89 - "Boundary"
Cohesion: 0.10
Nodes (7): ChunkCatchUp, Boundary, Delta, Scope, Pending, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.11
Nodes (13): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED, ChunkDeltaReceiver (+5 more)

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
Cohesion: 0.06
Nodes (33): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Capture and restore, Encoding and restore, Entities and AI, Exact encoding (+25 more)

### Community 96 - "InputDelivery"
Cohesion: 0.15
Nodes (11): InputDelivery, InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY (+3 more)

### Community 97 - "SyncManifest"
Cohesion: 0.11
Nodes (3): RuntimeArtifact, SyncManifest, SyncManifestTest

### Community 98 - "CompletedCycles"
Cohesion: 0.06
Nodes (18): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+10 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 103 - ".rejects"
Cohesion: 0.07
Nodes (6): CacheDeclaration, ManifestEntry, CacheDeclarationTest, Check, ManifestEntryTest, SyncWireTest

### Community 104 - ".refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished"
Cohesion: 0.17
Nodes (6): ChunkLightRestore, Layer, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter, `extra` chunk metadata

### Community 105 - "ModStateVetoEvidenceTest"
Cohesion: 0.26
Nodes (4): ModStateVetoEvidence, Applicability, Scope, ModStateVetoEvidenceTest

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - ".applyNextAtPausedTickTail"
Cohesion: 0.12
Nodes (4): Limits, ResidentChunkSnapshotInstall, ExpectedBaseline, CanonicalReaderTest

### Community 109 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 112 - "ClientSyncBridge"
Cohesion: 0.06
Nodes (13): ClientNetworkBridge, CoWorldClientClient, ClientSyncBridge, Play, Retention, ClientSettings, HelloSender, CoWorldLog (+5 more)

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.14
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 115 - "Partitions"
Cohesion: 0.12
Nodes (4): Partition, Partitions, PartitionState, PositionRandom

### Community 116 - "BandFactsTest"
Cohesion: 0.10
Nodes (5): BandFacts, BlockEntityShape, ProposedCell, BandFactsTest, BorderBandIndexTest

### Community 119 - "ConsolidationScopeProjectionTest"
Cohesion: 0.22
Nodes (4): Scope, ConsolidationScopeProjection, HeldMember, ConsolidationScopeProjectionTest

### Community 120 - ".resolve"
Cohesion: 0.10
Nodes (15): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+7 more)

### Community 121 - ".loadManifest"
Cohesion: 0.23
Nodes (5): AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

### Community 122 - "ResidentChunkSourceTrack"
Cohesion: 0.15
Nodes (3): ResidentChunkSourceTrack, Started, CanonicalChunkHasherTest

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - ".nextPart"
Cohesion: 0.09
Nodes (10): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+2 more)

### Community 134 - "CycleResendAdmissionTest"
Cohesion: 0.19
Nodes (3): CycleResendHistory, Batch, CycleResendAdmissionTest

### Community 135 - "Chunk"
Cohesion: 0.10
Nodes (15): BorderBandIndex, Boundary, Chunk, Detection, Status, MISSING, STALE, UNSUPPORTED (+7 more)

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.20
Nodes (3): FixedChunkCycleRetention, Result, FixedChunkCycleRetentionTest

### Community 140 - "InputScope"
Cohesion: 0.25
Nodes (3): InputScope, InputSequencer, Action

### Community 143 - "net.minecraft.world.level.biome.Biome"
Cohesion: 0.30
Nodes (3): ResidentChunkBiomeRestore, Change, HolderOwner<>

### Community 149 - "PublishedLightGate"
Cohesion: 0.13
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 163 - "assertthrows"
Cohesion: 0.04
Nodes (7): CoWorldDefaults, ProtocolVersion, SyncPackets, SyncAdmissionResult, SimpleFileVisitor<>, SimpleFileVisitor<>, CoWorldLog

### Community 164 - "ChunkHashComparerTest"
Cohesion: 0.18
Nodes (10): ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP, Frontier (+2 more)

### Community 165 - ".capture"
Cohesion: 0.06
Nodes (13): NativePistonProposalAdapter, Proposal, ResidentPositionCoverage, Candidate, Proof, VanillaPistonMoveFootprint, Footprint, Move (+5 more)

### Community 166 - "OneShotStateMixin"
Cohesion: 0.05
Nodes (6): DoorInteraction, OneShotCapture, TriggerGateAccess, InteractWithDoorMixin, OneShotStateMixin, OneShotFixture

### Community 167 - "ConsolidationReservationCompositionTest.java"
Cohesion: 0.08
Nodes (23): ConsolidationOccupancy, HELD, MemberView, Reservation, ReservationView, UnitView, RESOLVED, DependencyRuleRegistry (+15 more)

### Community 181 - "java.nio.file.SecureDirectoryStream"
Cohesion: 0.17
Nodes (4): CacheEvictionFlow, Pass, Settlement, CacheEvictionInventory

### Community 187 - "WorldRoots"
Cohesion: 0.19
Nodes (3): WorldRoot, WorldRoots, WorldRootsTest

### Community 203 - "InputFrontierBindingTest"
Cohesion: 0.27
Nodes (4): InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest

### Community 206 - "AdapterAccessorTest"
Cohesion: 0.18
Nodes (3): MethodAccessor, AdapterAccessorTest, Fixture

### Community 207 - "Frontier"
Cohesion: 0.14
Nodes (8): CancelEvidence, Disarmed, Resumed, Suppressed, Endpoint, Reclaim, Frontier, ConsolidationAttemptLedgerTest

### Community 210 - "CompositeBehaviorMixin.java"
Cohesion: 0.17
Nodes (4): CompositeBehaviorAccess, CompositeBehaviorMixin, ConnectionSendMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 211 - "ResidentChunkLightBoundary"
Cohesion: 0.30
Nodes (3): ResidentChunkLightBoundary, Access, View

### Community 212 - ".stage"
Cohesion: 0.34
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 217 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 220 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 239 - "SnapshotArmorStandRestore.java"
Cohesion: 0.18
Nodes (4): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row

### Community 257 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 267 - "WorldBootstrapStaging"
Cohesion: 0.13
Nodes (4): WorldBootstrapStaging, AfterManifest, SaveGeneration, SimpleFileVisitor<>

### Community 268 - "SyncIdentity"
Cohesion: 0.17
Nodes (5): CacheEvictionOrder, Ranked, UseReader, SyncIdentity, CacheEvictionInventoryTest

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 279 - "Offer"
Cohesion: 0.11
Nodes (8): Abort, Attempt, Boundary, Commit, FinalState, Offer, Owner, OwnershipLedgerTest

### Community 280 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 281 - "ChunkCatchUpSession"
Cohesion: 0.18
Nodes (5): ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 284 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 289 - "Query"
Cohesion: 0.29
Nodes (5): Query, CONDUCTOR, DIRECT_SIGNAL, SIGNAL, SUPPORT

### Community 291 - ".replaceAtPausedTickTail"
Cohesion: 0.24
Nodes (3): ResidentChunkMetadataRestore, MapRows, ResidentChunkMetadataRestoreTest

### Community 294 - "CompoundFrame"
Cohesion: 0.21
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 306 - "HandshakeHandler"
Cohesion: 0.12
Nodes (7): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, SessionManager

### Community 308 - "ReservationStatus"
Cohesion: 0.50
Nodes (4): ReservationStatus, ACTIVE, CANCELING, EXPIRED_PENDING_RETIREMENT

## Knowledge Gaps
- **122 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+117 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 852 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **166 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `TransferUnit` to `LedgerBackedArbitrationTest`, `History`, `OwnershipLedger.java`, `TopologyChangeDecisionTest`, `net.minecraft.world.level.ChunkPos`, `Assignment`, `OwnershipLedger`, `Attempt`, `HandBackTrackerTest`, `HistoryBoundary`, `ConsolidationCornerReservationCompositionTest`, `ConsolidationCancellationWorkTest`, `AdapterManifestTest`, `net.minecraft.core.BlockPos`, `.view`, `Classified`, `Snapshot adapter`, `ModStateVetoEvidenceTest`, `.applyNextAtPausedTickTail`, `ConsolidationScopeProjectionTest`, `.snapshotEnvelope`, `Chunk`, `arraylist`, `ConsolidationSourcePlannerTest`, `list`, `ConsolidationReservationCompositionTest.java`, `Frontier`, `SnapshotArmorStandRestore.java`, `SnapshotEntityGraphTest`, `Offer`, `ConsolidationStopProposalTest`?**
  _High betweenness centrality (0.043) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _122 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `org.spongepowered.asm.mixin.Mixin` be split into smaller, more focused modules?**
  _Cohesion score 0.06178217821782178 - nodes in this community are weakly interconnected._
- **Why does `CacheDeclaration` connect `.rejects` to `Single implementation list`, `HelloTest`, `ClientSyncBridge`, `arraylist`, `net.minecraft.network.FriendlyByteBuf`, `Handshake`, `Technical Plan (Architecture)`?**
  _High betweenness centrality (0.034) - this node is a cross-community bridge._
- **Should `CoWorldCommon` be split into smaller, more focused modules?**
  _Cohesion score 0.08615384615384615 - nodes in this community are weakly interconnected._
- **Why does `Technical Plan (Architecture)` connect `Technical Plan (Architecture)` to `CoWorld Handshake`?**
  _High betweenness centrality (0.021) - this node is a cross-community bridge._