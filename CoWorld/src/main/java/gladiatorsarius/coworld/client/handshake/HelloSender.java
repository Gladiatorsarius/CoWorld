package gladiatorsarius.coworld.client.handshake;

import gladiatorsarius.coworld.client.config.ClientSettings;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.CacheDeclaration;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.Hello;
import gladiatorsarius.coworld.common.protocol.ProtocolVersion;

public final class HelloSender {
	/** The protocol version this build announces in its Hello. The Accept has to carry this one back. */
	public static final int ANNOUNCED = ProtocolVersion.ANNOUNCED;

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
		return new Hello(releaseVersion, ANNOUNCED, settings.offloading(),
			settings.diskAllowance(), settings.simulationDistance(), schemaId, schemaVersion, cache);
	}
}
