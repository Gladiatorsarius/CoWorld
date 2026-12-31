package gladiatorsarius.coworld.server.sync;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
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
 * <p>Players are not part of a chunk's entity set. A player is not saved with the chunk - vanilla's own save writes no
 * player there, and the adapter's entity graph declines player rows - so a chunk that held one could never be captured
 * at all: the capture refused the whole chunk, and a claim that handed a session its own player's chunk could never be
 * prepared. A player's state travels with the player, through the border and handover path, never with the chunk it
 * happens to stand in. A passenger is captured with the vehicle it rides, since both are entities in the same chunk
 * unless the vehicle straddles the edge, in which case each is captured where its own position puts it.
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
		for (Entity entity : level.getEntities((Entity) null, box, entity -> !(entity instanceof Player))) {
			var at = entity.blockPosition();
			if ((at.getX() >> 4) == position.x() && (at.getZ() >> 4) == position.z()) members.add(entity);
		}
		return List.copyOf(members);
	}
}
