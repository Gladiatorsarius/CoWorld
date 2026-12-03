package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.protocol.ProtocolVersion;
import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.util.List;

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
}
