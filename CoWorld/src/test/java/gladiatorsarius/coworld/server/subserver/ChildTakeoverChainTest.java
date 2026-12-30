package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.client.deltasync.RelayedCycleApplier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Boundary;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Change;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.handover.HandoverRelay;
import gladiatorsarius.coworld.common.hash.PlainSlotState;
import gladiatorsarius.coworld.common.hash.ResidentChangeRecord;
import gladiatorsarius.coworld.common.protocol.CyclePackets.Cycle;
import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.handover.HandoverCoordinator;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The child's half of one handover, from the offer to the commit, driven in isolation.
 *
 * <p>The other proof of this lane runs the whole client chain in a client game test; this one takes the real server's
 * coordinator and the child's own books and lets them talk, with nothing else in the way. Every message crosses the
 * loopback link's own frame format, so the wire is the one the game uses, and each phase is answered by the class the
 * child runs in production: {@link SubServerOffers} authorizes the preparation, {@link SubServerDestination} decides
 * readiness and attests the installation, {@link SubServerCatchUp} carries the source's results, and
 * {@link SubServerOwnership} takes the unit at the commit.
 *
 * <p>What it cannot show is a chunk ticking: the level is the game's, so the last step of the takeover - the unit this
 * child now simulates - is the retained ticket the commit takes, and the game test that owns a real level proves the
 * simulation.
 */
class ChildTakeoverChainTest {
	private static final Identifier OVERWORLD = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final String OVERWORLD_ID = "minecraft:overworld";
	private static final ChunkPos CHUNK = new ChunkPos(2, 3);
	private static final TransferUnit UNIT = new TransferUnit(OVERWORLD, Set.of(CHUNK));
	private static final UUID SESSION = new UUID(0L, 9L);
	private static final UUID STATE = new UUID(0L, 5L);
	private static final UUID HISTORY = new UUID(0L, 7L);
	private static final Chunk CYCLE_CHUNK = new Chunk(OVERWORLD_ID, CHUNK.x(), CHUNK.z());
	private static final BlockPos SLOT = new BlockPos(CHUNK.x() * 16 + 1, 70, CHUNK.z() * 16 + 2);
	private static final String DIGEST = "a".repeat(64);
	/** The tick the source stopped at: readiness landed at 4, and the source froze on the next completed one. */
	private static final long STOP_TICK = 4L;
	/** The generation the offer names for a chunk the real server has always owned. */
	private static final long SOURCE_GENERATION = 0L;
	private static final long TIMEOUT = 100L;
	private static final OwnershipLedger.Owner SERVER = OwnershipLedger.RealServer.INSTANCE;
	private static final OwnershipLedger.Owner CLIENT = new OwnershipLedger.SubServer(SESSION);

	private final OwnershipLedger ledger = new OwnershipLedger(TIMEOUT);
	private final Map<OwnershipLedger.Owner, HandoverCoordinator.Peer> peers = new HashMap<>();
	private final Map<OwnershipLedger.Owner, List<CustomPacketPayload>> received = new HashMap<>();
	private long now = 1L;

	/** What the real server's own simulation, as the source, was told and said back. */
	private final List<CustomPacketPayload> source = new ArrayList<>();
	private final Child child = new Child();
	private final HandoverCoordinator coordinator =
		new HandoverCoordinator(ledger, offer -> true, peers::get);

	{
		peers.put(SERVER, payload -> {
			source.add(payload);
			received.computeIfAbsent(SERVER, key -> new ArrayList<>()).add(payload);
		});
		peers.put(CLIENT, payload -> child.deliver(HandoverRelay.frame(payload)));
		child.ownership.session(SESSION);
	}

	@Test
	void theTakeoverCommitsTheUnitToAChildThatAlreadyHoldsTheStoppedState() {
		OwnershipLedger.Offer offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();

		child.install(SOURCE_GENERATION, STOP_TICK, 2L);

		assertInstanceOf(HandoverPackets.Ready.class, child.lastSent(), "the install is what answers readiness");
		assertInstanceOf(HandoverPackets.Stop.class, source.get(1),
			"readiness is answered with the stop, sent to the source");
		// The source's results reach this child before the marker does: the destination followed the cycles the client
		// relayed while the source was still ticking.
		child.tail(cycle(1L, STOP_TICK + 1, 3L));

		coordinator.receive(SERVER, new HandoverPackets.FinalMarker(offer.id(), stoppedState()), now++);
		child.tail();

		assertInstanceOf(HandoverPackets.Installed.class, child.lastSent(),
			"the installation is attested once this child holds the frontier the marker names");
		assertEquals(CLIENT, ledger.ownership(OVERWORLD, CHUNK).owner(), "the coordinator commits on that answer");
		assertEquals(OptionalLong.of(ledger.ownership(OVERWORLD, CHUNK).generation()),
			child.ownership.generationOf(OVERWORLD, CHUNK), "the child owns the unit at the committed generation");
		assertEquals(List.of(UNIT), child.retained, "and holds its chunks, which is what keeps them simulating");
		assertFalse(child.destination.holding(offer.id()), "the attempt is over, so nothing is owed for it");
	}

	@Test
	void theChildAttestsOnceTheSourcesResultsArriveAfterTheMarker() {
		OwnershipLedger.Offer offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		child.install(SOURCE_GENERATION, STOP_TICK, 2L);

		coordinator.receive(SERVER, new HandoverPackets.FinalMarker(offer.id(), stoppedState()), now++);
		child.tail();

		assertTrue(child.sent().stream().noneMatch(HandoverPackets.Installed.class::isInstance),
			"the state the marker names is not here yet, so there is nothing to attest");
		assertEquals(SERVER, ledger.ownership(OVERWORLD, CHUNK).owner(), "and nothing is committed");

		// The results arrive one tail later. The child still holds the attempt and owes the attestation, so this tail
		// answers it instead of leaving the coordinator to time the attempt out.
		child.tail(cycle(1L, STOP_TICK + 1, 3L));

		assertEquals(Optional.of(new SubServerCatchUp.Reached(STOP_TICK + 1, 3L)),
			child.catchUp.reached(OVERWORLD, CHUNK),
			"the source's results moved this child's frontier to the boundary the marker names");
		assertEquals(List.of("Ready", "Installed"),
			child.sent().stream().map(sent -> sent.getClass().getSimpleName()).toList(),
			"so the tail that holds the state answers the installation");
		assertEquals(CLIENT, ledger.ownership(OVERWORLD, CHUNK).owner());
	}

	@Test
	void theCommitIsWhatLoadsTheUnitAndStartsItSimulating() {
		OwnershipLedger.Offer offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		child.install(SOURCE_GENERATION, STOP_TICK, 2L);
		child.tail(cycle(1L, STOP_TICK + 1, 3L));

		assertTrue(child.retained.isEmpty(), "preparation loads nothing: readiness is not ownership");
		assertEquals(1, child.sent().size(), "the child answered readiness and nothing else yet");

		coordinator.receive(SERVER, new HandoverPackets.FinalMarker(offer.id(), stoppedState()), now++);
		child.tail();

		assertEquals(List.of(UNIT), child.retained, "the commit is what loads the unit and keeps it ticking");
		assertEquals(OptionalLong.of(ledger.ownership(OVERWORLD, CHUNK).generation()),
			child.ownership.generationOf(OVERWORLD, CHUNK));
	}

	@Test
	void anAbortReleasesTheHoldTheChildTookForTheAttempt() {
		OwnershipLedger.Offer offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();
		child.install(SOURCE_GENERATION, STOP_TICK, 2L);
		assertTrue(child.destination.holding(offer.id()));

		assertTrue(coordinator.abort(offer.id(), now++));

		assertFalse(child.destination.holding(offer.id()), "the destination hold is released");
		assertTrue(child.ownership.units().isEmpty(), "and the unit it prepared is not owned");
		assertEquals(SubServerOffers.Verdict.UNKNOWN_ATTEMPT,
			child.offers.authorize(SESSION, offer.id(), CHUNK, SOURCE_GENERATION),
			"an aborted attempt authorizes nothing afterwards");
		assertTrue(child.retained.isEmpty(), "nothing was loaded, so nothing is left running");
		assertFalse(child.destination.finalState(offer.id(), stoppedState()),
			"a marker that arrives after the abort attests nothing");

		coordinator.receive(SERVER, new HandoverPackets.AbortApplied(offer.id()), now++);
		assertEquals(SERVER, ledger.ownership(OVERWORLD, CHUNK).owner(), "the old owner keeps the unit");
	}

	/**
	 * The child, as the link reader and the tick tail drive it: the production books, in the order the agent puts them
	 * in, with nothing of the agent's own state. A message arrives on the reader and is answered at a tail.
	 */
	private final class Child {
		private final SubServerOffers offers = new SubServerOffers();
		private final SubServerDestination destination = new SubServerDestination();
		private final SubServerCatchUp catchUp = new SubServerCatchUp();
		private final List<TransferUnit> retained = new ArrayList<>();
		private final List<CustomPacketPayload> sent = new ArrayList<>();
		private final SubServerOwnership ownership = new SubServerOwnership(new SubServerOwnership.Tickets() {
			@Override
			public void retain(TransferUnit unit) {
				retained.add(unit);
			}

			@Override
			public void release(TransferUnit unit) {
				retained.remove(unit);
			}
		});
		/** One frame off the link, handled the way the child's reader handles it. */
		void deliver(byte[] frame) {
			switch (HandoverRelay.payload(frame)) {
				case HandoverPackets.Offer offer -> {
					offers.offer(offer, ownership.session().orElse(null));
					destination.offer(offer, ownership.session().orElse(null));
				}
				case HandoverPackets.Stop stop -> {
					// The stop names the unit for this attempt, which is what the commit later turns into ownership.
					ownership.stopped(stop.attemptId(), stop.unit());
					offers.retire(stop.attemptId());
				}
				case HandoverPackets.FinalMarker finalMarker ->
					destination.finalState(finalMarker.attemptId(), finalMarker.state());
				case HandoverPackets.Commit commit -> {
					// A destination child never sees the stop, so the unit is the one its offer named.
					ownership.committed(commit.attemptId(), offers.offered(commit.attemptId()).orElse(null),
						commit.owner(), commit.generation());
					offers.retire(commit.attemptId());
					destination.forget(commit.attemptId());
				}
				case HandoverPackets.Abort abort -> {
					ownership.aborted(abort.attemptId());
					offers.retire(abort.attemptId());
					destination.forget(abort.attemptId());
				}
				default -> {
				}
			}
		}

		/**
		 * One member of the offered unit is installed, which is what the child reports at the tail it landed on: the
		 * offer authorizes it, and the boundary the install anchored the chunk to is what readiness names.
		 */
		void install(long generation, long completedTick, long version) {
			OptionalLong attempt = offers.authorizedAttempt(ownership.session().orElseThrow(), CHUNK, generation);
			if (attempt.isEmpty()) return;
			destination.memberInstalled(attempt.getAsLong(), OVERWORLD, CHUNK, generation, completedTick, version)
				.ifPresent(this::send);
		}

		/** One paused tail: the relayed results land, and every installation this child owes is attested. */
		void tail(Cycle... cycles) {
			for (Cycle cycle : cycles) {
				catchUp.apply(cycle, SLOTS);
			}
			// The answers are asked for at every tail, not only at the one a marker arrived on: the state a marker
			// names travels its own way and can land a tail later.
			for (var installed : destination.attest(this::reached)) {
				send(installed);
			}
		}

		/** Where this child's copy of the member stands: only what it has applied counts. */
		private HandoverPackets.Frontier reached(Identifier dimension, ChunkPos member) {
			return catchUp.reached(dimension, member)
				.map(reached -> new HandoverPackets.Frontier(reached.completedTick(), reached.version()))
				.orElse(null);
		}

		/** One answer up the link, framed and decoded the way the client relays it to the real server. */
		private void send(CustomPacketPayload payload) {
			sent.add(payload);
			coordinator.receive(CLIENT, HandoverRelay.payload(HandoverRelay.frame(payload)), now++);
		}

		List<CustomPacketPayload> sent() {
			return sent;
		}

		CustomPacketPayload lastSent() {
			return sent.isEmpty() ? null : sent.getLast();
		}
	}

	/** Every record this child writes lands: the level is the game's, and this proves the bookkeeping, not the write. */
	private static final RelayedCycleApplier.Slots SLOTS = (chunk, position, from, to) -> true;

	/** One completed cycle the client relayed: the source's frontier for the chunk, and one record it applied. */
	private static Cycle cycle(long sequence, long tick, long version) {
		return new Cycle(sequence,
			Map.of(new History(OVERWORLD_ID, HISTORY),
				new Frontier(0, tick, Map.of(CYCLE_CHUNK, new Boundary(version, 0)), Set.of())),
			Map.of(CYCLE_CHUNK, new Change(CYCLE_CHUNK, 0, tick, version - 1, payload())));
	}

	private static byte[] payload() {
		return ResidentChangeRecord.encode(new ResidentChangeRecord.Payload(SLOT,
			new PlainSlotState("minecraft:stone"), new PlainSlotState("minecraft:andesite"), DIGEST));
	}

	/** The state the source stopped at: the tick each member reached, and the boundary one tick past it. */
	private static HandoverPackets.FinalState stoppedState() {
		return new HandoverPackets.FinalState(Map.of(CHUNK, STOP_TICK),
			new HandoverPackets.Boundary(Map.of(CHUNK,
				new HandoverPackets.Frontier(STOP_TICK + 1, STOP_TICK - 1))), STATE);
	}

	@Test
	void theChildRefusesAnInstallNoOfferAuthorizes() {
		OwnershipLedger.Offer offer = coordinator.begin(UNIT, SERVER, CLIENT, 0L).orElseThrow();

		child.install(SOURCE_GENERATION + 1, STOP_TICK, 2L);

		assertTrue(child.sent().isEmpty(), "a generation the offer did not name attests nothing");
		assertTrue(child.destination.holding(offer.id()), "the attempt is still held, it just has no member yet");
		assertEquals(SubServerOffers.Verdict.GENERATION_MISMATCH,
			child.offers.authorize(SESSION, offer.id(), CHUNK, SOURCE_GENERATION + 1));
	}
}
