package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.inputsync.InputReplayWindow;
import gladiatorsarius.coworld.common.protocol.InputPackets;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.subserver.SubServerInputLane;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static gladiatorsarius.coworld.server.subserver.SubServerInputLane.Receipt;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The generation move, from both ends: the real server's sequencer committing against an installed snapshot's
 * watermark, and the new owner's lane continuing from that same snapshot.
 */
class InputHandoverTest {
	private static final Identifier DIMENSION = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final ChunkHashComparer.ChunkKey CHUNK =
		new ChunkHashComparer.ChunkKey(DIMENSION, new ChunkPos(6, -2));
	private static final ChunkHashComparer.ChunkKey OTHER_CHUNK =
		new ChunkHashComparer.ChunkKey(DIMENSION, new ChunkPos(7, -2));
	private static final UUID OLD_OWNER = new UUID(0L, 41L);
	private static final UUID NEW_OWNER = new UUID(0L, 42L);
	private static final long OLD_GENERATION = 1L;
	private static final long NEW_GENERATION = 2L;
	private static final UUID CAUSE_A = new UUID(0L, 51L);
	private static final UUID CAUSE_B = new UUID(0L, 52L);
	private static final UUID CAUSE_C = new UUID(0L, 53L);

	private static final InputPackets.BlockUpdate UPDATE_A =
		new InputPackets.BlockUpdate(1, 64, 2, "minecraft:stone");
	private static final InputPackets.BlockUpdate UPDATE_B =
		new InputPackets.BlockUpdate(2, 64, 2, "minecraft:dirt");
	private static final InputPackets.BlockUpdate UPDATE_C =
		new InputPackets.BlockUpdate(3, 64, 2, "minecraft:gravel");

	/** What reached the world in one lane's lifetime. */
	private static final class Edits implements SubServerInputLane.WorldEdit {
		private final List<InputPackets.BlockUpdate> applied = new ArrayList<>();

		@Override
		public void setBlock(ChunkHashComparer.ChunkKey chunk, InputPackets.BlockUpdate update) {
			assertEquals(CHUNK, chunk);
			applied.add(update);
		}
	}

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

	/**
	 * The whole handover: one input applied before it, two in flight across it, and every one of them applied exactly
	 * once.
	 */
	@Test
	void aHandoverNeitherDropsNorRepeatsAnInput() {
		InputRouting routing = new InputRouting();
		Edits oldEdits = new Edits();
		var oldLane = new SubServerInputLane(CHUNK, OLD_OWNER, OLD_GENERATION, oldEdits);

		var first = routing.forward(CHUNK, OLD_OWNER, OLD_GENERATION, CAUSE_A, UPDATE_A).delivery().orElseThrow();
		assertEquals(Receipt.ACCEPTED, oldLane.accept(first));
		assertEquals(1L, oldLane.applyAtTick(100L).orElseThrow().lastAppliedSequence());
		assertTrue(routing.acknowledge(watermark(CHUNK, OLD_OWNER, OLD_GENERATION, 1L)));

		var second = routing.forward(CHUNK, OLD_OWNER, OLD_GENERATION, CAUSE_B, UPDATE_B).delivery().orElseThrow();
		var third = routing.forward(CHUNK, OLD_OWNER, OLD_GENERATION, CAUSE_C, UPDATE_C).delivery().orElseThrow();
		assertEquals(Receipt.ACCEPTED, oldLane.accept(second));
		assertEquals(Receipt.ACCEPTED, oldLane.accept(third));

		var carried = oldLane.snapshot();
		assertTrue(routing.commit(CHUNK, OLD_OWNER, OLD_GENERATION, NEW_OWNER, NEW_GENERATION,
			watermark(CHUNK, OLD_OWNER, OLD_GENERATION, carried.watermark().lastAppliedSequence())));

		Edits newEdits = new Edits();
		var newLane = SubServerInputLane.restore(CHUNK, NEW_OWNER, NEW_GENERATION, newEdits, carried);
		assertEquals(3L, newLane.applyAtTick(50L).orElseThrow().lastAppliedSequence());

		assertEquals(List.of(UPDATE_A), oldEdits.applied);
		assertEquals(List.of(UPDATE_B, UPDATE_C), newEdits.applied);
		assertTrue(routing.acknowledge(watermark(CHUNK, NEW_OWNER, NEW_GENERATION, 3L)));
		assertEquals(3L, routing.floors().get(CHUNK).lastAppliedSequence());
	}

	@Test
	void theCarriedInputsAreNotAppliedTwiceWhenTheOldDeliveryIsResent() {
		InputRouting routing = new InputRouting();
		var oldLane = new SubServerInputLane(CHUNK, OLD_OWNER, OLD_GENERATION, new Edits());
		var first = routing.forward(CHUNK, OLD_OWNER, OLD_GENERATION, CAUSE_A, UPDATE_A).delivery().orElseThrow();
		oldLane.accept(first);
		oldLane.applyAtTick(100L);
		routing.acknowledge(watermark(CHUNK, OLD_OWNER, OLD_GENERATION, 1L));
		var second = routing.forward(CHUNK, OLD_OWNER, OLD_GENERATION, CAUSE_B, UPDATE_B).delivery().orElseThrow();
		oldLane.accept(second);
		var carried = oldLane.snapshot();
		routing.commit(CHUNK, OLD_OWNER, OLD_GENERATION, NEW_OWNER, NEW_GENERATION,
			watermark(CHUNK, OLD_OWNER, OLD_GENERATION, 1L));

		Edits newEdits = new Edits();
		var newLane = SubServerInputLane.restore(CHUNK, NEW_OWNER, NEW_GENERATION, newEdits, carried);
		var resent = new InputPackets.Delivery(
			new InputPackets.Scope(DIMENSION, 6, -2, NEW_OWNER, NEW_GENERATION), second.sequence(),
			second.cause(), second.action());

		assertEquals(Receipt.DUPLICATE, newLane.accept(resent));
		assertEquals(2L, newLane.applyAtTick(50L).orElseThrow().lastAppliedSequence());
		assertEquals(List.of(UPDATE_B), newEdits.applied);
	}

	@Test
	void anAppliedInputStaysAppliedAcrossTheHandover() {
		InputRouting routing = new InputRouting();
		var oldLane = new SubServerInputLane(CHUNK, OLD_OWNER, OLD_GENERATION, new Edits());
		var first = routing.forward(CHUNK, OLD_OWNER, OLD_GENERATION, CAUSE_A, UPDATE_A).delivery().orElseThrow();
		oldLane.accept(first);
		oldLane.applyAtTick(100L);
		routing.acknowledge(watermark(CHUNK, OLD_OWNER, OLD_GENERATION, 1L));
		var carried = oldLane.snapshot();
		routing.commit(CHUNK, OLD_OWNER, OLD_GENERATION, NEW_OWNER, NEW_GENERATION,
			watermark(CHUNK, OLD_OWNER, OLD_GENERATION, 1L));

		Edits newEdits = new Edits();
		var newLane = SubServerInputLane.restore(CHUNK, NEW_OWNER, NEW_GENERATION, newEdits, carried);
		newLane.applyAtTick(50L);

		assertEquals(Receipt.WRONG_SCOPE, newLane.accept(first));
		assertTrue(newEdits.applied.isEmpty());
	}

	@Test
	void afterTheCommitTheNewOwnerIsTheOneServed() {
		InputRouting routing = new InputRouting();
		routing.forward(CHUNK, OLD_OWNER, OLD_GENERATION, CAUSE_A, UPDATE_A);
		routing.acknowledge(watermark(CHUNK, OLD_OWNER, OLD_GENERATION, 1L));
		routing.commit(CHUNK, OLD_OWNER, OLD_GENERATION, NEW_OWNER, NEW_GENERATION,
			watermark(CHUNK, OLD_OWNER, OLD_GENERATION, 1L));

		assertEquals(InputRouting.Forwarded.UNROUTED,
			routing.forward(CHUNK, OLD_OWNER, OLD_GENERATION, CAUSE_B, UPDATE_B).forwarded());
		var next = routing.forward(CHUNK, NEW_OWNER, NEW_GENERATION, CAUSE_B, UPDATE_B).delivery().orElseThrow();
		assertEquals(2L, next.sequence());
		assertEquals(NEW_OWNER, next.scope().ownerSession());
		assertEquals(NEW_GENERATION, next.scope().generation());
		assertEquals(UPDATE_B, decode(next.action()));
	}

	@Test
	void aCommitOnAnUnknownTargetOrAnotherScopeIsRefused() {
		InputRouting routing = new InputRouting();
		routing.forward(CHUNK, OLD_OWNER, OLD_GENERATION, CAUSE_A, UPDATE_A);

		assertFalse(routing.commit(OTHER_CHUNK, OLD_OWNER, OLD_GENERATION, NEW_OWNER, NEW_GENERATION,
			watermark(OTHER_CHUNK, OLD_OWNER, OLD_GENERATION, 0L)));
		assertFalse(routing.commit(CHUNK, NEW_OWNER, OLD_GENERATION, NEW_OWNER, NEW_GENERATION,
			watermark(CHUNK, NEW_OWNER, OLD_GENERATION, 0L)));
		assertFalse(routing.commit(CHUNK, OLD_OWNER, OLD_GENERATION + 1, NEW_OWNER, NEW_GENERATION,
			watermark(CHUNK, OLD_OWNER, OLD_GENERATION + 1, 0L)));
	}

	@Test
	void aCommitWhoseSnapshotNamesAnotherTargetOrSessionIsRefused() {
		InputRouting routing = new InputRouting();
		routing.forward(CHUNK, OLD_OWNER, OLD_GENERATION, CAUSE_A, UPDATE_A);

		assertFalse(routing.commit(CHUNK, OLD_OWNER, OLD_GENERATION, NEW_OWNER, NEW_GENERATION,
			watermark(OTHER_CHUNK, OLD_OWNER, OLD_GENERATION, 0L)));
		assertFalse(routing.commit(CHUNK, OLD_OWNER, OLD_GENERATION, NEW_OWNER, NEW_GENERATION,
			watermark(CHUNK, NEW_OWNER, OLD_GENERATION, 0L)));
		assertFalse(routing.commit(CHUNK, OLD_OWNER, OLD_GENERATION, NEW_OWNER, NEW_GENERATION,
			watermark(CHUNK, OLD_OWNER, NEW_GENERATION, 0L)));
	}

	@Test
	void aCommitThatWouldDropAnAcknowledgedInputOrInventOneIsRefused() {
		InputRouting routing = new InputRouting();
		routing.forward(CHUNK, OLD_OWNER, OLD_GENERATION, CAUSE_A, UPDATE_A);
		routing.forward(CHUNK, OLD_OWNER, OLD_GENERATION, CAUSE_B, UPDATE_B);
		routing.acknowledge(watermark(CHUNK, OLD_OWNER, OLD_GENERATION, 1L));

		assertFalse(routing.commit(CHUNK, OLD_OWNER, OLD_GENERATION, NEW_OWNER, NEW_GENERATION,
			watermark(CHUNK, OLD_OWNER, OLD_GENERATION, 0L)));
		assertFalse(routing.commit(CHUNK, OLD_OWNER, OLD_GENERATION, NEW_OWNER, NEW_GENERATION,
			watermark(CHUNK, OLD_OWNER, OLD_GENERATION, 3L)));

		assertTrue(routing.commit(CHUNK, OLD_OWNER, OLD_GENERATION, NEW_OWNER, NEW_GENERATION,
			watermark(CHUNK, OLD_OWNER, OLD_GENERATION, 1L)));
	}

	@Test
	void aCommitThatDoesNotAdvanceTheGenerationIsRefused() {
		InputRouting routing = new InputRouting();
		routing.forward(CHUNK, OLD_OWNER, OLD_GENERATION, CAUSE_A, UPDATE_A);

		assertFalse(routing.commit(CHUNK, OLD_OWNER, OLD_GENERATION, NEW_OWNER, OLD_GENERATION,
			watermark(CHUNK, OLD_OWNER, OLD_GENERATION, 0L)));
	}

	@Test
	void aRestoredLaneRefusesASnapshotFromAnotherTargetOrALaterGeneration() {
		var oldLane = new SubServerInputLane(CHUNK, OLD_OWNER, OLD_GENERATION, new Edits());
		var carried = oldLane.snapshot();

		assertThrows(IllegalArgumentException.class,
			() -> SubServerInputLane.restore(OTHER_CHUNK, NEW_OWNER, NEW_GENERATION, new Edits(), carried));
		assertThrows(IllegalArgumentException.class,
			() -> SubServerInputLane.restore(CHUNK, NEW_OWNER, OLD_GENERATION, new Edits(), carried));
		assertThrows(NullPointerException.class,
			() -> SubServerInputLane.restore(CHUNK, NEW_OWNER, NEW_GENERATION, new Edits(), null));
		assertThrows(NullPointerException.class,
			() -> SubServerInputLane.restore(CHUNK, NEW_OWNER, NEW_GENERATION, null, carried));
	}

	@Test
	void aRestoredLaneStartsAtTheSnapshotsWatermark() {
		var oldLane = new SubServerInputLane(CHUNK, OLD_OWNER, OLD_GENERATION, new Edits());
		var carried = oldLane.snapshot();

		var newLane = SubServerInputLane.restore(CHUNK, NEW_OWNER, NEW_GENERATION, new Edits(), carried);

		assertTrue(newLane.watermark().isEmpty());
		assertEquals(0L, newLane.applyAtTick(10L).orElseThrow().lastAppliedSequence());
		assertEquals(new InputPackets.Scope(DIMENSION, 6, -2, NEW_OWNER, NEW_GENERATION),
			newLane.watermark().orElseThrow().scope());
	}

	@Test
	void aSnapshotCannotBeTakenFromARetiredLane() {
		var oldLane = new SubServerInputLane(CHUNK, OLD_OWNER, OLD_GENERATION, new Edits());
		oldLane.retire();

		assertThrows(IllegalStateException.class, oldLane::snapshot);
	}

	@Test
	void aRestoredLaneKeepsOrderingFromItsFloor() {
		Edits edits = new Edits();
		var oldLane = new SubServerInputLane(CHUNK, OLD_OWNER, OLD_GENERATION, new Edits());
		var carried = oldLane.snapshot();
		var newLane = SubServerInputLane.restore(CHUNK, NEW_OWNER, NEW_GENERATION, edits, carried);

		assertEquals(Receipt.ACCEPTED, newLane.accept(new InputPackets.Delivery(
			new InputPackets.Scope(DIMENSION, 6, -2, NEW_OWNER, NEW_GENERATION), 2L, CAUSE_B,
			action(UPDATE_B))));
		assertEquals(Receipt.ACCEPTED, newLane.accept(new InputPackets.Delivery(
			new InputPackets.Scope(DIMENSION, 6, -2, NEW_OWNER, NEW_GENERATION), 1L, CAUSE_A,
			action(UPDATE_A))));

		assertEquals(2L, newLane.applyAtTick(10L).orElseThrow().lastAppliedSequence());
		assertEquals(List.of(UPDATE_A, UPDATE_B), edits.applied);
	}

	private static byte[] action(InputPackets.BlockUpdate update) {
		FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
		InputPackets.BlockUpdate.CODEC.encode(buf, update);
		byte[] bytes = new byte[buf.readableBytes()];
		buf.readBytes(bytes);
		buf.release();
		return bytes;
	}
}
