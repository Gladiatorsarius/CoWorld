package gladiatorsarius.coworld.common.cyclesync;

import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.world.level.ChunkPos;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Objects;

/**
 * The logical history a transfer unit's completed cycles belong to, derived from the unit itself.
 *
 * <p>docs/delta-sync.md makes a history the unit of progress: {@code CompletedCycles.History} is "a stable logical
 * history within a transfer unit", and a frontier names one per unit. Both ends of the cycle stream have to name the
 * same history for the same unit, and neither may invent one the other cannot reproduce, so the identity is derived
 * from the unit's own membership instead of being negotiated: a SHA-256 over the dimension's UTF-8 bytes and every
 * member's chunk X then Z in ascending order, with the first 16 bytes as the UUID. The same unit therefore always
 * yields the same history on the child that simulates it and on the real server that admits its cycles, and two
 * different units cannot share one.
 *
 * <p>A unit that is dissolved and later re-formed with the same members gets the same history id again. That is
 * correct: the id names the unit, not an attempt, and the frontier's owner generation is what says which epoch of
 * that unit the progress belongs to.
 *
 * <p>This derives an identifier. It does not admit, install or own anything.
 */
public final class UnitHistory {
	private UnitHistory() {
	}

	/** The one history every completed cycle of {@code unit} reports under. */
	public static CompletedCycles.History of(TransferUnit unit) {
		Objects.requireNonNull(unit, "unit");
		var chunks = new ArrayList<>(unit.chunks());
		chunks.sort(Comparator.comparingInt(ChunkPos::x).thenComparingInt(ChunkPos::z));
		var dimension = unit.dimension().toString().getBytes(StandardCharsets.UTF_8);
		var buffer = ByteBuffer.allocate(Integer.BYTES + dimension.length + Integer.BYTES + 2 * Integer.BYTES * chunks.size());
		buffer.putInt(dimension.length).put(dimension).putInt(chunks.size());
		for (var chunk : chunks) {
			buffer.putInt(chunk.x()).putInt(chunk.z());
		}
		byte[] digest = sha256(buffer.array());
		long high = ByteBuffer.wrap(digest, 0, Long.BYTES).getLong();
		long low = ByteBuffer.wrap(digest, Long.BYTES, Long.BYTES).getLong();
		return new CompletedCycles.History(unit.dimension().toString(), new java.util.UUID(high, low));
	}

	private static byte[] sha256(byte[] bytes) {
		try {
			return MessageDigest.getInstance("SHA-256").digest(bytes);
		} catch (NoSuchAlgorithmException impossible) {
			throw new IllegalStateException("SHA-256 is not available", impossible);
		}
	}
}
