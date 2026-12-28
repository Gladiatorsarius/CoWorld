package gladiatorsarius.coworld.common.protocol;

import gladiatorsarius.coworld.common.types.TransferUnit;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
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
	void aRequestRefusesTrailingBytes() {
		var request = new HandoverShadowPackets.ShadowHashRequest(4L, UNIT,
			Map.of(FIRST, new HandoverPackets.Frontier(11, 2), SECOND, new HandoverPackets.Frontier(12, 3)));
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
}
