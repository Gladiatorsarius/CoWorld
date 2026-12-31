package gladiatorsarius.coworld.common.hash;

import java.lang.reflect.InvocationTargetException;

/**
 * Narrow, startup-verified access to one declared member, per adapter.md. Every accessor names
 * its site, owner class, member and type; a mismatch is fail-closed and carries the three log
 * fields. No broad reflection and no mutation outside capture/restore.
 */
public final class AdapterAccessor {
	private AdapterAccessor() {
	}

	/** One site's startup verification, which reports a mismatch as a checked exception. */
	@FunctionalInterface
	public interface Verification {
		void run() throws Mismatch;
	}

	/**
	 * Run a site's verification and refuse to continue when it mismatches: adapter.md makes a mismatch fail closed,
	 * so the caller stops with the three log fields instead of reading a member it could not verify.
	 */
	public static void requireVerified(Verification verification) {
		try {
			verification.run();
		} catch (Mismatch mismatch) {
			throw new IllegalStateException("accessor mismatch site=" + mismatch.site()
				+ " target=" + mismatch.target() + " member=" + mismatch.member(), mismatch);
		}
	}

	public static FieldAccessor field(int site, Class<?> owner, String name, Class<?> type)
		throws Mismatch {
		return field(site, owner, name, candidate -> candidate == type);
	}

	static FieldAccessor fieldNamedEnum(int site, Class<?> owner, String name, String enumName) throws Mismatch {
		return field(site, owner, name, candidate -> candidate.isEnum() && candidate.getName().equals(enumName));
	}

	private static FieldAccessor field(int site, Class<?> owner, String name, java.util.function.Predicate<Class<?>> type)
		throws Mismatch {
		java.lang.reflect.Field member;
		try {
			member = owner.getDeclaredField(name);
		} catch (NoSuchFieldException exception) {
			throw new Mismatch(site, owner, name, "field missing");
		}
		if (!type.test(member.getType())) throw new Mismatch(site, owner, name, "field type");
		try {
			member.setAccessible(true);
		} catch (RuntimeException exception) {
			throw new Mismatch(site, owner, name, "field inaccessible");
		}
		return new FieldAccessor(site, owner, name, member);
	}

	public static MethodAccessor method(int site, Class<?> owner, String name, Class<?> returnType,
										Class<?>... parameters) throws Mismatch {
		java.lang.reflect.Method member;
		try {
			member = owner.getDeclaredMethod(name, parameters);
		} catch (NoSuchMethodException exception) {
			throw new Mismatch(site, owner, name, "method missing");
		}
		if (member.getReturnType() != returnType) {
			throw new Mismatch(site, owner, name, "method return type");
		}
		try {
			member.setAccessible(true);
		} catch (RuntimeException exception) {
			throw new Mismatch(site, owner, name, "method inaccessible");
		}
		return new MethodAccessor(site, owner, name, member);
	}

	public static final class FieldAccessor {
		private final int site;
		private final Class<?> owner;
		private final String name;
		private final java.lang.reflect.Field field;

		private FieldAccessor(int site, Class<?> owner, String name, java.lang.reflect.Field field) {
			this.site = site;
			this.owner = owner;
			this.name = name;
			this.field = field;
		}

		public int site() {
			return site;
		}

		public String target() {
			return owner.getName();
		}

		public String member() {
			return name;
		}

		public Object get(Object instance) {
			try {
				return field.get(instance);
			} catch (IllegalAccessException exception) {
				throw new IllegalStateException(failure(), exception);
			}
		}

		public void set(Object instance, Object value) {
			try {
				field.set(instance, value);
			} catch (IllegalAccessException exception) {
				throw new IllegalStateException(failure(), exception);
			}
		}

		private String failure() {
			return "accessor failed site=" + site + " target=" + target() + " member=" + name;
		}
	}

	public static final class MethodAccessor {
		private final int site;
		private final Class<?> owner;
		private final String name;
		private final java.lang.reflect.Method method;

		private MethodAccessor(int site, Class<?> owner, String name,
							   java.lang.reflect.Method method) {
			this.site = site;
			this.owner = owner;
			this.name = name;
			this.method = method;
		}

		public int site() {
			return site;
		}

		public String target() {
			return owner.getName();
		}

		public String member() {
			return name;
		}

		public Object invoke(Object instance, Object... arguments) {
			try {
				return method.invoke(instance, arguments);
			} catch (IllegalAccessException | InvocationTargetException exception) {
				throw new IllegalStateException(
					"accessor failed site=" + site + " target=" + target() + " member=" + name,
					exception);
			}
		}
	}

	public static final class Mismatch extends Exception {
		private final int site;
		private final String target;
		private final String member;

		private Mismatch(int site, Class<?> owner, String member, String reason) {
			super(reason);
			this.site = site;
			this.target = owner.getName();
			this.member = member;
		}

		public int site() {
			return site;
		}

		public String target() {
			return target;
		}

		public String member() {
			return member;
		}
	}
}
