package gladiatorsarius.coworld.server.sync;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncAdmissionResult;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncFilePart;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SyncSendLedgerTest {
	private static final UUID SESSION = UUID.randomUUID();
	private static final byte[] REVISION = new byte[32];

	@Test
	void refusesAnAcceptanceBeforeTheLastPartWentOut() {
		SyncSendLedger ledger = new SyncSendLedger();
		ledger.artifactLength(10);
		ledger.sent(part(4));

		assertEquals(SyncSendLedger.Decision.ABORT_PROTOCOL_VIOLATION,
			ledger.decide(SyncAdmissionResult.accept(SESSION, REVISION)));
	}

	@Test
	void appliesADeclineImmediately() {
		SyncSendLedger ledger = new SyncSendLedger();
		ledger.artifactLength(10);

		assertEquals(SyncSendLedger.Decision.APPLY,
			ledger.decide(SyncAdmissionResult.reject(SESSION, REVISION,
				SyncPackets.REJECT_REVISION_CHANGED)));
	}

	@Test
	void appliesAnAcceptanceOnceTheLastPartIsOut() {
		SyncSendLedger ledger = new SyncSendLedger();
		ledger.artifactLength(4);
		ledger.sent(part(4));
		assertTrue(ledger.updateLastPartSent(true, true));

		assertEquals(SyncSendLedger.Decision.APPLY,
			ledger.decide(SyncAdmissionResult.accept(SESSION, REVISION)));
	}

	@Test
	void theLastPartNeedsFinishedProductionAnEmptyQueueAndEveryByte() {
		SyncSendLedger ledger = new SyncSendLedger();
		ledger.artifactLength(8);
		ledger.sent(part(4));

		assertFalse(ledger.updateLastPartSent(false, true), "production still running");
		assertFalse(ledger.updateLastPartSent(true, false), "parts still queued");
		assertFalse(ledger.updateLastPartSent(true, true), "bytes short of the artifact");

		ledger.sent(part(4));
		assertTrue(ledger.updateLastPartSent(true, true));
		assertTrue(ledger.lastPartSent());
		assertEquals(8, ledger.sentBytes());
	}

	@Test
	void partsNeverExceedTheBucketCapacity() {
		assertEquals(SyncPackets.MAX_PART_BYTES, SyncSendLedger.maxPartBytes(0));
		assertEquals(SyncPackets.MAX_PART_BYTES, SyncSendLedger.maxPartBytes(-5));
		assertEquals(64, SyncSendLedger.maxPartBytes(64));
		assertEquals(1, SyncSendLedger.maxPartBytes(1));
		assertEquals(SyncPackets.MAX_PART_BYTES, SyncSendLedger.maxPartBytes(Long.MAX_VALUE));
	}

	private SyncFilePart part(int length) {
		return new SyncFilePart(SESSION, REVISION, 0, 0, length, new byte[length]);
	}
}
