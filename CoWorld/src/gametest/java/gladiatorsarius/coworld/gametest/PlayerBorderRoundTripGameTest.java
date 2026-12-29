package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.protocol.PlayerPosition;
import gladiatorsarius.coworld.common.protocol.PlayerStatePackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.playerborder.ChildPositionPublisher;
import gladiatorsarius.coworld.server.playerborder.ChildSidePlayer;
import gladiatorsarius.coworld.server.playerborder.PlayerBorderCoordinator;
import gladiatorsarius.coworld.server.playerborder.PlayerBorderFreezes;
import gladiatorsarius.coworld.server.playerborder.PlayerBorderMoves;
import gladiatorsarius.coworld.server.playerborder.PlayerFreeze;
import gladiatorsarius.coworld.server.playerborder.PlayerPositionApplier;
import gladiatorsarius.coworld.server.playerborder.PlayerPositionRelay;
import gladiatorsarius.coworld.server.playerborder.PlayerStateInstall;
import gladiatorsarius.coworld.server.playerborder.PlayerStateRead;
import gladiatorsarius.coworld.server.playerborder.PlayerStateReturn;
import gladiatorsarius.coworld.server.playerborder.ServerPlayerPositionTarget;
import gladiatorsarius.coworld.server.playerborder.ServerPlayerStateTransfer;
import gladiatorsarius.coworld.server.playerborder.ServerPlayerTarget;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/**
 * One player through the whole round trip, in one place.
 *
 * <p>{@code docs/player-border-handover.md}: the owner of the chunk containing a player's position simulates them, and
 * only the current owner publishes authoritative results. So a crossing into a child's unit freezes the player, their
 * state goes to the child, the child publishes where they are, the real server moves them by it, and the state coming
 * home lifts the freeze - and each step has to leave the next one able to happen.
 *
 * <p>What this cannot cover, named: the two wire hops (the child's frame relayed up by the client, and the state relayed
 * down to it). A server gametest has no client, so those are covered where they live - the relay's own tests - and the
 * loop here is the logic that runs between them.
 */
public final class PlayerBorderRoundTripGameTest {
	private static final int VERDICT_TICKS = 200;
	private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");

	@GameTest(maxTicks = VERDICT_TICKS)
	public void aPlayerCrossesIntoAChildAndComesHome(GameTestHelper helper) {
		ServerPlayer real = mockPlayer(helper);
		real.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 4));
		var freeze = PlayerFreeze.server();
		freeze.setEnabled(true);
		UUID session = new UUID(0, 81);
		var decided = new AtomicReference<>(crossing(31L, real.getUUID(),
			new OwnershipLedger.SubServer(session)));
		var stateDown = new AtomicReference<PlayerStatePackets.Transfer>();
		var transfers = new ServerPlayerStateTransfer(id -> Optional.of(real), () -> 40L);
		var freezes = new PlayerBorderFreezes(freeze, playerId -> decided.get(),
			new PlayerBorderFreezes.Transfers() {
				@Override
				public Optional<PlayerStatePackets.Transfer> stateFor(UUID playerId, UUID sessionId,
						long destinationGeneration) {
					return transfers.stateFor(playerId, sessionId, destinationGeneration);
				}

				@Override
				public void send(UUID playerId, PlayerStatePackets.Transfer transfer) {
					// No connection in a gametest: the state is captured where the child would receive it.
					stateDown.set(transfer);
				}
			});

		// 1. The crossing into the child's unit freezes the player and sends their state down.
		var entered = freezes.accept(moved(real.getUUID(), 31L));
		helper.assertTrue(entered == PlayerBorderFreezes.Outcome.FROZE, "the crossing did not freeze: " + entered);
		helper.assertTrue(freeze.frozen(real.getUUID()), "the real server still publishes a player a child simulates");
		helper.assertTrue(stateDown.get() != null, "no state went down with the freeze");

		// 2. The child makes its player from that state, holding exactly what the real player holds.
		var childPlayer = ChildSidePlayer.spawn(helper.getLevel(), stateDown.get());
		helper.assertTrue(childPlayer.isPresent(), "the child could not make a player from the state it was sent");
		helper.assertTrue(childPlayer.get().getInventory().getItem(0).is(Items.DIAMOND),
			"the child's player does not hold what the real player held");

		// 3. The child publishes where that player is.
		childPlayer.get().setPos(real.getX() + 2.0, real.getY(), real.getZ());
		var publisher = new ChildPositionPublisher(session, real.getUUID());
		var frames = new java.util.ArrayList<PlayerPosition>();
		helper.assertTrue(publisher.publish(childPlayer.get(), 41L, frames::add), "the child published no position");

		// 4. The real server takes it and moves the real player by it, correcting the client past the threshold.
		var relay = new PlayerPositionRelay(freeze);
		var applier = new PlayerPositionApplier(new ServerPlayerPositionTarget(real));
		var applied = relay.accept(frames.get(0), applier);
		helper.assertTrue(applied == PlayerPositionRelay.Result.APPLIED, "the child's position was dropped: " + applied);
		helper.assertTrue(Math.abs(real.getX() - (childPlayer.get().getX())) < 1.0e-6,
			"the real player is not where the child has them");

		// 5. The child's state comes home and installs on the real player.
		var returned = new PlayerStateReturn(freeze).returned(
			stateFor(childPlayer.get(), real.getUUID(), session), id -> Optional.of(new ServerPlayerTarget(real)));
		helper.assertTrue(returned.isPresent(), "the returned state was not handled");
		helper.assertTrue(returned.get().result() == PlayerStateInstall.Result.INSTALLED,
			"the returned state was refused: " + returned.get().result());

		// 6. The crossing home lifts the freeze, and the player is this server's again.
		decided.set(crossing(32L, real.getUUID(), OwnershipLedger.RealServer.INSTANCE));
		var home = freezes.accept(moved(real.getUUID(), 32L));
		helper.assertTrue(home == PlayerBorderFreezes.Outcome.LIFTED || home == PlayerBorderFreezes.Outcome.UNCHANGED,
			"coming home did not leave the player published: " + home);
		helper.assertTrue(!freeze.frozen(real.getUUID()), "the player is still frozen after coming home");
		succeed(helper);
	}

	/** A state transfer carrying exactly what that player holds, as the format carries it. */
	private static PlayerStatePackets.Transfer stateFor(ServerPlayer player, UUID playerId, UUID sessionId) {
		PlayerStateRead.State state = new ServerPlayerTarget(player).state();
		return new PlayerStatePackets.Transfer(playerId, sessionId, 41L, OVERWORLD, state.velocityX(),
			state.velocityY(), state.velocityZ(), 3L, false, write(state.savedData()), write(state.cursorStack()));
	}

	private static byte[] write(net.minecraft.nbt.CompoundTag tag) {
		var bytes = new java.io.ByteArrayOutputStream();
		try (var out = new java.io.DataOutputStream(bytes)) {
			net.minecraft.nbt.NbtIo.write(tag, out);
		} catch (java.io.IOException impossible) {
			throw new IllegalStateException(impossible);
		}
		return bytes.toByteArray();
	}

	private static PlayerBorderMoves.Crossing moved(UUID playerId, long id) {
		var unit = new TransferUnit(OVERWORLD, java.util.Set.of(new ChunkPos(1, 1)));
		return new PlayerBorderMoves.Crossing(id, playerId,
			List.of(new PlayerBorderMoves.Move(unit, PlayerBorderMoves.Direction.ENTERING)));
	}

	private static PlayerBorderCoordinator.Crossing crossing(long id, UUID playerId, OwnershipLedger.Owner destination) {
		return new PlayerBorderCoordinator.Crossing(id, playerId, OVERWORLD, new ChunkPos(0, 0), OVERWORLD,
			new ChunkPos(1, 1), OwnershipLedger.RealServer.INSTANCE, destination, 3L, 10L);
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
