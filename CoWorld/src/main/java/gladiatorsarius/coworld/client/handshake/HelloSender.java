package gladiatorsarius.coworld.client.handshake;

import gladiatorsarius.coworld.client.config.ClientSettings;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.CacheDeclaration;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.Hello;
import gladiatorsarius.coworld.common.protocol.ProtocolVersion;

public final class HelloSender {
	/**
	 * Whether an Accept answers the Hello this build sent. The accepted range is wider than one version, so the answer
	 * can name a version this client never announced; a session needs both sides on the announced one.
	 */
	public static boolean answersOurHello(int acceptedVersion) {
		return acceptedVersion == ProtocolVersion.ANNOUNCED;
	}

	private final String releaseVersion;
	private final String schemaId;
	private final int schemaVersion;

	public HelloSender(String releaseVersion, String schemaId, int schemaVersion) {
		this.releaseVersion = releaseVersion;
		this.schemaId = schemaId;
		this.schemaVersion = schemaVersion;
	}

	public Hello build(ClientSettings settings) {
		return build(settings, null);
	}

	public Hello build(ClientSettings settings, CacheDeclaration cache) {
		return new Hello(releaseVersion, ProtocolVersion.ANNOUNCED, settings.offloading(),
			settings.diskAllowance(), settings.simulationDistance(), schemaId, schemaVersion, cache);
	}
}
