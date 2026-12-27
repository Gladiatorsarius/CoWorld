package gladiatorsarius.coworld.common.protocol;

import gladiatorsarius.coworld.common.redstone.BandSummary;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * One side of one border boundary, as the summary its capturing side packed.
 *
 * <p>A summary travels whole or not at all: the payload is bounded by {@link BandSummary#MAX_SUMMARY_BYTES},
 * well below the link's frame limit, so a band is never fragmented and a reader never has to reassemble a
 * partial band that would read as known air. An unreadable or oversized payload is refused by the codec, which
 * leaves the boundary unresolved instead of publishing a repaired summary.
 */
public final class RedstonePackets {
    public static final int BAND_SUMMARY_LIMIT = BandSummary.MAX_SUMMARY_BYTES;

    private RedstonePackets() {}

    public record Band(BandSummary summary) implements CustomPacketPayload {
        public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "band_summary");
        public static final Type<Band> TYPE = new Type<>(ID);
        public static final StreamCodec<FriendlyByteBuf, Band> CODEC = StreamCodec.of(Band::encode, Band::decode);

        public Band {
            if (summary == null) {
                throw new IllegalArgumentException("band summary is required");
            }
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        private static void encode(FriendlyByteBuf buf, Band value) {
            byte[] bytes = value.summary.toBytes();
            buf.writeVarInt(bytes.length);
            buf.writeBytes(bytes);
        }

        private static Band decode(FriendlyByteBuf buf) {
            int length = buf.readVarInt();
            if (length <= 0 || length > BAND_SUMMARY_LIMIT || buf.readableBytes() < length) {
                throw new IllegalArgumentException("band summary payload is outside its bound");
            }
            byte[] bytes = new byte[length];
            buf.readBytes(bytes);
            return new Band(BandSummary.fromBytes(bytes));
        }
    }
}
