package gladiatorsarius.coworld.server.entity;

import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Group;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Topology;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Owner;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Ownership;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Reconciles a completed entity roster with the committed owners of the resulting groups' lead chunks. */
public final class EntityOwnershipTracker {
	private EntityOwnershipTracker() {}

	/**
	 * The actual authority of an old group, not an inference from any member's physical position: every member carries
	 * the owner it was last settled with, so a member that joined another group keeps its own and its crossing is
	 * still seen.
	 *
	 * <p>{@code authority} is the boundary's per-member view, which every group of one boundary shares instead of
	 * copying: this is built at every completed tick, and the map is only read while the plan is made.
	 */
	public record CompletedGroup(UUID lead, Set<UUID> members, Map<UUID, Owner> authority) {
		public CompletedGroup {
			Objects.requireNonNull(lead, "lead");
			Objects.requireNonNull(authority, "authority");
			members = Set.copyOf(members);
			if (!members.contains(lead)) throw new IllegalArgumentException("old group is missing its lead");
		}
	}

	/** One whole resulting group. Previous owners include residents; only non-residents send state. */
	public record TransferCandidate(Group group, Ownership destination, Map<UUID, Owner> previousOwners,
			Set<UUID> previousLeads) {
		public TransferCandidate {
			previousOwners = Map.copyOf(previousOwners);
			previousLeads = Set.copyOf(previousLeads);
		}
	}

	/**
	 * All results are keyed by resulting lead. Regrouped leads changed identity or membership relative to the
	 * old roster. The resolved topology keeps the directed links (including player references) for later staging.
	 * Candidates sharing a previous lead must not be taken as proof of independent stop eligibility.
	 */
	public record Plan(Identifier dimension, long completedTick, Topology topology, Map<UUID, Ownership> destinations,
			Set<UUID> regrouped, Map<UUID, TransferCandidate> transfers) {
		public Plan {
			destinations = Map.copyOf(destinations);
			regrouped = Set.copyOf(regrouped);
			transfers = Map.copyOf(transfers);
		}
	}

	/**
	 * The caller supplies one dimension's resolved post-tick topology, immutable committed chunk ownership,
	 * and actual old authority at the same completed-tick boundary. Every present member needs a known source;
	 * a member absent from the new topology is not transferred. The plan does not change any authority or
	 * authorize a stop, removal, install, or subsequent tick.
	 */
	public static Plan plan(Identifier dimension, long completedTick, Map<ChunkPos, Ownership> committed,
			List<CompletedGroup> oldRoster, Topology topology) {
		Objects.requireNonNull(dimension, "dimension");
		if (completedTick < 0) throw new IllegalArgumentException("negative completed tick");
		var oldByMember = new HashMap<UUID, CompletedGroup>();
		for (CompletedGroup old : oldRoster) {
			for (UUID member : old.members()) {
				if (oldByMember.putIfAbsent(member, old) != null) {
					throw new IllegalArgumentException("entity in multiple old groups: " + member);
				}
			}
		}

		var destinations = new HashMap<UUID, Ownership>();
		var transfers = new HashMap<UUID, TransferCandidate>();
		var regrouped = new HashSet<UUID>();
		var seen = new HashSet<UUID>();
		for (var entry : topology.groups().entrySet()) {
			UUID lead = entry.getKey();
			Group group = entry.getValue();
			if (!lead.equals(group.lead()) || !group.members().contains(lead) || group.chunk() == null) {
				throw new IllegalArgumentException("invalid group for lead " + lead);
			}
			Ownership destination = committed.get(group.chunk());
			if (destination == null || destination.owner() == null || destination.generation() < 0) {
				throw new IllegalArgumentException("missing or invalid committed ownership for lead chunk " + group.chunk());
			}
			destinations.put(lead, destination);
			boolean crossing = false;
			for (UUID member : group.members()) {
				if (!seen.add(member)) throw new IllegalArgumentException("entity in multiple resulting groups: " + member);
				CompletedGroup previous = oldByMember.get(member);
				if (previous == null) throw new IllegalArgumentException("missing old entity authority for " + member);
				Owner previousOwner = previous.authority().get(member);
				if (previousOwner == null) {
					throw new IllegalArgumentException("missing old entity authority for " + member);
				}
				if (!destination.owner().equals(previousOwner)) crossing = true;
			}
			CompletedGroup previous = oldByMember.get(lead);
			if (!lead.equals(previous.lead()) || !group.members().equals(previous.members())) regrouped.add(lead);
			if (crossing) {
				var previousOwners = new HashMap<UUID, Owner>();
				var previousLeads = new HashSet<UUID>();
				for (UUID member : group.members()) {
					CompletedGroup old = oldByMember.get(member);
					previousOwners.put(member, old.authority().get(member));
					previousLeads.add(old.lead());
				}
				transfers.put(lead, new TransferCandidate(group, destination, previousOwners, previousLeads));
			}
		}
		return new Plan(dimension, completedTick, topology, destinations, regrouped, transfers);
	}
}
