package gladiatorsarius.coworld.client.rejoin;

import gladiatorsarius.coworld.common.protocol.RejoinPackets;
import gladiatorsarius.coworld.server.rejoin.ActiveCacheArea;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CachedChunkDeclarationTest {
	private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");
	private static final UUID SESSION = new UUID(0, 21);

	private final CachedChunkDigests digests = new CachedChunkDigests();
	private final List<RejoinPackets.ChunkHashes> sent = new ArrayList<>();

	@Test
	void onlyChunksInTheAreaAndOnlyThoseTheChildHoldsAreDeclared() {
		digests.received(OVERWORLD, new ChunkPos(0, 0), digest());
		digests.installed(OVERWORLD, new ChunkPos(0, 0));
		digests.received(OVERWORLD, new ChunkPos(1, 0), digest());
		digests.installed(OVERWORLD, new ChunkPos(1, 0));
		// Received but not installed: the child does not hold it, so a skip would leave a hole.
		digests.received(OVERWORLD, new ChunkPos(0, 1), digest());
		// Installed but outside the area.
		digests.received(OVERWORLD, new ChunkPos(9, 9), digest());
		digests.installed(OVERWORLD, new ChunkPos(9, 9));

		int declared = declare(area(1), RejoinPackets.MAX_CHUNKS);

		assertEquals(2, declared);
		var keys = declaredKeys();
		assertTrue(keys.contains("0,0"));
		assertTrue(keys.contains("1,0"));
		assertTrue(!keys.contains("0,1"), "an uninstalled chunk is never declared");
		assertTrue(!keys.contains("9,9"), "a chunk outside the area is never declared");
	}

	@Test
	void aWideAreaIsSplitIntoBoundedMessages() {
		for (int x = -2; x <= 2; x++) {
			for (int z = -2; z <= 2; z++) {
				digests.received(OVERWORLD, new ChunkPos(x, z), digest());
				digests.installed(OVERWORLD, new ChunkPos(x, z));
			}
		}

		int declared = declare(area(2), 3);

		assertEquals(25, declared);
		assertEquals(9, sent.size(), "25 chunks at 3 per message");
		for (var message : sent) {
			assertTrue(message.entries().size() <= 3);
			assertEquals(SESSION, message.sessionId());
			assertEquals(OVERWORLD, message.dimension());
		}
	}

	@Test
	void nothingIsSentWhenNothingCanBeDeclared() {
		assertEquals(0, declare(area(2), RejoinPackets.MAX_CHUNKS));
		assertTrue(sent.isEmpty());
	}

	@Test
	void aReconnectDeclaresNothingUntilTheNewChildNamesTheChunk() {
		// The last session left a digest for this chunk, and that session's child is gone.
		digests.received(OVERWORLD, new ChunkPos(0, 0), digest());
		digests.installed(OVERWORLD, new ChunkPos(0, 0));
		digests.clear();

		assertEquals(0, declare(area(1), RejoinPackets.MAX_CHUNKS));
		assertTrue(sent.isEmpty(), "a new child has to name the chunk before anything is skipped for it");

		// The new child names it in a frontier, so it holds the chunk and the server may skip it.
		digests.received(OVERWORLD, new ChunkPos(0, 0), digest());
		digests.installed(OVERWORLD, new ChunkPos(0, 0));

		assertEquals(1, declare(area(1), RejoinPackets.MAX_CHUNKS));
	}

	@Test
	void aMessageSizeOutsideWhatThePayloadCarriesIsRefused() {
		assertThrows(IllegalArgumentException.class, () -> declare(area(1), 0));
		assertThrows(IllegalArgumentException.class,
			() -> declare(area(1), RejoinPackets.MAX_CHUNKS + 1));
	}

	private int declare(ActiveCacheArea area, int perMessage) {
		return CachedChunkDeclaration.declare(digests, area, SESSION, perMessage, sent::add);
	}

	private List<String> declaredKeys() {
		var keys = new ArrayList<String>();
		for (var message : sent) {
			for (var entry : message.entries()) keys.add(entry.x() + "," + entry.z());
		}
		return keys;
	}

	private static ActiveCacheArea area(int radius) {
		return new ActiveCacheArea(OVERWORLD, new ChunkPos(0, 0), radius, radius);
	}

	private static byte[] digest() {
		byte[] digest = new byte[RejoinPackets.HASH_BYTES];
		for (int index = 0; index < digest.length; index++) digest[index] = (byte) index;
		return digest;
	}

	@Test
	void oneChunkPerMessageIsTheSmallestDeclarationThatIsAccepted() {
		digests.received(OVERWORLD, new ChunkPos(0, 0), digest());
		digests.installed(OVERWORLD, new ChunkPos(0, 0));

		assertEquals(1, declare(area(1), 1));
		assertThrows(IllegalArgumentException.class, () -> declare(area(1), 0));
	}

	@Test
	void theWalkIsTheSquareAroundTheCenterInAFixedOrder() {
		var positions = CachedChunkDeclaration.area(area(1));

		assertEquals(List.of(new ChunkPos(-1, -1), new ChunkPos(-1, 0), new ChunkPos(-1, 1),
			new ChunkPos(0, -1), new ChunkPos(0, 0), new ChunkPos(0, 1),
			new ChunkPos(1, -1), new ChunkPos(1, 0), new ChunkPos(1, 1)), positions);
	}
}
