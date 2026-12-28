# Client server bootstrap

For the complete startup and continuous-sync sequence, see [syncing order](syncing-order.md).

## Start conditions

After an accepted [handshake](handshake.md), sync the complete server mods/config/versions/libraries folders, all player files and required world metadata/chunks through [initial sync](sync.md) or [rejoin](rejoin.md). Launch the sub-server process from that synced revision, without giving it chunk ownership yet.

Required chunks must have a verified snapshot plus ordered changes through an identified completed tick/version. A completed download or hash match alone is not enough. Existing owners keep ticking until [handover](handover.md) commits each eligible chunk or whole redstone set.

## Region and data

The requested region is an inclusive square around the player's current chunk, with radius `min(client simulation distance, max_ownership_radius)` in chunks, less the [session-local TPS reduction](configs.md#performance-and-verification), clamped at zero. Evaluate a connected redstone set as one unit: touching the square can make the whole set a candidate, including members outside the square, but does not override an existing owner's claim. If a member is already committed to another sub-server, do not take an unclaimed fragment of that set. Keep the existing whole-set owner; a topology change joining different owners follows required [redstone consolidation](redstone.md#topology-changes-and-moving-machines). Apply the set-size cap and occupied-chunk restrictions before offering a transfer. An unmodded player occupying a chunk blocks routine transfer of that chunk, whether moving or stationary, subject to the four [handover exceptions](handover.md#triggers). The sub-server ticks only its actual committed ownership, not the whole square or every chunk loaded in its cache.

Load world data and the server-sent mods from this connection's isolated server/world cache directory under the game directory. The cache has separate mods/config/runtime/world data and integrity metadata; [sync](sync.md#storage-and-identity) defines its identity and reuse rules. It is not the live real-server path. The player's own client mods remain separate from the sub-server mod set.

The rest of the world can keep streaming in the background. Requiring every distant chunk before startup would delay offloading without making the owned region safer.

## Sub-server process

CoWorld is one mod with server and client sides. The sub-server is a **forked dedicated JVM** that the client launches from the synced execution revision: the client's own `java.home`, the main class and classpath taken from the revision's `versions/` and `libraries/` entries, the per-server/world cache directory as working directory, a heap cap (`subserver_max_heap_mb`), the `coworld.role=subserver` system property and a per-launch link token handed over in a file, never on the command line. Because the child is a real dedicated server, the loader, mixins, registries and mod set are the server's own, including `environment: server` mods: the revision's `mods/` entries are passed as `-Dfabric.addMods` (never written into the revision directory), and its `config/` entries are staged into the child's game directory before launch, with files the revision no longer has removed. Without both, the child would boot vanilla and run fresh defaults instead of the real server's settings.

This replaces the earlier same-process requirement (decided 2026-11-21 as "not a separate process"; changed 2026-12-27). The child is still created by and closes with the client, stays invisible to the player, and never outlives the Minecraft process, but it does not share the client's address space. A same-PID environment is not available: Fabric Loader, Mixin and the vanilla server bootstrap are process-global, and a class loader is not a sandbox for downloaded mods. The child gets its own heap, GC and crash domain, and the reportable sub-server-only failure in [disconnect](disconnect.md) becomes implementable. The process boundary is not a security sandbox: it runs as the same user on the same filesystem.

The client stays the single endpoint on the real server. The child never learns the real server's address: it binds a loopback socket on an ephemeral port, announces the port on its stdout, and the client connects and proves the launch token before any frame is exchanged. After the handshake the link carries the existing `common/protocol` payloads; it is not a second message format and it never carries the play connection. The child accepts no player connection and exits on stdin EOF or when the link closes.

The launch scaffold is written into the cache directory by the client and is never synced: a derived `server.properties` (`server-ip=127.0.0.1`, `server-port=0`, `online-mode=false`, level name from the world identity, and `pause-when-empty-seconds=0` because a child accepts no player and the dedicated server would otherwise stop ticking every level once it has been empty for that long), `eula=true`, the staged `config/` and the token file, which is restricted to the launching user (0600) where the filesystem supports POSIX permissions and otherwise keeps the filesystem's own default. The real server's own `server.properties` must not be copied, because the child's listener settings have to differ from it. `coworld.role` is a reserved system property: only the client that launches a child sets it.

The child's game directory is the cache directory, so `logs/`, `crash-reports/`, `usercache.json` and a generated `world-<worldUuid>` land beside `revisions/`. Until the world staging lane publishes the synced save there, the child generates a fresh world; a generated world is never synced world data and must never be reused as one. The whole-revision rehash and the config copy of one launch run on the sync file worker, not on the client thread.

Any missing artifact, hash mismatch, mod-state veto or heap outside `subserver_max_heap_mb`'s 256..1048576 range refuses the launch; offloading is declined and normal play on the real server continues. The client config keeps its 1024 default for an unusable heap value, so the range check at launch is a second, defensive gate rather than the only one. A complete folder download is not a compatibility proof.

## Lifecycle and networking

The stages are negotiation, sync/revalidation, startup without ownership, handover, active simulation, then hand-back and shutdown. Accepted sessions do not tick until handover completes. In v1, player inputs and simulation results route through the real server, including other players visiting the owned chunks; it stores and relays results without ticking those chunks itself.

On clean disconnect, stop the player's inputs, wait `disconnect_grace_ticks` (20), then hand back ownership. The mod keeps the game open until the server confirms completion, even on a slow connection. See [disconnect](disconnect.md). Each connection uses separate cached server/world data; no sub-server runs after its Minecraft process exits.

## TPS guard

`min_subserver_tps` defaults to 20. Measure completed sub-server ticks per actual elapsed second over each `subserver_tps_window_ticks` window (default 100 real-server ticks). Equality passes; a lower rate fails. Each failed window reduces the effective requested radius by one chunk. At zero, return remaining ownership, using the transfer and occupied-chunk rules rather than silently dropping state. After every reduction, recompute candidates using the same claim clipping, whole-set expansion, size cap, and occupied-chunk checks. Never slice a redstone set at the smaller square boundary: a qualifying set may still extend outside it, while a set no longer requested returns whole when eligible. Until that hand-back commits, its existing owner keeps authority. At zero no set remains requested for offloading.

## Failure

If a sub-server-only crash can be reported while the client connection survives, the real server invalidates its ownership and immediately reclaims from the latest applied state: the child reports on its loopback link, the client forwards the reason to the real server, and the server reclaims that connection's session instead of waiting out the heartbeat timeout ([disconnect](disconnect.md#ungraceful-loss)). If the entire game/connection vanishes, use the 600-tick heartbeat timeout. In-flight unapplied changes can be lost; neither a crash-free client nor uninterrupted play after a whole-process crash is guaranteed. Cache reconciliation always uses the real server's state.

### Who starts the child

The client does, once and only once per session: `ClientSyncBridge` reports the manifest of a revision the server accepted, and `ClientNetworkBridge` hands it to `ClientSubServerLane`, which prepares the plan from that manifest and starts the child through `ClientSubServerHost`. The plan comes from the accepted manifest, so the child runs exactly the revision the client holds. The lane installs the handover link only after the child is up; before that the relay reports that there is no child instead of writing into one that is not there. A launch failure leaves the client playing without a child.
