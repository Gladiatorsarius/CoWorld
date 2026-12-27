# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 492 files · ~317,797 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 8577 nodes · 33047 edges · 408 communities (167 shown, 241 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 3141 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `18cbe7fc`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- ResidentBorderBandCaptureTest
- State
- coremodel.md
- CoWorldServer.java
- HandoverWireTest
- with
- BlockEntityCapture
- steps
- DeltaProducerTest
- Single implementation list
- Client server bootstrap
- ResidentChunkDeltaBindingTest.java
- ResidentChunkSourceDriver
- Family
- InputSnapshotCodecTest
- HelloTest
- AGENTS.md
- pull_request_template.md
- Syncing order
- .prepare
- ClientSyncReceiver
- dry_run
- Fact
- ioexception
- Ownership handover
- BrainCaptureTest
- TransferUnit
- Accept
- CoWorld
- org.junit.jupiter.api.Test
- VanillaQuasiConnectivityRuleTest
- TopologyChangeDecisionTest
- .revisionId
- release_app.py
- assertequals
- Delta sync
- WorldBootstrapStagingTest
- net.minecraft.network.FriendlyByteBuf
- Assignment
- .forSave
- Multi-client arbitration
- Player border handover
- Rejoin
- ManifestBuilder
- Disconnect
- Server configuration
- Entity handover
- BorderTopology
- VanillaDirectedSignalRuleTest
- BandFactsTest
- ClientSyncBridge
- net.minecraft.world.entity.Entity
- Owner
- Chunk
- .around
- ResidentChunkDeltaBindingTest
- net.minecraft.network.codec.StreamCodec
- VanillaRepeaterComparatorRuleTest
- Attempt
- .loadOrCreate
- CacheDeclaration
- HandBackTrackerTest
- net.minecraft.world.level.block.Block
- net.minecraft.world.level.ChunkPos
- ResidentOutputCycleFactsTest
- .project
- HandoverCoordinatorTest
- .write
- SubServer
- CacheMetadata
- with
- java.util.function.BooleanSupplier
- .onInitializeServer
- SyncIdentity
- .touched
- BandSummary
- net.minecraft.core.BlockPos
- HandshakeHandler
- BandTokensTest
- CycleInstallerTest.java
- .prepare
- ManifestValidatorTest
- Position
- OneShotStateMixin
- CachePublisher
- CycleEnvelopeCodec
- ChunkDeltaReceiver
- ModStateVetoEvidenceTest
- release.yml
- SubServerLinkTest
- Snapshot adapter
- AdmittedDeltaTest
- InputReplayWindow
- ManifestEntry
- AdapterManifestTest
- CoWorld release App rollout
- BackgroundSyncQueueTest
- ClaimArbiterTest
- ResidentChunkLightBoundary.java
- .acceptSession
- plan
- stage
- Limits
- CanonicalWriter
- Bugs
- net.minecraft.world.level.biome.Biome
- OwnershipSessions
- SyncAllowance
- VillagerBehaviorCapture
- SubServerLifecycle
- org.spongepowered.asm.mixin.Mixin
- BlockEventCapture
- ConsolidationScopeProjectionTest
- .resolve
- .unsupported
- HandoverCoordinator
- Hosted release App pilot proposal, not started
- SensingCapture
- net.minecraft.nbt.CompoundTag
- CompletedCycles
- net.minecraft.world.level.block.state.BlockState
- CoWorld Handshake
- History
- .snapshotEnvelope
- .get
- LedgerBackedArbitrationTest
- .create
- CanonicalWriterTest
- net.minecraft.network.protocol.common.custom.CustomPacketPayload
- RedstoneSetGraphTest
- .startHandshake
- WorldRoots
- CoWorldCommon
- net.minecraft.util.RandomSource
- MultiBorderPreviewTest
- .of
- ChunkHashComparerTest
- ModSetIdentity
- ClientSubServerHost
- .capture
- PublishedLightGate
- ConsolidationSourcePlannerTest
- Answer
- CoWorldPackets
- Raw
- VanillaPistonMoveRuleTest
- .view
- Stage
- SubServerAgent
- CycleResendAdmissionTest
- Status
- SyncFilePart
- CachePins
- SustainedPingCounterTest
- SyncAdmission
- SnapshotEnvelopeBatch
- AdapterAccessorTest
- SubServerProcess
- LiveClaimFacts
- ObservedStopProjectionTest
- CanonicalNbtTest
- FixedChunkCycleRetentionTest
- CacheUseIndex
- AdapterManifestLoader
- PathCapture
- .band
- Partitions
- VanillaDustRuleTest
- ChunkSectionRestoreTest
- ConsolidationStopProposalTest
- ClientNetworkBridge
- SnapshotAdapter
- InputFrontierBindingTest
- TokenBucketTest
- InputWatermark
- OwnedChunkTickets
- java.io.DataOutput
- net.minecraft.world.entity.LivingEntity
- Reader
- VanillaObserverRuleTest
- FixedChunkCycleEnvelopeTest
- ExtraCapture
- .stage
- RngCaptureTest
- HeartbeatEmitterTest
- .requireFullHeightmaps
- RngCapture
- Boundary
- ClaimRoundsTest
- Reason
- InputScope
- SourceHandoverFenceTest
- ConsolidationReadinessCompositionTest
- .reason
- .committedBytes
- SnapshotEntityGraphTest
- Position
- CompoundFrame
- InputApplierTest
- .requireConsistent
- Technical Plan (Architecture)
- ConsolidationCornerReservationCompositionTest
- .stage
- FakeChild
- .requireSamePlainMetadata
- .tick
- .project
- SimulationDistanceUpdateTest
- SyncSendLedger
- .bind
- .rejection
- list
- ResultBroadcasterTest
- net.minecraft.server.level.ServerLevel
- VanillaObserverRearNotificationRuleTest
- PingProber
- .writeValue
- Future ideas
- Logging
- RemoteChunkApplierTest
- env
- SubServerTpsMeter
- Handshake
- State
- .receiveSimulationDistance
- Standing
- .replaceAtPausedTickTail
- State
- check
- Phase
- SubServerTransport
- Query
- ResendHistoryTest
- Partition
- UpdateResult
- land
- AdapterManifestException
- CancelStatus
- UnknownRandomSource
- Core model: live chunk simulation offloading
- CanonicalReader
- org.junit.jupiter.api.BeforeAll
- Face
- `random` compound
- AdmittedDelta
- Output

## God Nodes (most connected - your core abstractions)
1. `TransferUnit` - 228 edges
2. `Position` - 216 edges
3. `OwnershipLedger` - 150 edges
4. `Chunk` - 131 edges
5. `Boundary` - 129 edges
6. `ManifestEntry` - 119 edges
7. `CanonicalWriter` - 115 edges
8. `SyncManifest` - 112 edges
9. `History` - 98 edges
10. `SubServer` - 93 edges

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

## Communities (408 total, 241 thin omitted)

### Community 0 - "ResidentBorderBandCaptureTest"
Cohesion: 0.11
Nodes (5): BandFactSource, ResidentBorderBandCapture, Request, ResidentBorderBandCaptureTest, BandFactSource

### Community 2 - "coremodel.md"
Cohesion: 0.31
Nodes (4): How a test looks, In-game tests, Testing, CoWorld

### Community 3 - "CoWorldServer.java"
Cohesion: 0.04
Nodes (7): CoWorldLog, CoWorldDefaults, CoWorldLog, ProtocolVersion, Rejection, CoWorldLog, CoWorldLogTest

### Community 4 - "HandoverWireTest"
Cohesion: 0.07
Nodes (9): Abort, Boundary, Commit, FinalState, Frontier, Offer, OwnerRef, HandoverPacketsTest (+1 more)

### Community 5 - "with"
Cohesion: 0.06
Nodes (52): defaults, runs-on, steps, defaults, env, runs-on, steps, timeout-minutes (+44 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.10
Nodes (5): BlockEntityCapture, PistonState, ChunkBlockEntityRestore, BlockEntityCaptureTest, ChunkBlockEntityRestoreTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 9 - "Single implementation list"
Cohesion: 0.09
Nodes (22): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+14 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Start conditions, Sub-server process, TPS guard

### Community 11 - "ResidentChunkDeltaBindingTest.java"
Cohesion: 0.08
Nodes (19): SlotState, ANDESITE, STONE, Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT (+11 more)

### Community 12 - "ResidentChunkSourceDriver"
Cohesion: 0.10
Nodes (11): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+3 more)

### Community 13 - "Family"
Cohesion: 0.04
Nodes (33): Family, CONDUCTORS, DUST, MODS_NONLOCAL, PISTONS_MOVING_BLOCKS, QUASI_CONNECTIVITY, REPEATERS_COMPARATORS, SIGNAL (+25 more)

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.17
Nodes (4): InputSnapshotCodec, Limits, ValueCodec, InputSnapshotCodecTest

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

### Community 19 - ".prepare"
Cohesion: 0.17
Nodes (4): CompositeBehaviorCapture, TimedBehaviorCapture, Slot, Timing

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Fact"
Cohesion: 0.05
Nodes (16): Fact, Query, CONDUCTOR, DIRECT_SIGNAL, SIGNAL, SUPPORT, PlannedFact, UnreadableFacts (+8 more)

### Community 23 - "ioexception"
Cohesion: 0.06
Nodes (4): SyncPackets, SyncAdmissionResult, ExecutionRoot, SyncFailure

### Community 24 - "Ownership handover"
Cohesion: 0.22
Nodes (9): Complete-state scope, Messages, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer (+1 more)

### Community 25 - "BrainCaptureTest"
Cohesion: 0.10
Nodes (5): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "TransferUnit"
Cohesion: 0.05
Nodes (39): TransferUnit, Disarmed, Resumed, ConsolidationCancellationWork, OwnershipLedger, Abort, Attempt, Boundary (+31 more)

### Community 27 - "Accept"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - "org.junit.jupiter.api.Test"
Cohesion: 0.06
Nodes (5): CycleResendHistoryTest, ProtocolVersionTest, CacheUseIndexTest, BorderBandIndexTest, VanillaConductorRuleTest

### Community 33 - "VanillaQuasiConnectivityRuleTest"
Cohesion: 0.11
Nodes (9): Face, DOWN, EAST, NORTH, SOUTH, UP, WEST, Detection (+1 more)

### Community 34 - "TopologyChangeDecisionTest"
Cohesion: 0.17
Nodes (8): Outcome, CLASSIFIED, INCOMPLETE_SAMPLE, RESERVED, STALE_SAMPLE, UNRESOLVED_TOPOLOGY, Result, TopologyChangeDecisionTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 41 - "Assignment"
Cohesion: 0.07
Nodes (11): CrossingPredictor, Assignment, Position, PlayerAuthorityTracker, StandbyChange, TickCompletion, TickStart, Transfer (+3 more)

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
Cohesion: 0.13
Nodes (9): ManifestBuilder, ChangedDuringBuildException, EntryBudget, EntrySink, FileHasher, Stamp, UnsupportedEntryException, SimpleFileVisitor<> (+1 more)

### Community 47 - "Disconnect"
Cohesion: 0.40
Nodes (5): Cache reconciliation, Clean shutdown, Disconnect, Mid-transfer ownership, Ungraceful loss

### Community 48 - "Server configuration"
Cohesion: 0.50
Nodes (4): Admission and ownership, Performance and verification, Server configuration, Transfer and liveness

### Community 49 - "Entity handover"
Cohesion: 0.50
Nodes (4): Entity handover, Ownership and trigger, Related entities and block references, Tick ordering and state

### Community 50 - "BorderTopology"
Cohesion: 0.09
Nodes (12): BorderTopology, Band, DimensionStore, BandChangeTrigger, BorderBandCaptureDriver, BandCapture, BuildHeight, Outcome (+4 more)

### Community 51 - "VanillaDirectedSignalRuleTest"
Cohesion: 0.06
Nodes (4): CoWorldConfig, CoWorldConfigTest, Setting, VanillaDirectedSignalRuleTest

### Community 52 - "BandFactsTest"
Cohesion: 0.16
Nodes (3): BlockEntityShape, ProposedCell, BandFactsTest

### Community 53 - "ClientSyncBridge"
Cohesion: 0.10
Nodes (10): ClientSyncBridge, JoinOutcome, BOUND, NOT_LIVE, NOT_PAIRED, Offer, Play, Retention (+2 more)

### Community 54 - "net.minecraft.world.entity.Entity"
Cohesion: 0.09
Nodes (6): BrainCapture, LiveMemories, Prepared, EntityMemoryCapture, Binding, MovementBehaviorCapture

### Community 55 - "Owner"
Cohesion: 0.09
Nodes (19): ConsolidationAttempts, CancelEvidence, Suppressed, Cancellation, CommitPlan, Endpoint, Group, Id (+11 more)

### Community 56 - "Chunk"
Cohesion: 0.09
Nodes (15): Fixture, ConsolidationReservations, Boundary, Chunk, Revision, Summary, Plan, Identity (+7 more)

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.15
Nodes (4): ResidentChunkDeltaBinding, Change, ChunkCatchUpSession, ResidentChunkDeltaBindingTest

### Community 59 - "net.minecraft.network.codec.StreamCodec"
Cohesion: 0.12
Nodes (4): RedstonePackets, Band, SimulationDistanceUpdate, RedstonePacketsTest

### Community 61 - "Attempt"
Cohesion: 0.22
Nodes (6): SourceHandoverFence, Attempt, Boundary, Cancellation, Entry, Frontier

### Community 63 - "CacheDeclaration"
Cohesion: 0.10
Nodes (17): CacheDeclaration, CacheCompatibilityValidator, Decision, Expectation, Reason, MATCH, NO_CACHE, OTHER_CACHE_FORMAT (+9 more)

### Community 65 - "net.minecraft.world.level.block.Block"
Cohesion: 0.09
Nodes (6): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 66 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.08
Nodes (12): Group, Ownership, SnapshotEntityGraph, Member, Row, ArbitrationRoundReservations, ChunkOwnership, OwnerLookup (+4 more)

### Community 68 - ".project"
Cohesion: 0.13
Nodes (16): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+8 more)

### Community 69 - "HandoverCoordinatorTest"
Cohesion: 0.21
Nodes (4): FinalMarker, Installed, Ready, HandoverCoordinatorTest

### Community 70 - ".write"
Cohesion: 0.20
Nodes (6): ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 71 - "SubServer"
Cohesion: 0.06
Nodes (34): Phase, ACTIVE, COMPLETE, GRACE, RECOVERY, RETURNING, ConsolidationReadiness, HistoryBoundary (+26 more)

### Community 72 - "CacheMetadata"
Cohesion: 0.14
Nodes (3): CacheMetadata, Header, CacheMetadataTest

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "java.util.function.BooleanSupplier"
Cohesion: 0.11
Nodes (11): ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE, COMMITTING (+3 more)

### Community 75 - ".onInitializeServer"
Cohesion: 0.10
Nodes (5): CoWorldServer, LiveClaimFacts.Standing, RedstoneRuleGate, ServerSyncCoordinator, Session

### Community 76 - "SyncIdentity"
Cohesion: 0.07
Nodes (14): CacheEvictionFlow, Pass, Settlement, CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionInventory (+6 more)

### Community 78 - "BandSummary"
Cohesion: 0.14
Nodes (8): BandSummary, AnswerKind, FLAG, LEVEL, UNKNOWN, Fact, Proposed, Shape

### Community 80 - "HandshakeHandler"
Cohesion: 0.10
Nodes (8): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingMonitor, HandBackRequest

### Community 82 - "CycleInstallerTest.java"
Cohesion: 0.12
Nodes (8): CycleInstaller, Outcome, FAILED, INSTALLED, NOTHING_READY, REFUSED_INPUT_FLOOR, REFUSED_PAYLOAD, CycleInstallerTest

### Community 84 - "ManifestValidatorTest"
Cohesion: 0.19
Nodes (3): ManifestValidator, Verdict, ManifestValidatorTest

### Community 85 - "Position"
Cohesion: 0.06
Nodes (20): BandSteps, Bands, Position, UnsupportedDependency, Dependency, VanillaConductorRule, Output, DIRECT (+12 more)

### Community 87 - "OneShotStateMixin"
Cohesion: 0.05
Nodes (6): DoorInteraction, OneShotCapture, TriggerGateAccess, InteractWithDoorMixin, OneShotStateMixin, OneShotFixture

### Community 88 - "CachePublisher"
Cohesion: 0.12
Nodes (3): CachePublisher, SimpleFileVisitor<>, CachePublisherTest

### Community 89 - "CycleEnvelopeCodec"
Cohesion: 0.11
Nodes (7): Change, Group, Target, CycleEnvelopeCodec, Envelope, Limits, CycleEnvelopeCodecTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.24
Nodes (8): Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt, Stalled

### Community 91 - "ModStateVetoEvidenceTest"
Cohesion: 0.09
Nodes (19): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+11 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "SubServerLinkTest"
Cohesion: 0.07
Nodes (5): SubServerLink, Hello, LinkException, SubServerLinkTest, FlushRecorder

### Community 94 - "Snapshot adapter"
Cohesion: 0.08
Nodes (26): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Encoding and restore, Entities and AI, `extra.block_events`, Fail-closed rules (+18 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.09
Nodes (15): InputApplier, Outcome, APPLIED, RETIRED, TICK_NOT_ADVANCING, InputReplayWindow, CausePage, Offer (+7 more)

### Community 97 - "ManifestEntry"
Cohesion: 0.06
Nodes (6): ManifestEntry, RuntimeArtifact, SyncManifest, CacheDeclarationTest, ManifestEntryTest, SyncManifestTest

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 104 - "ResidentChunkLightBoundary.java"
Cohesion: 0.09
Nodes (8): ChunkLightRestore, Layer, ResidentChunkLightBoundary, Access, View, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - "Limits"
Cohesion: 0.10
Nodes (9): Limits, ResidentChunkSnapshotInstall, ExpectedBaseline, Level, CanonicalReaderTest, Block entities: canonical data hygiene, Blocks restore staging, Root field mapping (+1 more)

### Community 109 - "CanonicalWriter"
Cohesion: 0.07
Nodes (5): BlockCapture, CanonicalNbt, CanonicalWriter, ChunkSnapshotCapture, BlockCaptureTest

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 111 - "net.minecraft.world.level.biome.Biome"
Cohesion: 0.19
Nodes (5): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, HolderOwner<>, `extra` chunk metadata

### Community 112 - "OwnershipSessions"
Cohesion: 0.16
Nodes (5): Peer, HandoverPeers, OwnershipSessions, HandoverPeersTest, OwnershipSessionsTest

### Community 113 - "SyncAllowance"
Cohesion: 0.13
Nodes (4): Result, SyncAllowance, CacheEvictionFlowTest, SyncAllowanceTest

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 115 - "SubServerLifecycle"
Cohesion: 0.13
Nodes (3): SubServerLifecycle, SubServerLifecycleTest, java.io.InputStream

### Community 116 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.05
Nodes (27): CompositeBehaviorAccess, OneShotAccess, AcquirePoiMixin, BabyFollowAdultMixin, CompositeBehaviorMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin (+19 more)

### Community 119 - "ConsolidationScopeProjectionTest"
Cohesion: 0.22
Nodes (4): Scope, ConsolidationScopeProjection, HeldMember, ConsolidationScopeProjectionTest

### Community 120 - ".resolve"
Cohesion: 0.11
Nodes (13): EntityGroupMath, Component, Leash, Node, Position, Riding, Topology, EntityOwnershipTracker (+5 more)

### Community 121 - ".unsupported"
Cohesion: 0.12
Nodes (4): WorldBootstrapStaging, AfterManifest, SaveGeneration, SimpleFileVisitor<>

### Community 122 - "HandoverCoordinator"
Cohesion: 0.14
Nodes (6): HandoverCoordinator, Inbound, Outbound, PendingAbort, StopEligibility, Unconfirmed

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.06
Nodes (8): EntityCapture, CreeperSwelling, Overlay, NavigationCapture, Field, SnapshotArmorStandRestore, EntityCaptureTest, SnapshotArmorStandRestoreTest

### Community 126 - "CompletedCycles"
Cohesion: 0.07
Nodes (17): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+9 more)

### Community 127 - "net.minecraft.world.level.block.state.BlockState"
Cohesion: 0.11
Nodes (3): BandTokens, LinkedHashMap<>, VanillaNeighborNotificationRuleTest

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - "History"
Cohesion: 0.06
Nodes (19): DeltaProducer, Produced, BaselineFence, Boundary, Chunk, Frontier, History, InstalledScope (+11 more)

### Community 131 - ".get"
Cohesion: 0.08
Nodes (4): AdapterAccessor, GoalCoverage, GoalField, GoalCoverageTest

### Community 132 - "LedgerBackedArbitrationTest"
Cohesion: 0.16
Nodes (4): LedgerBackedArbitration, MemberSample, Sample, LedgerBackedArbitrationTest

### Community 134 - ".create"
Cohesion: 0.20
Nodes (3): CacheEvictor, Result, CacheEvictorTest

### Community 136 - "net.minecraft.network.protocol.common.custom.CustomPacketPayload"
Cohesion: 0.07
Nodes (5): HandoverRelay, AbortApplied, Stop, SubServerHandoverRelayTest, HandoverRelayTest

### Community 138 - ".startHandshake"
Cohesion: 0.08
Nodes (5): HandshakeClientGameTest, AbstractAppender, ClientSettings, HelloSender, ClientSettingsTest

### Community 139 - "WorldRoots"
Cohesion: 0.21
Nodes (3): WorldRoot, WorldRoots, WorldRootsTest

### Community 140 - "CoWorldCommon"
Cohesion: 0.12
Nodes (15): CoWorldClientClient, CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server ownership tests (+7 more)

### Community 141 - "net.minecraft.util.RandomSource"
Cohesion: 0.12
Nodes (4): NativeScheduledRandom, Access, Claim, NativeScheduledRandomMixin

### Community 144 - "ChunkHashComparerTest"
Cohesion: 0.10
Nodes (12): CanonicalChunkHasher, ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP (+4 more)

### Community 146 - "ClientSubServerHost"
Cohesion: 0.14
Nodes (7): ClientSubServerHost, ProcessFactory, LinkFactory, Log, Plan, ClientSubServerHostTest, InputStream

### Community 149 - "PublishedLightGate"
Cohesion: 0.13
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 161 - "Answer"
Cohesion: 0.12
Nodes (6): Answer, Flag, Unknown, BandSummaryCodec, BandFactSource, BandFactSource

### Community 165 - "VanillaPistonMoveRuleTest"
Cohesion: 0.07
Nodes (10): Footprint, Move, Deferral, DeferralOutcome, DEFER, PROCEED, UNRESOLVED, NativePistonProposalAdapterTest (+2 more)

### Community 166 - ".view"
Cohesion: 0.21
Nodes (3): Round, Claimant, ArbitrationRoundReservationsTest

### Community 167 - "Stage"
Cohesion: 0.22
Nodes (9): Stage, ACTIVE, CLOSED, FAILED, HAND_BACK_SHUTDOWN, HANDOVER, NEGOTIATION, STARTUP_WITHOUT_OWNERSHIP (+1 more)

### Community 182 - "Status"
Cohesion: 0.13
Nodes (13): Status, MISSING, STALE, UNSUPPORTED, WORLD_UNSUPPORTED, NativePistonProposalAdapter, Proposal, ResidentPositionCoverage (+5 more)

### Community 187 - "SyncFilePart"
Cohesion: 0.11
Nodes (3): SyncCacheStatus, SyncFilePart, SyncWireTest

### Community 201 - "CachePins"
Cohesion: 0.10
Nodes (6): CacheDirectoryManager, CachePins, Pin, CacheDirectoryManagerTest, CacheEvictionOrderTest, CachePinsTest

### Community 204 - "SyncAdmission"
Cohesion: 0.10
Nodes (9): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+1 more)

### Community 205 - "SnapshotEnvelopeBatch"
Cohesion: 0.11
Nodes (8): ChestInventoryRestore, ResidentChunkBlockRestore, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, TickRows

### Community 206 - "AdapterAccessorTest"
Cohesion: 0.12
Nodes (4): MethodAccessor, Mismatch, AdapterAccessorTest, Fixture

### Community 207 - "SubServerProcess"
Cohesion: 0.08
Nodes (9): SubServerLauncher, SubServerProcess, Launcher, Limits, Waiter, SubServerLauncherTest, ChildMain, SubServerProcessTest (+1 more)

### Community 208 - "LiveClaimFacts"
Cohesion: 0.10
Nodes (10): LiveClaimFacts, Standing, SessionReadiness, LiveClaimFactsTest, Standing, Claim rounds over the topology, Purpose, Redstone (+2 more)

### Community 211 - "FixedChunkCycleRetentionTest"
Cohesion: 0.12
Nodes (5): ResendHistory, CycleResendHistory, Batch, Result, FixedChunkCycleRetentionTest

### Community 212 - "CacheUseIndex"
Cohesion: 0.19
Nodes (4): CacheUseIndex, AtomicMove, SpaceProbe, State

### Community 250 - "ClientNetworkBridge"
Cohesion: 0.15
Nodes (5): ClientNetworkBridge, SimulationDistanceSender, SubServerHandoverRelay, Link, SimulationDistanceSenderTest

### Community 251 - "SnapshotAdapter"
Cohesion: 0.26
Nodes (6): SnapshotCaptureGameTest, AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

### Community 254 - "InputFrontierBindingTest"
Cohesion: 0.22
Nodes (5): InputFrontierBinding, Candidate, CompletedState, Decoded, InputFrontierBindingTest

### Community 268 - "java.io.DataOutput"
Cohesion: 0.13
Nodes (4): ValueCodec<Chunk>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.20
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 283 - ".stage"
Cohesion: 0.34
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 286 - "HeartbeatEmitterTest"
Cohesion: 0.25
Nodes (3): HeartbeatEmitter, Emitted, HeartbeatEmitterTest

### Community 288 - ".requireFullHeightmaps"
Cohesion: 0.24
Nodes (3): ChunkTerrainRestore, Staged, ChunkTerrainRestoreTest

### Community 291 - "Boundary"
Cohesion: 0.08
Nodes (5): Boundary, Scope, ChunkCatchUpSessionTest, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 294 - "ClaimRoundsTest"
Cohesion: 0.13
Nodes (8): ClaimRoundGameTest, FixedFacts, ClaimRounds, Facts, Seed, Won, ClaimRoundsTest, FakeFacts

### Community 300 - "Reason"
Cohesion: 0.29
Nodes (7): Reason, INTACT, MISSING_FILE, NO_RECORD, OTHER_DIRECTORY, UNREADABLE, WRONG_LENGTH

### Community 302 - "InputScope"
Cohesion: 0.29
Nodes (4): InputDelivery, InputScope, InputSequencer, Action

### Community 306 - ".reason"
Cohesion: 0.10
Nodes (4): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest, SyncAdmissionTest

### Community 307 - ".committedBytes"
Cohesion: 0.10
Nodes (6): SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsageTest

### Community 309 - "Position"
Cohesion: 0.08
Nodes (16): ClaimArbiter, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner, Position (+8 more)

### Community 310 - "CompoundFrame"
Cohesion: 0.23
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 313 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 336 - ".project"
Cohesion: 0.25
Nodes (3): StoppedReceipt, ObservedStopProjection, StopAttemptBinding

### Community 340 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 345 - "list"
Cohesion: 0.04
Nodes (3): ResidentChunkDeltaInstall, ChunkCatchUp, Proposal

### Community 349 - "ResultBroadcasterTest"
Cohesion: 0.41
Nodes (4): ResultBroadcaster, Plan, Subscriber, ResultBroadcasterTest

### Community 351 - "net.minecraft.server.level.ServerLevel"
Cohesion: 0.11
Nodes (13): NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkSourceTrack, Started, NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED (+5 more)

### Community 353 - "PingProber"
Cohesion: 0.17
Nodes (3): PingProber, Echo, Pending

### Community 356 - "Future ideas"
Cohesion: 0.50
Nodes (4): Cheat detection, Direct client-to-client connection, Future ideas, Half server

### Community 358 - "Logging"
Cohesion: 0.29
Nodes (6): Levels, Logging, One logger per module, Rules, What goes at debug, What goes at normal

### Community 362 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 369 - "Handshake"
Cohesion: 0.22
Nodes (9): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Required client (+1 more)

### Community 375 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 382 - ".replaceAtPausedTickTail"
Cohesion: 0.24
Nodes (3): ResidentChunkMetadataRestore, MapRows, ResidentChunkMetadataRestoreTest

### Community 383 - "State"
Cohesion: 0.40
Nodes (5): State, LAUNCHING, NEW, STARTED, STOPPED

### Community 384 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 385 - "Phase"
Cohesion: 0.25
Nodes (8): Phase, ARMED, CANCEL_PENDING, CANCELED, OPEN, REVOKED, STOPPED, SUPPRESSED

### Community 386 - "SubServerTransport"
Cohesion: 0.13
Nodes (3): SubServerTransport, SubServerTransportSocketTest, SubServerTransportTest

### Community 387 - "Query"
Cohesion: 0.40
Nodes (5): Query, CONDUCTOR, DIRECT_SIGNAL, SIGNAL, SUPPORT

### Community 390 - "UpdateResult"
Cohesion: 0.40
Nodes (5): UpdateResult, ACCEPTED, OUT_OF_RANGE, STALE_SEQUENCE, UNKNOWN_SESSION

### Community 391 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 394 - "CancelStatus"
Cohesion: 0.40
Nodes (5): CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED, NEEDS_NATIVE

### Community 401 - "Core model: live chunk simulation offloading"
Cohesion: 0.25
Nodes (8): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Deferred ideas, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 409 - "Face"
Cohesion: 0.29
Nodes (7): Face, DOWN, EAST, NORTH, SOUTH, UP, WEST

### Community 410 - "`random` compound"
Cohesion: 0.29
Nodes (7): Capture and restore, Exact encoding, Narrow native routing, Partition model, `random` compound, Tests, Verified native shape

### Community 412 - "AdmittedDelta"
Cohesion: 0.10
Nodes (13): RemoteChunkApplier, Outcome, APPLIED, FAILED, NOTHING_PENDING, RETIRED, AdmittedDelta, State (+5 more)

### Community 415 - "Output"
Cohesion: 0.50
Nodes (4): Output, ACROSS, NONE, UNMODELLED

## Knowledge Gaps
- **192 isolated node(s):** `BOUND`, `NOT_PAIRED`, `NOT_LIVE`, `INTACT`, `NO_RECORD` (+187 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 1110 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **241 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `TransferUnit` to `CoWorldServer.java`, `HandoverWireTest`, `TopologyChangeDecisionTest`, `assertequals`, `net.minecraft.network.FriendlyByteBuf`, `Assignment`, `Owner`, `Chunk`, `ResidentChunkDeltaBindingTest`, `Attempt`, `HandBackTrackerTest`, `net.minecraft.world.level.ChunkPos`, `HandoverCoordinatorTest`, `SubServer`, `net.minecraft.core.BlockPos`, `ModStateVetoEvidenceTest`, `Snapshot adapter`, `AdapterManifestTest`, `ClaimArbiterTest`, `Limits`, `ConsolidationScopeProjectionTest`, `net.minecraft.nbt.CompoundTag`, `.snapshotEnvelope`, `LedgerBackedArbitrationTest`, `net.minecraft.network.protocol.common.custom.CustomPacketPayload`, `ConsolidationSourcePlannerTest`, `VanillaPistonMoveRuleTest`, `.view`, `SnapshotEnvelopeBatch`, `LiveClaimFacts`, `ObservedStopProjectionTest`, `ConsolidationStopProposalTest`, `ClaimRoundsTest`, `SourceHandoverFenceTest`, `ConsolidationReadinessCompositionTest`, `SnapshotEntityGraphTest`, `Position`, `ConsolidationCornerReservationCompositionTest`, `.bind`, `list`?**
  _High betweenness centrality (0.027) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `BOUND`, `NOT_PAIRED`, `NOT_LIVE` to the rest of the system?**
  _192 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ResidentBorderBandCaptureTest` be split into smaller, more focused modules?**
  _Cohesion score 0.11103896103896103 - nodes in this community are weakly interconnected._
- **Why does `Position` connect `Position` to `ResidentBorderBandCaptureTest`, `Family`, `Fact`, `TransferUnit`, `org.junit.jupiter.api.Test`, `VanillaQuasiConnectivityRuleTest`, `TopologyChangeDecisionTest`, `assertequals`, `BorderTopology`, `VanillaDirectedSignalRuleTest`, `BandFactsTest`, `Chunk`, `VanillaRepeaterComparatorRuleTest`, `SubServer`, `.touched`, `BandSummary`, `net.minecraft.world.level.block.state.BlockState`, `LedgerBackedArbitrationTest`, `RedstoneSetGraphTest`, `MultiBorderPreviewTest`, `.capture`, `ConsolidationSourcePlannerTest`, `Answer`, `VanillaPistonMoveRuleTest`, `Status`, `.band`, `VanillaDustRuleTest`, `VanillaObserverRuleTest`, `ConsolidationCornerReservationCompositionTest`, `list`, `VanillaObserverRearNotificationRuleTest`, `org.junit.jupiter.api.BeforeAll`?**
  _High betweenness centrality (0.027) - this node is a cross-community bridge._
- **Are the 3 inferred relationships involving `Position` (e.g. with `.pack()` and `.unpack()`) actually correct?**
  _`Position` has 3 INFERRED edges - model-reasoned connections that need verification._
- **Should `CoWorldServer.java` be split into smaller, more focused modules?**
  _Cohesion score 0.044263775971093045 - nodes in this community are weakly interconnected._