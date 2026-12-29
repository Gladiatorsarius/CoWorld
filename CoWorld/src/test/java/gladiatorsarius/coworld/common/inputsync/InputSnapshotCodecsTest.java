package gladiatorsarius.coworld.common.inputsync;

import gladiatorsarius.coworld.server.deltasync.InputSnapshotCodecs;

import gladiatorsarius.coworld.common.protocol.InputPackets;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InputSnapshotCodecsTest {
	private static final ChunkHashComparer.ChunkKey CHUNK =
		new ChunkHashComparer.ChunkKey(Identifier.parse("minecraft:overworld"), new ChunkPos(2, 3));
	private static final InputScope<ChunkHashComparer.ChunkKey> SCOPE =
		new InputScope<>(CHUNK, new UUID(0L, 7L), 3L);
	private static final UUID CAUSE = new UUID(0L, 11L);
	private static final InputPackets.BlockUpdate UPDATE =
		new InputPackets.BlockUpdate(17, 70, 34, "minecraft:andesite");

	@Test
	void aWindowTravelsAsBytesAndComesBackEqual() throws IOException {
		var window = new InputReplayWindow<ChunkHashComparer.ChunkKey, InputPackets.BlockUpdate>(SCOPE);
		window.offer(new InputDelivery<>(SCOPE, 1L, CAUSE, UPDATE));
		var pending = new InputDelivery<>(SCOPE, 2L, new UUID(0L, 12L),
			new InputPackets.BlockUpdate(18, 70, 34, "minecraft:stone"));
		window.offer(pending);

		byte[] bytes = InputSnapshotCodecs.BLOCK_UPDATES.encode(window.snapshot());
		var decoded = InputSnapshotCodecs.BLOCK_UPDATES.decodeExact(bytes,
			new InputWatermark<>(SCOPE, window.snapshot().watermark().lastAppliedSequence()));

		assertEquals(SCOPE, decoded.watermark().scope(), "the target travels with the bookkeeping");
		assertEquals(java.util.Arrays.asList(window.snapshot().copyAppliedCauses()), decoded.appliedCauses(),
			"the applied causes are the ones the window held");
		assertEquals(2, decoded.pendingInputs().size(), "both unapplied actions travel");
		assertEquals(pending.payload(), decoded.pendingInputs().get(1).payload(),
			"and a decoded action equals the one that was encoded");
	}

	@Test
	void theLargestLegalActionTravels() throws IOException {
		var window = new InputReplayWindow<ChunkHashComparer.ChunkKey, InputPackets.BlockUpdate>(SCOPE);
		var longest = new InputPackets.BlockUpdate(1, 2, 3, "a".repeat(InputPackets.BlockUpdate.MAX_STATE_CHARS));
		window.offer(new InputDelivery<>(SCOPE, 1L, CAUSE, longest));

		byte[] bytes = InputSnapshotCodecs.BLOCK_UPDATES.encode(window.snapshot());
		var decoded = InputSnapshotCodecs.BLOCK_UPDATES.decodeExact(bytes,
			new InputWatermark<>(SCOPE, window.snapshot().watermark().lastAppliedSequence()));

		assertEquals(longest, decoded.pendingInputs().getFirst().payload(),
			"an action at the state bound is a legal action, so its bookkeeping has to encode and come back equal");
	}

	@Test
	void bookkeepingOverTheWireBoundIsRefusedRatherThanTruncated() {
		var window = new InputReplayWindow<ChunkHashComparer.ChunkKey, InputPackets.BlockUpdate>(SCOPE);
		for (int i = 0; i < InputSnapshotCodecs.LIMITS.pendingCount() + 1; i++) {
			window.offer(new InputDelivery<>(SCOPE, i + 1L, new UUID(0L, 100L + i), UPDATE));
		}

		assertThrows(IOException.class, () -> InputSnapshotCodecs.BLOCK_UPDATES.encode(window.snapshot()),
			"a window that does not fit the wire bound fails instead of losing an action");
	}
}
