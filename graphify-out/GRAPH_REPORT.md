# Graph Report - CoWorld  (2026-12-26)

## Corpus Check
- 260 files · ~156,827 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 4229 nodes · 14574 edges · 195 communities (92 shown, 103 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 1477 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `7638a1d9`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- CanonicalWriterTest
- TransferUnit
- coremodel.md
- CoWorldCommon
- with
- BlockEntityCapture
- steps
- EntityCapture
- Single implementation list
- Client server bootstrap
- ResidentChunkDeltaBindingTest.java
- Core model: live chunk simulation offloading
- .loadOrCreate
- OwnershipLedgerTest
- net.minecraft.network.FriendlyByteBuf
- AGENTS.md
- pull_request_template.md
- Syncing order
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- net.minecraft.network.protocol.common.custom.CustomPacketPayload
- dry_run
- Border-only connection detection
- SyncPackets
- Ownership handover
- BrainCaptureTest
- BorderBandIndex
- PingProber
- CoWorld
- EntityCaptureTest
- net.minecraft.world.entity.LivingEntity
- Boundary
- SyncAttemptTest
- release_app.py
- AdapterManifestTest
- Delta sync
- testing.md
- ResidentChunkSourceDriver
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- SnapshotEntityGraphTest
- Disconnect
- Server configuration
- Entity handover
- ClientSyncBridge
- SyncFilePart
- .select
- BrainCapture
- ExtraCapture
- org.junit.jupiter.api.Test
- .stage
- ResidentChunkDeltaBindingTest
- org.spongepowered.asm.mixin.Mixin
- net.minecraft.world.entity.Entity
- CanonicalNbtTest
- java.util.function.BooleanSupplier
- InputWatermark
- ServerSyncCoordinator.java
- ScheduledTickCapture
- CoWorldLog
- .captureSelector
- RngCaptureTest
- ManifestEntry
- .roots
- .prepare
- CompletedCycles
- with
- SyncAttempt
- ServerSyncCoordinator
- ExecutionSource
- CachePublisher
- .field
- .reason
- NavigationCapture
- SyncAdmissionTest
- BackgroundSyncQueueTest
- net.minecraft.world.level.chunk.LevelChunk
- CycleEnvelopeCodec
- CoWorldPackets
- ChunkSectionRestoreTest
- CompletedCyclesTest
- .stagingPath
- SyncAllowance
- ChunkDeltaReceiver
- .loadManifest
- release.yml
- .installFirstAtPausedTickTail
- Snapshot adapter
- AdmittedDeltaTest
- .get
- Limits
- AdapterAccessorTest
- CoWorld release App rollout
- CycleEnvelopeCodecTest
- TimedBehaviorCapture.java
- Raw
- plan
- stage
- SyncSendLedger
- CompositeBehaviorMixin.java
- Bugs
- AdapterManifestLoader.java
- .checkStandaloneData
- ResidentChunkLightBoundary
- CoWorldServer.java
- Admission
- .stage
- BlockEventCapture
- ScheduledTickCaptureTest
- .resolve
- CanonicalWriter
- NativeScheduledQueueRestoreTest
- Hosted release App pilot proposal, not started
- SensingCapture
- CanonicalReader
- net.minecraft.world.level.ChunkPos
- CoWorldConfig
- .applyNextAtPausedTickTail
- ManifestBuilder
- ExecutionRoot
- .end
- CoWorldClientClient.java
- CycleResendHistory
- FieldAccessor
- NativeTailCapture
- CompoundFrame
- assertequals
- .hash
- CoWorld Handshake
- .requireConsistent
- OneShotStateMixin
- .requireSameInventory
- TpsGuardTest
- HandshakeHandler
- TokenBucketTest
- .stage
- Reader
- env
- .requireSamePlainMetadata
- check
- land
- .WriteQueue
- AdapterManifestException
- TokenBucket
- .inspectExecutionFiles
- State
- Publication
- CachePinsTest

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 113 edges
2. `SyncManifest` - 94 edges
3. `ManifestEntry` - 83 edges
4. `BrainCaptureTest` - 69 edges
5. `RuntimeArtifact` - 61 edges
6. `AdapterManifestTest` - 56 edges
7. `CompletedCycles` - 53 edges
8. `FieldAccessor` - 53 edges
9. `TransferUnit` - 53 edges
10. `SyncFilePart` - 51 edges

## Surprising Connections (you probably didn't know these)
- `Compatibility and cache validity` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- ``subTickCount`` --references--> `TransferUnit`  [INFERRED]
  docs/adapter.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/types/TransferUnit.java
- `Server package` --references--> `CoWorldServer`  [INFERRED]
  docs/folder-structure.md → CoWorld/src/main/java/gladiatorsarius/coworld/server/CoWorldServer.java
- `Deterministic chunk order` --references--> `BackgroundSyncQueue`  [INFERRED]
  docs/sync.md → CoWorld/src/main/java/gladiatorsarius/coworld/server/syncorder/BackgroundSyncQueue.java
- `Notes` --references--> `CoWorldClientClient`  [INFERRED]
  docs/folder-structure.md → CoWorld/src/client/java/gladiatorsarius/coworld/client/CoWorldClientClient.java

## Import Cycles
- None detected.

## Communities (195 total, 103 thin omitted)

### Community 1 - "TransferUnit"
Cohesion: 0.09
Nodes (17): TransferUnit, ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE (+9 more)

### Community 3 - "CoWorldCommon"
Cohesion: 0.09
Nodes (18): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server package, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create) (+10 more)

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.13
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

### Community 11 - "ResidentChunkDeltaBindingTest.java"
Cohesion: 0.09
Nodes (19): SlotState, ANDESITE, STONE, Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT (+11 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 14 - "OwnershipLedgerTest"
Cohesion: 0.12
Nodes (21): OwnershipLedger, Abort, Attempt, Boundary, Chunk, Commit, Committed, FinalState (+13 more)

### Community 15 - "net.minecraft.network.FriendlyByteBuf"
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

### Community 19 - "net.minecraft.world.entity.ai.behavior.BehaviorControl"
Cohesion: 0.21
Nodes (4): CompositeBehaviorCapture, TimedBehaviorCapture, Slot, Timing

### Community 20 - "net.minecraft.network.protocol.common.custom.CustomPacketPayload"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Border-only connection detection"
Cohesion: 0.22
Nodes (9): Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Dependency-rule requirements, Minimum detector validation cases, Purpose, Redstone, Topology changes and moving machines (+1 more)

### Community 23 - "SyncPackets"
Cohesion: 0.06
Nodes (6): SyncPackets, SyncAdmissionResult, SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "BrainCaptureTest"
Cohesion: 0.09
Nodes (5): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "BorderBandIndex"
Cohesion: 0.05
Nodes (40): BorderBandIndex, Bands, Boundary, Chunk, Detection, Position, Revision, Status (+32 more)

### Community 27 - "PingProber"
Cohesion: 0.14
Nodes (3): PingProber, Echo, Pending

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 33 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 34 - "Boundary"
Cohesion: 0.16
Nodes (5): Boundary, Delta, Scope, ChunkCatchUpSession, ChunkCatchUpTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 41 - "ResidentChunkSourceDriver"
Cohesion: 0.21
Nodes (8): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink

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
Nodes (7): ClientNetworkBridge, ClientSyncBridge, Play, ClientSettings, HelloSender, ClientSyncBridgeTest, Link

### Community 52 - "SyncFilePart"
Cohesion: 0.09
Nodes (3): SyncCacheStatus, SyncFilePart, SyncWireTest

### Community 54 - "BrainCapture"
Cohesion: 0.12
Nodes (4): BrainCapture, LiveMemories, Prepared, MovementBehaviorCapture

### Community 56 - "org.junit.jupiter.api.Test"
Cohesion: 0.08
Nodes (5): CycleResendHistoryTest, ProtocolVersionTest, ChunkCatchUpSessionTest, ChunkDeltaReceiverTest, ExecutionSourceTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.22
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.06
Nodes (20): OneShotAccess, AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, PiglinAiMixin, RandomStrollMixin (+12 more)

### Community 63 - "InputWatermark"
Cohesion: 0.09
Nodes (16): InputDelivery, InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY (+8 more)

### Community 64 - "ServerSyncCoordinator.java"
Cohesion: 0.09
Nodes (8): CoWorldDefaults, ProtocolVersion, SyncAdmission, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.12
Nodes (6): BlockSnapshotRestore, ChunkSnapshotCapture, NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity

### Community 66 - "CoWorldLog"
Cohesion: 0.12
Nodes (5): CoWorldLog, CoWorldLog, CoWorldLog, CoWorldLogTest, Verified native shape

### Community 68 - "RngCaptureTest"
Cohesion: 0.05
Nodes (10): RngCapture, Partition, Partitions, PartitionState, PositionRandom, State, RngCaptureTest, LegacyRandomSource (+2 more)

### Community 69 - "ManifestEntry"
Cohesion: 0.07
Nodes (16): CacheDeclaration, ManifestEntry, CacheDeclarationTest, ManifestEntryTest, 9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create), Accept and Decline behavior, Data flow, Hello validation and cache handoff (+8 more)

### Community 70 - ".roots"
Cohesion: 0.19
Nodes (6): ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 72 - "CompletedCycles"
Cohesion: 0.12
Nodes (7): CompletedCycles, BaselineFence, Boundary, Chunk, Frontier, Group, History

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.12
Nodes (6): Pin, SyncAttempt, Guard, PreparedRevision, Transport, VerifiedRevision

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.18
Nodes (3): SyncIdentity, ServerSyncCoordinator, Session

### Community 76 - "ExecutionSource"
Cohesion: 0.17
Nodes (3): ExecutionSource, FrozenExecutionSource, PartSource

### Community 77 - "CachePublisher"
Cohesion: 0.15
Nodes (3): CachePublisher, SimpleFileVisitor<>, SyncFailure

### Community 82 - "BackgroundSyncQueueTest"
Cohesion: 0.26
Nodes (4): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest

### Community 83 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.06
Nodes (20): ChunkTerrainRestore, Staged, ResidentChunkBlockRestore, ResidentChunkMetadataRestore, MapRows, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows (+12 more)

### Community 84 - "CycleEnvelopeCodec"
Cohesion: 0.13
Nodes (8): Candidate, Change, Header, Pending, Target, CycleEnvelopeCodec, Envelope, Limits

### Community 85 - "CoWorldPackets"
Cohesion: 0.05
Nodes (10): CoWorldPackets, CoWorldPacketsValidationTest, Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines (+2 more)

### Community 86 - "ChunkSectionRestoreTest"
Cohesion: 0.14
Nodes (5): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, ChunkSectionRestoreTest, HolderOwner<>

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.13
Nodes (14): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED, ChunkDeltaReceiver (+6 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - ".installFirstAtPausedTickTail"
Cohesion: 0.14
Nodes (12): ResidentChunkSnapshotInstall, ExpectedBaseline, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync, Mod-state policy, Mods, config, runtime and world scope (+4 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.06
Nodes (36): Goal, Accessors and mixins, Block entities and pistons, Block entities: canonical data hygiene, Blocks restore staging, Boundary contract, Capture and restore, Encoding and restore (+28 more)

### Community 98 - "AdapterAccessorTest"
Cohesion: 0.18
Nodes (3): MethodAccessor, AdapterAccessorTest, Fixture

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 103 - "TimedBehaviorCapture.java"
Cohesion: 0.06
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 109 - "CompositeBehaviorMixin.java"
Cohesion: 0.13
Nodes (5): CompositeBehaviorAccess, CompositeBehaviorMixin, ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 111 - "AdapterManifestLoader.java"
Cohesion: 0.20
Nodes (4): DefaultValue, Entry, Field, AdapterManifestLoader

### Community 113 - "ResidentChunkLightBoundary"
Cohesion: 0.06
Nodes (13): ChunkLightRestore, Layer, PublishedLightGate, Access, Busy, ResidentChunkLightBoundary, Access, View (+5 more)

### Community 115 - "Admission"
Cohesion: 0.15
Nodes (12): Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE, INVALID (+4 more)

### Community 120 - ".resolve"
Cohesion: 0.11
Nodes (11): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+3 more)

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 126 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.15
Nodes (5): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row, ChunkSnapshotCaptureTest

### Community 129 - "ManifestBuilder"
Cohesion: 0.17
Nodes (7): ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher, Stamp, UnsupportedEntryException

### Community 135 - "FieldAccessor"
Cohesion: 0.12
Nodes (3): FieldAccessor, ChestInventoryRestore, NativeScheduledTickBoundary

### Community 136 - "NativeTailCapture"
Cohesion: 0.30
Nodes (4): NativeTailCapture, Cancellation, Captured, Pending

### Community 137 - "CompoundFrame"
Cohesion: 0.25
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 143 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 146 - "OneShotStateMixin"
Cohesion: 0.07
Nodes (5): DoorInteraction, TriggerGateAccess, InteractWithDoorMixin, OneShotStateMixin, OneShotFixture

### Community 153 - "HandshakeHandler"
Cohesion: 0.11
Nodes (7): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, SessionManager

### Community 166 - ".stage"
Cohesion: 0.18
Nodes (4): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest, ChunkTerrainRestoreTest

### Community 179 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 181 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 183 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 188 - ".inspectExecutionFiles"
Cohesion: 0.29
Nodes (3): Retention, ExecutionFileInspection, Details

### Community 190 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 191 - "Publication"
Cohesion: 0.50
Nodes (4): Publication, ACTIVE, COMMITTING, RETIRED

## Knowledge Gaps
- **72 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+67 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 663 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **103 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldCommon`, `net.minecraft.world.level.chunk.LevelChunk`?**
  _High betweenness centrality (0.028) - this node is a cross-community bridge._
- **Are the 30 inferred relationships involving `CanonicalWriter` (e.g. with `.canonical()` and `.applyNextAtPausedTickTail()`) actually correct?**
  _`CanonicalWriter` has 30 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _72 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `CanonicalWriterTest` be split into smaller, more focused modules?**
  _Cohesion score 0.13333333333333333 - nodes in this community are weakly interconnected._
- **Why does `SyncManifest` connect `SyncManifest` to `net.minecraft.network.FriendlyByteBuf`, `net.minecraft.network.protocol.common.custom.CustomPacketPayload`, `SyncPackets`, `SyncAttemptTest`, `ClientSyncBridge`, `SyncFilePart`, `ServerSyncCoordinator.java`, `ManifestEntry`, `.roots`, `SyncAttempt`, `ServerSyncCoordinator`, `ExecutionSource`, `.reason`, `CoWorldPackets`, `list`, `assertequals`, `.revisionId`?**
  _High betweenness centrality (0.023) - this node is a cross-community bridge._
- **Should `TransferUnit` be split into smaller, more focused modules?**
  _Cohesion score 0.09056316590563165 - nodes in this community are weakly interconnected._
- **Should `CoWorldCommon` be split into smaller, more focused modules?**
  _Cohesion score 0.09420289855072464 - nodes in this community are weakly interconnected._