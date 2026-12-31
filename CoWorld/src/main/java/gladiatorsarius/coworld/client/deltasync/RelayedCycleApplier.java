package gladiatorsarius.coworld.client.deltasync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Boundary;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.hash.PlainSlotState;
import gladiatorsarius.coworld.common.hash.ResidentChangeRecord;
import gladiatorsarius.coworld.common.protocol.CyclePackets;
import net.minecraft.core.BlockPos;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Another owner's results, applied to this client's own copy of a chunk it does not simulate.
 *
 * <p>docs/delta-sync.md has the real server relay an owner's accepted results to the sessions whose view holds the
 * changed chunks, and a receiving cache applies them without simulating. This is that receiver's decision: a record
 * is applied only for the chunk it names, only when its version is newer than the last one this client applied there,
 * and only when the payload decodes and the slot still holds the state the record says it held. Anything else is
 * dropped, which is what keeps a relayed or out-of-order cycle from overwriting newer state.
 *
 * <p>The write itself is the caller's: the client's level copy, never the child's simulation and never an ownership
 * claim. A cycle the real server did not install is never relayed, so nothing here has to decide whether a result was
 * accepted.
 *
 * <p>Client thread only.
 */
public final class RelayedCycleApplier {
	/** Where one relayed record lands, or false when this client does not hold that chunk or slot. */
	@FunctionalInterface
	public interface Slots {
		boolean write(Chunk chunk, BlockPos position, PlainSlotState from, PlainSlotState to);
	}

	/** What one relayed cycle did: how many records it applied and how many it dropped. */
	public record Applied(int records, int dropped) {
		public Applied {
			if (records < 0 || dropped < 0) throw new IllegalArgumentException("negative count");
		}
	}

	// The last version this client applied for a chunk; a relayed record at or below it is stale.
	private final Map<Chunk, Long> applied = new HashMap<>();

	/** Apply one relayed cycle to this client's copy, in the cycle's own record order. */
	public Applied apply(CyclePackets.Cycle cycle, Slots slots) {
		Objects.requireNonNull(cycle, "cycle");
		Objects.requireNonNull(slots, "slots");
		int records = 0;
		int dropped = 0;
		for (var entry : cycle.records().entrySet()) {
			if (!(entry.getKey() instanceof Chunk chunk)) {
				dropped++;
				continue;
			}
			long version = version(cycle, chunk);
			Long previous = applied.get(chunk);
			if (version < 0 || previous != null && previous >= version) {
				dropped++;
				continue;
			}
			var payload = ResidentChangeRecord.decode(entry.getValue().encoded());
			if (payload.isEmpty()) {
				dropped++;
				continue;
			}
			// Every slot of the record has to go in: a record is one chunk's change set for one tick, and a copy
			// that holds only part of it no longer agrees with the version the record names, so the version is not
			// advanced and the next cycle or a fresh catch-up repairs the chunk.
			boolean written = true;
			for (var slot : payload.get().slots()) {
				if (!slots.write(chunk, slot.position(), slot.from(), slot.to())) {
					written = false;
					break;
				}
			}
			if (!written) {
				dropped++;
				continue;
			}
			applied.put(chunk, version);
			records++;
		}
		return new Applied(records, dropped);
	}

	/**
	 * The version the cycle's frontier gives this chunk.
	 *
	 * <p>There is no "not advertised" answer to give: the cycle record refuses a record whose target no frontier
	 * covers, and its decoder builds the record through that same constructor, so a cycle that reaches this method
	 * with a chunk record always advertises that chunk.
	 */
	private static long version(CyclePackets.Cycle cycle, Chunk chunk) {
		for (Frontier frontier : cycle.frontiers().values()) {
			Boundary boundary = frontier.chunks().get(chunk);
			if (boundary != null) return boundary.version();
		}
		throw new IllegalStateException("cycle carries a record for a chunk it does not advertise");
	}

	/** The chunks this client has applied a relayed result for, which is what a cache check can compare against. */
	public Map<Chunk, Long> appliedVersions() {
		return Map.copyOf(applied);
	}

	/** Forget every applied version, for a disconnect or a level change. */
	public void clear() {
		applied.clear();
	}
}
