package gladiatorsarius.coworld.server.disconnect;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import gladiatorsarius.coworld.server.ownership.OwnershipLedger;

/**
 * The members one reclaim had to leave behind, retried until no live attempt fences them any more.
 *
 * <p>{@link OwnershipLedger#reclaim(OwnershipLedger.SubServer)} keeps a member a live attempt still fences, because
 * abandoning an attempt and taking the member back are separate steps: the fence belongs to the attempt, and only its
 * source's abort confirmation or the attempt's own offer timeout releases it. A failure report therefore cannot be a
 * one-shot reclaim - the member it kept would stay with a session that no longer exists, and no later report would
 * come for it. docs/disconnect.md states the rule: a kept member is reported back, and a later report or the timeout
 * retries it.
 *
 * <p>This class holds only those sessions. Each tick it asks the caller to run the reclaim again, and a session whose
 * reclaim keeps nothing more leaves the list: the retry costs one ledger walk per pending session per tick, and the
 * walk is bounded by that session's own committed chunks. The retries stop when nothing is fenced any more, and a
 * caller that stops ticking (a stopping server) drops them with {@link #clear()}.
 *
 * <p>It decides nothing about ownership: the ledger's reclaim is the only thing that moves a member, and this class
 * never invents an abort confirmation for a source that is gone.
 *
 * <p>Server thread only, like the ledger it retries against.
 */
public final class ReclaimRetries {
	/** The reclaim one session is retried with, which is the caller's abandoned-attempts-then-reclaim step. */
	@FunctionalInterface
	public interface Reclaim {
		/** Take back whatever this session still owns, answering what was reclaimed and what is still fenced. */
		OwnershipLedger.Reclaimed reclaim(OwnershipLedger.SubServer gone);
	}

	/** One session whose reclaim kept a fenced member, with how many times it has been tried. */
	public record Pending(OwnershipLedger.SubServer session, int attempts) {
		public Pending {
			Objects.requireNonNull(session, "session");
			if (attempts < 1) throw new IllegalArgumentException("a pending reclaim was tried at least once");
		}
	}

	/** One session whose retries are over: its last reclaim kept nothing, or it holds nothing at all. */
	public record Finished(OwnershipLedger.SubServer session, OwnershipLedger.Reclaimed reclaimed, int attempts) {
		public Finished {
			Objects.requireNonNull(session, "session");
			Objects.requireNonNull(reclaimed, "reclaimed");
			if (!reclaimed.kept().isEmpty()) throw new IllegalArgumentException("a finished retry kept a member");
		}
	}

	private final Map<UUID, Pending> pending = new LinkedHashMap<>();

	/**
	 * Remember a session whose reclaim kept at least one fenced member, so a later tick tries it again. A session
	 * already waiting is not added twice: its attempts count is the one it already has.
	 */
	public void retry(OwnershipLedger.Reclaimed kept) {
		Objects.requireNonNull(kept, "kept");
		if (kept.kept().isEmpty()) return;
		pending.computeIfAbsent(kept.gone().sessionId(), id -> new Pending(kept.gone(), 1));
	}

	/**
	 * Retry every pending session once. A session whose reclaim keeps nothing more is answered and dropped; one that
	 * still has a fenced member stays, with one more attempt counted.
	 */
	public List<Finished> tick(Reclaim reclaim) {
		Objects.requireNonNull(reclaim, "reclaim");
		if (pending.isEmpty()) return List.of();
		var finished = new ArrayList<Finished>();
		// The keys are copied first: the reclaim may answer a session that is already waiting, and a map changed while
		// it is walked is a ConcurrentModificationException, not a retry.
		for (var id : List.copyOf(pending.keySet())) {
			var waiting = pending.get(id);
			if (waiting == null) continue;
			var reclaimed = reclaim.reclaim(waiting.session());
			int attempts = waiting.attempts() + 1;
			if (!reclaimed.kept().isEmpty()) {
				pending.put(id, new Pending(waiting.session(), attempts));
				continue;
			}
			pending.remove(id);
			finished.add(new Finished(waiting.session(), reclaimed, attempts));
		}
		return List.copyOf(finished);
	}

	/** How many sessions are still waiting for a fenced member to be released. */
	public int pending() {
		return pending.size();
	}

	/** The sessions still waiting, oldest first, for a caller that has to report them. */
	public List<Pending> waiting() {
		return List.copyOf(pending.values());
	}

	/** Forget every pending session, when the server stops and no tick will retry them. */
	public void clear() {
		pending.clear();
	}
}
