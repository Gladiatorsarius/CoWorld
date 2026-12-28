package gladiatorsarius.coworld.common.hash;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;

import java.util.Objects;

/**
 * One entity's complete transferable state as the bytes a group payload carries.
 *
 * <p>These are the same bytes a chunk snapshot holds for an entity: the canonical encoding of the compound
 * {@link EntityCapture#save} writes, which is the entity's full saved data with its links and its adapter overlay. A
 * group's members travel as their own payload, so the destination needs exactly this and nothing about the chunk the
 * member stood in.
 *
 * <p>This is a byte boundary, not an identity one: the member's UUID travels beside these bytes, never inside them.
 */
public final class EntityStateBytes {
	private EntityStateBytes() {
	}

	/** One entity's complete state. */
	public static byte[] capture(Entity entity) {
		Objects.requireNonNull(entity, "entity");
		var writer = new CanonicalWriter().rootCompound();
		CanonicalNbt.putAll(EntityCapture.save(entity), writer);
		return writer.end().toByteArray();
	}

	/** Read those bytes back into the compound the entity is created from. */
	public static CompoundTag decode(byte[] state, CanonicalReader.Limits limits) {
		Objects.requireNonNull(state, "state");
		Objects.requireNonNull(limits, "limits");
		return CanonicalReader.decodeRoot(state, limits);
	}
}
