# Graph Report - CoWorld  (2026-12-25)

## Corpus Check
- 172 files · ~94,706 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 2681 nodes · 8758 edges · 111 communities (60 shown, 51 thin omitted)
- Extraction: 89% EXTRACTED · 11% INFERRED · 0% AMBIGUOUS · INFERRED: 940 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `736b03cc`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- CanonicalWriterTest
- HelloTest
- coremodel.md
- CoWorldCommon
- ExecutionSource
- with
- BlockEntityCapture
- steps
- net.minecraft.network.FriendlyByteBuf
- Single implementation list
- Client server bootstrap
- Snapshot adapter
- Core model: live chunk simulation offloading
- ServerSyncCoordinator
- ServerSyncCoordinator.java
- ClientSyncBridge
- AGENTS.md
- pull_request_template.md
- Syncing order
- Initial sync
- net.minecraft.nbt.Tag
- release
- Border-only connection detection
- .put
- Ownership handover
- SensingCapture
- org.junit.jupiter.api.Test
- PingProber
- CoWorld
- BrainCaptureTest
- net.minecraft.world.entity.LivingEntity
- OneShotStateMixin
- CompositeBehaviorMixin.java
- .revisionId
- CanonicalChunkHasher
- Delta sync
- testing.md
- RngCaptureTest
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- net.minecraft.nbt.CompoundTag
- Disconnect
- Server configuration
- Entity handover
- CanonicalWriter
- AdapterManifestTest
- .reason
- BrainCapture
- .stagingPath
- .field
- SyncAttempt
- org.spongepowered.asm.mixin.injection.Inject
- OneShotFixture
- ExtraCapture
- EntityCaptureTest
- CachePublisher
- OneShotAccess
- .addCompound
- PartitionState
- State
- .loadOrCreate
- java.nio.file.FileVisitResult
- .roots
- ScheduledTickCapture
- org.spongepowered.asm.mixin.Mixin
- SyncAdmission
- Decline
- SyncWireTest
- CoWorldServer
- ClientSyncReceiver
- TokenBucketTest
- .read
- HandshakeHandler
- PathCapture
- CoWorldLog
- .writeEntry
- SyncAllowance
- MovementBehaviorCapture
- ManifestBuilder
- PiglinAiMixin.java
- SyncFilePart
- net.minecraft.core.BlockPos
- NavigationCapture
- CanonicalNbtTest
- FieldAccessor
- net.minecraft.util.RandomSource
- Partition
- CoWorld Handshake
- .rejects
- IdentityStore
- CoWorldLog
- Bug fixes
- Handshake
- ClientSyncBridge.java
- .select
- Technical Plan (Architecture)
- SyncSendLedger
- CoWorldConfig
- Alternatives Considered
- State

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 97 edges
2. `SyncManifest` - 87 edges
3. `ManifestEntry` - 83 edges
4. `BrainCaptureTest` - 69 edges
5. `RuntimeArtifact` - 61 edges
6. `SyncFilePart` - 51 edges
7. `RngCaptureTest` - 51 edges
8. `HelloTest` - 51 edges
9. `SyncManifestTest` - 47 edges
10. `FieldAccessor` - 46 edges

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

## Communities (111 total, 51 thin omitted)

### Community 1 - "HelloTest"
Cohesion: 0.08
Nodes (3): Hello, HelloTest, Wire

### Community 3 - "CoWorldCommon"
Cohesion: 0.12
Nodes (14): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server package, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create) (+6 more)

### Community 4 - "ExecutionSource"
Cohesion: 0.18
Nodes (3): ExecutionSource, FrozenExecutionSource, SyncFailure

### Community 5 - "with"
Cohesion: 0.07
Nodes (38): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+30 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.15
Nodes (3): BlockEntityCapture, PistonState, BlockEntityCaptureTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 9 - "Single implementation list"
Cohesion: 0.09
Nodes (22): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+14 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Same-process mod environment, Start conditions, TPS guard

### Community 11 - "Snapshot adapter"
Cohesion: 0.06
Nodes (34): Goal, Accessors and mixins, Block entities and pistons, Block entities: canonical data hygiene, Boundary contract, Capture and restore, Encoding and restore, Entities and AI (+26 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 14 - "ServerSyncCoordinator.java"
Cohesion: 0.09
Nodes (5): ClientSettings, HelloSender, CoWorldDefaults, ProtocolVersion, CoWorldLog

### Community 15 - "ClientSyncBridge"
Cohesion: 0.12
Nodes (6): ClientNetworkBridge, CoWorldClientClient, ClientSyncBridge, Play, ClientSyncBridgeTest, Link

### Community 16 - "AGENTS.md"
Cohesion: 0.17
Nodes (10): Build and test, Commits, branches, pull requests, Design docs are the contract, Graphify code graph, Logging, Performance first, Project overview, Repository layout (+2 more)

### Community 17 - "pull_request_template.md"
Cohesion: 0.25
Nodes (7): Changes, Checklist, Linked issue, Performance, Summary, Testing, Type

### Community 18 - "Syncing order"
Cohesion: 0.18
Nodes (11): 1. Manifest and validation, 2. Runtime first, 3. Server setup, 4. World bootstrap and all player data, 5. Required chunk snapshots and catch-up, 6. Commit before ticking, 7. Background sync, 8. Continuous simulation cycle (+3 more)

### Community 19 - "Initial sync"
Cohesion: 0.20
Nodes (10): Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync, Mod-state policy, Mods, config, runtime and world scope, Order, Purpose (+2 more)

### Community 21 - "release"
Cohesion: 0.05
Nodes (43): concurrency, cancel-in-progress, group, default, description, type, GH_TOKEN, TAG (+35 more)

### Community 22 - "Border-only connection detection"
Cohesion: 0.22
Nodes (9): Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Dependency-rule requirements, Minimum detector validation cases, Purpose, Redstone, Topology changes and moving machines (+1 more)

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 26 - "org.junit.jupiter.api.Test"
Cohesion: 0.12
Nodes (5): CacheDeclaration, ManifestEntry, CacheDeclarationTest, ManifestEntryTest, ProtocolVersionTest

### Community 27 - "PingProber"
Cohesion: 0.18
Nodes (3): PingProber, Echo, Pending

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - "BrainCaptureTest"
Cohesion: 0.05
Nodes (9): CompositeBehaviorCapture, OneShotCapture, TimedBehaviorCapture, Slot, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain (+1 more)

### Community 33 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.20
Nodes (3): VisibilityMemoryAccess, SetEntityLookTargetSometimesMixin, VisibilityMemoryMixin

### Community 34 - "OneShotStateMixin"
Cohesion: 0.13
Nodes (4): AcquirePoiMixin, OneShotStateMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 35 - "CompositeBehaviorMixin.java"
Cohesion: 0.13
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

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

### Community 47 - "Disconnect"
Cohesion: 0.40
Nodes (5): Cache reconciliation, Clean shutdown, Disconnect, Mid-transfer ownership, Ungraceful loss

### Community 48 - "Server configuration"
Cohesion: 0.50
Nodes (4): Admission and ownership, Performance and verification, Server configuration, Transfer and liveness

### Community 49 - "Entity handover"
Cohesion: 0.50
Nodes (4): Entity handover, Ownership and trigger, Related entities and block references, Tick ordering and state

### Community 52 - "AdapterManifestTest"
Cohesion: 0.06
Nodes (8): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, SnapshotAdapter, AdapterManifestTest

### Community 56 - ".field"
Cohesion: 0.05
Nodes (8): AdapterAccessor, MethodAccessor, Mismatch, GoalCoverage, GoalField, AdapterAccessorTest, Fixture, GoalCoverageTest

### Community 57 - "SyncAttempt"
Cohesion: 0.16
Nodes (8): SyncAttempt, Guard, Publication, ACTIVE, COMMITTING, RETIRED, Transport, WriteQueue

### Community 59 - "org.spongepowered.asm.mixin.injection.Inject"
Cohesion: 0.12
Nodes (9): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetWalkTargetFromBlockMemoryMixin, SetWalkTargetFromLookTargetMixin, SocializeAtBellMixin (+1 more)

### Community 61 - "ExtraCapture"
Cohesion: 0.13
Nodes (3): ExtraCapture, ExtraCaptureTest, HolderOwner<>

### Community 64 - "OneShotAccess"
Cohesion: 0.18
Nodes (3): OneShotAccess, DoorInteraction, InteractWithDoorMixin

### Community 65 - ".addCompound"
Cohesion: 0.15
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 69 - "java.nio.file.FileVisitResult"
Cohesion: 0.16
Nodes (6): SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>, UnsupportedEntryException

### Community 70 - ".roots"
Cohesion: 0.24
Nodes (4): Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 71 - "ScheduledTickCapture"
Cohesion: 0.08
Nodes (4): BlockEventCapture, ScheduledTickCapture, BlockEventCaptureTest, ScheduledTickCaptureTest

### Community 72 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.13
Nodes (7): InteractWithMixin, SetClosestHomeAsWalkTargetMixin, SetHiddenStateMixin, StrollAroundPoiMixin, ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 73 - "SyncAdmission"
Cohesion: 0.14
Nodes (7): SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 74 - "Decline"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 76 - "CoWorldServer"
Cohesion: 0.32
Nodes (5): CoWorldServer, Debug, Logging messages, Normal, Warnings and errors (always shown)

### Community 79 - ".read"
Cohesion: 0.22
Nodes (3): LiveMemories, VisibilityMemoryCapture, VisibilityMemoryCaptureTest

### Community 82 - "CoWorldLog"
Cohesion: 0.20
Nodes (3): CoWorldLog, CoWorldLogTest, Verified native shape

### Community 86 - "ManifestBuilder"
Cohesion: 0.14
Nodes (8): ExecutionRoot, ExecutionSnapshot, ManifestBuilder, ChangedDuringBuildException, EntryBudget, FileHasher, Stamp, SelectedRoots

### Community 88 - "SyncFilePart"
Cohesion: 0.10
Nodes (4): SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart

### Community 89 - "net.minecraft.core.BlockPos"
Cohesion: 0.15
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 92 - "FieldAccessor"
Cohesion: 0.12
Nodes (4): FieldAccessor, RngCapture, Timing, LegacyRandomSource

### Community 95 - "CoWorld Handshake"
Cohesion: 0.17
Nodes (12): Additional Resources, CoWorld Handshake, Detailed Implementation Plan, Future Improvements, Goals, Non-Functional Requirements, Non-Goals, Open Questions (+4 more)

### Community 100 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 107 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 108 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 116 - "Alternatives Considered"
Cohesion: 0.33
Nodes (6): Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered

### Community 117 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

## Knowledge Gaps
- **19 isolated node(s):** `INT`, `LONG`, `POSITION`, `OPTIONAL_POSITION`, `POSITION_LIST` (+14 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 469 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **51 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `CacheDeclaration` connect `org.junit.jupiter.api.Test` to `HelloTest`, `net.minecraft.network.FriendlyByteBuf`, `Single implementation list`, `ServerSyncCoordinator.java`, `Handshake`, `list`, `Technical Plan (Architecture)`?**
  _High betweenness centrality (0.055) - this node is a cross-community bridge._
- **Are the 16 inferred relationships involving `CanonicalWriter` (e.g. with `.writesBlockEntryGoldenBytes()` and `.writesBlockEntryWithEmptyProperties()`) actually correct?**
  _`CanonicalWriter` has 16 INFERRED edges - model-reasoned connections that need verification._
- **What connects `INT`, `LONG`, `POSITION` to the rest of the system?**
  _19 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `CanonicalWriterTest` be split into smaller, more focused modules?**
  _Cohesion score 0.125 - nodes in this community are weakly interconnected._
- **Why does `ManifestEntry` connect `org.junit.jupiter.api.Test` to `HelloTest`, `net.minecraft.network.FriendlyByteBuf`, `ServerSyncCoordinator.java`, `SyncManifest`, `.stagingPath`, `CachePublisher`, `java.nio.file.FileVisitResult`, `ManifestBuilder`, `SyncFilePart`, `ClientSyncBridge.java`, `list`?**
  _High betweenness centrality (0.046) - this node is a cross-community bridge._
- **Are the 21 inferred relationships involving `ManifestEntry` (e.g. with `.acceptsTwoDistinctPaths()` and `.copiesManifestList()`) actually correct?**
  _`ManifestEntry` has 21 INFERRED edges - model-reasoned connections that need verification._
- **Should `HelloTest` be split into smaller, more focused modules?**
  _Cohesion score 0.08056265984654731 - nodes in this community are weakly interconnected._