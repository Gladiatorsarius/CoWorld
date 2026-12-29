package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.inputsync.InputScope;
import gladiatorsarius.coworld.common.protocol.InputPackets;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static gladiatorsarius.coworld.server.deltasync.InputRouting.Forwarded;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InputRoutingTest {
	private static final Identifier DIMENSION = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final ChunkHashComparer.ChunkKey CHUNK =
		new ChunkHashComparer.ChunkKey(DIMENSION, new ChunkPos(2, 9));
	private static final ChunkHashComparer.ChunkKey OTHER_CHUNK =
		new ChunkHashComparer.ChunkKey(DIMENSION, new ChunkPos(3, 9));
	private static final UUID OWNER = new UUID(0L, 21L);
	private static final UUID OTHER_OWNER = new UUID(0L, 22L);
	private static final long GENERATION = 2L;
	private static final UUID CAUSE = new UUID(0L, 31L);
	private static final UUID OTHER_CAUSE = new UUID(0L, 32L);
	private static final InputPackets.BlockUpdate UPDATE =
		new InputPackets.BlockUpdate(1, 64, 2, "minecraft:stone");

	private static InputPackets.Watermark watermark(ChunkHashComparer.ChunkKey chunk, UUID owner, long generation,
			long applied) {
		return new InputPackets.Watermark(new InputPackets.Scope(chunk.dimension(), chunk.position().x(),
			chunk.position().z(), owner, generation), applied);
	}

	private static InputPackets.BlockUpdate decode(byte[] action) {
		FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.wrappedBuffer(action));
		try {
			return InputPackets.BlockUpdate.CODEC.decode(buf);
		} finally {
			buf.release();
		}
	}

	@Test
	void aResumeForATargetRoutedElsewhereIsRefused() {
		InputRouting routing = new InputRouting();
		routing.forward(CHUNK, OWNER, GENERATION, CAUSE, UPDATE);
		assertTrue(routing.pause(CHUNK, OWNER, GENERATION), "the target is held for an attempt");

		assertFalse(routing.resume(CHUNK, OTHER_OWNER, GENERATION),
			"another session's resume is not this target's");
		assertTrue(routing.paused(CHUNK), "so the target stays held");
		assertTrue(routing.resume(CHUNK, OWNER, GENERATION), "its own route releases it");
		assertFalse(routing.paused(CHUNK));
	}

	@Test
	void theFirstActionIsForwardedAsSequenceOne() {
		InputRouting routing = new InputRouting();

		var result = routing.forward(CHUNK, OWNER, GENERATION, CAUSE, UPDATE);

		assertEquals(Forwarded.SENT, result.forwarded());
		var delivery = result.delivery().orElseThrow();
		assertEquals(1L, delivery.sequence());
		assertEquals(CAUSE, delivery.cause());
		assertEquals(new InputPackets.Scope(DIMENSION, 2, 9, OWNER, GENERATION), delivery.scope());
		assertEquals(UPDATE, decode(delivery.action()));
	}

	@Test
	void aRetriedCauseKeepsItsSequence() {
		InputRouting routing = new InputRouting();
		long first = routing.forward(CHUNK, OWNER, GENERATION, CAUSE, UPDATE).delivery().orElseThrow().sequence();

		var retry = routing.forward(CHUNK, OWNER, GENERATION, CAUSE, UPDATE).delivery().orElseThrow();

		assertEquals(1L, first);
		assertEquals(first, retry.sequence());
	}

	@Test
	void aNewCauseGetsTheNextSequence() {
		InputRouting routing = new InputRouting();
		routing.forward(CHUNK, OWNER, GENERATION, CAUSE, UPDATE);

		var second = routing.forward(CHUNK, OWNER, GENERATION, OTHER_CAUSE, UPDATE).delivery().orElseThrow();

		assertEquals(2L, second.sequence());
		assertEquals(OTHER_CAUSE, second.cause());
	}

	@Test
	void sequencesArePerTargetNotGlobal() {
		InputRouting routing = new InputRouting();
		routing.forward(CHUNK, OWNER, GENERATION, CAUSE, UPDATE);

		var other = routing.forward(OTHER_CHUNK, OWNER, GENERATION, OTHER_CAUSE, UPDATE).delivery().orElseThrow();

		assertEquals(1L, other.sequence());
	}

	@Test
	void anActionForAnotherOwnerIsNotForwarded() {
		InputRouting routing = new InputRouting();
		routing.forward(CHUNK, OWNER, GENERATION, CAUSE, UPDATE);

		assertEquals(Forwarded.UNROUTED,
			routing.forward(CHUNK, OTHER_OWNER, GENERATION, OTHER_CAUSE, UPDATE).forwarded());
		assertEquals(Forwarded.UNROUTED,
			routing.forward(CHUNK, OWNER, GENERATION + 1, OTHER_CAUSE, UPDATE).forwarded());
		assertTrue(routing.forward(CHUNK, OWNER, GENERATION + 1, OTHER_CAUSE, UPDATE).delivery().isEmpty());
	}

	@Test
	void anAcknowledgedActionHasNothingLeftToForward() {
		InputRouting routing = new InputRouting();
		routing.forward(CHUNK, OWNER, GENERATION, CAUSE, UPDATE);
		assertTrue(routing.acknowledge(watermark(CHUNK, OWNER, GENERATION, 1L)));

		var retry = routing.forward(CHUNK, OWNER, GENERATION, CAUSE, UPDATE);

		assertEquals(Forwarded.ALREADY_APPLIED, retry.forwarded());
		assertTrue(retry.delivery().isEmpty());
	}

	@Test
	void theAcknowledgedFloorIsReportedPerTarget() {
		InputRouting routing = new InputRouting();
		routing.forward(CHUNK, OWNER, GENERATION, CAUSE, UPDATE);
		routing.forward(OTHER_CHUNK, OWNER, GENERATION, OTHER_CAUSE, UPDATE);
		routing.acknowledge(watermark(CHUNK, OWNER, GENERATION, 1L));

		var floors = routing.floors();

		assertEquals(1L, floors.get(CHUNK).lastAppliedSequence());
		assertEquals(0L, floors.get(OTHER_CHUNK).lastAppliedSequence());
		assertEquals(new InputScope<>(CHUNK, OWNER, GENERATION), floors.get(CHUNK).scope());
	}

	@Test
	void anAcknowledgementForAnUnknownTargetOrAnotherScopeIsRefused() {
		InputRouting routing = new InputRouting();
		routing.forward(CHUNK, OWNER, GENERATION, CAUSE, UPDATE);

		assertFalse(routing.acknowledge(watermark(OTHER_CHUNK, OWNER, GENERATION, 1L)));
		assertFalse(routing.acknowledge(watermark(CHUNK, OTHER_OWNER, GENERATION, 1L)));
		assertFalse(routing.acknowledge(watermark(CHUNK, OWNER, GENERATION + 1, 1L)));
		assertFalse(routing.acknowledge(watermark(CHUNK, OWNER, GENERATION, 2L)));
		assertEquals(0L, routing.floors().get(CHUNK).lastAppliedSequence());
	}

	@Test
	void anAcknowledgementBelowTheFloorIsRefused() {
		InputRouting routing = new InputRouting();
		routing.forward(CHUNK, OWNER, GENERATION, CAUSE, UPDATE);
		routing.forward(CHUNK, OWNER, GENERATION, OTHER_CAUSE, UPDATE);
		assertTrue(routing.acknowledge(watermark(CHUNK, OWNER, GENERATION, 2L)));

		assertFalse(routing.acknowledge(watermark(CHUNK, OWNER, GENERATION, 1L)));
		assertEquals(2L, routing.floors().get(CHUNK).lastAppliedSequence());
	}

	@Test
	void aRouteIsReportedOnlyOnceATargetHasAnAction() {
		InputRouting routing = new InputRouting();

		assertTrue(routing.route(CHUNK).isEmpty());
		routing.forward(CHUNK, OWNER, GENERATION, CAUSE, UPDATE);

		assertEquals(new InputScope<>(CHUNK, OWNER, GENERATION), routing.route(CHUNK).orElseThrow());
	}

	@Test
	void refusesIncompleteSubmissions() {
		InputRouting routing = new InputRouting();

		assertThrows(NullPointerException.class,
			() -> routing.forward(null, OWNER, GENERATION, CAUSE, UPDATE));
		assertThrows(NullPointerException.class,
			() -> routing.forward(CHUNK, null, GENERATION, CAUSE, UPDATE));
		assertThrows(NullPointerException.class,
			() -> routing.forward(CHUNK, OWNER, GENERATION, null, UPDATE));
		assertThrows(NullPointerException.class,
			() -> routing.forward(CHUNK, OWNER, GENERATION, CAUSE, null));
		assertThrows(IllegalArgumentException.class,
			() -> routing.forward(CHUNK, OWNER, -1L, CAUSE, UPDATE));
		assertThrows(NullPointerException.class, () -> routing.acknowledge(null));
	}

	@Test
	void aResultCarriesADeliveryExactlyWhenItIsForwarded() {
		assertThrows(IllegalArgumentException.class, () -> new InputRouting.Result(Forwarded.SENT, java.util.Optional.empty()));
		assertThrows(IllegalArgumentException.class, () -> new InputRouting.Result(Forwarded.HELD,
			java.util.Optional.of(new InputPackets.Delivery(
				new InputPackets.Scope(DIMENSION, 2, 9, OWNER, GENERATION), 1L, CAUSE, new byte[]{1}))));
	}

	@Test
	void aPausedTargetRetainsItsActionUntilRoutingResumes() {
		InputRouting routing = new InputRouting();
		routing.forward(CHUNK, OWNER, GENERATION, CAUSE, UPDATE);
		assertTrue(routing.pause(CHUNK, OWNER, GENERATION));

		var held = routing.forward(CHUNK, OWNER, GENERATION, OTHER_CAUSE, UPDATE);

		assertEquals(Forwarded.HELD, held.forwarded());
		assertTrue(held.delivery().isEmpty());
		assertTrue(routing.resume(CHUNK, OWNER, GENERATION));
		var resumed = routing.forward(CHUNK, OWNER, GENERATION, OTHER_CAUSE, UPDATE).delivery().orElseThrow();
		assertEquals(2L, resumed.sequence());
	}

	@Test
	void pausingAnotherTargetOrScopeIsRefused() {
		InputRouting routing = new InputRouting();
		routing.forward(CHUNK, OWNER, GENERATION, CAUSE, UPDATE);

		assertTrue(routing.pause(OTHER_CHUNK, OWNER, GENERATION),
			"a target nothing was sent for is still remembered as held, which is what holds its first action");
		assertFalse(routing.pause(CHUNK, OTHER_OWNER, GENERATION), "a target routed elsewhere is not this pause");
		assertFalse(routing.pause(CHUNK, OWNER, GENERATION + 1), "nor is another generation");
		assertTrue(routing.resume(OTHER_CHUNK, OWNER, GENERATION), "resuming a remembered hold always succeeds");
		assertThrows(NullPointerException.class, () -> routing.pause(null, OWNER, GENERATION));
		assertThrows(NullPointerException.class, () -> routing.resume(null, OWNER, GENERATION));
	}
	@Test
	void aTargetPausedBeforeAnythingWasSentHoldsItsFirstAction() {
		var routing = new InputRouting();

		assertTrue(routing.pause(CHUNK, OWNER, GENERATION), "a target nothing was sent for can still be paused");
		assertEquals(Forwarded.HELD, routing.forward(CHUNK, OWNER, GENERATION, CAUSE, UPDATE).forwarded(),
			"so the first action of a handover is held instead of being sent to an owner that is stopping");

		assertTrue(routing.replay(OWNER).isEmpty(),
			"and the sequencer holds it too, so a resend does not hand it out while the target is paused");

		assertTrue(routing.resume(CHUNK, OWNER, GENERATION), "the attempt failed and the target resumes");
		assertEquals(Forwarded.SENT, routing.forward(CHUNK, OWNER, GENERATION, OTHER_CAUSE, UPDATE).forwarded(),
			"and the owner receives actions again");
	}

}
