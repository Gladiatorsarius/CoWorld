package gladiatorsarius.coworld.client.rejoin;

import gladiatorsarius.coworld.common.handover.HashRelay;
import gladiatorsarius.coworld.server.rejoin.ActiveCacheArea;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChildHashQuestionsTest {
	private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");
	private static final Identifier NETHER = Identifier.withDefaultNamespace("the_nether");

	private final List<HashRelay.Request> asked = new ArrayList<>();
	private final ChildHashQuestions questions = new ChildHashQuestions();

	/**
	 * The handback waits on exactly this: a question is pending until its dimension is answered, so the ask on the way
	 * out holds the child open only as long as the answer is still owed.
	 */
	@Test
	void aQuestionIsPendingUntilItsDimensionIsAnswered() {
		assertFalse(questions.pending(), "nothing is outstanding before a question is asked");
		questions.ask(area(OVERWORLD, 1), HashRelay.MAX_CHUNKS, asked::add);

		assertTrue(questions.pending(), "a question nobody has answered is pending");
		questions.answered(new HashRelay.Reply(OVERWORLD, List.of()));

		assertFalse(questions.pending(), "the dimension's answer ends the wait");
	}

	@Test
	void aNarrowAreaNamesEveryChunkOfItsSquare() {
		questions.ask(area(OVERWORLD, 1), HashRelay.MAX_CHUNKS, asked::add);

		assertEquals(List.of("-1,-1", "-1,0", "-1,1", "0,-1", "0,0", "0,1", "1,-1", "1,0", "1,1"), keys());
	}

	@Test
	void aNarrowAreaIsOneBoundedMessage() {
		int sent = questions.ask(area(OVERWORLD, 1), HashRelay.MAX_CHUNKS, asked::add);

		assertEquals(1, sent);
		assertEquals(1, asked.size());
		assertEquals(OVERWORLD, asked.getFirst().dimension());
		assertTrue(asked.getFirst().chunks().size() > 1, "a square of radius one names more than one chunk");
	}

	@Test
	void aWideAreaSendsSeveralMessagesNoneOverTheBound() {
		int sent = questions.ask(area(OVERWORLD, 6), 10, asked::add);

		assertTrue(sent > 1, "a wide square needs more than one message at ten chunks each");
		assertEquals(sent, asked.size());
		for (HashRelay.Request request : asked) {
			assertTrue(request.chunks().size() <= 10, "a message named more chunks than it may");
		}
	}

	/**
	 * The child answers a dimension once, however many messages the question was split into: it keeps one answer per
	 * dimension and sends it when everything it accepted is answered or given up. A wide area is five messages, and
	 * counting replies against messages meant the client waited for four more that never came (run 52922938257).
	 */
	@Test
	void oneReplyFinishesADimensionSplitIntoManyMessages() {
		int sent = questions.ask(area(OVERWORLD, 6), 10, asked::add);
		assertTrue(sent > 1);

		assertEquals(OVERWORLD, questions.answered(new HashRelay.Reply(OVERWORLD, List.of())).orElseThrow());
		assertEquals(0, questions.outstanding(OVERWORLD));
	}

	@Test
	void anAnswerForADimensionNobodyAskedAboutIsIgnored() {
		questions.ask(area(OVERWORLD, 1), HashRelay.MAX_CHUNKS, asked::add);

		assertTrue(questions.answered(new HashRelay.Reply(NETHER, List.of())).isEmpty());
		assertEquals(1, questions.outstanding(OVERWORLD), "another dimension's answer does not settle this one");
	}

	@Test
	void clearingForgetsEveryQuestion() {
		questions.ask(area(OVERWORLD, 1), HashRelay.MAX_CHUNKS, asked::add);

		questions.clear();

		assertEquals(0, questions.outstanding(OVERWORLD));
		assertTrue(questions.answered(new HashRelay.Reply(OVERWORLD, List.of())).isEmpty());
	}

	private List<String> keys() {
		var keys = new ArrayList<String>();
		for (HashRelay.Request request : asked) {
			for (var chunk : request.chunks()) keys.add(chunk.x() + "," + chunk.z());
		}
		return keys;
	}

	private static ActiveCacheArea area(Identifier dimension, int radius) {
		return new ActiveCacheArea(dimension, new ChunkPos(0, 0), 0, radius);
	}

	@Test
	void oneChunkPerQuestionIsTheSmallestThatIsAccepted() {
		assertTrue(questions.ask(area(OVERWORLD, 1), 1, asked::add) > 0);
		assertThrows(IllegalArgumentException.class, () -> questions.ask(area(OVERWORLD, 1), 0, asked::add));
	}
	/**
	 * A question that never reached the child is not owed an answer: the child cannot reply to a frame it never
	 * received, and waiting for one turned a teardown race into a handback that waited out its whole window (run
	 * 53124710495: five frames failed with `no child link`, the ask still reported `messages=5`, and the handback
	 * reported `answered=false waited=300`).
	 */
	@Test
	void aQuestionThatReachedNothingLeavesNothingOwed() {
		int sent = questions.ask(area(OVERWORLD, 1), HashRelay.MAX_CHUNKS, request -> false);

		assertEquals(0, sent, "no message went, so none counts as sent");
		assertFalse(questions.pending(), "a question that never left is not waiting for an answer");
	}

	@Test
	void aQuestionThatWentLeavesAnAnswerOwed() {
		int sent = questions.ask(area(OVERWORLD, 1), HashRelay.MAX_CHUNKS, request -> true);

		assertTrue(sent > 0, "the messages went");
		assertTrue(questions.pending(), "a question that left is waiting for its answer");
	}

	@Test
	void onlyTheMessagesThatWentAreCounted() {
		var sent = new java.util.ArrayList<HashRelay.Request>();
		int delivered = questions.ask(area(OVERWORLD, 1), HashRelay.MAX_CHUNKS, request -> {
			sent.add(request);
			// The first message goes, every one after it fails - a link that closes while the ask is going out.
			return sent.size() == 1;
		});

		assertEquals(1, delivered, "one of the messages reached the child, so one is owed an answer");
		assertTrue(questions.pending());
	}

}
