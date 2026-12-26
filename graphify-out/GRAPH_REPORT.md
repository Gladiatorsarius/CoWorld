# Graph Report - CoWorld  (2026-12-26)

## Corpus Check
- 236 files · ~138,051 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 3679 nodes · 12560 edges · 169 communities (102 shown, 67 thin omitted)
- Extraction: 91% EXTRACTED · 9% INFERRED · 0% AMBIGUOUS · INFERRED: 1184 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `0f9e3f91`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- org.junit.jupiter.api.Test
- ClientSyncBridge
- coremodel.md
- CoWorldServer
- WorldBootstrapBundleTest
- with
- BlockEntityCapture
- steps
- net.minecraft.nbt.CompoundTag
- Single implementation list
- Client server bootstrap
- CanonicalWriter
- Core model: live chunk simulation offloading
- IdentityStore
- ServerSyncCoordinator.java
- HelloTest
- AGENTS.md
- pull_request_template.md
- Syncing order
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- .captureSelector
- dry_run
- Border-only connection detection
- EntityCaptureTest
- Ownership handover
- BrainCaptureTest
- SyncFilePart
- PingProber
- CoWorld
- ChunkDeltaReceiver
- net.minecraft.world.entity.LivingEntity
- org.spongepowered.asm.mixin.injection.Inject
- SyncAttemptTest
- release_app.py
- AdapterManifestTest
- Delta sync
- testing.md
- State
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- net.minecraft.nbt.ListTag
- Disconnect
- Server configuration
- Entity handover
- SyncAttempt
- path
- .reason
- BrainCapture
- ExtraCapture
- ChunkDeltaReceiverTest
- VillagerBehaviorCapture
- .register
- org.spongepowered.asm.mixin.Mixin
- OneShotFixture
- CanonicalNbtTest
- CompositeBehaviorMixin.java
- net.minecraft.world.entity.Entity
- Boundary
- .field
- .stage
- .rejects
- .roots
- .prepare
- net.minecraft.world.level.ChunkPos
- with
- Decline
- ServerSyncCoordinator
- SyncAdmission
- ClientSyncReceiver
- SimpleFileVisitor<>
- ResidentChunkLightBoundary.java
- NavigationCapture
- net.minecraft.world.level.biome.Biome
- BackgroundSyncQueueTest
- .configuringEitherModuleSetsTheSharedDebugSwitch
- AdmittedDeltaTest
- net.minecraft.network.FriendlyByteBuf
- ManifestBuilder
- .stage
- CachePublisher
- SyncAllowance
- ChunkDeltaReceiverTest.java
- CoWorldLog
- release.yml
- net.minecraft.server.level.ServerLevel
- .stage
- AdmittedDelta
- .accepts
- Limits
- CoWorld Handshake
- CoWorld release App rollout
- Technical Plan (Architecture)
- TokenBucketTest
- ChestInventoryRestore.java
- .end
- plan
- stage
- SyncSendLedger
- ConnectionSendMixin.java
- Bugs
- env
- .checkStandaloneData
- PublishedLightGate
- SetEntityLookTargetSometimesMixin.java
- Handshake
- check
- BlockEventCapture
- ScheduledTickCapture
- PathCapture
- CanonicalReader
- net.minecraft.world.entity.ai.Brain
- Hosted release App pilot proposal, not started
- SensingCapture
- .replaceAtPausedTickTail
- .refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished
- RngCaptureTest
- Initial sync
- land
- Alternatives Considered
- net.minecraft.world.level.chunk.LevelChunk
- CachePins
- FieldAccessor
- .applyNextAtPausedTickTail
- GoalCoverage
- .writeInt
- SyncWireTest
- .add
- ChunkSectionRestoreTest
- Snapshot adapter
- SnapshotEnvelopeBatch
- NativeSchedulerEligibility
- ScheduledTickCaptureTest
- OneShotAccess
- UnknownRandomSource
- .captureAtTickTail
- ChunkCatchUpSessionTest
- .requireConsistent
- Partition
- CoWorldConfig
- SnapshotEntityGraph
- SetClosestHomeAsWalkTargetMixin.java
- .restoresCompositeChildStateAndShuffledOrder
- LightChunkGetter
- Goal
- Logging
- CoWorldLog
- Phase
- net.minecraft.server.MinecraftServer
- State
- `random` compound
- State
- Publication
- `extra.block_events`
- CoWorldClientClient.java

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

## Communities (169 total, 67 thin omitted)

### Community 1 - "ClientSyncBridge"
Cohesion: 0.14
Nodes (5): ClientSyncBridge, Play, Retention, ClientSyncBridgeTest, Link

### Community 3 - "CoWorldServer"
Cohesion: 0.13
Nodes (13): CoWorldCommon, CoWorldServer, Logging plan, Client package, Common package, Folder structure, Notes, Server package (+5 more)

### Community 4 - "WorldBootstrapBundleTest"
Cohesion: 0.06
Nodes (11): BootstrapLayout, ScanBudget, BootstrapManifest, Entry, WorldBootstrapBundle, SimpleFileVisitor<>, EntrySource, SaveBoundary (+3 more)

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

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 14 - "ServerSyncCoordinator.java"
Cohesion: 0.09
Nodes (3): CoWorldDefaults, ProtocolVersion, CoWorldLog

### Community 15 - "HelloTest"
Cohesion: 0.07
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
Cohesion: 0.22
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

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
Nodes (3): BrainCaptureTest, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, TestBrain

### Community 26 - "SyncFilePart"
Cohesion: 0.08
Nodes (4): SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart

### Community 27 - "PingProber"
Cohesion: 0.11
Nodes (5): HandshakeHandler, PingProber, Echo, Pending, SessionManager

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - "ChunkDeltaReceiver"
Cohesion: 0.24
Nodes (9): ChunkCatchUp, Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt (+1 more)

### Community 33 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 34 - "org.spongepowered.asm.mixin.injection.Inject"
Cohesion: 0.14
Nodes (4): AcquirePoiMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 37 - "AdapterManifestTest"
Cohesion: 0.05
Nodes (9): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, SnapshotAdapter, Envelope (+1 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 41 - "State"
Cohesion: 0.12
Nodes (3): Partitions, PartitionState, State

### Community 42 - "SyncManifest"
Cohesion: 0.10
Nodes (4): RuntimeArtifact, SyncManifest, SimpleFileVisitor<>, SyncManifestTest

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

### Community 51 - "SyncAttempt"
Cohesion: 0.14
Nodes (6): Pin, SyncAttempt, Guard, PreparedRevision, Transport, VerifiedRevision

### Community 52 - "path"
Cohesion: 0.06
Nodes (3): CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>

### Community 53 - ".reason"
Cohesion: 0.10
Nodes (4): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest, SyncAdmissionTest

### Community 54 - "BrainCapture"
Cohesion: 0.17
Nodes (3): BrainCapture, LiveMemories, Prepared

### Community 57 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 58 - ".register"
Cohesion: 0.31
Nodes (3): ClientNetworkBridge, ClientSettings, HelloSender

### Community 59 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.11
Nodes (11): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetWalkTargetFromBlockMemoryMixin, SetWalkTargetFromLookTargetMixin (+3 more)

### Community 62 - "CompositeBehaviorMixin.java"
Cohesion: 0.14
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 66 - "Boundary"
Cohesion: 0.18
Nodes (4): Boundary, Scope, ChunkCatchUpSession, ChunkCatchUpTest

### Community 67 - ".field"
Cohesion: 0.09
Nodes (5): AdapterAccessor, MethodAccessor, Mismatch, AdapterAccessorTest, Fixture

### Community 68 - ".stage"
Cohesion: 0.22
Nodes (4): ChunkTerrainRestore, Staged, ChunkTerrainRestoreTest, `extra` chunk metadata

### Community 69 - ".rejects"
Cohesion: 0.12
Nodes (4): CacheDeclaration, ManifestEntry, CacheDeclarationTest, ManifestEntryTest

### Community 70 - ".roots"
Cohesion: 0.17
Nodes (4): Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 72 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.11
Nodes (4): SnapshotArmorStandRestore, TransferUnit, ChunkSnapshotCaptureTest, TransferUnitTest

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "Decline"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.18
Nodes (3): ServerSyncCoordinator, Session, ServerSyncCoordinatorTest

### Community 76 - "SyncAdmission"
Cohesion: 0.11
Nodes (5): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, SyncFailure

### Community 79 - "ResidentChunkLightBoundary.java"
Cohesion: 0.18
Nodes (3): ResidentChunkLightBoundary, Access, View

### Community 81 - "net.minecraft.world.level.biome.Biome"
Cohesion: 0.19
Nodes (4): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, HolderOwner<>

### Community 82 - "BackgroundSyncQueueTest"
Cohesion: 0.26
Nodes (4): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest

### Community 86 - "ManifestBuilder"
Cohesion: 0.13
Nodes (10): ExecutionRoot, ExecutionSnapshot, ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher, Stamp (+2 more)

### Community 87 - ".stage"
Cohesion: 0.34
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 88 - "CachePublisher"
Cohesion: 0.14
Nodes (3): CachePublisher, CachePublisherTest, CacheUsageTest

### Community 90 - "ChunkDeltaReceiverTest.java"
Cohesion: 0.11
Nodes (16): Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT, WRONG_SCOPE, Kind, ALREADY_APPLIED (+8 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "net.minecraft.server.level.ServerLevel"
Cohesion: 0.25
Nodes (4): NativeTailCapture, Cancellation, Captured, Pending

### Community 95 - "AdmittedDelta"
Cohesion: 0.18
Nodes (7): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 98 - "CoWorld Handshake"
Cohesion: 0.17
Nodes (12): Additional Resources, CoWorld Handshake, Detailed Implementation Plan, Future Improvements, Goals, Non-Functional Requirements, Non-Goals, Open Questions (+4 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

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

### Community 111 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 113 - "PublishedLightGate"
Cohesion: 0.14
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 115 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 116 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 119 - "ScheduledTickCapture"
Cohesion: 0.12
Nodes (5): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - ".replaceAtPausedTickTail"
Cohesion: 0.24
Nodes (3): ResidentChunkMetadataRestore, MapRows, ResidentChunkMetadataRestoreTest

### Community 126 - ".refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished"
Cohesion: 0.31
Nodes (4): ChunkLightRestore, Layer, ChunkLightRestoreTest, LightChunkGetter

### Community 127 - "RngCaptureTest"
Cohesion: 0.18
Nodes (3): RngCaptureTest, LegacyRandomSource, LegacyRandomSource

### Community 128 - "Initial sync"
Cohesion: 0.20
Nodes (10): Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync, Mod-state policy, Mods, config, runtime and world scope, Order, Purpose (+2 more)

### Community 129 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 130 - "Alternatives Considered"
Cohesion: 0.33
Nodes (6): Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered

### Community 131 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.20
Nodes (3): ResidentChunkBlockRestore, ResidentChunkSourceTrack, Started

### Community 132 - "CachePins"
Cohesion: 0.12
Nodes (5): CachePins, ExecutionFileInspection, Details, WriteQueue, CachePinsTest

### Community 134 - "FieldAccessor"
Cohesion: 0.15
Nodes (3): FieldAccessor, RngCapture, Timing

### Community 135 - ".applyNextAtPausedTickTail"
Cohesion: 0.14
Nodes (7): CanonicalChunkHasher, ResidentChunkDeltaInstall, Change, SlotState, ANDESITE, STONE, CanonicalChunkHasherTest

### Community 137 - ".writeInt"
Cohesion: 0.20
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 142 - "Snapshot adapter"
Cohesion: 0.12
Nodes (17): Block entities and pistons, Fail-closed rules, Identity and versioning, Labels used in this document, Manifest structure, Mapping principles, Native scheduler and dispatcher eligibility, Native source capture entry point (+9 more)

### Community 143 - "SnapshotEnvelopeBatch"
Cohesion: 0.19
Nodes (7): SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow, TickRows

### Community 144 - "NativeSchedulerEligibility"
Cohesion: 0.25
Nodes (6): NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS, NOT_RESIDENT, WRONG_THREAD

### Community 146 - "OneShotAccess"
Cohesion: 0.17
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 148 - ".captureAtTickTail"
Cohesion: 0.20
Nodes (7): ChunkSnapshotCapture, ResidentChunkSnapshotInstall, ExpectedBaseline, Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks

### Community 153 - "SnapshotEntityGraph"
Cohesion: 0.57
Nodes (3): SnapshotEntityGraph, Member, Row

### Community 157 - "Goal"
Cohesion: 0.29
Nodes (6): Goal, Accessors and mixins, Entities and AI, Goal-class coverage, Persisted vs transient, V1 mob coverage

### Community 158 - "Logging"
Cohesion: 0.29
Nodes (6): Levels, Logging, One logger per module, Rules, What goes at debug, What goes at normal

### Community 160 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 162 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 163 - "`random` compound"
Cohesion: 0.40
Nodes (5): Capture and restore, Exact encoding, Partition model, `random` compound, Tests

### Community 164 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 165 - "Publication"
Cohesion: 0.50
Nodes (4): Publication, ACTIVE, COMMITTING, RETIRED

### Community 166 - "`extra.block_events`"
Cohesion: 0.50
Nodes (4): Boundary contract, Encoding and restore, `extra.block_events`, Verified native shape

## Knowledge Gaps
- **34 isolated node(s):** `STONE`, `ANDESITE`, `INT`, `LONG`, `POSITION` (+29 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 584 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **67 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldServer`, `.stage`, `.captureAtTickTail`, `Goal`, ``random` compound`, ``extra.block_events``?**
  _High betweenness centrality (0.035) - this node is a cross-community bridge._
- **Are the 30 inferred relationships involving `CanonicalWriter` (e.g. with `.canonical()` and `.applyNextAtPausedTickTail()`) actually correct?**
  _`CanonicalWriter` has 30 INFERRED edges - model-reasoned connections that need verification._
- **What connects `STONE`, `ANDESITE`, `INT` to the rest of the system?**
  _34 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `org.junit.jupiter.api.Test` be split into smaller, more focused modules?**
  _Cohesion score 0.14126984126984127 - nodes in this community are weakly interconnected._
- **Why does `SyncManifest` connect `SyncManifest` to `ClientSyncBridge`, `ServerSyncCoordinator.java`, `SyncFilePart`, `SyncAttemptTest`, `SyncAttempt`, `path`, `.rejects`, `.roots`, `net.minecraft.world.level.ChunkPos`, `ServerSyncCoordinator`, `SyncAdmission`, `ClientSyncReceiver`, `net.minecraft.network.FriendlyByteBuf`, `CachePins`, `list`?**
  _High betweenness centrality (0.033) - this node is a cross-community bridge._
- **Should `ClientSyncBridge` be split into smaller, more focused modules?**
  _Cohesion score 0.1427304964539007 - nodes in this community are weakly interconnected._
- **Why does `CanonicalWriter` connect `CanonicalWriter` to `org.junit.jupiter.api.Test`, `State`, `path`, `ExtraCapture`, `ResidentChunkLightBoundary.java`, `Limits`, `.end`, `ScheduledTickCapture`, `.refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished`, `.applyNextAtPausedTickTail`, `.writeInt`, `.add`?**
  _High betweenness centrality (0.025) - this node is a cross-community bridge._