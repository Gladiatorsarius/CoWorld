package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.common.protocol.SyncPackets;

import java.util.Objects;
import java.util.function.Consumer;

/**
 * Sends one session's world manifest, or nothing at all when it cannot be built.
 *
 * <p>The policy is the whole point of this class, so it lives somewhere a test can reach it: a server that cannot build
 * the manifest sends no partial one, and the client then stages nothing, launches on a world it generates, and never
 * declares or publishes anything from that world because only a successful staging sets {@code worldStaged}.
 */
public final class WorldManifestSend {
	/** Builds one session's world manifest. */
	public interface Build<T> {
		T build() throws Exception;
	}

	private WorldManifestSend() {
	}

	/**
	 * @return whether a manifest was sent
	 */
	public static <T> boolean send(Build<T> build, Consumer<T> send, Consumer<String> warn) {
		Objects.requireNonNull(build, "build");
		Objects.requireNonNull(send, "send");
		Objects.requireNonNull(warn, "warn");
		T manifest;
		try {
			manifest = build.build();
		} catch (Exception unavailable) {
			warn.accept(unavailable.getMessage());
			return false;
		}
		send.accept(manifest);
		return true;
	}
}
