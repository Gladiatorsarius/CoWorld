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
 * <p>What only a live server can show: a real lane, built over a real chunk, accepting a real delivery frame and holding
 * it unapplied, and then the stop reply carrying that window out as bytes that decode back to the same action. The lane's
 * world edit is a no-op here on purpose: this proves what travels, not what the write does, which LevelBlockEditGameTest
 * covers against a live chunk. The unit tests cover the shape of the state; this covers the lane the state is built from.
 */
public final class SubServerStopReplyGameTest {
	/** A child that owns one chunk at this test's session and generation, and nothing else. */
	private static SubServerInputChannel.Lanes lanes(ChunkHashComparer.ChunkKey owned) {
		return new SubServerInputChannel.Lanes() {
			@Override
			public java.util.Optional<SubServerInputLane> laneFor(ChunkHashComparer.ChunkKey chunk,
					java.util.UUID ownerSession, long generation) {
				return owns(chunk, ownerSession, generation)
					? java.util.Optional.of(new SubServerInputLane(chunk, SESSION, GENERATION, (edited, update) -> { }))
					: java.util.Optional.empty();
			}

			@Override
			public boolean owns(ChunkHashComparer.ChunkKey chunk, java.util.UUID ownerSession, long generation) {
				return chunk.equals(owned) && SESSION.equals(ownerSession) && generation == GENERATION;
			}
		};
	}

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

		var channel = new SubServerInputChannel(lanes(key));
		var delivery = new InputPackets.Delivery(new InputPackets.Scope(dimension, chunk.x(), chunk.z(), SESSION,
			GENERATION), 1L, CAUSE, updateBytes(origin.getX(), origin.getY(), origin.getZ(), state));
		helper.assertTrue(channel.receive(InputRelay.deliveryFrame(delivery)) == SubServerInputChannel.Routed.ACCEPTED,
			"the child's own lane takes the delivery");

		// The boundary a stop reports comes from the driver that produced it, so the test supplies the one a driver would
		// have advertised: the install anchored the chunk at 40, and the child's cycles carried it to 42.
		var boundary = new SubServerChunkVersions.Boundary(42L, 3L);

		var stoppedAt = new HashMap<ChunkPos, Long>();
		stoppedAt.put(chunk, boundary.completedTick());
		var stoppedFrontier = new HashMap<ChunkPos, SubServerChunkVersions.Boundary>();
		stoppedFrontier.put(chunk, new SubServerChunkVersions.Boundary(boundary.completedTick() + 1,
			boundary.version()));

		var windows = new HashMap<ChunkPos, byte[]>();
		try {
			windows.put(chunk, InputSnapshotCodecs.BLOCK_UPDATES.encode(channel.takeSnapshot(key).orElseThrow().window()));
		} catch (java.io.IOException notEncodable) {
			helper.fail("the lane's window does not encode: " + notEncodable.getMessage());
			return;
		}
		// The unit is stopping, so its lane goes: the window the reply carries is the one frozen here, and nothing
		// this child applies afterwards can change it. The chunk stays marked until the attempt is answered, so a
		// delivery in the meantime is refused rather than starting a second history behind the gap.
		helper.assertTrue(channel.lane(key).isEmpty(),
			"a stopped unit's lane is gone, so it cannot apply an action the reply reported as pending");
		helper.assertTrue(channel.receive(InputRelay.deliveryFrame(new InputPackets.Delivery(new InputPackets.Scope(
			dimension, chunk.x(), chunk.z(), SESSION, GENERATION), 2L, new java.util.UUID(0L, 77L),
			updateBytes(origin.getX(), origin.getY(), origin.getZ(), state))))
			== SubServerInputChannel.Routed.FROZEN,
			"and a delivery for it waits for the reply instead of being applied");

		var reply = SubServerStopReply.stateFor(unit, stoppedAt, stoppedFrontier, windows, STATE_ID);
		helper.assertTrue(reply instanceof SubServerStopReply.Reply.Sent, "the stop reply is built for a stopped member");
		var finalState = ((SubServerStopReply.Reply.Sent) reply).state();
		helper.assertTrue(finalState.lastCompletedTicksAtStop().get(chunk) == 42L,
			"it names the tick the child actually reached, not the tick an install anchored it to");
		helper.assertTrue(finalState.boundary().chunks().get(chunk).completedTick() == 43L,
			"and the frontier is exactly one tick past it");
		var carried = finalState.inputs().get(chunk).bytes();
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
