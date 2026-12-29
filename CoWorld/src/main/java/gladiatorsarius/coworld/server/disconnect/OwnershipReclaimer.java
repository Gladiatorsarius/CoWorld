package gladiatorsarius.coworld.server.disconnect;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

/**
 * The real server's clean-shutdown lane: every session whose connection ended waits out
 * {@code disconnect_grace_ticks}, then has what it still owned returned.
 *
 * <p>{@link HandBackTracker} holds each session's phases. The grace starts at the disconnect tick, the committed
 * set is re-read on every tick after it, and a session that owns nothing is complete as soon as the grace is over.
 * The lane decides only <em>when</em> a session's ownership may be returned and what it still holds; the caller
 * does the returning. That return is the real server's own reclaim whether the grace started at the disconnect tick
 * or at a {@code coworld:leaving} the client sent while its connection was still up. The connection hold that marker
 * buys is live ({@code docs/disconnect.md}), but it is not a coordinated handover: the client has already torn its
 * level down, so the return is still the reclaim rather than the readiness, stop, final-state and commit protocol.
 *
 * <p>Each committed chunk is reported as its own unit because the return here is per chunk. A coordinated
 * handover groups them into their topology units instead, so a redstone set moves whole.
 *
 * <p>Server thread only, like the ledger and the tracker it drives.
 */
public final class OwnershipReclaimer {
	/** The chunks one session still owns, as the ledger reads them at this tick. */
	@FunctionalInterface
	public interface Owned {
		Map<Identifier, List<ChunkPos>> ownedChunks(OwnershipLedger.SubServer session);
	}

	/** One session whose grace is over: what it still holds, which may be nothing. */
	public record Returned(OwnershipLedger.SubServer session, Set<TransferUnit> units) {
		public Returned {
			Objects.requireNonNull(session, "session");
			units = Set.copyOf(units);
		}

		/** Whether the session holds no committed chunk, so its hand-back is complete. */
		public boolean ownsNothing() {
			return units.isEmpty();
		}
	}

	private record Tracked(OwnershipLedger.SubServer session, HandBackTracker tracker) {}

	private final long graceTicks;
	private final Map<UUID, Tracked> tracked = new LinkedHashMap<>();

	public OwnershipReclaimer(long graceTicks) {
		if (graceTicks <= 0) throw new IllegalArgumentException("non-positive disconnect grace");
		this.graceTicks = graceTicks;
	}

	/**
	 * Start the grace for a session whose connection just ended. A second call for the same session changes
	 * nothing, so a repeated disconnect signal cannot restart the grace.
	 */
	public void begin(OwnershipLedger.SubServer session, long now) {
		Objects.requireNonNull(session, "session");
		if (tracked.containsKey(session.sessionId())) return;
		var tracker = new HandBackTracker(session, graceTicks);
		tracker.requestDisconnect(session, now);
		tracked.put(session.sessionId(), new Tracked(session, tracker));
	}

	/** Whether this session is still waiting out its grace or being returned. */
	public boolean tracked(UUID sessionId) {
		return tracked.containsKey(sessionId);
	}

	/** The session's phase, or null when this lane is not tracking it. */
	public HandBackTracker.Phase phase(UUID sessionId) {
		var entry = tracked.get(sessionId);
		return entry == null ? null : entry.tracker.phase();
	}

	/**
	 * Age every tracked session by one tick and answer the ones whose grace is over. A returned session stays
	 * tracked until {@link #end}, so a caller that could not return everything this tick is asked again next tick.
	 */
	public List<Returned> tick(long now, Owned owned) {
		if (tracked.isEmpty()) return List.of();
		Objects.requireNonNull(owned, "owned");
		var due = new ArrayList<Returned>();
		for (var entry : tracked.values()) {
			var session = entry.session();
			entry.tracker().observeCommittedUnits(session, now, units(owned.ownedChunks(session)));
			var phase = entry.tracker().phase();
			if (phase != HandBackTracker.Phase.RETURNING && phase != HandBackTracker.Phase.COMPLETE) continue;
			due.add(new Returned(session, entry.tracker().remainingUnits()));
		}
		return List.copyOf(due);
	}

	/** Stop tracking a session, after its ownership was returned. */
	public void end(OwnershipLedger.SubServer session) {
		if (session != null) tracked.remove(session.sessionId());
	}

	/** Forget every session, when the server stops. */
	public void clear() {
		tracked.clear();
	}

	public int trackedSessions() {
		return tracked.size();
	}

	private static Set<TransferUnit> units(Map<Identifier, List<ChunkPos>> chunks) {
		var units = new LinkedHashSet<TransferUnit>();
		for (var entry : chunks.entrySet()) {
			for (var position : entry.getValue()) {
				units.add(new TransferUnit(entry.getKey(), Set.of(position)));
			}
		}
		return units;
	}
}
