package gladiatorsarius.coworld.common.hash;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The root set a manifest has to name before the adapter will bind anything. */
class SnapshotAdapterTest {
	@Test
	void aManifestThatNamesEveryRootIsAccepted() throws Exception {
		AdapterManifest manifest = manifest(AdapterManifest.ROOTS);

		assertSame(manifest, SnapshotAdapter.requireCompleteRoots(manifest));
	}

	@Test
	void aManifestThatMissesARootIsRefused() {
		var roots = new ArrayList<>(AdapterManifest.ROOTS);
		roots.remove("redstone");
		AdapterManifest manifest = manifest(roots);

		assertThrows(AdapterManifestException.class, () -> SnapshotAdapter.requireCompleteRoots(manifest));
	}

	@Test
	void aManifestThatNamesARootTheAdapterDoesNotKnowIsRefused() {
		var roots = new ArrayList<>(AdapterManifest.ROOTS);
		roots.add("no_such_root");
		AdapterManifest manifest = manifest(roots);

		assertThrows(AdapterManifestException.class, () -> SnapshotAdapter.requireCompleteRoots(manifest));
	}

	@Test
	void aManifestThatNamesNoRootsAtAllIsRefused() {
		AdapterManifest manifest = manifest(List.of());

		assertThrows(AdapterManifestException.class, () -> SnapshotAdapter.requireCompleteRoots(manifest));
		assertEquals(0, manifest.entries().size());
	}

	@Test
	void theAdapterExposesTheManifestItWasBuiltFrom() {
		var loaded = SnapshotAdapter.load();

		assertTrue(loaded.isPresent(), "the shipped manifest has to load in a plain JVM");
		var adapter = loaded.get();
		assertNotNull(adapter.manifest(), "the adapter has to answer with the manifest it bound");
		assertEquals(adapter.manifest().schemaId(), adapter.schemaId());
		assertEquals(adapter.manifest().schemaVersion(), adapter.schemaVersion());
		assertSame(adapter, SnapshotAdapter.load().orElseThrow(), "a second load has to answer the same adapter");
	}

	private static AdapterManifest manifest(Iterable<String> roots) {
		var entries = new ArrayList<AdapterManifest.Entry>();
		for (String root : roots) entries.add(new AdapterManifest.Entry("root", root, List.of(), true));
		return new AdapterManifest("coworld-adapter", 1, entries);
	}
}
