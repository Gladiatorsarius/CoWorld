package gladiatorsarius.coworld.gametest;

import java.util.List;

import gladiatorsarius.coworld.gametest.support.ClientChain;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/**
 * The sync link: after the handshake is accepted, the server offers its execution revision and this client verifies
 * and publishes it. Everything the child runs comes from that revision, so a client that never publishes one can never
 * start a child, and this test is the one that says so instead of leaving the next link to time out.
 *
 * <p>What this proves is the client's half: the revision was recorded in the cache. The server's half (the files it
 * offered and the admission it accepted) is in the server's own log, which is a different process.
 */
@SuppressWarnings("UnstableApiUsage")
public final class SyncClientGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		ClientChain.begin("SyncClientGameTest");
		try (ClientChain.Capture capture = ClientChain.Capture.install()) {
			ClientChain.join(context, capture);
			// A join that verified its cache publishes the revision without writing a record when the record already
			// names it, and a join that declared a cache the server accepted publishes nothing at all: both settle the
			// sync link, and a wait that only knew the written record timed out on both.
			ClientChain.await(context, capture, List.of(ClientChain.REVISION_PUBLISHED, ClientChain.CACHE_DECLARED,
					ClientChain.RECORD_ALREADY_NAMES, ClientChain.CHILD_START_REQUESTED),
				List.of(ClientChain.HANDSHAKE_DECLINED), ClientChain.SYNC_TIMEOUT_TICKS,
				"sync: the client never published the execution revision the server offered, so nothing was verified"
					+ " and no child could be started from it");
			ClientChain.requireNoneOf(capture, ClientChain.SYNC_REFUSALS,
				"sync: the client refused part of the offered revision");
			ClientChain.leave(context);
		}
	}
}
