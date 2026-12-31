package gladiatorsarius.coworld.client.rejoin;

import gladiatorsarius.coworld.common.protocol.RejoinPackets;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CachedChunkDigestsTest {
	private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");
	private static final Identifier NETHER = Identifier.withDefaultNamespace("the_nether");
	private static final ChunkPos CHUNK = new ChunkPos(2, 3);

	private final CachedChunkDigests digests = new CachedChunkDigests();

	@Test
	void aReceivedSnapshotIsNotDeclarableUntilTheChildHoldsIt() {
		digests.received(OVERWORLD, CHUNK, digest(1));

		assertTrue(digests.declarable(OVERWORLD, List.of(CHUNK), 512).isEmpty());

		digests.installed(OVERWORLD, CHUNK);

		var entries = digests.declarable(OVERWORLD, List.of(CHUNK), 512);
		assertEquals(1, entries.size());
		assertEquals(CHUNK.x(), entries.getFirst().x());
		assertEquals(CHUNK.z(), entries.getFirst().z());
		assertEquals(RejoinPackets.HASH_BYTES, entries.getFirst().digest().length);
	}

	@Test
	void aChangeDropsTheDigestSoAStaleCopyIsNeverDeclared() {
		digests.received(OVERWORLD, CHUNK, digest(1));
		digests.installed(OVERWORLD, CHUNK);

		digests.changed(OVERWORLD, CHUNK);

		assertTrue(digests.declarable(OVERWORLD, List.of(CHUNK), 512).isEmpty());
		assertEquals(0, digests.size());
	}

	@Test
	void aFreshSnapshotAfterTheChildHeldItIsNotDeclarableUntilItHoldsThatOne() {
		digests.received(OVERWORLD, CHUNK, digest(1));
		digests.installed(OVERWORLD, CHUNK);

		digests.received(OVERWORLD, CHUNK, digest(2));

		assertTrue(digests.declarable(OVERWORLD, List.of(CHUNK), 512).isEmpty(),
			"the new snapshot is not the copy the child holds yet");
		digests.installed(OVERWORLD, CHUNK);
		assertEquals(1, digests.declarable(OVERWORLD, List.of(CHUNK), 512).size());
	}

	@Test
	void aChunkTheChildHoldsWithoutASnapshotHereIsIgnored() {
		digests.installed(OVERWORLD, CHUNK);

		assertTrue(digests.declarable(OVERWORLD, List.of(CHUNK), 512).isEmpty());
	}

	@Test
	void anotherDimensionsChunkIsADifferentKey() {
		digests.received(OVERWORLD, CHUNK, digest(1));
		digests.installed(OVERWORLD, CHUNK);

		assertTrue(digests.declarable(NETHER, List.of(CHUNK), 512).isEmpty());
	}

	@Test
	void onlyTheAskedPositionsInTheGivenOrderAreDeclared() {
		var other = new ChunkPos(-4, 5);
		digests.received(OVERWORLD, CHUNK, digest(1));
		digests.received(OVERWORLD, other, digest(2));
		digests.installed(OVERWORLD, CHUNK);
		digests.installed(OVERWORLD, other);

		var entries = digests.declarable(OVERWORLD, List.of(other, new ChunkPos(9, 9), CHUNK), 512);

		assertEquals(2, entries.size());
		assertEquals(other.x(), entries.get(0).x());
		assertEquals(CHUNK.x(), entries.get(1).x());
	}

	@Test
	void oneMessageIsLimitedToWhatTheCallerAsks() {
		digests.received(OVERWORLD, CHUNK, digest(1));
		digests.installed(OVERWORLD, CHUNK);
		var positions = List.of(CHUNK, new ChunkPos(3, 3), new ChunkPos(4, 4));

		assertEquals(1, digests.declarable(OVERWORLD, positions, 1).size());
	}

	@Test
	void theStoreIsBoundedAndRefusesRatherThanGrowing() {
		var positions = IntStream.range(0, CachedChunkDigests.MAX_CHUNKS + 1)
			.mapToObj(index -> new ChunkPos(index, 0)).toList();
		for (var position : positions) digests.received(OVERWORLD, position, digest(1));

		assertEquals(CachedChunkDigests.MAX_CHUNKS, digests.size());
	}

	@Test
	void aDigestThatIsNotOneHashIsRefused() {
		assertTrue(throwsOnBadDigest(new byte[31]));
		assertTrue(throwsOnBadDigest(null));
	}

	@Test
	void clearingDropsEverythingForTheNextConnection() {
		digests.received(OVERWORLD, CHUNK, digest(1));
		digests.installed(OVERWORLD, CHUNK);

		digests.clear();

		assertTrue(digests.declarable(OVERWORLD, List.of(CHUNK), 512).isEmpty());
	}

	private boolean throwsOnBadDigest(byte[] digest) {
		try {
			digests.received(OVERWORLD, CHUNK, digest);
			return false;
		} catch (IllegalArgumentException expected) {
			return true;
		}
	}

	private static byte[] digest(int seed) {
		byte[] digest = new byte[RejoinPackets.HASH_BYTES];
		for (int index = 0; index < digest.length; index++) digest[index] = (byte) (seed * 17 + index);
		return digest;
	}

	@Test
	void aZeroLimitDeclaresNothingAndALimitIsHonoured() {
		digests.received(OVERWORLD, new ChunkPos(0, 0), digest(1));
		digests.installed(OVERWORLD, new ChunkPos(0, 0));
		digests.received(OVERWORLD, new ChunkPos(1, 0), digest(2));
		digests.installed(OVERWORLD, new ChunkPos(1, 0));
		var positions = List.of(new ChunkPos(0, 0), new ChunkPos(1, 0));

		assertEquals(List.of(), digests.declarable(OVERWORLD, positions, 0));
		assertEquals(1, digests.declarable(OVERWORLD, positions, 1).size());
	}
}
