# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 347 files · ~212,659 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 5892 nodes · 22163 edges · 288 communities (127 shown, 161 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 2134 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `ff9fa1be`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- .rootCompound
- .replaceAtPausedTickTail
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
- .prepare
- Decline
- dry_run
- Border-only connection detection
- OwnershipLedger
- Ownership handover
- BrainCaptureTest
- ServerSyncCoordinator.java
- PingProber
- CoWorld
- OwnershipLedgerTest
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
- Disconnect
- Server configuration
- Entity handover
- ClientSyncReceiver
- VanillaDirectedSignalRuleTest
- .view
- State
- net.minecraft.nbt.Tag
- CanonicalWriter
- .committedBytes
- .around
- ResidentChunkDeltaBindingTest
- FixedChunkCycleFactsTest
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- Attempt
- assertequals
- ConsolidationAttemptLedgerTest
- HandBackTrackerTest
- ScheduledTickCapture
- .loadOrCreate
- .project
- Chunk
- .reason
- AdapterAccessorTest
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
- ConsolidationHold
- org.spongepowered.asm.mixin.Mixin
- Position
- ConsolidationCornerReservationCompositionTest
- FixedChunkCycleEnvelopeTest
- CachePublisher
- FinalState
- ChunkDeltaReceiver
- Classified
- release.yml
- CompletedCyclesTest
- Snapshot adapter
- AdmittedDeltaTest
- InputReplayWindow
- Footprint
- History
- CoWorld release App rollout
- BackgroundSyncQueueTest
- ExtraCapture
- .refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished
- SyncIdentity
- plan
- stage
- CoWorldLog
- Refusal
- Bugs
- MultiBorderPreviewTest
- ClientSyncBridge
- CacheDeclarationTest
- VillagerBehaviorCapture
- HistoryBoundary
- Raw
- BlockEventCapture
- ConsolidationScopeProjectionTest
- .resolve
- RngCaptureTest
- Hosted release App pilot proposal, not started
- SensingCapture
- VanillaObserverRuleTest
- net.minecraft.world.level.chunk.LevelChunk
- OneShotAccess
- CoWorld Handshake
- ManifestBuilder
- ConsolidationReservationCompositionTest.java
- .get
- .writeValue
- CycleResendAdmissionTest
- net.minecraft.nbt.ListTag
- .loadManifest
- RedstoneSetGraphTest
- NavigationCapture
- FixedChunkCycleRetentionTest
- InputScope
- .load
- NativeScheduledTickBoundary.java
- ChunkSectionRestoreTest
- Reader
- .checkStandaloneData
- arraylist
- SyncAllowance
- AdapterManifestLoader
- ConsolidationSourcePlannerTest
- CoWorldPackets
- OneShotFixture
- ChunkHashComparerTest
- org.junit.jupiter.api.Test
- CompositeBehaviorMixin.java
- SnapshotArmorStandRestore.java
- CanonicalReader
- uuid
- NativePistonProposalAdapter.java
- ResidentChunkLightBoundary.java
- TokenBucketTest
- InputFrontierBindingTest
- CanonicalNbtTest
- VanillaObserverRearNotificationRuleTest
- PublishedLightGate
- ResidentBorderBandCaptureTest
- .prepare
- ChestInventoryRestore.java
- net.minecraft.world.level.LevelHeightAccessor
- .read
- env
- ResidentOutputCycleFactsTest
- PathCapture
- Handshake
- SyncWireTest
- java.io.DataOutput
- net.minecraft.world.level.ChunkPos
- UnknownRandomSource
- MovementBehaviorCapture
- Offer
- check
- land
- Partition
- ConnectionSendMixin.java
- CompoundFrame
- java.nio.file.SecureDirectoryStream
- net.minecraft.world.entity.LivingEntity
- PiglinAiMixin.java
- SnapshotEntityGraphTest
- .hash
- CacheEvictionOrder
- Phase
- Policy
- State
- .capture

## God Nodes (most connected - your core abstractions)
1. `TransferUnit` - 173 edges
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
- `Hello validation and cache handoff` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Packet and component responsibilities` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- ``subTickCount`` --references--> `TransferUnit`  [INFERRED]
  docs/adapter.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/types/TransferUnit.java

## Import Cycles
- None detected.

## Communities (288 total, 161 thin omitted)

### Community 1 - ".replaceAtPausedTickTail"
Cohesion: 0.24
Nodes (3): ResidentChunkMetadataRestore, MapRows, ResidentChunkMetadataRestoreTest

### Community 2 - "coremodel.md"
Cohesion: 0.33
Nodes (3): How a test looks, Testing, CoWorld

### Community 3 - "CoWorldCommon"
Cohesion: 0.09
Nodes (20): CoWorldClientClient, CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server package (+12 more)

### Community 4 - "LedgerBackedArbitrationTest"
Cohesion: 0.07
Nodes (18): ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner (+10 more)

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
Cohesion: 0.19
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

### Community 19 - ".prepare"
Cohesion: 0.20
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

### Community 23 - "OwnershipLedger"
Cohesion: 0.11
Nodes (17): ConsolidationAttempts, Cancellation, CommitPlan, Endpoint, Group, Id, NativeCommit, Progress (+9 more)

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "BrainCaptureTest"
Cohesion: 0.09
Nodes (6): Prepared, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "ServerSyncCoordinator.java"
Cohesion: 0.06
Nodes (7): CoWorldDefaults, ProtocolVersion, SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart, SyncAdmission

### Community 27 - "PingProber"
Cohesion: 0.07
Nodes (10): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber, Echo (+2 more)

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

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
Cohesion: 0.17
Nodes (5): Change, Target, CycleEnvelopeCodec, Envelope, Limits

### Community 41 - "Assignment"
Cohesion: 0.08
Nodes (13): CrossingPredictor, Assignment, OwnerLookup, Position, LedgerOwnerLookup, PlayerAuthorityTracker, StandbyChange, TickCompletion (+5 more)

### Community 42 - "SyncManifest"
Cohesion: 0.09
Nodes (6): ManifestEntry, RuntimeArtifact, SyncManifest, Check, ManifestEntryTest, SyncManifestTest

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

### Community 52 - ".view"
Cohesion: 0.22
Nodes (3): ArbitrationRoundReservations, Round, ArbitrationRoundReservationsTest

### Community 53 - "State"
Cohesion: 0.09
Nodes (4): RngCapture, Partitions, PartitionState, State

### Community 54 - "net.minecraft.nbt.Tag"
Cohesion: 0.09
Nodes (6): BrainCapture, LiveMemories, EntityMemoryCapture, Binding, VisibilityMemoryCapture, VisibilityMemoryCaptureTest

### Community 55 - "CanonicalWriter"
Cohesion: 0.08
Nodes (3): CanonicalNbt, CanonicalWriter, BlockCaptureTest

### Community 56 - ".committedBytes"
Cohesion: 0.10
Nodes (6): SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsageTest

### Community 57 - ".around"
Cohesion: 0.16
Nodes (3): TpsGuard, TpsGuardTest, ActiveCacheAreaTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.20
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "FixedChunkCycleFactsTest"
Cohesion: 0.12
Nodes (4): Boundary, ResidentOutputCycleFacts, Facts, FixedChunkCycleFactsTest

### Community 60 - "net.minecraft.world.entity.ai.behavior.BehaviorControl"
Cohesion: 0.15
Nodes (5): AcquirePoiMixin, GoToClosestVillageMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 61 - "Attempt"
Cohesion: 0.06
Nodes (24): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+16 more)

### Community 63 - "ConsolidationAttemptLedgerTest"
Cohesion: 0.18
Nodes (7): CancelEvidence, Disarmed, Resumed, Suppressed, Reclaim, Scope, ConsolidationAttemptLedgerTest

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.08
Nodes (7): ChunkSnapshotCapture, NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 69 - "Chunk"
Cohesion: 0.08
Nodes (27): BorderBandIndex, Boundary, Chunk, Detection, Revision, Status, MISSING, STALE (+19 more)

### Community 70 - ".reason"
Cohesion: 0.08
Nodes (10): ExecutionRoot, ExecutionSnapshot, SelectedRoots, ExecutionSourceTest, Setup, Fixtures, ManifestBuilderTest, SyncAdmissionTest (+2 more)

### Community 71 - "AdapterAccessorTest"
Cohesion: 0.12
Nodes (4): MethodAccessor, Mismatch, AdapterAccessorTest, Fixture

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.08
Nodes (12): Pin, ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE (+4 more)

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.19
Nodes (3): CoWorldServer, ServerSyncCoordinator, Session

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.16
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 78 - "Boundary"
Cohesion: 0.08
Nodes (11): ChunkCatchUp, Boundary, Delta, Scope, ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED (+3 more)

### Community 79 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 82 - "ResidentChunkSourceDriver"
Cohesion: 0.10
Nodes (11): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+3 more)

### Community 83 - "ConsolidationHold"
Cohesion: 0.14
Nodes (6): ConsolidationReservations, ConsolidationHold, ConsolidationStopProposal, MemberView, ReadinessBinding, ConsolidationReservationCompositionTest

### Community 84 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.12
Nodes (10): BabyFollowAdultMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetHiddenStateMixin, SetWalkTargetFromBlockMemoryMixin, SetWalkTargetFromLookTargetMixin (+2 more)

### Community 85 - "Position"
Cohesion: 0.09
Nodes (10): Bands, Position, UnsupportedDependency, Dependency, Rule, VanillaDirectedSignalRule, VanillaObserverRearNotificationRule, VanillaObserverRule (+2 more)

### Community 89 - "FinalState"
Cohesion: 0.21
Nodes (5): Boundary, Commit, FinalState, Owner, LedgerOwnerLookupTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.18
Nodes (8): AdmittedDelta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt, Stalled

### Community 91 - "Classified"
Cohesion: 0.17
Nodes (9): ModStateClassifier, Classified, Decision, Declined, RequiredMod, Revision, ModStateTransferVeto, ModStateClassifierTest (+1 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.06
Nodes (31): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Capture and restore, Encoding and restore, Entities and AI, Exact encoding (+23 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.15
Nodes (10): InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY, RETIRED (+2 more)

### Community 97 - "Footprint"
Cohesion: 0.12
Nodes (4): Footprint, Move, NativePistonProposalAdapterTest, VanillaPistonMoveFootprintTest

### Community 98 - "History"
Cohesion: 0.07
Nodes (24): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+16 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 104 - ".refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished"
Cohesion: 0.17
Nodes (5): ChunkLightRestore, Layer, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 105 - "SyncIdentity"
Cohesion: 0.22
Nodes (5): SyncIdentity, ModStateVetoEvidence, Applicability, Scope, ModStateVetoEvidenceTest

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - "CoWorldLog"
Cohesion: 0.10
Nodes (5): CoWorldLog, CoWorldLog, CoWorldLog, CoWorldLogTest, Verified native shape

### Community 109 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 112 - "ClientSyncBridge"
Cohesion: 0.11
Nodes (8): ClientNetworkBridge, ClientSyncBridge, Play, Retention, ClientSettings, HelloSender, ClientSyncBridgeTest, Link

### Community 113 - "CacheDeclarationTest"
Cohesion: 0.14
Nodes (3): CacheDeclaration, CacheDeclarationTest, 9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 115 - "HistoryBoundary"
Cohesion: 0.11
Nodes (8): ConsolidationReadiness, HistoryBoundary, Observation, PreparedRoster, Receipt, ConsolidationReadinessCompositionTest, ConsolidationReadinessTest, ConsolidationStopProposalTest

### Community 120 - ".resolve"
Cohesion: 0.11
Nodes (13): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+5 more)

### Community 121 - "RngCaptureTest"
Cohesion: 0.20
Nodes (3): RngCaptureTest, LegacyRandomSource, LegacyRandomSource

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 126 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.09
Nodes (16): NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkBlockRestore, ResidentChunkSnapshotInstall, ExpectedBaseline, ResidentChunkSourceTrack (+8 more)

### Community 127 - "OneShotAccess"
Cohesion: 0.13
Nodes (5): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin, SetClosestHomeAsWalkTargetMixin

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - "ManifestBuilder"
Cohesion: 0.07
Nodes (11): ExecutionSource, FrozenExecutionSource, ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher, Stamp (+3 more)

### Community 130 - "ConsolidationReservationCompositionTest.java"
Cohesion: 0.13
Nodes (18): HELD, RESOLVED, DependencyRuleRegistry, Coverage, PARTIAL, UNBOUNDED, Identity, Kind (+10 more)

### Community 131 - ".get"
Cohesion: 0.08
Nodes (4): AdapterAccessor, GoalCoverage, GoalField, GoalCoverageTest

### Community 134 - "CycleResendAdmissionTest"
Cohesion: 0.18
Nodes (3): CycleResendHistory, Batch, CycleResendAdmissionTest

### Community 135 - "net.minecraft.nbt.ListTag"
Cohesion: 0.12
Nodes (9): BlockSnapshotRestore, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow, TickRows (+1 more)

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.15
Nodes (7): FixedChunkCycleRetention, Result, ScopeState, CHANGING, FIXED_ACTIVE, PAUSED, FixedChunkCycleRetentionTest

### Community 140 - "InputScope"
Cohesion: 0.23
Nodes (4): InputDelivery, InputScope, InputSequencer, Action

### Community 141 - ".load"
Cohesion: 0.17
Nodes (3): CoWorldConfig, CoWorldConfigTest, Setting

### Community 143 - "ChunkSectionRestoreTest"
Cohesion: 0.14
Nodes (5): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, ChunkSectionRestoreTest, HolderOwner<>

### Community 149 - "AdapterManifestLoader"
Cohesion: 0.18
Nodes (6): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader

### Community 164 - "ChunkHashComparerTest"
Cohesion: 0.18
Nodes (10): ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP, Frontier (+2 more)

### Community 165 - "org.junit.jupiter.api.Test"
Cohesion: 0.06
Nodes (6): CycleResendHistoryTest, CanonicalWriterTest, NativeScheduledTickBoundaryTest, ProtocolVersionTest, CacheUseIndexTest, ChunkCatchUpSessionTest

### Community 166 - "CompositeBehaviorMixin.java"
Cohesion: 0.12
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 167 - "SnapshotArmorStandRestore.java"
Cohesion: 0.18
Nodes (4): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row

### Community 182 - "NativePistonProposalAdapter.java"
Cohesion: 0.09
Nodes (9): NativePistonProposalAdapter, Proposal, ResidentPositionCoverage, Candidate, Proof, VanillaPistonMoveFootprint, Refused, Result (+1 more)

### Community 187 - "ResidentChunkLightBoundary.java"
Cohesion: 0.17
Nodes (3): ResidentChunkLightBoundary, Access, View

### Community 203 - "InputFrontierBindingTest"
Cohesion: 0.25
Nodes (4): InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest

### Community 206 - "PublishedLightGate"
Cohesion: 0.13
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 209 - "ChestInventoryRestore.java"
Cohesion: 0.12
Nodes (6): ChestInventoryRestore, ChestInventoryRestoreTest, Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks

### Community 210 - "net.minecraft.world.level.LevelHeightAccessor"
Cohesion: 0.14
Nodes (7): ChunkHeightmapRestore, Layer, ChunkTerrainRestore, Staged, ChunkHeightmapRestoreTest, ChunkTerrainRestoreTest, `extra` chunk metadata

### Community 212 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 215 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 220 - "java.io.DataOutput"
Cohesion: 0.14
Nodes (4): ValueCodec<Chunk>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

### Community 239 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.06
Nodes (22): TransferUnit, Proposal, View, Phase, ACTIVE, COMPLETE, GRACE, RECOVERY (+14 more)

### Community 251 - "Offer"
Cohesion: 0.11
Nodes (16): Attempt, ConsolidationOccupancy, Fence, Offer, Phase, PREPARING, READY, STOP_REQUESTED (+8 more)

### Community 254 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 255 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 257 - "ConnectionSendMixin.java"
Cohesion: 0.26
Nodes (3): ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 267 - "CompoundFrame"
Cohesion: 0.21
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.20
Nodes (3): VisibilityMemoryAccess, SetEntityLookTargetSometimesMixin, VisibilityMemoryMixin

### Community 283 - "CacheEvictionOrder"
Cohesion: 0.36
Nodes (3): CacheEvictionOrder, Ranked, UseReader

### Community 284 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 285 - "Policy"
Cohesion: 0.33
Nodes (6): Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE, TRANSFERABLE_SIMULATION, UNSUPPORTED

### Community 286 - "State"
Cohesion: 0.33
Nodes (6): State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

## Knowledge Gaps
- **109 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+104 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 819 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **161 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `CacheDeclaration` connect `CacheDeclarationTest` to `net.minecraft.network.FriendlyByteBuf`, `ServerSyncCoordinator.java`, `Technical Plan (Architecture)`, `SyncManifest`, `list`, `ClientSyncBridge`, `CoWorldPackets`, `Handshake`?**
  _High betweenness centrality (0.040) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _109 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `.rootCompound` be split into smaller, more focused modules?**
  _Cohesion score 0.13015873015873017 - nodes in this community are weakly interconnected._
- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `.rootCompound`, `LedgerBackedArbitrationTest`, `OwnershipLedger`, `OwnershipLedgerTest`, `TopologyChangeDecisionTest`, `RngCapture.java`, `Assignment`, `.view`, `Attempt`, `assertequals`, `ConsolidationAttemptLedgerTest`, `HandBackTrackerTest`, `Chunk`, `AdapterManifestTest`, `ConsolidationHold`, `ConsolidationCornerReservationCompositionTest`, `FinalState`, `Classified`, `Snapshot adapter`, `SyncIdentity`, `HistoryBoundary`, `net.minecraft.world.level.chunk.LevelChunk`, `ConsolidationReservationCompositionTest.java`, `net.minecraft.nbt.ListTag`, `arraylist`, `ConsolidationSourcePlannerTest`, `SnapshotArmorStandRestore.java`, `uuid`, `Offer`, `SnapshotEntityGraphTest`?**
  _High betweenness centrality (0.037) - this node is a cross-community bridge._
- **Should `CoWorldCommon` be split into smaller, more focused modules?**
  _Cohesion score 0.09333333333333334 - nodes in this community are weakly interconnected._
- **Why does `SyncManifest` connect `SyncManifest` to `net.minecraft.network.FriendlyByteBuf`, `ServerSyncCoordinator.java`, `SyncAttemptTest`, `list`, `ClientSyncReceiver`, `assertequals`, `.reason`, `SyncAttempt`, `ServerSyncCoordinator`, `CachePublisher`, `ClientSyncBridge`, `ManifestBuilder`, `CoWorldPackets`, `net.minecraft.world.level.ChunkPos`?**
  _High betweenness centrality (0.026) - this node is a cross-community bridge._