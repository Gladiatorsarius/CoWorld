# Client server bootstrap

For the complete startup and continuous-sync sequence, see [syncing order](syncing-order.md).

## Start conditions

After an accepted [handshake](handshake.md), sync the complete server mods/config/versions/libraries folders, all player files and required world metadata/chunks through [initial sync](sync.md) or [rejoin](rejoin.md). Start a sub-server inside the running Minecraft process, like an integrated singleplayer server, without giving it chunk ownership yet.

Required chunks must have a verified snapshot plus ordered changes through an identified completed tick/version. A completed download or hash match alone is not enough. Existing owners keep ticking until [handover](handover.md) commits each eligible chunk or whole redstone set.

## Region and data

The requested region is an inclusive square around the player's current chunk, with radius `min(client simulation distance, max_ownership_radius)` in chunks, less the [session-local TPS reduction](configs.md#performance-and-verification), clamped at zero. Evaluate a connected redstone set as one unit: touching the square can make the whole set a candidate, including members outside the square, but does not override an existing owner's claim. If a member is already committed to another sub-server, do not take an unclaimed fragment of that set. Keep the existing whole-set owner; a topology change joining different owners follows required [redstone consolidation](redstone.md#topology-changes-and-moving-machines). Apply the set-size cap and occupied-chunk restrictions before offering a transfer. An unmodded player occupying a chunk blocks routine transfer of that chunk, whether moving or stationary, subject to the four [handover exceptions](handover.md#triggers). The sub-server ticks only its actual committed ownership, not the whole square or every chunk loaded in its cache.

Load world data and the server-sent mods from this connection's isolated server/world cache directory under the game directory. The cache has separate mods/config/runtime/world data and integrity metadata; [sync](sync.md#storage-and-identity) defines its identity and reuse rules. It is not the live real-server path. The player's own client mods remain separate from the sub-server mod set.

The rest of the world can keep streaming in the background. Requiring every distant chunk before startup would delay offloading without making the owned region safer.

## Same-process mod environment

CoWorld is one mod with server and client sides. Together they are responsible for creating the sub-server's isolated dedicated-server-compatible environment inside the existing Minecraft process. Merely copying JARs or starting a normal integrated server is not that mechanism: Fabric's physical server-only environment excludes integrated servers, and normal Loader resolution permits one version per mod ID.

Preserve the same-process requirement. Before declaring a mod set supported, CoWorld must provide and validate its loading/isolation mechanism for that exact set, including server entrypoints, mixins, dependencies, registries, exact selected server runtime/libraries and separate configuration paths, without mutating the running player's own client environment. This document assigns that requirement to CoWorld's combined sides; it does not specify an already working alternate loader. Incompatible or unsupported sets decline offloading and keep normal play on the real server. A complete folder download is not a compatibility proof. See [Fabric metadata](https://docs.fabricmc.net/develop/loader/fabric-mod-json) and [Loader constraints](https://docs.fabricmc.net/develop/loader/).

## Bootstrap isolation probe (development only)

The bundled probe loads one known CoWorld class in a new class loader per environment. The class loader only uses the JDK platform loader as its parent; it cannot resolve classes from the player's mod loader through that parent. Preparation reads a step value from each fixture root's `config/bootstrap-probe.step` and passes that value into its probe. The hosted build runs a JUnit witness for two live probes in the same PID with separate class-static state and configuration. The witness also checks that the host thread's context class loader is unchanged after closing the probe, unproved dedicated runtimes decline without using the supplied root, and closed handles cannot read the probe PID or advance state. Closing drops the probe reference; there are no probe threads, hooks or open files to clean up. This does not prove class unloading.

Fabric Loader 0.20.1 explains why this is a separate step from launching a dedicated game. [Knot](https://raw.githubusercontent.com/FabricMC/fabric-loader/cb9523bc29ef775c50b6aef5e43bc56927cd8e67/src/main/java/net/fabricmc/loader/impl/launch/knot/Knot.java) reads the JVM class path, changes the launch thread's context loader and loads/freezes the loader singleton. [FabricLauncherBase](https://raw.githubusercontent.com/FabricMC/fabric-loader/cb9523bc29ef775c50b6aef5e43bc56927cd8e67/src/main/java/net/fabricmc/loader/impl/launch/FabricLauncherBase.java) rejects a second launcher in the same class space; its normal launch path can set a process-wide exception handler or exit the JVM. [Mixin bootstrap](https://raw.githubusercontent.com/FabricMC/fabric-loader/cb9523bc29ef775c50b6aef5e43bc56927cd8e67/src/main/java/net/fabricmc/loader/impl/launch/FabricMixinBootstrap.java) writes JVM properties, and the [dedicated Minecraft hook](https://raw.githubusercontent.com/FabricMC/fabric-loader/cb9523bc29ef775c50b6aef5e43bc56927cd8e67/minecraft/src/main/java/net/fabricmc/loader/impl/game/minecraft/Hooks.java) invokes `main` and `server` entrypoints rather than `main` and `client`. Loading a second copy of a Java class can separate its static fields, but cannot separate process-wide state or sandbox executable mods.

The probe has no game or network caller, does not read cached server artifacts, and cannot start a server, grant ownership or tick a world. No vanilla or modded runtime is supported by it. Before enabling any exact runtime and mod set, show same-PID coexistence with a running client, exact selected runtime/dependencies, dedicated entrypoints and mixins, registries and isolated paths for config/world/player data. Show that no process-wide side effects reach the client and that failure and teardown leave the client running. Separately verify that preparation remains unticked and gameplay only starts on an explicit handover grant. A normal integrated server or a child process is not evidence for this gate.

## Lifecycle and networking

The stages are negotiation, sync/revalidation, startup without ownership, handover, active simulation, then hand-back and shutdown. Accepted sessions do not tick until handover completes. In v1, player inputs and simulation results route through the real server, including other players visiting the owned chunks; it stores and relays results without ticking those chunks itself.

On clean disconnect, stop the player's inputs, wait `disconnect_grace_ticks` (20), then hand back ownership. The mod keeps the game open until the server confirms completion, even on a slow connection. See [disconnect](disconnect.md). Each connection uses separate cached server/world data; no sub-server runs after its Minecraft process exits.

## TPS guard

`min_subserver_tps` defaults to 20. Measure completed sub-server ticks per actual elapsed second over each `subserver_tps_window_ticks` window (default 100 real-server ticks). Equality passes; a lower rate fails. Each failed window reduces the effective requested radius by one chunk. At zero, return remaining ownership, using the transfer and occupied-chunk rules rather than silently dropping state. After every reduction, recompute candidates using the same claim clipping, whole-set expansion, size cap, and occupied-chunk checks. Never slice a redstone set at the smaller square boundary: a qualifying set may still extend outside it, while a set no longer requested returns whole when eligible. Until that hand-back commits, its existing owner keeps authority. At zero no set remains requested for offloading.

## Failure

If a sub-server-only crash can be reported while the client connection survives, the real server invalidates its ownership and immediately reclaims from the latest applied state. If the entire game/connection vanishes, use the 600-tick heartbeat timeout. In-flight unapplied changes can be lost; neither a crash-free client nor uninterrupted play after a whole-process crash is guaranteed. Cache reconciliation always uses the real server's state.
