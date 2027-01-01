package gladiatorsarius.coworld.server.handover;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

/**
 * The seam's own decisions: what it writes when, and which of the destination's two attestations a write earns. The
 * write itself is a real level's business and is proven in game by {@code HandBackInstallGameTest}; here the member is
 * a script, so the queue, the verification retry, the two attestations and the forget path are what is under test.
 */
class HandBackInstallsTest {
	private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
	private static final ChunkPos WEST = new ChunkPos(-1, 3);
	private static final ChunkPos EAST = new ChunkPos(0, 3);
	private static final TransferUnit UNIT = new TransferUnit(WORLD, Set.of(WEST, EAST));
	private static final UUID SESSION = new UUID(0, 1);

	private final List<CustomPacketPayload> sent = new ArrayList<>();
	private final LocalDestination destination = new LocalDestination(sent::add);
	private final ScriptedMember member = new ScriptedMember();
	/** The attempt's own offer timeout, which is what the seam takes its wait for a chunk's entities from. */
	private static final int OFFER_TIMEOUT_TICKS = 100;
	private final HandBackInstalls seam = new HandBackInstalls(destination, member, OFFER_TIMEOUT_TICKS);

	@Test
	void readinessWaitsForEveryMemberOfTheUnit() {
		held(7);
		assertTrue(seam.accept(offer(7), state(WEST, 40, 20)));

		seam.tick();
		assertEquals(List.of(WEST), member.written(), "the tail writes the member that arrived");
		assertTrue(sent.isEmpty(), "one member is not readiness for the unit");

		seam.accept(offer(7), state(EAST, 41, 21));
		seam.tick();

		assertEquals(1, sent.size());
		var ready = (HandoverPackets.Ready) sent.getFirst();
		assertEquals(Map.of(WEST, new HandoverPackets.Frontier(40, 20), EAST, new HandoverPackets.Frontier(41, 21)),
			ready.installed().chunks());
	}

	@Test
	void aDeferredWriteIsVerifiedAtALaterTail() {
		held(7);
		member.defer(WEST);
		seam.accept(offer(7), state(WEST, 40, 20));
		seam.accept(offer(7), state(EAST, 40, 20));

		seam.tick();
		assertEquals(List.of(WEST, EAST), member.written());
		assertTrue(member.verified().isEmpty(), "nothing is verified at the tail that wrote it");
		assertTrue(sent.isEmpty(), "a deferred write is not an installation");

		seam.tick();
		assertEquals(List.of(WEST), member.verified(), "the deferred member is verified at the next tail");
		assertEquals(1, sent.size(), "the verified member is readiness with the other one");
	}

	@Test
	void aMemberAtTheStoppedTickIsTheInstallation() {
		held(7);
		seam.accept(offer(7), state(WEST, 40, 20));
		seam.accept(offer(7), state(EAST, 40, 20));
		seam.tick();
		assertEquals(1, sent.size(), "readiness at the prepared boundary");

		var stopped = finalState(45);
		assertTrue(destination.accept(new HandoverPackets.FinalMarker(7, stopped)));

		seam.accept(offer(7), state(WEST, 45, 21));
		seam.accept(offer(7), state(EAST, 45, 21));
		seam.tick();

		assertEquals(2, sent.size());
		assertEquals(stopped, ((HandoverPackets.Installed) sent.get(1)).state(),
			"the installation carries the numbers the marker named");
	}

	@Test
	void aFinalStateThatLandedBeforeTheMarkerIsAttestedWhenTheMarkerArrives() {
		held(7);
		seam.accept(offer(7), state(WEST, 45, 21));
		seam.accept(offer(7), state(EAST, 45, 21));
		seam.tick();
		assertEquals(1, sent.size(), "readiness, at the boundary that happened to be the stop");

		var stopped = finalState(45);
		assertTrue(destination.accept(new HandoverPackets.FinalMarker(7, stopped)));
		assertEquals(1, sent.size(), "holding the marker attests nothing by itself");

		seam.stopped(7);

		assertEquals(2, sent.size());
		assertEquals(stopped, ((HandoverPackets.Installed) sent.get(1)).state());
	}

	@Test
	void aRefusedWriteAttestsNothing() {
		held(7);
		member.refuse(WEST);
		seam.accept(offer(7), state(WEST, 40, 20));

		seam.tick();

		assertTrue(sent.isEmpty());
		assertEquals(0, seam.waiting(), "a refused member is dropped rather than retried");
	}

	@Test
	void aWriteThatWaitsForItsChunksEntitiesIsOfferedAgain() {
		held(7);
		member.waitForEntities(WEST, 2);
		seam.accept(offer(7), state(WEST, 40, 20));

		seam.tick();
		assertEquals(1, seam.waiting(), "a write that waited for the chunk's entities stays queued");
		assertTrue(sent.isEmpty(), "and attests nothing");

		seam.tick();
		assertEquals(1, seam.waiting());

		seam.tick();
		assertEquals(0, seam.waiting(), "the member is written once its chunk holds its own entities");
		assertEquals(List.of(WEST, WEST, WEST), member.written(), "the write is offered once per tail it waited");
		assertTrue(sent.isEmpty(), "one member is still not readiness for the unit");
	}

	@Test
	void aChunkThatNeverLoadsItsEntitiesIsAbandoned() {
		held(7);
		member.neverLoadsEntities(WEST);
		seam.accept(offer(7), state(WEST, 40, 20));

		for (int tail = 0; tail < OFFER_TIMEOUT_TICKS + 2; tail++) {
			seam.tick();
		}

		assertEquals(0, seam.waiting(), "a chunk that never loads its entities is dropped, not cycled forever");
		assertTrue(sent.isEmpty(), "nothing is attested for a member that never wrote");
		int offered = member.written().size();
		assertTrue(offered <= OFFER_TIMEOUT_TICKS, "the wait for the entities is bounded by the offer timeout");
		seam.tick();
		assertEquals(offered, member.written().size(), "a member past its bound is not offered again");
	}

	@Test
	void aNewerStateDropsAnOlderQueuedOne() {
		held(7);
		seam.accept(offer(7), state(WEST, 40, 20));
		seam.accept(offer(7), state(WEST, 45, 21));

		seam.tick();

		assertEquals(List.of(45L), member.writtenTicks(),
			"the queued preparation was dropped rather than written before the final state");
	}

	@Test
	void anOlderStateIsNotWrittenAfterANewerOneLanded() {
		held(7);
		// The final state arrives first and lands, then the preparation it replaces arrives: writing it would put the
		// chunk back to the state the source has left.
		seam.accept(offer(7), state(WEST, 45, 21));
		seam.accept(offer(7), state(WEST, 40, 20));

		seam.tick();
		assertEquals(List.of(45L), member.writtenTicks(), "the newer state landed");

		seam.tick();
		assertEquals(List.of(45L), member.writtenTicks(), "a state older than one that landed is not written");
	}

	@Test
	void aPreparationThatDeferredIsNotWrittenAfterTheFinalStateLands() {
		held(7);
		member.waitForEntities(WEST, 1);
		// The preparation carries members and its chunk's entities are not loaded, so it waits; the final state arrives
		// while it waits, carries none, and lands.
		seam.accept(offer(7), state(WEST, 40, 20));
		seam.tick();
		assertEquals(List.of(40L), member.writtenTicks(), "the preparation waited for its chunk's entities");

		seam.accept(offer(7), state(WEST, 45, 21));
		seam.tick();
		assertEquals(List.of(40L, 45L), member.writtenTicks(), "the final state landed");

		seam.tick();
		assertEquals(List.of(40L, 45L), member.writtenTicks(), "the preparation is not written afterwards");
	}

	@Test
	void anOlderStateIsNotWrittenOverOneWaitingForItsLight() {
		held(7);
		// The newer state writes and the engine has yet to publish its light, so it is not in `installed`.
		member.neverPublishes(WEST);
		seam.accept(offer(7), state(WEST, 45, 21));
		seam.tick();
		assertEquals(List.of(45L), member.writtenTicks());

		// A stale state accepted while the newer one waits: the intake gate only moves on commit, so it reaches the seam.
		seam.accept(offer(7), state(WEST, 40, 20));
		seam.tick();

		assertEquals(List.of(45L), member.writtenTicks(), "a state older than the one written is not written over it");
	}

	@Test
	void aNewerStateLandsAfterAnOlderOneThatWasWritten() {
		held(7);
		// The ordinary flow, and the direction both ordering rules must not block: the preparation lands, then the final
		// state lands after it.
		seam.accept(offer(7), state(WEST, 40, 20));
		seam.tick();
		seam.accept(offer(7), state(WEST, 45, 21));
		seam.tick();

		assertEquals(List.of(40L, 45L), member.writtenTicks(), "the newer state is written after the older one");
	}

	@Test
	void aLowerVersionOfTheSameTickIsTheOlderState() {
		held(7);
		seam.accept(offer(7), state(WEST, 45, 21));
		seam.accept(offer(7), state(WEST, 45, 20));

		seam.tick();

		assertEquals(List.of(21L), member.writtenVersions(),
			"the same tick at a lower version is the older state, by the intake gate's own order");
	}

	@Test
	void aMemberThatNeverVerifiesIsAbandoned() {
		held(7);
		member.neverPublishes(WEST);
		seam.accept(offer(7), state(WEST, 40, 20));

		for (int tail = 0; tail < HandBackInstalls.MAX_VERIFY_ATTEMPTS + 2; tail++) {
			seam.tick();
		}

		assertTrue(sent.isEmpty(), "a light that never publishes is never attested");
		int verified = member.verified().size();
		assertTrue(verified <= HandBackInstalls.MAX_VERIFY_ATTEMPTS, "the wait for a publication is bounded");
		seam.tick();
		assertEquals(verified, member.verified().size(), "a member past its bound is not verified again");
	}

	@Test
	void forgettingAnAttemptDropsWhatItHeld() {
		held(7);
		seam.accept(offer(7), state(WEST, 40, 20));
		assertEquals(1, seam.waiting());

		seam.forget(7);
		assertEquals(0, seam.waiting());

		seam.tick();
		assertTrue(member.written().isEmpty(), "a forgotten member is never written");
		assertTrue(sent.isEmpty(), "a forgotten member attests nothing");
	}

	@Test
	void aMemberIsNotWrittenAfterItsAttemptEnded() {
		held(7);
		seam.accept(offer(7), state(WEST, 40, 20));
		// The attempt commits before the tail that would write it, which drops it from the destination: the member is
		// that of a dead attempt and installing it would write state nobody owns.
		assertTrue(destination.accept(new HandoverPackets.Commit(7, HandoverPackets.OwnerRef.REAL_SERVER, 2)));

		seam.tick();

		assertTrue(member.written().isEmpty(), "the write reads the attempt's liveness at the tail");
		assertTrue(sent.isEmpty());
	}

	@Test
	void aCommitLeavesNothingBehind() {
		held(7);
		seam.accept(offer(7), state(WEST, 40, 20));
		seam.accept(offer(7), state(EAST, 40, 20));
		seam.tick();
		var stopped = finalState(45);
		destination.accept(new HandoverPackets.FinalMarker(7, stopped));
		seam.accept(offer(7), state(WEST, 45, 21));
		seam.accept(offer(7), state(EAST, 45, 21));
		seam.tick();
		assertEquals(2, sent.size(), "readiness and the installation");

		// What the wiring does when the commit arrives: the attempt is over for the seam whatever the destination still
		// holds, which is nothing after its own installation attestation.
		seam.forget(7);

		assertEquals(0, seam.waiting());
		seam.tick();
		assertEquals(2, sent.size(), "a forgotten attempt attests nothing more");
		assertEquals(List.of(WEST, EAST, WEST, EAST), member.written(), "and writes nothing more");
	}

	/** The destination holds the attempt, which every attestation requires. */
	private void held(long attemptId) {
		assertTrue(destination.accept(new HandoverPackets.Offer(attemptId, UNIT,
			new HandoverPackets.OwnerRef(SESSION), HandoverPackets.OwnerRef.REAL_SERVER,
			Map.of(WEST, 1L, EAST, 1L))));
	}

	private static OwnershipLedger.Offer offer(long attemptId) {
		return new OwnershipLedger.Offer(attemptId, UNIT, new OwnershipLedger.SubServer(SESSION),
			OwnershipLedger.RealServer.INSTANCE, Map.of(WEST, 1L, EAST, 1L), 0L);
	}

	private static HandBackSnapshotAssembly.Assembled state(ChunkPos chunk, long completedTick, long version) {
		return new HandBackSnapshotAssembly.Assembled(7L, WORLD, chunk, completedTick, version, 1L, new byte[]{1});
	}

	private static HandoverPackets.FinalState finalState(long tick) {
		return new HandoverPackets.FinalState(Map.of(WEST, tick, EAST, tick),
			new HandoverPackets.Boundary(Map.of(WEST, new HandoverPackets.Frontier(tick + 1, 21),
				EAST, new HandoverPackets.Frontier(tick + 1, 21))), new UUID(0, 9));
	}

	/**
	 * A member write that does what the test needs it to: land, defer until a later verification, refuse, or never
	 * verify at all.
	 */
	private static final class ScriptedMember implements HandBackInstalls.Member {
		private final List<ChunkPos> written = new ArrayList<>();
		/** The completed tick of each state a write was attempted for, in order. */
		private final List<Long> writtenTicks = new ArrayList<>();
		/** The version of each state a write was attempted for, in order. */
		private final List<Long> writtenVersions = new ArrayList<>();
		private final List<ChunkPos> verified = new ArrayList<>();
		private final Set<ChunkPos> refused = new java.util.LinkedHashSet<>();
		private final Set<ChunkPos> deferred = new java.util.LinkedHashSet<>();
		private final Set<ChunkPos> never = new java.util.LinkedHashSet<>();
		/** How many tails each chunk's own entities are still on their way into the level for. */
		private final Map<ChunkPos, Integer> entityWait = new java.util.LinkedHashMap<>();

		private void refuse(ChunkPos chunk) {
			refused.add(chunk);
		}

		private void defer(ChunkPos chunk) {
			deferred.add(chunk);
		}

		/** The chunk's own entities arrive after this many tails, so the first that many writes are deferred. */
		private void waitForEntities(ChunkPos chunk, int tails) {
			entityWait.put(chunk, tails);
		}

		/** The chunk's own entities never arrive, which is the bound rather than the ordinary case. */
		private void neverLoadsEntities(ChunkPos chunk) {
			entityWait.put(chunk, Integer.MAX_VALUE);
		}

		private void neverPublishes(ChunkPos chunk) {
			deferred.add(chunk);
			never.add(chunk);
		}

		private List<ChunkPos> written() {
			return written;
		}

		private List<Long> writtenTicks() {
			return writtenTicks;
		}

		private List<Long> writtenVersions() {
			return writtenVersions;
		}

		private List<ChunkPos> verified() {
			return verified;
		}

		@Override
		public HandBackMemberInstall.Result install(Identifier dimension, HandBackSnapshotAssembly.Assembled state) {
			written.add(state.chunk());
			writtenTicks.add(state.completedTick());
			writtenVersions.add(state.version());
			var stillWaiting = entityWait.getOrDefault(state.chunk(), 0);
			if (stillWaiting > 0) {
				entityWait.put(state.chunk(), stillWaiting - 1);
				return new HandBackMemberInstall.Result(HandBackMemberInstall.Outcome.DEFERRED, null,
					"the chunk's own entities are not loaded");
			}
			if (refused.contains(state.chunk())) {
				return new HandBackMemberInstall.Result(HandBackMemberInstall.Outcome.NOT_RESIDENT, null, "test");
			}
			if (deferred.contains(state.chunk())) {
				return new HandBackMemberInstall.Result(HandBackMemberInstall.Outcome.PENDING_VERIFICATION,
					frontier(state), null);
			}
			return new HandBackMemberInstall.Result(HandBackMemberInstall.Outcome.INSTALLED, frontier(state), null);
		}

		@Override
		public HandBackMemberInstall.Result verify(Identifier dimension, HandBackSnapshotAssembly.Assembled state) {
			verified.add(state.chunk());
			if (never.contains(state.chunk())) {
				return new HandBackMemberInstall.Result(HandBackMemberInstall.Outcome.PENDING_VERIFICATION, null,
					null);
			}
			return new HandBackMemberInstall.Result(HandBackMemberInstall.Outcome.INSTALLED, frontier(state), null);
		}

		private static HandoverPackets.Frontier frontier(HandBackSnapshotAssembly.Assembled state) {
			return new HandoverPackets.Frontier(state.completedTick(), state.version());
		}
	}
}
