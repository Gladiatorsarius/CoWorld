package gladiatorsarius.coworld.common.protocol;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SubServerLinkTest {
	@Test
	void linkVersionIsIndependentOfThePlayWire() {
		// A child launches from the synced revision's build, so the link version is its own format guard. Bumping the
		// play wire must never move it silently.
		assertEquals(2, SubServerLink.VERSION,
			"the loopback link version is its own contract, not ProtocolVersion.CURRENT");
	}

	private static byte[] token() {
		byte[] token = new byte[SubServerLink.TOKEN_BYTES];
		for (int index = 0; index < token.length; index++) {
			token[index] = (byte) (index + 1);
		}
		return token;
	}

	private static ByteArrayInputStream bytes(byte[] data) {
		return new ByteArrayInputStream(data);
	}

	@Test
	void aSessionFrameCarriesTheAcceptedSession() {
		var session = java.util.UUID.fromString("00000000-0000-0000-0000-0000000000aa");

		var frame = SubServerLink.sessionFrame(session);

		assertEquals(SubServerLink.FRAME_SESSION, frame[0]);
		assertEquals(session, SubServerLink.sessionOf(frame));
	}

	/**
	 * A release frame names one chunk, so the real server can reclaim that member alone instead of every unit on the
	 * child that reported it.
	 */
	@Test
	void aReleaseFrameCarriesTheChunkItReleases() {
		var frame = SubServerLink.releaseFrame("minecraft:the_nether", -5, 12);

		assertEquals(SubServerLink.FRAME_RELEASE, frame[0]);
		assertEquals(new SubServerLink.Released("minecraft:the_nether", -5, 12), SubServerLink.releasedOf(frame));
		assertNull(SubServerLink.releasedOf(SubServerLink.failureFrame(1)));
		assertNull(SubServerLink.releasedOf(null));
		// A frame whose stated length does not match its bytes is not read as a release: the name and the chunk are
		// taken from the same buffer, and a truncated one would name a chunk nobody wrote.
		var truncated = java.util.Arrays.copyOf(frame, frame.length - 1);
		assertNull(SubServerLink.releasedOf(truncated));
		assertThrows(IllegalArgumentException.class, () -> SubServerLink.releaseFrame("", 0, 0));
		assertThrows(IllegalArgumentException.class, () -> SubServerLink.releaseFrame("x".repeat(97), 0, 0));
	}

	@Test
	void aFrameOfAnotherKindIsNotASessionFrame() {
		assertNull(SubServerLink.sessionOf(SubServerLink.failureFrame(1)));
		assertNull(SubServerLink.sessionOf(null));
		assertNull(SubServerLink.sessionOf(new byte[] {SubServerLink.FRAME_SESSION, 0}));
		assertThrows(IllegalArgumentException.class, () -> SubServerLink.sessionFrame(null));
	}

	@Test
	void announcesTheLoopbackPort() {
		assertEquals("coworld-link port=25565", SubServerLink.announcement(25565));
	}

	@Test
	void parsesAnAnnouncementLine() {
		assertEquals(25565, SubServerLink.parseAnnouncement("coworld-link port=25565"));
		assertEquals(1, SubServerLink.parseAnnouncement("coworld-link port=1"));
		assertEquals(65535, SubServerLink.parseAnnouncement("coworld-link port=65535 "));
	}

	/**
	 * The line the parent actually receives. A real install's log4j re-emits every stdout line of the child with a
	 * timestamp and an {@code [STDOUT]} prefix, so the announcement arrives decorated - and a parser that insisted the
	 * line start with the marker left the parent waiting for a port the child had already announced.
	 */
	@Test
	void parsesAnAnnouncementTheChildsOwnLoggingDecorated() {
		assertEquals(41485, SubServerLink.parseAnnouncement(
			"[07:57:02] [main/INFO]: [STDOUT]: coworld-link port=41485"));
		assertEquals(41485, SubServerLink.parseAnnouncement(
			"[07:57:02] [Render thread/INFO] (Minecraft) [STDOUT]: coworld-link port=41485"));
	}

	@Test
	void ignoresLinesThatAreNotAnnouncements() {
		assertEquals(-1, SubServerLink.parseAnnouncement(null));
		assertEquals(-1, SubServerLink.parseAnnouncement("[12:00:00] [Server thread/INFO]: done"));
		assertEquals(-1, SubServerLink.parseAnnouncement("coworld-link port="));
		assertEquals(-1, SubServerLink.parseAnnouncement("coworld-link port=zero"));
		assertEquals(-1, SubServerLink.parseAnnouncement("coworld-link port=0"));
		assertEquals(-1, SubServerLink.parseAnnouncement("coworld-link port=65536"));
		// A port field longer than an int: every character is a digit, so the parse is the only thing that can refuse
		// it, and the catch behind it is the one path in this method nothing else reaches.
		assertEquals(-1, SubServerLink.parseAnnouncement("coworld-link port=99999999999"));
		assertEquals(-1, SubServerLink.parseAnnouncement(
			"[07:57:02] [main/INFO]: [STDOUT]: coworld-link port=99999999999"));
	}

	@Test
	void writesAndReadsAHello() throws Exception {
		ByteArrayOutputStream out = new ByteArrayOutputStream();

		SubServerLink.writeHello(out, token());
		SubServerLink.Hello hello = SubServerLink.readHello(bytes(out.toByteArray()));

		assertEquals(SubServerLink.VERSION, hello.version());
		assertArrayEquals(token(), hello.token());
	}

	@Test
	void helloKeepsItsTokenPrivate() throws Exception {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		SubServerLink.writeHello(out, token());

		SubServerLink.Hello hello = SubServerLink.readHello(bytes(out.toByteArray()));
		hello.token()[0] = 0;

		assertEquals(1, hello.token()[0]);
	}

	@Test
	void refusesAHelloWithTheWrongTokenLength() {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		assertThrows(IllegalArgumentException.class, () -> SubServerLink.writeHello(out, new byte[4]));
	}

	@Test
	void rejectsAForeignProtocolOnTheLink() {
		byte[] foreign = "HTTP/1.1 200 OK\r\n\r\n".getBytes(StandardCharsets.UTF_8);

		SubServerLink.LinkException failure = assertThrows(SubServerLink.LinkException.class,
			() -> SubServerLink.readHello(bytes(foreign)));

		assertEquals(SubServerLink.REFUSE_MALFORMED, failure.reason());
	}

	@Test
	void rejectsAHelloWithAnUnexpectedTokenLength() {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		java.io.DataOutputStream data = new java.io.DataOutputStream(out);
		assertDoesNotThrowWrite(data);

		SubServerLink.LinkException failure = assertThrows(SubServerLink.LinkException.class,
			() -> SubServerLink.readHello(bytes(out.toByteArray())));

		assertEquals(SubServerLink.REFUSE_MALFORMED, failure.reason());
	}

	private static void assertDoesNotThrowWrite(java.io.DataOutputStream data) {
		try {
			data.writeInt(0x43574C4B);
			data.writeByte(1);
			data.writeInt(SubServerLink.VERSION);
			data.writeInt(7);
			data.write(new byte[7]);
		} catch (IOException exception) {
			throw new AssertionError(exception);
		}
	}

	@Test
	void rejectsAMessageThatIsNotAHello() {
		byte[] accept = new byte[]{0x43, 0x57, 0x4C, 0x4B, 2, 0, 0, 0, 1};

		SubServerLink.LinkException failure = assertThrows(SubServerLink.LinkException.class,
			() -> SubServerLink.readHello(bytes(accept)));

		assertEquals(SubServerLink.REFUSE_MALFORMED, failure.reason());
	}

	@Test
	void acceptsAMatchingToken() throws Exception {
		ByteArrayOutputStream out = new ByteArrayOutputStream();

		SubServerLink.serveHandshake(bytes(helloBytes(SubServerLink.VERSION, token())), out, token());
		ByteArrayInputStream reply = bytes(out.toByteArray());

		assertDoesNotThrowAwait(reply);
	}

	private static void assertDoesNotThrowAwait(ByteArrayInputStream reply) {
		try {
			SubServerLink.awaitAccept(reply);
		} catch (IOException | SubServerLink.LinkException exception) {
			throw new AssertionError(exception);
		}
	}

	@Test
	void refusesAWrongTokenAndSaysWhy() {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		byte[] wrong = token();
		wrong[0] = 99;

		SubServerLink.LinkException failure = assertThrows(SubServerLink.LinkException.class,
			() -> SubServerLink.serveHandshake(bytes(helloBytes(SubServerLink.VERSION, wrong)), out, token()));

		assertEquals(SubServerLink.REFUSE_TOKEN, failure.reason());
		assertEquals(SubServerLink.REFUSE_TOKEN, refuseReasonOf(out.toByteArray()));
	}

	@Test
	void refusesAHelloWithoutAConfiguredToken() {
		ByteArrayOutputStream out = new ByteArrayOutputStream();

		SubServerLink.LinkException failure = assertThrows(SubServerLink.LinkException.class,
			() -> SubServerLink.serveHandshake(bytes(helloBytes(SubServerLink.VERSION, token())), out, null));

		assertEquals(SubServerLink.REFUSE_TOKEN, failure.reason());
	}

	@Test
	void refusesAnotherLinkVersion() {
		ByteArrayOutputStream out = new ByteArrayOutputStream();

		SubServerLink.LinkException failure = assertThrows(SubServerLink.LinkException.class,
			() -> SubServerLink.serveHandshake(bytes(helloBytes(SubServerLink.VERSION + 1, token())), out, token()));

		assertEquals(SubServerLink.REFUSE_VERSION, failure.reason());
		assertEquals(SubServerLink.REFUSE_VERSION, refuseReasonOf(out.toByteArray()));
	}

	@Test
	void readsARefusalAsItsReason() {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		try {
			SubServerLink.writeRefuse(out, SubServerLink.REFUSE_UNAVAILABLE);
		} catch (IOException exception) {
			throw new AssertionError(exception);
		}

		SubServerLink.LinkException failure = assertThrows(SubServerLink.LinkException.class,
			() -> SubServerLink.awaitAccept(bytes(out.toByteArray())));

		assertEquals(SubServerLink.REFUSE_UNAVAILABLE, failure.reason());
	}

	@Test
	void rejectsAnAcceptOfAnotherVersion() {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		try {
			java.io.DataOutputStream data = new java.io.DataOutputStream(out);
			data.writeInt(0x43574C4B);
			data.writeByte(2);
			data.writeInt(SubServerLink.VERSION + 1);
			data.flush();
		} catch (IOException exception) {
			throw new AssertionError(exception);
		}

		SubServerLink.LinkException failure = assertThrows(SubServerLink.LinkException.class,
			() -> SubServerLink.awaitAccept(bytes(out.toByteArray())));

		assertEquals(SubServerLink.REFUSE_VERSION, failure.reason());
	}

	@Test
	void rejectsAReplyThatIsNeitherAcceptNorRefuse() {
		byte[] reply = new byte[]{0x43, 0x57, 0x4C, 0x4B, 9};

		SubServerLink.LinkException failure = assertThrows(SubServerLink.LinkException.class,
			() -> SubServerLink.awaitAccept(bytes(reply)));

		assertEquals(SubServerLink.REFUSE_MALFORMED, failure.reason());
	}

	@Test
	void rejectsAReplyFromAnotherProtocol() {
		byte[] reply = new byte[]{0, 0, 0, 0, 2, 0, 0, 0, 1};

		SubServerLink.LinkException failure = assertThrows(SubServerLink.LinkException.class,
			() -> SubServerLink.awaitAccept(bytes(reply)));

		assertEquals(SubServerLink.REFUSE_MALFORMED, failure.reason());
	}

	@Test
	void writesAndReadsAFrame() throws Exception {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		byte[] frame = new byte[]{1, 2, 3};

		SubServerLink.writeFrame(out, frame);

		assertArrayEquals(frame, SubServerLink.readFrame(bytes(out.toByteArray())));
	}

	@Test
	void readsAClosedLinkAsNoFrame() throws Exception {
		assertNull(SubServerLink.readFrame(bytes(new byte[0])));
	}

	@Test
	void rejectsAnEmptyFrame() {
		assertThrows(IllegalArgumentException.class,
			() -> SubServerLink.writeFrame(new ByteArrayOutputStream(), new byte[0]));
		assertThrows(IllegalArgumentException.class,
			() -> SubServerLink.writeFrame(new ByteArrayOutputStream(), null));
	}

	@Test
	void acceptsTheLargestFrame() throws Exception {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		byte[] frame = new byte[SubServerLink.MAX_FRAME_BYTES];

		SubServerLink.writeFrame(out, frame);

		assertEquals(SubServerLink.MAX_FRAME_BYTES, SubServerLink.readFrame(bytes(out.toByteArray())).length);
	}

	@Test
	void rejectsAnOversizedFrame() {
		assertThrows(IllegalArgumentException.class,
			() -> SubServerLink.writeFrame(new ByteArrayOutputStream(), new byte[SubServerLink.MAX_FRAME_BYTES + 1]));
	}

	@Test
	void rejectsAnAnnouncedFrameLengthOutsideTheBound() {
		byte[] empty = new byte[]{0, 0, 0, 0};
		byte[] oversized = new byte[]{0, 0x10, 0, 1};

		SubServerLink.LinkException emptyFailure = assertThrows(SubServerLink.LinkException.class,
			() -> SubServerLink.readFrame(bytes(empty)));
		SubServerLink.LinkException oversizedFailure = assertThrows(SubServerLink.LinkException.class,
			() -> SubServerLink.readFrame(bytes(oversized)));

		assertEquals(SubServerLink.REFUSE_MALFORMED, emptyFailure.reason());
		assertEquals(SubServerLink.REFUSE_MALFORMED, oversizedFailure.reason());
	}

	@Test
	void makesAFreshTokenEveryTime() {
		SecureRandom random = new SecureRandom();

		byte[] first = SubServerLink.randomToken(random);
		byte[] second = SubServerLink.randomToken(random);

		assertEquals(SubServerLink.TOKEN_BYTES, first.length);
		assertFalse(java.util.Arrays.equals(first, second));
	}

	@Test
	void carriesATokenAsText() {
		String text = SubServerLink.tokenToText(token());

		assertArrayEquals(token(), SubServerLink.tokenFromText(text));
		assertArrayEquals(token(), SubServerLink.tokenFromText(" " + text + "\n"));
		assertNull(SubServerLink.tokenFromText(null));
		assertNull(SubServerLink.tokenFromText("not-hex"));
		assertNull(SubServerLink.tokenFromText("00"));
	}

	@Test
	void carriesAFailureReport() {
		byte[] frame = SubServerLink.failureFrame(7);

		assertEquals(7, SubServerLink.failureReason(frame));
		assertEquals(-1, SubServerLink.failureReason(null));
		assertEquals(-1, SubServerLink.failureReason(new byte[]{2, 7}));
		assertEquals(-1, SubServerLink.failureReason(new byte[]{1}));
	}

	@Test
	void copiesTheTokenItWasGiven() {
		byte[] source = token();

		SubServerLink.Hello hello = new SubServerLink.Hello(1, source);
		source[0] = 0;

		assertEquals(1, hello.token()[0]);
	}

	@Test
	void flushesEveryWrittenMessage() throws Exception {
		FlushRecorder recorder = new FlushRecorder();

		SubServerLink.writeHello(recorder, token());
		SubServerLink.writeAccept(recorder);
		SubServerLink.writeRefuse(recorder, SubServerLink.REFUSE_TOKEN);
		SubServerLink.writeFrame(recorder, new byte[]{1});

		assertEquals(4, recorder.flushes);
	}

	@Test
	void carriesASingleByteFrame() throws Exception {
		ByteArrayOutputStream out = new ByteArrayOutputStream();

		SubServerLink.writeFrame(out, new byte[]{7});

		assertArrayEquals(new byte[]{7}, SubServerLink.readFrame(bytes(out.toByteArray())));
	}

	@Test
	void comparesAHelloByValue() {
		SubServerLink.Hello first = new SubServerLink.Hello(1, token());
		SubServerLink.Hello same = new SubServerLink.Hello(1, token());
		SubServerLink.Hello otherVersion = new SubServerLink.Hello(2, token());
		byte[] different = token();
		different[0] = 0;

		assertEquals(first, same);
		assertEquals(31 * 1 + java.util.Arrays.hashCode(token()), first.hashCode());
		assertEquals(first.hashCode(), same.hashCode());
		assertEquals(31 * 2 + java.util.Arrays.hashCode(token()), otherVersion.hashCode());
		assertFalse(first.equals(otherVersion));
		assertFalse(first.equals(new SubServerLink.Hello(1, different)));
		assertFalse(first.equals(null));
	}

	@Test
	void reportsTheExceptionReason() {
		SubServerLink.LinkException failure = new SubServerLink.LinkException(SubServerLink.REFUSE_VERSION, "v");

		assertEquals(SubServerLink.REFUSE_VERSION, failure.reason());
		assertEquals("v", failure.getMessage());
	}

	private static byte[] helloBytes(int version, byte[] token) {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		try {
			java.io.DataOutputStream data = new java.io.DataOutputStream(out);
			data.writeInt(0x43574C4B);
			data.writeByte(1);
			data.writeInt(version);
			data.writeInt(token.length);
			data.write(token);
			data.flush();
		} catch (IOException exception) {
			throw new AssertionError(exception);
		}
		return out.toByteArray();
	}

	private static int refuseReasonOf(byte[] reply) {
		try {
			SubServerLink.awaitAccept(bytes(reply));
			throw new AssertionError("expected a refusal");
		} catch (IOException exception) {
			throw new AssertionError(exception);
		} catch (SubServerLink.LinkException expected) {
			return expected.reason();
		}
	}

	private static final class FlushRecorder extends java.io.OutputStream {
		private int flushes;

		@Override
		public void write(int value) {
		}

		@Override
		public void flush() {
			flushes++;
		}
	}

	@Test
	void theUnverifiedInstallReasonSurvivesTheFrame() {
		// The child reports this when it dropped a chunk it could not verify, so the real server reclaims at once.
		byte[] frame = SubServerLink.failureFrame(SubServerLink.FAILURE_UNVERIFIED_INSTALL);

		assertEquals(SubServerLink.FAILURE_UNVERIFIED_INSTALL, SubServerLink.failureReason(frame));
	}
}
