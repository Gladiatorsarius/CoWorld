package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.protocol.ProtocolVersion;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AdapterManifestTest {
	private static AdapterManifest load(String entries) throws AdapterManifestException {
		return AdapterManifestLoader.load(new StringReader("""
			{"schema_id":"coworld-v1","schema_version":1,"entries":%s}
			""".formatted(entries)));
	}

	private static String documentFailure(String json) {
		return assertThrows(AdapterManifestException.class,
			() -> AdapterManifestLoader.load(new StringReader(json))).reason();
	}

	private static String entriesFailure(String entries) {
		return assertThrows(AdapterManifestException.class, () -> load(entries)).reason();
	}

	@Test
	void loadsShippedManifestWithNineRootTargets() throws AdapterManifestException {
		AdapterManifest manifest = AdapterManifestLoader.loadResource(SnapshotAdapter.MANIFEST_RESOURCE);
		assertEquals(9, manifest.entries().stream()
			.filter(entry -> entry.kind().equals("root"))
			.count());
	}

	@Test
	void loadsShippedManifestWithPistonOverlay() throws AdapterManifestException {
		AdapterManifest manifest = AdapterManifestLoader.loadResource(SnapshotAdapter.MANIFEST_RESOURCE);

		AdapterManifest.Entry entry = manifest.entries().stream()
			.filter(candidate -> candidate.target().equals("net.minecraft.world.level.block.piston.PistonMovingBlockEntity"))
			.findFirst()
			.orElseThrow();
		assertEquals("block_entity", entry.kind());
		assertEquals(List.of("progress", "progress_o", "last_ticked", "death_ticks"),
			entry.fields().stream().map(AdapterManifest.Field::name).toList());
	}

	@Test
	void identityMatchesProtocolV1() {
		SnapshotAdapter adapter = SnapshotAdapter.load().orElseThrow();
		assertEquals(ProtocolVersion.V1_SCHEMA_ID, adapter.schemaId());
		assertEquals(ProtocolVersion.V1_SCHEMA_VERSION, adapter.schemaVersion());
	}

	@Test
	void acceptsDefaultValueForOmittedField() throws AdapterManifestException {
		AdapterManifest manifest = load("""
			[{"kind":"root","target":"blocks","fields":[
			  {"name":"x","type":"Int","order":0,"absent":"default","required":false,
			   "default":{"type":"Int","value":0}}
			]}]
			""");
		assertEquals("Int", manifest.entries().getFirst().fields().getFirst().defaultValue().type());
	}

	@Test
	void rejectsMalformedJson() {
		assertEquals("malformed manifest", documentFailure("{"));
	}

	@Test
	void rejectsWrongSchemaId() {
		assertEquals("schema id", documentFailure(
			"{\"schema_id\":\"coworld-v2\",\"schema_version\":1,\"entries\":[]}"));
	}

	@Test
	void rejectsWrongSchemaVersion() {
		assertEquals("schema version", documentFailure(
			"{\"schema_id\":\"coworld-v1\",\"schema_version\":2,\"entries\":[]}"));
	}

	@Test
	void rejectsUnknownKind() {
		assertEquals("unknown kind", entriesFailure(
			"[{\"kind\":\"mystery\",\"target\":\"blocks\",\"fields\":[]}]"));
	}

	@Test
	void rejectsUnknownType() {
		assertEquals("unknown type", entriesFailure("""
			[{"kind":"root","target":"blocks","fields":[
			  {"name":"x","type":"Nope","order":0,"absent":"fail","required":true}
			]}]
			"""));
	}

	@Test
	void rejectsUnknownAbsent() {
		assertEquals("unknown absent", entriesFailure("""
			[{"kind":"root","target":"blocks","fields":[
			  {"name":"x","type":"Int","order":0,"absent":"maybe","required":true}
			]}]
			"""));
	}

	@Test
	void rejectsDuplicateTarget() {
		assertEquals("duplicate target", entriesFailure("""
			[{"kind":"root","target":"blocks","fields":[]},
			 {"kind":"root","target":"blocks","fields":[]}]
			"""));
	}

	@Test
	void rejectsDuplicateOrder() {
		assertEquals("duplicate order", entriesFailure("""
			[{"kind":"root","target":"blocks","fields":[
			  {"name":"x","type":"Int","order":0,"absent":"fail","required":true},
			  {"name":"y","type":"Int","order":0,"absent":"fail","required":true}
			]}]
			"""));
	}

	@Test
	void rejectsMissingDefault() {
		assertEquals("missing default", entriesFailure("""
			[{"kind":"root","target":"blocks","fields":[
			  {"name":"x","type":"Int","order":0,"absent":"default","required":false}
			]}]
			"""));
	}

	@Test
	void rejectsIncompleteRootSet() throws AdapterManifestException {
		AdapterManifest partial = load("[{\"kind\":\"root\",\"target\":\"blocks\",\"fields\":[]}]");
		assertEquals("root set", assertThrows(AdapterManifestException.class,
			() -> SnapshotAdapter.requireCompleteRoots(partial)).reason());
	}

	@Test
	void rejectsUnknownClassTarget() {
		assertEquals("unknown class", entriesFailure(
			"[{\"kind\":\"class\",\"target\":\"no.such.AdapterClass\",\"fields\":[]}]"));
	}

	@Test
	void rejectsUnknownBlockEntityTarget() {
		assertEquals("unknown class", entriesFailure(
			"[{\"kind\":\"block_entity\",\"target\":\"no.such.BlockEntity\",\"fields\":[]}]"));
	}

	@Test
	void loadsShippedManifestWithBaseEntityOverlay() throws AdapterManifestException {
		AdapterManifest manifest = AdapterManifestLoader.loadResource(SnapshotAdapter.MANIFEST_RESOURCE);

		AdapterManifest.Entry entry = manifest.entries().stream()
			.filter(candidate -> candidate.target().equals("net.minecraft.world.entity.Entity"))
			.findFirst()
			.orElseThrow();
		assertEquals("entity", entry.kind());
		assertEquals(List.of("random", "tick_count", "x_rot_o", "y_rot_o", "move_dist",
			"horizontal_collision", "vertical_collision", "vertical_collision_below",
			"minor_horizontal_collision", "first_tick", "passengers", "vehicle"),
			entry.fields().stream().map(AdapterManifest.Field::name).toList());
	}

	@Test
	void declaresChunkRandomFields() throws AdapterManifestException {
		assertEquals(List.of("kind:String", "seed:Long", "have_next_next_gaussian:Byte",
			"next_next_gaussian:Double", "position_state:Int"), rootFields("random"));
	}

	@Test
	void declaresExtraChunkFields() throws AdapterManifestException {
		assertEquals(List.of("chunk_status:String", "inhabited_time:Long", "light_correct:Byte",
			"sub_tick_count:Long", "block_events:List", "biomes:List", "light:List", "heightmaps:List"),
			rootFields("extra"));
	}

	private static List<String> rootFields(String target) throws AdapterManifestException {
		return AdapterManifestLoader.loadResource(SnapshotAdapter.MANIFEST_RESOURCE).entries().stream()
			.filter(entry -> entry.kind().equals("root") && entry.target().equals(target))
			.findFirst().orElseThrow().fields().stream()
			.map(field -> field.name() + ":" + field.type()).toList();
	}

	@Test
	void rejectsUnknownEntityTarget() {
		assertEquals("unknown class", entriesFailure(
			"[{\"kind\":\"entity\",\"target\":\"no.such.Entity\",\"fields\":[]}]"));
	}

	@Test
	void rejectsUnsortedEntries() {
		assertEquals("unsorted entries", entriesFailure("""
			[{"kind":"root","target":"blocks","fields":[]},
			 {"kind":"root","target":"block_entities","fields":[]}]
			"""));
	}
	@Test
	void acceptsFormatOneSnapshotEnvelope() {
		SnapshotAdapter.validateRootEnvelope(snapshotEnvelope(), Identifier.withDefaultNamespace("overworld"),
			new ChunkPos(-1, 2));
	}

	@Test
	void rejectsSnapshotForDifferentChunk() {
		assertThrows(IllegalArgumentException.class, () ->
			SnapshotAdapter.validateRootEnvelope(snapshotEnvelope(), Identifier.withDefaultNamespace("overworld"),
				new ChunkPos(0, 2)));
	}

	@Test
	void rejectsSnapshotWithMissingRootList() {
		CompoundTag root = snapshotEnvelope();
		root.remove("fluid_ticks");

		assertThrows(IllegalArgumentException.class, () ->
			SnapshotAdapter.validateRootEnvelope(root, Identifier.withDefaultNamespace("overworld"), new ChunkPos(-1, 2)));
	}

	@Test
	void rejectsUnsupportedSnapshotModData() {
		CompoundTag root = snapshotEnvelope();
		root.getCompound("mod_data").orElseThrow().putInt("example:state", 1);

		assertThrows(IllegalArgumentException.class, () ->
			SnapshotAdapter.validateRootEnvelope(root, Identifier.withDefaultNamespace("overworld"), new ChunkPos(-1, 2)));
	}

	@Test
	void rejectsNonEmptySnapshotRedstone() {
		CompoundTag root = snapshotEnvelope();
		root.getCompound("redstone").orElseThrow().putInt("power", 1);

		assertThrows(IllegalArgumentException.class, () ->
			SnapshotAdapter.validateRootEnvelope(root, Identifier.withDefaultNamespace("overworld"), new ChunkPos(-1, 2)));
	}

	@Test
	void rejectsCoercedSnapshotChunkCoordinate() {
		CompoundTag root = snapshotEnvelope();
		root.putLong("chunk_x", -1L);

		assertThrows(IllegalArgumentException.class, () ->
			SnapshotAdapter.validateRootEnvelope(root, Identifier.withDefaultNamespace("overworld"), new ChunkPos(-1, 2)));
	}

	@Test
	void rejectsSnapshotWithMissingExtraCounter() {
		CompoundTag root = snapshotEnvelope();
		root.getCompound("extra").orElseThrow().remove("sub_tick_count");

		assertThrows(IllegalArgumentException.class, () ->
			SnapshotAdapter.validateRootEnvelope(root, Identifier.withDefaultNamespace("overworld"), new ChunkPos(-1, 2)));
	}

	@Test
	void rejectsSnapshotWithInvalidLightFlag() {
		CompoundTag root = snapshotEnvelope();
		root.getCompound("extra").orElseThrow().putByte("light_correct", (byte) 2);

		assertThrows(IllegalArgumentException.class, () ->
			SnapshotAdapter.validateRootEnvelope(root, Identifier.withDefaultNamespace("overworld"), new ChunkPos(-1, 2)));
	}

	@Test
	void rejectsTransferUnitWithDifferentSubTickCounters() {
		CompoundTag west = snapshotEnvelope();
		CompoundTag east = snapshotEnvelope();
		east.putInt("chunk_x", 0);
		east.getCompound("extra").orElseThrow().putLong("sub_tick_count", 33);
		var roots = Map.of(new ChunkPos(-1, 2), west, new ChunkPos(0, 2), east);

		assertThrows(IllegalArgumentException.class, () ->
			SnapshotAdapter.validateUnitEnvelopes(roots, Identifier.withDefaultNamespace("overworld")));
	}

	private static CompoundTag snapshotEnvelope() {
		CompoundTag root = new CompoundTag();
		root.putInt("hash_format", 1);
		root.putString("dimension", "minecraft:overworld");
		root.putInt("chunk_x", -1);
		root.putInt("chunk_z", 2);
		for (String key : List.of("blocks", "block_entities", "entities", "block_ticks", "fluid_ticks")) {
			root.put(key, new ListTag());
		}
		root.put("redstone", new CompoundTag());
		root.put("mod_data", new CompoundTag());
		CompoundTag extra = new CompoundTag();
		extra.putString("chunk_status", "minecraft:full");
		extra.putLong("inhabited_time", 20);
		extra.putBoolean("light_correct", true);
		extra.putLong("sub_tick_count", 32);
		for (String key : List.of("block_events", "biomes", "light", "heightmaps")) {
			extra.put(key, new ListTag());
		}
		root.put("extra", extra);
		CompoundTag random = new CompoundTag();
		new RngCapture.PartitionState(new RngCapture.State("legacy", 1, false, 0), 0).writeTo(random);
		root.put("random", random);
		return root;
	}

}
