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
	private final HandBackInstalls seam = new HandBackInstalls(destination, member);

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
		private final List<ChunkPos> verified = new ArrayList<>();
		private final Set<ChunkPos> refused = new java.util.LinkedHashSet<>();
		private final Set<ChunkPos> deferred = new java.util.LinkedHashSet<>();
		private final Set<ChunkPos> never = new java.util.LinkedHashSet<>();

		private void refuse(ChunkPos chunk) {
			refused.add(chunk);
		}

		private void defer(ChunkPos chunk) {
			deferred.add(chunk);
		}

		private void neverPublishes(ChunkPos chunk) {
			deferred.add(chunk);
			never.add(chunk);
		}

		private List<ChunkPos> written() {
			return written;
		}

		private List<ChunkPos> verified() {
			return verified;
		}

		@Override
		public HandBackMemberInstall.Result install(Identifier dimension, HandBackSnapshotAssembly.Assembled state) {
			written.add(state.chunk());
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
