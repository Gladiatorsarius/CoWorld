package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.protocol.ProtocolVersion;
import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AdapterManifestTest {
	private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");
	private static final ChunkPos WEST = new ChunkPos(-1, 2);
	private static final ChunkPos EAST = new ChunkPos(0, 2);
	private static final TransferUnit BORDER = new TransferUnit(OVERWORLD, Set.of(WEST, EAST));

	private static AdapterManifest load(String entries) throws AdapterManifestException {
		return AdapterManifestLoader.load(new StringReader("""
			{"schema_id":"coworld-v1","schema_version":3,"entries":%s}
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
			"{\"schema_id\":\"coworld-v1\",\"schema_version\":4,\"entries\":[]}"));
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
	void decodesBytesForTheExpectedChunk() {
		var source = snapshotEnvelope();
		var writer = new CanonicalWriter().rootCompound();
		CanonicalNbt.putAll(source, writer);
		assertEquals(source, SnapshotAdapter.decodeRoot(writer.end().toByteArray(),
			new CanonicalReader.Limits(8192, 32, 128), OVERWORLD, WEST));
	}

	@Test
	void refusesToReturnDecodedRootForWrongChunk() {
		var writer = new CanonicalWriter().rootCompound();
		CanonicalNbt.putAll(snapshotEnvelope(), writer);
		byte[] encoded = writer.end().toByteArray();
		assertThrows(IllegalArgumentException.class, () -> SnapshotAdapter.decodeRoot(encoded,
			new CanonicalReader.Limits(8192, 32, 128), OVERWORLD, EAST));
	}

	@Test
	void refusesToReturnDecodedRootForWrongDimension() {
		var writer = new CanonicalWriter().rootCompound();
		CanonicalNbt.putAll(snapshotEnvelope(), writer);
		byte[] encoded = writer.end().toByteArray();
		assertThrows(IllegalArgumentException.class, () -> SnapshotAdapter.decodeRoot(encoded,
			new CanonicalReader.Limits(8192, 32, 128), Identifier.withDefaultNamespace("the_nether"), WEST));
	}

	@Test
	void rejectsSnapshotForDifferentChunk() {
		assertThrows(IllegalArgumentException.class, () ->
			SnapshotAdapter.validateRootEnvelope(snapshotEnvelope(), Identifier.withDefaultNamespace("overworld"),
				new ChunkPos(0, 2)));
	}

	@Test
	void rejectsSnapshotWithAnotherHashFormat() {
		CompoundTag root = snapshotEnvelope();
		root.putInt("hash_format", 2);

		assertThrows(IllegalArgumentException.class, () ->
			SnapshotAdapter.validateRootEnvelope(root, Identifier.withDefaultNamespace("overworld"), new ChunkPos(-1, 2)),
			"the previous format's blocks field does not decode as this one");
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
	void acceptsEveryMemberOfTheExpectedBorderUnit() {
		var roots = Map.of(WEST, snapshotEnvelope(), EAST, eastEnvelope());

		assertDoesNotThrow(() -> SnapshotAdapter.validateUnitEnvelopes(roots, BORDER));
	}

	@Test
	void rejectsSourceOnlySnapshotForAnExpectedBorderUnit() {
		var roots = Map.of(WEST, snapshotEnvelope());

		assertThrows(IllegalArgumentException.class, () -> SnapshotAdapter.validateUnitEnvelopes(roots, BORDER));
	}

	@Test
	void rejectsUnrelatedChunkInPlaceOfExpectedNeighbor() {
		ChunkPos outside = new ChunkPos(1, 2);
		CompoundTag outsideRoot = eastEnvelope();
		outsideRoot.putInt("chunk_x", 1);
		var roots = Map.of(WEST, snapshotEnvelope(), outside, outsideRoot);

		assertThrows(IllegalArgumentException.class, () -> SnapshotAdapter.validateUnitEnvelopes(roots, BORDER));
	}

	@Test
	void rejectsUnrelatedChunkAddedToExpectedUnit() {
		ChunkPos outside = new ChunkPos(1, 2);
		CompoundTag outsideRoot = eastEnvelope();
		outsideRoot.putInt("chunk_x", 1);
		var roots = Map.of(WEST, snapshotEnvelope(), EAST, eastEnvelope(), outside, outsideRoot);

		assertThrows(IllegalArgumentException.class, () -> SnapshotAdapter.validateUnitEnvelopes(roots, BORDER));
	}

	@Test
	void rejectsExpectedCoordinateUnderDifferentDimension() {
		CompoundTag east = eastEnvelope();
		east.putString("dimension", "minecraft:the_nether");
		var roots = Map.of(WEST, snapshotEnvelope(), EAST, east);

		assertThrows(IllegalArgumentException.class, () -> SnapshotAdapter.validateUnitEnvelopes(roots, BORDER));
	}

	@Test
	void rejectsTransferUnitWithDifferentSubTickCounters() {
		CompoundTag east = eastEnvelope();
		east.getCompound("extra").orElseThrow().putLong("sub_tick_count", 33);
		var roots = Map.of(WEST, snapshotEnvelope(), EAST, east);

		assertThrows(IllegalArgumentException.class, () -> SnapshotAdapter.validateUnitEnvelopes(roots, BORDER));
	}

	@Test
	void stagesAnExactUnitWithEachChunksOwnBoundary() {
		var west = new SnapshotEnvelopeBatch.Envelope(WEST, 10, 4, 1, snapshotEnvelope());
		var east = new SnapshotEnvelopeBatch.Envelope(EAST, 12, 8, 3, eastEnvelope());

		var batch = SnapshotEnvelopeBatch.stage(BORDER, List.of(east, west));

		assertEquals(BORDER, batch.unit());
		assertEquals(west, batch.copyRecord(WEST).orElseThrow());
		assertEquals(east, batch.copyRecord(EAST).orElseThrow());
		assertTrue(batch.copyRecord(new ChunkPos(1, 2)).isEmpty());
	}

	@Test
	void rejectsDuplicateRawCoordinatesEvenWhenTheInventoryCountMatches() {
		var west = snapshotRecord(WEST, snapshotEnvelope());
		var repeatedWest = new SnapshotEnvelopeBatch.Envelope(WEST, 15, 2, 0, snapshotEnvelope());

		assertThrows(IllegalArgumentException.class,
			() -> SnapshotEnvelopeBatch.stage(BORDER, List.of(west, repeatedWest)));
	}

	@Test
	void rejectsMissingOrOutsideRawMembers() {
		var west = snapshotRecord(WEST, snapshotEnvelope());
		var outsider = snapshotRecord(new ChunkPos(1, 2), eastEnvelope());
		var east = snapshotRecord(EAST, eastEnvelope());

		assertThrows(IllegalArgumentException.class, () -> SnapshotEnvelopeBatch.stage(BORDER, List.of(west)));
		assertThrows(IllegalArgumentException.class, () -> SnapshotEnvelopeBatch.stage(BORDER, List.of(west, outsider)));
		assertThrows(IllegalArgumentException.class, () -> SnapshotEnvelopeBatch.stage(BORDER, List.of(west, east, outsider)));
	}

	@Test
	void rejectsRootFromAnotherDimensionEvenWithAnExpectedCoordinate() {
		var bad = eastEnvelope();
		bad.putString("dimension", "minecraft:the_nether");

		assertThrows(IllegalArgumentException.class, () -> SnapshotEnvelopeBatch.stage(BORDER,
			List.of(snapshotRecord(WEST, snapshotEnvelope()), snapshotRecord(EAST, bad))));
	}

	@Test
	void rejectsInconsistentCountersInOtherwiseWellFormedStagedRoots() {
		var newer = eastEnvelope();
		newer.getCompound("extra").orElseThrow().putLong("sub_tick_count", 33);

		assertThrows(IllegalArgumentException.class, () -> SnapshotEnvelopeBatch.stage(BORDER,
			List.of(snapshotRecord(WEST, snapshotEnvelope()), snapshotRecord(EAST, newer))));
	}

	@Test
	void stagedRootsDoNotShareNestedStateWithTheInputOrReturnedCopies() {
		var west = snapshotEnvelope();
		var expected = west.copy();
		var batch = SnapshotEnvelopeBatch.stage(BORDER,
			List.of(snapshotRecord(WEST, west), snapshotRecord(EAST, eastEnvelope())));

		west.putInt("chunk_x", 0);
		west.getCompound("extra").orElseThrow().putLong("sub_tick_count", 33);
		var copy = batch.copyRecord(WEST).orElseThrow().root();
		assertEquals(expected, copy);
		copy.getCompound("extra").orElseThrow().putLong("sub_tick_count", 34);

		assertEquals(expected, batch.copyRecord(WEST).orElseThrow().root());
	}

	@Test
	void rejectsNegativeBoundaryNumbers() {
		var root = snapshotEnvelope();

		assertThrows(IllegalArgumentException.class, () -> new SnapshotEnvelopeBatch.Envelope(WEST, -1, 0, 0, root));
		assertThrows(IllegalArgumentException.class, () -> new SnapshotEnvelopeBatch.Envelope(WEST, 0, -1, 0, root));
		assertThrows(IllegalArgumentException.class, () -> new SnapshotEnvelopeBatch.Envelope(WEST, 0, 0, -1, root));
	}

	private static SnapshotEnvelopeBatch.Envelope snapshotRecord(ChunkPos pos, CompoundTag root) {
		return new SnapshotEnvelopeBatch.Envelope(pos, 10, 0, 0, root);
	}

	private static CompoundTag eastEnvelope() {
		CompoundTag east = snapshotEnvelope();
		east.putInt("chunk_x", EAST.x());
		return east;
	}

	private static CompoundTag snapshotEnvelope() {
		CompoundTag root = new CompoundTag();
		root.putInt("hash_format", 3);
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


	/** An entry that does not say how it fails is fail-closed; one that says false is not. */
	@Test
	void defaultsAnEntryToFailClosedUnlessItSaysOtherwise() throws AdapterManifestException {
		var silent = load("[{\"kind\":\"root\",\"target\":\"blocks\",\"fields\":[]}]");
		var open = load("[{\"kind\":\"root\",\"target\":\"blocks\",\"fields\":[],"
			+ "\"fail_closed\":false}]");

		var closed = load("[{\"kind\":\"root\",\"target\":\"blocks\",\"fields\":[],"
			+ "\"fail_closed\":true}]");

		assertTrue(silent.entries().getFirst().failClosed());
		assertTrue(closed.entries().getFirst().failClosed());
		assertFalse(open.entries().getFirst().failClosed());
	}

	/** A manifest that is malformed without an underlying exception says so, instead of failing inside itself. */
	@Test
	void reportsAMalformedManifestWithNoCauseAsItsOwnReason() {
		assertEquals("malformed manifest", entriesFailure("[{\"kind\":\"root\",\"target\":\"blocks\"}]"));
	}
}
