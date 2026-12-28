package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.common.protocol.PlayerStatePackets;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerStateReturnTest {
	private static final UUID PLAYER = new UUID(0, 201);
	private static final UUID SESSION = new UUID(0, 202);

	private final PlayerFreeze freeze = new PlayerFreeze();

	{
		freeze.setEnabled(true);
	}

	@Test
	void aTransferForAPlayerWhoIsNotHereLiftsNothing() {
		freeze.freeze(PLAYER, SESSION, 1L);
		var returned = new PlayerStateReturn(freeze);

		Optional<PlayerStateReturn.Outcome> outcome = returned.returned(transfer(garbage()), playerId -> Optional.empty());

		assertTrue(outcome.isEmpty(), "a transfer for an absent player was reported as handled");
		assertTrue(freeze.frozen(PLAYER), "an absent player's freeze was lifted");
	}

	@Test
	void aRefusedTransferLiftsNothing() {
		freeze.freeze(PLAYER, SESSION, 1L);
		var returned = new PlayerStateReturn(freeze);
		var target = new RecordingTarget();

		Optional<PlayerStateReturn.Outcome> outcome = returned.returned(transfer(garbage()),
			playerId -> Optional.of(target));

		assertTrue(outcome.isPresent());
		assertEquals(PlayerStateInstall.Result.REFUSED_UNREADABLE, outcome.get().result(),
			"garbage was not refused");
		assertFalse(outcome.get().unfrozen(), "a refused transfer lifted the freeze");
		assertTrue(freeze.frozen(PLAYER), "a refused transfer unfroze the player, who would then be published twice");
		assertTrue(target.restored.isEmpty(), "a refused transfer wrote to the player");
	}

	@Test
	void aTransferForAnotherPlayerIsNotInstalledOnThisOne() {
		freeze.freeze(PLAYER, SESSION, 1L);
		var returned = new PlayerStateReturn(freeze);
		UUID asked = new UUID(0, 203);
		var seen = new HashMap<UUID, Boolean>();

		returned.returned(transfer(garbage()), playerId -> {
			seen.put(playerId, Boolean.TRUE);
			return Optional.of(new RecordingTarget());
		});

		assertTrue(seen.containsKey(PLAYER), "the player the transfer names was not the one asked for");
		assertFalse(seen.containsKey(asked));
	}

	private static PlayerStatePackets.Transfer transfer(byte[] savedData) {
		return new PlayerStatePackets.Transfer(PLAYER, SESSION, 40L, Identifier.withDefaultNamespace("overworld"),
			0.0, 0.0, 0.0, 1L, false, savedData, garbage());
	}

	private static byte[] garbage() {
		return new byte[] {1, 2, 3, 4};
	}

	/** A target that records what was written to it and never has a state of its own. */
	private static final class RecordingTarget implements PlayerStateInstall.Target {
		private final Map<String, Object> restored = new HashMap<>();

		@Override
		public PlayerStateRead.State state() {
			return null;
		}

		@Override
		public void restore(PlayerStateRead.State state) {
			restored.put("state", state);
		}
	}
}
