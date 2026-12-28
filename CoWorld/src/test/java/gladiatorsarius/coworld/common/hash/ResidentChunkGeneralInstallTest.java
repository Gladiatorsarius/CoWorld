package gladiatorsarius.coworld.common.hash;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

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
}
