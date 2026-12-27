package gladiatorsarius.coworld.server.rejoin;

import java.util.List;
import java.util.UUID;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets.CacheDeclaration;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import gladiatorsarius.coworld.common.sync.SyncIdentity;
import gladiatorsarius.coworld.server.rejoin.CacheCompatibilityValidator.Decision;
import gladiatorsarius.coworld.server.rejoin.CacheCompatibilityValidator.Expectation;
import gladiatorsarius.coworld.server.rejoin.CacheCompatibilityValidator.Reason;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class CacheCompatibilityValidatorTest {
	private static final UUID SERVER = UUID.fromString("00000000-0000-4000-8000-000000000031");
	private static final UUID WORLD = UUID.fromString("00000000-0000-4000-8000-000000000032");
	private static final byte[] MOD_HASH = new byte[32];
	private static final byte[] CONFIG_HASH = new byte[32];

	static {
		MOD_HASH[0] = 1;
		CONFIG_HASH[1] = 2;
	}

	private final Expectation expected = new Expectation(new SyncIdentity(SERVER, WORLD),
		"0.106.0-alpha", "26.3", 1, 1, "coworld-v1", 1);
	private final ManifestEntry mod = new ManifestEntry(1, "example.jar", 4096, MOD_HASH);
	private final ManifestEntry config = new ManifestEntry(2, "server.properties", 128, CONFIG_HASH);

	@Test
	void aMissingDeclarationIsNoCache() {
		assertEquals(new Decision(Reason.NO_CACHE), CacheCompatibilityValidator.decide(null, expected));
	}

	@Test
	void aMatchingDeclarationIsReusable() {
		assertTrue(CacheCompatibilityValidator.decide(declaration(SERVER, WORLD), expected).reusable());
	}

	@Test
	void anotherServerIsNotReusable() {
		Decision decision = CacheCompatibilityValidator.decide(
			declaration(UUID.fromString("00000000-0000-4000-8000-000000000033"), WORLD), expected);

		assertEquals(new Decision(Reason.OTHER_SERVER), decision);
	}

	@Test
	void anotherWorldIsNotReusable() {
		Decision decision = CacheCompatibilityValidator.decide(
			declaration(SERVER, UUID.fromString("00000000-0000-4000-8000-000000000034")), expected);

		assertEquals(new Decision(Reason.OTHER_WORLD), decision);
	}

	@Test
	void anotherCoWorldVersionIsNotReusable() {
		Decision decision = CacheCompatibilityValidator.decide(declaration(SERVER, WORLD, "0.105.0-alpha",
			"26.3", 1, 1, "coworld-v1", 1), expected);

		assertEquals(new Decision(Reason.OTHER_COWORLD_VERSION), decision);
	}

	@Test
	void anotherMinecraftVersionIsNotReusable() {
		Decision decision = CacheCompatibilityValidator.decide(declaration(SERVER, WORLD,
			"0.106.0-alpha", "26.2", 1, 1, "coworld-v1", 1), expected);

		assertEquals(new Decision(Reason.OTHER_MINECRAFT_VERSION), decision);
	}

	@Test
	void anotherCacheFormatIsNotReusable() {
		Decision decision = CacheCompatibilityValidator.decide(declaration(SERVER, WORLD,
			"0.106.0-alpha", "26.3", 2, 1, "coworld-v1", 1), expected);

		assertEquals(new Decision(Reason.OTHER_CACHE_FORMAT), decision);
	}

	@Test
	void anotherHashFormatIsNotReusable() {
		Decision decision = CacheCompatibilityValidator.decide(declaration(SERVER, WORLD,
			"0.106.0-alpha", "26.3", 1, 2, "coworld-v1", 1), expected);

		assertEquals(new Decision(Reason.OTHER_HASH_FORMAT), decision);
	}

	@Test
	void anotherSchemaIdIsNotReusable() {
		Decision decision = CacheCompatibilityValidator.decide(declaration(SERVER, WORLD,
			"0.106.0-alpha", "26.3", 1, 1, "coworld-v2", 1), expected);

		assertEquals(new Decision(Reason.OTHER_SCHEMA), decision);
	}

	@Test
	void anotherSchemaVersionIsNotReusable() {
		Decision decision = CacheCompatibilityValidator.decide(declaration(SERVER, WORLD,
			"0.106.0-alpha", "26.3", 1, 1, "coworld-v1", 2), expected);

		assertEquals(new Decision(Reason.OTHER_SCHEMA), decision);
	}

	@Test
	void theServersOwnRevisionIsReusable() {
		Decision decision = CacheCompatibilityValidator.decide(declaration(SERVER, WORLD), expected,
			List.of(mod, config));

		assertTrue(decision.reusable());
	}

	@Test
	void anotherManifestContentIsNotReusable() {
		Decision decision = CacheCompatibilityValidator.decide(declaration(SERVER, WORLD), expected,
			List.of(mod, new ManifestEntry(2, "server.properties", 128, MOD_HASH)));

		assertEquals(new Decision(Reason.OTHER_CONTENT), decision);
	}

	@Test
	void anotherManifestOrderIsNotReusable() {
		Decision decision = CacheCompatibilityValidator.decide(declaration(SERVER, WORLD), expected,
			List.of(config, mod));

		assertEquals(new Decision(Reason.OTHER_CONTENT), decision);
	}

	@Test
	void aShorterManifestIsNotReusable() {
		Decision decision = CacheCompatibilityValidator.decide(declaration(SERVER, WORLD), expected,
			List.of(mod));

		assertEquals(new Decision(Reason.OTHER_CONTENT), decision);
	}

	@Test
	void aLongerManifestIsNotReusable() {
		Decision decision = CacheCompatibilityValidator.decide(declaration(SERVER, WORLD), expected,
			List.of(mod, config, new ManifestEntry(3, "26.3.json", 8, MOD_HASH)));

		assertEquals(new Decision(Reason.OTHER_CONTENT), decision);
	}

	@Test
	void aMismatchedDeclarationKeepsItsVersionReasonEvenWhenTheEntriesDiffer() {
		Decision decision = CacheCompatibilityValidator.decide(declaration(SERVER, WORLD,
			"0.105.0-alpha", "26.3", 1, 1, "coworld-v1", 1), expected, List.of());

		assertEquals(new Decision(Reason.OTHER_COWORLD_VERSION), decision);
	}

	@Test
	void anEmptyExpectationIsRejected() {
		assertThrows(NullPointerException.class, () -> new Expectation(null, "0.106.0-alpha", "26.3",
			1, 1, "coworld-v1", 1));
	}

	private CacheDeclaration declaration(UUID serverId, UUID worldId) {
		return declaration(serverId, worldId, "0.106.0-alpha", "26.3", 1, 1, "coworld-v1", 1);
	}

	private CacheDeclaration declaration(UUID serverId, UUID worldId, String coworldVersion,
										 String minecraftVersion, int cacheFormat, int hashFormat,
										 String schemaId, int schemaVersion) {
		return new CacheDeclaration(serverId, worldId, coworldVersion, minecraftVersion, cacheFormat,
			hashFormat, schemaId, schemaVersion, List.of(mod, config));
	}
}
