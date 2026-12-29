package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.common.protocol.PlayerStatePackets;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What counts as a transfer this server sent.
 *
 * <p>The record is what the ownership check on the way back reads, so what it accepts is the rule: the session and the
 * generation this server wrote, and the one generation a child adds when it sends the state home.
 */
class ServerPlayerStateTransferRecordTest {
	private static final UUID PLAYER = new UUID(0, 311);
	private static final UUID SESSION = new UUID(0, 312);
	private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");

	/** No player to write to: this is the record alone, which is exactly what a caller without a connection has. */
	private final ServerPlayerStateTransfer transfers = new ServerPlayerStateTransfer(id -> Optional.empty(), () -> 40L);

	@Test
	void aTransferNobodyRecordedWasNotSent() {
		assertFalse(transfers.wasSent(transfer(SESSION, 5L)), "a transfer nobody recorded was treated as sent");
	}

	@Test
	void aRecordedTransferAndTheGenerationAfterItAreThisServers() {
		transfers.record(PLAYER, transfer(SESSION, 5L));

		assertTrue(transfers.wasSent(transfer(SESSION, 5L)), "the recorded transfer was not recognised");
		assertTrue(transfers.wasSent(transfer(SESSION, 6L)),
			"the child's own generation, one past what it was sent, was not recognised");
	}

	@Test
	void anotherSessionOrAGenerationBeyondTheNextIsRefused() {
		transfers.record(PLAYER, transfer(SESSION, 5L));

		assertFalse(transfers.wasSent(transfer(new UUID(0, 313), 5L)), "another session's transfer was accepted");
		assertFalse(transfers.wasSent(transfer(SESSION, 4L)), "an older generation was accepted");
		assertFalse(transfers.wasSent(transfer(SESSION, 7L)), "a generation past the child's own was accepted");
	}

	@Test
	void forgettingAPlayerDropsTheirRecord() {
		transfers.record(PLAYER, transfer(SESSION, 5L));
		transfers.forget(PLAYER);

		assertFalse(transfers.wasSent(transfer(SESSION, 5L)), "a forgotten player's transfer was still accepted");
	}

	private static PlayerStatePackets.Transfer transfer(UUID session, long generation) {
		return new PlayerStatePackets.Transfer(PLAYER, session, 40L, OVERWORLD, 0.0, 0.0, 0.0, generation, false,
			new byte[] {1}, new byte[] {2});
	}
}
