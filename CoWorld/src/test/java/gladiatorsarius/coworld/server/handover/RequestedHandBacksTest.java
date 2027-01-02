package gladiatorsarius.coworld.server.handover;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.logcapture.CapturedLog;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RequestedHandBacksTest {
	private static final Identifier OVERWORLD = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final int UNITS = 10;
	private static final int PER_TICK = 4;

	private final OwnershipLedger ledger = new OwnershipLedger(10);
	private final UUID sessionId = new UUID(0L, 21L);
	private final OwnershipLedger.SubServer session = new OwnershipLedger.SubServer(sessionId);
	private final List<TransferUnit> offered = new ArrayList<>();
	private final HandoverCoordinator handovers = new HandoverCoordinator(ledger, offer -> true,
		owner -> payload -> {
			// The coordinator offers to both roles; the units this test counts are the ones the destination is offered.
			if (owner instanceof OwnershipLedger.SubServer && payload instanceof HandoverPackets.Offer offer) {
				offered.add(offer.unit());
			}
		});

	private void commitUnits() {
		for (int index = 0; index < UNITS; index++) {
			commit(unit(index), 10L + index);
		}
	}

	private static TransferUnit unit(int index) {
		return new TransferUnit(OVERWORLD, Set.of(new ChunkPos(index, 0)));
	}

	private RequestedHandBacks.Started start(long tick, HandBackRequests requests) {
		return RequestedHandBacks.start(ledger, handovers, (dimension, chunk) -> unit(chunk.x()), requests, tick,
			PER_TICK);
	}

	@Test
	void aBoundedBatchIsContinuedUntilTheSessionHasNothingLeft() {
		commitUnits();
		var requests = new HandBackRequests();
		requests.request(sessionId);

		var first = start(30L, requests);
		assertEquals(PER_TICK, first.attempts(), "one tick must not reserve the whole radius: " + first);
		assertEquals(UNITS - PER_TICK, first.remaining(), "the rest is work left for a later tick");

		var second = start(31L, requests);
		assertEquals(PER_TICK, second.attempts(), "the hand-back did not continue: " + second);
		assertEquals(UNITS - 2 * PER_TICK, second.remaining());
		// The second tick must return the units the first one did not, not offer the same four again.
		assertEquals(List.of(unit(4), unit(5), unit(6), unit(7)), List.copyOf(offered.subList(PER_TICK,
			offered.size())), "the continuation did not move on to the next units: " + offered);

		var third = start(32L, requests);
		assertEquals(UNITS - 2 * PER_TICK, third.attempts(), "the last units were not handed back: " + third);
		assertEquals(0, third.remaining());
		assertEquals(UNITS, offered.size(), "every unit of the session goes back exactly once");

		var fourth = start(33L, requests);
		assertTrue(fourth.sessions().isEmpty(), "a finished hand-back is not queued again: " + fourth);
	}

	@Test
	void aUnitAlreadyOnItsWayBackIsNotOfferedTwice() {
		commitUnits();
		var requests = new HandBackRequests();
		requests.request(sessionId);

		start(30L, requests);
		start(31L, requests);

		var distinct = offered.stream().distinct().count();
		assertEquals(offered.size(), distinct, "a unit was offered twice: " + offered);
	}

	@Test
	void aSessionWithNoUnitsLeftIsNotContinued() {
		var requests = new HandBackRequests();
		requests.request(sessionId);

		var started = start(30L, requests);

		assertEquals(0, started.attempts());
		assertEquals(0, started.remaining(), "a session that owns nothing is not work left");
		assertFalse(requests.waiting());
		assertTrue(start(31L, requests).sessions().isEmpty(), "nothing was queued for the next tick");
	}

	@Test
	void aSecondTriggerDoesNotLoseTheContinuation() {
		commitUnits();
		var requests = new HandBackRequests();
		requests.request(sessionId);
		start(30L, requests);
		// The TPS guard raises the same session again while the first hand-back is still going.
		requests.request(sessionId);

		var next = start(31L, requests);

		assertEquals(PER_TICK, next.attempts(), "the drain lost the continuation: " + next);
	}

	@Test
	void aStartedHandBackSaysWhichSessionAndHowMuchItMoved() {
		commitUnits();
		var requests = new HandBackRequests();
		requests.request(sessionId);
		var wasDebug = CoWorldLog.isDebugEnabled();
		CoWorldLog.configure("debug");
		try (var capture = CapturedLog.attach("CoWorldServer")) {
			start(30L, requests);

			var started = capture.lines().stream().map(Object::toString)
				.filter(line -> line.contains("[handover] hand-back started")).toList();
			assertEquals(1, started.size(), "one drain reports once: " + capture.lines());
			assertTrue(started.getFirst().contains("session=" + sessionId + " attempts=" + PER_TICK
				+ " skipped=0 remaining=" + (UNITS - PER_TICK) + " tick=30"),
				"the drain did not say what it started: " + started.getFirst());
		} finally {
			if (!wasDebug) CoWorldLog.configure("info");
		}
	}

	/** Commits one unit to the session, from the real server at the given tick. */
	private void commit(TransferUnit unit, long tick) {
		var out = ledger.offer(unit, OwnershipLedger.RealServer.INSTANCE, session, tick).orElseThrow();
		var chunks = unit.chunks();
		var readyOnly = new OwnershipLedger.Boundary(chunks.stream().collect(
			Collectors.toMap(chunk -> chunk, chunk -> new OwnershipLedger.Frontier(0, 0))));
		var stoppedOnly = new OwnershipLedger.FinalState(chunks.stream().collect(
			Collectors.toMap(chunk -> chunk, chunk -> 1L)),
			new OwnershipLedger.Boundary(chunks.stream().collect(Collectors.toMap(chunk -> chunk,
				chunk -> new OwnershipLedger.Frontier(2, 1)))), new UUID(0, 3));
		if (!ledger.ready(out, session, readyOnly, tick)) throw new IllegalStateException("not ready");
		if (!ledger.requestStop(out, true, tick)) throw new IllegalStateException("no stop");
		if (!ledger.sourceStopped(out, OwnershipLedger.RealServer.INSTANCE, stoppedOnly, tick + 1)) {
			throw new IllegalStateException("source did not stop");
		}
		if (ledger.destinationInstalled(out, session, stoppedOnly, tick + 2).isEmpty()) {
			throw new IllegalStateException("destination did not install");
		}
	}
}
