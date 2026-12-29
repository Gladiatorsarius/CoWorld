package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Boundary;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Change;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.cyclesync.CycleRelay;
import gladiatorsarius.coworld.common.hash.PlainSlotState;
import gladiatorsarius.coworld.common.hash.ResidentChangeRecord;
import gladiatorsarius.coworld.common.protocol.CyclePackets;
import gladiatorsarius.coworld.common.protocol.SubServerLink;
import gladiatorsarius.coworld.common.handover.HandoverRelay;
import gladiatorsarius.coworld.common.protocol.SnapshotRelay;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;

import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * One completed cycle on the loopback link: its own frame kind, its batch compressed, and a body the reader refuses
 * when it is not the batch it claims to be.
 *
 * <p>The reader's first decision is the tag, and it has to make that decision without decoding a handover message, so
 * the tag sits outside the compressed body and is checked here against the other frame kinds the same reader sees. The
 * compressed size is the one the link's bound applies to, so this measures the frame the child actually sends.
 */
public final class DeltaLinkFrameGameTest {
	private static final String DIMENSION = "minecraft:overworld";
	private static final Chunk CHUNK = new Chunk(DIMENSION, 3, 4);
	private static final String DIGEST = "3f786850e387550fdab836ed7e6dc881de23001b4a1e2c9d7f6b8a0c5d3e1f2b";

	@GameTest
	public void aCycleCrossesTheLinkAsItsOwnFrameKind(GameTestHelper helper) {
		var frame = CycleRelay.frame(cycle(1));

		helper.assertTrue(frame[0] == CycleRelay.CYCLE, "the frame does not start with the cycle tag: " + frame[0]);
		helper.assertTrue(CycleRelay.isCycleFrame(frame), "the reader does not recognise its own cycle frame");
		// The reader's first decision is the tag, so the other kinds are checked by their own tags: a handover frame
		// and a snapshot frame must not be routed as a cycle, and a cycle must not be routed as a snapshot.
		helper.assertFalse(CycleRelay.isCycleFrame(new byte[] {HandoverRelay.OFFER, 0}),
			"a handover frame was taken for a cycle frame");
		helper.assertFalse(CycleRelay.isCycleFrame(new byte[] {SnapshotRelay.SNAPSHOT, 0}),
			"a snapshot frame was taken for a cycle frame");
		helper.assertFalse(SnapshotRelay.isSnapshotFrame(frame), "a cycle frame was taken for a snapshot frame");
		var decoded = CycleRelay.payload(frame);
		helper.assertTrue(decoded.sequence() == 1, "the frame did not carry the cycle's sequence: " + decoded.sequence());
		helper.assertTrue(decoded.frontiers().equals(cycle(1).frontiers()),
			"the frame did not carry the cycle's frontier");
		helper.assertTrue(decoded.records().keySet().equals(Set.of(CHUNK)),
			"the frame did not carry the cycle's record: " + decoded.records().keySet());
		helper.succeed();
	}

	@GameTest
	public void theFrameCarriesTheBatchCompressed(GameTestHelper helper) {
		var cycle = cycle(8);
		var body = new FriendlyByteBuf(Unpooled.buffer());
		int encoded;
		try {
			CyclePackets.Cycle.CODEC.encode(body, cycle);
			encoded = body.readableBytes();
		} finally {
			body.release();
		}

		var frame = CycleRelay.frame(cycle);

		helper.assertTrue(encoded > 0, "the cycle encoded to nothing");
		helper.assertTrue(frame.length - 1 < encoded,
			"the frame body is not smaller than the batch it carries: " + (frame.length - 1) + " of " + encoded);
		helper.assertTrue(frame.length <= SubServerLink.MAX_FRAME_BYTES,
			"the frame exceeds the link bound: " + frame.length);
		helper.assertTrue(CycleRelay.payload(frame).records().size() == 8,
			"the compressed frame did not carry every record");
		helper.succeed();
	}

	@GameTest
	public void aBodyThatIsNotABatchIsRefused(GameTestHelper helper) {
		var frame = new byte[16];
		frame[0] = CycleRelay.CYCLE;
		Arrays.fill(frame, 1, frame.length, (byte) 0x7F);

		helper.assertTrue(CycleRelay.isCycleFrame(frame), "the tag alone has to be enough to route the frame");
		boolean refused = false;
		try {
			CycleRelay.payload(frame);
		} catch (IllegalArgumentException notABatch) {
			refused = true;
		}
		helper.assertTrue(refused, "a body that is not a compressed batch was decoded anyway");
		helper.succeed();
	}

	/** One cycle with {@code records} changed chunks, each carrying a real resident change record. */
	private static CyclePackets.Cycle cycle(int records) {
		var history = new History(DIMENSION, new UUID(0L, 0x7A7AL));
		var chunks = new java.util.HashMap<Chunk, Boundary>();
		var changes = new java.util.HashMap<gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Target, Change>();
		for (int index = 0; index < records; index++) {
			var chunk = new Chunk(DIMENSION, 3 + index, 4);
			chunks.put(chunk, new Boundary(2, 0));
			changes.put(chunk, new Change(chunk, 1, 41, 2, payload(3 + index)));
		}
		return new CyclePackets.Cycle(1, Map.of(history, new Frontier(1, 41, chunks, Set.of())), changes);
	}

	/** The resident change record's own payload, built by the factory the producer uses. */
	private static byte[] payload(int chunkX) {
		return ResidentChangeRecord.encode(new ResidentChangeRecord.Payload(
			new BlockPos(chunkX * 16 + 8, 70, 4 * 16 + 8),
			new PlainSlotState("minecraft:stone"), new PlainSlotState("minecraft:andesite"), DIGEST));
	}

}
