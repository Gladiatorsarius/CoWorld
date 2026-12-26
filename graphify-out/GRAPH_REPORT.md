# Graph Report - CoWorld  (2026-12-26)

## Corpus Check
- 299 files · ~181,743 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 4990 nodes · 17873 edges · 241 communities (115 shown, 126 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 1789 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `779d7889`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- SyncFilePart
- ClaimArbiterTest
- coremodel.md
- CoWorldCommon
- CompositeBehaviorMixin.java
- with
- BlockEntityCapture
- steps
- net.minecraft.nbt.CompoundTag
- Single implementation list
- Client server bootstrap
- ResidentChunkDeltaBindingTest.java
- Core model: live chunk simulation offloading
- CachePublisher
- InputSnapshotCodecTest
- HelloTest
- AGENTS.md
- pull_request_template.md
- Syncing order
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- Decline
- dry_run
- Border-only connection detection
- ResidentOutputCycleFactsTest
- Ownership handover
- BrainCaptureTest
- ResidentBorderBandCaptureTest
- PingProber
- CoWorld
- net.minecraft.network.FriendlyByteBuf
- RngCaptureTest
- assertequals
- SyncAttemptTest
- release_app.py
- .snapshotEnvelope
- Delta sync
- FixedChunkCycleEnvelopeTest
- arraylist
- Assignment
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- ArbitrationRoundReservationsTest
- Disconnect
- Server configuration
- Entity handover
- ClientSyncBridge
- .set
- Dependency
- BrainCapture
- ExtraCapture
- OwnershipLedger
- VillagerBehaviorCapture
- ResidentChunkDeltaBindingTest
- FixedChunkCycleFactsTest
- CompletedCyclesTest
- Attempt
- CycleEnvelopeCodec
- .project
- CoWorldLog
- ScheduledTickCapture
- .rejects
- .putInt
- Position
- RedstoneSetGraph
- .roots
- OneShotFixture
- CycleEnvelopeCodecTest
- with
- SyncAttempt
- ServerSyncCoordinator
- SyncAdmission
- LedgerBackedArbitrationTest
- net.minecraft.world.level.ChunkPos
- .reason
- .stage
- InputWatermark
- .checkStandaloneData
- State
- .get
- CompoundFrame
- CoWorldPacketsValidationTest
- .stagingPath
- .stage
- ChunkDeltaReceiver
- net.minecraft.world.level.chunk.LevelChunk
- release.yml
- ResidentChunkSourceDriver
- Snapshot adapter
- AdapterManifestTest
- InputReplayWindow
- Limits
- CompletedCycles
- CoWorld release App rollout
- BackgroundSyncQueueTest
- ObservedStopProjectionTest
- list
- ResidentChunkLightBoundary.java
- plan
- stage
- SyncSendLedger
- org.spongepowered.asm.mixin.Mixin
- Bugs
- ManifestBuilder
- AdapterManifestLoader
- .field
- .stage
- .installFirstAtPausedTickTail
- Raw
- BlockEventCapture
- ScheduledTickCaptureTest
- .resolve
- CanonicalWriter
- .requireSamePlainMetadata
- Hosted release App pilot proposal, not started
- SensingCapture
- Scope
- .buildManifest
- env
- CoWorld Handshake
- SyncWireTest
- check
- .end
- NavigationCapture
- CycleResendAdmissionTest
- CanonicalNbtTest
- org.junit.jupiter.api.Test
- RedstoneSetGraphTest
- ServerSyncCoordinator.java
- TransferUnit
- land
- Refusal
- InputScope
- SyncAllowance
- Reader
- VanillaObserverRearNotificationRuleTest
- OneShotStateMixin
- Technical Plan (Architecture)
- .loadManifest
- State
- OneShotStateMixin.java
- SnapshotEntityGraphTest
- ResidentChunkSourceTrack
- SourceHandoverFenceTest
- .accept
- CoWorldConfig
- NativeScheduledTickBoundary.java
- net.minecraft.util.RandomSource
- .writeValue
- TokenBucketTest
- InputFrontierBindingTest
- FixedChunkCycleRetentionTest
- VanillaObserverRuleTest
- testing.md
- RngCapture
- java.io.DataOutput
- .stage
- CanonicalReader
- State
- net.minecraft.world.entity.LivingEntity
- .replaceAtPausedTickTail
- .bind
- .project
- EntityMemoryCapture
- Partition
- TpsGuardTest
- Phase
- Phase
- ConnectionSendMixin.java
- ServerKeepAliveMixin.java
- Handshake
- State
- CancelStatus
- AdapterManifestException

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 113 edges
2. `SyncManifest` - 94 edges
3. `ManifestEntry` - 83 edges
4. `TransferUnit` - 82 edges
5. `BrainCaptureTest` - 69 edges
6. `CompletedCycles` - 61 edges
7. `RuntimeArtifact` - 61 edges
8. `AdapterManifestTest` - 56 edges
9. `FieldAccessor` - 53 edges
10. `Chunk` - 52 edges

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

## Communities (241 total, 126 thin omitted)

### Community 0 - "SyncFilePart"
Cohesion: 0.18
Nodes (3): SyncFilePart, ClientSyncReceiver, ClientSyncReceiverTest

### Community 1 - "ClaimArbiterTest"
Cohesion: 0.12
Nodes (13): ClaimArbiter, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner, Position (+5 more)

### Community 3 - "CoWorldCommon"
Cohesion: 0.09
Nodes (18): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server package, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create) (+10 more)

### Community 4 - "CompositeBehaviorMixin.java"
Cohesion: 0.17
Nodes (3): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.13
Nodes (3): BlockEntityCapture, PistonState, BlockEntityCaptureTest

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

### Community 11 - "ResidentChunkDeltaBindingTest.java"
Cohesion: 0.08
Nodes (19): SlotState, ANDESITE, STONE, Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT (+11 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - "CachePublisher"
Cohesion: 0.13
Nodes (3): CachePublisher, SimpleFileVisitor<>, SyncFailure

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.14
Nodes (5): InputSnapshotCodec, Decoded, Limits, ValueCodec, InputSnapshotCodecTest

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

### Community 19 - "net.minecraft.world.entity.ai.behavior.BehaviorControl"
Cohesion: 0.20
Nodes (4): CompositeBehaviorCapture, TimedBehaviorCapture, Slot, Timing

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
Cohesion: 0.09
Nodes (5): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "ResidentBorderBandCaptureTest"
Cohesion: 0.20
Nodes (3): ResidentBorderBandCapture, Request, ResidentBorderBandCaptureTest

### Community 27 - "PingProber"
Cohesion: 0.16
Nodes (4): HandshakeHandler, PingProber, Echo, Pending

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 35 - "SyncAttemptTest"
Cohesion: 0.15
Nodes (4): CachePins, WriteQueue, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 41 - "Assignment"
Cohesion: 0.08
Nodes (13): CrossingPredictor, Assignment, OwnerLookup, Position, LedgerOwnerLookup, PlayerAuthorityTracker, StandbyChange, TickCompletion (+5 more)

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

### Community 46 - "ArbitrationRoundReservationsTest"
Cohesion: 0.22
Nodes (4): ArbitrationRoundReservations, Round, Claimant, ArbitrationRoundReservationsTest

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
Cohesion: 0.09
Nodes (9): ClientNetworkBridge, CoWorldClientClient, ClientSyncBridge, Play, Retention, ClientSettings, HelloSender, ClientSyncBridgeTest (+1 more)

### Community 52 - ".set"
Cohesion: 0.11
Nodes (4): MethodAccessor, Mismatch, AdapterAccessorTest, Fixture

### Community 53 - "Dependency"
Cohesion: 0.09
Nodes (20): DependencyRuleRegistry, Coverage, COMPLETE, PARTIAL, UNBOUNDED, Dependency, Identity, Kind (+12 more)

### Community 54 - "BrainCapture"
Cohesion: 0.14
Nodes (3): BrainCapture, Prepared, MovementBehaviorCapture

### Community 56 - "OwnershipLedger"
Cohesion: 0.12
Nodes (16): OwnershipLedger, Abort, Attempt, Boundary, Chunk, Commit, Committed, FinalState (+8 more)

### Community 57 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.14
Nodes (5): ResidentChunkDeltaBinding, ResidentChunkDeltaInstall, Change, ChunkCatchUpSession, ResidentChunkDeltaBindingTest

### Community 59 - "FixedChunkCycleFactsTest"
Cohesion: 0.13
Nodes (3): Boundary, Facts, FixedChunkCycleFactsTest

### Community 61 - "Attempt"
Cohesion: 0.22
Nodes (6): SourceHandoverFence, Attempt, Boundary, Cancellation, Entry, Frontier

### Community 62 - "CycleEnvelopeCodec"
Cohesion: 0.16
Nodes (5): Change, Target, CycleEnvelopeCodec, Envelope, Limits

### Community 64 - "CoWorldLog"
Cohesion: 0.12
Nodes (5): CoWorldLog, CoWorldLog, CoWorldLog, CoWorldLogTest, Verified native shape

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.09
Nodes (6): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, NativeScheduledTickBoundaryTest

### Community 66 - ".rejects"
Cohesion: 0.09
Nodes (6): CacheDeclaration, ManifestEntry, CacheDeclarationTest, Check, ManifestEntryTest, 9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)

### Community 68 - "Position"
Cohesion: 0.17
Nodes (6): Bands, Position, UnsupportedDependency, VanillaObserverRearNotificationRule, VanillaObserverRule, StateResolver

### Community 69 - "RedstoneSetGraph"
Cohesion: 0.14
Nodes (17): BorderBandIndex, Boundary, Chunk, Detection, Revision, Status, MISSING, RESOLVED (+9 more)

### Community 70 - ".roots"
Cohesion: 0.14
Nodes (8): ExecutionRoot, ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture, ServerSyncCoordinatorTest

### Community 71 - "OneShotFixture"
Cohesion: 0.07
Nodes (3): DoorInteraction, OneShotCapture, OneShotFixture

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.09
Nodes (12): Pin, ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE (+4 more)

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.19
Nodes (3): CoWorldServer, ServerSyncCoordinator, Session

### Community 76 - "SyncAdmission"
Cohesion: 0.11
Nodes (9): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+1 more)

### Community 77 - "LedgerBackedArbitrationTest"
Cohesion: 0.16
Nodes (5): LedgerBackedArbitration, MemberSample, Sample, View, LedgerBackedArbitrationTest

### Community 78 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.10
Nodes (12): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows (+4 more)

### Community 79 - ".reason"
Cohesion: 0.10
Nodes (5): IdentityStore, RuntimeArtifactSelection, ExecutionSourceTest, IdentityStoreTest, RuntimeArtifactSelectionTest

### Community 80 - ".stage"
Cohesion: 0.10
Nodes (7): BlockSnapshotRestore, ChunkSectionRestore, ResidentChunkBiomeRestore, Change, BlockSnapshotRestoreTest, ChunkSectionRestoreTest, HolderOwner<>

### Community 83 - "State"
Cohesion: 0.13
Nodes (3): Partitions, PartitionState, State

### Community 86 - "CompoundFrame"
Cohesion: 0.23
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.14
Nodes (9): AdmittedDelta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt, Stalled (+1 more)

### Community 91 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.06
Nodes (14): ChestInventoryRestore, NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkBlockRestore, Changed, NativeSchedulerEligibility (+6 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "ResidentChunkSourceDriver"
Cohesion: 0.12
Nodes (10): ResidentChunkSourceDriver, Attempt, Baseline, CheckedUnchanged, Output, Pending, Sink, ResidentChunkSourceOutputStaging (+2 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.06
Nodes (36): Goal, Accessors and mixins, Block entities and pistons, Block entities: canonical data hygiene, Blocks restore staging, Boundary contract, Capture and restore, Encoding and restore (+28 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.15
Nodes (10): InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY, RETIRED (+2 more)

### Community 98 - "CompletedCycles"
Cohesion: 0.07
Nodes (28): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+20 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.26
Nodes (4): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest

### Community 105 - "ResidentChunkLightBoundary.java"
Cohesion: 0.06
Nodes (13): ChunkLightRestore, Layer, PublishedLightGate, Access, Busy, ResidentChunkLightBoundary, Access, View (+5 more)

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 109 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.08
Nodes (15): OneShotAccess, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, PiglinAiMixin, RandomStrollMixin, SetEntityLookTargetMixin (+7 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 111 - "ManifestBuilder"
Cohesion: 0.10
Nodes (10): SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>, ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher (+2 more)

### Community 114 - ".stage"
Cohesion: 0.22
Nodes (4): ChunkTerrainRestore, Staged, ChunkTerrainRestoreTest, `extra` chunk metadata

### Community 115 - ".installFirstAtPausedTickTail"
Cohesion: 0.14
Nodes (12): ResidentChunkSnapshotInstall, ExpectedBaseline, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync, Mod-state policy, Mods, config, runtime and world scope (+4 more)

### Community 120 - ".resolve"
Cohesion: 0.17
Nodes (10): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+2 more)

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - "Scope"
Cohesion: 0.08
Nodes (6): Boundary, Delta, Scope, ChunkCatchUpSessionTest, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 127 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 130 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 134 - "CycleResendAdmissionTest"
Cohesion: 0.18
Nodes (3): CycleResendHistory, Batch, CycleResendAdmissionTest

### Community 136 - "org.junit.jupiter.api.Test"
Cohesion: 0.08
Nodes (4): CycleResendHistoryTest, CanonicalWriterTest, ProtocolVersionTest, SyncAdmissionTest

### Community 138 - "ServerSyncCoordinator.java"
Cohesion: 0.04
Nodes (6): CoWorldDefaults, ProtocolVersion, SyncPackets, SyncAdmissionResult, SyncCacheStatus, CacheUsage

### Community 139 - "TransferUnit"
Cohesion: 0.18
Nodes (3): TransferUnit, Ranked, TransferUnitTest

### Community 140 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 141 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 142 - "InputScope"
Cohesion: 0.32
Nodes (4): InputDelivery, InputScope, InputSequencer, Action

### Community 146 - "OneShotStateMixin"
Cohesion: 0.12
Nodes (6): AcquirePoiMixin, OneShotStateMixin, SetClosestHomeAsWalkTargetMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 147 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 148 - ".loadManifest"
Cohesion: 0.23
Nodes (5): AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

### Community 149 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 164 - "ResidentChunkSourceTrack"
Cohesion: 0.17
Nodes (3): ResidentChunkSourceTrack, Started, CanonicalChunkHasherTest

### Community 203 - "InputFrontierBindingTest"
Cohesion: 0.27
Nodes (4): InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest

### Community 204 - "FixedChunkCycleRetentionTest"
Cohesion: 0.20
Nodes (3): FixedChunkCycleRetention, Result, FixedChunkCycleRetentionTest

### Community 208 - "java.io.DataOutput"
Cohesion: 0.14
Nodes (4): ValueCodec<Chunk>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

### Community 209 - ".stage"
Cohesion: 0.34
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 211 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 212 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 214 - ".replaceAtPausedTickTail"
Cohesion: 0.24
Nodes (3): ResidentChunkMetadataRestore, MapRows, ResidentChunkMetadataRestoreTest

### Community 217 - ".project"
Cohesion: 0.25
Nodes (3): StoppedReceipt, ObservedStopProjection, StopAttemptBinding

### Community 232 - "Phase"
Cohesion: 0.19
Nodes (9): Phase, PREPARING, READY, STOP_REQUESTED, STOPPED, ReservationStatus, ACTIVE, CANCELING (+1 more)

### Community 233 - "Phase"
Cohesion: 0.25
Nodes (8): Phase, ARMED, CANCEL_PENDING, CANCELED, OPEN, REVOKED, STOPPED, SUPPRESSED

### Community 236 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 238 - "State"
Cohesion: 0.33
Nodes (6): State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 239 - "CancelStatus"
Cohesion: 0.40
Nodes (5): CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED, NEEDS_NATIVE

## Knowledge Gaps
- **97 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+92 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 731 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **126 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `CanonicalWriter` connect `CanonicalWriter` to `ExtraCapture`, `ResidentChunkDeltaBindingTest`, `ScheduledTickCapture`, `.putInt`, `State`, `CompoundFrame`, `Limits`, `list`, `ResidentChunkLightBoundary.java`, `BlockEventCapture`, `ScheduledTickCaptureTest`, `.end`, `org.junit.jupiter.api.Test`, `ResidentChunkSourceTrack`?**
  _High betweenness centrality (0.030) - this node is a cross-community bridge._
- **Are the 30 inferred relationships involving `CanonicalWriter` (e.g. with `.canonical()` and `.applyNextAtPausedTickTail()`) actually correct?**
  _`CanonicalWriter` has 30 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _97 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ClaimArbiterTest` be split into smaller, more focused modules?**
  _Cohesion score 0.12188552188552189 - nodes in this community are weakly interconnected._
- **Why does `CacheDeclaration` connect `.rejects` to `HelloTest`, `net.minecraft.network.FriendlyByteBuf`, `assertequals`, `ClientSyncBridge`, `Technical Plan (Architecture)`, `Handshake`?**
  _High betweenness centrality (0.022) - this node is a cross-community bridge._
- **Should `CoWorldCommon` be split into smaller, more focused modules?**
  _Cohesion score 0.09420289855072464 - nodes in this community are weakly interconnected._
- **Why does `Syncing order` connect `Syncing order` to `coremodel.md`?**
  _High betweenness centrality (0.021) - this node is a cross-community bridge._