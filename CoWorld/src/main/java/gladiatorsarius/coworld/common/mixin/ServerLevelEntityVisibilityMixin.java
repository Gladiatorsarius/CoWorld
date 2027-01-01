package gladiatorsarius.coworld.common.mixin;

import gladiatorsarius.coworld.common.hash.ChunkVisibilityReconcile;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Exposes the level entity manager's own chunk-status entry point, so an install can make the manager's visibility for
 * a chunk agree with the status the chunk already reports before it adds entities there.
 *
 * <p>Only that one call is exposed: the manager is not handed out, and nothing here reads its internals. The call is
 * the same one the engine makes when a chunk's full status changes, so an install that makes it does nothing the
 * engine would not have done at its next status notification - it only does it now, at the paused tail where the
 * entities are added, which is the one moment the difference matters.
 */
@Mixin(ServerLevel.class)
public abstract class ServerLevelEntityVisibilityMixin implements ChunkVisibilityReconcile {
	@Shadow
	@Final
	private PersistentEntitySectionManager<Entity> entityManager;

	@Override
	public void coworld$reconcileChunkVisibility(ChunkPos position, FullChunkStatus status) {
		entityManager.updateChunkStatus(position, status);
	}

	@Override
	public void coworld$hideChunkForTest(ChunkPos position) {
		// The manager's own visibility entry point with the lowest status: the chunk's entities leave the manager,
		// which is the state a game test needs and the state an install has to wait for.
		entityManager.updateChunkStatus(position, net.minecraft.world.level.entity.Visibility.HIDDEN);
	}
}
