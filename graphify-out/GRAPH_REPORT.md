# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 407 files · ~271,578 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 7377 nodes · 28454 edges · 344 communities (145 shown, 199 thin omitted)
- Extraction: 91% EXTRACTED · 9% INFERRED · 0% AMBIGUOUS · INFERRED: 2676 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `1551797a`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- ResidentBorderBandCaptureTest
- org.spongepowered.asm.mixin.Mixin
- coremodel.md
- LedgerBackedArbitrationTest
- with
- BlockEntityCapture
- steps
- FixedChunkCycleFactsTest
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
- OwnershipLedger
- PingProber
- CoWorld
- VanillaConductorRuleTest
- VanillaQuasiConnectivityRuleTest
- TopologyChangeDecisionTest
- SyncAttemptTest
- release_app.py
- net.minecraft.network.protocol.common.custom.CustomPacketPayload
- Delta sync
- WorldBootstrapStagingTest
- ClaimArbiterTest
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
- ClientSyncReceiver
- ServerSyncCoordinator.java
- BrainCaptureTest.java
- Raw
- .committedBytes
- .around
- ResidentChunkDeltaBindingTest
- net.minecraft.util.RandomSource
- VanillaRepeaterComparatorRuleTest
- Attempt
- .loadOrCreate
- CycleEnvelopeCodec
- HandBackTrackerTest.java
- ScheduledTickCapture
- SubServer
- ConsolidationCornerReservationCompositionTest
- .project
- HandoverCoordinatorTest
- .write
- ResidentOutputCycleFactsTest
- Technical Plan (Architecture)
- with
- SyncAttempt
- ServerSyncCoordinator
- CacheEvictionGuardTest
- net.minecraft.nbt.CompoundTag
- net.minecraft.world.level.block.state.BlockState
- SyncSendLedger
- .reason
- InputWatermark
- ResidentOutputCycleFactsTest.java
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
- .rejects
- CompletedCycles
- CoWorld release App rollout
- net.minecraft.world.level.ChunkPos
- net.minecraft.network.FriendlyByteBuf
- ResidentChunkLightBoundary.java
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
- History
- .resolve
- ResidentChunkSourceTrack
- HandoverCoordinator
- Hosted release App pilot proposal, not started
- SensingCapture
- VanillaObserverRearNotificationRuleTest
- net.minecraft.core.BlockPos
- CanonicalWriter
- CoWorld Handshake
- CoWorldServer.java
- AdapterManifestTest
- .captureSelector
- .writeValue
- CycleResendAdmissionTest
- RedstoneSetGraph
- CoWorldPackets
- RedstoneSetGraphTest
- ClientSettings
- FixedChunkCycleRetentionTest
- CoWorldCommon
- GoalCoverage
- MultiBorderPreviewTest
- SubServerProcess
- org.junit.jupiter.params.ParameterizedTest
- OneShotStateMixin
- net.minecraft.nbt.ListTag
- .stage
- PublishedLightGate
- ConsolidationSourcePlannerTest
- CycleEnvelopeCodecTest
- uuid
- ChunkHashComparerTest
- VanillaPistonMoveRuleTest
- SnapshotEntityGraphTest
- .requireSamePlainMetadata
- SubServerAgent
- java.nio.file.SecureDirectoryStream
- Chunk
- WorldRoots
- TokenBucketTest
- InputFrontierBindingTest
- SubServerTransport
- .field
- AdapterAccessorTest
- ChunkSectionRestoreTest
- FakeChild
- .stage
- CompositeBehaviorMixin.java
- .fail
- java.nio.file.FileVisitResult
- SnapshotEnvelopeBatch
- PathCapture
- CoWorldLog
- list
- VanillaDustRuleTest
- Partitions
- CompoundFrame
- UnknownRandomSource
- ConsolidationReservationCompositionTest.java
- ResidentChunkSourceOutputStagingTest
- CanonicalNbtTest
- EntityMemoryCapture
- OwnedChunkTickets
- SyncIdentity
- net.minecraft.world.entity.LivingEntity
- Initial sync
- Frontier
- ObservedStopProjectionTest
- NavigationCapture
- .end
- InputScope
- .stage
- RngCaptureTest
- env
- org.junit.jupiter.api.Test
- ResidentPositionCoverage.java
- check
- .get
- SubServerLifecycle
- State
- SourceHandoverFenceTest
- .bind
- Stage
- .project
- CanonicalReader
- Handshake
- java.nio.channels.FileChannel
- testing.md
- land
- Phase
- SubServerProcessTest
- `random` compound
- PositionRandom
- CancelStatus
- Reader
- Query
- VanillaObserverRuleTest
- State
- GatedStream

## God Nodes (most connected - your core abstractions)
1. `TransferUnit` - 202 edges
2. `Position` - 198 edges
3. `OwnershipLedger` - 136 edges
4. `CanonicalWriter` - 113 edges
5. `SyncManifest` - 104 edges
6. `Chunk` - 99 edges
7. `Boundary` - 98 edges
8. `ManifestEntry` - 88 edges
9. `History` - 79 edges
10. `SubServer` - 79 edges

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

## Communities (344 total, 199 thin omitted)

### Community 0 - "ResidentBorderBandCaptureTest"
Cohesion: 0.08
Nodes (11): BlockEntityShape, ProposedCell, BandFactSource, PlannedFact, UnreadableFacts, ResidentBorderBandCapture, Request, ResidentBorderBandCaptureTest (+3 more)

### Community 1 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.06
Nodes (21): OneShotAccess, AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, PiglinAiMixin, RandomStrollMixin (+13 more)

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

### Community 8 - "FixedChunkCycleFactsTest"
Cohesion: 0.14
Nodes (3): Boundary, Facts, FixedChunkCycleFactsTest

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
Cohesion: 0.17
Nodes (4): CacheUseIndex, AtomicMove, SpaceProbe, State

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.11
Nodes (8): InputSnapshotCodec, Limits, ValueCodec, ValueCodec<Chunk>, InputSnapshotCodecTest, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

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
Cohesion: 0.21
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

### Community 20 - "Decline"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Border-only connection detection"
Cohesion: 0.14
Nodes (14): Band facts, Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Conductor status in 26.3, Dependency-rule requirements, Dust status in 26.3, Minimum detector validation cases (+6 more)

### Community 23 - ".unsupported"
Cohesion: 0.08
Nodes (6): ExecutionSource, SyncFailure, WorldBootstrapStaging, AfterManifest, SaveGeneration, SimpleFileVisitor<>

### Community 24 - "Ownership handover"
Cohesion: 0.22
Nodes (9): Complete-state scope, Messages, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer (+1 more)

### Community 25 - "BrainCaptureTest"
Cohesion: 0.09
Nodes (5): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "OwnershipLedger"
Cohesion: 0.07
Nodes (26): OwnershipLedger, Abort, Attempt, Boundary, Chunk, Commit, Committed, ConsolidationOccupancy (+18 more)

### Community 27 - "PingProber"
Cohesion: 0.09
Nodes (10): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber, Echo (+2 more)

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 34 - "TopologyChangeDecisionTest"
Cohesion: 0.16
Nodes (8): Outcome, CLASSIFIED, INCOMPLETE_SAMPLE, RESERVED, STALE_SAMPLE, UNRESOLVED_TOPOLOGY, Result, TopologyChangeDecisionTest

### Community 35 - "SyncAttemptTest"
Cohesion: 0.13
Nodes (5): CachePins, WriteQueue, CacheEvictionOrderTest, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 37 - "net.minecraft.network.protocol.common.custom.CustomPacketPayload"
Cohesion: 0.06
Nodes (11): Abort, AbortApplied, Boundary, Commit, FinalState, Frontier, Offer, OwnerRef (+3 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 40 - "ClaimArbiterTest"
Cohesion: 0.10
Nodes (16): ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner (+8 more)

### Community 41 - "Assignment"
Cohesion: 0.07
Nodes (14): CrossingPredictor, Assignment, OwnerLookup, Position, LedgerOwnerLookup, PlayerAuthorityTracker, StandbyChange, TickCompletion (+6 more)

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

### Community 50 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.05
Nodes (14): ChestInventoryRestore, NativeScheduledTickBoundary, NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkBlockRestore, CoWorldLog (+6 more)

### Community 53 - "ServerSyncCoordinator.java"
Cohesion: 0.04
Nodes (11): SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart, SyncAdmission, Phase, ABORTED, ADMITTED (+3 more)

### Community 54 - "BrainCaptureTest.java"
Cohesion: 0.08
Nodes (4): BrainCapture, LiveMemories, Prepared, MovementBehaviorCapture

### Community 57 - ".around"
Cohesion: 0.16
Nodes (3): TpsGuard, TpsGuardTest, ActiveCacheAreaTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.16
Nodes (4): ResidentChunkDeltaBinding, Change, ChunkCatchUpSession, ResidentChunkDeltaBindingTest

### Community 59 - "net.minecraft.util.RandomSource"
Cohesion: 0.08
Nodes (5): NativeScheduledRandom, Access, Claim, NativeScheduledRandomMixin, NativeScheduledRandomTest

### Community 61 - "Attempt"
Cohesion: 0.22
Nodes (6): SourceHandoverFence, Attempt, Boundary, Cancellation, Entry, Frontier

### Community 63 - "CycleEnvelopeCodec"
Cohesion: 0.13
Nodes (8): Candidate, Change, Header, Pending, Target, CycleEnvelopeCodec, Envelope, Limits

### Community 64 - "HandBackTrackerTest.java"
Cohesion: 0.13
Nodes (8): HandBackTracker, Phase, ACTIVE, COMPLETE, GRACE, RECOVERY, RETURNING, HandBackTrackerTest

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.07
Nodes (12): ChunkSnapshotCapture, NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, Level, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest (+4 more)

### Community 66 - "SubServer"
Cohesion: 0.08
Nodes (13): ConsolidationReadiness, HistoryBoundary, Observation, PreparedRoster, Receipt, ConsolidationHold, ConsolidationStopProposal, ReadinessBinding (+5 more)

### Community 69 - "HandoverCoordinatorTest"
Cohesion: 0.21
Nodes (4): FinalMarker, Installed, Ready, HandoverCoordinatorTest

### Community 70 - ".write"
Cohesion: 0.20
Nodes (6): ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 72 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.09
Nodes (12): Pin, ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE (+4 more)

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.16
Nodes (3): CoWorldServer, ServerSyncCoordinator, Session

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.14
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 77 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.07
Nodes (5): EntityCapture, CreeperSwelling, Overlay, EntityCaptureTest, SnapshotArmorStandRestoreTest

### Community 79 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 80 - ".reason"
Cohesion: 0.14
Nodes (3): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest

### Community 82 - "ResidentOutputCycleFactsTest.java"
Cohesion: 0.12
Nodes (11): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+3 more)

### Community 85 - "Position"
Cohesion: 0.06
Nodes (24): Bands, Position, UnsupportedDependency, Dependency, Rule, VanillaConductorRule, Output, DIRECT (+16 more)

### Community 87 - ".view"
Cohesion: 0.20
Nodes (3): ArbitrationRoundReservations, Round, ArbitrationRoundReservationsTest

### Community 88 - "CachePublisher"
Cohesion: 0.15
Nodes (3): CachePublisher, SimpleFileVisitor<>, CachePublisherTest

### Community 89 - "Boundary"
Cohesion: 0.12
Nodes (5): Boundary, Delta, Scope, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.24
Nodes (7): ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt, Stalled

### Community 91 - "Classified"
Cohesion: 0.12
Nodes (15): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+7 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.07
Nodes (27): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Encoding and restore, Entities and AI, `extra.block_events`, Fail-closed rules (+19 more)

### Community 95 - "AdmittedDeltaTest"
Cohesion: 0.17
Nodes (8): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED, AdmittedDeltaTest

### Community 96 - "InputReplayWindow"
Cohesion: 0.15
Nodes (10): InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY, RETIRED (+2 more)

### Community 97 - ".rejects"
Cohesion: 0.06
Nodes (8): CacheDeclaration, ManifestEntry, RuntimeArtifact, SyncManifest, CacheDeclarationTest, Check, ManifestEntryTest, SyncManifestTest

### Community 98 - "CompletedCycles"
Cohesion: 0.07
Nodes (16): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+8 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.08
Nodes (11): SnapshotEntityGraph, Member, Row, TransferUnit, View, ActiveCacheArea, BackgroundSyncQueue, Chunk (+3 more)

### Community 104 - "ResidentChunkLightBoundary.java"
Cohesion: 0.10
Nodes (8): ChunkLightRestore, Layer, ResidentChunkLightBoundary, Access, View, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 105 - "ModStateVetoEvidenceTest"
Cohesion: 0.25
Nodes (4): ModStateVetoEvidence, Applicability, Scope, ModStateVetoEvidenceTest

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - ".applyNextAtPausedTickTail"
Cohesion: 0.11
Nodes (4): Limits, ResidentChunkSnapshotInstall, ExpectedBaseline, CanonicalReaderTest

### Community 109 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 112 - "ClientSyncBridge"
Cohesion: 0.14
Nodes (6): ClientNetworkBridge, ClientSyncBridge, Play, Retention, ClientSyncBridgeTest, Link

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.16
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 119 - "History"
Cohesion: 0.15
Nodes (9): Chunk, Frontier, History, InstalledScope, Result, Scope, ConsolidationScopeProjection, HeldMember (+1 more)

### Community 120 - ".resolve"
Cohesion: 0.09
Nodes (15): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+7 more)

### Community 121 - "ResidentChunkSourceTrack"
Cohesion: 0.12
Nodes (5): CanonicalChunkHasher, ResidentChunkDeltaInstall, ResidentChunkSourceTrack, Started, CanonicalChunkHasherTest

### Community 122 - "HandoverCoordinator"
Cohesion: 0.15
Nodes (7): HandoverCoordinator, Inbound, Outbound, Peer, PendingAbort, StopEligibility, Unconfirmed

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 126 - "net.minecraft.core.BlockPos"
Cohesion: 0.05
Nodes (19): Answer, Flag, Unknown, Face, DOWN, EAST, NORTH, SOUTH (+11 more)

### Community 127 - "CanonicalWriter"
Cohesion: 0.09
Nodes (3): BlockCapture, CanonicalNbt, CanonicalWriter

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - "CoWorldServer.java"
Cohesion: 0.07
Nodes (4): ProtocolVersion, SubServerLink, Hello, LinkException

### Community 130 - "AdapterManifestTest"
Cohesion: 0.05
Nodes (9): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, SnapshotAdapter, Envelope (+1 more)

### Community 135 - "RedstoneSetGraph"
Cohesion: 0.13
Nodes (11): BorderBandIndex, Detection, Status, MISSING, STALE, UNSUPPORTED, WORLD_UNSUPPORTED, RedstoneSetGraph (+3 more)

### Community 138 - "ClientSettings"
Cohesion: 0.16
Nodes (3): ClientSettings, HelloSender, ClientSettingsTest

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.13
Nodes (5): CycleResendHistory, Batch, FixedChunkCycleRetention, Result, FixedChunkCycleRetentionTest

### Community 140 - "CoWorldCommon"
Cohesion: 0.09
Nodes (21): CoWorldClientClient, CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server ownership tests (+13 more)

### Community 143 - "SubServerProcess"
Cohesion: 0.08
Nodes (13): SubServerLauncher, SubServerProcess, Launcher, Limits, State, LAUNCHING, NEW, STARTED (+5 more)

### Community 144 - "org.junit.jupiter.params.ParameterizedTest"
Cohesion: 0.14
Nodes (3): CoWorldConfig, CoWorldConfigTest, Setting

### Community 145 - "OneShotStateMixin"
Cohesion: 0.05
Nodes (6): DoorInteraction, OneShotCapture, TriggerGateAccess, InteractWithDoorMixin, OneShotStateMixin, OneShotFixture

### Community 147 - ".stage"
Cohesion: 0.22
Nodes (4): ChunkTerrainRestore, Staged, ChunkTerrainRestoreTest, `extra` chunk metadata

### Community 149 - "PublishedLightGate"
Cohesion: 0.16
Nodes (4): PublishedLightGate, Access, Busy, NativeLightPublicationMixin

### Community 163 - "uuid"
Cohesion: 0.07
Nodes (3): CoWorldDefaults, ExecutionRoot, ServerSyncCoordinatorTest

### Community 164 - "ChunkHashComparerTest"
Cohesion: 0.18
Nodes (10): ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP, Frontier (+2 more)

### Community 165 - "VanillaPistonMoveRuleTest"
Cohesion: 0.10
Nodes (9): Footprint, Move, Deferral, DeferralOutcome, DEFER, PROCEED, UNRESOLVED, VanillaPistonMoveFootprintTest (+1 more)

### Community 181 - "java.nio.file.SecureDirectoryStream"
Cohesion: 0.22
Nodes (4): CacheEvictionFlow, Pass, Settlement, CacheEvictionInventory

### Community 182 - "Chunk"
Cohesion: 0.12
Nodes (11): ConsolidationReservations, Boundary, Chunk, Revision, Summary, ConsolidationSourcePlanner, Plan, BorderProposal (+3 more)

### Community 187 - "WorldRoots"
Cohesion: 0.21
Nodes (3): WorldRoot, WorldRoots, WorldRootsTest

### Community 203 - "InputFrontierBindingTest"
Cohesion: 0.23
Nodes (4): InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest

### Community 204 - "SubServerTransport"
Cohesion: 0.13
Nodes (3): SubServerTransport, SubServerTransportSocketTest, SubServerTransportTest

### Community 205 - ".field"
Cohesion: 0.15
Nodes (3): AdapterAccessor, Mismatch, Timing

### Community 206 - "AdapterAccessorTest"
Cohesion: 0.16
Nodes (3): MethodAccessor, AdapterAccessorTest, Fixture

### Community 209 - ".stage"
Cohesion: 0.34
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 210 - "CompositeBehaviorMixin.java"
Cohesion: 0.16
Nodes (4): CompositeBehaviorAccess, CompositeBehaviorMixin, ConnectionSendMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 211 - ".fail"
Cohesion: 0.09
Nodes (3): PublishedLightGateTest, BorderBandIndexTest, ResidentPositionCoverageTest

### Community 212 - "java.nio.file.FileVisitResult"
Cohesion: 0.19
Nodes (4): SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>

### Community 213 - "SnapshotEnvelopeBatch"
Cohesion: 0.07
Nodes (13): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, ResidentChunkMetadataRestore, MapRows, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows (+5 more)

### Community 215 - "CoWorldLog"
Cohesion: 0.14
Nodes (4): CoWorldLog, CoWorldLog, CoWorldLogTest, Verified native shape

### Community 217 - "list"
Cohesion: 0.06
Nodes (6): FixedChunkCycleFacts, ScopeState, CHANGING, FIXED_ACTIVE, PAUSED, COMPLETE

### Community 239 - "Partitions"
Cohesion: 0.15
Nodes (3): Partition, Partitions, PartitionState

### Community 243 - "CompoundFrame"
Cohesion: 0.23
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 251 - "ConsolidationReservationCompositionTest.java"
Cohesion: 0.12
Nodes (19): HELD, MemberView, INSTANCE, RESOLVED, DependencyRuleRegistry, Coverage, PARTIAL, UNBOUNDED (+11 more)

### Community 268 - "SyncIdentity"
Cohesion: 0.17
Nodes (5): CacheEvictionOrder, Ranked, UseReader, SyncIdentity, CacheEvictionInventoryTest

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 278 - "Initial sync"
Cohesion: 0.20
Nodes (10): Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync, Mod-state policy, Mods, config, runtime and world scope, Order, Purpose (+2 more)

### Community 279 - "Frontier"
Cohesion: 0.07
Nodes (23): ConsolidationAttempts, CancelEvidence, Disarmed, Resumed, Suppressed, Cancellation, CommitPlan, Endpoint (+15 more)

### Community 283 - ".end"
Cohesion: 0.10
Nodes (3): ExtraCapture, BlockCaptureTest, ExtraCaptureTest

### Community 284 - "InputScope"
Cohesion: 0.18
Nodes (5): InputDelivery, InputScope, InputSequencer, Action, Decoded

### Community 289 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 291 - "org.junit.jupiter.api.Test"
Cohesion: 0.05
Nodes (9): SubServerTpsMeterTest, CycleResendHistoryTest, NativeScheduledTickBoundaryTest, ResidentChunkMetadataRestoreTest, ProtocolVersionTest, CacheUseIndexTest, ChunkCatchUpSessionTest, SyncAdmissionTest (+1 more)

### Community 300 - "ResidentPositionCoverage.java"
Cohesion: 0.13
Nodes (8): NativePistonProposalAdapter, Proposal, ResidentPositionCoverage, Candidate, Proof, VanillaPistonMoveFootprint, Refused, Result

### Community 302 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 305 - "SubServerLifecycle"
Cohesion: 0.15
Nodes (5): SubServerLifecycle, LinkFactory, Log, SubServerTpsMeter, Sample

### Community 309 - "Stage"
Cohesion: 0.22
Nodes (9): Stage, ACTIVE, CLOSED, FAILED, HAND_BACK_SHUTDOWN, HANDOVER, NEGOTIATION, STARTUP_WITHOUT_OWNERSHIP (+1 more)

### Community 310 - ".project"
Cohesion: 0.25
Nodes (3): StoppedReceipt, ObservedStopProjection, StopAttemptBinding

### Community 312 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 321 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 322 - "Phase"
Cohesion: 0.25
Nodes (8): Phase, ARMED, CANCEL_PENDING, CANCELED, OPEN, REVOKED, STOPPED, SUPPRESSED

### Community 324 - "`random` compound"
Cohesion: 0.33
Nodes (6): Capture and restore, Exact encoding, Narrow native routing, Partition model, `random` compound, Tests

### Community 334 - "CancelStatus"
Cohesion: 0.40
Nodes (5): CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED, NEEDS_NATIVE

### Community 336 - "Query"
Cohesion: 0.29
Nodes (5): Query, CONDUCTOR, DIRECT_SIGNAL, SIGNAL, SUPPORT

### Community 340 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

## Knowledge Gaps
- **139 isolated node(s):** `NEGOTIATION`, `SYNC_REVALIDATION`, `STARTUP_WITHOUT_OWNERSHIP`, `HANDOVER`, `ACTIVE` (+134 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 944 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **199 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `assertequals`, `LedgerBackedArbitrationTest`, `OwnershipLedger`, `TopologyChangeDecisionTest`, `net.minecraft.network.protocol.common.custom.CustomPacketPayload`, `ClaimArbiterTest`, `Assignment`, `net.minecraft.world.level.chunk.LevelChunk`, `Attempt`, `HandBackTrackerTest.java`, `SubServer`, `ConsolidationCornerReservationCompositionTest`, `HandoverCoordinatorTest`, `net.minecraft.world.level.block.state.BlockState`, `Position`, `.view`, `Classified`, `Snapshot adapter`, `net.minecraft.network.FriendlyByteBuf`, `ModStateVetoEvidenceTest`, `.applyNextAtPausedTickTail`, `History`, `AdapterManifestTest`, `ConsolidationSourcePlannerTest`, `VanillaPistonMoveRuleTest`, `SnapshotEntityGraphTest`, `Chunk`, `SnapshotEnvelopeBatch`, `list`, `ConsolidationReservationCompositionTest.java`, `Frontier`, `ObservedStopProjectionTest`, `SourceHandoverFenceTest`, `.bind`?**
  _High betweenness centrality (0.034) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `NEGOTIATION`, `SYNC_REVALIDATION`, `STARTUP_WITHOUT_OWNERSHIP` to the rest of the system?**
  _139 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ResidentBorderBandCaptureTest` be split into smaller, more focused modules?**
  _Cohesion score 0.08198757763975155 - nodes in this community are weakly interconnected._
- **Why does `Position` connect `Position` to `ResidentBorderBandCaptureTest`, `LedgerBackedArbitrationTest`, `VanillaConductorRuleTest`, `VanillaQuasiConnectivityRuleTest`, `TopologyChangeDecisionTest`, `net.minecraft.world.level.chunk.LevelChunk`, `VanillaDirectedSignalRuleTest`, `VanillaRepeaterComparatorRuleTest`, `SubServer`, `ConsolidationCornerReservationCompositionTest`, `net.minecraft.world.level.block.state.BlockState`, `.view`, `BandFactsTest`, `VanillaObserverRearNotificationRuleTest`, `net.minecraft.core.BlockPos`, `RedstoneSetGraph`, `RedstoneSetGraphTest`, `MultiBorderPreviewTest`, `ConsolidationSourcePlannerTest`, `VanillaPistonMoveRuleTest`, `Chunk`, `.fail`, `list`, `VanillaDustRuleTest`, `ConsolidationReservationCompositionTest.java`, `ResidentPositionCoverage.java`, `.summary`, `VanillaObserverRuleTest`?**
  _High betweenness centrality (0.030) - this node is a cross-community bridge._
- **Should `org.spongepowered.asm.mixin.Mixin` be split into smaller, more focused modules?**
  _Cohesion score 0.060805860805860805 - nodes in this community are weakly interconnected._
- **Why does `CacheDeclaration` connect `.rejects` to `Single implementation list`, `HelloTest`, `Technical Plan (Architecture)`, `net.minecraft.network.FriendlyByteBuf`, `CoWorldServer.java`, `CoWorldPackets`, `ClientSettings`, `Handshake`?**
  _High betweenness centrality (0.025) - this node is a cross-community bridge._