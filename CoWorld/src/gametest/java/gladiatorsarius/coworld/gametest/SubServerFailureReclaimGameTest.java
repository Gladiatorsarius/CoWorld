package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.protocol.SubServerLink;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.CoWorldServer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * A reported sub-server failure reclaims its session at once.
 *
 * <p>{@code docs/disconnect.md} (ungraceful loss) says the client reports a child's sub-server-only failure as
 * {@code coworld:subserver_failed}, the server attributes it to the session behind the connection that sent it and
 * never to an id the message names, and that session's committed chunks come back to the real server immediately
 * instead of after {@code disconnect_timeout_ticks}. The protocol codec has its own unit test; what no test reached is
 * the reclaim the report causes.
 *
 * <p>Only a running server can show it: the report runs against the live ownership spine and the live session
 * bindings, so this drives a real commit through the ledger the server itself owns, binds the session to a real
 * player, and then asks the report path the packet receiver calls. The failure that would normally precede it - a
 * child that cannot verify an install and halts - is not reproducible inside a test run without crashing a Minecraft
 * process, which is why the report is entered one step below its packet.
 */
public final class SubServerFailureReclaimGameTest {
	private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");
	/** A chunk of this test's own: no other case owns it, so the commit below cannot meet a fence it did not make. */
	private static final ChunkPos MEMBER = new ChunkPos(97, -97);
	private static final UUID SESSION = new UUID(0L, 0x5EED);

	@GameTest
	public void aReportedChildFailureReclaimsItsSessionAtOnce(GameTestHelper helper) {
		var spine = CoWorldServer.ownershipSpineForTest();
		var bindings = CoWorldServer.sessionBindingsForTest();
		helper.assertTrue(spine != null && bindings != null,
			"the server started without an ownership spine, so there is no session to reclaim from");

		var player = helper.makeMockPlayer(GameType.SURVIVAL);
		var ledger = spine.ledger();
		var owner = new OwnershipLedger.SubServer(SESSION);
		long tick = helper.getLevel().getServer().getTickCount();
		var unit = new TransferUnit(OVERWORLD, Set.of(MEMBER));
		// The ledger's own five steps, so the commit is one the reclaim rules recognise rather than a hand-built
		// ownership: offer, readiness, stop request, source stopped, destination installed.
		var offer = ledger.offer(unit, OwnershipLedger.RealServer.INSTANCE, owner, tick)
			.orElseThrow(() -> new AssertionError("the unit could not be offered at " + MEMBER));
		var ready = new OwnershipLedger.Boundary(Map.of(MEMBER, new OwnershipLedger.Frontier(tick, 1)));
		var stoppedAt = new OwnershipLedger.Boundary(Map.of(MEMBER, new OwnershipLedger.Frontier(tick + 1, 2)));
		var stopped = new OwnershipLedger.FinalState(Map.of(MEMBER, tick), stoppedAt, new UUID(0L, 0x5EEF));
		helper.assertTrue(ledger.ready(offer, owner, ready, tick), "the destination was not ready");
		helper.assertTrue(ledger.requestStop(offer, true, tick), "the stop was not requested");
		helper.assertTrue(ledger.sourceStopped(offer, OwnershipLedger.RealServer.INSTANCE, stopped, tick + 1),
			"the source did not stop");
		var commit = ledger.destinationInstalled(offer, owner, stopped, tick + 1)
			.orElseThrow(() -> new AssertionError("the commit did not land"));
		long generation = commit.ownership().generation();
		helper.assertTrue(owner.equals(ledger.ownership(OVERWORLD, MEMBER).owner()),
			"the session does not own the unit before the report: " + ledger.ownership(OVERWORLD, MEMBER));

		// The connection is the only thing that attributes the report: the session comes from this player's binding, not
		// from anything the message says.
		bindings.bind(player.getUUID(), SESSION);
		var reclaimed = CoWorldServer.childFailed(player, SubServerLink.FAILURE_UNVERIFIED_INSTALL);

		helper.assertTrue(reclaimed != null, "the report found no session behind the connection");
		helper.assertTrue(reclaimed.reclaimed().stream().anyMatch(member -> MEMBER.equals(member.position())),
			"the reclaim did not take the committed member back: " + reclaimed);
		var after = ledger.ownership(OVERWORLD, MEMBER);
		helper.assertTrue(OwnershipLedger.RealServer.INSTANCE.equals(after.owner()),
			"the committed chunk did not go back to the real server: " + after);
		helper.assertTrue(after.generation() > generation,
			"the reclaim took generation " + after.generation() + ", not one newer than the session's " + generation);
		helper.assertTrue(bindings.session(player.getUUID()) == null,
			"the session stayed bound to the connection, so a later message would find a dead one");
		helper.succeed();
	}

	@GameTest
	public void aReportFromAConnectionWithNoSessionReclaimsNothing(GameTestHelper helper) {
		var player = helper.makeMockPlayer(GameType.SURVIVAL);

		// A connection that never had a session accepted owns nothing, so there is nothing to take back and no reason
		// to touch the ledger: the report is dropped rather than attributed to somebody else's session.
		var reclaimed = CoWorldServer.childFailed(player, SubServerLink.FAILURE_UNVERIFIED_INSTALL);

		helper.assertTrue(reclaimed == null, "a report without a session reclaimed something: " + reclaimed);
		helper.succeed();
	}
}
