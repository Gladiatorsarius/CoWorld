package gladiatorsarius.coworld.client.subserver;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.Objects;

import gladiatorsarius.coworld.common.protocol.SubServerLink;
import gladiatorsarius.coworld.common.protocol.SubServerLink.LinkException;

/**
 * The client end of the loopback link to its own sub-server process
 * ({@code docs/client-server-bootstrap.md}). It connects only to the loopback address the child
 * announced, proves the launch token, and then carries opaque frames.
 *
 * <p>The client stays the single real-server endpoint. Nothing written here names the real server,
 * and the child never receives its address.
 */
public final class SubServerTransport implements AutoCloseable {
	private final Socket socket;
	private final InputStream in;
	private final OutputStream out;

	private SubServerTransport(Socket socket, InputStream in, OutputStream out) {
		this.socket = socket;
		this.in = in;
		this.out = out;
	}

	/** Connects to the announced child port and completes the token handshake. */
	public static SubServerTransport connect(int port, byte[] token, long timeoutMillis)
		throws IOException, LinkException {
		if (port <= 0 || port > 0xFFFF) {
			throw new IllegalArgumentException("invalid link port");
		}
		Socket socket = new Socket();
		try {
			int timeout = (int) Math.max(1, Math.min(Integer.MAX_VALUE, timeoutMillis));
			socket.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), timeout);
			socket.setTcpNoDelay(true);
			// A child that accepts and never answers must not hold the launch open.
			socket.setSoTimeout(timeout);
			return handshake(socket, socket.getInputStream(), socket.getOutputStream(), token);
		} catch (IOException | LinkException | RuntimeException exception) {
			closeQuietly(socket);
			throw exception;
		}
	}

	/** A transport over streams the caller owns, used where no socket is involved. */
	static SubServerTransport over(InputStream in, OutputStream out, byte[] token)
		throws IOException, LinkException {
		return handshake(null, Objects.requireNonNull(in, "input"), Objects.requireNonNull(out, "output"), token);
	}

	private static SubServerTransport handshake(Socket socket, InputStream in, OutputStream out, byte[] token)
		throws IOException, LinkException {
		SubServerLink.writeHello(out, token);
		SubServerLink.awaitAccept(in);
		if (socket != null) {
			// The handshake timeout is not the link's timeout: an idle link stays open.
			socket.setSoTimeout(0);
		}
		return new SubServerTransport(socket, in, out);
	}

	/**
	 * Write one frame to the child. Three threads write this link - the launch on the main thread, the client tick's
	 * relay on the netty thread, and the hand-over relay - and a frame is several writes, so an unsynchronized send
	 * lets a group frame larger than one write interleave with another and arrive as garbage the child drops.
	 */
	public void send(byte[] frame) throws IOException {
		synchronized (out) {
			SubServerLink.writeFrame(out, frame);
		}
	}

	/** One frame, or null once the child closed the link. */
	public byte[] receive() throws IOException, LinkException {
		return SubServerLink.readFrame(in);
	}

	/** The socket's read timeout, or -1 without a socket. A live link has none. */
	int socketTimeoutMillis() {
		if (socket == null) {
			return -1;
		}
		try {
			return socket.getSoTimeout();
		} catch (java.net.SocketException exception) {
			return -1;
		}
	}

	@Override
	public void close() {
		if (socket != null) {
			closeQuietly(socket);
		}
	}

	/** The bytes a child writes for an accepted link; used by the launch's own tests. */
	static byte[] acceptBytes() {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		try {
			SubServerLink.writeAccept(out);
		} catch (IOException exception) {
			throw new IllegalStateException(exception);
		}
		return out.toByteArray();
	}

	private static void closeQuietly(Socket socket) {
		try {
			socket.close();
		} catch (IOException ignored) {
			// Closing a socket that the child already closed has nothing left to release.
		}
	}
}
