package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.common.protocol.PlayerStatePackets;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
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
		var returned = new PlayerStateReturn(freeze, transfer -> true);

		Optional<PlayerStateReturn.Outcome> outcome = returned.returned(transfer(garbage()), playerId -> Optional.empty());

		assertTrue(outcome.isEmpty(), "a transfer for an absent player was reported as handled");
		assertTrue(freeze.frozen(PLAYER), "an absent player's freeze was lifted");
	}

	@Test
	void aRefusedTransferLiftsNothing() {
		freeze.freeze(PLAYER, SESSION, 1L);
		var returned = new PlayerStateReturn(freeze, transfer -> true);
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
	void aTransferIsHandedToThePlayerItNames() {
		freeze.freeze(PLAYER, SESSION, 1L);
		var returned = new PlayerStateReturn(freeze, transfer -> true);
		var asked = new ArrayList<UUID>();

		returned.returned(transfer(garbage()), playerId -> {
			asked.add(playerId);
			return Optional.of(new RecordingTarget());
		});

		assertEquals(List.of(PLAYER), asked, "the player the transfer names was not the one asked for");
	}

	@Test
	void aReturnThatInstallsLiftsTheFreezeAndSaysSo() {
		freeze.freeze(PLAYER, SESSION, 1L);
		var returned = new PlayerStateReturn(freeze, transfer -> true);

		var outcome = returned.returned(validTransfer(SESSION, 1L),
			playerId -> Optional.of(new RecordingTarget())).orElseThrow();

		assertEquals(PlayerStateInstall.Result.INSTALLED, outcome.result());
		assertTrue(outcome.unfrozen(), "a landed return did not lift the freeze");
		assertFalse(freeze.frozen(PLAYER), "the player is still frozen after a landed return");
	}

	@Test
	void aNewSessionAfterAnotherChildIsNotHeldToTheOldRecord() {
		var secondSession = new UUID(0, 299);
		var returned = new PlayerStateReturn(freeze, transfer -> true);
		freeze.freeze(PLAYER, SESSION, 1L);
		assertEquals(PlayerStateInstall.Result.INSTALLED,
			returned.returned(validTransfer(SESSION, 1L), playerId -> Optional.of(new RecordingTarget()))
				.orElseThrow().result());

		freeze.freeze(PLAYER, secondSession, 2L);

		assertEquals(PlayerStateInstall.Result.INSTALLED,
			returned.returned(validTransfer(secondSession, 1L), playerId -> Optional.of(new RecordingTarget()))
				.orElseThrow().result(),
			"the new session's transfer was refused against the old session's record");
	}

	@Test
	void forgettingMakesTheSameTransferInstallAgain() {
		var returned = new PlayerStateReturn(freeze, transfer -> true);
		freeze.freeze(PLAYER, SESSION, 1L);
		assertEquals(PlayerStateInstall.Result.INSTALLED,
			returned.returned(validTransfer(SESSION, 1L), playerId -> Optional.of(new RecordingTarget()))
				.orElseThrow().result());

		returned.forget(PLAYER);
		freeze.freeze(PLAYER, SESSION, 2L);

		assertEquals(PlayerStateInstall.Result.INSTALLED,
			returned.returned(validTransfer(SESSION, 1L), playerId -> Optional.of(new RecordingTarget()))
				.orElseThrow().result(),
			"the same transfer was refused after the freeze it belonged to ended");
	}

	@Test
	void anOlderTransferInTheSameSessionIsRefusedRatherThanCleared() {
		var returned = new PlayerStateReturn(freeze, transfer -> true);
		freeze.freeze(PLAYER, SESSION, 1L);
		assertEquals(PlayerStateInstall.Result.INSTALLED,
			returned.returned(validTransfer(SESSION, 2L), playerId -> Optional.of(new RecordingTarget()))
				.orElseThrow().result());

		freeze.freeze(PLAYER, SESSION, 2L);

		assertEquals(PlayerStateInstall.Result.REFUSED_STALE,
			returned.returned(validTransfer(SESSION, 1L), playerId -> Optional.of(new RecordingTarget()))
				.orElseThrow().result(),
			"an older transfer in the same session was applied instead of refused");
	}

	private static PlayerStatePackets.Transfer validTransfer(UUID session, long generation) {
		return new PlayerStatePackets.Transfer(PLAYER, session, 40L, Identifier.withDefaultNamespace("overworld"),
			0.0, 0.0, 0.0, generation, false, write(tag("returned")), write(new CompoundTag()));
	}

	private static CompoundTag tag(String mark) {
		var tag = new CompoundTag();
		tag.putString("mark", mark);
		return tag;
	}

	private static byte[] write(CompoundTag tag) {
		var bytes = new ByteArrayOutputStream();
		try (var out = new DataOutputStream(bytes)) {
			NbtIo.write(tag, out);
		} catch (IOException impossible) {
			throw new IllegalStateException(impossible);
		}
		return bytes.toByteArray();
	}

	private static PlayerStatePackets.Transfer transfer(byte[] savedData) {
		return new PlayerStatePackets.Transfer(PLAYER, SESSION, 40L, Identifier.withDefaultNamespace("overworld"),
			0.0, 0.0, 0.0, 1L, false, savedData, garbage());
	}

	private static PlayerStatePackets.Transfer transferWithSession(byte[] savedData, UUID session) {
		return new PlayerStatePackets.Transfer(PLAYER, session, 40L, Identifier.withDefaultNamespace("overworld"),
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
	@Test
	void aTransferThisServerNeverSentIsRefused() {
		freeze.freeze(PLAYER, SESSION, 1L);
		var returned = new PlayerStateReturn(freeze, transfer -> false);
		var target = new RecordingTarget();

		Optional<PlayerStateReturn.Outcome> outcome = returned.returned(transfer(garbage()),
			playerId -> Optional.of(target));

		assertTrue(outcome.isPresent());
		assertEquals(PlayerStateInstall.Result.REFUSED_NOT_OWNER, outcome.get().result(),
			"a transfer this server never sent was not refused");
		assertFalse(outcome.get().unfrozen(), "a transfer this server never sent lifted the freeze");
		assertTrue(freeze.frozen(PLAYER), "the player stopped being frozen");
		assertTrue(!!target.restored.isEmpty(), "a transfer this server never sent was written to the player");
	}

	@Test
	void aTransferForASessionThePlayerIsNotFrozenForIsRefused() {
		freeze.freeze(PLAYER, SESSION, 1L);
		var returned = new PlayerStateReturn(freeze, transfer -> true);
		var target = new RecordingTarget();
		var otherSession = new UUID(0, 299);

		Optional<PlayerStateReturn.Outcome> outcome = returned.returned(transferWithSession(garbage(), otherSession),
			playerId -> Optional.of(target));

		assertTrue(outcome.isPresent());
		assertEquals(PlayerStateInstall.Result.REFUSED_NOT_OWNER, outcome.get().result(),
			"a transfer for another session was not refused");
		assertTrue(freeze.frozen(PLAYER), "a transfer for another session lifted the freeze");
		assertTrue(!!target.restored.isEmpty(), "a transfer for another session was written to the player");
	}

	@Test
	void nothingIsAcceptedWhileFreezingIsOff() {
		freeze.setEnabled(false);
		try {
			freeze.freeze(PLAYER, SESSION, 1L);
			var returned = new PlayerStateReturn(freeze, transfer -> true);
			var target = new RecordingTarget();

			Optional<PlayerStateReturn.Outcome> outcome = returned.returned(transfer(garbage()),
				playerId -> Optional.of(target));

			assertTrue(outcome.isPresent());
			assertEquals(PlayerStateInstall.Result.REFUSED_NOT_OWNER, outcome.get().result(),
				"a transfer installed while freezing was off");
			assertTrue(!!target.restored.isEmpty(), "a transfer was written to the player while freezing was off");
		} finally {
			freeze.setEnabled(true);
			freeze.unfreeze(PLAYER, PlayerFreeze.Reason.RETURNED);
		}
	}

	@Test
	void aPlayerWhoWentToAnotherChildComesHomeOnTheNewSession() {
		UUID secondSession = new UUID(0, 298);
		freeze.freeze(PLAYER, SESSION, 1L);
		var returned = new PlayerStateReturn(freeze, transfer -> true);
		var first = new RecordingTarget();
		returned.returned(transfer(garbage()), playerId -> Optional.of(first));

		// The player left this child for another: the freeze is now for that session, and the state comes home on it.
		freeze.unfreeze(PLAYER, PlayerFreeze.Reason.RETURNED);
		freeze.freeze(PLAYER, secondSession, 2L);
		var second = new RecordingTarget();

		Optional<PlayerStateReturn.Outcome> outcome = returned.returned(
			transferWithSession(garbage(), secondSession), playerId -> Optional.of(second));

		assertTrue(outcome.isPresent());
		assertEquals(PlayerStateInstall.Result.REFUSED_UNREADABLE, outcome.get().result(),
			"the new session's transfer was refused as stale rather than read");
	}

	@Test
	void aSecondVisitToTheSameChildInstallsAgain() {
		// Two full crossings in one session: the destination generation does not move while the chunk is not
		// reclaimed, so both returns carry the same generation and the second would be stale against the first.
		var returned = new PlayerStateReturn(freeze, transfer -> true);
		var target = new RecordingTarget();
		freeze.freeze(PLAYER, SESSION, 1L);
		var first = transfer(garbage());
		var one = returned.returned(first, playerId -> Optional.of(target));
		assertTrue(one.isPresent());
		returned.forget(PLAYER);

		freeze.freeze(PLAYER, SESSION, 2L);
		var second = returned.returned(transfer(garbage()), playerId -> Optional.of(target));

		assertTrue(second.isPresent());
		assertEquals(PlayerStateInstall.Result.REFUSED_UNREADABLE, second.get().result(),
			"the second visit's transfer was refused as stale instead of being read");
	}

}
