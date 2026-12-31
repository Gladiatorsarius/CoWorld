package gladiatorsarius.coworld.server.subserver;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;

/**
 * The digests of the canonical states this child exchanged for its chunks, kept beside the world they belong to.
 *
 * <p>The rejoin answer is a digest of bytes the real server produced, and those bytes exist only in the session that
 * exchanged them: the snapshot an install read, or the state a hand-back sent. The next session's child loads the same
 * chunks from the region files and can never reproduce those bytes by capturing them again, because the chunk has
 * ticked since and the canonical carries the level's sub-tick counter. So a child that does not write them here answers
 * every question about a chunk it perfectly holds with a digest the real server does not recognise, which is every
 * chunk replaced (run 52943036443).
 *
 * <p>The file lives in the level directory, which is what the world transfer replaces and what the carry keeps: a
 * directory that is another world's is replaced whole, digests and all, and a directory that is this world's keeps its
 * chunks and the digests that go with them.
 *
 * <p>Text rather than NBT: the file is small, it is written once at a save, and a line that cannot be read is skipped
 * by name instead of failing the whole store. A digest is written exactly - 32 bytes as 64 lowercase hexadecimal
 * characters - because a digest computed from an approximated value is a digest that silently answers "replaced" for a
 * chunk the client still holds.
 *
 * <p>Server thread only, like the store it writes.
 */
public final class SubServerChunkDigestsFile {
	/** The file this store lives in, beside the level directory's own {@code level.dat}. */
	public static final String FILE = "coworld-chunk-digests.txt";
	/** The first line names the format, so a file this code did not write is refused rather than half-read. */
	private static final String HEADER = "coworld-chunk-digests 1";
	/** dimension, x, z, digest. */
	private static final int FIELDS = 4;
	private static final HexFormat HEX = HexFormat.of();

	private SubServerChunkDigestsFile() {
	}

	/** One chunk's digest, as the file carries it. */
	public record Entry(Identifier dimension, ChunkPos position, byte[] digest) {
		public Entry {
			Objects.requireNonNull(dimension, "dimension");
			Objects.requireNonNull(position, "position");
			Objects.requireNonNull(digest, "digest");
		}
	}

	/**
	 * Write every digest in this store, replacing the file.
	 *
	 * @return how many were written; an empty store writes nothing at all, so a session that installed no chunk leaves
	 * 	the file the session before it wrote rather than replacing it with nothing
	 */
	public static int write(Path saveDirectory, SubServerChunkDigests digests) throws IOException {
		Objects.requireNonNull(saveDirectory, "saveDirectory");
		Objects.requireNonNull(digests, "digests");
		var byDimension = digests.byDimension();
		if (byDimension.isEmpty()) return 0;
		StringBuilder text = new StringBuilder(HEADER).append('\n');
		int written = 0;
		for (var dimension : byDimension.entrySet()) {
			for (var chunk : dimension.getValue().entrySet()) {
				text.append(dimension.getKey()).append('\t')
					.append(chunk.getKey().x()).append('\t')
					.append(chunk.getKey().z()).append('\t')
					.append(HEX.formatHex(chunk.getValue())).append('\n');
				written++;
			}
		}
		Path file = saveDirectory.resolve(FILE);
		Path staging = saveDirectory.resolve(FILE + ".tmp");
		Files.writeString(staging, text.toString(), StandardCharsets.UTF_8);
		// A save that is interrupted between these two leaves the store it had, never a half-written one.
		Files.move(staging, file, StandardCopyOption.REPLACE_EXISTING);
		return written;
	}

	/**
	 * Read the store this world was left with. A missing file is an empty store: a world that was never installed here
	 * has no digest to answer with, and its chunks are the real server's to send.
	 */
	public static List<Entry> read(Path saveDirectory) throws IOException {
		Objects.requireNonNull(saveDirectory, "saveDirectory");
		Path file = saveDirectory.resolve(FILE);
		if (!Files.isRegularFile(file)) return List.of();
		List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
		if (lines.isEmpty() || !HEADER.equals(lines.get(0).strip())) {
			throw new IOException("unrecognised chunk digest store: " + file);
		}
		List<Entry> entries = new ArrayList<>();
		for (String line : lines.subList(1, lines.size())) {
			if (line.isBlank()) continue;
			Entry entry = parse(line);
			// A line this code cannot read is left out rather than failing the world: the chunk behind it is answered
			// from its live content, which is the answer it got before this store existed.
			if (entry != null) entries.add(entry);
		}
		return entries;
	}

	/** One line, or null when it is not a line this store wrote. */
	private static Entry parse(String line) {
		String[] fields = line.split("\t", -1);
		if (fields.length != FIELDS) return null;
		try {
			Identifier dimension = Identifier.tryParse(fields[0]);
			if (dimension == null) return null;
			int x = Integer.parseInt(fields[1]);
			int z = Integer.parseInt(fields[2]);
			byte[] digest = HEX.parseHex(fields[3]);
			if (digest.length != 32) return null;
			return new Entry(dimension, new ChunkPos(x, z), digest);
		} catch (RuntimeException unreadable) {
			return null;
		}
	}
}
