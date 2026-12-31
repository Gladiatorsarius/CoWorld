package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * The digest of the canonical state this child last exchanged with the real server for each chunk it holds.
 *
 * <p>A rejoin question asks a child whether it still holds the copy the real server sent it, and the answer is a
 * digest. Hashing the child's live chunk does not answer that question: the chunk has kept ticking since the install -
 * a mob moved, a scheduled tick ran, the level's own sub-tick counter advanced - so the canonical a capture produces
 * now is not the canonical the snapshot named, and a perfectly installed chunk reads as replaced. Run 52943036443 is
 * that: every one of the seventeen declared chunks was answered {@code REPLACEMENT}.
 *
 * <p>So the digest that answers a rejoin is the one taken from the bytes themselves, at the moment they cross this
 * child's boundary: the snapshot it installed, or the state it handed back. Those are the exact canonical bytes the
 * real server produced for the chunk, so a chunk the server has not changed since compares equal - which is what
 * "do you still hold the copy I sent you" means.
 *
 * <p>Fail closed: a chunk with no recorded digest is answered from its live content as before, and a chunk the child
 * could not verify forgets its digest rather than answering with a state it does not hold. Server thread only, like the
 * installs and hand-backs that write here.
 */
public final class SubServerChunkDigests {
	private final Map<ChunkHashComparer.ChunkKey, byte[]> digests = new LinkedHashMap<>();

	/** Keep the digest of one canonical state this child received or handed back; a later state replaces an earlier. */
	public void record(Identifier dimension, ChunkPos position, byte[] digest) {
		Objects.requireNonNull(dimension, "dimension");
		Objects.requireNonNull(position, "position");
		Objects.requireNonNull(digest, "digest");
		digests.put(new ChunkHashComparer.ChunkKey(dimension, position), digest.clone());
	}

	/**
	 * The digest of the last canonical state this child exchanged for the chunk, or null when it has none.
	 *
	 * <p>A copy, so a caller cannot change the store through the array it is answered with.
	 */
	public byte[] digest(Identifier dimension, ChunkPos position) {
		Objects.requireNonNull(dimension, "dimension");
		Objects.requireNonNull(position, "position");
		byte[] digest = digests.get(new ChunkHashComparer.ChunkKey(dimension, position));
		return digest == null ? null : digest.clone();
	}

	/** A chunk this child can no longer vouch for: its digest stops being an answer. */
	public void forget(Identifier dimension, ChunkPos position) {
		Objects.requireNonNull(dimension, "dimension");
		Objects.requireNonNull(position, "position");
		digests.remove(new ChunkHashComparer.ChunkKey(dimension, position));
	}

	/** Every recorded digest, by dimension and chunk: what a store beside the world has to keep. */
	public Map<Identifier, Map<ChunkPos, byte[]>> byDimension() {
		Map<Identifier, Map<ChunkPos, byte[]>> byDimension = new LinkedHashMap<>();
		for (var entry : digests.entrySet()) {
			byDimension.computeIfAbsent(entry.getKey().dimension(), ignored -> new LinkedHashMap<>())
				.put(entry.getKey().position(), entry.getValue().clone());
		}
		return byDimension;
	}

	/** How many chunks this child can answer with a digest it exchanged rather than one it recomputed. */
	public int size() {
		return digests.size();
	}
}
