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
import java.util.function.Consumer;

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
	 * @param perMessage how many chunks one message may name, from 1 to {@link HashRelay#MAX_CHUNKS}
	 * @return how many messages were sent
	 */
	public int ask(ActiveCacheArea area, int perMessage, Consumer<HashRelay.Request> send) {
		Objects.requireNonNull(area, "area");
		Objects.requireNonNull(send, "send");
		if (perMessage < 1 || perMessage > HashRelay.MAX_CHUNKS) {
			throw new IllegalArgumentException("a hash question carries 1 to " + HashRelay.MAX_CHUNKS);
		}
		List<ChunkPos> positions = area(area);
		if (positions.isEmpty()) return 0;
		int sent = 0;
		var batch = new ArrayList<HashRelay.Ask>(perMessage);
		for (ChunkPos position : positions) {
			batch.add(new HashRelay.Ask(position.x(), position.z()));
			if (batch.size() < perMessage) continue;
			send.accept(new HashRelay.Request(area.dimension(), List.copyOf(batch)));
			sent++;
			batch = new ArrayList<>(perMessage);
		}
		if (!batch.isEmpty()) {
			send.accept(new HashRelay.Request(area.dimension(), List.copyOf(batch)));
			sent++;
		}
		outstanding.merge(area.dimension(), sent, Integer::sum);
		return sent;
	}

	/**
	 * One answer from the child.
	 *
	 * @return the dimension whose answer is now complete, or empty while something asked for is still outstanding
	 */
	public Optional<Identifier> answered(HashRelay.Reply reply) {
		Objects.requireNonNull(reply, "reply");
		Integer left = outstanding.get(reply.dimension());
		if (left == null) return Optional.empty();
		if (left > 1) {
			outstanding.put(reply.dimension(), left - 1);
			return Optional.empty();
		}
		outstanding.remove(reply.dimension());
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

	/** Every chunk position of the area's square, in a fixed order so two runs ask the same thing. */
	private static List<ChunkPos> area(ActiveCacheArea area) {
		int radius = Math.max(area.baseOwnershipRadius(), area.viewRadius());
		var positions = new ArrayList<ChunkPos>((2 * radius + 1) * (2 * radius + 1));
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				var position = new ChunkPos(area.center().x() + dx, area.center().z() + dz);
				if (area.contains(area.dimension(), position)) positions.add(position);
			}
		}
		return positions;
	}
}
