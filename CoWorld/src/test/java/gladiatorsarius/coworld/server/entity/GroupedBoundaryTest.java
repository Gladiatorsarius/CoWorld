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
}
