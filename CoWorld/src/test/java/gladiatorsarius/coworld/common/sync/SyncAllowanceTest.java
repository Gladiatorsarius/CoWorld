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
}
