package gladiatorsarius.coworld.server.handover;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

class SessionHandBackTest {
	private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
	private static final ChunkPos WEST = new ChunkPos(0, 0);
	private static final ChunkPos EAST = new ChunkPos(1, 0);
	private static final ChunkPos NORTH = new ChunkPos(0, 1);
	private static final TransferUnit UNIT = new TransferUnit(WORLD, Set.of(WEST, EAST));
	private static final OwnershipLedger.SubServer ALICE = new OwnershipLedger.SubServer(new UUID(0, 1));
	private static final OwnershipLedger.SubServer BOB = new OwnershipLedger.SubServer(new UUID(0, 2));

	private final OwnershipLedger ledger = new OwnershipLedger(10);
	private final HandoverCoordinator handovers = new HandoverCoordinator(ledger, offer -> true,
		owner -> payload -> { });

	@Test
	void oneAttemptIsBegunForAWholeUnitTheSessionOwns() {
		commit(UNIT, ALICE, 10);

		var started = SessionHandBack.start(ledger, handovers, (dimension, chunk) -> UNIT, ALICE, 20, 8);

		assertEquals(1, started.begun(), "one unit, however many of its members the session owns");
		assertEquals(0, started.skipped());
	}

	@Test
	void aUnitWithAMemberOwnedByAnotherSessionIsSkippedRatherThanSplit() {
		commit(UNIT, ALICE, 10);
		commit(new TransferUnit(WORLD, Set.of(NORTH)), BOB, 30);

		var started = SessionHandBack.start(ledger, handovers,
			(dimension, chunk) -> new TransferUnit(WORLD, Set.of(WEST, NORTH)), ALICE, 40, 8);

		assertEquals(0, started.begun(), "the unit is not wholly the session's");
		assertTrue(started.skipped() > 0);
	}

	@Test
	void aChunkTheTopologyCannotPlaceIsSkipped() {
		commit(UNIT, ALICE, 10);

		var started = SessionHandBack.start(ledger, handovers, (dimension, chunk) -> null, ALICE, 20, 8);

		assertEquals(0, started.begun());
		assertEquals(2, started.skipped(), "both members were skipped");
	}

	@Test
	void theAttemptBoundIsHonoured() {
		commit(UNIT, ALICE, 10);
		var other = new TransferUnit(WORLD, Set.of(NORTH));
		commit(other, ALICE, 20);

		var started = SessionHandBack.start(ledger, handovers,
			(dimension, chunk) -> chunk.equals(NORTH) ? other : UNIT, ALICE, 30, 1);

		assertEquals(1, started.begun());
	}

	@Test
	void aNonPositiveBoundIsRefused() {
		commit(UNIT, ALICE, 10);

		assertThrows(IllegalArgumentException.class,
			() -> SessionHandBack.start(ledger, handovers, (dimension, chunk) -> UNIT, ALICE, 20, 0));
	}

	/** Commits one unit to a session, from the real server at the given tick. */
	private void commit(TransferUnit unit, OwnershipLedger.SubServer session, long tick) {
		var out = ledger.offer(unit, OwnershipLedger.RealServer.INSTANCE, session, tick).orElseThrow();
		var chunks = unit.chunks();
		var readyOnly = new OwnershipLedger.Boundary(chunks.stream().collect(
			java.util.stream.Collectors.toMap(chunk -> chunk, chunk -> new OwnershipLedger.Frontier(0, 0))));
		var stoppedOnly = new OwnershipLedger.FinalState(chunks.stream().collect(
			java.util.stream.Collectors.toMap(chunk -> chunk, chunk -> 1L)),
			new OwnershipLedger.Boundary(chunks.stream().collect(java.util.stream.Collectors.toMap(chunk -> chunk,
				chunk -> new OwnershipLedger.Frontier(2, 1)))), new UUID(0, 3));
		assertTrue(ledger.ready(out, session, readyOnly, tick));
		assertTrue(ledger.requestStop(out, true, tick));
		assertTrue(ledger.sourceStopped(out, OwnershipLedger.RealServer.INSTANCE, stoppedOnly, tick + 1));
		assertTrue(ledger.destinationInstalled(out, session, stoppedOnly, tick + 2).isPresent());
	}
}
