# Graph Report - CoWorld  (2026-12-26)

## Corpus Check
- 310 files · ~189,720 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 5198 nodes · 19152 edges · 251 communities (119 shown, 132 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 1903 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `9ec88419`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- SyncFilePart
- LedgerBackedArbitrationTest
- coremodel.md
- CoWorldCommon.java
- CoWorldPackets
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
- net.minecraft.network.FriendlyByteBuf
- AGENTS.md
- pull_request_template.md
- Syncing order
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- Decline
- dry_run
- Border-only connection detection
- org.junit.jupiter.api.Test
- Ownership handover
- BrainCaptureTest
- ResidentBorderBandCaptureTest
- PingProber
- CoWorld
- TopologyChangeDecisionTest
- OwnershipLedger
- SyncAttemptTest
- release_app.py
- .snapshotEnvelope
- Delta sync
- FixedChunkCycleEnvelopeTest
- Assignment
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- Revision
- Disconnect
- Server configuration
- Entity handover
- ClientSyncBridge
- .captureSelector
- org.spongepowered.asm.mixin.Mixin
- BrainCaptureTest.java
- ExtraCapture
- Scope
- CycleEnvelopeCodec
- ResidentChunkDeltaBindingTest
- Frontier
- AdapterAccessorTest
- Attempt
- CachePublisher.java
- ClientSyncBridge.java
- ObservedStopProjectionTest
- ScheduledTickCapture.java
- CacheDeclarationTest
- History
- .project
- Boundary
- .roots
- OneShotFixture
- CycleEnvelopeCodecTest
- with
- SyncAttempt
- CoWorldServer.java
- ExecutionSource
- AdapterManifestTest
- net.minecraft.nbt.ListTag
- .reason
- PublishedLightGate
- InputWatermark
- CoWorldLogTest.java
- RngCaptureTest
- GoalCoverage
- .prepare
- ChunkDeltaReceiverTest
- AdapterManifestLoader.java
- CachePublisher
- CompletedCyclesTest
- ChunkDeltaReceiver
- net.minecraft.world.level.chunk.LevelChunk
- release.yml
- ResidentOutputCycleFactsTest.java
- Snapshot adapter
- AdmittedDeltaTest
- InputDelivery
- .refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished
- CompletedCycles
- CoWorld release App rollout
- BackgroundSyncQueueTest
- ChunkSectionRestoreTest
- list
- .field
- plan
- stage
- SyncSendLedger
- org.spongepowered.asm.mixin.injection.Inject
- Bugs
- TriggerGateMixin.java
- ResidentChunkLightBoundary
- VanillaObserverRuleTest
- .applyNextAtPausedTickTail
- TokenBucketTest
- Raw
- BlockEventCapture.java
- NativeScheduledTickBoundary.java
- .resolve
- CanonicalWriter
- .replaceAtPausedTickTail
- Hosted release App pilot proposal, not started
- SensingCapture
- SetEntityLookTargetSometimesMixin.java
- OneShotAccess
- State
- CoWorld Handshake
- ServerSyncCoordinator.java
- CompoundFrame
- SourceHandoverFenceTest
- .end
- CycleResendAdmissionTest
- CanonicalNbtTest
- CanonicalWriterTest
- .band
- ChestInventoryRestore.java
- NavigationCapture
- .stage
- Refusal
- InputScope
- SyncAllowance
- Reader
- ConsolidationStopProposalTest
- Position
- Technical Plan (Architecture)
- ManifestBuilder
- .view
- SnapshotEntityGraphTest
- .hash
- CycleResendHistory
- .project
- .bind
- net.minecraft.nbt.Tag
- ConnectionSendMixin.java
- .writeValue
- FieldAccessor
- Chunk
- FixedChunkCycleRetentionTest
- assertequals
- Phase
- env
- .checkStandaloneData
- check
- CanonicalReader
- land
- net.minecraft.world.entity.LivingEntity
- PathCapture
- Handshake
- net.minecraft.world.level.ChunkPos
- .loadManifest
- .requireSamePlainMetadata
- TpsGuardTest
- ConsolidationReservationCompositionTest.java
- Alternatives Considered
- AdapterManifestException
- CancelStatus
- testing.md
- ChunkCatchUpSession
- `random` compound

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

## Communities (251 total, 132 thin omitted)

### Community 0 - "SyncFilePart"
Cohesion: 0.17
Nodes (3): SyncFilePart, ClientSyncReceiver, ClientSyncReceiverTest

### Community 1 - "LedgerBackedArbitrationTest"
Cohesion: 0.07
Nodes (20): ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner (+12 more)

### Community 3 - "CoWorldCommon.java"
Cohesion: 0.10
Nodes (18): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server package, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create) (+10 more)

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
Cohesion: 0.18
Nodes (3): IdentityStore, SyncIdentity, IdentityStoreTest

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.14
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

### Community 23 - "org.junit.jupiter.api.Test"
Cohesion: 0.12
Nodes (3): CycleResendHistoryTest, ResidentOutputCycleFactsTest, ProtocolVersionTest

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "BrainCaptureTest"
Cohesion: 0.10
Nodes (5): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "ResidentBorderBandCaptureTest"
Cohesion: 0.21
Nodes (3): ResidentBorderBandCapture, Request, ResidentBorderBandCaptureTest

### Community 27 - "PingProber"
Cohesion: 0.06
Nodes (11): CoWorldConfig, HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber (+3 more)

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - "TopologyChangeDecisionTest"
Cohesion: 0.17
Nodes (8): Outcome, CLASSIFIED, INCOMPLETE_SAMPLE, RESERVED, STALE_SAMPLE, UNRESOLVED_TOPOLOGY, Result, TopologyChangeDecisionTest

### Community 33 - "OwnershipLedger"
Cohesion: 0.09
Nodes (21): OwnershipLedger, Abort, Attempt, Boundary, Chunk, Commit, Committed, Fence (+13 more)

### Community 35 - "SyncAttemptTest"
Cohesion: 0.15
Nodes (4): CachePins, WriteQueue, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 41 - "Assignment"
Cohesion: 0.08
Nodes (12): CrossingPredictor, Assignment, OwnerLookup, Position, PlayerAuthorityTracker, StandbyChange, TickCompletion, TickStart (+4 more)

### Community 42 - "SyncManifest"
Cohesion: 0.08
Nodes (6): ManifestEntry, RuntimeArtifact, SyncManifest, ManifestEntryTest, SyncManifestTest, SyncWireTest

### Community 43 - "Multi-client arbitration"
Cohesion: 0.33
Nodes (6): Distance and simultaneous claims, Eligible claims, How it interacts with the rest, Multi-client arbitration, The rule, What it's for

### Community 44 - "Player border handover"
Cohesion: 0.33
Nodes (6): Crossing tick, Ownership borders, Player border handover, Preparation, Teleport, What players see

### Community 45 - "Rejoin"
Cohesion: 0.33
Nodes (6): Active area and hashes, Canonical chunk hash, format 1, Compatibility, Purpose, Rejoin, Snapshot adapter schema status

### Community 46 - "Revision"
Cohesion: 0.17
Nodes (4): ArbitrationRoundReservations, Round, Revision, ArbitrationRoundReservationsTest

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
Cohesion: 0.06
Nodes (11): ClientNetworkBridge, CoWorldClientClient, ClientSyncBridge, Play, Retention, ClientSettings, HelloSender, CoWorldLog (+3 more)

### Community 53 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.09
Nodes (12): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetHiddenStateMixin, SetWalkTargetFromBlockMemoryMixin (+4 more)

### Community 54 - "BrainCaptureTest.java"
Cohesion: 0.10
Nodes (3): BrainCapture, LiveMemories, Prepared

### Community 56 - "Scope"
Cohesion: 0.13
Nodes (5): Boundary, Delta, Scope, ChunkCatchUpSessionTest, ChunkCatchUpTest

### Community 57 - "CycleEnvelopeCodec"
Cohesion: 0.14
Nodes (5): Change, Target, CycleEnvelopeCodec, Envelope, Limits

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.19
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "Frontier"
Cohesion: 0.10
Nodes (11): Boundary, Frontier, FixedChunkCycleFacts, Result, ScopeState, CHANGING, FIXED_ACTIVE, PAUSED (+3 more)

### Community 60 - "AdapterAccessorTest"
Cohesion: 0.18
Nodes (3): MethodAccessor, AdapterAccessorTest, Fixture

### Community 61 - "Attempt"
Cohesion: 0.22
Nodes (6): SourceHandoverFence, Attempt, Boundary, Cancellation, Entry, Frontier

### Community 62 - "CachePublisher.java"
Cohesion: 0.08
Nodes (6): SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, RuntimeArtifactSelection

### Community 63 - "ClientSyncBridge.java"
Cohesion: 0.08
Nodes (8): SyncAdmissionResult, SyncCacheStatus, SyncAdmission, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 65 - "ScheduledTickCapture.java"
Cohesion: 0.08
Nodes (10): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest, Block entities: canonical data hygiene, Blocks restore staging (+2 more)

### Community 66 - "CacheDeclarationTest"
Cohesion: 0.14
Nodes (3): CacheDeclaration, CacheDeclarationTest, 9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)

### Community 67 - "History"
Cohesion: 0.10
Nodes (13): History, ConsolidationReadiness, HistoryBoundary, Observation, PreparedRoster, Receipt, ConsolidationHold, ConsolidationStopProposal (+5 more)

### Community 69 - "Boundary"
Cohesion: 0.11
Nodes (18): BorderBandIndex, Bands, Boundary, Chunk, Detection, Status, MISSING, RESOLVED (+10 more)

### Community 70 - ".roots"
Cohesion: 0.17
Nodes (7): ExecutionRoot, ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.09
Nodes (12): Pin, ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE (+4 more)

### Community 75 - "CoWorldServer.java"
Cohesion: 0.13
Nodes (4): CoWorldServer, ServerSyncCoordinator, Session, ServerSyncCoordinatorTest

### Community 76 - "ExecutionSource"
Cohesion: 0.14
Nodes (4): ExecutionSource, FrozenExecutionSource, PartSource, SyncFailure

### Community 78 - "net.minecraft.nbt.ListTag"
Cohesion: 0.10
Nodes (10): BlockSnapshotRestore, ResidentChunkBlockRestore, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow (+2 more)

### Community 79 - ".reason"
Cohesion: 0.10
Nodes (3): ExecutionSourceTest, RuntimeArtifactSelectionTest, SyncAdmissionTest

### Community 80 - "PublishedLightGate"
Cohesion: 0.13
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 83 - "RngCaptureTest"
Cohesion: 0.06
Nodes (9): Partition, Partitions, PartitionState, PositionRandom, State, RngCaptureTest, LegacyRandomSource, LegacyRandomSource (+1 more)

### Community 87 - "AdapterManifestLoader.java"
Cohesion: 0.23
Nodes (4): DefaultValue, Entry, Field, AdapterManifestLoader

### Community 88 - "CachePublisher"
Cohesion: 0.12
Nodes (3): CachePublisher, CachePublisherTest, CacheUsageTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.18
Nodes (8): AdmittedDelta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt, Stalled

### Community 91 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.10
Nodes (15): NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkSnapshotInstall, ExpectedBaseline, Pending, ResidentChunkSourceTrack (+7 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "ResidentOutputCycleFactsTest.java"
Cohesion: 0.10
Nodes (11): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Sink, ResidentChunkSourceOutputStaging (+3 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.07
Nodes (27): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Encoding and restore, Entities and AI, `extra.block_events`, Fail-closed rules (+19 more)

### Community 96 - "InputDelivery"
Cohesion: 0.15
Nodes (11): InputDelivery, InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY (+3 more)

### Community 97 - ".refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished"
Cohesion: 0.17
Nodes (5): ChunkLightRestore, Layer, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 98 - "CompletedCycles"
Cohesion: 0.07
Nodes (18): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+10 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 103 - "ChunkSectionRestoreTest"
Cohesion: 0.13
Nodes (5): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, ChunkSectionRestoreTest, HolderOwner<>

### Community 104 - "list"
Cohesion: 0.05
Nodes (4): ResidentChunkDeltaInstall, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 109 - "org.spongepowered.asm.mixin.injection.Inject"
Cohesion: 0.14
Nodes (5): AcquirePoiMixin, SetClosestHomeAsWalkTargetMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 111 - "TriggerGateMixin.java"
Cohesion: 0.16
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 112 - "ResidentChunkLightBoundary"
Cohesion: 0.28
Nodes (3): ResidentChunkLightBoundary, Access, View

### Community 120 - ".resolve"
Cohesion: 0.15
Nodes (10): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+2 more)

### Community 122 - ".replaceAtPausedTickTail"
Cohesion: 0.09
Nodes (7): ChunkTerrainRestore, Staged, ResidentChunkMetadataRestore, MapRows, ChunkTerrainRestoreTest, ResidentChunkMetadataRestoreTest, `extra` chunk metadata

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 126 - "OneShotAccess"
Cohesion: 0.11
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 127 - "State"
Cohesion: 0.33
Nodes (6): State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 128 - "CoWorld Handshake"
Cohesion: 0.17
Nodes (12): Additional Resources, CoWorld Handshake, Detailed Implementation Plan, Future Improvements, Goals, Non-Functional Requirements, Non-Goals, Open Questions (+4 more)

### Community 129 - "ServerSyncCoordinator.java"
Cohesion: 0.14
Nodes (3): CoWorldDefaults, ProtocolVersion, CoWorldLog

### Community 130 - "CompoundFrame"
Cohesion: 0.23
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 137 - ".band"
Cohesion: 0.13
Nodes (5): Coverage, PARTIAL, UNBOUNDED, Component, RedstoneSetGraphTest

### Community 140 - ".stage"
Cohesion: 0.26
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 141 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 142 - "InputScope"
Cohesion: 0.25
Nodes (3): InputScope, InputSequencer, Action

### Community 146 - "Position"
Cohesion: 0.08
Nodes (9): Position, Dependency, Rule, VanillaObserverRearNotificationRule, VanillaObserverRule, StateResolver, BorderBandIndexTest, BorderRuleFixtures (+1 more)

### Community 147 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 149 - "ManifestBuilder"
Cohesion: 0.15
Nodes (7): ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher, Stamp, UnsupportedEntryException

### Community 150 - ".view"
Cohesion: 0.28
Nodes (3): Plan, UnitSources, ConsolidationSourcePlannerTest

### Community 166 - ".project"
Cohesion: 0.25
Nodes (3): StoppedReceipt, ObservedStopProjection, StopAttemptBinding

### Community 180 - "net.minecraft.nbt.Tag"
Cohesion: 0.09
Nodes (11): EntityMemoryCapture, Binding, VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION (+3 more)

### Community 187 - "FieldAccessor"
Cohesion: 0.12
Nodes (4): FieldAccessor, MovementBehaviorCapture, RngCapture, Timing

### Community 203 - "Chunk"
Cohesion: 0.20
Nodes (6): Chunk, InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest, ValueCodec<Chunk>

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

### Community 217 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.11
Nodes (10): SnapshotEntityGraph, Member, Row, TransferUnit, ConsolidationReservations, LedgerOwnerLookup, ConsolidationSourcePlanner, TopologyChangeDecision (+2 more)

### Community 238 - "ConsolidationReservationCompositionTest.java"
Cohesion: 0.07
Nodes (25): ConsolidationOccupancy, HELD, Frontier, MemberView, Owner, RealServer, INSTANCE, Reservation (+17 more)

### Community 239 - "Alternatives Considered"
Cohesion: 0.33
Nodes (6): Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered

### Community 241 - "CancelStatus"
Cohesion: 0.40
Nodes (5): CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED, NEEDS_NATIVE

### Community 244 - "ChunkCatchUpSession"
Cohesion: 0.20
Nodes (5): ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 251 - "`random` compound"
Cohesion: 0.33
Nodes (6): Capture and restore, Exact encoding, Partition model, `random` compound, Tests, Verified native shape

## Knowledge Gaps
- **100 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+95 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 751 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **132 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `CanonicalWriter` connect `CanonicalWriter` to `ExtraCapture`, `ScheduledTickCapture.java`, `RngCaptureTest`, `net.minecraft.world.level.chunk.LevelChunk`, `.refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished`, `list`, `ResidentChunkLightBoundary`, `.applyNextAtPausedTickTail`, `BlockEventCapture.java`, `CompoundFrame`, `.end`, `CanonicalNbtTest`, `CanonicalWriterTest`?**
  _High betweenness centrality (0.022) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _100 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `LedgerBackedArbitrationTest` be split into smaller, more focused modules?**
  _Cohesion score 0.0672782874617737 - nodes in this community are weakly interconnected._
- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `LedgerBackedArbitrationTest`, `TopologyChangeDecisionTest`, `OwnershipLedger`, `.snapshotEnvelope`, `Assignment`, `Revision`, `Attempt`, `ObservedStopProjectionTest`, `History`, `Boundary`, `AdapterManifestTest`, `net.minecraft.nbt.ListTag`, `net.minecraft.world.level.chunk.LevelChunk`, `Snapshot adapter`, `list`, `.applyNextAtPausedTickTail`, `ServerSyncCoordinator.java`, `SourceHandoverFenceTest`, `ConsolidationStopProposalTest`, `.view`, `SnapshotEntityGraphTest`, `.bind`, `.checkStandaloneData`, `ConsolidationReservationCompositionTest.java`?**
  _High betweenness centrality (0.020) - this node is a cross-community bridge._
- **Should `CoWorldCommon.java` be split into smaller, more focused modules?**
  _Cohesion score 0.09782608695652174 - nodes in this community are weakly interconnected._
- **Should `CoWorldPackets` be split into smaller, more focused modules?**
  _Cohesion score 0.06110102843315184 - nodes in this community are weakly interconnected._