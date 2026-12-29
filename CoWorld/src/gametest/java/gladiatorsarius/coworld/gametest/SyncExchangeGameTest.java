package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.server.sync.WorldManifestSource;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.MinecraftServer;

import java.util.Arrays;
import java.util.UUID;

/**
 * The world manifest of {@code docs/syncing-order.md} step 1 as it crosses the wire: the same server and world identity
 * for every session, and a hash on every entry the other side receives.
 *
 * <p>Only the running server has the save the manifest is a capture of, and its own codec is the wire form, so both are
 * asked of the live server. A fixture could describe a manifest; it could not show that this server's save is what the
 * other side is told about.
 */
public final class SyncExchangeGameTest {
	@GameTest(maxTicks = 100)
	public void theWorldManifestCrossesTheWireWithItsIdentityAndHashes(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		try {
			// A save that has never been flushed has no level.dat to manifest, and the manifest is of the save as written.
			server.saveEverything(true, true, true);
			SyncPackets.WorldManifest first = WorldManifestSource.build(server, UUID.randomUUID());
			SyncPackets.WorldManifest second = WorldManifestSource.build(server, UUID.randomUUID());
			SyncPackets.WorldManifest received = decode(encode(first));

			helper.assertTrue(received.sessionId().equals(first.sessionId()), "the session id did not cross the wire");
			helper.assertTrue(received.serverUuid().equals(first.serverUuid())
					&& received.worldUuid().equals(first.worldUuid()),
				"the identity did not cross the wire: " + received.serverUuid() + "/" + received.worldUuid());
			helper.assertTrue(second.serverUuid().equals(first.serverUuid())
					&& second.worldUuid().equals(first.worldUuid()),
				"two sessions were offered different identities: " + first.serverUuid() + "/" + first.worldUuid()
					+ " and " + second.serverUuid() + "/" + second.worldUuid());
			helper.assertTrue(!second.sessionId().equals(first.sessionId()),
				"two sessions were offered the same session id: " + first.sessionId());
			helper.assertTrue(received.generation() == first.generation(), "the save state did not cross the wire");
			helper.assertTrue(Arrays.equals(received.revisionId(), first.revisionId()),
				"the revision hash did not cross the wire");
			helper.assertTrue(received.manifest().size() == first.manifest().size(),
				"the wire carries " + received.manifest().size() + " entries, the capture "
					+ first.manifest().size());
			for (int index = 0; index < first.manifest().size(); index++) {
				var sent = first.manifest().get(index);
				var got = received.manifest().get(index);
				helper.assertTrue(got.rootKind() == sent.rootKind() && got.path().equals(sent.path())
						&& got.storedLength() == sent.storedLength() && Arrays.equals(got.sha256(), sent.sha256()),
					"entry " + sent.path() + " did not cross the wire as it was captured");
			}
			helper.succeed();
		} catch (Exception failure) {
			helper.fail("the world manifest did not cross the wire: " + failure);
		}
	}

	private static FriendlyByteBuf encode(SyncPackets.WorldManifest manifest) {
		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
		SyncPackets.WorldManifest.CODEC.encode(buffer, manifest);
		return buffer;
	}

	private static SyncPackets.WorldManifest decode(FriendlyByteBuf buffer) {
		return SyncPackets.WorldManifest.CODEC.decode(buffer);
	}
}
