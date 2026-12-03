package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.hash.AdapterAccessor.FieldAccessor;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.storage.TagValueOutput;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Streams the {@code entities} root list, per adapter.md. The caller supplies one complete
 * riding/leash group; this class only saves, overlays and sorts it by unsigned UUID.
 */
public final class EntityCapture {
	static final int SITE = 7;
	static final Comparator<UUID> UNSIGNED_UUID = (left, right) -> {
		int byMost = Long.compareUnsigned(left.getMostSignificantBits(), right.getMostSignificantBits());
		return byMost != 0 ? byMost
			: Long.compareUnsigned(left.getLeastSignificantBits(), right.getLeastSignificantBits());
	};

	private static FieldAccessor firstTick;
	private static volatile boolean verified;

	private EntityCapture() {
	}

	public static synchronized void verify() throws AdapterAccessor.Mismatch {
		if (verified) return;
		firstTick = AdapterAccessor.field(SITE, Entity.class, "firstTick", boolean.class);
		verified = true;
	}

	public static void capture(Collection<? extends Entity> entities, CanonicalWriter writer) {
		ensureVerified();
		List<Entity> sorted = new ArrayList<>(entities);
		sorted.sort(Comparator.comparing(Entity::getUUID, UNSIGNED_UUID));
		writer.beginList("entities");
		for (Entity entity : sorted) {
			writeEntry(writer, entity.getUUID(), save(entity));
		}
		writer.end();
	}

	static CompoundTag save(Entity entity) {
		ProblemReporter.Collector problems = new ProblemReporter.Collector();
		TagValueOutput output = TagValueOutput.createWithContext(problems,
			entity.level().registryAccess());
		if (!entity.saveAsPassenger(output)) {
			throw new IllegalStateException("entity not saveable");
		}
		if (!problems.isEmpty()) throw new IllegalStateException("entity save problems");
		CompoundTag data = output.buildResult();
		writeOverlay(data, captureOverlay(entity));
		return data;
	}

	static void writeEntry(CanonicalWriter writer, UUID uuid, CompoundTag data) {
		writer.addCompound();
		writer.putUuid("uuid", uuid);
		CanonicalNbt.put("data", data, writer);
		writer.end();
	}

	static void writeOverlay(CompoundTag data, Overlay overlay) {
		data.putInt("tick_count", overlay.tickCount());
		data.putFloat("x_rot_o", overlay.xRotO());
		data.putFloat("y_rot_o", overlay.yRotO());
		data.putFloat("move_dist", overlay.moveDist());
		data.putBoolean("horizontal_collision", overlay.horizontalCollision());
		data.putBoolean("vertical_collision", overlay.verticalCollision());
		data.putBoolean("vertical_collision_below", overlay.verticalCollisionBelow());
		data.putBoolean("minor_horizontal_collision", overlay.minorHorizontalCollision());
		data.putBoolean("first_tick", overlay.firstTick());
		CompoundTag random = new CompoundTag();
		overlay.random().writeTo(random);
		data.put("random", random);
	}

	static Overlay readOverlay(CompoundTag data) {
		return new Overlay(
			data.getInt("tick_count").orElseThrow(() -> missing("tick_count")),
			data.getFloat("x_rot_o").orElseThrow(() -> missing("x_rot_o")),
			data.getFloat("y_rot_o").orElseThrow(() -> missing("y_rot_o")),
			data.getFloat("move_dist").orElseThrow(() -> missing("move_dist")),
			data.getBoolean("horizontal_collision").orElseThrow(() -> missing("horizontal_collision")),
			data.getBoolean("vertical_collision").orElseThrow(() -> missing("vertical_collision")),
			data.getBoolean("vertical_collision_below")
				.orElseThrow(() -> missing("vertical_collision_below")),
			data.getBoolean("minor_horizontal_collision")
				.orElseThrow(() -> missing("minor_horizontal_collision")),
			data.getBoolean("first_tick").orElseThrow(() -> missing("first_tick")),
			RngCapture.State.read(data.getCompound("random").orElseThrow(() -> missing("random"))));
	}

	static void restoreOverlay(CompoundTag data, Entity entity) {
		ensureVerified();
		Overlay overlay = readOverlay(data);
		entity.tickCount = overlay.tickCount();
		entity.xRotO = overlay.xRotO();
		entity.yRotO = overlay.yRotO();
		entity.moveDist = overlay.moveDist();
		entity.horizontalCollision = overlay.horizontalCollision();
		entity.verticalCollision = overlay.verticalCollision();
		entity.verticalCollisionBelow = overlay.verticalCollisionBelow();
		entity.minorHorizontalCollision = overlay.minorHorizontalCollision();
		firstTick.set(entity, overlay.firstTick());
		RngCapture.restore(entity.getRandom(), overlay.random());
	}

	private static Overlay captureOverlay(Entity entity) {
		RngCapture.State random = RngCapture.capture(entity.getRandom())
			.orElseThrow(() -> new IllegalStateException("unknown entity random"));
		return new Overlay(entity.tickCount, entity.xRotO, entity.yRotO, entity.moveDist,
			entity.horizontalCollision, entity.verticalCollision, entity.verticalCollisionBelow,
			entity.minorHorizontalCollision, (boolean) firstTick.get(entity), random);
	}

	private static IllegalStateException missing(String field) {
		return new IllegalStateException("missing entity overlay " + field);
	}

	private static void ensureVerified() {
		if (verified) return;
		try {
			verify();
		} catch (AdapterAccessor.Mismatch mismatch) {
			throw new IllegalStateException("accessor mismatch site=" + mismatch.site()
				+ " target=" + mismatch.target() + " member=" + mismatch.member(), mismatch);
		}
	}

	record Overlay(int tickCount, float xRotO, float yRotO, float moveDist,
				   boolean horizontalCollision, boolean verticalCollision,
				   boolean verticalCollisionBelow, boolean minorHorizontalCollision,
				   boolean firstTick, RngCapture.State random) {
	}
}
