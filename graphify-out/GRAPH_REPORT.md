# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 347 files · ~213,741 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 5915 nodes · 22352 edges · 291 communities (130 shown, 161 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 2139 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `93626a1d`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- .applyNextAtPausedTickTail
- .replaceAtPausedTickTail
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
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- Decline
- dry_run
- Border-only connection detection
- OwnershipLedger
- Ownership handover
- BrainCaptureTest
- PingProber
- CoWorld
- .stage
- Offer
- TopologyChangeDecisionTest
- SyncAttemptTest
- release_app.py
- Technical Plan (Architecture)
- Delta sync
- CycleEnvelopeCodec
- list
- Assignment
- .rejects
- Multi-client arbitration
- Player border handover
- Rejoin
- path
- Disconnect
- Server configuration
- Entity handover
- .reason
- VanillaDirectedSignalRuleTest
- .view
- State
- BrainCapture
- CanonicalWriter
- .committedBytes
- .around
- ResidentChunkDeltaBindingTest
- FixedChunkCycleFactsTest
- org.spongepowered.asm.mixin.Mixin
- Attempt
- net.minecraft.resources.Identifier
- EntityCaptureTest
- HandBackTrackerTest
- ScheduledTickCapture
- .loadOrCreate
- .project
- Chunk
- .roots
- AdapterAccessorTest
- CycleEnvelopeCodecTest
- with
- SyncAttempt
- ServerSyncCoordinator
- CacheEvictionGuardTest
- AdapterManifestTest
- Boundary
- SyncSendLedger
- .select
- InputWatermark
- ResidentOutputCycleFactsTest
- GoalCoverage
- .field
- Position
- ConsolidationCornerReservationCompositionTest
- FixedChunkCycleEnvelopeTest
- CachePublisher
- ObservedStopProjectionTest
- ChunkDeltaReceiver
- Classified
- release.yml
- CompletedCyclesTest
- Snapshot adapter
- AdmittedDeltaTest
- InputReplayWindow
- SyncManifest
- History
- CoWorld release App rollout
- BackgroundSyncQueueTest
- ExtraCapture
- .refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished
- ModStateVetoEvidenceTest
- plan
- stage
- .configuringEitherModuleSetsTheSharedDebugSwitch
- Refusal
- Bugs
- MultiBorderPreviewTest
- ClientSyncBridge
- SourceHandoverFenceTest
- VillagerBehaviorCapture
- ServerSyncCoordinator.java
- Raw
- BlockEventCapture
- ConsolidationScopeProjectionTest
- .resolve
- EntityMemoryCapture
- BorderBandIndex
- Hosted release App pilot proposal, not started
- SensingCapture
- ConsolidationAttemptLedgerTest
- NativeTailCapture
- OneShotAccess
- CoWorld Handshake
- ManifestBuilder
- .project
- .captureSelector
- .writeValue
- CycleResendAdmissionTest
- .requireSamePlainMetadata
- CoWorldLog
- RedstoneSetGraphTest
- NavigationCapture
- FixedChunkCycleRetentionTest
- InputScope
- SyncFilePart
- RngCaptureTest
- .stage
- Reader
- .checkStandaloneData
- arraylist
- SyncAllowance
- .end
- ConsolidationSourcePlannerTest
- CoWorldPackets
- CacheUseIndex.java
- ChunkHashComparerTest
- org.junit.jupiter.api.Test
- CompositeBehaviorMixin.java
- net.minecraft.world.level.ChunkPos
- Phase
- NativePistonProposalAdapter.java
- CancelStatus
- TokenBucketTest
- InputFrontierBindingTest
- CanonicalNbtTest
- PublishedLightGate
- ResidentBorderBandCaptureTest
- OneShotFixture
- net.minecraft.world.level.chunk.LevelChunk
- ResidentChunkLightBoundary.java
- ChunkCatchUpSession
- VanillaObserverRuleTest
- PathCapture
- Handshake
- SyncWireTest
- java.io.DataOutput
- ConsolidationHold
- .get
- CanonicalReader
- .bind
- CompoundFrame
- UnknownRandomSource
- .requireConsistent
- Partition
- env
- SyncIdentity
- net.minecraft.world.entity.LivingEntity
- check
- ReservationStatus
- SnapshotEntityGraphTest
- .hash
- land
- Phase
- .requireSameInventory
- AdmittedDelta
- .capture
- Phase

## God Nodes (most connected - your core abstractions)
1. `TransferUnit` - 177 edges
2. `OwnershipLedger` - 124 edges
3. `CanonicalWriter` - 113 edges
4. `SyncManifest` - 94 edges
5. `ManifestEntry` - 83 edges
6. `Chunk` - 82 edges
7. `Boundary` - 78 edges
8. `History` - 76 edges
9. `Position` - 75 edges
10. `CompletedCycles` - 74 edges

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

## Communities (291 total, 161 thin omitted)

### Community 0 - ".applyNextAtPausedTickTail"
Cohesion: 0.11
Nodes (4): Limits, ResidentChunkSnapshotInstall, ExpectedBaseline, CanonicalReaderTest

### Community 2 - "coremodel.md"
Cohesion: 0.33
Nodes (3): How a test looks, Testing, CoWorld

### Community 3 - "CoWorldCommon"
Cohesion: 0.10
Nodes (18): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Server package, Shared tests, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create) (+10 more)

### Community 4 - "LedgerBackedArbitrationTest"
Cohesion: 0.07
Nodes (20): ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner (+12 more)

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.12
Nodes (3): BlockEntityCapture, PistonState, BlockEntityCaptureTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 9 - "Single implementation list"
Cohesion: 0.09
Nodes (22): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+14 more)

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
Cohesion: 0.19
Nodes (4): CacheUseIndex, AtomicMove, SpaceProbe, State

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.15
Nodes (5): InputSnapshotCodec, Decoded, Limits, ValueCodec, InputSnapshotCodecTest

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
Cohesion: 0.21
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

### Community 23 - "OwnershipLedger"
Cohesion: 0.12
Nodes (19): ConsolidationAttempts, Cancellation, CommitPlan, Endpoint, Group, Id, NativeCommit, Progress (+11 more)

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "BrainCaptureTest"
Cohesion: 0.09
Nodes (6): Prepared, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 27 - "PingProber"
Cohesion: 0.08
Nodes (10): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber, Echo (+2 more)

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 33 - "Offer"
Cohesion: 0.12
Nodes (8): Abort, Attempt, Boundary, Fence, FinalState, Offer, Owner, OwnershipLedgerTest

### Community 34 - "TopologyChangeDecisionTest"
Cohesion: 0.17
Nodes (8): Outcome, CLASSIFIED, INCOMPLETE_SAMPLE, RESERVED, STALE_SAMPLE, UNRESOLVED_TOPOLOGY, Result, TopologyChangeDecisionTest

### Community 35 - "SyncAttemptTest"
Cohesion: 0.14
Nodes (4): CachePins, CacheEvictionOrderTest, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 37 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 39 - "CycleEnvelopeCodec"
Cohesion: 0.16
Nodes (5): Change, Target, CycleEnvelopeCodec, Envelope, Limits

### Community 41 - "Assignment"
Cohesion: 0.07
Nodes (14): CrossingPredictor, Assignment, OwnerLookup, Position, LedgerOwnerLookup, PlayerAuthorityTracker, StandbyChange, TickCompletion (+6 more)

### Community 42 - ".rejects"
Cohesion: 0.09
Nodes (5): CacheDeclaration, ManifestEntry, CacheDeclarationTest, Check, ManifestEntryTest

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

### Community 50 - ".reason"
Cohesion: 0.14
Nodes (3): ClientSyncReceiver, ClientSyncReceiverTest, ExecutionSourceTest

### Community 51 - "VanillaDirectedSignalRuleTest"
Cohesion: 0.08
Nodes (4): CoWorldConfig, CoWorldConfigTest, Setting, VanillaDirectedSignalRuleTest

### Community 52 - ".view"
Cohesion: 0.16
Nodes (5): ArbitrationRoundReservations, Round, MemberView, UnitView, ArbitrationRoundReservationsTest

### Community 53 - "State"
Cohesion: 0.12
Nodes (3): Partitions, PartitionState, State

### Community 54 - "BrainCapture"
Cohesion: 0.11
Nodes (3): BrainCapture, LiveMemories, MovementBehaviorCapture

### Community 56 - ".committedBytes"
Cohesion: 0.14
Nodes (4): CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsageTest

### Community 57 - ".around"
Cohesion: 0.16
Nodes (3): TpsGuard, TpsGuardTest, ActiveCacheAreaTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.20
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "FixedChunkCycleFactsTest"
Cohesion: 0.13
Nodes (4): Boundary, ResidentOutputCycleFacts, Facts, FixedChunkCycleFactsTest

### Community 60 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.08
Nodes (15): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithDoorMixin, InteractWithMixin, PiglinAiMixin, RandomStrollMixin, SetEntityLookTargetMixin (+7 more)

### Community 61 - "Attempt"
Cohesion: 0.22
Nodes (6): SourceHandoverFence, Attempt, Boundary, Cancellation, Entry, Frontier

### Community 62 - "net.minecraft.resources.Identifier"
Cohesion: 0.06
Nodes (12): CanonicalChunkHasher, Phase, ACTIVE, COMPLETE, GRACE, RECOVERY, RETURNING, Frontier (+4 more)

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.07
Nodes (11): ChunkSnapshotCapture, NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest, Block entities: canonical data hygiene (+3 more)

### Community 69 - "Chunk"
Cohesion: 0.09
Nodes (16): ConsolidationReservations, Boundary, Chunk, Revision, Summary, Request, ConsolidationSourcePlanner, Plan (+8 more)

### Community 70 - ".roots"
Cohesion: 0.13
Nodes (9): ExecutionRoot, ExecutionSnapshot, SelectedRoots, SyncAdmission, Setup, Fixtures, ManifestBuilderTest, Fixture (+1 more)

### Community 71 - "AdapterAccessorTest"
Cohesion: 0.16
Nodes (3): MethodAccessor, AdapterAccessorTest, Fixture

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.09
Nodes (13): Pin, ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE (+5 more)

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.13
Nodes (4): TokenBucket, CoWorldServer, ServerSyncCoordinator, Session

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.16
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 77 - "AdapterManifestTest"
Cohesion: 0.05
Nodes (9): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, SnapshotAdapter, Envelope (+1 more)

### Community 78 - "Boundary"
Cohesion: 0.11
Nodes (4): Boundary, Scope, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 79 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 82 - "ResidentOutputCycleFactsTest"
Cohesion: 0.05
Nodes (14): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+6 more)

### Community 84 - ".field"
Cohesion: 0.14
Nodes (3): AdapterAccessor, Mismatch, Timing

### Community 85 - "Position"
Cohesion: 0.07
Nodes (11): Bands, Position, UnsupportedDependency, Dependency, Rule, VanillaDirectedSignalRule, VanillaObserverRearNotificationRule, VanillaObserverRule (+3 more)

### Community 88 - "CachePublisher"
Cohesion: 0.13
Nodes (3): CachePublisher, SimpleFileVisitor<>, CachePublisherTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.29
Nodes (8): Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt, Stalled

### Community 91 - "Classified"
Cohesion: 0.12
Nodes (15): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+7 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.07
Nodes (27): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Encoding and restore, Entities and AI, `extra.block_events`, Fail-closed rules (+19 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.15
Nodes (10): InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY, RETIRED (+2 more)

### Community 97 - "SyncManifest"
Cohesion: 0.11
Nodes (3): RuntimeArtifact, SyncManifest, SyncManifestTest

### Community 98 - "History"
Cohesion: 0.06
Nodes (28): CompletedCycles, Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE (+20 more)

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

### Community 108 - ".configuringEitherModuleSetsTheSharedDebugSwitch"
Cohesion: 0.14
Nodes (7): CoWorldLogTest, Capture and restore, Exact encoding, Partition model, `random` compound, Tests, Verified native shape

### Community 109 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 112 - "ClientSyncBridge"
Cohesion: 0.09
Nodes (11): ClientNetworkBridge, CoWorldClientClient, ClientSyncBridge, Play, Retention, ClientSettings, HelloSender, CoWorldLog (+3 more)

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.16
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 115 - "ServerSyncCoordinator.java"
Cohesion: 0.09
Nodes (3): CoWorldDefaults, ProtocolVersion, CoWorldLog

### Community 119 - "ConsolidationScopeProjectionTest"
Cohesion: 0.22
Nodes (4): Scope, ConsolidationScopeProjection, HeldMember, ConsolidationScopeProjectionTest

### Community 120 - ".resolve"
Cohesion: 0.09
Nodes (15): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+7 more)

### Community 122 - "BorderBandIndex"
Cohesion: 0.10
Nodes (21): BorderBandIndex, Detection, Status, MISSING, RESOLVED, STALE, UNSUPPORTED, WORLD_UNSUPPORTED (+13 more)

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - "ConsolidationAttemptLedgerTest"
Cohesion: 0.20
Nodes (5): CancelEvidence, Disarmed, Resumed, Suppressed, ConsolidationAttemptLedgerTest

### Community 126 - "NativeTailCapture"
Cohesion: 0.30
Nodes (4): NativeTailCapture, Cancellation, Captured, Pending

### Community 127 - "OneShotAccess"
Cohesion: 0.09
Nodes (7): OneShotAccess, AcquirePoiMixin, OneShotStateMixin, SetClosestHomeAsWalkTargetMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - "ManifestBuilder"
Cohesion: 0.07
Nodes (11): ExecutionSource, FrozenExecutionSource, ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher, Stamp (+3 more)

### Community 130 - ".project"
Cohesion: 0.25
Nodes (3): StoppedReceipt, ObservedStopProjection, StopAttemptBinding

### Community 134 - "CycleResendAdmissionTest"
Cohesion: 0.18
Nodes (3): CycleResendHistory, Batch, CycleResendAdmissionTest

### Community 137 - "RedstoneSetGraphTest"
Cohesion: 0.12
Nodes (5): Coverage, PARTIAL, UNBOUNDED, Component, RedstoneSetGraphTest

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.20
Nodes (3): FixedChunkCycleRetention, Result, FixedChunkCycleRetentionTest

### Community 140 - "InputScope"
Cohesion: 0.32
Nodes (4): InputDelivery, InputScope, InputSequencer, Action

### Community 142 - "RngCaptureTest"
Cohesion: 0.20
Nodes (3): RngCaptureTest, LegacyRandomSource, LegacyRandomSource

### Community 143 - ".stage"
Cohesion: 0.08
Nodes (10): BlockSnapshotRestore, ChunkHeightmapRestore, Layer, ChunkTerrainRestore, Staged, BlockSnapshotRestoreTest, ChunkHeightmapRestoreTest, ChunkSectionRestoreTest (+2 more)

### Community 146 - "arraylist"
Cohesion: 0.04
Nodes (5): FieldAccessor, ChunkSectionRestore, ResidentChunkBiomeRestore, Change, HolderOwner<>

### Community 164 - "ChunkHashComparerTest"
Cohesion: 0.18
Nodes (10): ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP, Frontier (+2 more)

### Community 165 - "org.junit.jupiter.api.Test"
Cohesion: 0.05
Nodes (7): CycleResendHistoryTest, CanonicalWriterTest, ProtocolVersionTest, CacheUseIndexTest, ChunkCatchUpSessionTest, SyncAdmissionTest, NativePistonProposalAdapterTest

### Community 166 - "CompositeBehaviorMixin.java"
Cohesion: 0.09
Nodes (6): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 167 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.07
Nodes (14): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows (+6 more)

### Community 180 - "Phase"
Cohesion: 0.25
Nodes (8): Phase, ARMED, CANCEL_PENDING, CANCELED, OPEN, REVOKED, STOPPED, SUPPRESSED

### Community 182 - "NativePistonProposalAdapter.java"
Cohesion: 0.07
Nodes (12): NativePistonProposalAdapter, Proposal, ResidentPositionCoverage, Candidate, Proof, VanillaPistonMoveFootprint, Footprint, Move (+4 more)

### Community 187 - "CancelStatus"
Cohesion: 0.40
Nodes (5): CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED, NEEDS_NATIVE

### Community 203 - "InputFrontierBindingTest"
Cohesion: 0.25
Nodes (4): InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest

### Community 206 - "PublishedLightGate"
Cohesion: 0.13
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 208 - "OneShotFixture"
Cohesion: 0.08
Nodes (3): DoorInteraction, OneShotCapture, OneShotFixture

### Community 209 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.06
Nodes (11): ChestInventoryRestore, ResidentChunkBlockRestore, ResidentChunkDeltaInstall, NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS, NOT_RESIDENT (+3 more)

### Community 210 - "ResidentChunkLightBoundary.java"
Cohesion: 0.19
Nodes (3): ResidentChunkLightBoundary, Access, View

### Community 212 - "ChunkCatchUpSession"
Cohesion: 0.22
Nodes (5): ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 215 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 220 - "java.io.DataOutput"
Cohesion: 0.14
Nodes (4): ValueCodec<Chunk>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

### Community 239 - "ConsolidationHold"
Cohesion: 0.10
Nodes (11): ConsolidationReadiness, HistoryBoundary, Observation, PreparedRoster, Receipt, ConsolidationHold, ConsolidationStopProposal, ReadinessBinding (+3 more)

### Community 254 - "CompoundFrame"
Cohesion: 0.23
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 267 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 268 - "SyncIdentity"
Cohesion: 0.12
Nodes (6): CacheEvictionInventory, CacheEvictionOrder, Ranked, UseReader, SyncIdentity, CacheEvictionInventoryTest

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 278 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 279 - "ReservationStatus"
Cohesion: 0.25
Nodes (8): ConsolidationOccupancy, HELD, Reservation, ReservationStatus, ACTIVE, CANCELING, EXPIRED_PENDING_RETIREMENT, ReservationView

### Community 283 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 284 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 286 - "AdmittedDelta"
Cohesion: 0.18
Nodes (7): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 289 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, PREPARING, READY, STOP_REQUESTED, STOPPED

## Knowledge Gaps
- **109 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+104 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 818 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **161 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `.applyNextAtPausedTickTail`, `LedgerBackedArbitrationTest`, `OwnershipLedger`, `Offer`, `TopologyChangeDecisionTest`, `list`, `Assignment`, `.view`, `Attempt`, `net.minecraft.resources.Identifier`, `HandBackTrackerTest`, `Chunk`, `AdapterManifestTest`, `ConsolidationCornerReservationCompositionTest`, `ObservedStopProjectionTest`, `Classified`, `Snapshot adapter`, `History`, `ModStateVetoEvidenceTest`, `SourceHandoverFenceTest`, `ConsolidationScopeProjectionTest`, `ConsolidationAttemptLedgerTest`, `arraylist`, `ConsolidationSourcePlannerTest`, `net.minecraft.world.level.chunk.LevelChunk`, `ConsolidationHold`, `.bind`, `SnapshotEntityGraphTest`?**
  _High betweenness centrality (0.049) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _109 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `.applyNextAtPausedTickTail` be split into smaller, more focused modules?**
  _Cohesion score 0.1064102564102564 - nodes in this community are weakly interconnected._
- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldCommon`, `ScheduledTickCapture`, `.configuringEitherModuleSetsTheSharedDebugSwitch`, `.stage`?**
  _High betweenness centrality (0.042) - this node is a cross-community bridge._
- **Should `CoWorldCommon` be split into smaller, more focused modules?**
  _Cohesion score 0.09956709956709957 - nodes in this community are weakly interconnected._
- **Why does `SyncManifest` connect `SyncManifest` to `net.minecraft.network.FriendlyByteBuf`, `SyncAttemptTest`, `.rejects`, `path`, `.reason`, `net.minecraft.resources.Identifier`, `.roots`, `SyncAttempt`, `ServerSyncCoordinator`, `ClientSyncBridge`, `ServerSyncCoordinator.java`, `ManifestBuilder`, `SyncFilePart`, `CoWorldPackets`?**
  _High betweenness centrality (0.026) - this node is a cross-community bridge._