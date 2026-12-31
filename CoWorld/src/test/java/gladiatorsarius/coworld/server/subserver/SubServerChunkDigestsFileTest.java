package gladiatorsarius.coworld.server.subserver;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Proves the digest a rejoin is answered with survives the session that exchanged it.
 *
 * <p>The answer is a digest of bytes the real server produced - the snapshot an install read, the state a hand-back
 * sent - and those bytes exist only in that session: the next session's child loads the same chunks and captures
 * something else, because the chunk has ticked since. So the digest is written beside the world and read back, and
 * these are the properties a rejoin depends on: it comes back exactly, a session that exchanged nothing does not erase
 * what it found, and one unreadable line costs its own chunk rather than every chunk behind it.
 */
class SubServerChunkDigestsFileTest {
	private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");
	private static final ChunkPos POSITION = new ChunkPos(3, 4);

	private static byte[] digest(int seed) {
		byte[] digest = new byte[32];
		for (int index = 0; index < digest.length; index++) digest[index] = (byte) (seed * 13 + index);
		return digest;
	}

	@Test
	void aDigestComesBackExactlyAsItWasStored(@TempDir Path directory) throws IOException {
		var digests = new SubServerChunkDigests();
		byte[] stored = digest(1);
		digests.record(OVERWORLD, POSITION, stored);

		assertEquals(1, SubServerChunkDigestsFile.write(directory, digests));
		var read = SubServerChunkDigestsFile.read(directory);

		assertEquals(1, read.size());
		assertEquals(OVERWORLD, read.getFirst().dimension());
		assertEquals(POSITION, read.getFirst().position());
		assertTrue(java.util.Arrays.equals(stored, read.getFirst().digest()),
			"the digest came back changed, so every chunk it answers for reads as replaced");
	}

	@Test
	void aSessionThatExchangedNothingLeavesTheStoreItFound(@TempDir Path directory) throws IOException {
		var first = new SubServerChunkDigests();
		first.record(OVERWORLD, POSITION, digest(2));
		SubServerChunkDigestsFile.write(directory, first);

		assertEquals(0, SubServerChunkDigestsFile.write(directory, new SubServerChunkDigests()),
			"an empty store replaced the one it found");
		assertEquals(1, SubServerChunkDigestsFile.read(directory).size());
	}

	@Test
	void aLineThatCannotBeReadCostsItsOwnChunkOnly(@TempDir Path directory) throws IOException {
		var digests = new SubServerChunkDigests();
		digests.record(OVERWORLD, POSITION, digest(3));
		SubServerChunkDigestsFile.write(directory, digests);
		Path file = directory.resolve(SubServerChunkDigestsFile.FILE);
		Files.writeString(file, Files.readString(file, StandardCharsets.UTF_8)
			+ "not-a-dimension\t1\t2\tdeadbeef\n"
			+ "minecraft:overworld\tnot-a-number\t2\t" + "00".repeat(32) + "\n",
			StandardCharsets.UTF_8);

		assertEquals(1, SubServerChunkDigestsFile.read(directory).size(),
			"an unreadable line took the chunks behind it with it");
	}

	@Test
	void aFileThisCodeDidNotWriteIsRefused(@TempDir Path directory) throws IOException {
		Files.writeString(directory.resolve(SubServerChunkDigestsFile.FILE), "something else\n",
			StandardCharsets.UTF_8);

		var refused = org.junit.jupiter.api.Assertions.assertThrows(IOException.class,
			() -> SubServerChunkDigestsFile.read(directory));
		assertTrue(refused.getMessage().contains("unrecognised"));
	}

	@Test
	void aMissingFileIsAnEmptyStore(@TempDir Path directory) throws IOException {
		assertEquals(List.of(), SubServerChunkDigestsFile.read(directory));
	}

	@Test
	void aLaterStateReplacesTheEarlierOneAndForgettingRemovesIt() {
		var digests = new SubServerChunkDigests();
		digests.record(OVERWORLD, POSITION, digest(4));
		digests.record(OVERWORLD, POSITION, digest(5));

		assertEquals(1, digests.size());
		assertTrue(java.util.Arrays.equals(digest(5), digests.digest(OVERWORLD, POSITION)),
			"the chunk is answered with a state it no longer holds");

		digests.forget(OVERWORLD, POSITION);

		assertNull(digests.digest(OVERWORLD, POSITION), "a forgotten chunk still answers with a digest");
	}
}
