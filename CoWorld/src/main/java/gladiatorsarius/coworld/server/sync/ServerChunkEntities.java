package gladiatorsarius.coworld.server.sync;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

/**
 * The entities that belong to one chunk at the captured boundary.
 *
 * <p>A chunk's entities are not listed by the chunk, so the query is a full-height box over the chunk's own bounds and
 * then exact membership by each entity's own chunk position: the box is a prefilter, and an entity standing just over
 * the edge is not captured here. An entity whose position is exactly on the far edge belongs to the next chunk, which
 * is what {@link ChunkPos} of its block position says.
 *
 * <p>Players are included when they are in the chunk, because a snapshot that dropped them would lose state the
 * receiver needs; a passenger is captured with the vehicle it rides, since both are entities in the same chunk unless
 * the vehicle straddles the edge, in which case each is captured where its own position puts it.
 *
 * <p>Server thread only. This reads loaded entities and nothing else; it does not prove that every entity of the chunk
 * is loaded, so a caller that needs that guarantee must establish it before capturing.
 */
public final class ServerChunkEntities implements ServerChunkCaptures.Entities {
	@Override
	public List<? extends Entity> entities(ServerLevel level, ChunkPos position) {
		var box = new AABB(position.getMinBlockX(), level.getMinY(), position.getMinBlockZ(),
			position.getMaxBlockX() + 1.0, level.getMaxY() + 1.0, position.getMaxBlockZ() + 1.0);
		var members = new ArrayList<Entity>();
		for (Entity entity : level.getEntities((Entity) null, box, entity -> true)) {
			var at = entity.blockPosition();
			if ((at.getX() >> 4) == position.x() && (at.getZ() >> 4) == position.z()) members.add(entity);
		}
		return List.copyOf(members);
	}
}
