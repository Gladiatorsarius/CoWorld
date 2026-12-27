# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 521 files · ~338,233 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 8986 nodes · 36304 edges · 414 communities (172 shown, 242 thin omitted)
- Extraction: 87% EXTRACTED · 13% INFERRED · 0% AMBIGUOUS · INFERRED: 4736 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `b2f272da`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- Fact
- WorldBootstrapStaging
- coremodel.md
- ConsolidationHold
- net.minecraft.world.level.ChunkPos
- with
- BlockEntityCapture
- steps
- BorderTopology
- Single implementation list
- Client server bootstrap
- ResidentChunkDeltaBindingTest.java
- BandChangeTrigger
- SyncAllowance
- InputSnapshotCodecTest
- HelloTest
- AGENTS.md
- pull_request_template.md
- Syncing order
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- History
- dry_run
- .capture
- ResidentOutputCycleFactsTest
- Ownership handover
- BrainCaptureTest
- net.minecraft.nbt.CompoundTag
- .rejects
- CoWorld
- Cycle
- VanillaQuasiConnectivityRuleTest
- TopologyChangeDecisionTest
- CachePins
- release_app.py
- VanillaConductorRuleTest
- Delta sync
- WorldBootstrapStagingTest
- ManifestEntry
- Assignment
- uuid
- Multi-client arbitration
- Player border handover
- Rejoin
- ManifestBuilder
- Disconnect
- Server configuration
- Entity handover
- CacheCompatibilityValidatorTest
- .assertEquals
- BandFactsTest
- ClientSyncBridge
- org.spongepowered.asm.mixin.Mixin
- CoWorldConfig
- Chunk
- HandoverWireTest
- ResidentChunkDeltaBindingTest
- Position
- VanillaRepeaterComparatorRuleTest
- Attempt
- .loadOrCreate
- ChunkHashComparerTest
- HandBackTrackerTest
- CacheDirectoryManager
- OwnershipLedger
- org.junit.jupiter.params.ParameterizedTest
- .project
- HandoverCoordinatorTest
- .write
- net.minecraft.nbt.Tag
- PingMonitor
- env
- OwnershipSessions
- Offer
- CacheEvictionGuardTest
- CacheUsage
- State
- FieldAccessor
- HandoverRelayTest
- org.junit.jupiter.api.Test
- ConsolidationAttemptLedgerTest
- .prepare
- ManifestValidatorTest
- Position
- .fixture
- VillagerBehaviorCapture
- CachePublisher
- SubServerLifecycle
- ChunkDeltaReceiver
- ModStateVetoEvidenceTest
- land
- SubServerLinkTest
- Snapshot adapter
- AdmittedDeltaTest
- InputReplayWindow
- GoalCoverage
- CompletedCyclesTest
- CoWorld release App rollout
- OwnerRef
- ConsolidationScopeProjectionTest
- .stage
- .acceptSession
- plan
- stage
- .applyNextAtPausedTickTail
- CanonicalWriter
- Bugs
- ExecutionSource
- .field
- CycleEnvelopeCodec
- .get
- SubServerLifecycleTest
- net.minecraft.network.protocol.common.custom.CustomPacketPayload
- SnapshotAdapter
- ResidentChunkLightBoundary.java
- .resolve
- ReleaseAppTests
- HandoverCoordinator
- Hosted release App pilot proposal, not started
- SensingCapture
- AdapterAccessorTest
- Partitions
- net.minecraft.network.FriendlyByteBuf
- CoWorld Handshake
- list
- AdapterManifestTest
- .onInitializeServer
- LedgerBackedArbitrationTest
- .create
- BandSummary
- SyncWireTest
- RedstoneSetGraphTest
- .around
- net.minecraft.world.level.chunk.LevelChunk
- CoWorldCommon
- .captureSelector
- MultiBorderPreviewTest
- .of
- Stage
- ClaimArbiterTest
- ClientSubServerHost
- ConsolidationReservationCompositionTest.java
- NativeScheduledRandomMixin.java
- ConsolidationSourcePlannerTest
- Snapshot
- InputScope
- VanillaBandFactsTest
- VanillaPistonMoveRuleTest
- ClaimRoundsTest
- RngCapture
- SubServerAgent
- SyncAdmission
- .revisionId
- OneShotFixture
- Technical Plan (Architecture)
- .parse
- FixedChunkCycleEnvelopeTest
- Handshake
- SubServerProcess
- .band
- CacheMetadata
- net.minecraft.world.entity.LivingEntity
- VanillaObserverRearNotificationRuleTest
- OwnedChunkTickets
- NativeSchedulerEligibility
- DeferralOutcome
- .view
- VanillaNeighborNotificationRuleTest
- VanillaDustRuleTest
- .forSave
- .startHandshake
- HandshakeHandler
- AdmittedDelta
- InputFrontierBindingTest
- TokenBucketTest
- InputWatermark
- Accept
- FakeChild
- ConsolidationStopProposalTest
- .forLaunch
- HistoryBoundary
- net.minecraft.core.BlockPos
- CacheUseIndex
- ChunkSectionRestoreTest
- `random` compound
- Facts
- Boundary
- Folder structure
- net.minecraft.nbt.ListTag
- SyncIdentity
- .reason
- ClientNetworkBridge
- .vetoes
- NativeTailCapture
- CacheEvictionFlow
- ConsolidationCornerReservationCompositionTest
- OwnershipSpine
- CanonicalNbtTest
- .encode
- BackgroundSyncQueueTest
- HandshakeClientGameTest.java
- ChestInventoryRestore.java
- LiveClaimFacts.Standing
- .rejection
- AttachmentApiUseTest
- SyncSendLedger
- net.minecraft.server.level.ServerLevel
- UnknownRandomSource
- AdapterManifestLoader
- Testing
- Future ideas
- ResultBroadcasterTest
- Band
- .replaceAtPausedTickTail
- VanillaObserverRuleTest
- CanonicalReader
- Core model: live chunk simulation offloading
- .vanillaFamilies
- CacheEvictionFlowTest
- assertequals
- SubServerTransport
- CycleInstallerTest
- InputApplierTest
- Claimant
- OwnershipLedgerTest
- ModStateVerdict
- .touched
- CoWorldLog
- ChunkCatchUpSession
- .dispatch
- .theShippedManifestDeclaresNineRootsAndAnEmptyModDataRoot
- Reason
- SyncAttempt
- AttachmentApiUse
- Classified
- Face
- CheckedArtifact
- State
- AdapterManifestException
- publish_action
- ChildMain
- .removeEldestEntry

## God Nodes (most connected - your core abstractions)
1. `TransferUnit` - 254 edges
2. `Position` - 216 edges
3. `OwnershipLedger` - 161 edges
4. `Chunk` - 135 edges
5. `ManifestEntry` - 129 edges
6. `Boundary` - 129 edges
7. `History` - 123 edges
8. `SyncManifest` - 121 edges
9. `CanonicalWriter` - 115 edges
10. `SubServer` - 103 edges

## Surprising Connections (you probably didn't know these)
- `Common package` --references--> `CoWorldCommon`  [INFERRED]
  docs/folder-structure.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java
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

## Communities (414 total, 242 thin omitted)

### Community 0 - "Fact"
Cohesion: 0.08
Nodes (9): Fact, BandFactSource, PlannedFact, ResidentBorderBandCapture, Request, ResidentBorderBandCaptureTest, BandFactSource, BandFactSource (+1 more)

### Community 1 - "WorldBootstrapStaging"
Cohesion: 0.10
Nodes (7): SimpleFileVisitor<>, WorldBootstrapStaging, AfterManifest, SimpleFileVisitor<>, SaveGeneration, SimpleFileVisitor<>, WorldManifest

### Community 3 - "ConsolidationHold"
Cohesion: 0.11
Nodes (9): Cancellation, ConsolidationCancellationWork, ConsolidationReadiness, PreparedRoster, Chunk, ConsolidationHold, ConsolidationStopProposal, ReadinessBinding (+1 more)

### Community 4 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.05
Nodes (29): TransferUnit, Proposal, Phase, ACTIVE, COMPLETE, GRACE, RECOVERY, RETURNING (+21 more)

### Community 5 - "with"
Cohesion: 0.06
Nodes (52): defaults, runs-on, steps, defaults, env, runs-on, steps, timeout-minutes (+44 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.09
Nodes (5): BlockEntityCapture, PistonState, ChunkBlockEntityRestore, BlockEntityCaptureTest, ChunkBlockEntityRestoreTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "BorderTopology"
Cohesion: 0.09
Nodes (10): BorderTopology, BorderBandCaptureDriver, BandCapture, BuildHeight, ChunkReadiness, Outcome, Request, Tracked (+2 more)

### Community 9 - "Single implementation list"
Cohesion: 0.09
Nodes (22): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+14 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.25
Nodes (8): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Start conditions, Sub-server process, TPS guard, Who starts the child

### Community 11 - "ResidentChunkDeltaBindingTest.java"
Cohesion: 0.09
Nodes (19): SlotState, ANDESITE, STONE, Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT (+11 more)

### Community 12 - "BandChangeTrigger"
Cohesion: 0.11
Nodes (6): CompositeBehaviorAccess, CompositeBehaviorMixin, ConnectionSendMixin, LevelBlockEventMixin, BandChangeTrigger, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.11
Nodes (7): InputSnapshotCodec, Limits, ValueCodec, InputSnapshotCodecTest, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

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

### Community 20 - "History"
Cohesion: 0.03
Nodes (48): DeltaProducer, Produced, HeartbeatEmitter, Emitted, CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED (+40 more)

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 23 - "ResidentOutputCycleFactsTest"
Cohesion: 0.06
Nodes (12): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+4 more)

### Community 24 - "Ownership handover"
Cohesion: 0.22
Nodes (9): Complete-state scope, Messages, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer (+1 more)

### Community 25 - "BrainCaptureTest"
Cohesion: 0.09
Nodes (5): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.06
Nodes (8): EntityCapture, CreeperSwelling, Overlay, NavigationCapture, Field, SnapshotArmorStandRestore, EntityCaptureTest, SnapshotArmorStandRestoreTest

### Community 27 - ".rejects"
Cohesion: 0.06
Nodes (6): FinalState, Offer, CacheDeclarationTest, Check, CoWorldPacketsValidationTest, HandoverPacketsTest

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - "Cycle"
Cohesion: 0.07
Nodes (5): CycleRelay, Cycle, CycleRelayTest, CyclePacketsTest, SnapshotPacketsTest

### Community 34 - "TopologyChangeDecisionTest"
Cohesion: 0.17
Nodes (8): Outcome, CLASSIFIED, INCOMPLETE_SAMPLE, RESERVED, STALE_SAMPLE, UNRESOLVED_TOPOLOGY, Result, TopologyChangeDecisionTest

### Community 35 - "CachePins"
Cohesion: 0.14
Nodes (5): CachePins, WriteQueue, CacheEvictionOrderTest, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.17
Nodes (26): api(), bump_subject(), checked_jar(), command(), existing_release(), git(), history(), main() (+18 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 40 - "ManifestEntry"
Cohesion: 0.08
Nodes (6): ManifestEntry, RuntimeArtifact, SyncManifest, ManifestEntryTest, SyncManifestTest, ServerSyncCoordinatorTest

### Community 41 - "Assignment"
Cohesion: 0.07
Nodes (14): CrossingPredictor, Assignment, OwnerLookup, Position, LedgerOwnerLookup, PlayerAuthorityTracker, StandbyChange, TickCompletion (+6 more)

### Community 42 - "uuid"
Cohesion: 0.05
Nodes (10): CacheDeclaration, ProtocolVersion, Hello, SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart, ModSetIdentity (+2 more)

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
Cohesion: 0.14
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

### Community 50 - "CacheCompatibilityValidatorTest"
Cohesion: 0.13
Nodes (15): CacheCompatibilityValidator, Decision, Expectation, Reason, MATCH, NO_CACHE, OTHER_CACHE_FORMAT, OTHER_CONTENT (+7 more)

### Community 52 - "BandFactsTest"
Cohesion: 0.07
Nodes (20): BandFacts, Answer, Flag, Unknown, BlockEntityShape, Face, DOWN, EAST (+12 more)

### Community 53 - "ClientSyncBridge"
Cohesion: 0.11
Nodes (10): ClientSyncBridge, JoinOutcome, BOUND, NOT_LIVE, NOT_PAIRED, Offer, Play, Retention (+2 more)

### Community 54 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.04
Nodes (25): OneShotAccess, TriggerGateAccess, AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithDoorMixin, InteractWithMixin (+17 more)

### Community 55 - "CoWorldConfig"
Cohesion: 0.14
Nodes (3): CoWorldConfig, CoWorldConfigTest, Setting

### Community 56 - "Chunk"
Cohesion: 0.07
Nodes (25): Fixture, ConsolidationReservations, BorderBandIndex, Boundary, Chunk, Detection, Revision, Status (+17 more)

### Community 57 - "HandoverWireTest"
Cohesion: 0.08
Nodes (7): Abort, Boundary, Commit, Frontier, Stop, SubServerHandoverRelayTest, HandoverWireTest

### Community 59 - "Position"
Cohesion: 0.10
Nodes (5): ClaimArbiter, Position, ClaimEligibility, Won, ClaimEligibilityTest

### Community 61 - "Attempt"
Cohesion: 0.06
Nodes (23): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+15 more)

### Community 63 - "ChunkHashComparerTest"
Cohesion: 0.12
Nodes (11): ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP, Frontier (+3 more)

### Community 65 - "CacheDirectoryManager"
Cohesion: 0.12
Nodes (3): CacheDirectoryManager, Pin, CacheDirectoryManagerTest

### Community 66 - "OwnershipLedger"
Cohesion: 0.11
Nodes (24): ConsolidationAttempts, CancelEvidence, CommitPlan, Endpoint, Group, Id, NativeCommit, Progress (+16 more)

### Community 68 - ".project"
Cohesion: 0.13
Nodes (16): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+8 more)

### Community 69 - "HandoverCoordinatorTest"
Cohesion: 0.21
Nodes (4): FinalMarker, Installed, Ready, HandoverCoordinatorTest

### Community 70 - ".write"
Cohesion: 0.18
Nodes (6): ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 71 - "net.minecraft.nbt.Tag"
Cohesion: 0.08
Nodes (6): BrainCapture, LiveMemories, Prepared, EntityMemoryCapture, Binding, MovementBehaviorCapture

### Community 72 - "PingMonitor"
Cohesion: 0.12
Nodes (4): PingMonitor, HandBackRequest, SustainedPingCounter, SustainedPingCounterTest

### Community 73 - "env"
Cohesion: 0.13
Nodes (27): steps, steps, BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME (+19 more)

### Community 74 - "OwnershipSessions"
Cohesion: 0.06
Nodes (16): Peer, HandoverPeers, LiveClaimFacts, Standing, OwnershipSessions, SessionReadiness, HandoverPeersTest, LiveClaimFactsTest (+8 more)

### Community 75 - "Offer"
Cohesion: 0.14
Nodes (11): Abort, Attempt, Fence, Offer, Phase, PREPARING, READY, STOP_REQUESTED (+3 more)

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.17
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 77 - "CacheUsage"
Cohesion: 0.16
Nodes (3): CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>

### Community 78 - "State"
Cohesion: 0.15
Nodes (3): PartitionState, State, ChunkSnapshotCaptureTest

### Community 80 - "HandoverRelayTest"
Cohesion: 0.08
Nodes (3): HandoverRelay, AbortApplied, HandoverRelayTest

### Community 81 - "org.junit.jupiter.api.Test"
Cohesion: 0.04
Nodes (8): ResendHistoryTest, SubServerTpsMeterTest, CycleResendHistoryTest, CanonicalWriterTest, ProtocolVersionTest, BandTokensTest, SimulationDistanceUpdateTest, NativePistonProposalAdapterTest

### Community 82 - "ConsolidationAttemptLedgerTest"
Cohesion: 0.23
Nodes (3): Disarmed, Suppressed, ConsolidationAttemptLedgerTest

### Community 83 - ".prepare"
Cohesion: 0.08
Nodes (3): SubServerRuntime, Plan, SubServerRuntimeTest

### Community 84 - "ManifestValidatorTest"
Cohesion: 0.16
Nodes (3): ManifestValidator, Verdict, ManifestValidatorTest

### Community 85 - "Position"
Cohesion: 0.05
Nodes (24): BandSteps, Bands, Position, UnsupportedDependency, Dependency, VanillaConductorRule, Output, DIRECT (+16 more)

### Community 86 - ".fixture"
Cohesion: 0.16
Nodes (3): SyncAdmissionTest, SessionCyclesTest, Fixture

### Community 87 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 88 - "CachePublisher"
Cohesion: 0.10
Nodes (4): CachePublisher, SimpleFileVisitor<>, CachePublisherTest, CacheUsageTest

### Community 89 - "SubServerLifecycle"
Cohesion: 0.15
Nodes (4): SubServerLifecycle, LinkFactory, SubServerTpsMeter, Sample

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.23
Nodes (7): ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt, Stalled

### Community 91 - "ModStateVetoEvidenceTest"
Cohesion: 0.26
Nodes (4): ModStateVetoEvidence, Applicability, Scope, ModStateVetoEvidenceTest

### Community 92 - "land"
Cohesion: 0.09
Nodes (26): needs, permissions, runs-on, timeout-minutes, concurrency, cancel-in-progress, group, if (+18 more)

### Community 93 - "SubServerLinkTest"
Cohesion: 0.07
Nodes (3): SubServerTransportTest, SubServerLinkTest, FlushRecorder

### Community 94 - "Snapshot adapter"
Cohesion: 0.08
Nodes (26): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Encoding and restore, Entities and AI, `extra.block_events`, Fail-closed rules (+18 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.10
Nodes (15): InputApplier, Outcome, APPLIED, RETIRED, TICK_NOT_ADVANCING, InputReplayWindow, CausePage, Offer (+7 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "OwnerRef"
Cohesion: 0.16
Nodes (5): OwnerRef, SubServerOwnership, Tickets, SubServerOwnershipTest, SubServerOwnership.Tickets

### Community 103 - "ConsolidationScopeProjectionTest"
Cohesion: 0.22
Nodes (4): Scope, ConsolidationScopeProjection, HeldMember, ConsolidationScopeProjectionTest

### Community 104 - ".stage"
Cohesion: 0.18
Nodes (7): BlockSnapshotRestore, Level, BlockSnapshotRestoreTest, Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks

### Community 105 - ".acceptSession"
Cohesion: 0.12
Nodes (8): SessionManager, Session, UpdateResult, ACCEPTED, OUT_OF_RANGE, STALE_SEQUENCE, UNKNOWN_SESSION, SessionManagerTest

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - ".applyNextAtPausedTickTail"
Cohesion: 0.09
Nodes (6): Limits, ResidentChunkSnapshotInstall, ExpectedBaseline, ResidentChunkSourceTrack, Started, CanonicalReaderTest

### Community 109 - "CanonicalWriter"
Cohesion: 0.06
Nodes (7): BlockCapture, CanonicalNbt, CanonicalWriter, CompoundFrame, Frame, ListFrame, BlockCaptureTest

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 111 - "ExecutionSource"
Cohesion: 0.16
Nodes (3): ExecutionSource, FrozenExecutionSource, PartSource

### Community 113 - "CycleEnvelopeCodec"
Cohesion: 0.06
Nodes (9): ResendHistory, CycleEnvelopeCodec, Limits, Reader, CycleResendHistory, Batch, CycleEnvelopeCodecTest, Raw (+1 more)

### Community 116 - "net.minecraft.network.protocol.common.custom.CustomPacketPayload"
Cohesion: 0.04
Nodes (10): SubServerLauncher, CoWorldDefaults, CoWorldLog, HandoverPackets, RedstonePackets, SnapshotPackets, SubServerLink, LinkException (+2 more)

### Community 117 - "SnapshotAdapter"
Cohesion: 0.12
Nodes (3): BlockEventCapture, SnapshotAdapter, BlockEventCaptureTest

### Community 119 - "ResidentChunkLightBoundary.java"
Cohesion: 0.10
Nodes (8): ChunkLightRestore, Layer, ResidentChunkLightBoundary, Access, View, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 120 - ".resolve"
Cohesion: 0.10
Nodes (15): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+7 more)

### Community 121 - "ReleaseAppTests"
Cohesion: 0.18
Nodes (5): candidate_plan(), Plan, release_anchor(), ReleaseAppTests, check()

### Community 122 - "HandoverCoordinator"
Cohesion: 0.15
Nodes (6): HandoverCoordinator, Inbound, Outbound, PendingAbort, StopEligibility, Unconfirmed

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - "AdapterAccessorTest"
Cohesion: 0.18
Nodes (3): MethodAccessor, AdapterAccessorTest, Fixture

### Community 126 - "Partitions"
Cohesion: 0.16
Nodes (3): Partition, Partitions, PositionRandom

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 131 - ".onInitializeServer"
Cohesion: 0.11
Nodes (5): CoWorldServer, Rejection, ServerSyncCoordinator, Session, ClaimRoundCadenceTest

### Community 132 - "LedgerBackedArbitrationTest"
Cohesion: 0.15
Nodes (5): LedgerBackedArbitration, MemberSample, Sample, View, LedgerBackedArbitrationTest

### Community 134 - ".create"
Cohesion: 0.20
Nodes (3): CacheEvictor, Result, CacheEvictorTest

### Community 135 - "BandSummary"
Cohesion: 0.14
Nodes (13): BandSummary, AnswerKind, FLAG, LEVEL, UNKNOWN, Fact, Proposed, Query (+5 more)

### Community 137 - "RedstoneSetGraphTest"
Cohesion: 0.08
Nodes (6): Coverage, PARTIAL, UNBOUNDED, Component, BorderBandIndexTest, RedstoneSetGraphTest

### Community 139 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.05
Nodes (9): ChunkSnapshotCapture, NativeScheduledQueueRestore, OrderKey, NativeScheduledTickBoundary, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, NativeScheduledTickBoundaryTest (+1 more)

### Community 140 - "CoWorldCommon"
Cohesion: 0.12
Nodes (13): CoWorldCommon, Logging plan, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create), Levels, Logging, One logger per module, Rules, What goes at debug (+5 more)

### Community 144 - "Stage"
Cohesion: 0.14
Nodes (13): ClientSubServerLane, Planner, Stage, ACTIVE, CLOSED, FAILED, HAND_BACK_SHUTDOWN, HANDOVER (+5 more)

### Community 145 - "ClaimArbiterTest"
Cohesion: 0.14
Nodes (10): HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner, State, View (+2 more)

### Community 146 - "ClientSubServerHost"
Cohesion: 0.15
Nodes (4): ClientSubServerHost, ProcessFactory, ClientSubServerHostTest, InputStream

### Community 147 - "ConsolidationReservationCompositionTest.java"
Cohesion: 0.03
Nodes (50): BandTokens, HELD, MemberView, RESOLVED, DependencyRuleRegistry, Family, CONDUCTORS, DUST (+42 more)

### Community 149 - "NativeScheduledRandomMixin.java"
Cohesion: 0.09
Nodes (6): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, NativeScheduledRandomMixin, PublishedLightGateTest

### Community 161 - "Snapshot"
Cohesion: 0.18
Nodes (3): Snapshot, SnapshotRelay, SnapshotRelayTest

### Community 163 - "InputScope"
Cohesion: 0.18
Nodes (4): InputDelivery, InputScope, InputSequencer, Action

### Community 165 - "VanillaPistonMoveRuleTest"
Cohesion: 0.11
Nodes (4): Move, Deferral, VanillaPistonMoveFootprintTest, VanillaPistonMoveRuleTest

### Community 166 - "ClaimRoundsTest"
Cohesion: 0.19
Nodes (5): ClaimRounds, Facts, Seed, ClaimRoundsTest, FakeFacts

### Community 181 - "SyncAdmission"
Cohesion: 0.17
Nodes (6): SyncAdmission, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 201 - "OneShotFixture"
Cohesion: 0.08
Nodes (3): DoorInteraction, OneShotCapture, OneShotFixture

### Community 203 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 204 - ".parse"
Cohesion: 0.19
Nodes (4): ModStateTable, Entry, ModStateTableTest, ShippedModStateTableTest

### Community 205 - "FixedChunkCycleEnvelopeTest"
Cohesion: 0.10
Nodes (4): FixedChunkCycleRetention, Result, FixedChunkCycleEnvelopeTest, FixedChunkCycleRetentionTest

### Community 206 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Execution-file admission, Handshake, Ping and deadlines, Purpose, Required client, Session state

### Community 207 - "SubServerProcess"
Cohesion: 0.09
Nodes (8): SubServerProcess, Launcher, Limits, Log, Waiter, SubServerLauncherTest, SubServerProcessTest, GatedStream

### Community 209 - "CacheMetadata"
Cohesion: 0.14
Nodes (3): CacheMetadata, Header, CacheMetadataTest

### Community 210 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 213 - "NativeSchedulerEligibility"
Cohesion: 0.22
Nodes (7): NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS, NOT_RESIDENT, WRONG_THREAD, Native scheduler and dispatcher eligibility

### Community 214 - "DeferralOutcome"
Cohesion: 0.50
Nodes (4): DeferralOutcome, DEFER, PROCEED, UNRESOLVED

### Community 215 - ".view"
Cohesion: 0.22
Nodes (3): ArbitrationRoundReservations, Round, ArbitrationRoundReservationsTest

### Community 239 - ".forSave"
Cohesion: 0.10
Nodes (5): WorldManifestEntry, WorldRoot, WorldRoots, WorldManifestTest, WorldRootsTest

### Community 243 - ".startHandshake"
Cohesion: 0.14
Nodes (3): ClientSettings, HelloSender, ClientSettingsTest

### Community 250 - "HandshakeHandler"
Cohesion: 0.09
Nodes (9): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber, Echo (+1 more)

### Community 251 - "AdmittedDelta"
Cohesion: 0.10
Nodes (13): RemoteChunkApplier, Outcome, APPLIED, FAILED, NOTHING_PENDING, RETIRED, AdmittedDelta, State (+5 more)

### Community 254 - "InputFrontierBindingTest"
Cohesion: 0.17
Nodes (6): InputFrontierBinding, Candidate, CompletedState, Decoded, InputFrontierBindingTest, ValueCodec<Chunk>

### Community 268 - "Accept"
Cohesion: 0.09
Nodes (6): Accept, Decline, SubServerFailed, AcceptTest, DeclineTest, SubServerFailedTest

### Community 281 - "HistoryBoundary"
Cohesion: 0.19
Nodes (5): HistoryBoundary, Observation, Receipt, ConsolidationReadinessCompositionTest, ConsolidationReadinessTest

### Community 283 - "net.minecraft.core.BlockPos"
Cohesion: 0.06
Nodes (9): ResidentChunkBlockRestore, UnreadableFacts, BandFactCanary, Declaration, Drift, ProbeGetter, VanillaBandFacts, BandFactCanaryTest (+1 more)

### Community 284 - "CacheUseIndex"
Cohesion: 0.14
Nodes (4): CacheUseIndex, AtomicMove, SpaceProbe, State

### Community 286 - "ChunkSectionRestoreTest"
Cohesion: 0.14
Nodes (5): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, ChunkSectionRestoreTest, HolderOwner<>

### Community 288 - "`random` compound"
Cohesion: 0.29
Nodes (7): Capture and restore, Exact encoding, Narrow native routing, Partition model, `random` compound, Tests, Verified native shape

### Community 289 - "Facts"
Cohesion: 0.08
Nodes (5): ResidentOutputCycleFacts, Facts, DeltaProducerTest, HeartbeatEmitterTest, FixedChunkCycleFactsTest

### Community 291 - "Boundary"
Cohesion: 0.07
Nodes (7): Boundary, Delta, Scope, RemoteChunkApplierTest, ChunkCatchUpSessionTest, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 294 - "Folder structure"
Cohesion: 0.29
Nodes (6): Client package, Common package, Folder structure, Server ownership tests, Server package, Shared tests

### Community 300 - "net.minecraft.nbt.ListTag"
Cohesion: 0.11
Nodes (11): SnapshotEntityGraph, Member, Row, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata (+3 more)

### Community 304 - "SyncIdentity"
Cohesion: 0.13
Nodes (6): CacheEvictionInventory, CacheEvictionOrder, Ranked, UseReader, SyncIdentity, CacheEvictionInventoryTest

### Community 306 - ".reason"
Cohesion: 0.16
Nodes (3): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest

### Community 308 - "ClientNetworkBridge"
Cohesion: 0.13
Nodes (5): ClientNetworkBridge, SimulationDistanceSender, SubServerHandoverRelay, Link, SimulationDistanceSenderTest

### Community 311 - "NativeTailCapture"
Cohesion: 0.27
Nodes (4): NativeTailCapture, Cancellation, Captured, Pending

### Community 312 - "CacheEvictionFlow"
Cohesion: 0.26
Nodes (3): CacheEvictionFlow, Pass, Settlement

### Community 314 - "OwnershipSpine"
Cohesion: 0.25
Nodes (3): TpsGuard, OwnershipSpine, OwnershipSpineTest

### Community 325 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (15): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+7 more)

### Community 349 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 351 - "net.minecraft.server.level.ServerLevel"
Cohesion: 0.12
Nodes (9): NativePistonProposalAdapter, Proposal, ResidentPositionCoverage, Candidate, Proof, VanillaPistonMoveFootprint, Footprint, Refused (+1 more)

### Community 353 - "AdapterManifestLoader"
Cohesion: 0.25
Nodes (5): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestLoader

### Community 355 - "Testing"
Cohesion: 0.67
Nodes (3): How a test looks, In-game tests, Testing

### Community 356 - "Future ideas"
Cohesion: 0.50
Nodes (4): Cheat detection, Direct client-to-client connection, Future ideas, Half server

### Community 359 - "ResultBroadcasterTest"
Cohesion: 0.41
Nodes (4): ResultBroadcaster, Plan, Subscriber, ResultBroadcasterTest

### Community 363 - ".replaceAtPausedTickTail"
Cohesion: 0.09
Nodes (10): ChunkHeightmapRestore, Layer, ChunkTerrainRestore, Staged, ResidentChunkMetadataRestore, MapRows, ChunkHeightmapRestoreTest, ChunkTerrainRestoreTest (+2 more)

### Community 379 - "Core model: live chunk simulation offloading"
Cohesion: 0.25
Nodes (8): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Deferred ideas, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 391 - "Claimant"
Cohesion: 0.16
Nodes (5): ClaimRoundGameTest, FixedFacts, SnapshotCaptureGameTest, Claimant, Ranked

### Community 395 - "ModStateVerdict"
Cohesion: 0.17
Nodes (7): ModStateVerdict, COMPATIBLE, UNVERIFIED, VETOED, ModStateEvidence, TableModStateEvidence, Exchange

### Community 400 - "CoWorldLog"
Cohesion: 0.12
Nodes (4): CoWorldClientClient, CoWorldLog, CoWorldLogTest, Notes

### Community 402 - "ChunkCatchUpSession"
Cohesion: 0.13
Nodes (6): ResidentChunkDeltaBinding, ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 404 - ".dispatch"
Cohesion: 0.16
Nodes (4): NativeScheduledRandom, Access, Claim, NativeScheduledRandomTest

### Community 409 - "Reason"
Cohesion: 0.29
Nodes (7): Reason, INTACT, MISSING_FILE, NO_RECORD, OTHER_DIRECTORY, UNREADABLE, WRONG_LENGTH

### Community 412 - "SyncAttempt"
Cohesion: 0.11
Nodes (11): ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE, COMMITTING (+3 more)

### Community 422 - "Classified"
Cohesion: 0.18
Nodes (13): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+5 more)

### Community 423 - "Face"
Cohesion: 0.29
Nodes (7): Face, DOWN, EAST, NORTH, SOUTH, UP, WEST

### Community 424 - "CheckedArtifact"
Cohesion: 0.38
Nodes (4): CheckedArtifact, stage_build(), stage_ref(), invoke()

### Community 427 - "State"
Cohesion: 0.40
Nodes (5): State, LAUNCHING, NEW, STARTED, STOPPED

### Community 432 - "publish_action"
Cohesion: 0.67
Nodes (4): publish_action(), release_identity(), starter_id(), uploaded_asset()

## Knowledge Gaps
- **195 isolated node(s):** `BOUND`, `NOT_PAIRED`, `NOT_LIVE`, `INTACT`, `NO_RECORD` (+190 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 1139 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **242 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `ConsolidationHold`, `History`, `net.minecraft.nbt.CompoundTag`, `.rejects`, `TopologyChangeDecisionTest`, `Assignment`, `uuid`, `Chunk`, `HandoverWireTest`, `Position`, `Attempt`, `HandBackTrackerTest`, `OwnershipLedger`, `HandoverCoordinatorTest`, `OwnershipSessions`, `Offer`, `HandoverRelayTest`, `ConsolidationAttemptLedgerTest`, `.fixture`, `ModStateVetoEvidenceTest`, `Snapshot adapter`, `OwnerRef`, `ConsolidationScopeProjectionTest`, `.applyNextAtPausedTickTail`, `net.minecraft.network.protocol.common.custom.CustomPacketPayload`, `net.minecraft.network.FriendlyByteBuf`, `list`, `AdapterManifestTest`, `LedgerBackedArbitrationTest`, `ClaimArbiterTest`, `ConsolidationReservationCompositionTest.java`, `ConsolidationSourcePlannerTest`, `VanillaPistonMoveRuleTest`, `ClaimRoundsTest`, `.view`, `ConsolidationStopProposalTest`, `HistoryBoundary`, `net.minecraft.nbt.ListTag`, `.vetoes`, `ConsolidationCornerReservationCompositionTest`, `assertequals`, `Claimant`, `OwnershipLedgerTest`, `Classified`?**
  _High betweenness centrality (0.038) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `BOUND`, `NOT_PAIRED`, `NOT_LIVE` to the rest of the system?**
  _195 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Fact` be split into smaller, more focused modules?**
  _Cohesion score 0.08020344287949922 - nodes in this community are weakly interconnected._
- **Why does `Position` connect `Position` to `Fact`, `ConsolidationHold`, `.capture`, `VanillaQuasiConnectivityRuleTest`, `TopologyChangeDecisionTest`, `VanillaConductorRuleTest`, `.assertEquals`, `BandFactsTest`, `Chunk`, `VanillaRepeaterComparatorRuleTest`, `list`, `LedgerBackedArbitrationTest`, `BandSummary`, `RedstoneSetGraphTest`, `MultiBorderPreviewTest`, `ConsolidationReservationCompositionTest.java`, `ConsolidationSourcePlannerTest`, `VanillaBandFactsTest`, `VanillaPistonMoveRuleTest`, `.band`, `VanillaObserverRearNotificationRuleTest`, `VanillaNeighborNotificationRuleTest`, `VanillaDustRuleTest`, `net.minecraft.core.BlockPos`, `ConsolidationCornerReservationCompositionTest`, `net.minecraft.server.level.ServerLevel`, `VanillaObserverRuleTest`, `.touched`?**
  _High betweenness centrality (0.025) - this node is a cross-community bridge._
- **Should `WorldBootstrapStaging` be split into smaller, more focused modules?**
  _Cohesion score 0.09682539682539683 - nodes in this community are weakly interconnected._
- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `.stage`, `CoWorldCommon`, `NativeSchedulerEligibility`, ``random` compound`, `.replaceAtPausedTickTail`?**
  _High betweenness centrality (0.020) - this node is a cross-community bridge._