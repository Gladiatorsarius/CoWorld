# Graph Report - CoWorld  (2026-12-25)

## Corpus Check
- 161 files · ~86,821 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 2457 nodes · 7755 edges · 105 communities (62 shown, 43 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 741 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `37434e8d`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- org.junit.jupiter.api.Test
- HelloTest
- coremodel.md
- CoWorldCommon
- CoWorldConfig
- with
- BlockEntityCapture
- steps
- CoWorldPacketsValidationTest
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
- CanonicalNbtTest
- release
- Border-only connection detection
- CanonicalWriter
- Ownership handover
- ScheduledTickCapture
- .rejects
- PingProber
- CoWorld
- net.minecraft.network.FriendlyByteBuf
- net.minecraft.world.entity.LivingEntity
- AcquirePoiMixin.java
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- CanonicalChunkHasherTest
- Delta sync
- testing.md
- ClientSyncBridge
- RngCaptureTest
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- Disconnect
- Server configuration
- Entity handover
- BrainCaptureTest
- .writeEntry
- CoWorldServer.java
- BrainCapture
- CachePublisher
- .field
- .captureSelector
- org.spongepowered.asm.mixin.Mixin
- OneShotFixture
- .end
- EntityCaptureTest
- ExtraCapture
- OneShotAccess
- .addCompound
- .prepare
- org.apache.commons.lang3.mutable.MutableInt
- Technical Plan (Architecture)
- ManifestBuilder
- SyncWireTest
- at
- .field
- Decline
- ExecutionSource
- HandshakeHandler
- ClientSyncReceiver
- .loadOrCreate
- AdapterAccessorTest
- net.minecraft.nbt.Tag
- PathCapture
- CoWorldLog
- SyncAdmission
- SyncAllowance
- GoalCoverage
- PiglinAiMixin.java
- TriggerGateMixin.java
- java.nio.file.FileVisitResult
- VillagerBehaviorCapture
- NavigationCapture
- SensingCapture
- FieldAccessor
- .reason
- .read
- ServerSyncCoordinator.java
- CoWorld Handshake
- .selectorMismatch
- MovementBehaviorCapture
- Handshake
- Alternatives Considered
- CanonicalChunkHasher

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 97 edges
2. `ManifestEntry` - 70 edges
3. `BrainCaptureTest` - 69 edges
4. `SyncManifest` - 61 edges
5. `RngCaptureTest` - 51 edges
6. `HelloTest` - 51 edges
7. `RuntimeArtifact` - 48 edges
8. `FieldAccessor` - 46 edges
9. `Hello` - 43 edges
10. `State` - 41 edges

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

## Communities (105 total, 43 thin omitted)

### Community 0 - "org.junit.jupiter.api.Test"
Cohesion: 0.08
Nodes (4): CanonicalWriterTest, ProtocolVersionTest, SyncAdmissionTest, TokenBucketTest

### Community 1 - "HelloTest"
Cohesion: 0.08
Nodes (3): Hello, HelloTest, Wire

### Community 3 - "CoWorldCommon"
Cohesion: 0.08
Nodes (19): CoWorldClientClient, CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server package (+11 more)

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

### Community 26 - ".rejects"
Cohesion: 0.10
Nodes (4): ManifestEntry, CacheDeclarationTest, Check, ManifestEntryTest

### Community 27 - "PingProber"
Cohesion: 0.18
Nodes (3): PingProber, Echo, Pending

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 33 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.20
Nodes (3): VisibilityMemoryAccess, SetEntityLookTargetSometimesMixin, VisibilityMemoryMixin

### Community 34 - "AcquirePoiMixin.java"
Cohesion: 0.16
Nodes (4): AcquirePoiMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 35 - "net.minecraft.world.entity.ai.behavior.BehaviorControl"
Cohesion: 0.21
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 40 - "ClientSyncBridge"
Cohesion: 0.19
Nodes (3): ClientNetworkBridge, ClientSyncBridge, HelloSender

### Community 41 - "RngCaptureTest"
Cohesion: 0.05
Nodes (10): RngCapture, Partition, Partitions, PartitionState, PositionRandom, State, RngCaptureTest, LegacyRandomSource (+2 more)

### Community 42 - "SyncManifest"
Cohesion: 0.13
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

### Community 51 - "BrainCaptureTest"
Cohesion: 0.14
Nodes (4): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, TestBrain

### Community 53 - "CoWorldServer.java"
Cohesion: 0.11
Nodes (3): ClientSettings, CoWorldDefaults, ProtocolVersion

### Community 55 - "CachePublisher"
Cohesion: 0.16
Nodes (3): CachePublisher, SimpleFileVisitor<>, CachePublisherTest

### Community 59 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.11
Nodes (11): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetWalkTargetFromBlockMemoryMixin, SetWalkTargetFromLookTargetMixin (+3 more)

### Community 63 - "ExtraCapture"
Cohesion: 0.11
Nodes (3): ExtraCapture, ExtraCaptureTest, HolderOwner<>

### Community 64 - "OneShotAccess"
Cohesion: 0.21
Nodes (3): OneShotAccess, OneShotStateMixin, SetClosestHomeAsWalkTargetMixin

### Community 66 - ".addCompound"
Cohesion: 0.15
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 68 - "org.apache.commons.lang3.mutable.MutableInt"
Cohesion: 0.18
Nodes (3): DoorInteraction, InteractWithDoorMixin, SetHiddenStateMixin

### Community 69 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 70 - "ManifestBuilder"
Cohesion: 0.20
Nodes (9): ExecutionRoot, ExecutionSnapshot, ManifestBuilder, ChangedDuringBuildException, SelectedRoots, Setup, Fixtures, ManifestBuilderTest (+1 more)

### Community 72 - "at"
Cohesion: 0.14
Nodes (4): CompositeBehaviorAccess, CompositeBehaviorMixin, ConnectionSendMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 74 - "Decline"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 75 - "ExecutionSource"
Cohesion: 0.16
Nodes (3): ExecutionSource, Stamp, SyncFailure

### Community 76 - "HandshakeHandler"
Cohesion: 0.12
Nodes (7): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, SessionManager

### Community 78 - ".loadOrCreate"
Cohesion: 0.19
Nodes (3): IdentityStore, SyncIdentity, IdentityStoreTest

### Community 79 - "AdapterAccessorTest"
Cohesion: 0.18
Nodes (3): MethodAccessor, AdapterAccessorTest, Fixture

### Community 80 - "net.minecraft.nbt.Tag"
Cohesion: 0.21
Nodes (3): LiveMemories, EntityMemoryCapture, Binding

### Community 82 - "CoWorldLog"
Cohesion: 0.12
Nodes (4): CoWorldLog, CoWorldLog, CoWorldLog, CoWorldLogTest

### Community 83 - "SyncAdmission"
Cohesion: 0.12
Nodes (8): SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING, TokenBucket

### Community 88 - "java.nio.file.FileVisitResult"
Cohesion: 0.21
Nodes (4): SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>, UnsupportedEntryException

### Community 89 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (8): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST

### Community 92 - "FieldAccessor"
Cohesion: 0.21
Nodes (3): FieldAccessor, Timing, Member

### Community 95 - "ServerSyncCoordinator.java"
Cohesion: 0.08
Nodes (4): SyncPackets, SyncAdmissionResult, SyncFilePart, CacheUsage

### Community 96 - "CoWorld Handshake"
Cohesion: 0.17
Nodes (12): Additional Resources, CoWorld Handshake, Detailed Implementation Plan, Future Improvements, Goals, Non-Functional Requirements, Non-Goals, Open Questions (+4 more)

### Community 99 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 103 - "Alternatives Considered"
Cohesion: 0.33
Nodes (6): Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered

## Knowledge Gaps
- **14 isolated node(s):** `INT`, `LONG`, `POSITION`, `OPTIONAL_POSITION`, `POSITION_LIST` (+9 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 457 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **43 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Handshake` connect `Handshake` to `coremodel.md`?**
  _High betweenness centrality (0.051) - this node is a cross-community bridge._
- **Are the 16 inferred relationships involving `CanonicalWriter` (e.g. with `.writesBlockEntryGoldenBytes()` and `.writesBlockEntryWithEmptyProperties()`) actually correct?**
  _`CanonicalWriter` has 16 INFERRED edges - model-reasoned connections that need verification._
- **What connects `INT`, `LONG`, `POSITION` to the rest of the system?**
  _14 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `org.junit.jupiter.api.Test` be split into smaller, more focused modules?**
  _Cohesion score 0.08357685563997662 - nodes in this community are weakly interconnected._
- **Why does `CacheDeclaration` connect `net.minecraft.network.FriendlyByteBuf` to `HelloTest`, `Single implementation list`, `.rejects`, `ClientSyncBridge`, `CoWorldServer.java`, `list`, `Technical Plan (Architecture)`, `Handshake`?**
  _High betweenness centrality (0.048) - this node is a cross-community bridge._
- **Are the 22 inferred relationships involving `ManifestEntry` (e.g. with `.acceptsTwoDistinctPaths()` and `.copiesManifestList()`) actually correct?**
  _`ManifestEntry` has 22 INFERRED edges - model-reasoned connections that need verification._
- **Should `HelloTest` be split into smaller, more focused modules?**
  _Cohesion score 0.07686453576864535 - nodes in this community are weakly interconnected._