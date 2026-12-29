package gladiatorsarius.coworld.server.entity;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import gladiatorsarius.coworld.server.log.CoWorldLog;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;

/**
 * Temporary diagnosis for the leash a handover installs: logs what the level's own leash tick sees and leaves behind.
 *
 * <p>Nothing watches anything unless a game test asks, so the only cost on a real server is one empty-set read per
 * leashed entity tick. Delete this class, its mixin and the calls when the drop is explained.
 */
public final class LeashTickTrace {
	private static final Set<UUID> WATCHED = ConcurrentHashMap.newKeySet();

	private LeashTickTrace() {
	}

	public static void watch(UUID entity) {
		WATCHED.add(entity);
	}

	public static void before(Entity entity) {
		if (!WATCHED.contains(entity.getUUID())) return;
		var leashable = (Leashable) entity;
		var data = leashable.getLeashData();
		var holder = data == null ? null : data.leashHolder;
		CoWorldLog.info("[leash] before entity={} alive={} removed={} data={} holder={} holderAlive={} holderRemoved={}",
			entity.getUUID(), entity.isAlive(), entity.isRemoved(), data == null ? "none" : "holder",
			holder == null ? "none" : holder.getUUID(), holder != null && holder.isAlive(),
			holder != null && holder.isRemoved());
	}

	public static void after(Entity entity) {
		if (!WATCHED.contains(entity.getUUID())) return;
		var leashable = (Leashable) entity;
		var data = leashable.getLeashData();
		CoWorldLog.info("[leash] after entity={} data={} holder={}", entity.getUUID(),
			data == null ? "none" : "holder",
			data == null || data.leashHolder == null ? "none" : data.leashHolder.getUUID());
	}
}
