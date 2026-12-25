# Graph Report - CoWorld  (2026-12-25)

## Corpus Check
- 162 files · ~87,476 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 2477 nodes · 7846 edges · 106 communities (57 shown, 49 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 757 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `40347c5d`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- CanonicalWriterTest
- HelloTest
- coremodel.md
- CoWorldCommon
- CoWorldConfig
- with
- BlockEntityCapture
- steps
- .accepts
- Single implementation list
- Client server bootstrap
- Snapshot adapter
- Core model: live chunk simulation offloading
- CoWorldServer
- net.minecraft.nbt.CompoundTag
- AdapterManifestTest
- AGENTS.md
- pull_request_template.md
- Syncing order
- Initial sync
- org.junit.jupiter.api.Test
- release
- Border-only connection detection
- CanonicalWriter
- Ownership handover
- ScheduledTickCapture
- CacheDeclarationTest
- PingProber
- CoWorld
- net.minecraft.network.FriendlyByteBuf
- net.minecraft.world.entity.LivingEntity
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- BrainCaptureTest
- CanonicalChunkHasherTest
- Delta sync
- testing.md
- ClientSyncBridge
- RngCaptureTest
- .rejects
- Multi-client arbitration
- Player border handover
- Rejoin
- FieldAccessor
- Disconnect
- Server configuration
- Entity handover
- .prepare
- .putInt
- ServerSyncCoordinator.java
- BrainCapture
- .publish
- .field
- .prepare
- org.spongepowered.asm.mixin.Mixin
- OneShotFixture
- .end
- EntityCaptureTest
- ExtraCaptureTest
- CompoundFrame
- .get
- OneShotAccess
- Technical Plan (Architecture)
- ManifestBuilder
- Handshake
- ConnectionSendMixin.java
- CanonicalNbtTest
- Decline
- ExecutionSource
- SessionManager
- ClientSyncReceiver
- .loadOrCreate
- ExtraCapture
- EntityMemoryCapture
- PathCapture
- CoWorldLog
- SyncAdmission
- SyncAllowance
- CachePublisher
- SetEntityLookTargetSometimesMixin.java
- CompositeBehaviorMixin.java
- SyncFilePart
- VillagerBehaviorCapture
- NavigationCapture
- SensingCapture.java
- .take
- .reason
- .capture
- CoWorld Handshake
- java.nio.file.FileVisitResult
- .restoresCompositeChildStateAndShuffledOrder
- .accept
- State
- Alternatives Considered
- CanonicalChunkHasher
- SetClosestHomeAsWalkTargetMixin.java

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 97 edges
2. `ManifestEntry` - 78 edges
3. `BrainCaptureTest` - 69 edges
4. `SyncManifest` - 66 edges
5. `RuntimeArtifact` - 54 edges
6. `RngCaptureTest` - 51 edges
7. `HelloTest` - 51 edges
8. `FieldAccessor` - 46 edges
9. `SyncManifestTest` - 45 edges
10. `Hello` - 43 edges

## Surprising Connections (you probably didn't know these)
- `Exchange` --references--> `CoWorldPackets`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Compatibility and cache validity` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Hello validation and cache handoff` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Packet and component responsibilities` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Server package` --references--> `CoWorldServer`  [INFERRED]
  docs/folder-structure.md → CoWorld/src/main/java/gladiatorsarius/coworld/server/CoWorldServer.java

## Import Cycles
- None detected.

## Communities (106 total, 49 thin omitted)

### Community 1 - "HelloTest"
Cohesion: 0.08
Nodes (3): Hello, HelloTest, Wire

### Community 3 - "CoWorldCommon"
Cohesion: 0.09
Nodes (19): CoWorldClientClient, CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server package (+11 more)

### Community 5 - "with"
Cohesion: 0.07
Nodes (38): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+30 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.16
Nodes (3): BlockEntityCapture, PistonState, BlockEntityCaptureTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 9 - "Single implementation list"
Cohesion: 0.10
Nodes (21): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+13 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Same-process mod environment, Start conditions, TPS guard

### Community 11 - "Snapshot adapter"
Cohesion: 0.06
Nodes (35): Goal, Accessors and mixins, Block entities and pistons, Block entities: canonical data hygiene, Boundary contract, Capture and restore, Encoding and restore, Entities and AI (+27 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - "CoWorldServer"
Cohesion: 0.19
Nodes (3): CoWorldServer, ServerSyncCoordinator, Session

### Community 15 - "AdapterManifestTest"
Cohesion: 0.06
Nodes (8): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, SnapshotAdapter, AdapterManifestTest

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

### Community 20 - "org.junit.jupiter.api.Test"
Cohesion: 0.10
Nodes (3): ProtocolVersionTest, SyncWireTest, SyncAdmissionTest

### Community 21 - "release"
Cohesion: 0.05
Nodes (43): concurrency, cancel-in-progress, group, default, description, type, GH_TOKEN, TAG (+35 more)

### Community 22 - "Border-only connection detection"
Cohesion: 0.22
Nodes (9): Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Dependency-rule requirements, Minimum detector validation cases, Purpose, Redstone, Topology changes and moving machines (+1 more)

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "ScheduledTickCapture"
Cohesion: 0.08
Nodes (4): BlockEventCapture, ScheduledTickCapture, BlockEventCaptureTest, ScheduledTickCaptureTest

### Community 27 - "PingProber"
Cohesion: 0.13
Nodes (4): HandshakeHandler, PingProber, Echo, Pending

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - "net.minecraft.network.FriendlyByteBuf"
Cohesion: 0.11
Nodes (3): CoWorldPackets, CacheDeclaration, 9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)

### Community 33 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 34 - "net.minecraft.world.entity.ai.behavior.BehaviorControl"
Cohesion: 0.14
Nodes (5): AcquirePoiMixin, InsideBrownianWalkMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 40 - "ClientSyncBridge"
Cohesion: 0.18
Nodes (4): ClientNetworkBridge, ClientSyncBridge, ClientSettings, HelloSender

### Community 41 - "RngCaptureTest"
Cohesion: 0.05
Nodes (10): RngCapture, Partition, Partitions, PartitionState, PositionRandom, State, RngCaptureTest, LegacyRandomSource (+2 more)

### Community 42 - ".rejects"
Cohesion: 0.11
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

### Community 51 - ".prepare"
Cohesion: 0.19
Nodes (4): CompositeBehaviorCapture, TimedBehaviorCapture, Slot, Timing

### Community 53 - "ServerSyncCoordinator.java"
Cohesion: 0.07
Nodes (4): CoWorldDefaults, ProtocolVersion, SyncIdentity, CoWorldLog

### Community 55 - ".publish"
Cohesion: 0.21
Nodes (3): SimpleFileVisitor<>, CachePublisherTest, CacheUsageTest

### Community 56 - ".field"
Cohesion: 0.05
Nodes (8): AdapterAccessor, MethodAccessor, Mismatch, GoalCoverage, GoalField, AdapterAccessorTest, Fixture, GoalCoverageTest

### Community 59 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.12
Nodes (10): BabyFollowAdultMixin, GoToClosestVillageMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetHiddenStateMixin, SetWalkTargetFromBlockMemoryMixin, SetWalkTargetFromLookTargetMixin (+2 more)

### Community 64 - "CompoundFrame"
Cohesion: 0.17
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 68 - "OneShotAccess"
Cohesion: 0.15
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 69 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 70 - "ManifestBuilder"
Cohesion: 0.20
Nodes (9): ExecutionRoot, ExecutionSnapshot, ManifestBuilder, ChangedDuringBuildException, SelectedRoots, Setup, Fixtures, ManifestBuilderTest (+1 more)

### Community 71 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 72 - "ConnectionSendMixin.java"
Cohesion: 0.22
Nodes (3): ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 74 - "Decline"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 75 - "ExecutionSource"
Cohesion: 0.16
Nodes (3): ExecutionSource, Stamp, SyncFailure

### Community 82 - "CoWorldLog"
Cohesion: 0.12
Nodes (3): CoWorldLog, CoWorldLog, CoWorldLogTest

### Community 83 - "SyncAdmission"
Cohesion: 0.14
Nodes (7): SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 87 - "CompositeBehaviorMixin.java"
Cohesion: 0.13
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 88 - "SyncFilePart"
Cohesion: 0.08
Nodes (4): SyncPackets, SyncAdmissionResult, SyncFilePart, CacheUsage

### Community 89 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 96 - "CoWorld Handshake"
Cohesion: 0.17
Nodes (12): Additional Resources, CoWorld Handshake, Detailed Implementation Plan, Future Improvements, Goals, Non-Functional Requirements, Non-Goals, Open Questions (+4 more)

### Community 97 - "java.nio.file.FileVisitResult"
Cohesion: 0.19
Nodes (4): SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>, UnsupportedEntryException

### Community 100 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 103 - "Alternatives Considered"
Cohesion: 0.33
Nodes (6): Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered

## Knowledge Gaps
- **14 isolated node(s):** `INT`, `LONG`, `POSITION`, `OPTIONAL_POSITION`, `POSITION_LIST` (+9 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 456 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **49 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Handshake` connect `Handshake` to `coremodel.md`?**
  _High betweenness centrality (0.045) - this node is a cross-community bridge._
- **Are the 16 inferred relationships involving `CanonicalWriter` (e.g. with `.writesBlockEntryGoldenBytes()` and `.writesBlockEntryWithEmptyProperties()`) actually correct?**
  _`CanonicalWriter` has 16 INFERRED edges - model-reasoned connections that need verification._
- **What connects `INT`, `LONG`, `POSITION` to the rest of the system?**
  _14 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `CanonicalWriterTest` be split into smaller, more focused modules?**
  _Cohesion score 0.14814814814814814 - nodes in this community are weakly interconnected._
- **Why does `CacheDeclaration` connect `net.minecraft.network.FriendlyByteBuf` to `HelloTest`, `CacheDeclarationTest`, `ClientSyncBridge`, `.rejects`, `ServerSyncCoordinator.java`, `list`, `Technical Plan (Architecture)`, `Handshake`?**
  _High betweenness centrality (0.043) - this node is a cross-community bridge._
- **Are the 22 inferred relationships involving `ManifestEntry` (e.g. with `.acceptsTwoDistinctPaths()` and `.copiesManifestList()`) actually correct?**
  _`ManifestEntry` has 22 INFERRED edges - model-reasoned connections that need verification._
- **Should `HelloTest` be split into smaller, more focused modules?**
  _Cohesion score 0.08056265984654731 - nodes in this community are weakly interconnected._