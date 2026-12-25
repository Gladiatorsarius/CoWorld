package gladiatorsarius.coworld.common.hash;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AdapterAccessorTest {
	private static final class Fixture {
		private int number = 3;
		private static String label = "x";

		private int plus(int value) {
			return number + value;
		}

		private static String echo(String value) {
			return value;
		}
	}

	@Test
	void readsPrivateInstanceField() throws AdapterAccessor.Mismatch {
		AdapterAccessor.FieldAccessor field =
			AdapterAccessor.field(1, Fixture.class, "number", int.class);

		assertEquals(3, field.get(new Fixture()));
	}

	@Test
	void writesPrivateInstanceField() throws AdapterAccessor.Mismatch {
		Fixture fixture = new Fixture();
		AdapterAccessor.field(1, Fixture.class, "number", int.class).set(fixture, 9);

		assertEquals(9, fixture.number);
	}

	@Test
	void readsAndWritesStaticField() throws AdapterAccessor.Mismatch {
		AdapterAccessor.FieldAccessor field =
			AdapterAccessor.field(1, Fixture.class, "label", String.class);

		field.set(null, "y");

		assertEquals("y", field.get(null));
	}

	@Test
	void invokesPrivateInstanceMethod() throws AdapterAccessor.Mismatch {
		AdapterAccessor.MethodAccessor method =
			AdapterAccessor.method(1, Fixture.class, "plus", int.class, int.class);

		assertEquals(5, method.invoke(new Fixture(), 2));
	}

	@Test
	void invokesStaticMethod() throws AdapterAccessor.Mismatch {
		AdapterAccessor.MethodAccessor method =
			AdapterAccessor.method(1, Fixture.class, "echo", String.class, String.class);

		assertEquals("z", method.invoke(null, "z"));
	}

	@Test
	void rejectsMissingField() {
		AdapterAccessor.Mismatch mismatch = assertThrows(AdapterAccessor.Mismatch.class,
			() -> AdapterAccessor.field(3, Fixture.class, "absent", int.class));

		assertEquals(3, mismatch.site());
		assertEquals(Fixture.class.getName(), mismatch.target());
		assertEquals("absent", mismatch.member());
	}

	@Test
	void rejectsWrongFieldType() {
		AdapterAccessor.Mismatch mismatch = assertThrows(AdapterAccessor.Mismatch.class,
			() -> AdapterAccessor.field(4, Fixture.class, "number", long.class));

		assertEquals("number", mismatch.member());
	}

	@Test
	void rejectsMissingMethod() {
		assertThrows(AdapterAccessor.Mismatch.class,
			() -> AdapterAccessor.method(5, Fixture.class, "absent", int.class));
	}

	@Test
	void rejectsWrongMethodReturnType() {
		assertThrows(AdapterAccessor.Mismatch.class,
			() -> AdapterAccessor.method(6, Fixture.class, "plus", long.class, int.class));
	}

	@Test
	void rejectsWrongMethodParameterType() {
		assertThrows(AdapterAccessor.Mismatch.class,
			() -> AdapterAccessor.method(7, Fixture.class, "plus", int.class, long.class));
	}
}
