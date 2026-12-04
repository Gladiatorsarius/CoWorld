# Graph Report - CoWorld  (2026-12-04)

## Corpus Check
- 113 files · ~67,934 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 1797 nodes · 5097 edges · 80 communities (48 shown, 32 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 355 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `20c64be8`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- org.junit.jupiter.api.Test
- .decode
- coremodel.md
- CoWorldCommon
- CoWorldConfig
- with
- BlockEntityCapture
- steps
- CoWorldPacketsValidationTest
- Single implementation list
- Client server bootstrap
- Snapshot adapter
- Core model: live chunk simulation offloading
- CoWorldServer
- net.minecraft.nbt.CompoundTag
- AdapterManifestTest
- AGENTS.md
- pull_request_template.md
- Syncing order
- Initial sync
- CanonicalNbtTest
- release
- Border-only connection detection
- CanonicalWriter
- Ownership handover
- ScheduledTickCapture
- .rejects
- PingProber
- CoWorld
- HelloTest
- net.minecraft.world.entity.LivingEntity
- AdapterManifestLoader
- BrainCaptureTest
- CanonicalChunkHasher
- Delta sync
- testing.md
- CoWorldLog
- RngCaptureTest
- CoWorldServer.java
- Multi-client arbitration
- Player border handover
- Rejoin
- ExtraCapture
- Disconnect
- Server configuration
- Entity handover
- .field
- CoWorldPackets
- ClientNetworkBridge.java
- .end
- CoWorld Handshake
- ExtraCaptureTest
- SnapshotAdapter
- CoWorldLog
- CompoundFrame
- .prepare
- .writeEntry
- net.minecraft.util.RandomSource
- Goal
- Technical Plan (Architecture)
- SessionManager
- PartitionState
- FieldAccessor
- Decline
- Logging
- PositionRandom
- Alternatives Considered
- `random` compound
- `extra.block_events`

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 97 edges
2. `RngCaptureTest` - 52 edges
3. `HelloTest` - 51 edges
4. `Hello` - 43 edges
5. `FieldAccessor` - 41 edges
6. `ManifestEntry` - 35 edges
7. `AdapterManifestTest` - 34 edges
8. `BrainCaptureTest` - 34 edges
9. `EntityCapture` - 30 edges
10. `CanonicalWriterTest` - 30 edges

## Surprising Connections (you probably didn't know these)
- `Common package` --references--> `CoWorldCommon`  [INFERRED]
  docs/folder-structure.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java
- `Compatibility and cache validity` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Hello validation and cache handoff` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Packet and component responsibilities` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Server package` --references--> `CoWorldServer`  [INFERRED]
  docs/folder-structure.md → CoWorld/src/main/java/gladiatorsarius/coworld/server/CoWorldServer.java

## Import Cycles
- None detected.

## Communities (80 total, 32 thin omitted)

### Community 3 - "CoWorldCommon"
Cohesion: 0.22
Nodes (3): CoWorldCommon, Logging plan, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create)

### Community 5 - "with"
Cohesion: 0.07
Nodes (38): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+30 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.16
Nodes (3): BlockEntityCapture, PistonState, BlockEntityCaptureTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 9 - "Single implementation list"
Cohesion: 0.10
Nodes (21): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+13 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Same-process mod environment, Start conditions, TPS guard

### Community 11 - "Snapshot adapter"
Cohesion: 0.11
Nodes (19): Block entities and pistons, Block entities: canonical data hygiene, `extra` chunk metadata, Fail-closed rules, Identity and versioning, Labels used in this document, Manifest structure, Mapping principles (+11 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - "CoWorldServer"
Cohesion: 0.28
Nodes (5): CoWorldServer, Debug, Logging messages, Normal, Warnings and errors (always shown)

### Community 14 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.06
Nodes (9): EntityCapture, CreeperSwelling, Overlay, NavigationCapture, Field, PathCapture, SensingCapture, EntityCaptureTest (+1 more)

### Community 16 - "AGENTS.md"
Cohesion: 0.17
Nodes (10): Build and test, Commits, branches, pull requests, Design docs are the contract, Graphify code graph, Logging, Performance first, Project overview, Repository layout (+2 more)

### Community 17 - "pull_request_template.md"
Cohesion: 0.25
Nodes (7): Changes, Checklist, Linked issue, Performance, Summary, Testing, Type

### Community 18 - "Syncing order"
Cohesion: 0.18
Nodes (11): 1. Manifest and validation, 2. Runtime first, 3. Server setup, 4. World bootstrap and all player data, 5. Required chunk snapshots and catch-up, 6. Commit before ticking, 7. Background sync, 8. Continuous simulation cycle (+3 more)

### Community 19 - "Initial sync"
Cohesion: 0.20
Nodes (10): Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync, Mod-state policy, Mods, config, runtime and world scope, Order, Purpose (+2 more)

### Community 21 - "release"
Cohesion: 0.05
Nodes (43): concurrency, cancel-in-progress, group, default, description, type, GH_TOKEN, TAG (+35 more)

### Community 22 - "Border-only connection detection"
Cohesion: 0.22
Nodes (9): Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Dependency-rule requirements, Minimum detector validation cases, Purpose, Redstone, Topology changes and moving machines (+1 more)

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "ScheduledTickCapture"
Cohesion: 0.08
Nodes (4): BlockEventCapture, ScheduledTickCapture, BlockEventCaptureTest, ScheduledTickCaptureTest

### Community 26 - ".rejects"
Cohesion: 0.11
Nodes (5): CacheDeclaration, ManifestEntry, CacheDeclarationTest, ManifestEntryTest, 9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)

### Community 27 - "PingProber"
Cohesion: 0.11
Nodes (9): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber, Echo (+1 more)

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - "HelloTest"
Cohesion: 0.14
Nodes (3): Hello, Check, HelloTest

### Community 33 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.05
Nodes (14): CompositeBehaviorAccess, PoiStrollAccess, VisibilityMemoryAccess, VisibilityMemoryCapture, CompositeBehaviorMixin, PoiStrollStateMixin, StrollAroundPoiMixin, StrollToPoiMixin (+6 more)

### Community 35 - "BrainCaptureTest"
Cohesion: 0.05
Nodes (9): BrainCapture, LiveMemories, Prepared, EntityMemoryCapture, Binding, BrainCaptureTest, DoNothing, MovementBrain (+1 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 40 - "CoWorldLog"
Cohesion: 0.09
Nodes (10): ClientNetworkBridge, CoWorldClientClient, ClientSettings, HelloSender, CoWorldLog, Client package, Common package, Folder structure (+2 more)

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

### Community 50 - ".field"
Cohesion: 0.05
Nodes (8): AdapterAccessor, MethodAccessor, Mismatch, GoalCoverage, GoalField, AdapterAccessorTest, Fixture, GoalCoverageTest

### Community 51 - "CoWorldPackets"
Cohesion: 0.13
Nodes (8): CoWorldPackets, Compatibility and cache validity, Disk allowance, Exchange, Handshake, Ping and deadlines, Purpose, Session state

### Community 55 - "CoWorld Handshake"
Cohesion: 0.17
Nodes (12): Additional Resources, CoWorld Handshake, Detailed Implementation Plan, Future Improvements, Goals, Non-Functional Requirements, Non-Goals, Open Questions (+4 more)

### Community 60 - "SnapshotAdapter"
Cohesion: 0.25
Nodes (5): AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

### Community 61 - "CoWorldLog"
Cohesion: 0.20
Nodes (3): CoWorldLog, CoWorldLogTest, Verified native shape

### Community 62 - "CompoundFrame"
Cohesion: 0.22
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 63 - ".prepare"
Cohesion: 0.12
Nodes (5): CompositeBehaviorCapture, MovementBehaviorCapture, PoiStrollCapture, TimedBehaviorCapture, Slot

### Community 67 - "Goal"
Cohesion: 0.25
Nodes (6): Goal, Accessors and mixins, Entities and AI, Goal-class coverage, Persisted vs transient, V1 mob coverage

### Community 69 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 71 - "PartitionState"
Cohesion: 0.17
Nodes (3): Partition, Partitions, PartitionState

### Community 73 - "FieldAccessor"
Cohesion: 0.12
Nodes (5): FieldAccessor, RngCapture, State, Timing, LegacyRandomSource

### Community 74 - "Decline"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 75 - "Logging"
Cohesion: 0.29
Nodes (6): Levels, Logging, One logger per module, Rules, What goes at debug, What goes at normal

### Community 77 - "Alternatives Considered"
Cohesion: 0.33
Nodes (6): Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered

### Community 78 - "`random` compound"
Cohesion: 0.40
Nodes (5): Capture and restore, Exact encoding, Partition model, `random` compound, Tests

### Community 79 - "`extra.block_events`"
Cohesion: 0.50
Nodes (4): Boundary contract, Encoding and restore, `extra.block_events`, Verified native shape

## Knowledge Gaps
- **4 isolated node(s):** `WAITING_FOR_HELLO`, `PROBING`, `ACCEPTED`, `NORMAL_PLAY`
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 405 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **32 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `CacheDeclaration` connect `.rejects` to `HelloTest`, `list`, `Technical Plan (Architecture)`, `CoWorldLog`, `CoWorldPackets`, `ClientNetworkBridge.java`?**
  _High betweenness centrality (0.104) - this node is a cross-community bridge._
- **Are the 16 inferred relationships involving `CanonicalWriter` (e.g. with `.writesBlockEntryGoldenBytes()` and `.writesBlockEntryWithEmptyProperties()`) actually correct?**
  _`CanonicalWriter` has 16 INFERRED edges - model-reasoned connections that need verification._
- **What connects `WAITING_FOR_HELLO`, `PROBING`, `ACCEPTED` to the rest of the system?**
  _4 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `org.junit.jupiter.api.Test` be split into smaller, more focused modules?**
  _Cohesion score 0.13963963963963963 - nodes in this community are weakly interconnected._
- **Why does `Handshake` connect `CoWorldPackets` to `coremodel.md`?**
  _High betweenness centrality (0.079) - this node is a cross-community bridge._
- **Should `.decode` be split into smaller, more focused modules?**
  _Cohesion score 0.11627906976744186 - nodes in this community are weakly interconnected._
- **Why does `CanonicalWriter` connect `CanonicalWriter` to `.writeEntry`, `org.junit.jupiter.api.Test`, `.putInt`, `RngCaptureTest`, `ExtraCapture`, `ExtraCapture.java`, `.end`, `ExtraCaptureTest`, `CompoundFrame`?**
  _High betweenness centrality (0.049) - this node is a cross-community bridge._