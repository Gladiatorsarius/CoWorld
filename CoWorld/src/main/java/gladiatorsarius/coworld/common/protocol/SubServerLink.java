package gladiatorsarius.coworld.common.protocol;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;

/**
 * The loopback link between a client and the sub-server process it launched
 * ({@code docs/client-server-bootstrap.md}). It carries the launch handshake and then opaque frames.
 *
 * <p>The link is not the play connection and never carries it: the client stays the single endpoint
 * on the real server, so nothing on this link names or reaches the real server. A frame carries
 * either one encoded {@code common/protocol} payload, which the caller encodes and decodes with that
 * payload's own codec, or one link control report whose kind byte is reserved here.
 *
 * <p>The handshake proves only that this link belongs to the launch that wrote the token. It is not
 * authentication of a player, a world, or an execution revision.
 */
public final class SubServerLink {
	/**
	 * The loopback link's own wire version, which is not the play-wire protocol version. A child launches from the
	 * synced revision's build, not from the client's jar, so this number is the guard that a link speaks the format
	 * the launcher wrote. A later bump of {@link ProtocolVersion#CURRENT} must not move it: the play wire and the
	 * link format change for different reasons.
	 */
	public static final int VERSION = 2;
	public static final int MAX_FRAME_BYTES = 1 << 20;
	public static final int TOKEN_BYTES = 32;
	/** First line the child writes to its stdout once it listens. The port is not a secret. */
	public static final String ANNOUNCEMENT = "coworld-link port=";

	/** Launch contract: the child's role and the file its launch token is written to. */
	public static final String ROLE_PROPERTY = "coworld.role";
	public static final String ROLE_SUBSERVER = "subserver";
	public static final String TOKEN_FILE_PROPERTY = "coworld.link.tokenFile";
	/**
	 * A frame the child writes to report a sub-server-only failure, so the real server can reclaim.
	 * The first byte of every link frame is a message kind, and {@code 1} is reserved for this link
	 * control message: a payload frame must never start with it, which keeps a payload of the same
	 * shape from being read as a failure report.
	 */
	public static final byte FRAME_FAILURE = 1;
	/**
	 * A frame the client writes once the link is up, naming the session the real server accepted. The child has no
	 * other way to learn who it is, and without it a commit naming another sub-server would look like its own.
	 * {@code 2} is reserved for this link control message like {@code 1}.
	 */
	public static final byte FRAME_SESSION = 2;
	/**
	 * A frame the child writes to hand one chunk back without stopping: the member it cannot vouch for, named so the
	 * real server reclaims that chunk alone instead of every unit on this child. {@code 3} is reserved for this link
	 * control message like {@code 1} and {@code 2}.
	 */
	public static final byte FRAME_RELEASE = 3;
	/** The longest dimension a release frame may name, so the frame's own length stays bounded and small. */
	public static final int MAX_RELEASE_DIMENSION_BYTES = 96;

	public static final int REFUSE_TOKEN = 1;
	public static final int REFUSE_VERSION = 2;
	public static final int REFUSE_MALFORMED = 3;
	public static final int REFUSE_UNAVAILABLE = 4;
	/**
	 * A chunk whose install this child could not verify, so it dropped the chunk. Reported on the failure frame so
	 * the real server reclaims the session's chunks at once instead of waiting for a heartbeat that will never come:
	 * a chunk that is neither its old state nor the snapshot's cannot be ticked, and its unit cannot be advertised.
	 */
	public static final int FAILURE_UNVERIFIED_INSTALL = 5;

	private static final int MAGIC = 0x43574C4B;
	private static final int HELLO = 1;
	private static final int ACCEPT = 2;
	private static final int REFUSE = 3;

	private SubServerLink() {
	}

	/** A refused or malformed handshake. The reason is a {@code REFUSE_*} value. */
	public static final class LinkException extends Exception {
		private final int reason;

		public LinkException(int reason, String message) {
			super(message);
			this.reason = reason;
		}

		public int reason() {
			return reason;
		}
	}

	public record Hello(int version, byte[] token) {
		public Hello {
			if (token == null) {
				throw new IllegalArgumentException("link token is required");
			}
			token = token.clone();
		}

		@Override
		public byte[] token() {
			return token.clone();
		}

		@Override
		public boolean equals(Object other) {
			return other instanceof Hello hello && version == hello.version
				&& java.util.Arrays.equals(token, hello.token);
		}

		@Override
		public int hashCode() {
			return 31 * version + java.util.Arrays.hashCode(token);
		}
	}

	/** The stdout line a child writes once its loopback socket is bound. */
	public static String announcement(int port) {
		return ANNOUNCEMENT + port;
	}

	/**
	 * The announced port, or -1 for a line that is not an announcement.
	 *
	 * <p>The marker is looked for anywhere in the line, because the child's own logging wraps everything the child
	 * writes to {@code System.out}: a real install's log4j configuration re-emits every stdout line with a timestamp
	 * and an {@code [STDOUT]} prefix, so the announcement arrives inside a decorated line rather than as the whole of
	 * one. Requiring the line to start with the marker meant the parent never saw the port the child had announced,
	 * never dialled, and reported the child as having exited before its link was ready.
	 */
	public static int parseAnnouncement(String line) {
		if (line == null) {
			return -1;
		}
		int at = line.indexOf(ANNOUNCEMENT);
		if (at < 0) {
			return -1;
		}
		String rest = line.substring(at + ANNOUNCEMENT.length()).trim();
		// Only the leading digits are the port: a decorated line can carry anything after it.
		int end = 0;
		while (end < rest.length() && Character.isDigit(rest.charAt(end))) {
			end++;
		}
		if (end == 0) {
			return -1;
		}
		try {
			int port = Integer.parseInt(rest.substring(0, end));
			return port > 0 && port <= 0xFFFF ? port : -1;
		} catch (NumberFormatException exception) {
			return -1;
		}
	}

	public static void writeHello(OutputStream out, byte[] token) throws IOException {
		if (token == null || token.length != TOKEN_BYTES) {
			throw new IllegalArgumentException("link token must be " + TOKEN_BYTES + " bytes");
		}
		DataOutputStream data = new DataOutputStream(out);
		data.writeInt(MAGIC);
		data.writeByte(HELLO);
		data.writeInt(VERSION);
		data.writeInt(token.length);
		data.write(token);
		data.flush();
	}

	public static Hello readHello(InputStream in) throws IOException, LinkException {
		DataInputStream data = new DataInputStream(in);
		readMagic(data);
		if (data.readUnsignedByte() != HELLO) {
			throw new LinkException(REFUSE_MALFORMED, "expected a link hello");
		}
		int version = data.readInt();
		int length = data.readInt();
		if (length != TOKEN_BYTES) {
			throw new LinkException(REFUSE_MALFORMED, "unexpected link token length");
		}
		byte[] token = new byte[length];
		data.readFully(token);
		return new Hello(version, token);
	}

	public static void writeAccept(OutputStream out) throws IOException {
		DataOutputStream data = new DataOutputStream(out);
		data.writeInt(MAGIC);
		data.writeByte(ACCEPT);
		data.writeInt(VERSION);
		data.flush();
	}

	public static void writeRefuse(OutputStream out, int reason) throws IOException {
		DataOutputStream data = new DataOutputStream(out);
		data.writeInt(MAGIC);
		data.writeByte(REFUSE);
		data.writeByte(reason);
		data.flush();
	}

	/**
	 * Client side of the handshake: return normally only for an accept of this link version, and
	 * otherwise throw with the child's refusal reason.
	 */
	public static void awaitAccept(InputStream in) throws IOException, LinkException {
		DataInputStream data = new DataInputStream(in);
		readMagic(data);
		int type = data.readUnsignedByte();
		if (type == REFUSE) {
			throw new LinkException(data.readUnsignedByte(), "link refused");
		}
		if (type != ACCEPT) {
			throw new LinkException(REFUSE_MALFORMED, "expected a link reply");
		}
		if (data.readInt() != VERSION) {
			throw new LinkException(REFUSE_VERSION, "link protocol version mismatch");
		}
	}

	/** One encoded payload. An empty frame is refused so a frame always carries a message. */
	public static void writeFrame(OutputStream out, byte[] frame) throws IOException {
		if (frame == null || frame.length == 0 || frame.length > MAX_FRAME_BYTES) {
			throw new IllegalArgumentException("invalid link frame length");
		}
		DataOutputStream data = new DataOutputStream(out);
		data.writeInt(frame.length);
		data.write(frame);
		data.flush();
	}

	/** One frame, or null when the other side closed the link cleanly. */
	public static byte[] readFrame(InputStream in) throws IOException, LinkException {
		DataInputStream data = new DataInputStream(in);
		int length;
		try {
			length = data.readInt();
		} catch (java.io.EOFException exception) {
			return null;
		}
		if (length < 1 || length > MAX_FRAME_BYTES) {
			throw new LinkException(REFUSE_MALFORMED, "invalid link frame length");
		}
		byte[] frame = new byte[length];
		data.readFully(frame);
		return frame;
	}

	/**
	 * Child side of the handshake: read the hello, answer accept or refuse, and return normally only
	 * for an accepted link. A hello that parsed but is refused (wrong version or token) gets an
	 * explicit refuse frame before the exception. A hello that does not parse at all ends as a bare
	 * close: there is no trustworthy peer to answer yet.
	 */
	public static void serveHandshake(InputStream in, OutputStream out, byte[] expectedToken)
		throws IOException, LinkException {
		Hello hello = readHello(in);
		if (hello.version() != VERSION) {
			writeRefuse(out, REFUSE_VERSION);
			throw new LinkException(REFUSE_VERSION, "link protocol version mismatch");
		}
		if (expectedToken == null || expectedToken.length != TOKEN_BYTES
			|| !MessageDigest.isEqual(hello.token(), expectedToken)) {
			writeRefuse(out, REFUSE_TOKEN);
			throw new LinkException(REFUSE_TOKEN, "link token mismatch");
		}
		writeAccept(out);
	}

	/** The token a launch hands to its child: 32 random bytes, never logged or placed on the command line. */
	public static byte[] randomToken(java.security.SecureRandom random) {
		byte[] token = new byte[TOKEN_BYTES];
		random.nextBytes(token);
		return token;
	}

	/** One failure frame: the kind byte, then the reason. */
	public static byte[] failureFrame(int reason) {
		return new byte[]{FRAME_FAILURE, (byte) reason};
	}

	/** One session frame: the kind byte, then the session the real server accepted. */
	public static byte[] sessionFrame(java.util.UUID session) {
		if (session == null) throw new IllegalArgumentException("no session to send");
		byte[] frame = new byte[17];
		frame[0] = FRAME_SESSION;
		java.nio.ByteBuffer.wrap(frame, 1, 16).putLong(session.getMostSignificantBits())
			.putLong(session.getLeastSignificantBits());
		return frame;
	}

	/** The session a frame names, or null for a frame that is not a session frame. */
	public static java.util.UUID sessionOf(byte[] frame) {
		if (frame == null || frame.length != 17 || frame[0] != FRAME_SESSION) {
			return null;
		}
		var buffer = java.nio.ByteBuffer.wrap(frame, 1, 16);
		return new java.util.UUID(buffer.getLong(), buffer.getLong());
	}

	/** One release frame: the kind byte, the dimension's length and bytes, then the chunk's two ints. */
	public static byte[] releaseFrame(String dimension, int chunkX, int chunkZ) {
		java.util.Objects.requireNonNull(dimension, "dimension");
		byte[] name = dimension.getBytes(java.nio.charset.StandardCharsets.UTF_8);
		if (name.length == 0 || name.length > MAX_RELEASE_DIMENSION_BYTES) {
			throw new IllegalArgumentException("a release frame names a dimension of 1 to "
				+ MAX_RELEASE_DIMENSION_BYTES + " bytes, not " + name.length);
		}
		var frame = java.nio.ByteBuffer.allocate(2 + name.length + 8);
		frame.put(FRAME_RELEASE).put((byte) name.length).put(name).putInt(chunkX).putInt(chunkZ);
		return frame.array();
	}

	/** The chunk a frame releases, or null for a frame that is not a release. */
	public static Released releasedOf(byte[] frame) {
		if (frame == null || frame.length < 11 || frame[0] != FRAME_RELEASE) return null;
		int length = frame[1] & 0xFF;
		if (length < 1 || length > MAX_RELEASE_DIMENSION_BYTES || frame.length != 2 + length + 8) return null;
		var buffer = java.nio.ByteBuffer.wrap(frame, 2, length + 8);
		byte[] name = new byte[length];
		buffer.get(name);
		String dimension = new String(name, java.nio.charset.StandardCharsets.UTF_8);
		return new Released(dimension, buffer.getInt(), buffer.getInt());
	}

	/** The chunk one release frame names. */
	public record Released(String dimension, int chunkX, int chunkZ) {
	}

	/** The failure reason of a frame, or -1 for a frame that is not a failure report. */
	public static int failureReason(byte[] frame) {
		if (frame == null || frame.length != 2 || frame[0] != FRAME_FAILURE) {
			return -1;
		}
		return frame[1] & 0xFF;
	}

	public static String tokenToText(byte[] token) {
		return java.util.HexFormat.of().formatHex(token);
	}

	public static byte[] tokenFromText(String text) {
		if (text == null) {
			return null;
		}
		try {
			byte[] token = java.util.HexFormat.of().parseHex(text.trim());
			return token.length == TOKEN_BYTES ? token : null;
		} catch (IllegalArgumentException exception) {
			return null;
		}
	}

	private static void readMagic(DataInputStream data) throws IOException, LinkException {
		if (data.readInt() != MAGIC) {
			throw new LinkException(REFUSE_MALFORMED, "not a CoWorld link");
		}
	}
}
