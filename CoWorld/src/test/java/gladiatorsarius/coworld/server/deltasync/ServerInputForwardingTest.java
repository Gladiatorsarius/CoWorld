package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.inputsync.InputScope;
import gladiatorsarius.coworld.common.protocol.InputPackets;
import gladiatorsarius.coworld.common.protocol.InputRelay;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static gladiatorsarius.coworld.server.deltasync.ServerInputForwarding.Decision;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServerInputForwardingTest {
	private static final Identifier DIMENSION = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final ChunkHashComparer.ChunkKey CHUNK =
		new ChunkHashComparer.ChunkKey(DIMENSION, new ChunkPos(0, 0));
	private static final ChunkHashComparer.ChunkKey UNOWNED =
		new ChunkHashComparer.ChunkKey(DIMENSION, new ChunkPos(5, 5));
	private static final UUID OWNER = new UUID(0L, 91L);
	private static final long GENERATION = 6L;
	private static final UUID CAUSE = new UUID(0L, 92L);
	private static final InputPackets.BlockUpdate UPDATE =
		new InputPackets.BlockUpdate(3, 65, 4, "minecraft:stone");
	private static final BlockPos IN_CHUNK = new BlockPos(3, 65, 4);
	private static final BlockPos IN_UNOWNED = new BlockPos(5 * 16 + 1, 65, 5 * 16 + 1);

	/** The real server's routing, stated by the test rather than inferred. */
	private static final class Owns implements ServerInputForwarding.Owners {
		private final Map<ChunkHashComparer.ChunkKey, InputScope<ChunkHashComparer.ChunkKey>> owned = new HashMap<>();

		private Owns(ChunkHashComparer.ChunkKey... chunks) {
			for (ChunkHashComparer.ChunkKey chunk : chunks) {
				owned.put(chunk, new InputScope<>(chunk, OWNER, GENERATION));
			}
		}

		@Override
		public Optional<InputScope<ChunkHashComparer.ChunkKey>> ownerOf(ChunkHashComparer.ChunkKey chunk) {
			return Optional.ofNullable(owned.get(chunk));
		}
	}

	@Test
	void anUnownedChunkIsLeftAloneAndNothingIsSequenced() {
		InputRouting routing = new InputRouting();
		var gate = new ServerInputForwarding(new Owns(CHUNK), routing);

		var forwarding = gate.action(DIMENSION, IN_UNOWNED, CAUSE, UPDATE);

		assertEquals(Decision.LEFT_ALONE, forwarding.decision());
		assertTrue(forwarding.frame().isEmpty());
		assertTrue(routing.route(UNOWNED).isEmpty());
		assertTrue(routing.floors().isEmpty());
	}

	@Test
	void anOwnedChunkForwardsTheActionAndNeverAppliesIt() {
		InputRouting routing = new InputRouting();
		var gate = new ServerInputForwarding(new Owns(CHUNK), routing);

		var forwarding = gate.action(DIMENSION, IN_CHUNK, CAUSE, UPDATE);

		assertEquals(Decision.FORWARDED, forwarding.decision());
		var delivery = InputRelay.delivery(forwarding.frame().orElseThrow());
		assertEquals(1L, delivery.sequence());
		assertEquals(CAUSE, delivery.cause());
		assertEquals(CHUNK.dimension(), delivery.scope().dimension());
		assertEquals(0, delivery.scope().x());
		assertEquals(0, delivery.scope().z());
	}

	@Test
	void aRetriedActionKeepsItsSequence() {
		InputRouting routing = new InputRouting();
		var gate = new ServerInputForwarding(new Owns(CHUNK), routing);

		long first = InputRelay.delivery(gate.action(DIMENSION, IN_CHUNK, CAUSE, UPDATE).frame().orElseThrow())
			.sequence();
		long retry = InputRelay.delivery(gate.action(DIMENSION, IN_CHUNK, CAUSE, UPDATE).frame().orElseThrow())
			.sequence();

		assertEquals(1L, first);
		assertEquals(first, retry);
	}

	@Test
	void anAcknowledgedActionIsNotForwardedAgainAndIsStillNotOursToApply() {
		InputRouting routing = new InputRouting();
		var gate = new ServerInputForwarding(new Owns(CHUNK), routing);
		gate.action(DIMENSION, IN_CHUNK, CAUSE, UPDATE);
		routing.acknowledge(new InputPackets.Watermark(
			new InputPackets.Scope(DIMENSION, 0, 0, OWNER, GENERATION), 1L));

		var forwarding = gate.action(DIMENSION, IN_CHUNK, CAUSE, UPDATE);

		assertEquals(Decision.ALREADY_APPLIED, forwarding.decision());
		assertTrue(forwarding.frame().isEmpty());
	}

	@Test
	void aPausedTargetHoldsTheActionWithoutSendingIt() {
		InputRouting routing = new InputRouting();
		var gate = new ServerInputForwarding(new Owns(CHUNK), routing);
		gate.action(DIMENSION, IN_CHUNK, CAUSE, UPDATE);
		routing.pause(CHUNK, OWNER, GENERATION);

		var forwarding = gate.action(DIMENSION, IN_CHUNK, new UUID(0L, 93L), UPDATE);

		assertEquals(Decision.HELD, forwarding.decision());
		assertTrue(forwarding.frame().isEmpty());
	}

	@Test
	void aChunkWhoseTwoOwnershipRecordsDisagreeIsRefusedRatherThanLeftToTheServer() {
		InputRouting routing = new InputRouting();
		routing.forward(CHUNK, OWNER, GENERATION, CAUSE, UPDATE);
		routing.commit(CHUNK, OWNER, GENERATION, new UUID(0L, 94L), GENERATION + 1,
			new InputPackets.Watermark(new InputPackets.Scope(DIMENSION, 0, 0, OWNER, GENERATION), 0L));
		var stale = new ServerInputForwarding.Owners() {
			@Override
			public Optional<InputScope<ChunkHashComparer.ChunkKey>> ownerOf(ChunkHashComparer.ChunkKey chunk) {
				return Optional.of(new InputScope<>(chunk, OWNER, GENERATION));
			}
		};
		var gate = new ServerInputForwarding(stale, routing);

		var forwarding = gate.action(DIMENSION, IN_CHUNK, new UUID(0L, 95L), UPDATE);

		assertEquals(Decision.REFUSED, forwarding.decision());
		assertTrue(forwarding.frame().isEmpty());
	}

	@Test
	void theTargetIsTheChunkThePositionFallsIn() {
		assertEquals(new ChunkHashComparer.ChunkKey(DIMENSION, new ChunkPos(0, 0)),
			ServerInputForwarding.target(DIMENSION, new BlockPos(0, -64, 0)));
		assertEquals(new ChunkHashComparer.ChunkKey(DIMENSION, new ChunkPos(-1, -1)),
			ServerInputForwarding.target(DIMENSION, new BlockPos(-1, 320, -1)));
		assertEquals(new ChunkHashComparer.ChunkKey(DIMENSION, new ChunkPos(1, 1)),
			ServerInputForwarding.target(DIMENSION, new BlockPos(16, 0, 16)));
	}

	@Test
	void refusesToWorkWithoutItsInputs() {
		assertThrows(NullPointerException.class, () -> new ServerInputForwarding(null, new InputRouting()));
		assertThrows(NullPointerException.class, () -> new ServerInputForwarding(new Owns(), null));
		var gate = new ServerInputForwarding(new Owns(CHUNK), new InputRouting());
		assertThrows(NullPointerException.class, () -> gate.action(null, IN_CHUNK, CAUSE, UPDATE));
		assertThrows(NullPointerException.class, () -> gate.action(DIMENSION, null, CAUSE, UPDATE));
		assertThrows(NullPointerException.class, () -> gate.action(DIMENSION, IN_CHUNK, null, UPDATE));
		assertThrows(NullPointerException.class, () -> gate.action(DIMENSION, IN_CHUNK, CAUSE, null));
	}

	@Test
	void aDecisionCarriesAFrameExactlyWhenItForwards() {
		assertThrows(IllegalArgumentException.class,
			() -> new ServerInputForwarding.Forwarding(Decision.FORWARDED, Optional.empty()));
		assertThrows(IllegalArgumentException.class, () -> new ServerInputForwarding.Forwarding(Decision.LEFT_ALONE,
			Optional.of(new byte[]{1})));
	}

	@Test
	void theGateExposesTheRoutingItSequencedThrough() {
		InputRouting routing = new InputRouting();

		assertEquals(routing, new ServerInputForwarding(new Owns(), routing).routing());
	}
}
