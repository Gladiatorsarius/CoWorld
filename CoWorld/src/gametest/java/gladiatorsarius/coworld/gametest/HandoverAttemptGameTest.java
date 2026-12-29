package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.handover.HandoverRelay;
import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.handover.HandoverCoordinator;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.subserver.SubServerOwnership;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * One coordinated ownership transfer, driven on a live server with the real ledger, coordinator, packets and
 * child bookkeeping.
 *
 * <p>The unit test {@code HandoverCoordinatorTest} already walks these phases against a fake ledger clock. What it
 * cannot reach is a running server: every message here travels through {@link HandoverRelay}, the frame format the
 * client and its child really use, and the ownership that moves is the one the ledger answers for on this server's
 * own dimension and tick count. The peers are the two simulation roles' delivery points, which is exactly the seam
 * the coordinator is written against; nothing here stubs a ledger transition or an ownership answer.
 */
public final class HandoverAttemptGameTest {
	private static final long TIMEOUT_TICKS = 100L;
	/** The retry cadence docs/handover.md states for an abort the old owner has not confirmed. */
	private static final long RETRY_TICKS = 20L;
	private static final UUID SESSION = new UUID(0L, 77L);
	private static final UUID STATE = new UUID(0L, 5L);
	private static final OwnershipLedger.Owner SERVER = OwnershipLedger.RealServer.INSTANCE;
	private static final OwnershipLedger.Owner CHILD = new OwnershipLedger.SubServer(SESSION);

	/**
	 * A real transfer unit in this server's own dimension, plus the ledger, the coordinator and the two roles'
	 * inboxes. Every delivered message is decoded from its own frame, so a payload that does not survive the wire
	 * cannot be delivered at all.
	 */
	private static final class Fixture {
		private final OwnershipLedger ledger = new OwnershipLedger(TIMEOUT_TICKS);
		private final Map<OwnershipLedger.Owner, List<CustomPacketPayload>> delivered = new LinkedHashMap<>();
		private final AtomicBoolean eligible = new AtomicBoolean(true);
		private final HandoverCoordinator coordinator;
		private final Identifier dimension;
		private final TransferUnit unit;
		private final ChunkPos chunk;

		private Fixture(GameTestHelper helper) {
			dimension = helper.getLevel().dimension().identifier();
			var position = helper.absolutePos(new BlockPos(4, 100, 4));
			chunk = new ChunkPos(position.getX() >> 4, position.getZ() >> 4);
			unit = new TransferUnit(dimension, Set.of(chunk));
			coordinator = new HandoverCoordinator(ledger, offer -> eligible.get(), this::peer);
			connect(SERVER);
			connect(CHILD);
		}

		private void connect(OwnershipLedger.Owner owner) {
			delivered.putIfAbsent(owner, new ArrayList<>());
		}

		private HandoverCoordinator.Peer peer(OwnershipLedger.Owner owner) {
			var sink = delivered.get(owner);
			return sink == null ? null : payload -> sink.add(HandoverRelay.payload(HandoverRelay.frame(payload)));
		}

		private List<CustomPacketPayload> received(OwnershipLedger.Owner owner) {
			return delivered.getOrDefault(owner, List.of());
		}

		/** The message kinds one role received, in order, so a test can assert the phases it was told about. */
		private List<String> kinds(OwnershipLedger.Owner owner) {
			return received(owner).stream().map(Fixture::kind).toList();
		}

		private static String kind(CustomPacketPayload payload) {
			return switch (payload) {
				case HandoverPackets.Offer ignored -> "offer";
				case HandoverPackets.Ready ignored -> "ready";
				case HandoverPackets.Stop ignored -> "stop";
				case HandoverPackets.FinalMarker ignored -> "final";
				case HandoverPackets.Installed ignored -> "installed";
				case HandoverPackets.Commit ignored -> "commit";
				case HandoverPackets.Abort ignored -> "abort";
				case HandoverPackets.AbortApplied ignored -> "abort_applied";
				default -> "other";
			};
		}

		private HandoverPackets.Boundary boundary(long completedTick, long version) {
			return new HandoverPackets.Boundary(Map.of(chunk, new HandoverPackets.Frontier(completedTick, version)));
		}

		private HandoverPackets.FinalState stopped(long lastCompletedTick, long finalTick, long version) {
			return new HandoverPackets.FinalState(Map.of(chunk, lastCompletedTick), boundary(finalTick, version),
				STATE);
		}

		private OwnershipLedger.Ownership ownership() {
			return ledger.ownership(dimension, chunk);
		}

		/** One complete transfer, source to destination, leaving the destination committed. */
		private void transfer(OwnershipLedger.Owner source, OwnershipLedger.Owner destination, long now) {
			var started = coordinator.begin(unit, source, destination, now);
			if (started.isEmpty()) throw new IllegalStateException("the attempt was refused");
			var offer = started.get();
			coordinator.receive(destination, new HandoverPackets.Ready(offer.id(), boundary(4, 2)), now + 1);
			var stopped = stopped(4, 5, 2);
			coordinator.receive(source, new HandoverPackets.FinalMarker(offer.id(), stopped), now + 2);
			coordinator.receive(destination, new HandoverPackets.Installed(offer.id(), stopped), now + 3);
		}
	}

	@GameTest
	public void aFullTransferMovesTheCommittedOwnerThroughEveryPhase(GameTestHelper helper) {
		var fixture = new Fixture(helper);
		long now = helper.getLevel().getServer().getTickCount();

		fixture.transfer(SERVER, CHILD, now);

		helper.assertTrue(fixture.ownership().owner().equals(CHILD),
			"the commit must leave the destination as the committed owner, got " + fixture.ownership());
		helper.assertTrue(fixture.ownership().generation() == 1L,
			"the first transfer must commit generation 1, got " + fixture.ownership().generation());
		helper.assertTrue(fixture.kinds(SERVER).equals(List.of("offer", "stop", "commit")),
			"the source must be told the offer, the stop and the commit in that order, got "
				+ fixture.kinds(SERVER));
		helper.assertTrue(fixture.kinds(CHILD).equals(List.of("offer", "final", "commit")),
			"the destination must be told the offer, the relayed final marker and the commit, got "
				+ fixture.kinds(CHILD));
		helper.succeed();
	}

	@GameTest
	public void readinessFromTheSourceIsRefused(GameTestHelper helper) {
		var fixture = new Fixture(helper);
		long now = helper.getLevel().getServer().getTickCount();
		var started = fixture.coordinator.begin(fixture.unit, SERVER, CHILD, now);
		helper.assertTrue(started.isPresent(), "the attempt must be accepted");

		fixture.coordinator.receive(SERVER, new HandoverPackets.Ready(started.get().id(), fixture.boundary(4, 2)),
			now + 1);

		helper.assertTrue(fixture.kinds(SERVER).equals(List.of("offer")),
			"readiness from the source must not produce a stop, got " + fixture.kinds(SERVER));
		helper.assertTrue(fixture.ownership().owner().equals(SERVER), "the committed owner must not move");
		helper.succeed();
	}

	@GameTest
	public void readinessBehindTheCommittedFrontierIsRefused(GameTestHelper helper) {
		var fixture = new Fixture(helper);
		long now = helper.getLevel().getServer().getTickCount();
		fixture.transfer(SERVER, CHILD, now);

		var back = fixture.coordinator.begin(fixture.unit, CHILD, SERVER, now + 10);
		helper.assertTrue(back.isPresent(), "the hand-back attempt must be accepted");
		fixture.coordinator.receive(SERVER, new HandoverPackets.Ready(back.get().id(), fixture.boundary(4, 2)),
			now + 11);

		helper.assertTrue(fixture.kinds(SERVER).equals(List.of("offer", "stop", "commit", "offer")),
			"a readiness behind the committed frontier must not produce a second stop, got "
				+ fixture.kinds(SERVER));
		helper.assertTrue(fixture.ownership().owner().equals(CHILD),
			"a refused readiness must leave the committed owner where it was, got " + fixture.ownership());
		helper.succeed();
	}

	@GameTest
	public void theRealServerActsAsDestinationInProcess(GameTestHelper helper) {
		var fixture = new Fixture(helper);
		long now = helper.getLevel().getServer().getTickCount();
		fixture.transfer(SERVER, CHILD, now);

		var back = fixture.coordinator.begin(fixture.unit, CHILD, SERVER, now + 10);
		helper.assertTrue(back.isPresent(), "a hand-back to the real server must be accepted");
		fixture.coordinator.receive(SERVER, new HandoverPackets.Ready(back.get().id(), fixture.boundary(5, 2)),
			now + 11);
		var stopped = fixture.stopped(5, 6, 2);
		fixture.coordinator.receive(CHILD, new HandoverPackets.FinalMarker(back.get().id(), stopped), now + 12);
		fixture.coordinator.receive(SERVER, new HandoverPackets.Installed(back.get().id(), stopped), now + 13);

		helper.assertTrue(fixture.ownership().owner().equals(SERVER),
			"a local destination must commit the real server as owner, got " + fixture.ownership());
		helper.assertTrue(fixture.ownership().generation() == 2L,
			"the hand-back must commit a newer generation than the transfer it reverses, got "
				+ fixture.ownership().generation());
		helper.assertTrue(fixture.kinds(SERVER).equals(List.of("offer", "stop", "commit", "offer", "final",
			"commit")),
			"the real server must take its local role in process, receiving the offer, the relayed final "
				+ "marker and the commit of the hand-back, got " + fixture.kinds(SERVER));
		helper.assertTrue(fixture.kinds(CHILD).equals(List.of("offer", "final", "commit", "offer", "stop",
			"commit")),
			"the child must send the final marker and then receive the stop of the hand-back, got "
				+ fixture.kinds(CHILD));
		helper.succeed();
	}

	@GameTest
	public void aStalledAttemptAbortsAtTheOfferTimeoutAndKeepsTheOwner(GameTestHelper helper) {
		var fixture = new Fixture(helper);
		long now = helper.getLevel().getServer().getTickCount();
		var started = fixture.coordinator.begin(fixture.unit, SERVER, CHILD, now);
		helper.assertTrue(started.isPresent(), "the attempt must be accepted");

		fixture.coordinator.expire(now + TIMEOUT_TICKS - 1);
		helper.assertTrue(fixture.kinds(SERVER).equals(List.of("offer")),
			"an attempt inside its timeout must not be aborted, got " + fixture.kinds(SERVER));

		fixture.coordinator.expire(now + TIMEOUT_TICKS);

		helper.assertTrue(fixture.kinds(SERVER).equals(List.of("offer", "abort")),
			"the timeout must abort the stalled attempt, got " + fixture.kinds(SERVER));
		helper.assertTrue(fixture.kinds(CHILD).equals(List.of("offer", "abort")),
			"the abort must reach both roles, got " + fixture.kinds(CHILD));
		helper.assertTrue(fixture.ownership().owner().equals(SERVER),
			"an expired attempt must not move the committed owner, got " + fixture.ownership());
		helper.assertTrue(fixture.ledger.view(fixture.unit, now + TIMEOUT_TICKS).members().values().stream()
				.allMatch(member -> member.reservation().isEmpty()),
			"an expired attempt must release every member's reservation");
		helper.succeed();
	}

	@GameTest
	public void anInstallationAfterAnAbortIsIgnored(GameTestHelper helper) {
		var fixture = new Fixture(helper);
		long now = helper.getLevel().getServer().getTickCount();
		var started = fixture.coordinator.begin(fixture.unit, SERVER, CHILD, now);
		helper.assertTrue(started.isPresent(), "the attempt must be accepted");
		var offer = started.get();
		fixture.coordinator.receive(CHILD, new HandoverPackets.Ready(offer.id(), fixture.boundary(4, 2)),
			now + 1);
		helper.assertTrue(fixture.coordinator.abort(offer.id(), now + 2),
			"the live attempt must be abortable after its stop was requested");

		fixture.coordinator.receive(CHILD, new HandoverPackets.Installed(offer.id(), fixture.stopped(4, 5, 2)),
			now + 3);
		fixture.coordinator.receive(CHILD, new HandoverPackets.Ready(offer.id(), fixture.boundary(4, 2)),
			now + 4);

		helper.assertTrue(fixture.ownership().owner().equals(SERVER),
			"an abort and a commit must not both succeed, got " + fixture.ownership());
		helper.assertTrue(fixture.kinds(CHILD).stream().noneMatch(kind -> kind.equals("commit")),
			"an aborted attempt must never commit, got " + fixture.kinds(CHILD));
		helper.succeed();
	}

	@GameTest
	public void anUnconfirmedAbortIsResentEveryTwentyTicks(GameTestHelper helper) {
		var fixture = new Fixture(helper);
		long now = helper.getLevel().getServer().getTickCount();
		var started = fixture.coordinator.begin(fixture.unit, SERVER, CHILD, now);
		helper.assertTrue(started.isPresent(), "the attempt must be accepted");
		var offer = started.get();
		fixture.coordinator.receive(CHILD, new HandoverPackets.Ready(offer.id(), fixture.boundary(4, 2)),
			now + 1);
		helper.assertTrue(fixture.coordinator.abort(offer.id(), now + 2), "the attempt must abort");
		helper.assertTrue(fixture.kinds(SERVER).equals(List.of("offer", "stop", "abort")),
			"the abort must reach the stopped source, got " + fixture.kinds(SERVER));
		helper.assertTrue(fixture.coordinator.pendingAborts().size() == 1,
			"an abort the old owner has not confirmed must stay pending");

		fixture.coordinator.expire(now + 2 + HandoverCoordinator.ABORT_RETRY_TICKS - 1);
		helper.assertTrue(fixture.kinds(SERVER).equals(List.of("offer", "stop", "abort")),
			"the abort must not be re-sent before its retry tick, got " + fixture.kinds(SERVER));

		fixture.coordinator.expire(now + 2 + HandoverCoordinator.ABORT_RETRY_TICKS);
		helper.assertTrue(fixture.kinds(SERVER).equals(List.of("offer", "stop", "abort", "abort")),
			"the unconfirmed abort must be re-sent on its retry tick, got " + fixture.kinds(SERVER));

		fixture.coordinator.receive(CHILD, new HandoverPackets.AbortApplied(offer.id()), now + 30);
		helper.assertTrue(fixture.coordinator.pendingAborts().size() == 1,
			"a confirmation from the destination must not confirm the source's abort");

		fixture.coordinator.receive(SERVER, new HandoverPackets.AbortApplied(offer.id()), now + 31);
		helper.assertTrue(fixture.coordinator.pendingAborts().isEmpty(),
			"the old owner's confirmation must end the retries");
		helper.succeed();
	}

	/**
	 * The retry is a cadence, not one repeat: an abort the old owner has still not confirmed is re-sent again a full
	 * {@link HandoverCoordinator#ABORT_RETRY_TICKS} later, and a confirmation ends the cadence for good.
	 */
	@GameTest
	public void anUnconfirmedAbortKeepsResendingEveryTwentyTicks(GameTestHelper helper) {
		var fixture = new Fixture(helper);
		long now = helper.getLevel().getServer().getTickCount();
		var started = fixture.coordinator.begin(fixture.unit, SERVER, CHILD, now);
		helper.assertTrue(started.isPresent(), "the attempt must be accepted");
		var offer = started.get();
		fixture.coordinator.receive(CHILD, new HandoverPackets.Ready(offer.id(), fixture.boundary(4, 2)),
			now + 1);
		helper.assertTrue(fixture.coordinator.abort(offer.id(), now + 2), "the attempt must abort");
		// handover.md fixes the cadence at 20 real-server ticks, so this pins the number and not just the spacing.
		long aborted = now + 2;
		long firstRetry = aborted + RETRY_TICKS;
		long secondRetry = firstRetry + RETRY_TICKS;

		fixture.coordinator.expire(firstRetry);
		helper.assertTrue(fixture.kinds(SERVER).equals(List.of("offer", "stop", "abort", "abort")),
			"the abort must be re-sent on its first retry tick, got " + fixture.kinds(SERVER));

		fixture.coordinator.expire(secondRetry - 1);
		helper.assertTrue(fixture.kinds(SERVER).size() == 4,
			"the second retry must not arrive before its own tick, got " + fixture.kinds(SERVER));

		fixture.coordinator.expire(secondRetry);
		helper.assertTrue(fixture.kinds(SERVER).equals(List.of("offer", "stop", "abort", "abort", "abort")),
			"an abort still unconfirmed must be re-sent again a full interval later, got "
				+ fixture.kinds(SERVER));

		fixture.coordinator.receive(SERVER, new HandoverPackets.AbortApplied(offer.id()), secondRetry + 1);
		fixture.coordinator.expire(secondRetry + RETRY_TICKS);
		helper.assertTrue(fixture.kinds(SERVER).size() == 5,
			"a confirmed abort must never be re-sent again, got " + fixture.kinds(SERVER));
		helper.succeed();
	}

	@GameTest
	public void everyHandoverPayloadSurvivesTheHandoverFrame(GameTestHelper helper) {
		var fixture = new Fixture(helper);
		var other = new ChunkPos(fixture.chunk.x() + 1, fixture.chunk.z());
		var unit = new TransferUnit(fixture.dimension, Set.of(fixture.chunk, other));
		var generations = Map.of(fixture.chunk, 0L, other, 2L);
		var boundary = new HandoverPackets.Boundary(Map.of(fixture.chunk, new HandoverPackets.Frontier(7, 3), other,
			new HandoverPackets.Frontier(8, 4)));
		var state = new HandoverPackets.FinalState(Map.of(fixture.chunk, 7L, other, 8L), boundary, STATE);
		List<CustomPacketPayload> payloads = List.of(
			new HandoverPackets.Offer(1L, unit, HandoverPackets.OwnerRef.REAL_SERVER,
				new HandoverPackets.OwnerRef(SESSION), generations),
			new HandoverPackets.Ready(1L, boundary),
			new HandoverPackets.Stop(1L, unit),
			new HandoverPackets.FinalMarker(1L, state),
			new HandoverPackets.Installed(1L, state),
			new HandoverPackets.Commit(1L, new HandoverPackets.OwnerRef(SESSION), 3L),
			new HandoverPackets.Abort(1L, true, state),
			new HandoverPackets.AbortApplied(1L));

		for (var payload : payloads) {
			var decoded = HandoverRelay.payload(HandoverRelay.frame(payload));
			helper.assertTrue(decoded.equals(payload),
				"the framed " + Fixture.kind(payload) + " must decode back to itself, got " + decoded);
		}
		var framed = HandoverRelay.frame(payloads.get(1));
		var withTrailingByte = java.util.Arrays.copyOf(framed, framed.length + 1);
		boolean refused = false;
		try {
			HandoverRelay.payload(withTrailingByte);
		} catch (IllegalArgumentException expected) {
			refused = true;
		}
		helper.assertTrue(refused, "a frame with trailing bytes must be refused whole");
		helper.succeed();
	}

	@GameTest
	public void aChildOwnsAUnitOnlyFromItsOwnCommit(GameTestHelper helper) {
		var fixture = new Fixture(helper);
		var retained = new ArrayList<TransferUnit>();
		var released = new ArrayList<TransferUnit>();
		var ownership = new SubServerOwnership(new SubServerOwnership.Tickets() {
			@Override
			public void retain(TransferUnit unit) {
				retained.add(unit);
			}

			@Override
			public void release(TransferUnit unit) {
				released.add(unit);
			}
		});

		helper.assertFalse(ownership.committed(1L, new HandoverPackets.OwnerRef(SESSION), 1L),
			"a commit before this child was told its session must be refused");
		helper.assertTrue(ownership.stopped(1L, fixture.unit), "the stop must be remembered for its commit");
		helper.assertTrue(ownership.generation(fixture.unit).isEmpty(),
			"a stopped unit is not owned before its commit");
		helper.assertTrue(ownership.session(SESSION), "the accepted session must be recordable");
		helper.assertFalse(ownership.committed(2L, new HandoverPackets.OwnerRef(SESSION), 1L),
			"a commit for an attempt this child was never stopped for must be refused");

		helper.assertTrue(ownership.committed(1L, new HandoverPackets.OwnerRef(SESSION), 4L),
			"the commit naming this child's session must be accepted");
		helper.assertTrue(ownership.generation(fixture.unit).orElse(-1L) == 4L,
			"the unit must be owned at the generation the commit names, got "
				+ ownership.generation(fixture.unit));
		helper.assertTrue(retained.equals(List.of(fixture.unit)), "the committed unit's chunks must be retained");

		helper.assertTrue(ownership.stopped(3L, fixture.unit), "a hand-back stop must be remembered");
		helper.assertTrue(ownership.committed(3L, HandoverPackets.OwnerRef.REAL_SERVER, 5L),
			"a commit naming the real server must end this child's ownership");
		helper.assertTrue(ownership.units().isEmpty(), "the child must own nothing after the hand-back");
		helper.assertTrue(released.equals(List.of(fixture.unit)), "the handed-back unit's chunks must be released");
		helper.succeed();
	}
}
