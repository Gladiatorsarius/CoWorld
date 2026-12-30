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

	private ClientSubServerHost host(FakeChild child) {
		return host(child, true);
	}

	private ClientSubServerHost host(FakeChild child, boolean withSession) {
		AtomicReference<FakeChild> process = new AtomicReference<>(child);
		ClientSubServerHost host = new ClientSubServerHost(
			plan -> new SubServerProcess(plan, (command, directory) -> process.get(), log::add,
				new SubServerProcess.Limits(2_000, 20), (condition, timeoutMillis) -> {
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
			log::add, 1_000);
		if (withSession) {
			host.session(new java.util.UUID(0L, 0xAA));
		}
		return host;
	}

	private ClientSubServerHost hostWithoutSession(FakeChild child) {
		AtomicReference<FakeChild> process = new AtomicReference<>(child);
		return new ClientSubServerHost(
			plan -> new SubServerProcess(plan, (command, directory) -> process.get(), log::add,
				new SubServerProcess.Limits(2_000, 20), (condition, timeoutMillis) -> {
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
			log::add, 1_000);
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

	private static void awaitStage(ClientSubServerHost host, SubServerLifecycle.Stage expected) {
		long deadline = System.nanoTime() + 5_000_000_000L;
		while (System.nanoTime() < deadline && host.stage().orElse(null) != expected) {
			Thread.onSpinWait();
		}
		assertEquals(expected, host.stage().orElse(null));
	}
}
