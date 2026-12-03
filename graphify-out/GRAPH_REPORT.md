# Graph Report - CoWorld  (2026-12-03)

## Corpus Check
- 89 files · ~50,653 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 1269 nodes · 3137 edges · 71 communities (44 shown, 27 thin omitted)
- Extraction: 92% EXTRACTED · 8% INFERRED · 0% AMBIGUOUS · INFERRED: 262 edges (avg confidence: 0.86)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `56ed12fd`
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
- .accepts
- Single implementation list
- Client server bootstrap
- Snapshot adapter
- Core model: live chunk simulation offloading
- CoWorldServer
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
- CanonicalWriterTest
- org.junit.jupiter.api.Test
- ExtraCapture.java
- CoWorld
- BlockEntityCaptureTest.java
- AdapterManifestTest
- java.util.HexFormat
- .register
- ClientNetworkBridge.java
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
- net.minecraft.nbt.CompoundTag
- ScheduledTickCaptureTest.java
- CoWorldCommon
- `random` compound
- CoWorld Handshake
- CoWorldLog
- CoWorldLog
- Handshake
- Alternatives Considered
- Folder structure
- `extra.block_events`
- Entities and AI
- Root field mapping

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 94 edges
2. `HelloTest` - 51 edges
3. `Hello` - 43 edges
4. `ManifestEntry` - 35 edges
5. `CanonicalWriterTest` - 30 edges
6. `RngCaptureTest` - 28 edges
7. `CoWorldPackets` - 27 edges
8. `FieldAccessor` - 24 edges
9. `Single implementation list` - 24 edges
10. `AdapterManifestTest` - 23 edges

## Surprising Connections (you probably didn't know these)
- `Common package` --references--> `CoWorldCommon`  [INFERRED]
  docs/folder-structure.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java
- `Exchange` --references--> `CoWorldPackets`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Compatibility and cache validity` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Hello validation and cache handoff` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java

## Import Cycles
- None detected.

## Communities (71 total, 27 thin omitted)

### Community 0 - "PingProber"
Cohesion: 0.26
Nodes (3): PingProber, Echo, Pending

### Community 4 - "HandshakeHandler"
Cohesion: 0.12
Nodes (7): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, SessionManager

### Community 5 - "with"
Cohesion: 0.07
Nodes (38): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+30 more)

### Community 6 - "Decline"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 9 - "Single implementation list"
Cohesion: 0.09
Nodes (22): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+14 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Same-process mod environment, Start conditions, TPS guard

### Community 11 - "Snapshot adapter"
Cohesion: 0.12
Nodes (17): Accessors and mixins, Block entities and pistons, `extra` chunk metadata, Fail-closed rules, Identity and versioning, Labels used in this document, Manifest structure, Mapping principles (+9 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - "CoWorldServer"
Cohesion: 0.28
Nodes (5): CoWorldServer, Debug, Logging messages, Normal, Warnings and errors (always shown)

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
Cohesion: 0.05
Nodes (11): BlockEventCapture, CanonicalNbt, CanonicalWriter, CompoundFrame, Frame, ListFrame, ExtraCapture, ScheduledTickCapture (+3 more)

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 26 - "org.junit.jupiter.api.Test"
Cohesion: 0.14
Nodes (4): CacheDeclaration, ManifestEntry, CacheDeclarationTest, ManifestEntryTest

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 34 - "AdapterManifestTest"
Cohesion: 0.08
Nodes (8): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, SnapshotAdapter, AdapterManifestTest

### Community 36 - ".register"
Cohesion: 0.22
Nodes (5): ClientNetworkBridge, CoWorldClientClient, ClientSettings, HelloSender, Notes

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 41 - "RngCaptureTest"
Cohesion: 0.07
Nodes (5): FieldAccessor, RngCapture, State, RngCaptureTest, UnknownRandomSource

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

### Community 54 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.07
Nodes (6): BlockEntityCapture, PistonState, EntityCapture, Overlay, BlockEntityCaptureTest, EntityCaptureTest

### Community 56 - "CoWorldCommon"
Cohesion: 0.20
Nodes (3): CoWorldCommon, Logging plan, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create)

### Community 57 - "`random` compound"
Cohesion: 0.18
Nodes (7): CoWorldLogTest, Capture and restore, Exact encoding, Partition model, `random` compound, Tests, Verified native shape

### Community 59 - "CoWorld Handshake"
Cohesion: 0.15
Nodes (12): Additional Resources, CoWorld Handshake, Detailed Implementation Plan, Future Improvements, Goals, Non-Functional Requirements, Non-Goals, Open Questions (+4 more)

### Community 65 - "Handshake"
Cohesion: 0.29
Nodes (7): Compatibility and cache validity, Disk allowance, Exchange, Handshake, Ping and deadlines, Purpose, Session state

### Community 66 - "Alternatives Considered"
Cohesion: 0.33
Nodes (6): Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered

### Community 67 - "Folder structure"
Cohesion: 0.40
Nodes (4): Client package, Common package, Folder structure, Server package

### Community 68 - "`extra.block_events`"
Cohesion: 0.50
Nodes (4): Boundary contract, Encoding and restore, `extra.block_events`, Verified native shape

### Community 69 - "Entities and AI"
Cohesion: 0.50
Nodes (4): Entities and AI, Goal-class coverage, Persisted vs transient, V1 mob coverage

### Community 70 - "Root field mapping"
Cohesion: 0.67
Nodes (3): Block entities: canonical data hygiene, Root field mapping, Scheduled ticks

## Knowledge Gaps
- **4 isolated node(s):** `WAITING_FOR_HELLO`, `PROBING`, `ACCEPTED`, `NORMAL_PLAY`
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 340 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **27 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `CacheDeclaration` connect `org.junit.jupiter.api.Test` to `Handshake`, `HelloTest`, `.register`, `ClientNetworkBridge.java`, `Single implementation list`, `Technical Plan (Architecture)`, `CoWorldPackets`?**
  _High betweenness centrality (0.109) - this node is a cross-community bridge._
- **Are the 15 inferred relationships involving `CanonicalWriter` (e.g. with `.writesBlockEntryGoldenBytes()` and `.writesBlockEntryWithEmptyProperties()`) actually correct?**
  _`CanonicalWriter` has 15 INFERRED edges - model-reasoned connections that need verification._
- **What connects `WAITING_FOR_HELLO`, `PROBING`, `ACCEPTED` to the rest of the system?**
  _4 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `.decode` be split into smaller, more focused modules?**
  _Cohesion score 0.1111111111111111 - nodes in this community are weakly interconnected._
- **Why does `Handshake` connect `Handshake` to `coremodel.md`?**
  _High betweenness centrality (0.106) - this node is a cross-community bridge._
- **Should `HandshakeHandler` be split into smaller, more focused modules?**
  _Cohesion score 0.12280701754385964 - nodes in this community are weakly interconnected._
- **Why does `CanonicalWriter` connect `CanonicalWriter` to `CanonicalWriterTest`, `CoWorldPackets.java`?**
  _High betweenness centrality (0.087) - this node is a cross-community bridge._