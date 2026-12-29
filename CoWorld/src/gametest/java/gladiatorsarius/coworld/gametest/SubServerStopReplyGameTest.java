package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.protocol.InputPackets;
import gladiatorsarius.coworld.common.protocol.InputRelay;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.deltasync.InputSnapshotCodecs;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.subserver.SubServerChunkVersions;
import gladiatorsarius.coworld.server.subserver.SubServerInputChannel;
import gladiatorsarius.coworld.server.subserver.SubServerInputLane;
import gladiatorsarius.coworld.server.subserver.SubServerStopReply;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.ChunkPos;

import java.util.HashMap;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * In-game check that a stopped child's reply carries the actions its own lane is still holding.
 *
 * <p>What only a live server can show: a real lane, built over a real chunk with a real world edit, accepting a real
 * delivery frame and holding it unapplied, and then the stop reply carrying that window out as bytes that decode back
 * to the same action. The unit tests cover the shape of the state; this covers the lane the state is built from.
 */
public final class SubServerStopReplyGameTest {
	private static final UUID STATE_ID = new UUID(0L, 0x5EEDL);
	private static final UUID SESSION = new UUID(0L, 0xC0FFEEL);
	private static final long GENERATION = 3L;
	private static final UUID CAUSE = new UUID(0L, 0xACEDL);

	@GameTest
	public void aStopReplyCarriesTheActionItsLaneHolds(GameTestHelper helper) {
		var level = helper.getLevel();
		var dimension = level.dimension().identifier();
		var origin = helper.absolutePos(new BlockPos(2, 2, 2));
		var chunk = new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4);
		var unit = new TransferUnit(dimension, Set.of(chunk));
		var key = new ChunkHashComparer.ChunkKey(dimension, chunk);
		var state = "minecraft:andesite";

		var channel = new SubServerInputChannel((asked, session, generation) -> asked.equals(key)
			? Optional.of(new SubServerInputLane(key, SESSION, GENERATION, (edited, update) -> { }))
			: Optional.empty());
		var delivery = new InputPackets.Delivery(new InputPackets.Scope(dimension, chunk.x(), chunk.z(), SESSION,
			GENERATION), 1L, CAUSE, updateBytes(origin.getX(), origin.getY(), origin.getZ(), state));
		helper.assertTrue(channel.receive(InputRelay.deliveryFrame(delivery)) == SubServerInputChannel.Routed.ACCEPTED,
			"the child's own lane takes the delivery");

		var versions = new SubServerChunkVersions();
		helper.assertTrue(versions.anchor(chunk, 40L, 3L), "the install anchored the member");
		var stoppedAt = new HashMap<ChunkPos, Long>();
		stoppedAt.put(chunk, 40L);
		var stoppedFrontier = new HashMap<ChunkPos, SubServerChunkVersions.Boundary>();
		stoppedFrontier.put(chunk, new SubServerChunkVersions.Boundary(41L, 3L));

		var reply = SubServerStopReply.stateFor(unit, stoppedAt, stoppedFrontier, channel, STATE_ID).orElse(null);
		helper.assertTrue(reply != null, "the stop reply is built for an anchored member");
		helper.assertTrue(reply.lastCompletedTicksAtStop().get(chunk) == 40L,
			"it names the tick the member had at the stop");
		var carried = reply.inputs().get(chunk).bytes();
		helper.assertTrue(carried != null && carried.length > 0,
			"and it carries the window the lane is holding");

		gladiatorsarius.coworld.common.inputsync.InputSnapshotCodec.Decoded<ChunkHashComparer.ChunkKey,
			InputPackets.BlockUpdate> decoded;
		try {
			decoded = InputSnapshotCodecs.BLOCK_UPDATES.decodeExact(carried,
				new gladiatorsarius.coworld.common.inputsync.InputWatermark<>(
					new gladiatorsarius.coworld.common.inputsync.InputScope<>(key, SESSION, GENERATION), 0L));
		} catch (java.io.IOException mismatch) {
			helper.fail("the carried bookkeeping does not decode against the scope it was built from: "
				+ mismatch.getMessage());
			return;
		}
		helper.assertTrue(decoded.pendingInputs().size() == 1,
			"the action the lane still holds travels with the reply, got " + decoded.pendingInputs().size());
		var travelled = decoded.pendingInputs().getFirst();
		helper.assertTrue(travelled.cause().equals(CAUSE) && travelled.sequence() == 1L,
			"as the same action, with its own cause and sequence, got " + travelled.sequence());
		helper.assertTrue(travelled.payload().equals(new InputPackets.BlockUpdate(origin.getX(), origin.getY(),
			origin.getZ(), state)), "and the same write, got " + travelled.payload());
		helper.succeed();
	}

	private static byte[] updateBytes(int x, int y, int z, String state) {
		var buf = new FriendlyByteBuf(Unpooled.buffer());
		try {
			InputPackets.BlockUpdate.CODEC.encode(buf, new InputPackets.BlockUpdate(x, y, z, state));
			byte[] bytes = new byte[buf.readableBytes()];
			buf.readBytes(bytes);
			return bytes;
		} finally {
			buf.release();
		}
	}
}
