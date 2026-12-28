package gladiatorsarius.coworld.common.types;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Exact membership in one dimension: the chunks, and the entity groups carried with them.
 *
 * <p>A riding/leash group is one transfer unit even when its members span differently owned chunks, so a unit can
 * name entity groups next to its chunks, and a unit that carries a group need carry no chunk of its own. A chunk
 * transfer without groups is unchanged, and this identity does not discover topology or grant ownership.
 */
public record TransferUnit(Identifier dimension, Set<ChunkPos> chunks, Set<UUID> entityGroups) {
	public TransferUnit {
		Objects.requireNonNull(dimension, "dimension");
		chunks = Set.copyOf(chunks);
		entityGroups = Set.copyOf(entityGroups);
		if (chunks.isEmpty() && entityGroups.isEmpty()) throw new IllegalArgumentException("empty transfer unit");
	}

	/** A unit that carries chunks only, which is every unit on a path that has no entity group. */
	public TransferUnit(Identifier dimension, Set<ChunkPos> chunks) {
		this(dimension, chunks, Set.of());
	}
}
