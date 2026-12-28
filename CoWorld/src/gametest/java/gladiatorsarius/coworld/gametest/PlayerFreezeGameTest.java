package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.protocol.PlayerStatePackets;
import gladiatorsarius.coworld.server.playerborder.PlayerFreeze;
import gladiatorsarius.coworld.server.playerborder.PlayerStateInstall;
import gladiatorsarius.coworld.server.playerborder.PlayerStateRead;
import gladiatorsarius.coworld.server.playerborder.ServerPlayerTarget;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.UUID;

/**
 * A frozen player, against a real server and a real level.
 *
 * <p>{@code docs/player-border-handover.md}: "Only the current owner publishes authoritative results." While a child
 * owns the chunk a player stands in, the child simulates them, so this server must not tick them. Two things follow
 * and both are checked here: the server's ticks do not move a frozen player, and a save taken during the freeze is the
 * server's own last state rather than a lost or invented one.
 *
 * <p>A control player carries the second half of the first case: if the control does not move either, the ticks never
 * reached the players at all and the frozen player's stillness would prove nothing.
 */
public final class PlayerFreezeGameTest {
	/** Enough ticks for gravity to move the control player a visible distance. */
	private static final int VERDICT_TICKS = 200;
	/** The delay the players are given to fall, well inside {@link #VERDICT_TICKS}. */
	private static final int FALL_TICKS = 20;

	@GameTest(maxTicks = VERDICT_TICKS)
	public void theServersTicksDoNotMoveAFrozenPlayer(GameTestHelper helper) {
		ServerPlayer frozen = helper.makeMockServerPlayerInLevel();
		ServerPlayer control = helper.makeMockServerPlayerInLevel();
		// Held clear of the floor so gravity is what would move them, and nothing else.
		frozen.setPos(frozen.getX(), frozen.getY() + 5.0, frozen.getZ());
		control.setPos(control.getX(), control.getY() + 5.0, control.getZ());
		frozen.setDeltaMovement(0.0, 0.0, 0.0);
		control.setDeltaMovement(0.0, 0.0, 0.0);
		double frozenStart = frozen.getY();
		double controlStart = control.getY();
		var freeze = PlayerFreeze.server();
		freeze.freeze(frozen.getUUID(), new UUID(0, 71), 12L);

		helper.runAfterDelay(FALL_TICKS, () -> {
			helper.assertTrue(freeze.frozen(frozen.getUUID()), "the freeze was lifted while the child still owns them");
			helper.assertTrue(frozen.getY() == frozenStart,
				"the server ticked a frozen player: y moved from " + frozenStart + " to " + frozen.getY());
			helper.assertTrue(control.getY() < controlStart,
				"the control player did not fall, so the ticks never reached the players and this proves nothing: y is "
					+ control.getY());
			freeze.unfreeze(frozen.getUUID(), PlayerFreeze.Reason.RETURNED);
			helper.succeed();
		});
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void aSaveTakenWhileFrozenIsTheServersOwnLastState(GameTestHelper helper) {
		ServerPlayer source = helper.makeMockServerPlayerInLevel();
		ServerPlayer target = helper.makeMockServerPlayerInLevel();
		source.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 3));
		var freeze = PlayerFreeze.server();
		freeze.freeze(source.getUUID(), new UUID(0, 72), 13L);

		// The read is the player's save, the same one an autosave writes: while frozen it must still see what this
		// server last had, not an empty or half-ticked player.
		PlayerStateRead.State state = new ServerPlayerTarget(source).state();
		var result = new PlayerStateInstall().install(transfer(source.getUUID(), 2L, state),
			new ServerPlayerTarget(target));

		helper.assertTrue(result == PlayerStateInstall.Result.INSTALLED, "the transfer was refused: " + result);
		helper.assertTrue(target.getInventory().getItem(0).is(Items.DIAMOND),
			"a save taken during the freeze did not carry what the server last had");
		helper.assertTrue(target.getInventory().getItem(0).getCount() == 3,
			"the saved stack size was lost: " + target.getInventory().getItem(0).getCount());
		helper.assertTrue(freeze.reclaim(PlayerFreeze.Reason.RECLAIMED) == 1,
			"a shutdown left the player frozen");
		helper.assertTrue(!freeze.frozen(source.getUUID()), "the player is still frozen after the shutdown lifted it");
		helper.succeed();
	}

	/** One transfer carrying exactly what a source player holds, as the format carries it. */
	private static PlayerStatePackets.Transfer transfer(UUID playerId, long generation, PlayerStateRead.State state) {
		return new PlayerStatePackets.Transfer(playerId, new UUID(0, 92), 40L,
			net.minecraft.resources.Identifier.withDefaultNamespace("overworld"), state.velocityX(), state.velocityY(),
			state.velocityZ(), generation, false, write(state.savedData()), write(state.cursorStack()));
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
