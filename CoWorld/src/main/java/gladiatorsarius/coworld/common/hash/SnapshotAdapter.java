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
		CompoundTag root = CanonicalReader.decodeRoot(canonical, limits);
		validateRootEnvelope(root, dimension, chunk);
		return root;
	}

	/** Checks the decoded format-1 envelope before interpreting or installing its sections. */
	public static void validateRootEnvelope(CompoundTag root, Identifier dimension, ChunkPos chunk) {
		if (root.size() != AdapterManifest.ROOTS.size() + 4
			|| !IntTag.valueOf(2).equals(root.get("hash_format"))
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
		ExtraCapture.validateMetadataEnvelope(extra);
		RngCapture.PartitionState.read(random);
	}

	/** Checks exact coordinator-supplied scope, every chunk envelope and their shared sub-tick counter. */
	public static void validateUnitEnvelopes(Map<ChunkPos, CompoundTag> roots, TransferUnit expected) {
		if (!roots.keySet().equals(expected.chunks())) throw new IllegalArgumentException("snapshot transfer unit mismatch");
		var extra = new ArrayList<CompoundTag>(roots.size());
		for (var entry : roots.entrySet()) {
			validateRootEnvelope(entry.getValue(), expected.dimension(), entry.getKey());
			extra.add(entry.getValue().getCompound("extra").orElseThrow());
		}
		ExtraCapture.restoredSubTickCount(0, extra);
	}

	private static SnapshotAdapter loadManifest() {
		try {
			AdapterManifest manifest = requireCompleteRoots(
				AdapterManifestLoader.loadResource(MANIFEST_RESOURCE));
			GoalCoverage.verify(manifest);
			RngCapture.verify();
			ExtraCapture.verify();
			ResidentChunkLightBoundary.verify();
			BlockEventCapture.verify();
			ScheduledTickCapture.verify();
			NativeScheduledTickBoundary.verify();
			NeighborUpdateBoundary.verify();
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
