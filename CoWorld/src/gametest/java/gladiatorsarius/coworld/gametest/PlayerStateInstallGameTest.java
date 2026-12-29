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
		ServerPlayer source = unregisteredPlayer(helper);
		ServerPlayer target = unregisteredPlayer(helper);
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
		helper.succeed();
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void theSameTransferIsNotPutOnThePlayerTwice(GameTestHelper helper) {
		ServerPlayer source = unregisteredPlayer(helper);
		ServerPlayer target = unregisteredPlayer(helper);
		source.getInventory().setItem(0, new ItemStack(Items.STONE, 5));
		var install = new PlayerStateInstall();
		var transfer = transfer(source.getUUID(), 1L, new ServerPlayerTarget(source).state());

		install.install(transfer, new ServerPlayerTarget(target));
		var result = install.install(transfer, new ServerPlayerTarget(target));

		helper.assertTrue(result == PlayerStateInstall.Result.REFUSED_STALE,
			"a repeated transfer was applied again: " + result);
		helper.assertTrue(target.getInventory().getItem(0).getCount() == 5,
			"the player holds the stack twice: " + target.getInventory().getItem(0).getCount());
		helper.succeed();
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

	/**
	 * A player to read and write state on that never enters the level.
	 *
	 * <p>A mock registered with the level is ticked and saved by it, and it stays there for every case that runs
	 * afterwards: the world bootstrap capture counts those players' files, and a case that expects the level to hold
	 * the players it made is looking at everybody else's too. Only a case whose subject is the level's tick needs a
	 * player the level ticks; everything else gets one that exists and is not registered.
	 */
	private static net.minecraft.server.level.ServerPlayer unregisteredPlayer(GameTestHelper helper) {
		return new net.minecraft.server.level.ServerPlayer(helper.getLevel().getServer(), helper.getLevel(),
			new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "coworld-gametest"),
			net.minecraft.server.level.ClientInformation.createDefault());
	}

}
