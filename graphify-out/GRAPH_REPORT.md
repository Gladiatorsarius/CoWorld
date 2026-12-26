# Graph Report - CoWorld  (2026-12-26)

## Corpus Check
- 262 files · ~156,169 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 4231 nodes · 14547 edges · 186 communities (99 shown, 87 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 1441 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `5d3e61ba`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- .reason
- ClaimArbiterTest
- coremodel.md
- CoWorldCommon
- AdapterManifestLoader.java
- with
- BlockEntityCapture
- steps
- EntityCapture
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
- EntityCaptureTest
- Ownership handover
- BrainCaptureTest
- BorderBandIndexTest
- PingProber
- CoWorld
- net.minecraft.network.FriendlyByteBuf
- net.minecraft.world.entity.LivingEntity
- org.spongepowered.asm.mixin.injection.Inject
- SyncAttemptTest
- release_app.py
- .snapshotEnvelope
- Delta sync
- CachePublisher.java
- net.minecraft.world.level.chunk.LevelChunk
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- SnapshotEntityGraphTest
- Disconnect
- Server configuration
- Entity handover
- ClientSyncBridge
- uuid
- CoWorldLog
- BrainCapture
- ExtraCapture
- Boundary
- VillagerBehaviorCapture
- ResidentChunkDeltaBindingTest
- org.spongepowered.asm.mixin.Mixin
- OneShotFixture
- SourceHandoverFence
- PublishedLightGate
- InputWatermark
- net.minecraft.world.entity.Entity
- ScheduledTickCapture
- CacheDeclarationTest
- .field
- RngCaptureTest
- Scope
- .roots
- .prepare
- CompletedCycles
- with
- CachePins
- CoWorldServer.java
- ExecutionSource
- Partitions
- ClientSyncReceiver
- NavigationCapture
- .replaceAtPausedTickTail
- BackgroundSyncQueueTest
- arraylist
- CachePublisher
- FieldAccessor
- net.minecraft.nbt.ListTag
- CoWorldPacketsValidationTest
- .stagingPath
- AdapterManifestTest
- ChunkDeltaReceiver
- net.minecraft.world.level.ChunkPos
- release.yml
- .capture
- Snapshot adapter
- AdmittedDeltaTest
- ServerSyncCoordinator.java
- Limits
- SyncWireTest
- CoWorld release App rollout
- BorderBandIndex
- DependencyRuleRegistry
- plan
- stage
- SyncSendLedger
- ConnectionSendMixin.java
- Bugs
- TokenBucketTest
- .checkStandaloneData
- RedstoneSetGraphTest
- SetEntityLookTargetSometimesMixin.java
- env
- State
- BlockEventCapture
- check
- .resolve
- CanonicalWriter
- .get
- Hosted release App pilot proposal, not started
- SensingCapture
- CanonicalReader
- .applyNextAtPausedTickTail
- land
- CoWorld Handshake
- ManifestBuilder
- ResidentChunkLightBoundary
- .end
- SyncAllowance
- CycleResendHistory
- CanonicalNbtTest
- org.junit.jupiter.api.Test
- CompoundFrame
- .capturesArmadilloMovementSinkSubclass
- ChunkCatchUpSession
- SyncAttempt
- RngCapture
- ScheduledTickCaptureTest
- NativeScheduledTickBoundary.java
- OneShotAccess
- AdmittedDelta
- TpsGuardTest
- Bands
- .loadManifest
- Boundary
- UnknownRandomSource
- PathCapture
- CoWorldConfig
- net.minecraft.network.protocol.common.custom.CustomPacketPayload
- SyncAdmission
- Handshake
- Initial sync
- Phase
- PositionRandom
- ResidentChunkDeltaInstall
- AdapterManifestException

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 113 edges
2. `SyncManifest` - 94 edges
3. `ManifestEntry` - 83 edges
4. `BrainCaptureTest` - 69 edges
5. `TransferUnit` - 63 edges
6. `RuntimeArtifact` - 61 edges
7. `AdapterManifestTest` - 56 edges
8. `FieldAccessor` - 53 edges
9. `CompletedCycles` - 52 edges
10. `SyncFilePart` - 51 edges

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

## Communities (186 total, 87 thin omitted)

### Community 0 - ".reason"
Cohesion: 0.15
Nodes (3): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest

### Community 1 - "ClaimArbiterTest"
Cohesion: 0.11
Nodes (15): ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner (+7 more)

### Community 2 - "coremodel.md"
Cohesion: 0.32
Nodes (3): How a test looks, Testing, CoWorld

### Community 3 - "CoWorldCommon"
Cohesion: 0.10
Nodes (17): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Server package, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create), Levels (+9 more)

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.10
Nodes (5): BlockEntityCapture, PistonState, ChunkBlockEntityRestore, BlockEntityCaptureTest, ChunkBlockEntityRestoreTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 9 - "Single implementation list"
Cohesion: 0.08
Nodes (24): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+16 more)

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
Cohesion: 0.21
Nodes (3): IdentityStore, SyncIdentity, IdentityStoreTest

### Community 14 - "OwnershipLedgerTest"
Cohesion: 0.10
Nodes (28): OwnershipLedger, Abort, Attempt, Boundary, Chunk, Commit, Committed, FinalState (+20 more)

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

### Community 26 - "BorderBandIndexTest"
Cohesion: 0.18
Nodes (5): Dependency, Identity, Rule, BorderBandIndexTest, BorderRuleFixtures

### Community 27 - "PingProber"
Cohesion: 0.09
Nodes (9): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber, Echo (+1 more)

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 33 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.19
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 34 - "org.spongepowered.asm.mixin.injection.Inject"
Cohesion: 0.13
Nodes (5): AcquirePoiMixin, SetClosestHomeAsWalkTargetMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 39 - "CachePublisher.java"
Cohesion: 0.11
Nodes (4): SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>

### Community 41 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.08
Nodes (12): NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkBlockRestore, CoWorldLog, NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED (+4 more)

### Community 42 - "SyncManifest"
Cohesion: 0.08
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
Cohesion: 0.16
Nodes (5): ClientSyncBridge, Play, Retention, ClientSyncBridgeTest, Link

### Community 52 - "uuid"
Cohesion: 0.08
Nodes (3): SyncPackets, SyncAdmissionResult, SyncFilePart

### Community 53 - "CoWorldLog"
Cohesion: 0.07
Nodes (13): ClientNetworkBridge, CoWorldClientClient, ClientSettings, HelloSender, CoWorldLog, CoWorldLogTest, Capture and restore, Exact encoding (+5 more)

### Community 56 - "Boundary"
Cohesion: 0.11
Nodes (3): Boundary, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 57 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.21
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.09
Nodes (12): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetHiddenStateMixin, SetWalkTargetFromBlockMemoryMixin (+4 more)

### Community 60 - "OneShotFixture"
Cohesion: 0.10
Nodes (3): TriggerGateAccess, TriggerGateMixin, OneShotFixture

### Community 61 - "SourceHandoverFence"
Cohesion: 0.11
Nodes (12): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+4 more)

### Community 62 - "PublishedLightGate"
Cohesion: 0.13
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 63 - "InputWatermark"
Cohesion: 0.08
Nodes (16): InputDelivery, InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY (+8 more)

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.11
Nodes (5): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest

### Community 67 - ".field"
Cohesion: 0.05
Nodes (9): AdapterAccessor, MethodAccessor, Mismatch, GoalCoverage, GoalField, Timing, AdapterAccessorTest, Fixture (+1 more)

### Community 69 - "Scope"
Cohesion: 0.07
Nodes (16): CanonicalChunkHasher, ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending (+8 more)

### Community 70 - ".roots"
Cohesion: 0.21
Nodes (6): ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 72 - "CompletedCycles"
Cohesion: 0.06
Nodes (25): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+17 more)

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "CachePins"
Cohesion: 0.13
Nodes (7): CachePins, Pin, ExecutionFileInspection, Details, PreparedRevision, VerifiedRevision, CachePinsTest

### Community 75 - "CoWorldServer.java"
Cohesion: 0.15
Nodes (4): CoWorldServer, CoWorldLog, ServerSyncCoordinator, Session

### Community 76 - "ExecutionSource"
Cohesion: 0.10
Nodes (4): ExecutionSource, FrozenExecutionSource, PartSource, SyncFailure

### Community 77 - "Partitions"
Cohesion: 0.15
Nodes (4): ChunkSnapshotCapture, Partition, Partitions, PartitionState

### Community 81 - ".replaceAtPausedTickTail"
Cohesion: 0.06
Nodes (15): ChunkHeightmapRestore, Layer, ChunkLightRestore, Layer, ChunkTerrainRestore, Staged, ResidentChunkMetadataRestore, MapRows (+7 more)

### Community 82 - "BackgroundSyncQueueTest"
Cohesion: 0.28
Nodes (4): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest

### Community 83 - "arraylist"
Cohesion: 0.11
Nodes (3): ResidentChunkBiomeRestore, Change, HolderOwner<>

### Community 85 - "FieldAccessor"
Cohesion: 0.13
Nodes (3): FieldAccessor, ChestInventoryRestore, ChestInventoryRestoreTest

### Community 86 - "net.minecraft.nbt.ListTag"
Cohesion: 0.12
Nodes (4): BlockSnapshotRestore, ChunkSectionRestore, BlockSnapshotRestoreTest, ChunkSectionRestoreTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.23
Nodes (9): ChunkCatchUp, Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt (+1 more)

### Community 91 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.09
Nodes (13): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows (+5 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.06
Nodes (31): Goal, Accessors and mixins, Block entities and pistons, Block entities: canonical data hygiene, Blocks restore staging, Boundary contract, Encoding and restore, Entities and AI (+23 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BorderBandIndex"
Cohesion: 0.20
Nodes (11): BorderBandIndex, Detection, Status, MISSING, RESOLVED, STALE, UNSUPPORTED, WORLD_UNSUPPORTED (+3 more)

### Community 105 - "DependencyRuleRegistry"
Cohesion: 0.10
Nodes (15): DependencyRuleRegistry, Coverage, COMPLETE, PARTIAL, UNBOUNDED, Kind, MOVEMENT, POTENTIAL_QC (+7 more)

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 109 - "ConnectionSendMixin.java"
Cohesion: 0.17
Nodes (4): CompositeBehaviorAccess, CompositeBehaviorMixin, ConnectionSendMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 115 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 119 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 120 - ".resolve"
Cohesion: 0.13
Nodes (10): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+2 more)

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 127 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 128 - "CoWorld Handshake"
Cohesion: 0.07
Nodes (27): Accept and Decline behavior, Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered (+19 more)

### Community 129 - "ManifestBuilder"
Cohesion: 0.10
Nodes (9): ExecutionRoot, ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher, Stamp, UnsupportedEntryException (+1 more)

### Community 130 - "ResidentChunkLightBoundary"
Cohesion: 0.33
Nodes (3): ResidentChunkLightBoundary, Access, View

### Community 136 - "org.junit.jupiter.api.Test"
Cohesion: 0.07
Nodes (5): CycleResendHistoryTest, CanonicalWriterTest, ProtocolVersionTest, ChunkCatchUpSessionTest, SyncAdmissionTest

### Community 137 - "CompoundFrame"
Cohesion: 0.28
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 141 - "ChunkCatchUpSession"
Cohesion: 0.22
Nodes (5): ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 142 - "SyncAttempt"
Cohesion: 0.13
Nodes (8): SyncAttempt, Guard, Publication, ACTIVE, COMMITTING, RETIRED, Transport, WriteQueue

### Community 146 - "OneShotAccess"
Cohesion: 0.11
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 147 - "AdmittedDelta"
Cohesion: 0.18
Nodes (7): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 149 - "Bands"
Cohesion: 0.27
Nodes (3): Bands, Position, UnsupportedDependency

### Community 150 - ".loadManifest"
Cohesion: 0.28
Nodes (5): AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

### Community 153 - "Boundary"
Cohesion: 0.39
Nodes (4): Boundary, Chunk, Revision, RedstoneSetGraph

### Community 169 - "SyncAdmission"
Cohesion: 0.20
Nodes (6): SyncAdmission, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 170 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 179 - "Initial sync"
Cohesion: 0.20
Nodes (10): Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync, Mod-state policy, Mods, config, runtime and world scope, Order, Purpose (+2 more)

### Community 181 - "Phase"
Cohesion: 0.25
Nodes (8): Phase, ARMED, CANCEL_PENDING, CANCELED, OPEN, REVOKED, STOPPED, SUPPRESSED

### Community 184 - "ResidentChunkDeltaInstall"
Cohesion: 0.25
Nodes (4): ResidentChunkDeltaInstall, SlotState, ANDESITE, STONE

## Knowledge Gaps
- **86 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+81 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 672 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **87 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `ClaimArbiterTest`, `OwnershipLedgerTest`, `.snapshotEnvelope`, `net.minecraft.nbt.CompoundTag`, `net.minecraft.world.level.chunk.LevelChunk`, `SnapshotEntityGraphTest`, `SourceHandoverFence`, `AdapterManifestTest`, `Snapshot adapter`, `set`, `.applyNextAtPausedTickTail`, `list`?**
  _High betweenness centrality (0.032) - this node is a cross-community bridge._
- **Are the 30 inferred relationships involving `CanonicalWriter` (e.g. with `.canonical()` and `.applyNextAtPausedTickTail()`) actually correct?**
  _`CanonicalWriter` has 30 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _86 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ClaimArbiterTest` be split into smaller, more focused modules?**
  _Cohesion score 0.10983606557377049 - nodes in this community are weakly interconnected._
- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldCommon`, `CoWorldLog`, `.replaceAtPausedTickTail`?**
  _High betweenness centrality (0.028) - this node is a cross-community bridge._
- **Should `CoWorldCommon` be split into smaller, more focused modules?**
  _Cohesion score 0.10476190476190476 - nodes in this community are weakly interconnected._
- **Why does `SyncManifest` connect `SyncManifest` to `net.minecraft.network.FriendlyByteBuf`, `SyncAttemptTest`, `ClientSyncBridge`, `uuid`, `.roots`, `CachePins`, `CoWorldServer.java`, `ExecutionSource`, `ClientSyncReceiver`, `net.minecraft.world.level.ChunkPos`, `ServerSyncCoordinator.java`, `SyncAttempt`, `net.minecraft.network.protocol.common.custom.CustomPacketPayload`, `SyncAdmission`?**
  _High betweenness centrality (0.019) - this node is a cross-community bridge._