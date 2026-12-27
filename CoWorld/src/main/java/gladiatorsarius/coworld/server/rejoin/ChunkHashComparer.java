package gladiatorsarius.coworld.server.rejoin;

import gladiatorsarius.coworld.common.sync.ChunkCatchUp.Boundary;

import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

/** Compares chunk content at a fixed server boundary. Does not install state or prove catch-up. */
public final class ChunkHashComparer {
	private ChunkHashComparer() {
	}

	public record ChunkKey(Identifier dimension, ChunkPos position) {
		public ChunkKey {
			Objects.requireNonNull(dimension, "dimension");
			Objects.requireNonNull(position, "position");
		}
	}

	/** Format-1 SHA-256 digest from one immutable authoritative completed-tick snapshot. */
	public record Frontier(ChunkKey chunk, Boundary boundary, byte[] digest) {
		public Frontier {
			Objects.requireNonNull(chunk, "chunk");
			Objects.requireNonNull(boundary, "boundary");
			digest = copyDigest(digest);
		}

		@Override
		public byte[] digest() {
			return digest.clone();
		}
	}

	/** Caller-supplied digest of a completed entry verified for the compatible cache and adapter. */
	public record VerifiedCacheHash(ChunkKey chunk, byte[] digest) {
		public VerifiedCacheHash {
			Objects.requireNonNull(chunk, "chunk");
			digest = copyDigest(digest);
		}

		@Override
		public byte[] digest() {
			return digest.clone();
		}
	}

	public enum Decision { REUSE_WITH_CATCH_UP, REPLACEMENT, MISSING }

	public record Comparison(Decision decision, Frontier frontier) {}

	/**
	 * Supply no cached digest for incomplete, incompatible, or unverified data. A wrong-key digest
	 * is also missing for this chunk. All paths start at the server frontier, never a cached version.
	 * The caller must retain changes after that boundary for ordered catch-up, including on a match.
	 */
	public static Comparison compare(Frontier frontier, Optional<VerifiedCacheHash> cached) {
		Objects.requireNonNull(frontier, "frontier");
		var entry = cached.orElse(null);
		if (entry == null || !frontier.chunk.equals(entry.chunk)) {
			return new Comparison(Decision.MISSING, frontier);
		}
		return new Comparison(Arrays.equals(frontier.digest, entry.digest)
			? Decision.REUSE_WITH_CATCH_UP : Decision.REPLACEMENT, frontier);
	}

	private static byte[] copyDigest(byte[] digest) {
		if (digest.length != 32) throw new IllegalArgumentException("digest must be 32 bytes");
		return digest.clone();
	}
}
