package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.handover.HashRelay;
import gladiatorsarius.coworld.logcapture.CapturedLog;
import gladiatorsarius.coworld.server.log.CoWorldLog;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChildChunkHashesTest {
	private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");

	@Test
	void everyDeadlineForAChunkFallsInsideTheClientsWaitForTheAnswer() {
		// The child answers only when every chunk it was asked about is answered or given up, so a deadline past the
		// client's wait is a question that can never be answered in time - run 53075665086 answered five chunks, left
		// the client waiting 300 ticks, and the client went without an answer 16 times out of 19.
		long clientWaitNanos = RejoinPackets.ANSWER_WAIT_TICKS * 50_000_000L;
		assertTrue(ChildChunkHashes.HOLD_TIMEOUT_NANOS < clientWaitNanos,
			"a held chunk may not outlast the client's wait: hold=" + ChildChunkHashes.HOLD_TIMEOUT_NANOS
				+ "ns wait=" + clientWaitNanos + "ns");
		assertTrue(ChildChunkHashes.UNPROBED_TIMEOUT_NANOS < clientWaitNanos,
			"an unprobed chunk may not outlast the client's wait: unprobed="
				+ ChildChunkHashes.UNPROBED_TIMEOUT_NANOS + "ns wait=" + clientWaitNanos + "ns");
	}

	@Test
	void anAnswerStillWaitingAtTheDeadlineIsSentWithWhatItProved() {
		// The client waits its own window and then hands back, so an answer that is still waiting when that window closes
		// is no answer at all: the client declares nothing and the real server sends every chunk again, after the stall
		// (run 53147338590: eight handbacks at answered=false waited=300 while the child held questions it could not
		// resolve). The deadline sends what was proven and drops the rest, which is what an absent chunk gets.
		var clock = new java.util.concurrent.atomic.AtomicLong();
		var proven = new ChunkPos(0, 0);
		var unresolved = new ChunkPos(5, 5);
		onDisk.put(proven, ChildChunkHashes.Presence.PRESENT);
		producible.put(proven, new byte[32]);
		unprobed.add(unresolved);
		hashes.accept(new HashRelay.Request(OVERWORLD, List.of(new HashRelay.Ask(0, 0), new HashRelay.Ask(5, 5))), 1,
			clock::get);

		hashes.tick(1, replies::add, Long.MAX_VALUE, clock::get);

		assertEquals(List.of(), replies, "the answer went before the deadline, so it could still have been complete");

		clock.set(ChildChunkHashes.ANSWER_DEADLINE_NANOS);
		hashes.tick(2, replies::add, Long.MAX_VALUE, clock::get);

		assertEquals(1, replies.size(), "the answer never went: the client would wait out its whole window");
		assertEquals(1, replies.getFirst().chunks().size(), "the answer left out the chunk the child had proven");
	}

	private final Map<ChunkPos, ChildChunkHashes.Presence> onDisk = new HashMap<>();
	/** Chunks whose probe has not come back yet: the answer the region scan gives on the tick it is asked. */
	private final Set<ChunkPos> unprobed = new HashSet<>();
	private final Map<ChunkPos, byte[]> producible = new HashMap<>();
	private final Set<ChunkPos> released = new HashSet<>();
	private final List<HashRelay.Reply> replies = new ArrayList<>();
	private final ChildChunkHashes hashes = new ChildChunkHashes(new ChildChunkHashes.Source() {
		@Override
		public ChildChunkHashes.Presence exists(Identifier dimension, ChunkPos position) {
			if (unprobed.contains(position)) return ChildChunkHashes.Presence.UNKNOWN;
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

	/**
	 * One reply answers the dimension and carries at most {@link HashRelay#MAX_CHUNKS} chunks, but a wide area asks
	 * about a dimension in several messages and every one of them lands in the same answer. The answer therefore has
	 * to close at the bound rather than grow past it: built past it, HashRelay.Reply's own constructor threw "invalid
	 * hash reply count" on the child's tick thread and took the child down (run 53290823575), and the client's way-out
	 * answer never came.
	 */
	@Test
	void anAnswerAskedForInSeveralMessagesClosesAtTheReplyBoundInsteadOfThrowing() {
		final int ASKED = HashRelay.MAX_CHUNKS + 5;
		var first = new ArrayList<HashRelay.Ask>();
		for (int i = 0; i < HashRelay.MAX_CHUNKS; i++) {
			var position = new ChunkPos(i, 0);
			onDisk.put(position, ChildChunkHashes.Presence.PRESENT);
			producible.put(position, new byte[32]);
			first.add(new HashRelay.Ask(i, 0));
		}
		var second = new ArrayList<HashRelay.Ask>();
		for (int i = 0; i < 5; i++) {
			var position = new ChunkPos(i, 1);
			onDisk.put(position, ChildChunkHashes.Presence.PRESENT);
			producible.put(position, new byte[32]);
			second.add(new HashRelay.Ask(i, 1));
		}
		hashes.accept(new HashRelay.Request(OVERWORLD, first), 1, () -> 0L);
		hashes.accept(new HashRelay.Request(OVERWORLD, second), 1, () -> 0L);

		CoWorldLog.configure("debug");
		try (var capture = CapturedLog.attach("CoWorldServer")) {
			for (int tick = 0; tick < 400 && replies.isEmpty(); tick++) {
				hashes.tick(tick, replies::add, Long.MAX_VALUE, () -> 0L);
			}

			assertEquals(1, replies.size(), "the answer closes once at the bound instead of throwing: " + replies);
			assertEquals(HashRelay.MAX_CHUNKS, replies.getFirst().chunks().size(),
				"the reply carries the bound and no more; the chunks left out are the real server's to send");
			assertEquals(0, hashes.held(), "nothing stays held for chunks the reply left out");

			// The count on the line is what tells an operator how much the bound cost, so it has to be the chunks the
			// reply leaves out. Counted from everything still waiting and unprobed, it included the chunk that reached
			// the bound - which the reply does carry - and overstated the loss by one to two chunks.
			var closed = capture.lines().stream()
				.filter(line -> line.message().contains("reason=full"))
				.findFirst()
				.orElseThrow(() -> new AssertionError("the close at the bound was not logged: " + capture.lines()));
			int dropped = Integer.parseInt(closed.message().replaceAll(".*dropped=(\\d+).*", "$1"));
			assertEquals(ASKED - HashRelay.MAX_CHUNKS, dropped,
				"the line counts the chunks the reply leaves out, not the one that reached the bound: "
					+ closed.message());
		} finally {
			CoWorldLog.configure("normal");
		}
	}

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
	void aChunkThatCannotBeCapturedDoesNotStarveTheOnesBehindIt() {
		// The per-tail allowance is LOADS_PER_TICK. Two chunks that cannot be captured sit in front of one that can, so
		// a queue that kept them at the head would spend the whole allowance on them every tail and never reach the
		// third - run 53084050739 answered six chunks of about fifty and released none.
		var stuckOne = new ChunkPos(1, 1);
		var stuckTwo = new ChunkPos(2, 2);
		var good = new ChunkPos(3, 3);
		for (var position : List.of(stuckOne, stuckTwo, good)) onDisk.put(position, ChildChunkHashes.Presence.PRESENT);
		producible.put(good, digest(1));
		hashes.accept(request(stuckOne, stuckTwo, good), 0);

		assertEquals(0, hashes.tick(1, replies::add), "the allowance went on the two that cannot be captured");
		assertEquals(1, hashes.tick(2, replies::add), "the next tail reaches the one behind them");
		assertEquals(0, replies.size(), "the answer still waits for the two that are held");

		// The held two expire on the wall clock, and only then does the answer go out - with the chunk that was captured.
		long base = System.nanoTime();
		long[] offset = {0};
		hashes.tick(3, replies::add, Long.MAX_VALUE, () -> base + offset[0]);
		offset[0] = ChildChunkHashes.HOLD_TIMEOUT_NANOS + 1;
		hashes.tick(4, replies::add, Long.MAX_VALUE, () -> base + offset[0]);

		assertEquals(1, replies.size(), "the answer went out once the ones that cannot be captured expired");
		assertEquals(1, replies.getFirst().chunks().size(),
			"the chunk behind the two that cannot be captured is answered");
		assertEquals(good.x(), replies.getFirst().chunks().getFirst().x());
	}

	@Test
	void aHoldThatNeverProducesIsReleasedAtTheTimeout() {
		var position = new ChunkPos(5, 6);
		onDisk.put(position, ChildChunkHashes.Presence.PRESENT);
		hashes.accept(request(position), 0);
		// The hold is stamped on the wall clock, so the test moves that clock past the timeout rather than the tick.
		long base = System.nanoTime();
		long[] offset = {0};

		assertEquals(0, hashes.tick(1, replies::add, Long.MAX_VALUE, () -> base + offset[0]));
		offset[0] = ChildChunkHashes.HOLD_TIMEOUT_NANOS + 1;
		assertEquals(0, hashes.tick(2, replies::add, Long.MAX_VALUE, () -> base + offset[0]));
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
		assertEquals(positions.size(), hashes.held(),
			"every chunk this answer owes is held: the proven ones until the reply, the rest until they are captured");
		assertTrue(released.isEmpty(), "a proven chunk was released before its digest was sent");
		assertTrue(replies.isEmpty(), "one reply only once the whole question is answered");

		hashes.tick(2, replies::add);
		assertEquals(1, replies.size());
		assertEquals(positions.size(), replies.getFirst().chunks().size());
		assertEquals(new HashSet<>(positions), released, "the proven chunks are released with the reply, not before it");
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
		long base = System.nanoTime();

		assertEquals(0, hashes.tick(1, replies::add, Long.MAX_VALUE,
			() -> base + ChildChunkHashes.UNPROBED_TIMEOUT_NANOS + 1));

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
	void aBurstOfQuestionsIsNotRefusedWhileNoProbeHasAnswered() {
		// Run 53128503563: a client asked about its whole view area in five messages of sixty-four chunks, every chunk
		// came back UNKNOWN because the region scans had not answered yet, and those unresolved entries were charged
		// against the loaded budget - so the last message's chunks were refused as `held` (33 of them, one contiguous
		// strip: 3,-8..3,7 and 4,-9..4,7) and the answer carried nothing at all. An unprobed chunk is not held: it has no
		// ticket and no capture, and it must not spend the budget of the chunks that do.
		int messages = 5;
		int perMessage = 64;
		int taken = 0;
		int waiting = 0;
		for (int message = 0; message < messages; message++) {
			var asks = new ArrayList<HashRelay.Ask>(perMessage);
			for (int index = 0; index < perMessage; index++) {
				var position = new ChunkPos(message * perMessage + index, 7);
				unprobed.add(position);
				asks.add(new HashRelay.Ask(position.x(), position.z()));
			}
			taken += hashes.accept(new HashRelay.Request(OVERWORLD, asks), 0);
			waiting += hashes.lastCounts().unknown();
		}

		// Every chunk of every message is waiting on its probe: none was refused for a budget it does not occupy. The
		// count that would have dropped to zero for the last message under the old charge is the one this pins.
		assertEquals(messages * perMessage, waiting, "every chunk of the burst is waiting on its probe, none refused");
		assertEquals(0, hashes.held(), "nothing is loaded before its probe answers");
		assertEquals(0, taken, "and the return value counts the chunks that resolved, of which there are none while no "
			+ "probe has answered");
	}

	@Test
	void aQuestionThatResolvedIsTakenOnTheNextAsk() {
		var position = new ChunkPos(4, 4);
		unprobed.add(position);
		producible.put(position, digest(9));

		assertEquals(0, hashes.accept(request(position), 0), "the first question cannot be answered yet");
		assertEquals(1, hashes.lastCounts().unknown());

		// The probe comes back between questions: the next question takes the chunk rather than leaving it for a tail.
		unprobed.remove(position);
		onDisk.put(position, ChildChunkHashes.Presence.PRESENT);

		assertEquals(1, hashes.accept(request(position), 1), "a question that resolved is taken on the ask that sees it");
		assertEquals(0, hashes.lastCounts().unknown(), "and is no longer counted as unprobed");
		assertEquals(1, hashes.held());
		assertEquals(1, hashes.tick(2, replies::add), "and it is answered on the next tail");
	}

	@Test
	void aChunkThatResolvesWhileTheLoadedSetIsFullStaysUnprobed() {
		// The loaded set is what costs the child tickets and captures, so resolving a question must not push it past its
		// bound. The chunk has to be in the unprobed set first - with the set full, `accept` refuses it as `held` before
		// anything is probed - so the question is asked while there is room, the room is then spent, and the same
		// question is asked again with its probe answered.
		long base = System.nanoTime();
		long[] offset = {0};
		var extra = new ChunkPos(1_000, 9);
		unprobed.add(extra);
		assertEquals(0, hashes.accept(request(extra), 0), "the question enters the unprobed set while there is room");
		assertEquals(1, hashes.lastCounts().unknown());

		// The room is spent: MAX_HELD chunks that are on disk are loaded and held.
		var asks = new ArrayList<HashRelay.Ask>(ChildChunkHashes.MAX_HELD);
		for (int index = 0; index < ChildChunkHashes.MAX_HELD; index++) {
			var position = new ChunkPos(index, 9);
			onDisk.put(position, ChildChunkHashes.Presence.PRESENT);
			asks.add(new HashRelay.Ask(position.x(), position.z()));
		}
		for (int from = 0; from < asks.size(); from += 64) {
			hashes.accept(new HashRelay.Request(OVERWORLD,
				asks.subList(from, Math.min(from + 64, asks.size()))), 0);
		}
		assertEquals(ChildChunkHashes.MAX_HELD, hashes.held(), "the loaded set is at its bound");

		// The probe answers now, and the set is full: the chunk waits rather than being promoted past the bound.
		unprobed.remove(extra);
		onDisk.put(extra, ChildChunkHashes.Presence.PRESENT);
		assertEquals(0, hashes.accept(request(extra), 1), "it is not taken while the set is full");
		assertEquals(1, hashes.lastCounts().unknown(), "it is still waiting on its probe, not refused as held");
		assertEquals(ChildChunkHashes.MAX_HELD, hashes.held(), "and the loaded set stays at its bound");

		// Its own deadline ends it, which is what keeps a gated chunk from waiting for ever.
		offset[0] = ChildChunkHashes.UNPROBED_TIMEOUT_NANOS + 1;
		hashes.tick(2, replies::add, Long.MAX_VALUE, () -> base + offset[0]);

		assertEquals(ChildChunkHashes.MAX_HELD, hashes.held(), "the give-up released nothing it had loaded");
		assertTrue(replies.isEmpty(), "the answer still waits for the loaded chunks it was asked about");
		assertEquals(0, hashes.accept(request(extra), 3), "and the given-up chunk is asked about again from scratch");
		assertEquals(1, hashes.lastCounts().unknown(), "which puts it back in the unprobed set rather than dropping it");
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
