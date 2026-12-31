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
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** The preparation pair a cross-owner consolidation travels on: the source's observation and the receipt for it. */
class ConsolidationPacketsTest {
    private static final Identifier WORLD = Identifier.fromNamespaceAndPath("minecraft", "overworld");
    private static final UUID HISTORY = new UUID(0, 7);

    @Test
    void anAttemptAnswerRoundTrips() {
        var answer = new ConsolidationPackets.Attempt(7L, false);
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            ConsolidationPackets.Attempt.CODEC.encode(buf, answer);
            assertEquals(answer, ConsolidationPackets.Attempt.CODEC.decode(buf));
        } finally {
            buf.release();
        }
        assertThrows(IllegalArgumentException.class, () -> new ConsolidationPackets.Attempt(0L, true));
    }

    @Test
    void aPreparedObservationRoundTrips() {
        var prepared = new ConsolidationPackets.Prepared(List.of(
                new ConsolidationPackets.History(WORLD, HISTORY, 12, Map.of(new ChunkPos(3, -7), 4L, new ChunkPos(-2, 5), 9L)),
                new ConsolidationPackets.History(WORLD, HISTORY, 40, Map.of(new ChunkPos(8, 8), 1L))));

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
        var first = new ConsolidationPackets.History(WORLD, HISTORY, 1, Map.of(new ChunkPos(0, 0), 1L));
        var second = new ConsolidationPackets.History(WORLD, HISTORY, 2, Map.of(new ChunkPos(0, 0), 2L));

        assertThrows(IllegalArgumentException.class,
                () -> new ConsolidationPackets.Prepared(List.of(first, second)));
    }

    @Test
    void anEmptyObservationIsRefused() {
        // Each refusal names its own cause, so a check that stops refusing is caught where it stopped.
        assertEquals("invalid prepared observation", assertThrows(IllegalArgumentException.class,
                () -> new ConsolidationPackets.Prepared(List.of())).getMessage());
        assertEquals("invalid history member count", assertThrows(IllegalArgumentException.class,
                () -> new ConsolidationPackets.History(WORLD, HISTORY, 0, Map.of())).getMessage());
        assertEquals("invalid consolidation receipt", assertThrows(IllegalArgumentException.class,
                () -> new ConsolidationPackets.Applied(WORLD, Set.of(), true)).getMessage());
    }

    @Test
    void aHistoryMemberThatIsNotCanonicalIsRefusedOnRead() {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeVarInt(1);
        CoWorldPackets.writeIntLengthUtf(buf, WORLD.toString(), ConsolidationPackets.MAX_DIMENSION_BYTES);
        buf.writeUUID(HISTORY);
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
                Identifier.fromNamespaceAndPath("minecraft", longPath), HISTORY, 1, Map.of(new ChunkPos(0, 0), 1L));
        var prepared = new ConsolidationPackets.Prepared(List.of(history));
        var buf = new FriendlyByteBuf(Unpooled.buffer());

        assertThrows(IllegalArgumentException.class, () -> ConsolidationPackets.Prepared.CODEC.encode(buf, prepared));
    }

    @Test
    void aHistoryWithoutAnIdIsRefused() {
        assertThrows(IllegalArgumentException.class,
                () -> new ConsolidationPackets.History(WORLD, null, 1, Map.of(new ChunkPos(0, 0), 1L)));
    }

    @Test
    void aNegativeBoundaryOrVersionIsRefused() {
        assertThrows(IllegalArgumentException.class,
                () -> new ConsolidationPackets.History(WORLD, HISTORY, -1, Map.of(new ChunkPos(0, 0), 1L)));
        assertThrows(IllegalArgumentException.class,
                () -> new ConsolidationPackets.History(WORLD, HISTORY, 1, Map.of(new ChunkPos(0, 0), -1L)));
    }

    @Test
    void aHistoryBeyondItsMemberBoundIsRefused() {
        var versions = new java.util.HashMap<ChunkPos, Long>();
        for (int index = 0; index <= ConsolidationPackets.MAX_HISTORY_CHUNKS; index++) {
            versions.put(new ChunkPos(index, 0), 1L);
        }

        assertEquals("invalid history member count", assertThrows(IllegalArgumentException.class,
                () -> new ConsolidationPackets.History(WORLD, HISTORY, 1, versions)).getMessage());
    }

    @Test
    void anObservationBeyondItsHistoryBoundIsRefused() {
        var histories = new java.util.ArrayList<ConsolidationPackets.History>();
        for (int index = 0; index <= ConsolidationPackets.MAX_HISTORIES; index++) {
            histories.add(new ConsolidationPackets.History(WORLD, HISTORY, 1, Map.of(new ChunkPos(index, 0), 1L)));
        }

        assertEquals("invalid prepared observation", assertThrows(IllegalArgumentException.class,
                () -> new ConsolidationPackets.Prepared(histories)).getMessage());
    }

    @Test
    void aReceiptBeyondItsMemberBoundIsRefused() {
        var chunks = new java.util.HashSet<ChunkPos>();
        int bound = ConsolidationPackets.MAX_HISTORY_CHUNKS * ConsolidationPackets.MAX_HISTORIES;
        for (int index = 0; index <= bound; index++) {
            chunks.add(new ChunkPos(index, 0));
        }

        assertEquals("invalid consolidation receipt", assertThrows(IllegalArgumentException.class,
                () -> new ConsolidationPackets.Applied(WORLD, chunks, true)).getMessage());
    }

    @Test
    void anEmptyMemberCountOnTheWireIsRefused() {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeVarInt(0);

        // The count is refused where it is read, not later by the record it would have built empty.
        var thrown = assertThrows(IllegalArgumentException.class,
                () -> ConsolidationPackets.Prepared.CODEC.decode(buf));
        assertEquals("invalid member count", thrown.getMessage());
    }

    @Test
    void aDimensionThatIsNotAnIdentifierIsRefusedOnRead() {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeVarInt(1);
        CoWorldPackets.writeIntLengthUtf(buf, "not a valid identifier", ConsolidationPackets.MAX_DIMENSION_BYTES);
        buf.writeUUID(HISTORY);
        buf.writeLong(1);
        buf.writeVarInt(1);
        buf.writeInt(0);
        buf.writeInt(0);
        buf.writeLong(1);

        assertThrows(IllegalArgumentException.class, () -> ConsolidationPackets.Prepared.CODEC.decode(buf));
    }

    @Test
    void theLowestLegalBoundaryAndVersionRoundTrip() {
        // Zero is legal for both, and only a payload that carries it tells a `>= 0` refusal apart from a `< 0` one.
        var prepared = new ConsolidationPackets.Prepared(List.of(
                new ConsolidationPackets.History(WORLD, HISTORY, 0, Map.of(new ChunkPos(0, 0), 0L))));

        assertEquals(prepared, roundTrip(ConsolidationPackets.Prepared.CODEC, prepared));
    }

    @Test
    void aHistoryAtExactlyItsMemberBoundIsAccepted() {
        var versions = new java.util.HashMap<ChunkPos, Long>();
        for (int index = 0; index < ConsolidationPackets.MAX_HISTORY_CHUNKS; index++) {
            versions.put(new ChunkPos(index, 0), 1L);
        }

        var history = new ConsolidationPackets.History(WORLD, HISTORY, 1, versions);

        assertEquals(ConsolidationPackets.MAX_HISTORY_CHUNKS, history.versions().size());
    }

    @Test
    void anObservationAtExactlyItsHistoryBoundIsAccepted() {
        var histories = new java.util.ArrayList<ConsolidationPackets.History>();
        for (int index = 0; index < ConsolidationPackets.MAX_HISTORIES; index++) {
            histories.add(new ConsolidationPackets.History(WORLD, HISTORY, 1, Map.of(new ChunkPos(index, 0), 1L)));
        }

        assertEquals(ConsolidationPackets.MAX_HISTORIES, new ConsolidationPackets.Prepared(histories).histories().size());
    }

    @Test
    void aReceiptAtExactlyItsMemberBoundIsAccepted() {
        var chunks = new java.util.HashSet<ChunkPos>();
        int bound = ConsolidationPackets.MAX_HISTORY_CHUNKS * ConsolidationPackets.MAX_HISTORIES;
        for (int index = 0; index < bound; index++) {
            chunks.add(new ChunkPos(index, 0));
        }

        assertEquals(bound, new ConsolidationPackets.Applied(WORLD, chunks, true).chunks().size());
    }

    @Test
    void aMemberCountAtExactlyItsBoundIsAcceptedOnTheWire() {
        var versions = new java.util.LinkedHashMap<ChunkPos, Long>();
        for (int index = 0; index < ConsolidationPackets.MAX_HISTORY_CHUNKS; index++) {
            versions.put(new ChunkPos(index, 0), 1L);
        }
        var prepared = new ConsolidationPackets.Prepared(List.of(
                new ConsolidationPackets.History(WORLD, HISTORY, 1, versions)));

        assertEquals(prepared, roundTrip(ConsolidationPackets.Prepared.CODEC, prepared));
    }

    @Test
    void aReceiptWithOneMemberAtTheOriginRoundTrips() {
        // The first member is the one the canonical-order check must not reject.
        var applied = new ConsolidationPackets.Applied(WORLD, Set.of(new ChunkPos(0, 0)), true);

        assertEquals(applied, roundTrip(ConsolidationPackets.Applied.CODEC, applied));
    }

    @Test
    void aReceiptAtExactlyItsMemberBoundIsAcceptedOnTheWire() {
        int bound = ConsolidationPackets.MAX_HISTORY_CHUNKS * ConsolidationPackets.MAX_HISTORIES;
        var chunks = new java.util.HashSet<ChunkPos>();
        for (int index = 0; index < bound; index++) {
            chunks.add(new ChunkPos(index, 0));
        }
        var applied = new ConsolidationPackets.Applied(WORLD, chunks, true);

        assertEquals(applied, roundTrip(ConsolidationPackets.Applied.CODEC, applied));
    }

    @Test
    void eachPayloadAnswersItsOwnType() {
        var prepared = new ConsolidationPackets.Prepared(List.of(
                new ConsolidationPackets.History(WORLD, HISTORY, 1, Map.of(new ChunkPos(0, 0), 1L))));
        var applied = new ConsolidationPackets.Applied(WORLD, Set.of(new ChunkPos(0, 0)), true);

        assertEquals(ConsolidationPackets.Prepared.TYPE, prepared.type());
        assertEquals(ConsolidationPackets.Applied.TYPE, applied.type());
        assertEquals(ConsolidationPackets.PrepareRequest.TYPE,
                new ConsolidationPackets.PrepareRequest(WORLD, Set.of(new ChunkPos(0, 0))).type());
        assertEquals(ConsolidationPackets.Attempt.TYPE, new ConsolidationPackets.Attempt(7L, true).type());
    }

    @Test
    void aPrepareRequestRoundTrips() {
        var request = new ConsolidationPackets.PrepareRequest(WORLD,
                Set.of(new ChunkPos(0, 0), new ChunkPos(-3, 4)));

        assertEquals(request, roundTrip(ConsolidationPackets.PrepareRequest.CODEC, request));
    }

    @Test
    void aPrepareRequestWithoutChunksIsRefused() {
        assertEquals("invalid consolidation prepare request", assertThrows(IllegalArgumentException.class,
                () -> new ConsolidationPackets.PrepareRequest(WORLD, Set.of())).getMessage());
    }

    @Test
    void aPrepareRequestAtExactlyItsMemberBoundIsAccepted() {
        int bound = ConsolidationPackets.MAX_HISTORY_CHUNKS * ConsolidationPackets.MAX_HISTORIES;
        var chunks = new java.util.HashSet<ChunkPos>();
        for (int index = 0; index < bound; index++) {
            chunks.add(new ChunkPos(index, 0));
        }

        assertEquals(bound, new ConsolidationPackets.PrepareRequest(WORLD, chunks).chunks().size());
    }

    @Test
    void aPrepareRequestBeyondItsMemberBoundIsRefused() {
        int bound = ConsolidationPackets.MAX_HISTORY_CHUNKS * ConsolidationPackets.MAX_HISTORIES;
        var chunks = new java.util.HashSet<ChunkPos>();
        for (int index = 0; index <= bound; index++) {
            chunks.add(new ChunkPos(index, 0));
        }

        assertEquals("invalid consolidation prepare request", assertThrows(IllegalArgumentException.class,
                () -> new ConsolidationPackets.PrepareRequest(WORLD, chunks)).getMessage());
    }

    @Test
    void aReceiptNamingTheSameChunkTwiceIsRefusedOnRead() {
        // The canonical order is strict, so a repeated member is refused instead of quietly deduplicated.
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        CoWorldPackets.writeIntLengthUtf(buf, WORLD.toString(), ConsolidationPackets.MAX_DIMENSION_BYTES);
        buf.writeVarInt(2);
        buf.writeInt(0);
        buf.writeInt(0);
        buf.writeInt(0);
        buf.writeInt(0);
        buf.writeBoolean(true);

        assertThrows(IllegalArgumentException.class, () -> ConsolidationPackets.Applied.CODEC.decode(buf));
    }

    @Test
    void aHistoryNamingTheSameChunkTwiceIsRefusedOnRead() {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeVarInt(1);
        CoWorldPackets.writeIntLengthUtf(buf, WORLD.toString(), ConsolidationPackets.MAX_DIMENSION_BYTES);
        buf.writeUUID(HISTORY);
        buf.writeLong(1);
        buf.writeVarInt(2);
        buf.writeInt(0);
        buf.writeInt(0);
        buf.writeLong(1);
        buf.writeInt(0);
        buf.writeInt(0);
        buf.writeLong(1);

        assertThrows(IllegalArgumentException.class, () -> ConsolidationPackets.Prepared.CODEC.decode(buf));
    }

    @Test
    void aPrepareRequestNamingNoChunkIsRefused() {
        var chunks = new java.util.HashSet<ChunkPos>();
        chunks.add(null);

        assertThrows(IllegalArgumentException.class, () -> new ConsolidationPackets.PrepareRequest(WORLD, chunks));
    }

    @Test
    void aPrepareRequestWhoseMembersAreNotCanonicalIsRefusedOnRead() {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        CoWorldPackets.writeIntLengthUtf(buf, WORLD.toString(), ConsolidationPackets.MAX_DIMENSION_BYTES);
        buf.writeVarInt(2);
        buf.writeInt(1);
        buf.writeInt(1);
        buf.writeInt(0);
        buf.writeInt(0);

        assertThrows(IllegalArgumentException.class, () -> ConsolidationPackets.PrepareRequest.CODEC.decode(buf));
    }

    @Test
    void aPrepareRequestWithTrailingBytesIsRefused() {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        ConsolidationPackets.PrepareRequest.CODEC.encode(buf,
                new ConsolidationPackets.PrepareRequest(WORLD, Set.of(new ChunkPos(0, 0))));
        buf.writeByte(0);

        assertThrows(IllegalArgumentException.class, () -> ConsolidationPackets.PrepareRequest.CODEC.decode(buf));
    }

    private static <T> T roundTrip(StreamCodec<FriendlyByteBuf, T> codec, T value) {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        codec.encode(buf, value);
        return codec.decode(buf);
    }
}
