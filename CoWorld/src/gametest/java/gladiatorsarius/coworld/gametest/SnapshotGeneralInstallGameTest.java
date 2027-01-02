package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.ResidentChunkGeneralInstall;
import gladiatorsarius.coworld.common.hash.ResidentChunkLightBoundary;
import gladiatorsarius.coworld.common.hash.SnapshotAdapter;
import gladiatorsarius.coworld.common.hash.BlockEventCapture;
import gladiatorsarius.coworld.common.hash.BlockSectionFormat;
import gladiatorsarius.coworld.common.hash.ResidentChunkBlockRestore;
import gladiatorsarius.coworld.common.hash.SnapshotEnvelopeBatch;
import gladiatorsarius.coworld.common.hash.SnapshotEntityRestore;
import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;
import gladiatorsarius.coworld.common.hash.PublishedLightGate;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.common.protocol.SnapshotPackets.Snapshot;
import gladiatorsarius.coworld.common.sync.ChunkCatchUpSession;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.gametest.support.HeldChunk;
import gladiatorsarius.coworld.gametest.support.SnapshotTails;
import gladiatorsarius.coworld.server.subserver.SubServerChunkRandoms;
import gladiatorsarius.coworld.server.subserver.SubServerSnapshotInstall;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static gladiatorsarius.coworld.gametest.support.CaseFixtures.*;

/**
 * The general install against a real chunk that does not match the snapshot.
 *
 * <p>A unit test cannot reach this: the capture reads a live level at a completed tail, the light engine owns the
 * stored light, and the random adapter resolves native fields at runtime. The work runs inside the end-of-tick event
 * because that is the only place the install accepts - the level must not be handling a tick.
 */
public final class SnapshotGeneralInstallGameTest {
	private static final CanonicalReader.Limits LIMITS = CanonicalReader.SNAPSHOT_LIMITS;
	private static final long GENERATION = 5;
	/** The identity the install case makes its child-side player with, and the seam case's, kept apart on purpose. */
	private static final UUID INSTALL_PLAYER_ID = new UUID(0L, 0x5A);
	private static final UUID SEAM_PLAYER_ID = new UUID(0L, 0x6A);
	/**
	 * How many retryable refusals a held-copy case accepts before it calls it. The re-offers are spaced by
	 * {@link #REOFFER_TICKS}, the cadence production uses for a unit it keeps offerable (`entity_group_retry_ticks`,
	 * 20 ticks), so six of them spend 120 ticks - inside the margin {@link #VERDICT_TICKS} keeps below its deadline.
	 */
	private static final int MAX_REFUSAL_ATTEMPTS = 6;

	/**
	 * The ticks between two re-offers of the same snapshot, which is production's own retry cadence for a unit that
	 * stays offerable: a destination that refused retryably is offered the unit again at a later state, not on the next
	 * tick (`entity_group_retry_ticks`, docs/configs.md).
	 */
	private static final int REOFFER_TICKS = 20;

	/**
	 * How long the test may take. The framework's default is 20 ticks, and the install cannot finish inside it: the
	 * first tail only writes the chunk and queues its light, the engine publishes that light on its own worker, and
	 * a later tail verifies it. A loaded runner can take many tails to publish, and the destination has to generate
	 * and load before the first of them, so the bound is what the prologue and the verdict need together: the hold's
	 * load budget (120) and settle budget (60), then the production verdict bound
	 * ({@code SubServerSnapshotInstall.MAX_VERIFY_ATTEMPTS}, 100 tails), which is 280. The deadline that reports a
	 * fixture which never got there is at 310, so the verdict keeps 30 tails of margin, and 320 stays inside the
	 * hold's own timeout of 400, which is what releases the chunk.
	 */
	private static final int VERDICT_TICKS = 320;

	@GameTest(maxTicks = VERDICT_TICKS)
	public void aHeldChunkThatDiffersFromTheSnapshotIsReplacedByIt(GameTestHelper helper) {
		var held = HeldChunk.of(helper);
		var result = new AtomicReference<SubServerSnapshotInstall.Result>();
		var pending = new AtomicReference<SubServerSnapshotInstall.Pending>();
		var snapshotBytes = new AtomicReference<byte[]>();
		var problem = new AtomicReference<String>();
		var tick = new AtomicInteger();
		// What the install wrote is proved by the install's own verdict, which the assertion below asks for. What the
		// engine published is proved here, at the tail that owns it: the snapshot's own light rows and the flag.
		var atVerdict = new AtomicReference<List<String>>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			// A result without its comparison is not the end: the verdict tail's capture can meet a publication in
			// progress, and that is a tail to ask again at rather than a comparison that never happened.
			if (problem.get() != null || (result.get() != null && atVerdict.get() != null)) return;
			if (tick.incrementAndGet() > VERDICT_TICKS - 10) {
				// The deadline, which the framework would otherwise report as the test running out of ticks.
				var install = result.get();
				if (install == null) {
					problem.set("the install never reached a verdict: snapshot=" + (snapshotBytes.get() != null)
						+ " pending=" + (pending.get() != null));
				} else if (!install.installed()) {
					problem.set("the general install refused: " + install.outcome() + " fields="
						+ differingOrNone(helper.getLevel(), held.position(), snapshotBytes.get()));
				} else {
					problem.set("the verdict never carried a comparison");
				}
				return;
			}
			try {
				var level = helper.getLevel();
				var ready = held.at(level);
				if (ready.problem() != null) problem.set(ready.problem());
				if (ready.chunk() == null) return;
				var chunk = ready.chunk().getPos();
				if (snapshotBytes.get() == null) {
					// The source state the snapshot carries: whatever the test's structure left in the chunk, with the
					// entities it holds, which the install and the recapture both compare as part of it. A capture that
					// meets a publication in progress stages nothing, and the next tick takes it.
					var staged = captureOrNull(level, ready.chunk(), entitiesOf(level, chunk));
					if (staged == null) return;
					var settle = held.settle(staged, LIMITS);
					if (settle != HeldChunk.Settle.READY) {
						if (settle == HeldChunk.Settle.MOVED && held.exhausted()) problem.set(held.lastProblem());
						return;
					}
					snapshotBytes.set(staged);
					// Now make the destination differ in more than one slot, which is what the one-slot path refuses,
					// and add the state a general restore has to replace rather than merge. Stone, not gravel: a falling
					// block is a scheduled tick that keeps changing the chunk after a correct install.
					var first = new BlockPos(chunk.getMinBlockX() + 3, held.ground(3, 3) + 1, chunk.getMinBlockZ() + 3);
					var second = new BlockPos(chunk.getMinBlockX() + 9, held.ground(9, 9) + 1, chunk.getMinBlockZ() + 9);
					level.setBlockAndUpdate(first, Blocks.DIRT.defaultBlockState());
					level.setBlockAndUpdate(second, Blocks.STONE.defaultBlockState());
					level.setBlockAndUpdate(new BlockPos(first.getX(), first.getY() + 1, first.getZ()),
						Blocks.DIRT.defaultBlockState());
				}
				installThenVerify(level, chunk, snapshotBytes.get(), entitiesOf(level, chunk), result, pending);
				if (result.get() != null && atVerdict.get() == null) {
					// This is the verdict tail, which owns the light: the snapshot's own rows, which the engine has
					// published, and the light-correct flag the verdict set. The rest of the chunk is not compared here,
					// because a tail after the install it is the level's, not the install's. A null answer means the
					// engine has not published yet, and the next tail asks again.
					var verdict = verdictTail(level, chunk, snapshotBytes.get());
					if (verdict != null) atVerdict.set(verdict);
				}
			} catch (RuntimeException failure) {
				// This runs inside the server's tick loop: a refusal the capture or the install raises is this test's
				// failure, and must not escape into the tick. An Error is not caught here: it is the framework's to report.
				problem.set(describe(failure));
			}
		});

		// The light worker's publish time is not fixed, so the test waits for the verdict rather than counting ticks,
		// and the deadline in the callback is what reports a fixture that never got there.
		helper.succeedWhen(() -> {
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			var install = result.get();
			helper.assertTrue(install != null, "the install never reached a verdict");
			if (!install.installed()) {
				helper.fail("the general install refused: " + install.outcome() + " fields="
					+ differingOrNone(helper.getLevel(), held.position(), snapshotBytes.get()));
			}
			// The proof is the pair of comparisons the install's own verdict makes: what it wrote, at the tail it
			// wrote it, and the light it published, at the tail that published it.
			var fields = atVerdict.get();
			helper.assertTrue(fields != null, "the verdict never carried a comparison");
			helper.assertTrue(fields.isEmpty(),
				"the light at the verdict tail is not the snapshot's: " + fields);
			var recaptured = captureOrNull(helper.getLevel(),
				helper.getLevel().getChunk(held.position().x(), held.position().z()), List.of());
			helper.assertTrue(recaptured != null, "the engine was still publishing light after the install");
			helper.assertTrue(recaptured.length > 0, "the chunk is still capturable after the install");
		});
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void theSnapshotReplacesTheChunkEntities(GameTestHelper helper) {
		var held = HeldChunk.of(helper);
		var result = new AtomicReference<SubServerSnapshotInstall.Result>();
		var pending = new AtomicReference<SubServerSnapshotInstall.Pending>();
		var snapshotBytes = new AtomicReference<byte[]>();
		var problem = new AtomicReference<String>();
		var tick = new AtomicInteger();
		var carried = new AtomicReference<UUID>();
		var destinationStand = new AtomicReference<net.minecraft.world.entity.Entity>();
		var settled = new AtomicInteger();
		var destination = new AtomicReference<UUID>();
		var inSnapshot = new AtomicReference<net.minecraft.world.entity.Entity>();
		// Both lookups, taken at the first tail after the verdict that finds them: the entity manager's UUID lookup and
		// the chunk query the install itself verifies with. They are asked on every tail until the deadline rather
		// than once, because the level keeps ticking and an entity that is present at the verdict can be gone from the
		// world by a later check for reasons the install did not cause. A real install bug still fails: the UUID
		// lookup must resolve before the deadline.
		var atVerdict = new AtomicReference<String>();
		var byId = new AtomicReference<Boolean>();
		var byChunkQuery = new AtomicReference<Boolean>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (problem.get() != null || (result.get() != null && atVerdict.get() != null)) return;
			if (tick.incrementAndGet() > VERDICT_TICKS - 10) {
				// The deadline, which the framework would otherwise report as the test running out of ticks.
				var install = result.get();
				if (install == null) {
					problem.set("the install never reached a verdict: snapshot=" + (snapshotBytes.get() != null)
						+ " pending=" + (pending.get() != null));
				} else if (!install.installed()) {
					problem.set("the entity install refused: " + install.outcome() + " fields="
						+ differingOrNone(helper.getLevel(), held.position(), snapshotBytes.get()) + " "
						+ entityRows(helper.getLevel(), held.position(), snapshotBytes.get(), carried.get(), destination.get()));
				} else {
					problem.set("the verdict never recorded the entity");
				}
				return;
			}
			try {
				var level = helper.getLevel();
				var ready = held.at(level);
				if (ready.problem() != null) problem.set(ready.problem());
				if (ready.chunk() == null) return;
				var chunk = ready.chunk().getPos();
				if (snapshotBytes.get() == null) {
					// The snapshot carries this armor stand: it exists before the capture and is gone by the install. It
					// stands on the surface, like the refusal helper's stand, so it is not falling while the install
					// runs. One stand for the whole prologue, not one per tail: a chunk at this level never ticks its
					// entities, so a discarded stand can still be in the chunk when the install captures it, and how
					// many are left over would be a matter of how many tails the prologue took.
					var standing = inSnapshot.updateAndGet(existing -> existing != null && !existing.isRemoved()
						? existing : stand(level, chunk, held.ground(6, 6) + 1, 6));
					carried.set(standing.getUUID());
					var staged = captureOrNull(level, ready.chunk(), List.of(standing));
					if (staged == null) return;
					var settle = held.settle(staged, LIMITS);
					if (settle != HeldChunk.Settle.READY) {
						if (settle == HeldChunk.Settle.MOVED && held.exhausted()) problem.set(held.lastProblem());
						return;
					}
					snapshotBytes.set(staged);
					// The prologue stand stays alive. A discard here is handed to the entity manager, which does not
					// run for a chunk at this level, so the stand comes back as a live entity and the install's
					// comparison counts it: it leaves as one of the destination's own entities instead.
					// The destination carries one the snapshot does not, so the install has to remove it.
					destinationStand.set(stand(level, chunk, held.ground(10, 10) + 1, 10));
					destination.set(destinationStand.get().getUUID());
					level.setBlockAndUpdate(new BlockPos(chunk.getMinBlockX() + 4, held.ground(4, 4) + 1,
						chunk.getMinBlockZ() + 4), Blocks.DIRT.defaultBlockState());
					level.setBlockAndUpdate(new BlockPos(chunk.getMinBlockX() + 11, held.ground(11, 11) + 1,
						chunk.getMinBlockZ() + 11), Blocks.STONE.defaultBlockState());
				}
				installThenVerify(level, chunk, snapshotBytes.get(), withStands(level, chunk, inSnapshot.get(),
					destinationStand.get()), result, pending);
				if (result.get() != null && atVerdict.get() == null) {
					// The verdict tail is not evidence about the entity yet. The install creates it at a paused tail,
					// which hands it to the entity manager; the manager registers it on a later tick, and until then
					// neither the identity lookup nor the chunk query finds it. So the check is asked again every tail
					// until both answer, and the deadline in this callback is what reports an entity that never
					// appears, resolves somewhere else or lands in another chunk.
					var found = level.getEntity(carried.get());
					var seen = entitiesOf(level, chunk).stream()
						.anyMatch(entity -> entity.getUUID().equals(carried.get()));
					byId.set(found != null);
					byChunkQuery.set(seen);
					int tails = settled.incrementAndGet();
					if (found == null || !seen) return;
					atVerdict.set("after " + tails + (tails == 1 ? " tail" : " tails") + " byId=" + found.position()
						+ " inChunk=" + seen);
				}
			} catch (RuntimeException failure) {
				problem.set(describe(failure));
			}
		});

		// The verdict arrives when the light worker publishes, so the test waits for it rather than counting ticks,
		// and the deadline in the callback is what reports a fixture that never got there.
		helper.succeedWhen(() -> {
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			var install = result.get();
			helper.assertTrue(install != null, "the install never reached a verdict");
			if (!install.installed()) {
				helper.fail("the entity install refused: " + install.outcome() + " fields="
					+ differingOrNone(helper.getLevel(), held.position(), snapshotBytes.get()) + " "
					+ entityRows(helper.getLevel(), held.position(), snapshotBytes.get(), carried.get(), destination.get()));
			}
			// Both questions - the chunk query the install verifies with, and the UUID lookup a caller would use - are
			// asked on every tail after the verdict until they both answer, so this is the one assertion that can fail:
			// it is set only when the identity resolves and the entity is in the chunk. The message carries what the
			// last read saw, and the deadline reports an entity that never arrives.
			helper.assertTrue(atVerdict.get() != null, "the snapshot's entity never appeared: byId=" + byId.get()
				+ " inChunk=" + byChunkQuery.get() + " after " + settled.get() + " tails");
		});
	}

	/**
	 * An install into a chunk whose own entities are not loaded is not attempted at all: the entity replace reads the
	 * level to decide which members leave, so an unloaded chunk reads as one that holds nothing and the install would
	 * add the snapshot's members beside copies of the destination's own. Nothing is written, and the snapshot is left
	 * for the next tail - which is the deferral the intake already retries.
	 */
	@GameTest(maxTicks = VERDICT_TICKS)
	public void anInstallWaitsForAChunkWhoseEntitiesAreNotLoaded(GameTestHelper helper) {
		var held = HeldChunk.of(helper);
		var problem = new AtomicReference<String>();
		var verdict = new AtomicReference<String>();
		// The snapshot has to carry a member: the wait is owed only when the chunk is not entity-loaded and the
		// snapshot itself carries entities, because an empty snapshot cannot create the duplicate count it guards.
		var fixture = new AtomicReference<net.minecraft.world.entity.Entity>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (problem.get() != null || verdict.get() != null) return;
			try {
				var level = helper.getLevel();
				var ready = held.at(level);
				if (ready.problem() != null) problem.set(ready.problem());
				if (ready.chunk() == null) return;
				var chunk = ready.chunk().getPos();
				var stand = fixture.updateAndGet(known -> known != null && !known.isRemoved()
					? known : stand(level, chunk, held.ground(3, 3) + 1, 3));
				var staged = captureOrNull(level, ready.chunk(), withStands(level, chunk, stand));
				if (staged == null) return;
				if (held.settle(staged, LIMITS) != HeldChunk.Settle.READY) return;
				// The chunk's own entities leave the manager, which is the state an install has to wait for. The level
				// promotes the chunk again on its own, so the test holds the state only for this tail.
				((gladiatorsarius.coworld.common.hash.ChunkVisibilityReconcile) level).coworld$hideChunkForTest(chunk);
				if (level.areEntitiesLoaded(chunk.pack())) return;
				var install = SubServerSnapshotInstall.install(level,
					SubServerSnapshotInstall.ownership(owning(chunk, GENERATION)), snapshot(level, chunk, staged),
					new ChunkCatchUpSession(UUID.randomUUID()), LIMITS, List.of(), new SubServerChunkRandoms());
				verdict.set(install.outcome() + " deferred=" + install.deferredBeforeReading() + " pending="
					+ (install.pending() != null) + " installed=" + install.installed());
			} catch (RuntimeException failure) {
				problem.set(describe(failure));
			}
		});

		helper.succeedWhen(() -> {
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			var seen = verdict.get();
			helper.assertTrue(seen != null, "the install never ran on a chunk whose entities were hidden");
			helper.assertTrue(seen.equals("PENDING_VERIFICATION deferred=true pending=false installed=false"),
				"an install into a chunk whose entities are not loaded must not be attempted: " + seen);
		});
	}

	/**
	 * A member this level holds live in another chunk: moved by a snapshot that is provably newer, refused by one that
	 * is not.
	 *
	 * <p>Run 53059787030 is the case this exists for. A cow was installed in chunk `1,-1` at tick 2719, the source's
	 * later captures carried the same cow in `1,0` at tick 2852, and every attempt at `1,0` was refused as
	 * `REFUSED_IDENTITY_IN_USE` - retried every 20 ticks and refused every time - until the unit that chunk belonged to
	 * never committed at all. The install now compares the boundary the snapshot names with the anchor of the chunk that
	 * holds the copy. This fixture builds that state: the snapshot carries a cow the level holds in the neighbouring
	 * chunk, and the anchor lookup answers for that neighbour.
	 *
	 * <p>Both directions are cases, because the rule is a comparison and a test that only proves the removal would pass
	 * for an install that removes a copy it cannot prove older.
	 */
	@GameTest(maxTicks = VERDICT_TICKS)
	public void aMemberHeldLiveInANeighbourIsMovedByANewerSnapshot(GameTestHelper helper) {
		heldCopyCase(helper, true, true);
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void aMemberHeldLiveInANeighbourRefusesASnapshotThatIsNotProvablyNewer(GameTestHelper helper) {
		heldCopyCase(helper, false, true);
	}

	/**
	 * The unowned branch, which has no anchor to compare at all: a chunk this child gave back keeps the entity it held
	 * there, a release drops the anchor with the ownership, and the source is the authority in that chunk. This is the
	 * case the decider caught: the branch returned RELOCATE and then threw on the missing anchor, so nothing executed
	 * it. Here the copy is held in a chunk this child does not own, with no anchor and no pending install.
	 */
	@GameTest(maxTicks = VERDICT_TICKS)
	public void aMemberHeldInAChunkThisChildNoLongerOwnsIsMovedWithoutAnAnchor(GameTestHelper helper) {
		heldCopyCase(helper, true, false);
	}

	private static void heldCopyCase(GameTestHelper helper, boolean newer, boolean owned) {
		var held = HeldChunk.of(helper);
		var result = new AtomicReference<SubServerSnapshotInstall.Result>();
		var pending = new AtomicReference<SubServerSnapshotInstall.Pending>();
		var snapshotBytes = new AtomicReference<byte[]>();
		var problem = new AtomicReference<String>();
		var tick = new AtomicInteger();
		var standing = new AtomicReference<net.minecraft.world.entity.Entity>();
		var neighbour = new AtomicReference<ChunkPos>();
		var carried = new AtomicReference<UUID>();
		var tails = new AtomicInteger();
		var attempts = new AtomicInteger();
		var reofferAt = new AtomicLong();
		var lastOutcome = new AtomicReference<String>("none");
		var movedAt = new AtomicReference<String>();
		var stillHeld = new AtomicReference<Boolean>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (problem.get() != null || (result.get() != null && (movedAt.get() != null || stillHeld.get() != null))) return;
			if (tick.incrementAndGet() > VERDICT_TICKS - 10) {
				var install = result.get();
				problem.set(install == null ? "the install never reached a verdict after " + attempts.get()
					+ " refusal(s), the last one " + lastOutcome.get()
					: "the install answered " + install.outcome() + " for a copy that is "
						+ (newer ? "provably older" : "not provably older") + (owned ? " in a chunk this child owns"
							: " in a chunk this child no longer owns") + " than the snapshot; the cow is in "
						+ chunkOf(helper.getLevel(), carried.get()));
				return;
			}
			try {
				var level = helper.getLevel();
				var ready = held.at(level);
				if (ready.problem() != null) problem.set(ready.problem());
				if (ready.chunk() == null) return;
				var chunk = ready.chunk().getPos();
				if (snapshotBytes.get() == null) {
					// One cow for the whole prologue, like the stand in the entity case: a chunk at this level never
					// ticks its entities, so a second one would be a matter of how many tails the prologue took.
					var source = standing.updateAndGet(existing -> existing != null && !existing.isRemoved() ? existing
						: cow(level, chunk, held.ground(6, 6) + 1, 6));
					carried.set(source.getUUID());
					var staged = captureOrNull(level, ready.chunk(), List.of(source));
					if (staged == null) return;
					var settle = held.settle(staged, LIMITS);
					if (settle != HeldChunk.Settle.READY) {
						if (settle == HeldChunk.Settle.MOVED && held.exhausted()) problem.set(held.lastProblem());
						return;
					}
					snapshotBytes.set(staged);
					// The cow walks into the neighbouring chunk after the capture, so the level holds it there while the
					// snapshot still carries it here: the state every refusal in run 53059787030 was in.
					neighbour.set(new ChunkPos(chunk.x() + 1, chunk.z()));
					source.setPos(neighbour.get().getMinBlockX() + 8.5, source.getY(),
						neighbour.get().getMinBlockZ() + 8.5);
					// More than one slot differs, which is what sends this to the general step rather than the one-slot
					// one, and stone rather than gravel so no falling block keeps changing the chunk afterwards.
					level.setBlockAndUpdate(new BlockPos(chunk.getMinBlockX() + 4, held.ground(4, 4) + 1,
						chunk.getMinBlockZ() + 4), Blocks.DIRT.defaultBlockState());
					level.setBlockAndUpdate(new BlockPos(chunk.getMinBlockX() + 11, held.ground(11, 11) + 1,
						chunk.getMinBlockZ() + 11), Blocks.STONE.defaultBlockState());
				}
				// The anchor of the chunk that holds the copy, a hundred ticks either side of the boundary this snapshot
				// names, so the comparison has one unambiguous answer and the version never has to decide it. In the
				// unowned case that chunk has neither an anchor nor an owner, which is the state a release leaves.
				var installed = new SnapshotEntityRestore.Boundary(level.getGameTime() + (newer ? -100L : 100L), 0L);
				if (level.getGameTime() < reofferAt.get()) return;
				installThenVerify(level, chunk, snapshotBytes.get(), entitiesOf(level, chunk), result, pending,
					new SnapshotEntityRestore.Anchors() {
						@Override
						public java.util.Optional<SnapshotEntityRestore.Boundary> installedAt(ChunkPos position) {
							if (!position.equals(neighbour.get())) return java.util.Optional.empty();
							return owned ? java.util.Optional.of(installed) : java.util.Optional.empty();
						}

						@Override
						public boolean owns(ChunkPos position) {
							return !position.equals(neighbour.get()) || owned;
						}
					});
				if (result.get() == null) return;
				if (newer && retryableRefusal(result.get())) {
					// Production's rule for this refusal, which the intake applies: the chunk is dropped and the unit
					// stays offerable, and the real server offers the same state again at a later tick. The case drives
					// the install the same way instead of reading one tail as the verdict - the copy it moved is
					// registered by the entity manager on a later tick, so a later attempt can relocate it. A case that
					// never installs still fails: on the attempt bound here, and on the assertion in succeedWhen.
					lastOutcome.set(result.get().outcome().toString());
					if (attempts.incrementAndGet() >= MAX_REFUSAL_ATTEMPTS) {
						problem.set("the install refused " + attempts.get() + " attempts in a row, the last one "
							+ lastOutcome.get() + ", for a copy that is provably older; the cow is in "
							+ chunkOf(level, carried.get()));
						return;
					}
					result.set(null);
					pending.set(null);
					reofferAt.set(level.getGameTime() + REOFFER_TICKS);
					return;
				}
				if (!newer) {
					var held_copy = level.getEntity(carried.get());
					stillHeld.set(held_copy != null && held_copy.chunkPosition().equals(neighbour.get()));
					return;
				}
				if (!result.get().installed()) return;
				// The identity has to resolve to the chunk the snapshot carries it in, and the manager registers the
				// snapshot's copy on a later tick than the paused tail that created it, so this is asked every tail.
				var moved = level.getEntity(carried.get());
				if (moved == null || !moved.chunkPosition().equals(chunk)) return;
				movedAt.set("after " + tails.incrementAndGet() + " tails at " + moved.chunkPosition());
			} catch (RuntimeException failure) {
				problem.set(describe(failure));
			}
		});

		helper.succeedWhen(() -> {
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			var install = result.get();
			helper.assertTrue(install != null, "the install never reached a verdict");
			if (newer) {
				helper.assertTrue(install.installed(), "the install refused a copy it could prove older: "
					+ install.outcome() + " fields="
					+ differingOrNone(helper.getLevel(), held.position(), snapshotBytes.get()));
				helper.assertTrue(movedAt.get() != null,
					"the cow never reached the chunk the snapshot carries it in; it is in "
						+ chunkOf(helper.getLevel(), carried.get()));
			} else {
				helper.assertTrue(!install.installed(), "the install moved a copy it could not prove older");
				// The general step reports its own section refusals as REFUSED_UNVERIFIED, which is the same outcome the
				// client-gametest run named for this case: `snapshot refused chunk=1,0 reason=REFUSED_ENTITIES`.
				helper.assertTrue(install.outcome() == SubServerSnapshotInstall.Outcome.REFUSED_UNVERIFIED,
					"the refusal named another cause: " + install.outcome());
				helper.assertTrue(Boolean.TRUE.equals(stillHeld.get()),
					"the copy that was not provably older did not stay where it was; the cow is in "
						+ chunkOf(helper.getLevel(), carried.get()));
			}
		});
	}

	/** A cow standing at this offset in the chunk, which the snapshot will carry as the chunk's own entity. */
	private static net.minecraft.world.entity.Entity cow(ServerLevel level, ChunkPos chunk, int y, int offset) {
		var cow = net.minecraft.world.entity.EntityTypes.COW.create(level,
			net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
		cow.setPos(chunk.getMinBlockX() + offset + 0.5, y, chunk.getMinBlockZ() + offset + 0.5);
		level.addFreshEntity(cow);
		return cow;
	}

	/**
	 * Whether production treats this refusal as one a later attempt can clear: the chunk is dropped and the unit stays
	 * offerable, so the real server offers the same state again at a later tick. The two are a write that could not be
	 * verified, and a member whose copy the level knows but whose own lookup cannot find it yet.
	 */
	private static boolean retryableRefusal(SubServerSnapshotInstall.Result result) {
		return result.outcome() == SubServerSnapshotInstall.Outcome.REFUSED_UNVERIFIED
			|| result.outcome() == SubServerSnapshotInstall.Outcome.REFUSED_IDENTITY_UNREACHABLE;
	}

	/** Where the level holds an identity now, for a message: the question the refusal itself asks. */
	private static String chunkOf(ServerLevel level, UUID identity) {
		if (identity == null) return "<no identity was carried>";
		var found = level.getEntity(identity);
		return found == null ? "<not tracked by the level>" : found.chunkPosition().toString();
	}

	/**
	 * A player standing in the chunk being installed is not part of that chunk's entity set.
	 *
	 * <p>That is the rule the capture side applies, and the install has to apply it in every list it builds for a chunk:
	 * the entities handed to the install, the entities the chunk is taken to hold when the install decides what leaves,
	 * the entities it recaptures to compare with the snapshot, and the deferred verification's own list. The replace step
	 * also filters the caller's list itself, which the second case below proves directly. A destination's own player is a real entity in
	 * its level - the child the client is connected to holds one - so an install of the chunk it stands in meets it. If
	 * the row is counted, the comparison fails against a snapshot that can never carry a player and the chunk is refused;
	 * if it is listed among the entities that leave, the install discards the player the destination is connected to.
	 * This case asserts the outcome that says neither happened: the install commits, and the player is still there.
	 */
	@GameTest(maxTicks = VERDICT_TICKS)
	public void aPlayerStandingInTheChunkIsLeftInTheLevelByTheInstall(GameTestHelper helper) {
		var held = HeldChunk.of(helper);
		var result = new AtomicReference<SubServerSnapshotInstall.Result>();
		var pending = new AtomicReference<SubServerSnapshotInstall.Pending>();
		var snapshotBytes = new AtomicReference<byte[]>();
		var problem = new AtomicReference<String>();
		var tick = new AtomicInteger();
		var standing = new AtomicReference<net.minecraft.server.level.ServerPlayer>();
		var playerId = new AtomicReference<UUID>();
		var keptAt = new AtomicReference<String>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (problem.get() != null || (result.get() != null && keptAt.get() != null)) return;
			if (tick.incrementAndGet() > VERDICT_TICKS - 10) {
				problem.set("the install never settled with the player still in the chunk: install="
					+ (result.get() == null ? "none" : result.get().outcome()) + " player="
					+ (playerId.get() == null ? "none" : String.valueOf(helper.getLevel().getEntity(playerId.get()))));
				return;
			}
			try {
				var level = helper.getLevel();
				var ready = held.at(level);
				if (ready.problem() != null) problem.set(ready.problem());
				if (ready.chunk() == null) return;
				var chunk = ready.chunk().getPos();
				if (snapshotBytes.get() == null) {
					// The destination's own player, standing in the chunk: one player for the whole prologue, because a
					// chunk at this level never ticks its entities and a second one would be a matter of how many tails
					// the prologue took.
					var player = standing.updateAndGet(existing -> existing != null && !existing.isRemoved() ? existing
						: childPlayer(helper, chunk, held.ground(6, 6) + 1, 6, INSTALL_PLAYER_ID));
					playerId.set(player.getUUID());
					// The snapshot is taken the way the source takes it, which never carries a player: the chunk's own
					// entities are the ones the capture side reports, and that set excludes players.
					var staged = captureOrNull(level, ready.chunk(), entitiesOf(level, chunk));
					if (staged == null) return;
					var settle = held.settle(staged, LIMITS);
					if (settle != HeldChunk.Settle.READY) {
						if (settle == HeldChunk.Settle.MOVED && held.exhausted()) problem.set(held.lastProblem());
						return;
					}
					snapshotBytes.set(staged);
					// More than one slot differs, which is what sends this to the general step rather than the one-slot
					// one, and stone rather than gravel so no falling block keeps changing the chunk afterwards.
					level.setBlockAndUpdate(new BlockPos(chunk.getMinBlockX() + 4, held.ground(4, 4) + 1,
						chunk.getMinBlockZ() + 4), Blocks.DIRT.defaultBlockState());
					level.setBlockAndUpdate(new BlockPos(chunk.getMinBlockX() + 11, held.ground(11, 11) + 1,
						chunk.getMinBlockZ() + 11), Blocks.STONE.defaultBlockState());
				}
				// The install is handed the list *with* the player in it, which an unfiltered caller would pass: the install
				// filters its own argument at the entry, so this still commits and still leaves the player, and that is what
				// pins the entry filter. The capture above cannot be given the same list - the capture writes each entity
				// through the adapter, which refuses a player row - which is why the two lists differ.
				installThenVerify(level, chunk, snapshotBytes.get(), entitiesIncludingPlayers(level, chunk), result,
					pending);
				if (result.get() == null) return;
				// The player is asked for on every tail after the verdict: a child-side player is registered and tracked
				// the moment it is added, but the level keeps ticking and a player that leaves is not this case's claim.
				var still = level.getEntity(playerId.get());
				if (still == null || still.isRemoved() || !still.chunkPosition().equals(chunk)) return;
				keptAt.set("after the install at " + still.chunkPosition());
			} catch (RuntimeException failure) {
				problem.set(describe(failure));
			}
		});
		helper.succeedWhen(() -> {
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			var install = result.get();
			helper.assertTrue(install != null, "the install never reached a verdict");
			helper.assertTrue(install.installed(), "the install refused a chunk a player stood in: " + install.outcome()
				+ " fields=" + differingOrNone(helper.getLevel(), held.position(), snapshotBytes.get()));
			helper.assertTrue(INSTALL_PLAYER_ID.equals(playerId.get()),
				"the case made a player under another identity: " + playerId.get());
			helper.assertTrue(keptAt.get() != null, "the player the destination is connected to is not in the chunk any"
				+ " more: " + (playerId.get() == null ? "no player was made"
					: String.valueOf(helper.getLevel().getEntity(playerId.get()))));
		});
	}

	/**
	 * The defensive filter at its own seam: the replace step is handed a caller's list that contains the destination's
	 * own player, and must neither remove nor replace that player.
	 *
	 * <p>This cannot be proven through an install: the install filters its own argument at the entry, so the replace step
	 * is never handed a player and its filter would go unexercised. So the step is called directly, at the paused tail it
	 * requires, with a snapshot that carries one non-player entity and a list that carries that entity and the player.
	 */
	@GameTest(maxTicks = VERDICT_TICKS)
	public void theReplaceStepKeepsTheDestinationsPlayerOutOfWhatLeaves(GameTestHelper helper) {
		var held = HeldChunk.of(helper);
		var outcome = new AtomicReference<String>("not run");
		var problem = new AtomicReference<String>();
		var tick = new AtomicInteger();
		var done = new AtomicBoolean();
		var snapshotBytes = new AtomicReference<byte[]>();
		var carried = new AtomicReference<UUID>();
		var playerId = new AtomicReference<UUID>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (done.get() || problem.get() != null) return;
			if (tick.incrementAndGet() > VERDICT_TICKS - 10) {
				problem.set("the replace never reached a verdict: " + outcome.get());
				return;
			}
			try {
				var level = helper.getLevel();
				var ready = held.at(level);
				if (ready.problem() != null) problem.set(ready.problem());
				if (ready.chunk() == null) return;
				var chunk = ready.chunk().getPos();
				if (snapshotBytes.get() == null) {
					// One cow and one player for the whole prologue: a chunk at this level never ticks its entities, so a
					// second pair would be a matter of how many tails the prologue took.
					if (carried.get() == null) {
						carried.set(cow(level, chunk, held.ground(6, 6) + 1, 6).getUUID());
						playerId.set(childPlayer(helper, chunk, held.ground(9, 9) + 1, 9, SEAM_PLAYER_ID).getUUID());
					}
					var cow = level.getEntity(carried.get());
					if (cow == null) return;
					var staged = captureOrNull(level, ready.chunk(), List.of(cow));
					if (staged == null) return;
					var settle = held.settle(staged, LIMITS);
					if (settle != HeldChunk.Settle.READY) {
						if (settle == HeldChunk.Settle.MOVED && held.exhausted()) problem.set(held.lastProblem());
						return;
					}
					snapshotBytes.set(staged);
					return;
				}
				var root = SnapshotAdapter.decodeRoot(snapshotBytes.get(), LIMITS, level.dimension().identifier(), chunk);
				var unit = new TransferUnit(level.dimension().identifier(), Set.of(chunk));
				var batch = SnapshotEnvelopeBatch.stage(unit, List.of(new SnapshotEnvelopeBatch.Envelope(chunk,
					level.getGameTime(), 1L, GENERATION, root)));
				// The caller's list carries the player on purpose: the replace step filters it itself, which is the only
				// thing standing between an unfiltered caller and the destination's own player leaving the level.
				var result = gladiatorsarius.coworld.common.hash.SnapshotEntityRestore.replaceAtPausedTickTail(level, chunk,
					batch, entitiesIncludingPlayers(level, chunk));
				outcome.set(result.outcome().name());
				var player = level.getEntity(playerId.get());
				var snapshotEntity = level.getEntity(carried.get());
				done.set(true);
				if (!result.replaced()) {
					problem.set("the replace refused: " + result.outcome() + " " + result.detail());
					return;
				}
				if (snapshotEntity == null || !snapshotEntity.chunkPosition().equals(chunk)) {
					problem.set("the snapshot's own entity is not in the chunk: " + snapshotEntity);
					return;
				}
				if (player == null || player.isRemoved() || !player.chunkPosition().equals(chunk)) {
					problem.set("the destination's own player did not survive the replace: " + player);
				}
			} catch (RuntimeException failure) {
				problem.set(describe(failure));
			}
		});
		helper.succeedWhen(() -> {
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			helper.assertTrue(SEAM_PLAYER_ID.equals(playerId.get()),
				"the case made a player under another identity: " + playerId.get());
			helper.assertTrue(done.get(), "the replace never ran: " + outcome.get());
		});
	}

	/**
	 * The destination's own player, made the way a child makes one for someone who is not connected to it, standing in
	 * this chunk. Its own id, because two cases adding a player with one id is a duplicate identity rather than a
	 * statement about the install.
	 */
	private static net.minecraft.server.level.ServerPlayer childPlayer(GameTestHelper helper, ChunkPos chunk, int y,
			int offset, UUID playerId) {
		var source = gladiatorsarius.coworld.server.playerborder.GametestPlayers.unregistered(helper);
		var state = new gladiatorsarius.coworld.server.playerborder.ServerPlayerTarget(source).state();
		var player = gladiatorsarius.coworld.server.playerborder.ChildSidePlayer.spawn(helper.getLevel(),
			transferOf(state, playerId)).orElseThrow();
		player.setPos(chunk.getMinBlockX() + offset + 0.5, y, chunk.getMinBlockZ() + offset + 0.5);
		return player;
	}

	/**
	 * The transfer that makes a child-side player with the caller's identity. The identity is the caller's because two
	 * cases that spawn a player under one id are a duplicate identity rather than a statement about the code: the second
	 * spawn is refused and the case reads back the first case's player, in another chunk.
	 */
	private static gladiatorsarius.coworld.common.protocol.PlayerStatePackets.Transfer transferOf(
			gladiatorsarius.coworld.server.playerborder.PlayerStateRead.State state, UUID playerId) {
		return new gladiatorsarius.coworld.common.protocol.PlayerStatePackets.Transfer(playerId,
			new UUID(0, playerId.getLeastSignificantBits() + 1), 40L,
			net.minecraft.resources.Identifier.withDefaultNamespace("overworld"),
			state.velocityX(), state.velocityY(), state.velocityZ(), 1L, false, playerBytes(state.savedData()),
			playerBytes(state.cursorStack()));
	}

	private static byte[] playerBytes(net.minecraft.nbt.CompoundTag tag) {
		var bytes = new java.io.ByteArrayOutputStream();
		try (var out = new java.io.DataOutputStream(bytes)) {
			net.minecraft.nbt.NbtIo.write(tag, out);
		} catch (java.io.IOException failure) {
			throw new IllegalStateException("the player state did not write", failure);
		}
		return bytes.toByteArray();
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
				if (phase.get() == 1) {
					// A later tail: settle every case whose install has published its light, and leave the rest pending
					// for the next tail. Settling on one fixed tail made the test pass or fail on how busy the runner was.
					var settled = new ArrayList<String>();
					for (var entry : pending.entrySet()) {
						var verdict = entry.getValue().get();
						if (verdict == null) continue;
						seen.put(entry.getKey(), verdict);
						settled.add(entry.getKey());
					}
					for (String label : settled) pending.remove(label);
				} else {
					// The verification case is handed another chunk's capture, and a capture can meet the publication
					// gate: that is a tail to try again at, not a failure of this test. Taking it here rather than
					// inside the case list keeps the whole prologue to one attempt per tail.
					var elsewhere = captureOrNull(level, level.getChunk(base.x(), base.z()), List.of());
					if (elsewhere == null) return;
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
						new Case("block_events", new ChunkPos(base.x() + 7, base.z() + 4), false,
							root -> root.getCompound("extra").orElseThrow().getList("block_events").orElseThrow()
								.add(unknownBlockEvent(new BlockPos((base.x() + 7) * 16 + 4, 70, (base.z() + 4) * 16 + 4))),
							null),
						new Case("verification", new ChunkPos(base.x() + 6, base.z() + 4), false, root -> { },
							elsewhere));
					for (var one : cases) {
						Refusal refusal;
						try {
							refusal = installWith(level, one.position(), one.withEntity(), one.damage(),
								one.wantedOverride());
						} catch (PublishedLightGate.Busy busy) {
							// A case captures the chunk it is about to install into, and that capture reads this column's
							// published light, so it can meet the publication gate exactly as the prologue's capture can.
							// That is the same one-shot refusal the rest of this case retries at a later tail; the whole
							// prologue is retried because a case's fixture writes its chunk before the install reads it.
							return;
						}
						seen.put(one.label(), refusal.outcome());
						if (refusal.settle() != null) pending.put(one.label(), refusal.settle());
					}
					// Only a prologue that reached the end has every case in `seen`: a tail that returned above has to
					// run it again rather than settle a half-filled map.
					phase.set(1);
				}
				var line = new StringBuilder();
				for (var entry : seen.entrySet()) {
					line.append(entry.getKey()).append('=').append(entry.getValue()).append(' ');
				}
				if (pending.isEmpty()) outcomes.set(line.toString());
			} catch (RuntimeException failure) {
				problem.set(describe(failure));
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
				"block_events=REFUSED_BLOCK_EVENTS", "verification=REFUSED_VERIFICATION")) {
				helper.assertTrue(seen.contains(expected), "expected " + expected + " in: " + seen);
			}
		});
	}

	/**
	 * A tick's whole slot set is written, or none of it is. The read-only verifier is the one thing that can fail after
	 * the writes, so this throws from it and reads both cells back: a set that kept its first write would leave the
	 * chunk holding a state no producer ever produced, which is the failure the rollback exists for.
	 */
	@GameTest
	public void aRefusedMultiSlotRestorePutsEverySlotBack(GameTestHelper helper) {
		var base = helper.absolutePos(new BlockPos(2, 1, 2));
		var position = new ChunkPos(base.getX() >> 4, base.getZ() >> 4);
		var outcome = new AtomicReference<String>("not run");
		var problem = new AtomicReference<String>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!"not run".equals(outcome.get()) || problem.get() != null) return;
			var level = helper.getLevel();
			try {
				var chunk = level.getChunk(position.x(), position.z());
				int y = ground(level, position, 4) - 3;
				var first = new BlockPos(position.getMinBlockX() + 4, y, position.getMinBlockZ() + 4);
				var second = new BlockPos(position.getMinBlockX() + 6, y, position.getMinBlockZ() + 6);
				var stone = Blocks.STONE.defaultBlockState();
				// Both cells start as the state the caller will claim they held, so the restore's own old-state check
				// passes and the refusal below can only come from the verifier.
				level.setBlock(first, stone, 3);
				level.setBlock(second, stone, 3);
				var source = ChunkSnapshotCapture.captureAtTickTail(level, chunk, level.getGameTime(), List.of(),
					partitions(position));
				var root = SnapshotAdapter.decodeRoot(source, LIMITS, level.dimension().identifier(), position);
				var blocks = root.getList("blocks").orElseThrow();
				for (var cell : List.of(first, second)) {
					BlockSectionFormat.setState(blocks, (cell.getY() >> 4) << 4,
						BlockSectionFormat.cellIndex(cell.getX() & 15, cell.getY() & 15, cell.getZ() & 15),
						"minecraft:andesite", new CompoundTag());
				}
				var unit = new TransferUnit(level.dimension().identifier(), Set.of(position));
				var batch = SnapshotEnvelopeBatch.stage(unit, List.of(new SnapshotEnvelopeBatch.Envelope(position,
					level.getGameTime(), 1, GENERATION, root)));
				try {
					ResidentChunkBlockRestore.replaceAtPausedTickTail(level, chunk, Map.of(first, stone, second, stone),
						batch, () -> {
							throw new IllegalStateException("refused for the rollback test");
						});
					problem.set("the restore accepted a verifier that refused");
					return;
				} catch (IllegalStateException rolledBack) {
					if (!String.valueOf(rolledBack.getMessage()).contains("rolled back")) {
						problem.set("the restore failed without rolling back: " + rolledBack);
						return;
					}
				}
				if (chunk.getBlockState(first) != stone || chunk.getBlockState(second) != stone) {
					problem.set("a slot kept its write: first=" + chunk.getBlockState(first) + " second="
						+ chunk.getBlockState(second));
					return;
				}
				outcome.set("both slots were put back");
			} catch (PublishedLightGate.Busy busy) {
				// The engine's worker held the publication while this tail read it. That is the gate's expected
				// one-shot refusal and every other caller retries it at a later tail, so this one does too instead of
				// calling a busy engine a failure: writing the two cells above queues light for this column, and the
				// capture right after it races that publication.
				return;
			} catch (RuntimeException failed) {
				problem.set(failed.getClass().getName() + ": " + failed.getMessage());
			}
		});
		helper.succeedWhen(() -> {
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			helper.assertTrue("both slots were put back".equals(outcome.get()),
				"the restore never ran: " + outcome.get());
		});
	}

	/**
	 * The boundary block-event section refuses a row that names a block the registry does not hold, and the refusal
	 * leaves the live queue as it found it: the section stages before it writes, so a rejected row never reaches the
	 * level's own queue and the event the fixture raised is still pending afterwards, unchanged.
	 */
	@GameTest
	public void aBlockEventRowNamingAnUnknownBlockIsRefused(GameTestHelper helper) {
		var base = helper.absolutePos(new BlockPos(2, 1, 2));
		var position = new ChunkPos(base.getX() >> 4, base.getZ() >> 4);
		var outcome = new AtomicReference<String>("not run");
		var problem = new AtomicReference<String>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!"not run".equals(outcome.get()) || problem.get() != null) return;
			var level = helper.getLevel();
			try {
				var target = new BlockPos(position.getMinBlockX() + 4, ground(level, position, 4) + 1,
					position.getMinBlockZ() + 4);
				// blockEvent returns void on 26.3; the capture below proves the event is queued.
				level.blockEvent(target, Blocks.STONE, 7, 9);
				// The reason, not only the outcome: the section's own decoder rejects the row by name, so the test
				// calls it on the same damaged root the install will read.
				var chunk = level.getChunk(position.x(), position.z());
				var partitions = partitions(position);
				var source = ChunkSnapshotCapture.captureAtTickTail(level, chunk, level.getGameTime(), List.of(),
					partitions);
				var damaged = SnapshotAdapter.decodeRoot(source, LIMITS, level.dimension().identifier(), position);
				damaged.getCompound("extra").orElseThrow().getList("block_events").orElseThrow()
					.add(unknownBlockEvent(target));
				var unit = new TransferUnit(level.dimension().identifier(), Set.of(position));
				var batch = SnapshotEnvelopeBatch.stage(unit, List.of(new SnapshotEnvelopeBatch.Envelope(position,
					level.getGameTime(), 1, GENERATION, damaged)));
				try {
					BlockEventCapture.replaceAtPausedTickTail(level, chunk, batch);
					problem.set("the block-event section accepted a row naming an unknown block");
					return;
				} catch (RuntimeException refused) {
					if (!String.valueOf(refused.getMessage()).contains("unknown block event")) {
						problem.set("the block-event section refused for another reason: " + refused);
						return;
					}
				}
				var refusal = installWith(level, position, false, root -> {
					var events = root.getCompound("extra").orElseThrow().getList("block_events").orElseThrow();
					events.add(unknownBlockEvent(target));
				}, null);
				if (refusal.outcome() != ResidentChunkGeneralInstall.Outcome.REFUSED_BLOCK_EVENTS) {
					problem.set("the install answered " + refusal.outcome());
					return;
				}
				var after = SnapshotAdapter.decodeRoot(capture(level, chunk, java.util.List.of()), LIMITS,
					level.dimension().identifier(), position);
				var kept = after.getCompound("extra").orElseThrow().getList("block_events").orElseThrow();
				boolean present = false;
				for (Tag tag : kept) {
					if (sameEvent((CompoundTag) tag, target)) {
						present = true;
						break;
					}
				}
				outcome.set(present ? "ok" : "the fixture's event is not in the queue after the refusal: " + kept);
			} catch (PublishedLightGate.Busy busy) {
				// The engine's worker held the publication while this tail read it: the gate's expected one-shot
				// refusal, which every caller retries at a later tail rather than reporting as a failure.
				return;
			} catch (RuntimeException failure) {
				problem.set(failure.toString());
			}
		});

		helper.succeedWhen(() -> {
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			helper.assertTrue("ok".equals(outcome.get()), "block event refusal: " + outcome.get());
		});
	}

	/** A row the registry cannot resolve, with the six keys a block-event row carries. */
	private static CompoundTag unknownBlockEvent(BlockPos target) {
		var row = new CompoundTag();
		row.putInt("x", target.getX());
		row.putInt("y", target.getY());
		row.putInt("z", target.getZ());
		row.putString("block", "coworld:not_a_block");
		row.putInt("param_a", 7);
		row.putInt("param_b", 9);
		return row;
	}

	/** The fixture's own event: stone at {@code target}, params 7 and 9. */
	private static boolean sameEvent(CompoundTag row, BlockPos target) {
		return row.getInt("x").orElse(Integer.MIN_VALUE) == target.getX()
			&& row.getInt("y").orElse(Integer.MIN_VALUE) == target.getY()
			&& row.getInt("z").orElse(Integer.MIN_VALUE) == target.getZ()
			&& "minecraft:stone".equals(row.getString("block").orElse(""))
			&& row.getInt("param_a").orElse(Integer.MIN_VALUE) == 7
			&& row.getInt("param_b").orElse(Integer.MIN_VALUE) == 9;
	}

	/** Whether the captured rows hold any row at this position, whatever block and parameters it names. */
	private static boolean anyRowAt(ListTag rows, BlockPos target) {
		for (Tag tag : rows) {
			if (!(tag instanceof CompoundTag row)) continue;
			if (row.getInt("x").orElse(Integer.MIN_VALUE) == target.getX()
				&& row.getInt("y").orElse(Integer.MIN_VALUE) == target.getY()
				&& row.getInt("z").orElse(Integer.MIN_VALUE) == target.getZ()) {
				return true;
			}
		}
		return false;
	}

	/**
	 * The boundary block-event section installs what the unit carried: the source queues one event, and at the install
	 * tail the destination's queue is the snapshot's own rows, with the carried row present and a row only the
	 * destination held gone.
	 *
	 * <p>Compared at the install tail rather than after it, because the queue is level-global and dispatches on the next
	 * tick: a row installed here is the level's own work from that tick on, so a capture after the dispatch says what the
	 * level did with the row, not what the install carried. The row the destination holds and the snapshot does not is
	 * what makes this a proof of replacement: an install that added nothing would leave that row in place.
	 *
	 * <p>The case opens its step through {@link SnapshotTails}, because the source capture is the one read here the
	 * level can refuse: the engine publishing the column's light, or the publication moving under the read. A refused
	 * capture is a tail to ask again at, not this case's answer. The row has to be in the queue the capture reads, so
	 * each attempt queues its own: a queued event dispatches with the next tick, so the row a declined attempt queued is
	 * gone by the tail the case reads at.
	 */
	@GameTest(maxTicks = VERDICT_TICKS)
	public void aQueuedBlockEventReachesTheDestination(GameTestHelper helper) {
		var base = helper.absolutePos(new BlockPos(2, 1, 2));
		var position = new ChunkPos(base.getX() >> 4, base.getZ() >> 4);
		var outcome = new AtomicReference<String>("not run");
		var problem = new AtomicReference<String>();
		var replaced = new AtomicBoolean();
		var settle = new AtomicReference<java.util.function.Supplier<ResidentChunkGeneralInstall.Outcome>>();
		var probe = SnapshotTails.open(helper.getLevel(), VERDICT_TICKS - 20, level -> {
			// The case has its answer once it recorded one: an install verdict, or a failure it will report.
			if (problem.get() != null || !"not run".equals(outcome.get())) return true;
			try {
				if (settle.get() == null) {
					var chunk = level.getChunk(position.x(), position.z());
					var partitions = partitions(position);
					var at = new BlockPos(position.getMinBlockX() + 4, ground(level, position, 4) + 1,
						position.getMinBlockZ() + 4);
					var stale = new BlockPos(position.getMinBlockX() + 12, ground(level, position, 12) + 1,
						position.getMinBlockZ() + 12);
					level.blockEvent(at, Blocks.STONE, 7, 9);
					byte[] source;
					try {
						source = ChunkSnapshotCapture.captureAtTickTail(level, chunk, level.getGameTime(), List.of(),
							partitions);
					} catch (PublishedLightGate.Busy declined) {
						// A read this tail could not take is not a verdict: the next quiet tail queues its own row and
						// asks again.
						return false;
					}
					var root = SnapshotAdapter.decodeRoot(source, LIMITS, level.dimension().identifier(), position);
					var queued = root.getCompound("extra").orElseThrow().getList("block_events").orElseThrow();
					if (!anyRowAt(queued, at)) {
						outcome.set("the source capture lost the queued row: " + queued);
						return true;
					}
					// Queued after the capture, so the snapshot does not carry it: the install has to replace this
					// chunk's rows with the snapshot's, not add the snapshot's to what the destination already holds.
					level.blockEvent(stale, Blocks.STONE, 1, 2);
					var unit = new TransferUnit(level.dimension().identifier(), Set.of(position));
					var refusal = ResidentChunkGeneralInstall.installAtPausedTickTail(level, chunk, root, source,
						SnapshotEnvelopeBatch.stage(unit, List.of(new SnapshotEnvelopeBatch.Envelope(position,
							level.getGameTime(), 1, GENERATION, root))), LIMITS, List.of(), partitions);
					if (refusal != ResidentChunkGeneralInstall.Outcome.PENDING_VERIFICATION) {
						outcome.set(refusal.name());
						return true;
					}
					// The same tail, before the level dispatches anything: this is the destination's own queue. The
					// read leaves the light out, the way the install's own tail comparison does: the install has just
					// queued its sections, and a read that includes the light can meet the engine's publication gate,
					// which refuses the read rather than the section this compares.
					var after = CanonicalReader.decodeRoot(ChunkSnapshotCapture.captureAtTickTailWithoutPublishedLight(
						level, chunk, level.getGameTime(), List.of(), partitions), LIMITS);
					var kept = after.getCompound("extra").orElseThrow().getList("block_events").orElseThrow();
					if (!anyRowAt(kept, at)) {
						outcome.set("the destination queue lost the row: " + kept);
						return true;
					}
					if (anyRowAt(kept, stale)) {
						outcome.set("the destination's own row survived the install: " + kept);
						return true;
					}
					replaced.set(true);
					settle.set(() -> ResidentChunkGeneralInstall.verifyAtPausedTickTail(level, chunk, root, source,
						SnapshotEnvelopeBatch.stage(unit, List.of(new SnapshotEnvelopeBatch.Envelope(position,
							level.getGameTime(), 1, GENERATION, root))), LIMITS, List.of(), partitions));
					// The install wrote the chunk and queued its light; the verdict comes at a later tail.
					return false;
				}
				var verdict = settle.get().get();
				if (verdict == null) return false;
				if (verdict != ResidentChunkGeneralInstall.Outcome.INSTALLED) {
					outcome.set(verdict.name());
					return true;
				}
				outcome.set("INSTALLED");
				return true;
			} catch (RuntimeException failure) {
				problem.set(failure.toString());
				return true;
			}
		});

		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			helper.assertTrue(replaced.get(), "the install never replaced the queue: " + outcome.get());
			helper.assertTrue("INSTALLED".equals(outcome.get()), "block event install: " + outcome.get());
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

	/**
	 * The failure and the frames it came from, which is what a tick callback can say about it: the callback's own
	 * stack is the tick loop's and names nothing useful.
	 */
	private static String describe(RuntimeException failure) {
		var where = new StringBuilder();
		var frames = failure.getStackTrace();
		for (int index = 0; index < Math.min(3, frames.length); index++) where.append(" at ").append(frames[index]);
		return failure.getClass().getName() + ": " + failure.getMessage() + where;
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
	 */
	private static void installThenVerify(ServerLevel level, ChunkPos chunk, byte[] source,
			java.util.List<? extends net.minecraft.world.entity.Entity> entities,
			AtomicReference<SubServerSnapshotInstall.Result> result,
			AtomicReference<SubServerSnapshotInstall.Pending> pending) {
		installThenVerify(level, chunk, source, entities, result, pending, SnapshotEntityRestore.Anchors.NONE);
	}

	/** The same install, with the boundary this level installed each chunk at, for a copy held in another chunk. */
	private static void installThenVerify(ServerLevel level, ChunkPos chunk, byte[] source,
			java.util.List<? extends net.minecraft.world.entity.Entity> entities,
			AtomicReference<SubServerSnapshotInstall.Result> result,
			AtomicReference<SubServerSnapshotInstall.Pending> pending, SnapshotEntityRestore.Anchors anchors) {
		installThenVerify(level, chunk, source, entities, result, pending, anchors, java.util.List.of());
	}

	/** The same install, with the unit's member identities the snapshot names. */
	private static void installThenVerify(ServerLevel level, ChunkPos chunk, byte[] source,
			java.util.List<? extends net.minecraft.world.entity.Entity> entities,
			AtomicReference<SubServerSnapshotInstall.Result> result,
			AtomicReference<SubServerSnapshotInstall.Pending> pending, SnapshotEntityRestore.Anchors anchors,
			java.util.List<UUID> members) {
		if (result.get() != null) return;
		if (pending.get() == null) {
			var install = SubServerSnapshotInstall.install(level, SubServerSnapshotInstall.ownership(owning(chunk, GENERATION)),
				snapshot(level, chunk, source, members), new ChunkCatchUpSession(UUID.randomUUID()), LIMITS, entities,
				new SubServerChunkRandoms(), anchors);
			if (install.awaitsVerification()) {
				pending.set(install.pending());
				return;
			}
			if (install.deferredBeforeReading()) {
				// The install's own first capture met a section the engine has not published, so nothing was written:
				// the next tail offers the same snapshot again.
				return;
			}
			result.set(install);
			return;
		}
		var verified = SubServerSnapshotInstall.verify(level, pending.get());
		if (!verified.awaitsVerification()) {
			result.set(verified);
		}
	}

	/**
	 * The chunk's entities, including the stands this fixture placed: an entity added at a paused tail is handed to the
	 * entity manager, which does not run for a chunk at this level, so the level's own lookup can miss it in the same
	 * tail. The install has to be told about them, or it leaves them in place.
	 */
	private static List<? extends net.minecraft.world.entity.Entity> withStands(ServerLevel level, ChunkPos position,
			net.minecraft.world.entity.Entity... stands) {
		var entities = new java.util.ArrayList<net.minecraft.world.entity.Entity>(entitiesOf(level, position));
		for (var stand : stands) {
			if (stand == null || stand.isRemoved()) continue;
			boolean known = entities.stream().anyMatch(entity -> entity.getUUID().equals(stand.getUUID()));
			if (!known) entities.add(stand);
		}
		return entities;
	}

	/**
	 * The same entities with the destination's own player left in, which is what an unfiltered caller would hand the
	 * install. Only the install's own argument uses this: the capture rejects a player row, and the point of the case is
	 * that the replace step filters the caller's list rather than trusting it.
	 */
	private static List<? extends net.minecraft.world.entity.Entity> entitiesIncludingPlayers(ServerLevel level,
			ChunkPos position) {
		return level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(
			net.minecraft.world.entity.Entity.class), entity -> entity.chunkPosition().equals(position));
	}

	/**
	 * The entities the destination chunk holds now, which a capture and the install both compare as part of it.
	 *
	 * <p>A player is not one of them, which is the rule the production capture applies ({@code ServerChunkEntities})
	 * and the reason a snapshot never carries one. A fixture that listed the destination's own player here would hand
	 * the capture a row the adapter refuses to save, and the case would refuse as {@code REFUSED_ENTITIES} for its own
	 * construction rather than for the code it means to test.
	 */
	private static List<? extends net.minecraft.world.entity.Entity> entitiesOf(ServerLevel level,
			ChunkPos position) {
		return level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(
			net.minecraft.world.entity.Entity.class), entity -> entity.chunkPosition().equals(position)
				&& !(entity instanceof net.minecraft.world.entity.player.Player));
	}

	/**
	 * A capture, or null when this tail cannot read the light: the engine's worker holds the publication gate, a
	 * section this column queued has not been published, or the publication moved under the read. All three are a tail
	 * to try again at, not a failure of the test, and the tick callbacks retry on the next tick when this answers null.
	 * What is retried is a read: the capture queues no light and writes nothing, which is what makes the retry legal
	 * beside a publication.
	 */
	private static byte[] captureOrNull(ServerLevel level, LevelChunk chunk,
			java.util.List<? extends net.minecraft.world.entity.Entity> entities) {
		try {
			return capture(level, chunk, entities);
		} catch (PublishedLightGate.Busy busy) {
			return null;
		}
	}

	/**
	 * A comparison for a failure message, which is only read when an assertion fails. The capture it needs can meet a
	 * publication in progress, and a message is not the place to turn that into a second, misleading failure.
	 */
	private static List<String> differingOrNone(ServerLevel level, ChunkPos position, byte[] wanted) {
		var recaptured = captureOrNull(level, level.getChunk(position.x(), position.z()),
			entitiesOf(level, position));
		if (recaptured == null) return List.of("<a publication was in progress>");
		return ResidentChunkGeneralInstall.differingFieldsAsInstalled(level, recaptured, wanted, LIMITS);
	}

	/**
	 * The verdict's own question, asked of the live level rather than of two captures: the engine has published the
	 * snapshot's light for the sections the snapshot carries, and the chunk's light-correct flag is the snapshot's.
	 * That is the rule the install's verdict applies, so the fixture does not need a second, looser parse of its own.
	 */
	private static List<String> verdictTail(ServerLevel level, ChunkPos position, byte[] snapshot) {
		var extra = CanonicalReader.decodeRoot(snapshot, LIMITS).getCompound("extra").orElseThrow();
		var differing = new java.util.ArrayList<String>();
		var publication = ResidentChunkLightBoundary.publication(level, position,
			extra.getList("light").orElseThrow());
		if (publication == ResidentChunkLightBoundary.Publication.QUEUED) {
			// The engine has not published the snapshot's light yet: a later tail owns this question, and the deadline
			// is what reports a light that never arrives.
			return null;
		}
		if (publication != ResidentChunkLightBoundary.Publication.PUBLISHED) {
			differing.add("the engine's light is " + publication);
		}
		var flag = extra.get("light_correct");
		boolean expected = flag instanceof net.minecraft.nbt.ByteTag correct && correct.value() != 0;
		if (level.getChunk(position.x(), position.z()).isLightCorrect() != expected) {
			differing.add("extra.light_correct");
		}
		return differing;
	}

	/**
	 * The entity rows, in the words a failure message needs: the field list cannot carry them, because the comparison
	 * behind it substitutes the capture's own entity rows into the snapshot, so an entity-only difference reports no
	 * field at all. A refusal that says {@code fields=[]} has to say this instead.
	 */
	private static String entityRows(ServerLevel level, ChunkPos position, byte[] wanted, UUID prologue,
			UUID destination) {
		var captured = entitiesOf(level, position).stream()
			.map(entity -> entity.getUUID() + "/" + entity.getType().toString() + "/removed=" + entity.isRemoved())
			.sorted()
			.toList();
		var rows = wanted == null ? null
			: CanonicalReader.decodeRoot(wanted, LIMITS).getList("entities").orElse(null);
		var expected = rows == null ? -1 : rows.size();
		var snapshot = new java.util.ArrayList<String>();
		if (rows != null) {
			for (int index = 0; index < rows.size(); index++) {
				rows.getCompound(index).ifPresent(row -> snapshot.add(String.valueOf(row.get("uuid"))));
			}
		}
		return "entities expected=" + expected + " captured=" + captured.size() + " " + captured
			+ " prologue=" + prologue + " destination=" + destination + " snapshot=" + snapshot;
	}

	/** The capture a fixture takes, on the chunk its hold already handed it. */
	private static byte[] capture(ServerLevel level, LevelChunk chunk,
			java.util.List<? extends net.minecraft.world.entity.Entity> entities) {
		var position = chunk.getPos();
		var partitions = new RngCapture.Partitions();
		var random = new LegacyRandomSource(42);
		partitions.install(position, new RngCapture.PartitionState(RngCapture.capture(random).orElseThrow(), 0));
		return ChunkSnapshotCapture.captureAtTickTail(level, chunk, level.getGameTime(), entities, partitions);
	}

	private static Snapshot snapshot(ServerLevel level, ChunkPos position, byte[] bytes) {
		return snapshot(level, position, bytes, java.util.List.of());
	}

	/** The same snapshot, naming the member identities its unit carries. */
	private static Snapshot snapshot(ServerLevel level, ChunkPos position, byte[] bytes, java.util.List<UUID> members) {
		return new Snapshot(new UUID(0L, 0xAA), level.dimension().identifier(), position.x(), position.z(),
			level.getGameTime(), 1, GENERATION, bytes, members);
	}

	/**
	 * The references a handover cannot carry are taken out before anything is created, and the install still reaches
	 * its verdict: a mob whose saved target names an entity the unit does not carry and the destination does not hold
	 * comes back without that target, and the recapture compares equal because the snapshot was pruned the same way.
	 *
	 * <p>This is the case the rejected shape failed: dropping the reference at restore time left the snapshot's row
	 * carrying a target the destination's row did not, and the entity comparison refused one step later - after the
	 * removal and the adds, which is worse than refusing up front.
	 */
	@GameTest(maxTicks = VERDICT_TICKS)
	public void aTargetTheUnitCannotCarryIsPrunedAndTheInstallStillVerifies(GameTestHelper helper) {
		var held = HeldChunk.of(helper);
		var result = new AtomicReference<SubServerSnapshotInstall.Result>();
		var pending = new AtomicReference<SubServerSnapshotInstall.Pending>();
		var snapshotBytes = new AtomicReference<byte[]>();
		var problem = new AtomicReference<String>();
		var tick = new AtomicInteger();
		var hunter = new AtomicReference<UUID>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (problem.get() != null || result.get() != null) return;
			if (tick.incrementAndGet() > VERDICT_TICKS - 10) {
				var install = result.get();
				problem.set(install == null ? "the install never reached a verdict"
					: "the install refused: " + install.outcome() + " fields="
						+ differingOrNone(helper.getLevel(), held.position(), snapshotBytes.get()));
				return;
			}
			try {
				var level = helper.getLevel();
				var ready = held.at(level);
				if (ready.problem() != null) problem.set(ready.problem());
				if (ready.chunk() == null) return;
				var chunk = ready.chunk().getPos();
				if (snapshotBytes.get() == null) {
					// The prey stands outside the unit: it is never captured with this chunk, so the snapshot carries a
					// reference the handover cannot carry. It is removed before the install as well, which is what a
					// mob that was hunting something that has since gone looks like.
					// The height comes from a column this hold validated: ground() is the fixture's proof that the
					// column it writes at has dry ground, and asking for an offset the hold never checked is a fixture
					// bug, not a condition to work around.
					var prey = stand(level, new ChunkPos(chunk.x() + 1, chunk.z()), held.ground(4, 4) + 1, 4);
					var mob = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(level,
						net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
					if (!(mob instanceof net.minecraft.world.entity.Mob hunterMob)) {
						problem.set("the level took no zombie");
						return;
					}
					hunterMob.setPos(chunk.getMinBlockX() + 6.5, held.ground(6, 6) + 1, chunk.getMinBlockZ() + 6.5);
					if (!level.addFreshEntity(hunterMob)) {
						problem.set("the level refused the hunter");
						return;
					}
					hunterMob.setTarget((net.minecraft.world.entity.LivingEntity) prey);
					var staged = captureOrNull(level, ready.chunk(), java.util.List.of(hunterMob));
					if (staged == null) return;
					var settle = held.settle(staged, LIMITS);
					if (settle != HeldChunk.Settle.READY) {
						if (settle == HeldChunk.Settle.MOVED && held.exhausted()) problem.set(held.lastProblem());
						return;
					}
					hunter.set(hunterMob.getUUID());
					snapshotBytes.set(staged);
					// Both are gone before the install: the unit carries the hunter and nothing else, and the prey is
					// not in the destination either, so the reference is one the handover cannot carry.
					prey.discard();
					hunterMob.discard();
					return;
				}
				installThenVerify(level, chunk, snapshotBytes.get(), java.util.List.of(), result, pending,
					SnapshotEntityRestore.Anchors.NONE, java.util.List.of(hunter.get()));
			} catch (RuntimeException failure) {
				problem.set(describe(failure));
			}
		});

		helper.succeedWhen(() -> {
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			var install = result.get();
			helper.assertTrue(install != null && install.installed(),
				"the install did not take the pruned snapshot: " + (install == null ? "no verdict" : install.outcome()));
			var restored = helper.getLevel().getEntity(hunter.get());
			helper.assertTrue(restored instanceof net.minecraft.world.entity.Mob,
				"the hunter did not come back: " + restored);
			helper.assertTrue(((net.minecraft.world.entity.Mob) restored).getTarget() == null,
				"the hunter kept a target the handover could not carry: "
					+ ((net.minecraft.world.entity.Mob) restored).getTarget());
		});
	}
}
