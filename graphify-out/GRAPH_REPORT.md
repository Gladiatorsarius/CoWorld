# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 315 files · ~191,214 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 5257 nodes · 19351 edges · 256 communities (117 shown, 139 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 1909 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `c7e78614`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- ClientSyncReceiver
- LedgerBackedArbitrationTest
- coremodel.md
- CoWorldCommon.java
- net.minecraft.network.FriendlyByteBuf
- with
- BlockEntityCapture
- steps
- net.minecraft.nbt.CompoundTag
- Single implementation list
- Client server bootstrap
- ResidentChunkDeltaBindingTest.java
- Core model: live chunk simulation offloading
- .loadOrCreate
- InputSnapshotCodecTest
- HelloTest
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
- ResidentBorderBandCaptureTest
- PingProber
- CoWorld
- TopologyChangeDecisionTest
- OwnershipLedger
- net.minecraft.nbt.ListTag
- SyncAttemptTest
- release_app.py
- Delta sync
- FixedChunkCycleEnvelopeTest
- arraylist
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
- .field
- RngCaptureTest
- net.minecraft.nbt.Tag
- ExtraCapture
- Boundary
- CycleEnvelopeCodec
- ResidentChunkDeltaBindingTest
- FixedChunkCycleFactsTest
- assertequals
- Attempt
- org.junit.jupiter.params.ParameterizedTest
- OneShotFixture
- ObservedStopProjectionTest
- ScheduledTickCapture
- .rejects
- net.minecraft.world.level.ChunkPos
- .project
- Boundary
- .reason
- .prepare
- CycleEnvelopeCodecTest
- with
- SyncAttempt
- ServerSyncCoordinator
- ManifestBuilder
- AdapterManifestTest
- .stage
- .select
- PublishedLightGate
- InputWatermark
- State
- CoWorldLog
- CoWorldPacketsValidationTest
- Position
- AdapterManifestLoader
- CachePublisher
- CompletedCyclesTest
- ChunkDeltaReceiver
- net.minecraft.world.level.chunk.LevelChunk
- release.yml
- ResidentOutputCycleFactsTest.java
- Snapshot adapter
- AdmittedDeltaTest
- InputReplayWindow
- .refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished
- CompletedCycles
- CoWorld release App rollout
- BackgroundSyncQueueTest
- .put
- list
- .stage
- plan
- stage
- SyncSendLedger
- org.spongepowered.asm.mixin.Mixin
- Bugs
- ResidentChunkSourceOutputStagingTest
- ResidentChunkLightBoundary.java
- SyncAdmissionResult
- Limits
- TokenBucketTest
- Raw
- BlockEventCapture
- .requireConsistent
- .resolve
- .add
- .replaceAtPausedTickTail
- Hosted release App pilot proposal, not started
- SensingCapture.java
- SyncWireTest
- OneShotAccess
- .applyNextAtPausedTickTail
- CoWorld Handshake
- ServerSyncCoordinator.java
- CompoundFrame
- SourceHandoverFenceTest
- CanonicalWriter
- CycleResendAdmissionTest
- CanonicalNbtTest
- org.junit.jupiter.api.Test
- .band
- ChestInventoryRestore.java
- NavigationCapture
- .stage
- Refusal
- InputScope
- SyncAllowance
- Reader
- ConsolidationStopProposalTest
- BlockEntityCaptureTest
- Technical Plan (Architecture)
- java.nio.file.FileVisitResult
- ConsolidationSourcePlannerTest
- SnapshotEntityGraphTest
- ChunkHashComparerTest
- .stage
- .project
- .bind
- VillagerBehaviorCapture
- ConnectionSendMixin.java
- .writeValue
- RngCapture
- InputFrontierBindingTest
- FixedChunkCycleRetentionTest
- SyncFilePart
- Phase
- env
- ScheduledTickCaptureTest
- check
- CanonicalReader
- land
- net.minecraft.world.entity.LivingEntity
- PathCapture
- Handshake
- SnapshotArmorStandRestore.java
- .loadManifest
- .requireSamePlainMetadata
- PiglinAiMixin.java
- LightChunkGetter
- State
- VanillaObserverRearNotificationRuleTest
- AdapterManifestException
- CancelStatus
- testing.md
- State
- SnapshotEnvelopeBatch
- UnknownRandomSource
- ExecutionRoot
- Root field mapping
- Admission
- Partition

## God Nodes (most connected - your core abstractions)
1. `TransferUnit` - 126 edges
2. `CanonicalWriter` - 113 edges
3. `SyncManifest` - 94 edges
4. `OwnershipLedger` - 87 edges
5. `ManifestEntry` - 83 edges
6. `BrainCaptureTest` - 69 edges
7. `CompletedCycles` - 64 edges
8. `RuntimeArtifact` - 61 edges
9. `History` - 60 edges
10. `AdapterManifestTest` - 56 edges

## Surprising Connections (you probably didn't know these)
- `Exchange` --references--> `CoWorldPackets`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Compatibility and cache validity` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Hello validation and cache handoff` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Packet and component responsibilities` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- ``subTickCount`` --references--> `TransferUnit`  [INFERRED]
  docs/adapter.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/types/TransferUnit.java

## Import Cycles
- None detected.

## Communities (256 total, 139 thin omitted)

### Community 1 - "LedgerBackedArbitrationTest"
Cohesion: 0.07
Nodes (20): ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner (+12 more)

### Community 3 - "CoWorldCommon.java"
Cohesion: 0.09
Nodes (18): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server package, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create) (+10 more)

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.09
Nodes (4): EntityCapture, CreeperSwelling, Overlay, EntityCaptureTest

### Community 9 - "Single implementation list"
Cohesion: 0.10
Nodes (21): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+13 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Same-process mod environment, Start conditions, TPS guard

### Community 11 - "ResidentChunkDeltaBindingTest.java"
Cohesion: 0.08
Nodes (19): SlotState, ANDESITE, STONE, Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT (+11 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - ".loadOrCreate"
Cohesion: 0.15
Nodes (3): IdentityStore, SyncIdentity, IdentityStoreTest

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.10
Nodes (8): InputSnapshotCodec, Decoded, Limits, ValueCodec, InputSnapshotCodecTest, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

### Community 15 - "HelloTest"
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
Cohesion: 0.22
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

### Community 20 - "Decline"
Cohesion: 0.13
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

### Community 26 - "ResidentBorderBandCaptureTest"
Cohesion: 0.13
Nodes (4): ResidentChunkBiomeRestore, Change, HolderOwner<>, ResidentBorderBandCaptureTest

### Community 27 - "PingProber"
Cohesion: 0.08
Nodes (10): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber, Echo (+2 more)

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - "TopologyChangeDecisionTest"
Cohesion: 0.17
Nodes (8): Outcome, CLASSIFIED, INCOMPLETE_SAMPLE, RESERVED, STALE_SAMPLE, UNRESOLVED_TOPOLOGY, Result, TopologyChangeDecisionTest

### Community 33 - "OwnershipLedger"
Cohesion: 0.07
Nodes (29): OwnershipLedger, Abort, Attempt, Boundary, Chunk, Commit, ConsolidationOccupancy, HELD (+21 more)

### Community 35 - "SyncAttemptTest"
Cohesion: 0.14
Nodes (5): CachePins, Guard, WriteQueue, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 41 - "Assignment"
Cohesion: 0.08
Nodes (11): CrossingPredictor, Assignment, OwnerLookup, Position, PlayerAuthorityTracker, StandbyChange, TickCompletion, TickStart (+3 more)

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

### Community 46 - ".view"
Cohesion: 0.21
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
Cohesion: 0.12
Nodes (7): ClientNetworkBridge, CoWorldClientClient, ClientSyncBridge, Play, Retention, ClientSyncBridgeTest, Link

### Community 52 - ".field"
Cohesion: 0.05
Nodes (9): AdapterAccessor, MethodAccessor, Mismatch, GoalCoverage, GoalField, Timing, AdapterAccessorTest, Fixture (+1 more)

### Community 54 - "net.minecraft.nbt.Tag"
Cohesion: 0.10
Nodes (5): BrainCapture, LiveMemories, EntityMemoryCapture, Binding, MovementBehaviorCapture

### Community 56 - "Boundary"
Cohesion: 0.07
Nodes (6): Boundary, Scope, ChunkCatchUpSession, ChunkCatchUpSessionTest, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 57 - "CycleEnvelopeCodec"
Cohesion: 0.16
Nodes (6): Change, Group, Target, CycleEnvelopeCodec, Envelope, Limits

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.19
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "FixedChunkCycleFactsTest"
Cohesion: 0.12
Nodes (3): ResidentOutputCycleFacts, Facts, FixedChunkCycleFactsTest

### Community 61 - "Attempt"
Cohesion: 0.22
Nodes (6): SourceHandoverFence, Attempt, Boundary, Cancellation, Entry, Frontier

### Community 62 - "org.junit.jupiter.params.ParameterizedTest"
Cohesion: 0.14
Nodes (3): CoWorldConfig, CoWorldConfigTest, Setting

### Community 63 - "OneShotFixture"
Cohesion: 0.08
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, OneShotFixture

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.11
Nodes (5): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest

### Community 66 - ".rejects"
Cohesion: 0.12
Nodes (4): CacheDeclaration, CacheDeclarationTest, Check, 9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)

### Community 67 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.06
Nodes (23): TransferUnit, ConsolidationReadiness, HistoryBoundary, Observation, PreparedRoster, Receipt, ConsolidationReservations, Committed (+15 more)

### Community 69 - "Boundary"
Cohesion: 0.07
Nodes (29): BorderBandIndex, Boundary, Chunk, Detection, Revision, Status, MISSING, RESOLVED (+21 more)

### Community 70 - ".reason"
Cohesion: 0.09
Nodes (8): ExecutionSnapshot, SelectedRoots, ExecutionSourceTest, Setup, Fixtures, ManifestBuilderTest, SyncAdmissionTest, Fixture

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.09
Nodes (11): Pin, ExecutionFileInspection, Details, SyncAttempt, PreparedRevision, Publication, ACTIVE, COMMITTING (+3 more)

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.15
Nodes (4): TokenBucket, CoWorldServer, ServerSyncCoordinator, Session

### Community 76 - "ManifestBuilder"
Cohesion: 0.07
Nodes (11): ExecutionSource, FrozenExecutionSource, ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher, Stamp (+3 more)

### Community 80 - "PublishedLightGate"
Cohesion: 0.13
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 83 - "State"
Cohesion: 0.11
Nodes (4): Partitions, PartitionState, State, ChunkSnapshotCaptureTest

### Community 84 - "CoWorldLog"
Cohesion: 0.11
Nodes (5): CoWorldLog, CoWorldLog, CoWorldLog, CoWorldLogTest, Verified native shape

### Community 86 - "Position"
Cohesion: 0.07
Nodes (14): Bands, Position, UnsupportedDependency, Dependency, Node, NodeType, BLOCK, VIRTUAL_QC (+6 more)

### Community 87 - "AdapterManifestLoader"
Cohesion: 0.23
Nodes (4): DefaultValue, Entry, Field, AdapterManifestLoader

### Community 88 - "CachePublisher"
Cohesion: 0.11
Nodes (4): CachePublisher, SimpleFileVisitor<>, CachePublisherTest, CacheUsageTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.18
Nodes (10): AdmittedDelta, ChunkCatchUp, Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending (+2 more)

### Community 91 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.11
Nodes (14): NativeTailCapture, Cancellation, Captured, Pending, Pending, ResidentChunkSourceTrack, Started, NativeSchedulerEligibility (+6 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "ResidentOutputCycleFactsTest.java"
Cohesion: 0.13
Nodes (9): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Sink, ResidentChunkSourceOutputStaging (+1 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.06
Nodes (31): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Capture and restore, Encoding and restore, Entities and AI, Exact encoding (+23 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.14
Nodes (10): InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY, RETIRED (+2 more)

### Community 97 - ".refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished"
Cohesion: 0.28
Nodes (5): ChunkLightRestore, Layer, ChunkLightRestoreTest, LightChunkGetter, `extra` chunk metadata

### Community 98 - "CompletedCycles"
Cohesion: 0.07
Nodes (16): CompletedCycles, BaselineFence, Boundary, Candidate, Chunk, Frontier, Header, History (+8 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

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
Cohesion: 0.07
Nodes (18): AcquirePoiMixin, BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetClosestHomeAsWalkTargetMixin, SetEntityLookTargetMixin (+10 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 112 - "ResidentChunkLightBoundary.java"
Cohesion: 0.19
Nodes (3): ResidentChunkLightBoundary, Access, View

### Community 120 - ".resolve"
Cohesion: 0.15
Nodes (10): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+2 more)

### Community 122 - ".replaceAtPausedTickTail"
Cohesion: 0.24
Nodes (3): ResidentChunkMetadataRestore, MapRows, ResidentChunkMetadataRestoreTest

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 126 - "OneShotAccess"
Cohesion: 0.14
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 127 - ".applyNextAtPausedTickTail"
Cohesion: 0.16
Nodes (3): ResidentChunkSnapshotInstall, ExpectedBaseline, Envelope

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - "ServerSyncCoordinator.java"
Cohesion: 0.06
Nodes (10): ClientSettings, HelloSender, CoWorldDefaults, ProtocolVersion, SyncAdmission, Phase, ABORTED, ADMITTED (+2 more)

### Community 130 - "CompoundFrame"
Cohesion: 0.25
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 132 - "CanonicalWriter"
Cohesion: 0.12
Nodes (3): BlockCapture, CanonicalWriter, BlockCaptureTest

### Community 134 - "CycleResendAdmissionTest"
Cohesion: 0.19
Nodes (3): CycleResendHistory, Batch, CycleResendAdmissionTest

### Community 136 - "org.junit.jupiter.api.Test"
Cohesion: 0.08
Nodes (6): TpsGuard, CycleResendHistoryTest, CanonicalWriterTest, ProtocolVersionTest, TpsGuardTest, ActiveCacheAreaTest

### Community 137 - ".band"
Cohesion: 0.13
Nodes (5): Coverage, PARTIAL, UNBOUNDED, Component, RedstoneSetGraphTest

### Community 140 - ".stage"
Cohesion: 0.30
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 141 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 142 - "InputScope"
Cohesion: 0.26
Nodes (4): InputDelivery, InputScope, InputSequencer, Action

### Community 147 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 149 - "java.nio.file.FileVisitResult"
Cohesion: 0.21
Nodes (4): SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>

### Community 150 - "ConsolidationSourcePlannerTest"
Cohesion: 0.25
Nodes (4): ConsolidationSourcePlanner, Plan, UnitSources, ConsolidationSourcePlannerTest

### Community 164 - "ChunkHashComparerTest"
Cohesion: 0.12
Nodes (11): ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP, Frontier (+3 more)

### Community 165 - ".stage"
Cohesion: 0.26
Nodes (3): ChunkTerrainRestore, Staged, ChunkTerrainRestoreTest

### Community 166 - ".project"
Cohesion: 0.25
Nodes (3): StoppedReceipt, ObservedStopProjection, StopAttemptBinding

### Community 180 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 181 - "ConnectionSendMixin.java"
Cohesion: 0.26
Nodes (3): ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 203 - "InputFrontierBindingTest"
Cohesion: 0.25
Nodes (4): InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest

### Community 204 - "FixedChunkCycleRetentionTest"
Cohesion: 0.20
Nodes (3): FixedChunkCycleRetention, Result, FixedChunkCycleRetentionTest

### Community 206 - "Phase"
Cohesion: 0.25
Nodes (8): Phase, ARMED, CANCEL_PENDING, CANCELED, OPEN, REVOKED, STOPPED, SUPPRESSED

### Community 207 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 209 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 211 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 212 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 215 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 217 - "SnapshotArmorStandRestore.java"
Cohesion: 0.12
Nodes (5): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row, SnapshotArmorStandRestoreTest

### Community 238 - "State"
Cohesion: 0.33
Nodes (6): State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 241 - "CancelStatus"
Cohesion: 0.40
Nodes (5): CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED, NEEDS_NATIVE

### Community 244 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 246 - "SnapshotEnvelopeBatch"
Cohesion: 0.15
Nodes (8): ResidentChunkBlockRestore, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow, TickRows

### Community 253 - "Root field mapping"
Cohesion: 0.50
Nodes (4): Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks

### Community 255 - "Admission"
Cohesion: 0.15
Nodes (12): Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE, INVALID (+4 more)

## Knowledge Gaps
- **103 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+98 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 760 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **139 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldCommon.java`, `net.minecraft.world.level.chunk.LevelChunk`, `.refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished`, `Root field mapping`?**
  _High betweenness centrality (0.029) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _103 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `LedgerBackedArbitrationTest` be split into smaller, more focused modules?**
  _Cohesion score 0.06784354447905849 - nodes in this community are weakly interconnected._
- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `LedgerBackedArbitrationTest`, `TopologyChangeDecisionTest`, `OwnershipLedger`, `.snapshotEnvelope`, `.view`, `assertequals`, `Attempt`, `ObservedStopProjectionTest`, `Boundary`, `AdapterManifestTest`, `Snapshot adapter`, `list`, `.applyNextAtPausedTickTail`, `SourceHandoverFenceTest`, `ConsolidationStopProposalTest`, `ConsolidationSourcePlannerTest`, `SnapshotEntityGraphTest`, `.bind`, `SnapshotArmorStandRestore.java`, `SnapshotEnvelopeBatch`?**
  _High betweenness centrality (0.029) - this node is a cross-community bridge._
- **Should `CoWorldCommon.java` be split into smaller, more focused modules?**
  _Cohesion score 0.08923076923076922 - nodes in this community are weakly interconnected._
- **Why does `CacheDeclaration` connect `.rejects` to `net.minecraft.network.FriendlyByteBuf`, `HelloTest`, `SyncManifest`, `assertequals`, `ServerSyncCoordinator.java`, `Technical Plan (Architecture)`, `Handshake`?**
  _High betweenness centrality (0.025) - this node is a cross-community bridge._