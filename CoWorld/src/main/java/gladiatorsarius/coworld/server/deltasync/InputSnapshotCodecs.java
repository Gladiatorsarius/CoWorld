package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.inputsync.InputSnapshotCodec;
import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.protocol.InputPackets;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.resources.Identifier;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Objects;

/**
 * The one bounded codec for a chunk's outside-input bookkeeping as it travels with a handover: the target is the chunk
 * key the lanes are keyed by, and the payload is the one action kind the input lane carries today.
 *
 * <p>docs/delta-sync.md bounds what a member may carry, so the limits here are the same number the wire field refuses:
 * a snapshot over it fails to encode rather than being truncated, and a decoder refuses a count or a value past it
 * instead of allocating. Both values are written in the protocol's own field order, so a decoded value compares equal
 * to the one that was encoded.
 */
public final class InputSnapshotCodecs {
	/**
	 * The largest value this codec can carry: three coordinates, the string's length prefix and its worst-case modified
	 * UTF-8 encoding. A smaller bound would refuse a legal {@link InputPackets.BlockUpdate}, and a stop reply built
	 * from a lane that applied one could never be encoded.
	 */
	public static final int MAX_PAYLOAD_BYTES = 12 + 2 + 3 * InputPackets.BlockUpdate.MAX_STATE_CHARS;

	/** The byte and count bounds one member's bookkeeping may reach, matching the wire field's own cap. */
	public static final InputSnapshotCodec.Limits LIMITS = new InputSnapshotCodec.Limits(
		HandoverPackets.MAX_INPUT_SNAPSHOT_BYTES, 4096, 256, MAX_PAYLOAD_BYTES);

	private static final InputSnapshotCodec.ValueCodec<ChunkHashComparer.ChunkKey> TARGET =
		new InputSnapshotCodec.ValueCodec<>() {
			@Override
			public void write(DataOutput out, ChunkHashComparer.ChunkKey chunk) throws IOException {
				Objects.requireNonNull(chunk, "chunk");
				out.writeUTF(chunk.dimension().toString());
				out.writeInt(chunk.position().x());
				out.writeInt(chunk.position().z());
			}

			@Override
			public ChunkHashComparer.ChunkKey read(DataInput in) throws IOException {
				// A malformed identifier or an impossible position is a refusal of these bytes, not a crash in the caller:
				// the decode contract is IOException, and a stop reply reads this on the server thread.
				try {
					var dimension = Identifier.parse(in.readUTF());
					return new ChunkHashComparer.ChunkKey(dimension,
						new net.minecraft.world.level.ChunkPos(in.readInt(), in.readInt()));
				} catch (RuntimeException malformed) {
					throw new IOException("malformed chunk key", malformed);
				}
			}
		};

	private static final InputSnapshotCodec.ValueCodec<InputPackets.BlockUpdate> PAYLOAD =
		new InputSnapshotCodec.ValueCodec<>() {
			@Override
			public void write(DataOutput out, InputPackets.BlockUpdate update) throws IOException {
				Objects.requireNonNull(update, "update");
				out.writeInt(update.x());
				out.writeInt(update.y());
				out.writeInt(update.z());
				out.writeUTF(update.state());
			}

			@Override
			public InputPackets.BlockUpdate read(DataInput in) throws IOException {
				try {
					return new InputPackets.BlockUpdate(in.readInt(), in.readInt(), in.readInt(), in.readUTF());
				} catch (RuntimeException malformed) {
					throw new IOException("malformed block update", malformed);
				}
			}
		};

	/**
	 * The codec a block-update lane's bookkeeping travels as. The format carries no action-kind tag because a lane
	 * carries one kind today; a second kind needs a tag in the value, not a second codec, or a decoder cannot tell the
	 * two apart.
	 */
	public static final InputSnapshotCodec<ChunkHashComparer.ChunkKey, InputPackets.BlockUpdate> BLOCK_UPDATES =
		new InputSnapshotCodec<>(LIMITS, TARGET, PAYLOAD);

	private InputSnapshotCodecs() {
	}
}
