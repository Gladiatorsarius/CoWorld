package gladiatorsarius.coworld.client.rejoin;

import gladiatorsarius.coworld.common.handover.HashRelay;
import gladiatorsarius.coworld.server.rejoin.ActiveCacheArea;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * The questions a client asks its own child about the chunks it cached, and when the answers are all in.
 *
 * <p>{@code docs/rejoin.md} wants "one hash for each completed cached chunk in this area", and after a restart the
 * child is the only place that content exists. So the client asks before it declares: a chunk the child cannot produce
 * must not be declared, because the server would skip a send on the strength of it.
 *
 * <p>A message names at most {@link HashRelay#MAX_CHUNKS} chunks, so a wide view sends several per dimension. The
 * child answers each dimension once, when everything asked for is answered or given up, so the count of outstanding
 * messages is what says a dimension is finished - a reply that arrives early is not the whole answer.
 *
 * <p>Client thread only. It sends nothing itself beyond handing each question to the caller.
 */
public final class ChildHashQuestions {
	/** Messages asked per dimension and not yet answered. */
	private final Map<Identifier, Integer> outstanding = new HashMap<>();

	/**
	 * Ask the child about every chunk of the area.
	 *
	 * <p>The caller says whether each message actually went. A question that never left is not owed an answer: the
	 * child cannot reply to a frame it never received, and waiting for one turned a teardown race into a handback that
	 * waited out its whole window (run 53124710495: five frames failed with `no child link` and the ask still reported
	 * `messages=5`, then `answered=false waited=300`). So only delivered messages are counted as outstanding, and a
	 * question that reached nothing leaves nothing pending.
	 *
	 * @param perMessage how many chunks one message may name, from 1 to {@link HashRelay#MAX_CHUNKS}
	 * @param send hands one message over, and answers whether it went
	 * @return how many messages actually went
	 */
	public int ask(ActiveCacheArea area, int perMessage, Predicate<HashRelay.Request> send) {
		Objects.requireNonNull(area, "area");
		Objects.requireNonNull(send, "send");
		if (perMessage < 1 || perMessage > HashRelay.MAX_CHUNKS) {
			throw new IllegalArgumentException("a hash question carries 1 to " + HashRelay.MAX_CHUNKS);
		}
		List<ChunkPos> positions = CachedChunkDeclaration.area(area);
		if (positions.isEmpty()) return 0;
		int sent = 0;
		var batch = new ArrayList<HashRelay.Ask>(perMessage);
		for (ChunkPos position : positions) {
			batch.add(new HashRelay.Ask(position.x(), position.z()));
			if (batch.size() < perMessage) continue;
			if (send.test(new HashRelay.Request(area.dimension(), List.copyOf(batch)))) sent++;
			batch = new ArrayList<>(perMessage);
		}
		if (!batch.isEmpty()) {
			if (send.test(new HashRelay.Request(area.dimension(), List.copyOf(batch)))) sent++;
		}
		if (sent == 0) return 0;
		outstanding.merge(area.dimension(), sent, Integer::sum);
		return sent;
	}

	/**
	 * Whether a question is still waiting for its answer, which is what the handback waits on when it asked on the way
	 * out and what a caller reads to know an answer is still owed.
	 */
	public boolean pending() {
		return !outstanding.isEmpty();
	}

	/**
	 * One answer from the child.
	 *
	 * @return the dimension whose answer is now complete, or empty while something asked for is still outstanding
	 */
	public Optional<Identifier> answered(HashRelay.Reply reply) {
		Objects.requireNonNull(reply, "reply");
		// One reply answers the dimension, however many messages the question was split into. The child keeps one
		// answer per dimension and sends it once, when everything it accepted for that dimension is answered or given
		// up; it does not send one reply per message. Counting messages here made a dimension complete only if it did:
		// a wide area is five messages and the client asked again while the child was still answering, so it waited
		// for replies that were never coming, `acceptChildAnswer` returned on every one of them, and the client never
		// declared anything (run 52922938257: the child answered, and no declaration line appeared at all).
		if (outstanding.remove(reply.dimension()) == null) return Optional.empty();
		return Optional.of(reply.dimension());
	}

	/** How many messages asked about this dimension have not been answered. */
	public int outstanding(Identifier dimension) {
		return outstanding.getOrDefault(dimension, 0);
	}

	/** The connection ended: nothing is outstanding, and a new connection asks again. */
	public void clear() {
		outstanding.clear();
	}
}
