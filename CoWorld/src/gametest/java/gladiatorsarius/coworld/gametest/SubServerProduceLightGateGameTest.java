package gladiatorsarius.coworld.gametest;

import java.util.List;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import gladiatorsarius.coworld.client.deltasync.DeltaProducer;
import gladiatorsarius.coworld.client.deltasync.HeartbeatEmitter;
import gladiatorsarius.coworld.client.deltasync.ResendHistory;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.cyclesync.CycleEnvelopeCodec;
import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.PublishedLightGate;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import gladiatorsarius.coworld.server.subserver.SubServerChunkRandoms;
import gladiatorsarius.coworld.server.subserver.SubServerCycleDriver;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.LegacyRandomSource;

/**
 * A produce tail reads no published light, so a publication in progress cannot throw out of it.
 *
 * <p>The producer captures its chunk every tick to build that tick's row. That capture used to read the engine's
 * published light, and that read takes the publication gate: with the worker publishing, the capture threw
 * {@link PublishedLightGate.Busy} straight out of the tail and into the server tick, which is the one place a produce
 * tail may not fail. Declining the row is not a fix either - the driver reads an empty row as a lost chunk and retires
 * it - so the capture has to stop asking for the light at all, because the light is the destination's to publish and
 * not the producer's to advertise.
 */
public final class SubServerProduceLightGateGameTest {
	@GameTest(maxTicks = 100)
	public void aProduceTailDoesNotTakeTheLightGate(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		var origin = helper.absolutePos(new BlockPos(0, 1, 0));
		var position = new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4);
		var dimension = level.dimension().identifier();
		LevelChunk chunk = level.getChunk(position.x(), position.z());

		var randoms = new SubServerChunkRandoms();
		randoms.adopt(dimension, position,
			new RngCapture.PartitionState(RngCapture.capture(new LegacyRandomSource(42L)).orElseThrow(), 0));
		var driver = SubServerCycleDriver.forLevel(level, CanonicalReader.SNAPSHOT_LIMITS, randoms,
			new HeartbeatEmitter(new DeltaProducer(new CycleEnvelopeCodec(), new ResendHistory(200L, 1L << 20))),
			ignored -> OptionalLong.of(0L));
		var scope = new ChunkCatchUp.Scope(UUID.randomUUID(), dimension, position, 3L);
		var first = new ChunkCatchUp.Boundary(level.getGameTime(), 1L);
		var selected = new BlockPos(position.getMinBlockX(), level.getMinY(), position.getMinBlockZ());
		helper.assertTrue(driver.track(chunk, scope, selected, first, new History(dimension.toString(), UUID.randomUUID()),
			List.of()), "the chunk did not start producing");

		if (!(level.getLightEngine() instanceof PublishedLightGate.Access access)) {
			helper.fail("the level's light engine has no publication gate: " + level.getLightEngine().getClass().getName());
			return;
		}
		var gate = access.coworld$lightPublicationGate();
		var emitted = new AtomicReference<Object>();
		var problem = new AtomicReference<String>();
		// The gate is held the way the engine's worker holds it while it publishes any column of the level.
		try {
			gate.read(() -> {
				driver.tail(produced -> List.of(), level.getServer().getTickCount())
					.ifPresentOrElse(emitted::set, () -> problem.set("the produce tail emitted no cycle"));
				return null;
			});
		} catch (PublishedLightGate.Busy busy) {
			problem.set("the produce tail threw the gate's refusal: " + busy.getMessage());
		} catch (RuntimeException failure) {
			problem.set("the produce tail threw: " + failure);
		}
		helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
		helper.assertTrue(emitted.get() != null, "the produce tail emitted no cycle");
		helper.succeed();
	}
}
