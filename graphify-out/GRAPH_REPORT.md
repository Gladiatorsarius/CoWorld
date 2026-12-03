# Graph Report - CoWorld  (2026-12-03)

## Corpus Check
- 87 files · ~49,737 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 1236 nodes · 3021 edges · 57 communities (37 shown, 20 thin omitted)
- Extraction: 92% EXTRACTED · 8% INFERRED · 0% AMBIGUOUS · INFERRED: 250 edges (avg confidence: 0.86)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `c5ebd315`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- PingProber
- .decode
- coremodel.md
- HelloTest
- HandshakeHandler
- with
- Decline
- steps
- CoWorldPacketsValidationTest
- Single implementation list
- Client server bootstrap
- Snapshot adapter
- Core model: live chunk simulation offloading
- CoWorldServer.java
- Logging
- Technical Plan (Architecture)
- AGENTS.md
- pull_request_template.md
- Syncing order
- Initial sync
- CoWorldConfig
- release
- Border-only connection detection
- CanonicalWriter
- Ownership handover
- org.junit.jupiter.api.Test
- .rejects
- BlockCapture.java
- CoWorld
- Check.java
- BlockEventCapture.java
- AdapterManifestTest
- ClientNetworkBridge.java
- ScheduledTickCapture.java
- Delta sync
- testing.md
- CanonicalNbtTest
- RngCaptureTest
- CoWorldLog
- Multi-client arbitration
- Player border handover
- Rejoin
- ConnectionSendMixin.java
- Disconnect
- Server configuration
- Entity handover
- .field
- CoWorldPackets
- ExtraCaptureTest.java
- BlockEntityCapture
- ScheduledTickCaptureTest.java
- CoWorldCommon
- CanonicalNbtTest.java

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 91 edges
2. `HelloTest` - 51 edges
3. `Hello` - 43 edges
4. `ManifestEntry` - 35 edges
5. `CanonicalWriterTest` - 30 edges
6. `RngCaptureTest` - 28 edges
7. `CoWorldPackets` - 27 edges
8. `Single implementation list` - 24 edges
9. `FieldAccessor` - 22 edges
10. `Wire` - 22 edges

## Surprising Connections (you probably didn't know these)
- `Compatibility and cache validity` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Hello validation and cache handoff` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Packet and component responsibilities` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Server package` --references--> `CoWorldServer`  [INFERRED]
  docs/folder-structure.md → CoWorld/src/main/java/gladiatorsarius/coworld/server/CoWorldServer.java
- `Warnings and errors (always shown)` --references--> `CoWorldServer`  [INFERRED]
  docs/loggingmessages.md → CoWorld/src/main/java/gladiatorsarius/coworld/server/CoWorldServer.java

## Import Cycles
- None detected.

## Communities (57 total, 20 thin omitted)

### Community 0 - "PingProber"
Cohesion: 0.14
Nodes (3): PingProber, Echo, Pending

### Community 4 - "HandshakeHandler"
Cohesion: 0.12
Nodes (7): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, SessionManager

### Community 5 - "with"
Cohesion: 0.07
Nodes (38): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+30 more)

### Community 6 - "Decline"
Cohesion: 0.07
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 9 - "Single implementation list"
Cohesion: 0.05
Nodes (39): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+31 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Same-process mod environment, Start conditions, TPS guard

### Community 11 - "Snapshot adapter"
Cohesion: 0.07
Nodes (28): Accessors and mixins, Block entities and pistons, Block entities: canonical data hygiene, Boundary contract, Encoding and restore, Entities and AI, `extra.block_events`, `extra` chunk metadata (+20 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 14 - "Logging"
Cohesion: 0.29
Nodes (6): Levels, Logging, One logger per module, Rules, What goes at debug, What goes at normal

### Community 15 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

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

### Community 23 - "CanonicalWriter"
Cohesion: 0.07
Nodes (9): CanonicalNbt, CanonicalWriter, CompoundFrame, Frame, ListFrame, ExtraCapture, BlockCaptureTest, BlockEventCaptureTest (+1 more)

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 26 - ".rejects"
Cohesion: 0.11
Nodes (5): CacheDeclaration, ManifestEntry, CacheDeclarationTest, ManifestEntryTest, 9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 34 - "AdapterManifestTest"
Cohesion: 0.08
Nodes (8): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, SnapshotAdapter, AdapterManifestTest

### Community 36 - "ClientNetworkBridge.java"
Cohesion: 0.07
Nodes (8): ClientNetworkBridge, CoWorldClientClient, ClientSettings, HelloSender, CoWorldLog, CoWorldDefaults, ProtocolVersion, Notes

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 41 - "RngCaptureTest"
Cohesion: 0.06
Nodes (6): FieldAccessor, RngCapture, State, RngCaptureTest, UnknownRandomSource, ProtocolVersionTest

### Community 43 - "Multi-client arbitration"
Cohesion: 0.33
Nodes (6): Distance and simultaneous claims, Eligible claims, How it interacts with the rest, Multi-client arbitration, The rule, What it's for

### Community 44 - "Player border handover"
Cohesion: 0.33
Nodes (6): Crossing tick, Ownership borders, Player border handover, Preparation, Teleport, What players see

### Community 45 - "Rejoin"
Cohesion: 0.33
Nodes (6): Active area and hashes, Canonical chunk hash, format 1, Compatibility, Purpose, Rejoin, Snapshot adapter schema status

### Community 46 - "ConnectionSendMixin.java"
Cohesion: 0.25
Nodes (3): ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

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
Cohesion: 0.11
Nodes (5): AdapterAccessor, MethodAccessor, Mismatch, AdapterAccessorTest, Fixture

### Community 51 - "CoWorldPackets"
Cohesion: 0.13
Nodes (8): CoWorldPackets, Compatibility and cache validity, Disk allowance, Exchange, Handshake, Ping and deadlines, Purpose, Session state

### Community 54 - "BlockEntityCapture"
Cohesion: 0.14
Nodes (3): BlockEntityCapture, PistonState, BlockEntityCaptureTest

### Community 56 - "CoWorldCommon"
Cohesion: 0.13
Nodes (11): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Server package, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create), Debug (+3 more)

### Community 58 - "CanonicalNbtTest.java"
Cohesion: 0.06
Nodes (9): CanonicalChunkHasher, CanonicalChunkHasherTest, CoWorldLogTest, Capture and restore, Exact encoding, Partition model, `random` compound, Tests (+1 more)

## Knowledge Gaps
- **4 isolated node(s):** `WAITING_FOR_HELLO`, `PROBING`, `ACCEPTED`, `NORMAL_PLAY`
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 336 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **20 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `CacheDeclaration` connect `.rejects` to `HelloTest`, `CoWorldPackets`, `ClientNetworkBridge.java`, `Technical Plan (Architecture)`?**
  _High betweenness centrality (0.106) - this node is a cross-community bridge._
- **Are the 14 inferred relationships involving `CanonicalWriter` (e.g. with `.writesBlockEntryGoldenBytes()` and `.writesBlockEntryWithEmptyProperties()`) actually correct?**
  _`CanonicalWriter` has 14 INFERRED edges - model-reasoned connections that need verification._
- **What connects `WAITING_FOR_HELLO`, `PROBING`, `ACCEPTED` to the rest of the system?**
  _4 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `PingProber` be split into smaller, more focused modules?**
  _Cohesion score 0.14285714285714285 - nodes in this community are weakly interconnected._
- **Why does `Handshake` connect `CoWorldPackets` to `coremodel.md`?**
  _High betweenness centrality (0.100) - this node is a cross-community bridge._
- **Should `.decode` be split into smaller, more focused modules?**
  _Cohesion score 0.10730804810360776 - nodes in this community are weakly interconnected._
- **Why does `CanonicalWriter` connect `CanonicalWriter` to `ScheduledTickCapture.java`, `Decline`, `CanonicalNbtTest`, `BlockEntityCapture`, `ScheduledTickCaptureTest.java`, `org.junit.jupiter.api.Test`?**
  _High betweenness centrality (0.088) - this node is a cross-community bridge._