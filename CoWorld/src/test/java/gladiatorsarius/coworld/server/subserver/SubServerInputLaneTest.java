package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.protocol.InputPackets;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubServerInputLaneTest {
	private static final Identifier DIMENSION = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final ChunkHashComparer.ChunkKey CHUNK =
		new ChunkHashComparer.ChunkKey(DIMENSION, new ChunkPos(4, -7));
	private static final UUID OWNER = new UUID(0L, 11L);
	private static final UUID OTHER_OWNER = new UUID(0L, 12L);
	private static final long GENERATION = 3L;
	private static final String STONE = "minecraft:stone";
	private static final String DIRT = "minecraft:dirt";

	/** Records what reached the world, in the order it arrived. */
	private static final class Edits implements SubServerInputLane.WorldEdit {
		private final List<InputPackets.BlockUpdate> applied = new ArrayList<>();

		@Override
		public void setBlock(ChunkHashComparer.ChunkKey chunk, InputPackets.BlockUpdate update) {
			assertEquals(CHUNK, chunk);
			applied.add(update);
		}
	}

	private static SubServerInputLane lane(Edits edits) {
		return new SubServerInputLane(CHUNK, OWNER, GENERATION, edits);
	}

	private static byte[] action(InputPackets.BlockUpdate update) {
		FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
		InputPackets.BlockUpdate.CODEC.encode(buf, update);
		byte[] bytes = new byte[buf.readableBytes()];
		buf.readBytes(bytes);
		buf.release();
		return bytes;
	}

	private static InputPackets.Delivery delivery(long sequence, UUID cause, InputPackets.BlockUpdate update) {
		return new InputPackets.Delivery(scope(OWNER, GENERATION), sequence, cause,
			action(update));
	}

	private static InputPackets.Scope scope(UUID owner, long generation) {
		return new InputPackets.Scope(DIMENSION, 4, -7, owner, generation);
	}

	private static InputPackets.BlockUpdate at(int x, int y, int z, String state) {
		return new InputPackets.BlockUpdate(x, y, z, state);
	}

	@Test
	void appliesTheNextDeliveryInSequenceAndAcknowledgesIt() {
		Edits edits = new Edits();
		SubServerInputLane lane = lane(edits);

		assertEquals(Receipt.ACCEPTED, lane.accept(delivery(1, new UUID(0L, 1L), at(1, 64, 2, STONE))));
		var watermark = lane.applyAtTick(100L);

		assertEquals(List.of(at(1, 64, 2, STONE)), edits.applied);
		assertEquals(1L, watermark.orElseThrow().lastAppliedSequence());
		assertEquals(scope(OWNER, GENERATION), watermark.orElseThrow().scope());
	}

	@Test
	void appliesASequenceInOrderNotInArrivalOrder() {
		Edits edits = new Edits();
		SubServerInputLane lane = lane(edits);

		lane.accept(delivery(2, new UUID(0L, 2L), at(2, 64, 2, DIRT)));
		lane.accept(delivery(1, new UUID(0L, 1L), at(1, 64, 2, STONE)));
		lane.applyAtTick(100L);

		assertEquals(List.of(at(1, 64, 2, STONE), at(2, 64, 2, DIRT)), edits.applied);
	}

	@Test
	void holdsAGapWithoutApplyingOrSkippingIt() {
		Edits edits = new Edits();
		SubServerInputLane lane = lane(edits);

		assertEquals(Receipt.ACCEPTED, lane.accept(delivery(2, new UUID(0L, 2L), at(2, 64, 2, DIRT))));
		var watermark = lane.applyAtTick(100L);

		assertTrue(edits.applied.isEmpty());
		assertEquals(0L, watermark.orElseThrow().lastAppliedSequence());
	}

	@Test
	void aLaterTickAppliesThePrefixOnceTheGapIsFilled() {
		Edits edits = new Edits();
		SubServerInputLane lane = lane(edits);

		lane.accept(delivery(2, new UUID(0L, 2L), at(2, 64, 2, DIRT)));
		lane.applyAtTick(100L);
		lane.accept(delivery(1, new UUID(0L, 1L), at(1, 64, 2, STONE)));
		var watermark = lane.applyAtTick(101L);

		assertEquals(List.of(at(1, 64, 2, STONE), at(2, 64, 2, DIRT)), edits.applied);
		assertEquals(2L, watermark.orElseThrow().lastAppliedSequence());
	}

	@Test
	void anExactRetryIsADuplicateAndIsAppliedOnce() {
		Edits edits = new Edits();
		SubServerInputLane lane = lane(edits);
		UUID cause = new UUID(0L, 1L);

		lane.accept(delivery(1, cause, at(1, 64, 2, STONE)));
		lane.applyAtTick(100L);
		assertEquals(Receipt.DUPLICATE, lane.accept(delivery(1, cause, at(1, 64, 2, STONE))));
		lane.applyAtTick(101L);

		assertEquals(List.of(at(1, 64, 2, STONE)), edits.applied);
	}

	@Test
	void oneCauseAtTwoSequencesConflicts() {
		Edits edits = new Edits();
		SubServerInputLane lane = lane(edits);
		UUID cause = new UUID(0L, 1L);

		lane.accept(delivery(1, cause, at(1, 64, 2, STONE)));

		assertEquals(Receipt.CONFLICT, lane.accept(delivery(2, cause, at(1, 64, 2, STONE))));
	}

	@Test
	void oneSequenceWithTwoActionsConflicts() {
		Edits edits = new Edits();
		SubServerInputLane lane = lane(edits);

		lane.accept(delivery(1, new UUID(0L, 1L), at(1, 64, 2, STONE)));

		assertEquals(Receipt.CONFLICT, lane.accept(delivery(1, new UUID(0L, 2L), at(1, 64, 2, DIRT))));
	}

	@Test
	void anotherChunkOwnerOrGenerationIsTheWrongScope() {
		Edits edits = new Edits();
		SubServerInputLane lane = lane(edits);

		InputPackets.Scope otherChunk = new InputPackets.Scope(DIMENSION, 5, -7, OWNER, GENERATION);
		InputPackets.Scope otherDimension = new InputPackets.Scope(
			Identifier.fromNamespaceAndPath("minecraft", "the_nether"), 4, -7, OWNER, GENERATION);
		assertEquals(Receipt.WRONG_SCOPE, lane.accept(new InputPackets.Delivery(otherChunk, 1,
			new UUID(0L, 1L), action(at(1, 64, 2, STONE)))));
		assertEquals(Receipt.WRONG_SCOPE, lane.accept(new InputPackets.Delivery(otherDimension, 1,
			new UUID(0L, 1L), action(at(1, 64, 2, STONE)))));
		assertEquals(Receipt.WRONG_SCOPE, lane.accept(new InputPackets.Delivery(scope(OTHER_OWNER, GENERATION), 1,
			new UUID(0L, 1L), action(at(1, 64, 2, STONE)))));
		assertEquals(Receipt.WRONG_SCOPE, lane.accept(new InputPackets.Delivery(scope(OWNER, GENERATION + 1), 1,
			new UUID(0L, 1L), action(at(1, 64, 2, STONE)))));

		lane.applyAtTick(100L);
		assertTrue(edits.applied.isEmpty());
	}

	@Test
	void anActionThatIsNotOneBlockUpdateIsMalformed() {
		Edits edits = new Edits();
		SubServerInputLane lane = lane(edits);
		InputPackets.Scope scope = scope(OWNER, GENERATION);

		assertEquals(Receipt.MALFORMED, lane.accept(new InputPackets.Delivery(scope, 1, new UUID(0L, 1L),
			new byte[]{1, 2, 3})));
		assertEquals(Receipt.MALFORMED, lane.accept(new InputPackets.Delivery(scope, 1, new UUID(0L, 1L),
			trailing(at(1, 64, 2, STONE)))));

		lane.applyAtTick(100L);
		assertTrue(edits.applied.isEmpty());
	}

	@Test
	void aTickThatDoesNotAdvanceAppliesNothing() {
		Edits edits = new Edits();
		SubServerInputLane lane = lane(edits);

		lane.accept(delivery(1, new UUID(0L, 1L), at(1, 64, 2, STONE)));
		lane.applyAtTick(100L);
		assertTrue(lane.applyAtTick(100L).isEmpty());
		assertTrue(lane.applyAtTick(99L).isEmpty());

		assertEquals(List.of(at(1, 64, 2, STONE)), edits.applied);
	}

	@Test
	void aThrowingEditRetiresTheLaneInsteadOfRetrying() {
		SubServerInputLane lane = new SubServerInputLane(CHUNK, OWNER, GENERATION, (chunk, update) -> {
			throw new IllegalStateException("state refused");
		});
		lane.accept(delivery(1, new UUID(0L, 1L), at(1, 64, 2, "minecraft:not_a_block")));

		assertThrows(IllegalStateException.class, () -> lane.applyAtTick(100L));

		assertEquals(Receipt.RETIRED, lane.accept(delivery(2, new UUID(0L, 2L), at(2, 64, 2, DIRT))));
		assertTrue(lane.applyAtTick(101L).isEmpty());
	}

	@Test
	void aRetiredLaneTakesNothingMore() {
		Edits edits = new Edits();
		SubServerInputLane lane = lane(edits);

		lane.retire();

		assertEquals(Receipt.RETIRED, lane.accept(delivery(1, new UUID(0L, 1L), at(1, 64, 2, STONE))));
		assertTrue(lane.applyAtTick(100L).isEmpty());
		assertTrue(edits.applied.isEmpty());
	}

	@Test
	void theWatermarkStaysAvailableOutsideItsTick() {
		Edits edits = new Edits();
		SubServerInputLane lane = lane(edits);

		assertTrue(lane.watermark().isEmpty());
		lane.accept(delivery(1, new UUID(0L, 1L), at(1, 64, 2, STONE)));
		lane.applyAtTick(100L);

		assertEquals(1L, lane.watermark().orElseThrow().lastAppliedSequence());
	}

	@Test
	void aNegativeTickIsRefused() {
		Edits edits = new Edits();
		SubServerInputLane lane = lane(edits);

		assertThrows(IllegalArgumentException.class, () -> lane.applyAtTick(-1L));
	}

	@Test
	void refusesAnIncompleteLane() {
		Edits edits = new Edits();

		assertThrows(NullPointerException.class, () -> new SubServerInputLane(null, OWNER, GENERATION, edits));
		assertThrows(NullPointerException.class, () -> new SubServerInputLane(CHUNK, null, GENERATION, edits));
		assertThrows(NullPointerException.class, () -> new SubServerInputLane(CHUNK, OWNER, GENERATION, null));
		assertThrows(IllegalArgumentException.class, () -> new SubServerInputLane(CHUNK, OWNER, -1, edits));
	}

	@Test
	void reportsTheChunkItIsFor() {
		SubServerInputLane lane = lane(new Edits());

		assertEquals(CHUNK, lane.chunk());
		assertEquals(new ChunkPos(4, -7), lane.position());
		assertEquals(0L, lane.applyAtTick(0L).orElseThrow().lastAppliedSequence());
	}

	private static byte[] trailing(InputPackets.BlockUpdate update) {
		FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
		InputPackets.BlockUpdate.CODEC.encode(buf, update);
		buf.writeByte(0);
		byte[] bytes = new byte[buf.readableBytes()];
		buf.readBytes(bytes);
		buf.release();
		return bytes;
	}
}
