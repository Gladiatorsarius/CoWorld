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
 * <li>at most {@link #MAX_HELD} chunks are in flight per dimension, whatever the client asks for;</li>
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
	/** The most chunks started in one tick: a load and a capture are not free, and the child has a tick to finish. */
	public static final int LOADS_PER_TICK = 2;
	/** How long a loaded chunk may wait for its capture before it is released and left out of the answer. */
	public static final int HOLD_TIMEOUT_TICKS = 400;
	/**
	 * How long a chunk may stay unprobed before the answer gives up on it, in wall time rather than ticks.
	 *
	 * <p>The tick bound alone does not survive the child's own restart: a question the session before it asked is aged
	 * against a tick count that starts again at zero, so it never reaches the bound and the answer it belongs to is
	 * never sent. Run 52900845482 is that: four questions of sixty-four chunks stayed at `unknown=64` for the whole
	 * session with no give-up line, the client was never answered, and it declared nothing. Wall time is the same
	 * clock before and after a restart.
	 */
	public static final long UNPROBED_TIMEOUT_NANOS = 20_000_000_000L;
	/**
	 * How much of one child tick a rejoin answer may spend capturing. A capture is a whole chunk written canonically,
	 * so two of them can cost more than the tick has; this is the ceiling the answer is held to, and it is a constant
	 * rather than a setting because a child that spends its tick here stops simulating its own chunks.
	 */
	public static final long CAPTURE_BUDGET_NANOS = 2_000_000L;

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

		/**
		 * The digest of the canonical state this child last exchanged with the real server for this chunk, when it kept
		 * one: the snapshot it installed, or the state it handed back.
		 *
		 * <p>This is the digest a rejoin question is answered with, and it is not the same question as
		 * {@link #digest}: a chunk that has kept ticking since its install no longer captures the bytes the snapshot
		 * named, so hashing it live answers a chunk the client perfectly holds with a digest the server does not
		 * recognise. Empty means no such state was kept, and the chunk is answered from its live content.
		 */
		default Optional<byte[]> installed(Identifier dimension, ChunkPos position) {
			return Optional.empty();
		}

		/** The hold on this chunk ends: it was captured, it failed, it timed out, or the session ended. */
		void release(Identifier dimension, ChunkPos position);
	}

	/** Where one reply goes. The caller owns the link and its failure handling. */
	public interface Sends {
		void send(HashRelay.Reply reply);
	}

	/** One asked-for chunk and the tick it was first held at. */
	private static final class Held {
		private final long since;

		private Held(long since) {
			this.since = since;
		}
	}

	/** One dimension's answer being built. */
	private static final class Answer {
		private final List<HashRelay.Held> chunks = new ArrayList<>();
		private final List<ChunkPos> waiting = new ArrayList<>();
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
	 * Take one client question.
	 *
	 * @return how many chunks were accepted for answering; a chunk that does not exist, or that would push the child
	 * 	past {@link #MAX_HELD}, is left out of the answer rather than held
	 */
	/**
	 * What the last {@link #accept} found of the chunks it was asked about: how many it can answer for - from the
	 * digest of a state it exchanged, or from a chunk its own world holds - how many it does not hold, and how many it
	 * could not answer yet. A line that carried only the method's return could not tell "the world is empty" from
	 * "the scan is still running".
	 */
	public record Counts(int present, int absent, int unknown) {
	}

	private Counts lastCounts = new Counts(0, 0, 0);

	/** What the last {@link #accept} found, for the line that reports one question. */
	public Counts lastCounts() {
		return lastCounts;
	}

	public int accept(HashRelay.Request request, long tick) {
		Objects.requireNonNull(request, "request");
		Answer answer = answers.computeIfAbsent(request.dimension(), ignored -> new Answer());
		Map<ChunkPos, Held> holding = held.computeIfAbsent(request.dimension(), ignored -> new HashMap<>());
		int accepted = 0;
		int present = 0;
		int absent = 0;
		int unknown = 0;
		for (HashRelay.Ask ask : request.chunks()) {
			ChunkPos position = new ChunkPos(ask.x(), ask.z());
			if (answer.waiting.contains(position) || answer.unprobed.containsKey(position)
				|| holding.containsKey(position)) continue;
			// A chunk whose exchanged state this child kept the digest of is answered from that digest: no probe, no
			// load, no capture. It is the answer the question is really asking for - the copy the real server sent -
			// and it is the only one a chunk that ticked since its install can give.
			Optional<byte[]> exchanged = source.installed(request.dimension(), position);
			if (exchanged.isPresent()) {
				answer.chunks.add(new HashRelay.Held(ask.x(), ask.z(), exchanged.get()));
				accepted++;
				present++;
				continue;
			}
			if (holding.size() + answer.unprobed.size() >= MAX_HELD) {
				CoWorldLog.debug("[rejoin] child hash refused chunk={},{} reason=held", ask.x(), ask.z());
				continue;
			}
			switch (source.exists(request.dimension(), position)) {
				case PRESENT -> {
					holding.put(position, new Held(tick));
					answer.waiting.add(position);
					accepted++;
					present++;
				}
				case UNKNOWN -> {
					answer.unprobed.put(position, tick);
					answer.askedAtNanos.put(position, System.nanoTime());
					unknown++;
				}
				case ABSENT -> absent++;
			}
		}
		lastCounts = new Counts(present, absent, unknown);
		return accepted;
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
		for (Identifier dimension : new java.util.ArrayList<>(answers.keySet())) {
			Answer answer = answers.get(dimension);
			if (answer == null) continue;
			Map<ChunkPos, Held> holding = held.get(dimension);
			if (holding == null) continue;
			// A chunk the child was asked about but does not know yet is resolved first: it is never loaded until the
			// answer is in, so it holds nothing while it waits.
			for (var asked : new ArrayList<>(answer.unprobed.entrySet())) {
				ChunkPos position = asked.getKey();
				long askedNanos = answer.askedAtNanos.getOrDefault(position, clock.getAsLong());
				if (tick - asked.getValue() >= HOLD_TIMEOUT_TICKS
					|| clock.getAsLong() - askedNanos >= UNPROBED_TIMEOUT_NANOS) {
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
				switch (source.exists(dimension, position)) {
					case PRESENT -> {
						answer.unprobed.remove(position);
						answer.askedAtNanos.remove(position);
						holding.put(position, new Held(tick));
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
			var still = new ArrayList<ChunkPos>(answer.waiting.size());
			for (ChunkPos position : answer.waiting) {
				if (budget == 0 || clock.getAsLong() - start >= budgetNanos) {
					still.add(position);
					continue;
				}
				Held state = holding.get(position);
				if (state == null) continue;
				if (tick - state.since >= HOLD_TIMEOUT_TICKS) {
					// Nothing was produced in the whole hold window: give the chunk up rather than keep it loaded.
					source.release(dimension, position);
					holding.remove(position);
					CoWorldLog.debug("[rejoin] child hash released chunk={},{} reason=timeout", position.x(),
						position.z());
					continue;
				}
				budget--;
				Optional<byte[]> digest = source.digest(dimension, position);
				if (digest.isEmpty()) {
					still.add(position);
					continue;
				}
				answer.chunks.add(new HashRelay.Held(position.x(), position.z(), digest.get()));
				source.release(dimension, position);
				holding.remove(position);
				captured++;
			}
			answer.waiting.clear();
			answer.waiting.addAll(still);
			if (answer.waiting.isEmpty() && answer.unprobed.isEmpty()) {
				// Everything asked for is answered: one reply, and this dimension is done.
				sends.send(new HashRelay.Reply(dimension, answer.chunks));
				answers.remove(dimension);
				held.remove(dimension);
			}
		}
		return captured;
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
