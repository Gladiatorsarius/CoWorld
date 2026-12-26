# Graph Report - CoWorld  (2026-12-26)

## Corpus Check
- 241 files · ~143,157 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 3692 nodes · 12871 edges · 157 communities (101 shown, 56 thin omitted)
- Extraction: 91% EXTRACTED · 9% INFERRED · 0% AMBIGUOUS · INFERRED: 1195 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `bfc902f2`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- org.junit.jupiter.api.Test
- ClientSyncBridge
- coremodel.md
- CoWorldServer
- ChestInventoryRestore.java
- jobs
- .stage
- steps
- net.minecraft.nbt.CompoundTag
- Single implementation list
- Client server bootstrap
- Core model: live chunk simulation offloading
- .loadOrCreate
- SyncAttempt
- HelloTest
- AGENTS.md
- pull_request_template.md
- Syncing order
- .prepare
- ClientNetworkBridge.java
- dry_run
- Border-only connection detection
- EntityCaptureTest
- Ownership handover
- BrainCaptureTest
- ChunkDeltaReceiver
- PingProber
- CoWorld
- ServerSyncCoordinator.java
- net.minecraft.world.entity.LivingEntity
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- SyncAttemptTest
- release_app.py
- AdapterManifestTest
- Delta sync
- testing.md
- CachePublisher
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- SnapshotEntityGraphTest
- Disconnect
- Server configuration
- Entity handover
- .WriteQueue
- java.nio.file.FileVisitResult
- .reason
- BrainCapture
- .end
- ChunkDeltaReceiverTest
- VillagerBehaviorCapture
- net.minecraft.resources.Identifier
- org.spongepowered.asm.mixin.Mixin
- OneShotFixture
- CanonicalNbtTest
- CompositeBehaviorMixin.java
- OneShotAccess
- .accept
- CoWorldLog
- .captureSelector
- .stage
- ManifestEntry
- .roots
- .prepare
- NativeTailCapture
- with
- Decline
- ServerSyncCoordinator
- SyncAdmission
- ClientSyncReceiver
- RngCaptureTest
- NativeChunkCaptureTest.java
- NavigationCapture
- net.minecraft.world.level.chunk.LevelChunk
- BackgroundSyncQueueTest
- State
- steps
- ResidentChunkLightBoundary
- ManifestBuilder
- net.minecraft.world.entity.ai.Brain
- .stagingPath
- SyncAllowance
- ChunkDeltaReceiverTest.java
- TokenBucketTest
- release.yml
- net.minecraft.network.FriendlyByteBuf
- Snapshot adapter
- Boundary
- CoWorldPacketsValidationTest
- CanonicalReaderTest
- HandshakeHandler
- CoWorld release App rollout
- Check.java
- NativeScheduledTickBoundary.java
- net.minecraft.world.level.ChunkPos
- CanonicalWriter
- plan
- stage
- SyncSendLedger
- net.minecraft.world.level.chunk.LevelChunkSection
- Bugs
- run
- .checkStandaloneData
- CoWorld Handshake
- SetEntityLookTargetSometimesMixin.java
- Handshake
- GoalCoverage
- BlockEventCapture
- net.minecraft.nbt.ListTag
- PathCapture
- ChunkCatchUpSessionTest
- FieldAccessor
- Hosted release App pilot proposal, not started
- SensingCapture
- .replaceAtPausedTickTail
- AdmittedDeltaTest
- CoWorldConfig
- .stage
- .add
- .method
- Technical Plan (Architecture)
- with
- CanonicalChunkHasher
- .inspectExecutionFiles
- Initial sync
- .requireSamePlainMetadata
- ResidentChunkDeltaInstall
- net.minecraft.server.level.ServerLevel
- env
- check
- State
- native-resident-admitted-delta-validation
- Logging
- land
- Alternatives Considered
- Publication
- CachePinsTest
- mutation
- SyncIdentity

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 120 edges
2. `SyncManifest` - 94 edges
3. `ManifestEntry` - 83 edges
4. `NativeChunkCaptureTest` - 76 edges
5. `BrainCaptureTest` - 69 edges
6. `RuntimeArtifact` - 61 edges
7. `AdapterManifestTest` - 56 edges
8. `FieldAccessor` - 53 edges
9. `SyncFilePart` - 51 edges
10. `RngCaptureTest` - 51 edges

## Surprising Connections (you probably didn't know these)
- `11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create)` --references--> `CoWorldCommon`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java
- `Exchange` --references--> `CoWorldPackets`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Compatibility and cache validity` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Hello validation and cache handoff` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java

## Import Cycles
- None detected.

## Communities (157 total, 56 thin omitted)

### Community 0 - "org.junit.jupiter.api.Test"
Cohesion: 0.09
Nodes (3): CanonicalWriterTest, ProtocolVersionTest, SyncAdmissionTest

### Community 1 - "ClientSyncBridge"
Cohesion: 0.14
Nodes (5): ClientSyncBridge, Play, Retention, ClientSyncBridgeTest, Link

### Community 3 - "CoWorldServer"
Cohesion: 0.15
Nodes (13): CoWorldCommon, CoWorldServer, Logging plan, Client package, Common package, Folder structure, Notes, Server package (+5 more)

### Community 4 - "ChestInventoryRestore.java"
Cohesion: 0.13
Nodes (6): ChestInventoryRestore, SelectedBlockEntityRow, Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks

### Community 5 - "jobs"
Cohesion: 0.17
Nodes (11): if, runs-on, jobs, client-start, name, on, pull_request, push (+3 more)

### Community 6 - ".stage"
Cohesion: 0.09
Nodes (5): BlockEntityCapture, PistonState, ChunkBlockEntityRestore, BlockEntityCaptureTest, ChunkBlockEntityRestoreTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 9 - "Single implementation list"
Cohesion: 0.09
Nodes (23): 10. Probe echo in `ClientNetworkBridge.java`, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create), 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present) (+15 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Same-process mod environment, Start conditions, TPS guard

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 14 - "SyncAttempt"
Cohesion: 0.12
Nodes (6): Pin, SyncAttempt, Guard, PreparedRevision, Transport, VerifiedRevision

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

### Community 19 - ".prepare"
Cohesion: 0.19
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

### Community 20 - "ClientNetworkBridge.java"
Cohesion: 0.16
Nodes (4): ClientNetworkBridge, CoWorldClientClient, ClientSettings, HelloSender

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
Nodes (4): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, TestBrain

### Community 26 - "ChunkDeltaReceiver"
Cohesion: 0.17
Nodes (8): AdmittedDelta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt, Stalled

### Community 27 - "PingProber"
Cohesion: 0.18
Nodes (3): PingProber, Echo, Pending

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - "ServerSyncCoordinator.java"
Cohesion: 0.08
Nodes (4): SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart

### Community 33 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 34 - "net.minecraft.world.entity.ai.behavior.BehaviorControl"
Cohesion: 0.11
Nodes (6): AcquirePoiMixin, OneShotStateMixin, SetClosestHomeAsWalkTargetMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 36 - "release_app.py"
Cohesion: 0.06
Nodes (46): lamp_ticks(), pos(), Reader, verify_blocks(), verify_capture(), verify_full_root(), verify_production_jar(), api() (+38 more)

### Community 37 - "AdapterManifestTest"
Cohesion: 0.06
Nodes (8): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, SnapshotAdapter, AdapterManifestTest

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 41 - "CachePublisher"
Cohesion: 0.11
Nodes (4): CachePublisher, SimpleFileVisitor<>, SyncFailure, CacheUsageTest

### Community 42 - "SyncManifest"
Cohesion: 0.09
Nodes (4): RuntimeArtifact, SyncManifest, SyncManifestTest, SyncWireTest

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

### Community 52 - "java.nio.file.FileVisitResult"
Cohesion: 0.22
Nodes (4): SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>

### Community 53 - ".reason"
Cohesion: 0.16
Nodes (3): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest

### Community 57 - "VillagerBehaviorCapture"
Cohesion: 0.16
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 58 - "net.minecraft.resources.Identifier"
Cohesion: 0.06
Nodes (3): CoWorldDefaults, ProtocolVersion, CoWorldLog

### Community 59 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.12
Nodes (12): BlockEventQueueProbe, ResidentBlockSetterFault, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin (+4 more)

### Community 62 - "CompositeBehaviorMixin.java"
Cohesion: 0.12
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 63 - "OneShotAccess"
Cohesion: 0.16
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, SetHiddenStateMixin

### Community 64 - ".accept"
Cohesion: 0.20
Nodes (3): LiveMemories, EntityMemoryCapture, Binding

### Community 66 - "CoWorldLog"
Cohesion: 0.09
Nodes (9): CoWorldLog, CoWorldLog, CoWorldLogTest, Capture and restore, Exact encoding, Partition model, `random` compound, Tests (+1 more)

### Community 68 - ".stage"
Cohesion: 0.15
Nodes (6): ChunkHeightmapRestore, Layer, ChunkTerrainRestore, Staged, ChunkHeightmapRestoreTest, ChunkTerrainRestoreTest

### Community 69 - "ManifestEntry"
Cohesion: 0.10
Nodes (4): CacheDeclaration, ManifestEntry, CacheDeclarationTest, ManifestEntryTest

### Community 70 - ".roots"
Cohesion: 0.18
Nodes (7): ExecutionRoot, ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 72 - "NativeTailCapture"
Cohesion: 0.30
Nodes (4): NativeTailCapture, Cancellation, Captured, Pending

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "Decline"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.15
Nodes (3): ServerSyncCoordinator, Session, ServerSyncCoordinatorTest

### Community 76 - "SyncAdmission"
Cohesion: 0.10
Nodes (9): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+1 more)

### Community 78 - "RngCaptureTest"
Cohesion: 0.05
Nodes (11): RngCapture, Partition, Partitions, PartitionState, PositionRandom, State, ChunkSnapshotCaptureTest, RngCaptureTest (+3 more)

### Community 79 - "NativeChunkCaptureTest.java"
Cohesion: 0.06
Nodes (5): BlockCapture, BlockSnapshotRestore, ResidentChunkBlockRestore, ResidentChunkSnapshotInstall, ExpectedBaseline

### Community 81 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.12
Nodes (10): ReplayBaselines, Run, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, Envelope, LightRows, ChunkCatchUpSession (+2 more)

### Community 82 - "BackgroundSyncQueueTest"
Cohesion: 0.26
Nodes (4): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest

### Community 83 - "State"
Cohesion: 0.33
Nodes (6): State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 84 - "steps"
Cohesion: 0.36
Nodes (12): steps, steps, GH_TOKEN, steps, steps, steps, env, if (+4 more)

### Community 85 - "ResidentChunkLightBoundary"
Cohesion: 0.07
Nodes (12): LevelLightEngine, PublishedLightGate, Access, Busy, ResidentChunkLightBoundary, Access, View, NativeLightPublicationMixin (+4 more)

### Community 86 - "ManifestBuilder"
Cohesion: 0.16
Nodes (7): ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher, Stamp, UnsupportedEntryException

### Community 90 - "ChunkDeltaReceiverTest.java"
Cohesion: 0.11
Nodes (16): Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT, WRONG_SCOPE, Kind, ALREADY_APPLIED (+8 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.08
Nodes (26): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Encoding and restore, Entities and AI, `extra.block_events`, Fail-closed rules (+18 more)

### Community 95 - "Boundary"
Cohesion: 0.16
Nodes (6): ChunkCatchUp, Boundary, Delta, Scope, ChunkCatchUpTest, Snapshot and delta ordering

### Community 97 - "CanonicalReaderTest"
Cohesion: 0.16
Nodes (3): CanonicalReader, Limits, CanonicalReaderTest

### Community 98 - "HandshakeHandler"
Cohesion: 0.12
Nodes (7): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, SessionManager

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 104 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.17
Nodes (4): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 109 - "net.minecraft.world.level.chunk.LevelChunkSection"
Cohesion: 0.10
Nodes (7): NativeLightReconciliationProbe, PublishedLightFlagFault, ResidentBiomeFillFault, ResidentMetadataSetterFault, ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 111 - "run"
Cohesion: 0.18
Nodes (11): defaults, if, runs-on, defaults, run, build, server-smoke, working-directory (+3 more)

### Community 113 - "CoWorld Handshake"
Cohesion: 0.17
Nodes (12): Additional Resources, CoWorld Handshake, Detailed Implementation Plan, Future Improvements, Goals, Non-Functional Requirements, Non-Goals, Open Questions (+4 more)

### Community 115 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 117 - "BlockEventCapture"
Cohesion: 0.15
Nodes (3): BlockEventQueueAccess, BlockEventCapture, BlockEventCaptureTest

### Community 119 - "net.minecraft.nbt.ListTag"
Cohesion: 0.08
Nodes (10): ChunkLightRestore, Layer, NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, TickRows, NativeScheduledQueueRestoreTest (+2 more)

### Community 122 - "FieldAccessor"
Cohesion: 0.11
Nodes (4): AdapterAccessor, FieldAccessor, Mismatch, Timing

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - ".replaceAtPausedTickTail"
Cohesion: 0.20
Nodes (4): ResidentChunkMetadataRestore, MapRows, ResidentMetadata, ResidentChunkMetadataRestoreTest

### Community 128 - ".stage"
Cohesion: 0.11
Nodes (6): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, BlockSnapshotRestoreTest, ChunkSectionRestoreTest, HolderOwner<>

### Community 129 - ".add"
Cohesion: 0.08
Nodes (4): CanonicalNbt, CompoundFrame, Frame, ListFrame

### Community 130 - ".method"
Cohesion: 0.16
Nodes (3): MethodAccessor, AdapterAccessorTest, Fixture

### Community 131 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 132 - "with"
Cohesion: 0.20
Nodes (10): with, cache-read-only, distribution, fetch-depth, if-no-files-found, java-version, name, path (+2 more)

### Community 137 - "Initial sync"
Cohesion: 0.22
Nodes (9): Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync, Mod-state policy, Mods, config, runtime and world scope, Order, Purpose (+1 more)

### Community 141 - "ResidentChunkDeltaInstall"
Cohesion: 0.29
Nodes (5): ResidentChunkDeltaInstall, Change, SlotState, ANDESITE, STONE

### Community 142 - "net.minecraft.server.level.ServerLevel"
Cohesion: 0.14
Nodes (5): ResidentBaselineReadFault, NativeChunkCaptureTest, NativePass, ReconciliationProbe, ChunkSnapshotCapture

### Community 143 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 144 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 145 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 146 - "native-resident-admitted-delta-validation"
Cohesion: 0.29
Nodes (7): native-resident-admitted-delta-validation, if, permissions, runs-on, timeout-minutes, actions, contents

### Community 148 - "Logging"
Cohesion: 0.33
Nodes (5): Levels, Logging, Rules, What goes at debug, What goes at normal

### Community 149 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 150 - "Alternatives Considered"
Cohesion: 0.33
Nodes (6): Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered

### Community 153 - "Publication"
Cohesion: 0.50
Nodes (4): Publication, ACTIVE, COMMITTING, RETIRED

### Community 155 - "mutation"
Cohesion: 0.50
Nodes (4): mutation, defaults, if, runs-on

## Knowledge Gaps
- **29 isolated node(s):** `STONE`, `ANDESITE`, `INT`, `LONG`, `POSITION` (+24 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 584 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **56 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `SyncManifest` connect `SyncManifest` to `ClientSyncBridge`, `SyncAttempt`, `ServerSyncCoordinator.java`, `SyncAttemptTest`, `net.minecraft.resources.Identifier`, `ManifestEntry`, `.roots`, `ServerSyncCoordinator`, `SyncAdmission`, `ClientSyncReceiver`, `net.minecraft.network.FriendlyByteBuf`, `.inspectExecutionFiles`, `list`?**
  _High betweenness centrality (0.036) - this node is a cross-community bridge._
- **Are the 29 inferred relationships involving `CanonicalWriter` (e.g. with `.canonical()` and `.applyNextAtPausedTickTail()`) actually correct?**
  _`CanonicalWriter` has 29 INFERRED edges - model-reasoned connections that need verification._
- **What connects `STONE`, `ANDESITE`, `INT` to the rest of the system?**
  _29 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `org.junit.jupiter.api.Test` be split into smaller, more focused modules?**
  _Cohesion score 0.09143686502177069 - nodes in this community are weakly interconnected._
- **Why does `jobs` connect `release.yml` to `plan`, `stage`, `check`, `land`?**
  _High betweenness centrality (0.034) - this node is a cross-community bridge._
- **Should `ClientSyncBridge` be split into smaller, more focused modules?**
  _Cohesion score 0.14184397163120568 - nodes in this community are weakly interconnected._
- **Why does `Initial sync` connect `Initial sync` to `coremodel.md`, `Boundary`?**
  _High betweenness centrality (0.024) - this node is a cross-community bridge._