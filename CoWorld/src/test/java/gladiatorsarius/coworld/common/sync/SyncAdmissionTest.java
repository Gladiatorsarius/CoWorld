package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.util.ArrayList;
import java.util.List;
import java.nio.file.Path;
import java.util.UUID;

import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncAdmissionResult;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncFilePart;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SyncAdmissionTest {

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
		SyncAdmission foreign = new SyncAdmission(UUID.randomUUID(), fixture.source());

		SyncFailure failure = assertThrows(SyncFailure.class, () -> foreign.begin(fixture.manifest()));
		assertEquals(SyncPackets.REJECT_PROTOCOL_VIOLATION, failure.reason());
	}

	@Test
	void sendsTheArtifactAndDependenciesBeforeModsAndConfig() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp.resolve("ordered"));
		Fixtures.write(roots.root(ExecutionRoot.MODS).base(), "a.jar", "mod");
		Fixtures.write(roots.root(ExecutionRoot.CONFIG).base(), "a.txt", "config");
		Fixtures.write(roots.root(ExecutionRoot.VERSIONS).base(), "version.json", "version");
		Fixtures.write(roots.root(ExecutionRoot.LIBRARIES).base(), "one.jar", "library");
		SyncManifest manifest = Fixtures.manifest(new ManifestBuilder().build(roots), Fixtures.SERVER);
		SyncAdmission admission = new SyncAdmission(manifest.sessionId(), new ExecutionSource(roots));
		admission.begin(manifest);

		assertEquals(4, admission.nextPart().entryIndex());
		assertEquals(2, admission.nextPart().entryIndex());
		assertEquals(3, admission.nextPart().entryIndex());
		assertEquals(0, admission.nextPart().entryIndex());
		assertEquals(1, admission.nextPart().entryIndex());
		assertTrue(admission.sendingComplete());
		assertNull(admission.nextPart());
	}

	@Test
	void completesAsSoonAsTheLastPartIsSent() throws Exception {
		Fixture fixture = fixture();
		fixture.admission().begin(fixture.manifest());

		fixture.admission().nextPart();
		SyncFilePart last = fixture.admission().nextPart();

		assertEquals(0, last.entryIndex());
		assertTrue(fixture.admission().sendingComplete());
		fixture.admission().onResult(SyncAdmissionResult.accept(fixture.manifest().sessionId(),
			fixture.manifest().revisionId()));
		assertEquals(SyncAdmission.Phase.ADMITTED, fixture.admission().phase());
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
	void theSourceStaysOpenWhilePartsRemain() throws Exception {
		Fixture fixture = fixture();
		var closed = new boolean[1];
		var admission = new SyncAdmission(fixture.manifest().sessionId(), new SyncAdmission.PartSource() {
			@Override
			public void close() {
				closed[0] = true;
			}

			@Override
			public byte[] read(SyncManifest manifest, int index, long offset, int length)
					throws java.io.IOException, SyncFailure {
				return fixture.source().read(manifest, index, offset, length);
			}
		});
		admission.begin(fixture.manifest());

		admission.nextPart();

		assertFalse(closed[0], "a revision with parts still to send keeps its source open");
	}

	@Test
	void aZeroLengthEntryIsSkippedOverWhenTheRevisionAdvances() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp.resolve("empty-entry"));
		Fixtures.write(roots.root(1).base(), "a.jar", "aaa");
		Fixtures.write(roots.root(1).base(), "empty.txt", "");
		SyncManifest manifest = Fixtures.manifest(new ManifestBuilder().build(roots), UUID.randomUUID());
		SyncAdmission admission = new SyncAdmission(manifest.sessionId(), new ExecutionSource(roots));
		admission.begin(manifest);

		var indices = new ArrayList<Integer>();
		SyncFilePart part;
		while ((part = admission.nextPart()) != null) {
			indices.add(part.entryIndex());
		}

		assertEquals(List.of(2, 0), indices, "the zero-length entry is skipped and the send completes");
		assertTrue(admission.sendingComplete());
	}

	@Test
	void aOneBytePartBudgetIsAllowed() throws Exception {
		Fixture fixture = fixture();
		var admission = new SyncAdmission(fixture.manifest().sessionId(), fixture.source(), 1);
		admission.begin(fixture.manifest());

		SyncFilePart part = admission.nextPart();

		assertEquals(1, part.length(), "a budget of one byte is valid and every part fits it");
	}

	@Test
	void theSourceIsClosedWhenTheLastPartIsSent() throws Exception {
		Fixture fixture = fixture();
		var closed = new boolean[1];
		var admission = new SyncAdmission(fixture.manifest().sessionId(), new SyncAdmission.PartSource() {
			@Override
			public void close() {
				closed[0] = true;
			}

			@Override
			public byte[] read(SyncManifest manifest, int index, long offset, int length)
					throws java.io.IOException, SyncFailure {
				return fixture.source().read(manifest, index, offset, length);
			}
		});
		admission.begin(fixture.manifest());

		while (admission.nextPart() != null) {
			// send the whole revision
		}

		assertTrue(closed[0], "a completed send releases what its source holds");
	}

	@Test
	void reportsTheSessionAndTheManifestItAdmitted() throws Exception {
		Fixture fixture = fixture();
		var admission = fixture.admission();

		assertEquals(fixture.manifest().sessionId(), admission.sessionId());
		assertNull(admission.manifest(), "no manifest is held before begin");
		admission.begin(fixture.manifest());
		assertEquals(fixture.manifest(), admission.manifest());
	}

	@Test
	void abortClosesTheSource() throws Exception {
		Fixture fixture = fixture();
		var closed = new boolean[1];
		var admission = new SyncAdmission(fixture.manifest().sessionId(), new SyncAdmission.PartSource() {
			@Override
			public void close() {
				closed[0] = true;
			}

			@Override
			public byte[] read(SyncManifest manifest, int index, long offset, int length) throws java.io.IOException, SyncFailure {
				return fixture.source().read(manifest, index, offset, length);
			}
		});
		admission.begin(fixture.manifest());

		admission.abort();

		assertTrue(closed[0], "a stopped admission releases what its source holds");
	}

	@Test
	void rejectsShortSourceRead() throws Exception {
		Fixture fixture = fixture();
		SyncAdmission admission = new SyncAdmission(fixture.manifest().sessionId(),
			(manifest, index, offset, length) -> new byte[length - 1]);
		admission.begin(fixture.manifest());

		SyncFailure failure = assertThrows(SyncFailure.class, admission::nextPart);
		assertEquals(SyncPackets.REJECT_REVISION_CHANGED, failure.reason());
	}

	@Test
	void neverProducesAPartBiggerThanItsBudget() throws Exception {
		Fixture fixture = fixture();
		SyncAdmission admission = new SyncAdmission(fixture.manifest().sessionId(),
			fixture.source(), 2);
		admission.begin(fixture.manifest());

		SyncFilePart part;
		while ((part = admission.nextPart()) != null) {
			assertTrue(part.length() <= 2);
		}
	}

	@Test
	void rejectsMissingConstructorArguments() throws Exception {
		Fixture fixture = fixture();
		SyncAdmission.PartSource source = (manifest, index, offset, length) -> new byte[length];

		assertThrows(IllegalArgumentException.class,
			() -> new SyncAdmission(null, source));
		assertThrows(IllegalArgumentException.class,
			() -> new SyncAdmission(fixture.manifest().sessionId(), null));
	}

	private record Fixture(SyncAdmission admission, SyncManifest manifest, ExecutionSource source) {
	}

	private Fixture fixture() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp.resolve("server"));
		Fixtures.write(roots.root(1).base(), "a.jar", "aaa");
		SyncManifest manifest = Fixtures.manifest(new ManifestBuilder().build(roots), UUID.randomUUID());
		ExecutionSource source = new ExecutionSource(roots);
		return new Fixture(new SyncAdmission(manifest.sessionId(), source), manifest, source);
	}
}
