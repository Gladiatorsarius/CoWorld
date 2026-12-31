package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.log.CoWorldLog;
import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class SnapshotAdapter {
	public static final String MANIFEST_RESOURCE = "/coworld/adapter-manifest.json";
	private static final List<String> SNAPSHOT_LISTS = List.of(
		"blocks", "block_entities", "entities", "block_ticks", "fluid_ticks");
	private static final int[] ACCESSOR_SITES = {RngCapture.SITES, ExtraCapture.SITE,
		BlockEventCapture.SITE, ScheduledTickCapture.SITE, NativeScheduledTickBoundary.SITE,
		NeighborUpdateBoundary.SITE,
		BlockEntityCapture.SITE, EntityCapture.SITE,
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

	/** Decodes and checks a single envelope against the independently expected chunk. */
	public static CompoundTag decodeRoot(byte[] canonical, CanonicalReader.Limits limits,
			Identifier dimension, ChunkPos chunk) {
		return decodeRoot(canonical, limits, dimension, chunk, true);
	}

	/**
	 * The same decode for a capture taken without the published light, whose envelope carries no light rows. Every
	 * other check is the one {@link #decodeRoot} makes: only the light section is excused, because the caller's capture
	 * could not read it and its proof does not rest on it.
	 */
	public static CompoundTag decodeRootWithoutPublishedLight(byte[] canonical, CanonicalReader.Limits limits,
			Identifier dimension, ChunkPos chunk) {
		return decodeRoot(canonical, limits, dimension, chunk, false);
	}

	private static CompoundTag decodeRoot(byte[] canonical, CanonicalReader.Limits limits, Identifier dimension,
			ChunkPos chunk, boolean publishedLight) {
		CompoundTag root = CanonicalReader.decodeRoot(canonical, limits);
		validateRootEnvelope(root, dimension, chunk, publishedLight);
		return root;
	}

	/** Checks the decoded format-1 envelope before interpreting or installing its sections. */
	public static void validateRootEnvelope(CompoundTag root, Identifier dimension, ChunkPos chunk) {
		validateRootEnvelope(root, dimension, chunk, true);
	}

	/** The same check for a capture taken without the published light, which carries no light section. */
	public static void validateRootEnvelopeWithoutPublishedLight(CompoundTag root, Identifier dimension, ChunkPos chunk) {
		validateRootEnvelope(root, dimension, chunk, false);
	}

	private static void validateRootEnvelope(CompoundTag root, Identifier dimension, ChunkPos chunk,
			boolean publishedLight) {
		if (root.size() != AdapterManifest.ROOTS.size() + 4
			|| !IntTag.valueOf(ChunkSnapshotCapture.HASH_FORMAT).equals(root.get("hash_format"))
			|| !StringTag.valueOf(dimension.toString()).equals(root.get("dimension"))
			|| !IntTag.valueOf(chunk.x()).equals(root.get("chunk_x"))
			|| !IntTag.valueOf(chunk.z()).equals(root.get("chunk_z"))) {
			throw new IllegalArgumentException("snapshot envelope mismatch");
		}
		for (String key : SNAPSHOT_LISTS) {
			if (!(root.get(key) instanceof ListTag)) throw new IllegalArgumentException("invalid snapshot list " + key);
		}
		if (!(root.get("extra") instanceof CompoundTag extra)
			|| !(root.get("redstone") instanceof CompoundTag redstone) || !redstone.isEmpty()
			|| !(root.get("mod_data") instanceof CompoundTag modData) || !modData.isEmpty()
			|| !(root.get("random") instanceof CompoundTag random)) {
			throw new IllegalArgumentException("invalid snapshot compounds");
		}
		if (publishedLight) {
			ExtraCapture.validateMetadataEnvelope(extra);
		} else {
			ExtraCapture.validateMetadataEnvelopeWithoutPublishedLight(extra);
		}
		RngCapture.PartitionState.read(random);
	}

	/** Checks exact coordinator-supplied scope, every chunk envelope and their shared sub-tick counter. */
	public static void validateUnitEnvelopes(Map<ChunkPos, CompoundTag> roots, TransferUnit expected) {
		validateUnitEnvelopes(roots, expected, true);
	}

	/**
	 * The same check for a unit of captures taken without the published light: the light rows are the only section
	 * excused, and the shared sub-tick counter and the scope are checked as before.
	 */
	public static void validateUnitEnvelopesWithoutPublishedLight(Map<ChunkPos, CompoundTag> roots, TransferUnit expected) {
		validateUnitEnvelopes(roots, expected, false);
	}

	private static void validateUnitEnvelopes(Map<ChunkPos, CompoundTag> roots, TransferUnit expected,
			boolean publishedLight) {
		if (!roots.keySet().equals(expected.chunks())) throw new IllegalArgumentException("snapshot transfer unit mismatch");
		var extra = new ArrayList<CompoundTag>(roots.size());
		for (var entry : roots.entrySet()) {
			validateRootEnvelope(entry.getValue(), expected.dimension(), entry.getKey(), publishedLight);
			extra.add(entry.getValue().getCompound("extra").orElseThrow());
		}
		ExtraCapture.restoredSubTickCount(0, extra);
	}

	private static SnapshotAdapter loadManifest() {
		try {
			AdapterManifest manifest = requireCompleteRoots(
				AdapterManifestLoader.loadResource(MANIFEST_RESOURCE));
			GoalCoverage.verifyCoverage(manifest);
			RngCapture.verifySites();
			ExtraCapture.verifySites();
			ResidentChunkLightBoundary.verifySites();
			BlockEventCapture.verifySites();
			ScheduledTickCapture.verifySites();
			NativeScheduledTickBoundary.verifySites();
			NeighborUpdateBoundary.verifySites();
			BlockEntityCapture.verifySites();
			EntityCapture.verifySites();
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
