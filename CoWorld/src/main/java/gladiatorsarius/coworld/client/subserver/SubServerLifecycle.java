package gladiatorsarius.coworld.client.subserver;

import java.io.IOException;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.concurrent.atomic.AtomicReference;

import gladiatorsarius.coworld.common.cyclesync.CycleRelay;
import gladiatorsarius.coworld.common.protocol.GroupRelay;
import gladiatorsarius.coworld.common.protocol.SubServerLink;
import gladiatorsarius.coworld.common.protocol.SubServerLink.LinkException;

/**
 * The sub-server's stages and its client-owned lifetime ({@code docs/client-server-bootstrap.md}):
 * negotiation, sync/revalidation, startup without ownership, handover, active simulation, then
 * hand-back and shutdown.
 *
 * <p>The lifecycle owns the child process, the loopback link and the revision retention pin. Starting
 * never grants ownership: {@link #handoverCommitted()} is the only way into {@link Stage#ACTIVE}, and
 * the handover lane calls it. Any failure stops the child and leaves the client running; the real
 * server then reclaims.
 *
 * <p>The stage is a volatile value and transitions only swap it under a short lock. Launch, hand-back
 * and the link reader do their I/O outside that lock, so {@link #tick(long)} on the hot path never
 * waits for a socket or a process.
 */
public final class SubServerLifecycle implements AutoCloseable {
	public enum Stage {
		NEGOTIATION,
		SYNC_REVALIDATION,
		STARTUP_WITHOUT_OWNERSHIP,
		HANDOVER,
		ACTIVE,
		HAND_BACK_SHUTDOWN,
		FAILED,
		CLOSED
	}

	/** Opens the loopback link. Production uses {@link SubServerTransport#connect}; tests replace it. */
	public interface LinkFactory {
		SubServerTransport connect(int port, byte[] token, long timeoutMillis) throws IOException, LinkException;
	}

	private final SubServerProcess process;
	private final LinkFactory links;
	private final SubServerTpsMeter meter;
	private final SubServerProcess.Log log;
	private final long connectTimeoutMillis;
	private final AtomicReference<Stage> stage = new AtomicReference<>(Stage.NEGOTIATION);
	private volatile SubServerTransport link;
	private volatile Consumer<byte[]> frameHandler;
	private volatile Consumer<byte[]> groupHandler = frame -> {
	};
	private volatile Consumer<byte[]> cycleHandler = frame -> {
	};
	private volatile Runnable linkClosedHandler = () -> {
	};
	private volatile IntConsumer failureHandler = reason -> {
	};
	private volatile AutoCloseable retention;
	private boolean readerStarted;

	public SubServerLifecycle(SubServerProcess process, LinkFactory links, SubServerTpsMeter meter,
							  SubServerProcess.Log log, long connectTimeoutMillis) {
		this.process = Objects.requireNonNull(process, "process");
		this.links = Objects.requireNonNull(links, "links");
		this.meter = Objects.requireNonNull(meter, "meter");
		this.log = Objects.requireNonNull(log, "log");
		if (connectTimeoutMillis <= 0) {
			throw new IllegalArgumentException("invalid link timeout");
		}
		this.connectTimeoutMillis = connectTimeoutMillis;
	}

	public Stage stage() {
		return stage.get();
	}

	/** The verified revision and launch plan are accepted; negotiation is over. */
	public void planned() {
		advance(Stage.NEGOTIATION, Stage.SYNC_REVALIDATION);
	}

	/**
	 * Starts the child and connects the loopback link. The sub-server is now running without
	 * ownership. A failed start or handshake stops the child and leaves the lifecycle failed.
	 */
	public void launch(byte[] token, AutoCloseable revisionRetention) throws IOException {
		retention = revisionRetention;
		advance(Stage.SYNC_REVALIDATION, Stage.STARTUP_WITHOUT_OWNERSHIP);
		try {
			process.start();
			OptionalInt port = process.linkPort();
			if (port.isEmpty()) {
				throw new IOException("sub-server announced no link port");
			}
			link = links.connect(port.getAsInt(), token, connectTimeoutMillis);
			if (stage.get() != Stage.STARTUP_WITHOUT_OWNERSHIP) {
				// A failure or a handover during the blocking connect moved this launch on. The catch below runs the
				// same fail() that any other launch failure runs, and that closes this link and stops this child, so
				// the branch only has to refuse.
				throw new IOException("sub-server stopped during launch");
			}
			startReader();
			log.line(SubServerProcess.TAG + " link established port=" + port.getAsInt());
		} catch (IOException | LinkException | RuntimeException exception) {
			fail("launch: " + exception.getMessage());
			throw exception instanceof IOException io ? io : new IOException(exception);
		}
	}

	/** Ownership is committed by the handover lane; only then does the sub-server tick as owner. */
	public void handoverCommitted() {
		advance(Stage.STARTUP_WITHOUT_OWNERSHIP, Stage.HANDOVER);
		advance(Stage.HANDOVER, Stage.ACTIVE);
	}

	/** One completed sub-server tick, measured but not acted on. */
	public Optional<SubServerTpsMeter.Sample> tick(long nowNanos) {
		if (stage.get() != Stage.ACTIVE) {
			return Optional.empty();
		}
		return meter.tick(nowNanos);
	}

	/** Clean shutdown: close the link, stop the child, release the revision pin and keep the cache. */
	public void handBack() {
		Stage previous = stage.getAndUpdate(current ->
			current == Stage.CLOSED ? current : Stage.HAND_BACK_SHUTDOWN);
		if (previous == Stage.CLOSED) {
			return;
		}
		if (previous == Stage.FAILED) {
			log.line(SubServerProcess.TAG + " handing back after a failure");
		} else if (previous != Stage.HAND_BACK_SHUTDOWN) {
			log.line(SubServerProcess.TAG + " handing back and shutting down");
		}
		closeLink();
		process.stop();
		releaseRetention();
		stage.set(Stage.CLOSED);
	}

	/** A sub-server-only failure: stop the child, report it, and leave the client running. */
	public void fail(String reason) {
		Stage previous = stage.getAndUpdate(current ->
			current == Stage.CLOSED || current == Stage.FAILED ? current : Stage.FAILED);
		if (previous == Stage.CLOSED || previous == Stage.FAILED) {
			return;
		}
		log.line(SubServerProcess.TAG + " failed reason=" + reason);
		closeLink();
		process.stop();
		releaseRetention();
	}

	@Override
	public void close() {
		handBack();
	}

	/**
	 * Reads the link. A reported sub-server-only failure ends the lifecycle immediately so the real
	 * server can reclaim; a closed link ends it as a failure unless a clean hand-back is in progress.
	 */
	private void startReader() {
		synchronized (stage) {
			if (readerStarted) {
				return;
			}
			readerStarted = true;
		}
		Thread thread = new Thread(this::readLink, "coworld-subserver-link-reader");
		thread.setDaemon(true);
		thread.start();
	}

	/**
	 * Writes one frame to the child over the loopback link. Refuses before the link exists and after it is gone,
	 * so a caller cannot write into a child that is not there.
	 */
	public void send(byte[] frame) throws IOException {
		SubServerTransport current = link;
		if (current == null) {
			throw new IOException("no child link");
		}
		current.send(frame);
	}

	/**
	 * Receives the reason of a failure the child reported on the link, on the reader thread, before the child is
	 * stopped. The client uses it to tell the real server, so ownership is reclaimed without the heartbeat timeout.
	 */
	public void onFailure(IntConsumer handler) {
		this.failureHandler = Objects.requireNonNull(handler, "failure handler");
	}

	/** Receives a group's install answer on the reader thread, so the client can relay it to the real server. */
	public void onGroupInstalled(Consumer<byte[]> handler) {
		this.groupHandler = Objects.requireNonNull(handler, "group handler");
	}

	/** Receives a completed-cycle frame on the reader thread, so the client can relay it to the real server. */
	public void onCycle(Consumer<byte[]> handler) {
		this.cycleHandler = Objects.requireNonNull(handler, "cycle handler");
	}

	/**
	 * Tells {@code handler} when the link closes, on whichever thread closed it. The link ends by itself when the child
	 * reports a failure or exits, and nothing about that path runs through the hand-back, so a holder of the link is
	 * told here or not at all.
	 */
	public void onLinkClosed(Runnable handler) {
		this.linkClosedHandler = Objects.requireNonNull(handler, "link closed handler");
	}

	/**
	 * Hands every frame that is neither a reported failure nor a completed cycle to {@code handler}, on the reader
	 * thread. The handover
	 * lane sets this so the child's messages reach the real server; until it does, frames are only logged.
	 */
	public void onFrame(Consumer<byte[]> handler) {
		this.frameHandler = handler;
	}

	private void readLink() {
		SubServerTransport current = link;
		if (current == null) {
			return;
		}
		try {
			byte[] frame;
			while ((frame = current.receive()) != null) {
				int reason = SubServerLink.failureReason(frame);
				if (reason >= 0) {
					reportFailure(reason);
					fail("reported reason=" + reason);
					return;
				}
				if (CycleRelay.isCycleFrame(frame)) {
					cycleHandler.accept(frame);
					continue;
				}
				if (GroupRelay.isInstalledFrame(frame)) {
					groupHandler.accept(frame);
					continue;
				}
				var handler = frameHandler;
				if (handler != null) {
					handler.accept(frame);
				} else {
					log.line(SubServerProcess.TAG + " inbound frame bytes=" + frame.length);
				}
			}
			linkEnded("link closed by the child");
		} catch (IOException | LinkException exception) {
			linkEnded("link ended: " + exception.getMessage());
		}
	}

	/** Tells the failure handler once; a handler that throws must not keep the child running. */
	private void reportFailure(int reason) {
		try {
			failureHandler.accept(reason);
		} catch (RuntimeException exception) {
			log.line(SubServerProcess.TAG + " failure report not sent reason=" + exception.getMessage());
		}
	}

	private void linkEnded(String reason) {
		if (stage.get() == Stage.HAND_BACK_SHUTDOWN || stage.get() == Stage.CLOSED) {
			return;
		}
		fail(reason);
	}

	private void closeLink() {
		SubServerTransport current = link;
		link = null;
		if (current != null) {
			current.close();
		}
		// The link is what a caller writes into, so the moment it is gone is the moment the last handle to it must go
		// too: a holder that kept the old link writes into a child that is no longer there and reports each frame as
		// a failure of its own making. Run 53124710495 is that - the child failed at 10:27:35 and the disconnect asked
		// it for cached chunks nineteen seconds later, five frames into a link that had already closed.
		try {
			linkClosedHandler.run();
		} catch (RuntimeException exception) {
			log.line(SubServerProcess.TAG + " link close not reported reason=" + exception.getMessage());
		}
	}

	private void releaseRetention() {
		AutoCloseable held = retention;
		retention = null;
		if (held != null) {
			try {
				held.close();
			} catch (Exception exception) {
				log.line(SubServerProcess.TAG + " revision pin not released: " + exception.getMessage());
			}
		}
	}

	private void advance(Stage expected, Stage next) {
		if (!stage.compareAndSet(expected, next)) {
			throw new IllegalStateException("cannot move from " + stage.get() + " to " + next);
		}
	}
}
