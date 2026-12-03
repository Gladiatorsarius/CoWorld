package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.log.CoWorldLog;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

public final class SnapshotAdapter {
	public static final String MANIFEST_RESOURCE = "/coworld/adapter-manifest.json";
	private static final int[] ACCESSOR_SITES = {RngCapture.SITES, ExtraCapture.SITE,
		BlockEventCapture.SITE, ScheduledTickCapture.SITE, BlockEntityCapture.SITE, EntityCapture.SITE,
		GoalCoverage.SITE, EntityCapture.NAVIGATION_SITE};
	private static SnapshotAdapter instance;
	private static boolean attempted;

	private final AdapterManifest manifest;

	private SnapshotAdapter(AdapterManifest manifest) {
		this.manifest = manifest;
	}

	public static synchronized Optional<SnapshotAdapter> load() {
		if (!attempted) {
			attempted = true;
			instance = loadManifest();
		}
		return Optional.ofNullable(instance);
	}

	public String schemaId() {
		return manifest.schemaId();
	}

	public int schemaVersion() {
		return manifest.schemaVersion();
	}

	public AdapterManifest manifest() {
		return manifest;
	}

	private static SnapshotAdapter loadManifest() {
		try {
			AdapterManifest manifest = requireCompleteRoots(
				AdapterManifestLoader.loadResource(MANIFEST_RESOURCE));
			GoalCoverage.verify(manifest);
			RngCapture.verify();
			ExtraCapture.verify();
			BlockEventCapture.verify();
			ScheduledTickCapture.verify();
			BlockEntityCapture.verify();
			EntityCapture.verify();
			CoWorldLog.debug("[adapter] manifest loaded schema={}:{} entries={}",
				manifest.schemaId(), manifest.schemaVersion(), manifest.entries().size());
			CoWorldLog.debug("[adapter] accessors active sites={}", ACCESSOR_SITES.length);
			return new SnapshotAdapter(manifest);
		} catch (AdapterManifestException exception) {
			CoWorldLog.info("[adapter] manifest invalid reason={}", exception.reason());
			return null;
		} catch (AdapterAccessor.Mismatch mismatch) {
			CoWorldLog.info("[adapter] accessor mismatch site={} target={} member={}",
				mismatch.site(), mismatch.target(), mismatch.member());
			return null;
		}
	}

	static AdapterManifest requireCompleteRoots(AdapterManifest manifest) throws AdapterManifestException {
		Set<String> roots = new HashSet<>();
		for (AdapterManifest.Entry entry : manifest.entries()) {
			if ("root".equals(entry.kind())) roots.add(entry.target());
		}
		if (!roots.equals(AdapterManifest.ROOTS)) throw new AdapterManifestException("root set");
		return manifest;
	}
}
