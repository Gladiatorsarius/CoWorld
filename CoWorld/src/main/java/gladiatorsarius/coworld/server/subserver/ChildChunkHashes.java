package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.handover.HashRelay;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.LongSupplier;

/**
 * The child's answer to a client's rejoin question: which of the chunks it was asked about can it still produce, and
 * with what digest.
 *
 * <p>{@code docs/rejoin.md} makes the client's declared hash the reason the real server may skip a send, so a child
 * may only answer for a chunk whose content it can reproduce exactly. That costs a load and a canonical capture per
 * asked chunk, and both are bounded here:
 *
 * <ul>
 * <li>at most {@link #MAX_HELD} chunks are loaded and in flight per dimension, and at most {@link #MAX_UNPROBED}
 *     are waiting on a probe, whatever the client asks for;</li>
 * <li>at most {@link #LOADS_PER_TICK} chunks are started per tick, so a rejoin cannot stall the child's own tick;</li>
 * <li>a chunk is only ever loaded when the source says it already exists, so a missing chunk is never generated -
 * it is simply left out of the answer and the real server sends it;</li>
 * <li>a chunk that is loaded but not captured within {@link #HOLD_TIMEOUT_TICKS} is released and left out, so a
 * chunk that cannot be captured costs a bounded hold rather than a permanent one.</li>
 * </ul>
 *
 * <p>A loaded chunk must not tick or simulate while it waits: its content is what is being hashed, and a chunk that
 * ticked would no longer match the server's. The source owns that hold and its release; this class decides when a
 * chunk is asked for, answered for, and given up.
 *
 * <p>Child thread only. It loads nothing itself and sends nothing itself beyond handing the reply to the caller.
 */
public final class ChildChunkHashes {
	/** The most chunks in flight per dimension, so one client cannot make a child hold an unbounded number of them. */
	public static final int MAX_HELD = 256;
	/**
	 * The most chunks one answer may be waiting on a probe for. A chunk nobody has answered for is not held: it is not
	 * loaded, it has no ticket, and it costs a map entry. Charging those against {@link #MAX_HELD} was the defect: a
	 * client that asked about a view area in one burst filled the loaded budget with chunks no probe had answered yet,
	 * and every chunk after that was refused as `held` - the child then answered nothing at all (run 53128503563:
	 * `asked=64 held=0 present=0 absent=0 unknown=64` four times, then 33 `reason=held`, and the answer carried no
	 * chunks). The two bounds are separate because the two things are separate: a loaded chunk costs a ticket and a
	 * capture, an unprobed one costs neither. Refusing a question because a cheap map entry is over a bound sized for
	 * expensive ones is the same defect one threshold up, so this bound is the size of the biggest view area a client
	 * can ask about rather than a fraction of the loaded one: {@link RejoinHashExchange#MAX_PENDING} is 4225 for the
	 * same reason and it is the same square - 65 by 65, the render distance 32 a server can be configured with.
	 */
	public static final int MAX_UNPROBED = 4225;
	/** The most chunks started in one tick: a load and a capture are not free, and the child has a tick to finish. */
	public static final int LOADS_PER_TICK = 2;
	/**
	 * How long a loaded chunk may wait for its capture before it is released and left out of the answer, in wall time.
	 *
	 * <p>Inside {@link RejoinPackets#ANSWER_WAIT_TICKS} (about fifteen seconds at twenty ticks), because the child sends
	 * its answer only when every chunk it was asked about is answered or given up: a hold that outlasts the client's wait
	 * is a chunk that keeps the whole answer from arriving. It also drains the hold, which is what keeps the loaded set
	 * from filling {@link #MAX_HELD} and refusing the asks the client is still waiting on.
	 *
	 * <p>Wall time and not ticks, for the reason the unprobed bound gives: the two clocks are not the same clock. The
	 * client's wait is its own ticks, and a child that is installing is not ticking at twenty a second - run 53079906792
	 * held its chunks past a 200-tick bound for the whole of a client's 300-tick wait and released none of them, because
	 * two hundred of its ticks were longer than three hundred of the client's.
	 */
	public static final long HOLD_TIMEOUT_NANOS = 8_000_000_000L;
	/**
	 * How long a chunk may stay unprobed before the answer gives up on it, in wall time rather than ticks.
	 *
	 * <p>The tick bound alone does not survive the child's own restart: a question the session before it asked is aged
	 * against a tick count that starts again at zero, so it never reaches the bound and the answer it belongs to is
	 * never sent. Run 52900845482 is that: four questions of sixty-four chunks stayed at `unknown=64` for the whole
	 * session with no give-up line, the client was never answered, and it declared nothing. Wall time is the same
	 * clock before and after a restart. It is also inside {@link RejoinPackets#ANSWER_WAIT_TICKS} for the reason the hold
	 * is: an answer cannot arrive while one of its chunks is still waiting to be probed.
	 */
	public static final long UNPROBED_TIMEOUT_NANOS = 8_000_000_000L;
	/**
	 * How much of one child tick a rejoin answer may spend capturing. A capture is a whole chunk written canonically,
	 * so two of them can cost more than the tick has; this is the ceiling the answer is held to, and it is a constant
	 * rather than a setting because a child that spends its tick here stops simulating its own chunks.
	 */
	public static final long CAPTURE_BUDGET_NANOS = 2_000_000L;
	/**
	 * How long one answer may stay open before it is sent with what it has, in wall time.
	 *
	 * <p>The client waits {@link RejoinPackets#ANSWER_WAIT_TICKS} of its own ticks (about fifteen seconds at twenty a
	 * second) and then hands back without an answer. The child sends nothing until every chunk it was asked about is
	 * answered or given up, so an answer that is still waiting when the client's window closes is not a slow answer, it
	 * is no answer at all: the client declares nothing and the real server sends every chunk again, after a fifteen
	 * second stall (run 53147338590: eight handbacks at `answered=false waited=300` while the child held questions it
	 * could not resolve). Sending at four fifths of that window makes silence impossible and costs only the chunks that
	 * had not been proven yet - an answer with three chunks is reuse the client can act on, and an empty one is the
	 * floor this never goes below.
	 */
	public static final long ANSWER_DEADLINE_NANOS = 12_000_000_000L;

	/** What the child knows about a chunk it was asked for. */
	public enum Presence {
		/** The chunk is in the child's own world, so it may be loaded and hashed. */
		PRESENT,
		/** The chunk is not in the child's own world: it is left out of the answer and never loaded. */
		ABSENT,
		/** The answer is not in yet. Nothing is loaded for it, and it is asked about again on a later tick. */
		UNKNOWN
	}

	/** Where a chunk's content comes from, and whether it exists at all. */
	public interface Source {
		/**
		 * Whether this chunk already exists in the child's own world. Only {@link Presence#PRESENT} may be loaded; a
		 * chunk that is not known yet is never loaded on the strength of a guess.
		 *
		 * <p>The answer is three-valued because reading the region file happens off the child's thread: a question
		 * that has not been answered yet is not the same as a chunk that is not there.
		 */
		Presence exists(Identifier dimension, ChunkPos position);

		/**
		 * Stop holding this chunk's question open. Called when an answer gives up on a chunk it never got an answer
		 * for: the chunk is left out of the answer, and a later question about it has to be able to ask again.
		 */
		default void forget(Identifier dimension, ChunkPos position) {
		}

		/**
		 * The canonical digest of this chunk's content, loading and holding it for this call if it has to. Empty when
		 * the chunk cannot be captured yet, in which case it stays held for a later tick.
		 */
		Optional<byte[]> digest(Identifier dimension, ChunkPos position);

		/** The hold on this chunk ends: it was captured, it failed, it timed out, or the session ended. */
		void release(Identifier dimension, ChunkPos position);
	}

	/** Where one reply goes. The caller owns the link and its failure handling. */
	public interface Sends {
		void send(HashRelay.Reply reply);
	}

	/** One asked-for chunk and when it was first held, by the clock rather than by a tick count. */
	private static final class Held {
		private final long sinceNanos;

		private Held(long sinceNanos) {
			this.sinceNanos = sinceNanos;
		}
	}

	/** One dimension's answer being built. */
	private static final class Answer {
		private final List<HashRelay.Held> chunks = new ArrayList<>();
		private final List<ChunkPos> waiting = new ArrayList<>();
		/** When this answer was first asked for, in wall time, so a deadline is on the answer and not on one chunk. */
		private long openedAtNanos;
		/** Asked for, but the child does not know yet whether the chunk exists, and the tick it was asked at. */
		private final Map<ChunkPos, Long> unprobed = new LinkedHashMap<>();
		/** When each unprobed chunk was asked for, in wall time, so a restarted tick count cannot keep it forever. */
		private final Map<ChunkPos, Long> askedAtNanos = new LinkedHashMap<>();
	}

	private final Source source;
	private final Map<Identifier, Answer> answers = new LinkedHashMap<>();
	private final Map<Identifier, Map<ChunkPos, Held>> held = new HashMap<>();

	public ChildChunkHashes(Source source) {
		this.source = Objects.requireNonNull(source, "source");
	}

	/**
	 * What the last {@link #accept} found of the chunks it was asked about: how many the child's own world holds, how
	 * many it does not, and how many it could not answer yet. The count the method returns is the first of the three
	 * plus nothing, so a line that only carried it could not tell "the world is empty" from "the scan is still running".
	 */
	public record Counts(int present, int absent, int unknown) {
	}

	private Counts lastCounts = new Counts(0, 0, 0);

	/** What the last {@link #accept} found, for the line that reports one question. */
	public Counts lastCounts() {
		return lastCounts;
	}

	/**
	 * Take one client question.
	 *
	 * @return how many chunks were accepted for answering; a chunk that does not exist, or that would push the child
	 * 	past {@link #MAX_HELD}, is left out of the answer rather than held
	 */
	public int accept(HashRelay.Request request, long tick) {
		return accept(request, tick, System::nanoTime);
	}

	/** Takes a question with the clock the answer's deadline runs on, so a test can reach that deadline. */
	int accept(HashRelay.Request request, long tick, LongSupplier clock) {
		Objects.requireNonNull(request, "request");
		Objects.requireNonNull(clock, "clock");
		Answer answer = answers.computeIfAbsent(request.dimension(), ignored -> new Answer());
		if (answer.openedAtNanos == 0) answer.openedAtNanos = clock.getAsLong();
		Map<ChunkPos, Held> holding = held.computeIfAbsent(request.dimension(), ignored -> new HashMap<>());
		int accepted = 0;
		int absent = 0;
		int unknown = 0;
		for (HashRelay.Ask ask : request.chunks()) {
			ChunkPos position = new ChunkPos(ask.x(), ask.z());
			if (answer.waiting.contains(position) || holding.containsKey(position)) continue;
			// A chunk this answer is already waiting on a probe for is asked again here rather than skipped: the probe's
			// answer may have arrived since the last question, and a question that can be resolved now must not be left
			// for a later tick - or, worse, counted against a budget it no longer occupies.
			if (answer.unprobed.containsKey(position)) {
				switch (probe(request.dimension(), position, answer, holding, System.nanoTime())) {
					case PRESENT -> accepted++;
					case ABSENT -> absent++;
					case UNKNOWN -> unknown++;
				}
				continue;
			}
			if (holding.size() >= MAX_HELD) {
				CoWorldLog.debug("[rejoin] child hash refused chunk={},{} reason=held", ask.x(), ask.z());
				continue;
			}
			switch (source.exists(request.dimension(), position)) {
				case PRESENT -> {
					holding.put(position, new Held(System.nanoTime()));
					answer.waiting.add(position);
					accepted++;
				}
				case UNKNOWN -> {
					if (answer.unprobed.size() >= MAX_UNPROBED) {
						// Not counted as unknown: this chunk is not waiting on a probe, it was refused, and a count that
						// mixed the two could not tell "the scan is still running" from "the question was dropped".
						CoWorldLog.debug("[rejoin] child hash refused chunk={},{} reason=unprobed", ask.x(), ask.z());
						continue;
					}
					answer.unprobed.put(position, tick);
					answer.askedAtNanos.put(position, System.nanoTime());
					unknown++;
				}
				case ABSENT -> absent++;
			}
		}
		lastCounts = new Counts(accepted, absent, unknown);
		return accepted;
	}

	/**
	 * Ask the source about a chunk this answer is already waiting on, and take it if the answer is in.
	 *
	 * <p>PRESENT moves it out of the unprobed set and into the held set in this call, so the question that resolved it is
	 * the question that counts it; ABSENT drops it; UNKNOWN leaves it where it is. The chunk is not re-stamped, because
	 * the deadline it is on is the one its first question started.
	 */
	private Presence probe(Identifier dimension, ChunkPos position, Answer answer, Map<ChunkPos, Held> holding,
			long nowNanos) {
		Presence presence = source.exists(dimension, position);
		// A chunk that resolves while the loaded set is full stays unprobed rather than pushing the set past its bound:
		// the give-up timeout ends it, and the budget it is waiting for is the one the chunks already loaded hold.
		if (presence == Presence.PRESENT && holding.size() >= MAX_HELD) return Presence.UNKNOWN;
		switch (presence) {
			case PRESENT -> {
				answer.unprobed.remove(position);
				answer.askedAtNanos.remove(position);
				holding.put(position, new Held(nowNanos));
				answer.waiting.add(position);
			}
			case ABSENT -> {
				answer.unprobed.remove(position);
				answer.askedAtNanos.remove(position);
			}
			case UNKNOWN -> {
			}
		}
		return presence;
	}

	/**
	 * Answer what can be answered now, and give up on what has waited too long.
	 *
	 * @return how many chunks were captured this tick
	 */
	public int tick(long tick, Sends sends) {
		Objects.requireNonNull(sends, "sends");
		return tick(tick, sends, Long.MAX_VALUE, System::nanoTime);
	}

	/**
	 * Answer what can be answered now, spending at most {@code budgetNanos} of this tick on captures.
	 *
	 * <p>The chunk count is not the whole cost: a capture is a whole chunk written canonically, so the time one takes
	 * depends on the chunk. Once the budget is spent the rest keep waiting for a later tick rather than being given up
	 * or answered with something less than their digest.
	 *
	 * @param clock the source of the elapsed time, so a test can spend the budget deterministically
	 * @return how many chunks were captured this tick
	 */
	public int tick(long tick, Sends sends, long budgetNanos, LongSupplier clock) {
		Objects.requireNonNull(sends, "sends");
		Objects.requireNonNull(clock, "clock");
		long start = clock.getAsLong();
		int budget = LOADS_PER_TICK;
		int captured = 0;
		// A copy of the key set, because a dimension that finishes inside this loop is removed from the map: iterating
		// the live entry set and removing from it throws, and with two dimensions in flight that is the child's tick
		// down rather than one dimension finishing.
		dimensions:
		for (Identifier dimension : new java.util.ArrayList<>(answers.keySet())) {
			Answer answer = answers.get(dimension);
			if (answer == null) continue;
			Map<ChunkPos, Held> holding = held.get(dimension);
			if (holding == null) continue;
			if (clock.getAsLong() - answer.openedAtNanos >= ANSWER_DEADLINE_NANOS) {
				// The client's window is nearly spent: send what was proven rather than nothing at all. Everything still
				// waiting is released and left out, which is what an absent chunk gets - the real server sends it.
				closeAnswer(dimension, answer, holding, "deadline", sends);
				continue;
			}
			// A chunk the child was asked about but does not know yet is resolved first: it is never loaded until the
			// answer is in, so it holds nothing while it waits.
			for (var asked : new ArrayList<>(answer.unprobed.entrySet())) {
				ChunkPos position = asked.getKey();
				long askedNanos = answer.askedAtNanos.getOrDefault(position, clock.getAsLong());
				if (clock.getAsLong() - askedNanos >= UNPROBED_TIMEOUT_NANOS) {
					answer.unprobed.remove(position);
					answer.askedAtNanos.remove(position);
					// The chunk is given up on and left out of the answer, which is what an absent chunk is: the real
					// server sends it. The source is told to forget it, or the next question about it would sit on the
					// same unfinished probe and the answer would never complete.
					source.forget(dimension, position);
					CoWorldLog.debug("[rejoin] child hash gave up chunk={},{} reason=unprobed", position.x(),
						position.z());
					continue;
				}
				Presence presence = source.exists(dimension, position);
				// The loaded bound holds here too: a question that resolves while the set is full waits for a later tail,
				// and its deadline is what ends it rather than a set that grows past the number of tickets allowed.
				if (presence == Presence.PRESENT && holding.size() >= MAX_HELD) continue;
				switch (presence) {
					case PRESENT -> {
						answer.unprobed.remove(position);
						answer.askedAtNanos.remove(position);
						holding.put(position, new Held(clock.getAsLong()));
						answer.waiting.add(position);
					}
					case ABSENT -> {
						answer.unprobed.remove(position);
						answer.askedAtNanos.remove(position);
					}
					case UNKNOWN -> {
					}
				}
			}
			var still = new java.util.ArrayDeque<ChunkPos>(answer.waiting.size());
			var unexamined = new ArrayList<ChunkPos>();
			for (ChunkPos position : answer.waiting) {
				Held state = holding.get(position);
				if (state == null) continue;
				// Expiry is decided for every waiting chunk on every tail and before the budget: it costs nothing, and a
				// queue that only ever examined the head would never reach the rest. Run 53084050739 answered six chunks of
				// about fifty and released none, because the first two in the queue could not be captured, took the whole
				// per-tail allowance between them, and stayed at the head - the forty-odd behind them were never looked at,
				// so none of them ever expired and the answer never completed.
				if (clock.getAsLong() - state.sinceNanos >= HOLD_TIMEOUT_NANOS) {
					// Nothing was produced in the whole hold window: give the chunk up rather than keep it loaded.
					source.release(dimension, position);
					holding.remove(position);
					CoWorldLog.debug("[rejoin] child hash released chunk={},{} reason=timeout", position.x(),
						position.z());
					continue;
				}
				if (budget == 0 || clock.getAsLong() - start >= budgetNanos) {
					unexamined.add(position);
					continue;
				}
				budget--;
				Optional<byte[]> digest = source.digest(dimension, position);
				if (digest.isEmpty()) {
					// To the back, not back where it was: a chunk that cannot be captured yet must not keep the tail's
					// whole allowance to itself while the chunks behind it are never tried.
					still.addLast(position);
					continue;
				}
				// The hold stays through the reply. A capture is a snapshot of the chunk at this tail, and the answer can
				// wait many tails for its other chunks or go out on the deadline - so releasing here would let the chunk
				// tick and change after the digest was taken and before it is sent, and the client would declare a hash
				// for content the child no longer holds. The hold is what makes the digest true at send time; the bound
				// on how many chunks may be held is the same bound that already stops a client asking for too much.
				answer.chunks.add(new HashRelay.Held(position.x(), position.z(), digest.get()));
				captured++;
				if (answer.chunks.size() >= HashRelay.MAX_CHUNKS) {
					// One reply answers the dimension and a reply carries at most MAX_CHUNKS, so an answer that reaches
					// the bound closes here. Left to grow, the reply was built with a 65th chunk and HashRelay.Reply's
					// own bound threw on the child's tick thread - run 53290823575: "invalid hash reply count" at
					// HashRelay.java:114 from this method, the child dead, and the client's way-out answer never
					// arriving. The chunks still waiting are released and left out, which is what an absent chunk gets:
					// the real server sends them.
					// The answer and its holds are gone from both maps, so the tail's own bookkeeping must not run on
					// them: leave the dimension the way the deadline path does.
					closeAnswer(dimension, answer, holding, "full", sends);
					continue dimensions;
				}
			}
			answer.waiting.clear();
			// What this tail examined and could not capture goes behind what it never reached, so the next tail spends its
			// allowance on chunks that have not been tried instead of on the same head again.
			unexamined.addAll(still);
			answer.waiting.addAll(unexamined);
			if (answer.waiting.isEmpty() && answer.unprobed.isEmpty()) {
				// Everything asked for is answered: one reply, and this dimension is done. The proven chunks are released
				// only now, with the reply in the sender's hands.
				releaseProven(dimension, answer, holding);
				sends.send(new HashRelay.Reply(dimension, answer.chunks));
				answers.remove(dimension);
				held.remove(dimension);
			}
		}
		return captured;
	}

		/** Releases the chunks whose digests this answer carries: the hold ends with the reply, not with the capture. */
	/**
	 * Send what this answer has proven and end it, releasing every chunk it will not report.
	 *
	 * <p>One reply answers the dimension - the client treats the first reply as the whole answer - so an answer ends
	 * once and carries at most {@link HashRelay#MAX_CHUNKS} chunks. What is left out is released here and left to the
	 * real server to send, which is what an absent chunk gets.
	 */
	private void closeAnswer(Identifier dimension, Answer answer, Map<ChunkPos, Held> holding, String reason,
			Sends sends) {
		// A position the reply already carries is not one this close drops: its digest was taken at an earlier tail and
		// its hold ends with the reply, in releaseProven. Counted as dropped, the line overstated the cost by the chunk
		// the bound was reached on - and on the full path the chunk that reached the bound is always still in waiting.
		var carried = new java.util.HashSet<ChunkPos>();
		for (HashRelay.Held proven : answer.chunks) {
			carried.add(new ChunkPos(proven.x(), proven.z()));
		}
		int dropped = 0;
		for (ChunkPos position : new ArrayList<>(answer.waiting)) {
			if (carried.contains(position)) continue;
			source.release(dimension, position);
			holding.remove(position);
			dropped++;
		}
		answer.waiting.clear();
		for (ChunkPos position : new ArrayList<>(answer.unprobed.keySet())) {
			if (carried.contains(position)) continue;
			source.forget(dimension, position);
			dropped++;
		}
		answer.unprobed.clear();
		answer.askedAtNanos.clear();
		releaseProven(dimension, answer, holding);
		CoWorldLog.debug("[rejoin] child hash answer closed reason={} chunks={} dropped={}", reason,
			answer.chunks.size(), dropped);
		sends.send(new HashRelay.Reply(dimension, answer.chunks));
		answers.remove(dimension);
		held.remove(dimension);
	}

	private void releaseProven(Identifier dimension, Answer answer, Map<ChunkPos, Held> holding) {
		for (HashRelay.Held proven : answer.chunks) {
			ChunkPos position = new ChunkPos(proven.x(), proven.z());
			source.release(dimension, position);
			holding.remove(position);
		}
	}

	/** How many chunks this child is holding for an answer. */
	public int held() {
		int held = 0;
		for (var perDimension : this.held.values()) held += perDimension.size();
		return held;
	}

	/** The session ended: every hold is released and nothing more is answered. */
	public void clear() {
		for (var perDimension : held.entrySet()) {
			for (ChunkPos position : perDimension.getValue().keySet()) {
				source.release(perDimension.getKey(), position);
			}
		}
		held.clear();
		answers.clear();
	}
}
