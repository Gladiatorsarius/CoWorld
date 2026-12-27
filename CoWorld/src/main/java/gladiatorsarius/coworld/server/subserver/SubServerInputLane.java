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
 * <p>Server thread only, like the chunk it belongs to. No production caller constructs one yet.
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
		this.chunk = Objects.requireNonNull(chunk, "chunk");
		this.ownerSession = Objects.requireNonNull(ownerSession, "ownerSession");
		if (generation < 0) throw new IllegalArgumentException("negative owner generation");
		this.generation = generation;
		this.edit = Objects.requireNonNull(edit, "edit");
		this.applier = new InputApplier<>(new InputReplayWindow<>(
			new InputScope<>(chunk, ownerSession, generation)));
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

	/** The last watermark produced, for a caller that needs it outside the tick that made it. */
	public Optional<InputPackets.Watermark> watermark() {
		return applier.watermark().map(watermark -> new InputPackets.Watermark(wireScope(),
			watermark.lastAppliedSequence()));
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

	/** The chunk this lane is for, so a caller can route a delivery without holding it separately. */
	public ChunkHashComparer.ChunkKey chunk() {
		return chunk;
	}

	/** The position of that chunk. */
	public ChunkPos position() {
		return chunk.position();
	}
}
