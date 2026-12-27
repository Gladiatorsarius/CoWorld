# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 440 files · ~291,233 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 7925 nodes · 30639 edges · 361 communities (158 shown, 203 thin omitted)
- Extraction: 91% EXTRACTED · 9% INFERRED · 0% AMBIGUOUS · INFERRED: 2855 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `6509b05a`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- ResidentBorderBandCaptureTest
- org.spongepowered.asm.mixin.Mixin
- coremodel.md
- net.minecraft.network.FriendlyByteBuf
- with
- BlockEntityCapture
- steps
- Frontier
- Single implementation list
- Client server bootstrap
- ResidentChunkDeltaBindingTest.java
- Core model: live chunk simulation offloading
- SyncAllowance
- Chunk
- HelloTest
- AGENTS.md
- pull_request_template.md
- Syncing order
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- Decline
- dry_run
- Fact
- path
- Ownership handover
- BrainCaptureTest
- .view
- PingProber
- CoWorld
- VanillaConductorRuleTest
- VanillaQuasiConnectivityRuleTest
- TopologyChangeDecisionTest
- CachePins
- release_app.py
- net.minecraft.network.protocol.common.custom.CustomPacketPayload
- Delta sync
- WorldBootstrapStagingTest
- LedgerBackedArbitrationTest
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
- .revisionId
- CoWorldPackets
- net.minecraft.nbt.Tag
- CoWorldServer.java
- Family
- .around
- ResidentChunkDeltaBindingTest
- CacheMetadata
- VanillaRepeaterComparatorRuleTest
- Attempt
- .loadOrCreate
- CacheCompatibilityValidatorTest
- HandBackTrackerTest
- ScheduledTickCapture
- net.minecraft.world.level.ChunkPos
- ExtraCapture
- .project
- HandoverCoordinatorTest
- .write
- ResidentChunkSourceDriver
- ModSetIdentity
- env
- SyncAttempt
- ServerSyncCoordinator
- CacheEvictionGuardTest
- .add
- ResidentOutputCycleFactsTest
- ManifestValidatorTest
- .reason
- org.junit.jupiter.params.ParameterizedTest
- .committedBytes
- .prepare
- ConsolidationAttemptLedgerTest
- Bands
- org.junit.jupiter.api.Test
- Owner
- CachePublisher
- Boundary
- ChunkDeltaReceiver
- ModStateVetoEvidenceTest
- land
- SubServerLinkTest
- Snapshot adapter
- AdmittedDeltaTest
- InputWatermark
- ManifestEntry
- CompletedCycles
- CoWorld release App rollout
- BackgroundSyncQueueTest
- .registry
- .refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished
- VanillaPistonMoveRule
- plan
- stage
- Limits
- GoalCoverage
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
- .loadManifest
- HandoverCoordinator
- Hosted release App pilot proposal, not started
- SensingCapture
- net.minecraft.nbt.CompoundTag
- ChunkDeltaReceiverTest
- CanonicalWriter
- CoWorld Handshake
- CompositeBehaviorMixin.java
- AdapterManifestTest
- .field
- ObservedStopProjectionTest
- .create
- .stage
- StateResolver
- RedstoneSetGraphTest
- ClientSettings
- FixedChunkCycleRetentionTest
- CoWorldCommon
- net.minecraft.core.BlockPos
- MultiBorderPreviewTest
- .of
- SyncSendLedger
- CoWorldServer
- arraylist
- CanonicalReader
- PublishedLightGate
- ConsolidationSourcePlannerTest
- CycleEnvelopeCodec
- .rejects
- ChunkHashComparerTest
- VanillaPistonMoveRuleTest
- SnapshotEntityGraphTest
- OneShotStateMixin
- SubServerAgent
- CacheEvictionFlow
- Boundary
- WorldRootsTest
- CacheDirectoryManager
- SourceHandoverFenceTest
- SubServerTransport
- ConsolidationCornerReservationCompositionTest
- AdapterAccessorTest
- CycleInstallerTest
- .requireSamePlainMetadata
- .project
- ConsolidationCancellationWorkTest
- .fail
- GatedStream
- .stage
- PathCapture
- .configuringEitherModuleSetsTheSharedDebugSwitch
- list
- VanillaDustRuleTest
- RngCaptureTest
- SnapshotEnvelopeBatch
- UnknownRandomSource
- .bind
- ReleaseAppTests
- CanonicalNbtTest
- .collect
- OwnedChunkTickets
- SyncIdentity
- net.minecraft.world.entity.LivingEntity
- ChildMain
- OwnershipLedger
- CanonicalWriterTest
- Phase
- java.nio.file.FileVisitResult
- ResidentChunkLightBoundary
- NativeSchedulerEligibility
- AdapterManifestLoader
- VanillaObserverRearNotificationRuleTest
- CoWorldLog
- CancelStatus
- Phase
- Phase
- .unsupported
- Position
- ConsolidationStopProposalTest
- FakeChild
- Stage
- Raw
- State
- .stage
- ExecutionSource
- Redstone
- CycleResendAdmissionTest
- SubServerProcess
- NativePistonProposalAdapterTest
- Border-only connection detection
- Initial sync
- HeartbeatEmitterTest
- .hash
- VanillaObserverRuleTest
- .replaceAtPausedTickTail
- BandTokens
- TokenBucketTest
- ResultBroadcasterTest
- History
- SnapshotArmorStandRestore.java
- Reader
- State
- DeltaProducerTest
- Technical Plan (Architecture)
- Reason
- RemoteChunkApplierTest
- State

## God Nodes (most connected - your core abstractions)
1. `Position` - 204 edges
2. `TransferUnit` - 202 edges
3. `OwnershipLedger` - 136 edges
4. `ManifestEntry` - 116 edges
5. `CanonicalWriter` - 113 edges
6. `SyncManifest` - 112 edges
7. `Boundary` - 101 edges
8. `Chunk` - 100 edges
9. `History` - 98 edges
10. `SyncIdentity` - 88 edges

## Surprising Connections (you probably didn't know these)
- `Compatibility and cache validity` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Hello validation and cache handoff` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Packet and component responsibilities` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Band state tokens in 26.3` --references--> `BandTokens`  [INFERRED]
  docs/redstone.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/redstone/BandTokens.java

## Import Cycles
- None detected.

## Communities (361 total, 203 thin omitted)

### Community 0 - "ResidentBorderBandCaptureTest"
Cohesion: 0.11
Nodes (5): BandFactSource, ResidentBorderBandCapture, Request, ResidentBorderBandCaptureTest, BandFactSource

### Community 1 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.07
Nodes (20): OneShotAccess, AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithDoorMixin, InteractWithMixin, PiglinAiMixin (+12 more)

### Community 2 - "coremodel.md"
Cohesion: 0.33
Nodes (3): How a test looks, Testing, CoWorld

### Community 4 - "net.minecraft.network.FriendlyByteBuf"
Cohesion: 0.11
Nodes (3): HandoverPackets, Commit, OwnerRef

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.13
Nodes (3): BlockEntityCapture, PistonState, BlockEntityCaptureTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "Frontier"
Cohesion: 0.08
Nodes (12): Boundary, Frontier, FixedChunkCycleEnvelope, FixedChunkCycleRetention, FixedChunkCycleFacts, Result, ScopeState, CHANGING (+4 more)

### Community 9 - "Single implementation list"
Cohesion: 0.09
Nodes (22): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+14 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Start conditions, Sub-server process, TPS guard

### Community 11 - "ResidentChunkDeltaBindingTest.java"
Cohesion: 0.09
Nodes (19): SlotState, ANDESITE, STONE, Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT (+11 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - "SyncAllowance"
Cohesion: 0.12
Nodes (5): CacheUseIndex, AtomicMove, SpaceProbe, State, SyncAllowance

### Community 14 - "Chunk"
Cohesion: 0.07
Nodes (15): Chunk, InputFrontierBinding, Candidate, CompletedState, InputSnapshotCodec, CappedBytes, Decoded, Limits (+7 more)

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
Cohesion: 0.20
Nodes (4): CompositeBehaviorCapture, TimedBehaviorCapture, Slot, Timing

### Community 20 - "Decline"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Fact"
Cohesion: 0.05
Nodes (18): Face, DOWN, EAST, NORTH, SOUTH, UP, WEST, Fact (+10 more)

### Community 23 - "path"
Cohesion: 0.04
Nodes (6): CoWorldDefaults, CanonicalChunkHasher, SyncPackets, SyncAdmissionResult, ExecutionRoot, SyncFailure

### Community 24 - "Ownership handover"
Cohesion: 0.22
Nodes (9): Complete-state scope, Messages, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer (+1 more)

### Community 25 - "BrainCaptureTest"
Cohesion: 0.09
Nodes (5): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - ".view"
Cohesion: 0.09
Nodes (16): Abort, Attempt, Boundary, Commit, ConsolidationOccupancy, FinalState, MemberView, Offer (+8 more)

### Community 27 - "PingProber"
Cohesion: 0.10
Nodes (5): HandshakeHandler, PingProber, Echo, Pending, SessionManager

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 34 - "TopologyChangeDecisionTest"
Cohesion: 0.17
Nodes (8): Outcome, CLASSIFIED, INCOMPLETE_SAMPLE, RESERVED, STALE_SAMPLE, UNRESOLVED_TOPOLOGY, Result, TopologyChangeDecisionTest

### Community 35 - "CachePins"
Cohesion: 0.15
Nodes (4): CachePins, CacheEvictionOrderTest, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.15
Nodes (32): api(), bump_subject(), candidate_plan(), checked_jar(), command(), existing_release(), git(), history() (+24 more)

### Community 37 - "net.minecraft.network.protocol.common.custom.CustomPacketPayload"
Cohesion: 0.07
Nodes (7): Abort, AbortApplied, Boundary, Frontier, Stop, SyncCacheStatus, HandoverWireTest

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 40 - "LedgerBackedArbitrationTest"
Cohesion: 0.05
Nodes (23): ArbitrationRoundReservations, Round, ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY (+15 more)

### Community 41 - "Assignment"
Cohesion: 0.07
Nodes (14): CrossingPredictor, Assignment, OwnerLookup, Position, LedgerOwnerLookup, PlayerAuthorityTracker, StandbyChange, TickCompletion (+6 more)

### Community 42 - ".forSave"
Cohesion: 0.14
Nodes (3): WorldManifest, WorldManifestEntry, WorldManifestTest

### Community 43 - "Multi-client arbitration"
Cohesion: 0.33
Nodes (6): Distance and simultaneous claims, Eligible claims, How it interacts with the rest, Multi-client arbitration, The rule, What it's for

### Community 44 - "Player border handover"
Cohesion: 0.33
Nodes (6): Crossing tick, Ownership borders, Player border handover, Preparation, Teleport, What players see

### Community 45 - "Rejoin"
Cohesion: 0.29
Nodes (7): Active area and hashes, Canonical chunk hash, format 1, Compatibility, Purpose, Rejoin, Snapshot adapter schema status, What the client reports, and how it is keyed

### Community 46 - "ManifestBuilder"
Cohesion: 0.15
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
Cohesion: 0.06
Nodes (12): ChunkSnapshotCapture, NativeScheduledTickBoundary, NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkBlockRestore, ResidentChunkSnapshotInstall (+4 more)

### Community 52 - ".revisionId"
Cohesion: 0.15
Nodes (3): SyncFilePart, ClientSyncReceiver, ClientSyncReceiverTest

### Community 53 - "CoWorldPackets"
Cohesion: 0.11
Nodes (9): CoWorldPackets, Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose (+1 more)

### Community 54 - "net.minecraft.nbt.Tag"
Cohesion: 0.09
Nodes (6): BrainCapture, LiveMemories, Prepared, EntityMemoryCapture, Binding, MovementBehaviorCapture

### Community 56 - "Family"
Cohesion: 0.09
Nodes (12): Family, CONDUCTORS, DUST, MODS_NONLOCAL, PISTONS_MOVING_BLOCKS, QUASI_CONNECTIVITY, REPEATERS_COMPARATORS, SIGNAL (+4 more)

### Community 57 - ".around"
Cohesion: 0.16
Nodes (3): TpsGuard, TpsGuardTest, ActiveCacheAreaTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.20
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "CacheMetadata"
Cohesion: 0.12
Nodes (3): CacheMetadata, Header, CacheMetadataTest

### Community 61 - "Attempt"
Cohesion: 0.22
Nodes (6): SourceHandoverFence, Attempt, Boundary, Cancellation, Entry, Frontier

### Community 63 - "CacheCompatibilityValidatorTest"
Cohesion: 0.23
Nodes (4): CacheCompatibilityValidator, Decision, Expectation, CacheCompatibilityValidatorTest

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.09
Nodes (6): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 66 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.04
Nodes (39): Group, Ownership, ResidentChunkDeltaInstall, TransferUnit, Phase, ACTIVE, COMPLETE, GRACE (+31 more)

### Community 68 - ".project"
Cohesion: 0.13
Nodes (16): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+8 more)

### Community 69 - "HandoverCoordinatorTest"
Cohesion: 0.20
Nodes (4): FinalMarker, Installed, Ready, HandoverCoordinatorTest

### Community 70 - ".write"
Cohesion: 0.14
Nodes (7): ExecutionSnapshot, SelectedRoots, SyncAdmission, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 71 - "ResidentChunkSourceDriver"
Cohesion: 0.10
Nodes (11): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+3 more)

### Community 73 - "env"
Cohesion: 0.13
Nodes (27): steps, steps, BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME (+19 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.10
Nodes (12): ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE, COMMITTING (+4 more)

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.17
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 77 - ".add"
Cohesion: 0.09
Nodes (4): CanonicalNbt, CompoundFrame, Frame, ListFrame

### Community 79 - "ManifestValidatorTest"
Cohesion: 0.13
Nodes (10): ManifestValidator, Reason, INTACT, MISSING_FILE, NO_RECORD, OTHER_DIRECTORY, UNREADABLE, WRONG_LENGTH (+2 more)

### Community 80 - ".reason"
Cohesion: 0.10
Nodes (4): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest, SyncAdmissionTest

### Community 81 - "org.junit.jupiter.params.ParameterizedTest"
Cohesion: 0.14
Nodes (3): CoWorldConfig, CoWorldConfigTest, Setting

### Community 82 - ".committedBytes"
Cohesion: 0.13
Nodes (4): CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsageTest

### Community 83 - ".prepare"
Cohesion: 0.08
Nodes (3): SubServerRuntime, Plan, SubServerRuntimeTest

### Community 84 - "ConsolidationAttemptLedgerTest"
Cohesion: 0.20
Nodes (4): Suppressed, NativeCommit, Reclaim, ConsolidationAttemptLedgerTest

### Community 85 - "Bands"
Cohesion: 0.08
Nodes (12): BandSteps, Bands, UnsupportedDependency, Dependency, VanillaConductorRule, Output, DIRECT, NONE (+4 more)

### Community 86 - "org.junit.jupiter.api.Test"
Cohesion: 0.05
Nodes (8): ResendHistoryTest, SubServerTpsMeterTest, CycleResendHistoryTest, NativeScheduledTickBoundaryTest, ProtocolVersionTest, BandTokensTest, CacheUseIndexTest, ChunkCatchUpSessionTest

### Community 87 - "Owner"
Cohesion: 0.19
Nodes (12): ConsolidationAttempts, CommitPlan, Endpoint, Group, Id, Progress, Source, Stopped (+4 more)

### Community 88 - "CachePublisher"
Cohesion: 0.13
Nodes (3): CachePublisher, SimpleFileVisitor<>, CachePublisherTest

### Community 89 - "Boundary"
Cohesion: 0.16
Nodes (6): ChunkCatchUp, Boundary, Delta, Scope, ChunkCatchUpSession, ChunkCatchUpTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.08
Nodes (20): RemoteChunkApplier, Outcome, APPLIED, FAILED, NOTHING_PENDING, RETIRED, AdmittedDelta, State (+12 more)

### Community 91 - "ModStateVetoEvidenceTest"
Cohesion: 0.09
Nodes (19): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+11 more)

### Community 92 - "land"
Cohesion: 0.09
Nodes (26): needs, permissions, runs-on, timeout-minutes, concurrency, cancel-in-progress, group, if (+18 more)

### Community 93 - "SubServerLinkTest"
Cohesion: 0.07
Nodes (5): SubServerLink, Hello, LinkException, SubServerLinkTest, FlushRecorder

### Community 94 - "Snapshot adapter"
Cohesion: 0.06
Nodes (32): Level, Goal, Accessors and mixins, Block entities and pistons, Block entities: canonical data hygiene, Blocks restore staging, Boundary contract, Encoding and restore (+24 more)

### Community 96 - "InputWatermark"
Cohesion: 0.05
Nodes (22): InputApplier, Outcome, APPLIED, RETIRED, TICK_NOT_ADVANCING, InputDelivery, InputReplayWindow, CausePage (+14 more)

### Community 97 - "ManifestEntry"
Cohesion: 0.07
Nodes (6): ManifestEntry, RuntimeArtifact, SyncManifest, ManifestEntryTest, SyncManifestTest, ServerSyncCoordinatorTest

### Community 98 - "CompletedCycles"
Cohesion: 0.05
Nodes (23): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+15 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.26
Nodes (4): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest

### Community 104 - ".refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished"
Cohesion: 0.18
Nodes (5): ChunkLightRestore, Layer, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 105 - "VanillaPistonMoveRule"
Cohesion: 0.22
Nodes (7): VanillaPistonMoveRule, Deferral, DeferralOutcome, DEFER, PROCEED, UNRESOLVED, IncompleteProposal

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 112 - "ClientSyncBridge"
Cohesion: 0.10
Nodes (7): ClientNetworkBridge, ClientSyncBridge, Offer, Play, Retention, ClientSyncBridgeTest, Link

### Community 113 - "CacheEvictionFlowTest"
Cohesion: 0.15
Nodes (3): Result, CacheEvictionFlowTest, SyncAllowanceTest

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 115 - "SubServerLifecycle"
Cohesion: 0.11
Nodes (7): SubServerLifecycle, LinkFactory, Log, SubServerTpsMeter, Sample, SubServerLifecycleTest, java.io.InputStream

### Community 116 - "BandFactsTest"
Cohesion: 0.09
Nodes (13): BandFacts, Answer, Flag, Unknown, BlockEntityShape, ProposedCell, Query, CONDUCTOR (+5 more)

### Community 119 - "ConsolidationScopeProjectionTest"
Cohesion: 0.22
Nodes (4): Scope, ConsolidationScopeProjection, HeldMember, ConsolidationScopeProjectionTest

### Community 120 - ".resolve"
Cohesion: 0.11
Nodes (13): EntityGroupMath, Component, Leash, Node, Position, Riding, Topology, EntityOwnershipTracker (+5 more)

### Community 122 - "HandoverCoordinator"
Cohesion: 0.14
Nodes (7): HandoverCoordinator, Inbound, Outbound, Peer, PendingAbort, StopEligibility, Unconfirmed

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.06
Nodes (7): EntityCapture, CreeperSwelling, Overlay, NavigationCapture, Field, EntityCaptureTest, SnapshotArmorStandRestoreTest

### Community 127 - "CanonicalWriter"
Cohesion: 0.10
Nodes (3): BlockCapture, CanonicalWriter, BlockCaptureTest

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - "CompositeBehaviorMixin.java"
Cohesion: 0.14
Nodes (5): CompositeBehaviorAccess, CompositeBehaviorMixin, ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 134 - ".create"
Cohesion: 0.20
Nodes (3): CacheEvictor, Result, CacheEvictorTest

### Community 135 - ".stage"
Cohesion: 0.14
Nodes (7): ChunkHeightmapRestore, Layer, ChunkTerrainRestore, Staged, ChunkHeightmapRestoreTest, ChunkTerrainRestoreTest, `extra` chunk metadata

### Community 136 - "StateResolver"
Cohesion: 0.17
Nodes (5): VanillaNeighborNotificationRule, States, VanillaObserverRearNotificationRule, VanillaObserverRule, StateResolver

### Community 138 - "ClientSettings"
Cohesion: 0.17
Nodes (3): ClientSettings, HelloSender, ClientSettingsTest

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.08
Nodes (7): DeltaProducer, Produced, ResendHistory, CycleResendHistory, Batch, Result, FixedChunkCycleRetentionTest

### Community 140 - "CoWorldCommon"
Cohesion: 0.09
Nodes (19): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Server ownership tests, Server package, Shared tests (+11 more)

### Community 141 - "net.minecraft.core.BlockPos"
Cohesion: 0.10
Nodes (5): NativeScheduledRandom, Access, Claim, NativeScheduledRandomMixin, NativeScheduledRandomTest

### Community 144 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 149 - "PublishedLightGate"
Cohesion: 0.16
Nodes (4): PublishedLightGate, Access, Busy, NativeLightPublicationMixin

### Community 161 - "CycleEnvelopeCodec"
Cohesion: 0.10
Nodes (10): Candidate, Change, Group, Header, Pending, Target, CycleEnvelopeCodec, Envelope (+2 more)

### Community 163 - ".rejects"
Cohesion: 0.05
Nodes (8): CacheDeclaration, FinalState, Offer, CacheDeclarationTest, Check, CoWorldPacketsValidationTest, HandoverPacketsTest, SyncWireTest

### Community 164 - "ChunkHashComparerTest"
Cohesion: 0.18
Nodes (10): ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP, Frontier (+2 more)

### Community 165 - "VanillaPistonMoveRuleTest"
Cohesion: 0.11
Nodes (4): Footprint, Move, VanillaPistonMoveFootprintTest, VanillaPistonMoveRuleTest

### Community 167 - "OneShotStateMixin"
Cohesion: 0.05
Nodes (6): DoorInteraction, OneShotCapture, TriggerGateAccess, OneShotStateMixin, SetClosestHomeAsWalkTargetMixin, OneShotFixture

### Community 181 - "CacheEvictionFlow"
Cohesion: 0.21
Nodes (3): CacheEvictionFlow, Pass, Settlement

### Community 182 - "Boundary"
Cohesion: 0.08
Nodes (22): ConsolidationReservations, BorderBandIndex, Boundary, Chunk, Detection, Revision, Status, MISSING (+14 more)

### Community 201 - "CacheDirectoryManager"
Cohesion: 0.12
Nodes (3): CacheDirectoryManager, Pin, CacheDirectoryManagerTest

### Community 204 - "SubServerTransport"
Cohesion: 0.20
Nodes (3): SubServerTransport, SubServerTransportSocketTest, SubServerTransportTest

### Community 206 - "AdapterAccessorTest"
Cohesion: 0.10
Nodes (5): AdapterAccessor, MethodAccessor, Mismatch, AdapterAccessorTest, Fixture

### Community 209 - ".project"
Cohesion: 0.25
Nodes (3): StoppedReceipt, ObservedStopProjection, StopAttemptBinding

### Community 210 - "ConsolidationCancellationWorkTest"
Cohesion: 0.29
Nodes (4): CancelEvidence, Disarmed, Resumed, ConsolidationCancellationWorkTest

### Community 213 - ".stage"
Cohesion: 0.10
Nodes (6): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, BlockSnapshotRestoreTest, ChunkSectionRestoreTest, HolderOwner<>

### Community 215 - ".configuringEitherModuleSetsTheSharedDebugSwitch"
Cohesion: 0.17
Nodes (8): CoWorldLogTest, Capture and restore, Exact encoding, Narrow native routing, Partition model, `random` compound, Tests, Verified native shape

### Community 239 - "RngCaptureTest"
Cohesion: 0.06
Nodes (9): RngCapture, Partition, Partitions, PartitionState, PositionRandom, State, RngCaptureTest, LegacyRandomSource (+1 more)

### Community 243 - "SnapshotEnvelopeBatch"
Cohesion: 0.13
Nodes (8): ChestInventoryRestore, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow, TickRows

### Community 254 - "ReleaseAppTests"
Cohesion: 0.15
Nodes (7): CheckedArtifact, Plan, stage_build(), stage_ref(), ReleaseAppTests, check(), invoke()

### Community 256 - ".collect"
Cohesion: 0.31
Nodes (5): VanillaDirectedSignalRule, Output, ACROSS, NONE, UNMODELLED

### Community 268 - "SyncIdentity"
Cohesion: 0.14
Nodes (6): CacheEvictionInventory, CacheEvictionOrder, Ranked, UseReader, SyncIdentity, CacheEvictionInventoryTest

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 279 - "OwnershipLedger"
Cohesion: 0.10
Nodes (12): Cancellation, ConsolidationCancellationWork, OwnershipLedger, Chunk, Committed, ConsolidationHold, ConsolidationStopProposal, Fence (+4 more)

### Community 283 - "Phase"
Cohesion: 0.25
Nodes (8): Phase, ARMED, CANCEL_PENDING, CANCELED, OPEN, REVOKED, STOPPED, SUPPRESSED

### Community 286 - "ResidentChunkLightBoundary"
Cohesion: 0.26
Nodes (3): ResidentChunkLightBoundary, Access, View

### Community 288 - "NativeSchedulerEligibility"
Cohesion: 0.33
Nodes (6): NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS, NOT_RESIDENT, WRONG_THREAD

### Community 289 - "AdapterManifestLoader"
Cohesion: 0.19
Nodes (5): DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader

### Community 294 - "CoWorldLog"
Cohesion: 0.20
Nodes (3): CoWorldClientClient, CoWorldLog, Notes

### Community 300 - "CancelStatus"
Cohesion: 0.40
Nodes (5): CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED, NEEDS_NATIVE

### Community 302 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 304 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, PREPARING, READY, STOP_REQUESTED, STOPPED

### Community 305 - ".unsupported"
Cohesion: 0.12
Nodes (5): WorldBootstrapStaging, AfterManifest, SaveGeneration, SimpleFileVisitor<>, WorldRoots

### Community 306 - "Position"
Cohesion: 0.11
Nodes (10): Position, NativePistonProposalAdapter, Proposal, ResidentPositionCoverage, Candidate, Proof, VanillaPistonMoveFootprint, Refused (+2 more)

### Community 309 - "Stage"
Cohesion: 0.22
Nodes (9): Stage, ACTIVE, CLOSED, FAILED, HAND_BACK_SHUTDOWN, HANDOVER, NEGOTIATION, STARTUP_WITHOUT_OWNERSHIP (+1 more)

### Community 311 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 313 - "ExecutionSource"
Cohesion: 0.19
Nodes (3): ExecutionSource, FrozenExecutionSource, PartSource

### Community 314 - "Redstone"
Cohesion: 0.50
Nodes (4): Purpose, Redstone, Topology changes and moving machines, Whole-set ownership

### Community 323 - "SubServerProcess"
Cohesion: 0.10
Nodes (7): SubServerLauncher, SubServerProcess, Launcher, Limits, Waiter, SubServerLauncherTest, SubServerProcessTest

### Community 325 - "Border-only connection detection"
Cohesion: 0.13
Nodes (15): VanillaDustRule, Band facts, Band state tokens in 26.3, Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Conductor status in 26.3, Dependency-rule requirements (+7 more)

### Community 334 - "Initial sync"
Cohesion: 0.20
Nodes (10): Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync, Mod-state policy, Mods, config, runtime and world scope, Order, Purpose (+2 more)

### Community 335 - "HeartbeatEmitterTest"
Cohesion: 0.29
Nodes (3): HeartbeatEmitter, Emitted, HeartbeatEmitterTest

### Community 341 - ".replaceAtPausedTickTail"
Cohesion: 0.24
Nodes (3): ResidentChunkMetadataRestore, MapRows, ResidentChunkMetadataRestoreTest

### Community 349 - "ResultBroadcasterTest"
Cohesion: 0.41
Nodes (4): ResultBroadcaster, Plan, Subscriber, ResultBroadcasterTest

### Community 350 - "History"
Cohesion: 0.16
Nodes (8): History, ConsolidationReadiness, HistoryBoundary, Observation, PreparedRoster, Receipt, ConsolidationReadinessCompositionTest, ConsolidationReadinessTest

### Community 352 - "SnapshotArmorStandRestore.java"
Cohesion: 0.16
Nodes (4): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row

### Community 358 - "State"
Cohesion: 0.40
Nodes (5): State, LAUNCHING, NEW, STARTED, STOPPED

### Community 363 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 364 - "Reason"
Cohesion: 0.18
Nodes (11): Reason, MATCH, NO_CACHE, OTHER_CACHE_FORMAT, OTHER_CONTENT, OTHER_COWORLD_VERSION, OTHER_HASH_FORMAT, OTHER_MINECRAFT_VERSION (+3 more)

### Community 374 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

## Knowledge Gaps
- **172 isolated node(s):** `INTACT`, `NO_RECORD`, `UNREADABLE`, `OTHER_DIRECTORY`, `MISSING_FILE` (+167 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 1008 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **203 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `assertequals`, `net.minecraft.network.FriendlyByteBuf`, `path`, `.view`, `TopologyChangeDecisionTest`, `net.minecraft.network.protocol.common.custom.CustomPacketPayload`, `LedgerBackedArbitrationTest`, `Assignment`, `net.minecraft.world.level.chunk.LevelChunk`, `CoWorldServer.java`, `Attempt`, `HandBackTrackerTest`, `HandoverCoordinatorTest`, `ConsolidationAttemptLedgerTest`, `ModStateVetoEvidenceTest`, `Snapshot adapter`, `VanillaPistonMoveRule`, `ConsolidationScopeProjectionTest`, `AdapterManifestTest`, `ObservedStopProjectionTest`, `arraylist`, `ConsolidationSourcePlannerTest`, `.rejects`, `VanillaPistonMoveRuleTest`, `SnapshotEntityGraphTest`, `Boundary`, `SourceHandoverFenceTest`, `ConsolidationCornerReservationCompositionTest`, `ConsolidationCancellationWorkTest`, `SnapshotEnvelopeBatch`, `.bind`, `OwnershipLedger`, `ConsolidationStopProposalTest`, `History`, `SnapshotArmorStandRestore.java`?**
  _High betweenness centrality (0.037) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `INTACT`, `NO_RECORD`, `UNREADABLE` to the rest of the system?**
  _172 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ResidentBorderBandCaptureTest` be split into smaller, more focused modules?**
  _Cohesion score 0.11103896103896103 - nodes in this community are weakly interconnected._
- **Why does `Position` connect `Position` to `ResidentBorderBandCaptureTest`, `Fact`, `VanillaConductorRuleTest`, `VanillaQuasiConnectivityRuleTest`, `TopologyChangeDecisionTest`, `LedgerBackedArbitrationTest`, `VanillaDirectedSignalRuleTest`, `VanillaRepeaterComparatorRuleTest`, `net.minecraft.world.level.ChunkPos`, `Bands`, `.registry`, `VanillaPistonMoveRule`, `BandFactsTest`, `StateResolver`, `RedstoneSetGraphTest`, `MultiBorderPreviewTest`, `ConsolidationSourcePlannerTest`, `VanillaPistonMoveRuleTest`, `Boundary`, `ConsolidationCornerReservationCompositionTest`, `.fail`, `list`, `VanillaDustRuleTest`, `.collect`, `OwnershipLedger`, `VanillaObserverRearNotificationRuleTest`, `Border-only connection detection`, `VanillaObserverRuleTest`?**
  _High betweenness centrality (0.024) - this node is a cross-community bridge._
- **Should `org.spongepowered.asm.mixin.Mixin` be split into smaller, more focused modules?**
  _Cohesion score 0.06572164948453608 - nodes in this community are weakly interconnected._
- **Why does `SyncAdmission` connect `.write` to `path`, `ServerSyncCoordinator`, `ManifestEntry`, `Phase`, `ExecutionSource`?**
  _High betweenness centrality (0.020) - this node is a cross-community bridge._