package gladiatorsarius.coworld.server.handover;

import gladiatorsarius.coworld.common.hash.CanonicalChunkHasher;
import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.sync.ChunkSnapshotSender;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.Objects;

/**
 * The baseline a shadow compares against: the canonical digest of one member of a unit, taken from the real server's
 * own copy of that chunk at the boundary a commit named.
 *
 * <p>Only a member the ledger commits at exactly that frontier is hashed. That check is what makes the answer a
 * statement about the committed state instead of about whatever the copy holds now: a member at another frontier is
 * not at the requested boundary here, and the answer is empty rather than a digest of a different tick.
 *
 * <p>The capture names the completed tick whose state the commit installed, which is the frontier's own tick less
 * one: a frontier is the tick the new owner starts at, and the state behind it is the last one completed. A capture
 * the level cannot take - the wrong tick, a chunk that is not loaded, a light column still queued - answers empty
 * rather than a digest of another state, and an empty answer is not compared.
 *
 * <p>Server thread only, and only at a tick boundary: the capture refuses a level that is handling a tick.
 */
public final class ShadowDigests implements HandoverShadowVerification.Digests, HandoverShadowVerification.States {
	private final OwnershipLedger ledger;
	private final ChunkSnapshotSender.Captures captures;

	public ShadowDigests(OwnershipLedger ledger, ChunkSnapshotSender.Captures captures) {
		this.ledger = Objects.requireNonNull(ledger, "ledger");
		this.captures = Objects.requireNonNull(captures, "captures");
	}

	@Override
	public byte[] canonical(Identifier dimension, ChunkPos member, HandoverPackets.Frontier boundary) {
		var state = state(dimension, member, boundary);
		return state == null ? null : CanonicalChunkHasher.hash(state);
	}

	/**
	 * The same capture the digest is taken from, kept whole. A shadow that is selected for recovery installs exactly
	 * this state, so it is captured once and hashed here rather than twice.
	 */
	@Override
	public byte[] state(Identifier dimension, ChunkPos member, HandoverPackets.Frontier boundary) {
		Objects.requireNonNull(dimension, "dimension");
		Objects.requireNonNull(member, "member");
		Objects.requireNonNull(boundary, "boundary");
		var frontier = ledger.frontier(dimension, member);
		if (frontier.completedTick() != boundary.completedTick() || frontier.version() != boundary.version()) {
			return null;
		}
		if (boundary.completedTick() <= 0) return null;
		ChunkSnapshotSender.Captures.Captured captured;
		try {
			captured = captures.capture(new ChunkHashComparer.ChunkKey(dimension, member),
				new ChunkSnapshotSender.Boundary(boundary.completedTick() - 1, boundary.version(), 0L));
		} catch (RuntimeException refused) {
			return null;
		}
		return captured.bytes().orElse(null);
	}
}
