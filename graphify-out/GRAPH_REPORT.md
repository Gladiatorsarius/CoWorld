# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 351 files · ~217,298 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 5997 nodes · 22745 edges · 280 communities (124 shown, 156 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 2190 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `620ad8ca`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- Limits
- org.spongepowered.asm.mixin.Mixin
- coremodel.md
- CoWorldCommon
- net.minecraft.world.level.ChunkPos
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
- OwnershipLedger
- Ownership handover
- BrainCaptureTest
- ResidentOutputCycleFactsTest
- PingProber
- CoWorld
- .register
- StopAttemptBindingTest.java
- TopologyChangeDecisionTest
- SyncAttemptTest
- release_app.py
- Technical Plan (Architecture)
- Delta sync
- CycleEnvelopeCodec
- Assignment
- .rejects
- Multi-client arbitration
- Player border handover
- Rejoin
- Disconnect
- Server configuration
- Entity handover
- ClientSyncReceiver
- VanillaDirectedSignalRuleTest
- java.util.function.BooleanSupplier
- RngCaptureTest
- BrainCapture
- CanonicalWriterTest
- .committedBytes
- .around
- ResidentChunkDeltaBindingTest
- Frontier
- LedgerBackedArbitrationTest
- Attempt
- .stage
- HandBackTrackerTest
- ScheduledTickCapture
- ResidentChunkSourceOutputStagingTest
- .loadOrCreate
- .project
- ConsolidationHold
- .roots
- .field
- CycleEnvelopeCodecTest
- env
- SyncAttempt
- CoWorldServer.java
- CacheEvictionGuardTest
- AdapterManifestTest
- Boundary
- SyncSendLedger
- .reason
- InputWatermark
- ResidentOutputCycleFactsTest.java
- ReleaseAppTests
- CoWorldPackets
- Dependency
- ConsolidationCornerReservationCompositionTest
- ChunkSectionRestoreTest
- CachePublisher
- CacheEvictionFlowTest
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
- ExtraCapture
- .refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished
- ModStateVetoEvidenceTest
- plan
- stage
- .configuringEitherModuleSetsTheSharedDebugSwitch
- Refusal
- Bugs
- MultiBorderPreviewTest
- ClientSyncBridge
- SyncAllowance
- VillagerBehaviorCapture
- FixedChunkCycleEnvelopeTest
- Raw
- BlockEventCapture
- ConsolidationScopeProjectionTest
- .resolve
- ManifestBuilder
- ConsolidationReservationCompositionTest.java
- Hosted release App pilot proposal, not started
- SensingCaptureTest.java
- State
- net.minecraft.world.level.chunk.LevelChunk
- Partitions
- CoWorld Handshake
- SyncAdmission
- .view
- .captureSelector
- java.io.DataOutput
- CycleResendAdmissionTest
- Chunk
- Root field mapping
- RedstoneSetGraphTest
- NavigationCapture
- FixedChunkCycleRetentionTest
- InputScope
- CachePins
- VanillaObserverRearNotificationRuleTest
- CoWorldLog
- Reader
- .requireSamePlainMetadata
- arraylist
- EntityMemoryCapture
- PublishedLightGate
- ConsolidationSourcePlannerTest
- RngCapture
- ServerSyncCoordinator.java
- ChunkHashComparerTest.java
- org.junit.jupiter.api.Test
- CompositeBehaviorMixin.java
- CacheEvictionFlow
- UnknownRandomSource
- Position
- SnapshotEnvelopeBatch
- TokenBucketTest
- InputFrontierBindingTest
- CanonicalNbtTest
- Partition
- ConsolidationCancellationWorkTest
- ResidentBorderBandCaptureTest
- OneShotFixture
- .checkStandaloneData
- Publication
- State
- VanillaObserverRuleTest
- PathCapture
- Handshake
- SyncWireTest
- State
- testing.md
- State
- CanonicalWriter
- PingProber.java
- SyncIdentity
- net.minecraft.world.entity.LivingEntity
- Offer
- SnapshotEntityGraphTest
- CanonicalReader
- CompoundFrame
- History

## God Nodes (most connected - your core abstractions)
1. `TransferUnit` - 180 edges
2. `OwnershipLedger` - 127 edges
3. `CanonicalWriter` - 113 edges
4. `SyncManifest` - 94 edges
5. `ManifestEntry` - 83 edges
6. `Chunk` - 83 edges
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

## Communities (280 total, 156 thin omitted)

### Community 1 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.07
Nodes (20): OneShotAccess, AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, PiglinAiMixin, RandomStrollMixin (+12 more)

### Community 3 - "CoWorldCommon"
Cohesion: 0.09
Nodes (21): CoWorldClientClient, CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server ownership tests (+13 more)

### Community 4 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.06
Nodes (24): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row, TransferUnit, ClaimArbiter, Claimant, HandBackReason (+16 more)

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
Cohesion: 0.16
Nodes (4): CacheUseIndex, AtomicMove, SpaceProbe, State

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.17
Nodes (5): InputSnapshotCodec, Decoded, Limits, ValueCodec, InputSnapshotCodecTest

### Community 15 - "net.minecraft.network.FriendlyByteBuf"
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

### Community 23 - "OwnershipLedger"
Cohesion: 0.08
Nodes (23): ConsolidationAttempts, CancelEvidence, Resumed, Suppressed, CommitPlan, Endpoint, Group, Id (+15 more)

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "BrainCaptureTest"
Cohesion: 0.09
Nodes (6): Prepared, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 27 - "PingProber"
Cohesion: 0.13
Nodes (4): HandshakeHandler, PingProber, Echo, Pending

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - ".register"
Cohesion: 0.26
Nodes (3): ClientNetworkBridge, ClientSettings, HelloSender

### Community 34 - "TopologyChangeDecisionTest"
Cohesion: 0.17
Nodes (8): Outcome, CLASSIFIED, INCOMPLETE_SAMPLE, RESERVED, STALE_SAMPLE, UNRESOLVED_TOPOLOGY, Result, TopologyChangeDecisionTest

### Community 36 - "release_app.py"
Cohesion: 0.15
Nodes (32): api(), bump_subject(), candidate_plan(), checked_jar(), command(), existing_release(), git(), history() (+24 more)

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
Cohesion: 0.08
Nodes (11): CrossingPredictor, Assignment, OwnerLookup, Position, PlayerAuthorityTracker, StandbyChange, TickCompletion, TickStart (+3 more)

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
Cohesion: 0.07
Nodes (4): CoWorldConfig, CoWorldConfigTest, Setting, VanillaDirectedSignalRuleTest

### Community 52 - "java.util.function.BooleanSupplier"
Cohesion: 0.13
Nodes (3): DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 54 - "BrainCapture"
Cohesion: 0.12
Nodes (3): BrainCapture, LiveMemories, MovementBehaviorCapture

### Community 55 - "CanonicalWriterTest"
Cohesion: 0.10
Nodes (3): ChunkSnapshotCapture, CanonicalWriterTest, ChunkSnapshotCaptureTest

### Community 56 - ".committedBytes"
Cohesion: 0.14
Nodes (4): CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsageTest

### Community 57 - ".around"
Cohesion: 0.16
Nodes (3): TpsGuard, TpsGuardTest, ActiveCacheAreaTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.19
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "Frontier"
Cohesion: 0.11
Nodes (7): Boundary, Chunk, Frontier, FixedChunkCycleFacts, Result, Facts, FixedChunkCycleFactsTest

### Community 60 - "LedgerBackedArbitrationTest"
Cohesion: 0.17
Nodes (4): LedgerBackedArbitration, MemberSample, Sample, LedgerBackedArbitrationTest

### Community 61 - "Attempt"
Cohesion: 0.06
Nodes (24): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+16 more)

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.09
Nodes (6): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 69 - "ConsolidationHold"
Cohesion: 0.11
Nodes (10): Cancellation, ConsolidationCancellationWork, ConsolidationReadiness, PreparedRoster, ConsolidationHold, ConsolidationStopProposal, Fence, HeldMember (+2 more)

### Community 70 - ".roots"
Cohesion: 0.16
Nodes (7): ExecutionRoot, ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 71 - ".field"
Cohesion: 0.08
Nodes (6): AdapterAccessor, MethodAccessor, Mismatch, Timing, AdapterAccessorTest, Fixture

### Community 73 - "env"
Cohesion: 0.13
Nodes (27): steps, steps, BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME (+19 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.13
Nodes (7): Pin, SyncAttempt, Guard, PreparedRevision, Transport, VerifiedRevision, WriteQueue

### Community 75 - "CoWorldServer.java"
Cohesion: 0.11
Nodes (6): CoWorldServer, SessionManager, CoWorldLog, ServerSyncCoordinator, Session, ServerSyncCoordinatorTest

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.16
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 77 - "AdapterManifestTest"
Cohesion: 0.05
Nodes (9): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, SnapshotAdapter, Envelope (+1 more)

### Community 78 - "Boundary"
Cohesion: 0.10
Nodes (5): Boundary, Scope, ChunkCatchUpSession, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 79 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 80 - ".reason"
Cohesion: 0.10
Nodes (4): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest, SyncAdmissionTest

### Community 82 - "ResidentOutputCycleFactsTest.java"
Cohesion: 0.12
Nodes (11): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+3 more)

### Community 83 - "ReleaseAppTests"
Cohesion: 0.15
Nodes (7): CheckedArtifact, Plan, stage_build(), stage_ref(), ReleaseAppTests, check(), invoke()

### Community 85 - "Dependency"
Cohesion: 0.09
Nodes (9): Bands, UnsupportedDependency, Dependency, Rule, VanillaDirectedSignalRule, VanillaObserverRearNotificationRule, VanillaObserverRule, StateResolver (+1 more)

### Community 87 - "ChunkSectionRestoreTest"
Cohesion: 0.06
Nodes (15): ChunkHeightmapRestore, Layer, ChunkSectionRestore, ChunkTerrainRestore, Staged, ResidentChunkBiomeRestore, Change, ResidentChunkMetadataRestore (+7 more)

### Community 88 - "CachePublisher"
Cohesion: 0.14
Nodes (3): CachePublisher, SimpleFileVisitor<>, CachePublisherTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.19
Nodes (9): AdmittedDelta, Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt (+1 more)

### Community 91 - "Classified"
Cohesion: 0.12
Nodes (15): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+7 more)

### Community 92 - "land"
Cohesion: 0.09
Nodes (26): needs, permissions, runs-on, timeout-minutes, concurrency, cancel-in-progress, group, if (+18 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.09
Nodes (23): Goal, Accessors and mixins, Block entities and pistons, Entities and AI, Fail-closed rules, Goal-class coverage, Identity and versioning, Labels used in this document (+15 more)

### Community 96 - "InputDelivery"
Cohesion: 0.15
Nodes (11): InputDelivery, InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY (+3 more)

### Community 97 - "SyncManifest"
Cohesion: 0.10
Nodes (3): RuntimeArtifact, SyncManifest, SyncManifestTest

### Community 98 - "CompletedCycles"
Cohesion: 0.06
Nodes (19): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+11 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 104 - ".refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished"
Cohesion: 0.18
Nodes (5): ChunkLightRestore, Layer, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 105 - "ModStateVetoEvidenceTest"
Cohesion: 0.26
Nodes (4): ModStateVetoEvidence, Applicability, Scope, ModStateVetoEvidenceTest

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - ".configuringEitherModuleSetsTheSharedDebugSwitch"
Cohesion: 0.17
Nodes (7): CoWorldLogTest, Capture and restore, Exact encoding, Partition model, `random` compound, Tests, Verified native shape

### Community 109 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 112 - "ClientSyncBridge"
Cohesion: 0.14
Nodes (5): ClientSyncBridge, Play, Retention, ClientSyncBridgeTest, Link

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.16
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 117 - "BlockEventCapture"
Cohesion: 0.13
Nodes (6): BlockEventCapture, BlockEventCaptureTest, Boundary contract, Encoding and restore, `extra.block_events`, Verified native shape

### Community 120 - ".resolve"
Cohesion: 0.09
Nodes (15): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+7 more)

### Community 121 - "ManifestBuilder"
Cohesion: 0.17
Nodes (7): ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher, Stamp, UnsupportedEntryException

### Community 122 - "ConsolidationReservationCompositionTest.java"
Cohesion: 0.06
Nodes (34): Phase, ACTIVE, COMPLETE, GRACE, RECOVERY, RETURNING, ConsolidationOccupancy, HELD (+26 more)

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 126 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.04
Nodes (17): ChestInventoryRestore, NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkBlockRestore, ResidentChunkDeltaInstall, ResidentChunkSnapshotInstall (+9 more)

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - "SyncAdmission"
Cohesion: 0.09
Nodes (10): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+2 more)

### Community 130 - ".view"
Cohesion: 0.23
Nodes (3): ArbitrationRoundReservations, Round, ArbitrationRoundReservationsTest

### Community 131 - ".captureSelector"
Cohesion: 0.11
Nodes (3): GoalCoverage, GoalField, GoalCoverageTest

### Community 132 - "java.io.DataOutput"
Cohesion: 0.10
Nodes (5): CappedBytes, ValueCodec<Chunk>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

### Community 134 - "CycleResendAdmissionTest"
Cohesion: 0.19
Nodes (3): CycleResendHistory, Batch, CycleResendAdmissionTest

### Community 135 - "Chunk"
Cohesion: 0.09
Nodes (22): ConsolidationReservations, BorderBandIndex, Boundary, Chunk, Detection, Revision, Status, MISSING (+14 more)

### Community 136 - "Root field mapping"
Cohesion: 0.50
Nodes (4): Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.15
Nodes (7): FixedChunkCycleRetention, Result, ScopeState, CHANGING, FIXED_ACTIVE, PAUSED, FixedChunkCycleRetentionTest

### Community 140 - "InputScope"
Cohesion: 0.32
Nodes (3): InputScope, InputSequencer, Action

### Community 141 - "CachePins"
Cohesion: 0.16
Nodes (5): CachePins, ExecutionFileInspection, Details, CacheEvictionOrderTest, CachePinsTest

### Community 149 - "PublishedLightGate"
Cohesion: 0.14
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 163 - "ServerSyncCoordinator.java"
Cohesion: 0.04
Nodes (7): CoWorldDefaults, ProtocolVersion, SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart, SimpleFileVisitor<>

### Community 164 - "ChunkHashComparerTest.java"
Cohesion: 0.11
Nodes (12): CanonicalChunkHasher, ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP (+4 more)

### Community 165 - "org.junit.jupiter.api.Test"
Cohesion: 0.05
Nodes (9): Footprint, Move, CycleResendHistoryTest, ProtocolVersionTest, CacheUseIndexTest, ChunkCatchUpSessionTest, NativePistonProposalAdapterTest, ResidentPositionCoverageTest (+1 more)

### Community 166 - "CompositeBehaviorMixin.java"
Cohesion: 0.09
Nodes (6): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 167 - "CacheEvictionFlow"
Cohesion: 0.27
Nodes (3): CacheEvictionFlow, Pass, Settlement

### Community 182 - "Position"
Cohesion: 0.18
Nodes (9): Position, NativePistonProposalAdapter, Proposal, ResidentPositionCoverage, Candidate, Proof, VanillaPistonMoveFootprint, Refused (+1 more)

### Community 187 - "SnapshotEnvelopeBatch"
Cohesion: 0.12
Nodes (10): ResidentChunkLightBoundary, Access, View, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata (+2 more)

### Community 203 - "InputFrontierBindingTest"
Cohesion: 0.25
Nodes (4): InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest

### Community 206 - "ConsolidationCancellationWorkTest"
Cohesion: 0.33
Nodes (3): Disarmed, ConsolidationCancellationWorkTest, Fixture

### Community 207 - "ResidentBorderBandCaptureTest"
Cohesion: 0.21
Nodes (3): ResidentBorderBandCapture, Request, ResidentBorderBandCaptureTest

### Community 210 - "Publication"
Cohesion: 0.50
Nodes (4): Publication, ACTIVE, COMMITTING, RETIRED

### Community 212 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 215 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 220 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 251 - "State"
Cohesion: 0.33
Nodes (6): State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 254 - "CanonicalWriter"
Cohesion: 0.07
Nodes (4): BlockCapture, CanonicalNbt, CanonicalWriter, BlockCaptureTest

### Community 268 - "SyncIdentity"
Cohesion: 0.14
Nodes (6): CacheEvictionInventory, CacheEvictionOrder, Ranked, UseReader, SyncIdentity, CacheEvictionInventoryTest

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 279 - "Offer"
Cohesion: 0.09
Nodes (16): Abort, Attempt, Boundary, Commit, FinalState, Offer, Owner, Phase (+8 more)

### Community 285 - "CompoundFrame"
Cohesion: 0.23
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 287 - "History"
Cohesion: 0.11
Nodes (8): History, HistoryBoundary, Observation, Receipt, SubServer, ConsolidationReadinessCompositionTest, ConsolidationReadinessTest, ConsolidationStopProposalTest

## Knowledge Gaps
- **109 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+104 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 820 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **156 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `OwnershipLedger`, `StopAttemptBindingTest.java`, `TopologyChangeDecisionTest`, `list`, `LedgerBackedArbitrationTest`, `Attempt`, `HandBackTrackerTest`, `ConsolidationHold`, `AdapterManifestTest`, `ConsolidationCornerReservationCompositionTest`, `Classified`, `Snapshot adapter`, `ModStateVetoEvidenceTest`, `ConsolidationScopeProjectionTest`, `ConsolidationReservationCompositionTest.java`, `net.minecraft.world.level.chunk.LevelChunk`, `.view`, `Chunk`, `arraylist`, `ConsolidationSourcePlannerTest`, `ServerSyncCoordinator.java`, `SnapshotEnvelopeBatch`, `ConsolidationCancellationWorkTest`, `Offer`, `SnapshotEntityGraphTest`, `History`?**
  _High betweenness centrality (0.049) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _109 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `org.spongepowered.asm.mixin.Mixin` be split into smaller, more focused modules?**
  _Cohesion score 0.06575963718820861 - nodes in this community are weakly interconnected._
- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldCommon`, `ChunkSectionRestoreTest`, `.configuringEitherModuleSetsTheSharedDebugSwitch`, `BlockEventCapture`, `Root field mapping`?**
  _High betweenness centrality (0.037) - this node is a cross-community bridge._
- **Should `CoWorldCommon` be split into smaller, more focused modules?**
  _Cohesion score 0.08615384615384615 - nodes in this community are weakly interconnected._
- **Why does `OwnershipLedger` connect `OwnershipLedger` to `net.minecraft.world.level.ChunkPos`, `TopologyChangeDecisionTest`, `list`, `LedgerBackedArbitrationTest`, `HandBackTrackerTest`, `ConsolidationHold`, `ConsolidationCornerReservationCompositionTest`, `ConsolidationReservationCompositionTest.java`, `.view`, `Chunk`, `ConsolidationSourcePlannerTest`, `ConsolidationCancellationWorkTest`, `Offer`, `History`?**
  _High betweenness centrality (0.030) - this node is a cross-community bridge._