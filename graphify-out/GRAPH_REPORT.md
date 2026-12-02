# Graph Report - CoWorld  (2026-12-02)

## Corpus Check
- 58 files · ~39,254 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 740 nodes · 1551 edges · 34 communities (25 shown, 9 thin omitted)
- Extraction: 97% EXTRACTED · 3% INFERRED · 0% AMBIGUOUS · INFERRED: 51 edges (avg confidence: 0.88)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `7f791969`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- org.junit.jupiter.api.Test
- HelloTest
- coremodel.md
- PingProber
- ClientNetworkBridge.java
- with
- Decline
- steps
- CoWorldPackets
- Single implementation list
- Snapshot adapter
- Core model: live chunk simulation offloading
- Technical Plan (Architecture)
- CoWorldServer
- CoWorld Handshake
- AGENTS.md
- pull_request_template.md
- Syncing order
- Initial sync
- CoWorldConfig
- release
- Border-only connection detection
- Delta sync
- Ownership handover
- CoWorldCommon.java
- Alternatives Considered
- CoWorld
- CoWorldServer.java
- HandshakeHandler.java
- SessionManager

## God Nodes (most connected - your core abstractions)
1. `HelloTest` - 51 edges
2. `Hello` - 43 edges
3. `ManifestEntry` - 35 edges
4. `CoWorldPackets` - 27 edges
5. `Single implementation list` - 24 edges
6. `Wire` - 22 edges
7. `Decline` - 21 edges
8. `PingProber` - 21 edges
9. `Snapshot adapter` - 21 edges
10. `Accept` - 20 edges

## Surprising Connections (you probably didn't know these)
- `Compatibility and cache validity` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Hello validation and cache handoff` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Packet and component responsibilities` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Server package` --references--> `CoWorldServer`  [INFERRED]
  docs/folder-structure.md → CoWorld/src/main/java/gladiatorsarius/coworld/server/CoWorldServer.java

## Import Cycles
- None detected.

## Communities (34 total, 9 thin omitted)

### Community 0 - "org.junit.jupiter.api.Test"
Cohesion: 0.06
Nodes (7): CacheDeclaration, ManifestEntry, CacheDeclarationTest, Check, CoWorldPacketsValidationTest, ManifestEntryTest, ProtocolVersionTest

### Community 1 - "HelloTest"
Cohesion: 0.08
Nodes (3): Hello, HelloTest, Wire

### Community 2 - "coremodel.md"
Cohesion: 0.05
Nodes (50): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Same-process mod environment, Start conditions, TPS guard, Admission and ownership (+42 more)

### Community 3 - "PingProber"
Cohesion: 0.07
Nodes (12): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber, Echo (+4 more)

### Community 4 - "ClientNetworkBridge.java"
Cohesion: 0.21
Nodes (3): ClientNetworkBridge, ClientSettings, HelloSender

### Community 5 - "with"
Cohesion: 0.07
Nodes (38): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+30 more)

### Community 6 - "Decline"
Cohesion: 0.13
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "CoWorldPackets"
Cohesion: 0.14
Nodes (8): CoWorldPackets, Compatibility and cache validity, Disk allowance, Exchange, Handshake, Ping and deadlines, Purpose, Session state

### Community 9 - "Single implementation list"
Cohesion: 0.09
Nodes (22): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+14 more)

### Community 11 - "Snapshot adapter"
Cohesion: 0.06
Nodes (33): Accessors and mixins, Block entities and pistons, Block entities: canonical data hygiene, Boundary contract, Capture and restore, Encoding and restore, Entities and AI, Exact encoding (+25 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 15 - "CoWorld Handshake"
Cohesion: 0.15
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

### Community 23 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "CoWorldCommon.java"
Cohesion: 0.14
Nodes (8): CoWorldClientClient, CoWorldCommon, Client package, Common package, Folder structure, Notes, Server package, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create)

### Community 26 - "Alternatives Considered"
Cohesion: 0.33
Nodes (6): Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

## Knowledge Gaps
- **4 isolated node(s):** `WAITING_FOR_HELLO`, `PROBING`, `ACCEPTED`, `NORMAL_PLAY`
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 284 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **9 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Handshake` connect `CoWorldPackets` to `coremodel.md`?**
  _High betweenness centrality (0.200) - this node is a cross-community bridge._
- **What connects `WAITING_FOR_HELLO`, `PROBING`, `ACCEPTED` to the rest of the system?**
  _4 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `org.junit.jupiter.api.Test` be split into smaller, more focused modules?**
  _Cohesion score 0.05722701451714707 - nodes in this community are weakly interconnected._
- **Why does `CoWorldPackets` connect `CoWorldPackets` to `org.junit.jupiter.api.Test`, `HelloTest`, `CoWorldServer.java`, `Decline`, `CoWorldPackets.java`, `CoWorldCommon.java`?**
  _High betweenness centrality (0.178) - this node is a cross-community bridge._
- **Should `HelloTest` be split into smaller, more focused modules?**
  _Cohesion score 0.08450704225352113 - nodes in this community are weakly interconnected._
- **Why does `CacheDeclaration` connect `org.junit.jupiter.api.Test` to `HelloTest`, `ClientNetworkBridge.java`, `CoWorldPackets`, `Single implementation list`, `Technical Plan (Architecture)`?**
  _High betweenness centrality (0.145) - this node is a cross-community bridge._
- **Should `coremodel.md` be split into smaller, more focused modules?**
  _Cohesion score 0.051577152600170505 - nodes in this community are weakly interconnected._