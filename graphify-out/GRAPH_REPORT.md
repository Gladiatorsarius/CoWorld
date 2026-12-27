# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 412 files · ~274,783 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 7469 nodes · 28766 edges · 346 communities (155 shown, 191 thin omitted)
- Extraction: 91% EXTRACTED · 9% INFERRED · 0% AMBIGUOUS · INFERRED: 2699 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `553f11d4`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- ResidentBorderBandCaptureTest
- org.spongepowered.asm.mixin.Mixin
- coremodel.md
- ResidentChunkSourceTrack
- net.minecraft.network.FriendlyByteBuf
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
- .ready
- HandshakeHandler
- CoWorld
- org.junit.jupiter.api.Test
- VanillaQuasiConnectivityRuleTest
- TopologyChangeDecisionTest
- SyncAttemptTest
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
- net.minecraft.core.BlockPos
- VanillaDirectedSignalRuleTest
- SyncFilePart
- .rejects
- BrainCapture
- Raw
- Family
- .around
- ResidentChunkDeltaBindingTest
- net.minecraft.util.RandomSource
- VanillaRepeaterComparatorRuleTest
- Attempt
- .loadOrCreate
- CycleEnvelopeCodec
- HandBackTrackerTest
- ScheduledTickCapture
- History
- .capture
- .project
- HandoverCoordinatorTest
- .write
- ResidentOutputCycleFactsTest
- CacheDeclarationTest
- with
- SyncAttempt
- ServerSyncCoordinator
- CacheEvictionGuardTest
- net.minecraft.nbt.CompoundTag
- net.minecraft.nbt.Tag
- SyncSendLedger
- .reason
- InputWatermark
- SyncCacheStatus
- .prepare
- SyncAllowance
- Position
- CanonicalWriterTest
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
- VanillaNeighborNotificationRuleTest
- .refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished
- ModStateVetoEvidenceTest
- plan
- stage
- .applyNextAtPausedTickTail
- Refusal
- Bugs
- FixedChunkCycleEnvelopeTest
- ClientSyncBridge
- CacheEvictionFlowTest
- VillagerBehaviorCapture
- SubServerLifecycleTest
- BandFactsTest
- BlockEventCapture
- ConsolidationScopeProjectionTest
- .resolve
- ChunkCatchUpSession
- HandoverCoordinator
- Hosted release App pilot proposal, not started
- SensingCapture
- .committedBytes
- ConsolidationCornerReservationCompositionTest
- CanonicalWriter
- CoWorld Handshake
- PingProber
- AdapterManifestTest
- .field
- InputSnapshotCodec
- CycleResendAdmissionTest
- OneShotFixture
- CoWorldPackets
- RedstoneSetGraphTest
- ClientSettings
- FixedChunkCycleRetentionTest
- CoWorldCommon
- InputScope
- MultiBorderPreviewTest
- NativeTailCapture
- org.junit.jupiter.params.ParameterizedTest
- .prepare
- arraylist
- VanillaDustRule
- NativeScheduledRandomMixin.java
- ConsolidationSourcePlannerTest
- CycleEnvelopeCodecTest
- uuid
- ChunkHashComparerTest
- VanillaPistonMoveRuleTest
- SnapshotEntityGraphTest
- SyncAdmissionTest
- SubServerAgent
- CacheEvictionFlow
- Boundary
- WorldRootsTest
- TokenBucketTest
- Chunk
- SubServerTransport
- DependencyRuleRegistryTest
- AdapterAccessorTest
- ConsolidationReadinessCompositionTest
- .tick
- CompositeBehaviorMixin.java
- .fail
- ChunkSectionRestoreTest
- PathCapture
- CoWorldLog
- list
- VanillaDustRuleTest
- State
- CompoundFrame
- UnknownRandomSource
- net.minecraft.world.level.ChunkPos
- CanonicalNbtTest
- OwnedChunkTickets
- SyncIdentity
- net.minecraft.world.entity.LivingEntity
- .requireConsistent
- OwnershipLedger
- ObservedStopProjectionTest
- NavigationCapture
- .end
- ResidentChunkLightBoundary
- .stage
- RngCaptureTest
- env
- VanillaObserverRearNotificationRuleTest
- .preflight
- check
- NodeType
- SourceHandoverFenceTest
- .bind
- SubServerLifecycle
- .project
- CanonicalReader
- SyncAdmission
- testing.md
- land
- Phase
- SubServerProcess
- PositionRandom
- CancelStatus
- Reader
- Fact
- VanillaObserverRuleTest
- OneShotStateMixin
- DeferralOutcome
- NativePistonProposalAdapterTest
- VanillaBandFactsTest
- CoWorldServer
- SnapshotEntityGraph
- NativeSchedulerEligibility
- State
- State
- Output

## God Nodes (most connected - your core abstractions)
1. `Position` - 204 edges
2. `TransferUnit` - 202 edges
3. `OwnershipLedger` - 136 edges
4. `CanonicalWriter` - 113 edges
5. `SyncManifest` - 104 edges
6. `Boundary` - 101 edges
7. `Chunk` - 100 edges
8. `ManifestEntry` - 88 edges
9. `Bands` - 82 edges
10. `History` - 79 edges

## Surprising Connections (you probably didn't know these)
- `Compatibility and cache validity` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- ``subTickCount`` --references--> `TransferUnit`  [INFERRED]
  docs/adapter.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/types/TransferUnit.java
- `Server package` --references--> `CoWorldServer`  [INFERRED]
  docs/folder-structure.md → CoWorld/src/main/java/gladiatorsarius/coworld/server/CoWorldServer.java
- `Dust status in 26.3` --references--> `VanillaDustRule`  [INFERRED]
  docs/redstone.md → CoWorld/src/main/java/gladiatorsarius/coworld/server/redstone/VanillaDustRule.java

## Import Cycles
- None detected.

## Communities (346 total, 191 thin omitted)

### Community 1 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.07
Nodes (20): OneShotAccess, AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, PiglinAiMixin, RandomStrollMixin (+12 more)

### Community 3 - "ResidentChunkSourceTrack"
Cohesion: 0.15
Nodes (4): CanonicalChunkHasher, ResidentChunkSourceTrack, Started, CanonicalChunkHasherTest

### Community 4 - "net.minecraft.network.FriendlyByteBuf"
Cohesion: 0.11
Nodes (3): HandoverPackets, Commit, OwnerRef

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.06
Nodes (9): BlockEntityCapture, PistonState, ChestInventoryRestore, ChunkBlockEntityRestore, Level, BlockEntityCaptureTest, ChestInventoryRestoreTest, ChunkBlockEntityRestoreTest (+1 more)

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "Frontier"
Cohesion: 0.12
Nodes (5): Boundary, Frontier, ResidentOutputCycleFacts, Facts, FixedChunkCycleFactsTest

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

### Community 13 - "CacheUseIndex"
Cohesion: 0.18
Nodes (4): CacheUseIndex, AtomicMove, SpaceProbe, State

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.12
Nodes (6): Limits, ValueCodec, InputSnapshotCodecTest, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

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
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

### Community 20 - "Decline"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Border-only connection detection"
Cohesion: 0.12
Nodes (16): Band facts, Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Conductor status in 26.3, Dependency-rule requirements, Dust status in 26.3, Minimum detector validation cases (+8 more)

### Community 23 - ".unsupported"
Cohesion: 0.10
Nodes (8): SimpleFileVisitor<>, WorldBootstrapStaging, AfterManifest, SimpleFileVisitor<>, SaveGeneration, SimpleFileVisitor<>, WorldRoot, WorldRoots

### Community 24 - "Ownership handover"
Cohesion: 0.22
Nodes (9): Complete-state scope, Messages, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer (+1 more)

### Community 25 - "BrainCaptureTest"
Cohesion: 0.09
Nodes (6): Prepared, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 27 - "HandshakeHandler"
Cohesion: 0.10
Nodes (7): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, SessionManager

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - "org.junit.jupiter.api.Test"
Cohesion: 0.07
Nodes (4): CycleResendHistoryTest, ProtocolVersionTest, ChunkCatchUpSessionTest, VanillaConductorRuleTest

### Community 34 - "TopologyChangeDecisionTest"
Cohesion: 0.16
Nodes (8): Outcome, CLASSIFIED, INCOMPLETE_SAMPLE, RESERVED, STALE_SAMPLE, UNRESOLVED_TOPOLOGY, Result, TopologyChangeDecisionTest

### Community 35 - "SyncAttemptTest"
Cohesion: 0.12
Nodes (5): CachePins, WriteQueue, CacheEvictionOrderTest, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 37 - "net.minecraft.network.protocol.common.custom.CustomPacketPayload"
Cohesion: 0.09
Nodes (6): Abort, AbortApplied, Boundary, Frontier, Stop, HandoverWireTest

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 40 - "LedgerBackedArbitrationTest"
Cohesion: 0.07
Nodes (19): ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner (+11 more)

### Community 41 - "Assignment"
Cohesion: 0.07
Nodes (12): CrossingPredictor, Assignment, OwnerLookup, Position, PlayerAuthorityTracker, StandbyChange, TickCompletion, TickStart (+4 more)

### Community 42 - ".forSave"
Cohesion: 0.15
Nodes (3): WorldManifest, WorldManifestEntry, WorldManifestTest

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

### Community 50 - "net.minecraft.core.BlockPos"
Cohesion: 0.04
Nodes (4): NativeScheduledTickBoundary, ResidentChunkBlockRestore, ChunkCatchUp, ProbeGetter

### Community 52 - "SyncFilePart"
Cohesion: 0.14
Nodes (3): SyncFilePart, ClientSyncReceiver, ClientSyncReceiverTest

### Community 53 - ".rejects"
Cohesion: 0.08
Nodes (5): FinalState, Offer, Check, CoWorldPacketsValidationTest, HandoverPacketsTest

### Community 54 - "BrainCapture"
Cohesion: 0.12
Nodes (3): BrainCapture, LiveMemories, MovementBehaviorCapture

### Community 56 - "Family"
Cohesion: 0.07
Nodes (15): Family, CONDUCTORS, DUST, MODS_NONLOCAL, PISTONS_MOVING_BLOCKS, QUASI_CONNECTIVITY, REPEATERS_COMPARATORS, SIGNAL (+7 more)

### Community 57 - ".around"
Cohesion: 0.16
Nodes (3): TpsGuard, TpsGuardTest, ActiveCacheAreaTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.20
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "net.minecraft.util.RandomSource"
Cohesion: 0.16
Nodes (4): NativeScheduledRandom, Access, Claim, NativeScheduledRandomTest

### Community 61 - "Attempt"
Cohesion: 0.23
Nodes (5): SourceHandoverFence, Attempt, Boundary, Cancellation, Entry

### Community 63 - "CycleEnvelopeCodec"
Cohesion: 0.10
Nodes (9): Candidate, Change, Group, Header, Pending, Target, CycleEnvelopeCodec, Envelope (+1 more)

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.08
Nodes (10): ChunkSnapshotCapture, NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest, Blocks restore staging (+2 more)

### Community 66 - "History"
Cohesion: 0.09
Nodes (9): History, ConsolidationReadiness, HistoryBoundary, Observation, PreparedRoster, Receipt, ConsolidationReadinessTest, ConsolidationReservationCompositionTest (+1 more)

### Community 69 - "HandoverCoordinatorTest"
Cohesion: 0.21
Nodes (4): FinalMarker, Installed, Ready, HandoverCoordinatorTest

### Community 70 - ".write"
Cohesion: 0.16
Nodes (8): ExecutionRoot, ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture, ServerSyncCoordinatorTest

### Community 71 - "ResidentOutputCycleFactsTest"
Cohesion: 0.06
Nodes (12): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+4 more)

### Community 72 - "CacheDeclarationTest"
Cohesion: 0.09
Nodes (13): CacheDeclaration, CacheDeclarationTest, Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema (+5 more)

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.10
Nodes (12): Pin, ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE (+4 more)

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.15
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 77 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.09
Nodes (4): EntityCapture, CreeperSwelling, Overlay, EntityCaptureTest

### Community 78 - "net.minecraft.nbt.Tag"
Cohesion: 0.12
Nodes (4): EntityMemoryCapture, Binding, VisibilityMemoryCapture, VisibilityMemoryCaptureTest

### Community 79 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 80 - ".reason"
Cohesion: 0.14
Nodes (3): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest

### Community 83 - ".prepare"
Cohesion: 0.08
Nodes (3): SubServerRuntime, Plan, SubServerRuntimeTest

### Community 84 - "SyncAllowance"
Cohesion: 0.09
Nodes (3): SyncAllowance, CacheUseIndexTest, SyncAllowanceTest

### Community 85 - "Position"
Cohesion: 0.07
Nodes (17): BandSteps, Bands, Position, UnsupportedDependency, Dependency, Node, VanillaConductorRule, Output (+9 more)

### Community 87 - ".view"
Cohesion: 0.22
Nodes (3): ArbitrationRoundReservations, Round, ArbitrationRoundReservationsTest

### Community 88 - "CachePublisher"
Cohesion: 0.11
Nodes (4): CachePublisher, SimpleFileVisitor<>, SyncFailure, CachePublisherTest

### Community 89 - "Boundary"
Cohesion: 0.11
Nodes (4): Boundary, Scope, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.16
Nodes (9): AdmittedDelta, Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt (+1 more)

### Community 91 - "Classified"
Cohesion: 0.13
Nodes (15): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+7 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "SubServerLinkTest"
Cohesion: 0.08
Nodes (5): SubServerLink, Hello, LinkException, SubServerLinkTest, FlushRecorder

### Community 94 - "Snapshot adapter"
Cohesion: 0.07
Nodes (27): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Encoding and restore, Entities and AI, `extra.block_events`, Fail-closed rules (+19 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.14
Nodes (10): InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY, RETIRED (+2 more)

### Community 97 - "SyncManifest"
Cohesion: 0.09
Nodes (5): ManifestEntry, RuntimeArtifact, SyncManifest, ManifestEntryTest, SyncManifestTest

### Community 98 - "CompletedCycles"
Cohesion: 0.07
Nodes (16): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+8 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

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

### Community 108 - ".applyNextAtPausedTickTail"
Cohesion: 0.09
Nodes (6): CanonicalNbt, Limits, ResidentChunkDeltaInstall, ResidentChunkSnapshotInstall, ExpectedBaseline, CanonicalReaderTest

### Community 109 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 112 - "ClientSyncBridge"
Cohesion: 0.13
Nodes (6): ClientNetworkBridge, ClientSyncBridge, Play, Retention, ClientSyncBridgeTest, Link

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 115 - "SubServerLifecycleTest"
Cohesion: 0.10
Nodes (4): FakeChild, Stdin, SubServerLifecycleTest, java.io.InputStream

### Community 116 - "BandFactsTest"
Cohesion: 0.16
Nodes (5): BandFacts, BlockEntityShape, ProposedCell, Rule, BandFactsTest

### Community 119 - "ConsolidationScopeProjectionTest"
Cohesion: 0.22
Nodes (4): Scope, ConsolidationScopeProjection, HeldMember, ConsolidationScopeProjectionTest

### Community 120 - ".resolve"
Cohesion: 0.10
Nodes (15): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+7 more)

### Community 121 - "ChunkCatchUpSession"
Cohesion: 0.20
Nodes (5): ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 122 - "HandoverCoordinator"
Cohesion: 0.15
Nodes (7): HandoverCoordinator, Inbound, Outbound, Peer, PendingAbort, StopEligibility, Unconfirmed

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - ".committedBytes"
Cohesion: 0.12
Nodes (4): CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsageTest

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - "PingProber"
Cohesion: 0.22
Nodes (3): PingProber, Echo, Pending

### Community 130 - "AdapterManifestTest"
Cohesion: 0.05
Nodes (9): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, SnapshotAdapter, Envelope (+1 more)

### Community 131 - ".field"
Cohesion: 0.09
Nodes (4): GoalCoverage, GoalField, Timing, GoalCoverageTest

### Community 132 - "InputSnapshotCodec"
Cohesion: 0.23
Nodes (3): InputSnapshotCodec, CappedBytes, Decoded

### Community 134 - "CycleResendAdmissionTest"
Cohesion: 0.19
Nodes (3): CycleResendHistory, Batch, CycleResendAdmissionTest

### Community 136 - "CoWorldPackets"
Cohesion: 0.10
Nodes (9): CoWorldPackets, Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose (+1 more)

### Community 137 - "RedstoneSetGraphTest"
Cohesion: 0.12
Nodes (5): Coverage, PARTIAL, UNBOUNDED, Component, RedstoneSetGraphTest

### Community 138 - "ClientSettings"
Cohesion: 0.17
Nodes (3): ClientSettings, HelloSender, ClientSettingsTest

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.20
Nodes (3): FixedChunkCycleRetention, Result, FixedChunkCycleRetentionTest

### Community 140 - "CoWorldCommon"
Cohesion: 0.09
Nodes (21): CoWorldClientClient, CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server ownership tests (+13 more)

### Community 141 - "InputScope"
Cohesion: 0.23
Nodes (4): InputDelivery, InputScope, InputSequencer, Action

### Community 143 - "NativeTailCapture"
Cohesion: 0.30
Nodes (4): NativeTailCapture, Cancellation, Captured, Pending

### Community 144 - "org.junit.jupiter.params.ParameterizedTest"
Cohesion: 0.14
Nodes (3): CoWorldConfig, CoWorldConfigTest, Setting

### Community 147 - "VanillaDustRule"
Cohesion: 0.19
Nodes (6): Query, CONDUCTOR, DIRECT_SIGNAL, SIGNAL, SUPPORT, VanillaDustRule

### Community 149 - "NativeScheduledRandomMixin.java"
Cohesion: 0.11
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, NativeScheduledRandomMixin

### Community 150 - "ConsolidationSourcePlannerTest"
Cohesion: 0.21
Nodes (6): ReservationStatus, ACTIVE, CANCELING, EXPIRED_PENDING_RETIREMENT, UnitSources, ConsolidationSourcePlannerTest

### Community 163 - "uuid"
Cohesion: 0.03
Nodes (5): CoWorldDefaults, ProtocolVersion, SyncPackets, SyncAdmissionResult, CoWorldLog

### Community 164 - "ChunkHashComparerTest"
Cohesion: 0.18
Nodes (10): ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP, Frontier (+2 more)

### Community 165 - "VanillaPistonMoveRuleTest"
Cohesion: 0.11
Nodes (5): Footprint, Move, Deferral, VanillaPistonMoveFootprintTest, VanillaPistonMoveRuleTest

### Community 181 - "CacheEvictionFlow"
Cohesion: 0.35
Nodes (3): CacheEvictionFlow, Pass, Settlement

### Community 182 - "Boundary"
Cohesion: 0.09
Nodes (19): BorderBandIndex, Boundary, Chunk, Detection, Revision, Status, MISSING, STALE (+11 more)

### Community 203 - "Chunk"
Cohesion: 0.22
Nodes (6): Chunk, InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest, ValueCodec<Chunk>

### Community 204 - "SubServerTransport"
Cohesion: 0.12
Nodes (3): SubServerTransport, SubServerTransportSocketTest, SubServerTransportTest

### Community 206 - "AdapterAccessorTest"
Cohesion: 0.09
Nodes (5): AdapterAccessor, MethodAccessor, Mismatch, AdapterAccessorTest, Fixture

### Community 210 - "CompositeBehaviorMixin.java"
Cohesion: 0.10
Nodes (6): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin, ConnectionSendMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 211 - ".fail"
Cohesion: 0.09
Nodes (3): PublishedLightGateTest, BorderBandIndexTest, ResidentPositionCoverageTest

### Community 213 - "ChunkSectionRestoreTest"
Cohesion: 0.06
Nodes (15): ChunkHeightmapRestore, Layer, ChunkSectionRestore, ChunkTerrainRestore, Staged, ResidentChunkBiomeRestore, Change, ResidentChunkMetadataRestore (+7 more)

### Community 215 - "CoWorldLog"
Cohesion: 0.09
Nodes (10): CoWorldLog, CoWorldLog, CoWorldLogTest, Capture and restore, Exact encoding, Narrow native routing, Partition model, `random` compound (+2 more)

### Community 217 - "list"
Cohesion: 0.04
Nodes (7): FixedChunkCycleFacts, Result, ScopeState, CHANGING, FIXED_ACTIVE, PAUSED, Proposal

### Community 239 - "State"
Cohesion: 0.08
Nodes (6): RngCapture, Partition, Partitions, PartitionState, State, ChunkSnapshotCaptureTest

### Community 243 - "CompoundFrame"
Cohesion: 0.23
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 251 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.04
Nodes (42): Frontier, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow, TickRows (+34 more)

### Community 268 - "SyncIdentity"
Cohesion: 0.12
Nodes (6): CacheEvictionInventory, CacheEvictionOrder, Ranked, UseReader, SyncIdentity, CacheEvictionInventoryTest

### Community 279 - "OwnershipLedger"
Cohesion: 0.05
Nodes (46): ConsolidationAttempts, CancelEvidence, Disarmed, Resumed, Suppressed, Cancellation, CommitPlan, Endpoint (+38 more)

### Community 283 - ".end"
Cohesion: 0.09
Nodes (3): ExtraCapture, BlockCaptureTest, ExtraCaptureTest

### Community 284 - "ResidentChunkLightBoundary"
Cohesion: 0.27
Nodes (3): ResidentChunkLightBoundary, Access, View

### Community 288 - "RngCaptureTest"
Cohesion: 0.19
Nodes (3): RngCaptureTest, LegacyRandomSource, LegacyRandomSource

### Community 289 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 300 - ".preflight"
Cohesion: 0.18
Nodes (8): NativePistonProposalAdapter, Proposal, ResidentPositionCoverage, Candidate, Proof, VanillaPistonMoveFootprint, Refused, Result

### Community 302 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 306 - "NodeType"
Cohesion: 0.67
Nodes (3): NodeType, BLOCK, VIRTUAL_QC

### Community 309 - "SubServerLifecycle"
Cohesion: 0.11
Nodes (14): SubServerLifecycle, LinkFactory, Stage, ACTIVE, CLOSED, FAILED, HAND_BACK_SHUTDOWN, HANDOVER (+6 more)

### Community 310 - ".project"
Cohesion: 0.23
Nodes (3): StoppedReceipt, ObservedStopProjection, StopAttemptBinding

### Community 313 - "SyncAdmission"
Cohesion: 0.10
Nodes (9): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+1 more)

### Community 321 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 322 - "Phase"
Cohesion: 0.25
Nodes (8): Phase, ARMED, CANCEL_PENDING, CANCELED, OPEN, REVOKED, STOPPED, SUPPRESSED

### Community 323 - "SubServerProcess"
Cohesion: 0.08
Nodes (9): SubServerLauncher, SubServerProcess, Launcher, Limits, Waiter, SubServerLauncherTest, ChildMain, SubServerProcessTest (+1 more)

### Community 334 - "CancelStatus"
Cohesion: 0.40
Nodes (5): CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED, NEEDS_NATIVE

### Community 336 - "Fact"
Cohesion: 0.05
Nodes (24): Answer, Flag, Unknown, Face, DOWN, EAST, NORTH, SOUTH (+16 more)

### Community 344 - "OneShotStateMixin"
Cohesion: 0.13
Nodes (3): DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 345 - "DeferralOutcome"
Cohesion: 0.18
Nodes (4): DeferralOutcome, DEFER, PROCEED, UNRESOLVED

### Community 352 - "SnapshotEntityGraph"
Cohesion: 0.17
Nodes (5): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row, SnapshotArmorStandRestoreTest

### Community 356 - "NativeSchedulerEligibility"
Cohesion: 0.33
Nodes (6): NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS, NOT_RESIDENT, WRONG_THREAD

### Community 357 - "State"
Cohesion: 0.33
Nodes (6): State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 358 - "State"
Cohesion: 0.40
Nodes (5): State, LAUNCHING, NEW, STARTED, STOPPED

### Community 362 - "Output"
Cohesion: 0.50
Nodes (4): Output, ACROSS, NONE, UNMODELLED

## Knowledge Gaps
- **149 isolated node(s):** `NEGOTIATION`, `SYNC_REVALIDATION`, `STARTUP_WITHOUT_OWNERSHIP`, `HANDOVER`, `ACTIVE` (+144 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 957 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **191 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `net.minecraft.network.FriendlyByteBuf`, `.ready`, `TopologyChangeDecisionTest`, `net.minecraft.network.protocol.common.custom.CustomPacketPayload`, `LedgerBackedArbitrationTest`, `Assignment`, `net.minecraft.core.BlockPos`, `.rejects`, `Attempt`, `HandBackTrackerTest`, `History`, `HandoverCoordinatorTest`, `.view`, `Classified`, `Snapshot adapter`, `ModStateVetoEvidenceTest`, `.applyNextAtPausedTickTail`, `BlockEventCapture`, `ConsolidationScopeProjectionTest`, `ConsolidationCornerReservationCompositionTest`, `AdapterManifestTest`, `arraylist`, `ConsolidationSourcePlannerTest`, `uuid`, `VanillaPistonMoveRuleTest`, `SnapshotEntityGraphTest`, `Boundary`, `ConsolidationReadinessCompositionTest`, `list`, `OwnershipLedger`, `ObservedStopProjectionTest`, `SourceHandoverFenceTest`, `.bind`, `SnapshotEntityGraph`?**
  _High betweenness centrality (0.049) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `NEGOTIATION`, `SYNC_REVALIDATION`, `STARTUP_WITHOUT_OWNERSHIP` to the rest of the system?**
  _149 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `org.spongepowered.asm.mixin.Mixin` be split into smaller, more focused modules?**
  _Cohesion score 0.06848994857410004 - nodes in this community are weakly interconnected._
- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `ScheduledTickCapture`, `CoWorldCommon`, `ChunkSectionRestoreTest`, `CoWorldLog`?**
  _High betweenness centrality (0.042) - this node is a cross-community bridge._
- **Should `net.minecraft.network.FriendlyByteBuf` be split into smaller, more focused modules?**
  _Cohesion score 0.11400966183574879 - nodes in this community are weakly interconnected._
- **Why does ``subTickCount`` connect `Snapshot adapter` to `net.minecraft.world.level.ChunkPos`?**
  _High betweenness centrality (0.027) - this node is a cross-community bridge._