package gladiatorsarius.coworld.gametest;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.PublishedLightGate;
import gladiatorsarius.coworld.common.hash.ResidentChunkDeltaInstall;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceTrack;
import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import gladiatorsarius.coworld.gametest.support.GameTestCapture;
import gladiatorsarius.coworld.gametest.support.HeldChunk;
import gladiatorsarius.coworld.gametest.support.TickProbe;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * A produce tail reads no published light, so a publication in progress cannot throw out of it.
 *
 * <p>The producer captures its chunk every tick to build that tick's row. That capture used to read the engine's
 * published light, and that read takes the publication gate: with the worker publishing, the capture threw
 * {@link PublishedLightGate.Busy} straight out of the tail and into the server tick, which is the one place a produce
 * tail may not fail. Declining the row is not a fix either - the driver reads an empty row as a lost chunk and retires
 * it - so the capture has to stop asking for the light at all, because the light is the destination's to publish and
 * not the producer's to advertise.
 *
 * <p>Both captures therefore carry no light section, and every reader of them has to accept that: the track decodes its
 * own baseline and each following capture, and the replay it feeds decodes the capture it substitutes into. This test
 * starts a track and then takes its next tick with the gate held, which is the state the engine's worker leaves it in
 * while it publishes a column. The chunk is held without simulation, so the only difference between the two captures
 * can be the slot the test changes.
 */
public final class SubServerProduceLightGateGameTest {
	private static final CanonicalReader.Limits LIMITS = CanonicalReader.SNAPSHOT_LIMITS;
	/**
	 * How long the fixture may take: the hold spends up to its own load budget before the chunk is resident, and the
	 * two captures need one tail each after the slot is written.
	 */
	private static final int VERDICT_TICKS = 200;

	@GameTest(maxTicks = VERDICT_TICKS)
	public void aProduceTailCapturesAndChangesWithoutTakingTheLightGate(GameTestHelper helper) {
		var held = HeldChunk.inert(helper);
		var track = new AtomicReference<ResidentChunkSourceTrack>();
		var captured = new AtomicReference<Optional<ResidentChunkDeltaInstall.Change>>();
		var problem = new AtomicReference<String>();
		var phase = new AtomicInteger();
		var probe = TickProbe.open(VERDICT_TICKS, server -> {
			var level = helper.getLevel();
			try {
				var ready = held.at(level);
				if (ready.problem() != null) {
					problem.set(ready.problem());
					return true;
				}
				if (ready.chunk() == null) return false;
				LevelChunk chunk = ready.chunk();
				var position = chunk.getPos();
				// Column 9,9 is one the hold checks: it settles on ground that is not a fluid and has no fluid above it.
				var slot = new BlockPos(position.getMinBlockX() + 9, held.ground(9, 9) + 1, position.getMinBlockZ() + 9);
				if (phase.get() == 0) {
					// The track starts only on a supported plain block, and the neighbour updates a write queues drain
					// inside a tick, so the slot is written one tail before the baseline is taken.
					level.setBlockAndUpdate(slot, Blocks.STONE.defaultBlockState());
					phase.set(1);
					return false;
				}
				if (phase.get() == 1) {
					var scope = new ChunkCatchUp.Scope(UUID.randomUUID(), level.dimension().identifier(), position, 3L);
					var first = new ChunkCatchUp.Boundary(level.getGameTime(), 5L);
					track.set(ResidentChunkSourceTrack.startAtTickTail(level, chunk, scope, slot, first, List.of(),
						GameTestCapture.partitionsAt(level, position), LIMITS, () -> true).track());
					level.setBlockAndUpdate(slot, Blocks.ANDESITE.defaultBlockState());
					phase.set(2);
					return false;
				}
				if (!(level.getLightEngine() instanceof PublishedLightGate.Access access)) {
					problem.set("the level's light engine has no publication gate: "
						+ level.getLightEngine().getClass().getName());
					return true;
				}
				var gate = access.coworld$lightPublicationGate();
				// The gate is held the way the engine's worker holds it while it publishes any column of the level.
				captured.set(gate.read(() -> track.get().captureNextAtTickTail(level.getGameTime(), List.of())));
				return true;
			} catch (RuntimeException | Error failure) {
				problem.set("the produce tail threw: " + failure);
				return true;
			}
		});

		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			var change = captured.get();
			helper.assertTrue(change != null, "the produce tail never ran");
			helper.assertTrue(change.isPresent(),
				"the produce tail reported the tick unchanged instead of the slot change it was given");
			helper.assertTrue(change.orElseThrow().from() == ResidentChunkDeltaInstall.SlotState.STONE,
				"the change starts from " + change.orElseThrow().from());
			helper.assertTrue(change.orElseThrow().to() == ResidentChunkDeltaInstall.SlotState.ANDESITE,
				"the change ends at " + change.orElseThrow().to());
			helper.succeed();
		});
	}
}
