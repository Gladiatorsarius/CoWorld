package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Boundary;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Change;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Header;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CycleInstallerTest {
	private static final UUID SESSION = new UUID(0, 1);
	private static final History HISTORY = new History("minecraft:overworld", new UUID(0, 3));
	private static final Chunk A = new Chunk("minecraft:overworld", 0, 0);
	private static final long GENERATION = 7;
	private static final byte[] PAYLOAD = {9, 9};

	private static Map<History, Frontier> baseline() {
		return Map.of(HISTORY, new Frontier(GENERATION, 4, Map.of(A, new Boundary(0, 0)), Set.of()));
	}

	private static Map<History, Frontier> next() {
		return Map.of(HISTORY, new Frontier(GENERATION, 5, Map.of(A, new Boundary(1, 0)), Set.of()));
	}

	private static Header header() {
		return new Header(2, next(), Set.of(A), 100);
	}

	private static Change change() {
		return new Change(A, GENERATION, 5, 0, PAYLOAD);
	}

	private static CompletedCycles cycles() {
		return new CompletedCycles(SESSION, 1, baseline(), Set.of(), Map.of(A, 0L), 10, 600, 8, 1_000_000);
	}

	private static CompletedCycles completeCycle() {
		var cycles = cycles();
		cycles.offerHeader(SESSION, header(), 10);
		cycles.offerRecord(SESSION, 2, change());
		cycles.offerFinalMarker(SESSION, 2);
		return cycles;
	}

	@Test
	void installsTheSameCycleWhenTheTransactionTakesTheCandidate() {
		var cycles = completeCycle();
		var installer = new CycleInstaller(cycles);

		assertEquals(CycleInstaller.Outcome.INSTALLED,
			installer.installNext(change -> true, Map.of(A, 0L), candidate -> { }));
	}

	@Test
	void aCycleTheTransactionAlreadyAcknowledgedIsRefusedRatherThanInstalledTwice() {
		var cycles = completeCycle();
		var installer = new CycleInstaller(cycles);

		assertEquals(CycleInstaller.Outcome.FAILED, installer.installNext(change -> true, Map.of(A, 0L),
			candidate -> cycles.noteInstalled(candidate)));
	}

	@Test
	void installsTheCompleteCycle() {
		var cycles = completeCycle();
		var installer = new CycleInstaller(cycles);
		assertEquals(CycleInstaller.Outcome.INSTALLED, installer.installNext(change -> true, Map.of(A, 0L), () -> { }));
		assertEquals(2, cycles.installedSequence());
		assertEquals(5, cycles.installed().get(HISTORY).tick());
	}

	@Test
	void reportsNothingReadyBeforeTheCycleIsComplete() {
		var cycles = cycles();
		cycles.offerHeader(SESSION, header(), 10);
		assertEquals(CycleInstaller.Outcome.NOTHING_READY,
			new CycleInstaller(cycles).installNext(change -> true, Map.of(A, 0L), () -> { }));
	}

	@Test
	void refusesTheWholeCycleWhenAPayloadIsRejected() {
		var cycles = completeCycle();
		var installer = new CycleInstaller(cycles);
		assertEquals(CycleInstaller.Outcome.REFUSED_PAYLOAD, installer.installNext(change -> false, Map.of(A, 0L), () -> { }));
		assertEquals(1, cycles.installedSequence());
		assertTrue(cycles.needsSnapshot());
	}

	@Test
	void refusesTheWholeCycleBelowTheRequiredInputFloor() {
		var cycles = completeCycle();
		var installer = new CycleInstaller(cycles);
		assertEquals(CycleInstaller.Outcome.REFUSED_INPUT_FLOOR, installer.installNext(change -> true, Map.of(A, 3L), () -> { }));
		assertEquals(1, cycles.installedSequence());
		assertTrue(cycles.needsSnapshot());
	}

	@Test
	void reportsFailureWhenTheTransactionThrows() {
		var cycles = completeCycle();
		var installer = new CycleInstaller(cycles);
		assertThrows(IllegalStateException.class, () -> installer.installNext(change -> true, Map.of(A, 0L), () -> {
			throw new IllegalStateException("world write failed");
		}));
		assertEquals(1, cycles.installedSequence());
		assertTrue(cycles.needsSnapshot());
	}
}
