package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.handover.HashRelay;
import gladiatorsarius.coworld.common.protocol.RejoinPackets;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChildChunkHashesTest {
	private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");

	private final Map<ChunkPos, ChildChunkHashes.Presence> onDisk = new HashMap<>();
	private final Map<ChunkPos, byte[]> producible = new HashMap<>();
	private final Set<ChunkPos> released = new HashSet<>();
	private final List<HashRelay.Reply> replies = new ArrayList<>();
	private final ChildChunkHashes hashes = new ChildChunkHashes(new ChildChunkHashes.Source() {
		@Override
		public ChildChunkHashes.Presence exists(Identifier dimension, ChunkPos position) {
			return onDisk.getOrDefault(position, ChildChunkHashes.Presence.ABSENT);
		}

		@Override
		public Optional<byte[]> digest(Identifier dimension, ChunkPos position) {
			return Optional.ofNullable(producible.get(position));
		}

		@Override
		public void release(Identifier dimension, ChunkPos position) {
			released.add(position);
		}
	});

	@Test
	void aChunkThatIsNotOnDiskIsNeverAskedForAndNeverAnswered() {
		producible.put(new ChunkPos(0, 0), digest(1));

		assertEquals(0, hashes.accept(request(new ChunkPos(0, 0)), 0));
		assertEquals(0, hashes.held());
	}

	@Test
	void aChunkOnDiskIsAnsweredWithItsDigestAndReleased() {
		var position = new ChunkPos(1, 2);
		onDisk.put(position, ChildChunkHashes.Presence.PRESENT);
		producible.put(position, digest(1));
		hashes.accept(request(position), 0);

		assertEquals(1, hashes.tick(1, replies::add));

		assertEquals(1, replies.size());
		assertEquals(1, replies.getFirst().chunks().size());
		assertEquals(1, replies.getFirst().chunks().getFirst().x());
		assertEquals(2, replies.getFirst().chunks().getFirst().z());
		assertTrue(released.contains(position));
		assertEquals(0, hashes.held());
	}

	@Test
	void aChunkThatCannotBeCapturedYetKeepsItsHoldAndIsTriedAgain() {
		var position = new ChunkPos(3, 4);
		onDisk.put(position, ChildChunkHashes.Presence.PRESENT);
		hashes.accept(request(position), 0);

		assertEquals(0, hashes.tick(1, replies::add));
		assertEquals(1, hashes.held());
		assertTrue(replies.isEmpty(), "nothing is answered while a chunk is still being produced");

		producible.put(position, digest(2));
		assertEquals(1, hashes.tick(2, replies::add));
		assertEquals(1, replies.getFirst().chunks().size());
	}

	@Test
	void aHoldThatNeverProducesIsReleasedAtTheTimeout() {
		var position = new ChunkPos(5, 6);
		onDisk.put(position, ChildChunkHashes.Presence.PRESENT);
		hashes.accept(request(position), 0);

		assertEquals(0, hashes.tick(ChildChunkHashes.HOLD_TIMEOUT_TICKS, replies::add));
		assertEquals(0, hashes.held());
		assertTrue(released.contains(position));
		assertEquals(1, replies.size(), "the answer goes out without the chunk that never arrived");
		assertEquals(0, replies.getFirst().chunks().size());
	}

	@Test
	void onlyAFewChunksAreStartedInOneTick() {
		var positions = new ArrayList<ChunkPos>();
		for (int index = 0; index < ChildChunkHashes.LOADS_PER_TICK * 2; index++) {
			positions.add(new ChunkPos(index, 0));
			onDisk.put(new ChunkPos(index, 0), ChildChunkHashes.Presence.PRESENT);
			producible.put(new ChunkPos(index, 0), digest(index));
		}
		hashes.accept(request(positions.toArray(new ChunkPos[0])), 0);

		assertEquals(ChildChunkHashes.LOADS_PER_TICK, hashes.tick(1, replies::add));
		assertEquals(ChildChunkHashes.LOADS_PER_TICK, hashes.held());
		assertTrue(replies.isEmpty(), "one reply only once the whole question is answered");

		hashes.tick(2, replies::add);
		assertEquals(1, replies.size());
		assertEquals(positions.size(), replies.getFirst().chunks().size());
	}

	@Test
	void theHeldChunksAreCappedWhateverTheClientAsksFor() {
		var positions = new ArrayList<ChunkPos>();
		for (int index = 0; index < ChildChunkHashes.MAX_HELD + 8; index++) {
			positions.add(new ChunkPos(index, 1));
			onDisk.put(new ChunkPos(index, 1), ChildChunkHashes.Presence.PRESENT);
		}
		var many = new ArrayList<HashRelay.Ask>();
		for (var position : positions) many.add(new HashRelay.Ask(position.x(), position.z()));
		// The payload allows 64 per message, so a client reaches the cap with several messages.
		int accepted = 0;
		for (int start = 0; start < many.size(); start += HashRelay.MAX_CHUNKS) {
			var slice = many.subList(start, Math.min(many.size(), start + HashRelay.MAX_CHUNKS));
			accepted += hashes.accept(new HashRelay.Request(OVERWORLD, List.copyOf(slice)), 0);
		}

		assertEquals(ChildChunkHashes.MAX_HELD, accepted);
		assertEquals(ChildChunkHashes.MAX_HELD, hashes.held());
	}

	@Test
	void aTickStopsCapturingWhenItsTimeIsSpent() {
		var positions = new ArrayList<ChunkPos>();
		for (int index = 0; index < ChildChunkHashes.LOADS_PER_TICK + 2; index++) {
			positions.add(new ChunkPos(index, 2));
			onDisk.put(new ChunkPos(index, 2), ChildChunkHashes.Presence.PRESENT);
			producible.put(new ChunkPos(index, 2), digest(index));
		}
		assertEquals(positions.size(), hashes.accept(request(positions.toArray(new ChunkPos[0])), 0),
			"every chunk asked for was taken");
		// No time left in this tick at all: nothing is captured, and nothing is answered or given up either.
		long[] now = {0};

		assertEquals(0, hashes.tick(1, replies::add, 0, () -> now[0]), "the budget stopped every capture");
		assertTrue(replies.isEmpty(), "nothing is answered while chunks are still waiting");
		assertTrue(hashes.held() > 0, "the chunks keep their holds for a later tick");

		// Later ticks with room to spend answer them, so a spent budget delays the answer rather than losing it.
		for (int tick = 2; tick < 10 && replies.isEmpty(); tick++) {
			hashes.tick(tick, replies::add, Long.MAX_VALUE, () -> 0);
		}
		assertEquals(1, replies.size(), "the answer arrives once the budget allows the captures");
		assertEquals(positions.size(), replies.getFirst().chunks().size());
	}

	@Test
	void clearingReleasesEverythingHeld() {
		var position = new ChunkPos(7, 8);
		onDisk.put(position, ChildChunkHashes.Presence.PRESENT);
		hashes.accept(request(position), 0);

		hashes.clear();

		assertEquals(0, hashes.held());
		assertTrue(released.contains(position));
	}

	@Test
	void aChunkAlreadyHeldIsNotAskedForTwice() {
		var position = new ChunkPos(9, 9);
		onDisk.put(position, ChildChunkHashes.Presence.PRESENT);
		hashes.accept(request(position), 0);

		assertEquals(0, hashes.accept(request(position), 0));
		assertEquals(1, hashes.held());
	}

	@Test
	void aChunkWhoseAnswerIsNotInYetIsNotHeldAndIsAskedAgain() {
		var position = new ChunkPos(11, 12);
		onDisk.put(position, ChildChunkHashes.Presence.UNKNOWN);
		producible.put(position, digest(3));

		assertEquals(0, hashes.accept(request(position), 0));
		assertEquals(0, hashes.held(), "a chunk that is not known to exist is never loaded");
		assertEquals(0, hashes.tick(1, replies::add));
		assertTrue(replies.isEmpty(), "the question is not answered while a chunk is still unknown");

		onDisk.put(position, ChildChunkHashes.Presence.PRESENT);
		assertEquals(1, hashes.tick(2, replies::add));
		assertEquals(1, replies.size());
		assertEquals(1, replies.getFirst().chunks().size());
		assertEquals(11, replies.getFirst().chunks().getFirst().x());
	}

	@Test
	void aChunkWhoseAnswerNeverArrivesIsGivenUpAtTheTimeout() {
		var position = new ChunkPos(13, 14);
		onDisk.put(position, ChildChunkHashes.Presence.UNKNOWN);
		hashes.accept(request(position), 0);

		assertEquals(0, hashes.tick(ChildChunkHashes.HOLD_TIMEOUT_TICKS, replies::add));

		assertEquals(1, replies.size(), "the answer goes out without the chunk nobody could place");
		assertEquals(0, replies.getFirst().chunks().size());
		assertEquals(0, hashes.held());
	}

	@Test
	void anUnknownChunkThatTurnsOutToBeAbsentIsLeftOut() {
		var position = new ChunkPos(15, 16);
		onDisk.put(position, ChildChunkHashes.Presence.UNKNOWN);
		producible.put(position, digest(4));
		hashes.accept(request(position), 0);

		onDisk.put(position, ChildChunkHashes.Presence.ABSENT);
		assertEquals(0, hashes.tick(1, replies::add));

		assertEquals(1, replies.size());
		assertEquals(0, replies.getFirst().chunks().size());
		assertEquals(0, hashes.held());
		assertTrue(released.isEmpty(), "a chunk that was never loaded is never released");
	}

	/**
	 * A question the child's source never resolves is given up on by wall time, not only by tick count. The child's
	 * server restarts for the rejoin, so the tick count starts again at one while the question was asked at tick 5000:
	 * a bound measured in ticks alone never arrives, the answer is never sent, and the client declares nothing - which
	 * is run 52900845482, where four questions of sixty-four chunks stayed at `unknown=64` with no give-up line.
	 */
	@Test
	void aChunkTheSourceNeverResolvesIsGivenUpByWallTimeAfterTheTickCountRestarts() {
		var forgotten = new ArrayList<ChunkPos>();
		var unanswered = new ChildChunkHashes(new ChildChunkHashes.Source() {
			@Override
			public ChildChunkHashes.Presence exists(Identifier dimension, ChunkPos position) {
				return ChildChunkHashes.Presence.UNKNOWN;
			}

			@Override
			public Optional<byte[]> digest(Identifier dimension, ChunkPos position) {
				return Optional.empty();
			}

			@Override
			public void release(Identifier dimension, ChunkPos position) {
			}

			@Override
			public void forget(Identifier dimension, ChunkPos position) {
				forgotten.add(position);
			}
		});
		var answered = new ArrayList<HashRelay.Reply>();
		var position = new ChunkPos(3, -7);

		unanswered.accept(request(position), 5000);
		long later = System.nanoTime() + ChildChunkHashes.UNPROBED_TIMEOUT_NANOS;
		unanswered.tick(1, answered::add, Long.MAX_VALUE, () -> later);

		assertEquals(List.of(position), forgotten);
		assertEquals(1, answered.size());
	}

	/**
	 * A chunk this child installed is answered from the digest of what it installed, not from what the chunk looks
	 * like now.
	 *
	 * <p>The chunk keeps ticking after its install, so a capture taken later is not the state the snapshot named - a
	 * moved mob or a scheduled tick that ran is enough - and every declared chunk came back {@code REPLACEMENT} in run
	 * 52943036443. The world here holds nothing at all, which is the point: the answer does not come from it.
	 */
	@Test
	void aChunkWhoseInstalledStateIsKeptIsAnsweredWithoutReadingIt() {
		var position = new ChunkPos(21, 22);
		byte[] installed = digest(9);
		var answered = new ChildChunkHashes(new ChildChunkHashes.Source() {
			@Override
			public ChildChunkHashes.Presence exists(Identifier dimension, ChunkPos at) {
				return ChildChunkHashes.Presence.ABSENT;
			}

			@Override
			public Optional<byte[]> digest(Identifier dimension, ChunkPos at) {
				return Optional.empty();
			}

			@Override
			public void release(Identifier dimension, ChunkPos at) {
				throw new AssertionError("a chunk answered from its installed digest was loaded and released");
			}

			@Override
			public Optional<byte[]> installed(Identifier dimension, ChunkPos at) {
				return Optional.of(installed);
			}
		});
		var replies = new ArrayList<HashRelay.Reply>();

		assertEquals(1, answered.accept(request(position), 0), "the chunk was not taken for answering");
		assertEquals(0, answered.held(), "a chunk answered from its installed digest was held open");
		assertEquals(0, answered.tick(1, replies::add));
		assertEquals(1, replies.size(), "the answer never went out");
		assertEquals(1, replies.getFirst().chunks().size());
		assertArrayEquals(installed, replies.getFirst().chunks().getFirst().digest());
	}

	private static HashRelay.Request request(ChunkPos... positions) {
		var asks = new ArrayList<HashRelay.Ask>(positions.length);
		for (var position : positions) asks.add(new HashRelay.Ask(position.x(), position.z()));
		return new HashRelay.Request(OVERWORLD, asks);
	}

	private static byte[] digest(int seed) {
		byte[] digest = new byte[RejoinPackets.HASH_BYTES];
		for (int index = 0; index < digest.length; index++) digest[index] = (byte) (seed * 7 + index);
		return digest;
	}
	@Test
	void twoDimensionsInFlightFinishInTheSameTick() {
		// A child can be asked about two dimensions at once, and both can finish inside one tick. That is the case that
		// removes two entries from the map the tick is walking, which is where the concurrent modification came from.
		var other = Identifier.fromNamespaceAndPath("coworld", "other_dimension");
		var first = new ChunkPos(7, 8);
		var second = new ChunkPos(9, 10);
		onDisk.put(first, ChildChunkHashes.Presence.PRESENT);
		onDisk.put(second, ChildChunkHashes.Presence.PRESENT);
		producible.put(first, digest(3));
		producible.put(second, digest(4));
		hashes.accept(request(first), 0);
		hashes.accept(new HashRelay.Request(other,
			List.of(new HashRelay.Ask(second.x(), second.z()))), 0);

		assertEquals(2, hashes.tick(1, replies::add), "both dimensions were not captured in one tick");
		assertEquals(2, replies.size(), "one dimension finished and the other did not");
		assertEquals(0, hashes.held());
	}

}
