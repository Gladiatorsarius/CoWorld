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
		ledger.totalLength(10);
		ledger.sent(part(4));

		assertEquals(SyncSendLedger.Decision.ABORT_PROTOCOL_VIOLATION,
			ledger.decide(SyncAdmissionResult.accept(SESSION, REVISION)));
	}

	@Test
	void aTransferWithNothingToSendHasNoLastPart() {
		SyncSendLedger ledger = new SyncSendLedger();

		assertFalse(ledger.lastPartSent(), "zero bytes sent out of zero is not a finished transfer");
	}

	@Test
	void appliesADeclineImmediately() {
		SyncSendLedger ledger = new SyncSendLedger();
		ledger.totalLength(10);

		assertEquals(SyncSendLedger.Decision.APPLY,
			ledger.decide(SyncAdmissionResult.reject(SESSION, REVISION,
				SyncPackets.REJECT_REVISION_CHANGED)));
	}

	@Test
	void appliesAnAcceptanceOnceTheLastPartIsOut() {
		SyncSendLedger ledger = new SyncSendLedger();
		ledger.totalLength(4);
		ledger.sent(part(4));

		assertEquals(SyncSendLedger.Decision.APPLY,
			ledger.decide(SyncAdmissionResult.accept(SESSION, REVISION)));
	}

	@Test
	void completionDependsOnBytesHandedToTheConnectionNotTheProducer() {
		SyncSendLedger ledger = new SyncSendLedger();
		ledger.totalLength(8);
		ledger.sent(part(4));
		assertFalse(ledger.lastPartSent());

		ledger.sent(part(4));
		assertTrue(ledger.lastPartSent());
		assertEquals(8, ledger.sentBytes());
	}

	@Test
	void partsNeverExceedTheBucketCapacity() {
		assertEquals(SyncPackets.MAX_PART_BYTES, SyncSendLedger.maxPartBytes(0));
		assertEquals(SyncPackets.MAX_PART_BYTES, SyncSendLedger.maxPartBytes(-5));
		assertEquals(128 - SyncPackets.PART_HEADER_BYTES, SyncSendLedger.maxPartBytes(128));
		assertEquals(0, SyncSendLedger.maxPartBytes(SyncPackets.PART_HEADER_BYTES));
		assertEquals(1, SyncSendLedger.maxPartBytes(SyncPackets.PART_HEADER_BYTES + 1));
		assertEquals(SyncPackets.MAX_PART_BYTES, SyncSendLedger.maxPartBytes(Long.MAX_VALUE));
	}

	private SyncFilePart part(int length) {
		return new SyncFilePart(SESSION, REVISION, 0, 0, length, new byte[length]);
	}
}
