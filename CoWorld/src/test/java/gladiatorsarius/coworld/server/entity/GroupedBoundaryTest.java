package gladiatorsarius.coworld.server.entity;

import gladiatorsarius.coworld.logcapture.CapturedLog;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GroupedBoundaryTest {
	private static final Identifier OVERWORLD = Identifier.parse("minecraft:overworld");
	private static final Identifier NETHER = Identifier.parse("minecraft:the_nether");

	@AfterEach
	void clear() {
		GroupedBoundary.clear();
	}

	@Test
	void aBoundaryAnswersTheIdentitiesItsPayloadsNamed() {
		UUID pig = UUID.randomUUID();
		UUID cow = UUID.randomUUID();
		GroupedBoundary.record(OVERWORLD, 1_001, List.of(pig));
		GroupedBoundary.record(OVERWORLD, 1_001, List.of(cow));

		assertEquals(Set.of(pig, cow), GroupedBoundary.at(OVERWORLD, 1_001));
	}

	@Test
	void anotherBoundaryOrDimensionAnswersNothing() {
		GroupedBoundary.record(OVERWORLD, 2_001, List.of(UUID.randomUUID()));

		assertTrue(GroupedBoundary.at(OVERWORLD, 2_002).isEmpty());
		assertTrue(GroupedBoundary.at(NETHER, 2_001).isEmpty());
	}

	@Test
	void aPayloadThatNamedNothingRecordsNothing() {
		GroupedBoundary.record(OVERWORLD, 3_001, List.of());

		assertTrue(GroupedBoundary.at(OVERWORLD, 3_001).isEmpty());
	}

	@Test
	void theLedgerStaysBounded() {
		for (long tick = 0; tick < GroupedBoundary.MAX_BOUNDARIES + 10; tick++) {
			GroupedBoundary.record(OVERWORLD, tick, List.of(UUID.randomUUID()));
		}
		UUID last = UUID.randomUUID();
		GroupedBoundary.record(NETHER, 6_001, List.of(last));

		assertEquals(Set.of(last), GroupedBoundary.at(NETHER, 6_001));
	}

	@Test
	void aUnitThatCarriesAGroupedIdentitySaysSo() {
		UUID pig = UUID.randomUUID();
		GroupedBoundary.record(OVERWORLD, 4_001, List.of(pig));

		try (CapturedLog capture = CapturedLog.attach("CoWorldServer")) {
			GroupedBoundary.reportCarried(OVERWORLD, 4_001, -35, 5, List.of(pig), identity -> identity);

			assertEquals("INFO", capture.only("[sync] capture carries a grouped entity"));
			assertTrue(capture.lines().stream().anyMatch(line -> line.message().contains(pig.toString())
				&& line.message().contains("chunk=-35,5") && line.message().contains("tick=4001")),
				capture.lines().toString());
		}
	}

	@Test
	void aUnitThatCarriesNothingGroupedSaysNothing() {
		GroupedBoundary.record(OVERWORLD, 5_001, List.of(UUID.randomUUID()));

		try (CapturedLog capture = CapturedLog.attach("CoWorldServer")) {
			GroupedBoundary.reportCarried(OVERWORLD, 5_001, 0, 0, List.of(UUID.randomUUID()), identity -> identity);

			assertTrue(capture.lines().isEmpty(), capture.lines().toString());
		}
	}

	@Test
	void aBoundaryThatNamedNothingSaysNothing() {
		try (CapturedLog capture = CapturedLog.attach("CoWorldServer")) {
			GroupedBoundary.reportCarried(OVERWORLD, 6_001, 0, 0, List.of(UUID.randomUUID()), identity -> identity);

			assertTrue(capture.lines().isEmpty(), capture.lines().toString());
		}
	}

	@Test
	void oneLineNamesEachSharedIdentityOnce() {
		UUID pig = UUID.randomUUID();
		GroupedBoundary.record(OVERWORLD, 7_001, List.of(pig));

		try (CapturedLog capture = CapturedLog.attach("CoWorldServer")) {
			GroupedBoundary.reportCarried(OVERWORLD, 7_001, 0, 0, List.of(pig, pig), identity -> identity);

			assertEquals("INFO", capture.only("[sync] capture carries a grouped entity"));
			assertTrue(capture.lines().getFirst().message().contains("entities=1"), capture.lines().toString());
		}
	}

	@Test
	void theBoundaryCapDropsEverythingOnceItIsReachedAndTheNextOneIsRecorded() {
		GroupedBoundary.clear();
		var first = UUID.randomUUID();
		GroupedBoundary.record(OVERWORLD, 8_000, List.of(first));
		for (int index = 1; index < GroupedBoundary.MAX_BOUNDARIES; index++) {
			GroupedBoundary.record(OVERWORLD, 8_000 + index, List.of(UUID.randomUUID()));
		}
		assertEquals(Set.of(first), GroupedBoundary.at(OVERWORLD, 8_000),
			"the boundary at the cap was forgotten before the cap was reached");

		GroupedBoundary.record(OVERWORLD, 9_000, List.of(UUID.randomUUID()));

		assertTrue(GroupedBoundary.at(OVERWORLD, 8_000).isEmpty(),
			"the boundary set was not dropped when it reached its cap");
		assertEquals(1, GroupedBoundary.at(OVERWORLD, 9_000).size(), "the boundary past the cap was not recorded");
	}

	@Test
	void clearingForgetsEveryRecordedBoundary() {
		GroupedBoundary.record(OVERWORLD, 10_000, List.of(UUID.randomUUID()));

		GroupedBoundary.clear();

		assertTrue(GroupedBoundary.at(OVERWORLD, 10_000).isEmpty(), "a cleared boundary was still remembered");
	}
}
