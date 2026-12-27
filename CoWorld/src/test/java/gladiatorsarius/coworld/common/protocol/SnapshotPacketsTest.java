package gladiatorsarius.coworld.common.protocol;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static gladiatorsarius.coworld.common.protocol.SnapshotPackets.Snapshot;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class SnapshotPacketsTest {
	private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
	private static final UUID SESSION = new UUID(0L, 0xAA);

	@Test
	void roundTripsTheCanonicalBytesAndTheBoundary() {
		var snapshot = new Snapshot(SESSION, WORLD, -3, 7, 120, 5, 2, new byte[] {1, 2, 3});
		FriendlyByteBuf buf = Wire.buffer();

		Snapshot.CODEC.encode(buf, snapshot);
		var decoded = Snapshot.CODEC.decode(buf);

		assertEquals(snapshot.sessionId(), decoded.sessionId());
		assertEquals(snapshot.dimension(), decoded.dimension());
		assertEquals(snapshot.x(), decoded.x());
		assertEquals(snapshot.z(), decoded.z());
		assertEquals(snapshot.completedTick(), decoded.completedTick());
		assertEquals(snapshot.version(), decoded.version());
		assertEquals(snapshot.generation(), decoded.generation());
		assertArrayEquals(snapshot.canonical(), decoded.canonical());
	}

	@Test
	void theBytesAreCopiedInAndOut() {
		byte[] bytes = {9, 9};
		var snapshot = new Snapshot(SESSION, WORLD, 0, 0, 1, 0, 0, bytes);
		bytes[0] = 0;

		assertEquals(9, snapshot.canonical()[0]);
		var handed = snapshot.canonical();
		handed[1] = 0;
		assertEquals(9, snapshot.canonical()[1]);
	}

	@Test
	void rejectsEmptyAndOversizedContent() {
		Check.rejects(() -> new Snapshot(SESSION, WORLD, 0, 0, 0, 0, 0, new byte[0]));
		Check.rejects(() -> new Snapshot(SESSION, WORLD, 0, 0, 0, 0, 0, new byte[SnapshotPackets.SNAPSHOT_LIMIT + 1]));
	}

	@Test
	void rejectsANegativeBoundary() {
		Check.rejects(() -> new Snapshot(SESSION, WORLD, 0, 0, -1, 0, 0, new byte[] {1}));
		Check.rejects(() -> new Snapshot(SESSION, WORLD, 0, 0, 0, -1, 0, new byte[] {1}));
		Check.rejects(() -> new Snapshot(SESSION, WORLD, 0, 0, 0, 0, -1, new byte[] {1}));
	}

	@Test
	void rejectsMissingIdentity() {
		Check.rejects(() -> new Snapshot(null, WORLD, 0, 0, 0, 0, 0, new byte[] {1}));
		Check.rejects(() -> new Snapshot(SESSION, null, 0, 0, 0, 0, 0, new byte[] {1}));
	}

	@Test
	void rejectsMissingContent() {
		Check.rejects(() -> new Snapshot(SESSION, WORLD, 0, 0, 0, 0, 0, null));
	}

	@Test
	void rejectsAZeroLengthEnvelopeOnTheWire() {
		FriendlyByteBuf buf = Wire.buffer();
		buf.writeUUID(SESSION);
		buf.writeUtf(WORLD.toString());
		buf.writeInt(0);
		buf.writeInt(0);
		buf.writeVarLong(0);
		buf.writeVarLong(0);
		buf.writeVarLong(0);
		buf.writeVarInt(0);

		Check.rejects(() -> Snapshot.CODEC.decode(buf));
	}

	@Test
	void acceptsContentExactlyAtTheLimit() {
		var snapshot = new Snapshot(SESSION, WORLD, 0, 0, 0, 0, 0, new byte[SnapshotPackets.SNAPSHOT_LIMIT]);
		FriendlyByteBuf buf = Wire.buffer();

		Snapshot.CODEC.encode(buf, snapshot);
		var decoded = Snapshot.CODEC.decode(buf);

		assertEquals(SnapshotPackets.SNAPSHOT_LIMIT, decoded.canonical().length);
	}

	@Test
	void rejectsTrailingBytes() {
		FriendlyByteBuf buf = Wire.buffer();
		Snapshot.CODEC.encode(buf, new Snapshot(SESSION, WORLD, 0, 0, 1, 1, 1, new byte[] {1}));
		buf.writeByte(0);

		Check.rejects(() -> Snapshot.CODEC.decode(buf));
	}

	@Test
	void rejectsAnOversizedEnvelopeOnTheWire() {
		FriendlyByteBuf buf = Wire.buffer();
		buf.writeUUID(SESSION);
		buf.writeUtf(WORLD.toString());
		buf.writeInt(0);
		buf.writeInt(0);
		buf.writeVarLong(0);
		buf.writeVarLong(0);
		buf.writeVarLong(0);
		buf.writeVarInt(SnapshotPackets.SNAPSHOT_LIMIT + 1);

		Check.rejects(() -> Snapshot.CODEC.decode(buf));
	}

	@Test
	void typeReturnsTheSnapshotType() {
		assertEquals(Snapshot.TYPE, new Snapshot(SESSION, WORLD, 0, 0, 0, 0, 0, new byte[] {1}).type());
	}
}
