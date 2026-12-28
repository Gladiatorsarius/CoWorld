package gladiatorsarius.coworld.server.entity;

import gladiatorsarius.coworld.common.hash.EntityStateBytes;
import net.minecraft.server.level.ServerLevel;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The source level's answer to "what is this member's complete state".
 *
 * <p>A member the level no longer holds answers empty, which the producer turns into a refusal of the whole group: a
 * group sent short would install a destination that is neither the old authority nor the new one. Server thread only.
 */
public final class ServerEntityStates implements EntityGroupStateProducer.States {
	private final ServerLevel level;

	public ServerEntityStates(ServerLevel level) {
		this.level = Objects.requireNonNull(level, "level");
	}

	@Override
	public Optional<byte[]> state(UUID member) {
		Objects.requireNonNull(member, "member");
		var entity = level.getEntity(member);
		if (entity == null || entity.isRemoved()) return Optional.empty();
		return Optional.of(EntityStateBytes.capture(entity));
	}
}
