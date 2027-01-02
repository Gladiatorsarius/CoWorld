package gladiatorsarius.coworld.common.hash;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

final class PublishedLightGateTest {
	@Test
	void busyWorkerDeclinesWithoutEnteringReadAndLaterReadCanRun() throws InterruptedException {
		var gate = new PublishedLightGate();
		var entered = new CountDownLatch(1);
		var release = new CountDownLatch(1);
		var workerFailure = new AtomicReference<Throwable>();
		var worker = Thread.ofVirtual().start(() -> {
			try {
				gate.publish(() -> {
					entered.countDown();
					try {
						release.await();
						return 1;
					} catch (InterruptedException interrupted) {
						Thread.currentThread().interrupt();
						throw new AssertionError(interrupted);
					}
				});
			} catch (Throwable failure) {
				workerFailure.set(failure);
			}
		});
		try {
			assertTrue(entered.await(5, java.util.concurrent.TimeUnit.SECONDS));
			assertTimeoutPreemptively(Duration.ofSeconds(2), () ->
				assertThrows(PublishedLightGate.Busy.class, () -> gate.read(() -> fail("entered active reconciliation"))));
		} finally {
			release.countDown();
			worker.join(Duration.ofSeconds(5));
		}
		assertFalse(worker.isAlive());
		assertNull(workerFailure.get());
		assertEquals(42, gate.read(() -> Integer.valueOf(42)).intValue());
	}

	@Test
	void aRefusalSaysWhichReadItWas() {
		// A reader waits for the next tail whichever kind it meets; an install that owns the column answers a queued
		// column by replacing it, so the two refusals have to be tellable apart at the catch.
		assertTrue(new PublishedLightGate.Busy().gate());
		assertFalse(new PublishedLightGate.Busy().queuedColumn());
		assertFalse(PublishedLightGate.Busy.queuedColumn("queued").gate());
		assertTrue(PublishedLightGate.Busy.queuedColumn("queued").queuedColumn());
		assertEquals("queued", PublishedLightGate.Busy.queuedColumn("queued").getMessage());
		assertEquals(PublishedLightGate.Busy.Kind.MOVED, PublishedLightGate.Busy.moved("moved").kind());
		assertFalse(PublishedLightGate.Busy.moved("moved").queuedColumn());
	}

	@Test
	void publishAnswersWithTheSuppliersOwnValue() {
		var gate = new PublishedLightGate();
		assertEquals(4, gate.publish(() -> 4), "the caller's own count must come back from the publication pass");
		assertEquals("available", gate.read(() -> "available"), "and the gate is free again afterwards");
	}

	@Test
	void failedReadAndNativeUpdateReleaseTheGate() {
		var gate = new PublishedLightGate();
		var fault = new IllegalStateException("fixture");
		assertSame(fault, assertThrows(IllegalStateException.class, () -> gate.read(() -> { throw fault; })));
		assertSame(fault, assertThrows(IllegalStateException.class, () -> gate.publish(() -> {
			assertThrows(PublishedLightGate.Busy.class, () -> gate.read(() -> fail("read reentered native publication")));
			throw fault;
		})));
		assertEquals("available", gate.read(() -> "available"));
	}
}
