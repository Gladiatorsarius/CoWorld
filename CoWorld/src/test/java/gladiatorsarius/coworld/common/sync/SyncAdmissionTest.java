package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.UUID;

import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncAdmissionResult;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncFilePart;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SyncAdmissionTest {
	private final long[] clock = {0L};

	@TempDir
	Path temp;

	@Test
	void refusesToSendBeforeAManifest() throws Exception {
		Fixture fixture = fixture();

		assertNull(fixture.admission().nextPart());
		assertEquals(SyncAdmission.Phase.AWAITING_MANIFEST, fixture.admission().phase());
	}

	@Test
	void refusesASecondManifest() throws Exception {
		Fixture fixture = fixture();
		fixture.admission().begin(fixture.manifest());

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> fixture.admission().begin(fixture.manifest()));
		assertEquals(SyncPackets.REJECT_PROTOCOL_VIOLATION, failure.reason());
	}

	@Test
	void refusesAManifestFromAnotherSession() throws Exception {
		Fixture fixture = fixture();
		SyncAdmission foreign = new SyncAdmission(UUID.randomUUID(), fixture.source(),
			new TokenBucket(0, () -> clock[0]));

		SyncFailure failure = assertThrows(SyncFailure.class, () -> foreign.begin(fixture.manifest()));
		assertEquals(SyncPackets.REJECT_PROTOCOL_VIOLATION, failure.reason());
	}

	@Test
	void sendsEveryEntryThenStops() throws Exception {
		Fixture fixture = fixture();
		fixture.admission().begin(fixture.manifest());

		SyncFilePart entryPart = fixture.admission().nextPart();
		SyncFilePart artifactPart = fixture.admission().nextPart();

		assertEquals(0, entryPart.entryIndex());
		assertEquals(3L, entryPart.totalLength());
		assertEquals(1, artifactPart.entryIndex());
		assertEquals(8L, artifactPart.totalLength());
		assertNull(fixture.admission().nextPart());
		assertTrue(fixture.admission().sendingComplete());
	}

	@Test
	void completesAsSoonAsTheLastPartIsSent() throws Exception {
		Fixture fixture = fixture();
		fixture.admission().begin(fixture.manifest());

		fixture.admission().nextPart();
		SyncFilePart last = fixture.admission().nextPart();

		assertEquals(1, last.entryIndex());
		assertTrue(fixture.admission().sendingComplete());
		fixture.admission().onResult(SyncAdmissionResult.accept(fixture.manifest().sessionId(),
			fixture.manifest().revisionId()));
		assertEquals(SyncAdmission.Phase.ADMITTED, fixture.admission().phase());
	}

	@Test
	void waitsForBucketCredit() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp.resolve("server"));
		Fixtures.write(roots.root(1).base(), "big.jar", "z".repeat(100));
		SyncManifest manifest = Fixtures.manifest(new ManifestBuilder().build(roots), UUID.randomUUID());
		SyncAdmission admission = new SyncAdmission(manifest.sessionId(), new ExecutionSource(roots),
			new TokenBucket(10, () -> clock[0]));
		admission.begin(manifest);

		assertEquals(10, admission.nextPart().data().length);
		assertNull(admission.nextPart());

		clock[0] += 1_000_000_000L;

		assertEquals(10, admission.nextPart().data().length);
	}

	@Test
	void refusesAResultForAnotherRevision() throws Exception {
		Fixture fixture = fixture();
		fixture.admission().begin(fixture.manifest());

		SyncFailure failure = assertThrows(SyncFailure.class, () -> fixture.admission()
			.onResult(SyncAdmissionResult.accept(UUID.randomUUID(), fixture.manifest().revisionId())));
		assertEquals(SyncPackets.REJECT_PROTOCOL_VIOLATION, failure.reason());
	}

	@Test
	void refusesAResultBeforeAManifest() throws Exception {
		Fixture fixture = fixture();

		SyncFailure failure = assertThrows(SyncFailure.class, () -> fixture.admission()
			.onResult(SyncAdmissionResult.accept(fixture.manifest().sessionId(),
				fixture.manifest().revisionId())));
		assertEquals(SyncPackets.REJECT_PROTOCOL_VIOLATION, failure.reason());
	}

	@Test
	void recordsAcceptance() throws Exception {
		Fixture fixture = fixture();
		fixture.admission().begin(fixture.manifest());
		while (fixture.admission().nextPart() != null) {
			// send the whole revision before the client can admit it
		}

		fixture.admission().onResult(SyncAdmissionResult.accept(fixture.manifest().sessionId(),
			fixture.manifest().revisionId()));

		assertEquals(SyncAdmission.Phase.ADMITTED, fixture.admission().phase());
	}

	@Test
	void rejectsAcceptanceBeforeTheRevisionIsSent() throws Exception {
		Fixture fixture = fixture();
		fixture.admission().begin(fixture.manifest());

		SyncFailure failure = assertThrows(SyncFailure.class, () -> fixture.admission()
			.onResult(SyncAdmissionResult.accept(fixture.manifest().sessionId(),
				fixture.manifest().revisionId())));
		assertEquals(SyncPackets.REJECT_PROTOCOL_VIOLATION, failure.reason());
	}

	@Test
	void recordsRejection() throws Exception {
		Fixture fixture = fixture();
		fixture.admission().begin(fixture.manifest());

		fixture.admission().onResult(SyncAdmissionResult.reject(fixture.manifest().sessionId(),
			fixture.manifest().revisionId(), SyncPackets.REJECT_HASH_MISMATCH));

		assertEquals(SyncAdmission.Phase.ABORTED, fixture.admission().phase());
	}

	@Test
	void abortStopsSending() throws Exception {
		Fixture fixture = fixture();
		fixture.admission().begin(fixture.manifest());

		fixture.admission().abort();

		assertEquals(SyncAdmission.Phase.ABORTED, fixture.admission().phase());
		assertNull(fixture.admission().nextPart());
	}

	@Test
	void rejectsShortSourceRead() throws Exception {
		Fixture fixture = fixture();
		SyncAdmission admission = new SyncAdmission(fixture.manifest().sessionId(),
			(manifest, index, offset, length) -> new byte[length - 1], new TokenBucket(0, () -> clock[0]));
		admission.begin(fixture.manifest());

		SyncFailure failure = assertThrows(SyncFailure.class, admission::nextPart);
		assertEquals(SyncPackets.REJECT_REVISION_CHANGED, failure.reason());
	}

	@Test
	void rejectsMissingConstructorArguments() throws Exception {
		Fixture fixture = fixture();
		SyncAdmission.PartSource source = (manifest, index, offset, length) -> new byte[length];

		assertThrows(IllegalArgumentException.class,
			() -> new SyncAdmission(null, source, new TokenBucket(0, () -> clock[0])));
		assertThrows(IllegalArgumentException.class,
			() -> new SyncAdmission(fixture.manifest().sessionId(), null, new TokenBucket(0, () -> clock[0])));
		assertThrows(IllegalArgumentException.class,
			() -> new SyncAdmission(fixture.manifest().sessionId(), source, null));
	}

	private record Fixture(SyncAdmission admission, SyncManifest manifest, ExecutionSource source) {
	}

	private Fixture fixture() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp.resolve("server"));
		Fixtures.write(roots.root(1).base(), "a.jar", "aaa");
		SyncManifest manifest = Fixtures.manifest(new ManifestBuilder().build(roots), UUID.randomUUID());
		ExecutionSource source = new ExecutionSource(roots);
		return new Fixture(new SyncAdmission(manifest.sessionId(), source,
			new TokenBucket(0, () -> clock[0])), manifest, source);
	}
}
