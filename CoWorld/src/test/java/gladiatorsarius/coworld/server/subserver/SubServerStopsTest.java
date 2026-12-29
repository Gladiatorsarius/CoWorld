package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.protocol.InputPackets;
import gladiatorsarius.coworld.common.protocol.InputRelay;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.deltasync.InputSnapshotCodecs;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The stop book without a server: a real channel, a real lane and a real window, so a capture that quietly takes
 * nothing is caught here rather than in the game test that runs once per CI.
 */
class SubServerStopsTest {
	private static final Identifier WORLD = Identifier.parse("minecraft:overworld");
	private static final ChunkPos CHUNK = new ChunkPos(2, 3);
	private static final ChunkHashComparer.ChunkKey KEY = new ChunkHashComparer.ChunkKey(WORLD, CHUNK);
	private static final TransferUnit UNIT = new TransferUnit(WORLD, Set.of(CHUNK));
	private static final UUID SESSION = new UUID(0L, 0xC0FFEEL);
	private static final long GENERATION = 3L;
	private static final UUID CAUSE = new UUID(0L, 0xACEDL);
	private static final InputPackets.BlockUpdate UPDATE =
		new InputPackets.BlockUpdate(1, 64, 1, "minecraft:andesite");

	private static SubServerInputChannel channel() {
		return new SubServerInputChannel((chunk, session, generation) -> chunk.equals(KEY)
			? Optional.of(new SubServerInputLane(KEY, SESSION, GENERATION, (edited, update) -> { }))
			: Optional.empty());
	}

	private static byte[] frame(long sequence, UUID cause) {
		var action = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
		InputPackets.BlockUpdate.CODEC.encode(action, UPDATE);
		byte[] bytes = new byte[action.readableBytes()];
		action.readBytes(bytes);
		action.release();
		return InputRelay.deliveryFrame(new InputPackets.Delivery(
			new InputPackets.Scope(WORLD, CHUNK.x(), CHUNK.z(), SESSION, GENERATION), sequence, cause, bytes));
	}

	@Test
	void aCaptureKeepsTheWindowItsLaneHeldAndDropsTheLane() {
		var channel = channel();
		assertEquals(SubServerInputChannel.Routed.ACCEPTED, channel.receive(frame(1L, CAUSE)));
		var versions = new SubServerChunkVersions();
		assertTrue(versions.anchor(WORLD, CHUNK, 40L, 3L));
		var stops = new SubServerStops();
		assertTrue(stops.stop(7L, UNIT));

		assertEquals(1, stops.capture(versions, channel, 40L), "the stop is frozen once");
		var pending = stops.nextToReport(41L);

		assertNotNull(pending, "the tail after the capture answers it");
		assertTrue(pending.getValue().windows().containsKey(CHUNK),
			"the bookkeeping its lane held travels with the reply");
		assertTrue(pending.getValue().frozen().containsKey(CHUNK), "and the lane itself is kept for a hand-back");
		assertTrue(channel.snapshot(KEY).isEmpty(), "while the lane is gone, so nothing applies behind the reply");
	}

	@Test
	void theTailThatFrozeTheStopDoesNotAnswerIt() {
		var channel = channel();
		assertEquals(SubServerInputChannel.Routed.ACCEPTED, channel.receive(frame(1L, CAUSE)));
		var versions = new SubServerChunkVersions();
		assertTrue(versions.anchor(WORLD, CHUNK, 40L, 3L));
		var stops = new SubServerStops();
		assertTrue(stops.stop(7L, UNIT));
		stops.capture(versions, channel, 40L);

		assertNull(stops.nextToReport(40L), "the tick after the stop has not completed at the tail that froze it");
		assertNotNull(stops.nextToReport(41L), "it is answered one tail later");
	}

	@Test
	void aWindowPastTheCodecBoundRefusesTheReplyForItsOwnReason() {
		var channel = channel();
		for (int i = 0; i <= InputSnapshotCodecs.LIMITS.pendingCount(); i++) {
			channel.receive(frame(i + 1L, new UUID(0L, 500L + i)));
		}
		var versions = new SubServerChunkVersions();
		assertTrue(versions.anchor(WORLD, CHUNK, 40L, 3L));
		var stops = new SubServerStops();
		assertTrue(stops.stop(9L, UNIT));
		stops.capture(versions, channel, 40L);

		var pending = stops.nextToReport(41L);

		assertNotNull(pending, "the attempt is still answered, with a refusal rather than silence");
		assertNotNull(pending.getValue().refusal(), "a window past the codec's bound cannot be answered");
		assertTrue(pending.getValue().refusal().contains("does not encode"),
			"and the refusal is about the bookkeeping, not about a missing boundary, got "
				+ pending.getValue().refusal());
	}

	@Test
	void anAbortedAttemptHandsItsFrozenLaneBack() {
		var channel = channel();
		assertEquals(SubServerInputChannel.Routed.ACCEPTED, channel.receive(frame(1L, CAUSE)));
		var versions = new SubServerChunkVersions();
		assertTrue(versions.anchor(WORLD, CHUNK, 40L, 3L));
		var stops = new SubServerStops();
		assertTrue(stops.stop(7L, UNIT));
		stops.capture(versions, channel, 40L);

		var dropped = stops.abort(7L);

		assertNotNull(dropped, "an abort drops the attempt");
		assertTrue(dropped.frozen().containsKey(CHUNK), "and hands its frozen lane back");
		assertEquals(SESSION, dropped.frozen().get(CHUNK).ownerSession(), "at the session it was frozen at");
		assertEquals(GENERATION, dropped.frozen().get(CHUNK).generation());
		assertNull(stops.nextToReport(41L), "and no reply is built for it");
	}

	@Test
	void aRepeatedStopIsNotASecondStop() {
		var stops = new SubServerStops();

		assertTrue(stops.stop(7L, UNIT), "the first stop is new");
		assertFalse(stops.stop(7L, UNIT), "the retransmission is not");
	}
}
