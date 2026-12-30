package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.hash.RngCapture;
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
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Proves a chunk's random partition survives the stop that ends the session that adopted it.
 *
 * <p>A chunk's canonical digest carries its partition, and a partition exists only while the session that adopted it
 * does, so a child that saved its world and not its partitions could find every chunk it kept and reproduce none of
 * their digests (run 52840460199). The store is the whole answer to that, and these are the three properties a rejoin
 * depends on: the partition comes back exactly, a session that installed nothing does not erase what it found, and one
 * unreadable line costs its own chunk rather than every chunk behind it.
 */
class SubServerChunkRandomsFileTest {
	private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");
	private static final ChunkPos POSITION = new ChunkPos(3, 4);

	private static RngCapture.PartitionState partition(long seed, int positionState) {
		return new RngCapture.PartitionState(new RngCapture.State(RngCapture.State.LEGACY, seed, false, 0.0),
			positionState);
	}

	@Test
	void aPartitionComesBackExactlyAsItWasStored(@TempDir Path directory) throws IOException {
		var randoms = new SubServerChunkRandoms();
		RngCapture.PartitionState stored = partition(123_456_789L, 7);
		randoms.adopt(OVERWORLD, POSITION, stored);

		assertEquals(1, SubServerChunkRandomsFile.write(directory, randoms));
		assertEquals(List.of(new SubServerChunkRandomsFile.Entry(OVERWORLD, POSITION, stored)),
			SubServerChunkRandomsFile.read(directory));
	}

	@Test
	void aSessionThatHeldNothingLeavesTheStoreItFound(@TempDir Path directory) throws IOException {
		var first = new SubServerChunkRandoms();
		first.adopt(OVERWORLD, POSITION, partition(42L, 1));
		SubServerChunkRandomsFile.write(directory, first);

		// A session that installed no chunk has nothing to say about the partitions this world was left with, and
		// replacing them with an empty store would take the next session's digests with them.
		assertEquals(0, SubServerChunkRandomsFile.write(directory, new SubServerChunkRandoms()));
		assertEquals(1, SubServerChunkRandomsFile.read(directory).size());
	}

	@Test
	void aLineThatCannotBeReadCostsOnlyItsOwnChunk(@TempDir Path directory) throws IOException {
		String header = Files.readAllLines(writeOne(directory), StandardCharsets.UTF_8).get(0);
		String good = "minecraft:overworld\t3\t4\tlegacy\t42\tfalse\t0.0\t1";
		Files.writeString(directory.resolve(SubServerChunkRandomsFile.FILE),
			header + "\n" + good + "\nnot a partition\n", StandardCharsets.UTF_8);

		assertEquals(1, SubServerChunkRandomsFile.read(directory).size(),
			"one unreadable line took the chunks behind it with it");
	}

	@Test
	void aWorldWithNoStoreReadsAsEmpty(@TempDir Path directory) throws IOException {
		assertTrue(SubServerChunkRandomsFile.read(directory).isEmpty());
	}

	/** Writes one partition and hands back the directory, for the tests that need a store to edit. */
	private static Path writeOne(Path directory) throws IOException {
		var randoms = new SubServerChunkRandoms();
		randoms.adopt(OVERWORLD, POSITION, partition(42L, 1));
		SubServerChunkRandomsFile.write(directory, randoms);
		return directory.resolve(SubServerChunkRandomsFile.FILE);
	}
}
