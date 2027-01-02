package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SyncAllowanceTest {
	@Test
	void reservesWithinCapacity() throws Exception {
		SyncAllowance allowance = new SyncAllowance(1000);

		allowance.reserve(400);

		assertEquals(400, allowance.reserved());
		assertEquals(0, allowance.committed());
		assertEquals(600, allowance.remaining());
	}

	@Test
	void rejectsReservationOverCapacity() {
		SyncAllowance allowance = new SyncAllowance(1000);
		assertThrows(SyncFailure.class, () -> allowance.reserve(1001));
	}

	@Test
	void countsCoexistingFiles() throws Exception {
		SyncAllowance allowance = new SyncAllowance(100);
		allowance.reserve(60);

		SyncFailure failure = assertThrows(SyncFailure.class, () -> allowance.reserve(60));
		assertEquals(gladiatorsarius.coworld.common.protocol.SyncPackets.REJECT_INSUFFICIENT_ALLOWANCE,
			failure.reason());
	}

	@Test
	void commitConvertsReservation() throws Exception {
		SyncAllowance allowance = new SyncAllowance(1000);
		allowance.reserve(400);

		allowance.commit(400);

		assertEquals(0, allowance.reserved());
		assertEquals(400, allowance.committed());
		assertEquals(400, allowance.used());
		assertEquals(600, allowance.remaining());
	}

	@Test
	void releaseRestoresCapacity() throws Exception {
		SyncAllowance allowance = new SyncAllowance(1000);
		allowance.reserve(400);

		allowance.release(400);

		assertEquals(0, allowance.used());
		assertEquals(1000, allowance.remaining());
	}

	@Test
	void zeroAllowanceRejectsEveryWrite() {
		SyncAllowance allowance = new SyncAllowance(0);
		assertThrows(SyncFailure.class, () -> allowance.reserve(1));
	}

	@Test
	void rejectsInvalidArguments() {
		assertThrows(IllegalArgumentException.class, () -> new SyncAllowance(-1));
		SyncAllowance allowance = new SyncAllowance(10);
		assertThrows(IllegalArgumentException.class, () -> allowance.reserve(-1));
		assertThrows(IllegalArgumentException.class, () -> allowance.commit(1));
		assertThrows(IllegalArgumentException.class, () -> allowance.release(1));
		assertThrows(IllegalArgumentException.class, () -> allowance.commit(-1));
		assertThrows(IllegalArgumentException.class, () -> allowance.release(-1));
	}

	@Test
	void concurrentReservationsNeverExceedCapacity() throws Exception {
		SyncAllowance allowance = new SyncAllowance(1000);
		AtomicInteger granted = new AtomicInteger();
		ExecutorService executor = Executors.newFixedThreadPool(8);
		try {
			for (int i = 0; i < 20; i++) {
				executor.execute(() -> {
					try {
						allowance.reserve(200);
						granted.incrementAndGet();
					} catch (SyncFailure expected) {
						// capacity exhausted
					}
				});
			}
			executor.shutdown();
			executor.awaitTermination(30, TimeUnit.SECONDS);
		} finally {
			executor.shutdownNow();
		}

		assertEquals(5, granted.get());
		assertEquals(1000, allowance.used());
	}

	@Test
	void theWholeAllowanceIsReservableCommittedAndReleasedAtOnce() throws Exception {
		var allowance = new SyncAllowance(1000);
		assertEquals(1000, allowance.capacity(), "the ledger reports the capacity it was built with");

		allowance.reserve(1000);
		assertEquals(0, allowance.remaining(), "a reservation of exactly what is left fits");

		allowance.commitReplacement(1000, 0);
		assertEquals(1000, allowance.committed(), "committing exactly what was reserved is allowed");
		assertEquals(0, allowance.reserved());
		assertEquals(0, allowance.remaining());
	}

	@Test
	void aReservationThatOnlyFitsWhenCommittedBytesAreIgnoredIsRefused() throws Exception {
		var allowance = new SyncAllowance(1000, 400);
		allowance.reserve(500);

		assertThrows(SyncFailure.class, () -> allowance.reserve(101),
			"the committed bytes count against the allowance as well as the reservation");
		allowance.release(500);
		allowance.reserve(600);
		assertEquals(0, allowance.remaining());
	}


	@Test
	void zeroBytesReserveCommitAndReleaseAreAllowed() throws Exception {
		var allowance = new SyncAllowance(1000);
		allowance.reserve(0);
		allowance.commit(0);
		allowance.release(0);

		assertEquals(1000, allowance.remaining(), "a zero reservation is not a negative one");
	}

	@Test
	void replacingAFileCreditsItsOldBytesAndTheWholeReservationCanBeReleased() throws Exception {
		var allowance = new SyncAllowance(1000);
		allowance.reserve(400);
		allowance.commit(400);
		allowance.reserveReplacement(600, 400);
		allowance.commitReplacement(600, 400);

		assertEquals(600, allowance.committed(), "the replaced file's bytes are credited back");
		assertEquals(0, allowance.reserved());
		assertEquals(400, allowance.remaining());

		var other = new SyncAllowance(1000);
		other.reserve(500);
		other.release(500);
		assertEquals(1000, other.remaining(), "releasing exactly what was reserved is allowed");
	}

	@Test
	void aReplacementMustNameOldBytesTheCommittedTotalCovers() throws Exception {
		var allowance = new SyncAllowance(1000, 100);

		assertThrows(IllegalArgumentException.class, () -> allowance.reserveReplacement(50, -1));
		assertThrows(IllegalArgumentException.class, () -> allowance.reserveReplacement(50, 101));
		assertEquals(0, allowance.reserved(), "a refused replacement reserves nothing");
	}


	@Test
	void aReplacementMayNameNoOldBytesOrTheWholeCommittedTotal() throws Exception {
		var fresh = new SyncAllowance(1000);
		fresh.reserveReplacement(50, 0);
		assertEquals(50, fresh.reserved(), "a file with no old bytes is replaced like a new one");

		var full = new SyncAllowance(1000, 100);
		full.reserveReplacement(50, 100);
		assertEquals(50, full.reserved(), "replacing the whole committed total is allowed");
	}

}
