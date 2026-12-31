package gladiatorsarius.coworld.gametest.support;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.common.protocol.HandoverPackets.OwnerRef;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.subserver.SubServerOwnership;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

/**
 * The pieces every snapshot, install and hand-back case builds the same way.
 *
 * <p>Each of these was a copy per case before: five copies of the committed unit a staged chunk is owned through, six
 * of the seeded random partition a capture reads, three of the interior slot an edit is applied to, two of the commit a
 * hand-back window needs. Nothing here belongs to one case, so nothing here may drift between cases.
 */
public final class CaseFixtures {
	private CaseFixtures() {
	}

	/** A random partition of one seed: the state a capture reads for a chunk whose random is {@code value}. */
	public static RngCapture.PartitionState seed(long value) {
		var draws = new CompoundTag();
		draws.putString("kind", RngCapture.State.LEGACY);
		draws.putLong("seed", value);
		draws.putByte("have_next_next_gaussian", (byte) 0);
		draws.putDouble("next_next_gaussian", 0.0);
		draws.putInt("position_state", 0);
		return RngCapture.PartitionState.read(draws);
	}

	/** The chunk as a committed unit of one child session, at the generation the snapshot names. */
	public static SubServerOwnership owning(ChunkPos position, long generation) {
		var session = new UUID(0L, 0xAA);
		var ownership = new SubServerOwnership(new SubServerOwnership.Tickets() {
			@Override
			public void retain(TransferUnit unit) {
			}

			@Override
			public void release(TransferUnit unit) {
			}
		});
		ownership.session(session);
		var unit = new TransferUnit(Identifier.withDefaultNamespace("overworld"), Set.of(position));
		ownership.stopped(1, unit);
		ownership.committed(1, new OwnerRef(session), generation);
		return ownership;
	}

	/** An interior slot of the structure's chunk, so an applied edit cannot fall on a chunk edge. */
	public static BlockPos interior(GameTestHelper helper, int x, int z) {
		var origin = helper.absolutePos(new BlockPos(0, 1, 0));
		var position = new BlockPos(origin.getX() + x, origin.getY() + 1, origin.getZ() + z);
		var chunk = new ChunkPos(position.getX() >> 4, position.getZ() >> 4);
		helper.getLevel().getChunk(chunk.x(), chunk.z());
		return position;
	}

	/** Commits one unit to a session, from the real server at the given tick. */
	public static void commit(OwnershipLedger ledger, TransferUnit unit, OwnershipLedger.SubServer session,
			long tick) {
		var out = ledger.offer(unit, OwnershipLedger.RealServer.INSTANCE, session, tick).orElseThrow();
		var chunks = unit.chunks();
		var readyOnly = new OwnershipLedger.Boundary(chunks.stream().collect(
			Collectors.toMap(chunk -> chunk, chunk -> new OwnershipLedger.Frontier(0, 0))));
		var stoppedOnly = new OwnershipLedger.FinalState(chunks.stream().collect(
			Collectors.toMap(chunk -> chunk, chunk -> 1L)),
			new OwnershipLedger.Boundary(chunks.stream().collect(Collectors.toMap(chunk -> chunk,
				chunk -> new OwnershipLedger.Frontier(2, 1)))), new UUID(0, 3));
		if (!ledger.ready(out, session, readyOnly, tick)) throw new IllegalStateException("not ready");
		if (!ledger.requestStop(out, true, tick)) throw new IllegalStateException("no stop");
		if (!ledger.sourceStopped(out, OwnershipLedger.RealServer.INSTANCE, stoppedOnly, tick + 1)) {
			throw new IllegalStateException("source did not stop");
		}
		if (ledger.destinationInstalled(out, session, stoppedOnly, tick + 2).isEmpty()) {
			throw new IllegalStateException("destination did not install");
		}
	}
}
