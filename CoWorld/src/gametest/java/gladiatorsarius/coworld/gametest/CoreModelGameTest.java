package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.sync.RuntimeArtifactSelection;
import gladiatorsarius.coworld.server.sync.ServerChunkEntities;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.ChunkPos;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/**
 * Two rows of the core model and of the syncing order, asked of the running server.
 *
 * <p>The membership rule is stated in chunks, so only a live level can be asked where a real entity at a real position
 * belongs: {@code floor(x/16)}, a chunk including its lower boundary and excluding its upper one, and the entity's own
 * position deciding rather than its box. The runtime artifact is the jar this server was launched from, which no
 * fixture can supply.
 */
public final class CoreModelGameTest {
	@GameTest(maxTicks = 200)
	public void anEntityBelongsToTheChunkItsOwnPositionFloorsInto(GameTestHelper helper) {
		var level = helper.getLevel();
		var base = helper.absolutePos(new BlockPos(2, 3, 2));
		// A chunk edge in this structure's own neighbourhood, so every chunk the test asks about is loaded here.
		int chunkX = base.getX() >> 4;
		int edge = chunkX * 16;
		int chunkZ = base.getZ() >> 4;
		double z = chunkZ * 16 + 8.5;
		for (int x = chunkX - 1; x <= chunkX + 1; x++) {
			level.getChunk(x, chunkZ);
		}
		var westOfTheEdge = spawnAt(level, edge - 0.5, base.getY(), z);
		var onTheLowerBoundary = spawnAt(level, edge, base.getY(), z);
		var insideTheUpperBoundary = spawnAt(level, edge + 15.99, base.getY(), z);
		var onTheUpperBoundary = spawnAt(level, edge + 16.0, base.getY(), z);
		var membership = new ServerChunkEntities();

		var west = membership.entities(level, new ChunkPos(chunkX - 1, chunkZ));
		var own = membership.entities(level, new ChunkPos(chunkX, chunkZ));
		var east = membership.entities(level, new ChunkPos(chunkX + 1, chunkZ));

		helper.assertTrue(holds(west, westOfTheEdge),
			"a position just west of the edge is not in the chunk before it: " + uuids(west));
		helper.assertTrue(holds(own, onTheLowerBoundary),
			"a position exactly on the edge is not in the chunk whose lower boundary it is: " + uuids(own));
		helper.assertTrue(holds(own, insideTheUpperBoundary),
			"a position of edge+15.99 is not in the same chunk, so the upper boundary is not excluded: " + uuids(own));
		helper.assertTrue(holds(east, onTheUpperBoundary),
			"a position of edge+16.0 is not in the next chunk, so the lower boundary is not included: " + uuids(east));
		helper.succeed();
	}

	@GameTest
	public void theRuntimeArtifactIsTheOneThisServerRuns(GameTestHelper helper) {
		var minecraft = FabricLoader.getInstance().getModContainer("minecraft").orElse(null);
		helper.assertTrue(minecraft != null, "the running server has no minecraft mod container");
		String version = minecraft.getMetadata().getVersion().getFriendlyString();
		Path selected;
		try {
			selected = RuntimeArtifactSelection.select(minecraft.getOrigin().getPaths(), version);
		} catch (Exception refused) {
			throw helper.assertionException("the server's own runtime artifact was not selected: " + refused);
		}
		helper.assertTrue(Files.isRegularFile(selected), "the selected runtime artifact is not a file: " + selected);
		helper.assertTrue(sizeOf(selected) > 0, "the selected runtime artifact is empty: " + selected);
		helper.succeed();
	}

	private static long sizeOf(Path file) {
		try {
			return Files.size(file);
		} catch (java.io.IOException unreadable) {
			return -1L;
		}
	}

	private static UUID spawnAt(net.minecraft.server.level.ServerLevel level, double x, int y, double z) {
		var entity = EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.STRUCTURE);
		if (entity == null) throw new IllegalStateException("could not create the entity");
		entity.setPos(x, y, z);
		if (!level.addFreshEntity(entity)) throw new IllegalStateException("the level refused the entity");
		return entity.getUUID();
	}

	private static boolean holds(java.util.List<? extends net.minecraft.world.entity.Entity> entities, UUID id) {
		return entities.stream().anyMatch(entity -> entity.getUUID().equals(id));
	}

	private static java.util.List<UUID> uuids(java.util.List<? extends net.minecraft.world.entity.Entity> entities) {
		return entities.stream().map(net.minecraft.world.entity.Entity::getUUID).toList();
	}
}
