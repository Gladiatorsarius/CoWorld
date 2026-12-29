package gladiatorsarius.coworld.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.gametest.support.HeldChunk;
import gladiatorsarius.coworld.gametest.support.TickProbe;
import gladiatorsarius.coworld.server.handover.HandBackInstalls;
import gladiatorsarius.coworld.server.handover.HandBackSnapshotAssembly;
import gladiatorsarius.coworld.server.handover.LocalDestination;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.sync.ChunkSnapshotSender;
import gladiatorsarius.coworld.server.sync.ServerChunkCaptures;
import gladiatorsarius.coworld.server.sync.ServerChunkEntities;
import gladiatorsarius.coworld.server.sync.ServerChunkRandoms;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The seam as production wires it: a real level, the real entity lookup and a real destination role, driven from the
 * end-of-tick tail the server calls it at.
 *
 * <p>{@code HandBackInstallGameTest} proves the write itself against a level. This proves the wiring around it: that the
 * seam runs at the tail the server ticks it at, that it finds its level by dimension and its entities in that level,
 * and that the attestation reaches the destination as the readiness payload the coordinator reads. The unit is one
 * chunk, so the single member that installs is also the whole of readiness.
 *
 * <p>The chunk under test is taken from {@link HeldChunk}, which docs/testing.md asks of every fixture that installs
 * into a chunk: the gametest area's grid is not chunk aligned, so every chunk inside it holds parts of up to four
 * plots, and a neighbouring plot's writes land in the chunk an install owns. The hold also waits for the chunk's own
 * scheduled work to have run before the fixture captures it, so a tick pending at the capture cannot fire after the
 * install and be blamed on it.
 *
 * <p>The install may defer its verification while the engine publishes the light it queued, so the test ticks the seam
 * until the destination answers rather than counting ticks, and its bound covers the hold's prologue and the
 * production verdict bound inside the hold's own ticket timeout.
 */
public final class HandBackInstallSeamGameTest {
	private static final CanonicalReader.Limits LIMITS = CanonicalReader.SNAPSHOT_LIMITS;
	/**
	 * How long the test may take: the hold's load budget (120) and settle budget (60), then the production verdict
	 * bound, so the verdict keeps its margin and the deadline stays inside the hold's ticket timeout of 400 ticks.
	 */
	private static final int VERDICT_TICKS = 320;
	private static final long SEED = 4711L;
	private static final long ATTEMPT = 7L;
	private static final UUID SESSION = new UUID(0, 1);

	private static RngCapture.PartitionState seed() {
		var draws = new CompoundTag();
		draws.putString("kind", RngCapture.State.LEGACY);
		draws.putLong("seed", SEED);
		draws.putByte("have_next_next_gaussian", (byte) 0);
		draws.putDouble("next_next_gaussian", 0.0);
		draws.putInt("position_state", 0);
		return RngCapture.PartitionState.read(draws);
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void theSeamInstallsAtTheTailAndAttestsThroughTheDestination(GameTestHelper helper) {
		var held = HeldChunk.of(helper);
		// The held chunk is only known once the hold has loaded it, so everything the unit needs is built at that tail.
		var chunkPos = new AtomicReference<ChunkPos>();
		var target = new AtomicReference<BlockPos>();
		var offer = new AtomicReference<OwnershipLedger.Offer>();
		// What the destination attests is the test's evidence, so it is collected as it is sent.
		List<CustomPacketPayload> sent = new ArrayList<>();
		var destination = new AtomicReference<LocalDestination>();
		var seam = new AtomicReference<HandBackInstalls>();
		var captured = new AtomicReference<HandBackSnapshotAssembly.Assembled>();
		var before = new AtomicReference<BlockState>();
		var atVerdict = new AtomicReference<BlockState>();
		var problem = new AtomicReference<String>();
		var accepted = new AtomicReference<Boolean>();
		var tails = new AtomicInteger();
		var probe = TickProbe.open(VERDICT_TICKS - 20, server -> {
			if (problem.get() != null) return true;
			try {
				var level = helper.getLevel();
				// The hold's prologue, once per tail and before anything else this tail does.
				var ready = held.at(level);
				if (ready.problem() != null) {
					problem.set(ready.problem());
					return true;
				}
				if (ready.chunk() == null) return false;
				if (destination.get() == null) {
					// The production wiring, built the way the server builds it: the destination the coordinator
					// reads, and the seam on the server's own levels and entity lookup.
					destination.set(new LocalDestination(sent::add));
					seam.set(new HandBackInstalls(destination.get(), HandBackInstalls.Member.production(
						key -> server.getLevel(ResourceKey.create(Registries.DIMENSION, key)),
						new ServerChunkEntities()::entities)));
				}
				var position = ready.chunk().getPos();
				var dimension = level.dimension().identifier();
				var chunk = new ChunkHashComparer.ChunkKey(dimension, position);
				if (captured.get() == null) {
					chunkPos.set(position);
					target.set(new BlockPos(position.getMinBlockX() + 3, held.ground(3, 3) + 1,
						position.getMinBlockZ() + 3));
					var bytes = new ServerChunkCaptures(
						d -> server.getLevel(ResourceKey.create(Registries.DIMENSION, d)),
						new ServerChunkEntities(), new ServerChunkRandoms(ignored -> seed()), LIMITS)
						.capture(chunk, new ChunkSnapshotSender.Boundary(level.getGameTime(), 0L, 0L))
						.bytes().orElse(null);
					// A column whose light the engine has not published declines the capture: ask again next tick.
					if (bytes == null) return false;
					// The chunk's own scheduled work has to have run before the capture: the install restores those
					// rows, so a tick pending here fires after it and the verdict would blame a correct install.
					var settle = held.settle(bytes, LIMITS);
					if (settle != HeldChunk.Settle.READY) {
						if (settle == HeldChunk.Settle.MOVED && held.exhausted()) problem.set(held.lastProblem());
						return false;
					}
					before.set(level.getBlockState(target.get()));
					captured.set(new HandBackSnapshotAssembly.Assembled(ATTEMPT, dimension, position,
						level.getGameTime(), 0L, 1L, bytes));
					var unit = new TransferUnit(dimension, Set.of(position));
					offer.set(new OwnershipLedger.Offer(ATTEMPT, unit, new OwnershipLedger.SubServer(SESSION),
						OwnershipLedger.RealServer.INSTANCE, Map.of(position, 1L), 0L));
					// A write the install has to undo, so this proves a real write and not a no-op.
					level.setBlock(target.get(), before.get().isAir()
						? Blocks.DIRT.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
					// The destination takes the offer the coordinator sends it, which every attestation requires.
					if (!destination.get().accept(new HandoverPackets.Offer(ATTEMPT, unit,
						new HandoverPackets.OwnerRef(SESSION), HandoverPackets.OwnerRef.REAL_SERVER,
						Map.of(position, 1L)))) {
						problem.set("the destination did not take the offer");
						return true;
					}
					return false;
				}
				// One clear tail between the fixture's own write and the accept, so the level has applied it.
				if (tails.incrementAndGet() < 2) return false;
				if (!sent.isEmpty()) {
					atVerdict.set(level.getBlockState(target.get()));
					return true;
				}
				if (accepted.get() == null) {
					accepted.set(seam.get().accept(offer.get(), captured.get()));
					if (!accepted.get()) problem.set("the seam refused the member");
					return false;
				}
				// The tail call the server makes: nothing is written or attested outside it.
				seam.get().tick();
			} catch (Throwable thrown) {
				problem.set(thrown.getClass().getName() + ": " + thrown.getMessage());
				return true;
			}
			return false;
		});

		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			helper.assertTrue(!sent.isEmpty(), "the destination never attested the member");
			var ready = (HandoverPackets.Ready) sent.getFirst();
			var state = captured.get();
			var position = chunkPos.get();
			helper.assertTrue(position != null, "the hold never handed over a chunk");
			helper.assertTrue(ATTEMPT == ready.attemptId(), "the attestation names the attempt");
			helper.assertTrue(new HandoverPackets.Frontier(state.completedTick(), state.version())
					.equals(ready.installed().chunks().get(position)),
				"readiness names the boundary the member installed at: " + ready.installed().chunks());
			helper.assertTrue(atVerdict.get() == before.get(), "the chunk did not hold the installed state at the"
				+ " changed block at the verdict tail: " + atVerdict.get() + " instead of " + before.get()
				+ " at " + target.get());
		});
	}
}
