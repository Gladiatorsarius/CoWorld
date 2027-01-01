package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.gametest.support.GameTestCapture;
import gladiatorsarius.coworld.gametest.support.SnapshotTails;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.sync.ChunkSnapshotSender;
import gladiatorsarius.coworld.server.sync.ServerChunkCaptures;
import gladiatorsarius.coworld.server.sync.ServerChunkRandoms;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;

import net.minecraft.world.level.ChunkPos;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static gladiatorsarius.coworld.gametest.support.CaseFixtures.*;

/**
 * The real server's own chunk capture, at a completed tick, against a live level.
 *
 * <p>A unit test cannot reach this: the capture reads a loaded chunk, and it refuses while the level is handling a tick,
 * so every case runs inside the end-of-tick event.
 */
public final class ChunkSnapshotCaptureGameTest {
	private static final CanonicalReader.Limits LIMITS = CanonicalReader.SNAPSHOT_LIMITS;
	/**
	 * The window a case waits in for a tail its captures are readable at. A quiet tail is what the case needs and the
	 * batch decides how often one comes, so the window is the case's own rather than the framework's default.
	 */
	private static final int WINDOW_TICKS = 200;

	@GameTest(maxTicks = WINDOW_TICKS)
	public void twoCapturesAtTheSameTickAreIdentical(GameTestHelper helper) {
		var position = helper.absolutePos(new BlockPos(0, 1, 0));
		var chunkPos = new ChunkPos(position.getX() >> 4, position.getZ() >> 4);
		var result = new AtomicReference<String>("no quiet tail was reached");
		// A capture may decline for a reason that has nothing to do with this test: the neighbor-update queue is
		// level-global, the light engine publishes on its own thread, and every case in a batch shares the level. So the
		// step opens at a tail those two guards are clear at (SnapshotTails), and a capture that still declines there -
		// a chunk the level is done with, a boundary that no longer matches - is one it answers by asking again, the way
		// a live sender does, and names if it never finds a tail where both are readable.
		var probe = SnapshotTails.open(helper.getLevel(), WINDOW_TICKS, level -> {
			try {
				var chunk = new ChunkHashComparer.ChunkKey(level.dimension().identifier(), chunkPos);
				var randoms = new ServerChunkRandoms(ignored -> seed(9L));
				var captures = new ServerChunkCaptures(dimension -> level, (at, pos) -> List.of(), randoms, LIMITS);
				var boundary = new ChunkSnapshotSender.Boundary(level.getGameTime(), 1L, 0L);
				var first = captures.capture(chunk, boundary);
				if (first.bytes().isEmpty()) {
					result.set("the first capture declined at tick " + boundary.completedTick() + ": "
						+ GameTestCapture.whyDeclined(first));
					return false;
				}
				var second = captures.capture(chunk, boundary);
				if (second.bytes().isEmpty()) {
					result.set("the second capture declined at tick " + boundary.completedTick() + ": "
						+ GameTestCapture.whyDeclined(second));
					return false;
				}
				result.set(java.util.Arrays.equals(GameTestCapture.bytesOrDecline(first),
					GameTestCapture.bytesOrDecline(second)) ? "same" : "different");
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
			return true;
		});

		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue("same".equals(result.get()),
				"capture was not repeatable: " + result.get());
		});
	}

	@GameTest(maxTicks = WINDOW_TICKS)
	public void anUnloadedChunkIsNotCaptured(GameTestHelper helper) {
		var result = new AtomicReference<String>("no quiet tail was reached");
		var probe = SnapshotTails.open(helper.getLevel(), WINDOW_TICKS, level -> {
			try {
				var chunk = new ChunkHashComparer.ChunkKey(level.dimension().identifier(), new ChunkPos(9_000, 9_000));
				var randoms = new ServerChunkRandoms(ignored -> seed(9L));
				var captures = new ServerChunkCaptures(dimension -> level, (at, pos) -> List.of(), randoms, LIMITS);
				var captured = captures.capture(chunk,
					new ChunkSnapshotSender.Boundary(level.getGameTime(), 1L, 0L));
				result.set(captured.bytes().isEmpty() ? "empty: " + GameTestCapture.whyDeclined(captured)
					: "captured");
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
			return true;
		});

		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue(result.get().startsWith("empty"),
				"an unloaded chunk was captured: " + result.get());
		});
	}

	/**
	 * A mob's captured attribute map is its type's full set with the entity's own bases, and reading it materializes
	 * nothing.
	 *
	 * <p>Vanilla writes only the attribute instances that exist, and an instance appears when something first reads
	 * that attribute, so the same mob serialized apart depending on what it had done: run 53124710495 refused a chunk
	 * for {@code attributes[minecraft:movement_speed] expected=absent captured={base:0.23}}, the type's own default on
	 * the copy an install had created and that had since ticked. The capture writes the whole set now, and this proves
	 * the live path does it: a zombie spawned on this tail has read almost none of its attributes, its row still states
	 * all of them, each base is the one the entity reports, the modifier the case adds travels with its attribute, and
	 * the entity's own instance map is the same size after the capture as before it.
	 */
	@GameTest(maxTicks = WINDOW_TICKS)
	public void aCapturedMobsAttributeMapIsItsTypesFullSet(GameTestHelper helper) {
		var position = helper.absolutePos(new BlockPos(0, 1, 0));
		var chunkPos = new ChunkPos(position.getX() >> 4, position.getZ() >> 4);
		var result = new AtomicReference<String>("no quiet tail was reached");
		var mob = new AtomicReference<Entity>();
		var probe = SnapshotTails.open(helper.getLevel(), WINDOW_TICKS, level -> {
			try {
				var standing = mob.updateAndGet(known -> known != null && !known.isRemoved() ? known : spawn(level, chunkPos));
				if (standing == null) {
					result.set("this level took no zombie");
					return true;
				}
				var chunk = new ChunkHashComparer.ChunkKey(level.dimension().identifier(), chunkPos);
				var randoms = new ServerChunkRandoms(ignored -> seed(9L));
				var captures = new ServerChunkCaptures(dimension -> level, (at, pos) -> List.of(standing), randoms,
					LIMITS);
				int instancesBefore = ((LivingEntity) standing).getAttributes().pack().size();
				var captured = captures.capture(chunk,
					new ChunkSnapshotSender.Boundary(level.getGameTime(), 1L, 0L));
				int instancesAfter = ((LivingEntity) standing).getAttributes().pack().size();
				if (captured.bytes().isEmpty()) {
					result.set("the capture declined at tick " + level.getGameTime() + ": "
						+ GameTestCapture.whyDeclined(captured));
					return false;
				}
				result.set(attributes(CanonicalReader.decodeRoot(GameTestCapture.bytesOrDecline(captured), LIMITS),
					standing, instancesBefore, instancesAfter));
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
			return true;
		});

		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue("full".equals(result.get()),
				"the captured attribute map is not the type's full set: " + result.get());
		});
	}

	/** A zombie standing in the chunk, carrying one permanent modifier, or null when this level will not take one. */
	private static Entity spawn(ServerLevel level, ChunkPos chunk) {
		var zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.STRUCTURE);
		if (zombie == null) return null;
		zombie.setPos(chunk.getMinBlockX() + 6.5, 4.0, chunk.getMinBlockZ() + 6.5);
		level.addFreshEntity(zombie);
		if (zombie instanceof LivingEntity living) {
			// One permanent modifier, so the capture has to carry state that lives on an instance rather than on the
			// type. Permanent and not transient: `AttributeInstance.pack` writes only the permanent ones, so a transient
			// modifier never reaches the saved rows and a case built on one would assert something vanilla does not do.
			living.getAttributes().getInstance(Attributes.MOVEMENT_SPEED).addPermanentModifier(
				new AttributeModifier(Identifier.fromNamespaceAndPath("coworld", "test_slowdown"), -0.1,
					AttributeModifier.Operation.ADD_VALUE));
		}
		return zombie;
	}

	/**
	 * {@code full} when the snapshot's one entity row states exactly the attributes the type declares, each at the base
	 * the entity reports, carrying the case's modifier, and the entity's own instance map did not grow across the
	 * capture; else what the row stated instead.
	 */
	private static String attributes(CompoundTag root, Entity mob, int instancesBefore, int instancesAfter) {
		if (instancesAfter != instancesBefore) {
			return "the capture materialized " + (instancesAfter - instancesBefore) + " attribute instance(s)";
		}
		var rows = root.getList("entities").orElse(null);
		if (rows == null || rows.size() == 0) return "the snapshot carries no entity row";
		var data = rows.getCompound(0).orElse(null);
		if (data == null) return "the entity row carries no data compound";
		if (!(data.get("attributes") instanceof ListTag attributes)) return "the row states no attribute map";
		var bases = new java.util.TreeMap<String, Double>();
		var modifierIds = new java.util.TreeSet<String>();
		for (Tag row : attributes) {
			if (!(row instanceof CompoundTag attribute) || !(attribute.get("id") instanceof StringTag id)
				|| !(attribute.get("base") instanceof NumericTag base)) {
				return "a row is not an attribute: " + row;
			}
			bases.put(id.value(), base.doubleValue());
			if (attribute.get("modifiers") instanceof ListTag modifiers) {
				for (Tag modifier : modifiers) {
					if (modifier instanceof CompoundTag entry && entry.get("id") instanceof StringTag modifierId) {
						modifierIds.add(modifierId.value());
					}
				}
			}
		}
		var living = (LivingEntity) mob;
		// The zombie's own type: this case spawned it, so the supplier is the one the type declares.
		var declared = DefaultAttributes.getSupplier(EntityTypes.ZOMBIE);
		var expected = new java.util.TreeMap<String, Double>();
		for (var attribute : BuiltInRegistries.ATTRIBUTE.stream().toList()) {
			var holder = BuiltInRegistries.ATTRIBUTE.wrapAsHolder(attribute);
			if (!declared.hasAttribute(holder)) continue;
			expected.put(BuiltInRegistries.ATTRIBUTE.getKey(attribute).toString(),
				living.getAttributes().getBaseValue(holder));
		}
		if (!bases.keySet().equals(expected.keySet())) {
			return "the row states " + bases.keySet() + ", the type declares " + expected.keySet();
		}
		for (var entry : expected.entrySet()) {
			if (Math.abs(bases.get(entry.getKey()) - entry.getValue()) > 1.0E-9) {
				return entry.getKey() + " is " + bases.get(entry.getKey()) + ", the entity reports " + entry.getValue();
			}
		}
		if (!modifierIds.contains("coworld:test_slowdown")) {
			return "the modifier the entity carries is not in the row: " + modifierIds;
		}
		return "full";
	}
}
