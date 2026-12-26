package gladiatorsarius.coworld.common.entityhandover;

import gladiatorsarius.coworld.common.hash.SnapshotEntityGraph;
import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Detached preflight for a single closed, non-player mount group. Does not grant authority or install state. */
public final class ClosedMountStagePlan<O> {
	/** O is an immutable owner identity, shared by the destination and the caller's ownership view. */
	public record Attempt<O>(UUID id, TransferUnit unit, ChunkPos root, UUID lead, O destination,
			long completedTick, long generation) {
		public Attempt {
			Objects.requireNonNull(id, "attempt ID");
			Objects.requireNonNull(unit, "transfer unit");
			Objects.requireNonNull(lead, "lead UUID");
			Objects.requireNonNull(destination, "destination");
			if (!unit.chunks().contains(root) || completedTick < 0 || generation < 0) {
				throw new IllegalArgumentException("invalid mount stage attempt boundary");
			}
		}
	}

	public record Position(double x, double y, double z) {
		private EntityGroupMath.Position horizontal() {
			if (!Double.isFinite(y)) throw new IllegalArgumentException("invalid mount position");
			return new EntityGroupMath.Position(x, z);
		}
	}

	/** Independent assessment must cover the real relationship scope, including references not in the graph. */
	public enum Scope { CLOSED_MOUNT, UNSUPPORTED, LEASH, EXTERNAL, PLAYER }

	public record MemberEvidence<O>(UUID uuid, Identifier type, Position position, O currentOwner, Scope scope) {
		public MemberEvidence {
			Objects.requireNonNull(uuid, "member UUID");
			Objects.requireNonNull(type, "member type");
			Objects.requireNonNull(position, "member position");
			Objects.requireNonNull(currentOwner, "current owner");
			Objects.requireNonNull(scope, "member scope");
		}
	}

	/**
	 * Independent, consistent view from the completed tick: every group member once, actual entity owners,
	 * and post-transfer owners of the physical chunks they occupy (which may include chunks outside the unit).
	 * A complete view attests that no other entities belong to the connected group. Neither a snapshot row
	 * count nor a matching list derived from the graph is independent evidence of completeness.
	 */
	public record Evidence<O>(Attempt<O> attempt, boolean complete, List<MemberEvidence<O>> members,
			Map<ChunkPos, O> chunkOwners) {
		public Evidence {
			Objects.requireNonNull(attempt, "evidence attempt");
			members = List.copyOf(members);
			chunkOwners = Map.copyOf(chunkOwners);
		}
	}

	public static final class StagedMember {
		private final SnapshotEntityGraph.Member member;
		private final ChunkPos physicalChunk;
		private final CompoundTag data;

		private StagedMember(SnapshotEntityGraph.Member member, ChunkPos physicalChunk, CompoundTag ownedData) {
			this.member = member;
			this.physicalChunk = physicalChunk;
			this.data = ownedData;
		}

		public SnapshotEntityGraph.Member member() { return member; }
		public ChunkPos physicalChunk() { return physicalChunk; }
		public CompoundTag copyData() { return data.copy(); }
	}

	private final Attempt<O> attempt;
	private final List<StagedMember> members;
	private final Map<UUID, O> incomingFrom;

	private ClosedMountStagePlan(Attempt<O> attempt, List<StagedMember> members, Map<UUID, O> incomingFrom) {
		this.attempt = attempt;
		this.members = List.copyOf(members);
		this.incomingFrom = incomingFrom;
	}

	public Attempt<O> attempt() { return attempt; }
	/** Whole group in vehicle-first preorder, with siblings in saved passenger order. Not a native spawn order. */
	public List<StagedMember> members() { return members; }
	/** Actual source by incoming UUID; members already owned by the destination are omitted here. */
	public Map<UUID, O> incomingFrom() { return incomingFrom; }

	/**
	 * The caller must bind the already bounded graph to this exact destination attempt and establish its
	 * provenance and final-tick freshness. This method cannot establish those facts from detached data.
	 * CLOSED_MOUNT means the caller has independently established supported types/state and no leash,
	 * player or other external references. This is not native type, AI, collision or enrollment validation.
	 */
	public static <O> ClosedMountStagePlan<O> stage(SnapshotEntityGraph graph, Attempt<O> attempt, Evidence<O> view) {
		if (!view.complete() || !attempt.equals(view.attempt()) || !attempt.unit().equals(graph.unit())) {
			throw new IllegalArgumentException("incomplete or mismatched mount attempt evidence");
		}
		int count = view.members().size();
		if (count < 2 || count > graph.members(attempt.root()).size()) {
			throw new IllegalArgumentException("invalid mount member count");
		}
		var lead = graph.member(attempt.lead()).orElseThrow(() -> new IllegalArgumentException("missing mount lead"));
		if (!lead.capturedIn().equals(attempt.root()) || lead.vehicle().isPresent() || lead.passengers().isEmpty()) {
			throw new IllegalArgumentException("invalid mount lead or snapshot root");
		}
		var remaining = new HashMap<UUID, MemberEvidence<O>>();
		for (var row : view.members()) {
			if (row.scope() != Scope.CLOSED_MOUNT || remaining.putIfAbsent(row.uuid(), row) != null) {
				throw new IllegalArgumentException("out-of-scope or duplicate mount member evidence");
			}
		}

		var pending = new ArrayDeque<SnapshotEntityGraph.Member>();
		var ordered = new ArrayList<StagedMember>(count);
		var positions = new HashMap<UUID, EntityGroupMath.Position>();
		var currentOwners = new HashMap<UUID, O>();
		var riding = new ArrayList<EntityGroupMath.Riding>();
		pending.push(lead);
		while (!pending.isEmpty()) {
			var member = pending.pop();
			var evidence = remaining.remove(member.uuid());
			if (evidence == null || !member.type().equals(evidence.type())) {
				throw new IllegalArgumentException("missing or mismatched mount member evidence");
			}
			if (!"minecraft".equals(member.type().getNamespace())) {
				throw new IllegalArgumentException("non-vanilla mount member");
			}
			var data = graph.copyData(member.uuid()).orElseThrow();
			Position position = savedPosition(data);
			if (!position.equals(evidence.position())) throw new IllegalArgumentException("mount position mismatch");
			var horizontal = position.horizontal();
			ChunkPos physicalChunk = horizontal.chunk();
			if (!view.chunkOwners().containsKey(physicalChunk)) {
				throw new IllegalArgumentException("missing owner for a mount member's physical chunk");
			}
			ordered.add(new StagedMember(member, physicalChunk, data));
			positions.put(member.uuid(), horizontal);
			currentOwners.put(member.uuid(), evidence.currentOwner());
			var passengers = member.passengers();
			if (!passengers.isEmpty()) {
				if (passengers.size() > remaining.size() - pending.size()) {
					throw new IllegalArgumentException("missing mount passenger evidence");
				}
				riding.add(new EntityGroupMath.Riding(member.uuid(), passengers));
				for (UUID passenger : passengers.reversed()) pending.push(graph.member(passenger).orElseThrow());
			}
		}
		if (!remaining.isEmpty()) throw new IllegalArgumentException("extra mount member evidence");

		var topology = EntityGroupMath.resolve(positions, Set.of(), riding, List.of());
		var group = topology.groups().get(attempt.lead());
		if (topology.groups().size() != 1 || group == null || !group.chunk().equals(attempt.root())) {
			throw new IllegalArgumentException("mount lead position does not match the destination root");
		}
		var ownership = topology.ownership(view.chunkOwners()::get, currentOwners).get(group.lead());
		if (!attempt.destination().equals(ownership.destination())) {
			throw new IllegalArgumentException("destination does not own the lead's physical chunk");
		}
		return new ClosedMountStagePlan<>(attempt, ordered, ownership.incomingFrom());
	}

	private static Position savedPosition(CompoundTag data) {
		// These known non-mount fields contradict this narrow staging scope. Other external references
		// and unsupported state are ruled out by the independent member evidence, not guessed from NBT.
		if (data.contains("leash") || data.contains("Leash") || data.contains("target") || data.contains("Team")) {
			throw new IllegalArgumentException("snapshot mount data contains an out-of-scope field");
		}
		if (!(data.get("Pos") instanceof ListTag pos) || pos.size() != 3
			|| !(pos.get(0) instanceof DoubleTag x) || !(pos.get(1) instanceof DoubleTag y)
			|| !(pos.get(2) instanceof DoubleTag z)) {
			throw new IllegalArgumentException("invalid mount position");
		}
		return new Position(x.value(), y.value(), z.value());
	}
}
