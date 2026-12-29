package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.client.log.CoWorldLog;
import gladiatorsarius.coworld.common.protocol.PlayerStatePackets;
import gladiatorsarius.coworld.server.playerborder.ChildPositionPublisher;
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
		ServerPlayer source = mockPlayer(helper);
		source.getInventory().setItem(0, new ItemStack(Items.STONE, 5));
		source.containerMenu.setCarried(new ItemStack(Items.DIRT, 2));
		source.setDeltaMovement(0.5, 0.0, -0.25);
		PlayerStateRead.State state = new ServerPlayerTarget(source).state();

		var created = ChildSidePlayer.spawn(helper.getLevel(), transfer(state));

		helper.assertTrue(created.isPresent(), "no player was created from a transfer that reads");
		ServerPlayer child = created.get();
		helper.assertTrue(child.connection != null,
			"the child's copy has no connection, and a player without one cannot be ticked");
		// The stub's whole job: the player ticks, and nothing it sends reaches a socket.
		child.tick();
		helper.assertTrue(child.getInventory().getItem(0).is(Items.STONE), "the inventory did not arrive");
		helper.assertTrue(child.getInventory().getItem(0).getCount() == 5, "the stack size did not arrive");
		helper.assertTrue(child.containerMenu.getCarried().is(Items.DIRT), "the cursor stack did not arrive");
		helper.assertTrue(Math.abs(child.getDeltaMovement().x - 0.5) < 1.0e-9, "the velocity did not arrive");
		succeed(helper);
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void aTransferThatDoesNotReadCreatesNoPlayer(GameTestHelper helper) {
		ServerPlayer source = mockPlayer(helper);
		PlayerStateRead.State state = new ServerPlayerTarget(source).state();
		var broken = new PlayerStatePackets.Transfer(source.getUUID(), new UUID(0, 91), 40L,
			net.minecraft.resources.Identifier.withDefaultNamespace("overworld"), 0.0, 0.0, 0.0, 1L, false,
			new byte[]{1, 2, 3}, write(state.cursorStack()));

		helper.assertTrue(ChildSidePlayer.spawn(helper.getLevel(), broken).isEmpty(),
			"a transfer that does not read produced a player");
		succeed(helper);
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void theChildPublishesWhereItsPlayerIs(GameTestHelper helper) {
		ServerPlayer source = mockPlayer(helper);
		PlayerStateRead.State state = new ServerPlayerTarget(source).state();
		ServerPlayer child = ChildSidePlayer.spawn(helper.getLevel(), transfer(state)).orElseThrow();
		child.setPos(12.5, 70.0, -3.25);
		child.setYRot(45.0f);
		child.setXRot(-10.0f);
		var publisher = new ChildPositionPublisher(new UUID(0, 76), child.getUUID());
		var sent = new java.util.ArrayList<gladiatorsarius.coworld.common.protocol.PlayerPosition>();

		boolean first = publisher.publish(child, 20L, sent::add);
		boolean again = publisher.publish(child, 20L, sent::add);

		helper.assertTrue(first, "the child's own position was not published");
		helper.assertTrue(!again, "the child published twice in one tick");
		helper.assertTrue(sent.size() == 1, "the link was handed " + sent.size() + " positions for one tick");
		var position = sent.get(0);
		helper.assertTrue(Math.abs(position.x() - 12.5) < 1.0e-9, "the x the child has is not the x it published");
		helper.assertTrue(Math.abs(position.z() + 3.25) < 1.0e-9, "the z the child has is not the z it published");
		helper.assertTrue(Math.abs(position.yaw() - 45.0f) < 1.0e-6, "the rotation did not travel");
		succeed(helper);
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void theChildSendsOneFramePerTickForItsPlayer(GameTestHelper helper) {
		ServerPlayer source = mockPlayer(helper);
		PlayerStateRead.State state = new ServerPlayerTarget(source).state();
		ServerPlayer child = ChildSidePlayer.spawn(helper.getLevel(), transfer(state)).orElseThrow();
		child.setPos(8.5, 70.0, 2.25);
		var sender = new gladiatorsarius.coworld.server.playerborder.ChildPositionSender();
		var frames = new java.util.ArrayList<byte[]>();
		sender.simulate(child, new UUID(0, 78));

		boolean first = sender.tick(30L, frames::add);
		boolean again = sender.tick(30L, frames::add);
		boolean next = sender.tick(31L, frames::add);

		helper.assertTrue(first, "no position frame went out for the child's own player");
		helper.assertTrue(!again, "a second frame went out in the same tick");
		helper.assertTrue(next, "the next tick produced no frame");
		helper.assertTrue(frames.size() == 2, "the link was handed " + frames.size() + " frames for two ticks");
		var decoded = gladiatorsarius.coworld.common.handover.HandoverRelay.payload(frames.get(0));
		helper.assertTrue(decoded instanceof gladiatorsarius.coworld.common.protocol.PlayerPosition,
			"the frame does not decode as a player position");
		var position = (gladiatorsarius.coworld.common.protocol.PlayerPosition) decoded;
		helper.assertTrue(Math.abs(position.x() - 8.5) < 1.0e-9, "the frame does not carry where the child has them");
		sender.stop();
		helper.assertTrue(!sender.simulating(), "the sender still simulates a player who went home");
		succeed(helper);
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void anArrivedStateBecomesThePlayerThisChildSimulates(GameTestHelper helper) {
		ServerPlayer source = mockPlayer(helper);
		PlayerStateRead.State state = new ServerPlayerTarget(source).state();
		var arrivals = new gladiatorsarius.coworld.server.playerborder.ChildPlayerArrivals();
		arrivals.arrived(transfer(state));
		var sender = new gladiatorsarius.coworld.server.playerborder.ChildPositionSender();
		var frames = new java.util.ArrayList<byte[]>();

		var made = arrivals.take(arrived -> {
			var spawned = ChildSidePlayer.spawn(helper.getLevel(), arrived);
			spawned.ifPresent(player -> sender.simulate(player, arrived.sessionId()));
			return spawned;
		});
		boolean ticked = sender.tick(40L, frames::add);

		helper.assertTrue(made.isPresent(), "an arrived state that reads produced no player");
		helper.assertTrue(sender.simulating(), "the child does not simulate the player whose state arrived");
		helper.assertTrue(ticked, "the player whose state arrived published no position");
		helper.assertTrue(frames.size() == 1, "the link was handed " + frames.size() + " frames for one tick");
		succeed(helper);
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void theLevelTicksTheChildsPlayer(GameTestHelper helper) {
		ServerPlayer source = mockPlayer(helper);
		PlayerStateRead.State state = new ServerPlayerTarget(source).state();
		ServerPlayer child = ChildSidePlayer.spawn(helper.getLevel(), transfer(state, new UUID(0, 92))).orElseThrow();
		// Somewhere with air above it, so nothing but gravity decides where the player goes.
		var start = helper.absolutePos(new net.minecraft.core.BlockPos(4, 3, 4));
		child.setPos(start.getX() + 0.5, start.getY() + 5.0, start.getZ() + 0.5);
		child.setDeltaMovement(0.0, 0.0, 0.0);
		int startedAtTick = child.tickCount;

		// What registration buys, stated as the property it is: the level's ticks reach this player. Whether a
		// simulated player also falls is vanilla's physics in a gametest world, and asserting it tested the world.
		helper.runAfterDelay(20, () -> {
			helper.assertTrue(child.tickCount > startedAtTick,
				"the level never ticked the child's player: " + child.tickCount + " from " + startedAtTick);
			child.discard();
			succeed(helper);
		});
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void forwardedInputMovesTheChildsPlayer(GameTestHelper helper) {
		ServerPlayer source = mockPlayer(helper);
		PlayerStateRead.State state = new ServerPlayerTarget(source).state();
		ServerPlayer child = ChildSidePlayer.spawn(helper.getLevel(), transfer(state, new UUID(0, 93))).orElseThrow();
		var start = helper.absolutePos(new net.minecraft.core.BlockPos(4, 3, 4));
		child.setPos(start.getX() + 0.5, start.getY() + 5.0, start.getZ() + 0.5);
		child.setDeltaMovement(0.0, 0.0, 0.0);
		child.setYRot(0.0f);
		var session = new UUID(0, 95);
		double startedAt = child.getZ();

		var applied = gladiatorsarius.coworld.server.playerborder.ChildPlayerInput.apply(child, session,
			new gladiatorsarius.coworld.common.protocol.PlayerInput(session, child.getUUID(), 40L,
				new net.minecraft.world.entity.player.Input(true, false, false, false, false, false, false), 0.0f,
				0.0f));
		helper.assertTrue(applied, "the input was refused for the child's own player");

		// Ticked here rather than through the level: the question is whether the input reaches the player's own
		// movement, and a level tick that does not move a player in this world would answer a different question.
		int ticksBefore = child.tickCount;
		for (int tick = 0; tick < 20; tick++) {
			// Both halves of a vanilla player's tick: the level's tick of the entity, and the simulation its connection
			// would normally drive. A child has no connection to drive it, so its loop calls the second one itself.
			child.tick();
			ChildSidePlayer.simulate(child);
		}
		// Everything that decides whether a ticked player moves, so a failure names the step that stopped rather than
		// only the distance that did not happen.
		CoWorldLog.info("[gametest] after 20 ticks: z={} from {} tickCount={} from {} zza={} xxa={} delta={} "
				+ "onGround={} ai={} input={} speed={}", child.getZ(), startedAt, child.tickCount, ticksBefore,
			child.zza, child.xxa, child.getDeltaMovement(), child.onGround(), child.isEffectiveAi(),
			child.getLastClientInput(), child.getSpeed());
		// tickCount is not the oracle here: Entity.commonTick advances it and the level calls commonTick before tick,
		// and this test drives the two halves by hand without the level. A 0 here says the harness bypassed the level,
		// not that the player was never ticked - theLevelTicksTheChildsPlayer covers the counter through the level.
		// The movement below is what this test asserts.
		helper.assertTrue(child.getZ() != startedAt,
			"forward input did not move the child's player: " + child.getZ() + " from " + startedAt
				+ " (zza=" + child.zza + ", delta=" + child.getDeltaMovement() + ", ai=" + child.isEffectiveAi()
				+ ", onGround=" + child.onGround() + ")");
		child.discard();
		succeed(helper);
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void inputForAnotherPlayerIsRefused(GameTestHelper helper) {
		ServerPlayer source = mockPlayer(helper);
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
		succeed(helper);
	}

	private static PlayerStatePackets.Transfer transfer(PlayerStateRead.State state) {
		return transfer(state, new UUID(0, 90));
	}

	/**
	 * The same transfer for a player with this id. A case that puts its player into the level needs its own id: two
	 * cases adding a player with one id is "UUID of added entity already exists", not a statement about the code.
	 */
	private static PlayerStatePackets.Transfer transfer(PlayerStateRead.State state, UUID playerId) {
		return new PlayerStatePackets.Transfer(playerId, new UUID(0, 91), 40L,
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
