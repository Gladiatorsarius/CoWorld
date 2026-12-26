package gladiatorsarius.coworld.common.sync;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Records caller-attested snapshot baselines for one caller-managed attempt and publishes a receiver only after
 * an attestation. It does not capture, restore or install snapshots, validate ownership, or prove catch-up.
 * Use on the serialized install thread; this class is not thread-safe. The restricted resident baseline installer
 * may publish one here after native verification; no network or production coordinator constructs it yet.
 *
 * <p>Before installation the caller checks the current attempt, expected producer generation and server-confirmed
 * snapshot or recovery boundary. The caller serializes installation with publication and assigns never-reused local
 * baseline IDs. Authoritative recovery may install an earlier confirmed boundary. The attempt and baseline IDs
 * partition local work; neither proves remote lineage. Before replacement or retirement the caller must retire all
 * escaped receivers and bindings and stop using them; dropping this session's reference does not revoke them.
 */
public final class ChunkCatchUpSession {
	/** Where the session stands. */
	public enum State {
		/** No snapshot installation has been recorded; no receiver is published. */
		AWAITING_SNAPSHOT,
		/** An installation has been recorded and the session publishes its receiver. */
		INSTALLED,
		/** The session is closed; it hands out nothing further. */
		RETIRED
	}

	private State state = State.AWAITING_SNAPSHOT;
	private final UUID attempt;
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

	/** The attested snapshot baseline, not the moving applied position of its delta receiver. */
	public Optional<ChunkCatchUp.Boundary> installed() {
		return Optional.ofNullable(installed);
	}

	/** The receiver for the installed baseline, present only while a snapshot is installed. */
	public Optional<ChunkDeltaReceiver> receiver() {
		return Optional.ofNullable(receiver);
	}

	/**
	 * Records the caller's first successful snapshot installation and publishes a receiver. Refused after the first
	 * installation or after retirement; use {@link #noteReplacementInstalled} for a replacement.
	 */
	public boolean noteInstalled(ChunkCatchUp.Scope snapshotScope, ChunkCatchUp.Boundary snapshot) {
		Objects.requireNonNull(snapshotScope, "snapshotScope");
		Objects.requireNonNull(snapshot, "snapshot");
		if (state != State.AWAITING_SNAPSHOT) return false;
		open(snapshotScope, snapshot);
		return true;
	}

	/**
	 * Records a caller-attested replacement for the same chunk and publishes a fresh receiver, without moving any
	 * retained records. Checks that the new baseline ID differs from the current one; the caller ensures the ID
	 * has never been used and validates the authoritative boundary before installation.
	 */
	public boolean noteReplacementInstalled(ChunkCatchUp.Scope snapshotScope, ChunkCatchUp.Boundary snapshot) {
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

	/** Closes this publication path. It does not revoke a receiver or binding already handed out. */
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
