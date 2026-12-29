package gladiatorsarius.coworld.common.hash;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResidentChunkGeneralInstallTest {
	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(1 << 20, 32, 10_000);

	/** A canonical root carrying just the level state the verification substitutes. */
	private static byte[] root(long subTickCount) {
		var writer = new CanonicalWriter().rootCompound();
		writer.beginCompound("extra")
			.putLong("sub_tick_count", subTickCount)
			.end();
		return writer.end().toByteArray();
	}

	private static long subTickCount(byte[] canonical) {
		return CanonicalReader.decodeRoot(canonical, LIMITS).getCompound("extra").orElseThrow()
			.getLongOr("sub_tick_count", Long.MIN_VALUE);
	}

	/** A canonical root whose light list carries one row per section given, all sky light of one value. */
	private static byte[] lightRoot(long subTickCount, boolean lightCorrect, int value, int... sections) {
		var writer = new CanonicalWriter().rootCompound();
		writer.beginCompound("extra")
			.putLong("sub_tick_count", subTickCount)
			.putByte("light_correct", (byte) (lightCorrect ? 1 : 0))
			.beginList("light");
		var data = new byte[2048];
		java.util.Arrays.fill(data, (byte) value);
		for (int section : sections) {
			writer.addCompound()
				.putInt("y", section << 4)
				.putString("layer", "sky")
				.putByteArray("data", data)
				.end();
		}
		writer.end().end();
		// A capture always carries the entity rows, and the install's comparison takes them from the capture.
		writer.beginList("entities").end();
		return writer.end().toByteArray();
	}

	@Test
	void aLayerTheSnapshotNeverHadIsNotADifferenceAtTheVerdictTail() {
		// The verdict requires the snapshot's own rows and nothing else: a layer the destination publishes for a
		// section the snapshot has no row for is the destination's own light, and the verdict deliberately does not
		// require its absence. Comparing the whole light list - which is what the gametest did at the verdict tail -
		// refuses a correct install for a row the snapshot never carried.
		var snapshot = lightRoot(4L, true, 0, 0);
		var recaptured = lightRoot(4L, true, 0, 0, 1);

		assertEquals(List.of(), ResidentChunkGeneralInstall.differingVerdictFields(recaptured, snapshot, LIMITS));
	}

	@Test
	void aSnapshotRowThatIsMissingOrDifferentIsADifferenceAtTheVerdictTail() {
		var snapshot = lightRoot(4L, true, 0, 0);
		var otherData = lightRoot(4L, true, 7, 0);
		var missingRow = lightRoot(4L, true, 0);

		assertEquals(List.of("extra.light[0/sky]"),
			ResidentChunkGeneralInstall.differingVerdictFields(otherData, snapshot, LIMITS));
		assertEquals(List.of("extra.light[0/sky]"),
			ResidentChunkGeneralInstall.differingVerdictFields(missingRow, snapshot, LIMITS));
		assertEquals(List.of(), ResidentChunkGeneralInstall.differingVerdictFields(snapshot, snapshot, LIMITS));
	}

	@Test
	void aRowKeyTheVerdictDoesNotCompareIsNotADifferenceAtTheVerdictTail() {
		// The verdict compares the bytes the engine published for a layer, not the row's bookkeeping: a capture whose row
		// carries another key with the snapshot's own data is the same light. A capture writes exactly y, layer and data,
		// so this pins the rule rather than a shape a capture produces.
		var snapshot = lightRoot(4L, true, 0, 0);
		var writer = new CanonicalWriter().rootCompound();
		writer.beginCompound("extra")
			.putLong("sub_tick_count", 4L)
			.putByte("light_correct", (byte) 1)
			.beginList("light");
		writer.addCompound()
			.putInt("y", 0)
			.putString("layer", "sky")
			.putByteArray("data", new byte[2048])
			.putInt("bookkeeping", 7)
			.end();
		writer.end().end();
		writer.beginList("entities").end();
		var recaptured = writer.end().toByteArray();

		assertEquals(List.of(), ResidentChunkGeneralInstall.differingVerdictFields(recaptured, snapshot, LIMITS));
	}

	@Test
	void aRepeatedLightRowIsADifferenceAtTheVerdictTail() {
		// Rows are compared by the section and layer they name, so a capture that carries one twice has no single row to
		// compare: the repeat is named rather than one row overwriting the other.
		var snapshot = lightRoot(4L, true, 0, 0);
		var repeated = lightRoot(4L, true, 0, 0, 0);

		assertEquals(List.of("extra.light[0/sky]"),
			ResidentChunkGeneralInstall.differingVerdictFields(repeated, snapshot, LIMITS));
	}

	@Test
	void aRootWithoutExtraIsADifferenceAtTheVerdictTail() {
		// Both sides have to carry the extra compound before the light and the flag can be compared at all, whichever
		// side is missing it.
		var snapshot = lightRoot(4L, true, 0, 0);
		var writer = new CanonicalWriter().rootCompound();
		writer.beginList("entities").end();
		var withoutExtra = writer.end().toByteArray();

		assertEquals(List.of("extra"),
			ResidentChunkGeneralInstall.differingVerdictFields(withoutExtra, snapshot, LIMITS));
		assertEquals(List.of("extra"),
			ResidentChunkGeneralInstall.differingVerdictFields(snapshot, withoutExtra, LIMITS));
	}

	@Test
	void aLightRowThatIsNotACompoundIsARowTheCaptureDoesNotCarry() {
		// A row of another shape cannot be read as a layer, so the snapshot's row has no counterpart in the capture.
		var snapshot = lightRoot(4L, true, 0, 0);
		var writer = new CanonicalWriter().rootCompound();
		writer.beginCompound("extra")
			.putLong("sub_tick_count", 4L)
			.putByte("light_correct", (byte) 1)
			.beginList("light");
		writer.addInt(7);
		writer.end().end();
		writer.beginList("entities").end();
		var recaptured = writer.end().toByteArray();

		assertEquals(List.of("extra.light[0/sky]"),
			ResidentChunkGeneralInstall.differingVerdictFields(recaptured, snapshot, LIMITS));
	}

	@Test
	void aRowWithoutDataIsADifferenceAtTheVerdictTail() {
		// A row that names a layer but carries no data is not the snapshot's row: there is nothing to compare.
		var snapshot = lightRoot(4L, true, 0, 0);
		var writer = new CanonicalWriter().rootCompound();
		writer.beginCompound("extra")
			.putLong("sub_tick_count", 4L)
			.putByte("light_correct", (byte) 1)
			.beginList("light");
		writer.addCompound()
			.putInt("y", 0)
			.putString("layer", "sky")
			.end();
		writer.end().end();
		writer.beginList("entities").end();
		var recaptured = writer.end().toByteArray();

		assertEquals(List.of("extra.light[0/sky]"),
			ResidentChunkGeneralInstall.differingVerdictFields(recaptured, snapshot, LIMITS));
	}

	@Test
	void aSnapshotWithNoLightRowsIsNotVouchedFor() {
		// An empty expectation would let every capture pass, so a snapshot that carries no light rows is a difference
		// rather than a vacuous yes.
		var empty = lightRoot(4L, true, 0);
		var recaptured = lightRoot(4L, true, 0, 0);

		assertEquals(List.of("extra.light"),
			ResidentChunkGeneralInstall.differingVerdictFields(recaptured, empty, LIMITS));
	}

	@Test
	void theLightCorrectFlagIsTheVerdictTailsOwnAsWell() {
		var snapshot = lightRoot(4L, true, 0, 0);
		var recaptured = lightRoot(4L, false, 0, 0);

		assertEquals(List.of("extra.light_correct"),
			ResidentChunkGeneralInstall.differingVerdictFields(recaptured, snapshot, LIMITS));
	}

	@Test
	void theExpectedBytesCarryTheLevelsSubTickCounter() {
		// The counter is level state: the restore raises it to the larger of the destination's and the snapshot's, so
		// the snapshot's own value is only the expectation when it won.
		byte[] snapshot = root(4L);

		byte[] expected = ResidentChunkGeneralInstall.withSubTickCount(snapshot, 9L, LIMITS);

		assertEquals(9L, subTickCount(expected));
		assertEquals(4L, subTickCount(snapshot), "the snapshot's own bytes are left alone");
	}

	@Test
	void theSnapshotIsItsOwnExpectationWhenTheCounterDidNotMove() {
		byte[] snapshot = root(4L);

		assertSame(snapshot, ResidentChunkGeneralInstall.withSubTickCount(snapshot, 4L, LIMITS));
	}

	@Test
	void theRestOfTheSnapshotSurvivesTheSubstitution() {
		byte[] snapshot = root(4L);

		assertArrayEquals(ResidentChunkGeneralInstall.withSubTickCount(snapshot, 4L, LIMITS), snapshot);
	}

	/**
	 * A canonical root carrying one row in every section the verification compares, plus the three sections it defers.
	 * The markers make one section differ at a time.
	 */
	private static byte[] installRoot(long subTickCount, String block, String light, String entity) {
		var writer = new CanonicalWriter().rootCompound();
		writer.beginList("blocks");
		writer.addCompound().putString("block", block).putInt("x", 0).putInt("y", 64).putInt("z", 0).end();
		writer.end();
		writer.beginList("entities");
		writer.addCompound().putString("id", entity).end();
		writer.end();
		writer.beginCompound("extra").putLong("sub_tick_count", subTickCount).putByte("light_correct", (byte) 1);
		writer.beginList("light");
		writer.addString(light);
		writer.end();
		writer.end();
		return writer.end().toByteArray();
	}

	@Test
	void aRecaptureOfTheSnapshotAsTheInstallLeavesItIsAccepted() {
		byte[] snapshot = installRoot(4L, "minecraft:stone", "layer-0", "minecraft:pig");

		assertTrue(ResidentChunkGeneralInstall.matchesAsInstalled(snapshot, installRoot(4L, "minecraft:stone",
			"layer-0", "minecraft:pig"), 4L, LIMITS));
	}

	@Test
	void oneDifferingBlockRowRefusesTheInstall() {
		byte[] snapshot = installRoot(4L, "minecraft:stone", "layer-0", "minecraft:pig");

		assertFalse(ResidentChunkGeneralInstall.matchesAsInstalled(snapshot, installRoot(4L, "minecraft:dirt",
			"layer-0", "minecraft:pig"), 4L, LIMITS), "the blocks the install owns have to arrive as the snapshot has them");
	}

	@Test
	void aSubTickCounterTheLevelDoesNotHoldRefusesTheInstall() {
		byte[] snapshot = installRoot(4L, "minecraft:stone", "layer-0", "minecraft:pig");

		assertFalse(ResidentChunkGeneralInstall.matchesAsInstalled(snapshot, installRoot(7L, "minecraft:stone",
			"layer-0", "minecraft:pig"), 5L, LIMITS), "the counter belongs to the destination and is compared with it");
	}

	@Test
	void aRootTheSnapshotDoesNotCarryRefusesTheInstall() {
		byte[] snapshot = installRoot(4L, "minecraft:stone", "layer-0", "minecraft:pig");
		var writer = new CanonicalWriter().rootCompound();
		writer.beginList("block_entities").addCompound().putString("id", "minecraft:chest").end().end();
		byte[] withAnExtraRoot = writer.end().toByteArray();

		assertFalse(ResidentChunkGeneralInstall.matchesAsInstalled(snapshot, withAnExtraRoot, 4L, LIMITS),
			"a root the snapshot does not carry is a field the install owns and did not restore");
	}

	@Test
	void anExtraMemberInsideTheExtrasRefusesTheInstall() {
		byte[] snapshot = installRoot(4L, "minecraft:stone", "layer-0", "minecraft:pig");
		var writer = new CanonicalWriter().rootCompound();
		writer.beginList("blocks");
		writer.addCompound().putString("block", "minecraft:stone").putInt("x", 0).putInt("y", 64).putInt("z", 0).end();
		writer.end();
		writer.beginList("entities");
		writer.addCompound().putString("id", "minecraft:pig").end();
		writer.end();
		writer.beginCompound("extra").putLong("sub_tick_count", 4L).putByte("light_correct", (byte) 1)
			.putInt("inhabited_time", 12);
		writer.beginList("light");
		writer.addString("layer-0");
		writer.end();
		writer.end();
		byte[] withAnExtraMember = writer.end().toByteArray();

		assertFalse(ResidentChunkGeneralInstall.matchesAsInstalled(snapshot, withAnExtraMember, 4L, LIMITS),
			"an extra member the snapshot does not state is a difference the install owns");
	}

	@Test
	void differingLightRowsStillAcceptTheInstall() {
		byte[] snapshot = installRoot(4L, "minecraft:stone", "layer-0", "minecraft:pig");

		assertTrue(ResidentChunkGeneralInstall.matchesAsInstalled(snapshot, installRoot(4L, "minecraft:stone",
			"layer-1", "minecraft:pig"), 4L, LIMITS), "the engine publishes the queued light at a later tail");
	}

	@Test
	void differingEntityRowsStillAcceptTheInstall() {
		byte[] snapshot = installRoot(4L, "minecraft:stone", "layer-0", "minecraft:pig");

		assertTrue(ResidentChunkGeneralInstall.matchesAsInstalled(snapshot, installRoot(4L, "minecraft:stone",
			"layer-0", "minecraft:cow"), 4L, LIMITS), "entities are compared at the install tail, not here");
	}
}
