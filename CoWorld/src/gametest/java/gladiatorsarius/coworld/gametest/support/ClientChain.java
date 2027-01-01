package gladiatorsarius.coworld.gametest.support;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import gladiatorsarius.coworld.client.cache.CacheDirectoryManager;
import gladiatorsarius.coworld.common.config.CoWorldDefaults;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;

/**
 * The pieces every client-side link of the CoWorld chain needs: a join to the real dedicated server, the client's own
 * log captured, a wait that names the link it is waiting on, and the two file locations the client's half leaves
 * behind (the published revision and the child's own working directory).
 *
 * <p>One link per test class, so a red job names the link that broke instead of only timing out. Each wait takes the
 * lines that mean "this link is broken" as well as the line that means "it is up", so a link that fails inside itself
 * fails the test at once instead of after the timeout.
 *
 * <p>This class lives in its own package because {@code GameTestRegistrationTest} requires every class under
 * {@code src/gametest/java} outside {@code ...gametest.support} to be registered with the game test server.
 */
@SuppressWarnings("UnstableApiUsage")
public final class ClientChain {
	/** The handshake was accepted: the session exists and the sync offer follows. */
	public static final String HANDSHAKE_ACCEPTED = "[handshake] accepted";
	public static final String HANDSHAKE_DECLINED = "[handshake] declined";
	public static final String HANDSHAKE_NOT_SENT = "[handshake] hello not sent";
	public static final String HANDSHAKE_FAILED = "[handshake] hello failed";
	/** The client verified and published the revision the server offered. */
	public static final String REVISION_PUBLISHED = "[cache] recorded revision=";
	/**
	 * The client declared a cache it already holds and the server took it, so this join has no revision to publish.
	 * A second join to the same address takes this path instead of {@link #REVISION_PUBLISHED}.
	 */
	public static final String CACHE_DECLARED = "[cache] declared revision=";
	/** The client asking its child to start from the revision it just published. */
	public static final String CHILD_START_REQUESTED = "[subserver] child start requested world=";
	/** A publish whose record already named this revision, so nothing was written and nothing needed to be. */
	public static final String RECORD_ALREADY_NAMES = "[cache] record already names revision=";
	/**
	 * The client found its cached record but could not stand behind it, so the join syncs in full. A second join to the
	 * same address must not log this: the record is what the Hello declares, and it has to hold.
	 */
	public static final String CACHE_NOT_DECLARED = "[cache] cached revision not declared";
	/** The tag every client-side sync line carries, healthy ones included, so it is never a refusal by itself. */
	public static final String SYNC_REFUSED = "[sync] ";
	/**
	 * The client-side sync refusals, named one by one. They share the {@code [sync]} tag with the healthy lines
	 * ({@code manifest received}, {@code attempt opened}, {@code payload sent}), so a check for "no refusal" that
	 * matched the tag alone would fail a healthy admission. Each entry below is a line a healthy admission never
	 * writes.
	 */
	public static final List<String> SYNC_REFUSALS = List.of(
		"[sync] admission rejected",
		"[sync] repeated Accept",
		"[sync] manifest dropped",
		"[sync] manifest for an unaccepted session",
		"[sync] manifest while an attempt is open",
		"[sync] part without an open attempt",
		"[sync] payload dropped",
		"[sync] cache usage unavailable");
	/** The client could not prepare or start its child for the accepted revision. */
	public static final String CHILD_LAUNCH_FAILED = "[subserver] child launch failed reason=";
	/** The server's mod-state evidence did not permit a launch at all. */
	public static final String LAUNCH_REFUSED = "[subserver] launch refused verdict=";
	public static final String WORLD_BOOTSTRAP_INSTALLED = "[subserver] world bootstrap installed entries=";
	/**
	 * A join to a dedicated server has no integrated save to copy, so the child generates its own world and nothing of
	 * it may ever be declared as synced data. This is the decision, not a failure.
	 */
	public static final String CHILD_GENERATES_ITS_WORLD = "[subserver] no integrated save to stage";
	/**
	 * The world the real server sent is in the level directory the child will run, so the launch goes ahead on it.
	 * This is the third way the staging decision is made, beside an installed bootstrap and a generated world: a join
	 * the real server offered its world to installs that world instead of copying a save or generating one. Which of
	 * the three happens depends on whether the offer arrived before the launch was decided, so a wait that named only
	 * the other two timed out on every run that installed a transfer.
	 */
	public static final String WORLD_TRANSFER_INSTALLED =
		"[subserver] world transfer installed into the child level directory";
	/**
	 * The client could not frame a snapshot for its child's link. The relay retries, so this is a line that repeats
	 * every couple of seconds rather than a single failure - and a test that only waits for its own link line reports
	 * the wait expiring instead of this, which is the actual reason nothing arrived.
	 */
	public static final String SNAPSHOT_RELAY_FAILED = "[subserver] snapshot to the child failed reason=";
	/**
	 * The child refused a snapshot it received. The link is up when this appears - the snapshot arrived over it - so a
	 * test that waits for the link and reports "the loopback link never came up" is describing the wrong link. The
	 * child's own reason travels with the line.
	 */
	public static final String SNAPSHOT_REFUSED = "[subserver] snapshot refused chunk=";
	/** The child's loopback link is up, so this client has a child it can relay to. */
	public static final String LINK_ESTABLISHED = "[subserver] link established port=";
	/**
	 * The child finished starting its own server and is running. The line is the one this job's dedicated server
	 * start waits for too, and it is the only statement that the child got past its starting hook: the link comes up
	 * before the child's server is initialized, so a child that dies there still shows a link for a moment.
	 */
	public static final String CHILD_FINISHED_STARTING = "Done (";
	public static final String CHILD_EXITED = "[subserver] child exited";
	public static final String HANDING_BACK = "[subserver] handing back and shutting down";
	public static final String HANDING_BACK_AFTER_FAILURE = "[subserver] handing back after a failure";
	public static final String REJOIN_ASKED = "[rejoin] asked child for cached chunks";
	public static final String REJOIN_ANSWERED = "[rejoin] child answered cached chunks";
	public static final String REJOIN_DECLARED = "[rejoin] declared cached chunks";
	/**
	 * The handback asked the child which chunks it holds on the way out and stopped only once the answer was in, which
	 * is what lets the next join declare before the real server sends anything.
	 */
	public static final String REJOIN_HAND_BACK_ANSWER = "[rejoin] handback went with the answer in hand answered=true";
	/**
	 * The handback waited its bound and stopped the child without an answer, which leaves the next join nothing to
	 * declare. It is a failure with a cause of its own - a child gone or silent before the leave - not an ask that was
	 * never made.
	 */
	public static final String REJOIN_HAND_BACK_NO_ANSWER = "[rejoin] handback went with the answer in hand answered=false";
	/**
	 * The handback went without waiting, because the ask it would have waited on never reached the child. A question
	 * that never left is not owed an answer, so this is a legitimate outcome rather than the timeout above.
	 */
	public static final String REJOIN_HAND_BACK_NO_ROUTE = "[rejoin] handback went without asking the child reason=no route";
	/**
	 * The real server settled what this client declared: how many of those chunks it keeps, replaces and cannot compare.
	 * A reused chunk is never sent, so this line is the only proof that the rejoin kept it instead of sending it again.
	 */
	public static final String REJOIN_ANSWERS = "[rejoin] answers dimension=";
	/**
	 * How many of the declared chunks the server has not settled and this client still holds: kept and lazy, hash-checked
	 * when the player approaches the chunk rather than replaced. docs/rejoin.md makes that the answer for a cached chunk
	 * outside the active area, so a declaration is accounted for when it is either answered or kept this way.
	 */
	public static final String REJOIN_KEPT_LAZY = "[rejoin] declaration kept lazy dimension=";
	/** The rejoin declaration is refused, on purpose, when the child runs a world this client generated. */
	public static final String REJOIN_GENERATED_WORLD =
		"[rejoin] no cached chunks asked for reason=child runs a generated world";
	/**
	 * The child's own install of a unit, as the child logs it and the client forwards it. It is a debug line on the
	 * child side too, so a child running at the normal log level proves nothing either way; the failure message says so.
	 */
	public static final String CHILD_SNAPSHOT_INSTALLED = "[subserver] snapshot installed chunk=";
	/**
	 * One snapshot reached the child over the link. It is the line the child writes when the snapshot arrives, before its
	 * intake sees it, so it holds for a child that owns nothing: an install needs ownership, a receipt needs only the
	 * relay. That makes this the row a client test without a claim can prove, and the install the row a claim adds.
	 */
	public static final String CHILD_SNAPSHOT_RECEIVED = "[subserver] snapshot received chunk=";
	/**
	 * The child wrote its world while it runs. A rejoin reads that world, so this is the line that says a session has
	 * left something behind: a child that installed a chunk but never wrote it leaves the next session nothing.
	 */
	public static final String CHILD_WORLD_SAVED = "[subserver] world saved while running";
	public static final String CHILD_COMMIT = "[subserver] commit attempt=";
	/**
	 * The post-offer links, one child line each, in the order the transfer walks them: readiness for the unit it
	 * prepared, the stop it froze, the source's results it applied, the marker that names the stop tick, the
	 * installation it attested, and the commit that made the unit its own. Each is a debug line on the child side, so
	 * a child running at the normal log level proves none of them; the failure messages say so.
	 */
	public static final String CHILD_READY = "[subserver] ready attempt=";
	public static final String CHILD_STOPS_CAPTURED = "[subserver] stops captured count=";
	public static final String CHILD_CATCH_UP = "[subserver] catch-up sequence=";
	public static final String CHILD_FINAL_MARKER = "[subserver] final marker attempt=";
	public static final String CHILD_INSTALLED = "[subserver] installed attempt=";
	/** The child's own completed cycle. A unit it owns is simulated, so this is the line that says so. */
	public static final String CHILD_CYCLE_SENT = "[subserver] cycle sent sequence=";
	/** An attempt that ended without a commit: the offer timeout, a refused eligibility recheck, or a lost session. */
	public static final String CHILD_ABORT = "[subserver] abort attempt=";

	private static final int POLL_TICKS = 10;
	/**
	 * Whether the job asked for a step trace on stdout. A harness that swallows an assertion, or a client that dies
	 * before one is thrown, still leaves the last step it reached in the job log this way.
	 */
	private static final boolean TRACE = System.getenv("COWORLD_GAMETEST_TRACE") != null;
	/** A join plus the handshake, which is a real login to a real server. */
	public static final int JOIN_TIMEOUT_TICKS = 1_200;
	/** A sync offer is a file transfer; the dedicated server's own limit decides how long it takes. */
	public static final int SYNC_TIMEOUT_TICKS = 3_600;
	/**
	 * Preparing the plan and starting a forked JVM that then boots a whole Minecraft server. The launcher's own budget
	 * is three minutes, so this wait has to outlast it: otherwise the test reports its own step as the failure while the
	 * launcher's line - which names what actually went wrong - arrives later and is never read.
	 */
	public static final int CHILD_TIMEOUT_TICKS = 7_200;
	/**
	 * The snapshots the client relays once its child runs. The server sends this session a snapshot as soon as the
	 * revision is published, so a child that is up has the whole wait to take one; the wait is this long because the
	 * client holds every snapshot until the child reports its intake room at a tick tail.
	 */
	public static final int SNAPSHOT_TIMEOUT_TICKS = 1_200;
	/** A claim round, the offer, the stop and the install. */
	public static final int CLAIM_TIMEOUT_TICKS = 3_600;
	/** A hand-back is bounded by the server's own grace and transfer budget. */
	public static final int HAND_BACK_TIMEOUT_TICKS = 1_200;
	/**
	 * How long a test's teardown waits for the child it launched to exit. A disconnect stops the child, and the next
	 * test's join must not overlap that shutdown; a session that launched no child waits this long once and moves on.
	 */
	public static final int CHILD_EXIT_GRACE_TICKS = 600;

	private ClientChain() {
	}

	/** The dedicated server the job started, out of process, with the mod loaded on its own side. */
	public static String address() {
		return System.getenv().getOrDefault("COWORLD_GAMETEST_SERVER", "127.0.0.1:25565");
	}

	/** Starts one test: names it in the trace and turns the client's debug log on for it. */
	public static void begin(String test) {
		trace("test", test);
		enableClientDebugLog();
	}

	/** One line per chain step, so a run that dies without an assertion still says where it was. */
	public static void trace(String step, String detail) {
		if (TRACE) {
			System.out.println("[coworld-chain] " + step + (detail == null ? "" : " " + detail));
		}
	}

	/**
	 * Turns the client's debug log on for this run. Most links of the chain are debug lines, and the config is read
	 * again on every join, so writing it before the first join is enough. Only the log level is forced: a setting the
	 * run already has is kept, so a job can still pin the heap or the disk allowance.
	 */
	public static void enableClientDebugLog() {
		Path file = FabricLoader.getInstance().getConfigDir().resolve("coworld-client.properties");
		Properties properties = new Properties();
		try {
			if (Files.isRegularFile(file)) {
				try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
					properties.load(reader);
				}
			}
			properties.setProperty("log_level", "debug");
			if (!properties.containsKey("offloading")) {
				properties.setProperty("offloading", "true");
			}
			if (!properties.containsKey("subserver_max_heap_mb")) {
				properties.setProperty("subserver_max_heap_mb",
					Integer.toString(CoWorldDefaults.SUBSERVER_DEFAULT_HEAP_MB));
			}
			Files.createDirectories(file.getParent());
			try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
				properties.store(writer, "CoWorld client settings, written by the client game tests");
			}
		} catch (IOException exception) {
			throw new AssertionError("could not write " + file + ": " + exception.getMessage(), exception);
		}
	}

	/** Joins the real dedicated server and waits for the handshake to be accepted. */
	public static void join(ClientGameTestContext context, Capture capture) {
		String address = address();
		trace("join", address);
		context.runOnClient(client -> ConnectScreen.startConnecting(client.gui.screen(), client,
			ServerAddress.parseString(address), new ServerData("coworld-gametest", address, ServerData.Type.OTHER),
			false, null));
		try {
			context.waitFor(client -> client.player != null, JOIN_TIMEOUT_TICKS);
		} catch (AssertionError timeout) {
			throw new AssertionError("join: the client never got into the world at " + address + "; CoWorld lines seen: "
				+ capture.summary(), timeout);
		}
		await(context, capture, List.of(HANDSHAKE_ACCEPTED),
			List.of(HANDSHAKE_DECLINED, HANDSHAKE_NOT_SENT, HANDSHAKE_FAILED), JOIN_TIMEOUT_TICKS,
			"join: this client never saw its CoWorld handshake accepted, so no session exists to sync or claim on");
	}

	/**
	 * Joins and walks the sync link too. Every client test after the handshake needs the published revision: the child
	 * is started from the accepted revision, so without it no later line can appear. Waiting here means a test further
	 * along the chain fails at the link that actually broke instead of timing out on its own step and naming it.
	 */
	public static void joinAndSync(ClientGameTestContext context, Capture capture) {
		join(context, capture);
		trace("sync", null);
		// A first join publishes the revision it was offered. A join that declared a cache the server accepted
		// publishes nothing, because the client already holds that revision: the declaration is the line that settles
		// the link there, and a wait that only knew the published form timed out on every second join.
		// The third line is the publish itself as the child sees it: a join that verified its cache publishes the
		// revision without writing a record when the record already names it, and a wait that only knew the two cache
		// lines timed out on a join whose child had already been started from the revision it published.
		await(context, capture, List.of(REVISION_PUBLISHED, CACHE_DECLARED, RECORD_ALREADY_NAMES,
				CHILD_START_REQUESTED),
			List.of(HANDSHAKE_DECLINED), SYNC_TIMEOUT_TICKS,
			"sync: this client neither published the revision the server offered nor declared one it already held,"
				+ " so no child could be started from it");
	}

	/** Ends the connection without waiting for the client to leave the world. */
	public static void disconnect(ClientGameTestContext context) {
		trace("disconnect", null);
		context.runOnClient(client -> {
			if (client.getConnection() != null) {
				client.getConnection().getConnection().disconnect(Component.literal("coworld gametest done"));
			}
		});
	}

	/**
	 * Waits for the client to be back on the title screen. The harness fails a test that finishes while still
	 * connected, and the client lands on the disconnected screen, which it does not accept as a finished test.
	 */
	public static void backToTitle(ClientGameTestContext context) {
		trace("back to the title screen", null);
		context.waitFor(client -> client.player == null, JOIN_TIMEOUT_TICKS);
		context.runOnClient(client -> client.clearClientLevel(new TitleScreen()));
		context.waitForScreen(TitleScreen.class);
	}

	/**
	 * Ends the connection and puts the client back on the title screen, once the child this session launched is gone.
	 *
	 * <p>The next test joins as soon as this returns, and a join that starts while the previous child is still shutting
	 * down shares this client's own bridge and its world staging with it. The claim test failed that way: its join got
	 * the world transfer complete and then never published a revision, while the previous child's exit and hand-back
	 * lines landed inside the new session. The wait is bounded and never fails, because a session that launched no child
	 * has nothing to wait for and the test that follows reports its own links.
	 */
	public static void leave(ClientGameTestContext context) {
		disconnect(context);
		backToTitle(context);
		try (Capture tail = Capture.install()) {
			for (int waited = 0; waited <= CHILD_EXIT_GRACE_TICKS; waited += POLL_TICKS) {
				if (tail.firstContaining(CHILD_EXITED) != null) {
					return;
				}
				context.waitTicks(POLL_TICKS);
			}
		}
	}

	/**
	 * Waits for one of {@code wanted} to appear in the client's own log, and throws as soon as one of {@code broken}
	 * does. The failure names the link and carries the CoWorld lines that were seen, so a red test is readable without
	 * the job log.
	 */
	public static String await(ClientGameTestContext context, Capture capture, List<String> wanted,
							   List<String> broken, int ticks, String failure) {
		return await(context, capture, wanted, broken, List.of(), ticks, failure);
	}

	/**
	 * The same wait, with a second list of failure lines matched anywhere in a line rather than at its start. A line the
	 * client forwards from its child carries the child's own log prefix in front of it, so the child's message is never
	 * at the start of the line the client wrote, and a prefix match against it can never fire.
	 */
	public static String await(ClientGameTestContext context, Capture capture, List<String> wanted,
							   List<String> broken, List<String> brokenAnywhere, int ticks, String failure) {
		for (int waited = 0; ; waited += POLL_TICKS) {
			// The earliest of these lines decides, not the list it is in: a stop line the client logged after the line
			// this wait is for is a later event, and letting it answer a wait it came after turns a chain that got
			// there into a failure at the step before it.
			int earliest = Integer.MAX_VALUE;
			String earliestLine = null;
			boolean earliestBroken = false;
			for (String needle : brokenAnywhere) {
				int index = capture.indexContaining(needle);
				if (index >= 0 && index < earliest) {
					earliest = index;
					earliestLine = capture.lineAt(index);
					earliestBroken = true;
				}
			}
			for (String prefix : broken) {
				int index = capture.indexStartingWith(prefix);
				if (index >= 0 && index < earliest) {
					earliest = index;
					earliestLine = capture.lineAt(index);
					earliestBroken = true;
				}
			}
			for (String prefix : wanted) {
				int index = capture.indexStartingWith(prefix);
				if (index >= 0 && index < earliest) {
					earliest = index;
					earliestLine = capture.lineAt(index);
					earliestBroken = false;
				}
			}
			if (earliestBroken) {
				trace("stopped", failure + " :: " + earliestLine);
				throw new AssertionError(failure + ". The client reported: " + earliestLine);
			}
			if (earliestLine != null) {
				trace("ok", earliestLine);
				return earliestLine;
			}
			if (waited >= ticks) {
				trace("timeout", failure);
				throw new AssertionError(failure + " within " + ticks + " ticks; CoWorld lines seen: "
					+ capture.summary());
			}
			context.waitTicks(POLL_TICKS);
		}
	}

	/**
	 * Waits for a line only the child produces. The client forwards the child's own output into its log at debug
	 * level, so the line is looked for as a substring, and the child's log file is read as the second source in case
	 * the client's line pump lost it.
	 */
	public static String awaitChildLine(ClientGameTestContext context, Capture capture, List<String> wanted,
									  int ticks, String failure) {
		return awaitChildLine(context, capture, wanted, List.of(), List.of(), ticks, failure);
	}

	/**
	 * The same wait, with the failure lines a caller wants to stop on.
	 *
	 * <p>The wanted lines are matched as substrings and looked for in the client's forwarded copy and in the child's
	 * own log, because the child's line reaches the client with the child's tag in front of it: a prefix match
	 * against the client log can never see it, which is how a link that came up was waited for as though it had
	 * not. The failure lines are the client's own and are matched the way {@link #await} matches them.
	 */
	public static String awaitChildLine(ClientGameTestContext context, Capture capture, List<String> wanted,
									  List<String> broken, List<String> brokenAnywhere, int ticks,
									  String failure) {
		for (int waited = 0; ; waited += POLL_TICKS) {
			// Whichever of these lines the client logged first decides, not which list it is in: a refusal that came
			// after the line this wait is for is a later event, and reading it as the answer turned a chain that had
			// installed the unit, answered readiness and taken the commit into "no unit was ever offered".
			int earliest = Integer.MAX_VALUE;
			String earliestLine = null;
			boolean earliestBroken = false;
			for (String needle : brokenAnywhere) {
				int index = capture.indexContaining(needle);
				if (index >= 0 && index < earliest) {
					earliest = index;
					earliestLine = capture.lineAt(index);
					earliestBroken = true;
				}
			}
			for (String prefix : broken) {
				int index = capture.indexStartingWith(prefix);
				if (index >= 0 && index < earliest) {
					earliest = index;
					earliestLine = capture.lineAt(index);
					earliestBroken = true;
				}
			}
			for (String needle : wanted) {
				int index = capture.indexContaining(needle);
				if (index >= 0 && index < earliest) {
					earliest = index;
					earliestLine = capture.lineAt(index);
					earliestBroken = false;
				}
			}
			if (earliestBroken) {
				trace("stopped", failure + " :: " + earliestLine);
				throw new AssertionError(failure + ". The client reported: " + earliestLine);
			}
			if (earliestLine != null) {
				trace("ok", earliestLine);
				return earliestLine;
			}
			for (String needle : wanted) {
				String line = childLogLine(needle);
				if (line != null) {
					trace("ok", line + " (child log)");
					return line;
				}
			}
			if (waited >= ticks) {
				trace("timeout", failure);
				Path log = childLog();
				throw new AssertionError(failure + " within " + ticks + " ticks. The child's own log is "
					+ (log == null ? "not present: no child working directory was found under " + cacheRoot()
					: log + " and carries " + (Files.isRegularFile(log) ? "no such line" : "nothing"))
					+ " CoWorld lines seen: " + capture.summary());
			}
			context.waitTicks(POLL_TICKS);
		}
	}


	/**
	 * Waits for a child line that comes after another one in the client's own log. A link that only ever appears before
	 * the line it belongs to is a different link: a cycle the child produced for a unit it was still only preparing is
	 * not the unit being simulated, and a commit that arrived before the install would be a state the child never had.
	 *
	 * <p>Both lines are the child's, forwarded into the client's log, so the order is read there. A line the client's
	 * pump lost leaves nothing to order, which is a failure rather than a pass: the child's own log cannot say when one
	 * line came relative to another that is missing from it.
	 */
	public static String awaitChildLineAfter(ClientGameTestContext context, Capture capture, String wanted,
											 String anchor, int ticks, String failure) {
		int from = capture.indexOf(anchor);
		if (from < 0) {
			throw new AssertionError(failure + ": the line it has to follow is not in the client's log (" + anchor
					+ "). CoWorld lines seen: " + capture.summary());
		}
		for (int waited = 0; ; waited += POLL_TICKS) {
			String line = capture.firstContainingFrom(wanted, from + 1);
			if (line != null) {
				trace("ok", line);
				return line;
			}
			if (waited >= ticks) {
				trace("timeout", failure);
				throw new AssertionError(failure + " within " + ticks + " ticks after " + anchor
					+ ". CoWorld lines seen: " + capture.summary());
			}
			context.waitTicks(POLL_TICKS);
		}
	}

	/**
	 * One {@code key=value} field of a log line, or null when the line does not carry it. The child writes its attempt,
	 * its generation and its owned-unit count that way, so a test can hold one link to the attempt another link named.
	 */
	public static String field(String line, String key) {
		if (line == null) {
			return null;
		}
		int at = line.indexOf(key + "=");
		if (at < 0) {
			return null;
		}
		int start = at + key.length() + 1;
		int end = start;
		while (end < line.length() && !Character.isWhitespace(line.charAt(end))) {
			end++;
		}
		return end == start ? null : line.substring(start, end);
	}

	/**
	 * Waits for {@code prefix} to appear at least {@code atLeast} times, which is how a second connection is told from
	 * the first: the same decision is made once per connection, and a count that does not grow means it was not made.
	 */
	public static void awaitCount(ClientGameTestContext context, Capture capture, String prefix, int atLeast,
								  int ticks, String failure) {
		for (int waited = 0; ; waited += POLL_TICKS) {
			if (capture.count(prefix) >= atLeast) {
				return;
			}
			if (waited >= ticks) {
				throw new AssertionError(failure + " within " + ticks + " ticks; CoWorld lines seen: "
					+ capture.summary());
			}
			context.waitTicks(POLL_TICKS);
		}
	}

	/** Fails when one of {@code prefixes} appeared, which is how a link reports its own failure. */
	public static void requireNone(Capture capture, String prefix, String failure) {
		String line = capture.first(prefix);
		if (line != null) {
			throw new AssertionError(failure + ". The client reported: " + line);
		}
	}

	/** The same check over several prefixes, for a group of lines that only mean something together. */
	public static void requireNoneOf(Capture capture, List<String> prefixes, String failure) {
		for (String prefix : prefixes) {
			requireNone(capture, prefix, failure);
		}
	}

	/** The root the client publishes its revisions and runs its child under. */
	public static Path cacheRoot() {
		return CacheDirectoryManager.rootFor(FabricLoader.getInstance().getGameDir());
	}

	/**
	 * The working directory of the child this client started: the cache directory that holds a launch scaffold. The
	 * client writes that scaffold before it starts the process, so its presence is also the record that a launch was
	 * prepared at all.
	 */
	public static Path childWorkingDirectory() {
		Path root = cacheRoot();
		if (!Files.isDirectory(root)) {
			return null;
		}
		try (Stream<Path> paths = Files.walk(root, 4)) {
			return paths
				.filter(path -> path.getFileName() != null && "server.properties".equals(path.getFileName().toString()))
				.map(Path::getParent)
				.max(Comparator.comparingLong(ClientChain::lastModified))
				.orElse(null);
		} catch (IOException exception) {
			return null;
		}
	}

	/** The child's derived listener and gameplay settings, or null when no launch was prepared. */
	public static String stagedServerProperties() {
		Path directory = childWorkingDirectory();
		if (directory == null) {
			return null;
		}
		try {
			Path file = directory.resolve("server.properties");
			return Files.isRegularFile(file) ? Files.readString(file, StandardCharsets.UTF_8) : null;
		} catch (IOException exception) {
			return null;
		}
	}

	/**
	 * The session's cache directory: the one that holds the record this client wrote for the joined server and world.
	 * It is where the child runs and where the verified revision stays after the connection ends.
	 */
	public static Path sessionCacheDirectory() {
		Path root = cacheRoot();
		if (!Files.isDirectory(root)) {
			return null;
		}
		try (Stream<Path> paths = Files.walk(root, 4)) {
			return paths
				.filter(path -> path.getFileName() != null && "cache-metadata".equals(path.getFileName().toString()))
				.map(Path::getParent)
				.max(Comparator.comparingLong(ClientChain::lastModified))
				.orElse(null);
		} catch (IOException exception) {
			return null;
		}
	}

	/**
	 * Whether the verified revision is still on disk: the client's record for the session and at least one published
	 * revision beside it. A clean hand-back keeps both, so the next join can reuse them instead of syncing in full.
	 */
	public static boolean verifiedCacheKept() {
		Path session = sessionCacheDirectory();
		if (session == null || !Files.isRegularFile(session.resolve("cache-metadata"))) {
			return false;
		}
		Path revisions = session.resolve("revisions");
		if (!Files.isDirectory(revisions)) {
			return false;
		}
		try (Stream<Path> children = Files.list(revisions)) {
			return children.anyMatch(Files::isDirectory);
		} catch (IOException exception) {
			return false;
		}
	}

	/** The child's own log, which is where its half of the chain is written. */
	public static Path childLog() {
		Path directory = childWorkingDirectory();
		if (directory == null) {
			return null;
		}
		Path log = directory.resolve("logs").resolve("latest.log");
		return Files.isRegularFile(log) ? log : null;
	}

	/**
	 * The first complete line of the child's own log that contains {@code needle}, or null when it has none yet.
	 *
	 * <p>The child writes that file while this reads it, so its last line may still be half written. The read stops at
	 * the last terminator, and the bytes after it are not a line yet: a wait that matched them answered with a line the
	 * child had not finished, and the field the test reads next ({@code attempt=1225}) was not in it. That is how the
	 * claim test failed on a commit whose attempt was never missing, only not written when the line was read.
	 */
	private static String childLogLine(String needle) {
		Path log = childLog();
		if (log == null) {
			return null;
		}
		String text;
		try {
			text = Files.readString(log, StandardCharsets.UTF_8);
		} catch (IOException exception) {
			return null;
		}
		int end = text.lastIndexOf('\n');
		for (int from = 0; from <= end; ) {
			int next = text.indexOf('\n', from);
			String line = text.substring(from, next);
			if (line.contains(needle)) {
				return line;
			}
			from = next + 1;
		}
		return null;
	}

	private static long lastModified(Path path) {
		try {
			return Files.getLastModifiedTime(path).toMillis();
		} catch (IOException exception) {
			return 0L;
		}
	}

	/** The client's own log, captured from the root logger for the length of one test. */
	public static final class Capture implements AutoCloseable {
		private final List<String> lines;
		private final Logger root;
		private final AbstractAppender appender;

		private Capture(List<String> lines, Logger root, AbstractAppender appender) {
			this.lines = lines;
			this.root = root;
			this.appender = appender;
		}

		/**
		 * The number this capture's appender is named with. Removing an appender removes every appender of that name, so
		 * two captures that shared a name were never two captures: the short one {@link #leave} installs to watch the
		 * child exit took the test's own capture with it when it closed, and every line after the first disconnect went
		 * unseen. That is how a child that answered was reported as a child that never answered (run 52882713221: the
		 * rejoin's answer was in the log, and the assertion that wanted it saw nothing).
		 */
		private static final AtomicInteger INSTALLED = new AtomicInteger();

		public static Capture install() {
			List<String> lines = new CopyOnWriteArrayList<>();
			Logger root = (Logger) LogManager.getRootLogger();
			AbstractAppender appender = new AbstractAppender(
				"coworld-chain-gametest-" + INSTALLED.incrementAndGet(), null, null, true) {
				@Override
				public void append(LogEvent event) {
					lines.add(event.getMessage().getFormattedMessage());
				}
			};
			appender.start();
			root.addAppender(appender);
			return new Capture(lines, root, appender);
		}

		/** The first captured line that starts with {@code prefix}, or null. */
		public String first(String prefix) {
			for (String line : lines) {
				if (line.startsWith(prefix)) {
					return line;
				}
			}
			return null;
		}

		/** The first captured line that contains {@code needle}, or null. */
		public String firstContaining(String needle) {
			for (String line : lines) {
				if (line.contains(needle)) {
					return line;
				}
			}
			return null;
		}

		/**
		 * The newest captured line that contains {@code needle}, or null. A link a later connection repeats - an ask, a
		 * declaration, an answer - is read from its latest line, because the earlier ones belong to the connection before.
		 */
		public String lastContaining(String needle) {
			for (int index = lines.size() - 1; index >= 0; index--) {
				if (lines.get(index).contains(needle)) {
					return lines.get(index);
				}
			}
			return null;
		}

		/** The index of the captured line that is exactly {@code line}, or -1. */
		public int indexOf(String line) {
			return lines.indexOf(line);
		}

		/** The index of the first captured line that contains {@code needle}, or -1. */
		public int indexContaining(String needle) {
			for (int index = 0; index < lines.size(); index++) {
				if (lines.get(index).contains(needle)) {
					return index;
				}
			}
			return -1;
		}

		/** The index of the first captured line that starts with {@code prefix}, or -1. */
		public int indexStartingWith(String prefix) {
			for (int index = 0; index < lines.size(); index++) {
				if (lines.get(index).startsWith(prefix)) {
					return index;
				}
			}
			return -1;
		}

		/** The captured line at {@code index}, or null when the buffer does not hold one. */
		public String lineAt(int index) {
			return index < 0 || index >= lines.size() ? null : lines.get(index);
		}

		/**
		 * Every captured line at or after {@code from} that contains {@code needle}, in the order they were logged.
		 *
		 * <p>A link the real server answers one chunk at a time arrives as one line per chunk, so a wait that reads a
		 * single line reads the first verdict and reports the rest as never settled.
		 */
		public List<String> allContainingFrom(String needle, int from) {
			List<String> found = new ArrayList<>();
			for (int index = Math.max(0, from); index < lines.size(); index++) {
				if (lines.get(index).contains(needle)) {
					found.add(lines.get(index));
				}
			}
			return found;
		}

		/** The first captured line at or after {@code from} that contains {@code needle}, or null. */
		public String firstContainingFrom(String needle, int from) {
			for (int index = Math.max(0, from); index < lines.size(); index++) {
				if (lines.get(index).contains(needle)) {
					return lines.get(index);
				}
			}
			return null;
		}

		/** How many captured lines start with {@code prefix}, which is how a second join is told from the first. */
		public int count(String prefix) {
			int seen = 0;
			for (String line : lines) {
				if (line.startsWith(prefix)) {
					seen++;
				}
			}
			return seen;
		}

		/**
		 * How many captured lines contain {@code needle}, which is the count a child line needs: the client forwards the
		 * child's own output with its own prefix in front, so such a line never starts with the child's text.
		 */
		public int countContaining(String needle) {
			int seen = 0;
			for (String line : lines) {
				if (line.contains(needle)) {
					seen++;
				}
			}
			return seen;
		}

		/** The CoWorld lines seen so far, so a failed wait says what the client did instead. */
		public String summary() {
			List<String> tags = new CopyOnWriteArrayList<>();
			for (String line : lines) {
				if (line.startsWith("[handshake]") || line.startsWith("[sync]") || line.startsWith("[cache]")
					|| line.startsWith("[subserver]") || line.startsWith("[rejoin]") || line.startsWith("[handover]")
					|| line.startsWith("[deltasync]") || line.startsWith("[config]")) {
					tags.add(line);
				}
			}
			int from = Math.max(0, tags.size() - 12);
			return tags.isEmpty() ? "none" : String.join(" | ", tags.subList(from, tags.size()));
		}

		@Override
		public void close() {
			root.removeAppender(appender);
			appender.stop();
		}
	}
}
