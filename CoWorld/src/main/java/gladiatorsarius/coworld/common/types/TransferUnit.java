package gladiatorsarius.coworld.common.types;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.Objects;
import java.util.Set;

/** Exact membership in one dimension. This identity does not discover topology or grant ownership. */
public record TransferUnit(Identifier dimension, Set<ChunkPos> chunks) {
	public TransferUnit {
		Objects.requireNonNull(dimension, "dimension");
		chunks = Set.copyOf(chunks);
		if (chunks.isEmpty()) throw new IllegalArgumentException("empty transfer unit");
	}
}
