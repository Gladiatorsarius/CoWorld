package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.protocol.HandoverShadowPackets;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * The child's answer to a shadow hash request: the canonical digest of every member of a unit it has just taken over,
 * at the boundary the commit installed.
 *
 * <p>docs/handover.md has the destination hash each member at its own tick tail for exactly that boundary, so this
 * answers at the first tail after the request where every member's own boundary is the requested one, and it answers
 * nothing once that boundary has passed: a digest of the state after another tick is not the state the commit
 * installed, and comparing it would roll back a destination that was right. A request that can no longer be answered
 * is dropped rather than guessed, and the real server lets its shadow expire.
 *
 * <p>The request is taken on the link's reader thread and settled at the tail, where a level may be read. Bounded:
 * a handful of requests wait at once, and one that never reaches its boundary is dropped after
 * {@link #MISS_TICKS} tails, so a request for a unit this child never installs cannot sit here forever.
 *
 * <p>It decides nothing about ownership and installs nothing: it reports the digests of state this child holds.
 */
public final class ShadowHashAnswers {
	/** The most requests that may wait at once. A handover is rare, and a request that cannot be answered is dropped. */
	public static final int MAX_PENDING = 8;
	/** How many tails a waiting request may wait for its boundary before it is dropped. */
	public static final int MISS_TICKS = 20;

	/** The boundary this child holds one member at, or empty when it holds none. */
	@FunctionalInterface
	public interface Boundaries {
		java.util.Optional<SubServerChunkVersions.Boundary> boundary(Identifier dimension, ChunkPos member);
	}

	/** The canonical digest of one member at a completed tick, or null when this child cannot capture it. */
	@FunctionalInterface
	public interface Digests {
		byte[] canonical(Identifier dimension, ChunkPos member, long completedTick);
	}

	/** What one request came to at a tail: still waiting, given up, or answered. */
	private enum Outcome { WAITING, DROPPED, ANSWERED }

	private static final class Pending {
		private final HandoverShadowPackets.ShadowHashRequest request;
		private long firstTail = -1L;

		private Pending(HandoverShadowPackets.ShadowHashRequest request) {
			this.request = request;
		}
	}

	private final Map<Long, Pending> pending = new LinkedHashMap<>();
	private final Boundaries boundaries;
	private final Digests digests;

	public ShadowHashAnswers(Boundaries boundaries, Digests digests) {
		this.boundaries = Objects.requireNonNull(boundaries, "boundaries");
		this.digests = Objects.requireNonNull(digests, "digests");
	}

	/** Take one request, on the link's reader thread. A full book refuses the oldest, which is the least answerable. */
	public void request(HandoverShadowPackets.ShadowHashRequest request) {
		Objects.requireNonNull(request, "request");
		synchronized (pending) {
			if (pending.size() >= MAX_PENDING) {
				var oldest = pending.keySet().iterator();
				if (oldest.hasNext()) pending.remove(oldest.next());
			}
			pending.put(request.attemptId(), new Pending(request));
		}
	}

	/**
	 * Settle every waiting request at this tail: answer the ones whose members are all at their requested boundary,
	 * keep the ones still short of it, and drop the ones that passed it or waited too long.
	 *
	 * @return how many requests this tail answered
	 */
	public int answerAtTail(long tick, Consumer<HandoverShadowPackets.ShadowHashReport> send) {
		List<Pending> waiting;
		synchronized (pending) {
			if (pending.isEmpty()) return 0;
			waiting = new ArrayList<>(pending.values());
		}
		int answered = 0;
		for (var entry : waiting) {
			if (entry.firstTail < 0) entry.firstTail = tick;
			var digestsByMember = new HashMap<ChunkPos, byte[]>();
			var outcome = settle(entry.request, digestsByMember);
			if (outcome == Outcome.WAITING && tick - entry.firstTail > MISS_TICKS) {
				outcome = Outcome.DROPPED;
			}
			if (outcome == Outcome.WAITING) continue;
			synchronized (pending) {
				pending.remove(entry.request.attemptId());
			}
			if (outcome == Outcome.DROPPED) {
				CoWorldLog.debug("[handover] shadow request dropped attempt={} tick={}",
					entry.request.attemptId(), tick);
				continue;
			}
			answered++;
			CoWorldLog.debug("[handover] shadow answered attempt={} members={}", entry.request.attemptId(),
				digestsByMember.size());
			send.accept(new HandoverShadowPackets.ShadowHashReport(entry.request.attemptId(), digestsByMember));
		}
		return answered;
	}

	/** Hash one request's members, or say it is not answerable yet or any more. */
	private Outcome settle(HandoverShadowPackets.ShadowHashRequest request, Map<ChunkPos, byte[]> into) {
		var dimension = request.unit().dimension();
		for (var member : request.unit().chunks()) {
			var wanted = request.boundary().get(member);
			var held = boundaries.boundary(dimension, member).orElse(null);
			if (held == null || held.completedTick() < wanted.completedTick()) return Outcome.WAITING;
			if (held.completedTick() > wanted.completedTick() || held.version() != wanted.version()) {
				return Outcome.DROPPED;
			}
			var digest = digests.canonical(dimension, member, wanted.completedTick());
			if (digest == null) return Outcome.DROPPED;
			into.put(member, digest);
		}
		return Outcome.ANSWERED;
	}

	/** How many requests wait, for a test and for a caller that reports state. */
	public int waiting() {
		synchronized (pending) {
			return pending.size();
		}
	}

	/** Forget everything, when the link ends. */
	public void clear() {
		synchronized (pending) {
			pending.clear();
		}
	}
}
