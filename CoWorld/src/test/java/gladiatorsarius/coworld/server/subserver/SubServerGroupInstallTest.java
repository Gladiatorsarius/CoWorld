package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.protocol.GroupPackets;
import gladiatorsarius.coworld.logcapture.CapturedLog;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import gladiatorsarius.coworld.common.protocol.GroupPackets.EntityGroupState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubServerGroupInstallTest {
	private static final Identifier OVERWORLD = Identifier.parse("minecraft:overworld");
	private static final UUID LEAD = new UUID(0L, 0x11);

	private static EntityGroupState group(long attempt) {
		return new EntityGroupState(attempt, OVERWORLD, LEAD, new ChunkPos(0, 0), 1L, 40L,
			List.of(new GroupPackets.Member(LEAD, new byte[] {1})));
	}

	@Test
	void aFullIntakeRefusesTheExtraGroupRatherThanGrowing() {
		var intake = new SubServerGroupInstall(1);

		assertTrue(intake.accept(group(1)));
		assertFalse(intake.accept(group(2)));
		var drained = new java.util.ArrayList<Long>();
		intake.drainAtTickTail(group -> {
			drained.add(group.attemptId());
			return SubServerGroupInstall.Outcome.INSTALLED;
		});
		assertEquals(List.of(1L), drained, "the refused group never reached the queue");
	}

	@Test
	void groupsInstallInArrivalOrderAndTheQueueEmpties() {
		var intake = new SubServerGroupInstall(4);
		intake.accept(group(1));
		intake.accept(group(2));

		var installed = new java.util.ArrayList<Long>();
		var outcomes = intake.drainAtTickTail(group -> {
			installed.add(group.attemptId());
			return SubServerGroupInstall.Outcome.INSTALLED;
		});

		assertEquals(List.of(1L, 2L), installed);
		assertEquals(List.of(SubServerGroupInstall.Outcome.INSTALLED, SubServerGroupInstall.Outcome.INSTALLED),
			outcomes);
		assertTrue(intake.drainAtTickTail(group -> SubServerGroupInstall.Outcome.INSTALLED).isEmpty(),
			"the queue is empty");
	}

	@Test
	void anInstallThatThrowsIsFailedAndTheNextGroupStillInstalls() {
		var intake = new SubServerGroupInstall(4);
		intake.accept(group(1));
		intake.accept(group(2));

		var outcomes = intake.drainAtTickTail(group -> {
			if (group.attemptId() == 1L) throw new IllegalStateException("install exploded");
			return SubServerGroupInstall.Outcome.INSTALLED;
		});

		assertEquals(List.of(SubServerGroupInstall.Outcome.FAILED, SubServerGroupInstall.Outcome.INSTALLED),
			outcomes);
	}

	@Test
	void aGroupThatArrivesWhileTheTailInstallsWaitsForTheNextTail() {
		var intake = new SubServerGroupInstall(4);
		intake.accept(group(1));

		var outcomes = intake.drainAtTickTail(group -> {
			intake.accept(group(2));
			return SubServerGroupInstall.Outcome.INSTALLED;
		});

		assertEquals(1, outcomes.size());
		var next = new java.util.ArrayList<Long>();
		intake.drainAtTickTail(group -> {
			next.add(group.attemptId());
			return SubServerGroupInstall.Outcome.INSTALLED;
		});
		assertEquals(List.of(2L), next, "the group that arrived mid-tail waits for the next one");
	}

	@Test
	void aFailedInstallIsLoggedWithItsReasonAndAnsweredAsFailed() {
		var intake = new SubServerGroupInstall(1);
		assertTrue(intake.accept(group(1)));
		CoWorldLog.configure("debug");
		try (var capture = CapturedLog.attach("CoWorldServer")) {
			var outcomes = intake.drainAtTickTail(group -> {
				throw new IllegalStateException("boom");
			});

			assertEquals(List.of(SubServerGroupInstall.Outcome.FAILED), outcomes, "a throwing install is a failed one");
			assertEquals(1, capture.lines().size(), "one line about the failure: " + capture.lines());
			assertTrue(capture.lines().getFirst().message().contains("entity group install failed"), capture.lines().toString());
			assertTrue(capture.lines().getFirst().message().contains("boom"), capture.lines().toString());
		} finally {
			CoWorldLog.configure("normal");
		}
	}

}
