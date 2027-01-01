package gladiatorsarius.coworld.common.hash;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

/**
 * The canonical attribute map a capture writes: the entity type's full set, each attribute with this entity's own base
 * and its own modifiers, so two copies of one entity that differ only in which attributes they have read serialize
 * alike.
 *
 * <p>Run 53124710495 is the case: a chunk refused for {@code attributes[minecraft:movement_speed] expected=absent
 * captured={base:0.23}}, the type's own default on the copy an install had created and that had since ticked. Vanilla
 * writes only the instances that exist, and an instance appears when something first reads the attribute, so the saved
 * map describes the entity's history rather than its state.
 */
class EntityCaptureAttributesTest {
	/** What a zombie's type gives it, as `EntityCapture.effectiveAttributes` reads it from the type's supplier. */
	private static final Map<String, Double> ZOMBIE = Map.of(
		"minecraft:follow_range", 35.0,
		"minecraft:movement_speed", 0.23);

	@Test
	void anAttributeTheEntityNeverReadIsWrittenWithItsTypesDefault() {
		var data = new CompoundTag();

		EntityCapture.materializeAttributes(data, ZOMBIE);

		var rows = rows(data);
		assertEquals(List.of("minecraft:follow_range", "minecraft:movement_speed"), List.copyOf(rows.keySet()),
			"the full set, in id order");
		assertEquals(35.0, base(rows.get("minecraft:follow_range")), 0.0, "a default the entity never read");
		assertEquals(0.23, base(rows.get("minecraft:movement_speed")), 0.0);
	}

	@Test
	void twoCopiesThatDifferOnlyInWhatTheyReadCanonicalizeEqual() {
		// The source's copy: a zombie that has read nothing, so vanilla saved the list with no rows in it.
		var neverRead = new CompoundTag();
		// The destination's copy: the same zombie after its first tick materialized the one attribute the AI reads.
		var ticked = new CompoundTag();
		ticked.put("attributes", list(attribute("minecraft:movement_speed", 0.23)));

		EntityCapture.materializeAttributes(neverRead, ZOMBIE);
		EntityCapture.materializeAttributes(ticked, ZOMBIE);

		assertEquals(neverRead, ticked, "the two copies of one entity are one canonical form");
	}

	@Test
	void aRowTheEntityStatesKeepsItsBase() {
		var data = new CompoundTag();
		data.put("attributes", list(attribute("minecraft:movement_speed", 0.4)));

		EntityCapture.materializeAttributes(data, ZOMBIE);

		assertEquals(0.4, base(rows(data).get("minecraft:movement_speed")), 0.0,
			"a base the entity states is state, not the default");
	}

	@Test
	void modifiersAreKept() {
		var row = attribute("minecraft:movement_speed", 0.23);
		var modifiers = new ListTag();
		var modifier = new CompoundTag();
		modifier.putString("id", "minecraft:test_slowdown");
		modifier.putString("operation", "add_value");
		modifier.putDouble("amount", -0.1);
		modifiers.add(modifier);
		row.put("modifiers", modifiers);
		var data = new CompoundTag();
		data.put("attributes", list(row));

		EntityCapture.materializeAttributes(data, ZOMBIE);

		var kept = rows(data).get("minecraft:movement_speed").get("modifiers");
		assertTrue(kept instanceof ListTag list && list.size() == 1, "the modifier row travels with its attribute");
		assertEquals(modifiers, kept);
	}

	@Test
	void aRowForAnAttributeTheTypeDoesNotDeclareIsDropped() {
		var data = new CompoundTag();
		data.put("attributes", list(attribute("minecraft:luck", 2.0)));

		EntityCapture.materializeAttributes(data, ZOMBIE);

		var rows = rows(data);
		assertEquals(List.of("minecraft:follow_range", "minecraft:movement_speed"), List.copyOf(rows.keySet()),
			"only the type's own set, because an undeclared row cannot round-trip: the install would drop it and the "
				+ "recapture would never write it back");
	}

	@Test
	void applyingItTwiceChangesNothing() {
		var once = new CompoundTag();
		once.put("attributes", list(attribute("minecraft:movement_speed", 0.23)));
		EntityCapture.materializeAttributes(once, ZOMBIE);
		var twice = new CompoundTag();
		twice.put("attributes", list(attribute("minecraft:movement_speed", 0.23)));
		EntityCapture.materializeAttributes(twice, ZOMBIE);
		EntityCapture.materializeAttributes(twice, ZOMBIE);

		assertEquals(once, twice, "the canonical form is a fixed point");
	}

	/** One saved attribute row, in the shape vanilla writes it. */
	private static CompoundTag attribute(String id, double base) {
		var row = new CompoundTag();
		row.putString("id", id);
		row.putDouble("base", base);
		return row;
	}

	private static ListTag list(Tag... rows) {
		var list = new ListTag();
		for (var row : rows) list.add(row);
		return list;
	}

	/** The rows by id, in the order the canonical map states them. */
	private static Map<String, CompoundTag> rows(CompoundTag data) {
		var rows = new LinkedHashMap<String, CompoundTag>();
		if (!(data.get("attributes") instanceof ListTag list)) return rows;
		for (var row : list) {
			var compound = (CompoundTag) row;
			rows.put(((StringTag) compound.get("id")).value(), compound);
		}
		return rows;
	}

	private static double base(CompoundTag row) {
		return ((net.minecraft.nbt.NumericTag) row.get("base")).doubleValue();
	}
}
