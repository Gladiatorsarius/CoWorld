# Graph Report - CoWorld  (2026-12-26)

## Corpus Check
- 308 files · ~188,311 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 5162 nodes · 18899 edges · 246 communities (120 shown, 126 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 1882 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `923b1c08`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- .revisionId
- ClaimArbiterTest
- coremodel.md
- CoWorldCommon
- net.minecraft.network.FriendlyByteBuf
- with
- net.minecraft.core.BlockPos
- steps
- net.minecraft.nbt.CompoundTag
- Single implementation list
- Client server bootstrap
- ResidentChunkDeltaBindingTest.java
- Core model: live chunk simulation offloading
- .loadOrCreate
- InputSnapshotCodecTest
- HelloTest
- AGENTS.md
- pull_request_template.md
- Syncing order
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- Decline
- dry_run
- Border-only connection detection
- ResidentOutputCycleFactsTest
- Ownership handover
- BrainCaptureTest
- ResidentBorderBandCaptureTest
- PingProber
- CoWorld
- TopologyChangeDecisionTest
- OwnershipLedger
- assertequals
- SyncAttemptTest
- release_app.py
- .snapshotEnvelope
- Delta sync
- FixedChunkCycleEnvelopeTest
- arraylist
- Assignment
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- .view
- Disconnect
- Server configuration
- Entity handover
- ClientSyncBridge
- .field
- DependencyRuleRegistry
- net.minecraft.nbt.Tag
- ExtraCapture
- Offer
- CycleEnvelopeCodec
- ResidentChunkDeltaBindingTest
- FixedChunkCycleFactsTest
- CompletedCyclesTest
- Attempt
- AdapterManifestTest
- .project
- .end
- ScheduledTickCapture
- ManifestEntry
- ConsolidationReadinessTest
- Position
- Chunk
- .roots
- OneShotFixture
- CycleEnvelopeCodecTest
- with
- SyncAttempt
- ServerSyncCoordinator
- ExecutionSource
- LedgerBackedArbitrationTest
- SnapshotEnvelopeBatch
- .reason
- PublishedLightGate
- InputWatermark
- CoWorldLog
- RngCaptureTest
- AdapterManifestLoader
- Scope
- CoWorldPacketsValidationTest
- CachePublisher
- CoWorldServer.java
- ChunkDeltaReceiver
- net.minecraft.world.level.chunk.LevelChunk
- release.yml
- ResidentOutputCycleFactsTest.java
- Snapshot adapter
- AdmittedDeltaTest
- InputReplayWindow
- ResidentChunkLightBoundary.java
- CompletedCycles
- CoWorld release App rollout
- BackgroundSyncQueueTest
- ChunkSectionRestoreTest
- ResidentChunkSourceOutputStagingTest
- plan
- stage
- SyncSendLedger
- org.spongepowered.asm.mixin.Mixin
- Bugs
- TriggerGateMixin.java
- ScheduledTickCaptureTest
- VanillaObserverRuleTest
- Limits
- java.io.DataOutput
- Raw
- BlockEventCapture
- .requireConsistent
- .resolve
- CanonicalWriter
- .replaceAtPausedTickTail
- Hosted release App pilot proposal, not started
- SensingCapture.java
- PiglinAiMixin.java
- OneShotAccess
- State
- CoWorld Handshake
- ServerSyncCoordinator.java
- CompoundFrame
- Phase
- .capture
- CycleResendAdmissionTest
- org.junit.jupiter.api.Test
- CanonicalWriterTest
- .band
- java.nio.file.FileVisitResult
- .requireFullHeightmaps
- net.minecraft.nbt.ListTag
- Refusal
- InputScope
- SyncAllowance
- Reader
- VanillaObserverRearNotificationRuleTest
- Dependency
- Technical Plan (Architecture)
- ManifestBuilder
- ConsolidationSourcePlannerTest
- SnapshotEntityGraphTest
- .hash
- ChestInventoryRestore.java
- NavigationCapture
- .loadManifest
- VillagerBehaviorCapture
- ConnectionSendMixin.java
- .writeValue
- TokenBucketTest
- InputFrontierBindingTest
- FixedChunkCycleRetentionTest
- SyncFilePart
- env
- .checkStandaloneData
- check
- CanonicalReader
- land
- net.minecraft.world.entity.LivingEntity
- PathCapture
- Handshake
- NativeSchedulerEligibility
- TpsGuardTest
- CoWorldConfig
- net.minecraft.world.level.ChunkPos
- AdapterManifestException
- .installFirstAtPausedTickTail
- testing.md
- State

## God Nodes (most connected - your core abstractions)
1. `TransferUnit` - 119 edges
2. `CanonicalWriter` - 113 edges
3. `SyncManifest` - 94 edges
4. `ManifestEntry` - 83 edges
5. `OwnershipLedger` - 80 edges
6. `BrainCaptureTest` - 69 edges
7. `CompletedCycles` - 64 edges
8. `RuntimeArtifact` - 61 edges
9. `AdapterManifestTest` - 56 edges
10. `History` - 54 edges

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

## Communities (246 total, 126 thin omitted)

### Community 1 - "ClaimArbiterTest"
Cohesion: 0.11
Nodes (13): ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Position (+5 more)

### Community 3 - "CoWorldCommon"
Cohesion: 0.10
Nodes (18): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server package, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create) (+10 more)

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "net.minecraft.core.BlockPos"
Cohesion: 0.09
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
Cohesion: 0.09
Nodes (19): SlotState, ANDESITE, STONE, Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT (+11 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - ".loadOrCreate"
Cohesion: 0.18
Nodes (3): IdentityStore, SyncIdentity, IdentityStoreTest

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.14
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
Cohesion: 0.21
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

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "BrainCaptureTest"
Cohesion: 0.09
Nodes (5): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "ResidentBorderBandCaptureTest"
Cohesion: 0.21
Nodes (3): ResidentBorderBandCapture, Request, ResidentBorderBandCaptureTest

### Community 27 - "PingProber"
Cohesion: 0.11
Nodes (5): HandshakeHandler, PingProber, Echo, Pending, SessionManager

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - "TopologyChangeDecisionTest"
Cohesion: 0.14
Nodes (11): ConsolidationReservations, TopologyChangeDecision, Outcome, CLASSIFIED, INCOMPLETE_SAMPLE, RESERVED, STALE_SAMPLE, UNRESOLVED_TOPOLOGY (+3 more)

### Community 33 - "OwnershipLedger"
Cohesion: 0.12
Nodes (15): ConsolidationReadiness, PreparedRoster, OwnershipLedger, Chunk, Committed, ConsolidationHold, Fence, HeldMember (+7 more)

### Community 35 - "SyncAttemptTest"
Cohesion: 0.14
Nodes (4): CachePins, WriteQueue, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 41 - "Assignment"
Cohesion: 0.08
Nodes (13): CrossingPredictor, Assignment, OwnerLookup, Position, LedgerOwnerLookup, PlayerAuthorityTracker, StandbyChange, TickCompletion (+5 more)

### Community 42 - "SyncManifest"
Cohesion: 0.10
Nodes (4): RuntimeArtifact, SyncManifest, Check, SyncManifestTest

### Community 43 - "Multi-client arbitration"
Cohesion: 0.33
Nodes (6): Distance and simultaneous claims, Eligible claims, How it interacts with the rest, Multi-client arbitration, The rule, What it's for

### Community 44 - "Player border handover"
Cohesion: 0.33
Nodes (6): Crossing tick, Ownership borders, Player border handover, Preparation, Teleport, What players see

### Community 45 - "Rejoin"
Cohesion: 0.33
Nodes (6): Active area and hashes, Canonical chunk hash, format 1, Compatibility, Purpose, Rejoin, Snapshot adapter schema status

### Community 46 - ".view"
Cohesion: 0.23
Nodes (3): ArbitrationRoundReservations, Round, ArbitrationRoundReservationsTest

### Community 47 - "Disconnect"
Cohesion: 0.40
Nodes (5): Cache reconciliation, Clean shutdown, Disconnect, Mid-transfer ownership, Ungraceful loss

### Community 48 - "Server configuration"
Cohesion: 0.50
Nodes (4): Admission and ownership, Performance and verification, Server configuration, Transfer and liveness

### Community 49 - "Entity handover"
Cohesion: 0.50
Nodes (4): Entity handover, Ownership and trigger, Related entities and block references, Tick ordering and state

### Community 51 - "ClientSyncBridge"
Cohesion: 0.09
Nodes (10): ClientNetworkBridge, CoWorldClientClient, ClientSyncBridge, Play, Retention, ClientSettings, HelloSender, CoWorldLog (+2 more)

### Community 52 - ".field"
Cohesion: 0.05
Nodes (9): AdapterAccessor, MethodAccessor, Mismatch, GoalCoverage, GoalField, Timing, AdapterAccessorTest, Fixture (+1 more)

### Community 53 - "DependencyRuleRegistry"
Cohesion: 0.18
Nodes (12): DependencyRuleRegistry, Identity, Kind, MOVEMENT, POTENTIAL_QC, SIGNAL, STRUCTURAL, UPDATE (+4 more)

### Community 54 - "net.minecraft.nbt.Tag"
Cohesion: 0.08
Nodes (8): BrainCapture, LiveMemories, Prepared, EntityMemoryCapture, Binding, MovementBehaviorCapture, VisibilityMemoryCapture, VisibilityMemoryCaptureTest

### Community 56 - "Offer"
Cohesion: 0.11
Nodes (9): Abort, Attempt, Boundary, Commit, FinalState, Offer, Owner, OwnershipLedgerTest (+1 more)

### Community 57 - "CycleEnvelopeCodec"
Cohesion: 0.16
Nodes (5): Change, Target, CycleEnvelopeCodec, Envelope, Limits

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.12
Nodes (5): ResidentChunkDeltaBinding, ResidentChunkDeltaInstall, Change, ChunkCatchUpSession, ResidentChunkDeltaBindingTest

### Community 59 - "FixedChunkCycleFactsTest"
Cohesion: 0.12
Nodes (4): Boundary, ResidentOutputCycleFacts, Facts, FixedChunkCycleFactsTest

### Community 61 - "Attempt"
Cohesion: 0.05
Nodes (24): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+16 more)

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.12
Nodes (5): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest

### Community 66 - "ManifestEntry"
Cohesion: 0.10
Nodes (4): CacheDeclaration, ManifestEntry, CacheDeclarationTest, ManifestEntryTest

### Community 67 - "ConsolidationReadinessTest"
Cohesion: 0.22
Nodes (5): HistoryBoundary, Observation, Receipt, ConsolidationReadinessCompositionTest, ConsolidationReadinessTest

### Community 68 - "Position"
Cohesion: 0.18
Nodes (7): Bands, Position, UnsupportedDependency, Rule, VanillaObserverRearNotificationRule, VanillaObserverRule, StateResolver

### Community 69 - "Chunk"
Cohesion: 0.13
Nodes (16): BorderBandIndex, Boundary, Chunk, Detection, Revision, Status, MISSING, RESOLVED (+8 more)

### Community 70 - ".roots"
Cohesion: 0.19
Nodes (7): ExecutionRoot, ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.09
Nodes (12): Pin, ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE (+4 more)

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.14
Nodes (4): TokenBucket, ServerSyncCoordinator, Session, ServerSyncCoordinatorTest

### Community 76 - "ExecutionSource"
Cohesion: 0.13
Nodes (4): ExecutionSource, FrozenExecutionSource, PartSource, SyncFailure

### Community 77 - "LedgerBackedArbitrationTest"
Cohesion: 0.17
Nodes (4): LedgerBackedArbitration, MemberSample, Sample, LedgerBackedArbitrationTest

### Community 78 - "SnapshotEnvelopeBatch"
Cohesion: 0.16
Nodes (7): ResidentChunkBlockRestore, SnapshotEnvelopeBatch, BiomeRows, LightRows, ResidentMetadata, SelectedBlockEntityRow, TickRows

### Community 79 - ".reason"
Cohesion: 0.16
Nodes (3): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest

### Community 80 - "PublishedLightGate"
Cohesion: 0.13
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 82 - "CoWorldLog"
Cohesion: 0.13
Nodes (8): CoWorldLog, CoWorldLogTest, Capture and restore, Exact encoding, Partition model, `random` compound, Tests, Verified native shape

### Community 83 - "RngCaptureTest"
Cohesion: 0.05
Nodes (11): RngCapture, Partition, Partitions, PartitionState, PositionRandom, State, ChunkSnapshotCaptureTest, RngCaptureTest (+3 more)

### Community 85 - "AdapterManifestLoader"
Cohesion: 0.25
Nodes (4): DefaultValue, Entry, Field, AdapterManifestLoader

### Community 86 - "Scope"
Cohesion: 0.11
Nodes (4): Boundary, Scope, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 88 - "CachePublisher"
Cohesion: 0.11
Nodes (4): CachePublisher, SimpleFileVisitor<>, CachePublisherTest, CacheUsageTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.19
Nodes (9): AdmittedDelta, Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt (+1 more)

### Community 91 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.11
Nodes (8): ChunkSnapshotCapture, NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkSourceTrack, Started, CoWorldLog

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "ResidentOutputCycleFactsTest.java"
Cohesion: 0.11
Nodes (11): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+3 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.07
Nodes (27): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Encoding and restore, Entities and AI, `extra.block_events`, Fail-closed rules (+19 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.15
Nodes (10): InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY, RETIRED (+2 more)

### Community 97 - "ResidentChunkLightBoundary.java"
Cohesion: 0.10
Nodes (8): ChunkLightRestore, Layer, ResidentChunkLightBoundary, Access, View, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 98 - "CompletedCycles"
Cohesion: 0.08
Nodes (22): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+14 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 103 - "ChunkSectionRestoreTest"
Cohesion: 0.13
Nodes (5): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, ChunkSectionRestoreTest, HolderOwner<>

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
Cohesion: 0.07
Nodes (16): AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, OneShotStateMixin, RandomStrollMixin, SetClosestHomeAsWalkTargetMixin (+8 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 111 - "TriggerGateMixin.java"
Cohesion: 0.15
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 115 - "java.io.DataOutput"
Cohesion: 0.14
Nodes (4): ValueCodec<Chunk>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

### Community 117 - "BlockEventCapture"
Cohesion: 0.15
Nodes (3): BlockEventCapture, BlockEventRows, BlockEventCaptureTest

### Community 120 - ".resolve"
Cohesion: 0.15
Nodes (10): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+2 more)

### Community 122 - ".replaceAtPausedTickTail"
Cohesion: 0.24
Nodes (3): ResidentChunkMetadataRestore, MapRows, ResidentChunkMetadataRestoreTest

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 126 - "OneShotAccess"
Cohesion: 0.17
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, SetHiddenStateMixin

### Community 127 - "State"
Cohesion: 0.33
Nodes (6): State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 130 - "CompoundFrame"
Cohesion: 0.21
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 131 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 134 - "CycleResendAdmissionTest"
Cohesion: 0.18
Nodes (3): CycleResendHistory, Batch, CycleResendAdmissionTest

### Community 135 - "org.junit.jupiter.api.Test"
Cohesion: 0.07
Nodes (6): CycleResendHistoryTest, CanonicalNbtTest, ProtocolVersionTest, SyncWireTest, ChunkCatchUpSessionTest, SyncAdmissionTest

### Community 137 - ".band"
Cohesion: 0.13
Nodes (5): Coverage, PARTIAL, UNBOUNDED, Component, RedstoneSetGraphTest

### Community 138 - "java.nio.file.FileVisitResult"
Cohesion: 0.21
Nodes (4): SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>

### Community 140 - "net.minecraft.nbt.ListTag"
Cohesion: 0.08
Nodes (8): BlockSnapshotRestore, ChunkHeightmapRestore, Layer, ChunkTerrainRestore, Staged, BlockSnapshotRestoreTest, ChunkHeightmapRestoreTest, `extra` chunk metadata

### Community 141 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 142 - "InputScope"
Cohesion: 0.32
Nodes (4): InputDelivery, InputScope, InputSequencer, Action

### Community 146 - "Dependency"
Cohesion: 0.18
Nodes (3): Dependency, BorderBandIndexTest, BorderRuleFixtures

### Community 147 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 149 - "ManifestBuilder"
Cohesion: 0.15
Nodes (7): ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher, Stamp, UnsupportedEntryException

### Community 150 - "ConsolidationSourcePlannerTest"
Cohesion: 0.19
Nodes (8): ReservationStatus, ACTIVE, CANCELING, EXPIRED_PENDING_RETIREMENT, ConsolidationSourcePlanner, Plan, UnitSources, ConsolidationSourcePlannerTest

### Community 180 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 181 - "ConnectionSendMixin.java"
Cohesion: 0.22
Nodes (3): ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 203 - "InputFrontierBindingTest"
Cohesion: 0.27
Nodes (4): InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest

### Community 204 - "FixedChunkCycleRetentionTest"
Cohesion: 0.14
Nodes (8): FixedChunkCycleRetention, Result, FixedChunkCycleFacts, ScopeState, CHANGING, FIXED_ACTIVE, PAUSED, FixedChunkCycleRetentionTest

### Community 205 - "SyncFilePart"
Cohesion: 0.06
Nodes (5): SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart, SyncAdmission

### Community 207 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 209 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 211 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 212 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.20
Nodes (3): VisibilityMemoryAccess, SetEntityLookTargetSometimesMixin, VisibilityMemoryMixin

### Community 215 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 220 - "NativeSchedulerEligibility"
Cohesion: 0.33
Nodes (6): NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS, NOT_RESIDENT, WRONG_THREAD

### Community 236 - "CoWorldConfig"
Cohesion: 0.20
Nodes (6): CoWorldConfig, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 238 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.08
Nodes (20): Frontier, SnapshotEntityGraph, Member, Row, TransferUnit, Owner, Proposal, View (+12 more)

### Community 240 - ".installFirstAtPausedTickTail"
Cohesion: 0.28
Nodes (6): ResidentChunkSnapshotInstall, ExpectedBaseline, Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks

### Community 244 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

## Knowledge Gaps
- **102 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+97 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 751 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **126 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `CacheDeclaration` connect `ManifestEntry` to `net.minecraft.network.FriendlyByteBuf`, `Single implementation list`, `HelloTest`, `ClientSyncBridge`, `ServerSyncCoordinator.java`, `Technical Plan (Architecture)`, `Handshake`?**
  _High betweenness centrality (0.027) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _102 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ClaimArbiterTest` be split into smaller, more focused modules?**
  _Cohesion score 0.10677966101694915 - nodes in this community are weakly interconnected._
- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `ClaimArbiterTest`, `TopologyChangeDecisionTest`, `OwnershipLedger`, `assertequals`, `.snapshotEnvelope`, `Assignment`, `.view`, `Offer`, `ResidentChunkDeltaBindingTest`, `Attempt`, `AdapterManifestTest`, `ConsolidationReadinessTest`, `Chunk`, `LedgerBackedArbitrationTest`, `SnapshotEnvelopeBatch`, `Snapshot adapter`, `list`, `ConsolidationSourcePlannerTest`, `SnapshotEntityGraphTest`, `.checkStandaloneData`, `.installFirstAtPausedTickTail`?**
  _High betweenness centrality (0.025) - this node is a cross-community bridge._
- **Should `CoWorldCommon` be split into smaller, more focused modules?**
  _Cohesion score 0.1038961038961039 - nodes in this community are weakly interconnected._
- **Why does `CanonicalWriter` connect `CanonicalWriter` to `net.minecraft.nbt.CompoundTag`, `ExtraCapture`, `ResidentChunkDeltaBindingTest`, `.end`, `ScheduledTickCapture`, `ResidentChunkLightBoundary.java`, `list`, `Limits`, `CompoundFrame`, `.capture`, `CanonicalWriterTest`?**
  _High betweenness centrality (0.023) - this node is a cross-community bridge._