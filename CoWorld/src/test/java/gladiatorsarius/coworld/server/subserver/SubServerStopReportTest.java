package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.protocol.InputPackets;
import gladiatorsarius.coworld.common.protocol.InputRelay;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The reply path itself: what a sent marker leaves behind and what a refusal puts back.
 *
 * <p>This is the half of the stop path that used to live inside the agent's tail, where nothing could drive it. The
 * point of driving it here is the assertion after the marker: the chunk still answers the floor it had and still
 * refuses deliveries. A forget put back on that path would leave the chunk answering zero one tail later, which the
 * cycle driver reads as a regression and treats as a lost chunk.
 */
class SubServerStopReportTest {
	private static final Identifier WORLD = Identifier.parse("minecraft:overworld");
	private static final ChunkPos CHUNK = new ChunkPos(2, 3);
	private static final ChunkHashComparer.ChunkKey KEY = new ChunkHashComparer.ChunkKey(WORLD, CHUNK);
	private static final TransferUnit UNIT = new TransferUnit(WORLD, Set.of(CHUNK));
	private static final UUID SESSION = new UUID(0L, 0xC0FFEEL);
	private static final long GENERATION = 3L;
	private static final UUID CAUSE = new UUID(0L, 0xACEDL);
	private static final InputPackets.BlockUpdate UPDATE =
		new InputPackets.BlockUpdate(1, 64, 1, "minecraft:andesite");

	private static byte[] frame(long sequence, UUID cause) {
		FriendlyByteBuf action = new FriendlyByteBuf(Unpooled.buffer());
		InputPackets.BlockUpdate.CODEC.encode(action, UPDATE);
		byte[] bytes = new byte[action.readableBytes()];
		action.readBytes(bytes);
		action.release();
		return InputRelay.deliveryFrame(new InputPackets.Delivery(
			new InputPackets.Scope(WORLD, CHUNK.x(), CHUNK.z(), SESSION, GENERATION), sequence, cause, bytes));
	}

	private static SubServerInputChannel.Lanes lanes() {
		return new SubServerInputChannel.Lanes() {
			@Override
			public Optional<SubServerInputLane> laneFor(ChunkHashComparer.ChunkKey chunk, UUID ownerSession,
					long generation) {
				return owns(chunk, ownerSession, generation)
					? Optional.of(new SubServerInputLane(chunk, SESSION, GENERATION, (edited, update) -> { }))
					: Optional.empty();
			}

			@Override
			public boolean owns(ChunkHashComparer.ChunkKey chunk, UUID ownerSession, long generation) {
				return chunk.equals(KEY) && SESSION.equals(ownerSession) && generation == GENERATION;
			}
		};
	}

	private static SubServerInputChannel channel() {
		return new SubServerInputChannel(lanes());
	}

	/**
	 * A lane holding one action, frozen at the tail that completed tick 41 for it, with the anchor at 40. The array is
	 * the driver's answer as it changes between tails: 41 at the capture, 42 at the reply, which is one tick past the
	 * tick the member had when it stopped.
	 */
	private static SubServerStops.Pending captured(SubServerInputChannel channel, SubServerStops stops, long[] reached) {
		assertEquals(SubServerInputChannel.Routed.ACCEPTED, channel.receive(frame(1L, CAUSE)));
		channel.tick(1L);
		assertEquals(SubServerStops.Admission.NEW, stops.stop(7L, UNIT));
		stops.capture((dimension, position) -> Optional.of(new SubServerChunkVersions.Boundary(reached[0], 4L)),
			(dimension, position) -> Optional.of(new SubServerChunkVersions.Boundary(40L, 3L)), channel, 40L);
		return stops.nextToReport(41L).getValue();
	}

	@Test
	void aSentMarkerLeavesTheChunkAnsweringItsFloorAndRefusingDeliveries() {
		var channel = channel();
		var stops = new SubServerStops();
		long[] reached = {41L};
		var pending = captured(channel, stops, reached);
		reached[0] = 42L;
		var sent = new ArrayList<byte[]>();
		var report = new SubServerStopReport(stops, (dimension, position) ->
			Optional.of(new SubServerChunkVersions.Boundary(reached[0], 4L)), channel, lanes(),
			(edited, update) -> { },
			frame -> {
				sent.add(frame);
				return true;
			});

		assertTrue(report.answer(7L, pending), "the marker goes out");

		assertEquals(1, sent.size(), "one frame, and it is the marker");
		// The assertions a forget on this path breaks: the floor would read zero, which the driver takes as a
		// regression, and the next delivery would build a fresh lane for a unit that is stopping.
		assertEquals(1L, channel.appliedFloor(WORLD, CHUNK),
			"the chunk still answers the floor it had when the freeze took its lane");
		assertEquals(SubServerInputChannel.Routed.FROZEN,
			channel.receive(frame(2L, new UUID(0L, 0xBEEFL))),
			"and a delivery for a stopping unit is still refused");
		assertNull(stops.nextToReport(42L), "and the attempt is not answered twice");
	}

	@Test
	void aMarkerTheLinkDidNotTakeIsARefusalThatPutsTheLanesBack() {
		var channel = channel();
		var stops = new SubServerStops();
		long[] reached = {41L};
		var pending = captured(channel, stops, reached);
		reached[0] = 42L;
		var report = new SubServerStopReport(stops, (dimension, position) ->
			Optional.of(new SubServerChunkVersions.Boundary(reached[0], 4L)), channel, lanes(),
			(edited, update) -> { }, frame -> false);

		assertFalse(report.answer(7L, pending), "a link that did not take the marker is a refusal");

		assertTrue(channel.lane(KEY).isPresent(), "so the lanes go back and the chunk applies inputs again");
		assertEquals(1L, channel.appliedFloor(WORLD, CHUNK), "at the floor it had");
	}

	@Test
	void aMemberWithNoTickPastTheStopIsRefusedAndRestored() {
		var channel = channel();
		var stops = new SubServerStops();
		long[] reached = {41L};
		var pending = captured(channel, stops, reached);
		// The driver's boundary is still the tick the member stopped at, which is what a tail that produced nothing
		// reports: there is no tick past the stop, so there is nothing to name as the frontier.
		var report = new SubServerStopReport(stops, (dimension, position) ->
			Optional.of(new SubServerChunkVersions.Boundary(41L, 4L)), channel, lanes(), (edited, update) -> { },
			frame -> true);

		assertFalse(report.answer(7L, pending), "the reply is refused for want of a tick past the stop");
		assertTrue(channel.lane(KEY).isPresent(), "and the lanes go back");
	}
}
