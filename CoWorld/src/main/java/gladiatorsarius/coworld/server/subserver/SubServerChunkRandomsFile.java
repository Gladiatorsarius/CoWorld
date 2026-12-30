package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.hash.RngCapture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The chunk random partitions this child's world was captured under, kept beside the world it belongs to.
 *
 * <p>A chunk's canonical digest is not its blocks alone: the root carries the chunk's random partition, and the client
 * caches that digest for every chunk it receives. A rejoin asks the child to reproduce those digests, so the child has
 * to hold the same partition the snapshot carried - and the region file cannot hold it, because a vanilla chunk has no
 * field for one. Only an install adopts a partition today, from the snapshot's {@code random} root, so after the child
 * stops the partitions are gone and every question about a chunk it kept comes back unanswered (run 52840460199: the
 * presence probe answered, and every present chunk was then released with {@code missing chunk random partition}).
 *
 * <p>So a stopping child writes them here, and a session that starts against this world reads them back. The file lives
 * in the level directory, which is what the world transfer replaces and what the carry keeps: a directory that is
 * another world's is replaced whole, partitions and all, and a directory that is this world's keeps its chunks and the
 * partitions that go with them. That is the same guard the chunks themselves have, so a partition can never outlive the
 * world it describes.
 *
 * <p>Text rather than NBT: the file is small, it is written once at a stop, and a line that cannot be read is skipped
 * by name instead of failing the whole store. A partition is written exactly, including the {@code nextNextGaussian}
 * value and the position stream's state, because a digest computed from an approximated partition is a digest that
 * silently answers "replaced" for a chunk the client still holds.
 *
 * <p>Server thread only, like the partitions it writes.
 */
public final class SubServerChunkRandomsFile {
	/** The file this store lives in, beside the level directory's own {@code level.dat}. */
	public static final String FILE = "coworld-chunk-randoms.txt";
	/** The first line names the format, so a file this code did not write is refused rather than half-read. */
	private static final String HEADER = "coworld-chunk-randoms 1";
	/** dimension, x, z, kind, seed, have_next_next_gaussian, next_next_gaussian, position_state. */
	private static final int FIELDS = 8;

	private SubServerChunkRandomsFile() {
	}

	/** One chunk's partition, as the file carries it. */
	public record Entry(Identifier dimension, ChunkPos position, RngCapture.PartitionState state) {
		public Entry {
			Objects.requireNonNull(dimension, "dimension");
			Objects.requireNonNull(position, "position");
			Objects.requireNonNull(state, "state");
		}
	}

	/**
	 * Write every partition in this map, replacing the store.
	 *
	 * @return how many were written; an empty map writes nothing at all, so a session that installed no chunk leaves
	 * 	the store the session before it wrote rather than replacing it with nothing
	 */
	public static int write(Path saveDirectory, SubServerChunkRandoms randoms) throws IOException {
		Objects.requireNonNull(saveDirectory, "saveDirectory");
		Objects.requireNonNull(randoms, "randoms");
		var byDimension = randoms.heldChunks();
		if (byDimension.isEmpty()) return 0;
		StringBuilder text = new StringBuilder(HEADER).append('\n');
		int written = 0;
		for (var dimension : byDimension.entrySet()) {
			var states = randoms.capture(dimension.getKey(), dimension.getValue());
			for (var chunk : states.entrySet()) {
				RngCapture.PartitionState state = chunk.getValue();
				RngCapture.State draws = state.draws();
				text.append(dimension.getKey()).append('\t')
					.append(chunk.getKey().x()).append('\t')
					.append(chunk.getKey().z()).append('\t')
					.append(draws.kind()).append('\t')
					.append(draws.seed()).append('\t')
					.append(draws.haveNextNextGaussian()).append('\t')
					.append(Double.toString(draws.nextNextGaussian())).append('\t')
					.append(state.positionState()).append('\n');
				written++;
			}
		}
		Path file = saveDirectory.resolve(FILE);
		Path staging = saveDirectory.resolve(FILE + ".tmp");
		Files.writeString(staging, text.toString(), StandardCharsets.UTF_8);
		// A stop that is interrupted between these two leaves the store it had, never a half-written one.
		Files.move(staging, file, StandardCopyOption.REPLACE_EXISTING);
		return written;
	}

	/**
	 * Read the store this world was left with. A missing file is an empty store: a world that was never installed here
	 * has no partitions to reproduce, and its chunks are the real server's to send.
	 */
	public static List<Entry> read(Path saveDirectory) throws IOException {
		Objects.requireNonNull(saveDirectory, "saveDirectory");
		Path file = saveDirectory.resolve(FILE);
		if (!Files.isRegularFile(file)) return List.of();
		List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
		if (lines.isEmpty() || !HEADER.equals(lines.get(0).strip())) {
			throw new IOException("unrecognised chunk random store: " + file);
		}
		List<Entry> entries = new ArrayList<>();
		for (String line : lines.subList(1, lines.size())) {
			if (line.isBlank()) continue;
			Entry entry = parse(line);
			// A line this code cannot read is left out rather than failing the world: the chunks behind it are simply
			// answered for by the real server, which is the same answer an absent chunk gets.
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
			String kind = fields[3];
			long seed = Long.parseLong(fields[4]);
			boolean haveNext = Boolean.parseBoolean(fields[5]);
			double nextNext = Double.parseDouble(fields[6]);
			int positionState = Integer.parseInt(fields[7]);
			return new Entry(dimension, new ChunkPos(x, z),
				new RngCapture.PartitionState(new RngCapture.State(kind, seed, haveNext, nextNext), positionState));
		} catch (RuntimeException unreadable) {
			return null;
		}
	}
}
