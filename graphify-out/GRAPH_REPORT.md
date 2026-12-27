# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 320 files · ~194,684 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 5360 nodes · 19759 edges · 254 communities (123 shown, 131 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 1947 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `646ac279`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- .revisionId
- TransferUnit
- coremodel.md
- CoWorldCommon.java
- LedgerBackedArbitrationTest
- with
- BlockEntityCapture
- steps
- EntityCapture
- Single implementation list
- Client server bootstrap
- ResidentChunkDeltaBindingTest.java
- Core model: live chunk simulation offloading
- .loadOrCreate
- InputSnapshotCodecTest
- net.minecraft.network.FriendlyByteBuf
- AGENTS.md
- pull_request_template.md
- Syncing order
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- Decline
- dry_run
- Border-only connection detection
- Scope
- Ownership handover
- BrainCaptureTest
- ResidentBorderBandCaptureTest
- PingProber
- CoWorld
- TopologyChangeDecisionTest
- Offer
- SyncAttemptTest
- release_app.py
- SyncFilePart
- Delta sync
- CycleEnvelopeCodec
- Assignment
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- .view
- Disconnect
- Server configuration
- Entity handover
- ClientSyncBridge
- ServerSyncCoordinator.java
- RngCaptureTest
- BrainCapture
- ExtraCapture
- Boundary
- .add
- ResidentChunkDeltaBindingTest
- FixedChunkCycleFactsTest
- assertequals
- Attempt
- org.junit.jupiter.params.ParameterizedTest
- CompositeBehaviorMixin.java
- HandBackTrackerTest
- ScheduledTickCapture
- .rejects
- ConsolidationHold
- .project
- Boundary
- .reason
- OneShotFixture
- CycleEnvelopeCodecTest
- with
- SyncAttempt
- ServerSyncCoordinator
- SyncAdmission
- .snapshotEnvelope
- .loadManifest
- .select
- PublishedLightGate
- InputWatermark
- CoWorldPackets
- State
- CoWorldLog
- AdapterManifestTest
- Dependency
- EntityCaptureTest
- CachePublisher
- CompletedCyclesTest
- ChunkDeltaReceiver
- net.minecraft.world.level.chunk.LevelChunk
- release.yml
- ResidentChunkSourceDriver
- Snapshot adapter
- AdmittedDeltaTest
- InputDelivery
- .refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished
- CompletedCycles
- CoWorld release App rollout
- BackgroundSyncQueueTest
- ChunkSectionRestoreTest
- net.minecraft.nbt.ListTag
- plan
- stage
- SyncSendLedger
- org.spongepowered.asm.mixin.Mixin
- Bugs
- MultiBorderPreviewTest
- ResidentChunkLightBoundary.java
- .around
- Limits
- TokenBucketTest
- Raw
- BlockEventCapture
- AdapterManifestLoader.java
- .resolve
- CanonicalWriter
- .replaceAtPausedTickTail
- Hosted release App pilot proposal, not started
- SensingCapture.java
- .field
- OneShotStateMixin.java
- ChunkCatchUpSession
- CoWorld Handshake
- SyncWireTest
- CompoundFrame
- .put
- net.minecraft.world.entity.LivingEntity
- CycleResendAdmissionTest
- CanonicalNbtTest
- org.junit.jupiter.api.Test
- RedstoneSetGraphTest
- Position
- NavigationCapture
- net.minecraft.world.level.ChunkPos
- Refusal
- java.io.DataOutput
- SyncAllowance
- Reader
- ScheduledTickCaptureTest
- .checkStandaloneData
- Technical Plan (Architecture)
- java.nio.file.FileVisitResult
- ConsolidationSourcePlannerTest
- LedgerOwnerLookupTest
- SnapshotEntityGraphTest
- ChunkHashComparerTest
- CanonicalReader
- .requireConsistent
- .save
- TimedBehaviorCapture.java
- LightChunkGetter
- .writeValue
- RngCapture
- State
- Chunk
- FixedChunkCycleRetentionTest
- SyncPackets
- env
- `random` compound
- check
- land
- EntityMemoryCapture
- AdapterManifestException
- PathCapture
- Handshake
- net.minecraft.resources.Identifier
- `extra.block_events`
- FieldAccessor
- VanillaObserverRearNotificationRuleTest
- testing.md
- UnknownRandomSource
- ManifestBuilder
- Partitions

## God Nodes (most connected - your core abstractions)
1. `TransferUnit` - 132 edges
2. `CanonicalWriter` - 113 edges
3. `SyncManifest` - 94 edges
4. `OwnershipLedger` - 92 edges
5. `ManifestEntry` - 83 edges
6. `BrainCaptureTest` - 69 edges
7. `Boundary` - 65 edges
8. `CompletedCycles` - 64 edges
9. `Chunk` - 63 edges
10. `RedstoneSetGraph` - 63 edges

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

## Communities (254 total, 131 thin omitted)

### Community 0 - ".revisionId"
Cohesion: 0.15
Nodes (3): ClientSyncReceiver, SyncFailure, ClientSyncReceiverTest

### Community 1 - "TransferUnit"
Cohesion: 0.08
Nodes (18): TransferUnit, ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE (+10 more)

### Community 3 - "CoWorldCommon.java"
Cohesion: 0.09
Nodes (19): CoWorldClientClient, CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server package (+11 more)

### Community 4 - "LedgerBackedArbitrationTest"
Cohesion: 0.17
Nodes (4): LedgerBackedArbitration, MemberSample, Sample, LedgerBackedArbitrationTest

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.06
Nodes (11): BlockEntityCapture, PistonState, ChunkBlockEntityRestore, ChunkHeightmapRestore, Layer, ChunkTerrainRestore, Staged, BlockEntityCaptureTest (+3 more)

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
Cohesion: 0.09
Nodes (14): ResidentChunkDeltaInstall, SlotState, ANDESITE, STONE, Kind, ALREADY_APPLIED, ALREADY_BUFFERED, BLOCKED (+6 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - ".loadOrCreate"
Cohesion: 0.18
Nodes (3): IdentityStore, SyncIdentity, IdentityStoreTest

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.15
Nodes (5): InputSnapshotCodec, Decoded, Limits, ValueCodec, InputSnapshotCodecTest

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

### Community 23 - "Scope"
Cohesion: 0.10
Nodes (7): Baseline, Changed, CheckedUnchanged, Output, ResidentOutputCycleFacts, Scope, ResidentOutputCycleFactsTest

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "BrainCaptureTest"
Cohesion: 0.09
Nodes (6): Prepared, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "ResidentBorderBandCaptureTest"
Cohesion: 0.23
Nodes (3): Request, Identity, ResidentBorderBandCaptureTest

### Community 27 - "PingProber"
Cohesion: 0.08
Nodes (10): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber, Echo (+2 more)

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - "TopologyChangeDecisionTest"
Cohesion: 0.17
Nodes (8): Outcome, CLASSIFIED, INCOMPLETE_SAMPLE, RESERVED, STALE_SAMPLE, UNRESOLVED_TOPOLOGY, Result, TopologyChangeDecisionTest

### Community 33 - "Offer"
Cohesion: 0.10
Nodes (12): Abort, Attempt, Boundary, Commit, FinalState, Offer, Phase, PREPARING (+4 more)

### Community 35 - "SyncAttemptTest"
Cohesion: 0.16
Nodes (4): CachePins, WriteQueue, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 37 - "SyncFilePart"
Cohesion: 0.10
Nodes (3): SyncAdmissionResult, SyncCacheStatus, SyncFilePart

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 39 - "CycleEnvelopeCodec"
Cohesion: 0.08
Nodes (7): Change, Target, CycleEnvelopeCodec, Envelope, Limits, FixedChunkCycleEnvelope, FixedChunkCycleEnvelopeTest

### Community 41 - "Assignment"
Cohesion: 0.09
Nodes (10): CrossingPredictor, Assignment, Position, PlayerAuthorityTracker, StandbyChange, TickCompletion, TickStart, Transfer (+2 more)

### Community 42 - "SyncManifest"
Cohesion: 0.10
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

### Community 46 - ".view"
Cohesion: 0.22
Nodes (3): ArbitrationRoundReservations, Round, ArbitrationRoundReservationsTest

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
Cohesion: 0.11
Nodes (8): ClientNetworkBridge, ClientSyncBridge, Play, Retention, ClientSettings, HelloSender, ClientSyncBridgeTest, Link

### Community 52 - "ServerSyncCoordinator.java"
Cohesion: 0.11
Nodes (3): CoWorldDefaults, ProtocolVersion, CoWorldLog

### Community 53 - "RngCaptureTest"
Cohesion: 0.20
Nodes (3): RngCaptureTest, LegacyRandomSource, LegacyRandomSource

### Community 54 - "BrainCapture"
Cohesion: 0.12
Nodes (3): BrainCapture, LiveMemories, MovementBehaviorCapture

### Community 56 - "Boundary"
Cohesion: 0.11
Nodes (3): Boundary, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.20
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "FixedChunkCycleFactsTest"
Cohesion: 0.14
Nodes (3): Boundary, Facts, FixedChunkCycleFactsTest

### Community 60 - "assertequals"
Cohesion: 0.07
Nodes (7): CanonicalChunkHasher, Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT, WRONG_SCOPE

### Community 61 - "Attempt"
Cohesion: 0.05
Nodes (24): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+16 more)

### Community 62 - "org.junit.jupiter.params.ParameterizedTest"
Cohesion: 0.14
Nodes (3): CoWorldConfig, CoWorldConfigTest, Setting

### Community 63 - "CompositeBehaviorMixin.java"
Cohesion: 0.09
Nodes (6): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.11
Nodes (5): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest

### Community 66 - ".rejects"
Cohesion: 0.11
Nodes (5): CacheDeclaration, ManifestEntry, CacheDeclarationTest, Check, ManifestEntryTest

### Community 67 - "ConsolidationHold"
Cohesion: 0.08
Nodes (15): ConsolidationReadiness, HistoryBoundary, Observation, PreparedRoster, Receipt, Chunk, ConsolidationHold, ConsolidationStopProposal (+7 more)

### Community 69 - "Boundary"
Cohesion: 0.11
Nodes (18): BorderBandIndex, Boundary, Chunk, Detection, Revision, Status, MISSING, RESOLVED (+10 more)

### Community 70 - ".reason"
Cohesion: 0.08
Nodes (9): ExecutionRoot, ExecutionSnapshot, SelectedRoots, ExecutionSourceTest, Setup, Fixtures, ManifestBuilderTest, SyncAdmissionTest (+1 more)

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
Cohesion: 0.15
Nodes (4): CoWorldServer, ServerSyncCoordinator, Session, ServerSyncCoordinatorTest

### Community 76 - "SyncAdmission"
Cohesion: 0.12
Nodes (9): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+1 more)

### Community 78 - ".loadManifest"
Cohesion: 0.28
Nodes (5): AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

### Community 80 - "PublishedLightGate"
Cohesion: 0.13
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 81 - "InputWatermark"
Cohesion: 0.13
Nodes (5): InputScope, InputSequencer, Action, InputWatermark, OutsideInputsTest

### Community 84 - "CoWorldLog"
Cohesion: 0.10
Nodes (4): CoWorldLog, CoWorldLog, CoWorldLogTest, Verified native shape

### Community 86 - "Dependency"
Cohesion: 0.10
Nodes (16): DependencyRuleRegistry, Dependency, Kind, MOVEMENT, POTENTIAL_QC, SIGNAL, STRUCTURAL, UPDATE (+8 more)

### Community 88 - "CachePublisher"
Cohesion: 0.11
Nodes (4): CachePublisher, SimpleFileVisitor<>, CachePublisherTest, CacheUsageTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.16
Nodes (9): AdmittedDelta, Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt (+1 more)

### Community 91 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.07
Nodes (17): NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkBlockRestore, ResidentChunkSnapshotInstall, ExpectedBaseline, ResidentChunkSourceTrack (+9 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "ResidentChunkSourceDriver"
Cohesion: 0.13
Nodes (7): ResidentChunkSourceDriver, Attempt, Pending, Sink, ResidentChunkSourceOutputStaging, Stage, ResidentChunkSourceOutputStagingTest

### Community 94 - "Snapshot adapter"
Cohesion: 0.08
Nodes (24): Goal, Accessors and mixins, Block entities and pistons, Entities and AI, `extra` chunk metadata, Fail-closed rules, Goal-class coverage, Identity and versioning (+16 more)

### Community 96 - "InputDelivery"
Cohesion: 0.17
Nodes (11): InputDelivery, InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY (+3 more)

### Community 97 - ".refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished"
Cohesion: 0.31
Nodes (4): ChunkLightRestore, Layer, ChunkLightRestoreTest, LightChunkGetter

### Community 98 - "CompletedCycles"
Cohesion: 0.06
Nodes (26): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+18 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 103 - "ChunkSectionRestoreTest"
Cohesion: 0.13
Nodes (5): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, ChunkSectionRestoreTest, HolderOwner<>

### Community 105 - "net.minecraft.nbt.ListTag"
Cohesion: 0.10
Nodes (9): BlockSnapshotRestore, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow, TickRows (+1 more)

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

### Community 112 - "ResidentChunkLightBoundary.java"
Cohesion: 0.20
Nodes (3): ResidentChunkLightBoundary, Access, View

### Community 113 - ".around"
Cohesion: 0.16
Nodes (3): TpsGuard, TpsGuardTest, ActiveCacheAreaTest

### Community 120 - ".resolve"
Cohesion: 0.09
Nodes (15): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+7 more)

### Community 121 - "CanonicalWriter"
Cohesion: 0.13
Nodes (3): BlockCapture, CanonicalWriter, BlockCaptureTest

### Community 122 - ".replaceAtPausedTickTail"
Cohesion: 0.24
Nodes (3): ResidentChunkMetadataRestore, MapRows, ResidentChunkMetadataRestoreTest

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - ".field"
Cohesion: 0.05
Nodes (9): AdapterAccessor, MethodAccessor, Mismatch, GoalCoverage, GoalField, Timing, AdapterAccessorTest, Fixture (+1 more)

### Community 127 - "ChunkCatchUpSession"
Cohesion: 0.18
Nodes (5): ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 130 - "CompoundFrame"
Cohesion: 0.23
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 132 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 134 - "CycleResendAdmissionTest"
Cohesion: 0.19
Nodes (3): CycleResendHistory, Batch, CycleResendAdmissionTest

### Community 136 - "org.junit.jupiter.api.Test"
Cohesion: 0.09
Nodes (4): CycleResendHistoryTest, CanonicalWriterTest, ProtocolVersionTest, ChunkCatchUpSessionTest

### Community 138 - "Position"
Cohesion: 0.11
Nodes (6): Bands, Position, UnsupportedDependency, VanillaObserverRearNotificationRule, StateResolver, VanillaObserverRuleTest

### Community 140 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.22
Nodes (6): Frontier, SnapshotEntityGraph, Member, Row, ActiveCacheArea, ChunkSnapshotCaptureTest

### Community 141 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 142 - "java.io.DataOutput"
Cohesion: 0.15
Nodes (4): ValueCodec<Chunk>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

### Community 147 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 149 - "java.nio.file.FileVisitResult"
Cohesion: 0.15
Nodes (6): SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>, UnsupportedEntryException

### Community 150 - "ConsolidationSourcePlannerTest"
Cohesion: 0.25
Nodes (4): ConsolidationSourcePlanner, Plan, UnitSources, ConsolidationSourcePlannerTest

### Community 161 - "LedgerOwnerLookupTest"
Cohesion: 0.29
Nodes (3): OwnerLookup, LedgerOwnerLookup, LedgerOwnerLookupTest

### Community 164 - "ChunkHashComparerTest"
Cohesion: 0.12
Nodes (11): ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP, Frontier (+3 more)

### Community 180 - "TimedBehaviorCapture.java"
Cohesion: 0.06
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 201 - "State"
Cohesion: 0.33
Nodes (6): State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 203 - "Chunk"
Cohesion: 0.24
Nodes (5): Chunk, InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest

### Community 204 - "FixedChunkCycleRetentionTest"
Cohesion: 0.19
Nodes (3): FixedChunkCycleRetention, Result, FixedChunkCycleRetentionTest

### Community 207 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 208 - "`random` compound"
Cohesion: 0.40
Nodes (5): Capture and restore, Exact encoding, Partition model, `random` compound, Tests

### Community 209 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 211 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 215 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 217 - "net.minecraft.resources.Identifier"
Cohesion: 0.07
Nodes (31): Phase, ACTIVE, COMPLETE, GRACE, RECOVERY, RETURNING, ConsolidationReservations, OwnershipLedger (+23 more)

### Community 219 - "`extra.block_events`"
Cohesion: 0.50
Nodes (4): Boundary contract, Encoding and restore, `extra.block_events`, Verified native shape

### Community 220 - "FieldAccessor"
Cohesion: 0.08
Nodes (7): FieldAccessor, ChestInventoryRestore, ChestInventoryRestoreTest, Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks

### Community 252 - "ManifestBuilder"
Cohesion: 0.20
Nodes (5): ManifestBuilder, ChangedDuringBuildException, EntryBudget, FileHasher, Stamp

### Community 256 - "Partitions"
Cohesion: 0.14
Nodes (4): Partition, Partitions, PartitionState, PositionRandom

## Knowledge Gaps
- **103 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+98 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 769 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **131 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldCommon.java`, ``random` compound`, ``extra.block_events``, `FieldAccessor`?**
  _High betweenness centrality (0.022) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _103 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `.revisionId` be split into smaller, more focused modules?**
  _Cohesion score 0.1465149359886202 - nodes in this community are weakly interconnected._
- **Why does `TransferUnit` connect `TransferUnit` to `LedgerBackedArbitrationTest`, `TopologyChangeDecisionTest`, `Offer`, `.view`, `assertequals`, `Attempt`, `HandBackTrackerTest`, `ConsolidationHold`, `Boundary`, `.snapshotEnvelope`, `AdapterManifestTest`, `net.minecraft.world.level.chunk.LevelChunk`, `Snapshot adapter`, `list`, `net.minecraft.nbt.ListTag`, `CanonicalWriter`, `net.minecraft.world.level.ChunkPos`, `.checkStandaloneData`, `ConsolidationSourcePlannerTest`, `LedgerOwnerLookupTest`, `SnapshotEntityGraphTest`, `net.minecraft.resources.Identifier`?**
  _High betweenness centrality (0.021) - this node is a cross-community bridge._
- **Should `TransferUnit` be split into smaller, more focused modules?**
  _Cohesion score 0.08258408258408259 - nodes in this community are weakly interconnected._
- **Why does `CanonicalWriter` connect `CanonicalWriter` to `ExtraCapture`, `.add`, `ScheduledTickCapture`, `State`, `net.minecraft.world.level.chunk.LevelChunk`, `.refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished`, `list`, `ResidentChunkLightBoundary.java`, `Limits`, `BlockEventCapture`, `CompoundFrame`, `.put`, `org.junit.jupiter.api.Test`?**
  _High betweenness centrality (0.020) - this node is a cross-community bridge._