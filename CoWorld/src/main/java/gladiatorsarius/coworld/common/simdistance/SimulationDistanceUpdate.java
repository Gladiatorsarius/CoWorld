package gladiatorsarius.coworld.common.simdistance;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.UUID;

/**
 * Post-Accept simulation-distance update (coremodel.md, "Simulation distance update").
 *
 * <p>A bounded, session-bound follow-up, not an ownership-grant packet. The server answers nothing: an
 * accepted update only recomputes the requested radius, and a stale, malformed or wrong-session update
 * is ignored without touching the active session.
 *
 * <p>The distance is an unsigned 32-bit value, so it is carried in a {@code long} and rejected when it
 * exceeds the signed 32-bit server model. The sequence is an unsigned 64-bit monotonic counter per live
 * session, so ordering uses {@link Long#compareUnsigned}.
 */
public record SimulationDistanceUpdate(UUID sessionId, long simulationDistance, long sequence, boolean valid)
	implements CustomPacketPayload {
	public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "simulation_distance_update");
	public static final Type<SimulationDistanceUpdate> TYPE = new Type<>(ID);
	public static final int ENCODED_BYTES = 16 + 4 + 8;
	public static final StreamCodec<FriendlyByteBuf, SimulationDistanceUpdate> CODEC =
		StreamCodec.of(SimulationDistanceUpdate::encode, SimulationDistanceUpdate::decodeLenient);

	public SimulationDistanceUpdate {
		if (valid) {
			if (sessionId == null) {
				throw new IllegalArgumentException("simulation distance update requires a session ID");
			}
			if (simulationDistance < 0 || simulationDistance > Integer.MAX_VALUE) {
				throw new IllegalArgumentException("simulation distance is outside the signed 32-bit model");
			}
			if (sequence <= 0) {
				throw new IllegalArgumentException("simulation distance update sequence must be positive");
			}
		}
	}

	public static SimulationDistanceUpdate of(UUID sessionId, int simulationDistance, long sequence) {
		return new SimulationDistanceUpdate(sessionId, simulationDistance, sequence, true);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	private static void encode(FriendlyByteBuf buf, SimulationDistanceUpdate value) {
		buf.writeUUID(value.sessionId);
		buf.writeInt((int) value.simulationDistance);
		buf.writeLong(value.sequence);
	}

	/** An unreadable update becomes an invalid value instead of throwing out of the packet handler. */
	private static SimulationDistanceUpdate decodeLenient(FriendlyByteBuf buf) {
		try {
			if (buf.readableBytes() != ENCODED_BYTES) {
				throw new IllegalArgumentException("invalid simulation distance update length");
			}
			UUID sessionId = buf.readUUID();
			long simulationDistance = buf.readUnsignedInt();
			long sequence = buf.readLong();
			return new SimulationDistanceUpdate(sessionId, simulationDistance, sequence, true);
		} catch (RuntimeException exception) {
			if (buf.isReadable()) buf.skipBytes(buf.readableBytes());
			return new SimulationDistanceUpdate(null, 0, 0, false);
		}
	}
}
