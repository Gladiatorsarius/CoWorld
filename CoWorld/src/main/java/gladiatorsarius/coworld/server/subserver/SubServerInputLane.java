package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.client.deltasync.InputApplier;
import gladiatorsarius.coworld.common.inputsync.InputDelivery;
import gladiatorsarius.coworld.common.inputsync.InputReplayWindow;
import gladiatorsarius.coworld.common.inputsync.InputScope;
import gladiatorsarius.coworld.common.protocol.InputPackets;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.ChunkPos;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * One owned chunk's outside inputs, from the wire to a world edit and back out as the applied watermark.
 *
 * <p>docs/delta-sync.md gives the owner one job: buffer what the real server sequenced, apply it once in sequence at a
 * tick boundary, and acknowledge the last applied sequence. {@link InputApplier} holds the ordering and tick rules,
 * {@link InputPackets.Delivery} is the wire form and {@link InputPackets.Watermark} the answer. This class joins them
 * for exactly one chunk, at the owner session and generation the caller constructed it with, and decodes the action
 * kind the lane carries: one block update.
 *
 * <p>The action is decoded when the delivery arrives, not when it is applied, so a malformed or wrongly sized action is
 * refused at the door and a duplicate retry compares equal payloads. The decoded update reaches the world through
 * {@link WorldEdit}, which is where the actual write and the state parse live; a refused state there throws, and a
 * throwing edit retires this lane rather than retrying an edit that may already have happened.
 *
 * <p>A delivery for another chunk, owner session or generation is refused rather than applied, because the scope is the
 * whole routing identity. Nothing here owns the tick loop, sends the watermark, installs a snapshot or proves the
 * applied inputs match the world: the caller publishes the returned watermark with the cycle whose tick produced it.
 *
 * <p>Server thread only, like the chunk it belongs to. The production caller is {@link OwnedChunkLanes}, which builds
 * one only where this child holds a committed unit containing the chunk.
 */
public final class SubServerInputLane {
	/** Where an applied block update goes. The implementation parses the state and owns the pause and the write. */
	public interface WorldEdit {
		void setBlock(ChunkHashComparer.ChunkKey chunk, InputPackets.BlockUpdate update);
	}

	/** What became of one delivery. Only {@link #ACCEPTED} means the lane now holds it. */
	public enum Receipt {
		/** Buffered in sequence, ready or waiting for a predecessor. */
		ACCEPTED,
		/** This exact action is already held or applied; nothing changed. */
		DUPLICATE,
		/** The sequence or cause contradicts what this lane already knows. */
		CONFLICT,
		/** Another chunk, owner session or generation. */
		WRONG_SCOPE,
		/** The action bytes are not one block update. */
		MALFORMED,
		/** This lane is retired and holds nothing more. */
		RETIRED
	}

	private final ChunkHashComparer.ChunkKey chunk;
	private final UUID ownerSession;
	private final long generation;
	private final WorldEdit edit;
	private final InputApplier<ChunkHashComparer.ChunkKey, InputPackets.BlockUpdate> applier;

	public SubServerInputLane(ChunkHashComparer.ChunkKey chunk, UUID ownerSession, long generation, WorldEdit edit) {
		this(chunk, ownerSession, generation, edit, new InputReplayWindow<>(
			new InputScope<>(Objects.requireNonNull(chunk, "chunk"),
				Objects.requireNonNull(ownerSession, "ownerSession"), generation)));
	}

	/**
	 * Continue a chunk this lane's predecessor already applied inputs for. The window is rebuilt from the snapshot
	 * the caller actually installed, at this lane's scope: its watermark is the new floor, and the pending inputs it
	 * carries above that floor are applied here once. A snapshot whose scope is neither this one nor an earlier
	 * generation of it is refused, so a lane cannot adopt another chunk's or a later generation's history.
	 *
	 * <p>The tick counter starts again at this lane's first completed tick: the tick loop is the caller's, and the
	 * snapshot says which inputs were applied, not which tick the previous loop had reached.
	 */
	public static SubServerInputLane restore(ChunkHashComparer.ChunkKey chunk, UUID ownerSession, long generation,
			WorldEdit edit, InputReplayWindow.Snapshot<ChunkHashComparer.ChunkKey, InputPackets.BlockUpdate> installed) {
		Objects.requireNonNull(installed, "installed");
		var scope = new InputScope<>(Objects.requireNonNull(chunk, "chunk"),
			Objects.requireNonNull(ownerSession, "ownerSession"), generation);
		return new SubServerInputLane(chunk, ownerSession, generation, edit,
			InputReplayWindow.restore(scope, installed));
	}

	private SubServerInputLane(ChunkHashComparer.ChunkKey chunk, UUID ownerSession, long generation, WorldEdit edit,
			InputReplayWindow<ChunkHashComparer.ChunkKey, InputPackets.BlockUpdate> window) {
		this.chunk = chunk;
		this.ownerSession = ownerSession;
		if (generation < 0) throw new IllegalArgumentException("negative owner generation");
		this.generation = generation;
		this.edit = Objects.requireNonNull(edit, "edit");
		this.applier = new InputApplier<>(window);
	}

	/**
	 * Take one delivery from the real server. The caller has already authenticated the sender; this checks that the
	 * delivery is for this chunk at this owner session and generation, and that its action is one block update.
	 */
	public Receipt accept(InputPackets.Delivery delivery) {
		Objects.requireNonNull(delivery, "delivery");
		InputPackets.Scope scope = delivery.scope();
		if (!scope.dimension().equals(chunk.dimension())
			|| scope.x() != chunk.position().x() || scope.z() != chunk.position().z()
			|| !scope.ownerSession().equals(ownerSession) || scope.generation() != generation) {
			return Receipt.WRONG_SCOPE;
		}
		InputPackets.BlockUpdate update;
		try {
			update = decode(delivery.action());
		} catch (RuntimeException malformed) {
			return Receipt.MALFORMED;
		}
		var offered = applier.offer(new InputDelivery<>(scopeOf(), delivery.sequence(), delivery.cause(), update));
		return switch (offered) {
			case READY, BUFFERED -> Receipt.ACCEPTED;
			case DUPLICATE -> Receipt.DUPLICATE;
			case CONFLICT, WRONG_SCOPE -> Receipt.CONFLICT;
			case RETIRED -> Receipt.RETIRED;
		};
	}

	/**
	 * Apply the contiguous prefix at one completed tick boundary.
	 *
	 * @return the watermark to publish with that cycle, or empty when the tick did not advance or this lane is retired
	 */
	public Optional<InputPackets.Watermark> applyAtTick(long completedTick) {
		var outcome = applier.applyAtTick(completedTick, input -> edit.setBlock(input.scope().target(),
			input.payload()));
		if (outcome != InputApplier.Outcome.APPLIED) return Optional.empty();
		return applier.watermark().map(watermark -> new InputPackets.Watermark(wireScope(),
			watermark.lastAppliedSequence()));
	}

	/**
	 * The floor this lane has applied, whether or not a completed tick has run yet. A restored lane starts at the
	 * snapshot's watermark, so this is also how a caller tells an advancing tick from one that applied nothing.
	 */
	public long appliedSequence() {
		return applier.snapshot().watermark().lastAppliedSequence();
	}

	/** The last watermark produced, for a caller that needs it outside the tick that made it. */
	public Optional<InputPackets.Watermark> watermark() {
		return applier.watermark().map(watermark -> new InputPackets.Watermark(wireScope(),
			watermark.lastAppliedSequence()));
	}

	/**
	 * The continuation state to hand on: the applied watermark, the pending inputs above it and the deduplication
	 * history. Capture it with the world state it describes, and pair it with the watermark the real server commits.
	 */
	public InputReplayWindow.Snapshot<ChunkHashComparer.ChunkKey, InputPackets.BlockUpdate> snapshot() {
		return applier.snapshot();
	}

	/** Stop applying. The caller then recovers from an installed state instead of reusing this lane. */
	public void retire() {
		applier.retire();
	}

	private InputPackets.Scope wireScope() {
		return new InputPackets.Scope(chunk.dimension(), chunk.position().x(), chunk.position().z(), ownerSession,
			generation);
	}

	private InputScope<ChunkHashComparer.ChunkKey> scopeOf() {
		return new InputScope<>(chunk, ownerSession, generation);
	}

	private static InputPackets.BlockUpdate decode(byte[] action) {
		FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.wrappedBuffer(action));
		try {
			return InputPackets.BlockUpdate.CODEC.decode(buf);
		} finally {
			buf.release();
		}
	}

	/** The session this lane's owner was accepted under, which a restored lane has to be rebuilt at. */
	public UUID ownerSession() { return ownerSession; }

	/** The generation this lane's owner holds, which a restored lane has to be rebuilt at. */
	public long generation() { return generation; }

	/** The chunk this lane is for, so a caller can route a delivery without holding it separately. */
	public ChunkHashComparer.ChunkKey chunk() {
		return chunk;
	}

	/** The position of that chunk. */
	public ChunkPos position() {
		return chunk.position();
	}
}
