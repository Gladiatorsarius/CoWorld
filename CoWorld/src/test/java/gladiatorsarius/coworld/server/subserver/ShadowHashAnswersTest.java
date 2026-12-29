package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.protocol.HandoverShadowPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShadowHashAnswersTest {
	private static final Identifier OVERWORLD = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final ChunkPos MEMBER = new ChunkPos(3, 4);
	private static final ChunkPos OTHER = new ChunkPos(4, 4);
	private static final long ATTEMPT = 9L;
	private static final byte[] DIGEST = digest((byte) 7);

	private static byte[] digest(byte value) {
		var digest = new byte[32];
		Arrays.fill(digest, value);
		return digest;
	}

	private final Map<ChunkPos, SubServerChunkVersions.Boundary> held = new HashMap<>();
	private final List<Long> hashed = new ArrayList<>();
	private final List<HandoverShadowPackets.ShadowHashReport> sent = new ArrayList<>();

	private ShadowHashAnswers answers() {
		return new ShadowHashAnswers((dimension, member) -> Optional.ofNullable(held.get(member)),
			(dimension, member, completedTick) -> {
				hashed.add(completedTick);
				return DIGEST;
			});
	}

	private static HandoverShadowPackets.ShadowHashRequest request(ChunkPos... members) {
		var unit = new TransferUnit(OVERWORLD, Set.of(members));
		var boundary = new HashMap<ChunkPos, HandoverPackets.Frontier>();
		for (var member : members) boundary.put(member, new HandoverPackets.Frontier(11, 4));
		return new HandoverShadowPackets.ShadowHashRequest(ATTEMPT, unit, boundary);
	}

	@Test
	void aMemberAtTheRequestedBoundaryIsAnswered() {
		held.put(MEMBER, new SubServerChunkVersions.Boundary(11, 4));
		var answers = answers();
		answers.request(request(MEMBER));

		assertEquals(1, answers.answerAtTail(100L, sent::add));

		assertEquals(List.of(11L), hashed, "the digest is of the boundary the commit named");
		assertEquals(1, sent.size());
		assertEquals(ATTEMPT, sent.getFirst().attemptId());
		assertTrue(Arrays.equals(DIGEST, sent.getFirst().digests().get(MEMBER)));
		assertEquals(0, answers.waiting());
	}

	@Test
	void aMemberShortOfTheBoundaryWaits() {
		held.put(MEMBER, new SubServerChunkVersions.Boundary(10, 4));
		var answers = answers();
		answers.request(request(MEMBER));

		assertEquals(0, answers.answerAtTail(100L, sent::add));
		assertTrue(sent.isEmpty());
		assertEquals(1, answers.waiting());
		assertTrue(hashed.isEmpty(), "a member that has not reached the boundary is not hashed early");
	}

	@Test
	void aMemberPastTheBoundaryIsDroppedRatherThanGuessed() {
		held.put(MEMBER, new SubServerChunkVersions.Boundary(12, 4));
		var answers = answers();
		answers.request(request(MEMBER));

		assertEquals(0, answers.answerAtTail(100L, sent::add));
		assertTrue(sent.isEmpty());
		assertEquals(0, answers.waiting(), "a boundary that has passed cannot be answered any more");
		assertTrue(hashed.isEmpty());
	}

	@Test
	void anotherVersionOfTheSameTickIsNotTheRequestedBoundary() {
		held.put(MEMBER, new SubServerChunkVersions.Boundary(11, 5));
		var answers = answers();
		answers.request(request(MEMBER));

		assertEquals(0, answers.answerAtTail(100L, sent::add));
		assertTrue(sent.isEmpty());
		assertEquals(0, answers.waiting());
	}

	@Test
	void aMemberThisChildDoesNotHoldIsDropped() {
		var answers = answers();
		answers.request(request(MEMBER));

		assertEquals(0, answers.answerAtTail(100L, sent::add));
		assertEquals(1, answers.waiting(), "nothing held yet is a member that may still arrive");
		answers.answerAtTail(100L + ShadowHashAnswers.MISS_TICKS + 1, sent::add);
		assertEquals(0, answers.waiting(), "a request that never reaches its boundary is dropped");
		assertTrue(sent.isEmpty());
	}

	@Test
	void aDigestThatCannotBeTakenIsDropped() {
		held.put(MEMBER, new SubServerChunkVersions.Boundary(11, 4));
		var answers = new ShadowHashAnswers((dimension, member) -> Optional.ofNullable(held.get(member)),
			(dimension, member, completedTick) -> null);
		answers.request(request(MEMBER));

		assertEquals(0, answers.answerAtTail(100L, sent::add));
		assertTrue(sent.isEmpty());
		assertEquals(0, answers.waiting());
	}

	@Test
	void everyMemberOfAUnitIsAnsweredOrNoneIs() {
		held.put(MEMBER, new SubServerChunkVersions.Boundary(11, 4));
		held.put(OTHER, new SubServerChunkVersions.Boundary(12, 4));
		var answers = answers();
		answers.request(request(MEMBER, OTHER));

		assertEquals(0, answers.answerAtTail(100L, sent::add));
		assertTrue(sent.isEmpty(), "a unit is answered whole or not at all");
		assertEquals(0, answers.waiting());
	}

	@Test
	void aFullBookRefusesTheOldestRequest() {
		var answers = answers();
		for (int attempt = 1; attempt <= ShadowHashAnswers.MAX_PENDING + 1; attempt++) {
			var unit = new TransferUnit(OVERWORLD, Set.of(MEMBER));
			var boundary = Map.of(MEMBER, new HandoverPackets.Frontier(11, 4));
			answers.request(new HandoverShadowPackets.ShadowHashRequest(attempt, unit, boundary));
		}

		assertEquals(ShadowHashAnswers.MAX_PENDING, answers.waiting());
		answers.clear();
		assertEquals(0, answers.waiting());
	}
}
