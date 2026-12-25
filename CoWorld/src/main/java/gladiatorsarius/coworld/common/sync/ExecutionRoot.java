package gladiatorsarius.coworld.common.sync;

import java.nio.file.Path;

/** One explicitly selected server root. Root kinds match the wire manifest enum. */
public record ExecutionRoot(int rootKind, Path base) {
	public static final int MODS = 1;
	public static final int CONFIG = 2;
	public static final int VERSIONS = 3;
	public static final int LIBRARIES = 4;

	public ExecutionRoot {
		if (rootKind < MODS || rootKind > LIBRARIES) {
			throw new IllegalArgumentException("invalid execution root kind");
		}
		if (base == null || !base.isAbsolute()) {
			throw new IllegalArgumentException("execution root must be an absolute path");
		}
		base = base.normalize();
	}

	public static String name(int rootKind) {
		return switch (rootKind) {
			case MODS -> "mods";
			case CONFIG -> "config";
			case VERSIONS -> "versions";
			case LIBRARIES -> "libraries";
			default -> throw new IllegalArgumentException("invalid execution root kind");
		};
	}
}
