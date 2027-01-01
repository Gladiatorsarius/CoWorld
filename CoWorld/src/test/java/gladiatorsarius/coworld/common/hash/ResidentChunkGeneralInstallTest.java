package gladiatorsarius.coworld.common.hash;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;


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

	/** The same root, without the light section: what the install tail's own capture carries. */
	private static byte[] installRootWithoutLight(long subTickCount, String block, String entity) {
		var writer = new CanonicalWriter().rootCompound();
		writer.beginList("blocks");
		writer.addCompound().putString("block", block).putInt("x", 0).putInt("y", 64).putInt("z", 0).end();
		writer.end();
		writer.beginList("entities");
		writer.addCompound().putString("id", entity).end();
		writer.end();
		writer.beginCompound("extra").putLong("sub_tick_count", subTickCount).putByte("light_correct", (byte) 1);
		writer.end();
		return writer.end().toByteArray();
	}

	@Test
	void aCaptureWithNoLightSectionStillMatchesAsInstalled() {
		byte[] snapshot = installRoot(4L, "minecraft:stone", "layer-0", "minecraft:pig");

		assertTrue(ResidentChunkGeneralInstall.matchesAsInstalled(snapshot,
			installRootWithoutLight(4L, "minecraft:stone", "minecraft:pig"), 4L, LIMITS),
			"the light-less capture the install tail takes is compared without its light section");
	}

	@Test
	void aFailureWithoutAFrameIsNamedWithAQuestionMark() {
		// The log line names the frame that threw. A throwable built without a stack has no frame to name, and the
		// line has to say so rather than fail on the missing element.
		var failure = new IllegalStateException("no frames");
		failure.setStackTrace(new StackTraceElement[0]);

		assertEquals("?", ResidentChunkGeneralInstall.frame(failure));
	}

	@Test
	void aFailureWithAFrameIsNamedByThatFrame() {
		var failure = new IllegalStateException("one frame");
		failure.setStackTrace(new StackTraceElement[] {new StackTraceElement("A", "b", "A.java", 12)});

		assertEquals("A.b(A.java:12)", ResidentChunkGeneralInstall.frame(failure));
	}

	@Test
	void theSubTickCountACaptureStatesIsReadFromIt() {
		byte[] snapshot = installRoot(7L, "minecraft:stone", "layer-0", "minecraft:pig");

		assertEquals(7L, ResidentChunkGeneralInstall.subTickCountOf(snapshot, LIMITS));
	}

	@Test
	void aCaptureThatCannotBeDecodedHasNoSubTickCount() {
		assertEquals("undecodable",
			ResidentChunkGeneralInstall.subTickCountOf(new byte[] {(byte) 0xFF, 0, 0, 0}, LIMITS));
	}

	@Test
	void forgettingAColumnsRequeuesClearsItsCount() throws ReflectiveOperationException {
		// A column whose verification ended without a verdict starts from zero, or the next install into it inherits
		// re-queues it never spent.
		var budget = requeueBudget();
		budget.spend("minecraft:overworld", 7, 8);
		assertEquals(2, budget.spend("minecraft:overworld", 7, 8));

		ResidentChunkGeneralInstall.forgetLightRequeues("minecraft:overworld", new net.minecraft.world.level.ChunkPos(7, 8));

		assertEquals(1, budget.spend("minecraft:overworld", 7, 8), "the column's re-queue count survived the forget");
	}

	@Test
	void forgettingEveryRequeueClearsEveryCount() throws ReflectiveOperationException {
		var budget = requeueBudget();
		budget.spend("minecraft:the_nether", 9, 10);

		ResidentChunkGeneralInstall.forgetAllLightRequeues();

		assertEquals(1, budget.spend("minecraft:the_nether", 9, 10), "a re-queue count survived the forget-all");
	}

	private static LightRequeueBudget requeueBudget() throws ReflectiveOperationException {
		var field = ResidentChunkGeneralInstall.class.getDeclaredField("lightRequeues");
		field.setAccessible(true);
		return (LightRequeueBudget) field.get(null);
	}

	@Test
	void anExtraFieldThatDiffersRefusesTheInstall() {
		// Every field of the extra compound that is not the light tail or the sub-tick counter is compared directly,
		// and one that differs is a refused install.
		byte[] snapshot = installRootWithExtra(4L, "minecraft:stone", "minecraft:pig", 1);

		assertFalse(ResidentChunkGeneralInstall.matchesAsInstalled(snapshot,
			installRootWithExtra(4L, "minecraft:stone", "minecraft:pig", 2), 4L, LIMITS),
			"an extra field that differs was accepted");
	}

	private static byte[] installRootWithExtra(long subTickCount, String block, String entity, int custom) {
		var writer = new CanonicalWriter().rootCompound();
		writer.beginList("blocks");
		writer.addCompound().putString("block", block).putInt("x", 0).putInt("y", 64).putInt("z", 0).end();
		writer.end();
		writer.beginList("entities");
		writer.addCompound().putString("id", entity).end();
		writer.end();
		writer.beginCompound("extra").putLong("sub_tick_count", subTickCount).putByte("light_correct", (byte) 1)
			.putInt("custom", custom);
		writer.end();
		return writer.end().toByteArray();
	}

	@Test
	void aSubTickCountThatDiffersFromTheSnapshotIsReadFromTheLevelsOwn() {
		// The sub-tick counter is not compared with the snapshot's in the loop: the level's own count is what the
		// install has to leave behind, so it is read separately at the end of the comparison.
		byte[] snapshot = installRoot(4L, "minecraft:stone", "layer-0", "minecraft:pig");

		assertTrue(ResidentChunkGeneralInstall.matchesAsInstalled(snapshot,
			installRoot(5L, "minecraft:stone", "layer-0", "minecraft:pig"), 5L, LIMITS),
			"the sub-tick counter the level holds is compared on its own, not against the snapshot's");
	}

	@Test
	void aLightSectionThatDiffersIsLeftToTheDeferredVerification() {
		// The install tail's capture carries light the engine has not published yet, so the light is not part of this
		// comparison. A capture whose light differs from the snapshot's must still be accepted here.
		byte[] snapshot = installRoot(4L, "minecraft:stone", "layer-0", "minecraft:pig");

		assertTrue(ResidentChunkGeneralInstall.matchesAsInstalled(snapshot,
			installRoot(4L, "minecraft:stone", "layer-1", "minecraft:pig"), 4L, LIMITS),
			"the light that differs at the install tail is the deferred verification's, not this comparison's");
	}

	@Test
	void aLightCorrectFlagThatDiffersIsLeftToTheDeferredVerification() {
		// The same for the flag that says the light section is correct: it belongs to the deferred read as well.
		byte[] snapshot = installRoot(4L, "minecraft:stone", "layer-0", "minecraft:pig");

		assertTrue(ResidentChunkGeneralInstall.matchesAsInstalled(snapshot,
			installRootWithLightCorrect(4L, "minecraft:stone", "minecraft:pig", 0), 4L, LIMITS),
			"the light flag that differs at the install tail is the deferred verification's");
	}

	private static byte[] installRootWithLightCorrect(long subTickCount, String block, String entity, int lightCorrect) {
		var writer = new CanonicalWriter().rootCompound();
		writer.beginList("blocks");
		writer.addCompound().putString("block", block).putInt("x", 0).putInt("y", 64).putInt("z", 0).end();
		writer.end();
		writer.beginList("entities");
		writer.addCompound().putString("id", entity).end();
		writer.end();
		writer.beginCompound("extra").putLong("sub_tick_count", subTickCount).putByte("light_correct", (byte) lightCorrect);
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
	void theFirstTailThatFindsAChunkQueuedWritesTheNormalLine() {
		Set<String> described = new HashSet<>();

		assertEquals(ResidentChunkGeneralInstall.QueuedLightLine.FIRST,
			ResidentChunkGeneralInstall.queuedLightLine(described, "minecraft:overworld|0,0", false, true));
	}

	@Test
	void aRepeatAtNormalLevelWritesNothing() {
		Set<String> described = new HashSet<>();
		ResidentChunkGeneralInstall.queuedLightLine(described, "minecraft:overworld|0,0", false, true);

		assertEquals(ResidentChunkGeneralInstall.QueuedLightLine.NONE,
			ResidentChunkGeneralInstall.queuedLightLine(described, "minecraft:overworld|0,0", false, true));
	}

	@Test
	void aRepeatAtDebugLevelWritesTheDebugLine() {
		Set<String> described = new HashSet<>();
		ResidentChunkGeneralInstall.queuedLightLine(described, "minecraft:overworld|0,0", false, true);

		assertEquals(ResidentChunkGeneralInstall.QueuedLightLine.REPEAT,
			ResidentChunkGeneralInstall.queuedLightLine(described, "minecraft:overworld|0,0", true, true));
	}

	@Test
	void anotherChunkIsAFirstDescriptionOfItsOwn() {
		Set<String> described = new HashSet<>();
		ResidentChunkGeneralInstall.queuedLightLine(described, "minecraft:overworld|0,0", false, true);

		assertEquals(ResidentChunkGeneralInstall.QueuedLightLine.FIRST,
			ResidentChunkGeneralInstall.queuedLightLine(described, "minecraft:the_nether|0,0", false, true));
	}

	@Test
	void aRefusedRowDoesNotSpendTheChunksFirstLine() {
		Set<String> described = new HashSet<>();

		assertEquals(ResidentChunkGeneralInstall.QueuedLightLine.NONE,
			ResidentChunkGeneralInstall.queuedLightLine(described, "minecraft:overworld|0,0", false, false),
			"a dropped or refused row already has its own normal-level line");
		assertEquals(ResidentChunkGeneralInstall.QueuedLightLine.FIRST,
			ResidentChunkGeneralInstall.queuedLightLine(described, "minecraft:overworld|0,0", false, true),
			"the later tail that finds it queued is the one a normal-level log needs");
	}

	@Test
	void theDescribedSetKeepsItsChunksUntilTheCapIsPassed() {
		Set<String> described = new HashSet<>();
		for (int index = 0; index < 512; index++) {
			assertEquals(ResidentChunkGeneralInstall.QueuedLightLine.FIRST,
				ResidentChunkGeneralInstall.queuedLightLine(described, "chunk-" + index, false, true));
		}

		assertEquals(ResidentChunkGeneralInstall.QueuedLightLine.NONE,
			ResidentChunkGeneralInstall.queuedLightLine(described, "chunk-0", false, true),
			"a set that is exactly at the cap is kept, so a chunk it described stays described");
		assertEquals(ResidentChunkGeneralInstall.QueuedLightLine.FIRST,
			ResidentChunkGeneralInstall.queuedLightLine(described, "chunk-past-the-cap", false, true));
		assertEquals(ResidentChunkGeneralInstall.QueuedLightLine.FIRST,
			ResidentChunkGeneralInstall.queuedLightLine(described, "chunk-0", false, true),
			"past the cap the set is dropped, so a chunk it described before is worth a first line again");
	}

	@Test
	void aRefusedRowAtDebugLevelStillWritesTheAccount() {
		Set<String> described = new HashSet<>();

		assertEquals(ResidentChunkGeneralInstall.QueuedLightLine.REPEAT,
			ResidentChunkGeneralInstall.queuedLightLine(described, "minecraft:overworld|0,0", true, false));
	}

	@Test
	void differingLightRowsStillAcceptTheInstall() {
		byte[] snapshot = installRoot(4L, "minecraft:stone", "layer-0", "minecraft:pig");

		assertTrue(ResidentChunkGeneralInstall.matchesAsInstalled(snapshot, installRoot(4L, "minecraft:stone",
			"layer-1", "minecraft:pig"), 4L, LIMITS), "the engine publishes the queued light at a later tail");
	}

	@Test
	void entityRefusalNamesEveryDifferingKeyAndTheEntityType() {
		ListTag expected = new ListTag();
		ListTag captured = new ListTag();
		expected.add(row("minecraft:cow", "navigation", 4));
		captured.add(row("minecraft:cow", "navigation", 5));

		String detail = ResidentChunkGeneralInstall.differingEntity(expected, captured);

		assertTrue(detail.contains("type=\"minecraft:cow\""), detail);
		assertTrue(detail.contains("navigation"), detail);
		assertFalse(detail.contains("an unlisted key"), detail);
	}

	private static CompoundTag row(String type, String key, int value) {
		CompoundTag data = new CompoundTag();
		data.putString("id", type);
		data.putInt(key, value);
		CompoundTag row = new CompoundTag();
		row.putString("uuid", "entity-1");
		row.put("data", data);
		return row;
	}

	@Test
	void differingEntityRowsStillAcceptTheInstall() {
		byte[] snapshot = installRoot(4L, "minecraft:stone", "layer-0", "minecraft:pig");

		assertTrue(ResidentChunkGeneralInstall.matchesAsInstalled(snapshot, installRoot(4L, "minecraft:stone",
			"layer-0", "minecraft:cow"), 4L, LIMITS), "entities are compared at the install tail, not here");
	}
}
