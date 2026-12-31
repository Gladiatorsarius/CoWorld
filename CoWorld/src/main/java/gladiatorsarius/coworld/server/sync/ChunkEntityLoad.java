package gladiatorsarius.coworld.server.sync;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

import java.util.Objects;

/**
 * Whether a chunk's own entities are still on their way into the level, which is a wait an install has to take
 * before it replaces the chunk's entity set.
 *
 * <p>The entity replace reads the level to decide which members leave, so a chunk whose saved members are still
 * unloaded looks like a chunk that holds nothing: the install then adds the snapshot's members beside copies of the
 * destination's own, and the verification refuses the chunk for a count it created itself (run 53043957112:
 * {@code count expected=1 captured=16}, 510 item entities the scan never saw). The same ordering shows up in runs
 * that pass as {@code UUID of added entity already exists} warnings, one per identity, when the engine loads a saved
 * member after the install placed its own.
 *
 * <p>Both halves of the question matter, which is why this is one place rather than two conditions. A chunk the
 * engine has not promoted to entity ticking cannot load anything, and waiting for it forever is a deadlock: a held
 * chunk in a test level with no player near it never gets there (run 53053923790,
 * {@code snapshot_general_install_game_test_the_snapshot_replaces_the_chunk_entities}: the install never reached a
 * verdict). A snapshot that carries no entities cannot create the duplicate either, because there is nothing to add
 * beside the destination's copies. So the wait is owed only when the chunk is not entity-loaded and the snapshot
 * itself carries members.
 *
 * <p>The install and the hand-back member install ask the same question here, so a fix to the ordering rule is one
 * edit rather than two that can drift apart.
 */
public final class ChunkEntityLoad {
	private ChunkEntityLoad() {
	}

	/**
	 * Whether an install into this chunk has to wait for the chunk's entities before it replaces them.
	 *
	 * @param level the level the install writes into
	 * @param position the chunk the install names
	 * @param snapshotRoot the decoded snapshot the install would write, whose {@code entities} list is the members it
	 *                     carries
	 */
	public static boolean pending(ServerLevel level, ChunkPos position, CompoundTag snapshotRoot) {
		Objects.requireNonNull(level, "level");
		Objects.requireNonNull(position, "position");
		Objects.requireNonNull(snapshotRoot, "snapshotRoot");
		if (level.areEntitiesLoaded(position.pack())) return false;
		return snapshotRoot.getList("entities").map(members -> !members.isEmpty()).orElse(false);
	}
}
