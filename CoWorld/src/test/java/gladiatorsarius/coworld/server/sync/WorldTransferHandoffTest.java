package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.common.sync.WorldManifest;
import gladiatorsarius.coworld.common.sync.WorldManifestEntry;
import gladiatorsarius.coworld.common.sync.WorldRoot;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldTransferHandoffTest {
	private static final UUID SESSION = new UUID(0L, 21L);

	private static byte[] revision(byte fill) {
		byte[] bytes = new byte[32];
		Arrays.fill(bytes, fill);
		return bytes;
	}

	private static WorldManifest manifest() throws Exception {
		byte[] data = "level".getBytes(StandardCharsets.UTF_8);
		return new WorldManifest(List.of(new WorldManifestEntry(WorldRoot.WORLD, "level.dat", data.length,
			MessageDigest.getInstance("SHA-256").digest(data))), List.of(), data.length);
	}

	@Test
	void aSessionRemembersWhatItWasSent() throws Exception {
		WorldTransferHandoff handoff = new WorldTransferHandoff();
		WorldManifest manifest = manifest();

		handoff.remember(SESSION, manifest, revision((byte) 1));

		var held = handoff.answer(SESSION, revision((byte) 1));
		assertTrue(held.isPresent());
		assertSame(manifest, held.get().manifest());
		assertEquals(1, handoff.size());
	}

	@Test
	void anAnswerNamingAnotherRevisionIsNotAnswered() throws Exception {
		WorldTransferHandoff handoff = new WorldTransferHandoff();
		handoff.remember(SESSION, manifest(), revision((byte) 1));

		assertTrue(handoff.answer(SESSION, revision((byte) 2)).isEmpty(),
			"a client that moved revisions is answered with nothing, not with a world it no longer has");
	}

	@Test
	void aSessionThatWasNeverSentAManifestIsNotAnswered() throws Exception {
		WorldTransferHandoff handoff = new WorldTransferHandoff();

		assertTrue(handoff.answer(SESSION, revision((byte) 1)).isEmpty());
	}

	@Test
	void forgettingASessionStopsAnsweringIt() throws Exception {
		WorldTransferHandoff handoff = new WorldTransferHandoff();
		handoff.remember(SESSION, manifest(), revision((byte) 1));

		handoff.forget(SESSION);

		assertTrue(handoff.answer(SESSION, revision((byte) 1)).isEmpty());
		assertEquals(0, handoff.size());
	}

	@Test
	void aSecondAcceptReplacesWhatTheSessionHeld() throws Exception {
		WorldTransferHandoff handoff = new WorldTransferHandoff();
		WorldManifest first = manifest();
		WorldManifest second = manifest();
		handoff.remember(SESSION, first, revision((byte) 1));

		handoff.remember(SESSION, second, revision((byte) 2));

		assertSame(second, handoff.answer(SESSION, revision((byte) 2)).orElseThrow().manifest());
		assertTrue(handoff.answer(SESSION, revision((byte) 1)).isEmpty());
		assertEquals(1, handoff.size());
	}

	@Test
	void theRevisionIsHandedBackByValue() throws Exception {
		WorldTransferHandoff handoff = new WorldTransferHandoff();
		byte[] given = revision((byte) 3);
		handoff.remember(SESSION, manifest(), given);

		given[0] = 0;

		assertArrayEquals(revision((byte) 3), handoff.answer(SESSION, revision((byte) 3)).orElseThrow().revisionId(),
			"a caller's later change must not move the revision the session was told");
	}
}
