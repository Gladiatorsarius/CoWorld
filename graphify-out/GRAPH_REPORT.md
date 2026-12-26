# Graph Report - CoWorld  (2026-12-26)

## Corpus Check
- 297 files · ~181,182 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 4975 nodes · 17779 edges · 229 communities (111 shown, 118 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 1772 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `0c0dbd99`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- .revisionId
- TransferUnit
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
- .loadOrCreate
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
- PublishedLightGate
- SyncAttemptTest
- release_app.py
- AdapterManifestTest
- Delta sync
- FixedChunkCycleEnvelopeTest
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
- AdapterAccessorTest
- BorderBandIndexTest
- BrainCapture
- ExtraCapture
- OwnershipLedger
- VillagerBehaviorCapture
- ResidentChunkDeltaBindingTest
- FixedChunkCycleFactsTest
- CompletedCyclesTest
- Attempt
- .refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished
- .project
- EntityCaptureTest
- ScheduledTickCapture
- CacheDeclarationTest
- Position
- RedstoneSetGraph
- .roots
- OneShotFixture
- CycleEnvelopeCodecTest
- with
- SyncAttempt
- ServerSyncCoordinator
- .nextPart
- LedgerBackedArbitrationTest
- net.minecraft.world.level.ChunkPos
- .reason
- .stage
- InputWatermark
- .checkStandaloneData
- RngCaptureTest
- ResidentBorderBandCaptureTest.java
- GoalCoverage
- CompoundFrame
- CoWorldPacketsValidationTest
- CachePublisher
- .stage
- ChunkDeltaReceiver
- net.minecraft.world.level.chunk.LevelChunk
- release.yml
- ResidentChunkSourceDriver
- Snapshot adapter
- AdmittedDeltaTest
- InputDelivery
- CanonicalReaderTest
- CompletedCycles
- CoWorld release App rollout
- net.minecraft.resources.Identifier
- ArbitrationRoundReservationsTest.java
- map
- ResidentChunkLightBoundary.java
- plan
- stage
- SyncSendLedger
- org.spongepowered.asm.mixin.Mixin
- Bugs
- .committedBytes
- .captureSelector
- .stage
- Initial sync
- Raw
- BlockEventCapture
- ResidentChunkSourceOutputStagingTest
- .resolve
- .add
- .requireSamePlainMetadata
- Hosted release App pilot proposal, not started
- SensingCapture
- Scope
- SessionManager
- env
- CoWorld Handshake
- path
- check
- CanonicalWriter
- NavigationCapture
- CycleResendAdmissionTest
- CanonicalNbtTest
- org.junit.jupiter.api.Test
- RedstoneSetGraphTest
- uuid
- land
- Refusal
- InputScope
- SyncAllowance
- Reader
- VanillaObserverRearNotificationRuleTest
- OneShotAccess
- Technical Plan (Architecture)
- LightChunkGetter
- State
- Logging
- SnapshotEntityGraphTest
- .hash
- ChestInventoryRestore.java
- PathCapture
- CoWorldConfig
- FieldAccessor
- .writeValue
- TokenBucket
- InputFrontierBindingTest
- FixedChunkCycleRetentionTest
- VanillaObserverRuleTest
- testing.md
- .unsupported
- `random` compound
- .stage
- State
- net.minecraft.world.entity.LivingEntity
- .replaceAtPausedTickTail
- Offer

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 113 edges
2. `SyncManifest` - 94 edges
3. `ManifestEntry` - 83 edges
4. `TransferUnit` - 80 edges
5. `BrainCaptureTest` - 69 edges
6. `CompletedCycles` - 61 edges
7. `RuntimeArtifact` - 61 edges
8. `AdapterManifestTest` - 56 edges
9. `FieldAccessor` - 53 edges
10. `Chunk` - 52 edges

## Surprising Connections (you probably didn't know these)
- `Exchange` --references--> `CoWorldPackets`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Hello validation and cache handoff` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Packet and component responsibilities` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- ``subTickCount`` --references--> `TransferUnit`  [INFERRED]
  docs/adapter.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/types/TransferUnit.java

## Import Cycles
- None detected.

## Communities (229 total, 118 thin omitted)

### Community 1 - "TransferUnit"
Cohesion: 0.09
Nodes (18): TransferUnit, ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE (+10 more)

### Community 3 - "CoWorldCommon"
Cohesion: 0.14
Nodes (12): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server package, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create) (+4 more)

### Community 4 - "CompositeBehaviorMixin.java"
Cohesion: 0.11
Nodes (6): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.12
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

### Community 11 - "ResidentChunkDeltaBindingTest.java"
Cohesion: 0.08
Nodes (19): SlotState, ANDESITE, STONE, Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT (+11 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.10
Nodes (8): InputSnapshotCodec, Decoded, Limits, ValueCodec, InputSnapshotCodecTest, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

### Community 15 - "HelloTest"
Cohesion: 0.07
Nodes (4): Hello, Check, HelloTest, Wire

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
Cohesion: 0.12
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
Cohesion: 0.11
Nodes (5): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "ResidentBorderBandCaptureTest"
Cohesion: 0.20
Nodes (4): ResidentBorderBandCapture, Request, Identity, ResidentBorderBandCaptureTest

### Community 27 - "PingProber"
Cohesion: 0.14
Nodes (4): HandshakeHandler, PingProber, Echo, Pending

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 33 - "PublishedLightGate"
Cohesion: 0.11
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 35 - "SyncAttemptTest"
Cohesion: 0.15
Nodes (4): CachePins, WriteQueue, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 37 - "AdapterManifestTest"
Cohesion: 0.05
Nodes (9): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, SnapshotAdapter, Envelope (+1 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 41 - "Assignment"
Cohesion: 0.09
Nodes (11): CrossingPredictor, Assignment, OwnerLookup, Position, PlayerAuthorityTracker, StandbyChange, TickCompletion, TickStart (+3 more)

### Community 42 - "SyncManifest"
Cohesion: 0.07
Nodes (6): ManifestEntry, RuntimeArtifact, SyncManifest, ManifestEntryTest, SyncManifestTest, SyncWireTest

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
Cohesion: 0.19
Nodes (4): ArbitrationRoundReservations, Round, SubServer, ArbitrationRoundReservationsTest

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
Cohesion: 0.06
Nodes (13): ClientNetworkBridge, CoWorldClientClient, ClientSyncBridge, Play, Retention, ClientSettings, HelloSender, CoWorldLog (+5 more)

### Community 52 - "AdapterAccessorTest"
Cohesion: 0.11
Nodes (5): AdapterAccessor, MethodAccessor, Mismatch, AdapterAccessorTest, Fixture

### Community 54 - "BrainCapture"
Cohesion: 0.09
Nodes (6): BrainCapture, LiveMemories, Prepared, EntityMemoryCapture, Binding, MovementBehaviorCapture

### Community 56 - "OwnershipLedger"
Cohesion: 0.10
Nodes (23): OwnershipLedger, Abort, Attempt, Boundary, Chunk, Commit, Committed, FinalState (+15 more)

### Community 57 - "VillagerBehaviorCapture"
Cohesion: 0.16
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.16
Nodes (4): ResidentChunkDeltaBinding, Change, ChunkCatchUpSession, ResidentChunkDeltaBindingTest

### Community 59 - "FixedChunkCycleFactsTest"
Cohesion: 0.14
Nodes (3): Boundary, Facts, FixedChunkCycleFactsTest

### Community 61 - "Attempt"
Cohesion: 0.05
Nodes (25): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+17 more)

### Community 62 - ".refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished"
Cohesion: 0.28
Nodes (5): ChunkLightRestore, Layer, ChunkLightRestoreTest, LightChunkGetter, `extra` chunk metadata

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.09
Nodes (6): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 66 - "CacheDeclarationTest"
Cohesion: 0.10
Nodes (10): CacheDeclaration, CacheDeclarationTest, Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines (+2 more)

### Community 68 - "Position"
Cohesion: 0.11
Nodes (13): Bands, Position, UnsupportedDependency, DependencyRuleRegistry, Dependency, Node, NodeType, BLOCK (+5 more)

### Community 69 - "RedstoneSetGraph"
Cohesion: 0.14
Nodes (16): BorderBandIndex, Boundary, Chunk, Detection, Revision, Status, MISSING, RESOLVED (+8 more)

### Community 70 - ".roots"
Cohesion: 0.10
Nodes (14): ExecutionRoot, ExecutionSnapshot, ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher, Stamp (+6 more)

### Community 71 - "OneShotFixture"
Cohesion: 0.08
Nodes (3): DoorInteraction, OneShotCapture, OneShotFixture

### Community 72 - "CycleEnvelopeCodecTest"
Cohesion: 0.14
Nodes (6): Change, Target, CycleEnvelopeCodec, Envelope, Limits, CycleEnvelopeCodecTest

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.10
Nodes (12): Pin, ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE (+4 more)

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.18
Nodes (3): CoWorldServer, ServerSyncCoordinator, Session

### Community 76 - ".nextPart"
Cohesion: 0.08
Nodes (10): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+2 more)

### Community 77 - "LedgerBackedArbitrationTest"
Cohesion: 0.16
Nodes (4): LedgerBackedArbitration, MemberSample, Sample, LedgerBackedArbitrationTest

### Community 78 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.11
Nodes (11): SnapshotEntityGraph, Member, Row, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata (+3 more)

### Community 79 - ".reason"
Cohesion: 0.08
Nodes (4): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest, SyncAdmissionTest

### Community 80 - ".stage"
Cohesion: 0.09
Nodes (7): BlockSnapshotRestore, ChunkSectionRestore, ResidentChunkBiomeRestore, Change, BlockSnapshotRestoreTest, ChunkSectionRestoreTest, HolderOwner<>

### Community 83 - "RngCaptureTest"
Cohesion: 0.05
Nodes (11): RngCapture, Partition, Partitions, PartitionState, PositionRandom, State, ChunkSnapshotCaptureTest, RngCaptureTest (+3 more)

### Community 86 - "CompoundFrame"
Cohesion: 0.20
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 88 - "CachePublisher"
Cohesion: 0.13
Nodes (4): CachePublisher, SimpleFileVisitor<>, CachePublisherTest, CacheUsageTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.11
Nodes (15): ResidentChunkDeltaInstall, AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED (+7 more)

### Community 91 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.08
Nodes (17): Limits, ChunkSnapshotCapture, NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkBlockRestore, ResidentChunkSnapshotInstall (+9 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "ResidentChunkSourceDriver"
Cohesion: 0.14
Nodes (10): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+2 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.07
Nodes (27): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Encoding and restore, Entities and AI, `extra.block_events`, Fail-closed rules (+19 more)

### Community 96 - "InputDelivery"
Cohesion: 0.15
Nodes (11): InputDelivery, InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY (+3 more)

### Community 98 - "CompletedCycles"
Cohesion: 0.07
Nodes (23): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+15 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "net.minecraft.resources.Identifier"
Cohesion: 0.19
Nodes (5): SnapshotArmorStandRestore, BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest

### Community 103 - "ArbitrationRoundReservationsTest.java"
Cohesion: 0.14
Nodes (10): Coverage, COMPLETE, PARTIAL, UNBOUNDED, Kind, MOVEMENT, POTENTIAL_QC, SIGNAL (+2 more)

### Community 104 - "map"
Cohesion: 0.10
Nodes (5): FixedChunkCycleFacts, ScopeState, CHANGING, FIXED_ACTIVE, PAUSED

### Community 105 - "ResidentChunkLightBoundary.java"
Cohesion: 0.20
Nodes (3): ResidentChunkLightBoundary, Access, View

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
Nodes (15): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithDoorMixin, InteractWithMixin, PiglinAiMixin, RandomStrollMixin, SetEntityLookTargetMixin (+7 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 111 - ".committedBytes"
Cohesion: 0.18
Nodes (3): CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>

### Community 114 - ".stage"
Cohesion: 0.24
Nodes (3): ChunkTerrainRestore, Staged, ChunkTerrainRestoreTest

### Community 115 - "Initial sync"
Cohesion: 0.20
Nodes (10): Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync, Mod-state policy, Mods, config, runtime and world scope, Order, Purpose (+2 more)

### Community 120 - ".resolve"
Cohesion: 0.15
Nodes (10): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+2 more)

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - "Scope"
Cohesion: 0.10
Nodes (6): ChunkCatchUp, Boundary, Delta, Scope, ChunkCatchUpTest, ChunkDeltaReceiverTest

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
Cohesion: 0.05
Nodes (8): TpsGuard, CycleResendHistoryTest, CanonicalWriterTest, NativeScheduledTickBoundaryTest, ProtocolVersionTest, ChunkCatchUpSessionTest, TokenBucketTest, TpsGuardTest

### Community 138 - "uuid"
Cohesion: 0.06
Nodes (7): ProtocolVersion, SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart, SyncIdentity, CoWorldLog

### Community 140 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 141 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 142 - "InputScope"
Cohesion: 0.32
Nodes (3): InputScope, InputSequencer, Action

### Community 146 - "OneShotAccess"
Cohesion: 0.09
Nodes (7): OneShotAccess, AcquirePoiMixin, OneShotStateMixin, SetClosestHomeAsWalkTargetMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 147 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 149 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 150 - "Logging"
Cohesion: 0.29
Nodes (6): Levels, Logging, One logger per module, Rules, What goes at debug, What goes at normal

### Community 165 - "ChestInventoryRestore.java"
Cohesion: 0.16
Nodes (5): ChestInventoryRestore, Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks

### Community 180 - "FieldAccessor"
Cohesion: 0.05
Nodes (3): FieldAccessor, NativeScheduledTickBoundary, Timing

### Community 203 - "InputFrontierBindingTest"
Cohesion: 0.21
Nodes (5): InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest, ValueCodec<Chunk>

### Community 204 - "FixedChunkCycleRetentionTest"
Cohesion: 0.20
Nodes (3): FixedChunkCycleRetention, Result, FixedChunkCycleRetentionTest

### Community 208 - "`random` compound"
Cohesion: 0.40
Nodes (5): Capture and restore, Exact encoding, Partition model, `random` compound, Tests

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

### Community 215 - "Offer"
Cohesion: 0.23
Nodes (3): Offer, StopAttemptBinding, StopAttemptBindingTest

## Knowledge Gaps
- **97 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+92 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 732 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **118 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `CanonicalWriter` connect `CanonicalWriter` to `ExtraCapture`, `.refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished`, `ScheduledTickCapture`, `.put`, `CompoundFrame`, `net.minecraft.world.level.chunk.LevelChunk`, `ResidentChunkLightBoundary.java`, `BlockEventCapture`, `.add`, `path`, `org.junit.jupiter.api.Test`?**
  _High betweenness centrality (0.030) - this node is a cross-community bridge._
- **Are the 30 inferred relationships involving `CanonicalWriter` (e.g. with `.canonical()` and `.applyNextAtPausedTickTail()`) actually correct?**
  _`CanonicalWriter` has 30 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _97 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `TransferUnit` be split into smaller, more focused modules?**
  _Cohesion score 0.08666666666666667 - nodes in this community are weakly interconnected._
- **Why does `SyncManifest` connect `SyncManifest` to `.revisionId`, `net.minecraft.network.FriendlyByteBuf`, `assertequals`, `SyncAttemptTest`, `ClientSyncBridge`, `.roots`, `SyncAttempt`, `ServerSyncCoordinator`, `.nextPart`, `.reason`, `net.minecraft.resources.Identifier`, `path`, `uuid`?**
  _High betweenness centrality (0.023) - this node is a cross-community bridge._
- **Should `CoWorldCommon` be split into smaller, more focused modules?**
  _Cohesion score 0.13970588235294118 - nodes in this community are weakly interconnected._
- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldCommon`, `.refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished`, `ChestInventoryRestore.java`, ``random` compound`?**
  _High betweenness centrality (0.019) - this node is a cross-community bridge._