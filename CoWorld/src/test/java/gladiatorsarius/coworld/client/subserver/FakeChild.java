package gladiatorsarius.coworld.client.subserver;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** A child process the test controls, so supervision is checked without starting a JVM. */
final class FakeChild extends Process {
	private final InputStream stdout;
	private final InputStream stderr;
	private final Stdin stdin = new Stdin();
	private final boolean exitsOnStdinClose;
	private final boolean exitsOnDestroy;
	private volatile boolean alive = true;
	private volatile int exitCode;
	private volatile boolean destroyed;
	private volatile boolean destroyedForcibly;

	FakeChild(String stdoutText, String stderrText, boolean exitsOnStdinClose, boolean exitsOnDestroy) {
		this(new ByteArrayInputStream(stdoutText.getBytes(StandardCharsets.UTF_8)),
			new ByteArrayInputStream(stderrText.getBytes(StandardCharsets.UTF_8)), exitsOnStdinClose, exitsOnDestroy);
	}

	FakeChild(InputStream stdout, InputStream stderr, boolean exitsOnStdinClose, boolean exitsOnDestroy) {
		this.stdout = stdout;
		this.stderr = stderr;
		this.exitsOnStdinClose = exitsOnStdinClose;
		this.exitsOnDestroy = exitsOnDestroy;
	}

	static FakeChild announcing(int port) {
		return new FakeChild("coworld-link port=" + port + "\n", "", true, true);
	}

	void exitNow(int code) {
		alive = false;
		this.exitCode = code;
	}

	boolean stdinClosed() {
		return stdin.closed;
	}

	boolean wasDestroyed() {
		return destroyed;
	}

	boolean wasDestroyedForcibly() {
		return destroyedForcibly;
	}

	@Override
	public OutputStream getOutputStream() {
		return stdin;
	}

	@Override
	public InputStream getInputStream() {
		return stdout;
	}

	@Override
	public InputStream getErrorStream() {
		return stderr;
	}

	@Override
	public int waitFor() {
		return 0;
	}

	@Override
	public int exitValue() {
		if (alive) {
			throw new IllegalThreadStateException("still running");
		}
		return exitCode;
	}

	@Override
	public void destroy() {
		destroyed = true;
		if (exitsOnDestroy) {
			alive = false;
		}
	}

	@Override
	public Process destroyForcibly() {
		destroyedForcibly = true;
		alive = false;
		return this;
	}

	@Override
	public boolean isAlive() {
		return alive;
	}

	private final class Stdin extends OutputStream {
		private volatile boolean closed;

		@Override
		public void write(int value) {
		}

		@Override
		public void close() {
			closed = true;
			if (exitsOnStdinClose) {
				alive = false;
			}
		}
	}
}
