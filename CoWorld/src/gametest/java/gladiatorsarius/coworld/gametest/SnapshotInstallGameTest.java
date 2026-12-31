package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;
import gladiatorsarius.coworld.common.hash.PublishedLightGate;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.common.protocol.HandoverPackets.OwnerRef;
import gladiatorsarius.coworld.common.protocol.SnapshotPackets.Snapshot;
import gladiatorsarius.coworld.common.sync.ChunkCatchUpSession;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.gametest.support.HeldChunk;
import gladiatorsarius.coworld.gametest.support.SnapshotTails;
import gladiatorsarius.coworld.server.subserver.SubServerChunkRandoms;
import gladiatorsarius.coworld.server.subserver.SubServerOwnership;
import gladiatorsarius.coworld.server.subserver.SubServerSnapshotInstall;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.LegacyRandomSource;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The child's snapshot install against a real chunk.
 *
 * <p>A unit test cannot reach this: the capture reads a live level at a completed tail, and the random adapter
 * resolves native fields at runtime. Both cases run their work inside the end-of-tick event, because that is the
 * only place the install accepts - the level must not be handling a tick.
 *
 * <p>The chunk under test is taken from {@link HeldChunk}, which docs/testing.md asks of every fixture that installs
 * into a chunk: the gametest area's grid is not chunk aligned, so every chunk inside it holds parts of up to four
 * plots, and a neighbouring plot's writes land in the chunk an install owns. The hold also refuses a capture that
 * still carries the chunk's own scheduled work, so a tick pending at the capture cannot fire after the install and be
 * blamed on it.
 */
public final class SnapshotInstallGameTest {
	private static final CanonicalReader.Limits LIMITS = CanonicalReader.SNAPSHOT_LIMITS;
	/**
	 * How long the test may take: the hold's load budget (120) and settle budget (60), then room for the install's own
	 * work, inside the hold's ticket timeout of 400 ticks.
	 */
	private static final int VERDICT_TICKS = 320;
	private static final long GENERATION = 3;

	@GameTest(maxTicks = VERDICT_TICKS)
	public void anExactSnapshotInstallsAtTheTickEnd(GameTestHelper helper) {
		var held = HeldChunk.of(helper);
		// The held chunk is only known once the hold has loaded it, so the assertion takes the position from here.
		var chunkPos = new AtomicReference<ChunkPos>();
		var result = new AtomicReference<SubServerSnapshotInstall.Result>();
		var pending = new AtomicReference<SubServerSnapshotInstall.Pending>();
		var captured = new AtomicReference<Snapshot>();
		var problem = new AtomicReference<String>();
		var probe = SnapshotTails.open(helper.getLevel(), VERDICT_TICKS - 20, level -> {
			if (problem.get() != null || result.get() != null) return true;
			try {
				// The hold's prologue, once per tail and before anything else this tail does.
				var ready = held.at(level);
				if (ready.problem() != null) {
					problem.set(ready.problem());
					return true;
				}
				if (ready.chunk() == null) return false;
				var position = ready.chunk().getPos();
				chunkPos.set(position);
				if (!resident(level, position)) {
					problem.set("the chunk is not resident at the tail: " + position);
					return true;
				}
				if (captured.get() == null) {
					var bytes = captureOrNull(level, position);
					// A column whose light the engine has not published declines the capture: this tick stages nothing
					// and the next one asks again, rather than failing the fixture over a busy engine.
					if (bytes == null) return false;
					// A capture that still carries the chunk's own scheduled work is refused: the install restores those
					// rows, so a tick pending here fires after it and the verdict would blame a correct install.
					var settle = held.settle(bytes, LIMITS);
					if (settle != HeldChunk.Settle.READY) {
						if (settle == HeldChunk.Settle.MOVED && held.exhausted()) problem.set(held.lastProblem());
						return false;
					}
					captured.set(snapshot(level, position, bytes));
				}
				// One install driven to its verdict: an install that read nothing is offered the snapshot again at a
				// later tail, and one that wrote the chunk and queued its light is verified at a later tail.
				if (pending.get() == null) {
					var install = SubServerSnapshotInstall.install(level,
						SubServerSnapshotInstall.ownership(owning(position)), captured.get(),
						new ChunkCatchUpSession(UUID.randomUUID()), LIMITS, List.of(), new SubServerChunkRandoms());
					if (install.awaitsVerification()) {
						pending.set(install.pending());
						return false;
					}
					if (install.deferredBeforeReading()) return false;
					result.set(install);
				} else {
					var verified = SubServerSnapshotInstall.verify(level, pending.get());
					if (verified.awaitsVerification()) return false;
					result.set(verified);
				}
				return true;
			} catch (Throwable thrown) {
				problem.set(thrown.getClass().getName() + ": " + thrown.getMessage());
				return true;
			}
		});

		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			var install = result.get();
			helper.assertTrue(install != null, "the install never ran");
			helper.assertTrue(install.installed(), "the install refused: " + install.outcome());
			var position = chunkPos.get();
			helper.assertTrue(position != null, "the hold never handed over a chunk");
			helper.assertTrue(position.equals(install.anchor().position()), "the anchor names the chunk it installed"
				+ " into");
			helper.assertTrue(install.anchor().completedTick() == captured.get().completedTick(),
				"the install continues from the completed tick the snapshot identifies");
			helper.assertTrue(install.anchor().version() == captured.get().version(),
				"the install continues from the version the snapshot identifies");
		});
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void oneDifferingSlotIsRestoredFromTheSnapshot(GameTestHelper helper) {
		var held = HeldChunk.of(helper);
		var result = new AtomicReference<SubServerSnapshotInstall.Result>();
		var pending = new AtomicReference<SubServerSnapshotInstall.Pending>();
		var problem = new AtomicReference<String>();
		var placed = new AtomicReference<BlockPos>();
		var restored = new AtomicReference<Boolean>();
		// The state the snapshot names, taken before the slot moves. The install runs at a later tail than that capture,
		// which is what the install is for: the destination holds one block the snapshot does not.
		var captured = new AtomicReference<byte[]>();
		var probe = SnapshotTails.open(helper.getLevel(), VERDICT_TICKS - 20, level -> {
			if (problem.get() != null || result.get() != null) return true;
			try {
				var ready = held.at(level);
				if (ready.problem() != null) {
					problem.set(ready.problem());
					return true;
				}
				if (ready.chunk() == null) return false;
				var position = ready.chunk().getPos();
				// The restore only moves a slot interior to the chunk, so the test picks one by construction rather
				// than inheriting whatever offset the structure block landed on.
				var slot = new BlockPos(position.getMinBlockX() + 9, held.ground(9, 9) + 1,
					position.getMinBlockZ() + 9);
				int localX = slot.getX() - position.getMinBlockX();
				int localZ = slot.getZ() - position.getMinBlockZ();
				if (localX < 1 || localX > 14 || localZ < 1 || localZ > 14) {
					problem.set("the slot is not interior to its chunk: " + slot + " in " + position);
					return true;
				}
				if (captured.get() == null) {
					// The one-slot restore handles exactly stone and andesite, so the pair the test moves between is that
					// one.
					level.setBlockAndUpdate(slot, Blocks.STONE.defaultBlockState());
					var bytes = captureOrNull(level, position);
					if (bytes == null) return false;
					var settle = held.settle(bytes, LIMITS);
					if (settle != HeldChunk.Settle.READY) {
						if (settle == HeldChunk.Settle.MOVED && held.exhausted()) problem.set(held.lastProblem());
						return false;
					}
					// The write that makes the destination differ happens after the capture and the install reads the
					// column at a later tail: a block edit queues the section's light, and an install in the same tail
					// reads a column the engine has not published, which routes it to the general install and defers it
					// to a verification. The case is about the one-slot restore, so it lets the write settle first.
					level.setBlockAndUpdate(slot, Blocks.ANDESITE.defaultBlockState());
					placed.set(slot);
					captured.set(bytes);
					return false;
				}
				// One install driven to its verdict: an install that read nothing is offered the snapshot again at a
				// later tail, and one that wrote the chunk and queued its light is verified at a later tail.
				if (pending.get() == null) {
					var install = SubServerSnapshotInstall.install(level,
						SubServerSnapshotInstall.ownership(owning(position)),
						snapshot(level, position, captured.get()), new ChunkCatchUpSession(UUID.randomUUID()),
						LIMITS, List.of(), new SubServerChunkRandoms());
					if (install.awaitsVerification()) {
						pending.set(install.pending());
						return false;
					}
					if (install.deferredBeforeReading()) return false;
					result.set(install);
				} else {
					var verified = SubServerSnapshotInstall.verify(level, pending.get());
					if (verified.awaitsVerification()) return false;
					result.set(verified);
				}
				// Read at the install's own tail: a later tick says what the level did next, not what the install
				// wrote.
				restored.set(level.getBlockState(slot).is(Blocks.STONE));
				return true;
			} catch (Throwable thrown) {
				problem.set(thrown.getClass().getName() + ": " + thrown.getMessage());
				return true;
			}
		});

		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			var install = result.get();
			helper.assertTrue(install != null, "the install never ran: slot " + placed.get());
			helper.assertTrue(install.installed(), "the install refused: " + install.outcome());
			helper.assertTrue(Boolean.TRUE.equals(restored.get()),
				"the one differing slot did not go back to the snapshot's state at the install tail: "
					+ placed.get());
		});
	}

	/** The install only runs on a resident chunk, so the test says so rather than failing with an opaque outcome. */
	private static boolean resident(ServerLevel level, ChunkPos position) {
		level.getChunk(position.x(), position.z());
		return level.getChunkSource().getChunkNow(position.x(), position.z()) != null;
	}

	private static byte[] captureOrNull(ServerLevel level, ChunkPos position) {
		try {
			return capture(level, position);
		} catch (PublishedLightGate.Busy busy) {
			return null;
		}
	}

	private static byte[] capture(ServerLevel level, ChunkPos position) {
		var partitions = new RngCapture.Partitions();
		var random = new LegacyRandomSource(42);
		partitions.install(position, new RngCapture.PartitionState(
			RngCapture.capture(random).orElseThrow(), 0));
		LevelChunk chunk = level.getChunk(position.x(), position.z());
		return ChunkSnapshotCapture.captureAtTickTail(level, chunk, level.getGameTime(), List.of(), partitions);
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
