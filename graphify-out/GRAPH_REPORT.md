# Graph Report - CoWorld  (2026-12-27)

## Corpus Check
- 362 files · ~225,464 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 6215 nodes · 23596 edges · 299 communities (129 shown, 170 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 2251 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `f8b94eed`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- Limits
- org.spongepowered.asm.mixin.Mixin
- coremodel.md
- CoWorldServer
- LedgerBackedArbitrationTest
- with
- BlockEntityCapture
- steps
- CoWorldServer.java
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
- OwnershipLedger.java
- Ownership handover
- BrainCaptureTest
- ResidentOutputCycleFactsTest
- PingProber
- CoWorld
- AcquirePoiMixin.java
- OwnershipLedger
- TopologyChangeDecisionTest
- SyncAttemptTest
- release_app.py
- Technical Plan (Architecture)
- Delta sync
- Offer
- net.minecraft.world.level.ChunkPos
- Assignment
- CacheDeclarationTest
- Multi-client arbitration
- Player border handover
- Rejoin
- ManifestBuilder
- Disconnect
- Server configuration
- Entity handover
- .revisionId
- VanillaDirectedSignalRuleTest
- OneShotAccess
- State
- BrainCaptureTest.java
- Ownership
- .committedBytes
- .around
- ResidentChunkDeltaBindingTest
- Frontier
- net.minecraft.world.entity.Entity
- Attempt
- CanonicalChunkHasher
- CycleEnvelopeCodec
- HandBackTrackerTest
- ScheduledTickCapture
- CompletedCycles
- .loadOrCreate
- .project
- net.minecraft.nbt.CompoundTag
- .reason
- FieldAccessor
- CycleEnvelopeCodecTest
- with
- SyncAttempt
- ServerSyncCoordinator
- CacheEvictionGuardTest
- .snapshotEnvelope
- Boundary
- SyncSendLedger
- .select
- InputWatermark
- ResidentOutputCycleFactsTest.java
- list
- CoWorldPackets
- Position
- ConsolidationCornerReservationCompositionTest
- ResidentBorderBandCaptureTest
- CachePublisher
- Footprint
- ChunkDeltaReceiver
- Classified
- release.yml
- FixedChunkCycleEnvelopeTest
- Snapshot adapter
- AdmittedDeltaTest
- InputReplayWindow
- SyncManifest
- Header
- CoWorld release App rollout
- BackgroundSyncQueueTest
- .end
- .refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished
- ModStateVetoEvidenceTest
- plan
- stage
- CoWorldLog
- Refusal
- Bugs
- ResidentChunkLightBoundary
- ClientSyncBridge
- SyncAllowance
- VillagerBehaviorCapture
- ResidentChunkSourceOutputStagingTest
- Raw
- BlockEventCapture
- ConsolidationScopeProjectionTest
- .resolve
- org.junit.jupiter.api.Test
- CacheEvictionFlowTest
- Hosted release App pilot proposal, not started
- SensingCapture
- VanillaObserverRearNotificationRuleTest
- NativeTailCapture
- SnapshotEnvelopeBatch
- CoWorld Handshake
- SyncAdmission
- .get
- .field
- .writeValue
- CycleResendAdmissionTest
- Chunk
- .replaceAtPausedTickTail
- RedstoneSetGraphTest
- NavigationCapture
- FixedChunkCycleRetentionTest
- InputScope
- BandFacts
- MultiBorderPreviewTest
- .stage
- Reader
- .loadManifest
- net.minecraft.world.level.chunk.LevelChunk
- AdapterManifestLoader
- PublishedLightGate
- ConsolidationSourcePlannerTest
- assertequals
- ChunkHashComparerTest
- RngCaptureTest
- OneShotFixture
- .stage
- java.nio.file.SecureDirectoryStream
- AdapterManifestTest
- .requireFullHeightmaps
- TokenBucketTest
- Chunk
- CanonicalNbtTest
- .replaceAtPausedTickTail
- .checkStandaloneData
- ExtraCapture
- .prepare
- ConsolidationHold
- .stage
- State
- ConsolidationReadinessTest
- VanillaObserverRuleTest
- PathCapture
- Handshake
- CompoundFrame
- testing.md
- ObservedStopProjectionTest
- SnapshotEntityGraphTest
- ResidentChunkSourceTrack
- State
- CanonicalWriter
- SourceHandoverFenceTest
- .requireConsistent
- RngCapture
- env
- SyncIdentity
- net.minecraft.world.entity.LivingEntity
- check
- OwnershipLedgerTest
- Admission
- State
- land
- CanonicalReader
- UnknownRandomSource
- .view
- .project
- Partition
- ConsolidationCancellationWorkTest
- .bind
- CycleResendHistory
- Phase
- CancelStatus
- Phase
- AdapterManifestException

## God Nodes (most connected - your core abstractions)
1. `TransferUnit` - 180 edges
2. `OwnershipLedger` - 127 edges
3. `Position` - 118 edges
4. `CanonicalWriter` - 113 edges
5. `SyncManifest` - 94 edges
6. `Chunk` - 92 edges
7. `ManifestEntry` - 82 edges
8. `Boundary` - 81 edges
9. `History` - 79 edges
10. `CompletedCycles` - 75 edges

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

## Communities (299 total, 170 thin omitted)

### Community 0 - "Limits"
Cohesion: 0.12
Nodes (4): Limits, ResidentChunkSnapshotInstall, ExpectedBaseline, CanonicalReaderTest

### Community 1 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.06
Nodes (17): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, PiglinAiMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetEntityLookTargetSometimesMixin (+9 more)

### Community 3 - "CoWorldServer"
Cohesion: 0.08
Nodes (22): CoWorldClientClient, CoWorldCommon, CoWorldServer, Logging plan, Client package, Common package, Folder structure, Notes (+14 more)

### Community 4 - "LedgerBackedArbitrationTest"
Cohesion: 0.07
Nodes (17): ClaimArbiter, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE, Owner, Position (+9 more)

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.12
Nodes (3): BlockEntityCapture, PistonState, BlockEntityCaptureTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "CoWorldServer.java"
Cohesion: 0.09
Nodes (4): CoWorldDefaults, CoWorldLog, ProtocolVersion, CoWorldLog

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
Cohesion: 0.17
Nodes (4): CacheUseIndex, AtomicMove, SpaceProbe, State

### Community 14 - "InputSnapshotCodecTest"
Cohesion: 0.10
Nodes (8): InputSnapshotCodec, Decoded, Limits, ValueCodec, InputSnapshotCodecTest, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>, InputSnapshotCodec.ValueCodec<String>

### Community 15 - "net.minecraft.network.FriendlyByteBuf"
Cohesion: 0.06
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
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Border-only connection detection"
Cohesion: 0.20
Nodes (10): Band facts, Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Dependency-rule requirements, Minimum detector validation cases, Purpose, Redstone (+2 more)

### Community 23 - "OwnershipLedger.java"
Cohesion: 0.18
Nodes (11): ConsolidationAttempts, CommitPlan, Group, Id, NativeCommit, Progress, Source, Stopped (+3 more)

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "BrainCaptureTest"
Cohesion: 0.09
Nodes (6): Prepared, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 27 - "PingProber"
Cohesion: 0.10
Nodes (5): HandshakeHandler, PingProber, Echo, Pending, SessionManager

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - "AcquirePoiMixin.java"
Cohesion: 0.14
Nodes (5): LiveMemories, AcquirePoiMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 33 - "OwnershipLedger"
Cohesion: 0.11
Nodes (13): Cancellation, Endpoint, ConsolidationCancellationWork, OwnershipLedger, Chunk, Committed, ConsolidationOccupancy, Reservation (+5 more)

### Community 35 - "SyncAttemptTest"
Cohesion: 0.13
Nodes (5): CachePins, WriteQueue, CacheEvictionOrderTest, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 37 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 39 - "Offer"
Cohesion: 0.18
Nodes (7): Abort, Attempt, Boundary, Commit, FinalState, Offer, Owner

### Community 40 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.06
Nodes (38): History, TransferUnit, View, Phase, ACTIVE, COMPLETE, GRACE, RECOVERY (+30 more)

### Community 41 - "Assignment"
Cohesion: 0.07
Nodes (14): CrossingPredictor, Assignment, OwnerLookup, Position, LedgerOwnerLookup, PlayerAuthorityTracker, StandbyChange, TickCompletion (+6 more)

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
Cohesion: 0.06
Nodes (14): ManifestBuilder, ChangedDuringBuildException, EntryBudget, EntrySink, FileHasher, Stamp, UnsupportedEntryException, SimpleFileVisitor<> (+6 more)

### Community 47 - "Disconnect"
Cohesion: 0.40
Nodes (5): Cache reconciliation, Clean shutdown, Disconnect, Mid-transfer ownership, Ungraceful loss

### Community 48 - "Server configuration"
Cohesion: 0.50
Nodes (4): Admission and ownership, Performance and verification, Server configuration, Transfer and liveness

### Community 49 - "Entity handover"
Cohesion: 0.50
Nodes (4): Entity handover, Ownership and trigger, Related entities and block references, Tick ordering and state

### Community 51 - "VanillaDirectedSignalRuleTest"
Cohesion: 0.06
Nodes (11): CoWorldConfig, Face, DOWN, EAST, NORTH, SOUTH, UP, WEST (+3 more)

### Community 52 - "OneShotAccess"
Cohesion: 0.12
Nodes (5): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin, SetClosestHomeAsWalkTargetMixin

### Community 53 - "State"
Cohesion: 0.10
Nodes (4): Partitions, PartitionState, State, ChunkSnapshotCaptureTest

### Community 55 - "Ownership"
Cohesion: 0.21
Nodes (4): Suppressed, Reclaim, Ownership, ConsolidationAttemptLedgerTest

### Community 56 - ".committedBytes"
Cohesion: 0.13
Nodes (4): CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, CacheUsageTest

### Community 57 - ".around"
Cohesion: 0.16
Nodes (3): TpsGuard, TpsGuardTest, ActiveCacheAreaTest

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.15
Nodes (4): ResidentChunkDeltaBinding, ResidentChunkDeltaInstall, Change, ResidentChunkDeltaBindingTest

### Community 59 - "Frontier"
Cohesion: 0.12
Nodes (6): Boundary, Frontier, FixedChunkCycleFacts, Result, Facts, FixedChunkCycleFactsTest

### Community 61 - "Attempt"
Cohesion: 0.22
Nodes (6): SourceHandoverFence, Attempt, Boundary, Cancellation, Entry, Frontier

### Community 63 - "CycleEnvelopeCodec"
Cohesion: 0.13
Nodes (6): Change, Group, Target, CycleEnvelopeCodec, Envelope, Limits

### Community 65 - "ScheduledTickCapture"
Cohesion: 0.07
Nodes (10): ChunkSnapshotCapture, NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest, Blocks restore staging (+2 more)

### Community 66 - "CompletedCycles"
Cohesion: 0.09
Nodes (4): CompletedCycles, BaselineFence, InstalledScope, CompletedCyclesTest

### Community 69 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.10
Nodes (4): EntityCapture, CreeperSwelling, Overlay, EntityCaptureTest

### Community 70 - ".reason"
Cohesion: 0.12
Nodes (9): ExecutionRoot, ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, SyncAdmissionTest, Fixture (+1 more)

### Community 71 - "FieldAccessor"
Cohesion: 0.06
Nodes (7): AdapterAccessor, FieldAccessor, MethodAccessor, Mismatch, Timing, AdapterAccessorTest, Fixture

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "SyncAttempt"
Cohesion: 0.09
Nodes (12): Pin, ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE (+4 more)

### Community 76 - "CacheEvictionGuardTest"
Cohesion: 0.14
Nodes (5): CacheEvictionGuard, Candidate, Keys, Operation, CacheEvictionGuardTest

### Community 78 - "Boundary"
Cohesion: 0.10
Nodes (5): Boundary, Scope, ChunkCatchUpSession, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 79 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 82 - "ResidentOutputCycleFactsTest.java"
Cohesion: 0.12
Nodes (10): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+2 more)

### Community 85 - "Position"
Cohesion: 0.04
Nodes (30): Answer, Flag, Unknown, Fact, Query, CONDUCTOR, DIRECT_SIGNAL, SIGNAL (+22 more)

### Community 87 - "ResidentBorderBandCaptureTest"
Cohesion: 0.15
Nodes (3): ResidentBorderBandCapture, Request, ResidentBorderBandCaptureTest

### Community 88 - "CachePublisher"
Cohesion: 0.14
Nodes (3): CachePublisher, SimpleFileVisitor<>, CachePublisherTest

### Community 89 - "Footprint"
Cohesion: 0.07
Nodes (12): NativePistonProposalAdapter, Proposal, ResidentPositionCoverage, Candidate, Proof, VanillaPistonMoveFootprint, Footprint, Move (+4 more)

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.17
Nodes (10): AdmittedDelta, ChunkCatchUp, Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending (+2 more)

### Community 91 - "Classified"
Cohesion: 0.12
Nodes (15): ModStateClassifier, Classified, Decision, Declined, Policy, AUTHORITATIVE_ORDERED_INPUTS_RESULTS, AUTHORITATIVE_PARTITION_TRANSFER, HOST_ONLY_SERVICE (+7 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.06
Nodes (32): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Capture and restore, Encoding and restore, Entities and AI, Exact encoding (+24 more)

### Community 96 - "InputReplayWindow"
Cohesion: 0.15
Nodes (10): InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY, RETIRED (+2 more)

### Community 97 - "SyncManifest"
Cohesion: 0.07
Nodes (6): ManifestEntry, RuntimeArtifact, SyncManifest, ManifestEntryTest, SyncManifestTest, SyncWireTest

### Community 98 - "Header"
Cohesion: 0.18
Nodes (4): Candidate, Header, Pending, ConsolidationReadinessCompositionTest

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

### Community 108 - "CoWorldLog"
Cohesion: 0.15
Nodes (3): CoWorldLog, CoWorldLogTest, Verified native shape

### Community 109 - "Refusal"
Cohesion: 0.16
Nodes (15): BaselineInputFloors, Expectation, Projected, Refusal, AHEAD_GENERATION, DUPLICATE_EXPECTATION, FOREIGN_SESSION, FOREIGN_TARGET (+7 more)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 111 - "ResidentChunkLightBoundary"
Cohesion: 0.27
Nodes (3): ResidentChunkLightBoundary, Access, View

### Community 112 - "ClientSyncBridge"
Cohesion: 0.11
Nodes (8): ClientNetworkBridge, ClientSyncBridge, Play, Retention, ClientSettings, HelloSender, ClientSyncBridgeTest, Link

### Community 114 - "VillagerBehaviorCapture"
Cohesion: 0.18
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 119 - "ConsolidationScopeProjectionTest"
Cohesion: 0.22
Nodes (4): Scope, ConsolidationScopeProjection, HeldMember, ConsolidationScopeProjectionTest

### Community 120 - ".resolve"
Cohesion: 0.10
Nodes (15): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+7 more)

### Community 121 - "org.junit.jupiter.api.Test"
Cohesion: 0.05
Nodes (7): CycleResendHistoryTest, CanonicalWriterTest, ProtocolVersionTest, CacheUseIndexTest, ChunkCatchUpSessionTest, ExecutionSourceTest, ResidentPositionCoverageTest

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 126 - "NativeTailCapture"
Cohesion: 0.22
Nodes (4): NativeTailCapture, Cancellation, Captured, Pending

### Community 127 - "SnapshotEnvelopeBatch"
Cohesion: 0.09
Nodes (11): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows (+3 more)

### Community 128 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 129 - "SyncAdmission"
Cohesion: 0.09
Nodes (10): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+2 more)

### Community 135 - "Chunk"
Cohesion: 0.07
Nodes (30): ConsolidationReservations, MemberView, BorderBandIndex, Boundary, Chunk, Detection, Revision, Status (+22 more)

### Community 136 - ".replaceAtPausedTickTail"
Cohesion: 0.17
Nodes (4): ChestInventoryRestore, Level, ChestInventoryRestoreTest, Block entities: canonical data hygiene

### Community 139 - "FixedChunkCycleRetentionTest"
Cohesion: 0.16
Nodes (7): FixedChunkCycleRetention, Result, ScopeState, CHANGING, FIXED_ACTIVE, PAUSED, FixedChunkCycleRetentionTest

### Community 140 - "InputScope"
Cohesion: 0.23
Nodes (4): InputDelivery, InputScope, InputSequencer, Action

### Community 141 - "BandFacts"
Cohesion: 0.11
Nodes (6): BandFacts, BlockEntityShape, ProposedCell, Identity, BandFactsTest, BorderBandIndexTest

### Community 143 - ".stage"
Cohesion: 0.10
Nodes (6): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, BlockSnapshotRestoreTest, ChunkSectionRestoreTest, HolderOwner<>

### Community 145 - ".loadManifest"
Cohesion: 0.25
Nodes (5): AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

### Community 146 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.03
Nodes (10): BlockSnapshotRestore, ChunkTerrainRestore, Staged, ResidentChunkBlockRestore, NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS (+2 more)

### Community 149 - "PublishedLightGate"
Cohesion: 0.14
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 163 - "assertequals"
Cohesion: 0.04
Nodes (5): SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart, SimpleFileVisitor<>

### Community 164 - "ChunkHashComparerTest"
Cohesion: 0.12
Nodes (11): ChunkHashComparer, ChunkKey, Comparison, Decision, MISSING, REPLACEMENT, REUSE_WITH_CATCH_UP, Frontier (+3 more)

### Community 166 - "OneShotFixture"
Cohesion: 0.09
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, OneShotFixture

### Community 181 - "java.nio.file.SecureDirectoryStream"
Cohesion: 0.19
Nodes (4): CacheEvictionFlow, Pass, Settlement, CacheEvictionInventory

### Community 203 - "Chunk"
Cohesion: 0.20
Nodes (6): Chunk, InputFrontierBinding, Candidate, CompletedState, InputFrontierBindingTest, ValueCodec<Chunk>

### Community 205 - ".replaceAtPausedTickTail"
Cohesion: 0.22
Nodes (4): ResidentChunkMetadataRestore, MapRows, ResidentChunkMetadataRestoreTest, `extra` chunk metadata

### Community 209 - "ConsolidationHold"
Cohesion: 0.15
Nodes (5): ConsolidationHold, ConsolidationStopProposal, Fence, ReadinessBinding, ConsolidationStopProposalTest

### Community 210 - ".stage"
Cohesion: 0.34
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 211 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 215 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 217 - "CompoundFrame"
Cohesion: 0.23
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 251 - "State"
Cohesion: 0.33
Nodes (6): State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 267 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 268 - "SyncIdentity"
Cohesion: 0.18
Nodes (5): CacheEvictionOrder, Ranked, UseReader, SyncIdentity, CacheEvictionInventoryTest

### Community 277 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 278 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 280 - "Admission"
Cohesion: 0.15
Nodes (12): Admission, ADVANCED, ADVANCED_UNBUFFERED, BEYOND_FENCE, BUFFER_FULL, BUFFERED, DUPLICATE, INVALID (+4 more)

### Community 281 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 283 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 287 - ".view"
Cohesion: 0.19
Nodes (4): ArbitrationRoundReservations, Round, Claimant, ArbitrationRoundReservationsTest

### Community 288 - ".project"
Cohesion: 0.25
Nodes (3): StoppedReceipt, ObservedStopProjection, StopAttemptBinding

### Community 290 - "ConsolidationCancellationWorkTest"
Cohesion: 0.31
Nodes (5): CancelEvidence, Disarmed, Resumed, ConsolidationCancellationWorkTest, Fixture

### Community 293 - "Phase"
Cohesion: 0.25
Nodes (8): Phase, ARMED, CANCEL_PENDING, CANCELED, OPEN, REVOKED, STOPPED, SUPPRESSED

### Community 294 - "CancelStatus"
Cohesion: 0.40
Nodes (5): CancelStatus, FENCED_BEFORE_ARM, IGNORED, NATIVE_APPLIED, NEEDS_NATIVE

### Community 295 - "Phase"
Cohesion: 0.40
Nodes (5): Phase, PREPARING, READY, STOP_REQUESTED, STOPPED

## Knowledge Gaps
- **122 isolated node(s):** `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED`, `DUPLICATE`, `STALE` (+117 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 840 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **170 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `TransferUnit` connect `net.minecraft.world.level.ChunkPos` to `Limits`, `LedgerBackedArbitrationTest`, `CoWorldServer.java`, `OwnershipLedger.java`, `TopologyChangeDecisionTest`, `Offer`, `Assignment`, `Ownership`, `ResidentChunkDeltaBindingTest`, `Attempt`, `HandBackTrackerTest`, `.snapshotEnvelope`, `list`, `ConsolidationCornerReservationCompositionTest`, `Classified`, `Snapshot adapter`, `Header`, `ModStateVetoEvidenceTest`, `ConsolidationScopeProjectionTest`, `SnapshotEnvelopeBatch`, `Chunk`, `net.minecraft.world.level.chunk.LevelChunk`, `ConsolidationSourcePlannerTest`, `assertequals`, `AdapterManifestTest`, `ConsolidationHold`, `ConsolidationReadinessTest`, `ObservedStopProjectionTest`, `SnapshotEntityGraphTest`, `SourceHandoverFenceTest`, `OwnershipLedgerTest`, `.view`, `ConsolidationCancellationWorkTest`, `.bind`?**
  _High betweenness centrality (0.034) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `TransferUnit` (e.g. with `.comparesMembersWithoutInputOrder()` and `.copiesMembershipAtConstruction()`) actually correct?**
  _`TransferUnit` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `ADVANCED`, `ADVANCED_UNBUFFERED`, `BUFFERED` to the rest of the system?**
  _122 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Limits` be split into smaller, more focused modules?**
  _Cohesion score 0.11904761904761904 - nodes in this community are weakly interconnected._
- **Why does `OneShotFixture` connect `OneShotFixture` to `BrainCaptureTest`, `OneShotAccess`, `.prepare`, `net.minecraft.world.entity.LivingEntity`?**
  _High betweenness centrality (0.027) - this node is a cross-community bridge._
- **Should `org.spongepowered.asm.mixin.Mixin` be split into smaller, more focused modules?**
  _Cohesion score 0.06110154905335628 - nodes in this community are weakly interconnected._
- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldServer`, `ScheduledTickCapture`, `.replaceAtPausedTickTail`?**
  _High betweenness centrality (0.027) - this node is a cross-community bridge._