package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.common.protocol.PlayerStatePackets;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerStateInstallTest {
	private static final UUID PLAYER = new UUID(0, 31);
	private static final UUID SESSION = new UUID(0, 32);
	private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");

	/** A player that holds a state and can be made to fail on the next write, which is what a failed apply looks like. */
	private static class FakePlayer implements PlayerStateInstall.Target {
		private PlayerStateRead.State state;
		private boolean failNext;
		private int writes;

		private FakePlayer(PlayerStateRead.State state) {
			this.state = state;
		}

		@Override
		public PlayerStateRead.State state() {
			return state;
		}

		@Override
		public void restore(PlayerStateRead.State next) {
			writes++;
			if (failNext) {
				failNext = false;
				// Half a write: the player now holds something that is neither state.
				state = PlayerStateInstall.state(tag("partial"), new CompoundTag(), 9, 9, 9);
				throw new IllegalStateException("the player could not be written");
			}
			state = next;
		}
	}

	private final PlayerStateInstall install = new PlayerStateInstall();

	@Test
	void aWholeTransferReplacesThePlayersState() {
		var player = new FakePlayer(current());

		var result = install.install(transfer(1L, playerState(), cursor()), player);

		assertEquals(PlayerStateInstall.Result.INSTALLED, result);
		assertEquals("transferred", player.state.savedData().getString("mark").orElseThrow());
		assertEquals(3, player.state.cursorStack().getInt("count").orElseThrow());
		assertEquals(0.25, player.state.velocityX());
		assertEquals(1, install.remembered());
	}

	@Test
	void theSameTransferIsRefusedTheSecondTime() {
		var player = new FakePlayer(current());
		var transfer = transfer(1L, playerState(), cursor());
		install.install(transfer, player);
		var afterFirst = player.state;

		var result = install.install(transfer, player);

		assertEquals(PlayerStateInstall.Result.REFUSED_ALREADY_APPLIED, result);
		assertEquals(1, player.writes, "the second attempt wrote nothing");
		assertEquals(afterFirst, player.state, "the state the first attempt made is what stays");
	}

	@Test
	void aFailedApplyPutsThePlayerBackExactly() {
		var player = new FakePlayer(current());
		var before = player.state;
		player.failNext = true;

		var result = install.install(transfer(1L, playerState(), cursor()), player);

		assertEquals(PlayerStateInstall.Result.ROLLED_BACK, result);
		assertEquals(before, player.state, "the player holds what they held before the attempt");
		assertEquals(0, install.remembered(), "a transfer that was rolled back may be attempted again");
	}

	@Test
	void aFailedRollbackIsRaisedRatherThanSwallowed() {
		var player = new FakePlayer(current()) {
			@Override
			public void restore(PlayerStateRead.State next) {
				throw new IllegalStateException("this player cannot be written at all");
			}
		};

		var thrown = assertThrows(IllegalStateException.class,
			() -> install.install(transfer(1L, playerState(), cursor()), player));

		assertTrue(thrown.getCause() instanceof IllegalStateException, "the failed apply is kept as the cause");
	}

	@Test
	void aTransferThatDoesNotReadTouchesNothing() {
		var player = new FakePlayer(current());
		var before = player.state;

		var result = install.install(transfer(1L, new byte[]{1, 2, 3}, write(cursor())), player);

		assertEquals(PlayerStateInstall.Result.REFUSED_UNREADABLE, result);
		assertEquals(0, player.writes, "an unreadable transfer is refused before anything is written");
		assertEquals(before, player.state);
	}

	@Test
	void onlyTheMostRecentTransfersAreRemembered() {
		var player = new FakePlayer(current());
		for (long generation = 0; generation < PlayerStateInstall.REMEMBERED + 5; generation++) {
			install.install(transfer(generation, playerState(), cursor()), player);
		}

		assertEquals(PlayerStateInstall.REMEMBERED, install.remembered(), "the memory is bounded");
	}

	private static PlayerStateRead.State current() {
		return PlayerStateInstall.state(tag("current"), new CompoundTag(), 0, 0, 0);
	}

	private static byte[] playerState() {
		return write(tag("transferred"));
	}

	private static CompoundTag tag(String mark) {
		var tag = new CompoundTag();
		tag.putString("mark", mark);
		return tag;
	}

	private static CompoundTag cursor() {
		var tag = new CompoundTag();
		tag.putString("id", "minecraft:stone");
		tag.putInt("count", 3);
		return tag;
	}

	private static PlayerStatePackets.Transfer transfer(long generation, byte[] savedData, CompoundTag cursor) {
		return transfer(generation, savedData, write(cursor));
	}

	private static PlayerStatePackets.Transfer transfer(long generation, byte[] savedData, byte[] cursorStack) {
		return new PlayerStatePackets.Transfer(PLAYER, SESSION, 40L, OVERWORLD, 0.25, -0.5, 0.0, generation, true,
			savedData, cursorStack);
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
}
