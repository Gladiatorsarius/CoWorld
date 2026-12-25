# Graph Report - CoWorld  (2026-12-25)

## Corpus Check
- 174 files · ~99,462 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 2776 nodes · 8892 edges · 126 communities (74 shown, 52 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 915 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `87afc0be`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- CanonicalWriterTest
- .decode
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
- ServerSyncCoordinator.java
- HelloTest
- AGENTS.md
- pull_request_template.md
- Syncing order
- Initial sync
- net.minecraft.world.entity.Entity
- dry_run
- Border-only connection detection
- .put
- Ownership handover
- SensingCapture
- org.junit.jupiter.api.Test
- PingProber
- CoWorld
- BrainCaptureTest
- net.minecraft.world.entity.LivingEntity
- org.spongepowered.asm.mixin.injection.Inject
- CompositeBehaviorMixin.java
- release_app.py
- CanonicalChunkHasherTest
- Delta sync
- testing.md
- .revisionId
- RngCaptureTest
- .rejects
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
- CachePublisher
- .captureSelector
- .prepare
- BrainCapture.java
- org.spongepowered.asm.mixin.Mixin
- OneShotFixture
- ExtraCapture
- EntityCaptureTest
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- org.apache.commons.lang3.mutable.MutableInt
- CompoundFrame
- .field
- ClientSyncBridge
- .loadOrCreate
- path
- .roots
- ScheduledTickCapture
- ConnectionSendMixin.java
- with
- Decline
- SyncWireTest
- CoWorldServer
- ClientSyncReceiver
- TokenBucketTest
- .accept
- .configuringEitherModuleSetsTheSharedDebugSwitch
- BlockCapture.java
- SyncAllowance
- net.minecraft.world.entity.ai.Brain
- ManifestBuilder
- PiglinAiMixin.java
- SyncFilePart
- VillagerBehaviorCapture
- NavigationCapture
- CanonicalNbtTest
- release.yml
- .read
- env
- CoWorld Handshake
- CoWorldPacketsValidationTest
- check
- .set
- CoWorld release App rollout
- OneShotAccess
- land
- assertequals
- plan
- stage
- SyncSendLedger
- .capturesArmadilloMovementSinkSubclass
- Publication
- GoalCoverage
- Technical Plan (Architecture)
- CoWorldLog
- .selectorMismatch
- Handshake
- CoWorldLog
- Goal
- Alternatives Considered
- `random` compound
- `extra.block_events`
- Hosted release App pilot proposal, not started
- SyncIdentity
- Root field mapping

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 97 edges
2. `ManifestEntry` - 83 edges
3. `SyncManifest` - 83 edges
4. `BrainCaptureTest` - 69 edges
5. `RuntimeArtifact` - 59 edges
6. `RngCaptureTest` - 51 edges
7. `HelloTest` - 51 edges
8. `SyncFilePart` - 49 edges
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

## Communities (126 total, 52 thin omitted)

### Community 3 - "CoWorldCommon"
Cohesion: 0.09
Nodes (19): CoWorldClientClient, CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server package (+11 more)

### Community 4 - "SyncAdmission"
Cohesion: 0.08
Nodes (10): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+2 more)

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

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
Cohesion: 0.12
Nodes (16): Block entities and pistons, `extra` chunk metadata, Fail-closed rules, Identity and versioning, Labels used in this document, Manifest structure, Mapping principles, Neighbor updates (+8 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 14 - "ServerSyncCoordinator.java"
Cohesion: 0.09
Nodes (5): ClientSettings, HelloSender, CoWorldDefaults, ProtocolVersion, CoWorldLog

### Community 15 - "HelloTest"
Cohesion: 0.14
Nodes (3): Hello, Check, HelloTest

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

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Border-only connection detection"
Cohesion: 0.22
Nodes (9): Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Dependency-rule requirements, Minimum detector validation cases, Purpose, Redstone, Topology changes and moving machines (+1 more)

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 26 - "org.junit.jupiter.api.Test"
Cohesion: 0.11
Nodes (4): ManifestEntry, CacheDeclarationTest, ManifestEntryTest, ProtocolVersionTest

### Community 27 - "PingProber"
Cohesion: 0.07
Nodes (11): CoWorldConfig, HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber (+3 more)

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - "BrainCaptureTest"
Cohesion: 0.14
Nodes (4): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, TestBrain

### Community 33 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.24
Nodes (3): VisibilityMemoryAccess, SetEntityLookTargetSometimesMixin, VisibilityMemoryMixin

### Community 34 - "org.spongepowered.asm.mixin.injection.Inject"
Cohesion: 0.15
Nodes (4): AcquirePoiMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 35 - "CompositeBehaviorMixin.java"
Cohesion: 0.12
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 40 - ".revisionId"
Cohesion: 0.18
Nodes (5): SyncAttempt, Guard, Transport, WriteQueue, SyncAttemptTest

### Community 41 - "RngCaptureTest"
Cohesion: 0.06
Nodes (10): RngCapture, Partition, Partitions, PartitionState, PositionRandom, State, RngCaptureTest, LegacyRandomSource (+2 more)

### Community 42 - ".rejects"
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

### Community 53 - ".reason"
Cohesion: 0.10
Nodes (4): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest, SyncAdmissionTest

### Community 55 - "CachePublisher"
Cohesion: 0.12
Nodes (4): CachePublisher, SimpleFileVisitor<>, CachePublisherTest, CacheUsageTest

### Community 59 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.12
Nodes (10): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetWalkTargetFromBlockMemoryMixin, SetWalkTargetFromLookTargetMixin (+2 more)

### Community 61 - "ExtraCapture"
Cohesion: 0.12
Nodes (3): ExtraCapture, ExtraCaptureTest, HolderOwner<>

### Community 63 - "net.minecraft.world.entity.ai.behavior.BehaviorControl"
Cohesion: 0.21
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

### Community 64 - "org.apache.commons.lang3.mutable.MutableInt"
Cohesion: 0.18
Nodes (3): DoorInteraction, InteractWithDoorMixin, SetHiddenStateMixin

### Community 65 - "CompoundFrame"
Cohesion: 0.24
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 66 - ".field"
Cohesion: 0.12
Nodes (3): AdapterAccessor, Mismatch, Timing

### Community 69 - "path"
Cohesion: 0.09
Nodes (4): SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>

### Community 70 - ".roots"
Cohesion: 0.15
Nodes (8): ExecutionRoot, ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture, ServerSyncCoordinatorTest

### Community 71 - "ScheduledTickCapture"
Cohesion: 0.08
Nodes (4): BlockEventCapture, ScheduledTickCapture, BlockEventCaptureTest, ScheduledTickCaptureTest

### Community 72 - "ConnectionSendMixin.java"
Cohesion: 0.26
Nodes (3): ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "Decline"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 86 - "ManifestBuilder"
Cohesion: 0.14
Nodes (7): ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher, Stamp, UnsupportedEntryException

### Community 88 - "SyncFilePart"
Cohesion: 0.11
Nodes (4): SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart

### Community 89 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 94 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 95 - "CoWorld Handshake"
Cohesion: 0.17
Nodes (12): Additional Resources, CoWorld Handshake, Detailed Implementation Plan, Future Improvements, Goals, Non-Functional Requirements, Non-Goals, Open Questions (+4 more)

### Community 97 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 98 - ".set"
Cohesion: 0.16
Nodes (3): MethodAccessor, AdapterAccessorTest, Fixture

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "OneShotAccess"
Cohesion: 0.22
Nodes (3): OneShotAccess, OneShotStateMixin, SetClosestHomeAsWalkTargetMixin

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

### Community 110 - "Publication"
Cohesion: 0.50
Nodes (4): Publication, ACTIVE, COMMITTING, RETIRED

### Community 112 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 116 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 119 - "Goal"
Cohesion: 0.29
Nodes (6): Goal, Accessors and mixins, Entities and AI, Goal-class coverage, Persisted vs transient, V1 mob coverage

### Community 120 - "Alternatives Considered"
Cohesion: 0.33
Nodes (6): Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered

### Community 121 - "`random` compound"
Cohesion: 0.40
Nodes (5): Capture and restore, Exact encoding, Partition model, `random` compound, Tests

### Community 122 - "`extra.block_events`"
Cohesion: 0.50
Nodes (4): Boundary contract, Encoding and restore, `extra.block_events`, Verified native shape

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - "Root field mapping"
Cohesion: 0.67
Nodes (3): Block entities: canonical data hygiene, Root field mapping, Scheduled ticks

## Knowledge Gaps
- **19 isolated node(s):** `INT`, `LONG`, `POSITION`, `OPTIONAL_POSITION`, `POSITION_LIST` (+14 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 513 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **52 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Handshake` connect `Handshake` to `coremodel.md`?**
  _High betweenness centrality (0.083) - this node is a cross-community bridge._
- **Are the 16 inferred relationships involving `CanonicalWriter` (e.g. with `.writesBlockEntryGoldenBytes()` and `.writesBlockEntryWithEmptyProperties()`) actually correct?**
  _`CanonicalWriter` has 16 INFERRED edges - model-reasoned connections that need verification._
- **What connects `INT`, `LONG`, `POSITION` to the rest of the system?**
  _19 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `CanonicalWriterTest` be split into smaller, more focused modules?**
  _Cohesion score 0.12121212121212122 - nodes in this community are weakly interconnected._
- **Why does `CacheDeclaration` connect `net.minecraft.network.FriendlyByteBuf` to `Single implementation list`, `ServerSyncCoordinator.java`, `HelloTest`, `org.junit.jupiter.api.Test`, `Technical Plan (Architecture)`, `list`, `Handshake`?**
  _High betweenness centrality (0.069) - this node is a cross-community bridge._
- **Are the 21 inferred relationships involving `ManifestEntry` (e.g. with `.acceptsTwoDistinctPaths()` and `.copiesManifestList()`) actually correct?**
  _`ManifestEntry` has 21 INFERRED edges - model-reasoned connections that need verification._
- **Should `.decode` be split into smaller, more focused modules?**
  _Cohesion score 0.10465116279069768 - nodes in this community are weakly interconnected._