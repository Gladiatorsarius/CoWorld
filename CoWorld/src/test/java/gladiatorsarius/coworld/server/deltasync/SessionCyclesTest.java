package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Admission;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Boundary;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Change;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Target;
import gladiatorsarius.coworld.common.protocol.CyclePackets.Cycle;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.handover.HandoverCoordinator;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.FinalState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SessionCyclesTest {
	private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
	private static final ChunkPos WEST = new ChunkPos(0, 0);
	private static final ChunkPos EAST = new ChunkPos(1, 0);
	private static final TransferUnit UNIT = new TransferUnit(WORLD, Set.of(WEST, EAST));
	private static final UUID SESSION = new UUID(0L, 0xAA);
	private static final OwnershipLedger.SubServer OWNER = new OwnershipLedger.SubServer(SESSION);
	private static final UUID HISTORY = new UUID(0L, 7L);
	private static final long TIMEOUT = 600;

	@Test
	void aHealthySessionThatKeepsReportingIsNeverReclaimed() {
		var fixture = fixture().committed();

		boolean reclaimed = false;
		for (long tick = 0; tick <= 2_000; tick++) {
			if (tick % 100 == 0) {
				fixture.lane.receive(heartbeat(1 + tick / 100, 11 + tick / 100), 64, tick);
			}
			reclaimed |= fixture.lane.tick(tick).isPresent();
		}

		assertFalse(reclaimed, "a session that reports every 100 ticks never hits a 600-tick timeout");
		assertEquals(OWNER, fixture.ledger.ownership(WORLD, WEST).owner());
	}

	@Test
	void aSessionThatStopsReportingIsReclaimedAtTheTimeout() {
		var fixture = fixture().committed();
		fixture.lane.receive(heartbeat(1, 11), 64, 100);

		assertTrue(fixture.lane.tick(100 + TIMEOUT - 1).isEmpty(), "the timer has not run out yet");
		var reclaimed = fixture.lane.tick(100 + TIMEOUT).orElseThrow();

		assertEquals(Set.of(WEST, EAST),
			reclaimed.reclaimed().stream().map(OwnershipLedger.ReclaimedMember::position).collect(java.util.stream.Collectors.toSet()));
		assertEquals(OwnershipLedger.RealServer.INSTANCE, fixture.ledger.ownership(WORLD, WEST).owner(),
			"the real server owns the chunks again");
		assertTrue(fixture.lane.retired());
		assertTrue(fixture.lane.tick(5_000).isEmpty(), "a retired session does not reclaim twice");
	}

	@Test
	void theTimerStartsAtTheFirstOwnershipCommit() {
		var fixture = fixture();

		assertFalse(fixture.lane.timerStarted());
		assertTrue(fixture.lane.tick(10_000).isEmpty(), "no commit, no timer, no reclaim");

		fixture.lane.ownershipCommitted();

		assertTrue(fixture.lane.timerStarted());
	}

	@Test
	void aHeartbeatOnlyCycleInstallsWithNoRecords() {
		var fixture = fixture().committed();

		var received = fixture.lane.receive(heartbeat(1, 11), 64, 100);
		var outcome = fixture.lane.installNext(change -> true, floors(), () -> { });

		assertTrue(received.taken(), () -> "heartbeat admission " + received.admission());
		assertEquals(0, received.admittedRecords());
		assertEquals(CycleInstaller.Outcome.INSTALLED, outcome);
	}

	@Test
	void aCycleCarryingOneChangeInstallsIt() {
		var fixture = fixture().committed();

		var received = fixture.lane.receive(withOneChange(1, 11), 64, 100);
		var installed = new java.util.ArrayList<Target>();
		var outcome = fixture.lane.installNext(change -> {
			installed.add(change.target());
			return true;
		}, floors(), () -> { });

		assertTrue(received.taken(), () -> "admission " + received.admission());
		assertEquals(1, received.admittedRecords());
		assertEquals(CycleInstaller.Outcome.INSTALLED, outcome);
		assertEquals(java.util.List.of(wireChunk(WEST)), installed);
	}

	@Test
	void aRecordForTheWrongGenerationIsRefusedAndKeepsNothing() {
		var fixture = fixture().committed();
		var frontier = new Frontier(0, 11, Map.of(wireChunk(WEST), new Boundary(6, 2),
			wireChunk(EAST), new Boundary(1, 0)), Set.of());
		var change = new Change(wireChunk(WEST), 0, 11, 5, new byte[] {1});

		var received = fixture.lane.receive(new Cycle(1, Map.of(new History(WORLD.toString(), HISTORY), frontier),
			Map.of(wireChunk(WEST), change)), 64, 100);

		assertFalse(received.taken());
		assertEquals(0, received.admittedRecords());
		assertFalse(received.admission() == Admission.ADVANCED || received.admission() == Admission.BUFFERED);
	}

	@Test
	void aRetiredSessionTakesNothingElse() {
		var fixture = fixture().committed();
		fixture.lane.receive(heartbeat(1, 11), 64, 100);
		fixture.lane.tick(100 + TIMEOUT);

		var received = fixture.lane.receive(heartbeat(2, 12), 64, 5_000);

		assertEquals(Admission.STALE, received.admission());
		assertEquals(CycleInstaller.Outcome.NOTHING_READY, fixture.lane.installNext(change -> true, floors(), () -> { }));
	}

	private static Map<Chunk, Long> floors() {
		return Map.of(wireChunk(WEST), 0L, wireChunk(EAST), 0L);
	}

	private static Chunk wireChunk(ChunkPos position) {
		return new Chunk(WORLD.toString(), position.x(), position.z());
	}

	private Cycle heartbeat(long sequence, long tick) {
		return new Cycle(sequence, Map.of(new History(WORLD.toString(), HISTORY), frontier(tick, false)), Map.of());
	}

	private Cycle withOneChange(long sequence, long tick) {
		var chunk = wireChunk(WEST);
		return new Cycle(sequence, Map.of(new History(WORLD.toString(), HISTORY), frontier(tick, true)),
			Map.of(chunk, new Change(chunk, committedGeneration, tick, 5, new byte[] {1, 2})));
	}

	private long committedGeneration;

	private Frontier frontier(long tick, boolean westAdvanced) {
		return new Frontier(committedGeneration, tick,
			Map.of(wireChunk(WEST), new Boundary(westAdvanced ? 6 : 5, 2), wireChunk(EAST), new Boundary(1, 0)),
			Set.of());
	}

	private Fixture fixture() {
		var ledger = new OwnershipLedger(10);
		var transfer = ledger.offer(UNIT, OwnershipLedger.RealServer.INSTANCE, OWNER, 0).orElseThrow();
		var boundary = new OwnershipLedger.Boundary(Map.of(WEST, new OwnershipLedger.Frontier(0, 1), EAST, new OwnershipLedger.Frontier(0, 1)));
		var finalBoundary = new OwnershipLedger.Boundary(Map.of(WEST, new OwnershipLedger.Frontier(2, 2), EAST, new OwnershipLedger.Frontier(2, 2)));
		var stopped = new FinalState(Map.of(WEST, 1L, EAST, 1L), finalBoundary, new UUID(0L, 3L));
		assertTrue(ledger.ready(transfer, OWNER, boundary, 0));
		assertTrue(ledger.requestStop(transfer, true, 0));
		assertTrue(ledger.sourceStopped(transfer, OwnershipLedger.RealServer.INSTANCE, stopped, 1));
		assertTrue(ledger.destinationInstalled(transfer, OWNER, stopped, 2).isPresent());
		committedGeneration = ledger.ownership(WORLD, WEST).generation();

		var baseline = Map.of(new History(WORLD.toString(), HISTORY),
			new Frontier(committedGeneration, 10, Map.of(wireChunk(WEST), new Boundary(5, 2),
				wireChunk(EAST), new Boundary(1, 0)), Set.of()));
		var floors = Map.of(wireChunk(WEST), 0L, wireChunk(EAST), 0L);
		var cycles = new CompletedCycles(SESSION, 0, baseline, Set.of(), floors, 0, TIMEOUT, 8, 1L << 20);
		var handovers = new HandoverCoordinator(ledger, offer -> false, owner -> null);
		var lane = new SessionCycles(OWNER, cycles, new CycleInstaller(cycles), ledger, handovers);
		return new Fixture(ledger, lane);
	}

	private record Fixture(OwnershipLedger ledger, SessionCycles lane) {
		Fixture committed() {
			lane.ownershipCommitted();
			return this;
		}
	}
}
