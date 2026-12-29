package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.protocol.PlayerStatePackets;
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
 * A player state transfer against real players in a real level.
 *
 * <p>A unit test cannot reach this: the state is vanilla's own player save, and the cursor stack and velocity live on a
 * real player. What matters here is that what one player carries can be read, carried and put on another player
 * exactly, and that a second attempt at the same transfer does not put it on them twice.
 */
public final class PlayerStateInstallGameTest {
	/** Enough ticks for two mock players and one transfer; nothing here waits on a tick boundary. */
	private static final int VERDICT_TICKS = 200;

	@GameTest(maxTicks = VERDICT_TICKS)
	public void aTransferPutsAnotherPlayersStateOnThisOne(GameTestHelper helper) {
		ServerPlayer source = mockPlayer(helper);
		ServerPlayer target = mockPlayer(helper);
		source.getInventory().setItem(0, new ItemStack(Items.STONE, 5));
		source.containerMenu.setCarried(new ItemStack(Items.DIRT, 2));
		source.setDeltaMovement(0.5, 0.0, -0.25);
		PlayerStateRead.State state = new ServerPlayerTarget(source).state();
		var install = new PlayerStateInstall();

		var result = install.install(transfer(source.getUUID(), 1L, state), new ServerPlayerTarget(target));

		helper.assertTrue(result == PlayerStateInstall.Result.INSTALLED, "the transfer was refused: " + result);
		helper.assertTrue(target.getInventory().getItem(0).is(Items.STONE), "the inventory did not arrive");
		helper.assertTrue(target.getInventory().getItem(0).getCount() == 5, "the stack size did not arrive");
		helper.assertTrue(target.containerMenu.getCarried().is(Items.DIRT), "the cursor stack did not arrive");
		helper.assertTrue(target.containerMenu.getCarried().getCount() == 2, "the cursor stack size did not arrive");
		helper.assertTrue(Math.abs(target.getDeltaMovement().x - 0.5) < 1.0e-9, "the velocity did not arrive");
		succeed(helper);
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void theSameTransferIsNotPutOnThePlayerTwice(GameTestHelper helper) {
		ServerPlayer source = mockPlayer(helper);
		ServerPlayer target = mockPlayer(helper);
		source.getInventory().setItem(0, new ItemStack(Items.STONE, 5));
		var install = new PlayerStateInstall();
		var transfer = transfer(source.getUUID(), 1L, new ServerPlayerTarget(source).state());

		install.install(transfer, new ServerPlayerTarget(target));
		var result = install.install(transfer, new ServerPlayerTarget(target));

		helper.assertTrue(result == PlayerStateInstall.Result.REFUSED_STALE,
			"a repeated transfer was applied again: " + result);
		helper.assertTrue(target.getInventory().getItem(0).getCount() == 5,
			"the player holds the stack twice: " + target.getInventory().getItem(0).getCount());
		succeed(helper);
	}

	/** One transfer carrying exactly what a source player holds, as the format carries it. */
	private static PlayerStatePackets.Transfer transfer(UUID playerId, long generation, PlayerStateRead.State state) {
		return new PlayerStatePackets.Transfer(playerId, new UUID(0, 91), 40L,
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

	/** The mock players this class created, so each one can be taken back out of the level before the test ends. */
	private static final java.util.List<net.minecraft.server.level.ServerPlayer> MOCKS =
		new java.util.ArrayList<>();

	/**
	 * A mock player registered with the level, remembered so it can be removed again.
	 *
	 * <p>A mock player left in the level is a player the save writes, and a game test that leaves state behind changes
	 * what the next test sees - the world bootstrap capture counts the save's player files, so a leaked player is a
	 * staged entry it never asked for.
	 */
	private static net.minecraft.server.level.ServerPlayer mockPlayer(GameTestHelper helper) {
		net.minecraft.server.level.ServerPlayer player = helper.makeMockServerPlayerInLevel();
		MOCKS.add(player);
		return player;
	}

	/** Ends the test after taking every mock player back out of the level, and says so if one survives. */
	private static void succeed(GameTestHelper helper) {
		int before = helper.getLevel().players().size();
		int removed = 0;
		for (net.minecraft.server.level.ServerPlayer player : MOCKS) {
			if (!helper.getLevel().players().contains(player)) continue;
			player.level().removePlayerImmediately(player, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
			removed++;
		}
		MOCKS.clear();
		int left = helper.getLevel().players().size();
		helper.assertTrue(left == before - removed,
			"a mock player was left in the level: " + left + " left of " + before + " after removing " + removed);
		helper.succeed();
	}

}
