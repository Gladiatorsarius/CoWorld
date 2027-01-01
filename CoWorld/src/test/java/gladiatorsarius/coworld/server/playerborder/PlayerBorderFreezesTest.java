package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import gladiatorsarius.coworld.logcapture.CapturedLog;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerBorderFreezesTest {
	private static final UUID PLAYER = new UUID(0, 901);
	private static final UUID SESSION = new UUID(0, 902);
	private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");

	private final PlayerFreeze freeze = new PlayerFreeze();

	{
		freeze.setEnabled(true);
	}

	@Test
	void enteringAChildsUnitFreezesThePlayerForThatChild() {
		var freezes = new PlayerBorderFreezes(freeze, playerId -> crossing(7L, OwnershipLedger.RealServer.INSTANCE,
			new OwnershipLedger.SubServer(SESSION)));

		assertEquals(PlayerBorderFreezes.Outcome.FROZE, freezes.accept(moved()));

		assertTrue(freeze.frozen(PLAYER), "the player was not frozen entering a child's unit");
		assertEquals(SESSION, freeze.sessionOf(PLAYER).orElseThrow(),
			"the freeze names another session than the child that owns the unit");
	}

	@Test
	void comingBackOntoThisServerLiftsTheFreeze() {
		freeze.freeze(PLAYER, SESSION, 1L);
		var freezes = new PlayerBorderFreezes(freeze, playerId -> crossing(8L,
			new OwnershipLedger.SubServer(SESSION), OwnershipLedger.RealServer.INSTANCE));

		assertEquals(PlayerBorderFreezes.Outcome.LIFTED, freezes.accept(moved()));

		assertFalse(freeze.frozen(PLAYER), "the player is still frozen after coming home");
	}

	@Test
	void aCrossingWithNoDecisionChangesNothing() {
		freeze.freeze(PLAYER, SESSION, 1L);
		var freezes = new PlayerBorderFreezes(freeze, playerId -> null);

		assertEquals(PlayerBorderFreezes.Outcome.UNCHANGED, freezes.accept(moved()));
		assertTrue(freeze.frozen(PLAYER));
	}

	@Test
	void aCrossingFreezesNobodyWhileFreezingIsOff() {
		freeze.setEnabled(false);
		var freezes = new PlayerBorderFreezes(freeze, playerId -> crossing(9L, OwnershipLedger.RealServer.INSTANCE,
			new OwnershipLedger.SubServer(SESSION)));

		assertEquals(PlayerBorderFreezes.Outcome.DISABLED, freezes.accept(moved()));
		assertFalse(freeze.frozen(PLAYER), "a crossing froze a player with freezing switched off");
	}

	@Test
	void aSecondCrossingIntoTheSameUnitDoesNotRefreeze() {
		var freezes = new PlayerBorderFreezes(freeze, playerId -> crossing(7L, OwnershipLedger.RealServer.INSTANCE,
			new OwnershipLedger.SubServer(SESSION)));
		freezes.accept(moved());

		assertEquals(PlayerBorderFreezes.Outcome.UNCHANGED, freezes.accept(moved()));
		assertEquals(1, freeze.frozenPlayers());
	}

	@Test
	void aSecondCrossingForTheSameChildSaysNothing() {
		freeze.freeze(PLAYER, SESSION, 1L);
		var freezes = new PlayerBorderFreezes(freeze, playerId -> crossing(16L, OwnershipLedger.RealServer.INSTANCE,
			new OwnershipLedger.SubServer(SESSION)));
		CoWorldLog.configure("debug");
		try (var capture = CapturedLog.attach("CoWorldServer")) {
			assertEquals(PlayerBorderFreezes.Outcome.UNCHANGED, freezes.accept(moved()));
			assertEquals(0, capture.lines().size(),
				"a second decision about the same child said something: " + capture.lines());
		} finally {
			CoWorldLog.configure("normal");
		}
	}

	@Test
	void aCrossingForAnotherChildSaysWhyItIsRefused() {
		freeze.freeze(PLAYER, SESSION, 1L);
		var other = new UUID(0, 905);
		var freezes = new PlayerBorderFreezes(freeze, playerId -> crossing(17L, OwnershipLedger.RealServer.INSTANCE,
			new OwnershipLedger.SubServer(other)));
		CoWorldLog.configure("debug");
		try (var capture = CapturedLog.attach("CoWorldServer")) {
			assertEquals(PlayerBorderFreezes.Outcome.UNCHANGED, freezes.accept(moved()));
			assertEquals(1, capture.lines().size(), "one line about the refusal: " + capture.lines());
			assertTrue(capture.lines().getFirst().message().contains("player frozen for another child"));
		} finally {
			CoWorldLog.configure("normal");
		}
	}

	@Test
	void aChildThatAlreadyHoldsAPlayerSaysSo() {
		var other = new UUID(0, 903);
		freeze.freeze(other, SESSION, 5L);
		var freezes = new PlayerBorderFreezes(freeze, playerId -> crossing(15L, OwnershipLedger.RealServer.INSTANCE,
			new OwnershipLedger.SubServer(SESSION)));
		CoWorldLog.configure("debug");
		try (var capture = CapturedLog.attach("CoWorldServer")) {
			assertEquals(PlayerBorderFreezes.Outcome.UNCHANGED, freezes.accept(moved()));
			assertEquals(1, capture.lines().size(), "one line about the refusal: " + capture.lines());
			assertTrue(capture.lines().getFirst().message().contains("child already holds a player"));
		} finally {
			CoWorldLog.configure("normal");
		}
	}

	@Test
	void freezingSwitchedOffDuringTheCrossingLeavesThePlayerHere() {
		var freezes = new PlayerBorderFreezes(freeze, playerId -> {
			freeze.setEnabled(false);
			return crossing(18L, OwnershipLedger.RealServer.INSTANCE, new OwnershipLedger.SubServer(SESSION));
		});

		assertEquals(PlayerBorderFreezes.Outcome.UNCHANGED, freezes.accept(moved()));
		assertFalse(freeze.frozen(PLAYER), "a crossing froze a player after freezing was switched off");
	}

	@Test
	void aStateThatCannotBeSentSaysWhy() {
		var freezes = new PlayerBorderFreezes(freeze,
			playerId -> crossing(19L, OwnershipLedger.RealServer.INSTANCE,
				new OwnershipLedger.SubServer(SESSION)),
			new PlayerBorderFreezes.Transfers() {
				@Override
				public java.util.Optional<gladiatorsarius.coworld.common.protocol.PlayerStatePackets.Transfer> stateFor(
						UUID playerId, UUID sessionId, long destinationGeneration) {
					return java.util.Optional.of(new gladiatorsarius.coworld.common.protocol.PlayerStatePackets.Transfer(
						playerId, sessionId, 41L, OVERWORLD, 0.0, 0.0, 0.0, destinationGeneration, false,
						new byte[] {1}, new byte[] {2}));
				}

				@Override
				public void send(UUID playerId,
						gladiatorsarius.coworld.common.protocol.PlayerStatePackets.Transfer transfer) {
					throw new IllegalStateException("the link is gone");
				}
			});
		CoWorldLog.configure("debug");
		try (var capture = CapturedLog.attach("CoWorldServer")) {
			assertEquals(PlayerBorderFreezes.Outcome.UNCHANGED, freezes.accept(moved()));
			assertEquals(2, capture.lines().size(), "the lift and the lost state: " + capture.lines());
			assertTrue(capture.lines().get(1).message().contains("state did not reach the child"));
			assertTrue(capture.lines().get(1).message().contains("the link is gone"));
		} finally {
			CoWorldLog.configure("normal");
		}
	}

	private static PlayerBorderMoves.Crossing moved() {
		var unit = new TransferUnit(OVERWORLD, java.util.Set.of(new ChunkPos(1, 1)));
		return new PlayerBorderMoves.Crossing(7L, PLAYER,
			List.of(new PlayerBorderMoves.Move(unit, PlayerBorderMoves.Direction.ENTERING)));
	}

	private static PlayerBorderCoordinator.Crossing crossing(long id, OwnershipLedger.Owner source,
															 OwnershipLedger.Owner destination) {
		return new PlayerBorderCoordinator.Crossing(id, PLAYER, OVERWORLD, new ChunkPos(0, 0), OVERWORLD,
			new ChunkPos(1, 1), source, destination, 1L, 10L);
	}

	@Test
	void theStateGoesDownWithTheFreeze() {
		var sent = new ArrayList<Long>();
		var freezes = new PlayerBorderFreezes(freeze,
			playerId -> crossing(11L, OwnershipLedger.RealServer.INSTANCE,
				new OwnershipLedger.SubServer(SESSION)),
			transfers(sent, true));

		assertEquals(PlayerBorderFreezes.Outcome.FROZE, freezes.accept(moved()));
		assertEquals(List.of(1L), sent, "the child was frozen for without its state being sent");
	}

	@Test
	void aCrossingIntoTheChildThatAlreadyHasThePlayerChangesNothing() {
		// The blocker: the child's arrival handler stops the publisher it already had, so a second freeze for the
		// same child frames the old copy home, the install lifts the freeze, and the player is left standing in a
		// chunk the child owns with nobody simulating them.
		var sent = new ArrayList<Long>();
		var freezes = new PlayerBorderFreezes(freeze,
			playerId -> crossing(13L, OwnershipLedger.RealServer.INSTANCE,
				new OwnershipLedger.SubServer(SESSION)),
			transfers(sent, true));
		freeze.freeze(PLAYER, SESSION, 3L);

		assertEquals(PlayerBorderFreezes.Outcome.UNCHANGED, freezes.accept(moved()));
		assertTrue(sent.isEmpty(), "the state was read and sent again for a player already frozen for this child");
		assertTrue(freeze.frozen(PLAYER), "a crossing that changed nothing unfroze the player");
	}


	/** A transfer seam that records what it was asked for, and sends a state when asked to. */
	private static PlayerBorderFreezes.Transfers transfers(List<Long> sent, boolean hasState) {
		return new PlayerBorderFreezes.Transfers() {
			@Override
			public java.util.Optional<gladiatorsarius.coworld.common.protocol.PlayerStatePackets.Transfer> stateFor(
					UUID playerId, UUID sessionId, long destinationGeneration) {
				if (!hasState) return java.util.Optional.empty();
				return java.util.Optional.of(new gladiatorsarius.coworld.common.protocol.PlayerStatePackets.Transfer(
					playerId, sessionId, 40L, OVERWORLD, 0.0, 0.0, 0.0, destinationGeneration, false,
					new byte[] {1}, new byte[] {2}));
			}

			@Override
			public void send(UUID playerId,
					gladiatorsarius.coworld.common.protocol.PlayerStatePackets.Transfer transfer) {
				sent.add(transfer.destinationGeneration());
			}
		};
	}
	@Test
	void aCrossingWithNoStateToSendFreezesNobody() {
		var sent = new ArrayList<Long>();
		var freezes = new PlayerBorderFreezes(freeze,
			playerId -> crossing(13L, OwnershipLedger.RealServer.INSTANCE,
				new OwnershipLedger.SubServer(SESSION)),
			transfers(sent, false));

		assertEquals(PlayerBorderFreezes.Outcome.UNCHANGED, freezes.accept(moved()),
			"a crossing with no state to send was treated as a freeze");
		assertFalse(freeze.frozen(PLAYER),
			"the player was frozen with no state anywhere, which nothing but a deadline could end");
		assertTrue(sent.isEmpty(), "a state went down for a crossing that froze nobody");
	}

	@Test
	void aStateThatCannotBeSentLiftsTheFreezeAgain() {
		var freezes = new PlayerBorderFreezes(freeze,
			playerId -> crossing(14L, OwnershipLedger.RealServer.INSTANCE,
				new OwnershipLedger.SubServer(SESSION)),
			new PlayerBorderFreezes.Transfers() {
				@Override
				public java.util.Optional<gladiatorsarius.coworld.common.protocol.PlayerStatePackets.Transfer> stateFor(
						UUID playerId, UUID sessionId, long destinationGeneration) {
					return java.util.Optional.of(new gladiatorsarius.coworld.common.protocol.PlayerStatePackets.Transfer(
						playerId, sessionId, 40L, OVERWORLD, 0.0, 0.0, 0.0, destinationGeneration, false,
						new byte[] {1}, new byte[] {2}));
				}

				@Override
				public void send(UUID playerId,
						gladiatorsarius.coworld.common.protocol.PlayerStatePackets.Transfer transfer) {
					throw new IllegalStateException("the link is gone");
				}
			});

		// Logged and continued, not thrown: this runs inside the server tick, where a throw stops the server and
		// skips every crossing after this one.
		assertEquals(PlayerBorderFreezes.Outcome.UNCHANGED, freezes.accept(moved()),
			"a failed send was reported as a freeze");
		assertFalse(freeze.frozen(PLAYER), "a player stayed frozen after the state never reached the child");
	}

	@Test
	void aChildThatAlreadyHoldsAPlayerIsNotGivenASecond() {
		UUID other = new UUID(0, 903);
		freeze.freeze(other, SESSION, 5L);
		var freezes = new PlayerBorderFreezes(freeze,
			playerId -> crossing(15L, OwnershipLedger.RealServer.INSTANCE,
				new OwnershipLedger.SubServer(SESSION)));

		assertEquals(PlayerBorderFreezes.Outcome.UNCHANGED, freezes.accept(moved()),
			"a second player was frozen for a child that simulates one");
		assertFalse(freeze.frozen(PLAYER), "the second player was taken out of publication as well");
		assertTrue(freeze.frozen(other), "the player the child already had stopped being frozen");
	}

	@Test
	void aCrossingForAChildThatAlreadyHasAPlayerReadsNoState() {
		UUID other = new UUID(0, 904);
		freeze.freeze(other, SESSION, 6L);
		var asked = new ArrayList<Long>();
		var freezes = new PlayerBorderFreezes(freeze,
			playerId -> crossing(16L, OwnershipLedger.RealServer.INSTANCE,
				new OwnershipLedger.SubServer(SESSION)),
			new PlayerBorderFreezes.Transfers() {
				@Override
				public java.util.Optional<gladiatorsarius.coworld.common.protocol.PlayerStatePackets.Transfer> stateFor(
						UUID playerId, UUID sessionId, long destinationGeneration) {
					asked.add(destinationGeneration);
					return java.util.Optional.empty();
				}

				@Override
				public void send(UUID playerId,
						gladiatorsarius.coworld.common.protocol.PlayerStatePackets.Transfer transfer) {
					throw new IllegalStateException("nothing should be sent for a refused crossing");
				}
			});

		assertEquals(PlayerBorderFreezes.Outcome.UNCHANGED, freezes.accept(moved()));
		assertTrue(asked.isEmpty(), "a refused crossing still read the player's state");
	}

	@Test
	void comingHomeAsksTheChildToHandBackAndKeepsTheFreezeUntilTheStateArrives() {
		var released = new ArrayList<String>();
		freeze.freeze(PLAYER, SESSION, 7L);
		var freezes = new PlayerBorderFreezes(freeze,
			playerId -> crossing(17L, new OwnershipLedger.SubServer(SESSION), OwnershipLedger.RealServer.INSTANCE),
			new PlayerBorderFreezes.Transfers() {
				@Override
				public java.util.Optional<gladiatorsarius.coworld.common.protocol.PlayerStatePackets.Transfer> stateFor(
						UUID playerId, UUID sessionId, long destinationGeneration) {
					return java.util.Optional.empty();
				}

				@Override
				public void send(UUID playerId,
						gladiatorsarius.coworld.common.protocol.PlayerStatePackets.Transfer transfer) {
					throw new IllegalStateException("nothing is sent down on the way home");
				}

				@Override
				public void release(UUID playerId, UUID sessionId) {
					released.add(playerId + "/" + sessionId);
				}
			});

		assertEquals(PlayerBorderFreezes.Outcome.RELEASING, freezes.accept(moved()));
		assertEquals(List.of(PLAYER + "/" + SESSION), released, "the child was not asked to hand the player back");
		assertTrue(freeze.frozen(PLAYER),
			"the freeze was lifted before the state came home, so the returning state would be refused");
	}

	@Test
	void aPlayerFrozenForOneChildIsNotReadForAnother() {
		UUID other = new UUID(0, 905);
		freeze.freeze(PLAYER, other, 8L);
		var asked = new ArrayList<Long>();
		var freezes = new PlayerBorderFreezes(freeze,
			playerId -> crossing(18L, OwnershipLedger.RealServer.INSTANCE,
				new OwnershipLedger.SubServer(SESSION)),
			new PlayerBorderFreezes.Transfers() {
				@Override
				public java.util.Optional<gladiatorsarius.coworld.common.protocol.PlayerStatePackets.Transfer> stateFor(
						UUID playerId, UUID sessionId, long destinationGeneration) {
					asked.add(destinationGeneration);
					return java.util.Optional.empty();
				}

				@Override
				public void send(UUID playerId,
						gladiatorsarius.coworld.common.protocol.PlayerStatePackets.Transfer transfer) {
					throw new IllegalStateException("nothing is sent to a child that is refused");
				}
			});

		assertEquals(PlayerBorderFreezes.Outcome.UNCHANGED, freezes.accept(moved()));
		assertTrue(asked.isEmpty(), "the player's state was read for a child that will not get them");
		assertEquals(other, freeze.sessionOf(PLAYER).orElseThrow(),
			"the player left the child that holds their state");
	}
}
