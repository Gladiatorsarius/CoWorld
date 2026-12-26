package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.storage.TagValueInput;

import java.util.Arrays;
import java.util.UUID;

/** Native load and exact re-save of a captured, unmounted armor stand, without world registration. */
public final class SnapshotArmorStandRestore {
	private static final Identifier TYPE = Identifier.withDefaultNamespace("armor_stand");

	private SnapshotArmorStandRestore() {}

	/**
	 * The caller supplies a graph from the current bounded snapshot unit and a verified completed destination
	 * tick tail. Returns a level-bound object, not a spawned entity; vanilla construction still initializes
	 * object-local runtime state. The caller owns collision checks, attempt validation, and later registration.
	 */
	public static ArmorStand stage(SnapshotEntityGraph graph, ChunkPos capturedIn, UUID expectedUuid, ServerLevel level) {
		if (!level.getServer().isSameThread() || level.isHandlingTick()) {
			throw new IllegalStateException("entity staging is not on the destination server thread outside level handling");
		}
		if (!level.dimension().identifier().equals(graph.unit().dimension())) {
			throw new IllegalArgumentException("snapshot entity dimension mismatch");
		}
		var member = graph.member(expectedUuid).filter(row -> row.capturedIn().equals(capturedIn))
			.orElseThrow(() -> new IllegalArgumentException("snapshot entity not in expected root"));
		if (!member.type().equals(TYPE) || member.vehicle().isPresent() || !member.passengers().isEmpty()) {
			throw new IllegalArgumentException("only unmounted armor stands are staged");
		}
		var data = graph.copyData(expectedUuid).orElseThrow();
		checkStandaloneData(data, capturedIn);
		var problems = new ProblemReporter.Collector();
		var loaded = EntityType.create(EntityTypes.ARMOR_STAND,
			TagValueInput.create(problems, level.registryAccess(), data.copy()), level, EntitySpawnReason.LOAD);
		if (!problems.isEmpty() || !(loaded.orElse(null) instanceof ArmorStand armorStand)
			|| armorStand.getType() != EntityTypes.ARMOR_STAND || armorStand.level() != level
			|| !armorStand.getUUID().equals(expectedUuid) || armorStand.isRemoved()
			|| !ChunkPos.containing(BlockPos.containing(armorStand.position())).equals(capturedIn)) {
			throw new IllegalArgumentException("could not load detached snapshot armor stand");
		}
		EntityCapture.restoreOverlay(data, armorStand, uuid -> null);
		if (!Arrays.equals(canonical(data), canonical(EntityCapture.save(armorStand)))) {
			throw new IllegalArgumentException("snapshot armor stand data changed on native round trip");
		}
		return armorStand;
	}

	static void checkStandaloneData(CompoundTag data, ChunkPos expected) {
		// Entity.load can mutate destination scoreboard membership from this input-only field.
		if (data.contains("Team")) throw new IllegalArgumentException("snapshot armor stand contains a load-only team field");
		if (!(data.get("Pos") instanceof ListTag position) || position.size() != 3
			|| !(position.get(0) instanceof DoubleTag x) || !(position.get(1) instanceof DoubleTag y)
			|| !(position.get(2) instanceof DoubleTag z) || !Double.isFinite(x.value())
			|| !Double.isFinite(y.value()) || !Double.isFinite(z.value())
			|| !ChunkPos.containing(BlockPos.containing(x.value(), y.value(), z.value())).equals(expected)) {
			throw new IllegalArgumentException("invalid standalone snapshot entity position");
		}
		EntityCapture.readSavedRotation(data);
		EntityCapture.readOverlay(data);
	}

	private static byte[] canonical(CompoundTag data) {
		var writer = new CanonicalWriter().rootCompound();
		CanonicalNbt.putAll(data, writer);
		return writer.end().toByteArray();
	}
}
