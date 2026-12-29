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

	/**
	 * The boundary a real tail reports: one completed tick past the tick its install anchored, which is what a cycle
	 * advertises. Passing the anchor as the completed boundary instead models a tail that never produced a cycle, and
	 * the capture refuses that for its own reason before it gets as far as encoding a window.
	 */
	private static SubServerStops.Boundaries oneTickPast(SubServerChunkVersions versions) {
		return (dimension, position) -> versions.boundary(dimension, position)
			.map(boundary -> new SubServerChunkVersions.Boundary(boundary.completedTick() + 1, boundary.version()));
	}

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
		var channel = new SubServerInputChannel(lanes(key));
		var delivery = new InputPackets.Delivery(new InputPackets.Scope(dimension, chunk.x(), chunk.z(), SESSION,
			GENERATION), 1L, new UUID(0L, 0xACEDL),
			updateBytes(origin.getX(), origin.getY(), origin.getZ(), "minecraft:andesite"));
		helper.assertTrue(channel.receive(InputRelay.deliveryFrame(delivery)) == SubServerInputChannel.Routed.ACCEPTED,
			"the child's own lane takes the delivery");
		var versions = new SubServerChunkVersions();
		helper.assertTrue(versions.anchor(dimension, chunk, 40L, 3L), "the install anchored the member");

		var stops = new SubServerStops();
		helper.assertTrue(stops.stop(7L, unit) == SubServerStops.Admission.NEW, "the first stop is new");
		helper.assertTrue(stops.stop(7L, unit) == SubServerStops.Admission.DUPLICATE,
			"a retransmitted stop is not a second one");
		helper.assertTrue(stops.capture(oneTickPast(versions), versions::boundary, channel, 40L) == 1, "the stop is frozen once");
		helper.assertTrue(stops.nextToReport(40L) == null,
			"the tail that froze it does not answer it: the tick after the stop has not completed yet");
		var captured = stops.nextToReport(41L);
		helper.assertTrue(captured != null && captured.getKey() == 7L, "the next tail answers the stop");
		helper.assertTrue(captured.getValue().windows().containsKey(chunk),
			"with the bookkeeping its lane held at the freeze");
		helper.assertTrue(channel.lane(key).isEmpty(), "and the lane is gone, so nothing applies behind the reply");
		stops.reported(7L, java.util.UUID.randomUUID());
		helper.assertTrue(stops.nextToReport(42L) == null,
			"and a retransmitted stop is not answered a second time with a second state id");
		helper.assertTrue(captured.getValue().windows().containsKey(chunk),
			"and what the freeze took stays in the book until the attempt commits or is aborted");

		helper.assertTrue(stops.stop(8L, unit) == SubServerStops.Admission.NEW, "a second attempt stops on its own");
		var dropped = stops.abort(8L);
		helper.assertTrue(dropped != null, "and an abort drops it");
		helper.assertTrue(stops.nextToReport(42L) == null,
			"so no reply is built for an attempt the source took back");
		helper.assertTrue(dropped.frozen().isEmpty(),
			"and it froze nothing, because attempt 7 already took this chunk's lane at its own capture");
		var answered = stops.abort(7L);
		helper.assertTrue(answered != null, "an answered attempt leaves the book on abort too");
		helper.assertTrue(answered.frozen().containsKey(chunk),
			"and the lane it froze comes back with it, because an abort after the marker leaves the unit this child's");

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
		var channel = new SubServerInputChannel(lanes(key));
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
		helper.assertTrue(stops.stop(9L, unit) == SubServerStops.Admission.NEW, "the stop is new");
		stops.capture(oneTickPast(versions), versions::boundary, channel, 40L);
		var captured = stops.nextToReport(41L);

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
