# Graph Report - CoWorld  (2026-12-25)

## Corpus Check
- 180 files · ~101,667 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 2842 nodes · 9143 edges · 116 communities (73 shown, 43 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 952 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `e127cc1e`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- org.junit.jupiter.api.Test
- CachePublisher
- coremodel.md
- CoWorldCommon
- SyncAdmission
- with
- BlockEntityCapture
- steps
- net.minecraft.network.FriendlyByteBuf
- Single implementation list
- Client server bootstrap
- Snapshot adapter
- Core model: live chunk simulation offloading
- ServerSyncCoordinator
- ExtraCapture
- HelloTest
- AGENTS.md
- pull_request_template.md
- Syncing order
- Initial sync
- net.minecraft.world.entity.Entity
- dry_run
- Border-only connection detection
- CanonicalWriter
- Ownership handover
- .revisionId
- .rejects
- PingProber
- CoWorld
- BrainCaptureTest
- net.minecraft.world.entity.LivingEntity
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- CompositeBehaviorMixin.java
- release_app.py
- CanonicalChunkHasher
- Delta sync
- testing.md
- net.minecraft.nbt.CompoundTag
- RngCaptureTest
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- SyncFilePart
- Disconnect
- Server configuration
- Entity handover
- .end
- AdapterManifestTest
- .reason
- BrainCapture
- ClientSyncBridge
- .captureSelector
- .prepare
- BrainCapture.java
- org.spongepowered.asm.mixin.Mixin
- OneShotFixture
- ExtraCaptureTest
- .select
- .prepare
- CompoundFrame
- HandshakeHandler
- Technical Plan (Architecture)
- BlockEventCapture
- Handshake
- .roots
- ScheduledTickCapture
- .capture
- with
- Accept
- CoWorldServer
- ClientSyncReceiver
- TokenBucketTest
- State
- ListenerLifecycleTest
- PathCapture
- BlockCapture.java
- SyncAllowance
- .get
- ManifestBuilder
- PiglinAiMixin.java
- NavigationCapture
- VillagerBehaviorCapture
- SensingCapture
- CanonicalNbtTest
- release.yml
- ServerSyncCoordinator.java
- env
- CoWorld Handshake
- CoWorldPacketsValidationTest
- check
- .field
- CoWorld release App rollout
- OneShotAccess
- land
- CoWorldConfig
- plan
- stage
- SyncSendLedger
- SyncWireTest
- Bugs
- Alternatives Considered
- Publication
- Hosted release App pilot proposal, not started
- list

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
- `Hello validation and cache handoff` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Packet and component responsibilities` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Server package` --references--> `CoWorldServer`  [INFERRED]
  docs/folder-structure.md → CoWorld/src/main/java/gladiatorsarius/coworld/server/CoWorldServer.java

## Import Cycles
- None detected.

## Communities (116 total, 43 thin omitted)

### Community 1 - "CachePublisher"
Cohesion: 0.12
Nodes (4): CachePublisher, SimpleFileVisitor<>, CachePublisherTest, CacheUsageTest

### Community 3 - "CoWorldCommon"
Cohesion: 0.11
Nodes (15): CoWorldClientClient, CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server package (+7 more)

### Community 4 - "SyncAdmission"
Cohesion: 0.09
Nodes (10): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+2 more)

### Community 5 - "with"
Cohesion: 0.06
Nodes (48): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+40 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.08
Nodes (6): BlockEntityCapture, PistonState, IdentityStore, SyncIdentity, BlockEntityCaptureTest, IdentityStoreTest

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
Nodes (34): Goal, Accessors and mixins, Block entities and pistons, Block entities: canonical data hygiene, Boundary contract, Capture and restore, Encoding and restore, Entities and AI (+26 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - "ServerSyncCoordinator"
Cohesion: 0.18
Nodes (3): ServerSyncCoordinator, Session, ServerSyncCoordinatorTest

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

### Community 19 - "Initial sync"
Cohesion: 0.20
Nodes (10): Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync, Mod-state policy, Mods, config, runtime and world scope, Order, Purpose (+2 more)

### Community 20 - "net.minecraft.world.entity.Entity"
Cohesion: 0.17
Nodes (4): EntityMemoryCapture, Binding, VisibilityMemoryCapture, VisibilityMemoryCaptureTest

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Border-only connection detection"
Cohesion: 0.22
Nodes (9): Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Dependency-rule requirements, Minimum detector validation cases, Purpose, Redstone, Topology changes and moving machines (+1 more)

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - ".revisionId"
Cohesion: 0.17
Nodes (5): SyncAttempt, Guard, Transport, WriteQueue, SyncAttemptTest

### Community 26 - ".rejects"
Cohesion: 0.09
Nodes (6): CacheDeclaration, ManifestEntry, CacheDeclarationTest, Check, ManifestEntryTest, 9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)

### Community 27 - "PingProber"
Cohesion: 0.22
Nodes (3): PingProber, Echo, Pending

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 33 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.20
Nodes (3): VisibilityMemoryAccess, SetEntityLookTargetSometimesMixin, VisibilityMemoryMixin

### Community 34 - "net.minecraft.world.entity.ai.behavior.BehaviorControl"
Cohesion: 0.12
Nodes (6): AcquirePoiMixin, SetClosestHomeAsWalkTargetMixin, SetHiddenStateMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 35 - "CompositeBehaviorMixin.java"
Cohesion: 0.12
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 40 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.09
Nodes (4): EntityCapture, CreeperSwelling, Overlay, EntityCaptureTest

### Community 41 - "RngCaptureTest"
Cohesion: 0.05
Nodes (10): RngCapture, Partition, Partitions, PartitionState, PositionRandom, State, RngCaptureTest, LegacyRandomSource (+2 more)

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

### Community 46 - "SyncFilePart"
Cohesion: 0.08
Nodes (4): SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart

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

### Community 55 - "ClientSyncBridge"
Cohesion: 0.12
Nodes (6): ClientNetworkBridge, ClientSyncBridge, Play, HelloSender, ClientSyncBridgeTest, Link

### Community 56 - ".captureSelector"
Cohesion: 0.11
Nodes (3): GoalCoverage, GoalField, GoalCoverageTest

### Community 59 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.08
Nodes (14): ObserveClientBridge, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetWalkTargetFromBlockMemoryMixin (+6 more)

### Community 63 - ".prepare"
Cohesion: 0.18
Nodes (4): CompositeBehaviorCapture, TimedBehaviorCapture, Slot, Timing

### Community 64 - "CompoundFrame"
Cohesion: 0.21
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 66 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 69 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 70 - ".roots"
Cohesion: 0.22
Nodes (4): Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 72 - ".capture"
Cohesion: 0.14
Nodes (4): Prepared, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "Accept"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 76 - "CoWorldServer"
Cohesion: 0.30
Nodes (5): CoWorldServer, Debug, Logging messages, Normal, Warnings and errors (always shown)

### Community 79 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 80 - "ListenerLifecycleTest"
Cohesion: 0.29
Nodes (4): ListenerLifecycleTest, HelloReply, Observation, State

### Community 86 - "ManifestBuilder"
Cohesion: 0.13
Nodes (10): ExecutionRoot, ExecutionSnapshot, ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher, Stamp (+2 more)

### Community 89 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "ServerSyncCoordinator.java"
Cohesion: 0.05
Nodes (8): ClientSettings, CoWorldLog, CoWorldDefaults, CoWorldLog, ProtocolVersion, CoWorldLog, CoWorldLogTest, Verified native shape

### Community 94 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 95 - "CoWorld Handshake"
Cohesion: 0.17
Nodes (12): Additional Resources, CoWorld Handshake, Detailed Implementation Plan, Future Improvements, Goals, Non-Functional Requirements, Non-Goals, Open Questions (+4 more)

### Community 97 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 98 - ".field"
Cohesion: 0.08
Nodes (5): AdapterAccessor, MethodAccessor, Mismatch, AdapterAccessorTest, Fixture

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "OneShotAccess"
Cohesion: 0.14
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 103 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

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
Cohesion: 0.50
Nodes (3): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields

### Community 111 - "Alternatives Considered"
Cohesion: 0.33
Nodes (6): Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered

### Community 113 - "Publication"
Cohesion: 0.50
Nodes (4): Publication, ACTIVE, COMMITTING, RETIRED

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 124 - "list"
Cohesion: 0.09
Nodes (4): SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>

## Knowledge Gaps
- **19 isolated node(s):** `INT`, `LONG`, `POSITION`, `OPTIONAL_POSITION`, `POSITION_LIST` (+14 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 529 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **43 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Handshake` connect `Handshake` to `coremodel.md`?**
  _High betweenness centrality (0.050) - this node is a cross-community bridge._
- **Are the 16 inferred relationships involving `CanonicalWriter` (e.g. with `.writesBlockEntryGoldenBytes()` and `.writesBlockEntryWithEmptyProperties()`) actually correct?**
  _`CanonicalWriter` has 16 INFERRED edges - model-reasoned connections that need verification._
- **What connects `INT`, `LONG`, `POSITION` to the rest of the system?**
  _19 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `CachePublisher` be split into smaller, more focused modules?**
  _Cohesion score 0.1191772534785239 - nodes in this community are weakly interconnected._
- **Why does `CacheDeclaration` connect `.rejects` to `net.minecraft.network.FriendlyByteBuf`, `HelloTest`, `ClientSyncBridge`, `Technical Plan (Architecture)`, `Handshake`, `ServerSyncCoordinator.java`, `list`?**
  _High betweenness centrality (0.047) - this node is a cross-community bridge._
- **Are the 21 inferred relationships involving `ManifestEntry` (e.g. with `.acceptsTwoDistinctPaths()` and `.copiesManifestList()`) actually correct?**
  _`ManifestEntry` has 21 INFERRED edges - model-reasoned connections that need verification._
- **Should `CoWorldCommon` be split into smaller, more focused modules?**
  _Cohesion score 0.10526315789473684 - nodes in this community are weakly interconnected._