package gladiatorsarius.coworld.common.hash;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;

import gladiatorsarius.coworld.common.hash.ResidentChunkDeltaInstall.Change;
import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import gladiatorsarius.coworld.common.sync.ChunkCatchUpSession;
import gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver;
import gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver.Receipt;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Binds validated, immutable resident changes to one installed baseline's exact receipt identities. The existing
 * receiver alone orders, admits and accounts for records. This binding only keeps payloads for its admissions.
 * Construct before any offers on the serialized install thread; do not offer or acknowledge through the escaped
 * receiver. The caller owns producer and attempt authority, native pause/exclusion, and serialized baseline
 * replacement. Retire before replacing a baseline or abandoning an attempt. No live flow uses this class.
 */
public final class ResidentChunkDeltaBinding {
	private final ChunkCatchUpSession session;
	private final Thread installThread = Thread.currentThread();
	private final IdentityHashMap<Receipt, Change> payloads = new IdentityHashMap<>();
	private ChunkDeltaReceiver receiver;
	private ChunkCatchUp.Boundary applied;
	private boolean installing;

	public ResidentChunkDeltaBinding(ChunkCatchUpSession session) {
		this.session = Objects.requireNonNull(session, "session");
		receiver = session.receiver().orElseThrow(() -> new IllegalStateException("no installed resident baseline"));
		applied = receiver.applied();
		if (!session.installed().orElseThrow().equals(applied) || receiver.retainedRecords() != 0
			|| receiver.pending().isPresent() || receiver.stalled().isPresent()) {
			throw new IllegalStateException("resident binding requires a fresh receiver");
		}
	}

	/**
	 * Offers the producer's change and caller-accounted size. A metadata duplicate is accepted only when all
	 * payload fields are equal, and never replaces the original object or its accounted size. An altered payload
	 * throws without consuming the original admission. A receiver conflict closes the binding for recovery.
	 */
	public ChunkDeltaReceiver.Decision offer(UUID expectedAttempt, Change change, int bytes) {
		var active = activeReceiver(expectedAttempt);
		var decision = active.offer(change.metadata(), bytes);
		switch (decision.kind()) {
			case READY, BUFFERED -> payloads.put(decision.receipt(), change);
			case ALREADY_BUFFERED -> {
				if (!admittedPayload(decision.receipt()).equals(change)) {
					throw new IllegalArgumentException("resident delta payload differs from the original admission");
				}
			}
			case CONFLICT, BLOCKED -> clear();
			default -> { }
		}
		return decision;
	}

	/** The next receipt to apply, if there is one. Having a pending receipt does not mean caught up. */
	public Optional<Receipt> pendingReceipt(UUID expectedAttempt) {
		return activeReceiver(expectedAttempt).pending().map(pending -> {
			admittedPayload(pending.receipt());
			return pending.receipt();
		});
	}

	/**
	 * Runs the native installer with the exact originally admitted change and receipt, then verifies the committed
	 * boundary. The installer owns native verification, mutation and acknowledgment; the caller owns its input
	 * completeness and keeps the target paused through this call. Wrong attempts or receipts do not consume an
	 * admission. Once the installer is called, any failure requires a fresh installed snapshot, not replay.
	 */
	public void applyNextAtPausedTickTail(ServerLevel level, LevelChunk target, UUID expectedAttempt, Receipt receipt,
			CanonicalReader.Limits limits, List<? extends Entity> entities, RngCapture.Partitions partitions) {
		applyNext(expectedAttempt, receipt, (key, original) -> ResidentChunkDeltaInstall.applyNextAtPausedTickTail(
			level, target, session, expectedAttempt, key, original, limits, entities, partitions));
	}

	// The callback is synchronous and must perform both installation and acknowledgment, as the native entry point does.
	void applyNext(UUID expectedAttempt, Receipt receipt, BiConsumer<Receipt, Change> install) {
		var active = activeReceiver(expectedAttempt);
		var pending = active.pending().orElseThrow(() -> new IllegalArgumentException("no pending resident delta"));
		if (pending.receipt() != receipt) throw new IllegalArgumentException("wrong pending resident receipt");
		var original = admittedPayload(receipt);
		var result = original.metadata().result();
		installing = true;
		try {
			install.accept(receipt, original);
			if (session.receiver().orElse(null) != active || !active.applied().equals(result)) {
				throw new IllegalStateException("resident delta install not acknowledged on the active baseline");
			}
			applied = result;
			payloads.remove(receipt);
			if (active.stalled().isPresent()) clear();
		} catch (RuntimeException | Error failure) {
			clear();
			throw failure;
		} finally {
			installing = false;
		}
	}

	/** Drops every remaining payload and stops use of this binding. Does not revoke escaped receiver references. */
	public void retire() {
		checkThreadAndIdle();
		clear();
	}

	private ChunkDeltaReceiver activeReceiver(UUID expectedAttempt) {
		checkThreadAndIdle();
		if (receiver == null || session.receiver().orElse(null) != receiver || !receiver.applied().equals(applied)) {
			clear();
			throw new IllegalStateException("resident delta binding is retired or stale");
		}
		if (!session.attempt().equals(expectedAttempt)) throw new IllegalArgumentException("wrong resident attempt");
		return receiver;
	}

	private Change admittedPayload(Receipt receipt) {
		var original = payloads.get(receipt);
		if (original == null) {
			clear();
			throw new IllegalStateException("resident receiver admission has no bound payload");
		}
		return original;
	}

	private void checkThreadAndIdle() {
		if (Thread.currentThread() != installThread || installing) {
			throw new IllegalStateException("resident delta work requires the idle install thread");
		}
	}

	private void clear() {
		payloads.clear();
		receiver = null;
	}
}
