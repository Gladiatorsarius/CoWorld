# Graph Report - CoWorld  (2026-12-26)

## Corpus Check
- 257 files · ~149,172 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 4064 nodes · 13913 edges · 175 communities (93 shown, 82 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 1382 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `8ce16d86`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- org.junit.jupiter.api.Test
- TransferUnit
- coremodel.md
- CoWorldServer
- with
- with
- BlockEntityCapture
- steps
- net.minecraft.nbt.CompoundTag
- Single implementation list
- Client server bootstrap
- ChunkDeltaReceiverTest.java
- Core model: live chunk simulation offloading
- .loadOrCreate
- OwnershipLedgerTest
- HelloTest
- AGENTS.md
- pull_request_template.md
- Syncing order
- .prepare
- ServerSyncCoordinator.java
- dry_run
- Border-only connection detection
- ClaimArbiterTest
- Ownership handover
- BrainCaptureTest
- BorderBandIndex
- PingProber
- CoWorld
- net.minecraft.network.FriendlyByteBuf
- net.minecraft.world.entity.LivingEntity
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- SyncAttemptTest
- release_app.py
- AdapterManifestTest
- Delta sync
- testing.md
- net.minecraft.nbt.Tag
- ResidentChunkSourceDriver
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- SnapshotEntityGraphTest
- Disconnect
- Server configuration
- Entity handover
- .revisionId
- SyncFilePart
- .reason
- BrainCapture
- ExtraCapture
- Scope
- VillagerBehaviorCapture
- SyncAttempt
- org.spongepowered.asm.mixin.Mixin
- OneShotFixture
- CanonicalNbtTest
- CompositeBehaviorMixin.java
- InputWatermark
- net.minecraft.world.entity.Entity
- GoalCoverage
- State
- .captureSelector
- RngCaptureTest
- .rejects
- .roots
- .prepare
- Partitions
- with
- Decline
- ServerSyncCoordinator
- SyncAdmission
- ClientSyncReceiver
- CoWorldLog
- .captureAtTickTail
- NavigationCapture
- .replaceAtPausedTickTail
- BackgroundSyncQueueTest
- UnknownRandomSource
- ManifestBuilder
- net.minecraft.nbt.ListTag
- .stage
- .stagingPath
- SyncAllowance
- ChunkDeltaReceiver
- SyncWireTest
- release.yml
- ResidentChunkSourceTrack
- Snapshot adapter
- AdmittedDeltaTest
- .accepts
- Limits
- State
- CoWorld release App rollout
- .field
- AdapterAccessorTest
- list
- State
- plan
- stage
- SyncSendLedger
- ConnectionSendMixin.java
- Bugs
- .tail
- .checkStandaloneData
- PublishedLightGate
- SetEntityLookTargetSometimesMixin.java
- Handshake
- CompoundFrame
- BlockEventCapture
- ScheduledTickCapture
- .resolve
- ResidentChunkLightBoundary
- Hosted release App pilot proposal, not started
- SensingCapture
- ProtocolVersionTest
- net.minecraft.world.level.ChunkPos
- CoWorldConfig
- Technical Plan (Architecture)
- CachePublisher
- CanonicalReader
- .end
- State
- SyncIdentity
- env
- check
- CanonicalWriter
- assertequals
- CachePinsTest
- .inspectExecutionFiles
- CoWorld Handshake
- ResidentChunkSourceOutputStagingTest
- OneShotAccess
- .hash
- TpsGuardTest
- .accept
- net.minecraft.server.level.ServerLevel
- net.minecraft.world.level.biome.Biome
- land
- TokenBucketTest
- .get
- Partition
- Alternatives Considered
- `random` compound
- Publication

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 115 edges
2. `SyncManifest` - 94 edges
3. `ManifestEntry` - 83 edges
4. `BrainCaptureTest` - 69 edges
5. `RuntimeArtifact` - 61 edges
6. `AdapterManifestTest` - 56 edges
7. `FieldAccessor` - 53 edges
8. `TransferUnit` - 53 edges
9. `SyncFilePart` - 51 edges
10. `RngCaptureTest` - 51 edges

## Surprising Connections (you probably didn't know these)
- `Exchange` --references--> `CoWorldPackets`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Compatibility and cache validity` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Hello validation and cache handoff` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Packet and component responsibilities` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- ``subTickCount`` --references--> `TransferUnit`  [INFERRED]
  docs/adapter.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/types/TransferUnit.java

## Import Cycles
- None detected.

## Communities (175 total, 82 thin omitted)

### Community 1 - "TransferUnit"
Cohesion: 0.11
Nodes (14): TransferUnit, ClaimArbiter, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner (+6 more)

### Community 3 - "CoWorldServer"
Cohesion: 0.11
Nodes (18): CoWorldCommon, CoWorldServer, Logging plan, Client package, Common package, Folder structure, Server package, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create) (+10 more)

### Community 4 - "with"
Cohesion: 0.06
Nodes (30): run, COWORLD_SOURCE_STAGING_EVIDENCE, FEATURE_SHA, jobs, native-source-staging, name, defaults, env (+22 more)

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.07
Nodes (7): BlockEntityCapture, PistonState, ChestInventoryRestore, ChunkBlockEntityRestore, BlockEntityCaptureTest, ChestInventoryRestoreTest, ChunkBlockEntityRestoreTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.09
Nodes (4): EntityCapture, CreeperSwelling, Overlay, EntityCaptureTest

### Community 9 - "Single implementation list"
Cohesion: 0.10
Nodes (21): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+13 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Same-process mod environment, Start conditions, TPS guard

### Community 11 - "ChunkDeltaReceiverTest.java"
Cohesion: 0.11
Nodes (16): Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT, WRONG_SCOPE, Kind, ALREADY_APPLIED (+8 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 14 - "OwnershipLedgerTest"
Cohesion: 0.13
Nodes (21): OwnershipLedger, Abort, Attempt, Boundary, Chunk, Commit, Committed, FinalState (+13 more)

### Community 16 - "AGENTS.md"
Cohesion: 0.17
Nodes (10): Build and test, Commits, branches, pull requests, Design docs are the contract, Graphify code graph, Logging, Performance first, Project overview, Repository layout (+2 more)

### Community 17 - "pull_request_template.md"
Cohesion: 0.25
Nodes (7): Changes, Checklist, Linked issue, Performance, Summary, Testing, Type

### Community 18 - "Syncing order"
Cohesion: 0.18
Nodes (11): 1. Manifest and validation, 2. Runtime first, 3. Server setup, 4. World bootstrap and all player data, 5. Required chunk snapshots and catch-up, 6. Commit before ticking, 7. Background sync, 8. Continuous simulation cycle (+3 more)

### Community 19 - ".prepare"
Cohesion: 0.12
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

### Community 20 - "ServerSyncCoordinator.java"
Cohesion: 0.07
Nodes (4): CoWorldDefaults, NativeScheduledTickBoundary, ProtocolVersion, CoWorldLog

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Border-only connection detection"
Cohesion: 0.22
Nodes (9): Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Dependency-rule requirements, Minimum detector validation cases, Purpose, Redstone, Topology changes and moving machines (+1 more)

### Community 23 - "ClaimArbiterTest"
Cohesion: 0.25
Nodes (3): Claimant, Position, ClaimArbiterTest

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "BrainCaptureTest"
Cohesion: 0.12
Nodes (6): Prepared, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "BorderBandIndex"
Cohesion: 0.05
Nodes (40): BorderBandIndex, Bands, Boundary, Chunk, Detection, Position, Revision, Status (+32 more)

### Community 27 - "PingProber"
Cohesion: 0.11
Nodes (5): HandshakeHandler, PingProber, Echo, Pending, SessionManager

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 33 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 34 - "net.minecraft.world.entity.ai.behavior.BehaviorControl"
Cohesion: 0.14
Nodes (5): AcquirePoiMixin, SetHiddenStateMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 35 - "SyncAttemptTest"
Cohesion: 0.18
Nodes (3): CachePins, WriteQueue, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 37 - "AdapterManifestTest"
Cohesion: 0.05
Nodes (9): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, SnapshotAdapter, Envelope (+1 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 41 - "ResidentChunkSourceDriver"
Cohesion: 0.15
Nodes (10): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+2 more)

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

### Community 51 - ".revisionId"
Cohesion: 0.15
Nodes (5): ClientSyncBridge, Play, Retention, ClientSyncBridgeTest, Link

### Community 52 - "SyncFilePart"
Cohesion: 0.06
Nodes (8): SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart, SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>

### Community 53 - ".reason"
Cohesion: 0.10
Nodes (4): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest, SyncAdmissionTest

### Community 56 - "Scope"
Cohesion: 0.09
Nodes (5): Boundary, Scope, ChunkCatchUpSession, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 57 - "VillagerBehaviorCapture"
Cohesion: 0.16
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 58 - "SyncAttempt"
Cohesion: 0.12
Nodes (6): Pin, SyncAttempt, Guard, PreparedRevision, Transport, VerifiedRevision

### Community 59 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.11
Nodes (11): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetWalkTargetFromBlockMemoryMixin, SetWalkTargetFromLookTargetMixin (+3 more)

### Community 62 - "CompositeBehaviorMixin.java"
Cohesion: 0.14
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 63 - "InputWatermark"
Cohesion: 0.09
Nodes (16): InputDelivery, InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY (+8 more)

### Community 66 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 69 - ".rejects"
Cohesion: 0.07
Nodes (6): CacheDeclaration, Hello, ManifestEntry, CacheDeclarationTest, ManifestEntryTest, 9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)

### Community 70 - ".roots"
Cohesion: 0.16
Nodes (6): ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 72 - "Partitions"
Cohesion: 0.17
Nodes (3): Partitions, PartitionState, ChunkSnapshotCaptureTest

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "Decline"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 76 - "SyncAdmission"
Cohesion: 0.10
Nodes (9): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+1 more)

### Community 78 - "CoWorldLog"
Cohesion: 0.07
Nodes (9): ClientNetworkBridge, CoWorldClientClient, ClientSettings, HelloSender, CoWorldLog, CoWorldLog, CoWorldLogTest, Verified native shape (+1 more)

### Community 79 - ".captureAtTickTail"
Cohesion: 0.23
Nodes (6): ResidentChunkSnapshotInstall, ExpectedBaseline, Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks

### Community 81 - ".replaceAtPausedTickTail"
Cohesion: 0.06
Nodes (15): ChunkHeightmapRestore, Layer, ChunkLightRestore, Layer, ChunkTerrainRestore, Staged, ResidentChunkMetadataRestore, MapRows (+7 more)

### Community 82 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 85 - "ManifestBuilder"
Cohesion: 0.12
Nodes (9): ExecutionRoot, ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher, Stamp, UnsupportedEntryException (+1 more)

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.12
Nodes (10): AdmittedDelta, ChunkCatchUp, Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending (+2 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "ResidentChunkSourceTrack"
Cohesion: 0.18
Nodes (5): SlotState, ANDESITE, STONE, ResidentChunkSourceTrack, Started

### Community 94 - "Snapshot adapter"
Cohesion: 0.08
Nodes (26): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Encoding and restore, Entities and AI, `extra.block_events`, Fail-closed rules (+18 more)

### Community 98 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - ".field"
Cohesion: 0.15
Nodes (3): AdapterAccessor, Mismatch, Timing

### Community 103 - "AdapterAccessorTest"
Cohesion: 0.16
Nodes (3): MethodAccessor, AdapterAccessorTest, Fixture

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

### Community 113 - "PublishedLightGate"
Cohesion: 0.13
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 115 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 116 - "CompoundFrame"
Cohesion: 0.23
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 119 - "ScheduledTickCapture"
Cohesion: 0.08
Nodes (7): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, NativeScheduledTickBoundaryTest, ScheduledTickCaptureTest

### Community 120 - ".resolve"
Cohesion: 0.15
Nodes (10): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+2 more)

### Community 121 - "ResidentChunkLightBoundary"
Cohesion: 0.30
Nodes (3): ResidentChunkLightBoundary, Access, View

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 126 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.13
Nodes (11): ResidentChunkBlockRestore, SnapshotEntityGraph, Member, Row, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows (+3 more)

### Community 128 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 129 - "CachePublisher"
Cohesion: 0.16
Nodes (3): CachePublisher, SimpleFileVisitor<>, SyncFailure

### Community 132 - "State"
Cohesion: 0.33
Nodes (6): State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 135 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 136 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 143 - "CoWorld Handshake"
Cohesion: 0.17
Nodes (12): Additional Resources, CoWorld Handshake, Detailed Implementation Plan, Future Improvements, Goals, Non-Functional Requirements, Non-Goals, Open Questions (+4 more)

### Community 146 - "OneShotAccess"
Cohesion: 0.13
Nodes (5): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin, SetClosestHomeAsWalkTargetMixin

### Community 153 - "net.minecraft.server.level.ServerLevel"
Cohesion: 0.15
Nodes (11): NativeTailCapture, Cancellation, Captured, Pending, NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS (+3 more)

### Community 154 - "net.minecraft.world.level.biome.Biome"
Cohesion: 0.26
Nodes (3): ResidentChunkBiomeRestore, Change, HolderOwner<>

### Community 162 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 183 - "Alternatives Considered"
Cohesion: 0.33
Nodes (6): Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered

### Community 184 - "`random` compound"
Cohesion: 0.40
Nodes (5): Capture and restore, Exact encoding, Partition model, `random` compound, Tests

### Community 186 - "Publication"
Cohesion: 0.50
Nodes (4): Publication, ACTIVE, COMMITTING, RETIRED

## Knowledge Gaps
- **63 isolated node(s):** `STONE`, `ANDESITE`, `INT`, `LONG`, `POSITION` (+58 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 658 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **82 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Initial sync` connect `BackgroundSyncQueueTest` to `coremodel.md`?**
  _High betweenness centrality (0.028) - this node is a cross-community bridge._
- **Are the 30 inferred relationships involving `CanonicalWriter` (e.g. with `.canonical()` and `.applyNextAtPausedTickTail()`) actually correct?**
  _`CanonicalWriter` has 30 INFERRED edges - model-reasoned connections that need verification._
- **What connects `STONE`, `ANDESITE`, `INT` to the rest of the system?**
  _63 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `org.junit.jupiter.api.Test` be split into smaller, more focused modules?**
  _Cohesion score 0.12564102564102564 - nodes in this community are weakly interconnected._
- **Why does `FieldAccessor` connect `net.minecraft.nbt.Tag` to `BlockEntityCapture`, `net.minecraft.nbt.CompoundTag`, `.prepare`, `ServerSyncCoordinator.java`, `GoalCoverage.java`, `BrainCapture`, `ExtraCapture`, `VillagerBehaviorCapture`, `GoalCoverage`, `.prepare`, `NavigationCapture`, `.field`, `list`, `BlockEventCapture`, `ScheduledTickCapture`, `ResidentChunkLightBoundary`, `SensingCapture`, `TimedBehaviorCapture.java`, `.get`?**
  _High betweenness centrality (0.024) - this node is a cross-community bridge._
- **Should `TransferUnit` be split into smaller, more focused modules?**
  _Cohesion score 0.10782241014799154 - nodes in this community are weakly interconnected._
- **Why does `Scope` connect `Scope` to `org.junit.jupiter.api.Test`, `ResidentChunkSourceDriver`, `.captureAtTickTail`, `BackgroundSyncQueueTest`, `ChunkDeltaReceiver`, `ResidentChunkSourceTrack`, `AdmittedDeltaTest`, `list`, `.tail`, `net.minecraft.world.level.ChunkPos`, `ResidentChunkSourceOutputStagingTest`?**
  _High betweenness centrality (0.023) - this node is a cross-community bridge._