# Graph Report - CoWorld  (2026-12-03)

## Corpus Check
- 75 files · ~45,419 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 1027 nodes · 2303 edges · 64 communities (41 shown, 23 thin omitted)
- Extraction: 95% EXTRACTED · 5% INFERRED · 0% AMBIGUOUS · INFERRED: 117 edges (avg confidence: 0.87)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `ca9d43b3`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- PingProber
- .decode
- coremodel.md
- ConnectionSendMixin.java
- HandshakeHandler
- with
- Decline
- steps
- CoWorldPackets
- Single implementation list
- Client server bootstrap
- Snapshot adapter
- Core model: live chunk simulation offloading
- CoWorldServer
- State
- CoWorld Handshake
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
- CanonicalNbtTest.java
- CoWorld
- AdapterManifestLoader.java
- AdapterManifestLoader
- CoWorldCommon
- CoWorldLog
- CoWorldConfig.java
- Delta sync
- testing.md
- ClientNetworkBridge.java
- .receiveHello
- CoWorldLog
- Multi-client arbitration
- Player border handover
- Rejoin
- Technical Plan (Architecture)
- Disconnect
- Server configuration
- Entity handover
- AdapterAccessorTest
- CoWorldLog
- Alternatives Considered
- Folder structure
- HelloTest
- ManifestEntry
- HelloTest.java
- SnapshotAdapter
- CoWorldLogTest.java
- `random` compound
- Logging
- AdapterManifestException

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 56 edges
2. `HelloTest` - 51 edges
3. `Hello` - 43 edges
4. `ManifestEntry` - 35 edges
5. `CanonicalWriterTest` - 30 edges
6. `CoWorldPackets` - 27 edges
7. `Single implementation list` - 24 edges
8. `Wire` - 22 edges
9. `Snapshot adapter` - 22 edges
10. `Decline` - 21 edges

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

## Communities (64 total, 23 thin omitted)

### Community 0 - "PingProber"
Cohesion: 0.26
Nodes (3): PingProber, Echo, Pending

### Community 3 - "ConnectionSendMixin.java"
Cohesion: 0.25
Nodes (3): ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 5 - "with"
Cohesion: 0.07
Nodes (38): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+30 more)

### Community 6 - "Decline"
Cohesion: 0.07
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "CoWorldPackets"
Cohesion: 0.07
Nodes (9): CoWorldPackets, CoWorldPacketsValidationTest, Compatibility and cache validity, Disk allowance, Exchange, Handshake, Ping and deadlines, Purpose (+1 more)

### Community 9 - "Single implementation list"
Cohesion: 0.10
Nodes (21): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+13 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Same-process mod environment, Start conditions, TPS guard

### Community 11 - "Snapshot adapter"
Cohesion: 0.07
Nodes (28): Accessors and mixins, Block entities and pistons, Block entities: canonical data hygiene, Boundary contract, Encoding and restore, Entities and AI, `extra.block_events`, `extra` chunk metadata (+20 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - "CoWorldServer"
Cohesion: 0.28
Nodes (5): CoWorldServer, Debug, Logging messages, Normal, Warnings and errors (always shown)

### Community 14 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 15 - "CoWorld Handshake"
Cohesion: 0.17
Nodes (12): Additional Resources, CoWorld Handshake, Detailed Implementation Plan, Future Improvements, Goals, Non-Functional Requirements, Non-Goals, Open Questions (+4 more)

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
Cohesion: 0.08
Nodes (5): CanonicalNbt, CanonicalWriter, CompoundFrame, Frame, ListFrame

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "org.junit.jupiter.api.Test"
Cohesion: 0.08
Nodes (3): AdapterManifestTest, CanonicalNbtTest, CanonicalWriterTest

### Community 26 - ".rejects"
Cohesion: 0.17
Nodes (3): CacheDeclaration, CacheDeclarationTest, 9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 35 - "CoWorldCommon"
Cohesion: 0.24
Nodes (4): CoWorldCommon, Logging plan, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create), One logger per module

### Community 36 - "CoWorldLog"
Cohesion: 0.16
Nodes (4): ClientNetworkBridge, CoWorldClientClient, CoWorldLog, Notes

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 40 - "ClientNetworkBridge.java"
Cohesion: 0.23
Nodes (3): ClientSettings, HelloSender, ProtocolVersion

### Community 43 - "Multi-client arbitration"
Cohesion: 0.33
Nodes (6): Distance and simultaneous claims, Eligible claims, How it interacts with the rest, Multi-client arbitration, The rule, What it's for

### Community 44 - "Player border handover"
Cohesion: 0.33
Nodes (6): Crossing tick, Ownership borders, Player border handover, Preparation, Teleport, What players see

### Community 45 - "Rejoin"
Cohesion: 0.33
Nodes (6): Active area and hashes, Canonical chunk hash, format 1, Compatibility, Purpose, Rejoin, Snapshot adapter schema status

### Community 46 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 47 - "Disconnect"
Cohesion: 0.40
Nodes (5): Cache reconciliation, Clean shutdown, Disconnect, Mid-transfer ownership, Ungraceful loss

### Community 48 - "Server configuration"
Cohesion: 0.50
Nodes (4): Admission and ownership, Performance and verification, Server configuration, Transfer and liveness

### Community 49 - "Entity handover"
Cohesion: 0.50
Nodes (4): Entity handover, Ownership and trigger, Related entities and block references, Tick ordering and state

### Community 50 - "AdapterAccessorTest"
Cohesion: 0.09
Nodes (6): AdapterAccessor, FieldAccessor, MethodAccessor, Mismatch, AdapterAccessorTest, Fixture

### Community 52 - "Alternatives Considered"
Cohesion: 0.33
Nodes (6): Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered

### Community 53 - "Folder structure"
Cohesion: 0.40
Nodes (4): Client package, Common package, Folder structure, Server package

### Community 57 - "SnapshotAdapter"
Cohesion: 0.27
Nodes (4): AdapterManifest, Entry, Field, SnapshotAdapter

### Community 59 - "`random` compound"
Cohesion: 0.33
Nodes (6): Capture and restore, Exact encoding, Partition model, `random` compound, Tests, Verified native shape

### Community 60 - "Logging"
Cohesion: 0.33
Nodes (5): Levels, Logging, Rules, What goes at debug, What goes at normal

## Knowledge Gaps
- **4 isolated node(s):** `WAITING_FOR_HELLO`, `PROBING`, `ACCEPTED`, `NORMAL_PLAY`
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 310 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **23 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Handshake` connect `CoWorldPackets` to `coremodel.md`?**
  _High betweenness centrality (0.127) - this node is a cross-community bridge._
- **What connects `WAITING_FOR_HELLO`, `PROBING`, `ACCEPTED` to the rest of the system?**
  _4 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `.decode` be split into smaller, more focused modules?**
  _Cohesion score 0.12427409988385599 - nodes in this community are weakly interconnected._
- **Why does `CacheDeclaration` connect `.rejects` to `ClientNetworkBridge.java`, `CoWorldPackets`, `Technical Plan (Architecture)`, `HelloTest`, `ManifestEntry`, `HelloTest.java`, `.writeCache`?**
  _High betweenness centrality (0.114) - this node is a cross-community bridge._
- **Should `with` be split into smaller, more focused modules?**
  _Cohesion score 0.06755260243632337 - nodes in this community are weakly interconnected._
- **Why does `CoWorldPackets` connect `CoWorldPackets` to `CoWorldServer.java`, `CoWorldCommon`, `Decline`, `HelloTest`, `ManifestEntry`, `.rejects`, `.writeCache`?**
  _High betweenness centrality (0.095) - this node is a cross-community bridge._
- **Should `Decline` be split into smaller, more focused modules?**
  _Cohesion score 0.06802721088435375 - nodes in this community are weakly interconnected._