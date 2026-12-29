package gladiatorsarius.coworld.common.protocol;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.nio.charset.CharacterCodingException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The preparation half of a cross-owner consolidation: what a source prepared, and the real server's receipt.
 *
 * <p>docs/redstone.md keeps a resulting set that spans owners under one hold, and the ledger's preparation evidence
 * is a source's observation for that exact hold plus the destination's receipt for it. Neither travels with the stop
 * protocol: a stop is the source's final state at a completed tick, while preparation is the boundary the source
 * staged the destination at, before it is asked to stop. This is that pair, and nothing else - it carries no
 * ownership, no reservation, no stop and no permission to pause, resume or install anything.
 *
 * <p>Every list is bounded and every chunk list is canonical, so a peer cannot make the receiver build an
 * unordered or duplicated observation, and an unreadable payload is refused whole rather than repaired into a
 * plausible one.
 */
public final class ConsolidationPackets {
    /** How many histories one source's prepared observation may name. A partition spans a handful of units. */
    public static final int MAX_HISTORIES = 64;
    /** How many chunks one history may carry. */
    public static final int MAX_HISTORY_CHUNKS = HandoverPackets.MAX_UNIT_CHUNKS;
    public static final int MAX_DIMENSION_BYTES = HandoverPackets.MAX_DIMENSION_BYTES;

    private static final Comparator<ChunkPos> CHUNK_ORDER = Comparator.comparingInt(ChunkPos::x).thenComparingInt(ChunkPos::z);

    private ConsolidationPackets() {
    }

    /**
     * One history the source holds, as it prepared it: the history it belongs to, the completed tick its members share
     * and each chunk's version at that tick. The history id is what the destination's own installed scope is keyed by,
     * so the receipt compares like with like. The generation is not here: the real server knows the generation it holds
     * each member at, so it supplies that rather than trusting a peer's claim about it.
     */
    public record History(Identifier dimension, UUID id, long completedTick, Map<ChunkPos, Long> versions) {
        public History {
            if (dimension == null || id == null || completedTick < 0) {
                throw new IllegalArgumentException("invalid history boundary");
            }
            if (versions == null || versions.isEmpty() || versions.size() > MAX_HISTORY_CHUNKS) {
                throw new IllegalArgumentException("invalid history member count");
            }
            for (var member : versions.entrySet()) {
                if (member.getKey() == null || member.getValue() == null || member.getValue() < 0) {
                    throw new IllegalArgumentException("invalid history member");
                }
            }
            versions = Map.copyOf(versions);
        }
    }

    /**
     * Source to the real server: the exact state this source prepared for one consolidation hold. The hold is found
     * by the union of the chunks named here, because a unit under a live hold is unique.
     */
    public record Prepared(List<History> histories) implements CustomPacketPayload {
        public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "consolidation_prepared");
        public static final Type<Prepared> TYPE = new Type<>(ID);
        public static final StreamCodec<FriendlyByteBuf, Prepared> CODEC = StreamCodec.of(Prepared::encode, Prepared::decode);

        public Prepared {
            if (histories == null || histories.isEmpty() || histories.size() > MAX_HISTORIES) {
                throw new IllegalArgumentException("invalid prepared observation");
            }
            Set<ChunkPos> seen = new HashSet<>();
            for (var history : histories) {
                if (history == null) throw new IllegalArgumentException("invalid prepared observation");
                for (var chunk : history.versions().keySet()) {
                    // A member named by two histories is not one observation, and a hold covers each member once.
                    if (!seen.add(chunk)) throw new IllegalArgumentException("member named by two histories");
                }
            }
            histories = List.copyOf(histories);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        private static void encode(FriendlyByteBuf buf, Prepared value) {
            writeCount(buf, value.histories.size());
            for (var history : value.histories) {
                writeDimension(buf, history.dimension());
                buf.writeUUID(history.id());
                buf.writeLong(history.completedTick());
                List<ChunkPos> chunks = ordered(history.versions().keySet());
                writeCount(buf, chunks.size());
                for (var chunk : chunks) {
                    buf.writeInt(chunk.x());
                    buf.writeInt(chunk.z());
                    buf.writeLong(history.versions().get(chunk));
                }
            }
        }

        private static Prepared decode(FriendlyByteBuf buf) {
            try {
                int count = readCount(buf, MAX_HISTORIES);
                List<History> histories = new ArrayList<>(count);
                for (int index = 0; index < count; index++) {
                    Identifier dimension = readDimension(buf);
                    UUID id = buf.readUUID();
                    long completedTick = buf.readLong();
                    int members = readCount(buf, MAX_HISTORY_CHUNKS);
                    Map<ChunkPos, Long> versions = new LinkedHashMap<>();
                    int previousX = 0;
                    int previousZ = 0;
                    for (int member = 0; member < members; member++) {
                        int x = buf.readInt();
                        int z = buf.readInt();
                        if (member > 0 && CHUNK_ORDER.compare(new ChunkPos(previousX, previousZ), new ChunkPos(x, z)) >= 0) {
                            throw new IllegalArgumentException("history members are not canonical");
                        }
                        versions.put(new ChunkPos(x, z), buf.readLong());
                        previousX = x;
                        previousZ = z;
                    }
                    histories.add(new History(dimension, id, completedTick, versions));
                }
                requireFullyRead(buf);
                return new Prepared(histories);
            } catch (CharacterCodingException exception) {
                throw new IllegalArgumentException("invalid prepared observation encoding", exception);
            }
        }
    }

    /**
     * Real server to a source: report the observation you prepared for the hold on these chunks. It is the question the
     * pair exists for - a source cannot know a hold was placed, because the hold exists only on the real server - and
     * it names no attempt: the hold, not an offer, is what the observation belongs to.
     */
    public record PrepareRequest(Identifier dimension, Set<ChunkPos> chunks) implements CustomPacketPayload {
        public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "consolidation_prepare");
        public static final Type<PrepareRequest> TYPE = new Type<>(ID);
        public static final StreamCodec<FriendlyByteBuf, PrepareRequest> CODEC =
                StreamCodec.of(PrepareRequest::encode, PrepareRequest::decode);

        public PrepareRequest {
            if (dimension == null || chunks == null || chunks.isEmpty()
                    || chunks.size() > MAX_HISTORY_CHUNKS * MAX_HISTORIES) {
                throw new IllegalArgumentException("invalid consolidation prepare request");
            }
            for (var chunk : chunks) {
                if (chunk == null) throw new IllegalArgumentException("invalid consolidation prepare request");
            }
            chunks = Set.copyOf(chunks);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        private static void encode(FriendlyByteBuf buf, PrepareRequest value) {
            writeDimension(buf, value.dimension);
            writeChunks(buf, value.chunks);
        }

        private static PrepareRequest decode(FriendlyByteBuf buf) {
            try {
                Identifier dimension = readDimension(buf);
                Set<ChunkPos> chunks = readChunks(buf);
                requireFullyRead(buf);
                return new PrepareRequest(dimension, chunks);
            } catch (CharacterCodingException exception) {
                throw new IllegalArgumentException("invalid consolidation prepare request encoding", exception);
            }
        }
    }

    /**
     * Real server to the source: the destination applied exactly the observation the source prepared, or refused it.
     * It answers the prepared observation whose members are these chunks in this dimension, and says nothing about a
     * stop, a commit or any later phase.
     */
    public record Applied(Identifier dimension, Set<ChunkPos> chunks, boolean accepted) implements CustomPacketPayload {
        public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "consolidation_applied");
        public static final Type<Applied> TYPE = new Type<>(ID);
        public static final StreamCodec<FriendlyByteBuf, Applied> CODEC = StreamCodec.of(Applied::encode, Applied::decode);

        public Applied {
            if (dimension == null || chunks == null || chunks.isEmpty() || chunks.size() > MAX_HISTORY_CHUNKS * MAX_HISTORIES) {
                throw new IllegalArgumentException("invalid consolidation receipt");
            }
            for (var chunk : chunks) {
                if (chunk == null) throw new IllegalArgumentException("invalid consolidation receipt");
            }
            chunks = Set.copyOf(chunks);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        private static void encode(FriendlyByteBuf buf, Applied value) {
            writeDimension(buf, value.dimension);
            writeChunks(buf, value.chunks);
            buf.writeBoolean(value.accepted);
        }

        private static Applied decode(FriendlyByteBuf buf) {
            try {
                Identifier dimension = readDimension(buf);
                Set<ChunkPos> chunks = readChunks(buf);
                boolean accepted = buf.readBoolean();
                requireFullyRead(buf);
                return new Applied(dimension, chunks, accepted);
            } catch (CharacterCodingException exception) {
                throw new IllegalArgumentException("invalid consolidation receipt encoding", exception);
            }
        }
    }

    /**
     * Source to the real server: whether this source holds the exact consolidation attempt an offer named.
     *
     * <p>The offer itself travels as a handover offer, because that is the message a source already answers a stop
     * from. This is the answer the handover protocol does not have: the real server may not ask a source to stop an
     * attempt that source does not hold, and nothing else in the handover exchange says that it does. It carries no
     * boundary, no ownership and no permission to stop, pause or install anything.
     */
    public record Attempt(long attemptId, boolean held) implements CustomPacketPayload {
        public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "consolidation_attempt");
        public static final Type<Attempt> TYPE = new Type<>(ID);
        public static final StreamCodec<FriendlyByteBuf, Attempt> CODEC =
            StreamCodec.of(Attempt::encode, Attempt::decode);

        public Attempt {
            if (attemptId <= 0) throw new IllegalArgumentException("invalid consolidation attempt");
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        private static void encode(FriendlyByteBuf buf, Attempt value) {
            buf.writeLong(value.attemptId());
            buf.writeBoolean(value.held());
        }

        private static Attempt decode(FriendlyByteBuf buf) {
            return new Attempt(buf.readLong(), buf.readBoolean());
        }
    }

    private static void writeChunks(FriendlyByteBuf buf, Set<ChunkPos> chunks) {
        List<ChunkPos> ordered = ordered(chunks);
        writeCount(buf, ordered.size());
        for (var chunk : ordered) {
            buf.writeInt(chunk.x());
            buf.writeInt(chunk.z());
        }
    }

    private static Set<ChunkPos> readChunks(FriendlyByteBuf buf) {
        int count = readCount(buf, MAX_HISTORY_CHUNKS * MAX_HISTORIES);
        Set<ChunkPos> chunks = new LinkedHashSet<>();
        int previousX = 0;
        int previousZ = 0;
        for (int index = 0; index < count; index++) {
            int x = buf.readInt();
            int z = buf.readInt();
            if (index > 0 && CHUNK_ORDER.compare(new ChunkPos(previousX, previousZ), new ChunkPos(x, z)) >= 0) {
                throw new IllegalArgumentException("member chunks are not canonical");
            }
            chunks.add(new ChunkPos(x, z));
            previousX = x;
            previousZ = z;
        }
        return chunks;
    }

    private static List<ChunkPos> ordered(Set<ChunkPos> chunks) {
        List<ChunkPos> ordered = new ArrayList<>(chunks);
        ordered.sort(CHUNK_ORDER);
        return ordered;
    }

    private static void writeDimension(FriendlyByteBuf buf, Identifier dimension) {
        CoWorldPackets.writeIntLengthUtf(buf, dimension.toString(), MAX_DIMENSION_BYTES);
    }

    private static Identifier readDimension(FriendlyByteBuf buf) throws CharacterCodingException {
        String value = CoWorldPackets.readIntLengthUtf(buf, MAX_DIMENSION_BYTES);
        try {
            return Identifier.parse(value);
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException("invalid dimension identifier", exception);
        }
    }

    private static void writeCount(FriendlyByteBuf buf, int count) {
        buf.writeVarInt(count);
    }

    private static int readCount(FriendlyByteBuf buf, int maximum) {
        int count = buf.readVarInt();
        if (count <= 0 || count > maximum) throw new IllegalArgumentException("invalid member count");
        return count;
    }

    private static void requireFullyRead(FriendlyByteBuf buf) {
        if (buf.isReadable()) throw new IllegalArgumentException("trailing bytes after a consolidation payload");
    }
}
