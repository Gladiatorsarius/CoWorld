package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.protocol.PlayerStatePackets;
import gladiatorsarius.coworld.server.playerborder.ChildSidePlayer;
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
 * The player a child makes for someone who is not connected to it, against a real level.
 *
 * <p>A unit test cannot reach this: the player is a real entity on a real level and its state is vanilla's own player
 * save. What matters here is that the child's copy starts as exactly the state the transfer carries, that it has no
 * connection at all, and that a transfer which does not read creates no player rather than half of one.
 */
public final class ChildSidePlayerGameTest {
	private static final int VERDICT_TICKS = 200;

	@GameTest(maxTicks = VERDICT_TICKS)
	public void aChildSidePlayerStartsAsTheTransferSays(GameTestHelper helper) {
		ServerPlayer source = helper.makeMockServerPlayerInLevel();
		source.getInventory().setItem(0, new ItemStack(Items.STONE, 5));
		source.containerMenu.setCarried(new ItemStack(Items.DIRT, 2));
		source.setDeltaMovement(0.5, 0.0, -0.25);
		PlayerStateRead.State state = new ServerPlayerTarget(source).state();

		var created = ChildSidePlayer.spawn(helper.getLevel(), transfer(state));

		helper.assertTrue(created.isPresent(), "no player was created from a transfer that reads");
		ServerPlayer child = created.get();
		helper.assertTrue(child.connection == null, "the child's copy has a connection, which it must not");
		helper.assertTrue(child.getInventory().getItem(0).is(Items.STONE), "the inventory did not arrive");
		helper.assertTrue(child.getInventory().getItem(0).getCount() == 5, "the stack size did not arrive");
		helper.assertTrue(child.containerMenu.getCarried().is(Items.DIRT), "the cursor stack did not arrive");
		helper.assertTrue(Math.abs(child.getDeltaMovement().x - 0.5) < 1.0e-9, "the velocity did not arrive");
		helper.succeed();
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void aTransferThatDoesNotReadCreatesNoPlayer(GameTestHelper helper) {
		ServerPlayer source = helper.makeMockServerPlayerInLevel();
		PlayerStateRead.State state = new ServerPlayerTarget(source).state();
		var broken = new PlayerStatePackets.Transfer(source.getUUID(), new UUID(0, 91), 40L,
			net.minecraft.resources.Identifier.withDefaultNamespace("overworld"), 0.0, 0.0, 0.0, 1L, false,
			new byte[]{1, 2, 3}, write(state.cursorStack()));

		helper.assertTrue(ChildSidePlayer.spawn(helper.getLevel(), broken).isEmpty(),
			"a transfer that does not read produced a player");
		helper.succeed();
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void theLevelTicksTheChildsPlayer(GameTestHelper helper) {
		ServerPlayer source = helper.makeMockServerPlayerInLevel();
		PlayerStateRead.State state = new ServerPlayerTarget(source).state();
		ServerPlayer child = ChildSidePlayer.spawn(helper.getLevel(), transfer(state)).orElseThrow();
		// Somewhere with air above it, so nothing but gravity decides where the player goes.
		var start = helper.absolutePos(new net.minecraft.core.BlockPos(4, 3, 4));
		child.setPos(start.getX() + 0.5, start.getY(), start.getZ() + 0.5);
		child.setDeltaMovement(0.0, 0.0, 0.0);
		double startedAt = child.getY();
		helper.getLevel().addFreshEntity(child);

		helper.runAfterDelay(20, () -> {
			helper.assertTrue(child.getY() < startedAt,
				"the child's player did not fall, so the level is not ticking it: " + child.getY() + " from "
					+ startedAt);
			child.discard();
			helper.succeed();
		});
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void forwardedInputMovesTheChildsPlayer(GameTestHelper helper) {
		ServerPlayer source = helper.makeMockServerPlayerInLevel();
		PlayerStateRead.State state = new ServerPlayerTarget(source).state();
		ServerPlayer child = ChildSidePlayer.spawn(helper.getLevel(), transfer(state)).orElseThrow();
		var start = helper.absolutePos(new net.minecraft.core.BlockPos(4, 3, 4));
		child.setPos(start.getX() + 0.5, start.getY(), start.getZ() + 0.5);
		child.setDeltaMovement(0.0, 0.0, 0.0);
		child.setYRot(0.0f);
		helper.getLevel().addFreshEntity(child);
		var session = new UUID(0, 95);
		double startedAt = child.getZ();

		var applied = gladiatorsarius.coworld.server.playerborder.ChildPlayerInput.apply(child, session,
			new gladiatorsarius.coworld.common.protocol.PlayerInput(session, child.getUUID(), 40L,
				new net.minecraft.world.entity.player.Input(true, false, false, false, false, false, false), 0.0f,
				0.0f));
		helper.assertTrue(applied, "the input was refused for the child's own player");

		helper.runAfterDelay(20, () -> {
			helper.assertTrue(child.getZ() != startedAt,
				"forward input did not move the child's player: " + child.getZ() + " from " + startedAt);
			child.discard();
			helper.succeed();
		});
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void inputForAnotherPlayerIsRefused(GameTestHelper helper) {
		ServerPlayer source = helper.makeMockServerPlayerInLevel();
		PlayerStateRead.State state = new ServerPlayerTarget(source).state();
		ServerPlayer child = ChildSidePlayer.spawn(helper.getLevel(), transfer(state)).orElseThrow();
		var session = new UUID(0, 96);
		var before = child.getZ();

		var applied = gladiatorsarius.coworld.server.playerborder.ChildPlayerInput.apply(child, session,
			new gladiatorsarius.coworld.common.protocol.PlayerInput(session, new UUID(0, 97), 40L,
				new net.minecraft.world.entity.player.Input(true, false, false, false, false, false, false), 0.0f,
				0.0f));

		helper.assertTrue(!applied, "input for another player was applied");
		helper.assertTrue(child.getZ() == before, "a refused input moved the player");
		child.discard();
		helper.succeed();
	}

	private static PlayerStatePackets.Transfer transfer(PlayerStateRead.State state) {
		return new PlayerStatePackets.Transfer(new UUID(0, 90), new UUID(0, 91), 40L,
			net.minecraft.resources.Identifier.withDefaultNamespace("overworld"), state.velocityX(), state.velocityY(),
			state.velocityZ(), 1L, false, write(state.savedData()), write(state.cursorStack()));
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
