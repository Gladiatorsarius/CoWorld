package gladiatorsarius.coworld.gametest;
import gladiatorsarius.coworld.client.log.CoWorldLog;
import gladiatorsarius.coworld.common.protocol.PlayerPosition;

import gladiatorsarius.coworld.common.protocol.PlayerStatePackets;
import gladiatorsarius.coworld.server.playerborder.PlayerBorderFreezes;
import gladiatorsarius.coworld.server.playerborder.PlayerBorderMoves;
import gladiatorsarius.coworld.server.playerborder.PlayerBorderCoordinator;
import gladiatorsarius.coworld.server.playerborder.PlayerFreeze;
import gladiatorsarius.coworld.server.playerborder.PlayerPositionRelay;
import gladiatorsarius.coworld.server.playerborder.ServerPlayerPositionTarget;
import gladiatorsarius.coworld.server.playerborder.ServerPlayerStateTransfer;
import gladiatorsarius.coworld.server.playerborder.PlayerPositionApplier;
import gladiatorsarius.coworld.server.playerborder.PlayerStateInstall;
import gladiatorsarius.coworld.server.playerborder.PlayerStateRead;
import gladiatorsarius.coworld.server.playerborder.PlayerStateReturn;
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
import java.util.Optional;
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
		int frozenTicks = frozen.tickCount;
		int controlTicks = control.tickCount;
		var freeze = PlayerFreeze.server();
		// The table is off in production until the whole player round trip exists; a gametest switches it on.
		freeze.setEnabled(true);
		freeze.freeze(frozen.getUUID(), new UUID(0, 71), 12L);

		// The count of ticks each player actually received, not where they ended up: a player who is not ticked and a
		// player who is ticked but has nowhere to fall look identical in a position, and only one of them is the guard.
		helper.runAfterDelay(FALL_TICKS, () -> {
			helper.assertTrue(freeze.frozen(frozen.getUUID()), "the freeze was lifted while the child still owns them");
			// What the guard does, measured where it happens: every tick the level sent this player was stopped.
			// What the level saw, so a zero count says whether the player was ticked at all, whether the level holds
			// it, and whether the other player in the same level was ticked.
			CoWorldLog.info("[gametest] freeze case: levelPlayers={} frozenInLevel={} frozenTicks={} controlTicks={} "
					+ "cancelled={} controlCancelled={} frozen={} enabled={}", helper.getLevel().players().size(),
				helper.getLevel().players().contains(frozen), frozen.tickCount, control.tickCount,
				freeze.cancelledTicks(frozen.getUUID()), freeze.cancelledTicks(control.getUUID()),
				freeze.frozen(frozen.getUUID()), freeze.enabled());
			helper.assertTrue(freeze.cancelledTicks(frozen.getUUID()) > 0,
				"the tick guard stopped nothing, so it is not being applied at all: levelPlayers="
					+ helper.getLevel().players().size() + " frozenTicks=" + frozen.tickCount + " controlTicks="
					+ control.tickCount);
			helper.assertTrue(frozen.tickCount == frozenTicks,
				"the server ticked a frozen player: " + frozen.tickCount + " ticks from " + frozenTicks);
			helper.assertTrue(control.tickCount > controlTicks,
				"the control player was not ticked either, so the ticks never reached the players and this proves "
					+ "nothing: " + control.tickCount + " ticks from " + controlTicks);
			freeze.unfreeze(frozen.getUUID(), PlayerFreeze.Reason.RETURNED);
			// The freeze table is the server's one table and every case shares it: switched off here so a case
			// cannot inherit another's switch, whatever order the tests run in.
			PlayerFreeze.server().setEnabled(false);
			// The freeze table is the server's one table and every case shares it: switched off here so a case cannot
		// inherit another's switch, whatever order the tests run in.
		PlayerFreeze.server().setEnabled(false);
		helper.succeed();
		});
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void aSaveTakenWhileFrozenIsTheServersOwnLastState(GameTestHelper helper) {
		ServerPlayer source = helper.makeMockServerPlayerInLevel();
		ServerPlayer target = helper.makeMockServerPlayerInLevel();
		source.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 3));
		var freeze = PlayerFreeze.server();
		freeze.setEnabled(true);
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
		// Per player, not reclaim: this table is the server's one table, and every case in this class shares it. A
		// reclaim here would lift another case's freeze and fail that case instead of this one. Reclaim's own
		// behaviour is a unit test, where it has a table to itself.
		helper.assertTrue(freeze.unfreeze(source.getUUID(), PlayerFreeze.Reason.RECLAIMED),
			"a shutdown left the player frozen");
		helper.assertTrue(!freeze.frozen(source.getUUID()), "the player is still frozen after the shutdown lifted it");
		// The freeze table is the server's one table and every case shares it: switched off here so a case cannot
		// inherit another's switch, whatever order the tests run in.
		PlayerFreeze.server().setEnabled(false);
		helper.succeed();
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void anAutosaveDuringTheFreezeWritesTheServersOwnPlayerFile(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().setItem(0, new ItemStack(Items.EMERALD, 4));
		var freeze = PlayerFreeze.server();
		freeze.setEnabled(true);
		freeze.freeze(player.getUUID(), new UUID(0, 73), 14L);

		// The save the player list writes for an autosave, into the file the player list would write it to, taken
		// while the player is frozen: the file must hold this server's own last state, not a frozen-out player.
		var server = helper.getLevel().getServer();
		var file = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.PLAYER_DATA_DIR)
			.resolve(player.getUUID() + ".dat");
		CompoundTag saved = savedData(player, server);
		boolean written;
		try {
			java.nio.file.Files.createDirectories(file.getParent());
			NbtIo.writeCompressed(saved, file);
			written = java.nio.file.Files.isRegularFile(file);
		} catch (IOException failure) {
			helper.fail("the player file could not be written: " + failure);
			return;
		}

		helper.assertTrue(written, "no player file was written at " + file);
		helper.assertTrue(freeze.frozen(player.getUUID()), "the freeze was lifted by the save");
		CompoundTag read;
		try {
			read = NbtIo.readCompressed(file, net.minecraft.nbt.NbtAccounter.uncompressedQuota());
		} catch (IOException failure) {
			helper.fail("the player file could not be read back: " + failure);
			return;
		}
		helper.assertTrue(read.equals(saved), "the file read back is not what was saved");
		helper.assertTrue(read.getList("Inventory").isPresent() || read.contains("Inventory"),
			"the file holds no inventory: the server's own last state was lost across the freeze");
		freeze.unfreeze(player.getUUID(), PlayerFreeze.Reason.RETURNED);
		// The freeze table is the server's one table and every case shares it: switched off here so a case cannot
		// inherit another's switch, whatever order the tests run in.
		PlayerFreeze.server().setEnabled(false);
		helper.succeed();
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void anArrivedTransferInstallsAndLiftsTheFreeze(GameTestHelper helper) {
		ServerPlayer child = helper.makeMockServerPlayerInLevel();
		ServerPlayer home = helper.makeMockServerPlayerInLevel();
		child.getInventory().setItem(0, new ItemStack(Items.GOLD_INGOT, 6));
		var freeze = PlayerFreeze.server();
		freeze.setEnabled(true);

		// What the child publishes on the way back, applied to the player who stayed here. The freeze is taken for the
		// session that transfer names, which is the only chain a return can be accepted on: freezing for a session of
		// its own would make this test assert a refusal rather than an install.
		var transfer = transfer(home.getUUID(), 3L, new ServerPlayerTarget(child).state());
		freeze.freeze(home.getUUID(), transfer.sessionId(), 15L);
		// Sent through the object that records what left this server, so the return goes through the same ownership
		// check production does: a transfer this server never sent is refused, and this one has been sent.
		var transfers = new ServerPlayerStateTransfer(id -> Optional.of(home), () -> 40L);
		transfers.record(home.getUUID(), transfer);
		var outcome = new PlayerStateReturn(freeze, transfers::wasSent).returned(transfer,
			playerId -> Optional.of(new ServerPlayerTarget(home)));

		helper.assertTrue(outcome.isPresent(), "the transfer was not handled at all");
		helper.assertTrue(outcome.get().result() == PlayerStateInstall.Result.INSTALLED,
			"the returned state was refused: " + outcome.get().result());
		helper.assertTrue(outcome.get().unfrozen(), "an installed state did not lift the freeze");
		helper.assertTrue(!freeze.frozen(home.getUUID()), "the player is still frozen after their state came home");
		helper.assertTrue(home.getInventory().getItem(0).is(Items.GOLD_INGOT), "the returned state was not applied");
		helper.assertTrue(home.getInventory().getItem(0).getCount() == 6,
			"the returned stack size was not applied: " + home.getInventory().getItem(0).getCount());
		// The freeze table is the server's one table and every case shares it: switched off here so a case cannot
		// inherit another's switch, whatever order the tests run in.
		PlayerFreeze.server().setEnabled(false);
		helper.succeed();
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void aChildsPositionMovesAFrozenPlayerAndAStaleOneDoesNot(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		var freeze = PlayerFreeze.server();
		freeze.setEnabled(true);
		UUID session = new UUID(0, 75);
		freeze.freeze(player.getUUID(), session, 16L);
		var relay = new PlayerPositionRelay(freeze);
		double startX = player.getX();

		// The only thing a position is allowed to do: put the player where the child has them.
		var applied = relay.accept(position(player.getUUID(), session, 10L, startX + 3.0), position -> {
			player.setPos(position.x(), position.y(), position.z());
			player.setYRot(position.yaw());
			player.setXRot(position.pitch());
		});
		var stale = relay.accept(position(player.getUUID(), session, 9L, startX + 99.0), position ->
			player.setPos(position.x(), position.y(), position.z()));

		helper.assertTrue(applied == PlayerPositionRelay.Result.APPLIED, "the child's position was dropped: " + applied);
		helper.assertTrue(stale == PlayerPositionRelay.Result.DROPPED_STALE, "a stale position was applied: " + stale);
		helper.assertTrue(Math.abs(player.getX() - (startX + 3.0)) < 1.0e-6,
			"the player is not where the child has them: " + player.getX() + " instead of " + (startX + 3.0));
		freeze.unfreeze(player.getUUID(), PlayerFreeze.Reason.RETURNED);
		// The freeze table is the server's one table and every case shares it: switched off here so a case cannot
		// inherit another's switch, whatever order the tests run in.
		PlayerFreeze.server().setEnabled(false);
		helper.succeed();
	}

	private static PlayerPosition position(UUID playerId, UUID session, long tick, double x) {
		return new PlayerPosition(session, playerId, tick, x, 64.0, 0.0, 0.0, 0.0, 0.0, 30.0f, 0.0f, true);
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void aDriftedClientIsCorrectedAndASmallOneIsNot(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setPos(0.0, 64.0, 0.0);
		var corrections = new java.util.ArrayList<PlayerPosition>();
		var target = new RecordingTarget(new ServerPlayerPositionTarget(player), corrections);
		var applier = new PlayerPositionApplier(target);

		var near = applier.accept(position(player.getUUID(), new UUID(0, 77), 1L, 0.2));
		var far = applier.accept(position(player.getUUID(), new UUID(0, 77), 2L, 5.0));

		helper.assertTrue(near == PlayerPositionApplier.Result.MOVED, "a small drift corrected the client: " + near);
		helper.assertTrue(far == PlayerPositionApplier.Result.MOVED_AND_CORRECTED,
			"a client five blocks out was not corrected: " + far);
		helper.assertTrue(corrections.size() == 1, "the client was corrected " + corrections.size() + " times");
		// The freeze table is the server's one table and every case shares it: switched off here so a case cannot
		// inherit another's switch, whatever order the tests run in.
		PlayerFreeze.server().setEnabled(false);
		helper.succeed();
	}

	/** A real player's target with the correction recorded, because a mock player has no connection to send it to. */
	private record RecordingTarget(ServerPlayerPositionTarget real, java.util.List<PlayerPosition> corrections)
		implements PlayerPositionApplier.Target {
		@Override
		public double x() {
			return real.x();
		}

		@Override
		public double y() {
			return real.y();
		}

		@Override
		public double z() {
			return real.z();
		}

		@Override
		public void moveTo(double x, double y, double z, float yaw, float pitch) {
			real.moveTo(x, y, z, yaw, pitch);
		}

		@Override
		public void correct(PlayerPosition position) {
			corrections.add(position);
		}
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void aCrossingIntoAChildsUnitFreezesTheRealPlayer(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		var freeze = PlayerFreeze.server();
		freeze.setEnabled(true);
		UUID session = new UUID(0, 79);
		var into = crossing(21L, player.getUUID(),
			new gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer(session));
		var back = crossing(22L, player.getUUID(),
			gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer.INSTANCE);
		var decided = new java.util.concurrent.atomic.AtomicReference<>(into);
		var freezes = new PlayerBorderFreezes(freeze, playerId -> decided.get());

		var entered = freezes.accept(moved(player.getUUID()));
		boolean frozenOnEntry = freeze.frozen(player.getUUID());
		decided.set(back);
		var returned = freezes.accept(moved(player.getUUID()));

		helper.assertTrue(entered == PlayerBorderFreezes.Outcome.FROZE, "the crossing did not freeze: " + entered);
		helper.assertTrue(frozenOnEntry, "the real server still publishes a player a child now simulates");
		helper.assertTrue(returned == PlayerBorderFreezes.Outcome.LIFTED, "coming home did not lift: " + returned);
		helper.assertTrue(!freeze.frozen(player.getUUID()), "the player is still frozen after coming home");
		// The freeze table is the server's one table and every case shares it: switched off here so a case cannot
		// inherit another's switch, whatever order the tests run in.
		PlayerFreeze.server().setEnabled(false);
		helper.succeed();
	}

	private static PlayerBorderMoves.Crossing moved(UUID playerId) {
		var unit = new gladiatorsarius.coworld.common.types.TransferUnit(
			net.minecraft.resources.Identifier.withDefaultNamespace("overworld"),
			java.util.Set.of(new net.minecraft.world.level.ChunkPos(1, 1)));
		return new PlayerBorderMoves.Crossing(21L, playerId,
			java.util.List.of(new PlayerBorderMoves.Move(unit, PlayerBorderMoves.Direction.ENTERING)));
	}

	private static PlayerBorderCoordinator.Crossing crossing(long id, UUID playerId,
			gladiatorsarius.coworld.server.ownership.OwnershipLedger.Owner destination) {
		var overworld = net.minecraft.resources.Identifier.withDefaultNamespace("overworld");
		return new PlayerBorderCoordinator.Crossing(id, playerId, overworld,
			new net.minecraft.world.level.ChunkPos(0, 0), overworld, new net.minecraft.world.level.ChunkPos(1, 1),
			gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer.INSTANCE, destination, 1L, 10L);
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void theStateSentToAChildReadsBackAsThePlayer(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ServerPlayer other = helper.makeMockServerPlayerInLevel();
		player.getInventory().setItem(0, new ItemStack(Items.LAPIS_LAZULI, 7));
		UUID session = new UUID(0, 80);
		var transfer = new ServerPlayerStateTransfer(id -> java.util.Optional.of(player), () -> 40L)
			.stateFor(player.getUUID(), session, 3L)
			.orElseThrow();

		var result = new PlayerStateInstall().install(transfer, new ServerPlayerTarget(other));

		helper.assertTrue(result == PlayerStateInstall.Result.INSTALLED,
			"the state sent to a child does not install: " + result);
		helper.assertTrue(other.getInventory().getItem(0).is(Items.LAPIS_LAZULI),
			"what the child would receive is not the player's state");
		helper.assertTrue(other.getInventory().getItem(0).getCount() == 7,
			"the stack size did not survive the transfer");
		helper.assertTrue(transfer.sessionId().equals(session), "the transfer names another session");
		helper.assertTrue(transfer.destinationGeneration() == 3L, "the transfer names another generation");
		// The freeze table is the server's one table and every case shares it: switched off here so a case cannot
		// inherit another's switch, whatever order the tests run in.
		PlayerFreeze.server().setEnabled(false);
		helper.succeed();
	}

	/** The player's own save, exactly as the player list takes it before writing the file. */
	private static CompoundTag savedData(ServerPlayer player, net.minecraft.server.MinecraftServer server) {
		var output = net.minecraft.world.level.storage.TagValueOutput.createWithContext(
			net.minecraft.util.ProblemReporter.DISCARDING, server.registryAccess());
		player.saveWithoutId(output);
		return output.buildResult();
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
