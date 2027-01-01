package gladiatorsarius.coworld.common.hash;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;

import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The attribute set a capture writes for a live entity: its type's declared attributes with this entity's effective
 * bases, read without materializing an instance on the entity.
 *
 * <p>That second half is the one a capture must never get wrong: `AttributeMap.getInstance` creates the instance it
 * returns, so a capture that read bases through it would change the entity it was capturing and would make the next
 * capture of the same entity differ. {@link AttributeMap#hasAttribute} and {@link AttributeMap#getBaseValue} answer from
 * the instances the entity has and the type's supplier without creating anything, and the size of `pack()` before and
 * after is what proves it.
 */
class EntityCaptureEffectiveAttributesTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void theEffectiveSetIsTheTypesDeclaredAttributes() {
		var map = new AttributeMap(DefaultAttributes.getSupplier(EntityTypes.ZOMBIE));

		var effective = EntityCapture.effectiveAttributes(map);

		assertEquals(declared(), effective.keySet(), "every attribute the type declares, and nothing else");
		assertFalse(effective.isEmpty(), "a zombie declares attributes");
	}

	@Test
	void aBaseIsTheTypesDefaultUntilTheEntityStatesOne() {
		var map = new AttributeMap(DefaultAttributes.getSupplier(EntityTypes.ZOMBIE));
		var speed = net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED;

		assertEquals(DefaultAttributes.getSupplier(EntityTypes.ZOMBIE).getBaseValue(speed),
			EntityCapture.effectiveAttributes(map).get("minecraft:movement_speed"), 0.0,
			"an attribute the entity never read reports the type's default");

		// The entity states its own base, which is what a capture has to report instead of the default.
		map.getInstance(speed).setBaseValue(0.4);

		assertEquals(0.4, EntityCapture.effectiveAttributes(map).get("minecraft:movement_speed"), 1.0E-9,
			"a base the entity states wins over the type's default");
	}

	@Test
	void readingTheEffectiveSetMaterializesNothing() {
		var map = new AttributeMap(DefaultAttributes.getSupplier(EntityTypes.ZOMBIE));
		int before = map.pack().size();

		EntityCapture.effectiveAttributes(map);

		assertEquals(before, map.pack().size(),
			"the capture must not create the instances it reports on: getInstance does, and this path must not use it");
	}

	@Test
	void everyAttributeTheEntityHasReadIsInTheSet() {
		var map = new AttributeMap(DefaultAttributes.getSupplier(EntityTypes.ZOMBIE));
		var speed = net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED;
		// A transient modifier is state a copy of this entity carries, and it lives on the instance.
		map.getInstance(speed).addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
			net.minecraft.resources.Identifier.withDefaultNamespace("test_slowdown"), -0.1,
			net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));

		var effective = EntityCapture.effectiveAttributes(map);

		assertTrue(effective.containsKey("minecraft:movement_speed"), "a read attribute is in the set");
		assertEquals(declared(), effective.keySet(), "and the set is still the type's whole set");
	}

	/** The attribute ids the zombie type declares, as the registry names them. */
	private static Set<String> declared() {
		var supplier = DefaultAttributes.getSupplier(EntityTypes.ZOMBIE);
		var ids = new java.util.TreeSet<String>();
		for (var attribute : BuiltInRegistries.ATTRIBUTE.stream().toList()) {
			var holder = BuiltInRegistries.ATTRIBUTE.wrapAsHolder(attribute);
			if (supplier.hasAttribute(holder)) ids.add(BuiltInRegistries.ATTRIBUTE.getKey(attribute).toString());
		}
		return ids;
	}
}
