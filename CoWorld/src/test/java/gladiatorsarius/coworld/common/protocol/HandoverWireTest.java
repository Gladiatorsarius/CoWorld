package gladiatorsarius.coworld.common.protocol;

import gladiatorsarius.coworld.common.types.TransferUnit;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HandoverWireTest {
	private static final Identifier OVERWORLD = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final ChunkPos WEST = new ChunkPos(-3, 2);
	private static final ChunkPos CENTER = new ChunkPos(0, 7);
	private static final ChunkPos EAST = new ChunkPos(5, 5);
	private static final TransferUnit UNIT = new TransferUnit(OVERWORLD, Set.of(WEST, CENTER, EAST));
	private static final UUID SESSION = new UUID(0L, 9L);
	private static final UUID STATE = new UUID(0L, 5L);
	private static final UUID GROUP_LEAD = new UUID(0L, 0x11);
	private static final UUID GROUP_MEMBER = new UUID(0L, 0x22);
	private static final HandoverPackets.OwnerRef CLIENT = new HandoverPackets.OwnerRef(SESSION);

	@Test
	void ownerRefDistinguishesTheRealServerFromASession() {
		assertNull(HandoverPackets.OwnerRef.REAL_SERVER.sessionId());
		assertEquals(SESSION, CLIENT.sessionId());
	}

	@Test
	void offerRoundTripsBothRolesAndEveryGeneration() {
		HandoverPackets.Offer offer = new HandoverPackets.Offer(7L, UNIT, HandoverPackets.OwnerRef.REAL_SERVER,
			CLIENT, generations(0L, 3L, 4L));

		FriendlyByteBuf buffer = buffer();
		HandoverPackets.Offer.CODEC.encode(buffer, offer);
		HandoverPackets.Offer decoded = HandoverPackets.Offer.CODEC.decode(buffer);

		assertEquals(7L, decoded.attemptId());
		assertEquals(UNIT, decoded.unit());
		assertSame(HandoverPackets.OwnerRef.REAL_SERVER, decoded.source());
		assertEquals(CLIENT, decoded.destination());
		assertEquals(Map.of(WEST, 0L, CENTER, 3L, EAST, 4L), decoded.sourceGenerations());
		assertEquals(HandoverPackets.Offer.TYPE, decoded.type());
		assertEquals(0, buffer.readableBytes());
	}

	@Test
	void offerWritesMembersInCanonicalOrder() {
		FriendlyByteBuf buffer = buffer();

		HandoverPackets.Offer.CODEC.encode(buffer, new HandoverPackets.Offer(1L, UNIT,
			HandoverPackets.OwnerRef.REAL_SERVER, CLIENT, generations(0L, 0L, 0L)));

		assertEquals(1L, buffer.readLong());
		assertEquals("minecraft:overworld", readUtf(buffer));
		assertEquals(3, buffer.readInt());
		assertEquals(WEST, readChunk(buffer));
		assertEquals(CENTER, readChunk(buffer));
		assertEquals(EAST, readChunk(buffer));
	}

	@Test
	void readyRoundTripsAnEmptyBoundary() {
		HandoverPackets.Ready ready = new HandoverPackets.Ready(2L, new HandoverPackets.Boundary(Map.of()));

		FriendlyByteBuf buffer = buffer();
		HandoverPackets.Ready.CODEC.encode(buffer, ready);
		HandoverPackets.Ready decoded = HandoverPackets.Ready.CODEC.decode(buffer);

		assertEquals(2L, decoded.attemptId());
		assertTrue(decoded.installed().chunks().isEmpty());
		assertEquals(HandoverPackets.Ready.TYPE, decoded.type());
		assertEquals(0, buffer.readableBytes());
	}

	@Test
	void readyRoundTripsTheLargestBoundary() {
		Map<ChunkPos, HandoverPackets.Frontier> chunks = new LinkedHashMap<>();
		for (int index = 0; index < HandoverPackets.MAX_UNIT_CHUNKS; index++) {
			chunks.put(new ChunkPos(index, index), new HandoverPackets.Frontier(index, index + 1L));
		}
		HandoverPackets.Ready ready = new HandoverPackets.Ready(3L, new HandoverPackets.Boundary(chunks));

		FriendlyByteBuf buffer = buffer();
		HandoverPackets.Ready.CODEC.encode(buffer, ready);
		HandoverPackets.Ready decoded = HandoverPackets.Ready.CODEC.decode(buffer);

		assertEquals(HandoverPackets.MAX_UNIT_CHUNKS, decoded.installed().chunks().size());
		assertEquals(new HandoverPackets.Frontier(1023, 1024L),
			decoded.installed().chunks().get(new ChunkPos(1023, 1023)));
		assertEquals(0, buffer.readableBytes());
	}

	@Test
	void stopRoundTripsNegativeCoordinates() {
		HandoverPackets.Stop stop = new HandoverPackets.Stop(4L, UNIT);

		FriendlyByteBuf buffer = buffer();
		HandoverPackets.Stop.CODEC.encode(buffer, stop);
		HandoverPackets.Stop decoded = HandoverPackets.Stop.CODEC.decode(buffer);

		assertEquals(4L, decoded.attemptId());
		assertEquals(UNIT, decoded.unit());
		assertEquals(HandoverPackets.Stop.TYPE, decoded.type());
		assertEquals(0, buffer.readableBytes());
	}

	@Test
	void stopAcceptsChunksThatShareXInAscendingZ() {
		TransferUnit column = new TransferUnit(OVERWORLD, Set.of(new ChunkPos(0, 9), new ChunkPos(0, 7)));

		FriendlyByteBuf buffer = buffer();
		HandoverPackets.Stop.CODEC.encode(buffer, new HandoverPackets.Stop(4L, column));

		assertEquals(column, HandoverPackets.Stop.CODEC.decode(buffer).unit());
	}

	@Test
	void finalMarkerRoundTripsTheStoppedState() {
		HandoverPackets.FinalMarker marker = new HandoverPackets.FinalMarker(5L, stoppedState());

		FriendlyByteBuf buffer = buffer();
		HandoverPackets.FinalMarker.CODEC.encode(buffer, marker);
		HandoverPackets.FinalMarker decoded = HandoverPackets.FinalMarker.CODEC.decode(buffer);

		assertEquals(5L, decoded.attemptId());
		assertEquals(Map.of(WEST, 4L, CENTER, 5L, EAST, 6L), decoded.state().lastCompletedTicksAtStop());
		assertEquals(new HandoverPackets.Frontier(5, 3), decoded.state().boundary().chunks().get(WEST));
		assertEquals(STATE, decoded.state().stateId());
		assertEquals(HandoverPackets.FinalMarker.TYPE, decoded.type());
		assertEquals(0, buffer.readableBytes());
	}

	@Test
	void installedRoundTripsTheStoppedState() {
		HandoverPackets.Installed installed = new HandoverPackets.Installed(6L, stoppedState());

		FriendlyByteBuf buffer = buffer();
		HandoverPackets.Installed.CODEC.encode(buffer, installed);
		HandoverPackets.Installed decoded = HandoverPackets.Installed.CODEC.decode(buffer);

		assertEquals(6L, decoded.attemptId());
		assertEquals(stoppedState(), decoded.state());
		assertEquals(HandoverPackets.Installed.TYPE, decoded.type());
		assertEquals(0, buffer.readableBytes());
	}

	@Test
	void commitRoundTripsBothOwners() {
		HandoverPackets.Commit commit = new HandoverPackets.Commit(8L, CLIENT, 4L);

		FriendlyByteBuf buffer = buffer();
		HandoverPackets.Commit.CODEC.encode(buffer, commit);
		HandoverPackets.Commit decoded = HandoverPackets.Commit.CODEC.decode(buffer);

		assertEquals(8L, decoded.attemptId());
		assertEquals(CLIENT, decoded.owner());
		assertEquals(4L, decoded.generation());
		assertEquals(HandoverPackets.Commit.TYPE, decoded.type());
		assertEquals(0, buffer.readableBytes());
	}

	@Test
	void commitRoundTripsTheRealServerOwner() {
		FriendlyByteBuf buffer = buffer();

		HandoverPackets.Commit.CODEC.encode(buffer, new HandoverPackets.Commit(9L,
			HandoverPackets.OwnerRef.REAL_SERVER, 1L));

		assertSame(HandoverPackets.OwnerRef.REAL_SERVER, HandoverPackets.Commit.CODEC.decode(buffer).owner());
	}

	@Test
	void abortRoundTripsWithoutAStop() {
		HandoverPackets.Abort abort = new HandoverPackets.Abort(10L, false, null);

		FriendlyByteBuf buffer = buffer();
		HandoverPackets.Abort.CODEC.encode(buffer, abort);
		HandoverPackets.Abort decoded = HandoverPackets.Abort.CODEC.decode(buffer);

		assertEquals(10L, decoded.attemptId());
		assertFalse(decoded.cancelStop());
		assertNull(decoded.stopped());
		assertEquals(HandoverPackets.Abort.TYPE, decoded.type());
		assertEquals(0, buffer.readableBytes());
	}

	@Test
	void abortRoundTripsTheStoppedStateToResumeFrom() {
		HandoverPackets.Abort abort = new HandoverPackets.Abort(11L, true, stoppedState());

		FriendlyByteBuf buffer = buffer();
		HandoverPackets.Abort.CODEC.encode(buffer, abort);
		HandoverPackets.Abort decoded = HandoverPackets.Abort.CODEC.decode(buffer);

		assertTrue(decoded.cancelStop());
		assertEquals(stoppedState(), decoded.stopped());
		assertEquals(0, buffer.readableBytes());
	}

	@Test
	void abortAppliedRoundTrips() {
		FriendlyByteBuf buffer = buffer();
		HandoverPackets.AbortApplied.CODEC.encode(buffer, new HandoverPackets.AbortApplied(12L));
		HandoverPackets.AbortApplied decoded = HandoverPackets.AbortApplied.CODEC.decode(buffer);

		assertEquals(12L, decoded.attemptId());
		assertEquals(HandoverPackets.AbortApplied.TYPE, decoded.type());
		assertEquals(0, buffer.readableBytes());
	}

	@Test
	void decodeRejectsTrailingBytes() {
		Check.rejects(() -> HandoverPackets.Offer.CODEC.decode(trailing(HandoverPackets.Offer.CODEC,
			new HandoverPackets.Offer(1L, UNIT, HandoverPackets.OwnerRef.REAL_SERVER, CLIENT, generations(0L, 0L, 0L)))));
		Check.rejects(() -> HandoverPackets.Ready.CODEC.decode(trailing(HandoverPackets.Ready.CODEC,
			new HandoverPackets.Ready(1L, new HandoverPackets.Boundary(Map.of(WEST, new HandoverPackets.Frontier(1, 1)))))));
		Check.rejects(() -> HandoverPackets.Stop.CODEC.decode(trailing(HandoverPackets.Stop.CODEC,
			new HandoverPackets.Stop(1L, UNIT))));
		Check.rejects(() -> HandoverPackets.FinalMarker.CODEC.decode(trailing(HandoverPackets.FinalMarker.CODEC,
			new HandoverPackets.FinalMarker(1L, stoppedState()))));
		Check.rejects(() -> HandoverPackets.Installed.CODEC.decode(trailing(HandoverPackets.Installed.CODEC,
			new HandoverPackets.Installed(1L, stoppedState()))));
		Check.rejects(() -> HandoverPackets.Commit.CODEC.decode(trailing(HandoverPackets.Commit.CODEC,
			new HandoverPackets.Commit(1L, CLIENT, 1L))));
		Check.rejects(() -> HandoverPackets.Abort.CODEC.decode(trailing(HandoverPackets.Abort.CODEC,
			new HandoverPackets.Abort(1L, false, null))));
		Check.rejects(() -> HandoverPackets.AbortApplied.CODEC.decode(trailing(HandoverPackets.AbortApplied.CODEC,
			new HandoverPackets.AbortApplied(1L))));
	}

	@Test
	void decodeRejectsUnitsThatAreNotInCanonicalOrder() {
		Check.rejects(() -> HandoverPackets.Stop.CODEC.decode(unit(EAST, WEST)));
		Check.rejects(() -> HandoverPackets.Stop.CODEC.decode(unit(WEST, WEST)));
		Check.rejects(() -> HandoverPackets.Stop.CODEC.decode(unit(CENTER, WEST)));
		Check.rejects(() -> HandoverPackets.Stop.CODEC.decode(unit(CENTER, CENTER)));
	}

	@Test
	void decodeRejectsBoundariesThatAreNotInCanonicalOrder() {
		Check.rejects(() -> HandoverPackets.Ready.CODEC.decode(boundaryBuffer(EAST, WEST)));
		Check.rejects(() -> HandoverPackets.Ready.CODEC.decode(boundaryBuffer(WEST, WEST)));
	}

	@Test
	void decodeRejectsGroupListsThatAreNotInCanonicalOrder() {
		Check.rejects(() -> HandoverPackets.Stop.CODEC.decode(unitWithGroups(List.of(GROUP_MEMBER, GROUP_LEAD))));
		Check.rejects(() -> HandoverPackets.Stop.CODEC.decode(unitWithGroups(List.of(GROUP_LEAD, GROUP_LEAD))));
	}

	@Test
	void decodeAcceptsAGroupListInCanonicalOrder() {
		TransferUnit decoded = HandoverPackets.Stop.CODEC.decode(unitWithGroups(List.of(GROUP_LEAD, GROUP_MEMBER))).unit();

		assertEquals(Set.of(GROUP_LEAD, GROUP_MEMBER), decoded.entityGroups());
	}

	@Test
	void decodeRejectsUnitCountsOutsideTheWireBounds() {
		Check.rejects(() -> HandoverPackets.Stop.CODEC.decode(unitCount(0)));
		Check.rejects(() -> HandoverPackets.Stop.CODEC.decode(unitCount(-1)));
		Check.rejects(() -> HandoverPackets.Stop.CODEC.decode(unitCount(HandoverPackets.MAX_UNIT_CHUNKS + 1)));
	}

	@Test
	void decodeRejectsBoundaryCountsOutsideTheWireBounds() {
		Check.rejects(() -> HandoverPackets.Ready.CODEC.decode(boundaryCount(-1)));
		Check.rejects(() -> HandoverPackets.Ready.CODEC.decode(boundaryCount(HandoverPackets.MAX_UNIT_CHUNKS + 1)));
	}

	@Test
	void decodeRejectsAnInvalidOrOversizeDimension() {
		Check.rejects(() -> HandoverPackets.Stop.CODEC.decode(dimension("no namespace or path")));
		Check.rejects(() -> HandoverPackets.Stop.CODEC.decode(dimension("x".repeat(HandoverPackets.MAX_DIMENSION_BYTES + 1))));
	}

	@Test
	void decodeRejectsANegativeFrontierInTheBoundary() {
		FriendlyByteBuf buffer = buffer();
		buffer.writeLong(1L);
		buffer.writeInt(1);
		buffer.writeInt(WEST.x());
		buffer.writeInt(WEST.z());
		buffer.writeLong(-1L);
		buffer.writeLong(1L);

		Check.rejects(() -> HandoverPackets.Ready.CODEC.decode(buffer));
	}

	@Test
	void encodeRejectsUnitsAndBoundariesAboveTheWireBound() {
		Map<ChunkPos, HandoverPackets.Frontier> oversized = new LinkedHashMap<>();
		for (int index = 0; index <= HandoverPackets.MAX_UNIT_CHUNKS; index++) {
			oversized.put(new ChunkPos(index, index), new HandoverPackets.Frontier(index, index));
		}
		TransferUnit unit = new TransferUnit(OVERWORLD, oversized.keySet());
		HandoverPackets.Boundary boundary = new HandoverPackets.Boundary(oversized);

		Check.rejects(() -> HandoverPackets.Stop.CODEC.encode(buffer(), new HandoverPackets.Stop(1L, unit)));
		Check.rejects(() -> HandoverPackets.Ready.CODEC.encode(buffer(), new HandoverPackets.Ready(1L, boundary)));
	}

	private static HandoverPackets.FinalState stoppedState() {
		return new HandoverPackets.FinalState(Map.of(WEST, 4L, CENTER, 5L, EAST, 6L),
			new HandoverPackets.Boundary(Map.of(WEST, new HandoverPackets.Frontier(5, 3),
				CENTER, new HandoverPackets.Frontier(6, 4), EAST, new HandoverPackets.Frontier(7, 5))), STATE);
	}

	private static Map<ChunkPos, Long> generations(long west, long center, long east) {
		return Map.of(WEST, west, CENTER, center, EAST, east);
	}

	private static FriendlyByteBuf buffer() {
		return new FriendlyByteBuf(Unpooled.buffer());
	}

	private static <T> FriendlyByteBuf trailing(net.minecraft.network.codec.StreamCodec<FriendlyByteBuf, T> codec, T value) {
		FriendlyByteBuf buffer = buffer();
		codec.encode(buffer, value);
		buffer.writeByte(0);
		return buffer;
	}

	private static FriendlyByteBuf unit(ChunkPos first, ChunkPos second) {
		FriendlyByteBuf buffer = buffer();
		buffer.writeLong(1L);
		utf(buffer, OVERWORLD.toString());
		buffer.writeInt(2);
		buffer.writeInt(first.x());
		buffer.writeInt(first.z());
		buffer.writeInt(second.x());
		buffer.writeInt(second.z());
		return buffer;
	}

	private static FriendlyByteBuf unitWithGroups(List<UUID> groups) {
		FriendlyByteBuf buffer = buffer();
		buffer.writeLong(1L);
		utf(buffer, OVERWORLD.toString());
		buffer.writeInt(1);
		buffer.writeInt(WEST.x());
		buffer.writeInt(WEST.z());
		buffer.writeInt(groups.size());
		for (UUID group : groups) buffer.writeUUID(group);
		return buffer;
	}

	private static FriendlyByteBuf unitCount(int count) {
		FriendlyByteBuf buffer = buffer();
		buffer.writeLong(1L);
		utf(buffer, OVERWORLD.toString());
		buffer.writeInt(count);
		// A unit's group count follows its chunks, so the crafted buffer carries one: the refusal under test is the
		// chunk count, not a truncated frame.
		buffer.writeInt(0);
		return buffer;
	}

	private static FriendlyByteBuf boundaryBuffer(ChunkPos first, ChunkPos second) {
		FriendlyByteBuf buffer = buffer();
		buffer.writeLong(1L);
		buffer.writeInt(2);
		buffer.writeInt(first.x());
		buffer.writeInt(first.z());
		buffer.writeLong(1L);
		buffer.writeLong(1L);
		buffer.writeInt(second.x());
		buffer.writeInt(second.z());
		buffer.writeLong(2L);
		buffer.writeLong(2L);
		return buffer;
	}

	private static FriendlyByteBuf boundaryCount(int count) {
		FriendlyByteBuf buffer = buffer();
		buffer.writeLong(1L);
		buffer.writeInt(count);
		return buffer;
	}

	private static FriendlyByteBuf dimension(String value) {
		FriendlyByteBuf buffer = buffer();
		buffer.writeLong(1L);
		utf(buffer, value);
		buffer.writeInt(1);
		buffer.writeInt(0);
		buffer.writeInt(0);
		return buffer;
	}

	private static void utf(FriendlyByteBuf buffer, String value) {
		byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
		buffer.writeInt(bytes.length);
		buffer.writeBytes(bytes);
	}

	private static String readUtf(FriendlyByteBuf buffer) {
		int length = buffer.readInt();
		byte[] bytes = new byte[length];
		buffer.readBytes(bytes);
		return new String(bytes, StandardCharsets.UTF_8);
	}

	private static ChunkPos readChunk(FriendlyByteBuf buffer) {
		return new ChunkPos(buffer.readInt(), buffer.readInt());
	}
}
