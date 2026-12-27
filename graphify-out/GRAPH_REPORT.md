# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 333 files · ~204,027 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 5625 nodes · 20954 edges · 283 communities (128 shown, 155 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 2039 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `3c7dc27f`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- Limits
- ConsolidationAttemptLedgerTest
- coremodel.md
- CoWorldCommon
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
- .get
- net.minecraft.network.protocol.common.custom.CustomPacketPayload
- dry_run
- Border-only connection detection
- FinalState
- Ownership handover
- BrainCaptureTest
- ResidentBorderBandCaptureTest
- PingProber
- CoWorld
- TopologyChangeDecisionTest
- OwnershipLedgerTest
- HistoryBoundary
- SyncAttemptTest
- release_app.py
- .set
- Delta sync
- CycleEnvelopeCodec
- arraylist
- Assignment
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- assertequals
- Disconnect
- Server configuration
- Entity handover
- ConsolidationReservationCompositionTest
- Frontier
- RngCaptureTest
- BrainCapture
- ExtraCapture
- Boundary
- .put
- ResidentChunkDeltaBindingTest
- FixedChunkCycleFactsTest
- ManifestBuilder
- Attempt
- .load
- CompositeBehaviorMixin.java
- HandBackTrackerTest
- ScheduledTickCapture
- CacheDeclarationTest
- net.minecraft.world.level.ChunkPos
- .project
- Boundary
- .roots
- NativeTailCapture
- CycleEnvelopeCodecTest
- with
- SyncAttempt
- CoWorldServer.java
- SyncAdmission
- AdapterManifestTest
- org.spongepowered.asm.mixin.Mixin
- .revisionId
- .reason
- InputWatermark
- SyncCacheStatus
- State
- ServerSyncCoordinator.java
- VanillaDirectedSignalRuleTest
- Position
- FixedChunkCycleEnvelopeTest
- CachePublisher
- ConsolidationAttempts
- ChunkDeltaReceiver
- .classify
- release.yml
- ResidentChunkSourceDriver
- Snapshot adapter
- AdmittedDeltaTest
- InputReplayWindow
- .preflight
- History
- CoWorld release App rollout
- BackgroundSyncQueueTest
- net.minecraft.world.level.biome.Biome
- list
- net.minecraft.world.entity.Entity
- plan
- stage
- SyncSendLedger
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- Bugs
- MultiBorderPreviewTest
- ClientSyncBridge
- .around
- VillagerBehaviorCapture
- ConsolidationStopProposalTest
- Raw
- BlockEventCapture
- .refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished
- .resolve
- CanonicalWriter
- .view
- Hosted release App pilot proposal, not started
- SensingCapture
- OneShotAccess
- ConnectionSendMixin.java
- CoWorld Handshake
- AdmittedDelta
- .add
- .field
- SetEntityLookTargetSometimesMixin.java
- CycleResendAdmissionTest
- CanonicalNbtTest
- org.junit.jupiter.api.Test
- RedstoneSetGraphTest
- VanillaObserverRuleTest
- FixedChunkCycleRetentionTest
- InputScope
- Refusal
- net.minecraft.world.level.chunk.LevelChunk
- SyncAllowance
- Reader
- CompletedCyclesTest
- .checkStandaloneData
- .stage
- CoWorldLog
- Revision
- CoWorldPackets
- .prepare
- ChunkHashComparerTest
- ChunkDeltaReceiverTest
- PublishedLightGate
- SnapshotArmorStandRestore.java
- CanonicalReader
- ReservationStatus
- .writeValue
- RngCapture
- TokenBucketTest
- Chunk
- OneShotFixture
- java.io.DataOutput
- OwnershipLedger
- ChunkSectionRestoreTest
- Offer
- .stage
- ResidentChunkLightBoundary
- .replaceAtPausedTickTail
- SnapshotEntityGraphTest
- env
- PathCapture
- Handshake
- ResidentChunkSourceTrack
- NativeScheduledTickBoundary.java
- VanillaObserverRearNotificationRuleTest
- .requireSamePlainMetadata
- .registry
- UnknownRandomSource
- check
- land
- Partitions
- ConsolidationCornerReservationCompositionTest
- .stage
- State
- net.minecraft.world.entity.LivingEntity
- .installFirstAtPausedTickTail
- CacheUsage
- .applyNextAtPausedTickTail
- PositionRandom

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
- ``subTickCount`` --references--> `TransferUnit`  [INFERRED]
  docs/adapter.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/types/TransferUnit.java
- `Server package` --references--> `CoWorldServer`  [INFERRED]
  docs/folder-structure.md → CoWorld/src/main/java/gladiatorsarius/coworld/server/CoWorldServer.java
- `Notes` --references--> `CoWorldClientClient`  [INFERRED]
  docs/folder-structure.md → CoWorld/src/client/java/gladiatorsarius/coworld/client/CoWorldClientClient.java

## Import Cycles
- None detected.

## Communities (283 total, 155 thin omitted)

### Community 1 - "ConsolidationAttemptLedgerTest"
Cohesion: 0.17
Nodes (8): CancelEvidence, Disarmed, Resumed, Suppressed, NativeCommit, Reclaim, Scope, ConsolidationAttemptLedgerTest

### Community 3 - "CoWorldCommon"
Cohesion: 0.10
Nodes (18): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server package, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create) (+10 more)

### Community 4 - "LedgerBackedArbitrationTest"
Cohesion: 0.07
Nodes (20): ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner (+12 more)

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.10
Nodes (5): BlockEntityCapture, PistonState, ChunkBlockEntityRestore, BlockEntityCaptureTest, ChunkBlockEntityRestoreTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.07
Nodes (6): EntityCapture, CreeperSwelling, Overlay, NavigationCapture, Field, EntityCaptureTest

### Community 9 - "Single implementation list"
Cohesion: 0.09
Nodes (23): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+15 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Same-process mod environment, Start conditions, TPS guard

### Community 11 - "ResidentChunkDeltaBindingTest.java"
Cohesion: 0.08
Nodes (19): SlotState, ANDESITE, STONE, Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT (+11 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - "CacheUseIndex"
Cohesion: 0.18
Nodes (5): CacheEvictionOrder, Ranked, CacheUseIndex, State, SyncIdentity

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.16
Nodes (5): InputSnapshotCodec, Decoded, Limits, ValueCodec, InputSnapshotCodecTest

### Community 15 - "net.minecraft.network.FriendlyByteBuf"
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

### Community 19 - ".get"
Cohesion: 0.19
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

### Community 20 - "net.minecraft.network.protocol.common.custom.CustomPacketPayload"
Cohesion: 0.09
Nodes (6): CoWorldDefaults, Accept, Decline, ProtocolVersion, AcceptTest, DeclineTest

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Border-only connection detection"
Cohesion: 0.22
Nodes (9): Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Dependency-rule requirements, Minimum detector validation cases, Purpose, Redstone, Topology changes and moving machines (+1 more)

### Community 23 - "FinalState"
Cohesion: 0.29
Nodes (4): Boundary, Commit, FinalState, Owner

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "BrainCaptureTest"
Cohesion: 0.09
Nodes (5): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "ResidentBorderBandCaptureTest"
Cohesion: 0.21
Nodes (3): ResidentBorderBandCapture, Request, ResidentBorderBandCaptureTest

### Community 27 - "PingProber"
Cohesion: 0.08
Nodes (10): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber, Echo (+2 more)

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - "TopologyChangeDecisionTest"
Cohesion: 0.14
Nodes (10): TopologyChangeDecision, Outcome, CLASSIFIED, INCOMPLETE_SAMPLE, RESERVED, STALE_SAMPLE, UNRESOLVED_TOPOLOGY, Result (+2 more)

### Community 34 - "HistoryBoundary"
Cohesion: 0.20
Nodes (5): HistoryBoundary, Observation, Receipt, ConsolidationReadinessCompositionTest, ConsolidationReadinessTest

### Community 35 - "SyncAttemptTest"
Cohesion: 0.13
Nodes (5): CachePins, WriteQueue, CacheEvictionOrderTest, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 37 - ".set"
Cohesion: 0.09
Nodes (5): AdapterAccessor, MethodAccessor, Mismatch, AdapterAccessorTest, Fixture

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 39 - "CycleEnvelopeCodec"
Cohesion: 0.13
Nodes (6): Change, Group, Target, CycleEnvelopeCodec, Envelope, Limits

### Community 41 - "Assignment"
Cohesion: 0.07
Nodes (14): CrossingPredictor, Assignment, OwnerLookup, Position, LedgerOwnerLookup, PlayerAuthorityTracker, StandbyChange, TickCompletion (+6 more)

### Community 42 - "SyncManifest"
Cohesion: 0.09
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

### Community 52 - "Frontier"
Cohesion: 0.12
Nodes (6): Frontier, Changed, CheckedUnchanged, Output, ResidentOutputCycleFacts, ResidentOutputCycleFactsTest

### Community 54 - "BrainCapture"
Cohesion: 0.12
Nodes (4): BrainCapture, LiveMemories, Prepared, MovementBehaviorCapture

### Community 56 - "Boundary"
Cohesion: 0.15
Nodes (4): Boundary, Scope, ChunkCatchUpSession, ChunkCatchUpTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.20
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "FixedChunkCycleFactsTest"
Cohesion: 0.13
Nodes (5): Boundary, FixedChunkCycleFacts, Result, Facts, FixedChunkCycleFactsTest

### Community 60 - "ManifestBuilder"
Cohesion: 0.11
Nodes (8): ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher, Stamp, UnsupportedEntryException, SyncFailure

### Community 61 - "Attempt"
Cohesion: 0.06
Nodes (23): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+15 more)

### Community 62 - ".load"
Cohesion: 0.17
Nodes (3): CoWorldConfig, CoWorldConfigTest, Setting

### Community 63 - "CompositeBehaviorMixin.java"
Cohesion: 0.14
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.09
Nodes (6): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 66 - "CacheDeclarationTest"
Cohesion: 0.09
Nodes (14): CacheDeclaration, CacheDeclarationTest, 9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create), Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities (+6 more)

### Community 67 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.06
Nodes (33): TransferUnit, Phase, ACTIVE, COMPLETE, GRACE, RECOVERY, RETURNING, ConsolidationReadiness (+25 more)

### Community 69 - "Boundary"
Cohesion: 0.13
Nodes (15): BorderBandIndex, Boundary, Chunk, Detection, Status, MISSING, STALE, UNSUPPORTED (+7 more)

### Community 70 - ".roots"
Cohesion: 0.16
Nodes (7): ExecutionRoot, ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 71 - "NativeTailCapture"
Cohesion: 0.17
Nodes (5): NativeTailCapture, Cancellation, Captured, Pending, CoWorldLog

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
Cohesion: 0.11
Nodes (9): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+1 more)

### Community 77 - "AdapterManifestTest"
Cohesion: 0.05
Nodes (9): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, SnapshotAdapter, Envelope (+1 more)

### Community 78 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.11
Nodes (11): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetWalkTargetFromBlockMemoryMixin, SetWalkTargetFromLookTargetMixin (+3 more)

### Community 80 - ".reason"
Cohesion: 0.10
Nodes (5): IdentityStore, RuntimeArtifactSelection, ExecutionSourceTest, IdentityStoreTest, RuntimeArtifactSelectionTest

### Community 84 - "ServerSyncCoordinator.java"
Cohesion: 0.05
Nodes (4): SyncPackets, SyncAdmissionResult, SyncFilePart, SimpleFileVisitor<>

### Community 86 - "Position"
Cohesion: 0.10
Nodes (20): Bands, Position, UnsupportedDependency, DependencyRuleRegistry, Dependency, Kind, MOVEMENT, POTENTIAL_QC (+12 more)

### Community 88 - "CachePublisher"
Cohesion: 0.12
Nodes (4): CachePublisher, SimpleFileVisitor<>, CachePublisherTest, CacheUsageTest

### Community 89 - "ConsolidationAttempts"
Cohesion: 0.17
Nodes (11): ConsolidationAttempts, CommitPlan, Endpoint, Group, Id, Progress, Source, Stopped (+3 more)

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.29
Nodes (8): Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt, Stalled

### Community 91 - ".classify"
Cohesion: 0.22
Nodes (13): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+5 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "ResidentChunkSourceDriver"
Cohesion: 0.11
Nodes (8): ResidentChunkSourceDriver, Attempt, Baseline, Pending, Sink, ResidentChunkSourceOutputStaging, Stage, ResidentChunkSourceOutputStagingTest

### Community 94 - "Snapshot adapter"
Cohesion: 0.07
Nodes (27): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Encoding and restore, Entities and AI, `extra.block_events`, Fail-closed rules (+19 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.15
Nodes (10): InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY, RETIRED (+2 more)

### Community 97 - ".preflight"
Cohesion: 0.26
Nodes (6): VanillaPistonMoveFootprint, Footprint, Move, Refused, Result, VanillaPistonMoveFootprintTest

### Community 98 - "History"
Cohesion: 0.09
Nodes (18): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+10 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 103 - "net.minecraft.world.level.biome.Biome"
Cohesion: 0.21
Nodes (4): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, HolderOwner<>

### Community 105 - "net.minecraft.world.entity.Entity"
Cohesion: 0.17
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

### Community 109 - "net.minecraft.world.entity.ai.behavior.BehaviorControl"
Cohesion: 0.14
Nodes (5): AcquirePoiMixin, SetClosestHomeAsWalkTargetMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 112 - "ClientSyncBridge"
Cohesion: 0.11
Nodes (8): ClientNetworkBridge, ClientSyncBridge, Play, Retention, ClientSettings, HelloSender, ClientSyncBridgeTest, Link

### Community 113 - ".around"
Cohesion: 0.16
Nodes (3): TpsGuard, TpsGuardTest, ActiveCacheAreaTest

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 119 - ".refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished"
Cohesion: 0.18
Nodes (5): ChunkLightRestore, Layer, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 120 - ".resolve"
Cohesion: 0.11
Nodes (13): EntityGroupMath, Component, Leash, Node, Position, Riding, Topology, EntityOwnershipTracker (+5 more)

### Community 121 - "CanonicalWriter"
Cohesion: 0.13
Nodes (3): BlockCapture, CanonicalWriter, BlockCaptureTest

### Community 122 - ".view"
Cohesion: 0.21
Nodes (3): ArbitrationRoundReservations, Round, ArbitrationRoundReservationsTest

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 126 - "OneShotAccess"
Cohesion: 0.14
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 128 - "CoWorld Handshake"
Cohesion: 0.10
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - "AdmittedDelta"
Cohesion: 0.18
Nodes (7): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 130 - ".add"
Cohesion: 0.08
Nodes (4): CanonicalNbt, CompoundFrame, Frame, ListFrame

### Community 131 - ".field"
Cohesion: 0.09
Nodes (4): GoalCoverage, GoalField, Timing, GoalCoverageTest

### Community 134 - "CycleResendAdmissionTest"
Cohesion: 0.18
Nodes (3): CycleResendHistory, Batch, CycleResendAdmissionTest

### Community 136 - "org.junit.jupiter.api.Test"
Cohesion: 0.05
Nodes (7): CycleResendHistoryTest, CanonicalWriterTest, NativeScheduledTickBoundaryTest, ProtocolVersionTest, CacheUseIndexTest, ChunkCatchUpSessionTest, SyncAdmissionTest

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.14
Nodes (7): FixedChunkCycleRetention, Result, ScopeState, CHANGING, FIXED_ACTIVE, PAUSED, FixedChunkCycleRetentionTest

### Community 140 - "InputScope"
Cohesion: 0.23
Nodes (4): InputDelivery, InputScope, InputSequencer, Action

### Community 141 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 142 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.05
Nodes (16): ChestInventoryRestore, ResidentChunkBlockRestore, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow (+8 more)

### Community 149 - "CoWorldLog"
Cohesion: 0.09
Nodes (10): CoWorldClientClient, CoWorldLog, CoWorldLog, CoWorldLogTest, Capture and restore, Exact encoding, Partition model, `random` compound (+2 more)

### Community 150 - "Revision"
Cohesion: 0.23
Nodes (4): Revision, Plan, UnitSources, ConsolidationSourcePlannerTest

### Community 164 - "ChunkHashComparerTest"
Cohesion: 0.11
Nodes (11): ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP, Frontier (+3 more)

### Community 166 - "PublishedLightGate"
Cohesion: 0.13
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 167 - "SnapshotArmorStandRestore.java"
Cohesion: 0.18
Nodes (4): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row

### Community 181 - "ReservationStatus"
Cohesion: 0.50
Nodes (4): ReservationStatus, ACTIVE, CANCELING, EXPIRED_PENDING_RETIREMENT

### Community 203 - "Chunk"
Cohesion: 0.24
Nodes (5): Chunk, InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest

### Community 205 - "java.io.DataOutput"
Cohesion: 0.15
Nodes (4): ValueCodec<Chunk>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

### Community 206 - "OwnershipLedger"
Cohesion: 0.16
Nodes (11): Cancellation, OwnershipLedger, Abort, Attempt, Chunk, Committed, Phase, PREPARING (+3 more)

### Community 208 - "Offer"
Cohesion: 0.25
Nodes (4): Fence, Offer, StopAttemptBinding, StopAttemptBindingTest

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

### Community 250 - ".registry"
Cohesion: 0.21
Nodes (3): Identity, BorderBandIndexTest, BorderRuleFixtures

### Community 254 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 255 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 256 - "Partitions"
Cohesion: 0.15
Nodes (3): Partition, Partitions, PartitionState

### Community 267 - ".stage"
Cohesion: 0.34
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 268 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.30
Nodes (3): VisibilityMemoryAccess, SetHiddenStateMixin, VisibilityMemoryMixin

### Community 278 - ".installFirstAtPausedTickTail"
Cohesion: 0.24
Nodes (6): ResidentChunkSnapshotInstall, ExpectedBaseline, Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks

### Community 279 - "CacheUsage"
Cohesion: 0.22
Nodes (3): CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>

## Knowledge Gaps
- **109 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+104 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 808 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **155 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `ConsolidationAttemptLedgerTest`, `LedgerBackedArbitrationTest`, `FinalState`, `TopologyChangeDecisionTest`, `OwnershipLedgerTest`, `HistoryBoundary`, `arraylist`, `Assignment`, `assertequals`, `ConsolidationReservationCompositionTest`, `Attempt`, `HandBackTrackerTest`, `AdapterManifestTest`, `ConsolidationAttempts`, `.classify`, `Snapshot adapter`, `list`, `ConsolidationStopProposalTest`, `.view`, `net.minecraft.world.level.chunk.LevelChunk`, `Revision`, `SnapshotArmorStandRestore.java`, `Offer`, `SnapshotEntityGraphTest`, `ConsolidationCornerReservationCompositionTest`, `.installFirstAtPausedTickTail`, `.applyNextAtPausedTickTail`?**
  _High betweenness centrality (0.037) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _109 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `CoWorldCommon` be split into smaller, more focused modules?**
  _Cohesion score 0.09881422924901186 - nodes in this community are weakly interconnected._
- **Why does `OwnershipLedger` connect `OwnershipLedger` to `ConsolidationAttemptLedgerTest`, `LedgerBackedArbitrationTest`, `FinalState`, `TopologyChangeDecisionTest`, `OwnershipLedgerTest`, `HistoryBoundary`, `arraylist`, `Assignment`, `assertequals`, `ConsolidationReservationCompositionTest`, `HandBackTrackerTest`, `net.minecraft.world.level.ChunkPos`, `Boundary`, `ConsolidationAttempts`, `list`, `ConsolidationStopProposalTest`, `.view`, `net.minecraft.world.level.chunk.LevelChunk`, `Revision`, `ReservationStatus`, `Offer`, `ConsolidationCornerReservationCompositionTest`?**
  _High betweenness centrality (0.025) - this node is a cross-community bridge._
- **Should `LedgerBackedArbitrationTest` be split into smaller, more focused modules?**
  _Cohesion score 0.06744818212708122 - nodes in this community are weakly interconnected._
- **Why does `CacheDeclaration` connect `CacheDeclarationTest` to `net.minecraft.network.FriendlyByteBuf`, `net.minecraft.network.protocol.common.custom.CustomPacketPayload`, `SyncManifest`, `assertequals`, `ClientSyncBridge`, `CoWorldPackets`, `Handshake`?**
  _High betweenness centrality (0.025) - this node is a cross-community bridge._