package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.CoWorldCommon;
import gladiatorsarius.coworld.common.config.CoWorldDefaults;
import gladiatorsarius.coworld.common.hash.CanonicalChunkHasher;
import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;
import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.ExtraCapture;
import gladiatorsarius.coworld.common.hash.SnapshotAdapter;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets;
import gladiatorsarius.coworld.common.protocol.ProtocolVersion;
import gladiatorsarius.coworld.common.protocol.RejoinPackets;
import gladiatorsarius.coworld.common.sync.IdentityStore;
import gladiatorsarius.coworld.common.sync.SyncIdentity;
import gladiatorsarius.coworld.gametest.support.HeldChunk;
import gladiatorsarius.coworld.gametest.support.TickProbe;
import gladiatorsarius.coworld.server.rejoin.ActiveCacheArea;
import gladiatorsarius.coworld.server.rejoin.CacheCompatibilityValidator;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.rejoin.RejoinHashExchange;
import gladiatorsarius.coworld.server.sync.ChunkSnapshotSender;
import gladiatorsarius.coworld.server.sync.ServerChunkCaptures;
import gladiatorsarius.coworld.server.sync.ServerChunkRandoms;
import gladiatorsarius.coworld.server.sync.ServerChunkSeeds;
import gladiatorsarius.coworld.server.sync.ServerSyncCoordinator;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * docs/rejoin.md on a live server: the canonical hash of a real chunk, the hash exchange's answer for the capture the
 * server is about to send, and the cache declaration a rejoin is accepted or refused on.
 *
 * <p>Every case runs on a running dedicated server with the mod loaded, so the parts a unit test cannot reach are real:
 * the capture reads a loaded chunk at a completed tick, the seed for its random partition comes from the server's own
 * provider rather than a fixed value, the schema identity is the adapter manifest the game actually loaded, and the
 * cache identity is the server's own record on disk.
 */
public final class RejoinGameTest {
	private static final CanonicalReader.Limits LIMITS = CanonicalReader.SNAPSHOT_LIMITS;
	private static final Identifier OVERWORLD = Identifier.parse("minecraft:overworld");

	/** The chunk the test structure stands in, captured at the end of a tick the way the server captures it. */
	private static ChunkHashComparer.ChunkKey structureChunk(GameTestHelper helper) {
		var position = helper.absolutePos(new BlockPos(0, 1, 0));
		var level = helper.getLevel();
		return new ChunkHashComparer.ChunkKey(level.dimension().identifier(),
			new ChunkPos(position.getX() >> 4, position.getZ() >> 4));
	}

	private static ServerChunkCaptures captures(GameTestHelper helper, ServerChunkRandoms randoms) {
		var level = helper.getLevel();
		return new ServerChunkCaptures(dimension -> level, (at, position) -> List.of(), randoms, LIMITS);
	}

	/**
	 * The server's own capture of a loaded chunk, or null while it declines one. A capture is declined while the level
	 * is between ticks, while the chunk is not resident, and while the column's light publication is busy, and the
	 * production sender asks again on a later tick rather than failing, so the fixture does the same: the step returns
	 * false and asks again, and only a real exception fails the test.
	 */
	private static byte[] capture(GameTestHelper helper, ServerChunkCaptures captures,
			ChunkHashComparer.ChunkKey chunk) {
		var level = helper.getLevel();
		return captures.capture(chunk, new ChunkSnapshotSender.Boundary(level.getGameTime(), 1L, 0L))
			.bytes().orElse(null);
	}

	/**
	 * The server's own seed draw, then the canonical hash of the chunk it captured: the digest the server compares a
	 * declared one against. A fixed seed here would hide the range the production provider has to stay inside.
	 */
	@GameTest
	public void theServersOwnSeedDrawHashesALiveChunk(GameTestHelper helper) {
		var result = new AtomicReference<String>();
		var probe = TickProbe.open(server -> {
			if (result.get() != null) return true;
			try {
				var chunk = structureChunk(helper);
				var captures = captures(helper, new ServerChunkRandoms(
					new ServerChunkSeeds(RandomSource.create())));
				byte[] canonical = capture(helper, captures, chunk);
				if (canonical == null) return false;
				byte[] digest = CanonicalChunkHasher.hash(canonical);
				String hex = CanonicalChunkHasher.hex(digest);
				var root = SnapshotAdapter.decodeRoot(canonical, LIMITS, chunk.dimension(), chunk.position());
				boolean envelope = Integer.valueOf(ChunkSnapshotCapture.HASH_FORMAT).equals(root.getInt("hash_format").orElseThrow())
					&& chunk.dimension().toString().equals(root.getString("dimension").orElseThrow())
					&& chunk.position().x() == root.getInt("chunk_x").orElseThrow()
					&& chunk.position().z() == root.getInt("chunk_z").orElseThrow();
				result.set(digest.length + "/" + hex.length() + "/" + hex.matches("[0-9a-f]{64}") + "/" + envelope);
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
			return true;
		});

		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue("32/64/true/true".equals(result.get()),
				"the server did not hash its own capture as format 1: " + result.get());
		});
	}

	/**
	 * The digest follows the chunk's content. The same partition state and the same chunk are captured twice, so the
	 * only difference between the two captures is the block placed between them.
	 */
	@GameTest
	public void theDigestFollowsTheChunksContent(GameTestHelper helper) {
		var randoms = new ServerChunkRandoms(ignored -> seed(9L));
		var first = new AtomicReference<byte[]>();
		var ticks = new AtomicInteger();
		var changedAt = new AtomicInteger();
		var result = new AtomicReference<String>();
		var probe = TickProbe.open(server -> {
			if (result.get() != null) return true;
			try {
				var chunk = structureChunk(helper);
				int tick = ticks.incrementAndGet();
				if (first.get() == null) {
					// A declined capture is asked for again on the next tick, and the block is only placed once the first
					// digest is of the chunk as it was.
					byte[] before = capture(helper, captures(helper, randoms), chunk);
					if (before == null) return false;
					first.set(CanonicalChunkHasher.hash(before));
					changedAt.set(tick + 1);
				} else if (tick == changedAt.get()) {
					helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(0, 1, 0)),
						Blocks.ANDESITE.defaultBlockState());
				} else if (tick >= changedAt.get() + 6) {
					// The placed block's light has to settle before the second capture reads the tail the server would send,
					// and a capture declined while it does is asked for again.
					byte[] after = capture(helper, captures(helper, randoms), chunk);
					if (after == null) return false;
					byte[] second = CanonicalChunkHasher.hash(after);
					result.set(java.util.Arrays.equals(first.get(), second) ? "same" : "changed");
				}
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
			return result.get() != null;
		});
		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue("changed".equals(result.get()),
				"a changed chunk kept its digest: " + result.get());
		});
	}

	/**
	 * The counter a canonical carries is the level's own, so it is not content of the chunk and the format-1 digest of
	 * an unchanged chunk follows it: the level's counter is raised here the way an install restores it, and nothing
	 * about the chunk changes. That is what made a declared chunk's digest differ from the server's on every rejoin
	 * (run 52950796741), and the comparison digest holds the counter out so the two can agree.
	 *
	 * <p>A capture of a quiet chunk does not move that counter by itself - two captures six ticks apart once read the
	 * same value - so the raise is what makes the difference a test can hold: it is the same value an install writes
	 * back into the level, taken from the chunk's own `extra`. It is a floor, not an exact value: the level's own
	 * sub-tick work carries the counter further in the ticks that follow, which is why the check is that it moved up.
	 *
	 * <p>The chunk it captures is {@link HeldChunk}'s, not the test structure's. The gametest plots are laid out a few
	 * blocks apart, so every chunk inside the grid holds parts of up to four plots and a neighbouring fixture's writes,
	 * entities and light land in it: this case asserted that nothing but the counter changed between two captures while
	 * another plot was moving a mob through its chunk, and it failed on main for exactly that (push run 52984636999,
	 * `changed/moved/raised/0->11 on tick 22`, and the same shape on other heads). A held chunk is forty-eight chunks
	 * outside the grid, loaded and never simulated, so the counter this case raises by hand is the only thing in it that
	 * can move.
	 */
	@GameTest(maxTicks = VERDICT_TICKS)
	public void theComparisonDigestHoldsWhileTheLevelCounterMoves(GameTestHelper helper) {
		var held = HeldChunk.inert(helper);
		var randoms = new ServerChunkRandoms(ignored -> seed(9L));
		var before = new AtomicReference<byte[]>();
		var beforeComparison = new AtomicReference<byte[]>();
		var beforeCounter = new AtomicReference<Long>();
		var ticks = new AtomicInteger();
		var raisedAt = new AtomicInteger();
		var result = new AtomicReference<String>();
		var probe = TickProbe.open(VERDICT_TICKS, server -> {
			if (result.get() != null) return true;
			try {
				var ready = held.at(helper.getLevel());
				if (ready.problem() != null) {
					result.set("failed: " + ready.problem());
					return true;
				}
				if (ready.chunk() == null) return false;
				var chunk = new ChunkHashComparer.ChunkKey(helper.getLevel().dimension().identifier(),
					ready.chunk().getPos());
				int tick = ticks.incrementAndGet();
				if (before.get() == null) {
					byte[] captured = capture(helper, captures(helper, randoms), chunk);
					if (captured == null) return false;
					long counter = levelCounter(captured, chunk);
					if (counter == Long.MIN_VALUE) {
						result.set("failed: the capture carries no level counter");
						return true;
					}
					before.set(CanonicalChunkHasher.hash(captured));
					beforeComparison.set(CanonicalChunkHasher.comparison(captured));
					beforeCounter.set(counter);
					var extra = new net.minecraft.nbt.CompoundTag();
					extra.put("sub_tick_count", net.minecraft.nbt.LongTag.valueOf(counter + COUNTER_RAISE));
					ExtraCapture.restoreSubTickCount(helper.getLevel(), List.of(extra));
					raisedAt.set(tick + 3);
				} else if (tick >= raisedAt.get()) {
					byte[] captured = capture(helper, captures(helper, randoms), chunk);
					if (captured == null) return false;
					long counter = levelCounter(captured, chunk);
					result.set((java.util.Arrays.equals(before.get(), CanonicalChunkHasher.hash(captured))
						? "same" : "changed") + "/"
						+ (java.util.Arrays.equals(beforeComparison.get(), CanonicalChunkHasher.comparison(captured))
							? "stable" : "moved") + "/"
						+ (counter > beforeCounter.get() ? "raised" : "unmoved") + "/"
						+ beforeCounter.get() + "->" + counter);
				}
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
			return result.get() != null;
		});

		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue(result.get() != null && result.get().startsWith("changed/stable/raised/"),
				"one unchanged chunk did not follow the level counter with its format-1 digest while its comparison "
					+ "digest held: " + result.get());
		});
	}

	/**
	 * How long this case may take. A held chunk has to generate and load before it can be captured, which the default
	 * twenty ticks does not allow.
	 */
	private static final int VERDICT_TICKS = 200;

	/** How far the test raises the level's own sub-tick counter: one chunk's counter, moved on by hand. */
	private static final long COUNTER_RAISE = 5L;

	/** The level-global counter one capture carries, read back from the canonical's own `extra` compound. */
	private static long levelCounter(byte[] canonical, ChunkHashComparer.ChunkKey chunk) {
		var root = SnapshotAdapter.decodeRoot(canonical, LIMITS, chunk.dimension(), chunk.position());
		var extra = root.getCompound("extra").orElseThrow();
		return extra.get("sub_tick_count") instanceof net.minecraft.nbt.LongTag tag ? tag.value() : Long.MIN_VALUE;
	}

	/**
	 * "A matching hash confirms that snapshot/version without resending its payload": the client declared the digest of
	 * exactly the capture the server holds, so the answer is reuse and the entry is consumed.
	 */
	@GameTest
	public void aDeclaredDigestOfTheServersOwnCaptureIsReused(GameTestHelper helper) {
		var result = new AtomicReference<String>();
		var probe = TickProbe.open(server -> {
			if (result.get() != null) return true;
			try {
				var chunk = structureChunk(helper);
				var captures = captures(helper, new ServerChunkRandoms(
					new ServerChunkSeeds(RandomSource.create())));
				byte[] captured = capture(helper, captures, chunk);
				if (captured == null) return false;
				byte[] digest = CanonicalChunkHasher.hash(captured);
				UUID session = UUID.randomUUID();
				var exchange = new RejoinHashExchange();
				long tick = helper.getLevel().getGameTime();
				exchange.join(session, tick);
				int kept = exchange.accept(session, new RejoinPackets.ChunkHashes(session, chunk.dimension(),
					List.of(new RejoinPackets.Entry(chunk.position().x(), chunk.position().z(), digest))), tick);
				var decision = exchange.settle(session, chunk.dimension(), chunk.position(), digest, true);
				result.set(kept + "/" + decision.orElse(null) + "/" + exchange.pending(session));
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
			return true;
		});

		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue("1/REUSE/0".equals(result.get()),
				"a matching declared digest was not reused: " + result.get());
		});
	}

	/** A declared digest that is not the server's own makes the server send that same capture in full. */
	@GameTest
	public void aDeclaredDigestThatDiffersTakesTheFullChunk(GameTestHelper helper) {
		var result = new AtomicReference<String>();
		var probe = TickProbe.open(server -> {
			if (result.get() != null) return true;
			try {
				var chunk = structureChunk(helper);
				var captures = captures(helper, new ServerChunkRandoms(
					new ServerChunkSeeds(RandomSource.create())));
				byte[] captured = capture(helper, captures, chunk);
				if (captured == null) return false;
				byte[] digest = CanonicalChunkHasher.hash(captured);
				byte[] other = digest.clone();
				other[0] ^= 0x01;
				UUID session = UUID.randomUUID();
				var exchange = new RejoinHashExchange();
				long tick = helper.getLevel().getGameTime();
				exchange.join(session, tick);
				exchange.accept(session, new RejoinPackets.ChunkHashes(session, chunk.dimension(),
					List.of(new RejoinPackets.Entry(chunk.position().x(), chunk.position().z(), other))), tick);
				result.set(String.valueOf(
					exchange.settle(session, chunk.dimension(), chunk.position(), digest, true).orElse(null)));
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
			return true;
		});

		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue("REPLACEMENT".equals(result.get()),
				"a differing declared digest was not replaced: " + result.get());
		});
	}

	/**
	 * A chunk a sub-server owns is never confirmed from this server's copy, because the owner holds the authoritative
	 * completed state: a matching digest still means the full chunk is sent.
	 */
	@GameTest
	public void aChunkASubServerOwnsIsNeverReused(GameTestHelper helper) {
		var result = new AtomicReference<String>();
		var probe = TickProbe.open(server -> {
			if (result.get() != null) return true;
			try {
				var chunk = structureChunk(helper);
				var captures = captures(helper, new ServerChunkRandoms(
					new ServerChunkSeeds(RandomSource.create())));
				byte[] captured = capture(helper, captures, chunk);
				if (captured == null) return false;
				byte[] digest = CanonicalChunkHasher.hash(captured);
				UUID session = UUID.randomUUID();
				var exchange = new RejoinHashExchange();
				long tick = helper.getLevel().getGameTime();
				exchange.join(session, tick);
				exchange.accept(session, new RejoinPackets.ChunkHashes(session, chunk.dimension(),
					List.of(new RejoinPackets.Entry(chunk.position().x(), chunk.position().z(), digest))), tick);
				result.set(String.valueOf(
					exchange.settle(session, chunk.dimension(), chunk.position(), digest, false).orElse(null)));
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
			return true;
		});

		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue("REPLACEMENT".equals(result.get()),
				"a chunk another side owns was confirmed from this server's copy: " + result.get());
		});
	}

	/** A declaration that arrives after the join's window belongs to nothing and is refused whole. */
	@GameTest
	public void aDeclarationAfterTheWindowIsIgnored(GameTestHelper helper) {
		var result = new AtomicReference<String>();
		var probe = TickProbe.open(server -> {
			if (result.get() != null) return true;
			try {
				var chunk = structureChunk(helper);
				UUID session = UUID.randomUUID();
				var exchange = new RejoinHashExchange();
				long tick = helper.getLevel().getGameTime();
				exchange.join(session, tick);
				byte[] digest = new byte[RejoinPackets.HASH_BYTES];
				int kept = exchange.accept(session, new RejoinPackets.ChunkHashes(session, chunk.dimension(),
						List.of(new RejoinPackets.Entry(chunk.position().x(), chunk.position().z(), digest))),
					tick + RejoinHashExchange.DECLARATION_WINDOW_TICKS + 1);
				result.set(String.valueOf(kept));
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
			return true;
		});

		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue("0".equals(result.get()),
				"a late declaration was kept: " + result.get());
		});
	}

	/**
	 * The cache identity a rejoin is accepted on is this server's own: the record it wrote for itself, its release
	 * versions, and the schema identity of the adapter manifest the game loaded. docs/rejoin.md requires all of them,
	 * and a matching declaration is the only one that may reuse a cache.
	 */
	@GameTest
	public void aCacheDeclaredForThisServerAndSchemaIsReusable(GameTestHelper helper) {
		var server = helper.getLevel().getServer();
		var identity = identity(server);
		var adapter = SnapshotAdapter.load().orElseThrow(() -> new IllegalStateException("no adapter manifest"));
		var release = CoWorldCommon.releaseVersion();
		String minecraft = minecraftVersion();
		var declared = new CoWorldPackets.CacheDeclaration(identity.serverId(), identity.worldId(), release,
			minecraft, ProtocolVersion.V1_SCHEMA_VERSION, ProtocolVersion.V1_SCHEMA_VERSION,
			adapter.schemaId(), adapter.schemaVersion(), List.of());
		var expected = new CacheCompatibilityValidator.Expectation(identity, release, minecraft,
			ProtocolVersion.V1_SCHEMA_VERSION, ProtocolVersion.V1_SCHEMA_VERSION,
			adapter.schemaId(), adapter.schemaVersion());

		helper.assertTrue(adapter.schemaId().equals(ProtocolVersion.V1_SCHEMA_ID)
				&& adapter.schemaVersion() == ProtocolVersion.V1_SCHEMA_VERSION,
			"the adapter the game loaded is not the schema the server announces");
		helper.assertTrue(CacheCompatibilityValidator.decide(declared, expected, List.of()).reusable(),
			"a cache this server and schema wrote was not reusable: "
				+ CacheCompatibilityValidator.decide(declared, expected, List.of()).reason());
		helper.succeed();
	}

	/**
	 * A cache whose execution manifest is not this server's freshly built one is not reusable, even when its identity,
	 * versions and schema all match: the hashes are the files the client would run.
	 */
	@GameTest
	public void aCacheWithAnotherManifestIsNotReusable(GameTestHelper helper) {
		var server = helper.getLevel().getServer();
		var identity = identity(server);
		var adapter = SnapshotAdapter.load().orElseThrow(() -> new IllegalStateException("no adapter manifest"));
		var release = CoWorldCommon.releaseVersion();
		String minecraft = minecraftVersion();
		var serverEntry = new CoWorldPackets.ManifestEntry(1, "mods/coworld.jar", 1024L, new byte[32]);
		var declaredEntry = new CoWorldPackets.ManifestEntry(1, "mods/coworld.jar", 1024L,
			digest(0x01));
		var declared = new CoWorldPackets.CacheDeclaration(identity.serverId(), identity.worldId(), release,
			minecraft, ProtocolVersion.V1_SCHEMA_VERSION, ProtocolVersion.V1_SCHEMA_VERSION,
			adapter.schemaId(), adapter.schemaVersion(), List.of(declaredEntry));
		var expected = new CacheCompatibilityValidator.Expectation(identity, release, minecraft,
			ProtocolVersion.V1_SCHEMA_VERSION, ProtocolVersion.V1_SCHEMA_VERSION,
			adapter.schemaId(), adapter.schemaVersion());

		helper.assertTrue(CacheCompatibilityValidator.decide(declared, expected, List.of(serverEntry)).reason()
				== CacheCompatibilityValidator.Reason.OTHER_CONTENT,
			"a cache with another execution manifest was reusable");
		helper.succeed();
	}

	/** Another world's cache is not this world's: the same installation, a different world identity. */
	@GameTest
	public void aCacheFromAnotherWorldIsNotReusable(GameTestHelper helper) {
		var server = helper.getLevel().getServer();
		var identity = identity(server);
		var adapter = SnapshotAdapter.load().orElseThrow(() -> new IllegalStateException("no adapter manifest"));
		var release = CoWorldCommon.releaseVersion();
		String minecraft = minecraftVersion();
		var declared = new CoWorldPackets.CacheDeclaration(identity.serverId(), UUID.randomUUID(), release,
			minecraft, ProtocolVersion.V1_SCHEMA_VERSION, ProtocolVersion.V1_SCHEMA_VERSION,
			adapter.schemaId(), adapter.schemaVersion(), List.of());
		var expected = new CacheCompatibilityValidator.Expectation(identity, release, minecraft,
			ProtocolVersion.V1_SCHEMA_VERSION, ProtocolVersion.V1_SCHEMA_VERSION,
			adapter.schemaId(), adapter.schemaVersion());

		helper.assertTrue(CacheCompatibilityValidator.decide(declared, expected, List.of()).reason()
				== CacheCompatibilityValidator.Reason.OTHER_WORLD,
			"another world's cache was reusable");
		helper.succeed();
	}

	/** A cache hashed under another schema identity is not reusable, because its bytes were never this schema's. */
	@GameTest
	public void aCacheFromAnotherSchemaIsNotReusable(GameTestHelper helper) {
		var server = helper.getLevel().getServer();
		var identity = identity(server);
		var adapter = SnapshotAdapter.load().orElseThrow(() -> new IllegalStateException("no adapter manifest"));
		var release = CoWorldCommon.releaseVersion();
		String minecraft = minecraftVersion();
		var declared = new CoWorldPackets.CacheDeclaration(identity.serverId(), identity.worldId(), release,
			minecraft, ProtocolVersion.V1_SCHEMA_VERSION, ProtocolVersion.V1_SCHEMA_VERSION,
			adapter.schemaId(), adapter.schemaVersion() + 1, List.of());
		var expected = new CacheCompatibilityValidator.Expectation(identity, release, minecraft,
			ProtocolVersion.V1_SCHEMA_VERSION, ProtocolVersion.V1_SCHEMA_VERSION,
			adapter.schemaId(), adapter.schemaVersion());

		helper.assertTrue(CacheCompatibilityValidator.decide(declared, expected, List.of()).reason()
				== CacheCompatibilityValidator.Reason.OTHER_SCHEMA,
			"another schema's cache was reusable");
		helper.succeed();
	}

	/**
	 * The active area is the union of the ownership square and the view square, both centered on the player's chunk:
	 * edges and corners of the larger square are inside it, the next ring is not.
	 */
	@GameTest
	public void theActiveAreaCoversBothSquares(GameTestHelper helper) {
		Identifier dimension = helper.getLevel().dimension().identifier();
		var position = helper.absolutePos(new BlockPos(0, 1, 0));
		var area = ActiveCacheArea.around(dimension, position.getX(), position.getZ(), 4, 8, 6, 10);
		var center = new ChunkPos(position.getX() >> 4, position.getZ() >> 4);

		helper.assertTrue(area.contains(dimension, new ChunkPos(center.x() + 4, center.z() - 4)),
			"the ownership square's corner is outside the active area");
		helper.assertTrue(area.contains(dimension, new ChunkPos(center.x() - 6, center.z() + 6)),
			"the view square's corner is outside the active area");
		helper.assertTrue(!area.contains(dimension, new ChunkPos(center.x() + 7, center.z())),
			"a chunk outside both squares is inside the active area");
		helper.assertTrue(!area.contains(OVERWORLD.equals(dimension)
				? Identifier.parse("minecraft:the_nether") : OVERWORLD,
				new ChunkPos(center.x(), center.z())),
			"another dimension's chunk is inside the active area");
		helper.succeed();
	}

	private static SyncIdentity identity(net.minecraft.server.MinecraftServer server) {
		try {
			return new IdentityStore(server.getServerDirectory(),
				server.getWorldPath(LevelResource.ROOT)).loadOrCreate();
		} catch (Exception failed) {
			throw new IllegalStateException("the server's own cache identity is unavailable", failed);
		}
	}

	private static String minecraftVersion() {
		try {
			return ServerSyncCoordinator.minecraftVersion();
		} catch (Exception failed) {
			throw new IllegalStateException("the running game's version is unavailable", failed);
		}
	}

	private static byte[] digest(int fill) {
		byte[] value = new byte[32];
		java.util.Arrays.fill(value, (byte) fill);
		return value;
	}

	private static gladiatorsarius.coworld.common.hash.RngCapture.PartitionState seed(long value) {
		var draws = new net.minecraft.nbt.CompoundTag();
		draws.putString("kind", gladiatorsarius.coworld.common.hash.RngCapture.State.LEGACY);
		draws.putLong("seed", value);
		draws.putByte("have_next_next_gaussian", (byte) 0);
		draws.putDouble("next_next_gaussian", 0.0);
		draws.putInt("position_state", 0);
		return gladiatorsarius.coworld.common.hash.RngCapture.PartitionState.read(draws);
	}
}
