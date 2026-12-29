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
 * <p>Server thread only, and only at a tick boundary: the capture refuses a level that is handling a tick.
 */
public final class ShadowDigests implements HandoverShadowVerification.Digests {
	private final OwnershipLedger ledger;
	private final ChunkSnapshotSender.Captures captures;

	public ShadowDigests(OwnershipLedger ledger, ChunkSnapshotSender.Captures captures) {
		this.ledger = Objects.requireNonNull(ledger, "ledger");
		this.captures = Objects.requireNonNull(captures, "captures");
	}

	@Override
	public byte[] canonical(Identifier dimension, ChunkPos member, HandoverPackets.Frontier boundary) {
		Objects.requireNonNull(dimension, "dimension");
		Objects.requireNonNull(member, "member");
		Objects.requireNonNull(boundary, "boundary");
		var frontier = ledger.frontier(dimension, member);
		if (frontier.completedTick() != boundary.completedTick() || frontier.version() != boundary.version()) {
			return null;
		}
		var captured = captures.capture(new ChunkHashComparer.ChunkKey(dimension, member),
			new ChunkSnapshotSender.Boundary(boundary.completedTick(), boundary.version(), 0L));
		var bytes = captured.bytes();
		return bytes.map(CanonicalChunkHasher::hash).orElse(null);
	}
}
