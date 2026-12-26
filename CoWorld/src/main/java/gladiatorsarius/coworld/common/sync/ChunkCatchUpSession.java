package gladiatorsarius.coworld.common.sync;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * One chunk's catch-up session: the installed snapshot baseline plus the delta receiver that may only exist after
 * a snapshot is installed. Use on the serialized install thread. No live flow constructs one yet.
 *
 * <p>A session starts awaiting a snapshot and hands out no receiver until one is installed, so a delta can never
 * be admitted before the snapshot it continues. Installing a replacement snapshot at a new tick and version
 * retires the previous receiver and cursor and opens a fresh receiver under a new baseline ID, because records
 * buffered under the old baseline are never relabelled. The real server's confirmed boundary wins; a session
 * never adopts a boundary the caller did not install.
 *
 * <p>The ordering covers the accessors this class hands out. A caller that kept an older receiver or an older
 * {@link AdmittedDelta} can still drive that object directly, so retirement is the caller's to enforce on its own
 * state, and discarding a cache directory is the caller's to do. This class does not capture, restore or apply a
 * snapshot, validate ownership, or prove a chunk caught up: caught up needs the snapshot and every following
 * delta through an explicitly identified completed tick and version actually installed.
 */
public final class ChunkCatchUpSession {
	/** Where the session stands. */
	public enum State {
		/** No snapshot is installed, so no delta may be admitted. */
		AWAITING_SNAPSHOT,
		/** A snapshot is installed and its receiver accepts deltas. */
		INSTALLED,
		/** The session is closed; it hands out nothing further. */
		RETIRED
	}

	private State state = State.AWAITING_SNAPSHOT;
	private UUID attempt;
	private ChunkCatchUp.Scope scope;
	private ChunkCatchUp.Boundary installed;
	private ChunkDeltaReceiver receiver;

	/** Creates a session for one attempt that awaits its first snapshot. */
	public ChunkCatchUpSession(UUID attempt) {
		this.attempt = Objects.requireNonNull(attempt, "attempt");
	}

	/** The attempt this session belongs to. It partitions caller-managed work; it is not remote lineage proof. */
	public UUID attempt() {
		return attempt;
	}

	public State state() {
		return state;
	}

	/** The installed boundary, once a snapshot is installed. */
	public Optional<ChunkCatchUp.Boundary> installed() {
		return Optional.ofNullable(installed);
	}

	/** The receiver for the installed baseline, present only while a snapshot is installed. */
	public Optional<ChunkDeltaReceiver> receiver() {
		return Optional.ofNullable(receiver);
	}

	/**
	 * Installs the first snapshot of this session. Refused when a snapshot is already installed or the session is
	 * retired, so a first install cannot silently replace one; use {@link #replace} for a replacement.
	 */
	public boolean install(ChunkCatchUp.Scope snapshotScope, ChunkCatchUp.Boundary snapshot) {
		Objects.requireNonNull(snapshotScope, "snapshotScope");
		Objects.requireNonNull(snapshot, "snapshot");
		if (state != State.AWAITING_SNAPSHOT) return false;
		open(snapshotScope, snapshot);
		return true;
	}

	/**
	 * Installs a replacement snapshot at a new tick and version under a new baseline ID. The previous receiver and
	 * cursor are dropped, never relabelled, and the replacement must carry a different baseline ID.
	 */
	public boolean replace(ChunkCatchUp.Scope snapshotScope, ChunkCatchUp.Boundary snapshot) {
		Objects.requireNonNull(snapshotScope, "snapshotScope");
		Objects.requireNonNull(snapshot, "snapshot");
		if (state != State.INSTALLED) return false;
		if (scope.baselineId().equals(snapshotScope.baselineId())) {
			throw new IllegalArgumentException("a replacement snapshot needs a fresh baseline ID");
		}
		if (!scope.dimension().equals(snapshotScope.dimension()) || !scope.position().equals(snapshotScope.position())) {
			throw new IllegalArgumentException("a replacement snapshot belongs to the same chunk");
		}
		open(snapshotScope, snapshot);
		return true;
	}

	/** Closes the session. It hands out no receiver and installs nothing afterwards. */
	public boolean retire() {
		if (state == State.RETIRED) return false;
		state = State.RETIRED;
		receiver = null;
		installed = null;
		scope = null;
		return true;
	}

	private void open(ChunkCatchUp.Scope snapshotScope, ChunkCatchUp.Boundary snapshot) {
		scope = snapshotScope;
		installed = snapshot;
		receiver = new ChunkDeltaReceiver(snapshotScope, snapshot);
		state = State.INSTALLED;
	}
}
