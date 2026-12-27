package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.inputsync.InputScope;
import gladiatorsarius.coworld.common.protocol.InputPackets;
import gladiatorsarius.coworld.common.protocol.InputRelay;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The real server's decision point for one external action: does this leave the server for an owner, or does the real
 * server handle it exactly as it does today?
 *
 * <p>docs/delta-sync.md gives the answer in two rules. The real server forwards external actions to the affected
 * owner, and only the owner produces block state changes in its chunk. So the question is only ever about ownership:
 * a chunk no child owns is left alone and the real server's own handling of the action is untouched, and a chunk a
 * child owns is sequenced for that owner and never applied here. This class answers that question and produces the
 * frame to send; it never applies, suppresses or reorders anything itself.
 *
 * <p>The owner is asked for, never guessed: {@link Owners} is the real server's own committed routing, so an action
 * for a chunk with no committed owner comes back {@link Decision#LEFT_ALONE} with nothing created, nothing sequenced
 * and nothing sent. That is the property that keeps an unowned chunk behaving exactly as it does today.
 *
 * <p>A forwarded action has been applied before, or is retained for a handover, in the two cases the sequencer
 * reports: nothing is sent then, and the action still does not become the real server's to apply, because the chunk
 * has an owner. Nothing here decides which vanilla paths are the external actions the docs list, and no production
 * caller constructs one yet.
 */
public final class ServerInputForwarding {
	/** The real server's committed routing: which scope a chunk is owned at, or none when no child owns it. */
	public interface Owners {
		Optional<InputScope<ChunkHashComparer.ChunkKey>> ownerOf(ChunkHashComparer.ChunkKey chunk);
	}

	/** What the real server should do with one action. */
	public enum Decision {
		/** No child owns this chunk, so the real server handles the action exactly as it does today. */
		LEFT_ALONE,
		/** The action is sequenced for this chunk's owner and {@link Forwarding#frame()} carries it. */
		FORWARDED,
		/** The owner already acknowledged this action: nothing is sent, and the real server still does not apply it. */
		ALREADY_APPLIED,
		/** The target is paused for a handover: the action is retained and forwarded when routing resumes. */
		HELD,
		/**
		 * The chunk has an owner but the sequencer is routed elsewhere, so the two records of ownership disagree.
		 * Nothing is sent and nothing is applied here: the caller resolves the disagreement, because applying an owned
		 * chunk's action on the real server would break the rule that only the owner changes it.
		 */
		REFUSED
	}

	/** One decision and, only when the action leaves the server, the frame that carries it. */
	public record Forwarding(Decision decision, Optional<byte[]> frame) {
		public Forwarding {
			Objects.requireNonNull(decision, "decision");
			Objects.requireNonNull(frame, "frame");
			if ((decision == Decision.FORWARDED) != frame.isPresent()) {
				throw new IllegalArgumentException("a frame is present exactly when an action is forwarded");
			}
		}
	}

	private static final Forwarding LEFT_ALONE = new Forwarding(Decision.LEFT_ALONE, Optional.empty());

	private final Owners owners;
	private final InputRouting routing;

	public ServerInputForwarding(Owners owners, InputRouting routing) {
		this.owners = Objects.requireNonNull(owners, "owners");
		this.routing = Objects.requireNonNull(routing, "routing");
	}

	/** The chunk one block position belongs to, which is the target of an action at that position. */
	public static ChunkHashComparer.ChunkKey target(Identifier dimension, BlockPos position) {
		Objects.requireNonNull(dimension, "dimension");
		Objects.requireNonNull(position, "position");
		return new ChunkHashComparer.ChunkKey(dimension,
			new ChunkPos(position.getX() >> 4, position.getZ() >> 4));
	}

	/**
	 * Decide one action at one position.
	 *
	 * @param cause the stable cause ID the source supplied; a retry of the same action keeps it
	 */
	public Forwarding action(Identifier dimension, BlockPos position, UUID cause, InputPackets.BlockUpdate update) {
		var chunk = target(dimension, position);
		Optional<InputScope<ChunkHashComparer.ChunkKey>> owner = owners.ownerOf(chunk);
		if (owner.isEmpty()) return LEFT_ALONE;
		var scope = owner.get();
		var result = routing.forward(chunk, scope.ownerSession(), scope.generation(), cause, update);
		return switch (result.forwarded()) {
			case SENT -> new Forwarding(Decision.FORWARDED,
				Optional.of(InputRelay.deliveryFrame(result.delivery().orElseThrow())));
			case ALREADY_APPLIED -> new Forwarding(Decision.ALREADY_APPLIED, Optional.empty());
			case HELD -> new Forwarding(Decision.HELD, Optional.empty());
			case UNROUTED -> new Forwarding(Decision.REFUSED, Optional.empty());
		};
	}

	/** The routing this gate sequences through, so a caller can acknowledge what its owners report. */
	public InputRouting routing() {
		return routing;
	}
}
