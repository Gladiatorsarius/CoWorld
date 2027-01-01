package gladiatorsarius.coworld.client.subserver;

import gladiatorsarius.coworld.client.log.CoWorldLog;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ModStateVerdict;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Starts this client's child once the server accepted the revision, and installs its link for the handover lane.
 *
 * <p>The plan is built from the accepted manifest, so the child runs exactly the revision the server just admitted
 * and the client now holds. The link is installed only after the child started: a relay that held a link to a
 * child that never came up would swallow every handover message instead of reporting that there is no child.
 *
 * <p>Client thread only, like the host and the lifecycle it drives.
 */
public final class ClientSubServerLane {
	/** Builds the launch plan for an accepted revision. Production uses the sub-server runtime. */
	@FunctionalInterface
	public interface Planner {
		SubServerRuntime.Plan plan(SyncManifest manifest, Path cacheRoot, int heapMb) throws IOException;
	}

	/** Stages the world this child will run before the process starts. */
	@FunctionalInterface
	public interface WorldBootstrap {
		void stage(SyncManifest manifest, SubServerRuntime.Plan plan) throws IOException;
	}

	private final ClientSubServerHost host;
	private final Consumer<SubServerHandoverRelay.Link> installLink;
	private final Planner planner;
	private final Path cacheRoot;
	private final int heapMb;
	private final WorldBootstrap worldBootstrap;

	public ClientSubServerLane(ClientSubServerHost host, Consumer<SubServerHandoverRelay.Link> installLink,
							   Planner planner, Path cacheRoot, int heapMb, WorldBootstrap worldBootstrap) {
		this.host = Objects.requireNonNull(host, "host");
		this.installLink = Objects.requireNonNull(installLink, "installLink");
		this.planner = Objects.requireNonNull(planner, "planner");
		this.cacheRoot = Objects.requireNonNull(cacheRoot, "cacheRoot");
		if (heapMb <= 0) {
			throw new IllegalArgumentException("invalid child heap");
		}
		this.heapMb = heapMb;
		this.worldBootstrap = Objects.requireNonNull(worldBootstrap, "world bootstrap");
		// A link that ends by itself never passes through handBack or close, so the bridge would keep writing into it.
		// Clearing it here is what makes a question asked after the child died refuse instead of reporting five frames
		// that reached nothing (run 53124710495: the child failed nineteen seconds before the disconnect asked).
		// A hand-back clears the same link twice, here and in handBack/close, which is harmless: the bridge's install
		// is a plain assignment and the second clear sets it to what it already is.
		host.onLinkClosed(() -> installLink.accept(null));
	}

	/**
	 * Prepares the plan for this accepted revision and starts the child, but only when the server's mod-state
	 * evidence permits it. No evidence and a veto both refuse: a launch is never permitted by the absence of one.
	 *
	 * @return false when a child is already running or the verdict does not permit a launch
	 */
	public boolean start(SyncManifest manifest, ModStateVerdict verdict) throws IOException {
		Objects.requireNonNull(manifest, "manifest");
		Objects.requireNonNull(verdict, "verdict");
		if (!verdict.permitsLaunch()) {
			CoWorldLog.debug("[subserver] launch refused verdict={}", verdict);
			return false;
		}
		var plan = planner.plan(manifest, cacheRoot, heapMb);
		CoWorldLog.info("[subserver] child plan prepared");
		try {
			worldBootstrap.stage(manifest, plan);
		} catch (IOException | RuntimeException refused) {
			closeQuietly(plan);
			throw refused;
		}
		if (!host.start(plan)) {
			return false;
		}
		installLink.accept(this::sendToChild);
		return true;
	}

	/**
	 * One frame to the child, refused when it is gone.
	 *
	 * <p>A child can end between the start returning and the install, and its close is reported before the install
	 * runs: installing the host's own send then would leave the relay writing into a child that is no longer there,
	 * which is the state the link-closed handler exists to prevent. Refusing here makes that window harmless whatever
	 * order the two run in, and it names itself the same way the lifecycle does - "no child link" - instead of failing
	 * once per frame with whatever the closed transport says.
	 */
	private void sendToChild(byte[] frame) throws IOException {
		if (!host.running()) {
			throw new IOException("no child link");
		}
		host.send(frame);
	}

	private static void closeQuietly(SubServerRuntime.Plan plan) {
		try {
			plan.retention().close();
		} catch (Exception ignored) {
			// The launch is already failing; the pin is the only thing left to release.
		}
	}

	/**
	 * Hands the unit back and drops the link, so a later handover message reports that no child runs.
	 *
	 * <p>The drop is not written here: the hand-back closes the link before it stops the child, and the close is what
	 * reports the link gone. Clearing it twice made the second clear untestable - removing either one changed nothing a
	 * test could see - so the link is cleared in one place and this method keeps the order that place relies on.
	 */
	public void handBack() {
		host.handBack();
	}

	/** Stops the child and drops the link, on the same path as a hand-back. */
	public void close() {
		host.close();
	}

	public ClientSubServerHost host() {
		return host;
	}
}
