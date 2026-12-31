package gladiatorsarius.coworld.common.protocol;

import gladiatorsarius.coworld.common.types.TransferUnit;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

class HandoverShadowPacketsTest {
	private static final Identifier OVERWORLD = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final ChunkPos FIRST = new ChunkPos(2, 3);
	private static final ChunkPos SECOND = new ChunkPos(-1, 4);
	private static final TransferUnit UNIT = new TransferUnit(OVERWORLD, Set.of(SECOND, FIRST));
	private static final byte[] DIGEST = digest((byte) 7);

	private static byte[] digest(byte value) {
		var digest = new byte[HandoverShadowPackets.HASH_BYTES];
		Arrays.fill(digest, value);
		return digest;
	}

	private static FriendlyByteBuf buffer() {
		return new FriendlyByteBuf(Unpooled.buffer());
	}

	/** A dimension identifier of exactly this many UTF-8 bytes, which is what the wire bound counts. */
	private static Identifier dimensionOfBytes(int bytes) {
		return Identifier.fromNamespaceAndPath("coworld", "a".repeat(bytes - "coworld:".length()));
	}

	/** A unit of exactly this many members, laid out in one row so the keys are all distinct. */
	private static TransferUnit unitOfMembers(int members) {
		var chunks = new LinkedHashSet<ChunkPos>();
		for (int index = 0; index < members; index++) {
			chunks.add(new ChunkPos(index, 0));
		}
		return new TransferUnit(OVERWORLD, chunks);
	}

	private static Map<ChunkPos, HandoverPackets.Frontier> boundaryOf(TransferUnit unit) {
		var boundary = new LinkedHashMap<ChunkPos, HandoverPackets.Frontier>();
		for (var member : unit.chunks()) {
			boundary.put(member, new HandoverPackets.Frontier(member.x() + 1L, 1L));
		}
		return boundary;
	}

	private static Map<ChunkPos, byte[]> digestsOf(TransferUnit unit) {
		var digests = new LinkedHashMap<ChunkPos, byte[]>();
		for (var member : unit.chunks()) {
			digests.put(member, DIGEST);
		}
		return digests;
	}

	@Test
	void eachPayloadNamesItsOwnType() {
		var request = new HandoverShadowPackets.ShadowHashRequest(4L, UNIT, boundaryOf(UNIT));
		var report = new HandoverShadowPackets.ShadowHashReport(4L, digestsOf(UNIT));

		assertSame(HandoverShadowPackets.ShadowHashRequest.TYPE, request.type());
		assertSame(HandoverShadowPackets.ShadowHashReport.TYPE, report.type());
		assertEquals(Identifier.fromNamespaceAndPath("coworld", "handover_shadow_hashes"),
			HandoverShadowPackets.ShadowHashRequest.TYPE.id());
		assertEquals(Identifier.fromNamespaceAndPath("coworld", "handover_shadow_report"),
			HandoverShadowPackets.ShadowHashReport.TYPE.id());
	}

	@Test
	void theBufferHelperHandsBackAWritableBuffer() {
		var buf = buffer();

		assertNotNull(buf);
		buf.writeByte(3);
		assertEquals(1, buf.readableBytes());
		assertEquals(3, buf.readByte());
	}

	@Test
	void aRequestRoundTripsThroughItsCodec() {
		var request = new HandoverShadowPackets.ShadowHashRequest(4L, UNIT,
			Map.of(FIRST, new HandoverPackets.Frontier(11, 2), SECOND, new HandoverPackets.Frontier(12, 3)));
		var buf = buffer();
		HandoverShadowPackets.ShadowHashRequest.CODEC.encode(buf, request);

		assertEquals(request, HandoverShadowPackets.ShadowHashRequest.CODEC.decode(buf));
	}

	@Test
	void aReportRoundTripsThroughItsCodec() {
		var report = new HandoverShadowPackets.ShadowHashReport(4L, Map.of(FIRST, DIGEST, SECOND, DIGEST));
		var buf = buffer();
		HandoverShadowPackets.ShadowHashReport.CODEC.encode(buf, report);
		var decoded = HandoverShadowPackets.ShadowHashReport.CODEC.decode(buf);

		// A report's values are digests, so it is compared by content: a record's own equality would compare the
		// array references and always differ.
		assertEquals(report.digests().keySet(), decoded.digests().keySet());
		assertArrayEquals(DIGEST, decoded.digest(FIRST));
		assertArrayEquals(DIGEST, decoded.digest(SECOND));
	}

	@Test
	void aReportRefusesADigestThatIsNotOneHash() {
		var shortDigest = new byte[HandoverShadowPackets.HASH_BYTES - 1];

		assertThrows(IllegalArgumentException.class,
			() -> new HandoverShadowPackets.ShadowHashReport(4L, Map.of(FIRST, shortDigest)));
	}

	@Test
	void aReportRefusesToAnswerForNoMember() {
		assertThrows(IllegalArgumentException.class,
			() -> new HandoverShadowPackets.ShadowHashReport(4L, Map.of()));
	}

	@Test
	void aRequestRefusesABoundaryThatDoesNotCoverTheUnit() {
		assertThrows(IllegalArgumentException.class,
			() -> new HandoverShadowPackets.ShadowHashRequest(4L, UNIT,
				Map.of(FIRST, new HandoverPackets.Frontier(11, 2))));
	}

	@Test
	void aRequestRefusesAttemptZeroAndReportRefusesItToo() {
		assertThrows(IllegalArgumentException.class,
			() -> new HandoverShadowPackets.ShadowHashRequest(0L, UNIT, boundaryOf(UNIT)));
		assertThrows(IllegalArgumentException.class,
			() -> new HandoverShadowPackets.ShadowHashReport(0L, digestsOf(UNIT)));
		assertThrows(IllegalArgumentException.class,
			() -> new HandoverShadowPackets.ShadowHashRequest(-1L, UNIT, boundaryOf(UNIT)));
		assertThrows(IllegalArgumentException.class,
			() -> new HandoverShadowPackets.ShadowHashReport(-1L, digestsOf(UNIT)));
	}

	@Test
	void anAttemptOfOneIsTheSmallestAccepted() {
		var request = new HandoverShadowPackets.ShadowHashRequest(1L, UNIT, boundaryOf(UNIT));
		var report = new HandoverShadowPackets.ShadowHashReport(1L, digestsOf(UNIT));

		assertEquals(1L, request.attemptId());
		assertEquals(1L, report.attemptId());
	}

	@Test
	void aRequestAcceptsExactlyTheMemberLimitAndRefusesOneMore() {
		var atLimit = unitOfMembers(HandoverShadowPackets.MAX_MEMBERS);
		var overLimit = unitOfMembers(HandoverShadowPackets.MAX_MEMBERS + 1);

		assertEquals(HandoverShadowPackets.MAX_MEMBERS,
			new HandoverShadowPackets.ShadowHashRequest(4L, atLimit, boundaryOf(atLimit)).unit().chunks().size());
		assertThrows(IllegalArgumentException.class,
			() -> new HandoverShadowPackets.ShadowHashRequest(4L, overLimit, boundaryOf(overLimit)));
	}

	@Test
	void aRequestRefusesAUnitThatCarriesNoChunk() {
		var groups = new TransferUnit(OVERWORLD, Set.of(), Set.of(java.util.UUID.randomUUID()));

		assertThrows(IllegalArgumentException.class,
			() -> new HandoverShadowPackets.ShadowHashRequest(4L, groups, Map.of()));
	}

	@Test
	void aReportAcceptsExactlyTheMemberLimitAndRefusesOneMore() {
		var atLimit = unitOfMembers(HandoverShadowPackets.MAX_MEMBERS);
		var overLimit = unitOfMembers(HandoverShadowPackets.MAX_MEMBERS + 1);

		assertEquals(HandoverShadowPackets.MAX_MEMBERS,
			new HandoverShadowPackets.ShadowHashReport(4L, digestsOf(atLimit)).digests().size());
		assertThrows(IllegalArgumentException.class,
			() -> new HandoverShadowPackets.ShadowHashReport(4L, digestsOf(overLimit)));
	}

	@Test
	void theSameUnitEncodesToTheSameBytesWhateverOrderItWasBuiltIn() {
		var ascending = new LinkedHashSet<ChunkPos>(List.of(FIRST, SECOND));
		var descending = new LinkedHashSet<ChunkPos>(List.of(SECOND, FIRST));
		var one = new TransferUnit(OVERWORLD, ascending);
		var other = new TransferUnit(OVERWORLD, descending);
		var oneBuffer = buffer();
		var otherBuffer = buffer();

		HandoverShadowPackets.ShadowHashRequest.CODEC.encode(oneBuffer,
			new HandoverShadowPackets.ShadowHashRequest(4L, one, boundaryOf(one)));
		HandoverShadowPackets.ShadowHashRequest.CODEC.encode(otherBuffer,
			new HandoverShadowPackets.ShadowHashRequest(4L, other, boundaryOf(other)));

		assertArrayEquals(oneBuffer.array(), otherBuffer.array());
	}

	@Test
	void theSameMembersEncodeToTheSameBytesWhateverOrderTheReportWasBuiltIn() {
		var ascending = new LinkedHashMap<ChunkPos, byte[]>();
		ascending.put(FIRST, DIGEST);
		ascending.put(SECOND, DIGEST);
		var descending = new LinkedHashMap<ChunkPos, byte[]>();
		descending.put(SECOND, DIGEST);
		descending.put(FIRST, DIGEST);
		var oneBuffer = buffer();
		var otherBuffer = buffer();

		HandoverShadowPackets.ShadowHashReport.CODEC.encode(oneBuffer,
			new HandoverShadowPackets.ShadowHashReport(4L, ascending));
		HandoverShadowPackets.ShadowHashReport.CODEC.encode(otherBuffer,
			new HandoverShadowPackets.ShadowHashReport(4L, descending));

		assertArrayEquals(oneBuffer.array(), otherBuffer.array());
	}

	/**
	 * A stream is read in canonical member order, so a boundary pair belongs to the lowest member even when the stream
	 * itself lists the members the other way round. Without that, a boundary would land on whichever member the
	 * decoder happened to read first.
	 */
	@Test
	void theBoundaryIsReadInCanonicalMemberOrder() {
		var buf = buffer();
		buf.writeLong(4L);
		var name = OVERWORLD.toString().getBytes(StandardCharsets.UTF_8);
		buf.writeVarInt(name.length);
		buf.writeBytes(name);
		buf.writeVarInt(2);
		buf.writeInt(FIRST.x());
		buf.writeInt(FIRST.z());
		buf.writeInt(SECOND.x());
		buf.writeInt(SECOND.z());
		buf.writeLong(11L);
		buf.writeLong(2L);
		buf.writeLong(12L);
		buf.writeLong(3L);

		var decoded = HandoverShadowPackets.ShadowHashRequest.CODEC.decode(buf);

		assertEquals(new HandoverPackets.Frontier(11, 2), decoded.boundary().get(SECOND));
		assertEquals(new HandoverPackets.Frontier(12, 3), decoded.boundary().get(FIRST));
	}

	@Test
	void aDimensionOfExactlyTheWireBoundIsAccepted() {
		var atLimit = dimensionOfBytes(HandoverShadowPackets.MAX_DIMENSION_BYTES);
		var unit = new TransferUnit(atLimit, Set.of(FIRST));
		var buf = buffer();

		HandoverShadowPackets.ShadowHashRequest.CODEC.encode(buf,
			new HandoverShadowPackets.ShadowHashRequest(4L, unit, boundaryOf(unit)));

		assertEquals(atLimit, HandoverShadowPackets.ShadowHashRequest.CODEC.decode(buf).unit().dimension());
	}

	@Test
	void aDimensionOverTheWireBoundIsRefusedOnWrite() {
		var overLimit = dimensionOfBytes(HandoverShadowPackets.MAX_DIMENSION_BYTES + 1);
		var unit = new TransferUnit(overLimit, Set.of(FIRST));

		assertThrows(IllegalArgumentException.class, () -> HandoverShadowPackets.ShadowHashRequest.CODEC
			.encode(buffer(), new HandoverShadowPackets.ShadowHashRequest(4L, unit, boundaryOf(unit))));
	}

	@Test
	void aStreamWithAnEmptyDimensionIsRefused() {
		var buf = buffer();
		buf.writeLong(4L);
		buf.writeVarInt(0);

		assertThrows(IllegalArgumentException.class,
			() -> HandoverShadowPackets.ShadowHashRequest.CODEC.decode(buf));
	}

	@Test
	void aStreamWithADimensionOverTheWireBoundIsRefused() {
		var buf = buffer();
		buf.writeLong(4L);
		buf.writeVarInt(HandoverShadowPackets.MAX_DIMENSION_BYTES + 1);

		assertThrows(IllegalArgumentException.class,
			() -> HandoverShadowPackets.ShadowHashRequest.CODEC.decode(buf));
	}

	@Test
	void aUnitOfExactlyTheMemberBoundIsAccepted() {
		var unit = unitOfMembers(HandoverShadowPackets.MAX_MEMBERS);
		var buf = buffer();

		HandoverShadowPackets.ShadowHashRequest.CODEC.encode(buf,
			new HandoverShadowPackets.ShadowHashRequest(4L, unit, boundaryOf(unit)));

		assertEquals(HandoverShadowPackets.MAX_MEMBERS,
			HandoverShadowPackets.ShadowHashRequest.CODEC.decode(buf).unit().chunks().size());
	}

	@Test
	void membersAreWrittenInCanonicalOrderWhateverTheSetIterates() {
		// The unit's own order is the set's iteration order, which depends on the runtime's set layout, so this picks
		// the first candidate whose order is not the canonical one instead of assuming one. Without the sort the
		// members would travel in that order and a receiver would pair each boundary with another member.
		var unit = unitWhoseOwnOrderIsNotCanonical();
		var canonical = canonicalOrder(unit.chunks());
		assertFalse(new ArrayList<>(unit.chunks()).equals(canonical),
			"this test needs a unit whose own order is not the canonical one, got " + unit.chunks());

		var buf = buffer();
		HandoverShadowPackets.ShadowHashRequest.CODEC.encode(buf,
			new HandoverShadowPackets.ShadowHashRequest(4L, unit, boundaryOf(unit)));
		buf.readLong();
		int nameLength = buf.readVarInt();
		buf.readBytes(nameLength);
		assertEquals(canonical.size(), buf.readVarInt());
		for (var member : canonical) {
			assertEquals(member.x(), buf.readInt(), "members are written in canonical order");
			assertEquals(member.z(), buf.readInt(), "members are written in canonical order");
		}
	}

	@Test
	void everyMemberKeepsItsOwnBoundaryThroughTheWire() {
		var unit = unitOfMembers(5);
		var boundary = boundaryOf(unit);
		var buf = buffer();

		HandoverShadowPackets.ShadowHashRequest.CODEC.encode(buf,
			new HandoverShadowPackets.ShadowHashRequest(4L, unit, boundary));
		var decoded = HandoverShadowPackets.ShadowHashRequest.CODEC.decode(buf);

		for (var member : unit.chunks()) {
			assertEquals(boundary.get(member), decoded.boundary().get(member),
				"member " + member + " lost its own boundary on the wire");
		}
	}

	@Test
	void aStreamThatNamesNoMemberIsRefused() {
		var buf = buffer();
		buf.writeLong(4L);
		var name = OVERWORLD.toString().getBytes(StandardCharsets.UTF_8);
		buf.writeVarInt(name.length);
		buf.writeBytes(name);
		buf.writeVarInt(0);

		var refused = assertThrows(IllegalArgumentException.class,
			() -> HandoverShadowPackets.ShadowHashRequest.CODEC.decode(buf));
		assertTrue(refused.getMessage().contains("shadow unit"),
			"an empty member list is refused by the member bound, not left to a later check: "
				+ refused.getMessage());
	}

	@Test
	void aStreamThatNamesTooManyMembersIsRefused() {
		var buf = buffer();
		buf.writeLong(4L);
		var name = OVERWORLD.toString().getBytes(StandardCharsets.UTF_8);
		buf.writeVarInt(name.length);
		buf.writeBytes(name);
		buf.writeVarInt(HandoverShadowPackets.MAX_MEMBERS + 1);

		assertThrows(IllegalArgumentException.class,
			() -> HandoverShadowPackets.ShadowHashRequest.CODEC.decode(buf));
	}

	@Test
	void aStreamThatRepeatsAMemberIsRefused() {
		var buf = buffer();
		buf.writeLong(4L);
		var name = OVERWORLD.toString().getBytes(StandardCharsets.UTF_8);
		buf.writeVarInt(name.length);
		buf.writeBytes(name);
		buf.writeVarInt(2);
		buf.writeInt(FIRST.x());
		buf.writeInt(FIRST.z());
		buf.writeInt(FIRST.x());
		buf.writeInt(FIRST.z());

		assertThrows(IllegalArgumentException.class,
			() -> HandoverShadowPackets.ShadowHashRequest.CODEC.decode(buf));
	}

	@Test
	void aReportStreamThatRepeatsAMemberIsRefused() {
		var buf = buffer();
		buf.writeLong(4L);
		buf.writeVarInt(2);
		for (int index = 0; index < 2; index++) {
			buf.writeInt(FIRST.x());
			buf.writeInt(FIRST.z());
			buf.writeBytes(DIGEST);
		}

		assertThrows(IllegalArgumentException.class,
			() -> HandoverShadowPackets.ShadowHashReport.CODEC.decode(buf));
	}

	@Test
	void aReportStreamThatNamesNoMemberIsRefused() {
		var buf = buffer();
		buf.writeLong(4L);
		buf.writeVarInt(0);

		assertThrows(IllegalArgumentException.class,
			() -> HandoverShadowPackets.ShadowHashReport.CODEC.decode(buf));
	}

	@Test
	void aReportStreamThatNamesTooManyMembersIsRefused() {
		var buf = buffer();
		buf.writeLong(4L);
		buf.writeVarInt(HandoverShadowPackets.MAX_MEMBERS + 1);

		assertThrows(IllegalArgumentException.class,
			() -> HandoverShadowPackets.ShadowHashReport.CODEC.decode(buf));
	}

	@Test
	void aRequestRefusesTrailingBytes() {
		var request = new HandoverShadowPackets.ShadowHashRequest(4L, UNIT, boundaryOf(UNIT));
		var buf = buffer();
		HandoverShadowPackets.ShadowHashRequest.CODEC.encode(buf, request);
		buf.writeByte(0);

		assertThrows(IllegalArgumentException.class,
			() -> HandoverShadowPackets.ShadowHashRequest.CODEC.decode(buf));
	}

	@Test
	void aReportRefusesTrailingBytes() {
		var buf = buffer();
		HandoverShadowPackets.ShadowHashReport.CODEC.encode(buf,
			new HandoverShadowPackets.ShadowHashReport(4L, Map.of(FIRST, DIGEST)));
		buf.writeByte(0);

		assertThrows(IllegalArgumentException.class,
			() -> HandoverShadowPackets.ShadowHashReport.CODEC.decode(buf));
	}

	@Test
	void aReportAnswersNullForAMemberItDidNotName() {
		var report = new HandoverShadowPackets.ShadowHashReport(4L, Map.of(FIRST, DIGEST));

		assertEquals(null, report.digest(SECOND));
		assertArrayEquals(DIGEST, report.digest(FIRST));
	}

	@Test
	void aReportCopiesTheDigestsItWasGiven() {
		var mutable = new ArrayList<>(List.of(DIGEST.clone()));
		var digests = new LinkedHashMap<ChunkPos, byte[]>();
		digests.put(FIRST, mutable.getFirst());
		var report = new HandoverShadowPackets.ShadowHashReport(4L, digests);

		Arrays.fill(mutable.getFirst(), (byte) 9);

		assertArrayEquals(DIGEST, report.digest(FIRST));
	}

	/** The first candidate unit whose own iteration order is not the canonical one. */
	private static TransferUnit unitWhoseOwnOrderIsNotCanonical() {
		var candidates = List.of(
			List.of(new ChunkPos(0, 0), new ChunkPos(1, 1), new ChunkPos(2, 2)),
			List.of(new ChunkPos(0, 0), new ChunkPos(1, 1), new ChunkPos(2, 2), new ChunkPos(-1, -1)),
			List.of(new ChunkPos(0, 0), new ChunkPos(1, 1), new ChunkPos(2, 2), new ChunkPos(-1, -1),
				new ChunkPos(3, -2)),
			List.of(new ChunkPos(0, 0), new ChunkPos(1, 1), new ChunkPos(2, 2), new ChunkPos(-1, -1),
				new ChunkPos(3, -2), new ChunkPos(-4, 5), new ChunkPos(7, 7), new ChunkPos(-8, -9)));
		for (var candidate : candidates) {
			var unit = new TransferUnit(OVERWORLD, Set.copyOf(candidate));
			if (!new ArrayList<>(unit.chunks()).equals(canonicalOrder(unit.chunks()))) return unit;
		}
		throw new IllegalStateException("no candidate set iterates in a non-canonical order");
	}

	private static List<ChunkPos> canonicalOrder(Set<ChunkPos> members) {
		var canonical = new ArrayList<>(members);
		canonical.sort(java.util.Comparator.comparingInt(ChunkPos::x).thenComparingInt(ChunkPos::z));
		return canonical;
	}
	@Test
	void aRecoveryNamesTheComparedBoundaryAndTheRevokedGeneration() {
		var boundary = new LinkedHashMap<ChunkPos, HandoverPackets.Frontier>();
		boundary.put(FIRST, new HandoverPackets.Frontier(9, 4));
		boundary.put(SECOND, new HandoverPackets.Frontier(9, 5));
		var recovery = new HandoverShadowPackets.ShadowRecovery(3L, UNIT, boundary, 12L);
		var buf = buffer();

		HandoverShadowPackets.ShadowRecovery.CODEC.encode(buf, recovery);
		var decoded = HandoverShadowPackets.ShadowRecovery.CODEC.decode(buf);

		assertEquals(3L, decoded.attemptId());
		assertEquals(UNIT, decoded.unit());
		assertEquals(new HandoverPackets.Frontier(9, 4), decoded.boundary().get(FIRST));
		assertEquals(new HandoverPackets.Frontier(9, 5), decoded.boundary().get(SECOND));
		assertEquals(12L, decoded.revokedGeneration());
		assertFalse(buf.isReadable(), "the encoding carries nothing after the generation");
	}

	@Test
	void aRecoveryThatDoesNotCoverItsUnitIsRefused() {
		var partial = Map.of(FIRST, new HandoverPackets.Frontier(9, 4));

		assertThrows(IllegalArgumentException.class,
			() -> new HandoverShadowPackets.ShadowRecovery(1L, UNIT, partial, 2L));
	}

	@Test
	void aRecoveryWithANegativeGenerationIsRefused() {
		var boundary = new LinkedHashMap<ChunkPos, HandoverPackets.Frontier>();
		boundary.put(FIRST, new HandoverPackets.Frontier(9, 4));
		boundary.put(SECOND, new HandoverPackets.Frontier(9, 5));

		assertThrows(IllegalArgumentException.class,
			() -> new HandoverShadowPackets.ShadowRecovery(1L, UNIT, boundary, -1L));
	}

	@Test
	void aRecoveryWithAZeroAttemptIsRefused() {
		var boundary = new LinkedHashMap<ChunkPos, HandoverPackets.Frontier>();
		boundary.put(FIRST, new HandoverPackets.Frontier(9, 4));
		boundary.put(SECOND, new HandoverPackets.Frontier(9, 5));

		assertThrows(IllegalArgumentException.class,
			() -> new HandoverShadowPackets.ShadowRecovery(0L, UNIT, boundary, 2L));
	}

	@Test
	void aRecoveryAtTheMemberBoundAndAtGenerationZeroIsAccepted() {
		var members = new LinkedHashSet<ChunkPos>();
		var boundary = new LinkedHashMap<ChunkPos, HandoverPackets.Frontier>();
		for (int index = 0; index < HandoverShadowPackets.MAX_MEMBERS; index++) {
			var member = new ChunkPos(index, 0);
			members.add(member);
			boundary.put(member, new HandoverPackets.Frontier(9, 4));
		}

		var recovery = new HandoverShadowPackets.ShadowRecovery(1L,
			new TransferUnit(OVERWORLD, members), boundary, 0L);

		assertEquals(HandoverShadowPackets.MAX_MEMBERS, recovery.unit().chunks().size(),
			"a unit at the member bound is accepted, and one member more is not");
		assertEquals(0L, recovery.revokedGeneration(), "zero is a generation this ledger can represent");
		assertSame(HandoverShadowPackets.ShadowRecovery.TYPE, recovery.type());
	}

}
