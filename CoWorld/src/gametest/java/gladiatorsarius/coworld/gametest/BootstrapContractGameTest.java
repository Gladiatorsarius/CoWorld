package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.client.cache.CacheDirectoryManager;
import gladiatorsarius.coworld.client.subserver.SubServerRuntime;
import gladiatorsarius.coworld.client.subserver.SubServerTransport;
import gladiatorsarius.coworld.common.config.CoWorldDefaults;
import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import gladiatorsarius.coworld.common.protocol.HandoverPackets.OwnerRef;
import gladiatorsarius.coworld.common.protocol.SnapshotPackets.Snapshot;
import gladiatorsarius.coworld.common.protocol.SnapshotRelay;
import gladiatorsarius.coworld.common.protocol.SubServerLink;
import gladiatorsarius.coworld.common.protocol.SyncPackets.RuntimeArtifact;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest;
import gladiatorsarius.coworld.common.sync.CachePublisher;
import gladiatorsarius.coworld.common.sync.ChunkCatchUpSession;
import gladiatorsarius.coworld.common.sync.ExecutionRoot;
import gladiatorsarius.coworld.common.sync.SyncFailure;
import gladiatorsarius.coworld.common.sync.SyncIdentity;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter;
import gladiatorsarius.coworld.gametest.support.TickProbe;
import gladiatorsarius.coworld.server.arbitration.SessionTpsWindows;
import gladiatorsarius.coworld.server.arbitration.TpsGuard;
import gladiatorsarius.coworld.server.handshake.SessionManager;
import gladiatorsarius.coworld.server.ownership.LiveClaimFacts;
import gladiatorsarius.coworld.server.subserver.SubServerChunkRandoms;
import gladiatorsarius.coworld.server.subserver.SubServerOwnership;
import gladiatorsarius.coworld.server.subserver.SubServerSnapshotInstall;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.LegacyRandomSource;

import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.security.MessageDigest;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The launch contract of {@code docs/client-server-bootstrap.md} on a real running server: the plan a client builds
 * for its child, the scaffold it writes beside it, the refusals that keep a launch fail-closed, the cache the child
 * runs out of, and the link it is reached on.
 *
 * <p>Everything here drives the production classes - {@link SubServerRuntime#prepare}, {@link CachePublisher},
 * {@link CacheDirectoryManager} and {@link SubServerLink} - against a real filesystem and real loopback sockets on
 * this server. The one thing a game test cannot do is start the child JVM itself: that needs a second Minecraft
 * process, so the process boundary is the only seam a test stands in for, and the plan and the link either side of
 * it are the real ones. The two joints behind that boundary are here as well: the snapshot a client frames for its
 * child installs at the child's own tail, and the level an offer installs is the one the child's scaffold boots.
 */
public final class BootstrapContractGameTest {
	private static final UUID SESSION = UUID.fromString("00000000-0000-4000-8000-000000000031");
	private static final UUID SERVER = UUID.fromString("00000000-0000-4000-8000-000000000032");
	private static final UUID WORLD = UUID.fromString("00000000-0000-4000-8000-000000000033");
	private static final UUID OTHER_WORLD = UUID.fromString("00000000-0000-4000-8000-000000000034");
	private static final int HEAP_MB = 1024;
	private static final long GENERATION = 3;

	/**
	 * The child is the revision's own dedicated server: the running client's java, the revision's versions and
	 * libraries as its classpath, the revision's mods as {@code -Dfabric.addMods}, the cache as its working directory.
	 */
	@GameTest
	public void theChildRunsTheRevisionsOwnServer(GameTestHelper helper) {
		try {
			Path cache = Files.createTempDirectory("coworld-bootstrap-plan");
			SyncManifest manifest = publish(cache);
			SubServerRuntime.Plan plan = new SubServerRuntime().prepare(cache, manifest, HEAP_MB, () -> false);
			try {
				Path java = Path.of(System.getProperty("java.home"), "bin", "java");
				helper.assertTrue(Path.of(plan.command().getFirst()).equals(java),
					"the child runs the client's own java, not a found one: " + plan.command().getFirst());
				helper.assertTrue(plan.command().contains("-Xmx" + HEAP_MB + "m"),
					"the plan carries the configured heap cap: " + plan.command());
				helper.assertTrue(plan.command().contains("-Dcoworld.role=subserver"),
					"the child learns its role from the plan: " + plan.command());
				helper.assertTrue(argumentValue(plan, "-D" + SubServerRuntime.ADD_MODS_PROPERTY + "=")
						.contains(plan.revisionDirectory().resolve("mods/coworld.jar").toString()),
					"the revision's mods are passed as fabric.addMods, so the loader loads the server's own set");
				List<String> classpath = classpathOf(plan);
				helper.assertTrue(classpath.contains(
						plan.revisionDirectory().resolve("versions/26.3.json").toString()),
					"the classpath comes from the revision's versions entries: " + classpath);
				helper.assertTrue(classpath.contains(
						plan.revisionDirectory().resolve("libraries/loader.jar").toString()),
					"the classpath comes from the revision's libraries entries: " + classpath);
				helper.assertTrue(classpath.contains(
						plan.revisionDirectory().resolve("runtime/server.jar").toString()),
					"the classpath ends on the revision's own runtime artifact: " + classpath);
				helper.assertTrue(classpath.stream().noneMatch(entry -> entry.contains("/mods/")
						|| entry.contains("/config/")),
					"no mod or config file is on the classpath: " + classpath);
				helper.assertTrue(plan.workingDirectory().equals(cache),
					"the child runs in the per-server/world cache directory, not the game directory");
				helper.assertTrue(plan.command().get(plan.command().size() - 2)
						.equals(SubServerRuntime.MAIN_CLASS) && plan.command().getLast().equals("nogui"),
					"the child starts the dedicated server main class: " + plan.command());
				String command = String.join(" ", plan.command());
				helper.assertTrue(!command.contains(SubServerLink.tokenToText(plan.token())),
					"the launch token is never on the command line");
				helper.succeed();
			} finally {
				plan.retention().close();
			}
		} catch (Exception failure) {
			helper.fail("the launch plan was refused or wrong: " + failure);
		}
	}

	/**
	 * The launch scaffold is derived per launch and never the real server's own settings: a child that inherited them
	 * would bind the real server's address and stop ticking its level once it has been empty for a minute.
	 */
	@GameTest
	public void theScaffoldIsDerivedPerLaunchAndNeverTheRealServers(GameTestHelper helper) {
		try {
			Path cache = Files.createTempDirectory("coworld-bootstrap-scaffold");
			SyncManifest manifest = publish(cache);
			SubServerRuntime.Plan plan = new SubServerRuntime().prepare(cache, manifest, HEAP_MB, () -> false);
			try {
				String properties = Files.readString(cache.resolve(SubServerRuntime.SERVER_PROPERTIES));
				helper.assertTrue(properties.contains("server-ip=127.0.0.1"),
					"the child binds loopback, never the real server's address: " + properties);
				helper.assertTrue(properties.contains("server-port=0"),
					"the child takes an ephemeral port, so two children never collide: " + properties);
				helper.assertTrue(properties.contains("online-mode=false"),
					"the child accepts no player, so it needs no authentication of its own: " + properties);
				helper.assertTrue(properties.contains("level-name=" + SubServerRuntime.LEVEL_PREFIX
						+ manifest.worldUuid()), "the child's level is the world it offloads: " + properties);
				helper.assertTrue(properties.contains("pause-when-empty-seconds=0"),
					"a child has no player, and the vanilla rule would stop ticking its level for good: " + properties);
				helper.assertTrue(Files.readString(cache.resolve(SubServerRuntime.EULA)).contains("eula=true"),
					"the child can boot without a human accepting the EULA again");
				helper.assertTrue(Files.readString(cache.resolve(SubServerRuntime.CONFIG)
						.resolve("coworld-server.properties")).equals("log_level=normal"),
					"the revision's config is staged into the child's game directory");
				helper.assertTrue(SubServerRuntime.levelDirectory(cache, manifest.worldUuid()).getParent()
						.equals(cache), "the child's world lives in the cache beside revisions/, not inside one");
				helper.succeed();
			} finally {
				plan.retention().close();
			}
		} catch (Exception failure) {
			helper.fail("the launch scaffold was missing or wrong: " + failure);
		}
	}

	/** The token reaches the child through a file only its owner can read, and the file is written before launch. */
	@GameTest
	public void theLinkTokenIsHandedOverInAnOwnerOnlyFile(GameTestHelper helper) {
		try {
			Path cache = Files.createTempDirectory("coworld-bootstrap-token");
			SyncManifest manifest = publish(cache);
			SubServerRuntime.Plan plan = new SubServerRuntime().prepare(cache, manifest, HEAP_MB, () -> false);
			try {
				helper.assertTrue(plan.tokenFile().equals(cache.resolve(SubServerRuntime.TOKEN_FILE)),
					"the token file sits in the child's working directory: " + plan.tokenFile());
				byte[] written = SubServerLink.tokenFromText(Files.readString(plan.tokenFile()));
				helper.assertTrue(java.util.Arrays.equals(written, plan.token()),
					"the file carries exactly the launch's token, which is how the child proves the link");
				helper.assertTrue(plan.command().contains("-D" + SubServerLink.TOKEN_FILE_PROPERTY + "=" + plan.tokenFile()),
					"the plan tells the child which file holds the token it has to prove: " + plan.command());
				Set<PosixFilePermission> permissions = Files.getPosixFilePermissions(plan.tokenFile());
				helper.assertTrue(permissions.equals(Set.of(PosixFilePermission.OWNER_READ,
						PosixFilePermission.OWNER_WRITE)),
					"another user on the machine cannot read the token: " + permissions);
				helper.succeed();
			} finally {
				plan.retention().close();
			}
		} catch (Exception failure) {
			helper.fail("the link token was not handed over safely: " + failure);
		}
	}

	/** A revision whose bytes no longer match its manifest refuses the launch instead of running unknown code. */
	@GameTest
	public void aRevisionThatDoesNotVerifyRefusesTheLaunch(GameTestHelper helper) {
		try {
			Path cache = Files.createTempDirectory("coworld-bootstrap-tampered");
			SyncManifest manifest = publish(cache);
			Path mod = new CachePublisher(cache).revisionPath(manifest.revisionId()).resolve("mods/coworld.jar");
			Files.writeString(mod, "tampered");
			expectRefusal(helper, cache, manifest, HEAP_MB, () -> false, "a tampered revision must not launch");
			helper.succeed();
		} catch (Exception failure) {
			helper.fail("a tampered revision did not refuse the launch: " + failure);
		}
	}

	/** A revision missing the artifact the child runs from refuses the launch instead of starting without it. */
	@GameTest
	public void aMissingRevisionArtifactRefusesTheLaunch(GameTestHelper helper) {
		try {
			Path cache = Files.createTempDirectory("coworld-bootstrap-missing");
			SyncManifest manifest = publish(cache);
			Path runtime = new CachePublisher(cache).revisionPath(manifest.revisionId()).resolve("runtime/server.jar");
			Files.delete(runtime);
			expectRefusal(helper, cache, manifest, HEAP_MB, () -> false,
				"a revision whose runtime artifact is gone must not launch");
			helper.succeed();
		} catch (Exception failure) {
			helper.fail("a missing runtime artifact did not refuse the launch: " + failure);
		}
	}

	/** A heap the child cannot be given refuses the launch; the range is the one the config documents. */
	@GameTest
	public void aHeapOutsideTheSupportedRangeRefusesTheLaunch(GameTestHelper helper) {
		try {
			Path cache = Files.createTempDirectory("coworld-bootstrap-heap");
			SyncManifest manifest = publish(cache);
			expectRefusal(helper, cache, manifest, CoWorldDefaults.SUBSERVER_MIN_HEAP_MB - 1, () -> false,
				"a heap below the minimum must not launch");
			expectRefusal(helper, cache, manifest, CoWorldDefaults.SUBSERVER_MAX_HEAP_MB + 1, () -> false,
				"a heap above the maximum must not launch");
			helper.succeed();
		} catch (Exception failure) {
			helper.fail("an unusable heap did not refuse the launch: " + failure);
		}
	}

	/** The server's mod-state decision refuses the launch; a missing decision never permits it either. */
	@GameTest
	public void aModStateVetoRefusesTheLaunch(GameTestHelper helper) {
		try {
			Path cache = Files.createTempDirectory("coworld-bootstrap-veto");
			SyncManifest manifest = publish(cache);
			expectRefusal(helper, cache, manifest, HEAP_MB, () -> true, "a vetoed mod set must not launch");
			helper.succeed();
		} catch (Exception failure) {
			helper.fail("a mod-state veto did not refuse the launch: " + failure);
		}
	}

	/** One cache per server and world, with the synced revision and the child's own world kept apart. */
	@GameTest
	public void theCacheIsOnePerServerAndWorld(GameTestHelper helper) {
		try {
			Path gameDirectory = Files.createTempDirectory("coworld-bootstrap-cache");
			CacheDirectoryManager caches = new CacheDirectoryManager(CacheDirectoryManager.rootFor(gameDirectory));
			SyncIdentity first = new SyncIdentity(SERVER, WORLD);
			SyncIdentity second = new SyncIdentity(SERVER, OTHER_WORLD);
			Path firstCache = caches.ensureDirectory(first);
			Path secondCache = caches.ensureDirectory(second);
			helper.assertTrue(!firstCache.equals(secondCache),
				"two worlds of one server never share a cache directory: " + firstCache + " and " + secondCache);
			helper.assertTrue(firstCache.startsWith(caches.root()) && secondCache.startsWith(caches.root()),
				"every cache lives under the game directory's cache root: " + caches.root());
			SyncManifest manifest = publish(firstCache);
			Path revision = new CachePublisher(firstCache).revisionPath(manifest.revisionId());
			helper.assertTrue(Files.isRegularFile(revision.resolve("mods/coworld.jar")),
				"the revision's mods are its own copy under the cache");
			helper.assertTrue(Files.isRegularFile(revision.resolve("config/coworld-server.properties")),
				"the revision's config is its own copy under the cache");
			helper.assertTrue(Files.isRegularFile(revision.resolve("versions/26.3.json")),
				"the revision's versions are its own copy under the cache");
			helper.assertTrue(Files.isRegularFile(revision.resolve("runtime/server.jar")),
				"the revision's runtime is its own copy under the cache");
			Path childWorld = SubServerRuntime.levelDirectory(firstCache, manifest.worldUuid());
			helper.assertTrue(!childWorld.startsWith(revision) && childWorld.startsWith(firstCache),
				"the child's world is never written into the verified revision: " + childWorld);
			helper.succeed();
		} catch (Exception failure) {
			helper.fail("the cache layout was wrong: " + failure);
		}
	}

	/**
	 * A chunk arrives as a snapshot the child is authorized for at that generation; a snapshot for a chunk it was
	 * never given is refused, and no snapshot grants it the chunk. Ownership only ever comes from a handover commit.
	 */
	@GameTest
	public void aSnapshotForAChunkTheChildWasNotGivenIsRefused(GameTestHelper helper) {
		try {
			ServerLevel level = helper.getLevel();
			BlockPos position = helper.absolutePos(new BlockPos(0, 1, 0));
			ChunkPos chunk = new ChunkPos(position.getX() >> 4, position.getZ() >> 4);
			SubServerOwnership ownership = unowned();
			Snapshot snapshot = new Snapshot(new UUID(0L, 0xAA), level.dimension().identifier(),
				chunk.x(), chunk.z(), level.getGameTime(), 1, 3, new byte[]{0});
			SubServerSnapshotInstall.Result result = SubServerSnapshotInstall.install(level,
				SubServerSnapshotInstall.ownership(ownership), snapshot,
				new gladiatorsarius.coworld.common.sync.ChunkCatchUpSession(new UUID(0L, 0xAB)),
				new gladiatorsarius.coworld.common.hash.CanonicalReader.Limits(1024, 4, 16), List.of(),
				new SubServerChunkRandoms());
			helper.assertTrue(result.outcome() == SubServerSnapshotInstall.Outcome.REFUSED_NOT_OWNED,
				"a snapshot for a chunk this child was never given is refused, not installed: " + result.outcome());
			helper.assertTrue(ownership.units().isEmpty(),
				"installing never makes the child the owner of the chunk: " + ownership.units());
			helper.succeed();
		} catch (Exception failure) {
			helper.fail("a snapshot for an unowned chunk was not refused: " + failure);
		}
	}

	/** The link accepts the launch's own token, so the client that started the child is the one it talks to. */
	@GameTest
	public void theLinkAcceptsTheLaunchToken(GameTestHelper helper) {
		try (ServerSocket listener = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
			byte[] token = SubServerLink.randomToken(new java.security.SecureRandom());
			AtomicReference<String> problem = new AtomicReference<>();
			Thread child = new Thread(() -> serveOne(listener, token, problem), "coworld-gametest-link");
			child.setDaemon(true);
			child.start();
			SubServerTransport link = SubServerTransport.connect(listener.getLocalPort(), token, 5000);
			try {
				helper.assertTrue(link != null, "the link with the launch's own token was accepted");
			} finally {
				link.close();
			}
			child.join(5000);
			helper.assertTrue(!child.isAlive(), "the child side of the link ended when the client closed it");
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			helper.assertTrue(SubServerLink.parseAnnouncement(SubServerLink.announcement(listener.getLocalPort()))
					== listener.getLocalPort(),
				"the port the child announces on its stdout is the port the client connects to");
			helper.succeed();
		} catch (Exception failure) {
			helper.fail("the link refused the launch's own token: " + failure);
		}
	}

	/** Another token is refused: a local process that did not launch this child cannot take the link. */
	@GameTest
	public void theLinkRefusesAnotherToken(GameTestHelper helper) {
		try (ServerSocket listener = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
			byte[] token = SubServerLink.randomToken(new java.security.SecureRandom());
			byte[] other = SubServerLink.randomToken(new java.security.SecureRandom());
			AtomicReference<String> problem = new AtomicReference<>();
			Thread child = new Thread(() -> serveOne(listener, token, problem), "coworld-gametest-link");
			child.setDaemon(true);
			child.start();
			int reason = -1;
			try {
				SubServerTransport.connect(listener.getLocalPort(), other, 5000).close();
			} catch (SubServerLink.LinkException refused) {
				reason = refused.reason();
			}
			child.join(5000);
			helper.assertTrue(!child.isAlive(), "the child side of the link ended after refusing the hello");
			helper.assertTrue(reason == SubServerLink.REFUSE_TOKEN,
				"a link with another token is refused for its token, not accepted: " + reason);
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			helper.succeed();
		} catch (Exception failure) {
			helper.fail("the link did not refuse another token: " + failure);
		}
	}

	/**
	 * The child boots the world the offer installed, not a generated one: the level directory an install writes has to be
	 * the directory the child's own scaffold names. A dedicated server reads {@code level-name} from its
	 * {@code server.properties} and generates a fresh world when that directory holds nothing, and a generated world is
	 * never synced data, so a name that disagrees with the install silently throws the offered world away.
	 */
	@GameTest
	public void theChildBootsTheLevelTheOfferedWorldWasInstalledInto(GameTestHelper helper) {
		try {
			Path cache = Files.createTempDirectory("coworld-bootstrap-level");
			SyncManifest manifest = publish(cache);
			SubServerRuntime.Plan plan = new SubServerRuntime().prepare(cache, manifest, HEAP_MB, () -> false);
			try {
				Path level = SubServerRuntime.levelDirectory(plan.workingDirectory(), manifest.worldUuid());
				String properties = Files.readString(cache.resolve(SubServerRuntime.SERVER_PROPERTIES));
				helper.assertTrue(level.getParent().equals(plan.workingDirectory()),
					"the child's level lives in its own working directory, not inside the revision: " + level);
				helper.assertTrue(properties.contains("level-name=" + level.getFileName()),
					"the child boots the directory an installed world is written into: " + properties);
				helper.succeed();
			} finally {
				plan.retention().close();
			}
		} catch (Exception failure) {
			helper.fail("the child's level directory and its own scaffold disagree: " + failure);
		}
	}

	/**
	 * The snapshot link: the frame a client builds for its child travels the real loopback link, and the child's own side
	 * reads it, decodes it and installs it into the level for the unit it was committed. A child that cannot take the
	 * snapshots it is sent has nothing to simulate, so this is the link a handover would otherwise stall on.
	 *
	 * <p>Both sides are the production ones: {@link SubServerTransport} connects with the launch's token,
	 * {@link SubServerLink} serves that handshake and reads the frames, {@link SnapshotRelay} frames and reassembles them,
	 * and {@link SubServerSnapshotInstall} installs the result at the level's own tail.
	 */
	@GameTest
	public void aSnapshotFramedForTheLinkInstallsInTheChildsLevel(GameTestHelper helper) {
		var position = helper.absolutePos(new BlockPos(0, 1, 0));
		var chunk = new ChunkPos(position.getX() >> 4, position.getZ() >> 4);
		var sent = new AtomicReference<Snapshot>();
		var received = new AtomicReference<Snapshot>();
		var installed = new AtomicReference<SubServerSnapshotInstall.Result>();
		var problem = new AtomicReference<String>();
		var ready = new CountDownLatch(1);
		var frames = new AtomicReference<List<byte[]>>();
		var clientLink = new AtomicReference<SubServerTransport>();
		ServerSocket listener;
		Socket child;
		try {
			listener = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
			byte[] token = SubServerLink.randomToken(new java.security.SecureRandom());
			Thread client = new Thread(() -> sendFrames(listener.getLocalPort(), token, ready, frames, clientLink, problem),
				"coworld-gametest-snapshot-client");
			client.setDaemon(true);
			client.start();
			// The child's own side of the link: it accepts, serves the token handshake, and then reads frames.
			child = listener.accept();
			child.setSoTimeout(5000);
			SubServerLink.serveHandshake(child.getInputStream(), child.getOutputStream(), token);
		} catch (Exception failure) {
			helper.fail("the child side of the snapshot link never came up: " + failure);
			return;
		}
		var assembler = new SnapshotRelay.Assembler(60_000_000_000L, System::nanoTime);
		var probe = TickProbe.open(server -> {
			ServerLevel level = helper.getLevel();
			if (!resident(level, chunk)) {
				problem.set("the chunk is not resident at the tail: " + chunk);
				return true;
			}
			var snapshot = snapshot(level, chunk, capture(level, chunk));
			sent.set(snapshot);
			try {
				frames.set(SnapshotRelay.frames(snapshot, 1));
			} catch (RuntimeException unframable) {
				problem.set("the snapshot could not be framed for the link: " + unframable.getMessage());
				return true;
			}
			ready.countDown();
			try {
				Snapshot arrived = readSnapshot(child, assembler, problem);
				if (arrived != null) {
					received.set(arrived);
					installed.set(SubServerSnapshotInstall.install(level,
						SubServerSnapshotInstall.ownership(owning(chunk)), arrived,
						new ChunkCatchUpSession(UUID.randomUUID()), CanonicalReader.SNAPSHOT_LIMITS, List.of(),
						new SubServerChunkRandoms()));
				}
			} catch (Exception failure) {
				problem.set("the snapshot did not travel the link: " + failure);
			} finally {
				// The link is this step's: the check that waits for it runs after the test method returned.
				closeQuietly(child);
				closeQuietly(listener);
				var client = clientLink.get();
				if (client != null) {
					client.close();
				}
			}
			return true;
		});
		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			var snapshot = sent.get();
			var arrived = received.get();
			helper.assertTrue(snapshot != null && arrived != null, "the snapshot never travelled the link");
			helper.assertTrue(snapshot.sessionId().equals(arrived.sessionId())
					&& snapshot.dimension().equals(arrived.dimension())
					&& snapshot.x() == arrived.x() && snapshot.z() == arrived.z()
					&& snapshot.completedTick() == arrived.completedTick()
					&& snapshot.version() == arrived.version()
					&& snapshot.generation() == arrived.generation()
					&& java.util.Arrays.equals(snapshot.canonical(), arrived.canonical()),
				"the child decoded another snapshot than the one the client framed for it");
			var result = installed.get();
			helper.assertTrue(result != null, "the child never installed the snapshot it received");
			helper.assertTrue(result.installed(), "the child refused the snapshot: " + result.outcome());
			helper.assertTrue(chunk.equals(result.anchor().position()), "the install landed in another chunk");
			helper.assertTrue(result.anchor().completedTick() == snapshot.completedTick(),
				"the install continues from another completed tick than the one the snapshot names");
		});
	}

	/**
	 * The reach a session's claim candidates get is its own accepted radius, capped by the redstone claim reach and
	 * shrunk by every chunk of TPS reduction it has earned, clamped at zero.
	 */
	@GameTest
	public void theClaimReachIsTheSessionsRadiusLessItsReduction(GameTestHelper helper) {
		SessionManager sessions = new SessionManager(4);
		UUID session = sessions.acceptSession(10, 8);
		LiveClaimFacts.ClaimRadius capped = LiveClaimFacts.effective(sessions, 6);
		helper.assertTrue(capped.radiusOf(session) == 6,
			"the reach is capped by the redstone claim reach, got " + capped.radiusOf(session));
		LiveClaimFacts.ClaimRadius reach = LiveClaimFacts.effective(sessions, 8);
		helper.assertTrue(reach.radiusOf(session) == 8,
			"without a cap the reach is the session's own accepted radius, got " + reach.radiusOf(session));
		sessions.session(session).applyReduction(2);
		helper.assertTrue(reach.radiusOf(session) == 6,
			"a TPS reduction really shrinks what the session may claim next, got " + reach.radiusOf(session));
		sessions.session(session).applyReduction(99);
		helper.assertTrue(reach.radiusOf(session) == 0,
			"the reach clamps at zero instead of going negative, got " + reach.radiusOf(session));
		helper.succeed();
	}

	/**
	 * The simulation-distance trigger of handover.md: a client's accepted update recomputes the session's radius, and
	 * that recomputed radius is the reach the claim path samples, so the same member stops being requested once the
	 * client reports a smaller distance. No other input changes: the ledger, the unit and the player stay where they
	 * were, which is what makes this the trigger and not a coincidence of a second signal.
	 */
	@GameTest
	public void anAcceptedSimulationDistanceUpdateChangesWhatTheSessionMayClaim(GameTestHelper helper) {
		Identifier dimension = helper.getLevel().dimension().identifier();
		var position = helper.absolutePos(new BlockPos(0, 100, 0));
		var member = new TransferUnit(dimension,
			Set.of(new ChunkPos(position.getX() >> 4, position.getZ() >> 4)));
		var fiveChunksAway = new ClaimArbiter.Position(dimension, position.getX() + 5 * 16, position.getZ());
		SessionManager sessions = new SessionManager(4);
		UUID session = sessions.acceptSession(8, 8);
		LiveClaimFacts.ClaimRadius reach = LiveClaimFacts.effective(sessions, 8);
		helper.assertTrue(ClaimArbiter.requests(member, fiveChunksAway, reach.radiusOf(session)),
			"a member 5 chunks away must be requested at the radius the session was accepted with");

		helper.assertTrue(sessions.applySimulationDistance(session, 3, 1, 8)
				== SessionManager.UpdateResult.ACCEPTED,
			"the client's smaller simulation distance must be accepted");
		helper.assertTrue(reach.radiusOf(session) == 3,
			"the accepted update must recompute the radius, got " + reach.radiusOf(session));
		helper.assertFalse(ClaimArbiter.requests(member, fiveChunksAway, reach.radiusOf(session)),
			"the same member must stop being requested once the session's radius drops to 3");

		helper.assertTrue(sessions.applySimulationDistance(session, 8, 1, 8)
				== SessionManager.UpdateResult.STALE_SEQUENCE,
			"a replayed update must be refused as stale");
		helper.assertTrue(reach.radiusOf(session) == 3,
			"a refused update must leave the radius exactly as it was, got " + reach.radiusOf(session));
		helper.succeed();
	}

	/**
	 * One window of completed sub-server ticks: a window below {@code min_subserver_tps} costs the session a chunk of
	 * radius, and a window that meets it never gives one back.
	 */
	@GameTest
	public void aFailedWindowShrinksTheSessionsRadius(GameTestHelper helper) {
		SessionManager sessions = new SessionManager(4);
		UUID session = sessions.acceptSession(10, 8);
		SessionTpsWindows windows = new SessionTpsWindows(new TpsGuard(CoWorldDefaults.MIN_SUBSERVER_TPS,
			CoWorldDefaults.SUBSERVER_TPS_WINDOW_TICKS));
		Set<UUID> live = Set.of(session);
		helper.assertTrue(windows.tick(0, 0L, live, id -> 0L).isEmpty(),
			"the first tick a session is seen on opens its window instead of measuring it");
		List<SessionTpsWindows.Window> failed = windows.tick(CoWorldDefaults.SUBSERVER_TPS_WINDOW_TICKS,
			5_000_000_000L, live, id -> 50L);
		helper.assertTrue(failed.size() == 1 && failed.getFirst().reduced(),
			"a window that completed ten sub-server ticks per second fails the twenty minimum: " + failed);
		sessions.session(session).applyReduction(failed.getFirst().reduction());
		helper.assertTrue(sessions.session(session).requestedRadius() == 7,
			"the failed window costs the session one chunk of radius, got "
				+ sessions.session(session).requestedRadius());
		List<SessionTpsWindows.Window> passed = windows.tick(2 * CoWorldDefaults.SUBSERVER_TPS_WINDOW_TICKS,
			10_000_000_000L, live, id -> 250L);
		helper.assertTrue(passed.size() == 1 && !passed.getFirst().reduced(),
			"a window that met the minimum adds no reduction: " + passed);
		helper.assertTrue(sessions.session(session).requestedRadius() == 7,
			"a passing window never gives radius back, got " + sessions.session(session).requestedRadius());
		helper.succeed();
	}

	/** The client side of one snapshot link: connect with the launch's token, send what the test framed, hold it open. */
	private static void sendFrames(int port, byte[] token, CountDownLatch ready, AtomicReference<List<byte[]>> frames,
								   AtomicReference<SubServerTransport> link, AtomicReference<String> problem) {
		try {
			SubServerTransport connected = SubServerTransport.connect(port, token, 5000);
			link.set(connected);
			if (!ready.await(30, java.util.concurrent.TimeUnit.SECONDS)) {
				problem.set("the test never framed a snapshot to send");
				return;
			}
			for (byte[] frame : frames.get()) {
				connected.send(frame);
			}
		} catch (Exception failure) {
			problem.set("the client side of the link ended: " + failure);
		}
	}

	/** The child's own read of one snapshot: a whole frame, or the parts of a set it reassembles. */
	private static Snapshot readSnapshot(Socket child, SnapshotRelay.Assembler assembler,
									 AtomicReference<String> problem) throws Exception {
		for (int frame = 0; frame < SnapshotRelay.MAX_PARTS + 1; frame++) {
			byte[] wire = SubServerLink.readFrame(child.getInputStream());
			if (wire == null) {
				problem.set("the child's side of the link closed instead of carrying the snapshot");
				return null;
			}
			if (SnapshotRelay.isSnapshotFrame(wire)) {
				return SnapshotRelay.payload(wire);
			}
			if (!SnapshotRelay.isPartFrame(wire)) {
				problem.set("the link carried a frame that is not a snapshot: tag " + wire[0]);
				return null;
			}
			var result = assembler.accept(SnapshotRelay.partPayload(wire));
			switch (result.outcome()) {
				case COMPLETE -> {
					return result.snapshot();
				}
				case REFUSED -> {
					problem.set("the child refused a snapshot part: " + result.reason());
					return null;
				}
				case PART -> {
				}
			}
		}
		problem.set("the snapshot never completed: " + assembler.assemblyCount() + " sets in flight");
		return null;
	}

	/** The install only runs on a resident chunk, so the test says so rather than failing with an opaque outcome. */
	private static boolean resident(ServerLevel level, ChunkPos position) {
		level.getChunk(position.x(), position.z());
		return level.getChunkSource().getChunkNow(position.x(), position.z()) != null;
	}

	private static byte[] capture(ServerLevel level, ChunkPos position) {
		var partitions = new RngCapture.Partitions();
		var random = new LegacyRandomSource(42);
		partitions.install(position, new RngCapture.PartitionState(RngCapture.capture(random).orElseThrow(), 0));
		LevelChunk chunk = level.getChunk(position.x(), position.z());
		return ChunkSnapshotCapture.captureAtTickTail(level, chunk, level.getGameTime(), List.of(), partitions);
	}

	private static Snapshot snapshot(ServerLevel level, ChunkPos position, byte[] bytes) {
		return new Snapshot(new UUID(0L, 0xAD), level.dimension().identifier(), position.x(), position.z(),
			level.getGameTime(), 1, GENERATION, bytes);
	}

	/** The chunk as a committed unit of this child, at the generation the snapshot names. */
	private static SubServerOwnership owning(ChunkPos position) {
		var session = new UUID(0L, 0xAA);
		var ownership = new SubServerOwnership(new SubServerOwnership.Tickets() {
			@Override
			public void retain(TransferUnit unit) {
			}

			@Override
			public void release(TransferUnit unit) {
			}
		});
		ownership.session(session);
		var unit = new TransferUnit(Identifier.withDefaultNamespace("overworld"), Set.of(position));
		ownership.stopped(1, unit);
		ownership.committed(1, new OwnerRef(session), GENERATION);
		return ownership;
	}

	private static void closeQuietly(java.io.Closeable closeable) {
		try {
			closeable.close();
		} catch (Exception ignored) {
			// A test that has already failed leaves the sockets it held to the process.
		}
	}

	/** The child side of one link: serve the handshake, then hold the socket open until the client closes it. */
	private static void serveOne(ServerSocket listener, byte[] token, AtomicReference<String> problem) {
		try (Socket accepted = listener.accept()) {
			SubServerLink.serveHandshake(accepted.getInputStream(), accepted.getOutputStream(), token);
			try {
				while (accepted.getInputStream().read() >= 0) {
					// The link carries frames the client writes; holding it open is what a running child does.
				}
			} catch (java.io.IOException closed) {
				// A client that closes right after the handshake can end the link as a reset rather than an EOF, and
				// both are this client closing the link, which is the normal end of a child's link.
			}
		} catch (SubServerLink.LinkException refused) {
			// The child side refused this hello, which is the answer the client reads on its own side.
		} catch (Exception failure) {
			problem.set("the child side of the link ended: " + failure);
		}
	}

	private static void expectRefusal(GameTestHelper helper, Path cache, SyncManifest manifest, int heapMb,
									  java.util.function.BooleanSupplier veto, String message) throws Exception {
		try {
			SubServerRuntime.Plan plan = new SubServerRuntime().prepare(cache, manifest, heapMb, veto);
			plan.retention().close();
			helper.fail(message + " (it built a plan instead)");
		} catch (SyncFailure refused) {
			helper.assertTrue(refused.getMessage() != null && !refused.getMessage().isBlank(),
				message + ": a refusal names its reason");
		}
	}

	private static SubServerOwnership unowned() {
		SubServerOwnership ownership = new SubServerOwnership(new SubServerOwnership.Tickets() {
			@Override
			public void retain(gladiatorsarius.coworld.common.types.TransferUnit unit) {
			}

			@Override
			public void release(gladiatorsarius.coworld.common.types.TransferUnit unit) {
			}
		});
		ownership.session(new UUID(0L, 0xAA));
		return ownership;
	}

	private static String argumentValue(SubServerRuntime.Plan plan, String prefix) {
		for (String argument : plan.command()) {
			if (argument.startsWith(prefix)) {
				return argument.substring(prefix.length());
			}
		}
		throw new IllegalArgumentException("missing argument " + prefix);
	}

	private static List<String> classpathOf(SubServerRuntime.Plan plan) {
		int separator = plan.command().indexOf("-cp");
		return List.of(plan.command().get(separator + 1).split(java.io.File.pathSeparator));
	}

	/** Publishes one real revision into this cache: mods, config, versions, libraries and a runtime artifact. */
	private static SyncManifest publish(Path cache) throws Exception {
		List<ManifestEntry> entries = List.of(
			entry(ExecutionRoot.MODS, "coworld.jar", "mod"),
			entry(ExecutionRoot.CONFIG, "coworld-server.properties", "log_level=normal"),
			entry(ExecutionRoot.VERSIONS, "26.3.json", "version"),
			entry(ExecutionRoot.LIBRARIES, "loader.jar", "loader"));
		RuntimeArtifact artifact = artifact("server.jar", "server");
		SyncManifest manifest = new SyncManifest(SESSION, SERVER, WORLD, "0.95.0", "26.3", 1, 1,
			"coworld-v1", 1, artifact, entries);
		CachePublisher publisher = new CachePublisher(cache);
		publisher.beginRevision(manifest.revisionId());
		for (ManifestEntry entry : entries) {
			Path path = publisher.entryPath(manifest.revisionId(), entry);
			Files.createDirectories(path.getParent());
			Files.writeString(path, contentOf(entry.rootKind(), entry.path()));
		}
		Path artifactPath = publisher.artifactPath(manifest.revisionId(), artifact);
		Files.createDirectories(artifactPath.getParent());
		Files.writeString(artifactPath, "server");
		publisher.publish(manifest.revisionId(), entries, artifact);
		return manifest;
	}

	private static String contentOf(int rootKind, String path) {
		if (rootKind == ExecutionRoot.VERSIONS) {
			return "version";
		}
		if (rootKind == ExecutionRoot.LIBRARIES) {
			return "loader";
		}
		if (rootKind == ExecutionRoot.MODS) {
			return "mod";
		}
		return path.equals("coworld-server.properties") ? "log_level=normal" : "log_level=debug";
	}

	private static ManifestEntry entry(int rootKind, String path, String content) {
		byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
		return new ManifestEntry(rootKind, path, bytes.length, sha256(bytes));
	}

	private static RuntimeArtifact artifact(String name, String content) {
		byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
		return new RuntimeArtifact(name, bytes.length, sha256(bytes));
	}

	private static byte[] sha256(byte[] bytes) {
		try {
			return MessageDigest.getInstance("SHA-256").digest(bytes);
		} catch (Exception exception) {
			throw new IllegalStateException(exception);
		}
	}
}
