package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.ResidentChunkGeneralInstall;
import gladiatorsarius.coworld.common.hash.SnapshotAdapter;
import gladiatorsarius.coworld.common.hash.SnapshotEnvelopeBatch;
import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;
import gladiatorsarius.coworld.common.hash.PublishedLightGate;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.common.protocol.HandoverPackets.OwnerRef;
import gladiatorsarius.coworld.common.protocol.SnapshotPackets.Snapshot;
import gladiatorsarius.coworld.common.sync.ChunkCatchUpSession;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.subserver.SubServerChunkRandoms;
import gladiatorsarius.coworld.server.subserver.SubServerOwnership;
import gladiatorsarius.coworld.server.subserver.SubServerSnapshotInstall;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The general install against a real chunk that does not match the snapshot.
 *
 * <p>A unit test cannot reach this: the capture reads a live level at a completed tail, the light engine owns the
 * stored light, and the random adapter resolves native fields at runtime. The work runs inside the end-of-tick event
 * because that is the only place the install accepts - the level must not be handling a tick.
 */
public final class SnapshotGeneralInstallGameTest {
	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);
	private static final long GENERATION = 5;
	/**
	 * How long the test may take. The framework's default is 20 ticks, and the install cannot finish inside it: the
	 * first tail only writes the chunk and queues its light, the engine publishes that light on its own worker, and
	 * a later tail verifies it. A loaded runner can take many tails to publish, so the bound here is twice the
	 * production verdict bound ({@code SubServerSnapshotInstall.MAX_VERIFY_ATTEMPTS}, 100 tails) rather than a
	 * number that happens to pass on an idle machine.
	 */
	private static final int VERDICT_TICKS = 200;
	/**
	 * How far the destination chunk sits from this test's plot, in chunks. The gametest area lays 16x16 plots out from
	 * an origin that is not chunk-aligned, so every chunk inside it holds parts of up to four plots and a neighbouring
	 * plot's writes land in the chunk an install owns. This is dozens of plots away in both directions, so no plot is in
	 * it and no test but this one writes there.
	 */
	private static final int EXCLUSIVE_CHUNK_OFFSET = 48;
	/**
	 * The hold the destination chunk is loaded with: the same hold the rejoin capture's test takes on a chunk it means to
	 * hash. It loads the chunk and keeps it resident without ticking it, so nothing the level does can change it under
	 * the capture, and the only writes it sees are this test's.
	 */
	private static final TicketType HOLD = new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING);
	/** How long the destination may take to generate and load before the test reports that instead of timing out. */
	private static final int LOAD_TICKS = 120;

	@GameTest(maxTicks = VERDICT_TICKS)
	public void aChunkThatDiffersEverywhereIsReplacedByTheSnapshot(GameTestHelper helper) {
		var chunk = exclusiveChunk(helper);
		var result = new AtomicReference<SubServerSnapshotInstall.Result>();
		var pending = new AtomicReference<SubServerSnapshotInstall.Pending>();
		var snapshotBytes = new AtomicReference<byte[]>();
		var problem = new AtomicReference<String>();
		var holding = new AtomicBoolean();
		var waited = new AtomicInteger();
		// What the install wrote is proved by the install's own verdict, which the assertion below asks for. What the
		// engine published is proved here, at the tail that owns it: the snapshot's own light rows and the flag.
		var atVerdict = new AtomicReference<List<String>>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			// A result without its comparison is not the end: the verdict tail's capture can meet a publication in
			// progress, and that is a tail to ask again at rather than a comparison that never happened.
			if (problem.get() != null || (result.get() != null && atVerdict.get() != null)) return;
			try {
				var level = helper.getLevel();
				if (!holding.get()) {
					// The destination is a chunk no plot shares, held so that it stays resident without ticking: this test's
					// own writes are the only ones that reach it, and nothing the level ticks can move under the capture.
					level.getChunkSource().addTicketWithRadius(HOLD, chunk, 0);
					holding.set(true);
					return;
				}
				if (held(level, chunk) == null) {
					// The ticket generates and loads it on the workers, so this tail asks instead of blocking on it.
					if (waited.incrementAndGet() > LOAD_TICKS) problem.set("the held chunk never loaded: " + chunk);
					return;
				}
				if (snapshotBytes.get() == null) {
					// The source state the snapshot carries: whatever the test's structure left in the chunk, with the
					// entities it holds, which the install and the recapture both compare as part of it. A capture that
					// meets a publication in progress stages nothing, and the next tick takes it.
					var staged = captureOrNull(level, chunk, entitiesOf(level, chunk));
					if (staged == null) return;
					snapshotBytes.set(staged);
					// Now make the destination differ in more than one slot, which is what the one-slot path refuses,
					// and add the state a general restore has to replace rather than merge. Stone, not gravel: a falling
					// block is a scheduled tick that keeps changing the chunk after a correct install.
					var first = new BlockPos(chunk.getMinBlockX() + 3, ground(level, chunk, 3) + 1,
						chunk.getMinBlockZ() + 3);
					var second = new BlockPos(chunk.getMinBlockX() + 9, ground(level, chunk, 9) + 1,
						chunk.getMinBlockZ() + 9);
					level.setBlockAndUpdate(first, Blocks.DIRT.defaultBlockState());
					level.setBlockAndUpdate(second, Blocks.STONE.defaultBlockState());
					level.setBlockAndUpdate(new BlockPos(first.getX(), first.getY() + 1, first.getZ()),
						Blocks.DIRT.defaultBlockState());
				}
				installThenVerify(level, chunk, snapshotBytes.get(), entitiesOf(level, chunk), result, pending);
				if (result.get() != null && atVerdict.get() == null) {
					// This is the verdict tail, which owns the light: the snapshot's own rows, which the engine has
					// published, and the light-correct flag the verdict set. The rest of the chunk is not compared here,
					// because a tail after the install it is the level's, not the install's.
					var recaptured = captureOrNull(level, chunk, entitiesOf(level, chunk));
					if (recaptured == null) return;
					atVerdict.set(ResidentChunkGeneralInstall.differingVerdictFields(recaptured, snapshotBytes.get(),
						LIMITS));
				}
			} catch (RuntimeException failure) {
				// This runs inside the server's tick loop: a refusal the capture or the install raises - a queued light
				// layer, a publication that moved under it - is this test's failure, and must not escape into the tick.
				problem.set(failure.getClass().getName() + ": " + failure.getMessage());
			}
		});

		// The light worker's publish time is not fixed, so the test waits for the verdict rather than counting ticks.
		helper.succeedWhen(() -> {
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			var install = result.get();
			helper.assertTrue(install != null, "the install never ran");
			helper.assertTrue(install.installed(), "the general install refused: " + install.outcome()
				+ " fields=" + differingOrNone(helper.getLevel(), chunk, snapshotBytes.get()));
			// The proof is the pair of comparisons the install's own verdict makes: what it wrote, at the tail it
			// wrote it, and the light it published, at the tail that published it.
			var fields = atVerdict.get();
			helper.assertTrue(fields != null, "the verdict never carried a comparison");
			helper.assertTrue(fields.isEmpty(),
				"the light at the verdict tail is not the snapshot's: " + fields);
			var level = helper.getLevel();
			var recaptured = captureOrNull(level, chunk, List.of());
			// The engine is publishing at this instant, so this attempt says nothing and the next tick asks again.
			helper.assertTrue(recaptured != null, "the engine was still publishing light after the install");
			helper.assertTrue(recaptured.length > 0, "the chunk is still capturable after the install");
		});
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void theSnapshotReplacesTheChunkEntities(GameTestHelper helper) {
		var chunk = exclusiveChunk(helper);
		var result = new AtomicReference<SubServerSnapshotInstall.Result>();
		var pending = new AtomicReference<SubServerSnapshotInstall.Pending>();
		var snapshotBytes = new AtomicReference<byte[]>();
		var problem = new AtomicReference<String>();
		var carried = new AtomicReference<UUID>();
		var holding = new AtomicBoolean();
		var waited = new AtomicInteger();
		// Both lookups, taken at the tail that produced the verdict: the entity manager's UUID lookup and the chunk
		// query the install itself verifies with. Taken here because the level keeps ticking afterwards, and an entity
		// that is present at the verdict can be gone from the world by a later check for reasons the install did not
		// cause. A real install bug still fails: the UUID lookup must resolve at the verdict tail.
		var atVerdict = new AtomicReference<String>();
		var byId = new AtomicReference<Boolean>();
		var byChunkQuery = new AtomicReference<Boolean>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (result.get() != null || problem.get() != null) return;
			try {
				var level = helper.getLevel();
				if (!holding.get()) {
					// The same exclusive destination as the first test: a held chunk no plot shares, so no neighbouring
					// plot's write can change the chunk this install compares.
					level.getChunkSource().addTicketWithRadius(HOLD, chunk, 0);
					holding.set(true);
					return;
				}
				if (held(level, chunk) == null) {
					if (waited.incrementAndGet() > LOAD_TICKS) problem.set("the held chunk never loaded: " + chunk);
					return;
				}
				if (snapshotBytes.get() == null) {
					// The snapshot carries this armor stand: it exists before the capture and is gone by the install. It
					// stands on the surface, like the refusal helper's stand, so it is not falling while the install runs.
					var inSnapshot = stand(level, chunk, ground(level, chunk, 6) + 1, 6);
					carried.set(inSnapshot.getUUID());
					var staged = captureOrNull(level, chunk, List.of(inSnapshot));
					if (staged == null) {
						// Nothing was staged, so the stand this tick made goes with it and the next tick makes another.
						inSnapshot.discard();
						return;
					}
					snapshotBytes.set(staged);
					inSnapshot.discard();
					// The destination carries one the snapshot does not, so the install has to remove it.
					stand(level, chunk, ground(level, chunk, 10) + 1, 10);
					level.setBlockAndUpdate(new BlockPos(chunk.getMinBlockX() + 4, ground(level, chunk, 4) + 1,
						chunk.getMinBlockZ() + 4), Blocks.DIRT.defaultBlockState());
					level.setBlockAndUpdate(new BlockPos(chunk.getMinBlockX() + 11, ground(level, chunk, 11) + 1,
						chunk.getMinBlockZ() + 11), Blocks.STONE.defaultBlockState());
				}
				installThenVerify(level, chunk, snapshotBytes.get(), entitiesOf(level, chunk), result, pending);
				if (result.get() != null && atVerdict.get() == null) {
					var found = level.getEntity(carried.get());
					var seen = entitiesOf(level, chunk).stream()
						.anyMatch(entity -> entity.getUUID().equals(carried.get()));
					byId.set(found != null);
					byChunkQuery.set(seen);
					atVerdict.set("byId=" + (found == null ? "null" : found.position().toString()) + " inChunk=" + seen);
				}
			} catch (RuntimeException failure) {
				problem.set(failure.getClass().getName() + ": " + failure.getMessage());
			}
		});

		// The verdict arrives when the light worker publishes, and the entity is the snapshot's once it does, so the
		// test waits for both instead of counting ticks.
		helper.succeedWhen(() -> {
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			var install = result.get();
			helper.assertTrue(install != null, "the install never ran");
			helper.assertTrue(install.installed(), "the entity install refused: " + install.outcome()
				+ " fields=" + differingOrNone(helper.getLevel(), chunk, snapshotBytes.get()));
			// Checked at the verdict tail, where the install was true: the chunk query the install verifies with, and
			// the UUID lookup a caller would use. A later re-read would only say what the level did next.
			helper.assertTrue(atVerdict.get() != null, "the verdict never recorded the entity");
			helper.assertTrue(byChunkQuery.get(), "the snapshot's entity was not in the chunk at the verdict tail: "
				+ atVerdict.get());
			helper.assertTrue(byId.get(), "the snapshot's entity was in the chunk but not resolvable by its UUID at the"
				+ " verdict tail: " + atVerdict.get());
		});
	}

	/**
	 * Every section of the general install refuses on its own, and the refusal names that section.
	 *
	 * <p>Each case damages exactly the one field its section reads, so the outcome says where the install stopped.
	 * Terrain is staged before the first write, which is why a refusal there leaves the chunk as it was; every later
	 * section has already written, so its refusal means the chunk must not be ticked. The last case leaves every
	 * section intact and only hands the verification bytes from another chunk: the install writes the snapshot and
	 * then refuses the result, which is the gate that keeps a half-restored chunk out of service.
	 */
	@GameTest(maxTicks = VERDICT_TICKS)
	public void eachSectionRefusesItsOwnMalformedSnapshot(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(0, 1, 0));
		var base = new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4);
		var outcomes = new AtomicReference<String>();
		var problem = new AtomicReference<String>();
		var phase = new java.util.concurrent.atomic.AtomicInteger();
		// The collected outcomes outlive one tail: a case whose install queued light is settled at the next one.
		var collected = new java.util.LinkedHashMap<String, ResidentChunkGeneralInstall.Outcome>();
		var waiting = new java.util.LinkedHashMap<String, java.util.function.Supplier<
			ResidentChunkGeneralInstall.Outcome>>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (outcomes.get() != null || problem.get() != null) return;
			var level = helper.getLevel();
			try {
				var seen = collected;
				var pending = waiting;
				if (phase.getAndSet(1) == 1) {
					// The later tail: every install that queued light has published it, so each pending case gets
					// its verdict now, and the case keeps its own expectation.
					for (var entry : pending.entrySet()) {
						seen.put(entry.getKey(), entry.getValue().get());
					}
					pending.clear();
				} else {
					record Case(String label, ChunkPos position, boolean withEntity,
						java.util.function.Consumer<CompoundTag> damage, byte[] wantedOverride) {
					}
					var cases = List.of(
						new Case("terrain", new ChunkPos(base.x() + 1, base.z() + 4), false,
							root -> root.getList("blocks").orElseThrow().getCompound(0).orElseThrow()
								.putInt("y", 400), null),
						new Case("metadata", new ChunkPos(base.x() + 2, base.z() + 4), false,
							root -> root.getCompound("extra").orElseThrow().putLong("inhabited_time", -1L), null),
						new Case("scheduled", new ChunkPos(base.x() + 3, base.z() + 4), false,
							root -> root.getCompound("extra").orElseThrow().putLong("sub_tick_count", -1L), null),
						new Case("light", new ChunkPos(base.x() + 4, base.z() + 4), false,
							root -> root.getCompound("extra").orElseThrow().getList("light").orElseThrow().clear(),
							null),
						new Case("entities", new ChunkPos(base.x() + 5, base.z() + 4), true,
							root -> root.getList("entities").orElseThrow().getCompound(0).orElseThrow()
								.getCompound("data").orElseThrow().putString("id", "coworld:missing_type"), null),
						new Case("verification", new ChunkPos(base.x() + 6, base.z() + 4), false, root -> { },
							capture(level, base)));
					for (var one : cases) {
						var refusal = installWith(level, one.position(), one.withEntity(), one.damage(),
							one.wantedOverride());
						seen.put(one.label(), refusal.outcome());
						if (refusal.settle() != null) pending.put(one.label(), refusal.settle());
					}
				}
				var line = new StringBuilder();
				for (var entry : seen.entrySet()) {
					line.append(entry.getKey()).append('=').append(entry.getValue()).append(' ');
				}
				if (pending.isEmpty()) outcomes.set(line.toString());
			} catch (RuntimeException failure) {
				problem.set(failure.toString());
			}
		});

		// The verification case settles once the light worker has published, so the test waits for every case's
		// verdict rather than counting ticks.
		helper.succeedWhen(() -> {
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			var seen = outcomes.get();
			helper.assertTrue(seen != null, "the refusals never ran");
			for (var expected : List.of("terrain=REFUSED_TERRAIN", "metadata=REFUSED_METADATA",
				"scheduled=REFUSED_SCHEDULED", "light=REFUSED_LIGHT", "entities=REFUSED_ENTITIES",
				"verification=REFUSED_VERIFICATION")) {
				helper.assertTrue(seen.contains(expected), "expected " + expected + " in: " + seen);
			}
		});
	}

	/**
	 * One refusal against one destination chunk: capture the chunk, make it differ in more than one block, damage the
	 * one field a section reads, then install. The partition is the chunk's own, so a refusal is never about randoms.
	 */
	private record Refusal(ResidentChunkGeneralInstall.Outcome outcome,
			java.util.function.Supplier<ResidentChunkGeneralInstall.Outcome> settle) {
	}

	private static Refusal installWith(ServerLevel level, ChunkPos position,
			boolean withEntity, java.util.function.Consumer<CompoundTag> damage, byte[] wantedOverride) {
		level.getChunk(position.x(), position.z());
		LevelChunk chunk = level.getChunk(position.x(), position.z());
		var partitions = partitions(position);
		var carried = withEntity ? stand(level, position, ground(level, position, 6) + 1, 6) : null;
		var entities = carried == null
			? List.<net.minecraft.world.entity.Entity>of() : List.of(carried);
		var source = ChunkSnapshotCapture.captureAtTickTail(level, chunk, level.getGameTime(), entities, partitions);
		var root = SnapshotAdapter.decodeRoot(source, LIMITS, level.dimension().identifier(), position);
		if (carried != null) carried.discard();
		level.setBlockAndUpdate(new BlockPos(position.getMinBlockX() + 3, ground(level, position, 3) + 1,
			position.getMinBlockZ() + 3), Blocks.DIRT.defaultBlockState());
		level.setBlockAndUpdate(new BlockPos(position.getMinBlockX() + 9, ground(level, position, 9) + 1,
			position.getMinBlockZ() + 9), Blocks.GRAVEL.defaultBlockState());
		damage.accept(root);
		var unit = new TransferUnit(level.dimension().identifier(), Set.of(position));
		var batch = SnapshotEnvelopeBatch.stage(unit, List.of(new SnapshotEnvelopeBatch.Envelope(position,
			level.getGameTime(), 1, GENERATION, root)));
		var wanted = wantedOverride == null ? source : wantedOverride;
		var outcome = ResidentChunkGeneralInstall.installAtPausedTickTail(level, chunk, root, wanted, batch, LIMITS,
			List.of(), partitions);
		if (outcome != ResidentChunkGeneralInstall.Outcome.PENDING_VERIFICATION) {
			return new Refusal(outcome, null);
		}
		// The install wrote the chunk and queued its light; the verdict comes at a later tail, once the engine has
		// published it, and the boundary that verification runs at is that tail's, not this one's.
		return new Refusal(outcome, () -> ResidentChunkGeneralInstall.verifyAtPausedTickTail(level, chunk, root,
			wanted, SnapshotEnvelopeBatch.stage(unit, List.of(new SnapshotEnvelopeBatch.Envelope(position,
				level.getGameTime(), 1, GENERATION, root))), LIMITS, List.of(), partitions));
	}

	/** The first y above the terrain at this column, so a test block lands on the surface rather than in the void. */
	private static int ground(ServerLevel level, ChunkPos position, int offset) {
		return level.getHeight(Heightmap.Types.MOTION_BLOCKING,
			position.getMinBlockX() + offset, position.getMinBlockZ() + offset);
	}

	private static RngCapture.Partitions partitions(ChunkPos position) {
		var partitions = new RngCapture.Partitions();
		partitions.install(position,
			new RngCapture.PartitionState(RngCapture.capture(new LegacyRandomSource(42)).orElseThrow(), 0));
		return partitions;
	}

	private static net.minecraft.world.entity.Entity stand(ServerLevel level, ChunkPos chunk, int y, int offset) {
		var stand = net.minecraft.world.entity.EntityTypes.ARMOR_STAND.create(level,
			net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
		stand.setPos(chunk.getMinBlockX() + offset + 0.5, y, chunk.getMinBlockZ() + offset + 0.5);
		level.addFreshEntity(stand);
		return stand;
	}

	/**
	 * One install driven to its verdict across tails: the tail that installs writes the chunk and queues the light,
	 * and a later tail verifies it once the engine has published that light.
	 *
	 * @return whether this call made the install, which is the tail that wrote the chunk
	 */
	private static boolean installThenVerify(ServerLevel level, ChunkPos chunk, byte[] source,
			java.util.List<? extends net.minecraft.world.entity.Entity> entities,
			AtomicReference<SubServerSnapshotInstall.Result> result,
			AtomicReference<SubServerSnapshotInstall.Pending> pending) {
		if (result.get() != null) return false;
		if (pending.get() == null) {
			var install = SubServerSnapshotInstall.install(level, SubServerSnapshotInstall.ownership(owning(chunk)),
				snapshot(level, chunk, source), new ChunkCatchUpSession(UUID.randomUUID()), LIMITS, entities,
				new SubServerChunkRandoms());
			if (install.awaitsVerification()) {
				pending.set(install.pending());
				return true;
			}
			result.set(install);
			return true;
		}
		var verified = SubServerSnapshotInstall.verify(level, pending.get());
		if (!verified.awaitsVerification()) {
			result.set(verified);
		}
		return false;
	}

	/** The entities the destination chunk holds now, which a capture and the install both compare as part of it. */
	private static List<? extends net.minecraft.world.entity.Entity> entitiesOf(ServerLevel level,
			ChunkPos position) {
		return level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(
			net.minecraft.world.entity.Entity.class), entity -> entity.chunkPosition().equals(position));
	}

	/**
	 * The chunk these tests install into: no plot shares it. The gametest area lays 16x16 plots out from an origin that
	 * is not chunk-aligned, so every chunk inside the area holds parts of up to four plots, and a neighbouring plot's
	 * writes land in the chunk an install owns: they change its blocks and requeue the light of its sections, which is
	 * the flake. A chunk this far out holds no plot at all, which is the only chunk an install owns exclusively.
	 */
	private static ChunkPos exclusiveChunk(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(0, 1, 0));
		return new ChunkPos((origin.getX() >> 4) + EXCLUSIVE_CHUNK_OFFSET,
			(origin.getZ() >> 4) + EXCLUSIVE_CHUNK_OFFSET);
	}

	/**
	 * The chunk the hold has loaded, or null while the workers are still generating it. The tail asks rather than
	 * blocking the server thread on a generation it does not have to wait for.
	 */
	private static LevelChunk held(ServerLevel level, ChunkPos position) {
		return level.getChunkSource().getChunk(position.x(), position.z(), ChunkStatus.FULL, false)
			instanceof LevelChunk chunk ? chunk : null;
	}

	private static byte[] capture(ServerLevel level, ChunkPos position) {
		return capture(level, position, List.of());
	}

	/**
	 * A capture, or null when the engine's worker holds the publication gate at this tail. A capture reads the light, so
	 * a tick that takes one can meet a publication in progress; that is a tail to try again at, not a failure of the
	 * test, and the tick callbacks retry on the next tick when this answers null.
	 */
	private static byte[] captureOrNull(ServerLevel level, ChunkPos position,
			java.util.List<? extends net.minecraft.world.entity.Entity> entities) {
		try {
			return capture(level, position, entities);
		} catch (PublishedLightGate.Busy busy) {
			return null;
		}
	}

	/**
	 * A comparison for a failure message, which is only read when an assertion fails. The capture it needs can meet a
	 * publication in progress, and a message is not the place to turn that into a second, misleading failure.
	 */
	private static List<String> differingOrNone(ServerLevel level, ChunkPos position, byte[] wanted) {
		var recaptured = captureOrNull(level, position, entitiesOf(level, position));
		if (recaptured == null) return List.of("<a publication was in progress>");
		return ResidentChunkGeneralInstall.differingFieldsAsInstalled(level, recaptured, wanted, LIMITS);
	}

	private static byte[] capture(ServerLevel level, ChunkPos position,
			java.util.List<? extends net.minecraft.world.entity.Entity> entities) {
		var partitions = new RngCapture.Partitions();
		var random = new LegacyRandomSource(42);
		partitions.install(position, new RngCapture.PartitionState(RngCapture.capture(random).orElseThrow(), 0));
		LevelChunk chunk = level.getChunk(position.x(), position.z());
		return ChunkSnapshotCapture.captureAtTickTail(level, chunk, level.getGameTime(), entities, partitions);
	}

	private static Snapshot snapshot(ServerLevel level, ChunkPos position, byte[] bytes) {
		return new Snapshot(new UUID(0L, 0xAA), level.dimension().identifier(), position.x(), position.z(),
			level.getGameTime(), 1, GENERATION, bytes);
	}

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
		var unit = new TransferUnit(net.minecraft.resources.Identifier.withDefaultNamespace("overworld"),
			Set.of(position));
		ownership.stopped(1, unit);
		ownership.committed(1, new OwnerRef(session), GENERATION);
		return ownership;
	}
}
