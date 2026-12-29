package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.common.protocol.SyncPackets;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldManifestSendTest {
	private final List<SyncPackets.WorldManifest> sent = new ArrayList<>();
	private final List<String> warnings = new ArrayList<>();

	private static SyncPackets.WorldManifest manifest() {
		byte[] hash = new byte[SyncPackets.HASH_BYTES];
		return new SyncPackets.WorldManifest(new UUID(0L, 1L), new UUID(0L, 2L), new UUID(0L, 3L), 1L,
			List.of(new SyncPackets.WorldManifestEntry(SyncPackets.WorldManifest.WORLD_ROOT_WORLD, "level.dat", 1L,
				hash)));
	}

	@Test
	void sendsTheManifestTheBuildProduced() {
		boolean sentOne = WorldManifestSend.send(WorldManifestSendTest::manifest, sent::add, warnings::add);

		assertTrue(sentOne);
		assertEquals(1, sent.size());
		assertTrue(warnings.isEmpty());
	}

	@Test
	void sendsNothingWhenTheBuildFails() {
		boolean sentOne = WorldManifestSend.<SyncPackets.WorldManifest>send(() -> {
			throw new IOException("no save to capture");
		}, sent::add, warnings::add);

		assertFalse(sentOne);
		assertTrue(sent.isEmpty(), "a partial or empty manifest must never be sent");
		assertEquals(List.of("no save to capture"), warnings);
	}

	@Test
	void sendsNothingWhenTheBuildFailsUnchecked() {
		boolean sentOne = WorldManifestSend.<SyncPackets.WorldManifest>send(() -> {
			throw new IllegalStateException("the world roots are unusable");
		}, sent::add, warnings::add);

		assertFalse(sentOne);
		assertTrue(sent.isEmpty());
		assertEquals(List.of("the world roots are unusable"), warnings);
	}
}
