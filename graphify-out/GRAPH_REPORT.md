# Graph Report - CoWorld  (2026-12-03)

## Corpus Check
- 91 files · ~55,059 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 1372 nodes · 3507 edges · 71 communities (42 shown, 29 thin omitted)
- Extraction: 92% EXTRACTED · 8% INFERRED · 0% AMBIGUOUS · INFERRED: 286 edges (avg confidence: 0.86)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `ed8b63ec`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- PingProber
- .decode
- coremodel.md
- HelloTest
- CoWorldConfig
- with
- org.junit.jupiter.api.Test
- steps
- .accepts
- Single implementation list
- Client server bootstrap
- Snapshot adapter
- Core model: live chunk simulation offloading
- CoWorldServer
- CoWorldCommon
- BlockEntityCapture
- AGENTS.md
- pull_request_template.md
- Syncing order
- Initial sync
- .end
- release
- Border-only connection detection
- CanonicalWriter
- Ownership handover
- ConnectionSendMixin.java
- .rejects
- HandshakeHandler
- CoWorld
- CoWorldPackets
- CompoundFrame
- AdapterManifestTest
- ScheduledTickCaptureTest.java
- ClientNetworkBridge.java
- Delta sync
- testing.md
- CoWorldServer.java
- RngCaptureTest
- CanonicalChunkHasher
- Multi-client arbitration
- Player border handover
- Rejoin
- ExtraCapture
- Disconnect
- Server configuration
- Entity handover
- FieldAccessor
- Handshake
- ExtraCapture.java
- EntityCapture
- .putInt
- .capture
- ScheduledTickCapture
- Technical Plan (Architecture)
- Goal
- CoWorldLogTest.java
- `random` compound
- State
- CoWorldLog
- `extra.block_events`
- Root field mapping

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 97 edges
2. `HelloTest` - 51 edges
3. `Hello` - 43 edges
4. `RngCaptureTest` - 38 edges
5. `ManifestEntry` - 35 edges
6. `CanonicalWriterTest` - 30 edges
7. `CoWorldPackets` - 27 edges
8. `FieldAccessor` - 26 edges
9. `AdapterManifestTest` - 26 edges
10. `Single implementation list` - 24 edges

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

## Communities (71 total, 29 thin omitted)

### Community 0 - "PingProber"
Cohesion: 0.18
Nodes (3): PingProber, Echo, Pending

### Community 5 - "with"
Cohesion: 0.07
Nodes (38): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+30 more)

### Community 6 - "org.junit.jupiter.api.Test"
Cohesion: 0.06
Nodes (7): Accept, Decline, CanonicalNbtTest, CanonicalWriterTest, AcceptTest, DeclineTest, ProtocolVersionTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 9 - "Single implementation list"
Cohesion: 0.05
Nodes (40): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+32 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Same-process mod environment, Start conditions, TPS guard

### Community 11 - "Snapshot adapter"
Cohesion: 0.12
Nodes (16): Block entities and pistons, `extra` chunk metadata, Fail-closed rules, Identity and versioning, Labels used in this document, Manifest structure, Mapping principles, Neighbor updates (+8 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - "CoWorldServer"
Cohesion: 0.28
Nodes (5): CoWorldServer, Debug, Logging messages, Normal, Warnings and errors (always shown)

### Community 14 - "CoWorldCommon"
Cohesion: 0.10
Nodes (13): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Server package, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create), Levels (+5 more)

### Community 15 - "BlockEntityCapture"
Cohesion: 0.16
Nodes (3): BlockEntityCapture, PistonState, BlockEntityCaptureTest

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

### Community 20 - ".end"
Cohesion: 0.21
Nodes (3): BlockCaptureTest, BlockEventCaptureTest, ExtraCaptureTest

### Community 21 - "release"
Cohesion: 0.05
Nodes (43): concurrency, cancel-in-progress, group, default, description, type, GH_TOKEN, TAG (+35 more)

### Community 22 - "Border-only connection detection"
Cohesion: 0.22
Nodes (9): Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Dependency-rule requirements, Minimum detector validation cases, Purpose, Redstone, Topology changes and moving machines (+1 more)

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "ConnectionSendMixin.java"
Cohesion: 0.25
Nodes (3): ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 26 - ".rejects"
Cohesion: 0.13
Nodes (4): CacheDeclaration, ManifestEntry, CacheDeclarationTest, ManifestEntryTest

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 33 - "CompoundFrame"
Cohesion: 0.15
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 34 - "AdapterManifestTest"
Cohesion: 0.07
Nodes (8): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, SnapshotAdapter, AdapterManifestTest

### Community 36 - "ClientNetworkBridge.java"
Cohesion: 0.07
Nodes (8): ClientNetworkBridge, CoWorldClientClient, ClientSettings, HelloSender, CoWorldLog, CoWorldDefaults, ProtocolVersion, Notes

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 41 - "RngCaptureTest"
Cohesion: 0.06
Nodes (8): RngCapture, PartitionState, PositionRandom, State, RngCaptureTest, LegacyRandomSource, LegacyRandomSource, UnknownRandomSource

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

### Community 50 - "FieldAccessor"
Cohesion: 0.06
Nodes (8): AdapterAccessor, FieldAccessor, MethodAccessor, Mismatch, GoalCoverage, AdapterAccessorTest, Fixture, GoalCoverageTest

### Community 51 - "Handshake"
Cohesion: 0.29
Nodes (7): Compatibility and cache validity, Disk allowance, Exchange, Handshake, Ping and deadlines, Purpose, Session state

### Community 54 - "EntityCapture"
Cohesion: 0.15
Nodes (3): EntityCapture, Overlay, EntityCaptureTest

### Community 59 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 62 - "Goal"
Cohesion: 0.25
Nodes (6): Goal, Accessors and mixins, Entities and AI, Goal-class coverage, Persisted vs transient, V1 mob coverage

### Community 64 - "`random` compound"
Cohesion: 0.33
Nodes (6): Capture and restore, Exact encoding, Partition model, `random` compound, Tests, Verified native shape

### Community 66 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 68 - "`extra.block_events`"
Cohesion: 0.50
Nodes (4): Boundary contract, Encoding and restore, `extra.block_events`, Verified native shape

### Community 70 - "Root field mapping"
Cohesion: 0.67
Nodes (3): Block entities: canonical data hygiene, Root field mapping, Scheduled ticks

## Knowledge Gaps
- **4 isolated node(s):** `WAITING_FOR_HELLO`, `PROBING`, `ACCEPTED`, `NORMAL_PLAY`
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 347 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **29 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `CacheDeclaration` connect `.rejects` to `CoWorldPackets`, `HelloTest`, `ClientNetworkBridge.java`, `Single implementation list`, `Handshake`, `Technical Plan (Architecture)`, `arraylist`?**
  _High betweenness centrality (0.112) - this node is a cross-community bridge._
- **Are the 16 inferred relationships involving `CanonicalWriter` (e.g. with `.writesBlockEntryGoldenBytes()` and `.writesBlockEntryWithEmptyProperties()`) actually correct?**
  _`CanonicalWriter` has 16 INFERRED edges - model-reasoned connections that need verification._
- **What connects `WAITING_FOR_HELLO`, `PROBING`, `ACCEPTED` to the rest of the system?**
  _4 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `.decode` be split into smaller, more focused modules?**
  _Cohesion score 0.1091581868640148 - nodes in this community are weakly interconnected._
- **Why does `Handshake` connect `Handshake` to `coremodel.md`?**
  _High betweenness centrality (0.096) - this node is a cross-community bridge._
- **Should `with` be split into smaller, more focused modules?**
  _Cohesion score 0.06755260243632337 - nodes in this community are weakly interconnected._
- **Why does `CanonicalWriter` connect `CanonicalWriter` to `CompoundFrame`, `org.junit.jupiter.api.Test`, `RngCaptureTest`, `ExtraCapture`, `.end`, `CoWorldPackets.java`, `EntityCapture`, `.putInt`, `.capture`, `ScheduledTickCapture`?**
  _High betweenness centrality (0.077) - this node is a cross-community bridge._