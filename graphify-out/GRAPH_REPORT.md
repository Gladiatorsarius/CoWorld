# Graph Report - CoWorld  (2026-12-03)

## Corpus Check
- 91 files · ~56,541 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 1406 nodes · 3642 edges · 73 communities (38 shown, 35 thin omitted)
- Extraction: 92% EXTRACTED · 8% INFERRED · 0% AMBIGUOUS · INFERRED: 298 edges (avg confidence: 0.86)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `c9433fc1`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- BlockEntityCapture
- .decode
- coremodel.md
- CoWorldLog
- CoWorldConfig
- with
- Decline
- steps
- .accepts
- Single implementation list
- Client server bootstrap
- Snapshot adapter
- Core model: live chunk simulation offloading
- CoWorldServer
- CoWorldCommon
- org.junit.jupiter.api.Test
- AGENTS.md
- pull_request_template.md
- Syncing order
- Initial sync
- .end
- release
- Border-only connection detection
- CanonicalWriter
- Ownership handover
- BlockEventCapture.java
- .rejects
- PingProber
- CoWorld
- CoWorldPackets
- ConnectionSendMixin.java
- AdapterManifestLoader
- ScheduledTickCapture
- Delta sync
- testing.md
- CoWorldLog
- RngCaptureTest
- CoWorldServer.java
- Multi-client arbitration
- Player border handover
- Rejoin
- HelloTest
- Disconnect
- Server configuration
- Entity handover
- AdapterAccessorTest
- .loadManifest
- ExtraCapture.java
- EntityCapture
- GoalCoverageTest
- Handshake
- Technical Plan (Architecture)
- net.minecraft.nbt.CompoundTag
- FieldAccessor
- ClientNetworkBridge.java
- net.minecraft.nbt.Tag
- CompoundFrame
- ExtraCapture
- .putInt
- ExtraCaptureTest
- SessionManager
- State
- AdapterManifestException

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 97 edges
2. `HelloTest` - 51 edges
3. `Hello` - 43 edges
4. `RngCaptureTest` - 41 edges
5. `ManifestEntry` - 35 edges
6. `CanonicalWriterTest` - 30 edges
7. `FieldAccessor` - 27 edges
8. `CoWorldPackets` - 27 edges
9. `AdapterManifestTest` - 26 edges
10. `GoalCoverageTest` - 24 edges

## Surprising Connections (you probably didn't know these)
- `Exchange` --references--> `CoWorldPackets`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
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

## Communities (73 total, 35 thin omitted)

### Community 0 - "BlockEntityCapture"
Cohesion: 0.16
Nodes (3): BlockEntityCapture, PistonState, BlockEntityCaptureTest

### Community 3 - "CoWorldLog"
Cohesion: 0.14
Nodes (6): ClientNetworkBridge, CoWorldClientClient, ClientSettings, HelloSender, CoWorldLog, Notes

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
Cohesion: 0.05
Nodes (39): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+31 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Same-process mod environment, Start conditions, TPS guard

### Community 11 - "Snapshot adapter"
Cohesion: 0.05
Nodes (36): Goal, CoWorldLogTest, Accessors and mixins, Block entities and pistons, Block entities: canonical data hygiene, Boundary contract, Capture and restore, Encoding and restore (+28 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - "CoWorldServer"
Cohesion: 0.28
Nodes (5): CoWorldServer, Debug, Logging messages, Normal, Warnings and errors (always shown)

### Community 14 - "CoWorldCommon"
Cohesion: 0.10
Nodes (13): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Server package, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create), Levels (+5 more)

### Community 15 - "org.junit.jupiter.api.Test"
Cohesion: 0.05
Nodes (6): CanonicalChunkHasher, AdapterManifestTest, CanonicalChunkHasherTest, CanonicalNbtTest, CanonicalWriterTest, ProtocolVersionTest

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

### Community 26 - ".rejects"
Cohesion: 0.13
Nodes (5): CacheDeclaration, ManifestEntry, CacheDeclarationTest, ManifestEntryTest, 9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)

### Community 27 - "PingProber"
Cohesion: 0.17
Nodes (4): HandshakeHandler, PingProber, Echo, Pending

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 33 - "ConnectionSendMixin.java"
Cohesion: 0.21
Nodes (3): ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 41 - "RngCaptureTest"
Cohesion: 0.06
Nodes (9): RngCapture, Partition, PartitionState, PositionRandom, State, RngCaptureTest, LegacyRandomSource, LegacyRandomSource (+1 more)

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

### Community 50 - "AdapterAccessorTest"
Cohesion: 0.11
Nodes (5): AdapterAccessor, MethodAccessor, Mismatch, AdapterAccessorTest, Fixture

### Community 51 - ".loadManifest"
Cohesion: 0.24
Nodes (4): AdapterManifest, Entry, Field, SnapshotAdapter

### Community 54 - "EntityCapture"
Cohesion: 0.15
Nodes (3): EntityCapture, Overlay, EntityCaptureTest

### Community 56 - "Handshake"
Cohesion: 0.29
Nodes (7): Compatibility and cache validity, Disk allowance, Exchange, Handshake, Ping and deadlines, Purpose, Session state

### Community 59 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 66 - "CompoundFrame"
Cohesion: 0.22
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 71 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

## Knowledge Gaps
- **4 isolated node(s):** `WAITING_FOR_HELLO`, `PROBING`, `ACCEPTED`, `NORMAL_PLAY`
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 348 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **35 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `CacheDeclaration` connect `.rejects` to `CoWorldPackets`, `RngCaptureTest.java`, `CoWorldLog`, `HelloTest`, `Handshake`, `Technical Plan (Architecture)`, `ClientNetworkBridge.java`?**
  _High betweenness centrality (0.118) - this node is a cross-community bridge._
- **Are the 16 inferred relationships involving `CanonicalWriter` (e.g. with `.writesBlockEntryGoldenBytes()` and `.writesBlockEntryWithEmptyProperties()`) actually correct?**
  _`CanonicalWriter` has 16 INFERRED edges - model-reasoned connections that need verification._
- **What connects `WAITING_FOR_HELLO`, `PROBING`, `ACCEPTED` to the rest of the system?**
  _4 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `.decode` be split into smaller, more focused modules?**
  _Cohesion score 0.11839323467230443 - nodes in this community are weakly interconnected._
- **Why does `Handshake` connect `Handshake` to `coremodel.md`?**
  _High betweenness centrality (0.074) - this node is a cross-community bridge._
- **Should `CoWorldLog` be split into smaller, more focused modules?**
  _Cohesion score 0.1422924901185771 - nodes in this community are weakly interconnected._
- **Why does `CoWorldPackets` connect `CoWorldPackets` to `Decline`, `.accepts`, `CoWorldServer.java`, `HelloTest`, `CoWorldCommon`, `EntityCapture.java`, `Handshake`, `.rejects`?**
  _High betweenness centrality (0.057) - this node is a cross-community bridge._