package gladiatorsarius.coworld.common.hash;

public final class AdapterManifestException extends Exception {
	private final String reason;

	public AdapterManifestException(String reason) {
		super(reason);
		this.reason = reason;
	}

	public AdapterManifestException(String reason, Throwable cause) {
		super(reason, cause);
		this.reason = reason;
	}

	public String reason() {
		return reason;
	}
}
