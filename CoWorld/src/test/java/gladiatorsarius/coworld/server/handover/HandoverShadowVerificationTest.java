package gladiatorsarius.coworld.server.handover;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HandoverShadowVerificationTest {
	private static final Identifier OVERWORLD = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final ChunkPos MEMBER = new ChunkPos(3, 4);
	private static final ChunkPos OTHER = new ChunkPos(4, 4);
	private static final TransferUnit UNIT = new TransferUnit(OVERWORLD, Set.of(MEMBER));
	private static final UUID SESSION = new UUID(0L, 12L);
	private static final OwnershipLedger.Owner SERVER = OwnershipLedger.RealServer.INSTANCE;
	private static final OwnershipLedger.Owner CHILD = new OwnershipLedger.SubServer(SESSION);
	private static final byte[] AGREED = digest((byte) 1);
	private static final byte[] DIFFERENT = digest((byte) 2);
	private static final long WINDOW = 40L;

	private static byte[] digest(byte value) {
		var digest = new byte[32];
		Arrays.fill(digest, value);
		return digest;
	}

	private final List<OwnershipLedger.Owner> recoveredTo = new ArrayList<>();
	private final List<OwnershipLedger.Owner> recoveredFrom = new ArrayList<>();
	private boolean formerOwnerAvailable = true;
	private final Map<ChunkPos, byte[]> expected = new HashMap<>(Map.of(MEMBER, AGREED));

	private HandoverShadowVerification verification(int window) {
		return new HandoverShadowVerification(window,
			(dimension, member, boundary) -> expected.get(member),
			(unit, from, to, now) -> {
				recoveredFrom.add(from);
				recoveredTo.add(to);
				return formerOwnerAvailable;
			});
	}

	private static OwnershipLedger.Commit commit(TransferUnit unit) {
		var generations = new HashMap<ChunkPos, Long>();
		unit.chunks().forEach(member -> generations.put(member, 0L));
		var offer = new OwnershipLedger.Offer(1L, unit, SERVER, CHILD, generations, 10L);
		var frontiers = new HashMap<ChunkPos, OwnershipLedger.Frontier>();
		unit.chunks().forEach(member -> frontiers.put(member, new OwnershipLedger.Frontier(7, 2)));
		var boundary = new OwnershipLedger.Boundary(frontiers);
		var ticks = new HashMap<ChunkPos, Long>();
		unit.chunks().forEach(member -> ticks.put(member, 7L));
		var installed = new OwnershipLedger.FinalState(ticks, boundary, new UUID(0L, 5L));
		return new OwnershipLedger.Commit(offer, new OwnershipLedger.Ownership(CHILD, 1L), installed);
	}

	@Test
	void verificationOffKeepsNoShadow() {
		var verification = verification(0);

		assertFalse(verification.enabled());
		assertTrue(verification.committed(commit(UNIT), 0L).isEmpty());
		assertTrue(verification.live().isEmpty());
		assertEquals(HandoverShadowVerification.Verdict.STALE,
			verification.report(1L, CHILD, Map.of(MEMBER, AGREED), 1L));
	}

	@Test
	void aCommitKeepsTheBaselineAndTheBoundaryItInstalled() {
		var verification = verification((int) WINDOW);

		var shadow = verification.committed(commit(UNIT), 100L).orElseThrow();

		assertEquals(UNIT, shadow.unit());
		assertEquals(SERVER, shadow.formerOwner());
		assertEquals(CHILD, shadow.newOwner());
		assertEquals(new HandoverPackets.Frontier(7, 2), shadow.boundary().get(MEMBER));
		assertArrayEquals(AGREED, shadow.baseline().get(MEMBER), "the baseline is taken at the commit");
		assertEquals(140L, shadow.expiresAt());
		assertEquals(1, verification.live().size());
	}

	@Test
	void aMemberTheServerCannotHashIsNotCompared() {
		var verification = verification((int) WINDOW);
		expected.clear();

		var shadow = verification.committed(commit(UNIT), 0L).orElseThrow();

		assertTrue(shadow.baseline().isEmpty());
		assertEquals(HandoverShadowVerification.Verdict.MATCH,
			verification.report(1L, CHILD, Map.of(MEMBER, DIFFERENT), 5L));
	}

	@Test
	void anAgreeingReportKeepsTheNewOwner() {
		var verification = verification((int) WINDOW);
		verification.committed(commit(UNIT), 0L);

		assertEquals(HandoverShadowVerification.Verdict.MATCH,
			verification.report(1L, CHILD, Map.of(MEMBER, AGREED), 5L));
		assertTrue(recoveredTo.isEmpty(), "an agreeing report must not start a recovery");
		assertTrue(verification.live().isEmpty(), "a compared shadow is finished");
	}

	@Test
	void aDifferingMemberStartsTheTransferBack() {
		var verification = verification((int) WINDOW);
		verification.committed(commit(UNIT), 0L);

		assertEquals(HandoverShadowVerification.Verdict.MISMATCH,
			verification.report(1L, CHILD, Map.of(MEMBER, DIFFERENT), 5L));
		assertEquals(List.of(CHILD), recoveredFrom);
		assertEquals(List.of(SERVER), recoveredTo);
	}

	@Test
	void anUnavailableFormerOwnerIsNotAGrant() {
		var verification = verification((int) WINDOW);
		formerOwnerAvailable = false;
		verification.committed(commit(UNIT), 0L);

		assertEquals(HandoverShadowVerification.Verdict.UNAVAILABLE,
			verification.report(1L, CHILD, Map.of(MEMBER, DIFFERENT), 5L));
	}

	@Test
	void aReportThatSkipsAMemberIsNotAMatch() {
		var verification = verification((int) WINDOW);
		verification.committed(commit(new TransferUnit(OVERWORLD, Set.of(MEMBER, OTHER))), 0L);

		assertEquals(HandoverShadowVerification.Verdict.STALE,
			verification.report(1L, CHILD, Map.of(MEMBER, AGREED), 5L));
		assertTrue(recoveredTo.isEmpty(), "an unanswered member is not a mismatch either");
	}

	@Test
	void aReportFromAnotherRoleIsRefused() {
		var verification = verification((int) WINDOW);
		verification.committed(commit(UNIT), 0L);

		assertEquals(HandoverShadowVerification.Verdict.STALE,
			verification.report(1L, SERVER, Map.of(MEMBER, DIFFERENT), 5L));
		assertTrue(recoveredTo.isEmpty(), "a report from a role the shadow does not name is not a comparison");
	}

	@Test
	void aShadowEndsWhenItsWindowPasses() {
		var verification = verification((int) WINDOW);
		verification.committed(commit(UNIT), 0L);

		assertEquals(0, verification.expire(39L));
		assertEquals(1, verification.expire(40L));
		assertTrue(verification.live().isEmpty());
		assertEquals(HandoverShadowVerification.Verdict.STALE,
			verification.report(1L, CHILD, Map.of(MEMBER, AGREED), 41L));
	}

	@Test
	void aDroppedShadowAnswersNothing() {
		var verification = verification((int) WINDOW);
		verification.committed(commit(UNIT), 0L);

		assertTrue(verification.drop(1L));
		assertFalse(verification.drop(1L));
		assertEquals(HandoverShadowVerification.Verdict.STALE,
			verification.report(1L, CHILD, Map.of(MEMBER, AGREED), 5L));
	}

	@Test
	void aNegativeWindowIsRefused() {
		assertThrows(IllegalArgumentException.class, () -> verification(-1));
	}

	private static void assertArrayEquals(byte[] expected, byte[] actual, String message) {
		assertTrue(Arrays.equals(expected, actual), message);
	}
}
