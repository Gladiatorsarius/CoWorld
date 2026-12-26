# Graph Report - CoWorld  (2026-12-26)

## Corpus Check
- 285 files · ~172,321 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 4739 nodes · 16843 edges · 228 communities (104 shown, 124 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 1675 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `bc8880df`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- RuntimeArtifactSelectionTest.java
- net.minecraft.resources.Identifier
- coremodel.md
- coworldlog
- CompositeBehaviorMixin.java
- with
- BlockEntityCapture
- steps
- net.minecraft.world.entity.Entity
- Single implementation list
- Client server bootstrap
- ResidentChunkDeltaBindingTest.java
- Core model: live chunk simulation offloading
- .loadOrCreate
- .bind
- net.minecraft.network.FriendlyByteBuf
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
- .stage
- PingProber
- CoWorld
- CoWorldPackets
- net.minecraft.world.entity.LivingEntity
- EntityCaptureTest
- SyncAttemptTest
- release_app.py
- .snapshotEnvelope
- Delta sync
- FixedChunkCycleEnvelopeTest
- net.minecraft.nbt.CompoundTag
- NativeTailCapture
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- GoalCoverage
- Disconnect
- Server configuration
- Entity handover
- ArbitrationRoundReservationsTest.java
- ClientSyncBridge
- ClientNetworkBridge.java
- .band
- BrainCapture
- ExtraCapture
- Partitions
- VillagerBehaviorCapture
- ResidentChunkDeltaBindingTest
- FixedChunkCycleFactsTest
- .restore
- Attempt
- PublishedLightGate
- .project
- AdapterManifestTest
- ScheduledTickCapture
- CacheDeclarationTest
- .captureSelector
- Position
- BorderBandIndex
- .reason
- OneShotFixture
- CycleEnvelopeCodecTest
- with
- SyncAttempt
- CoWorldServer.java
- SyncAdmission
- LedgerBackedArbitrationTest
- net.minecraft.world.level.ChunkPos
- .revisionId
- VanillaObserverRuleTest
- RedstoneSetGraphTest
- .checkStandaloneData
- RngCaptureTest
- SyncWireTest
- .captureAtTickTail
- AdapterManifestLoader.java
- .accepts
- CachePublisher
- ServerSyncCoordinator.java
- ChunkDeltaReceiver
- net.minecraft.world.level.chunk.LevelChunk
- release.yml
- ResidentChunkSourceDriver
- Snapshot adapter
- AdmittedDeltaTest
- RedstoneSetGraph
- Limits
- CompletedCycles
- CoWorld release App rollout
- BackgroundSyncQueueTest
- .restoreFlagAtPausedTickTail
- .loadManifest
- plan
- stage
- SyncSendLedger
- org.spongepowered.asm.mixin.Mixin
- Bugs
- CompletedCyclesTest
- ResidentChunkSourceOutputStagingTest
- AdapterAccessorTest
- CanonicalReader
- Alternatives Considered
- Raw
- BlockEventCapture
- FixedChunkCycleRetentionTest
- .resolve
- CanonicalWriter
- .stage
- Hosted release App pilot proposal, not started
- SensingCapture
- Scope
- CycleEnvelopeCodec
- env
- CoWorld Handshake
- ManifestBuilder
- check
- .end
- SyncAllowance
- CycleResendAdmissionTest
- CanonicalNbtTest
- org.junit.jupiter.api.Test
- CompoundFrame
- assertequals
- .replaceAtPausedTickTail
- land
- java.util.function.BooleanSupplier
- ObservedStopProjectionTest
- DependencyRuleRegistry
- Reader
- NavigationCapture
- OneShotStateMixin.java
- Technical Plan (Architecture)
- TpsGuardTest
- AdapterManifestException
- net.minecraft.util.RandomSource
- SnapshotEntityGraphTest
- .hash
- EntityMemoryCapture
- PathCapture
- CoWorldConfig
- SourceHandoverFenceTest
- testing.md
- ResidentChunkLightBoundary
- TokenBucketTest
- .refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished
- .project
- .field
- CoWorldLog
- ChunkCatchUpTest.java
- net.minecraft.network.protocol.common.custom.CustomPacketPayload
- .requireSamePlainMetadata
- Phase
- RngCapture
- LightChunkGetter
- PositionRandom
- CancelStatus
- Handshake
- State
- `extra.block_events`
- .declinesUnknownLegacySubclass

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
10. `LedgerBackedArbitrationTest` - 52 edges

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

## Communities (228 total, 124 thin omitted)

### Community 1 - "net.minecraft.resources.Identifier"
Cohesion: 0.08
Nodes (18): TransferUnit, ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE (+10 more)

### Community 3 - "coworldlog"
Cohesion: 0.09
Nodes (19): CoWorldClientClient, CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server package (+11 more)

### Community 4 - "CompositeBehaviorMixin.java"
Cohesion: 0.09
Nodes (6): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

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
Cohesion: 0.09
Nodes (22): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+14 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Same-process mod environment, Start conditions, TPS guard

### Community 11 - "ResidentChunkDeltaBindingTest.java"
Cohesion: 0.11
Nodes (13): SlotState, ANDESITE, STONE, Kind, ALREADY_APPLIED, ALREADY_BUFFERED, BLOCKED, BUFFERED (+5 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - ".loadOrCreate"
Cohesion: 0.18
Nodes (3): IdentityStore, SyncIdentity, IdentityStoreTest

### Community 15 - "net.minecraft.network.FriendlyByteBuf"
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
Cohesion: 0.20
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

### Community 20 - "Decline"
Cohesion: 0.12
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
Nodes (6): Prepared, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - ".stage"
Cohesion: 0.11
Nodes (6): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, BlockSnapshotRestoreTest, ChunkSectionRestoreTest, HolderOwner<>

### Community 27 - "PingProber"
Cohesion: 0.08
Nodes (10): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber, Echo (+2 more)

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 33 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 35 - "SyncAttemptTest"
Cohesion: 0.16
Nodes (4): CachePins, WriteQueue, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 41 - "NativeTailCapture"
Cohesion: 0.17
Nodes (5): NativeTailCapture, Cancellation, Captured, Pending, CoWorldLog

### Community 42 - "SyncManifest"
Cohesion: 0.10
Nodes (5): ManifestEntry, RuntimeArtifact, SyncManifest, ManifestEntryTest, SyncManifestTest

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
Cohesion: 0.15
Nodes (5): ClientSyncBridge, Play, Retention, ClientSyncBridgeTest, Link

### Community 52 - "ClientNetworkBridge.java"
Cohesion: 0.12
Nodes (5): ClientNetworkBridge, ClientSettings, HelloSender, CoWorldDefaults, ProtocolVersion

### Community 53 - ".band"
Cohesion: 0.15
Nodes (7): Coverage, COMPLETE, PARTIAL, UNBOUNDED, Identity, BorderBandIndexTest, BorderRuleFixtures

### Community 54 - "BrainCapture"
Cohesion: 0.12
Nodes (3): BrainCapture, LiveMemories, MovementBehaviorCapture

### Community 56 - "Partitions"
Cohesion: 0.17
Nodes (3): Partition, Partitions, PartitionState

### Community 57 - "VillagerBehaviorCapture"
Cohesion: 0.18
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.13
Nodes (5): ResidentChunkDeltaBinding, ResidentChunkDeltaInstall, Change, ChunkCatchUpSession, ResidentChunkDeltaBindingTest

### Community 59 - "FixedChunkCycleFactsTest"
Cohesion: 0.13
Nodes (4): Boundary, ResidentOutputCycleFacts, Facts, FixedChunkCycleFactsTest

### Community 61 - "Attempt"
Cohesion: 0.22
Nodes (6): SourceHandoverFence, Attempt, Boundary, Cancellation, Entry, Frontier

### Community 62 - "PublishedLightGate"
Cohesion: 0.13
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 63 - ".project"
Cohesion: 0.05
Nodes (32): InputDelivery, InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY (+24 more)

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.09
Nodes (6): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 68 - "Position"
Cohesion: 0.18
Nodes (6): Bands, Position, UnsupportedDependency, Rule, VanillaObserverRule, StateResolver

### Community 69 - "BorderBandIndex"
Cohesion: 0.19
Nodes (11): BorderBandIndex, Detection, Status, MISSING, RESOLVED, STALE, UNSUPPORTED, WORLD_UNSUPPORTED (+3 more)

### Community 70 - ".reason"
Cohesion: 0.12
Nodes (8): ExecutionRoot, ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, SyncAdmissionTest, Fixture

### Community 71 - "OneShotFixture"
Cohesion: 0.07
Nodes (3): DoorInteraction, OneShotCapture, OneShotFixture

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.10
Nodes (12): Pin, ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE (+4 more)

### Community 75 - "CoWorldServer.java"
Cohesion: 0.13
Nodes (4): CoWorldServer, ServerSyncCoordinator, Session, ServerSyncCoordinatorTest

### Community 76 - "SyncAdmission"
Cohesion: 0.09
Nodes (10): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+2 more)

### Community 77 - "LedgerBackedArbitrationTest"
Cohesion: 0.05
Nodes (34): ArbitrationRoundReservations, Round, LedgerBackedArbitration, MemberSample, Sample, OwnershipLedger, Abort, Attempt (+26 more)

### Community 78 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.09
Nodes (12): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows (+4 more)

### Community 85 - ".captureAtTickTail"
Cohesion: 0.15
Nodes (8): BlockCapture, ChunkSnapshotCapture, ResidentChunkSnapshotInstall, ExpectedBaseline, Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks

### Community 88 - "CachePublisher"
Cohesion: 0.12
Nodes (3): CachePublisher, CachePublisherTest, CacheUsageTest

### Community 89 - "ServerSyncCoordinator.java"
Cohesion: 0.07
Nodes (3): SyncPackets, SyncAdmissionResult, SyncFilePart

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.12
Nodes (14): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED, ChunkDeltaReceiver (+6 more)

### Community 91 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.05
Nodes (12): FieldAccessor, ChestInventoryRestore, NativeScheduledTickBoundary, ResidentChunkBlockRestore, NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS (+4 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "ResidentChunkSourceDriver"
Cohesion: 0.14
Nodes (9): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Pending, Sink, ResidentChunkSourceOutputStaging (+1 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.09
Nodes (23): Goal, Accessors and mixins, Block entities and pistons, Entities and AI, Fail-closed rules, Goal-class coverage, Identity and versioning, Labels used in this document (+15 more)

### Community 96 - "RedstoneSetGraph"
Cohesion: 0.43
Nodes (4): Boundary, Chunk, Revision, RedstoneSetGraph

### Community 98 - "CompletedCycles"
Cohesion: 0.06
Nodes (26): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+18 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 103 - ".restoreFlagAtPausedTickTail"
Cohesion: 0.47
Nodes (3): ChunkLightRestore, Layer, `extra` chunk metadata

### Community 105 - ".loadManifest"
Cohesion: 0.25
Nodes (5): AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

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
Cohesion: 0.06
Nodes (20): OneShotAccess, AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, OneShotStateMixin, PiglinAiMixin (+12 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 113 - "AdapterAccessorTest"
Cohesion: 0.10
Nodes (5): AdapterAccessor, MethodAccessor, Mismatch, AdapterAccessorTest, Fixture

### Community 115 - "Alternatives Considered"
Cohesion: 0.33
Nodes (6): Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered

### Community 119 - "FixedChunkCycleRetentionTest"
Cohesion: 0.20
Nodes (3): FixedChunkCycleRetention, Result, FixedChunkCycleRetentionTest

### Community 120 - ".resolve"
Cohesion: 0.15
Nodes (10): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+2 more)

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - "Scope"
Cohesion: 0.11
Nodes (5): Boundary, Delta, Scope, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 126 - "CycleEnvelopeCodec"
Cohesion: 0.13
Nodes (6): Candidate, Change, Target, CycleEnvelopeCodec, Envelope, Limits

### Community 127 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 128 - "CoWorld Handshake"
Cohesion: 0.17
Nodes (12): Additional Resources, CoWorld Handshake, Detailed Implementation Plan, Future Improvements, Goals, Non-Functional Requirements, Non-Goals, Open Questions (+4 more)

### Community 129 - "ManifestBuilder"
Cohesion: 0.08
Nodes (12): SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<> (+4 more)

### Community 130 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 134 - "CycleResendAdmissionTest"
Cohesion: 0.19
Nodes (3): CycleResendHistory, Batch, CycleResendAdmissionTest

### Community 136 - "org.junit.jupiter.api.Test"
Cohesion: 0.07
Nodes (5): CycleResendHistoryTest, CanonicalWriterTest, ProtocolVersionTest, ChunkCatchUpSessionTest, ExecutionSourceTest

### Community 137 - "CompoundFrame"
Cohesion: 0.23
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 139 - ".replaceAtPausedTickTail"
Cohesion: 0.10
Nodes (7): ChunkHeightmapRestore, Layer, ResidentChunkMetadataRestore, MapRows, ChunkHeightmapRestoreTest, ChunkTerrainRestoreTest, ResidentChunkMetadataRestoreTest

### Community 140 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 143 - "DependencyRuleRegistry"
Cohesion: 0.16
Nodes (12): DependencyRuleRegistry, Dependency, Kind, MOVEMENT, POTENTIAL_QC, SIGNAL, STRUCTURAL, UPDATE (+4 more)

### Community 147 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 182 - "ResidentChunkLightBoundary"
Cohesion: 0.29
Nodes (3): ResidentChunkLightBoundary, Access, View

### Community 204 - ".project"
Cohesion: 0.25
Nodes (3): StoppedReceipt, ObservedStopProjection, StopAttemptBinding

### Community 206 - "CoWorldLog"
Cohesion: 0.10
Nodes (9): CoWorldLog, CoWorldLog, CoWorldLogTest, Capture and restore, Exact encoding, Partition model, `random` compound, Tests (+1 more)

### Community 207 - "ChunkCatchUpTest.java"
Cohesion: 0.29
Nodes (6): Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT, WRONG_SCOPE

### Community 210 - "Phase"
Cohesion: 0.25
Nodes (8): Phase, ARMED, CANCEL_PENDING, CANCELED, OPEN, REVOKED, STOPPED, SUPPRESSED

### Community 215 - "CancelStatus"
Cohesion: 0.40
Nodes (5): CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED, NEEDS_NATIVE

### Community 217 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 218 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 219 - "`extra.block_events`"
Cohesion: 0.50
Nodes (4): Boundary contract, Encoding and restore, `extra.block_events`, Verified native shape

## Knowledge Gaps
- **97 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+92 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 725 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **124 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `CanonicalWriter` connect `CanonicalWriter` to `BlockEntityCapture`, `ExtraCapture`, `ResidentChunkDeltaBindingTest`, `ScheduledTickCapture`, `.captureAtTickTail`, `Limits`, `list`, `BlockEventCapture`, `.stage`, `.end`, `org.junit.jupiter.api.Test`, `CompoundFrame`, `java.util.function.BooleanSupplier`, `.refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished`?**
  _High betweenness centrality (0.029) - this node is a cross-community bridge._
- **Are the 30 inferred relationships involving `CanonicalWriter` (e.g. with `.canonical()` and `.applyNextAtPausedTickTail()`) actually correct?**
  _`CanonicalWriter` has 30 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _97 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `net.minecraft.resources.Identifier` be split into smaller, more focused modules?**
  _Cohesion score 0.08081104907434616 - nodes in this community are weakly interconnected._
- **Why does `SyncManifest` connect `SyncManifest` to `net.minecraft.resources.Identifier`, `net.minecraft.network.FriendlyByteBuf`, `CoWorldPackets`, `SyncAttemptTest`, `ClientSyncBridge`, `.reason`, `SyncAttempt`, `CoWorldServer.java`, `SyncAdmission`, `.revisionId`, `ServerSyncCoordinator.java`, `assertequals`, `net.minecraft.network.protocol.common.custom.CustomPacketPayload`?**
  _High betweenness centrality (0.025) - this node is a cross-community bridge._
- **Should `coworldlog` be split into smaller, more focused modules?**
  _Cohesion score 0.0873015873015873 - nodes in this community are weakly interconnected._
- **Why does `CacheDeclaration` connect `CacheDeclarationTest` to `Single implementation list`, `net.minecraft.network.FriendlyByteBuf`, `CoWorldPackets`, `SyncManifest`, `ClientNetworkBridge.java`, `Technical Plan (Architecture)`, `Handshake`?**
  _High betweenness centrality (0.022) - this node is a cross-community bridge._