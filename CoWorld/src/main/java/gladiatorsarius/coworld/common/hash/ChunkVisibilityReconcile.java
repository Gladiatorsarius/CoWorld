package gladiatorsarius.coworld.common.hash;

import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.world.level.ChunkPos;

/**
 * Brings a chunk's entity visibility in the level's entity manager up to the status the chunk itself already reports.
 *
 * <p>An install adds entities to a chunk and then reads them back through {@code level.getEntity}. The two sides of
 * that read are not updated together. A chunk reports its full status from its holder's ticket level the moment the
 * promotion runs, while the entity manager learns the same status from a notification the promotion only queues on a
 * later main-thread task, and that notification is dropped when another promotion or a demotion supersedes it. An
 * entity added inside that window goes into a section created from the manager's older visibility, so the level holds
 * it, the chunk is entity ticking, and {@code level.getEntity} cannot find it, for as long as no further status
 * notification arrives for that chunk.
 *
 * <p>This is the manager's own status entry point, applied to the status the chunk reports now, so the manager and the
 * chunk agree before anything is added. Implemented by the mixin on the level; absent on a level that is not a
 * {@code ServerLevel}, which is why the cast is asked for rather than assumed.
 */
public interface ChunkVisibilityReconcile {
	/** Applies {@code status} to the chunk's entity sections and to the manager's own record of the chunk. */
	void coworld$reconcileChunkVisibility(ChunkPos position, FullChunkStatus status);

	/**
	 * Test-only: hides a chunk from the entity manager, which unloads the entities it holds, so a game test can put a
	 * chunk in the state an install has to wait for. There is no production caller: an install never hides a chunk, and
	 * the name says which caller the entry exists for. The level's own next status notification makes the chunk visible
	 * again, so the state lasts exactly as long as the test holds it.
	 */
	void coworld$hideChunkForTest(ChunkPos position);
}
