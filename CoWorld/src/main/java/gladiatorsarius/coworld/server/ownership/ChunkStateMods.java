package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.server.config.ModStateDomains;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;

import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Which mods own state in one chunk, answered without walking every block.
 *
 * <p>handover.md pins a chunk whose required behaviour is unknown, and {@link ModStateDomains} holds what each mod
 * declared. The join between them is this: a chunk's blocks, block entities and entities name namespaces, and a
 * namespace nobody declared is unknown. Walking a chunk's 98k block positions every round would be a per-tick cost
 * the design does not allow, so the block question is asked of the palette instead: does this chunk hold any block
 * whose namespace is neither vanilla, CoWorld, nor a declared mod? That is one palette probe per section, and the
 * declared mods are then checked one probe each.
 *
 * <p>The answer is a {@link ModStateDomains.Verdict}: a chunk may move, or it pins with the reason. Nothing here
 * moves, reserves or offers anything.
 *
 * <p>Server thread only, like the level it reads.
 */
public final class ChunkStateMods {
	/** The namespaces CoWorld knows without a declaration, matching {@link ModStateDomains}. */
	private static final Set<String> KNOWN = Set.of("minecraft", "coworld");

	private ChunkStateMods() {
	}

	/**
	 * The answer for one chunk. An unloaded chunk has no state to move here and is answered as vanilla, because the
	 * caller only reaches this for chunks it is about to consider.
	 */
	public static ModStateDomains.Verdict answer(ServerLevel level, ChunkPos position, ModStateDomains domains) {
		Objects.requireNonNull(level, "level");
		Objects.requireNonNull(position, "position");
		Objects.requireNonNull(domains, "domains");
		if (domains.failure().isPresent()) return domains.answerFor(Set.of());
		LevelChunk chunk = level.getChunkSource().getChunkNow(position.x(), position.z());
		if (chunk == null) return domains.answerFor(Set.of("minecraft"));
		var declared = domains.mods();
		var known = new LinkedHashSet<>(KNOWN);
		known.addAll(declared);
		if (anyBlockNamespace(chunk, namespace -> !known.contains(namespace))) {
			return domains.answerFor(Set.of("undeclared"));
		}
		var present = presentNamespaces(level, chunk, position);
		for (var modId : declared) {
			if (present.contains(modId) || anyBlockNamespace(chunk, modId::equals)) {
				var verdict = domains.answerFor(Set.of(modId));
				if (!verdict.transferable() || verdict.serverOwned()) return verdict;
			}
		}
		return domains.answerFor(Set.of("minecraft"));
	}

	/**
	 * The namespaces of the block entities and entities this chunk holds, collected in one pass so a chunk with many
	 * declared mods costs one entity query rather than one per mod.
	 */
	public static Set<String> presentNamespaces(ServerLevel level, LevelChunk chunk, ChunkPos position) {
		var namespaces = new LinkedHashSet<String>();
		for (var blockEntity : chunk.getBlockEntities().values()) {
			var key = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(blockEntity.getType());
			if (key != null) namespaces.add(key.getNamespace());
		}
		var bounds = new AABB(position.getMinBlockX(), level.getMinY(), position.getMinBlockZ(),
			position.getMaxBlockX() + 1, level.getMaxY() + 1, position.getMaxBlockZ() + 1);
		for (Entity entity : level.getEntitiesOfClass(Entity.class, bounds)) {
			var key = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
			if (key != null) namespaces.add(key.getNamespace());
		}
		return namespaces;
	}

	/** Whether this chunk holds a block, block entity or entity from one mod. */
	public static boolean holds(ServerLevel level, LevelChunk chunk, ChunkPos position, String modId) {
		Objects.requireNonNull(modId, "modId");
		if (anyBlockNamespace(chunk, modId::equals)) return true;
		return presentNamespaces(level, chunk, position).contains(modId);
	}

	/** One palette probe per section: does this chunk hold a block whose namespace matches the test? */
	private static boolean anyBlockNamespace(LevelChunk chunk, java.util.function.Predicate<String> test) {
		for (var section : chunk.getSections()) {
			if (section == null || section.hasOnlyAir()) continue;
			if (section.getStates().maybeHas(state -> {
				var key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
				return key != null && test.test(key.getNamespace());
			})) {
				return true;
			}
		}
		return false;
	}
}
