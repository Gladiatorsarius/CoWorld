# Graph Report - CoWorld  (2026-12-26)

## Corpus Check
- 287 files · ~174,833 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 4796 nodes · 17056 edges · 229 communities (112 shown, 117 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 1703 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `bb31f277`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- SyncWireTest
- ClaimArbiterTest
- coremodel.md
- CoWorldServer
- CompositeBehaviorMixin.java
- with
- BlockEntityCapture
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
- ChunkSectionRestoreTest
- PingProber
- CoWorld
- net.minecraft.network.FriendlyByteBuf
- net.minecraft.world.entity.LivingEntity
- .revisionId
- SyncAttemptTest
- release_app.py
- .snapshotEnvelope
- Delta sync
- FixedChunkCycleEnvelopeTest
- net.minecraft.nbt.ListTag
- net.minecraft.world.level.chunk.LevelChunk
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- ArbitrationRoundReservationsTest
- Disconnect
- Server configuration
- Entity handover
- ClientSyncBridge
- org.spongepowered.asm.mixin.Mixin
- RedstoneSetGraphTest
- BrainCapture
- ExtraCapture
- Offer
- VillagerBehaviorCapture
- ResidentChunkDeltaBindingTest
- FixedChunkCycleFactsTest
- CompletedCyclesTest
- Attempt
- ResidentChunkLightBoundary
- .project
- AdapterManifestTest
- ScheduledTickCaptureTest
- CacheDeclarationTest
- .captureSelector
- Bands
- BorderBandIndex
- .roots
- OneShotFixture
- CycleEnvelopeCodecTest
- with
- SyncAttempt
- ServerSyncCoordinator
- SyncAdmission
- LedgerBackedArbitrationTest
- SnapshotArmorStandRestore.java
- .reason
- InputWatermark
- .checkStandaloneData
- RngCaptureTest
- CachePublisher
- .captureAtTickTail
- AdapterManifestLoader.java
- .accepts
- .stagingPath
- ServerSyncCoordinator.java
- ChunkDeltaReceiver
- Chunk
- release.yml
- ResidentChunkSourceDriver
- Snapshot adapter
- AdmittedDeltaTest
- InputReplayWindow
- Limits
- CompletedCycles
- CoWorld release App rollout
- BackgroundSyncQueueTest
- .band
- net.minecraft.world.level.ChunkPos
- .loadManifest
- plan
- stage
- SyncSendLedger
- org.spongepowered.asm.mixin.injection.Inject
- Bugs
- .field
- ResidentChunkSourceOutputStagingTest
- SyncAllowance
- CanonicalReader
- .stage
- Raw
- BlockEventCapture
- .replaceAtPausedTickTail
- .resolve
- CanonicalWriter
- NativeSchedulerEligibility
- Hosted release App pilot proposal, not started
- SensingCapture
- Scope
- CycleEnvelopeCodec
- env
- CoWorld Handshake
- ManifestBuilder
- check
- .end
- NavigationCapture
- CycleResendAdmissionTest
- CanonicalNbtTest
- org.junit.jupiter.api.Test
- CompoundFrame
- .prepare
- land
- ResidentChunkSourceTrack
- InputScope
- NativeTailCapture
- Reader
- State
- OneShotAccess
- Technical Plan (Architecture)
- TpsGuardTest
- AdapterManifestException
- .select
- SnapshotEntityGraphTest
- .hash
- .requireSamePlainMetadata
- CoWorldConfig
- RedstoneSetGraph
- testing.md
- .writeValue
- TokenBucketTest
- Position
- Logging
- .installFirstAtPausedTickTail
- CoWorldLog
- net.minecraft.world.entity.ai.Brain
- SetEntityLookTargetSometimesMixin.java
- .stage
- ConnectionSendMixin.java
- NativeScheduledQueueRestoreTest
- ScheduledTickCapture
- EntityMemoryCapture
- InputSnapshotCodec
- java.io.DataOutput
- .register
- Handshake
- ExecutionRoot
- .inspectExecutionFiles
- SetClosestHomeAsWalkTargetMixin.java
- net.minecraft.world.level.block.Block
- Kind
- Alternatives Considered
- Phase
- Publication

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 113 edges
2. `SyncManifest` - 94 edges
3. `ManifestEntry` - 83 edges
4. `TransferUnit` - 80 edges
5. `BrainCaptureTest` - 69 edges
6. `CompletedCycles` - 61 edges
7. `RuntimeArtifact` - 61 edges
8. `AdapterManifestTest` - 56 edges
9. `FieldAccessor` - 53 edges
10. `LedgerBackedArbitrationTest` - 52 edges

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

## Communities (229 total, 117 thin omitted)

### Community 1 - "ClaimArbiterTest"
Cohesion: 0.11
Nodes (13): ClaimArbiter, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner, Position (+5 more)

### Community 3 - "CoWorldServer"
Cohesion: 0.14
Nodes (14): CoWorldCommon, CoWorldServer, Logging plan, Client package, Common package, Folder structure, Notes, Server package (+6 more)

### Community 4 - "CompositeBehaviorMixin.java"
Cohesion: 0.14
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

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
Cohesion: 0.10
Nodes (16): Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT, WRONG_SCOPE, Kind, ALREADY_APPLIED (+8 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - ".loadOrCreate"
Cohesion: 0.15
Nodes (3): IdentityStore, SyncIdentity, IdentityStoreTest

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.23
Nodes (3): Limits, ValueCodec, InputSnapshotCodecTest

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
Cohesion: 0.14
Nodes (5): Prepared, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, TestBrain

### Community 26 - "ChunkSectionRestoreTest"
Cohesion: 0.06
Nodes (15): ChunkHeightmapRestore, Layer, ChunkSectionRestore, ChunkTerrainRestore, Staged, ResidentChunkBiomeRestore, Change, ResidentChunkMetadataRestore (+7 more)

### Community 27 - "PingProber"
Cohesion: 0.11
Nodes (5): HandshakeHandler, PingProber, Echo, Pending, SessionManager

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 33 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 35 - "SyncAttemptTest"
Cohesion: 0.21
Nodes (3): CachePins, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 39 - "FixedChunkCycleEnvelopeTest"
Cohesion: 0.12
Nodes (3): Change, FixedChunkCycleEnvelope, FixedChunkCycleEnvelopeTest

### Community 41 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.06
Nodes (12): ChestInventoryRestore, NativeScheduledTickBoundary, ResidentChunkBlockRestore, ResidentChunkDeltaInstall, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows (+4 more)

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

### Community 46 - "ArbitrationRoundReservationsTest"
Cohesion: 0.22
Nodes (4): ArbitrationRoundReservations, Round, Claimant, ArbitrationRoundReservationsTest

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
Cohesion: 0.14
Nodes (5): ClientSyncBridge, Play, Retention, ClientSyncBridgeTest, Link

### Community 52 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.13
Nodes (9): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetWalkTargetFromBlockMemoryMixin, SetWalkTargetFromLookTargetMixin (+1 more)

### Community 53 - "RedstoneSetGraphTest"
Cohesion: 0.18
Nodes (6): Coverage, COMPLETE, PARTIAL, UNBOUNDED, Component, RedstoneSetGraphTest

### Community 56 - "Offer"
Cohesion: 0.11
Nodes (21): OwnershipLedger, Abort, Attempt, Boundary, Chunk, Commit, Committed, FinalState (+13 more)

### Community 57 - "VillagerBehaviorCapture"
Cohesion: 0.18
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.19
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "FixedChunkCycleFactsTest"
Cohesion: 0.11
Nodes (8): Boundary, FixedChunkCycleFacts, ScopeState, CHANGING, FIXED_ACTIVE, PAUSED, Facts, FixedChunkCycleFactsTest

### Community 61 - "Attempt"
Cohesion: 0.05
Nodes (24): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+16 more)

### Community 62 - "ResidentChunkLightBoundary"
Cohesion: 0.06
Nodes (13): ChunkLightRestore, Layer, PublishedLightGate, Access, Busy, ResidentChunkLightBoundary, Access, View (+5 more)

### Community 63 - ".project"
Cohesion: 0.13
Nodes (16): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+8 more)

### Community 67 - ".captureSelector"
Cohesion: 0.11
Nodes (3): GoalCoverage, GoalField, GoalCoverageTest

### Community 68 - "Bands"
Cohesion: 0.18
Nodes (5): Bands, UnsupportedDependency, Rule, VanillaObserverRule, StateResolver

### Community 69 - "BorderBandIndex"
Cohesion: 0.15
Nodes (12): BorderBandIndex, Detection, Status, MISSING, RESOLVED, STALE, UNSUPPORTED, WORLD_UNSUPPORTED (+4 more)

### Community 70 - ".roots"
Cohesion: 0.19
Nodes (6): ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.14
Nodes (6): Pin, SyncAttempt, Guard, PreparedRevision, Transport, VerifiedRevision

### Community 76 - "SyncAdmission"
Cohesion: 0.11
Nodes (9): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+1 more)

### Community 77 - "LedgerBackedArbitrationTest"
Cohesion: 0.15
Nodes (5): LedgerBackedArbitration, MemberSample, Sample, View, LedgerBackedArbitrationTest

### Community 78 - "SnapshotArmorStandRestore.java"
Cohesion: 0.16
Nodes (4): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row

### Community 83 - "RngCaptureTest"
Cohesion: 0.05
Nodes (11): RngCapture, Partition, Partitions, PartitionState, PositionRandom, State, ChunkSnapshotCaptureTest, RngCaptureTest (+3 more)

### Community 84 - "CachePublisher"
Cohesion: 0.17
Nodes (3): CachePublisher, SimpleFileVisitor<>, SyncFailure

### Community 89 - "ServerSyncCoordinator.java"
Cohesion: 0.05
Nodes (8): CoWorldDefaults, ProtocolVersion, SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart, CacheUsage, CoWorldLog

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.13
Nodes (14): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED, ChunkDeltaReceiver (+6 more)

### Community 91 - "Chunk"
Cohesion: 0.18
Nodes (6): Chunk, InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest, ValueCodec<Chunk>

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "ResidentChunkSourceDriver"
Cohesion: 0.13
Nodes (10): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+2 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.06
Nodes (31): Goal, Accessors and mixins, Block entities and pistons, Block entities: canonical data hygiene, Blocks restore staging, Boundary contract, Encoding and restore, Entities and AI (+23 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.15
Nodes (10): InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY, RETIRED (+2 more)

### Community 98 - "CompletedCycles"
Cohesion: 0.07
Nodes (20): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+12 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.26
Nodes (4): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest

### Community 103 - ".band"
Cohesion: 0.17
Nodes (7): Dependency, Node, NodeType, BLOCK, VIRTUAL_QC, BorderBandIndexTest, BorderRuleFixtures

### Community 104 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.06
Nodes (7): Frontier, TransferUnit, Proposal, INSTANCE, SubServer, DependencyRuleRegistry, TransferUnitTest

### Community 105 - ".loadManifest"
Cohesion: 0.23
Nodes (5): AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 109 - "org.spongepowered.asm.mixin.injection.Inject"
Cohesion: 0.13
Nodes (5): AcquirePoiMixin, SocializeAtBellMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 111 - ".field"
Cohesion: 0.08
Nodes (6): AdapterAccessor, MethodAccessor, Mismatch, Timing, AdapterAccessorTest, Fixture

### Community 119 - ".replaceAtPausedTickTail"
Cohesion: 0.23
Nodes (3): NativeScheduledQueueRestore, OrderKey, TickIdentity

### Community 120 - ".resolve"
Cohesion: 0.11
Nodes (11): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+3 more)

### Community 122 - "NativeSchedulerEligibility"
Cohesion: 0.33
Nodes (6): NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS, NOT_RESIDENT, WRONG_THREAD

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - "Scope"
Cohesion: 0.09
Nodes (10): Boundary, Delta, Scope, ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED, RETIRED (+2 more)

### Community 126 - "CycleEnvelopeCodec"
Cohesion: 0.21
Nodes (5): Group, Target, CycleEnvelopeCodec, Envelope, Limits

### Community 127 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 128 - "CoWorld Handshake"
Cohesion: 0.17
Nodes (12): Additional Resources, CoWorld Handshake, Detailed Implementation Plan, Future Improvements, Goals, Non-Functional Requirements, Non-Goals, Open Questions (+4 more)

### Community 129 - "ManifestBuilder"
Cohesion: 0.10
Nodes (10): SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>, ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher (+2 more)

### Community 130 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 134 - "CycleResendAdmissionTest"
Cohesion: 0.19
Nodes (3): CycleResendHistory, Batch, CycleResendAdmissionTest

### Community 136 - "org.junit.jupiter.api.Test"
Cohesion: 0.05
Nodes (7): CycleResendHistoryTest, CanonicalWriterTest, NativeScheduledTickBoundaryTest, ProtocolVersionTest, ChunkCatchUpSessionTest, ExecutionSourceTest, SyncAdmissionTest

### Community 137 - "CompoundFrame"
Cohesion: 0.21
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 140 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 141 - "ResidentChunkSourceTrack"
Cohesion: 0.20
Nodes (5): SlotState, ANDESITE, STONE, ResidentChunkSourceTrack, Started

### Community 142 - "InputScope"
Cohesion: 0.23
Nodes (4): InputDelivery, InputScope, InputSequencer, Action

### Community 143 - "NativeTailCapture"
Cohesion: 0.15
Nodes (5): NativeTailCapture, Cancellation, Captured, Pending, CoWorldLog

### Community 145 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 146 - "OneShotAccess"
Cohesion: 0.13
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 147 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 180 - "RedstoneSetGraph"
Cohesion: 0.32
Nodes (4): Boundary, Chunk, Revision, RedstoneSetGraph

### Community 204 - "Logging"
Cohesion: 0.33
Nodes (5): Levels, Logging, Rules, What goes at debug, What goes at normal

### Community 205 - ".installFirstAtPausedTickTail"
Cohesion: 0.14
Nodes (12): ResidentChunkSnapshotInstall, ExpectedBaseline, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync, Mod-state policy, Mods, config, runtime and world scope (+4 more)

### Community 206 - "CoWorldLog"
Cohesion: 0.10
Nodes (9): CoWorldClientClient, CoWorldLog, CoWorldLogTest, Capture and restore, Exact encoding, Partition model, `random` compound, Tests (+1 more)

### Community 210 - "ConnectionSendMixin.java"
Cohesion: 0.26
Nodes (3): ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 215 - "java.io.DataOutput"
Cohesion: 0.18
Nodes (3): InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

### Community 216 - ".register"
Cohesion: 0.31
Nodes (3): ClientNetworkBridge, ClientSettings, HelloSender

### Community 217 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 222 - "Kind"
Cohesion: 0.33
Nodes (6): Kind, MOVEMENT, POTENTIAL_QC, SIGNAL, STRUCTURAL, UPDATE

### Community 223 - "Alternatives Considered"
Cohesion: 0.33
Nodes (6): Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered

### Community 224 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, PREPARING, READY, STOP_REQUESTED, STOPPED

### Community 225 - "Publication"
Cohesion: 0.50
Nodes (4): Publication, ACTIVE, COMMITTING, RETIRED

## Knowledge Gaps
- **97 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+92 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 721 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **117 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `CanonicalWriter` connect `CanonicalWriter` to `net.minecraft.world.level.chunk.LevelChunk`, `ExtraCapture`, `ResidentChunkLightBoundary`, `.captureAtTickTail`, `Limits`, `net.minecraft.world.level.ChunkPos`, `BlockEventCapture`, `.end`, `org.junit.jupiter.api.Test`, `CompoundFrame`, `ScheduledTickCapture`?**
  _High betweenness centrality (0.022) - this node is a cross-community bridge._
- **Are the 30 inferred relationships involving `CanonicalWriter` (e.g. with `.canonical()` and `.applyNextAtPausedTickTail()`) actually correct?**
  _`CanonicalWriter` has 30 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _97 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `SyncWireTest` be split into smaller, more focused modules?**
  _Cohesion score 0.13852813852813853 - nodes in this community are weakly interconnected._
- **Why does `SessionManager` connect `PingProber` to `CoWorldServer`, `ServerSyncCoordinator`, `ServerSyncCoordinator.java`?**
  _High betweenness centrality (0.019) - this node is a cross-community bridge._
- **Should `ClaimArbiterTest` be split into smaller, more focused modules?**
  _Cohesion score 0.11340852130325814 - nodes in this community are weakly interconnected._
- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldServer`, `ChunkSectionRestoreTest`, `CoWorldLog`?**
  _High betweenness centrality (0.019) - this node is a cross-community bridge._