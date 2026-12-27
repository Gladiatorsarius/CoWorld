# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 403 files · ~265,840 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 7274 nodes · 27968 edges · 331 communities (147 shown, 184 thin omitted)
- Extraction: 91% EXTRACTED · 9% INFERRED · 0% AMBIGUOUS · INFERRED: 2642 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `2dc144d0`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- ResidentBorderBandCaptureTest
- org.spongepowered.asm.mixin.Mixin
- coremodel.md
- CoWorldCommon
- LedgerBackedArbitrationTest
- with
- BlockEntityCapture
- steps
- Frontier
- Single implementation list
- Client server bootstrap
- ResidentChunkDeltaBindingTest.java
- Core model: live chunk simulation offloading
- CacheUseIndex
- InputSnapshotCodecTest
- HelloTest
- AGENTS.md
- pull_request_template.md
- Syncing order
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- Decline
- dry_run
- Border-only connection detection
- .unsupported
- Ownership handover
- BrainCaptureTest
- AdapterManifestLoader
- PingProber
- CoWorld
- VanillaConductorRuleTest
- VanillaQuasiConnectivityRuleTest
- TopologyChangeDecisionTest
- SyncAttemptTest
- release_app.py
- net.minecraft.network.protocol.common.custom.CustomPacketPayload
- Delta sync
- .reason
- net.minecraft.world.level.ChunkPos
- Assignment
- .forSave
- Multi-client arbitration
- Player border handover
- Rejoin
- ManifestBuilder
- Disconnect
- Server configuration
- Entity handover
- net.minecraft.world.level.chunk.LevelChunk
- VanillaDirectedSignalRuleTest
- SyncFilePart
- SubServerRuntime
- net.minecraft.nbt.Tag
- Raw
- .committedBytes
- .around
- ResidentChunkDeltaBindingTest
- net.minecraft.core.BlockPos
- ClaimArbiterTest
- Attempt
- .loadOrCreate
- CycleEnvelopeCodecTest
- HandBackTrackerTest
- ScheduledTickCapture
- ConsolidationReadinessTest
- ConsolidationCornerReservationCompositionTest
- .project
- HandoverCoordinatorTest
- .write
- GoalCoverage
- CacheDeclarationTest
- with
- SyncAttempt
- ServerSyncCoordinator
- CacheEvictionGuardTest
- net.minecraft.nbt.CompoundTag
- net.minecraft.world.level.block.state.BlockState
- SyncSendLedger
- .select
- InputWatermark
- ResidentOutputCycleFactsTest
- .prepare
- SyncAllowance
- Position
- org.junit.jupiter.api.Test
- .view
- CachePublisher
- Boundary
- ChunkDeltaReceiver
- Classified
- release.yml
- SubServerLinkTest
- Snapshot adapter
- AdmittedDeltaTest
- InputReplayWindow
- SyncManifest
- CompletedCycles
- CoWorld release App rollout
- BackgroundSyncQueueTest
- net.minecraft.network.FriendlyByteBuf
- .refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished
- ModStateVetoEvidenceTest
- plan
- stage
- Limits
- Refusal
- Bugs
- FixedChunkCycleEnvelopeTest
- ClientSyncBridge
- CacheEvictionFlowTest
- VillagerBehaviorCapture
- SubServerLifecycle
- BandFactsTest
- BlockEventCapture
- ConsolidationScopeProjectionTest
- .resolve
- ResidentChunkLightBoundary.java
- HandoverCoordinator
- Hosted release App pilot proposal, not started
- SensingCapture
- VanillaObserverRearNotificationRuleTest
- Fact
- CanonicalWriter
- CoWorld Handshake
- CoWorldServer.java
- AdapterManifestTest
- .captureSelector
- InputSnapshotCodec
- CycleResendAdmissionTest
- Chunk
- .rejects
- RedstoneSetGraphTest
- ClientSettings
- FixedChunkCycleRetentionTest
- AdapterAccessorTest
- .registry
- MultiBorderPreviewTest
- SubServerProcess
- org.junit.jupiter.params.ParameterizedTest
- CoWorldPackets
- SnapshotEnvelopeBatch
- PublishedLightGate
- ConsolidationSourcePlannerTest
- .vetoes
- uuid
- ChunkHashComparerTest
- VanillaPistonMoveRuleTest
- SnapshotEntityGraphTest
- .requireSamePlainMetadata
- SubServerAgent
- CacheEvictionFlow
- env
- WorldRootsTest
- TokenBucketTest
- Chunk
- SubServerTransport
- check
- FieldAccessor
- OneShotFixture
- PiglinAiMixin.java
- Handshake
- CompositeBehaviorMixin.java
- .fail
- SnapshotEntityGraph
- .stage
- PathCapture
- .loadManifest
- list
- SubServerLauncherTest
- land
- UnknownRandomSource
- Kind
- CompoundFrame
- CanonicalNbtTest
- AdmittedDelta
- OwnedChunkTickets
- SyncIdentity
- net.minecraft.world.entity.LivingEntity
- ChestInventoryRestore.java
- OwnershipLedger
- DeferralOutcome
- NavigationCapture
- ExtraCapture
- InputScope
- .selectsAbsoluteRootsWhenTheDedicatedInstallPathIsRelative
- RngCaptureTest
- NativeScheduledTickBoundary.java
- .stage
- FakeChild
- .preflight
- Technical Plan (Architecture)
- .tick
- Query
- Stage
- ChunkCatchUpSession
- .nextPart
- NativeSchedulerEligibility
- testing.md
- State
- GatedStream
- Reader
- VanillaBandFactsTest
- VanillaObserverRuleTest
- CoWorldServer
- .hash
- Logging

## God Nodes (most connected - your core abstractions)
1. `TransferUnit` - 202 edges
2. `Position` - 176 edges
3. `OwnershipLedger` - 136 edges
4. `CanonicalWriter` - 113 edges
5. `SyncManifest` - 104 edges
6. `Chunk` - 99 edges
7. `Boundary` - 94 edges
8. `ManifestEntry` - 88 edges
9. `History` - 79 edges
10. `SubServer` - 79 edges

## Surprising Connections (you probably didn't know these)
- `Logging plan` --references--> `CoWorldCommon`  [INFERRED]
  docs/adapter.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java
- `11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create)` --references--> `CoWorldCommon`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java
- `Exchange` --references--> `CoWorldPackets`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Compatibility and cache validity` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java

## Import Cycles
- None detected.

## Communities (331 total, 184 thin omitted)

### Community 0 - "ResidentBorderBandCaptureTest"
Cohesion: 0.10
Nodes (6): BandFactSource, PlannedFact, ResidentBorderBandCapture, Request, ResidentBorderBandCaptureTest, BandFactSource

### Community 1 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.06
Nodes (21): OneShotAccess, AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithDoorMixin, InteractWithMixin, OneShotStateMixin (+13 more)

### Community 3 - "CoWorldCommon"
Cohesion: 0.15
Nodes (13): CoWorldCommon, Client package, Common package, Folder structure, Notes, Server ownership tests, Server package, Shared tests (+5 more)

### Community 4 - "LedgerBackedArbitrationTest"
Cohesion: 0.17
Nodes (4): LedgerBackedArbitration, MemberSample, Sample, LedgerBackedArbitrationTest

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.10
Nodes (5): BlockEntityCapture, PistonState, ChunkBlockEntityRestore, BlockEntityCaptureTest, ChunkBlockEntityRestoreTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "Frontier"
Cohesion: 0.10
Nodes (10): Boundary, Frontier, FixedChunkCycleFacts, Result, ScopeState, CHANGING, FIXED_ACTIVE, PAUSED (+2 more)

### Community 9 - "Single implementation list"
Cohesion: 0.09
Nodes (23): 10. Probe echo in `ClientNetworkBridge.java`, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create), 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present) (+15 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Start conditions, Sub-server process, TPS guard

### Community 11 - "ResidentChunkDeltaBindingTest.java"
Cohesion: 0.09
Nodes (19): SlotState, ANDESITE, STONE, Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT (+11 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - "CacheUseIndex"
Cohesion: 0.13
Nodes (4): CacheUseIndex, AtomicMove, SpaceProbe, State

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.14
Nodes (5): Limits, InputSnapshotCodecTest, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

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
Cohesion: 0.19
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

### Community 20 - "Decline"
Cohesion: 0.09
Nodes (5): Accept, Decline, AcceptTest, DeclineTest, ProtocolVersionTest

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Border-only connection detection"
Cohesion: 0.17
Nodes (12): Band facts, Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Conductor status in 26.3, Dependency-rule requirements, Minimum detector validation cases, Pistons and moving blocks status in 26.3 (+4 more)

### Community 23 - ".unsupported"
Cohesion: 0.12
Nodes (6): WorldBootstrapStaging, AfterManifest, SaveGeneration, SimpleFileVisitor<>, WorldManifest, WorldRoots

### Community 24 - "Ownership handover"
Cohesion: 0.22
Nodes (9): Complete-state scope, Messages, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer (+1 more)

### Community 25 - "BrainCaptureTest"
Cohesion: 0.09
Nodes (6): Prepared, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "AdapterManifestLoader"
Cohesion: 0.18
Nodes (6): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader

### Community 27 - "PingProber"
Cohesion: 0.09
Nodes (10): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber, Echo (+2 more)

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 34 - "TopologyChangeDecisionTest"
Cohesion: 0.14
Nodes (10): TopologyChangeDecision, Outcome, CLASSIFIED, INCOMPLETE_SAMPLE, RESERVED, STALE_SAMPLE, UNRESOLVED_TOPOLOGY, Result (+2 more)

### Community 35 - "SyncAttemptTest"
Cohesion: 0.13
Nodes (5): CachePins, WriteQueue, CacheEvictionOrderTest, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 37 - "net.minecraft.network.protocol.common.custom.CustomPacketPayload"
Cohesion: 0.09
Nodes (7): Abort, AbortApplied, Commit, Offer, OwnerRef, Stop, HandoverWireTest

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 40 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.03
Nodes (62): History, Frontier, TransferUnit, ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION (+54 more)

### Community 41 - "Assignment"
Cohesion: 0.08
Nodes (11): CrossingPredictor, Assignment, OwnerLookup, Position, PlayerAuthorityTracker, StandbyChange, TickCompletion, TickStart (+3 more)

### Community 43 - "Multi-client arbitration"
Cohesion: 0.33
Nodes (6): Distance and simultaneous claims, Eligible claims, How it interacts with the rest, Multi-client arbitration, The rule, What it's for

### Community 44 - "Player border handover"
Cohesion: 0.33
Nodes (6): Crossing tick, Ownership borders, Player border handover, Preparation, Teleport, What players see

### Community 45 - "Rejoin"
Cohesion: 0.33
Nodes (6): Active area and hashes, Canonical chunk hash, format 1, Compatibility, Purpose, Rejoin, Snapshot adapter schema status

### Community 46 - "ManifestBuilder"
Cohesion: 0.16
Nodes (8): ManifestBuilder, ChangedDuringBuildException, EntryBudget, EntrySink, FileHasher, Stamp, UnsupportedEntryException, SimpleFileVisitor<>

### Community 47 - "Disconnect"
Cohesion: 0.40
Nodes (5): Cache reconciliation, Clean shutdown, Disconnect, Mid-transfer ownership, Ungraceful loss

### Community 48 - "Server configuration"
Cohesion: 0.50
Nodes (4): Admission and ownership, Performance and verification, Server configuration, Transfer and liveness

### Community 49 - "Entity handover"
Cohesion: 0.50
Nodes (4): Entity handover, Ownership and trigger, Related entities and block references, Tick ordering and state

### Community 50 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.09
Nodes (10): NativeScheduledTickBoundary, NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkBlockRestore, ResidentChunkSnapshotInstall, ExpectedBaseline (+2 more)

### Community 52 - "SyncFilePart"
Cohesion: 0.15
Nodes (3): SyncFilePart, ClientSyncReceiver, ClientSyncReceiverTest

### Community 54 - "net.minecraft.nbt.Tag"
Cohesion: 0.09
Nodes (5): BrainCapture, LiveMemories, EntityMemoryCapture, Binding, MovementBehaviorCapture

### Community 56 - ".committedBytes"
Cohesion: 0.10
Nodes (6): SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsageTest

### Community 57 - ".around"
Cohesion: 0.16
Nodes (3): TpsGuard, TpsGuardTest, ActiveCacheAreaTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.20
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "net.minecraft.core.BlockPos"
Cohesion: 0.11
Nodes (5): NativeScheduledRandom, Access, Claim, NativeScheduledRandomMixin, NativeScheduledRandomTest

### Community 61 - "Attempt"
Cohesion: 0.06
Nodes (22): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+14 more)

### Community 63 - "CycleEnvelopeCodecTest"
Cohesion: 0.13
Nodes (6): Change, Target, CycleEnvelopeCodec, Envelope, Limits, CycleEnvelopeCodecTest

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.09
Nodes (6): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 69 - "HandoverCoordinatorTest"
Cohesion: 0.20
Nodes (5): FinalMarker, FinalState, Installed, Ready, HandoverCoordinatorTest

### Community 70 - ".write"
Cohesion: 0.19
Nodes (7): ExecutionRoot, ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.07
Nodes (14): SyncAdmissionResult, SyncCacheStatus, Pin, ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision (+6 more)

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.16
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 77 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.09
Nodes (4): EntityCapture, CreeperSwelling, Overlay, EntityCaptureTest

### Community 78 - "net.minecraft.world.level.block.state.BlockState"
Cohesion: 0.05
Nodes (15): Face, DOWN, EAST, NORTH, SOUTH, UP, WEST, VanillaBandFacts (+7 more)

### Community 79 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 82 - "ResidentOutputCycleFactsTest"
Cohesion: 0.06
Nodes (13): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+5 more)

### Community 85 - "Position"
Cohesion: 0.08
Nodes (18): Bands, Position, UnsupportedDependency, Dependency, Node, Rule, VanillaConductorRule, Output (+10 more)

### Community 86 - "org.junit.jupiter.api.Test"
Cohesion: 0.05
Nodes (6): CycleResendHistoryTest, CanonicalWriterTest, CacheUseIndexTest, ChunkCatchUpSessionTest, ExecutionSourceTest, SyncAdmissionTest

### Community 87 - ".view"
Cohesion: 0.22
Nodes (3): ArbitrationRoundReservations, Round, ArbitrationRoundReservationsTest

### Community 88 - "CachePublisher"
Cohesion: 0.14
Nodes (3): CachePublisher, SimpleFileVisitor<>, CachePublisherTest

### Community 89 - "Boundary"
Cohesion: 0.12
Nodes (4): Boundary, Scope, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.25
Nodes (9): ChunkCatchUp, Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt (+1 more)

### Community 91 - "Classified"
Cohesion: 0.22
Nodes (13): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+5 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "SubServerLinkTest"
Cohesion: 0.08
Nodes (3): Hello, SubServerLinkTest, FlushRecorder

### Community 94 - "Snapshot adapter"
Cohesion: 0.06
Nodes (33): Level, Goal, Accessors and mixins, Block entities and pistons, Block entities: canonical data hygiene, Blocks restore staging, Boundary contract, Encoding and restore (+25 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.14
Nodes (10): InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY, RETIRED (+2 more)

### Community 97 - "SyncManifest"
Cohesion: 0.09
Nodes (5): ManifestEntry, RuntimeArtifact, SyncManifest, ManifestEntryTest, SyncManifestTest

### Community 98 - "CompletedCycles"
Cohesion: 0.05
Nodes (20): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+12 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 103 - "net.minecraft.network.FriendlyByteBuf"
Cohesion: 0.11
Nodes (3): HandoverPackets, Boundary, Frontier

### Community 104 - ".refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished"
Cohesion: 0.18
Nodes (5): ChunkLightRestore, Layer, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 105 - "ModStateVetoEvidenceTest"
Cohesion: 0.26
Nodes (4): ModStateVetoEvidence, Applicability, Scope, ModStateVetoEvidenceTest

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - "Limits"
Cohesion: 0.15
Nodes (3): CanonicalReader, Limits, CanonicalReaderTest

### Community 109 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 112 - "ClientSyncBridge"
Cohesion: 0.12
Nodes (7): ClientNetworkBridge, CoWorldClientClient, ClientSyncBridge, Play, Retention, ClientSyncBridgeTest, Link

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 115 - "SubServerLifecycle"
Cohesion: 0.11
Nodes (4): SubServerLifecycle, LinkFactory, SubServerLifecycleTest, java.io.InputStream

### Community 116 - "BandFactsTest"
Cohesion: 0.10
Nodes (9): BandFacts, Answer, Flag, Unknown, BlockEntityShape, ProposedCell, BandFactsTest, BandFactSource (+1 more)

### Community 119 - "ConsolidationScopeProjectionTest"
Cohesion: 0.22
Nodes (3): ConsolidationScopeProjection, HeldMember, ConsolidationScopeProjectionTest

### Community 120 - ".resolve"
Cohesion: 0.11
Nodes (13): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+5 more)

### Community 121 - "ResidentChunkLightBoundary.java"
Cohesion: 0.19
Nodes (3): ResidentChunkLightBoundary, Access, View

### Community 122 - "HandoverCoordinator"
Cohesion: 0.15
Nodes (7): HandoverCoordinator, Inbound, Outbound, Peer, PendingAbort, StopEligibility, Unconfirmed

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 126 - "Fact"
Cohesion: 0.10
Nodes (7): Fact, UnreadableFacts, BandFactCanary, Declaration, Drift, ProbeGetter, VanillaBandFactsReadTest

### Community 127 - "CanonicalWriter"
Cohesion: 0.07
Nodes (5): BlockCapture, CanonicalNbt, CanonicalWriter, ChunkSnapshotCapture, BlockCaptureTest

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - "CoWorldServer.java"
Cohesion: 0.08
Nodes (3): CoWorldDefaults, ProtocolVersion, CoWorldLog

### Community 132 - "InputSnapshotCodec"
Cohesion: 0.24
Nodes (3): InputSnapshotCodec, CappedBytes, ValueCodec

### Community 134 - "CycleResendAdmissionTest"
Cohesion: 0.19
Nodes (3): CycleResendHistory, Batch, CycleResendAdmissionTest

### Community 135 - "Chunk"
Cohesion: 0.09
Nodes (20): ConsolidationReservations, BorderBandIndex, Boundary, Chunk, Detection, Revision, Status, MISSING (+12 more)

### Community 136 - ".rejects"
Cohesion: 0.06
Nodes (4): Check, CoWorldPacketsValidationTest, HandoverPacketsTest, SyncWireTest

### Community 138 - "ClientSettings"
Cohesion: 0.17
Nodes (3): ClientSettings, HelloSender, ClientSettingsTest

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.20
Nodes (3): FixedChunkCycleRetention, Result, FixedChunkCycleRetentionTest

### Community 140 - "AdapterAccessorTest"
Cohesion: 0.18
Nodes (3): MethodAccessor, AdapterAccessorTest, Fixture

### Community 143 - "SubServerProcess"
Cohesion: 0.12
Nodes (6): SubServerProcess, Launcher, Limits, Log, Waiter, SubServerProcessTest

### Community 144 - "org.junit.jupiter.params.ParameterizedTest"
Cohesion: 0.13
Nodes (3): CoWorldConfig, CoWorldConfigTest, Setting

### Community 147 - "SnapshotEnvelopeBatch"
Cohesion: 0.10
Nodes (10): ResidentChunkMetadataRestore, MapRows, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow (+2 more)

### Community 149 - "PublishedLightGate"
Cohesion: 0.13
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 150 - "ConsolidationSourcePlannerTest"
Cohesion: 0.25
Nodes (3): Plan, UnitSources, ConsolidationSourcePlannerTest

### Community 163 - "uuid"
Cohesion: 0.03
Nodes (4): CanonicalChunkHasher, SubServerLink, LinkException, SyncPackets

### Community 164 - "ChunkHashComparerTest"
Cohesion: 0.18
Nodes (10): ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP, Frontier (+2 more)

### Community 165 - "VanillaPistonMoveRuleTest"
Cohesion: 0.08
Nodes (5): Footprint, Move, NativePistonProposalAdapterTest, VanillaPistonMoveFootprintTest, VanillaPistonMoveRuleTest

### Community 181 - "CacheEvictionFlow"
Cohesion: 0.31
Nodes (3): CacheEvictionFlow, Pass, Settlement

### Community 182 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 203 - "Chunk"
Cohesion: 0.21
Nodes (6): Chunk, InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest, ValueCodec<Chunk>

### Community 204 - "SubServerTransport"
Cohesion: 0.19
Nodes (3): SubServerTransport, SubServerTransportSocketTest, SubServerTransportTest

### Community 205 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 206 - "FieldAccessor"
Cohesion: 0.10
Nodes (4): AdapterAccessor, FieldAccessor, Mismatch, Timing

### Community 207 - "OneShotFixture"
Cohesion: 0.08
Nodes (3): DoorInteraction, OneShotCapture, OneShotFixture

### Community 209 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 210 - "CompositeBehaviorMixin.java"
Cohesion: 0.10
Nodes (6): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 212 - "SnapshotEntityGraph"
Cohesion: 0.18
Nodes (5): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row, SnapshotArmorStandRestoreTest

### Community 213 - ".stage"
Cohesion: 0.09
Nodes (7): BlockSnapshotRestore, ChunkSectionRestore, ResidentChunkBiomeRestore, Change, BlockSnapshotRestoreTest, ChunkSectionRestoreTest, HolderOwner<>

### Community 215 - ".loadManifest"
Cohesion: 0.07
Nodes (11): CoWorldLog, SnapshotAdapter, CoWorldLog, CoWorldLogTest, Capture and restore, Exact encoding, Narrow native routing, Partition model (+3 more)

### Community 239 - "SubServerLauncherTest"
Cohesion: 0.24
Nodes (3): SubServerLauncher, SubServerLauncherTest, ChildMain

### Community 243 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 251 - "Kind"
Cohesion: 0.33
Nodes (6): Kind, MOVEMENT, POTENTIAL_QC, SIGNAL, STRUCTURAL, UPDATE

### Community 254 - "CompoundFrame"
Cohesion: 0.25
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 256 - "AdmittedDelta"
Cohesion: 0.18
Nodes (7): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 268 - "SyncIdentity"
Cohesion: 0.13
Nodes (6): CacheEvictionInventory, CacheEvictionOrder, Ranked, UseReader, SyncIdentity, CacheEvictionInventoryTest

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 279 - "OwnershipLedger"
Cohesion: 0.04
Nodes (42): ConsolidationAttempts, CancelEvidence, Disarmed, Resumed, Suppressed, Cancellation, CommitPlan, Endpoint (+34 more)

### Community 280 - "DeferralOutcome"
Cohesion: 0.50
Nodes (4): DeferralOutcome, DEFER, PROCEED, UNRESOLVED

### Community 284 - "InputScope"
Cohesion: 0.21
Nodes (5): InputDelivery, InputScope, InputSequencer, Action, Decoded

### Community 288 - "RngCaptureTest"
Cohesion: 0.06
Nodes (10): RngCapture, Partition, Partitions, PartitionState, PositionRandom, State, ChunkSnapshotCaptureTest, RngCaptureTest (+2 more)

### Community 291 - ".stage"
Cohesion: 0.14
Nodes (7): ChunkHeightmapRestore, Layer, ChunkTerrainRestore, Staged, ChunkHeightmapRestoreTest, ChunkTerrainRestoreTest, `extra` chunk metadata

### Community 300 - ".preflight"
Cohesion: 0.18
Nodes (8): NativePistonProposalAdapter, Proposal, ResidentPositionCoverage, Candidate, Proof, VanillaPistonMoveFootprint, Refused, Result

### Community 302 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 305 - ".tick"
Cohesion: 0.24
Nodes (3): SubServerTpsMeter, Sample, SubServerTpsMeterTest

### Community 306 - "Query"
Cohesion: 0.29
Nodes (5): Query, CONDUCTOR, DIRECT_SIGNAL, SIGNAL, SUPPORT

### Community 309 - "Stage"
Cohesion: 0.22
Nodes (9): Stage, ACTIVE, CLOSED, FAILED, HAND_BACK_SHUTDOWN, HANDOVER, NEGOTIATION, STARTUP_WITHOUT_OWNERSHIP (+1 more)

### Community 310 - "ChunkCatchUpSession"
Cohesion: 0.18
Nodes (5): ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 313 - ".nextPart"
Cohesion: 0.09
Nodes (10): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+2 more)

### Community 314 - "NativeSchedulerEligibility"
Cohesion: 0.33
Nodes (6): NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS, NOT_RESIDENT, WRONG_THREAD

### Community 321 - "State"
Cohesion: 0.40
Nodes (5): State, LAUNCHING, NEW, STARTED, STOPPED

### Community 337 - "VanillaObserverRuleTest"
Cohesion: 0.21
Nodes (4): NodeType, BLOCK, VIRTUAL_QC, VanillaObserverRuleTest

### Community 343 - "Logging"
Cohesion: 0.33
Nodes (5): Levels, Logging, Rules, What goes at debug, What goes at normal

## Knowledge Gaps
- **139 isolated node(s):** `NEGOTIATION`, `SYNC_REVALIDATION`, `STARTUP_WITHOUT_OWNERSHIP`, `HANDOVER`, `ACTIVE` (+134 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 940 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **184 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `LedgerBackedArbitrationTest`, `TopologyChangeDecisionTest`, `net.minecraft.network.protocol.common.custom.CustomPacketPayload`, `net.minecraft.world.level.chunk.LevelChunk`, `ClaimArbiterTest`, `Attempt`, `HandBackTrackerTest`, `ConsolidationReadinessTest`, `ConsolidationCornerReservationCompositionTest`, `HandoverCoordinatorTest`, `Position`, `.view`, `Classified`, `Snapshot adapter`, `net.minecraft.network.FriendlyByteBuf`, `ModStateVetoEvidenceTest`, `ConsolidationScopeProjectionTest`, `CoWorldServer.java`, `AdapterManifestTest`, `Chunk`, `.rejects`, `net.minecraft.nbt.ListTag`, `SnapshotEnvelopeBatch`, `ConsolidationSourcePlannerTest`, `.vetoes`, `uuid`, `VanillaPistonMoveRuleTest`, `SnapshotEntityGraph`, `list`, `OwnershipLedger`?**
  _High betweenness centrality (0.044) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `NEGOTIATION`, `SYNC_REVALIDATION`, `STARTUP_WITHOUT_OWNERSHIP` to the rest of the system?**
  _139 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ResidentBorderBandCaptureTest` be split into smaller, more focused modules?**
  _Cohesion score 0.1 - nodes in this community are weakly interconnected._
- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `.loadManifest`, `.stage`?**
  _High betweenness centrality (0.025) - this node is a cross-community bridge._
- **Should `org.spongepowered.asm.mixin.Mixin` be split into smaller, more focused modules?**
  _Cohesion score 0.05583250249252243 - nodes in this community are weakly interconnected._
- **Why does `SyncManifest` connect `SyncManifest` to `SyncAttemptTest`, `net.minecraft.network.protocol.common.custom.CustomPacketPayload`, `net.minecraft.world.level.ChunkPos`, `SyncFilePart`, `SubServerRuntime`, `HandoverCoordinatorTest`, `.write`, `SyncAttempt`, `ServerSyncCoordinator`, `.prepare`, `CachePublisher`, `net.minecraft.network.FriendlyByteBuf`, `ClientSyncBridge`, `CoWorldPackets`, `uuid`, `.nextPart`?**
  _High betweenness centrality (0.025) - this node is a cross-community bridge._