package gladiatorsarius.coworld.client.subserver;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import gladiatorsarius.coworld.common.protocol.SubServerLink;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ClientSubServerHostTest {
	private static final byte[] TOKEN = new byte[SubServerLink.TOKEN_BYTES];

	static {
		java.util.Arrays.fill(TOKEN, (byte) 7);
	}

	@TempDir
	Path temp;

	/**
	 * How long the harness lets a launch take. The fake child announces its port and answers the handshake the moment it
	 * is asked, so nothing here is waiting on a real child: the budget only has to outlast a stalled scheduler. It did
	 * not, at 2,000 ms for the announcement and 1,000 ms for the connect, and the same test failed intermittently under
	 * PIT's loaded minion - once killing the main push build's mutation job and once the staged build's - while passing
	 * everywhere else. No test proves anything through these numbers, so they are generous rather than tuned.
	 */
	private static final long LAUNCH_BUDGET_MILLIS = 20_000;

	private final List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
	private final ByteArrayOutputStream outbound = new ByteArrayOutputStream();

	@Test
	void startsAChildForTheAcceptedHandshake() throws IOException {
		FakeChild child = FakeChild.announcing(1);
		ClientSubServerHost host = host(child);

		assertTrue(host.start(plan()));
		awaitStage(host, SubServerLifecycle.Stage.STARTUP_WITHOUT_OWNERSHIP);
		assertTrue(host.running());
		host.close();
	}

	@Test
	void tellsARunningChildTheSessionOfANewConnection() throws IOException {
		FakeChild child = FakeChild.announcing(1);
		ClientSubServerHost host = host(child);
		host.start(plan());
		awaitStage(host, SubServerLifecycle.Stage.STARTUP_WITHOUT_OWNERSHIP);

		java.util.UUID accepted = new java.util.UUID(0L, 0xBB);
		assertTrue(host.retellSession(accepted), "a child that is running is told the new session");

		// A child launched for an earlier session refuses every snapshot of the new one as another session until the
		// new session reaches it, so the frame is what the link has to carry.
		byte[] expected = SubServerLink.sessionFrame(accepted);
		byte[] written = outbound.toByteArray();
		assertArrayEquals(expected,
			java.util.Arrays.copyOfRange(written, written.length - expected.length, written.length));
		host.close();
	}

	@Test
	void tellsNoChildWhenNoneRuns() {
		ClientSubServerHost host = host(FakeChild.announcing(1));
		assertFalse(host.retellSession(new java.util.UUID(0L, 0xCC)),
			"a session nothing is running for is stored and goes out with the launch");
	}

	@Test
	void refusesASecondChildWhileOneRuns() throws IOException {
		FakeChild child = FakeChild.announcing(1);
		ClientSubServerHost host = host(child);

		assertTrue(host.start(plan()));
		awaitStage(host, SubServerLifecycle.Stage.STARTUP_WITHOUT_OWNERSHIP);
		assertFalse(host.start(plan()), "a client owns one child, so a second start is refused");
		host.close();
	}

	@Test
	void sendsAFrameToTheRunningChild() throws IOException {
		FakeChild child = FakeChild.announcing(1);
		ClientSubServerHost host = host(child);
		host.start(plan());
		awaitStage(host, SubServerLifecycle.Stage.STARTUP_WITHOUT_OWNERSHIP);

		host.send(new byte[]{9, 8, 7});

		// The link writes its own token first, so the frame is what arrives after it.
		byte[] written = outbound.toByteArray();
		assertArrayEquals(new byte[]{9, 8, 7}, java.util.Arrays.copyOfRange(written, written.length - 3, written.length));
		host.close();
	}

	@Test
	void refusesToSendWhenNoChildRuns() {
		ClientSubServerHost host = host(FakeChild.announcing(1));

		assertThrows(IOException.class, () -> host.send(new byte[]{1}));
		assertTrue(host.stage().isEmpty());
	}

	@Test
	void aHandBackStopsTheChildAndLeavesTheClientRunning() throws IOException {
		FakeChild child = FakeChild.announcing(1);
		ClientSubServerHost host = host(child);
		host.start(plan());
		awaitStage(host, SubServerLifecycle.Stage.STARTUP_WITHOUT_OWNERSHIP);

		host.handBack();

		assertEquals(SubServerLifecycle.Stage.CLOSED, host.stage().orElseThrow());
		assertFalse(host.running());
		host.close();
	}

	@Test
	void noChildStartsBeforeTheSessionIsKnown() {
		FakeChild child = FakeChild.announcing(1);
		ClientSubServerHost host = host(child, false);

		assertThrows(IllegalStateException.class, () -> host.start(plan(() -> { })));

		assertFalse(host.running(), "a child that cannot be told its session is never left running");
		assertTrue(host.stage().isEmpty());

	}

	@Test
	void closingTwiceIsHarmless() throws IOException {
		FakeChild child = FakeChild.announcing(1);
		ClientSubServerHost host = host(child);
		host.start(plan());

		host.close();
		host.close();

		assertFalse(host.running());
	}

	@Test
	void aRefusedLaunchReleasesTheRevisionPin() {
		FakeChild child = FakeChild.announcing(1);
		ClientSubServerHost host = hostWithoutSession(child);
		var pin = new java.util.concurrent.atomic.AtomicBoolean();

		assertThrows(IllegalStateException.class, () -> host.start(planWithPin(pin)));

		assertTrue(pin.get(), "the refused launch left the revision pin held");
	}

	@Test
	void aRefusedSecondStartReleasesTheRevisionPin() throws IOException {
		FakeChild child = FakeChild.announcing(1);
		ClientSubServerHost host = host(child);
		assertTrue(host.start(plan()));
		awaitStage(host, SubServerLifecycle.Stage.STARTUP_WITHOUT_OWNERSHIP);
		var pin = new java.util.concurrent.atomic.AtomicBoolean();

		assertFalse(host.start(planWithPin(pin)), "a client owns one child, so a second start is refused");

		assertTrue(pin.get(), "the refused second start left the revision pin held");
		host.close();
	}

	@Test
	void aSessionFrameThatCannotBeWrittenStopsTheChild() throws IOException {
		// The launch writes the token and then the session frame, so a stream that fails inside the frame lets the
		// launch succeed and makes only the send fail.
		ClientSubServerHost probe = host(FakeChild.announcing(1), true, openLink(), outbound);
		assertTrue(probe.start(plan()));
		awaitStage(probe, SubServerLifecycle.Stage.STARTUP_WITHOUT_OWNERSHIP);
		int launched = outbound.size();
		probe.close();
		outbound.reset();

		FakeChild child = FakeChild.announcing(1);
		java.util.concurrent.atomic.AtomicBoolean pin = new java.util.concurrent.atomic.AtomicBoolean();
		ClientSubServerHost host = host(child, true, openLink(), failingAfter(launched - 1));

		// The stream fails inside the write that carries the session frame; whether that leaves the host as an
		// IOException or as the runtime failure the transport wrapped, the child and the pin must not be left behind.
		assertThrows(Exception.class, () -> host.start(planWithPin(pin)));

		assertTrue(child.stdinClosed() || child.wasDestroyed() || child.wasDestroyedForcibly(),
			"a child whose session frame could not be written is stopped");
		assertTrue(pin.get(), "and the revision pin it took is released");
		host.close();
	}

	@Test
	void aChildThatCannotBeCreatedReleasesThePinItWasGiven() {
		java.util.concurrent.atomic.AtomicBoolean pin = new java.util.concurrent.atomic.AtomicBoolean();
		ClientSubServerHost host = new ClientSubServerHost(plan -> {
			throw new IllegalStateException("no process for you");
		}, (port, token, timeout) -> null, log::add, 1_000);
		host.session(new java.util.UUID(0L, 0xAA));

		assertThrows(IllegalStateException.class, () -> host.start(planWithPin(pin)));

		assertTrue(pin.get(), "a start refused before a lifecycle existed gives the pin back");
		assertFalse(host.running());
	}

	@Test
	void aFrameFromTheChildReachesTheFrameHandler() throws IOException {
		List<byte[]> frames = new java.util.concurrent.CopyOnWriteArrayList<>();
		ClientSubServerHost host = host(FakeChild.announcing(1), true, linkWith(new byte[]{9, 9, 9}));
		host.onFrame(frames::add);

		assertTrue(host.start(plan()));
		awaitStage(host, SubServerLifecycle.Stage.STARTUP_WITHOUT_OWNERSHIP);
		await(() -> !frames.isEmpty(), "a plain frame reaches the host");

		assertArrayEquals(new byte[]{9, 9, 9}, frames.getFirst());
		host.close();
	}

	@Test
	void aReportedFailureReachesTheFailureHandler() throws IOException {
		List<Integer> reasons = new java.util.concurrent.CopyOnWriteArrayList<>();
		HeldFrames link = new HeldFrames(SubServerLink.failureFrame(2));
		ClientSubServerHost host = host(FakeChild.announcing(1), true, link.in());
		host.onFailure(reasons::add);

		assertTrue(host.start(plan()));
		link.release();
		await(() -> !reasons.isEmpty(), "the real server is told why the child stopped", 5_000_000_000L);

		assertEquals(List.of(2), reasons, "the real server is told why the child stopped");
		host.close();
	}

	@Test
	void aChildThatFailsOnItsOwnClosesTheInstalledLink() throws IOException {
		// The bridge installs one link for the child's whole life and only the hand-back clears it. A child that fails by
		// itself never passes through the hand-back, so the lane has to hear the link close here or it keeps writing
		// into a child that is gone: run 53124710495 asked a dead child for cached chunks nineteen seconds after it died.
		var closed = new java.util.concurrent.atomic.AtomicInteger();
		HeldFrames link = new HeldFrames(SubServerLink.failureFrame(5));
		ClientSubServerHost host = host(FakeChild.announcing(1), true, link.in());
		host.onLinkClosed(closed::incrementAndGet);

		assertTrue(host.start(plan()));
		link.release();
		await(() -> closed.get() > 0, "the installed link is dropped when the child ends by itself", 5_000_000_000L);

		host.close();
	}

	@Test
	void aLinkCloseHandlerThatThrowsIsReportedAndTheChildStillStops() throws IOException {
		// The close is reported from the lifecycle's own path, so a handler that throws there must not take the reader
		// down with it: the link is gone either way and the child stops as it would have.
		HeldFrames link = new HeldFrames(SubServerLink.failureFrame(5));
		ClientSubServerHost host = host(FakeChild.announcing(1), true, link.in());
		host.onLinkClosed(() -> {
			throw new IllegalStateException("the handler blew up");
		});

		assertTrue(host.start(plan()));
		link.release();
		await(() -> log.stream().anyMatch(line -> line.contains("link close not reported")),
			"a throwing close handler is reported", 5_000_000_000L);

		host.close();
	}

	@Test
	void aCompletedCycleReachesTheCycleHandler() throws IOException {
		List<byte[]> cycles = new java.util.concurrent.CopyOnWriteArrayList<>();
		ClientSubServerHost host = host(FakeChild.announcing(1), true, linkWith(cycleFrame()));
		host.onCycle(cycles::add);

		assertTrue(host.start(plan()));
		await(() -> !cycles.isEmpty(), "a completed cycle reaches the host");

		assertEquals(1, cycles.size());
		host.close();
	}

	@Test
	void anInstalledGroupReachesTheGroupHandler() throws IOException {
		List<byte[]> answers = new java.util.concurrent.CopyOnWriteArrayList<>();
		ClientSubServerHost host = host(FakeChild.announcing(1), true, linkWith(installedFrame()));
		host.onGroupInstalled(answers::add);

		assertTrue(host.start(plan()));
		await(() -> !answers.isEmpty(), "a group's install answer reaches the host");

		assertEquals(1, answers.size());
		host.close();
	}

	@Test
	void aChildThatCannotBeLaunchedIsStoppedAndItsPinReleased() {
		FakeChild child = FakeChild.announcing(1);
		java.util.concurrent.atomic.AtomicBoolean pin = new java.util.concurrent.atomic.AtomicBoolean();
		ClientSubServerHost host = host(child, true, openLink(), throwingOutput());

		assertThrows(IOException.class, () -> host.start(planWithPin(pin)));

		assertFalse(host.running());
		assertTrue(child.stdinClosed() || child.wasDestroyed() || child.wasDestroyedForcibly(),
			"a child whose launch failed is stopped rather than left running");
		assertTrue(pin.get(), "a launch that failed releases the revision pin it stored");
		host.close();
	}

	@Test
	void aSessionNothingRunsForIsReportedAsNotTold() {
		ClientSubServerHost host = host(FakeChild.announcing(1));

		assertFalse(host.retellSession(java.util.UUID.randomUUID()));

		assertTrue(log.stream().anyMatch(line -> line.contains("session not told: no child is running")),
			log.toString());
	}

	@Test
	void aSessionTheChildCannotBeToldIsReported() throws IOException {
		// The launch writes a fixed number of bytes, so a stream that accepts exactly those and then fails lets the
		// start succeed and the later session frame fail.
		ClientSubServerHost probe = host(FakeChild.announcing(1), true, openLink(), outbound);
		assertTrue(probe.start(plan()));
		awaitStage(probe, SubServerLifecycle.Stage.STARTUP_WITHOUT_OWNERSHIP);
		int launched = outbound.size();
		probe.close();
		outbound.reset();

		ClientSubServerHost host = host(FakeChild.announcing(1), true, openLink(), failingAfter(launched));
		assertTrue(host.start(plan()));
		awaitStage(host, SubServerLifecycle.Stage.STARTUP_WITHOUT_OWNERSHIP);

		assertFalse(host.retellSession(java.util.UUID.randomUUID()));

		assertTrue(log.stream().anyMatch(line -> line.contains("session not told to the running child")),
			log.toString());
		host.close();
	}

	@Test
	void anActiveChildIsTickedAndToldTheHandoverCommitted() throws IOException {
		ClientSubServerHost host = host(FakeChild.announcing(1));
		assertTrue(host.start(plan()));
		awaitStage(host, SubServerLifecycle.Stage.STARTUP_WITHOUT_OWNERSHIP);
		assertTrue(host.tick(1_000_000L).isEmpty(), "a child that has not been handed the unit reports no tps");

		host.handoverCommitted();

		assertEquals(SubServerLifecycle.Stage.ACTIVE, host.stage().orElseThrow());
		// The meter's first tick only opens its window, so the second one is what reports.
		assertTrue(host.tick(1_000_000L).isEmpty());
		assertTrue(host.tick(2_000_000L).isPresent(), "an active child reports its tps");
		host.close();
	}

	private ClientSubServerHost host(FakeChild child) {
		return host(child, true);
	}

	private ClientSubServerHost host(FakeChild child, boolean withSession) {
		AtomicReference<FakeChild> process = new AtomicReference<>(child);
		ClientSubServerHost host = new ClientSubServerHost(
			plan -> new SubServerProcess(plan, (command, directory) -> process.get(), log::add,
				new SubServerProcess.Limits(LAUNCH_BUDGET_MILLIS, 20), (condition, timeoutMillis) -> {
					long deadline = System.nanoTime() + timeoutMillis * 1_000_000L;
					while (System.nanoTime() < deadline) {
						if (condition.getAsBoolean()) {
							return true;
						}
						Thread.onSpinWait();
					}
					return condition.getAsBoolean();
				}),
			(port, token, timeout) -> SubServerTransport.over(openLink(), outbound, token),
			log::add, LAUNCH_BUDGET_MILLIS);
		if (withSession) {
			host.session(new java.util.UUID(0L, 0xAA));
		}
		return host;
	}

	private ClientSubServerHost hostWithoutSession(FakeChild child) {
		AtomicReference<FakeChild> process = new AtomicReference<>(child);
		return new ClientSubServerHost(
			plan -> new SubServerProcess(plan, (command, directory) -> process.get(), log::add,
				new SubServerProcess.Limits(LAUNCH_BUDGET_MILLIS, 20), (condition, timeoutMillis) -> {
					long deadline = System.nanoTime() + timeoutMillis * 1_000_000L;
					while (System.nanoTime() < deadline) {
						if (condition.getAsBoolean()) {
							return true;
						}
						Thread.onSpinWait();
					}
					return condition.getAsBoolean();
				}),
			(port, token, timeout) -> SubServerTransport.over(openLink(), outbound, token),
			log::add, LAUNCH_BUDGET_MILLIS);
	}

	private SubServerRuntime.Plan planWithPin(java.util.concurrent.atomic.AtomicBoolean pin) {
		return new SubServerRuntime.Plan(temp, List.of("java", "Main"), temp.resolve("token"), TOKEN, temp,
			() -> pin.set(true));
	}

	private static InputStream openLink() {
		byte[] accept = SubServerTransport.acceptBytes();
		return new InputStream() {
			private int index;

			@Override
			public int read() {
				if (index < accept.length) {
					return accept[index++] & 0xFF;
				}
				java.util.concurrent.locks.LockSupport.park();
				return -1;
			}
		};
	}

	private SubServerRuntime.Plan plan() {
		return plan(() -> { });
	}

	private SubServerRuntime.Plan plan(AutoCloseable retention) {
		return new SubServerRuntime.Plan(temp, List.of("java", "Main"), temp.resolve("token"), TOKEN, temp,
			retention);
	}

	@Test
	void aLinkTimeoutMustBePositive() {
		assertThrows(IllegalArgumentException.class, () -> new ClientSubServerHost(plan -> null,
			(port, token, timeout) -> null, log::add, 0));
	}

	@Test
	void closingTheHostStopsTheChildItStarted() throws IOException {
		FakeChild child = FakeChild.announcing(1);
		ClientSubServerHost host = host(child);
		assertTrue(host.start(plan()));
		awaitStage(host, SubServerLifecycle.Stage.STARTUP_WITHOUT_OWNERSHIP);

		host.close();

		assertFalse(host.running());
		assertTrue(child.stdinClosed() || child.wasDestroyed() || child.wasDestroyedForcibly(),
			"closing the host stops the child it started");
	}

	@Test
	void startingSendsTheAcceptedSessionToTheChild() throws IOException {
		ClientSubServerHost host = host(FakeChild.announcing(1));

		assertTrue(host.start(plan()));
		awaitStage(host, SubServerLifecycle.Stage.STARTUP_WITHOUT_OWNERSHIP);

		byte[] expected = SubServerLink.sessionFrame(new java.util.UUID(0L, 0xAA));
		byte[] written = outbound.toByteArray();
		assertArrayEquals(expected,
			java.util.Arrays.copyOfRange(written, written.length - expected.length, written.length),
			"the child is told the session as it starts");
		host.close();
	}

	@Test
	void failingARunningChildStopsIt() throws IOException {
		ClientSubServerHost host = host(FakeChild.announcing(1));
		assertTrue(host.start(plan()));
		awaitStage(host, SubServerLifecycle.Stage.STARTUP_WITHOUT_OWNERSHIP);

		host.fail("boom");

		awaitStage(host, SubServerLifecycle.Stage.FAILED);
		assertFalse(host.running());
		host.close();
	}

	@Test
	void aSessionIsNotToldToAChildThatFailed() throws IOException {
		ClientSubServerHost host = host(FakeChild.announcing(1));
		assertTrue(host.start(plan()));
		awaitStage(host, SubServerLifecycle.Stage.STARTUP_WITHOUT_OWNERSHIP);
		host.fail("boom");
		awaitStage(host, SubServerLifecycle.Stage.FAILED);

		assertFalse(host.retellSession(java.util.UUID.randomUUID()));

		assertTrue(log.stream().anyMatch(line -> line.contains("session not told: the child is")), log.toString());
		host.close();
	}

	@Test
	void withNoChildTheHostAnswersEveryCallHarmlessly() {
		ClientSubServerHost host = host(FakeChild.announcing(1));

		assertTrue(host.tick(1_000_000L).isEmpty());
		assertTrue(host.stage().isEmpty());
		assertFalse(host.running());
		host.handoverCommitted();
		host.fail("nothing running");
		host.handBack();
	}

	@Test
	void aRefusedStartReportsAPinItCouldNotRelease() throws IOException {
		ClientSubServerHost host = host(FakeChild.announcing(1));
		assertTrue(host.start(plan()));
		awaitStage(host, SubServerLifecycle.Stage.STARTUP_WITHOUT_OWNERSHIP);
		var second = new SubServerRuntime.Plan(temp, List.of("java", "Main"), temp.resolve("token2"),
			TOKEN, temp, () -> {
				throw new IllegalStateException("pin stuck");
			});

		// A child is already running, so this start is refused and the plan it took has to give its pin back.
		assertFalse(host.start(second));

		assertTrue(log.stream().anyMatch(line -> line.contains("revision pin not released")), log.toString());
		host.close();
	}

	private static void awaitStage(ClientSubServerHost host, SubServerLifecycle.Stage expected) {
		long deadline = System.nanoTime() + 2_000_000_000L;
		while (System.nanoTime() < deadline && host.stage().orElse(null) != expected) {
			Thread.onSpinWait();
		}
		assertEquals(expected, host.stage().orElse(null));
	}

	private ClientSubServerHost host(FakeChild child, boolean withSession, InputStream in) {
		return host(child, withSession, in, outbound);
	}

	private ClientSubServerHost host(FakeChild child, boolean withSession, InputStream in,
									 ByteArrayOutputStream out) {
		AtomicReference<FakeChild> process = new AtomicReference<>(child);
		ClientSubServerHost host = new ClientSubServerHost(
			plan -> new SubServerProcess(plan, (command, directory) -> process.get(), log::add,
				new SubServerProcess.Limits(LAUNCH_BUDGET_MILLIS, 20), (condition, timeoutMillis) -> {
					long deadline = System.nanoTime() + timeoutMillis * 1_000_000L;
					while (System.nanoTime() < deadline) {
						if (condition.getAsBoolean()) {
							return true;
						}
						Thread.onSpinWait();
					}
					return condition.getAsBoolean();
				}),
			(port, token, timeout) -> SubServerTransport.over(in, out, token),
			log::add, LAUNCH_BUDGET_MILLIS);
		if (withSession) {
			host.session(new java.util.UUID(0L, 0xAA));
		}
		return host;
	}

	/**
	 * A link that carries the accept and then holds the child's frames until the test releases them.
	 *
	 * <p>A child that reports a failure the moment its link is up races the launch: the reader can consume the frame and
	 * fail the lifecycle before {@code launch} reaches its own stage check, and the start then throws "sub-server
	 * stopped during launch" instead of returning. That is the flake that killed two chains on main - an IOException on
	 * the start line, one test of thousands, gone when the same test runs alone. Holding the frames makes the launch's
	 * outcome the test's decision instead of the scheduler's, and it is why the harness budgets were never the cause.
	 */
	private static final class HeldFrames {
		private final java.util.concurrent.CountDownLatch released = new java.util.concurrent.CountDownLatch(1);
		private final InputStream in;

		HeldFrames(byte[]... frames) {
			ByteArrayOutputStream tail = new ByteArrayOutputStream();
			for (byte[] frame : frames) {
				try {
					SubServerLink.writeFrame(tail, frame);
				} catch (IOException exception) {
					throw new AssertionError(exception);
				}
			}
			byte[] held = tail.toByteArray();
			InputStream afterRelease = new InputStream() {
				private int index;

				@Override
				public int read() throws IOException {
					try {
						released.await();
					} catch (InterruptedException interrupted) {
						Thread.currentThread().interrupt();
						throw new IOException("the held frames were never released", interrupted);
					}
					if (index < held.length) {
						return held[index++] & 0xFF;
					}
					java.util.concurrent.locks.LockSupport.park();
					return -1;
				}
			};
			this.in = new java.io.SequenceInputStream(
				new java.io.ByteArrayInputStream(SubServerTransport.acceptBytes()), afterRelease);
		}

		InputStream in() {
			return in;
		}

		void release() {
			released.countDown();
		}
	}

	private static InputStream linkWith(byte[]... frames) {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		bytes.writeBytes(SubServerTransport.acceptBytes());
		for (byte[] frame : frames) {
			try {
				SubServerLink.writeFrame(bytes, frame);
			} catch (IOException exception) {
				throw new AssertionError(exception);
			}
		}
		byte[] data = bytes.toByteArray();
		return new InputStream() {
			private int index;

			@Override
			public int read() {
				if (index < data.length) {
					return data[index++] & 0xFF;
				}
				java.util.concurrent.locks.LockSupport.park();
				return -1;
			}
		};
	}

	private static ByteArrayOutputStream throwingOutput() {
		return new ByteArrayOutputStream() {
			@Override
			public synchronized void write(int value) {
				throw new IllegalStateException("the child's stdin is gone");
			}

			@Override
			public synchronized void write(byte[] values, int offset, int length) {
				throw new IllegalStateException("the child's stdin is gone");
			}
		};
	}

	private static ByteArrayOutputStream failingAfter(int budget) {
		return new ByteArrayOutputStream() {
			@Override
			public synchronized void write(int value) {
				if (size() >= budget) {
					throw new IllegalStateException("the child's stdin is gone");
				}
				super.write(value);
			}

			@Override
			public synchronized void write(byte[] values, int offset, int length) {
				if (size() + length > budget) {
					throw new IllegalStateException("the child's stdin is gone");
				}
				super.write(values, offset, length);
			}
		};
	}

	private static byte[] cycleFrame() {
		var chunk = new gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk("minecraft:overworld", 0, 0);
		var cycle = new gladiatorsarius.coworld.common.protocol.CyclePackets.Cycle(1,
			java.util.Map.of(new gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History(
					"minecraft:overworld", java.util.UUID.fromString("00000000-0000-0000-0000-000000000007")),
				new gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier(0, 1,
					java.util.Map.of(chunk,
						new gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Boundary(1, 0)),
					java.util.Set.of())),
			java.util.Map.of());
		return gladiatorsarius.coworld.common.cyclesync.CycleRelay.frame(cycle);
	}

	private static byte[] installedFrame() {
		return gladiatorsarius.coworld.common.protocol.GroupRelay.installedFrame(
			new gladiatorsarius.coworld.common.protocol.GroupPackets.GroupInstalled(1L,
				net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft", "overworld"),
				java.util.UUID.fromString("00000000-0000-0000-0000-000000000008"), 1L, 0L, true));
	}

	private static void await(java.util.function.BooleanSupplier condition, String message) {
		await(condition, message, 1_000_000_000L);
	}

	/**
	 * Wait for a condition the case asserts on, not for a stage it passes through: under the mutation check the tests
	 * run in parallel minions on a loaded runner, and a wait on the road to the answer can give way before the answer
	 * does.
	 */
	private static void await(java.util.function.BooleanSupplier condition, String message, long patience) {
		long deadline = System.nanoTime() + patience;
		while (System.nanoTime() < deadline && !condition.getAsBoolean()) {
			Thread.onSpinWait();
		}
		assertTrue(condition.getAsBoolean(), message);
	}
}
