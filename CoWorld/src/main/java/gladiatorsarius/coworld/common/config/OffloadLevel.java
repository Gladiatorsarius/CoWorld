package gladiatorsarius.coworld.common.config;

/**
 * {@code docs/configs.md} {@code offload_level}: which chunks a session may simulate beyond its own square.
 *
 * <p>The two spellings are shared vocabulary: the default is published with every other default and the name is
 * written into the server's config file, so the server, the docs and the tests have to agree on them byte for byte.
 */
public enum OffloadLevel {
	/** The client simulates only its requested square, which is the documented default. */
	DEFAULT("default"),
	/** A client at or below {@code max_ping} also simulates tracked units that are away from every session. */
	MAXIMUM("maximum");

	private final String configName;

	OffloadLevel(String configName) {
		this.configName = configName;
	}

	/** The exact spelling the config file uses. */
	public String configName() {
		return configName;
	}

	/**
	 * Reads the config file's value. Anything but the two documented spellings is invalid configuration rather than a
	 * silent fallback: a server that asked for a wider reach must not quietly be given the narrower one.
	 */
	public static OffloadLevel parse(String value) {
		if (value == null) throw new IllegalArgumentException("missing offload_level");
		return switch (value) {
			case "default" -> DEFAULT;
			case "maximum" -> MAXIMUM;
			default -> throw new IllegalArgumentException("Unknown offload_level: " + value);
		};
	}
}
