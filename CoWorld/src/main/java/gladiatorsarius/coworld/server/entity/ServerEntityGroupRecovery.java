package gladiatorsarius.coworld.server.entity;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.protocol.GroupPackets;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * The state of every group the real server has sent away, so a group is never lost with the session that held it.
 *
 * <p>{@code docs/entity-handover.md} has the source remove its authoritative instances once the destination confirms,
 * which leaves exactly one copy of the group: the destination's. That copy is gone when the session drops - a
 * disconnect, a failed child, a crash - so the real server keeps the state it sent, which is the last state it knows
 * the group to have. When the owner is gone it installs that state again, and the group is the real server's again
 * instead of being lost.
 *
 * <p>The kept state is bounded twice, in groups and in bytes, because it is entity data held for a session that may
 * never come back. Past either bound the oldest is dropped and the drop is logged: a group that cannot be recovered is
 * reported rather than silently kept alive in a map that grows without a limit.
 *
 * <p>Server thread only.
 */
public final class ServerEntityGroupRecovery {
	/** How many groups' state may be kept, which is how many groups can be recovered at once. */
	static final int MAX_GROUPS = 256;
	/** How many bytes of kept entity state may be held in total. */
	static final long MAX_BYTES = 64L * 1024 * 1024;
	private static final CanonicalReader.Limits LIMITS =
		new CanonicalReader.Limits(GroupPackets.GROUP_PAYLOAD_LIMIT, 32, 4_000_000);

	/** One group as the real server last sent it: what installing it again needs. */
	public record Baseline(long attemptId, Identifier dimension, UUID lead, long generation, long completedTick,
			List<GroupPackets.Member> members, SubServer owner) {
		public Baseline {
			Objects.requireNonNull(dimension, "dimension");
			Objects.requireNonNull(lead, "lead");
			Objects.requireNonNull(owner, "owner");
			members = List.copyOf(members);
			if (members.isEmpty()) throw new IllegalArgumentException("a baseline carries at least one member");
		}

		public long bytes() {
			long total = 0;
			for (var member : members) total += member.data().length;
			return total;
		}
	}

	private final Map<EntityGroupInstalls.GroupKey, Baseline> kept = new HashMap<>();
	private long keptBytes;

	/** Keep the state of one group the real server just sent away. */
	public void remember(EntityGroupInstalls.GroupKey group, Baseline baseline) {
		Objects.requireNonNull(group, "group");
		Objects.requireNonNull(baseline, "baseline");
		var previous = kept.put(group, baseline);
		if (previous != null) keptBytes -= previous.bytes();
		keptBytes += baseline.bytes();
		while (kept.size() > MAX_GROUPS || keptBytes > MAX_BYTES) {
			var oldest = kept.keySet().iterator();
			if (!oldest.hasNext()) break;
			var dropped = kept.remove(oldest.next());
			keptBytes -= dropped.bytes();
			CoWorldLog.debug("[entity] recovery baseline dropped lead={} dimension={} reason=bound", dropped.lead(),
				dropped.dimension());
		}
	}

	/** The state kept for one group, or null when none is. */
	public Baseline baseline(EntityGroupInstalls.GroupKey group) {
		return kept.get(group);
	}

	/** Forget one group, once it is the real server's again or its owner has it back. */
	public void forget(EntityGroupInstalls.GroupKey group) {
		var removed = kept.remove(group);
		if (removed != null) keptBytes -= removed.bytes();
	}

	/** How many groups are kept, for a log or a test. */
	public int kept() {
		return kept.size();
	}

	/**
	 * Every group this session held, removed from the kept state: the caller installs them again.
	 *
	 * <p>A group with no kept state cannot be recovered and is reported instead of being forgotten silently.
	 */
	public List<Baseline> lost(SubServer session) {
		var lost = new ArrayList<Baseline>();
		for (var iterator = kept.values().iterator(); iterator.hasNext(); ) {
			var baseline = iterator.next();
			if (!baseline.owner().equals(session)) continue;
			iterator.remove();
			keptBytes -= baseline.bytes();
			lost.add(baseline);
		}
		return lost;
	}

	/**
	 * Install one kept group back into the real server's own level, at a paused tail.
	 *
	 * @return true when the whole group is installed
	 */
	public boolean install(ServerLevel level, Baseline baseline) {
		Objects.requireNonNull(level, "level");
		Objects.requireNonNull(baseline, "baseline");
		var slots = new ServerEntityGroupSlots(level, LIMITS);
		for (var member : baseline.members()) slots.remove(member.uuid());
		var outcome = EntityGroupInstall.install(slots, baseline.members(), Set.of());
		if (outcome != EntityGroupInstall.Outcome.INSTALLED) {
			CoWorldLog.debug("[entity] recovery install failed lead={} dimension={} reason={}", baseline.lead(),
				baseline.dimension(), outcome);
			return false;
		}
		return true;
	}
}
