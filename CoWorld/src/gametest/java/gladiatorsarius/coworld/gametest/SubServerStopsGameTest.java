package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.protocol.InputPackets;
import gladiatorsarius.coworld.common.protocol.InputRelay;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.deltasync.InputSnapshotCodecs;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.subserver.SubServerChunkVersions;
import gladiatorsarius.coworld.server.subserver.SubServerInputChannel;
import gladiatorsarius.coworld.server.subserver.SubServerInputLane;
import gladiatorsarius.coworld.server.subserver.SubServerStops;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * In-game check of the stop book: a retransmitted stop keeps the capture in hand, an abort drops it, and a lane whose
 * window cannot be encoded refuses the reply with that reason instead of a missing boundary.
 *
 * <p>What only a live server can show: the book captures against a real lane over a real chunk, and the encode refusal
 * comes from a lane that really holds more actions than the codec can carry, not from a stub that throws on demand.
 */
public final class SubServerStopsGameTest {
	private static final UUID SESSION = new UUID(0L, 0xC0FFEEL);
	private static final long GENERATION = 3L;

	@GameTest
	public void aRepeatedStopKeepsItsCaptureAndAnAbortDropsIt(GameTestHelper helper) {
		var level = helper.getLevel();
		var dimension = level.dimension().identifier();
		var origin = helper.absolutePos(new BlockPos(2, 2, 2));
		var chunk = new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4);
		var unit = new TransferUnit(dimension, Set.of(chunk));
		var key = new ChunkHashComparer.ChunkKey(dimension, chunk);
		var channel = new SubServerInputChannel((asked, session, generation) -> asked.equals(key)
			? Optional.of(new SubServerInputLane(key, SESSION, GENERATION, (edited, update) -> { }))
			: Optional.empty());
		var delivery = new InputPackets.Delivery(new InputPackets.Scope(dimension, chunk.x(), chunk.z(), SESSION,
			GENERATION), 1L, new UUID(0L, 0xACEDL),
			updateBytes(origin.getX(), origin.getY(), origin.getZ(), "minecraft:andesite"));
		helper.assertTrue(channel.receive(InputRelay.deliveryFrame(delivery)) == SubServerInputChannel.Routed.ACCEPTED,
			"the child's own lane takes the delivery");
		var versions = new SubServerChunkVersions();
		helper.assertTrue(versions.anchor(dimension, chunk, 40L, 3L), "the install anchored the member");

		var stops = new SubServerStops();
		helper.assertTrue(stops.stop(7L, unit), "the first stop is new");
		helper.assertFalse(stops.stop(7L, unit), "a retransmitted stop is not a second one");
		helper.assertTrue(stops.capture(versions, channel).size() == 1, "the stop is frozen once");
		var captured = stops.nextToReport();
		helper.assertTrue(captured != null && captured.getKey() == 7L, "and it is the stop that is answered");
		helper.assertTrue(captured.getValue().windows().containsKey(chunk),
			"with the bookkeeping its lane held at the freeze");
		helper.assertTrue(channel.snapshot(key).isEmpty(), "and the lane is gone, so nothing applies behind the reply");

		helper.assertTrue(stops.stop(8L, unit), "a second attempt stops on its own");
		helper.assertTrue(stops.abort(8L), "and an abort drops it");
		helper.assertTrue(stops.isEmpty(), "so no reply is built for an attempt the source took back");

		helper.succeed();
	}

	@GameTest
	public void aLaneThatCannotBeEncodedRefusesTheReplyForThatReason(GameTestHelper helper) {
		var level = helper.getLevel();
		var dimension = level.dimension().identifier();
		var origin = helper.absolutePos(new BlockPos(2, 2, 2));
		var chunk = new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4);
		var unit = new TransferUnit(dimension, Set.of(chunk));
		var key = new ChunkHashComparer.ChunkKey(dimension, chunk);
		var channel = new SubServerInputChannel((asked, session, generation) -> asked.equals(key)
			? Optional.of(new SubServerInputLane(key, SESSION, GENERATION, (edited, update) -> { }))
			: Optional.empty());
		var scope = new InputPackets.Scope(dimension, chunk.x(), chunk.z(), SESSION, GENERATION);
		var update = updateBytes(origin.getX(), origin.getY(), origin.getZ(), "minecraft:andesite");
		int over = InputSnapshotCodecs.LIMITS.pendingCount() + 1;
		for (int i = 0; i < over; i++) {
			var held = new InputPackets.Delivery(scope, i + 1L, new UUID(0L, 500L + i), update);
			channel.receive(InputRelay.deliveryFrame(held));
		}
		var versions = new SubServerChunkVersions();
		helper.assertTrue(versions.anchor(dimension, chunk, 40L, 3L), "the install anchored the member");

		var stops = new SubServerStops();
		helper.assertTrue(stops.stop(9L, unit), "the stop is new");
		stops.capture(versions, channel);
		var captured = stops.nextToReport();

		helper.assertTrue(captured != null && captured.getValue().refusal() != null,
			"a window past the codec's bound cannot be answered");
		helper.assertTrue(captured.getValue().refusal().contains("does not encode"),
			"and the refusal says the bookkeeping does not encode rather than that a boundary is missing, got "
				+ captured.getValue().refusal());
		helper.succeed();
	}

	private static byte[] updateBytes(int x, int y, int z, String state) {
		var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
		InputPackets.BlockUpdate.CODEC.encode(buf, new InputPackets.BlockUpdate(x, y, z, state));
		byte[] bytes = new byte[buf.readableBytes()];
		buf.readBytes(bytes);
		buf.release();
		return bytes;
	}
}
