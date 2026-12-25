# Graph Report - CoWorld  (2026-12-25)

## Corpus Check
- 160 files · ~86,064 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 2439 nodes · 7663 edges · 99 communities (56 shown, 43 thin omitted)
- Extraction: 91% EXTRACTED · 9% INFERRED · 0% AMBIGUOUS · INFERRED: 722 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `e3fc430a`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- CanonicalWriterTest
- net.minecraft.network.FriendlyByteBuf
- coremodel.md
- CoWorldCommon
- CoWorldConfig
- with
- BlockEntityCapture
- steps
- CoWorldPackets
- Single implementation list
- Client server bootstrap
- Snapshot adapter
- Core model: live chunk simulation offloading
- CoWorldServer
- net.minecraft.nbt.CompoundTag
- org.junit.jupiter.api.Test
- AGENTS.md
- pull_request_template.md
- Syncing order
- Initial sync
- CanonicalNbtTest
- release
- Border-only connection detection
- .put
- Ownership handover
- ScheduledTickCapture.java
- .rejects
- PingProber
- CoWorld
- HelloTest
- net.minecraft.world.entity.LivingEntity
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- .prepare
- CanonicalChunkHasherTest
- Delta sync
- testing.md
- .onManifest
- RngCaptureTest
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- Disconnect
- Server configuration
- Entity handover
- AdapterManifestLoader
- BrainCaptureTest
- .putInt
- ServerSyncCoordinator.java
- BrainCapture
- CachePublisher
- .accept
- GoalCoverage.java
- org.spongepowered.asm.mixin.Mixin
- OneShotFixture
- CanonicalWriter
- EntityCaptureTest
- ExtraCapture
- OneShotAccess
- list
- .addCompound
- .prepare
- SyncFilePart
- Technical Plan (Architecture)
- ManifestBuilder
- SyncWireTest
- ConnectionSendMixin.java
- Decline
- ExecutionSource
- State
- ClientSyncReceiver
- .loadOrCreate
- AdapterAccessorTest
- net.minecraft.nbt.Tag
- PathCapture
- CoWorldLog
- SyncAdmission
- SyncAllowance
- ExtraCaptureTest
- SetEntityLookTargetSometimesMixin.java
- CompositeBehaviorMixin.java
- .visitFile
- VillagerBehaviorCapture
- NavigationCapture
- SensingCapture
- FieldAccessor
- .reason
- .read
- .capturesArmadilloMovementSinkSubclass

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 97 edges
2. `BrainCaptureTest` - 69 edges
3. `ManifestEntry` - 67 edges
4. `SyncManifest` - 59 edges
5. `RngCaptureTest` - 51 edges
6. `HelloTest` - 51 edges
7. `FieldAccessor` - 46 edges
8. `RuntimeArtifact` - 45 edges
9. `Hello` - 43 edges
10. `State` - 41 edges

## Surprising Connections (you probably didn't know these)
- `Compatibility and cache validity` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Hello validation and cache handoff` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Packet and component responsibilities` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Server package` --references--> `CoWorldServer`  [INFERRED]
  docs/folder-structure.md → CoWorld/src/main/java/gladiatorsarius/coworld/server/CoWorldServer.java

## Import Cycles
- None detected.

## Communities (99 total, 43 thin omitted)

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

### Community 8 - "CoWorldPackets"
Cohesion: 0.06
Nodes (10): CoWorldPackets, CoWorldPacketsValidationTest, Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines (+2 more)

### Community 9 - "Single implementation list"
Cohesion: 0.05
Nodes (40): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+32 more)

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

### Community 15 - "org.junit.jupiter.api.Test"
Cohesion: 0.10
Nodes (3): AdapterManifestTest, ProtocolVersionTest, TokenBucketTest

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

### Community 25 - "ScheduledTickCapture.java"
Cohesion: 0.08
Nodes (4): BlockEventCapture, ScheduledTickCapture, BlockEventCaptureTest, ScheduledTickCaptureTest

### Community 26 - ".rejects"
Cohesion: 0.11
Nodes (4): CacheDeclaration, ManifestEntry, CacheDeclarationTest, ManifestEntryTest

### Community 27 - "PingProber"
Cohesion: 0.08
Nodes (5): HandshakeHandler, PingProber, Echo, Pending, SessionManager

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - "HelloTest"
Cohesion: 0.14
Nodes (3): Hello, Check, HelloTest

### Community 33 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.30
Nodes (3): VisibilityMemoryAccess, SetHiddenStateMixin, VisibilityMemoryMixin

### Community 34 - "net.minecraft.world.entity.ai.behavior.BehaviorControl"
Cohesion: 0.15
Nodes (5): AcquirePoiMixin, SetClosestHomeAsWalkTargetMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 35 - ".prepare"
Cohesion: 0.20
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 40 - ".onManifest"
Cohesion: 0.22
Nodes (4): ClientNetworkBridge, ClientSyncBridge, ClientSettings, HelloSender

### Community 41 - "RngCaptureTest"
Cohesion: 0.05
Nodes (10): RngCapture, Partition, Partitions, PartitionState, PositionRandom, State, RngCaptureTest, LegacyRandomSource (+2 more)

### Community 42 - "SyncManifest"
Cohesion: 0.12
Nodes (4): SyncPackets, RuntimeArtifact, SyncManifest, SyncManifestTest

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

### Community 50 - "AdapterManifestLoader"
Cohesion: 0.13
Nodes (7): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, SnapshotAdapter

### Community 51 - "BrainCaptureTest"
Cohesion: 0.14
Nodes (4): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, TestBrain

### Community 57 - "GoalCoverage.java"
Cohesion: 0.05
Nodes (3): GoalCoverage, GoalField, GoalCoverageTest

### Community 59 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.12
Nodes (10): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetWalkTargetFromBlockMemoryMixin, SetWalkTargetFromLookTargetMixin (+2 more)

### Community 64 - "OneShotAccess"
Cohesion: 0.13
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 66 - ".addCompound"
Cohesion: 0.21
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 69 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 70 - "ManifestBuilder"
Cohesion: 0.19
Nodes (9): ExecutionRoot, ExecutionSnapshot, ManifestBuilder, ChangedDuringBuildException, SelectedRoots, Setup, Fixtures, ManifestBuilderTest (+1 more)

### Community 72 - "ConnectionSendMixin.java"
Cohesion: 0.26
Nodes (3): ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 74 - "Decline"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 75 - "ExecutionSource"
Cohesion: 0.15
Nodes (3): ExecutionSource, Stamp, SyncFailure

### Community 76 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 78 - ".loadOrCreate"
Cohesion: 0.19
Nodes (3): IdentityStore, SyncIdentity, IdentityStoreTest

### Community 79 - "AdapterAccessorTest"
Cohesion: 0.13
Nodes (4): MethodAccessor, Mismatch, AdapterAccessorTest, Fixture

### Community 82 - "CoWorldLog"
Cohesion: 0.12
Nodes (4): CoWorldLog, CoWorldLog, CoWorldLog, CoWorldLogTest

### Community 83 - "SyncAdmission"
Cohesion: 0.12
Nodes (8): SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING, TokenBucket

### Community 87 - "CompositeBehaviorMixin.java"
Cohesion: 0.13
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 88 - ".visitFile"
Cohesion: 0.24
Nodes (4): SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>, UnsupportedEntryException

### Community 89 - "VillagerBehaviorCapture"
Cohesion: 0.15
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 92 - "FieldAccessor"
Cohesion: 0.13
Nodes (4): AdapterAccessor, FieldAccessor, MovementBehaviorCapture, Timing

## Knowledge Gaps
- **14 isolated node(s):** `INT`, `LONG`, `POSITION`, `OPTIONAL_POSITION`, `POSITION_LIST` (+9 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 456 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **43 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Handshake` connect `CoWorldPackets` to `coremodel.md`?**
  _High betweenness centrality (0.060) - this node is a cross-community bridge._
- **Are the 16 inferred relationships involving `CanonicalWriter` (e.g. with `.writesBlockEntryGoldenBytes()` and `.writesBlockEntryWithEmptyProperties()`) actually correct?**
  _`CanonicalWriter` has 16 INFERRED edges - model-reasoned connections that need verification._
- **What connects `INT`, `LONG`, `POSITION` to the rest of the system?**
  _14 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `CanonicalWriterTest` be split into smaller, more focused modules?**
  _Cohesion score 0.1354679802955665 - nodes in this community are weakly interconnected._
- **Why does `CacheDeclaration` connect `.rejects` to `net.minecraft.network.FriendlyByteBuf`, `CoWorldPackets`, `Single implementation list`, `HelloTest`, `.onManifest`, `TimedBehaviorCapture.java`, `ServerSyncCoordinator.java`, `Technical Plan (Architecture)`?**
  _High betweenness centrality (0.049) - this node is a cross-community bridge._
- **Are the 22 inferred relationships involving `ManifestEntry` (e.g. with `.acceptsTwoDistinctPaths()` and `.copiesManifestList()`) actually correct?**
  _`ManifestEntry` has 22 INFERRED edges - model-reasoned connections that need verification._
- **Should `net.minecraft.network.FriendlyByteBuf` be split into smaller, more focused modules?**
  _Cohesion score 0.0852994555353902 - nodes in this community are weakly interconnected._