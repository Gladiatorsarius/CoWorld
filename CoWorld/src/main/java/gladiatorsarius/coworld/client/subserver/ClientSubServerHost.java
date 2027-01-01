package gladiatorsarius.coworld.client.subserver;

import gladiatorsarius.coworld.common.protocol.SubServerLink;

import java.io.IOException;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * The client's one child sub-server: it starts the child for an accepted handshake, keeps the lifecycle, and
 * gives the handover lane a link to write into.
 *
 * <p>Nothing else on the client may start a child. A client owns at most one, so a second start while one runs
 * is refused rather than replacing it: replacing would strand the running child's ownership, and the real server
 * has already been told which session it handed to.
 *
 * <p>The host owns the child's whole life: start, tick, handover commit, hand-back and close. The handover lane
 * only ever holds {@link #send}, which answers "no child" while none runs, so a message that arrives before the
 * child exists is dropped by the relay instead of being replayed later against a transfer the server may have
 * aborted.
 *
 * <p>Client thread only, like the lifecycle it wraps.
 */
public final class ClientSubServerHost implements AutoCloseable {
	/** Builds the process for one plan. Production passes the real launcher; tests pass a fake child. */
	@FunctionalInterface
	public interface ProcessFactory {
		SubServerProcess create(SubServerRuntime.Plan plan);
	}

	private final ProcessFactory processes;
	private final SubServerLifecycle.LinkFactory links;
	private final SubServerProcess.Log log;
	private final long connectTimeoutMillis;
	private final AtomicReference<SubServerLifecycle> current = new AtomicReference<>();
	private volatile Consumer<byte[]> frameHandler = frame -> {
	};
	private volatile IntConsumer failureHandler = reason -> {
	};
	private volatile Consumer<byte[]> groupHandler = frame -> {
	};
	private volatile Consumer<byte[]> cycleHandler = frame -> {
	};
	private volatile Runnable linkClosedHandler = () -> {
	};
	private volatile UUID session;

	public ClientSubServerHost(ProcessFactory processes, SubServerLifecycle.LinkFactory links,
							   SubServerProcess.Log log, long connectTimeoutMillis) {
		this.processes = Objects.requireNonNull(processes, "processes");
		this.links = Objects.requireNonNull(links, "links");
		this.log = Objects.requireNonNull(log, "log");
		if (connectTimeoutMillis <= 0) {
			throw new IllegalArgumentException("invalid link timeout");
		}
		this.connectTimeoutMillis = connectTimeoutMillis;
	}

	/**
	 * Starts the child for this plan and opens its link. The plan carries the token and the revision retention,
	 * so the child starts from exactly the revision the handshake admitted.
	 *
	 * <p>This host takes the plan's revision pin. Either the lifecycle holds it and releases it when the child is
	 * closed, or the start is refused here and the pin is released before the refusal leaves, because nobody else
	 * has a handle on it: the caller built the plan and the lane only releases a pin for a plan it never passed on.
	 *
	 * @return false when a child is already running, so the caller keeps the one it has
	 */
	public boolean start(SubServerRuntime.Plan plan) throws IOException {
		Objects.requireNonNull(plan, "plan");
		if (running()) {
			release(plan);
			return false;
		}
		SubServerLifecycle lifecycle;
		try {
			lifecycle = new SubServerLifecycle(processes.create(plan), links, new SubServerTpsMeter(1), log,
				connectTimeoutMillis);
		} catch (RuntimeException refused) {
			release(plan);
			throw refused;
		}
		lifecycle.onFrame(frame -> frameHandler.accept(frame));
		lifecycle.onFailure(reason -> failureHandler.accept(reason));
		lifecycle.onCycle(frame -> cycleHandler.accept(frame));
		lifecycle.onGroupInstalled(frame -> groupHandler.accept(frame));
		lifecycle.onLinkClosed(() -> linkClosedHandler.run());
		current.set(lifecycle);
		lifecycle.planned();
		if (session == null) {
			// Nothing to close: launch is what starts the child and stores the pin, and it has not run yet.
			current.compareAndSet(lifecycle, null);
			release(plan);
			throw new IllegalStateException("no accepted session to send the child");
		}
		try {
			lifecycle.launch(plan.token(), plan.retention());
			lifecycle.send(SubServerLink.sessionFrame(session));
		} catch (IOException | RuntimeException exception) {
			// launch stored the pin before it could fail, so closing the lifecycle is what releases it here.
			current.compareAndSet(lifecycle, null);
			lifecycle.close();
			throw exception;
		}
		return true;
	}

	/** Releases a plan's revision pin on a path where no lifecycle took it, so a refused start holds nothing. */
	private void release(SubServerRuntime.Plan plan) {
		try {
			plan.retention().close();
		} catch (Exception exception) {
			log.line(SubServerProcess.TAG + " revision pin not released: " + exception.getMessage());
		}
	}

	/** Receives the reason of a failure the running child reported, for a lane that must tell the real server. */
	public void onFailure(IntConsumer handler) {
		this.failureHandler = Objects.requireNonNull(handler, "failure handler");
	}

	/**
	 * The session the real server accepted for this connection. The child is told it as soon as the link is up, so a
	 * commit can be attributed to this child rather than to the other sub-server of a sub-to-sub handover.
	 */
	public void session(UUID accepted) {
		this.session = Objects.requireNonNull(accepted, "session");
	}

	/**
	 * Tells a child that is already running the session the real server accepted for the new connection.
	 *
	 * <p>A child launched for an earlier session keeps that one and refuses every snapshot of the new session as
	 * "another session", so the unit being prepared never installs and the prepare wait expires. The frame is the same
	 * one the launch sends, so nothing new goes on the link: a child that is told accepts the replacement, which is
	 * what {@link SubServerOwnership} already allows.
	 *
	 * @return whether a running child was told
	 */
	public boolean retellSession(UUID accepted) {
		this.session = Objects.requireNonNull(accepted, "session");
		SubServerLifecycle lifecycle = current.get();
		if (lifecycle == null) {
			log.line(SubServerProcess.TAG + " session not told: no child is running");
			return false;
		}
		if (lifecycle.stage() == SubServerLifecycle.Stage.FAILED
			|| lifecycle.stage() == SubServerLifecycle.Stage.CLOSED) {
			log.line(SubServerProcess.TAG + " session not told: the child is " + lifecycle.stage());
			return false;
		}
		try {
			lifecycle.send(SubServerLink.sessionFrame(accepted));
			return true;
		} catch (IOException | RuntimeException exception) {
			log.line(SubServerProcess.TAG + " session not told to the running child: " + exception.getMessage());
			return false;
		}
	}

	/** Receives the running child's group install answers, for a lane that relays them to the real server. */
	public void onGroupInstalled(Consumer<byte[]> handler) {
		this.groupHandler = Objects.requireNonNull(handler, "group handler");
	}

	/** Receives the running child's completed-cycle frames, for a lane that relays them to the real server. */
	public void onCycle(Consumer<byte[]> handler) {
		this.cycleHandler = Objects.requireNonNull(handler, "cycle handler");
	}

	/**
	 * Tells {@code handler} when this child's link closes, whoever closed it. The lane installs the bridge's link once and
	 * has no other way to hear that the child ended by itself, so without this the bridge keeps a link that throws.
	 */
	public void onLinkClosed(Runnable handler) {
		this.linkClosedHandler = Objects.requireNonNull(handler, "link closed handler");
	}

	/** Whether a child is running and has not failed or closed. */
	public boolean running() {
		SubServerLifecycle lifecycle = current.get();
		return lifecycle != null && lifecycle.stage() != SubServerLifecycle.Stage.FAILED
			&& lifecycle.stage() != SubServerLifecycle.Stage.CLOSED;
	}

	/** Writes one handover frame to the child, or refuses when no child link exists. */
	public void send(byte[] frame) throws IOException {
		SubServerLifecycle lifecycle = current.get();
		if (lifecycle == null) {
			throw new IOException("no child");
		}
		lifecycle.send(frame);
	}

	/** Frames the child sends that are not a reported failure, on the link's reader thread. */
	public void onFrame(Consumer<byte[]> handler) {
		this.frameHandler = Objects.requireNonNull(handler, "handler");
	}

	/** Measures one tick of the child's reported TPS, while it is active. */
	public Optional<SubServerTpsMeter.Sample> tick(long nowNanos) {
		SubServerLifecycle lifecycle = current.get();
		return lifecycle == null ? Optional.empty() : lifecycle.tick(nowNanos);
	}

	/** The handover committed, so the child now simulates the unit it was handed. */
	public void handoverCommitted() {
		SubServerLifecycle lifecycle = current.get();
		if (lifecycle != null) {
			lifecycle.handoverCommitted();
		}
	}

	/** Hands the unit back: the child stops and the client keeps running. */
	public void handBack() {
		SubServerLifecycle lifecycle = current.get();
		if (lifecycle != null) {
			lifecycle.handBack();
		}
	}

	/** The child failed: it stops, and the client keeps running without one. */
	public void fail(String reason) {
		SubServerLifecycle lifecycle = current.get();
		if (lifecycle != null) {
			lifecycle.fail(reason);
		}
	}

	public Optional<SubServerLifecycle.Stage> stage() {
		SubServerLifecycle lifecycle = current.get();
		return lifecycle == null ? Optional.empty() : Optional.of(lifecycle.stage());
	}

	@Override
	public void close() {
		SubServerLifecycle lifecycle = current.getAndSet(null);
		if (lifecycle != null) {
			lifecycle.close();
		}
	}
}
