package gladiatorsarius.coworld.client.rejoin;

import gladiatorsarius.coworld.common.protocol.RejoinPackets;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

/**
 * The real server's answer to what this client declared on a rejoin: for every declared chunk, whether the copy the
 * digest described is the copy the server holds.
 *
 * <p>{@code docs/rejoin.md} makes the declaration the reason the server may skip a send - "a matching hash confirms
 * that snapshot/version without resending its payload" - so a client that never reads the answer cannot tell a chunk
 * it kept from one that is about to be replaced. This class is that half of the exchange, and nothing else:
 *
 * <ul>
 * <li>{@code REUSE}: the server's authoritative state hashed the same, so the copy stands and its digest stays
 * declarable. The boundary the client continues from is the one the snapshot and delta chain carries, not this answer:
 * the answer names a chunk and a verdict, no tick and no version.</li>
 * <li>{@code REPLACEMENT}: the server's state differs and the full chunk is on its way, so the cached digest goes at
 * once. A digest kept past a replacement would describe a copy that is no longer there, and declaring it again would
 * ask the server to skip the send that is the only thing making the chunk correct.</li>
 * <li>{@code MISSING}: the server has no authoritative state to compare with, so the chunk takes the initial-sync path
 * and its digest goes for the same reason.</li>
 * </ul>
 *
 * <p>Client thread only. It sends nothing and touches no chunk; the digests it drops belong to {@link
 * CachedChunkDigests}, which already refuses a chunk nothing can stand behind.
 */
public final class CachedChunkAnswers {
	/** What one answer settled: how many declared chunks the server kept, replaces and cannot compare. */
	public record Summary(int reuse, int replacement, int missing) {
		public Summary {
			if (reuse < 0 || replacement < 0 || missing < 0) {
				throw new IllegalArgumentException("an answer counts no negative chunks");
			}
		}

		/** How many chunks this answer settled, which is what a caller checks a message against. */
		public int settled() {
			return reuse + replacement + missing;
		}
	}

	private final CachedChunkDigests digests;
	/**
	 * The chunks this connection declared and the server has not settled yet, by dimension. A chunk the server never
	 * answers is not a fault on its own: the server answers a declared chunk when its own capture of that chunk comes up
	 * in the session's plan, and a cached chunk outside the active area stays lazy until the player approaches it
	 * (docs/rejoin.md). What a client needs is to tell that case from a chunk that is about to be replaced, and that is
	 * what this set is for.
	 */
	private final java.util.Map<Identifier, java.util.Set<ChunkPos>> declared = new java.util.HashMap<>();
	/**
	 * The session each dimension's waiting set belongs to. A declaration belongs to the session that sent it, and a set
	 * that outlived its session would count chunks this connection never declared: leftovers from an earlier join would
	 * pad the kept count until a chunk that is neither answered nor held slipped through the accounting.
	 */
	private final java.util.Map<Identifier, UUID> declaredBy = new java.util.HashMap<>();

	public CachedChunkAnswers(CachedChunkDigests digests) {
		this.digests = Objects.requireNonNull(digests, "digests");
	}

	/**
	 * One declaration message went out: these chunks are waiting for the server's verdict. The first message of a new
	 * session starts the dimension's set again, and the messages that follow it in the same session add to it, because a
	 * wide view distance sends a declaration as several messages.
	 */
	public void declared(RejoinPackets.ChunkHashes hashes) {
		Objects.requireNonNull(hashes, "hashes");
		var waiting = declared.computeIfAbsent(hashes.dimension(), ignored -> new java.util.HashSet<>());
		var previous = declaredBy.put(hashes.dimension(), hashes.sessionId());
		if (!hashes.sessionId().equals(previous)) waiting.clear();
		for (RejoinPackets.Entry entry : hashes.entries()) {
			waiting.add(new ChunkPos(entry.x(), entry.z()));
		}
	}

	/**
	 * How many of this dimension's declared chunks the server has not settled and this client still holds. They are the
	 * chunks kept and lazy: nothing replaces them, and the hash check happens when the player approaches.
	 */
	public int keptLazy(Identifier dimension) {
		Objects.requireNonNull(dimension, "dimension");
		var waiting = declared.get(dimension);
		if (waiting == null) return 0;
		int kept = 0;
		for (ChunkPos position : waiting) {
			if (digests.holds(dimension, position)) kept++;
		}
		return kept;
	}

	/**
	 * Take one dimension's answers.
	 *
	 * @param dimension the dimension the answers are keyed in, taken from the message rather than from a chunk
	 * @return what the answers settled
	 */
	public Summary accept(Identifier dimension, List<RejoinPackets.Answer> answers) {
		Objects.requireNonNull(dimension, "dimension");
		Objects.requireNonNull(answers, "answers");
		int reuse = 0;
		int replacement = 0;
		int missing = 0;
		var waiting = declared.get(dimension);
		for (RejoinPackets.Answer answer : answers) {
			Objects.requireNonNull(answer, "answer");
			ChunkPos position = new ChunkPos(answer.x(), answer.z());
			if (waiting != null) waiting.remove(position);
			switch (answer.decision()) {
				case REUSE -> reuse++;
				case REPLACEMENT -> {
					replacement++;
					// The full chunk is coming, so this digest describes a copy that will not be the server's state.
					digests.changed(dimension, position);
				}
				case MISSING -> {
					missing++;
					// No authoritative state to compare with: the chunk takes the initial-sync path.
					digests.changed(dimension, position);
				}
			}
		}
		return new Summary(reuse, replacement, missing);
	}
}
