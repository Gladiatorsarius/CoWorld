package gladiatorsarius.coworld.common.protocol;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** The preparation pair a cross-owner consolidation travels on: the source's observation and the receipt for it. */
class ConsolidationPacketsTest {
    private static final Identifier WORLD = Identifier.fromNamespaceAndPath("minecraft", "overworld");

    @Test
    void aPreparedObservationRoundTrips() {
        var prepared = new ConsolidationPackets.Prepared(List.of(
                new ConsolidationPackets.History(WORLD, 12, Map.of(new ChunkPos(3, -7), 4L, new ChunkPos(-2, 5), 9L)),
                new ConsolidationPackets.History(WORLD, 40, Map.of(new ChunkPos(8, 8), 1L))));

        var decoded = roundTrip(ConsolidationPackets.Prepared.CODEC, prepared);

        assertEquals(prepared, decoded);
    }

    @Test
    void aReceiptRoundTrips() {
        var applied = new ConsolidationPackets.Applied(WORLD, Set.of(new ChunkPos(-2, 5), new ChunkPos(3, -7)), true);
        var refused = new ConsolidationPackets.Applied(WORLD, Set.of(new ChunkPos(0, 0)), false);

        assertEquals(applied, roundTrip(ConsolidationPackets.Applied.CODEC, applied));
        assertEquals(refused, roundTrip(ConsolidationPackets.Applied.CODEC, refused));
    }

    @Test
    void anObservationThatNamesAMemberTwiceIsRefused() {
        var first = new ConsolidationPackets.History(WORLD, 1, Map.of(new ChunkPos(0, 0), 1L));
        var second = new ConsolidationPackets.History(WORLD, 2, Map.of(new ChunkPos(0, 0), 2L));

        assertThrows(IllegalArgumentException.class,
                () -> new ConsolidationPackets.Prepared(List.of(first, second)));
    }

    @Test
    void anEmptyObservationIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> new ConsolidationPackets.Prepared(List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> new ConsolidationPackets.History(WORLD, 0, Map.of()));
        assertThrows(IllegalArgumentException.class,
                () -> new ConsolidationPackets.Applied(WORLD, Set.of(), true));
    }

    @Test
    void aHistoryMemberThatIsNotCanonicalIsRefusedOnRead() {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeVarInt(1);
        CoWorldPackets.writeIntLengthUtf(buf, WORLD.toString(), ConsolidationPackets.MAX_DIMENSION_BYTES);
        buf.writeLong(5);
        buf.writeVarInt(2);
        // The second member sorts before the first, which a sender never writes.
        buf.writeInt(1);
        buf.writeInt(1);
        buf.writeLong(1);
        buf.writeInt(0);
        buf.writeInt(0);
        buf.writeLong(1);

        assertThrows(IllegalArgumentException.class, () -> ConsolidationPackets.Prepared.CODEC.decode(buf));
    }

    @Test
    void trailingBytesAreRefused() {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        ConsolidationPackets.Applied.CODEC.encode(buf,
                new ConsolidationPackets.Applied(WORLD, Set.of(new ChunkPos(0, 0)), true));
        buf.writeByte(0);

        assertThrows(IllegalArgumentException.class, () -> ConsolidationPackets.Applied.CODEC.decode(buf));
    }

    @Test
    void aDimensionBeyondItsBoundIsRefused() {
        var longPath = "x".repeat(ConsolidationPackets.MAX_DIMENSION_BYTES);
        var history = new ConsolidationPackets.History(
                Identifier.fromNamespaceAndPath("minecraft", longPath), 1, Map.of(new ChunkPos(0, 0), 1L));
        var prepared = new ConsolidationPackets.Prepared(List.of(history));
        var buf = new FriendlyByteBuf(Unpooled.buffer());

        assertThrows(IllegalArgumentException.class, () -> ConsolidationPackets.Prepared.CODEC.encode(buf, prepared));
    }

    private static <T> T roundTrip(StreamCodec<FriendlyByteBuf, T> codec, T value) {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        codec.encode(buf, value);
        return codec.decode(buf);
    }
}
