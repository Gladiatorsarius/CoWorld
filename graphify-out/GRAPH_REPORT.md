# Graph Report - CoWorld  (2026-12-26)

## Corpus Check
- 276 files · ~168,314 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 4593 nodes · 16282 edges · 212 communities (111 shown, 101 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 1634 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `5ede71ad`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- .reason
- ClaimArbiterTest
- coremodel.md
- CoWorldCommon
- ServerSyncCoordinator.java
- with
- ChunkBlockEntityRestore.java
- steps
- net.minecraft.nbt.CompoundTag
- Single implementation list
- Client server bootstrap
- ResidentChunkDeltaBindingTest.java
- Core model: live chunk simulation offloading
- .loadOrCreate
- OwnershipLedger
- net.minecraft.network.FriendlyByteBuf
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
- org.spongepowered.asm.mixin.Mixin
- PingProber
- CoWorld
- CoWorldPackets
- net.minecraft.world.entity.LivingEntity
- org.spongepowered.asm.mixin.injection.Inject
- SyncAttemptTest
- release_app.py
- .snapshotEnvelope
- Delta sync
- Phase
- net.minecraft.nbt.Tag
- net.minecraft.server.level.ServerLevel
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- ArbitrationRoundReservationsTest
- Disconnect
- Server configuration
- Entity handover
- ClientSyncBridge
- path
- ArbitrationRoundReservationsTest.java
- BrainCapture
- ExtraCapture
- Scope
- TimedBehaviorCapture.java
- ResidentChunkDeltaBindingTest
- FixedChunkCycleFactsTest
- OneShotFixture
- Attempt
- ResidentChunkLightBoundary.java
- .project
- AdapterManifestTest
- ScheduledTickCapture
- .rejects
- .field
- RngCaptureTest
- ResidentChunkSourceOutputStagingTest
- .roots
- .prepare
- CycleEnvelopeCodecTest
- with
- SyncAttempt
- ServerSyncCoordinator
- SyncAdmission
- LedgerBackedArbitrationTest
- ChunkDeltaReceiverTest
- ClientSyncReceiver
- NavigationCapture
- .stage
- SnapshotArmorStandRestore.java
- .put
- CachePublisher
- ChestInventoryRestore.java
- Offer
- CoWorldPacketsValidationTest
- .stagingPath
- SyncFilePart
- ChunkDeltaReceiver
- SnapshotEnvelopeBatch
- release.yml
- ResidentChunkSourceDriver
- Snapshot adapter
- AdmittedDeltaTest
- CycleEnvelopeCodec
- .applyNextAtPausedTickTail
- CompletedCyclesTest
- CoWorld release App rollout
- BackgroundSyncQueueTest
- net.minecraft.nbt.ListTag
- net.minecraft.world.level.ChunkPos
- PublishedLightGate
- plan
- stage
- SyncSendLedger
- TriggerGateMixin.java
- Bugs
- .get
- SyncWireTest
- .WriteQueue
- .stage
- .field
- Raw
- BlockEventCapture
- AdapterManifestLoader
- .resolve
- CanonicalWriter
- .register
- Hosted release App pilot proposal, not started
- SensingCapture.java
- CanonicalReader
- CompletedCycles
- env
- CoWorld Handshake
- ManifestBuilder
- check
- .end
- SyncAllowance
- CycleResendHistory
- CanonicalNbtTest
- org.junit.jupiter.api.Test
- CompoundFrame
- .replaceAtPausedTickTail
- land
- .stage
- State
- AdmittedDelta
- Reader
- State
- OneShotAccess
- Technical Plan (Architecture)
- TpsGuardTest
- SetEntityLookTargetSometimesMixin.java
- SnapshotEntityGraphTest
- .hash
- EntityMemoryCapture
- PathCapture
- CoWorldConfig
- .stage
- Handshake
- net.minecraft.world.level.chunk.LevelChunk
- ChunkTerrainRestore.java
- testing.md
- .loadManifest
- CoWorldLog
- CachePinsTest
- TokenBucketTest
- .installFirstAtPausedTickTail
- ConnectionSendMixin.java
- LedgerBackedArbitration.java
- SnapshotEntityGraph
- .inspectExecutionFiles
- Alternatives Considered
- .capturesArmadilloMovementSinkSubclass
- AdapterManifestException
- ScopeState
- Publication

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 113 edges
2. `SyncManifest` - 94 edges
3. `ManifestEntry` - 83 edges
4. `TransferUnit` - 78 edges
5. `BrainCaptureTest` - 69 edges
6. `RuntimeArtifact` - 61 edges
7. `CompletedCycles` - 56 edges
8. `AdapterManifestTest` - 56 edges
9. `FieldAccessor` - 53 edges
10. `LedgerBackedArbitrationTest` - 52 edges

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

## Communities (212 total, 101 thin omitted)

### Community 0 - ".reason"
Cohesion: 0.16
Nodes (3): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest

### Community 1 - "ClaimArbiterTest"
Cohesion: 0.11
Nodes (14): ClaimArbiter, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner, Position (+6 more)

### Community 3 - "CoWorldCommon"
Cohesion: 0.09
Nodes (18): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server package, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create) (+10 more)

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "ChunkBlockEntityRestore.java"
Cohesion: 0.11
Nodes (3): BlockEntityCapture, PistonState, BlockEntityCaptureTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.09
Nodes (4): EntityCapture, CreeperSwelling, Overlay, EntityCaptureTest

### Community 9 - "Single implementation list"
Cohesion: 0.09
Nodes (22): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+14 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Same-process mod environment, Start conditions, TPS guard

### Community 11 - "ResidentChunkDeltaBindingTest.java"
Cohesion: 0.09
Nodes (19): SlotState, ANDESITE, STONE, Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT (+11 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - ".loadOrCreate"
Cohesion: 0.15
Nodes (3): IdentityStore, SyncIdentity, IdentityStoreTest

### Community 14 - "OwnershipLedger"
Cohesion: 0.11
Nodes (16): OwnershipLedger, Abort, Attempt, Boundary, Chunk, Commit, Committed, FinalState (+8 more)

### Community 15 - "net.minecraft.network.FriendlyByteBuf"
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
Cohesion: 0.22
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

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "BrainCaptureTest"
Cohesion: 0.15
Nodes (3): BrainCaptureTest, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, TestBrain

### Community 26 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.09
Nodes (12): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetHiddenStateMixin, SetWalkTargetFromBlockMemoryMixin (+4 more)

### Community 27 - "PingProber"
Cohesion: 0.11
Nodes (5): HandshakeHandler, PingProber, Echo, Pending, SessionManager

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 33 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 34 - "org.spongepowered.asm.mixin.injection.Inject"
Cohesion: 0.14
Nodes (5): AcquirePoiMixin, SetClosestHomeAsWalkTargetMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 39 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, PREPARING, READY, STOP_REQUESTED, STOPPED

### Community 41 - "net.minecraft.server.level.ServerLevel"
Cohesion: 0.16
Nodes (11): NativeTailCapture, Cancellation, Captured, Pending, NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS (+3 more)

### Community 42 - "SyncManifest"
Cohesion: 0.11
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

### Community 46 - "ArbitrationRoundReservationsTest"
Cohesion: 0.21
Nodes (5): ArbitrationRoundReservations, Round, Claimant, SubServer, ArbitrationRoundReservationsTest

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
Cohesion: 0.15
Nodes (5): ClientSyncBridge, Play, Retention, ClientSyncBridgeTest, Link

### Community 52 - "path"
Cohesion: 0.09
Nodes (4): SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>

### Community 53 - "ArbitrationRoundReservationsTest.java"
Cohesion: 0.05
Nodes (40): BorderBandIndex, Bands, Boundary, Chunk, Detection, Position, Revision, Status (+32 more)

### Community 54 - "BrainCapture"
Cohesion: 0.15
Nodes (3): BrainCapture, LiveMemories, Prepared

### Community 56 - "Scope"
Cohesion: 0.11
Nodes (5): Boundary, Scope, ChunkCatchUpSession, ChunkCatchUpSessionTest, ChunkCatchUpTest

### Community 57 - "TimedBehaviorCapture.java"
Cohesion: 0.06
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.20
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "FixedChunkCycleFactsTest"
Cohesion: 0.14
Nodes (3): Boundary, Facts, FixedChunkCycleFactsTest

### Community 61 - "Attempt"
Cohesion: 0.09
Nodes (20): SourceHandoverFence, Attempt, Boundary, Cancellation, CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED (+12 more)

### Community 62 - "ResidentChunkLightBoundary.java"
Cohesion: 0.10
Nodes (8): ChunkLightRestore, Layer, ResidentChunkLightBoundary, Access, View, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 63 - ".project"
Cohesion: 0.05
Nodes (32): InputDelivery, InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY (+24 more)

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.07
Nodes (8): NativeScheduledQueueRestore, OrderKey, NativeScheduledTickBoundary, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, NativeScheduledTickBoundaryTest, ScheduledTickCaptureTest

### Community 66 - ".rejects"
Cohesion: 0.10
Nodes (5): CacheDeclaration, ManifestEntry, CacheDeclarationTest, Check, ManifestEntryTest

### Community 67 - ".field"
Cohesion: 0.05
Nodes (9): AdapterAccessor, MethodAccessor, Mismatch, GoalCoverage, GoalField, Timing, AdapterAccessorTest, Fixture (+1 more)

### Community 68 - "RngCaptureTest"
Cohesion: 0.05
Nodes (11): RngCapture, Partition, Partitions, PartitionState, PositionRandom, State, ChunkSnapshotCaptureTest, RngCaptureTest (+3 more)

### Community 69 - "ResidentChunkSourceOutputStagingTest"
Cohesion: 0.22
Nodes (5): Changed, CheckedUnchanged, Output, Stage, ResidentChunkSourceOutputStagingTest

### Community 70 - ".roots"
Cohesion: 0.19
Nodes (6): ExecutionRoot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.12
Nodes (6): Pin, SyncAttempt, Guard, PreparedRevision, Transport, VerifiedRevision

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.16
Nodes (4): CoWorldServer, ServerSyncCoordinator, Session, ServerSyncCoordinatorTest

### Community 76 - "SyncAdmission"
Cohesion: 0.10
Nodes (9): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+1 more)

### Community 77 - "LedgerBackedArbitrationTest"
Cohesion: 0.16
Nodes (5): LedgerBackedArbitration, MemberSample, Sample, View, LedgerBackedArbitrationTest

### Community 84 - "CachePublisher"
Cohesion: 0.15
Nodes (3): CachePublisher, SimpleFileVisitor<>, SyncFailure

### Community 86 - "Offer"
Cohesion: 0.25
Nodes (3): Offer, StopAttemptBinding, StopAttemptBindingTest

### Community 89 - "SyncFilePart"
Cohesion: 0.12
Nodes (4): SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.20
Nodes (9): ChunkCatchUp, Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt (+1 more)

### Community 91 - "SnapshotEnvelopeBatch"
Cohesion: 0.13
Nodes (9): ResidentChunkBlockRestore, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow, TickRows (+1 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "ResidentChunkSourceDriver"
Cohesion: 0.26
Nodes (3): ResidentChunkSourceDriver, Attempt, ResidentChunkSourceOutputStaging

### Community 94 - "Snapshot adapter"
Cohesion: 0.06
Nodes (31): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Capture and restore, Encoding and restore, Entities and AI, Exact encoding (+23 more)

### Community 96 - "CycleEnvelopeCodec"
Cohesion: 0.13
Nodes (8): Candidate, Change, Header, Pending, Target, CycleEnvelopeCodec, Envelope, Limits

### Community 97 - ".applyNextAtPausedTickTail"
Cohesion: 0.14
Nodes (3): CanonicalNbt, Limits, CanonicalReaderTest

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 103 - "net.minecraft.nbt.ListTag"
Cohesion: 0.09
Nodes (5): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, ChunkSectionRestoreTest, HolderOwner<>

### Community 104 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.07
Nodes (4): ResidentChunkDeltaInstall, TransferUnit, INSTANCE, TransferUnitTest

### Community 105 - "PublishedLightGate"
Cohesion: 0.13
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 109 - "TriggerGateMixin.java"
Cohesion: 0.16
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 114 - ".stage"
Cohesion: 0.34
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 120 - ".resolve"
Cohesion: 0.15
Nodes (10): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+2 more)

### Community 122 - ".register"
Cohesion: 0.21
Nodes (4): ClientNetworkBridge, CoWorldClientClient, ClientSettings, HelloSender

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 126 - "CompletedCycles"
Cohesion: 0.08
Nodes (21): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+13 more)

### Community 127 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 128 - "CoWorld Handshake"
Cohesion: 0.17
Nodes (12): Additional Resources, CoWorld Handshake, Detailed Implementation Plan, Future Improvements, Goals, Non-Functional Requirements, Non-Goals, Open Questions (+4 more)

### Community 129 - "ManifestBuilder"
Cohesion: 0.14
Nodes (8): ExecutionSnapshot, ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher, Stamp, UnsupportedEntryException

### Community 130 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 136 - "org.junit.jupiter.api.Test"
Cohesion: 0.09
Nodes (4): CycleResendHistoryTest, CanonicalWriterTest, ProtocolVersionTest, SyncAdmissionTest

### Community 137 - "CompoundFrame"
Cohesion: 0.23
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 139 - ".replaceAtPausedTickTail"
Cohesion: 0.24
Nodes (3): ResidentChunkMetadataRestore, MapRows, ResidentChunkMetadataRestoreTest

### Community 140 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 142 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 143 - "AdmittedDelta"
Cohesion: 0.18
Nodes (7): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 145 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 146 - "OneShotAccess"
Cohesion: 0.11
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 147 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 169 - ".stage"
Cohesion: 0.24
Nodes (3): ChunkTerrainRestore, Staged, ChunkTerrainRestoreTest

### Community 170 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 179 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.17
Nodes (5): Baseline, Pending, Sink, ResidentChunkSourceTrack, Started

### Community 182 - ".loadManifest"
Cohesion: 0.28
Nodes (5): AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

### Community 183 - "CoWorldLog"
Cohesion: 0.12
Nodes (5): CoWorldLog, CoWorldLog, CoWorldLog, CoWorldLogTest, Verified native shape

### Community 202 - ".installFirstAtPausedTickTail"
Cohesion: 0.24
Nodes (6): ResidentChunkSnapshotInstall, ExpectedBaseline, Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks

### Community 204 - "LedgerBackedArbitration.java"
Cohesion: 0.25
Nodes (4): ReservationStatus, ACTIVE, CANCELING, EXPIRED_PENDING_RETIREMENT

### Community 205 - "SnapshotEntityGraph"
Cohesion: 0.57
Nodes (3): SnapshotEntityGraph, Member, Row

### Community 207 - "Alternatives Considered"
Cohesion: 0.33
Nodes (6): Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered

### Community 210 - "ScopeState"
Cohesion: 0.50
Nodes (4): ScopeState, CHANGING, FIXED_ACTIVE, PAUSED

### Community 211 - "Publication"
Cohesion: 0.50
Nodes (4): Publication, ACTIVE, COMMITTING, RETIRED

## Knowledge Gaps
- **98 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+93 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 708 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **101 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `ClaimArbiterTest`, `OwnershipLedger`, `.snapshotEnvelope`, `ArbitrationRoundReservationsTest`, `ArbitrationRoundReservationsTest.java`, `Attempt`, `AdapterManifestTest`, `LedgerBackedArbitrationTest`, `SnapshotArmorStandRestore.java`, `Offer`, `SnapshotEnvelopeBatch`, `Snapshot adapter`, `.applyNextAtPausedTickTail`, `SnapshotEntityGraphTest`, `.installFirstAtPausedTickTail`, `LedgerBackedArbitration.java`, `SnapshotEntityGraph`?**
  _High betweenness centrality (0.027) - this node is a cross-community bridge._
- **Are the 30 inferred relationships involving `CanonicalWriter` (e.g. with `.canonical()` and `.applyNextAtPausedTickTail()`) actually correct?**
  _`CanonicalWriter` has 30 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _98 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ClaimArbiterTest` be split into smaller, more focused modules?**
  _Cohesion score 0.10564971751412429 - nodes in this community are weakly interconnected._
- **Why does `CanonicalWriter` connect `CanonicalWriter` to `ExtraCapture`, `ResidentChunkLightBoundary.java`, `ScheduledTickCapture`, `.put`, `.applyNextAtPausedTickTail`, `net.minecraft.world.level.ChunkPos`, `BlockEventCapture`, `.end`, `org.junit.jupiter.api.Test`, `CompoundFrame`, `net.minecraft.world.level.chunk.LevelChunk`?**
  _High betweenness centrality (0.027) - this node is a cross-community bridge._
- **Should `CoWorldCommon` be split into smaller, more focused modules?**
  _Cohesion score 0.09420289855072464 - nodes in this community are weakly interconnected._
- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldCommon`, `net.minecraft.server.level.ServerLevel`, `SnapshotEnvelopeBatch`, `.installFirstAtPausedTickTail`?**
  _High betweenness centrality (0.026) - this node is a cross-community bridge._