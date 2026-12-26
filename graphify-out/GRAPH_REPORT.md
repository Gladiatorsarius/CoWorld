# Graph Report - CoWorld  (2026-12-26)

## Corpus Check
- 260 files · ~154,225 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 4165 nodes · 14258 edges · 196 communities (100 shown, 96 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 1384 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `cd878deb`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- org.junit.jupiter.api.Test
- ClaimArbiterTest
- coremodel.md
- CoWorldCommon.java
- AdapterManifestTest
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
- HelloTest
- AGENTS.md
- pull_request_template.md
- Syncing order
- .get
- Decline
- dry_run
- Border-only connection detection
- EntityCaptureTest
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
- .snapshotEnvelope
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
- .reason
- BrainCapture
- ExtraCapture
- Boundary
- VillagerBehaviorCapture
- ResidentChunkDeltaBindingTest
- org.spongepowered.asm.mixin.Mixin
- OneShotFixture
- CanonicalNbtTest
- TriggerGateMixin.java
- InputWatermark
- net.minecraft.world.entity.Entity
- ScheduledTickCapture
- net.minecraft.world.level.chunk.LevelChunk
- .captureSelector
- RngCaptureTest
- .rejects
- .roots
- .prepare
- CompletedCycles
- with
- SyncAttempt
- CoWorldServer.java
- ExecutionSource
- SyncWireTest
- FieldAccessor
- ClientSyncReceiver
- NavigationCapture
- Limits
- BackgroundSyncQueueTest
- EntityCapture.java
- ChestInventoryRestore.java
- CoWorldPacketsValidationTest
- ChunkSectionRestoreTest
- Partitions
- .stagingPath
- SyncAllowance
- ChunkDeltaReceiver
- .loadManifest
- release.yml
- ChunkCatchUpSession
- Snapshot adapter
- AdmittedDeltaTest
- GoalCoverage
- CachePublisher
- AdapterAccessorTest
- CoWorld release App rollout
- State
- net.minecraft.world.level.ChunkPos
- .restore
- plan
- stage
- SyncSendLedger
- ServerSyncCoordinator.java
- Bugs
- AdapterManifestLoader.java
- .checkStandaloneData
- PublishedLightGate
- SetEntityLookTargetSometimesMixin.java
- Handshake
- .stage
- BlockEventCapture
- ScheduledTickCaptureTest
- .resolve
- .add
- net.minecraft.world.entity.ai.Brain
- Hosted release App pilot proposal, not started
- SensingCapture
- CoWorldLog
- net.minecraft.nbt.Tag
- CoWorldConfig
- Technical Plan (Architecture)
- ManifestBuilder
- net.minecraft.util.RandomSource
- CanonicalWriter
- State
- CycleResendHistory
- .project
- CompoundFrame
- CompletedCyclesTest
- Chunk
- CoWorld Handshake
- net.minecraft.world.level.levelgen.Heightmap
- NativeScheduledTickBoundary.java
- OneShotAccess
- java.nio.file.FileVisitResult
- TpsGuardTest
- PathCapture
- Alternatives Considered
- NativeTailCapture
- .hash
- Refusal
- Admission
- CoWorldLog
- .register
- SyncAdmission
- .read
- env
- check
- .inspectExecutionFiles
- land
- .WriteQueue
- AdapterManifestException
- TokenBucket
- Publication
- CachePinsTest

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 113 edges
2. `SyncManifest` - 94 edges
3. `ManifestEntry` - 83 edges
4. `BrainCaptureTest` - 69 edges
5. `RuntimeArtifact` - 61 edges
6. `AdapterManifestTest` - 56 edges
7. `CompletedCycles` - 54 edges
8. `FieldAccessor` - 53 edges
9. `TransferUnit` - 53 edges
10. `SyncFilePart` - 51 edges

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

## Communities (196 total, 96 thin omitted)

### Community 0 - "org.junit.jupiter.api.Test"
Cohesion: 0.09
Nodes (4): CycleResendHistoryTest, CanonicalWriterTest, ProtocolVersionTest, TokenBucketTest

### Community 1 - "ClaimArbiterTest"
Cohesion: 0.11
Nodes (15): ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner (+7 more)

### Community 3 - "CoWorldCommon.java"
Cohesion: 0.10
Nodes (18): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server package, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create) (+10 more)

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
Cohesion: 0.10
Nodes (21): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+13 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Same-process mod environment, Start conditions, TPS guard

### Community 11 - "ResidentChunkDeltaBindingTest.java"
Cohesion: 0.08
Nodes (19): SlotState, ANDESITE, STONE, Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT (+11 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - ".loadOrCreate"
Cohesion: 0.18
Nodes (3): IdentityStore, SyncIdentity, IdentityStoreTest

### Community 14 - "OwnershipLedgerTest"
Cohesion: 0.12
Nodes (21): OwnershipLedger, Abort, Attempt, Boundary, Chunk, Commit, Committed, FinalState (+13 more)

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

### Community 19 - ".get"
Cohesion: 0.18
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

### Community 20 - "Decline"
Cohesion: 0.13
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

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
Nodes (5): Prepared, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, TestBrain

### Community 26 - "BorderBandIndex"
Cohesion: 0.05
Nodes (40): BorderBandIndex, Bands, Boundary, Chunk, Detection, Position, Revision, Status (+32 more)

### Community 27 - "PingProber"
Cohesion: 0.08
Nodes (10): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber, Echo (+2 more)

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 33 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.30
Nodes (3): VisibilityMemoryAccess, SetHiddenStateMixin, VisibilityMemoryMixin

### Community 34 - "net.minecraft.world.entity.ai.behavior.BehaviorControl"
Cohesion: 0.14
Nodes (5): AcquirePoiMixin, SetClosestHomeAsWalkTargetMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 41 - "ResidentChunkSourceDriver"
Cohesion: 0.18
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
Cohesion: 0.14
Nodes (5): ClientSyncBridge, Play, Retention, ClientSyncBridgeTest, Link

### Community 52 - "SyncFilePart"
Cohesion: 0.06
Nodes (4): SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart

### Community 53 - ".reason"
Cohesion: 0.09
Nodes (4): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest, SyncAdmissionTest

### Community 56 - "Boundary"
Cohesion: 0.08
Nodes (5): Boundary, Scope, ChunkCatchUpSessionTest, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 57 - "VillagerBehaviorCapture"
Cohesion: 0.16
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.20
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.08
Nodes (13): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetWalkTargetFromBlockMemoryMixin, SetWalkTargetFromLookTargetMixin (+5 more)

### Community 62 - "TriggerGateMixin.java"
Cohesion: 0.15
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 63 - "InputWatermark"
Cohesion: 0.09
Nodes (16): InputDelivery, InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY (+8 more)

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.12
Nodes (6): ChunkSnapshotCapture, NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest

### Community 66 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.06
Nodes (19): ChunkTerrainRestore, Staged, ResidentChunkBlockRestore, ResidentChunkSourceTrack, Started, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows (+11 more)

### Community 68 - "RngCaptureTest"
Cohesion: 0.19
Nodes (3): RngCaptureTest, LegacyRandomSource, LegacyRandomSource

### Community 69 - ".rejects"
Cohesion: 0.09
Nodes (6): CacheDeclaration, ManifestEntry, CacheDeclarationTest, Check, ManifestEntryTest, 9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)

### Community 70 - ".roots"
Cohesion: 0.16
Nodes (7): ExecutionRoot, ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 72 - "CompletedCycles"
Cohesion: 0.12
Nodes (8): CompletedCycles, Boundary, Candidate, Change, Group, Header, Pending, Target

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.13
Nodes (6): Pin, SyncAttempt, Guard, PreparedRevision, Transport, VerifiedRevision

### Community 75 - "CoWorldServer.java"
Cohesion: 0.12
Nodes (5): CoWorldServer, CoWorldLog, ServerSyncCoordinator, Session, ServerSyncCoordinatorTest

### Community 76 - "ExecutionSource"
Cohesion: 0.16
Nodes (3): ExecutionSource, FrozenExecutionSource, PartSource

### Community 78 - "FieldAccessor"
Cohesion: 0.12
Nodes (4): AdapterAccessor, FieldAccessor, Mismatch, Timing

### Community 81 - "Limits"
Cohesion: 0.06
Nodes (11): CanonicalReader, Limits, ChunkLightRestore, Layer, ResidentChunkLightBoundary, Access, View, CanonicalReaderTest (+3 more)

### Community 82 - "BackgroundSyncQueueTest"
Cohesion: 0.26
Nodes (4): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest

### Community 86 - "ChunkSectionRestoreTest"
Cohesion: 0.15
Nodes (5): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, ChunkSectionRestoreTest, HolderOwner<>

### Community 87 - "Partitions"
Cohesion: 0.14
Nodes (4): Partition, Partitions, PartitionState, PositionRandom

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.17
Nodes (9): AdmittedDelta, Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt (+1 more)

### Community 91 - ".loadManifest"
Cohesion: 0.26
Nodes (5): AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "ChunkCatchUpSession"
Cohesion: 0.09
Nodes (17): ResidentChunkSnapshotInstall, ExpectedBaseline, ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED, RETIRED, Deterministic chunk order (+9 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.07
Nodes (32): BlockSnapshotRestoreTest, Goal, Accessors and mixins, Block entities and pistons, Block entities: canonical data hygiene, Blocks restore staging, Boundary contract, Encoding and restore (+24 more)

### Community 98 - "AdapterAccessorTest"
Cohesion: 0.16
Nodes (3): MethodAccessor, AdapterAccessorTest, Fixture

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 104 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.06
Nodes (5): ResidentChunkDeltaInstall, ChunkCatchUp, TransferUnit, ChunkSnapshotCaptureTest, TransferUnitTest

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

### Community 116 - ".stage"
Cohesion: 0.17
Nodes (4): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest, ChunkTerrainRestoreTest

### Community 120 - ".resolve"
Cohesion: 0.15
Nodes (10): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+2 more)

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - "CoWorldLog"
Cohesion: 0.11
Nodes (9): CoWorldClientClient, CoWorldLog, CoWorldLogTest, Capture and restore, Exact encoding, Partition model, `random` compound, Tests (+1 more)

### Community 126 - "net.minecraft.nbt.Tag"
Cohesion: 0.13
Nodes (4): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row

### Community 128 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 129 - "ManifestBuilder"
Cohesion: 0.16
Nodes (7): ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher, Stamp, UnsupportedEntryException

### Community 131 - "CanonicalWriter"
Cohesion: 0.13
Nodes (3): BlockCapture, CanonicalWriter, BlockCaptureTest

### Community 132 - "State"
Cohesion: 0.33
Nodes (6): State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 137 - "CompoundFrame"
Cohesion: 0.23
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 141 - "Chunk"
Cohesion: 0.28
Nodes (4): BaselineFence, Chunk, Frontier, History

### Community 143 - "CoWorld Handshake"
Cohesion: 0.17
Nodes (12): Additional Resources, CoWorld Handshake, Detailed Implementation Plan, Future Improvements, Goals, Non-Functional Requirements, Non-Goals, Open Questions (+4 more)

### Community 144 - "net.minecraft.world.level.levelgen.Heightmap"
Cohesion: 0.22
Nodes (3): ResidentChunkMetadataRestore, MapRows, ResidentChunkMetadataRestoreTest

### Community 146 - "OneShotAccess"
Cohesion: 0.13
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 147 - "java.nio.file.FileVisitResult"
Cohesion: 0.18
Nodes (5): SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>

### Community 150 - "Alternatives Considered"
Cohesion: 0.33
Nodes (6): Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered

### Community 153 - "NativeTailCapture"
Cohesion: 0.30
Nodes (4): NativeTailCapture, Cancellation, Captured, Pending

### Community 165 - "Refusal"
Cohesion: 0.19
Nodes (13): BaselineInputFloors, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET, MISSING_EXPECTATION (+5 more)

### Community 166 - "Admission"
Cohesion: 0.15
Nodes (12): Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE, INVALID (+4 more)

### Community 168 - ".register"
Cohesion: 0.27
Nodes (3): ClientNetworkBridge, ClientSettings, HelloSender

### Community 169 - "SyncAdmission"
Cohesion: 0.20
Nodes (6): SyncAdmission, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 179 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 180 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 183 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 189 - "Publication"
Cohesion: 0.50
Nodes (4): Publication, ACTIVE, COMMITTING, RETIRED

## Knowledge Gaps
- **80 isolated node(s):** `DUPLICATE_EXPECTATION`, `UNEXPECTED_CHUNK`, `MISSING_EXPECTATION`, `MISSING_WATERMARK`, `FOREIGN_TARGET` (+75 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 665 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **96 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `CanonicalWriter` connect `CanonicalWriter` to `org.junit.jupiter.api.Test`, `ExtraCapture`, `ScheduledTickCapture`, `Limits`, `ChunkDeltaReceiver`, `net.minecraft.world.level.ChunkPos`, `BlockEventCapture`, `.add`, `.put`, `CompoundFrame`?**
  _High betweenness centrality (0.029) - this node is a cross-community bridge._
- **Are the 30 inferred relationships involving `CanonicalWriter` (e.g. with `.canonical()` and `.applyNextAtPausedTickTail()`) actually correct?**
  _`CanonicalWriter` has 30 INFERRED edges - model-reasoned connections that need verification._
- **What connects `DUPLICATE_EXPECTATION`, `UNEXPECTED_CHUNK`, `MISSING_EXPECTATION` to the rest of the system?**
  _80 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `org.junit.jupiter.api.Test` be split into smaller, more focused modules?**
  _Cohesion score 0.08521303258145363 - nodes in this community are weakly interconnected._
- **Why does `SyncManifest` connect `SyncManifest` to `net.minecraft.network.FriendlyByteBuf`, `SyncAttemptTest`, `ClientSyncBridge`, `SyncFilePart`, `.rejects`, `.roots`, `SyncAttempt`, `CoWorldServer.java`, `ExecutionSource`, `ClientSyncReceiver`, `net.minecraft.world.level.ChunkPos`, `ServerSyncCoordinator.java`, `net.minecraft.nbt.CompoundTag`, `SyncAdmission`?**
  _High betweenness centrality (0.028) - this node is a cross-community bridge._
- **Should `ClaimArbiterTest` be split into smaller, more focused modules?**
  _Cohesion score 0.11338398597311514 - nodes in this community are weakly interconnected._
- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldCommon.java`, `net.minecraft.world.level.chunk.LevelChunk`, `CoWorldLog`?**
  _High betweenness centrality (0.026) - this node is a cross-community bridge._