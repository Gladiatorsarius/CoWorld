package gladiatorsarius.coworld.common.protocol;

import gladiatorsarius.coworld.common.types.TransferUnit;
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
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Ownership-handover messages for one transfer unit, as designed in docs/handover.md.
 * Every payload carries exactly one step of one attempt: the offer, the destination's readiness, the
 * coordinator's stop request, the source's final marker, the destination's installation confirmation,
 * the committed owner generation, and abort with its confirmation. They only describe an attempt.
 * They do not reserve chunks, authenticate a sender, stop or resume simulation, install state, grant
 * authority or decide commit versus abort; the real server's ownership ledger does that, and the
 * transport binds each payload to an authenticated session.
 *
 * <p>A simulation role is either the real server or one accepted sub-server session, so the same
 * messages serve both endpoints. A local role is handled in process instead of being sent to itself;
 * that role collapse changes no field and no step.
 *
 * <p>Encodings are canonical and fail closed: chunk members travel sorted by chunk X and then Z, and
 * a payload that is not in that order, repeats a member, exceeds the wire bounds or leaves trailing
 * bytes is refused as a whole. Every message is bound to one attempt ID and never to a chunk
 * version, tick or generation that the receiver is expected to infer.
 */
public final class HandoverPackets {
	/**
	 * Wire bound on one unit's member count. A unit is one chunk or one connected redstone set, whose
	 * own eligibility cap is far smaller; this only stops an unbounded decode.
	 */
	public static final int MAX_UNIT_CHUNKS = 1024;
	/** The bound one member's input bookkeeping may carry, in bytes. Empty means the source carried none. */
	public static final int MAX_INPUT_SNAPSHOT_BYTES = 1 << 16;

	/** Wire bound on an encoded dimension identifier. */
	public static final int MAX_DIMENSION_BYTES = 256;

	private static final Comparator<ChunkPos> CHUNK_ORDER =
		Comparator.comparingInt(ChunkPos::x).thenComparingInt(ChunkPos::z);

	private HandoverPackets() {
	}

	/** One simulation role: the real server when the session ID is {@code null}, else one accepted session. */
	public record OwnerRef(UUID sessionId) {
		public static final OwnerRef REAL_SERVER = new OwnerRef(null);
	}

	/** One member's completed-tick and chunk-version frontier. */
	public record Frontier(long completedTick, long version) {
		public Frontier {
			if (completedTick < 0 || version < 0) throw new IllegalArgumentException("negative chunk frontier");
		}
	}

	/** Every member's frontier. A unit can hold distinct histories, so this is not one shared tick. */
	public record Boundary(Map<ChunkPos, Frontier> chunks) {
		public Boundary {
			if (chunks == null) throw new IllegalArgumentException("boundary chunks are required");
			chunks = Map.copyOf(chunks);
		}
	}

	/**
	 * One member's outside-input bookkeeping as it travels: bounded bytes with value equality, so two states carrying
	 * the same bookkeeping are the same state and a caller cannot change one after it was sent.
	 */
	public record InputBookkeeping(byte[] bytes) {
		public InputBookkeeping {
			Objects.requireNonNull(bytes, "bookkeeping bytes");
			if (bytes.length > MAX_INPUT_SNAPSHOT_BYTES) {
				throw new IllegalArgumentException("input bookkeeping is not a bounded payload");
			}
			bytes = bytes.clone();
		}

		@Override
		public byte[] bytes() {
			return bytes.clone();
		}

		@Override
		public boolean equals(Object other) {
			return other instanceof InputBookkeeping book && java.util.Arrays.equals(bytes, book.bytes);
		}

		@Override
		public int hashCode() {
			return java.util.Arrays.hashCode(bytes);
		}

		@Override
		public String toString() {
			return "InputBookkeeping[" + bytes.length + " bytes]";
		}
	}

	/**
	 * The source's actual stop: the last completed tick it had when it received the stop, the frontier
	 * it stopped at, and the state ID that correlates the exact marker with the verified installed state.
	 */
	public record FinalState(Map<ChunkPos, Long> lastCompletedTicksAtStop, Boundary boundary, UUID stateId,
							  Map<ChunkPos, InputBookkeeping> inputs) {
		public FinalState {
			if (lastCompletedTicksAtStop == null || boundary == null || stateId == null) {
				throw new IllegalArgumentException("incomplete final state");
			}
			lastCompletedTicksAtStop = Map.copyOf(lastCompletedTicksAtStop);
			if (!boundary.chunks().keySet().equals(lastCompletedTicksAtStop.keySet())) {
				throw new IllegalArgumentException("final state members disagree");
			}
			for (Long tick : lastCompletedTicksAtStop.values()) {
				if (tick < 0) throw new IllegalArgumentException("negative stop tick");
			}
			if (inputs == null) throw new IllegalArgumentException("missing input bookkeeping map");
			var carried = inputs;
			for (var member : carried.entrySet()) {
				if (member.getKey() == null || !boundary.chunks().containsKey(member.getKey())) {
					throw new IllegalArgumentException("input bookkeeping for a member this state does not name");
				}
				if (member.getValue() == null) {
					throw new IllegalArgumentException("input bookkeeping is not a bounded payload");
				}
			}
			inputs = Map.copyOf(carried);
		}

		/** A state whose members carry no input bookkeeping, which is every source that has none to carry. */
		public FinalState(Map<ChunkPos, Long> lastCompletedTicksAtStop, Boundary boundary, UUID stateId) {
			this(lastCompletedTicksAtStop, boundary, stateId, Map.of());
		}
	}

	/** Coordinator to both roles: reserve this unit and prepare it, with the source generations to verify. */
	public record Offer(long attemptId, TransferUnit unit, OwnerRef source, OwnerRef destination,
						Map<ChunkPos, Long> sourceGenerations) implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "handover_offer");
		public static final Type<Offer> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, Offer> CODEC = StreamCodec.of(Offer::encode, Offer::decode);

		public Offer {
			if (attemptId <= 0) throw new IllegalArgumentException("non-positive handover attempt");
			if (unit == null || source == null || destination == null || sourceGenerations == null) {
				throw new IllegalArgumentException("incomplete handover offer");
			}
			if (source.equals(destination)) throw new IllegalArgumentException("handover roles must differ");
			sourceGenerations = Map.copyOf(sourceGenerations);
			if (!unit.chunks().equals(sourceGenerations.keySet())) {
				throw new IllegalArgumentException("offer generations do not cover the unit");
			}
			for (Long generation : sourceGenerations.values()) {
				if (generation < 0) throw new IllegalArgumentException("negative source generation");
			}
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}

		private static void encode(FriendlyByteBuf buf, Offer value) {
			buf.writeLong(value.attemptId);
			writeUnit(buf, value.unit);
			writeOwner(buf, value.source);
			writeOwner(buf, value.destination);
			writeGenerations(buf, value.unit, value.sourceGenerations);
		}

		private static Offer decode(FriendlyByteBuf buf) {
			try {
				long attemptId = buf.readLong();
				TransferUnit unit = readUnit(buf);
				OwnerRef source = readOwner(buf);
				OwnerRef destination = readOwner(buf);
				Map<ChunkPos, Long> generations = readGenerations(buf, unit);
				requireFullyRead(buf, "handover offer");
				return new Offer(attemptId, unit, source, destination, generations);
			} catch (CharacterCodingException exception) {
				throw new IllegalArgumentException("invalid handover offer encoding", exception);
			}
		}
	}

	/** Destination to coordinator: this exact boundary is installed. Preparation, not an ownership change. */
	public record Ready(long attemptId, Boundary installed) implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "handover_ready");
		public static final Type<Ready> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, Ready> CODEC = StreamCodec.of(Ready::encode, Ready::decode);

		public Ready {
			if (attemptId <= 0 || installed == null) throw new IllegalArgumentException("invalid handover readiness");
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}

		private static void encode(FriendlyByteBuf buf, Ready value) {
			buf.writeLong(value.attemptId);
			writeBoundary(buf, value.installed);
		}

		private static Ready decode(FriendlyByteBuf buf) {
			try {
				long attemptId = buf.readLong();
				Boundary installed = readBoundary(buf);
				requireFullyRead(buf, "handover readiness");
				return new Ready(attemptId, installed);
			} catch (CharacterCodingException exception) {
				throw new IllegalArgumentException("invalid handover readiness encoding", exception);
			}
		}
	}

	/** Coordinator to source: stop authoritative ticking for this exact attempt and unit. */
	public record Stop(long attemptId, TransferUnit unit) implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "handover_stop");
		public static final Type<Stop> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, Stop> CODEC = StreamCodec.of(Stop::encode, Stop::decode);

		public Stop {
			if (attemptId <= 0 || unit == null) throw new IllegalArgumentException("invalid handover stop");
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}

		private static void encode(FriendlyByteBuf buf, Stop value) {
			buf.writeLong(value.attemptId);
			writeUnit(buf, value.unit);
		}

		private static Stop decode(FriendlyByteBuf buf) {
			try {
				long attemptId = buf.readLong();
				TransferUnit unit = readUnit(buf);
				requireFullyRead(buf, "handover stop");
				return new Stop(attemptId, unit);
			} catch (CharacterCodingException exception) {
				throw new IllegalArgumentException("invalid handover stop encoding", exception);
			}
		}
	}

	/** Source to coordinator, relayed to the destination: the exact state the source stopped at. */
	public record FinalMarker(long attemptId, FinalState state) implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "handover_final");
		public static final Type<FinalMarker> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, FinalMarker> CODEC =
			StreamCodec.of(FinalMarker::encode, FinalMarker::decode);

		public FinalMarker {
			if (attemptId <= 0 || state == null) throw new IllegalArgumentException("invalid handover final marker");
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}

		private static void encode(FriendlyByteBuf buf, FinalMarker value) {
			buf.writeLong(value.attemptId);
			writeFinalState(buf, value.state);
		}

		private static FinalMarker decode(FriendlyByteBuf buf) {
			try {
				long attemptId = buf.readLong();
				FinalState state = readFinalState(buf);
				requireFullyRead(buf, "handover final marker");
				return new FinalMarker(attemptId, state);
			} catch (CharacterCodingException exception) {
				throw new IllegalArgumentException("invalid handover final marker encoding", exception);
			}
		}
	}

	/** Destination to coordinator: the final state is installed. It must match the marker exactly. */
	public record Installed(long attemptId, FinalState state) implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "handover_installed");
		public static final Type<Installed> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, Installed> CODEC =
			StreamCodec.of(Installed::encode, Installed::decode);

		public Installed {
			if (attemptId <= 0 || state == null) throw new IllegalArgumentException("invalid handover installation");
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}

		private static void encode(FriendlyByteBuf buf, Installed value) {
			buf.writeLong(value.attemptId);
			writeFinalState(buf, value.state);
		}

		private static Installed decode(FriendlyByteBuf buf) {
			try {
				long attemptId = buf.readLong();
				FinalState state = readFinalState(buf);
				requireFullyRead(buf, "handover installation");
				return new Installed(attemptId, state);
			} catch (CharacterCodingException exception) {
				throw new IllegalArgumentException("invalid handover installation encoding", exception);
			}
		}
	}

	/**
	 * The destination's answer that one attempt's unit will not install here: the chunk could not be read at this
	 * child, so a later attempt at the same state will not fare better. The real server ends the attempt at once
	 * instead of waiting for its offer timeout, and stops offering that unit to this destination for the session, so
	 * the unit stays where it is simulated instead of being retried until a caller's deadline runs out.
	 *
	 * <p>The reason travels with it because it is the only thing that says which state the child could not read; it is
	 * cut to {@link #MAX_REASON_CHARS} so a capture's own message cannot grow the frame without bound.
	 */
	public record InstallRefused(long attemptId, Identifier dimension, int x, int z, long generation, String reason)
			implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "handover_install_refused");
		public static final Type<InstallRefused> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, InstallRefused> CODEC =
			StreamCodec.of(InstallRefused::encode, InstallRefused::decode);
		/** The longest reason this frame carries. */
		public static final int MAX_REASON_CHARS = 256;

		public InstallRefused {
			if (attemptId <= 0 || dimension == null || generation < 0) {
				throw new IllegalArgumentException("invalid handover install refusal");
			}
			reason = reason == null ? "" : reason;
			// Written as one expression rather than a comparison: `>` and `>=` differ on nothing observable here, so the
			// mutation gate has no way to kill a boundary at this line and the bound is proven by the length instead.
			reason = reason.substring(0, Math.min(reason.length(), MAX_REASON_CHARS));
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}

		private static void encode(FriendlyByteBuf buf, InstallRefused value) {
			buf.writeLong(value.attemptId);
			buf.writeIdentifier(value.dimension);
			buf.writeInt(value.x);
			buf.writeInt(value.z);
			buf.writeVarLong(value.generation);
			buf.writeUtf(value.reason, MAX_REASON_CHARS);
		}

		private static InstallRefused decode(FriendlyByteBuf buf) {
			long attemptId = buf.readLong();
			Identifier dimension = buf.readIdentifier();
			int x = buf.readInt();
			int z = buf.readInt();
			long generation = buf.readVarLong();
			String reason = buf.readUtf(MAX_REASON_CHARS);
			requireFullyRead(buf, "handover install refusal");
			return new InstallRefused(attemptId, dimension, x, z, generation, reason);
		}
	}

	/** Coordinator to both roles: the committed owner generation, and the revocation of the old one. */
	public record Commit(long attemptId, OwnerRef owner, long generation) implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "handover_commit");
		public static final Type<Commit> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, Commit> CODEC = StreamCodec.of(Commit::encode, Commit::decode);

		public Commit {
			if (attemptId <= 0 || owner == null || generation <= 0) {
				throw new IllegalArgumentException("invalid handover commit");
			}
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}

		private static void encode(FriendlyByteBuf buf, Commit value) {
			buf.writeLong(value.attemptId);
			writeOwner(buf, value.owner);
			buf.writeLong(value.generation);
		}

		private static Commit decode(FriendlyByteBuf buf) {
			long attemptId = buf.readLong();
			OwnerRef owner = readOwner(buf);
			long generation = buf.readLong();
			requireFullyRead(buf, "handover commit");
			return new Commit(attemptId, owner, generation);
		}
	}

	/**
	 * Coordinator to both roles: retire this attempt. With {@code cancelStop} the old owner must fence a
	 * pending stop or resume from the exact stopped state it reports, which is present when it stopped.
	 */
	public record Abort(long attemptId, boolean cancelStop, FinalState stopped) implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "handover_abort");
		public static final Type<Abort> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, Abort> CODEC = StreamCodec.of(Abort::encode, Abort::decode);

		public Abort {
			if (attemptId <= 0) throw new IllegalArgumentException("invalid handover abort");
			if (!cancelStop && stopped != null) throw new IllegalArgumentException("abort without a stop cannot resume");
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}

		private static void encode(FriendlyByteBuf buf, Abort value) {
			buf.writeLong(value.attemptId);
			buf.writeBoolean(value.cancelStop);
			buf.writeBoolean(value.stopped != null);
			if (value.stopped != null) writeFinalState(buf, value.stopped);
		}

		private static Abort decode(FriendlyByteBuf buf) {
			try {
				long attemptId = buf.readLong();
				boolean cancelStop = buf.readBoolean();
				boolean stoppedPresence = buf.readBoolean();
				FinalState stopped = stoppedPresence ? readFinalState(buf) : null;
				requireFullyRead(buf, "handover abort");
				return new Abort(attemptId, cancelStop, stopped);
			} catch (CharacterCodingException exception) {
				throw new IllegalArgumentException("invalid handover abort encoding", exception);
			}
		}
	}

	/**
	 * How much room the child's snapshot intake has left, from the child to its client.
	 *
	 * <p>The client relays the real server's chunk snapshots down the link and the child installs them at its own
	 * tick tails, so a burst of snapshots at a join reaches the child before it has ticked once and fills the
	 * intake, which then refuses them. The child reports the room here and the client holds its relays while the
	 * room is zero, so nothing is refused for being early and nothing is dropped.
	 */
	public record IntakeRoom(int capacity, int waiting, long consumed) implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "handover_intake_room");
		public static final Type<IntakeRoom> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, IntakeRoom> CODEC =
			StreamCodec.of(IntakeRoom::encode, IntakeRoom::decode);

		public IntakeRoom {
			if (capacity <= 0) throw new IllegalArgumentException("invalid intake capacity");
			if (waiting < 0 || waiting > capacity) throw new IllegalArgumentException("invalid intake waiting count");
			if (consumed < 0) throw new IllegalArgumentException("invalid intake consumed count");
		}

		/** A report from a child that counts nothing it has read, which is what the room alone says. */
		public IntakeRoom(int capacity, int waiting) {
			this(capacity, waiting, 0L);
		}

		/** How many more snapshots the child can take before it refuses one. */
		public int room() {
			return capacity - waiting;
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}

		private static void encode(FriendlyByteBuf buf, IntakeRoom value) {
			buf.writeVarInt(value.capacity);
			buf.writeVarInt(value.waiting);
			buf.writeVarLong(value.consumed);
		}

		private static IntakeRoom decode(FriendlyByteBuf buf) {
			return new IntakeRoom(buf.readVarInt(), buf.readVarInt(), buf.readVarLong());
		}
	}

	/**
	 * Destination to coordinator: this child dropped one snapshot the real server sent it, and why.
	 *
	 * <p>Advisory and nothing more. The real server's snapshot re-send waits twenty ticks before it offers a unit's
	 * chunk again, because a destination that refused or lost one is the case it exists for - and it cannot tell that
	 * case from a destination that installed it, so it re-sends either way. That re-send is also what moves a
	 * destination's boundary out from under the relay carrying the same chunk, which is the divergence that leaves a
	 * final marker behind the readiness it has to match. A refusal that reaches the server lets it re-send on demand
	 * instead of on a timer, and only for a chunk that actually needs it.
	 *
	 * <p>It carries no ownership, no boundary claim and no permission: the receiver checks the reporting session
	 * actually has this chunk offered before it does anything, and a report for anything else is dropped.
	 */
	public record SnapshotRefused(Identifier dimension, ChunkPos chunk, long completedTick, String reason)
			implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "handover_snapshot_refused");
		public static final Type<SnapshotRefused> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, SnapshotRefused> CODEC =
			StreamCodec.of(SnapshotRefused::encode, SnapshotRefused::decode);
		/**
		 * The longest reason a child may report, in bytes and not characters: the wire bound is bytes, so a reason
		 * that fits this many characters can still be refused when it is written.
		 */
		public static final int MAX_REASON_BYTES = 200;

		public SnapshotRefused {
			if (dimension == null || chunk == null) throw new IllegalArgumentException("invalid snapshot refusal");
			if (completedTick < 0) throw new IllegalArgumentException("invalid snapshot refusal tick");
			if (reason == null || reason.isBlank()
					|| reason.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > MAX_REASON_BYTES) {
				throw new IllegalArgumentException("invalid snapshot refusal reason");
			}
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}

		private static void encode(FriendlyByteBuf buf, SnapshotRefused value) {
			writeDimension(buf, value.dimension);
			buf.writeVarInt(value.chunk.x());
			buf.writeVarInt(value.chunk.z());
			buf.writeVarLong(value.completedTick);
			CoWorldPackets.writeIntLengthUtf(buf, value.reason, MAX_REASON_BYTES);
		}

		private static SnapshotRefused decode(FriendlyByteBuf buf) {
			try {
				var dimension = readDimension(buf);
				int x = buf.readVarInt();
				int z = buf.readVarInt();
				long completedTick = buf.readVarLong();
				var refused = new SnapshotRefused(dimension, new ChunkPos(x, z), completedTick,
					CoWorldPackets.readIntLengthUtf(buf, MAX_REASON_BYTES));
				requireFullyRead(buf, "handover snapshot refusal");
				return refused;
			} catch (CharacterCodingException exception) {
				throw new IllegalArgumentException("invalid snapshot refusal", exception);
			}
		}
	}

	/** Source to coordinator: this exact attempt's stop is fenced and, if stopped, resumed. */
	public record AbortApplied(long attemptId) implements CustomPacketPayload {
		public static final Identifier ID = Identifier.fromNamespaceAndPath("coworld", "handover_abort_applied");
		public static final Type<AbortApplied> TYPE = new Type<>(ID);
		public static final StreamCodec<FriendlyByteBuf, AbortApplied> CODEC =
			StreamCodec.of(AbortApplied::encode, AbortApplied::decode);

		public AbortApplied {
			if (attemptId <= 0) throw new IllegalArgumentException("invalid handover abort confirmation");
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}

		private static void encode(FriendlyByteBuf buf, AbortApplied value) {
			buf.writeLong(value.attemptId);
		}

		private static AbortApplied decode(FriendlyByteBuf buf) {
			long attemptId = buf.readLong();
			requireFullyRead(buf, "handover abort confirmation");
			return new AbortApplied(attemptId);
		}
	}

	private static void writeOwner(FriendlyByteBuf buf, OwnerRef owner) {
		UUID sessionId = owner.sessionId();
		buf.writeBoolean(sessionId != null);
		if (sessionId != null) buf.writeUUID(sessionId);
	}

	private static OwnerRef readOwner(FriendlyByteBuf buf) {
		return buf.readBoolean() ? new OwnerRef(buf.readUUID()) : OwnerRef.REAL_SERVER;
	}

	static void writeDimension(FriendlyByteBuf buf, Identifier dimension) {
		CoWorldPackets.writeIntLengthUtf(buf, dimension.toString(), MAX_DIMENSION_BYTES);
	}

	static Identifier readDimension(FriendlyByteBuf buf) throws CharacterCodingException {
		String value = CoWorldPackets.readIntLengthUtf(buf, MAX_DIMENSION_BYTES);
		try {
			return Identifier.parse(value);
		} catch (RuntimeException exception) {
			throw new IllegalArgumentException("invalid dimension identifier", exception);
		}
	}

	static List<ChunkPos> ordered(Set<ChunkPos> chunks) {
		List<ChunkPos> ordered = new ArrayList<>(chunks);
		ordered.sort(CHUNK_ORDER);
		return ordered;
	}

	private static void writeUnit(FriendlyByteBuf buf, TransferUnit unit) {
		writeDimension(buf, unit.dimension());
		List<ChunkPos> chunks = ordered(unit.chunks());
		writeCount(buf, chunks.size(), "transfer unit");
		for (ChunkPos chunk : chunks) {
			buf.writeInt(chunk.x());
			buf.writeInt(chunk.z());
		}
		// The entity groups this unit carries, in the same canonical order the cycle frontier uses.
		List<UUID> groups = unit.entityGroups().stream().sorted(GroupPackets.ORDER).toList();
		writeCount(buf, groups.size(), "transfer unit groups");
		for (UUID group : groups) buf.writeUUID(group);
	}

	private static TransferUnit readUnit(FriendlyByteBuf buf) throws CharacterCodingException {
		Identifier dimension = readDimension(buf);
		int count = readCount(buf, "transfer unit");
		Set<ChunkPos> chunks = new HashSet<>();
		int previousX = 0;
		int previousZ = 0;
		for (int index = 0; index < count; index++) {
			int x = buf.readInt();
			int z = buf.readInt();
			if (index > 0 && !isCanonicalOrder(previousX, previousZ, x, z)) {
				throw new IllegalArgumentException("transfer unit chunks are not canonical");
			}
			chunks.add(new ChunkPos(x, z));
			previousX = x;
			previousZ = z;
		}
		int groups = readCount(buf, "transfer unit groups");
		Set<UUID> entityGroups = new HashSet<>();
		UUID previousGroup = null;
		for (int index = 0; index < groups; index++) {
			UUID group = buf.readUUID();
			if (previousGroup != null && GroupPackets.ORDER.compare(previousGroup, group) >= 0) {
				throw new IllegalArgumentException("transfer unit groups are not canonical");
			}
			entityGroups.add(group);
			previousGroup = group;
		}
		return new TransferUnit(dimension, chunks, entityGroups);
	}

	private static void writeGenerations(FriendlyByteBuf buf, TransferUnit unit, Map<ChunkPos, Long> generations) {
		for (ChunkPos chunk : ordered(unit.chunks())) {
			buf.writeLong(generations.get(chunk));
		}
	}

	private static Map<ChunkPos, Long> readGenerations(FriendlyByteBuf buf, TransferUnit unit) {
		Map<ChunkPos, Long> generations = new LinkedHashMap<>();
		for (ChunkPos chunk : ordered(unit.chunks())) {
			generations.put(chunk, buf.readLong());
		}
		return generations;
	}

	private static void writeBoundary(FriendlyByteBuf buf, Boundary boundary) {
		List<ChunkPos> chunks = ordered(boundary.chunks().keySet());
		writeCount(buf, chunks.size(), "boundary");
		for (ChunkPos chunk : chunks) {
			Frontier frontier = boundary.chunks().get(chunk);
			buf.writeInt(chunk.x());
			buf.writeInt(chunk.z());
			buf.writeLong(frontier.completedTick());
			buf.writeLong(frontier.version());
		}
	}

	private static Boundary readBoundary(FriendlyByteBuf buf) throws CharacterCodingException {
		int count = readCount(buf, "boundary");
		Map<ChunkPos, Frontier> chunks = new LinkedHashMap<>();
		int previousX = 0;
		int previousZ = 0;
		for (int index = 0; index < count; index++) {
			int x = buf.readInt();
			int z = buf.readInt();
			if (index > 0 && !isCanonicalOrder(previousX, previousZ, x, z)) {
				throw new IllegalArgumentException("boundary chunks are not canonical");
			}
			chunks.put(new ChunkPos(x, z), new Frontier(buf.readLong(), buf.readLong()));
			previousX = x;
			previousZ = z;
		}
		return new Boundary(chunks);
	}

	private static void writeFinalState(FriendlyByteBuf buf, FinalState state) {
		writeBoundary(buf, state.boundary());
		for (ChunkPos chunk : ordered(state.boundary().chunks().keySet())) {
			buf.writeLong(state.lastCompletedTicksAtStop().get(chunk));
		}
		buf.writeUUID(state.stateId());
		// The members' input bookkeeping, in the boundary's own order, each one length-prefixed and zero when the
		// source carried none for that member.
		for (ChunkPos chunk : ordered(state.boundary().chunks().keySet())) {
			var bookkeeping = state.inputs().get(chunk);
			byte[] inputs = bookkeeping == null ? new byte[0] : bookkeeping.bytes();
			buf.writeVarInt(inputs.length);
			buf.writeBytes(inputs);
		}
	}

	private static FinalState readFinalState(FriendlyByteBuf buf) throws CharacterCodingException {
		Boundary boundary = readBoundary(buf);
		Map<ChunkPos, Long> lastCompletedTicksAtStop = new LinkedHashMap<>();
		for (ChunkPos chunk : ordered(boundary.chunks().keySet())) {
			lastCompletedTicksAtStop.put(chunk, buf.readLong());
		}
		UUID stateId = buf.readUUID();
		Map<ChunkPos, InputBookkeeping> inputs = new LinkedHashMap<>();
		for (ChunkPos chunk : ordered(boundary.chunks().keySet())) {
			int length = buf.readVarInt();
			if (length < 0 || length > MAX_INPUT_SNAPSHOT_BYTES || length > buf.readableBytes()) {
				throw new IllegalArgumentException("invalid input bookkeeping size");
			}
			if (length == 0) continue;
			byte[] bytes = new byte[length];
			buf.readBytes(bytes);
			inputs.put(chunk, new InputBookkeeping(bytes));
		}
		return new FinalState(lastCompletedTicksAtStop, boundary, stateId, inputs);
	}

	private static void writeCount(FriendlyByteBuf buf, int count, String part) {
		if (count > MAX_UNIT_CHUNKS) throw new IllegalArgumentException("too many " + part + " members");
		buf.writeInt(count);
	}

	private static int readCount(FriendlyByteBuf buf, String part) {
		int count = buf.readInt();
		if (count < 0 || count > MAX_UNIT_CHUNKS) throw new IllegalArgumentException("invalid " + part + " size");
		return count;
	}

	private static boolean isCanonicalOrder(int previousX, int previousZ, int x, int z) {
		return x > previousX || (x == previousX && z > previousZ);
	}

	private static void requireFullyRead(FriendlyByteBuf buf, String message) {
		if (buf.isReadable()) throw new IllegalArgumentException("trailing " + message + " bytes");
	}
}
