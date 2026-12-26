# Graph Report - CoWorld  (2026-12-26)

## Corpus Check
- 237 files · ~137,920 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 3694 nodes · 12643 edges · 159 communities (90 shown, 69 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 1234 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `ce61d707`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- CanonicalWriterTest
- TransferUnit
- coremodel.md
- CoWorldCommon
- org.junit.jupiter.api.Test
- with
- BlockEntityCapture
- steps
- EntityCapture
- Single implementation list
- Client server bootstrap
- ChunkDeltaReceiverTest.java
- Core model: live chunk simulation offloading
- .loadOrCreate
- SyncAttempt
- net.minecraft.network.FriendlyByteBuf
- AGENTS.md
- pull_request_template.md
- Syncing order
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- ClientNetworkBridge.java
- dry_run
- Border-only connection detection
- EntityCaptureTest
- Ownership handover
- BrainCaptureTest
- AdapterManifestTest
- PingProber
- CoWorld
- HelloTest
- net.minecraft.world.entity.LivingEntity
- org.spongepowered.asm.mixin.injection.Inject
- SyncAttemptTest
- release_app.py
- .snapshotEnvelope
- Delta sync
- testing.md
- net.minecraft.nbt.CompoundTag
- State
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- SnapshotEntityGraphTest
- Disconnect
- Server configuration
- Entity handover
- ClientSyncBridge
- ServerSyncCoordinator.java
- .reason
- BrainCapture
- ExtraCapture
- ChunkDeltaReceiverTest
- VillagerBehaviorCapture
- .loadManifest
- org.spongepowered.asm.mixin.Mixin
- OneShotFixture
- CanonicalNbtTest
- CompositeBehaviorMixin.java
- EntityMemoryCapture
- Boundary
- .field
- RngCaptureTest
- .rejects
- .roots
- .prepare
- SnapshotArmorStandRestore.java
- with
- Decline
- ServerSyncCoordinator
- ExecutionSource
- SyncFilePart
- .capturesArmadilloMovementSinkSubclass
- ChestInventoryRestore.java
- NavigationCapture
- ChunkSectionRestoreTest
- BackgroundSyncQueueTest
- CoWorldLog
- AdapterManifestLoader.java
- ManifestBuilder
- .begin
- .stage
- CachePublisher
- SyncAllowance
- ChunkDeltaReceiver
- release.yml
- net.minecraft.world.level.chunk.LevelChunk
- Snapshot adapter
- AdmittedDeltaTest
- CoWorldPackets
- Limits
- State
- CoWorld release App rollout
- .get
- TokenBucketTest
- net.minecraft.world.level.ChunkPos
- .end
- plan
- stage
- SyncSendLedger
- ConnectionSendMixin.java
- Bugs
- net.minecraft.world.level.biome.Biome
- .checkStandaloneData
- ResidentChunkLightBoundary.java
- PiglinAiMixin.java
- Handshake
- CompoundFrame
- BlockEventCapture
- ScheduledTickCapture
- .resolve
- MovementBehaviorCapture
- Hosted release App pilot proposal, not started
- SensingCapture
- .replaceAtPausedTickTail
- SnapshotEnvelopeBatch
- CoWorldConfig
- Technical Plan (Architecture)
- .revisionId
- env
- .rootCompound
- ResidentChunkDeltaInstall.java
- check
- net.minecraft.core.BlockPos
- SetClosestHomeAsWalkTargetMixin.java
- CanonicalWriter
- UnknownRandomSource
- .requireConsistent
- CoWorldServer.java
- land
- CoWorld Handshake
- .inspectExecutionFiles
- AdapterManifestException
- OneShotAccess
- .hash
- TpsGuardTest
- PathCapture
- CachePinsTest
- Partition
- Initial sync
- NativeSchedulerEligibility
- Alternatives Considered
- .stageBiomePalettes
- Phase
- `random` compound

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 113 edges
2. `SyncManifest` - 94 edges
3. `ManifestEntry` - 83 edges
4. `BrainCaptureTest` - 69 edges
5. `RuntimeArtifact` - 61 edges
6. `AdapterManifestTest` - 56 edges
7. `FieldAccessor` - 53 edges
8. `SyncFilePart` - 51 edges
9. `RngCaptureTest` - 51 edges
10. `HelloTest` - 51 edges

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

## Communities (159 total, 69 thin omitted)

### Community 1 - "TransferUnit"
Cohesion: 0.10
Nodes (17): TransferUnit, ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE (+9 more)

### Community 3 - "CoWorldCommon"
Cohesion: 0.10
Nodes (18): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server package, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create) (+10 more)

### Community 4 - "org.junit.jupiter.api.Test"
Cohesion: 0.06
Nodes (6): Accept, AcceptTest, ProtocolVersionTest, SyncWireTest, ChunkCatchUpSessionTest, SyncAdmissionTest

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
Cohesion: 0.09
Nodes (22): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+14 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Same-process mod environment, Start conditions, TPS guard

### Community 11 - "ChunkDeltaReceiverTest.java"
Cohesion: 0.11
Nodes (16): Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT, WRONG_SCOPE, Kind, ALREADY_APPLIED (+8 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - ".loadOrCreate"
Cohesion: 0.18
Nodes (3): IdentityStore, SyncIdentity, IdentityStoreTest

### Community 14 - "SyncAttempt"
Cohesion: 0.12
Nodes (10): Pin, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE, COMMITTING, RETIRED (+2 more)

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

### Community 20 - "ClientNetworkBridge.java"
Cohesion: 0.21
Nodes (4): ClientSettings, HelloSender, CoWorldDefaults, ProtocolVersion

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
Cohesion: 0.13
Nodes (5): Prepared, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, TestBrain

### Community 27 - "PingProber"
Cohesion: 0.10
Nodes (5): HandshakeHandler, PingProber, Echo, Pending, SessionManager

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - "HelloTest"
Cohesion: 0.14
Nodes (3): Hello, Check, HelloTest

### Community 33 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 34 - "org.spongepowered.asm.mixin.injection.Inject"
Cohesion: 0.14
Nodes (4): AcquirePoiMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 41 - "State"
Cohesion: 0.15
Nodes (3): Partitions, PartitionState, State

### Community 42 - "SyncManifest"
Cohesion: 0.11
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
Cohesion: 0.12
Nodes (6): ClientNetworkBridge, CoWorldClientClient, ClientSyncBridge, Play, ClientSyncBridgeTest, Link

### Community 52 - "ServerSyncCoordinator.java"
Cohesion: 0.05
Nodes (8): SyncPackets, SyncAdmissionResult, SyncCacheStatus, SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, SyncAdmission

### Community 53 - ".reason"
Cohesion: 0.16
Nodes (3): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest

### Community 57 - "VillagerBehaviorCapture"
Cohesion: 0.16
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 58 - ".loadManifest"
Cohesion: 0.28
Nodes (5): AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

### Community 59 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.11
Nodes (11): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetWalkTargetFromBlockMemoryMixin, SetWalkTargetFromLookTargetMixin (+3 more)

### Community 62 - "CompositeBehaviorMixin.java"
Cohesion: 0.13
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 66 - "Boundary"
Cohesion: 0.15
Nodes (8): Boundary, Scope, ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED, RETIRED, ChunkCatchUpTest

### Community 67 - ".field"
Cohesion: 0.05
Nodes (9): AdapterAccessor, MethodAccessor, Mismatch, GoalCoverage, GoalField, Timing, AdapterAccessorTest, Fixture (+1 more)

### Community 69 - ".rejects"
Cohesion: 0.11
Nodes (4): CacheDeclaration, ManifestEntry, CacheDeclarationTest, ManifestEntryTest

### Community 70 - ".roots"
Cohesion: 0.21
Nodes (6): ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 72 - "SnapshotArmorStandRestore.java"
Cohesion: 0.18
Nodes (4): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 76 - "ExecutionSource"
Cohesion: 0.13
Nodes (4): ExecutionSource, FrozenExecutionSource, PartSource, SyncFailure

### Community 77 - "SyncFilePart"
Cohesion: 0.15
Nodes (3): SyncFilePart, ClientSyncReceiver, ClientSyncReceiverTest

### Community 82 - "BackgroundSyncQueueTest"
Cohesion: 0.26
Nodes (4): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest

### Community 83 - "CoWorldLog"
Cohesion: 0.13
Nodes (5): CoWorldLog, CoWorldLog, CoWorldLog, CoWorldLogTest, Verified native shape

### Community 85 - "ManifestBuilder"
Cohesion: 0.15
Nodes (7): ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher, Stamp, UnsupportedEntryException

### Community 88 - "CachePublisher"
Cohesion: 0.12
Nodes (4): CachePublisher, SimpleFileVisitor<>, CachePublisherTest, CacheUsageTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.21
Nodes (9): ChunkCatchUp, Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt (+1 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.13
Nodes (7): ChunkSnapshotCapture, NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkSourceTrack, Started

### Community 94 - "Snapshot adapter"
Cohesion: 0.07
Nodes (28): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Encoding and restore, Entities and AI, `extra.block_events`, `extra` chunk metadata (+20 more)

### Community 97 - "Limits"
Cohesion: 0.16
Nodes (3): CanonicalReader, Limits, CanonicalReaderTest

### Community 98 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 111 - "net.minecraft.world.level.biome.Biome"
Cohesion: 0.26
Nodes (3): ResidentChunkBiomeRestore, Change, HolderOwner<>

### Community 113 - "ResidentChunkLightBoundary.java"
Cohesion: 0.06
Nodes (13): ChunkLightRestore, Layer, PublishedLightGate, Access, Busy, ResidentChunkLightBoundary, Access, View (+5 more)

### Community 115 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 116 - "CompoundFrame"
Cohesion: 0.21
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 119 - "ScheduledTickCapture"
Cohesion: 0.06
Nodes (12): ChunkHeightmapRestore, Layer, ChunkTerrainRestore, Staged, NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity (+4 more)

### Community 120 - ".resolve"
Cohesion: 0.17
Nodes (10): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+2 more)

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - ".replaceAtPausedTickTail"
Cohesion: 0.24
Nodes (3): ResidentChunkMetadataRestore, MapRows, ResidentChunkMetadataRestoreTest

### Community 126 - "SnapshotEnvelopeBatch"
Cohesion: 0.18
Nodes (7): SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow, TickRows

### Community 128 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 130 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 132 - "ResidentChunkDeltaInstall.java"
Cohesion: 0.17
Nodes (7): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 134 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 135 - "net.minecraft.core.BlockPos"
Cohesion: 0.11
Nodes (12): ResidentChunkBlockRestore, ResidentChunkDeltaInstall, Change, SlotState, ANDESITE, STONE, ResidentChunkSnapshotInstall, ExpectedBaseline (+4 more)

### Community 136 - "SetClosestHomeAsWalkTargetMixin.java"
Cohesion: 0.21
Nodes (3): SetClosestHomeAsWalkTargetMixin, SetEntityLookTargetSometimesMixin, SetHiddenStateMixin

### Community 142 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 143 - "CoWorld Handshake"
Cohesion: 0.17
Nodes (12): Additional Resources, CoWorld Handshake, Detailed Implementation Plan, Future Improvements, Goals, Non-Functional Requirements, Non-Goals, Open Questions (+4 more)

### Community 144 - ".inspectExecutionFiles"
Cohesion: 0.29
Nodes (3): Retention, ExecutionFileInspection, Details

### Community 146 - "OneShotAccess"
Cohesion: 0.15
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 152 - "Initial sync"
Cohesion: 0.20
Nodes (10): Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync, Mod-state policy, Mods, config, runtime and world scope, Order, Purpose (+2 more)

### Community 153 - "NativeSchedulerEligibility"
Cohesion: 0.33
Nodes (6): NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS, NOT_RESIDENT, WRONG_THREAD

### Community 154 - "Alternatives Considered"
Cohesion: 0.33
Nodes (6): Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered

### Community 157 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 158 - "`random` compound"
Cohesion: 0.40
Nodes (5): Capture and restore, Exact encoding, Partition model, `random` compound, Tests

## Knowledge Gaps
- **38 isolated node(s):** `STONE`, `ANDESITE`, `INT`, `LONG`, `POSITION` (+33 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 589 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **69 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldCommon`, `net.minecraft.core.BlockPos`, ``random` compound`?**
  _High betweenness centrality (0.032) - this node is a cross-community bridge._
- **Are the 30 inferred relationships involving `CanonicalWriter` (e.g. with `.canonical()` and `.applyNextAtPausedTickTail()`) actually correct?**
  _`CanonicalWriter` has 30 INFERRED edges - model-reasoned connections that need verification._
- **What connects `STONE`, `ANDESITE`, `INT` to the rest of the system?**
  _38 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `CanonicalWriterTest` be split into smaller, more focused modules?**
  _Cohesion score 0.1111111111111111 - nodes in this community are weakly interconnected._
- **Why does `CanonicalWriter` connect `CanonicalWriter` to `CanonicalWriterTest`, `BlockEntityCapture`, `EntityCapture`, `ServerSyncCoordinator.java`, `ExtraCapture`, `CanonicalNbtTest`, `net.minecraft.world.level.chunk.LevelChunk`, `Limits`, `.end`, `ResidentChunkLightBoundary.java`, `CompoundFrame`, `BlockEventCapture`, `ScheduledTickCapture`, `org.junit.jupiter.params.ParameterizedTest`, `.rootCompound`, `net.minecraft.core.BlockPos`?**
  _High betweenness centrality (0.030) - this node is a cross-community bridge._
- **Should `TransferUnit` be split into smaller, more focused modules?**
  _Cohesion score 0.09789288849868305 - nodes in this community are weakly interconnected._
- **Why does `SyncManifest` connect `SyncManifest` to `org.junit.jupiter.api.Test`, `SyncAttempt`, `net.minecraft.network.FriendlyByteBuf`, `SyncAttemptTest`, `ClientSyncBridge`, `ServerSyncCoordinator.java`, `.rejects`, `.roots`, `ServerSyncCoordinator`, `ExecutionSource`, `SyncFilePart`, `.begin`, `net.minecraft.world.level.ChunkPos`, `.revisionId`, `assertequals`?**
  _High betweenness centrality (0.024) - this node is a cross-community bridge._