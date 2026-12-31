package gladiatorsarius.coworld.common.redstone;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * One side of one border boundary, packed for the wire: the band's two block columns as a token palette plus
 * packed indices, the captured facts and block-entity shapes beside them, and any proposal layer.
 *
 * <p>A band is 2 columns by 16 by the build height, so its cells are fixed in number and order: y ascending,
 * then the band's own z, then its own x, which is the order the resident capture reads them in. The palette
 * holds the distinct non-air tokens of that band and index 0 means an omitted cell, which the rule side reads
 * as known air. That keeps a band of one block type a few kilobytes instead of a token per cell.
 *
 * <p>Everything here is remote input once it arrives. The reader bounds the payload, the palette, the fact
 * count and every string, and refuses anything inconsistent with the band it describes: an index outside the
 * palette, a cell count that does not match the build height, a fact outside the band, a duplicate palette
 * entry, a trailing byte. A refusal is a refused boundary, never a repaired summary.
 *
 * <p>The format is a compatibility format: both endpoints must agree byte for byte, so a change to it needs a
 * new format version, not a silent reinterpretation of the old one.
 */
public record BandSummary(String dimension,
                          int boundaryFirstX, int boundaryFirstZ, int boundarySecondX, int boundarySecondZ,
                          int chunkX, int chunkZ, long generation, long version,
                          String gameVersion, String modSetIdentity, int ruleVersion,
                          int minY, int maxYExclusive, boolean factsCaptured,
                          List<String> palette, int[] indices,
                          List<Fact> facts, List<Shape> shapes, List<Proposed> proposed,
                          List<Proposal> proposals) {
    /** Wire format version. A change to the encoding needs a new one. */
    public static final int FORMAT_VERSION = 2;
    /** Bound for one summary, well below the link's frame limit, so one band never needs fragmenting. */
    public static final int MAX_SUMMARY_BYTES = 256 * 1024;
    public static final int MAX_PALETTE_TOKENS = 4096;
    public static final int MAX_FACTS = 65536;
    public static final int MAX_SHAPES = 16384;
    public static final int MAX_PROPOSED_CELLS = 16384;
    public static final int MAX_PROPOSALS = 8;
    public static final int MAX_PROPOSAL_MOVES = 64;
    public static final int MAX_PROPOSAL_DESTROYED = 64;
    public static final int MAX_DIMENSION_CHARS = 256;
    public static final int MAX_VERSION_CHARS = 64;
    public static final int MAX_IDENTITY_CHARS = 128;
    private static final int MAX_PROPERTY_CHARS = 128;
    private static final int BAND_COLUMNS = 2;
    private static final int BAND_WIDTH = 16;
    private static final int NO_FACE = -1;

    /** The four captured predicates, in the order the fact plan names them. */
    public enum Query { CONDUCTOR, SUPPORT, SIGNAL, DIRECT_SIGNAL }

    /** The six faces a faced predicate is asked about, in the game's direction order. */
    public enum Face { DOWN, UP, NORTH, SOUTH, WEST, EAST }

    /** A captured answer: a flag, a level in the vanilla range, or a captured refusal. */
    public enum AnswerKind { FLAG, LEVEL, UNKNOWN }

    /** One native predicate call, with the cell it reads and the position the predicate is asked with. */
    public record Fact(Query query, Face face, int stateX, int stateY, int stateZ,
                       int queryX, int queryY, int queryZ, AnswerKind answer, int value) {
        public Fact {
            Objects.requireNonNull(query);
            Objects.requireNonNull(answer);
            if ((query == Query.CONDUCTOR) != (face == null)) {
                throw new IllegalArgumentException("Face does not match the predicate");
            }
            if (answer == AnswerKind.LEVEL && (value < 0 || value > 15)) {
                throw new IllegalArgumentException("Signal outside the vanilla range");
            }
        }
    }

    /** The canonical shape of a cell whose shape comes from a block entity. */
    public record Shape(int x, int y, int z, String type, String shape) {
        public Shape {
            if (type.isBlank() || shape.isBlank()) {
                throw new IllegalArgumentException("Incomplete block-entity shape");
            }
        }
    }

    /**
     * One resolved piston proposal a capture was taken beside: the base, the head, every move in the proposal's own
     * order and every cell it destroys rather than moves. The boundaries it touches are not carried, because they are
     * geometry the reader recomputes rather than a second claim to trust, and neither is the band's own extent: a
     * proposal is one move, so every row is one block step and its cells may sit on either side of any boundary the
     * move reaches.
     */
    public record Proposal(int baseX, int baseY, int baseZ, int headX, int headY, int headZ,
                           List<Move> moves, List<Cell> destroyed) {
        public Proposal {
            Objects.requireNonNull(moves);
            Objects.requireNonNull(destroyed);
            moves = List.copyOf(moves);
            destroyed = List.copyOf(destroyed);
            if (moves.size() > MAX_PROPOSAL_MOVES || destroyed.size() > MAX_PROPOSAL_DESTROYED) {
                throw new IllegalArgumentException("Band proposal is too large");
            }
        }
    }

    /** One source-to-destination move of a proposal. */
    public record Move(int sourceX, int sourceY, int sourceZ, int destinationX, int destinationY, int destinationZ) {
    }

    /** One cell a proposal destroys instead of moving. */
    public record Cell(int x, int y, int z) {
    }

    /** Post-change facts for one cell, carried beside the completed facts they replace. */
    public record Proposed(int x, int y, int z, String state, Shape blockEntity, List<Fact> answers) {
        public Proposed {
            Objects.requireNonNull(state);
            answers = List.copyOf(answers);
        }
    }

    /** A summary whose capture carried no proposal layer: every capture no piston move was waiting for. */
    public BandSummary(String dimension, int boundaryFirstX, int boundaryFirstZ, int boundarySecondX,
                       int boundarySecondZ, int chunkX, int chunkZ, long generation, long version,
                       String gameVersion, String modSetIdentity, int ruleVersion, int minY, int maxYExclusive,
                       boolean factsCaptured, List<String> palette, int[] indices, List<Fact> facts,
                       List<Shape> shapes, List<Proposed> proposed) {
        this(dimension, boundaryFirstX, boundaryFirstZ, boundarySecondX, boundarySecondZ, chunkX, chunkZ,
                generation, version, gameVersion, modSetIdentity, ruleVersion, minY, maxYExclusive, factsCaptured,
                palette, indices, facts, shapes, proposed, List.of());
    }

    public BandSummary {
        Objects.requireNonNull(dimension);
        Objects.requireNonNull(gameVersion);
        Objects.requireNonNull(modSetIdentity);
        Objects.requireNonNull(palette);
        Objects.requireNonNull(indices);
        Objects.requireNonNull(facts);
        Objects.requireNonNull(shapes);
        Objects.requireNonNull(proposed);
        if (dimension.isEmpty() || dimension.length() > MAX_DIMENSION_CHARS
                || gameVersion.isEmpty() || gameVersion.length() > MAX_VERSION_CHARS
                || modSetIdentity.isEmpty() || modSetIdentity.length() > MAX_IDENTITY_CHARS
                || ruleVersion < 1) {
            throw new IllegalArgumentException("Invalid band summary identity");
        }
        if (generation < 0 || version < 0) {
            throw new IllegalArgumentException("Negative band revision");
        }
        if (minY >= maxYExclusive || maxYExclusive - minY > 4096) {
            throw new IllegalArgumentException("Invalid band build height");
        }
        if (!adjacent(boundaryFirstX, boundaryFirstZ, boundarySecondX, boundarySecondZ)) {
            throw new IllegalArgumentException("A boundary needs face-adjacent chunks");
        }
        if ((chunkX != boundaryFirstX || chunkZ != boundaryFirstZ)
                && (chunkX != boundarySecondX || chunkZ != boundarySecondZ)) {
            throw new IllegalArgumentException("Band chunk is not part of its boundary");
        }
        if (palette.isEmpty() || palette.size() > MAX_PALETTE_TOKENS) {
            throw new IllegalArgumentException("Invalid band palette");
        }
        var distinct = new java.util.HashSet<String>();
        for (String token : palette) {
            if (token == null || token.isEmpty() || token.length() > BandTokens.MAX_TOKEN_CHARS
                    || !distinct.add(token)) {
                throw new IllegalArgumentException("Invalid band palette token");
            }
        }
        if (indices.length != cells(minY, maxYExclusive)) {
            throw new IllegalArgumentException("Band cell count does not match its build height");
        }
        for (int index : indices) {
            if (index < 0 || index >= palette.size()) {
                throw new IllegalArgumentException("Band cell index outside the palette");
            }
        }
        if (facts.size() > MAX_FACTS || shapes.size() > MAX_SHAPES || proposed.size() > MAX_PROPOSED_CELLS) {
            throw new IllegalArgumentException("Band summary is too large");
        }
        Objects.requireNonNull(proposals);
        if (proposals.size() > MAX_PROPOSALS) {
            throw new IllegalArgumentException("Too many band proposals");
        }
        proposals = List.copyOf(proposals);
        for (var proposal : proposals) {
            if (proposal == null) throw new IllegalArgumentException("Incomplete band proposal");
            proposalCell(proposal.baseX(), proposal.baseY(), proposal.baseZ(), minY, maxYExclusive);
            proposalCell(proposal.headX(), proposal.headY(), proposal.headZ(), minY, maxYExclusive);
            proposalStep(proposal.baseX(), proposal.baseY(), proposal.baseZ(), proposal.headX(), proposal.headY(),
                    proposal.headZ());
            for (var move : proposal.moves()) {
                if (move == null) throw new IllegalArgumentException("Incomplete band proposal move");
                proposalCell(move.sourceX(), move.sourceY(), move.sourceZ(), minY, maxYExclusive);
                proposalCell(move.destinationX(), move.destinationY(), move.destinationZ(), minY, maxYExclusive);
                proposalStep(move.sourceX(), move.sourceY(), move.sourceZ(), move.destinationX(), move.destinationY(),
                        move.destinationZ());
            }
            for (var cell : proposal.destroyed()) {
                if (cell == null) throw new IllegalArgumentException("Incomplete band proposal cell");
                proposalCell(cell.x(), cell.y(), cell.z(), minY, maxYExclusive);
            }
        }
        facts = List.copyOf(facts);
        shapes = List.copyOf(shapes);
        proposed = List.copyOf(proposed);
        // A compact constructor assigns the fields after this body, so every check below reads the
        // parameters, not the fields.
        boolean alongX = boundaryFirstX != boundarySecondX;
        for (var fact : facts) {
            insideBand(fact.stateX(), fact.stateY(), fact.stateZ(), minY, maxYExclusive, chunkX, chunkZ,
                    boundaryFirstX, boundaryFirstZ, alongX);
            insideBand(fact.queryX(), fact.queryY(), fact.queryZ(), minY, maxYExclusive, chunkX, chunkZ,
                    boundaryFirstX, boundaryFirstZ, alongX);
        }
        for (var shape : shapes) {
            insideBand(shape.x(), shape.y(), shape.z(), minY, maxYExclusive, chunkX, chunkZ,
                    boundaryFirstX, boundaryFirstZ, alongX);
        }
        for (var cell : proposed) {
            insideBand(cell.x(), cell.y(), cell.z(), minY, maxYExclusive, chunkX, chunkZ,
                    boundaryFirstX, boundaryFirstZ, alongX);
        }
        indices = indices.clone();
    }

    @Override
    public int[] indices() {
        return indices.clone();
    }

    /** The cells one band of this build height holds: two columns of sixteen by the full height. */
    public static int cells(int minY, int maxYExclusive) {
        return BAND_COLUMNS * BAND_WIDTH * (maxYExclusive - minY);
    }

    /** Whether this band runs along x, which decides which columns it covers. */
    public boolean alongX() {
        return boundaryFirstX != boundarySecondX;
    }

    /**
     * The absolute position of one cell of this band, in the band's own canonical order: y ascending, then the
     * band's own z, then its own x, which is the order the resident capture reads and the order the packed
     * indices are written in.
     */
    public int[] cellPosition(int index) {
        int perLayer = BAND_COLUMNS * BAND_WIDTH;
        int y = minY + index / perLayer;
        int rest = index % perLayer;
        int originX = chunkX << 4;
        int originZ = chunkZ << 4;
        boolean first = chunkX == boundaryFirstX && chunkZ == boundaryFirstZ;
        int edge = first ? 14 : 0;
        if (alongX()) {
            return new int[]{originX + edge + rest % BAND_COLUMNS, y, originZ + rest / BAND_COLUMNS};
        }
        return new int[]{originX + rest % BAND_WIDTH, y, originZ + edge + rest / BAND_WIDTH};
    }

    /** The whole summary as bytes, refusing one over {@link #MAX_SUMMARY_BYTES}. */
    public byte[] toBytes() {
        var bytes = new ByteArrayOutputStream(1024);
        try (var out = new DataOutputStream(bytes)) {
            write(out);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        if (bytes.size() > MAX_SUMMARY_BYTES) {
            throw new IllegalArgumentException("Band summary exceeds its byte bound");
        }
        return bytes.toByteArray();
    }

    /** Reads one summary, refusing a payload over the bound, an unreadable one, or a trailing byte. */
    public static BandSummary fromBytes(byte[] payload) {
        Objects.requireNonNull(payload);
        if (payload.length == 0 || payload.length > MAX_SUMMARY_BYTES) {
            throw new IllegalArgumentException("Band summary payload is outside its byte bound");
        }
        try (var in = new DataInputStream(new ByteArrayInputStream(payload))) {
            var summary = read(in);
            if (in.available() != 0) {
                throw new IllegalArgumentException("Trailing bytes in band summary");
            }
            return summary;
        } catch (IOException exception) {
            throw new IllegalArgumentException("Unreadable band summary", exception);
        }
    }

    private void write(DataOutputStream out) throws IOException {
        out.writeByte(FORMAT_VERSION);
        writeString(out, dimension, MAX_DIMENSION_CHARS);
        out.writeInt(boundaryFirstX);
        out.writeInt(boundaryFirstZ);
        out.writeInt(boundarySecondX);
        out.writeInt(boundarySecondZ);
        out.writeInt(chunkX);
        out.writeInt(chunkZ);
        out.writeLong(generation);
        out.writeLong(version);
        writeString(out, gameVersion, MAX_VERSION_CHARS);
        writeString(out, modSetIdentity, MAX_IDENTITY_CHARS);
        out.writeInt(ruleVersion);
        out.writeInt(minY);
        out.writeInt(maxYExclusive);
        out.writeBoolean(factsCaptured);
        out.writeInt(palette.size());
        for (String token : palette) {
            writeString(out, token, BandTokens.MAX_TOKEN_CHARS);
        }
        int bits = bits(palette.size());
        out.writeByte(bits);
        writeIndicesLive(out, bits);
        out.writeInt(facts.size());
        for (var fact : facts) {
            writeFact(out, fact);
        }
        out.writeInt(shapes.size());
        for (var shape : shapes) {
            writePosition(out, shape.x(), shape.y(), shape.z());
            writeString(out, shape.type(), MAX_PROPERTY_CHARS);
            writeString(out, shape.shape(), MAX_PROPERTY_CHARS);
        }
        out.writeInt(proposed.size());
        for (var cell : proposed) {
            writePosition(out, cell.x(), cell.y(), cell.z());
            writeString(out, cell.state(), BandTokens.MAX_TOKEN_CHARS);
            out.writeBoolean(cell.blockEntity() != null);
            if (cell.blockEntity() != null) {
                writeString(out, cell.blockEntity().type(), MAX_PROPERTY_CHARS);
                writeString(out, cell.blockEntity().shape(), MAX_PROPERTY_CHARS);
            }
            out.writeInt(cell.answers().size());
            for (var answer : cell.answers()) {
                writeFact(out, answer);
            }
        }
        out.writeInt(proposals.size());
        for (var proposal : proposals) {
            out.writeInt(proposal.baseX());
            out.writeInt(proposal.baseY());
            out.writeInt(proposal.baseZ());
            out.writeInt(proposal.headX());
            out.writeInt(proposal.headY());
            out.writeInt(proposal.headZ());
            out.writeInt(proposal.moves().size());
            for (var move : proposal.moves()) {
                out.writeInt(move.sourceX());
                out.writeInt(move.sourceY());
                out.writeInt(move.sourceZ());
                out.writeInt(move.destinationX());
                out.writeInt(move.destinationY());
                out.writeInt(move.destinationZ());
            }
            out.writeInt(proposal.destroyed().size());
            for (var cell : proposal.destroyed()) {
                out.writeInt(cell.x());
                out.writeInt(cell.y());
                out.writeInt(cell.z());
            }
        }
    }

    private static BandSummary read(DataInputStream in) throws IOException {
        int format = in.readUnsignedByte();
        if (format != FORMAT_VERSION) {
            throw new IllegalArgumentException("Unsupported band summary format");
        }
        String dimension = readString(in, MAX_DIMENSION_CHARS);
        int firstX = in.readInt();
        int firstZ = in.readInt();
        int secondX = in.readInt();
        int secondZ = in.readInt();
        int chunkX = in.readInt();
        int chunkZ = in.readInt();
        long generation = in.readLong();
        long version = in.readLong();
        String gameVersion = readString(in, MAX_VERSION_CHARS);
        String modSetIdentity = readString(in, MAX_IDENTITY_CHARS);
        int ruleVersion = in.readInt();
        int minY = in.readInt();
        int maxYExclusive = in.readInt();
        boolean factsCaptured = in.readBoolean();
        int paletteSize = readCount(in, MAX_PALETTE_TOKENS);
        var palette = new ArrayList<String>(paletteSize);
        for (int i = 0; i < paletteSize; i++) {
            palette.add(readString(in, BandTokens.MAX_TOKEN_CHARS));
        }
        int bits = in.readUnsignedByte();
        if (bits != bits(paletteSize)) {
            throw new IllegalArgumentException("Band index width does not match its palette");
        }
        int[] indices = readIndices(in, bits, cells(minY, maxYExclusive));
        int factCount = readCount(in, MAX_FACTS);
        var facts = new ArrayList<Fact>(factCount);
        for (int i = 0; i < factCount; i++) {
            facts.add(readFact(in, minY, maxYExclusive, chunkX, chunkZ));
        }
        int shapeCount = readCount(in, MAX_SHAPES);
        var shapes = new ArrayList<Shape>(shapeCount);
        for (int i = 0; i < shapeCount; i++) {
            int[] position = readPosition(in, minY, maxYExclusive, chunkX, chunkZ);
            shapes.add(new Shape(position[0], position[1], position[2],
                    readString(in, MAX_PROPERTY_CHARS), readString(in, MAX_PROPERTY_CHARS)));
        }
        int proposedCount = readCount(in, MAX_PROPOSED_CELLS);
        var proposed = new ArrayList<Proposed>(proposedCount);
        for (int i = 0; i < proposedCount; i++) {
            int[] position = readPosition(in, minY, maxYExclusive, chunkX, chunkZ);
            String state = readString(in, BandTokens.MAX_TOKEN_CHARS);
            Shape blockEntity = in.readBoolean()
                    ? new Shape(position[0], position[1], position[2],
                            readString(in, MAX_PROPERTY_CHARS), readString(in, MAX_PROPERTY_CHARS))
                    : null;
            int answers = readCount(in, MAX_FACTS);
            var factsOfCell = new ArrayList<Fact>(answers);
            for (int answer = 0; answer < answers; answer++) {
                factsOfCell.add(readFact(in, minY, maxYExclusive, chunkX, chunkZ));
            }
            proposed.add(new Proposed(position[0], position[1], position[2], state, blockEntity, factsOfCell));
        }
        int proposalCount = readCount(in, MAX_PROPOSALS);
        var proposals = new ArrayList<Proposal>(proposalCount);
        for (int i = 0; i < proposalCount; i++) {
            proposals.add(readProposal(in, minY, maxYExclusive));
        }
        return new BandSummary(dimension, firstX, firstZ, secondX, secondZ, chunkX, chunkZ, generation, version,
                gameVersion, modSetIdentity, ruleVersion, minY, maxYExclusive, factsCaptured, palette, indices,
                facts, shapes, proposed, proposals);
    }

    private static Proposal readProposal(DataInputStream in, int minY, int maxYExclusive) throws IOException {
        int[] base = readProposalCell(in, minY, maxYExclusive);
        int[] head = readProposalCell(in, minY, maxYExclusive);
        int moveCount = readCount(in, MAX_PROPOSAL_MOVES);
        var moves = new ArrayList<Move>(moveCount);
        for (int i = 0; i < moveCount; i++) {
            int[] source = readProposalCell(in, minY, maxYExclusive);
            int[] destination = readProposalCell(in, minY, maxYExclusive);
            moves.add(new Move(source[0], source[1], source[2], destination[0], destination[1], destination[2]));
        }
        int destroyedCount = readCount(in, MAX_PROPOSAL_DESTROYED);
        var destroyed = new ArrayList<Cell>(destroyedCount);
        for (int i = 0; i < destroyedCount; i++) {
            int[] cell = readProposalCell(in, minY, maxYExclusive);
            destroyed.add(new Cell(cell[0], cell[1], cell[2]));
        }
        return new Proposal(base[0], base[1], base[2], head[0], head[1], head[2], moves, destroyed);
    }

    private static int[] readProposalCell(DataInputStream in, int minY, int maxYExclusive) throws IOException {
        int x = in.readInt();
        int y = in.readInt();
        int z = in.readInt();
        proposalCell(x, y, z, minY, maxYExclusive);
        return new int[]{x, y, z};
    }

    /** A proposal cell is inside the dimension's build height: the move decides where it sits, not the band. */
    private static void proposalCell(int x, int y, int z, int minY, int maxYExclusive) {
        if (y < minY || y >= maxYExclusive) {
            throw new IllegalArgumentException("Band proposal cell outside the build height");
        }
    }

    /** Every proposal row is one block step, which is what makes the cells a move rather than a second claim. */
    private static void proposalStep(int fromX, int fromY, int fromZ, int toX, int toY, int toZ) {
        if (Math.abs(toX - fromX) + Math.abs(toY - fromY) + Math.abs(toZ - fromZ) != 1) {
            throw new IllegalArgumentException("Band proposal row is not one block step");
        }
    }

    private void writeFact(DataOutputStream out, Fact fact) throws IOException {
        out.writeByte(fact.query().ordinal());
        out.writeByte(fact.face() == null ? NO_FACE : fact.face().ordinal());
        writePosition(out, fact.stateX(), fact.stateY(), fact.stateZ());
        writePosition(out, fact.queryX(), fact.queryY(), fact.queryZ());
        out.writeByte(fact.answer().ordinal());
        out.writeInt(fact.value());
    }

    private static Fact readFact(DataInputStream in, int minY, int maxYExclusive, int chunkX, int chunkZ)
            throws IOException {
        var queries = Query.values();
        var faces = Face.values();
        var answers = AnswerKind.values();
        int query = in.readUnsignedByte();
        int face = in.readByte();
        int[] state = readPosition(in, minY, maxYExclusive, chunkX, chunkZ);
        int[] target = readPosition(in, minY, maxYExclusive, chunkX, chunkZ);
        int answer = in.readUnsignedByte();
        int value = in.readInt();
        if (query >= queries.length || answer >= answers.length || face < NO_FACE || face >= faces.length) {
            throw new IllegalArgumentException("Unknown band fact field");
        }
        return new Fact(queries[query], face == NO_FACE ? null : faces[face], state[0], state[1], state[2],
                target[0], target[1], target[2], answers[answer], value);
    }

    private void writePosition(DataOutputStream out, int x, int y, int z) throws IOException {
        out.writeByte(x - (chunkX << 4));
        out.writeByte(z - (chunkZ << 4));
        writeVarInt(out, y - minY);
    }

    private static int[] readPosition(DataInputStream in, int minY, int maxYExclusive, int chunkX, int chunkZ)
            throws IOException {
        int localX = in.readByte();
        int localZ = in.readByte();
        int offsetY = readVarInt(in);
        int x = (chunkX << 4) + localX;
        int z = (chunkZ << 4) + localZ;
        int y = minY + offsetY;
        if (y < minY || y >= maxYExclusive || (x >> 4) != chunkX || (z >> 4) != chunkZ) {
            throw new IllegalArgumentException("Band position outside the band chunk");
        }
        return new int[]{x, y, z};
    }

    private void writeIndicesLive(DataOutputStream out, int bits) throws IOException {
        long buffer = 0L;
        int held = 0;
        for (int index : indices) {
            buffer = (buffer << bits) | index;
            held += bits;
            while (held >= 8) {
                held -= 8;
                out.writeByte((int) (buffer >>> held) & 0xFF);
            }
        }
        if (held > 0) {
            out.writeByte((int) (buffer << (8 - held)) & 0xFF);
        }
    }

    private static int[] readIndices(DataInputStream in, int bits, int count) throws IOException {
        var indices = new int[count];
        long buffer = 0L;
        int held = 0;
        long mask = (1L << bits) - 1L;
        for (int i = 0; i < count; i++) {
            while (held < bits) {
                buffer = (buffer << 8) | in.readUnsignedByte();
                held += 8;
            }
            held -= bits;
            indices[i] = (int) ((buffer >>> held) & mask);
        }
        return indices;
    }

    /** Bits one palette index needs, at least one. */
    public static int bits(int paletteSize) {
        int bits = 1;
        while ((1 << bits) < paletteSize) {
            bits++;
        }
        return bits;
    }

    private static boolean adjacent(int firstX, int firstZ, int secondX, int secondZ) {
        return Math.abs((long) secondX - firstX) + Math.abs((long) secondZ - firstZ) == 1;
    }

    /**
     * Every position this summary names is a cell of this band's own two columns: its chunk, its build height,
     * and the columns that face the boundary. Anything else is a summary about a different band.
     */
    private static void insideBand(int x, int y, int z, int minY, int maxYExclusive, int chunkX, int chunkZ,
                                   int boundaryFirstX, int boundaryFirstZ, boolean alongX) {
        if (y < minY || y >= maxYExclusive || (x >> 4) != chunkX || (z >> 4) != chunkZ) {
            throw new IllegalArgumentException("Band position outside the band chunk");
        }
        boolean first = chunkX == boundaryFirstX && chunkZ == boundaryFirstZ;
        int local = (alongX ? x : z) & 15;
        if (first ? local < 14 : local > 1) {
            throw new IllegalArgumentException("Band position outside the band columns");
        }
    }

    private static int readCount(DataInputStream in, int bound) throws IOException {
        int count = in.readInt();
        if (count < 0 || count > bound) {
            throw new IllegalArgumentException("Band summary count outside its bound");
        }
        return count;
    }

    private static void writeString(DataOutputStream out, String value, int maxChars) throws IOException {
        if (value == null || value.isEmpty() || value.length() > maxChars) {
            throw new IllegalArgumentException("Invalid band summary string");
        }
        out.writeUTF(value);
    }

    private static String readString(DataInputStream in, int maxChars) throws IOException {
        String value = in.readUTF();
        if (value.isEmpty() || value.length() > maxChars) {
            throw new IllegalArgumentException("Invalid band summary string");
        }
        return value;
    }

    private static void writeVarInt(DataOutputStream out, int value) throws IOException {
        if (value < 0) {
            throw new IllegalArgumentException("Negative band offset");
        }
        int remaining = value;
        while ((remaining & ~0x7F) != 0) {
            out.writeByte((remaining & 0x7F) | 0x80);
            remaining >>>= 7;
        }
        out.writeByte(remaining);
    }

    private static int readVarInt(DataInputStream in) throws IOException {
        int value = 0;
        int shift = 0;
        while (true) {
            int read = in.readUnsignedByte();
            value |= (read & 0x7F) << shift;
            if ((read & 0x80) == 0) {
                return value;
            }
            shift += 7;
            if (shift > 28) {
                throw new IllegalArgumentException("Band offset is too long");
            }
        }
    }
}
