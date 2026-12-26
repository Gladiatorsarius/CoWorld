# Graph Report - CoWorld  (2026-12-26)

## Corpus Check
- 272 files · ~162,611 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 4435 nodes · 15590 edges · 184 communities (102 shown, 82 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 1533 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `c82a5dad`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- .select
- ClaimArbiterTest
- coremodel.md
- CoWorldServer
- CoWorldServer.java
- with
- BlockEntityCapture
- steps
- net.minecraft.nbt.CompoundTag
- Single implementation list
- Client server bootstrap
- ResidentChunkDeltaBindingTest.java
- Core model: live chunk simulation offloading
- .loadOrCreate
- OwnershipLedgerTest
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
- org.spongepowered.asm.mixin.Mixin
- PingProber
- CoWorld
- net.minecraft.network.FriendlyByteBuf
- net.minecraft.world.entity.LivingEntity
- .get
- SyncAttemptTest
- release_app.py
- .snapshotEnvelope
- Delta sync
- OwnershipLedger
- net.minecraft.nbt.ListTag
- net.minecraft.server.level.ServerLevel
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- ArbitrationRoundReservationsTest
- Disconnect
- Server configuration
- Entity handover
- ClientSyncBridge
- ServerSyncCoordinator.java
- BorderBandIndex
- BrainCapture
- ExtraCapture
- ChunkDeltaReceiverTest
- VillagerBehaviorCapture
- ResidentChunkDeltaBindingTest
- Scope
- OneShotFixture
- Attempt
- ResidentChunkLightBoundary.java
- .project
- GoalCoverage
- ScheduledTickCapture
- .rejects
- .field
- RngCaptureTest
- ResidentChunkSourceOutputStagingTest
- .roots
- .prepare
- History
- with
- SyncAttempt
- ServerSyncCoordinator
- .nextPart
- LedgerBackedArbitrationTest
- Partitions
- .reason
- NavigationCapture
- .stage
- SnapshotArmorStandRestore.java
- State
- CachePublisher
- ChestInventoryRestore.java
- Offer
- .accepts
- .stagingPath
- SyncWireTest
- ChunkDeltaReceiver
- net.minecraft.core.BlockPos
- release.yml
- net.minecraft.world.level.chunk.LevelChunk
- Snapshot adapter
- AdmittedDeltaTest
- AdapterManifestTest
- Limits
- CompletedCyclesTest
- CoWorld release App rollout
- BackgroundSyncQueueTest
- plan
- stage
- SyncSendLedger
- CompositeBehaviorMixin.java
- Bugs
- RngCapture
- .checkStandaloneData
- PiglinAiMixin.java
- UnknownRandomSource
- AdapterManifestLoader
- BlockEventCapture
- Partition
- .resolve
- .put
- MovementBehaviorCapture
- Hosted release App pilot proposal, not started
- SensingCapture
- CanonicalReader
- CompletedCycles
- env
- CoWorld Handshake
- ManifestBuilder
- check
- CanonicalWriter
- SyncAllowance
- CycleResendHistory
- org.junit.jupiter.api.Test
- CanonicalWriterTest
- CompoundFrame
- net.minecraft.world.level.ChunkPos
- .replaceAtPausedTickTail
- land
- Admission
- State
- State
- .addCompound
- State
- org.apache.commons.lang3.mutable.MutableInt
- Technical Plan (Architecture)
- TpsGuardTest
- SnapshotEntityGraphTest
- .applyNextAtPausedTickTail
- Alternatives Considered
- CoWorldConfig
- .requireConsistent
- Handshake
- net.minecraft.world.entity.Entity
- .loadManifest
- testing.md
- CoWorldLog
- NativeSchedulerEligibility
- TokenBucket
- AdapterManifestException

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 113 edges
2. `SyncManifest` - 94 edges
3. `ManifestEntry` - 83 edges
4. `TransferUnit` - 78 edges
5. `BrainCaptureTest` - 69 edges
6. `RuntimeArtifact` - 61 edges
7. `CompletedCycles` - 56 edges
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

## Communities (184 total, 82 thin omitted)

### Community 1 - "ClaimArbiterTest"
Cohesion: 0.11
Nodes (14): ClaimArbiter, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner, Position (+6 more)

### Community 3 - "CoWorldServer"
Cohesion: 0.10
Nodes (20): CoWorldClientClient, CoWorldCommon, CoWorldServer, Logging plan, Client package, Common package, Folder structure, Notes (+12 more)

### Community 4 - "CoWorldServer.java"
Cohesion: 0.08
Nodes (3): ClientSettings, CoWorldDefaults, ProtocolVersion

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
Cohesion: 0.09
Nodes (19): SlotState, ANDESITE, STONE, Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT (+11 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - ".loadOrCreate"
Cohesion: 0.18
Nodes (3): IdentityStore, SyncIdentity, IdentityStoreTest

### Community 14 - "OwnershipLedgerTest"
Cohesion: 0.14
Nodes (7): MemberView, Reservation, ReservationStatus, ACTIVE, CANCELING, EXPIRED_PENDING_RETIREMENT, OwnershipLedgerTest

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
Cohesion: 0.19
Nodes (4): CompositeBehaviorCapture, TimedBehaviorCapture, Slot, Timing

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

### Community 26 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.06
Nodes (19): OneShotAccess, AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, OneShotStateMixin, RandomStrollMixin (+11 more)

### Community 27 - "PingProber"
Cohesion: 0.10
Nodes (5): HandshakeHandler, PingProber, Echo, Pending, SessionManager

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 33 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.19
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 34 - ".get"
Cohesion: 0.09
Nodes (5): AdapterAccessor, MethodAccessor, Mismatch, AdapterAccessorTest, Fixture

### Community 35 - "SyncAttemptTest"
Cohesion: 0.15
Nodes (4): CachePins, WriteQueue, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 39 - "OwnershipLedger"
Cohesion: 0.17
Nodes (17): OwnershipLedger, Abort, Attempt, Boundary, Chunk, Commit, Committed, FinalState (+9 more)

### Community 41 - "net.minecraft.server.level.ServerLevel"
Cohesion: 0.27
Nodes (4): NativeTailCapture, Cancellation, Captured, Pending

### Community 42 - "SyncManifest"
Cohesion: 0.12
Nodes (3): RuntimeArtifact, SyncManifest, SyncManifestTest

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
Cohesion: 0.11
Nodes (7): ClientNetworkBridge, ClientSyncBridge, Play, Retention, HelloSender, ClientSyncBridgeTest, Link

### Community 52 - "ServerSyncCoordinator.java"
Cohesion: 0.05
Nodes (5): SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart, CacheUsage

### Community 53 - "BorderBandIndex"
Cohesion: 0.05
Nodes (40): BorderBandIndex, Bands, Boundary, Chunk, Detection, Position, Revision, Status (+32 more)

### Community 54 - "BrainCapture"
Cohesion: 0.11
Nodes (5): BrainCapture, LiveMemories, Prepared, EntityMemoryCapture, Binding

### Community 57 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.21
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "Scope"
Cohesion: 0.17
Nodes (5): ChunkCatchUp, Boundary, Scope, ChunkCatchUpSession, ChunkCatchUpTest

### Community 61 - "Attempt"
Cohesion: 0.09
Nodes (20): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+12 more)

### Community 62 - "ResidentChunkLightBoundary.java"
Cohesion: 0.06
Nodes (13): ChunkLightRestore, Layer, PublishedLightGate, Access, Busy, ResidentChunkLightBoundary, Access, View (+5 more)

### Community 63 - ".project"
Cohesion: 0.05
Nodes (32): InputDelivery, InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY (+24 more)

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.06
Nodes (12): ChunkHeightmapRestore, Layer, ChunkTerrainRestore, Staged, NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity (+4 more)

### Community 66 - ".rejects"
Cohesion: 0.11
Nodes (4): CacheDeclaration, ManifestEntry, CacheDeclarationTest, ManifestEntryTest

### Community 69 - "ResidentChunkSourceOutputStagingTest"
Cohesion: 0.24
Nodes (3): CheckedUnchanged, Stage, ResidentChunkSourceOutputStagingTest

### Community 70 - ".roots"
Cohesion: 0.16
Nodes (7): ExecutionRoot, ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 72 - "History"
Cohesion: 0.25
Nodes (8): Boundary, Chunk, Frontier, History, Changed, Output, ResidentOutputCycleFacts, Facts

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.10
Nodes (12): Pin, ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE (+4 more)

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.16
Nodes (3): ServerSyncCoordinator, Session, ServerSyncCoordinatorTest

### Community 76 - ".nextPart"
Cohesion: 0.11
Nodes (9): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+1 more)

### Community 77 - "LedgerBackedArbitrationTest"
Cohesion: 0.17
Nodes (4): LedgerBackedArbitration, MemberSample, Sample, LedgerBackedArbitrationTest

### Community 79 - ".reason"
Cohesion: 0.12
Nodes (3): ClientSyncReceiver, ClientSyncReceiverTest, SyncAdmissionTest

### Community 81 - ".stage"
Cohesion: 0.09
Nodes (7): BlockSnapshotRestore, ChunkSectionRestore, ResidentChunkBiomeRestore, Change, BlockSnapshotRestoreTest, ChunkSectionRestoreTest, HolderOwner<>

### Community 82 - "SnapshotArmorStandRestore.java"
Cohesion: 0.18
Nodes (4): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row

### Community 84 - "CachePublisher"
Cohesion: 0.15
Nodes (3): CachePublisher, SimpleFileVisitor<>, SyncFailure

### Community 86 - "Offer"
Cohesion: 0.25
Nodes (3): Offer, StopAttemptBinding, StopAttemptBindingTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.17
Nodes (9): AdmittedDelta, Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt (+1 more)

### Community 91 - "net.minecraft.core.BlockPos"
Cohesion: 0.11
Nodes (11): ResidentChunkBlockRestore, ResidentChunkSnapshotInstall, ExpectedBaseline, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata (+3 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.17
Nodes (6): ResidentChunkSourceDriver, Attempt, Baseline, Pending, Sink, ResidentChunkSourceOutputStaging

### Community 94 - "Snapshot adapter"
Cohesion: 0.07
Nodes (30): Goal, Accessors and mixins, Block entities and pistons, Block entities: canonical data hygiene, Blocks restore staging, Boundary contract, Encoding and restore, Entities and AI (+22 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 109 - "CompositeBehaviorMixin.java"
Cohesion: 0.13
Nodes (5): CompositeBehaviorAccess, CompositeBehaviorMixin, ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 120 - ".resolve"
Cohesion: 0.11
Nodes (11): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+3 more)

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 126 - "CompletedCycles"
Cohesion: 0.10
Nodes (8): CompletedCycles, BaselineFence, Candidate, Change, Group, Header, Pending, Target

### Community 127 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 128 - "CoWorld Handshake"
Cohesion: 0.17
Nodes (12): Additional Resources, CoWorld Handshake, Detailed Implementation Plan, Future Improvements, Goals, Non-Functional Requirements, Non-Goals, Open Questions (+4 more)

### Community 129 - "ManifestBuilder"
Cohesion: 0.11
Nodes (10): SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>, ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher (+2 more)

### Community 130 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 135 - "org.junit.jupiter.api.Test"
Cohesion: 0.07
Nodes (6): CycleResendHistoryTest, CanonicalNbtTest, ProtocolVersionTest, ChunkCatchUpSessionTest, ExecutionSourceTest, TokenBucketTest

### Community 137 - "CompoundFrame"
Cohesion: 0.29
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 138 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.06
Nodes (7): TransferUnit, View, INSTANCE, SubServer, UnitView, ChunkSnapshotCaptureTest, TransferUnitTest

### Community 139 - ".replaceAtPausedTickTail"
Cohesion: 0.24
Nodes (3): ResidentChunkMetadataRestore, MapRows, ResidentChunkMetadataRestoreTest

### Community 140 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 141 - "Admission"
Cohesion: 0.15
Nodes (12): Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE, INVALID (+4 more)

### Community 142 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 143 - "State"
Cohesion: 0.33
Nodes (6): State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 145 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 147 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 164 - ".applyNextAtPausedTickTail"
Cohesion: 0.15
Nodes (3): CanonicalChunkHasher, ResidentChunkDeltaInstall, CanonicalChunkHasherTest

### Community 165 - "Alternatives Considered"
Cohesion: 0.33
Nodes (6): Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered

### Community 170 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 179 - "net.minecraft.world.entity.Entity"
Cohesion: 0.21
Nodes (3): ChunkSnapshotCapture, ResidentChunkSourceTrack, Started

### Community 180 - ".loadManifest"
Cohesion: 0.25
Nodes (5): AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

### Community 183 - "CoWorldLog"
Cohesion: 0.10
Nodes (10): CoWorldLog, CoWorldLog, CoWorldLog, CoWorldLogTest, Capture and restore, Exact encoding, Partition model, `random` compound (+2 more)

### Community 186 - "NativeSchedulerEligibility"
Cohesion: 0.22
Nodes (7): NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS, NOT_RESIDENT, WRONG_THREAD, Native scheduler and dispatcher eligibility

## Knowledge Gaps
- **95 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+90 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 690 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **82 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `ClaimArbiterTest`, `OwnershipLedgerTest`, `.snapshotEnvelope`, `net.minecraft.nbt.ListTag`, `ArbitrationRoundReservationsTest`, `Attempt`, `LedgerBackedArbitrationTest`, `SnapshotArmorStandRestore.java`, `Offer`, `net.minecraft.core.BlockPos`, `Snapshot adapter`, `AdapterManifestTest`, `list`, `SnapshotEntityGraphTest`, `.applyNextAtPausedTickTail`?**
  _High betweenness centrality (0.032) - this node is a cross-community bridge._
- **Are the 30 inferred relationships involving `CanonicalWriter` (e.g. with `.canonical()` and `.applyNextAtPausedTickTail()`) actually correct?**
  _`CanonicalWriter` has 30 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _95 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ClaimArbiterTest` be split into smaller, more focused modules?**
  _Cohesion score 0.10564971751412429 - nodes in this community are weakly interconnected._
- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldServer`, `CoWorldLog`, `NativeSchedulerEligibility`?**
  _High betweenness centrality (0.029) - this node is a cross-community bridge._
- **Should `CoWorldServer` be split into smaller, more focused modules?**
  _Cohesion score 0.0957983193277311 - nodes in this community are weakly interconnected._
- **Why does `SyncManifest` connect `SyncManifest` to `net.minecraft.network.FriendlyByteBuf`, `SyncAttemptTest`, `ClientSyncBridge`, `ServerSyncCoordinator.java`, `.rejects`, `.roots`, `SyncAttempt`, `ServerSyncCoordinator`, `.nextPart`, `.reason`, `org.junit.jupiter.api.Test`, `net.minecraft.world.level.ChunkPos`?**
  _High betweenness centrality (0.019) - this node is a cross-community bridge._