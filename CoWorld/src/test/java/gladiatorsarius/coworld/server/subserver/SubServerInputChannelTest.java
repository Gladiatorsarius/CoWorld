package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.protocol.InputPackets;
import gladiatorsarius.coworld.common.protocol.InputRelay;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Optional;
import java.util.UUID;

import static gladiatorsarius.coworld.server.subserver.SubServerInputChannel.Routed;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubServerInputChannelTest {
	private static final Identifier DIMENSION = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final ChunkHashComparer.ChunkKey CHUNK =
		new ChunkHashComparer.ChunkKey(DIMENSION, new ChunkPos(1, 1));
	private static final ChunkHashComparer.ChunkKey SECOND =
		new ChunkHashComparer.ChunkKey(DIMENSION, new ChunkPos(2, 1));
	private static final ChunkHashComparer.ChunkKey UNOWNED =
		new ChunkHashComparer.ChunkKey(DIMENSION, new ChunkPos(3, 1));
	private static final UUID OWNER = new UUID(0L, 71L);
	private static final UUID OTHER_OWNER = new UUID(0L, 72L);
	private static final long GENERATION = 5L;
	private static final UUID CAUSE = new UUID(0L, 81L);
	/** A second cause: one cause is one action, so reusing it is a conflict rather than the next delivery. */
	private static final UUID NEXT_CAUSE = new UUID(0L, 82L);
	private static final InputPackets.BlockUpdate UPDATE =
		new InputPackets.BlockUpdate(1, 64, 1, "minecraft:stone");

	/** A child that owns {@link #CHUNK} and {@link #SECOND} at one session and generation, and nothing else. */
	private static final class Owned implements SubServerInputChannel.Lanes {
		private final List<InputPackets.BlockUpdate> applied = new ArrayList<>();
		private final Map<ChunkHashComparer.ChunkKey, SubServerInputLane> lanes = new HashMap<>();
		private final Set<ChunkHashComparer.ChunkKey> left = new HashSet<>();
		private final boolean refuseEverything;

		/** The unit this chunk was in leaves, the way a commit to another owner takes it away. */
		private void disown(ChunkHashComparer.ChunkKey chunk) {
			left.add(chunk);
		}

		@Override
		public boolean owns(ChunkHashComparer.ChunkKey chunk, UUID ownerSession, long generation) {
			if (left.contains(chunk)) return false;
			if (!OWNER.equals(ownerSession) || generation != GENERATION) return false;
			return chunk.equals(CHUNK) || chunk.equals(SECOND);
		}

		private Owned(boolean refuseEverything) {
			this.refuseEverything = refuseEverything;
		}

		@Override
		public Optional<SubServerInputLane> laneFor(ChunkHashComparer.ChunkKey chunk, UUID ownerSession,
				long generation) {
			if (refuseEverything) return Optional.empty();
			if (!OWNER.equals(ownerSession) || generation != GENERATION) return Optional.empty();
			if (!chunk.equals(CHUNK) && !chunk.equals(SECOND)) return Optional.empty();
			return Optional.of(lanes.computeIfAbsent(chunk, key ->
				new SubServerInputLane(key, OWNER, GENERATION, (edited, update) -> applied.add(update))));
		}
	}

	/** A child that owns whatever it is asked for, so a test can choose the lanes and their delivery order. */
	private static final class AnyOwned implements SubServerInputChannel.Lanes {
		private final Map<ChunkHashComparer.ChunkKey, SubServerInputLane> lanes = new HashMap<>();

		@Override
		public Optional<SubServerInputLane> laneFor(ChunkHashComparer.ChunkKey chunk, UUID ownerSession,
				long generation) {
			if (!owns(chunk, ownerSession, generation)) return Optional.empty();
			return Optional.of(lanes.computeIfAbsent(chunk,
				key -> new SubServerInputLane(key, OWNER, GENERATION, (edited, update) -> { })));
		}

		@Override
		public boolean owns(ChunkHashComparer.ChunkKey chunk, UUID ownerSession, long generation) {
			return OWNER.equals(ownerSession) && generation == GENERATION;
		}
	}

	private static InputPackets.Scope scope(ChunkHashComparer.ChunkKey chunk, UUID owner, long generation) {
		return new InputPackets.Scope(chunk.dimension(), chunk.position().x(), chunk.position().z(), owner,
			generation);
	}

	private static byte[] frame(ChunkHashComparer.ChunkKey chunk, long sequence, UUID cause, UUID owner,
			long generation) {
		FriendlyByteBuf action = new FriendlyByteBuf(Unpooled.buffer());
		InputPackets.BlockUpdate.CODEC.encode(action, UPDATE);
		byte[] bytes = new byte[action.readableBytes()];
		action.readBytes(bytes);
		action.release();
		return InputRelay.deliveryFrame(new InputPackets.Delivery(scope(chunk, owner, generation), sequence, cause,
			bytes));
	}

	@Test
	void aDeliveryForAnOwnedChunkReachesItsLane() {
		Owned owned = new Owned(false);
		var channel = new SubServerInputChannel(owned);

		assertEquals(Routed.ACCEPTED, channel.receive(frame(CHUNK, 1L, CAUSE, OWNER, GENERATION)));

		assertEquals(1, channel.laneCount());
		var frames = channel.tick(100L);
		assertEquals(1, frames.size());
		assertEquals(List.of(UPDATE), owned.applied);
		var watermark = InputRelay.watermark(frames.get(0));
		assertEquals(1L, watermark.lastAppliedSequence());
		assertEquals(scope(CHUNK, OWNER, GENERATION), watermark.scope());
	}

	@Test
	void takingTheWindowAlsoStopsHoldingTheLane() {
		Owned owned = new Owned(false);
		var channel = new SubServerInputChannel(owned);
		assertEquals(Routed.ACCEPTED, channel.receive(frame(CHUNK, 1L, CAUSE, OWNER, GENERATION)));

		var taken = channel.takeSnapshot(CHUNK);

		assertTrue(taken.isPresent(), "the lane's own window comes back, not an empty one");
		assertEquals(1, taken.get().window().pendingInputs().size(), "with the action it was still holding");
		assertEquals(OWNER, taken.get().ownerSession(), "and the scope it has to be rebuilt at");
		assertEquals(GENERATION, taken.get().generation());
		assertEquals(0, channel.laneCount(), "and the lane is gone, so nothing applies behind the reply");
		assertTrue(channel.takeSnapshot(CHUNK).isEmpty(), "a second take finds nothing to take");
	}

	@Test
	void aFrozenChunkRefusesADeliveryInsteadOfStartingASecondHistory() {
		Owned owned = new Owned(false);
		var channel = new SubServerInputChannel(owned);
		assertEquals(Routed.ACCEPTED, channel.receive(frame(CHUNK, 1L, CAUSE, OWNER, GENERATION)));
		var taken = channel.takeSnapshot(CHUNK).orElseThrow();

		// The lane is out of the map from the capture until the attempt is answered, so a delivery in that window has
		// to be refused: a lane built now would start at sequence zero, behind the gap, and the frozen window would
		// have nowhere to go back to.
		assertEquals(Routed.FROZEN, channel.receive(frame(CHUNK, 2L, NEXT_CAUSE, OWNER, GENERATION)),
			"a delivery for a frozen chunk waits for the reply");
		assertEquals(0, channel.laneCount(), "and no lane was built for it");
		assertTrue(channel.lane(CHUNK).isEmpty(), "so there is none to ask");

		var restored = SubServerInputLane.restore(CHUNK, OWNER, GENERATION, (edited, update) -> { },
			taken.window());
		assertTrue(channel.restore(CHUNK, restored), "the frozen mark is what the restore replaces");
		assertEquals(1, channel.laneCount(), "and the lane is back with the window it held");
		assertEquals(Routed.ACCEPTED, channel.receive(frame(CHUNK, 2L, NEXT_CAUSE, OWNER, GENERATION)),
			"so the next delivery goes on from where the window left off");
	}

	@Test
	void aFrozenChunkStillAnswersTheFloorItHad() {
		Owned owned = new Owned(false);
		var channel = new SubServerInputChannel(owned);
		channel.receive(frame(CHUNK, 1L, CAUSE, OWNER, GENERATION));
		channel.tick(100L);
		assertEquals(1L, channel.appliedFloor(DIMENSION, CHUNK.position()));

		channel.takeSnapshot(CHUNK).orElseThrow();

		// The driver asks every tail, and "no answer" means a regression there: a chunk that stopped answering would be
		// dropped as lost, which stops the whole dimension's cycle and leaves a stop reply without its frontier.
		assertEquals(1L, channel.appliedFloor(DIMENSION, CHUNK.position()),
			"a frozen chunk answers the floor it had when the stop took its lane");
		assertEquals(0L, channel.appliedFloor(DIMENSION, SECOND.position()), "and a chunk with no lane still answers zero");
	}

	@Test
	void aRestoreNeverReplacesALiveLane() {
		Owned owned = new Owned(false);
		var channel = new SubServerInputChannel(owned);
		channel.receive(frame(CHUNK, 1L, CAUSE, OWNER, GENERATION));
		var other = SubServerInputLane.restore(CHUNK, OWNER, GENERATION, (edited, update) -> { },
			channel.lane(CHUNK).orElseThrow().snapshot());

		assertFalse(channel.restore(CHUNK, other), "a live lane is never hidden by a restore");
		assertEquals(1, channel.laneCount());
	}

	@Test
	void forgettingAFrozenChunkLeavesNothingBehind() {
		Owned owned = new Owned(false);
		var channel = new SubServerInputChannel(owned);
		channel.receive(frame(CHUNK, 1L, CAUSE, OWNER, GENERATION));
		channel.takeSnapshot(CHUNK).orElseThrow();

		// A sent reply hands the chunk over: the mark goes too, or the chunk would refuse deliveries for an attempt
		// that is already over.
		channel.forget(CHUNK);

		assertEquals(0, channel.laneCount());
		assertEquals(Routed.RETIRED, channel.receive(frame(CHUNK, 2L, CAUSE, OWNER, GENERATION)),
			"the chunk is answered by the lane it had, which retired with the take");
	}

	@Test
	void aDeliveryForAChunkThisChildDoesNotOwnIsRefusedWithoutALane() {
		Owned owned = new Owned(false);
		var channel = new SubServerInputChannel(owned);

		assertEquals(Routed.UNOWNED, channel.receive(frame(UNOWNED, 1L, CAUSE, OWNER, GENERATION)));

		assertEquals(0, channel.laneCount());
		assertTrue(channel.tick(100L).isEmpty());
		assertTrue(owned.applied.isEmpty());
	}

	@Test
	void aDeliveryForAnotherSessionOrGenerationIsRefused() {
		Owned owned = new Owned(false);
		var channel = new SubServerInputChannel(owned);

		assertEquals(Routed.UNOWNED, channel.receive(frame(CHUNK, 1L, CAUSE, OTHER_OWNER, GENERATION)));
		assertEquals(Routed.UNOWNED, channel.receive(frame(CHUNK, 1L, CAUSE, OWNER, GENERATION + 1)));
		assertEquals(0, channel.laneCount());
	}

	@Test
	void aFrameThatIsNotADeliveryNeverReachesALane() {
		Owned owned = new Owned(false);
		var channel = new SubServerInputChannel(owned);
		byte[] otherKind = frame(CHUNK, 1L, CAUSE, OWNER, GENERATION);
		otherKind[0] = 0x40;

		assertEquals(Routed.NOT_A_DELIVERY, channel.receive(otherKind));
		assertEquals(Routed.NOT_A_DELIVERY, channel.receive(null));
		assertEquals(0, channel.laneCount());
	}

	@Test
	void aDamagedDeliveryFrameIsMalformed() {
		Owned owned = new Owned(false);
		var channel = new SubServerInputChannel(owned);
		byte[] frame = frame(CHUNK, 1L, CAUSE, OWNER, GENERATION);
		byte[] damaged = new byte[frame.length + 1];
		System.arraycopy(frame, 0, damaged, 0, frame.length);

		assertEquals(Routed.MALFORMED, channel.receive(damaged));
	}

	@Test
	void anExactRetryIsADuplicateAndIsAppliedOnce() {
		Owned owned = new Owned(false);
		var channel = new SubServerInputChannel(owned);

		assertEquals(Routed.ACCEPTED, channel.receive(frame(CHUNK, 1L, CAUSE, OWNER, GENERATION)));
		assertEquals(Routed.DUPLICATE, channel.receive(frame(CHUNK, 1L, CAUSE, OWNER, GENERATION)));
		channel.tick(100L);

		assertEquals(List.of(UPDATE), owned.applied);
	}

	@Test
	void aChunkWhoseLaneAlreadyExistsIsAnsweredByThatLane() {
		Owned owned = new Owned(false);
		var channel = new SubServerInputChannel(owned);
		assertEquals(Routed.ACCEPTED, channel.receive(frame(CHUNK, 1L, CAUSE, OWNER, GENERATION)));

		assertEquals(Routed.WRONG_SCOPE,
			channel.receive(frame(CHUNK, 2L, new UUID(0L, 83L), OTHER_OWNER, GENERATION)));

		assertEquals(1, channel.laneCount());
		channel.tick(100L);
		assertEquals(List.of(UPDATE), owned.applied);
	}

	@Test
	void aLaneWhoseUnitLeftIsRefusedAndDropped() {
		Owned owned = new Owned(false);
		var channel = new SubServerInputChannel(owned);
		assertEquals(Routed.ACCEPTED, channel.receive(frame(CHUNK, 1L, CAUSE, OWNER, GENERATION)));

		owned.disown(CHUNK);

		assertEquals(Routed.UNOWNED, channel.receive(frame(CHUNK, 2L, new UUID(0L, 84L), OWNER, GENERATION)),
			"a lane left behind by a unit that left does not apply into a chunk another owner writes");
		assertEquals(0, channel.laneCount(), "and it is gone rather than held for the next delivery");
	}

	@Test
	void aChunkWithNoLaneIsRefusedEvenWhenTheChildOwnsOthers() {
		Owned owned = new Owned(true);
		var channel = new SubServerInputChannel(owned);

		assertEquals(Routed.UNOWNED, channel.receive(frame(CHUNK, 1L, CAUSE, OWNER, GENERATION)));
		assertEquals(0, channel.laneCount());
	}

	@Test
	void eachChunkGetsItsOwnWatermarkInAStableOrder() {
		Owned owned = new Owned(false);
		var channel = new SubServerInputChannel(owned);
		channel.receive(frame(SECOND, 1L, CAUSE, OWNER, GENERATION));
		channel.receive(frame(CHUNK, 1L, new UUID(0L, 82L), OWNER, GENERATION));

		var frames = channel.tick(100L);

		assertEquals(2, frames.size());
		assertEquals(scope(CHUNK, OWNER, GENERATION), InputRelay.watermark(frames.get(0)).scope());
		assertEquals(scope(SECOND, OWNER, GENERATION), InputRelay.watermark(frames.get(1)).scope());
		assertEquals(2, channel.laneCount());
	}

	@Test
	void aTickThatAppliedNothingSendsNothing() {
		Owned owned = new Owned(false);
		var channel = new SubServerInputChannel(owned);

		assertTrue(channel.tick(100L).isEmpty());
		channel.receive(frame(CHUNK, 2L, CAUSE, OWNER, GENERATION));
		assertTrue(channel.tick(100L).isEmpty());
		assertTrue(owned.applied.isEmpty());
	}

	/**
	 * A child whose lane source builds a lane per scope, the way {@code OwnedChunkLanes} does: a chunk that comes back
	 * at a later generation is a different lane, not the retired one.
	 */
	private static final class Reacquired implements SubServerInputChannel.Lanes {
		private final List<InputPackets.BlockUpdate> applied = new ArrayList<>();

		@Override
		public Optional<SubServerInputLane> laneFor(ChunkHashComparer.ChunkKey chunk, UUID ownerSession,
				long generation) {
			return owns(chunk, ownerSession, generation)
				? Optional.of(new SubServerInputLane(chunk, ownerSession, generation,
					(edited, update) -> applied.add(update)))
				: Optional.empty();
		}

		@Override
		public boolean owns(ChunkHashComparer.ChunkKey chunk, UUID ownerSession, long generation) {
			return chunk.equals(CHUNK) && (generation == GENERATION || generation == GENERATION + 1);
		}
	}

	@Test
	void aChunkThatComesBackAtALaterGenerationGetsAWorkingLane() {
		var reacquired = new Reacquired();
		var channel = new SubServerInputChannel(reacquired);
		assertEquals(Routed.ACCEPTED, channel.receive(frame(CHUNK, 1L, CAUSE, OWNER, GENERATION)));

		// The unit leaves: this is what SubServerAgent.releaseChunk does to the channel for each of its chunks.
		channel.forget(CHUNK);
		assertEquals(0, channel.laneCount());

		assertEquals(Routed.ACCEPTED,
			channel.receive(frame(CHUNK, 1L, NEXT_CAUSE, OTHER_OWNER, GENERATION + 1)),
			"a chunk that comes back at a later generation is given a fresh lane, not refused as the wrong scope");
		assertEquals(1, channel.laneCount());
		channel.tick(100L);
		assertEquals(List.of(UPDATE), reacquired.applied, "and that lane applies its inputs");
	}

	@Test
	void aForgottenChunkTakesNothingMoreAndStaysRetired() {
		Owned owned = new Owned(false);
		var channel = new SubServerInputChannel(owned);
		channel.receive(frame(CHUNK, 1L, CAUSE, OWNER, GENERATION));

		channel.forget(CHUNK);

		assertEquals(0, channel.laneCount());
		assertEquals(Routed.RETIRED, channel.receive(frame(CHUNK, 2L, CAUSE, OWNER, GENERATION)));
		assertThrows(NullPointerException.class, () -> channel.forget(null));
	}

	@Test
	void refusesToWorkWithoutALaneSource() {
		assertThrows(NullPointerException.class, () -> new SubServerInputChannel(null));
	}

	@Test
	void aWatermarkFrameCarriesTheScopeAndFloor() {
		Owned owned = new Owned(false);
		var channel = new SubServerInputChannel(owned);
		channel.receive(frame(CHUNK, 1L, CAUSE, OWNER, GENERATION));

		byte[] watermark = channel.tick(42L).get(0);

		assertTrue(InputRelay.isWatermarkFrame(watermark));
		assertFalse(InputRelay.isDeliveryFrame(watermark));
		assertArrayEquals(new byte[]{InputRelay.WATERMARK}, new byte[]{watermark[0]});
	}

	@Test
	void theWatermarkOfAChunkIsWhatItsCycleCarries() {
		Owned owned = new Owned(false);
		var channel = new SubServerInputChannel(owned);
		channel.receive(frame(CHUNK, 1L, CAUSE, OWNER, GENERATION));

		assertEquals(0L, channel.appliedFloor(DIMENSION, CHUNK.position()),
			"a lane that applied nothing reports sequence zero");
		channel.tick(100L);
		assertEquals(1L, channel.appliedFloor(DIMENSION, CHUNK.position()));
		assertEquals(0L, channel.appliedFloor(DIMENSION, SECOND.position()),
			"a chunk with no lane answers zero, not nothing: the driver reads no answer as a regression");
		assertEquals(0L, channel.appliedFloor(null, CHUNK.position()));
		assertEquals(0L, channel.appliedFloor(DIMENSION, null));
		assertEquals(0L, channel.appliedFloor(Identifier.fromNamespaceAndPath("minecraft", "the_nether"),
			CHUNK.position()));
	}

	@Test
	void theFramesComeBackOrderedByDimensionAndThenX() {
		// Delivered in the order that is not the sorted order, so only the sort can put the frames right.
		var channel = new SubServerInputChannel(new AnyOwned());
		var nether = new ChunkHashComparer.ChunkKey(Identifier.fromNamespaceAndPath("minecraft", "the_nether"),
			new ChunkPos(1, 1));
		var lateX = new ChunkHashComparer.ChunkKey(DIMENSION, new ChunkPos(9, 1));
		var earlyX = new ChunkHashComparer.ChunkKey(DIMENSION, new ChunkPos(3, 9));
		channel.receive(frame(nether, 1L, CAUSE, OWNER, GENERATION));
		channel.receive(frame(lateX, 1L, CAUSE, OWNER, GENERATION));
		channel.receive(frame(earlyX, 1L, CAUSE, OWNER, GENERATION));

		var frames = channel.tick(100L);

		assertEquals(3, frames.size());
		assertEquals(scope(earlyX, OWNER, GENERATION), InputRelay.watermark(frames.get(0)).scope(),
			"the overworld comes before the nether, and the smaller x comes first inside a dimension");
		assertEquals(scope(lateX, OWNER, GENERATION), InputRelay.watermark(frames.get(1)).scope());
		assertEquals(scope(nether, OWNER, GENERATION), InputRelay.watermark(frames.get(2)).scope());
	}
}
