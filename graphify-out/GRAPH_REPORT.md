# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 335 files · ~204,965 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 5652 nodes · 21038 edges · 291 communities (125 shown, 166 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 2035 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `88807c0a`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- .applyNextAtPausedTickTail
- ConsolidationAttemptLedgerTest
- coremodel.md
- CoWorldCommon.java
- LedgerBackedArbitrationTest
- with
- BlockEntityCapture
- steps
- net.minecraft.nbt.CompoundTag
- Single implementation list
- Client server bootstrap
- ResidentChunkDeltaBindingTest.java
- Core model: live chunk simulation offloading
- CacheUseIndex
- InputSnapshotCodecTest
- net.minecraft.network.FriendlyByteBuf
- AGENTS.md
- pull_request_template.md
- Syncing order
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- Decline
- dry_run
- Border-only connection detection
- Offer
- Ownership handover
- BrainCaptureTest
- ResidentBorderBandCaptureTest
- PingProber
- CoWorld
- AdapterManifestTest
- OwnershipLedgerTest
- ConsolidationReadinessTest
- SyncAttemptTest
- release_app.py
- ClientNetworkBridge.java
- Delta sync
- CycleEnvelopeCodec
- Assignment
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- Disconnect
- Server configuration
- Entity handover
- ResidentChunkSourceOutputStagingTest
- ResidentOutputCycleFactsTest
- RngCaptureTest
- BrainCapture
- ExtraCapture
- Boundary
- .loadOrCreate
- ResidentChunkDeltaBindingTest
- FixedChunkCycleFactsTest
- ManifestBuilder
- Attempt
- org.junit.jupiter.params.ParameterizedTest
- CompositeBehaviorMixin.java
- HandBackTrackerTest
- ScheduledTickCapture
- .rejects
- net.minecraft.world.level.ChunkPos
- .project
- Boundary
- .roots
- net.minecraft.world.level.chunk.LevelChunk
- CycleEnvelopeCodecTest
- with
- SyncAttempt
- ServerSyncCoordinator
- SyncAdmission
- .snapshotEnvelope
- ObservedStopProjectionTest
- SyncFilePart
- .reason
- InputWatermark
- SyncAdmissionResult
- .stage
- uuid
- VanillaDirectedSignalRuleTest
- Dependency
- FixedChunkCycleEnvelopeTest
- CachePublisher
- OwnershipLedger
- ChunkDeltaReceiver
- ModStateClassifierTest.java
- release.yml
- ResidentChunkSourceDriver
- Snapshot adapter
- AdmittedDeltaTest
- InputDelivery
- NativePistonProposalAdapter.java
- History
- CoWorld release App rollout
- BackgroundSyncQueueTest
- net.minecraft.world.level.biome.Biome
- net.minecraft.nbt.Tag
- plan
- stage
- SyncSendLedger
- org.spongepowered.asm.mixin.Mixin
- Bugs
- MultiBorderPreviewTest
- ClientSyncBridge
- AdapterManifestLoader
- VillagerBehaviorCapture
- ConsolidationStopProposalTest
- Raw
- BlockEventCapture
- .refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished
- .resolve
- .end
- .view
- Hosted release App pilot proposal, not started
- SensingCapture
- OneShotAccess
- ConnectionSendMixin.java
- CoWorld Handshake
- AdmittedDelta
- CanonicalWriter
- .field
- PiglinAiMixin.java
- CycleResendAdmissionTest
- CanonicalNbtTest
- org.junit.jupiter.api.Test
- RedstoneSetGraphTest
- NavigationCapture
- FixedChunkCycleRetentionTest
- InputScope
- net.minecraft.world.entity.ai.Brain
- SnapshotEnvelopeBatch
- SyncAllowance
- Reader
- CompletedCyclesTest
- SourceHandoverFenceTest
- .stage
- ServerSyncCoordinator.java
- ConsolidationSourcePlannerTest
- CoWorldPackets
- .prepare
- ChunkHashComparerTest
- ChunkDeltaReceiverTest
- PublishedLightGate
- SnapshotEntityGraph
- CanonicalReader
- ReservationStatus
- .loadManifest
- RngCapture
- TokenBucketTest
- Chunk
- OneShotFixture
- .encode
- InputSnapshotCodec
- ChunkSectionRestoreTest
- .bind
- .stage
- ResidentChunkLightBoundary
- .replaceAtPausedTickTail
- SnapshotEntityGraphTest
- env
- PathCapture
- Handshake
- CompoundFrame
- NativeScheduledTickBoundary.java
- VanillaObserverRearNotificationRuleTest
- FieldAccessor
- .project
- UnknownRandomSource
- check
- land
- State
- EntityOwnershipTrackerTest.java
- .stage
- State
- net.minecraft.world.entity.LivingEntity
- .captureAtTickTail
- java.nio.file.FileVisitResult
- ResidentChunkDeltaInstall
- Partition
- Phase
- ProtocolVersionTest.java
- .inspectExecutionFiles
- Logging
- CacheEvictionOrderTest
- CancelStatus
- AdapterManifestException
- CachePinsTest

## God Nodes (most connected - your core abstractions)
1. `TransferUnit` - 153 edges
2. `OwnershipLedger` - 124 edges
3. `CanonicalWriter` - 113 edges
4. `SyncManifest` - 94 edges
5. `ManifestEntry` - 83 edges
6. `Boundary` - 76 edges
7. `Chunk` - 72 edges
8. `BrainCaptureTest` - 69 edges
9. `History` - 68 edges
10. `SubServer` - 67 edges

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

## Communities (291 total, 166 thin omitted)

### Community 1 - "ConsolidationAttemptLedgerTest"
Cohesion: 0.23
Nodes (5): CancelEvidence, Disarmed, Resumed, Suppressed, ConsolidationAttemptLedgerTest

### Community 2 - "coremodel.md"
Cohesion: 0.33
Nodes (3): How a test looks, Testing, CoWorld

### Community 3 - "CoWorldCommon.java"
Cohesion: 0.15
Nodes (11): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Server package, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create), Debug (+3 more)

### Community 4 - "LedgerBackedArbitrationTest"
Cohesion: 0.07
Nodes (20): ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner (+12 more)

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
Cohesion: 0.08
Nodes (24): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+16 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Same-process mod environment, Start conditions, TPS guard

### Community 11 - "ResidentChunkDeltaBindingTest.java"
Cohesion: 0.10
Nodes (16): Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT, WRONG_SCOPE, Kind, ALREADY_APPLIED (+8 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - "CacheUseIndex"
Cohesion: 0.13
Nodes (6): CacheEvictionOrder, Ranked, CacheUseIndex, State, SyncIdentity, CacheUseIndexTest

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
Cohesion: 0.18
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

### Community 23 - "Offer"
Cohesion: 0.14
Nodes (12): Attempt, Boundary, Fence, FinalState, Offer, Owner, Phase, PREPARING (+4 more)

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "BrainCaptureTest"
Cohesion: 0.10
Nodes (5): Prepared, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, TestBrain

### Community 27 - "PingProber"
Cohesion: 0.09
Nodes (10): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber, Echo (+2 more)

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 37 - "ClientNetworkBridge.java"
Cohesion: 0.14
Nodes (6): ClientNetworkBridge, CoWorldClientClient, ClientSettings, HelloSender, CoWorldLog, Notes

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 39 - "CycleEnvelopeCodec"
Cohesion: 0.12
Nodes (8): Candidate, Change, Header, Pending, Target, CycleEnvelopeCodec, Envelope, Limits

### Community 41 - "Assignment"
Cohesion: 0.08
Nodes (13): CrossingPredictor, Assignment, OwnerLookup, Position, LedgerOwnerLookup, PlayerAuthorityTracker, StandbyChange, TickCompletion (+5 more)

### Community 42 - "SyncManifest"
Cohesion: 0.09
Nodes (5): ManifestEntry, SyncPackets, RuntimeArtifact, SyncManifest, SyncManifestTest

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

### Community 56 - "Boundary"
Cohesion: 0.12
Nodes (5): Boundary, Scope, ChunkCatchUpSession, ChunkCatchUpSessionTest, ChunkCatchUpTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.18
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "FixedChunkCycleFactsTest"
Cohesion: 0.12
Nodes (4): FixedChunkCycleFacts, Result, Facts, FixedChunkCycleFactsTest

### Community 60 - "ManifestBuilder"
Cohesion: 0.20
Nodes (5): ManifestBuilder, ChangedDuringBuildException, EntryBudget, FileHasher, Stamp

### Community 61 - "Attempt"
Cohesion: 0.22
Nodes (6): SourceHandoverFence, Attempt, Boundary, Cancellation, Entry, Frontier

### Community 62 - "org.junit.jupiter.params.ParameterizedTest"
Cohesion: 0.15
Nodes (3): CoWorldConfig, CoWorldConfigTest, Setting

### Community 63 - "CompositeBehaviorMixin.java"
Cohesion: 0.13
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.09
Nodes (6): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 66 - ".rejects"
Cohesion: 0.06
Nodes (5): CacheDeclaration, CacheDeclarationTest, Check, CoWorldPacketsValidationTest, ManifestEntryTest

### Community 67 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.05
Nodes (26): TransferUnit, Phase, ACTIVE, COMPLETE, GRACE, RECOVERY, RETURNING, ConsolidationReadiness (+18 more)

### Community 68 - ".project"
Cohesion: 0.13
Nodes (16): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+8 more)

### Community 69 - "Boundary"
Cohesion: 0.05
Nodes (48): ConsolidationReservations, MemberView, BorderBandIndex, Boundary, Chunk, Detection, Position, Revision (+40 more)

### Community 70 - ".roots"
Cohesion: 0.14
Nodes (8): ExecutionRoot, ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture, ServerSyncCoordinatorTest

### Community 71 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.11
Nodes (13): NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkSourceTrack, Started, NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED (+5 more)

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.09
Nodes (11): Pin, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE, COMMITTING, RETIRED (+3 more)

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.17
Nodes (3): CoWorldServer, ServerSyncCoordinator, Session

### Community 76 - "SyncAdmission"
Cohesion: 0.10
Nodes (10): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+2 more)

### Community 79 - "SyncFilePart"
Cohesion: 0.15
Nodes (3): SyncFilePart, ClientSyncReceiver, ClientSyncReceiverTest

### Community 80 - ".reason"
Cohesion: 0.15
Nodes (3): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest

### Community 82 - "SyncAdmissionResult"
Cohesion: 0.11
Nodes (3): SyncAdmissionResult, SyncCacheStatus, SyncWireTest

### Community 86 - "Dependency"
Cohesion: 0.10
Nodes (9): Bands, UnsupportedDependency, Dependency, Rule, VanillaDirectedSignalRule, VanillaObserverRearNotificationRule, VanillaObserverRule, StateResolver (+1 more)

### Community 88 - "CachePublisher"
Cohesion: 0.13
Nodes (3): CachePublisher, CachePublisherTest, CacheUsageTest

### Community 89 - "OwnershipLedger"
Cohesion: 0.11
Nodes (20): ConsolidationAttempts, Cancellation, CommitPlan, Endpoint, Group, Id, NativeCommit, Progress (+12 more)

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.21
Nodes (9): ChunkCatchUp, Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt (+1 more)

### Community 91 - "ModStateClassifierTest.java"
Cohesion: 0.17
Nodes (13): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+5 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "ResidentChunkSourceDriver"
Cohesion: 0.12
Nodes (10): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+2 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.06
Nodes (31): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Capture and restore, Encoding and restore, Entities and AI, Exact encoding (+23 more)

### Community 96 - "InputDelivery"
Cohesion: 0.19
Nodes (11): InputDelivery, InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY (+3 more)

### Community 97 - "NativePistonProposalAdapter.java"
Cohesion: 0.09
Nodes (8): NativePistonProposalAdapter, VanillaPistonMoveFootprint, Footprint, Move, Refused, Result, NativePistonProposalAdapterTest, VanillaPistonMoveFootprintTest

### Community 98 - "History"
Cohesion: 0.07
Nodes (20): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+12 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 103 - "net.minecraft.world.level.biome.Biome"
Cohesion: 0.27
Nodes (3): ResidentChunkBiomeRestore, Change, HolderOwner<>

### Community 105 - "net.minecraft.nbt.Tag"
Cohesion: 0.12
Nodes (4): EntityMemoryCapture, Binding, VisibilityMemoryCapture, VisibilityMemoryCaptureTest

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
Cohesion: 0.09
Nodes (14): AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetWalkTargetFromBlockMemoryMixin (+6 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 112 - "ClientSyncBridge"
Cohesion: 0.14
Nodes (5): ClientSyncBridge, Play, Retention, ClientSyncBridgeTest, Link

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.14
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 119 - ".refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished"
Cohesion: 0.18
Nodes (5): ChunkLightRestore, Layer, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 120 - ".resolve"
Cohesion: 0.11
Nodes (13): EntityGroupMath, Component, Leash, Node, Position, Riding, Topology, EntityOwnershipTracker (+5 more)

### Community 122 - ".view"
Cohesion: 0.23
Nodes (3): ArbitrationRoundReservations, Round, ArbitrationRoundReservationsTest

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 126 - "OneShotAccess"
Cohesion: 0.13
Nodes (5): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin, SetClosestHomeAsWalkTargetMixin

### Community 127 - "ConnectionSendMixin.java"
Cohesion: 0.23
Nodes (3): ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 128 - "CoWorld Handshake"
Cohesion: 0.07
Nodes (27): Accept and Decline behavior, Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered (+19 more)

### Community 129 - "AdmittedDelta"
Cohesion: 0.18
Nodes (7): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 131 - ".field"
Cohesion: 0.05
Nodes (9): AdapterAccessor, MethodAccessor, Mismatch, GoalCoverage, GoalField, Timing, AdapterAccessorTest, Fixture (+1 more)

### Community 134 - "CycleResendAdmissionTest"
Cohesion: 0.18
Nodes (3): CycleResendHistory, Batch, CycleResendAdmissionTest

### Community 136 - "org.junit.jupiter.api.Test"
Cohesion: 0.07
Nodes (6): TpsGuard, CycleResendHistoryTest, CanonicalWriterTest, SyncAdmissionTest, TpsGuardTest, ActiveCacheAreaTest

### Community 137 - "RedstoneSetGraphTest"
Cohesion: 0.07
Nodes (5): Component, Result, BorderBandIndexTest, RedstoneSetGraphTest, TopologyChangeDecisionTest

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.15
Nodes (7): FixedChunkCycleRetention, Result, ScopeState, CHANGING, FIXED_ACTIVE, PAUSED, FixedChunkCycleRetentionTest

### Community 140 - "InputScope"
Cohesion: 0.23
Nodes (3): InputScope, InputSequencer, Action

### Community 142 - "SnapshotEnvelopeBatch"
Cohesion: 0.15
Nodes (8): ResidentChunkBlockRestore, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow, TickRows

### Community 149 - "ServerSyncCoordinator.java"
Cohesion: 0.06
Nodes (5): CoWorldDefaults, CoWorldLog, CoWorldLog, CoWorldLogTest, Verified native shape

### Community 164 - "ChunkHashComparerTest"
Cohesion: 0.11
Nodes (12): CanonicalChunkHasher, ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP (+4 more)

### Community 166 - "PublishedLightGate"
Cohesion: 0.14
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 167 - "SnapshotEntityGraph"
Cohesion: 0.17
Nodes (5): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row, SnapshotArmorStandRestoreTest

### Community 181 - "ReservationStatus"
Cohesion: 0.29
Nodes (7): ConsolidationOccupancy, Reservation, ReservationStatus, ACTIVE, CANCELING, EXPIRED_PENDING_RETIREMENT, ReservationView

### Community 182 - ".loadManifest"
Cohesion: 0.28
Nodes (5): AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

### Community 203 - "Chunk"
Cohesion: 0.21
Nodes (6): Chunk, InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest, ValueCodec<Chunk>

### Community 205 - ".encode"
Cohesion: 0.13
Nodes (4): CappedBytes, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

### Community 206 - "InputSnapshotCodec"
Cohesion: 0.27
Nodes (3): InputSnapshotCodec, Decoded, ValueCodec

### Community 209 - ".stage"
Cohesion: 0.22
Nodes (4): ChunkTerrainRestore, Staged, ChunkTerrainRestoreTest, `extra` chunk metadata

### Community 210 - "ResidentChunkLightBoundary"
Cohesion: 0.28
Nodes (3): ResidentChunkLightBoundary, Access, View

### Community 211 - ".replaceAtPausedTickTail"
Cohesion: 0.24
Nodes (3): ResidentChunkMetadataRestore, MapRows, ResidentChunkMetadataRestoreTest

### Community 213 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 215 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 217 - "CompoundFrame"
Cohesion: 0.23
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 243 - "FieldAccessor"
Cohesion: 0.12
Nodes (3): FieldAccessor, ChestInventoryRestore, ChestInventoryRestoreTest

### Community 250 - ".project"
Cohesion: 0.25
Nodes (3): StoppedReceipt, ObservedStopProjection, StopAttemptBinding

### Community 254 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 255 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 256 - "State"
Cohesion: 0.11
Nodes (4): Partitions, PartitionState, State, ChunkSnapshotCaptureTest

### Community 267 - ".stage"
Cohesion: 0.34
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 268 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.16
Nodes (4): VisibilityMemoryAccess, SetEntityLookTargetSometimesMixin, SetHiddenStateMixin, VisibilityMemoryMixin

### Community 278 - ".captureAtTickTail"
Cohesion: 0.17
Nodes (7): ChunkSnapshotCapture, ResidentChunkSnapshotInstall, ExpectedBaseline, Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks

### Community 279 - "java.nio.file.FileVisitResult"
Cohesion: 0.11
Nodes (7): SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>, UnsupportedEntryException

### Community 280 - "ResidentChunkDeltaInstall"
Cohesion: 0.29
Nodes (4): ResidentChunkDeltaInstall, SlotState, ANDESITE, STONE

### Community 283 - "Phase"
Cohesion: 0.25
Nodes (8): Phase, ARMED, CANCEL_PENDING, CANCELED, OPEN, REVOKED, STOPPED, SUPPRESSED

### Community 286 - "Logging"
Cohesion: 0.29
Nodes (6): Levels, Logging, One logger per module, Rules, What goes at debug, What goes at normal

### Community 288 - "CancelStatus"
Cohesion: 0.40
Nodes (5): CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED, NEEDS_NATIVE

## Knowledge Gaps
- **109 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+104 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 814 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **166 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `.applyNextAtPausedTickTail`, `ConsolidationAttemptLedgerTest`, `LedgerBackedArbitrationTest`, `Offer`, `AdapterManifestTest`, `OwnershipLedgerTest`, `ConsolidationReadinessTest`, `arraylist`, `Assignment`, `Attempt`, `HandBackTrackerTest`, `Boundary`, `.snapshotEnvelope`, `ObservedStopProjectionTest`, `uuid`, `OwnershipLedger`, `ModStateClassifierTest.java`, `Snapshot adapter`, `History`, `list`, `ConsolidationStopProposalTest`, `.view`, `RedstoneSetGraphTest`, `SnapshotEnvelopeBatch`, `SourceHandoverFenceTest`, `ConsolidationSourcePlannerTest`, `SnapshotEntityGraph`, `.bind`, `SnapshotEntityGraphTest`, `.captureAtTickTail`?**
  _High betweenness centrality (0.029) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _109 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `.applyNextAtPausedTickTail` be split into smaller, more focused modules?**
  _Cohesion score 0.14408602150537633 - nodes in this community are weakly interconnected._
- **Why does `OwnershipLedger` connect `OwnershipLedger` to `ConsolidationAttemptLedgerTest`, `LedgerBackedArbitrationTest`, `Offer`, `OwnershipLedgerTest`, `ConsolidationReadinessTest`, `Assignment`, `HandBackTrackerTest`, `net.minecraft.world.level.ChunkPos`, `Boundary`, `uuid`, `History`, `list`, `ConsolidationStopProposalTest`, `.view`, `RedstoneSetGraphTest`, `ConsolidationSourcePlannerTest`, `ReservationStatus`?**
  _High betweenness centrality (0.025) - this node is a cross-community bridge._
- **Should `LedgerBackedArbitrationTest` be split into smaller, more focused modules?**
  _Cohesion score 0.06864330637915543 - nodes in this community are weakly interconnected._
- **Why does `Position` connect `Boundary` to `LedgerBackedArbitrationTest`, `ResidentBorderBandCaptureTest`, `net.minecraft.world.level.ChunkPos`, `VanillaDirectedSignalRuleTest`, `Dependency`, `NativePistonProposalAdapter.java`, `list`, `MultiBorderPreviewTest`, `ResidentBorderBandCaptureTest.java`, `RedstoneSetGraphTest`, `ConsolidationSourcePlannerTest`, `VanillaObserverRearNotificationRuleTest`?**
  _High betweenness centrality (0.021) - this node is a cross-community bridge._