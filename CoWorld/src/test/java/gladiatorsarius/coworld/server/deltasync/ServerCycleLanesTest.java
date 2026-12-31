package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Admission;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Boundary;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Change;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Target;
import gladiatorsarius.coworld.common.cyclesync.UnitHistory;
import gladiatorsarius.coworld.common.protocol.CyclePackets.Cycle;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.handover.HandoverCoordinator;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.FinalState;
import gladiatorsarius.coworld.server.sync.ServerChunkVersions;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServerCycleLanesTest {
	private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
	private static final ChunkPos WEST = new ChunkPos(0, 0);
	private static final ChunkPos EAST = new ChunkPos(1, 0);
	private static final TransferUnit UNIT = new TransferUnit(WORLD, Set.of(WEST, EAST));
	private static final UUID SESSION = new UUID(0L, 0xAA);
	private static final UUID OTHER_SESSION = new UUID(0L, 0xBB);
	private static final OwnershipLedger.SubServer OWNER = new OwnershipLedger.SubServer(SESSION);
	private static final OwnershipLedger.SubServer OTHER = new OwnershipLedger.SubServer(OTHER_SESSION);
	private static final long TIMEOUT = 600;

	@Test
	void aCommitOpensALaneAtTheBoundaryTheDestinationInstalled() {
		var fixture = new Fixture();

		fixture.lanes.committed(fixture.commit(OWNER));

		assertTrue(fixture.lanes.active(SESSION));
		var lane = fixture.lanes.lane(SESSION).orElseThrow();
		assertEquals(0, lane.installedSequence());
		var frontier = lane.baseline().get(UnitHistory.of(UNIT));
		assertEquals(fixture.ledger.ownership(WORLD, WEST).generation(), frontier.generation(),
			"the lane starts at the committed generation, not a guessed one");
		assertEquals(2, frontier.tick());
		assertEquals(new Boundary(2, 0), frontier.chunks().get(wire(WEST)));
		assertEquals(new Boundary(2, 0), frontier.chunks().get(wire(EAST)));
	}

	@Test
	void aCycleFromASessionWithNoCommittedUnitIsDropped() {
		var fixture = new Fixture();

		var received = fixture.lanes.receive(SESSION, fixture.heartbeat(1, 3, 2), 100);

		assertTrue(received.isEmpty(), "no commit means no frontier the cycle could continue");
		assertFalse(fixture.lanes.active(SESSION));
	}

	@Test
	void aHeartbeatContinuesTheInstalledBoundaryAndInstalls() {
		var fixture = new Fixture();
		fixture.lanes.committed(fixture.commit(OWNER));

		var received = fixture.lanes.receive(SESSION, fixture.heartbeat(1, 3, 2), 100).orElseThrow();

		assertTrue(received.admission().taken(), () -> "admission " + received.admission().admission());
		assertEquals(CycleInstaller.Outcome.INSTALLED, received.install());
		assertEquals(1, fixture.lanes.lane(SESSION).orElseThrow().installedSequence());
		assertEquals(new ServerChunkVersions.Boundary(3, 2),
			fixture.versions.boundary(new gladiatorsarius.coworld.server.rejoin.ChunkHashComparer.ChunkKey(WORLD, WEST))
				.orElseThrow(), "the installed cycle's boundary is the server's now");
	}

	@Test
	void anUnreadableRecordRefusesTheWholeCycleAndKeepsTheInstalledBoundary() {
		var fixture = new Fixture();
		fixture.lanes.committed(fixture.commit(OWNER));
		var frontier = new Frontier(fixture.generation(), 3,
			Map.of(wire(WEST), new Boundary(3, 0), wire(EAST), new Boundary(2, 0)), Set.of());
		var bad = new Cycle(1, Map.of(UnitHistory.of(UNIT), frontier),
			Map.of(wire(WEST), new Change(wire(WEST), fixture.generation(), 3, 2, new byte[] {1, 2, 3})));

		var received = fixture.lanes.receive(SESSION, bad, 100).orElseThrow();

		assertEquals(CycleInstaller.Outcome.REFUSED_PAYLOAD, received.install());
		assertEquals(0, fixture.lanes.lane(SESSION).orElseThrow().installedSequence(), "nothing was installed");
		assertTrue(fixture.versions.boundary(
			new gladiatorsarius.coworld.server.rejoin.ChunkHashComparer.ChunkKey(WORLD, WEST)).isEmpty(),
			"the refused cycle anchored nothing, so the server's boundary did not move");

		var next = fixture.lanes.receive(SESSION, fixture.heartbeat(2, 4, 2), 101).orElseThrow();

		assertFalse(next.admission().taken(),
			() -> "a refused install needs a fresh baseline before the owner's next cycle can be taken: "
				+ next.admission().admission());
		assertEquals(CycleInstaller.Outcome.NOTHING_READY, next.install());
	}

	@Test
	void aCommitMovesTheHistoryOutOfTheSourceLaneAndIntoTheDestination() {
		var fixture = new Fixture();
		fixture.lanes.committed(fixture.commit(OWNER));

		fixture.lanes.committed(fixture.commit(OWNER, OTHER));

		var source = fixture.lanes.lane(SESSION).orElseThrow();
		assertTrue(source.baseline().isEmpty(), "the unit is not the source's any more");
		var destination = fixture.lanes.lane(OTHER_SESSION).orElseThrow();
		assertTrue(destination.baseline().containsKey(UnitHistory.of(UNIT)));
		assertEquals(3, destination.baseline().get(UnitHistory.of(UNIT)).tick());
	}

	@Test
	void aCycleCarryingAReadableRecordInstallsThroughTheSlots() {
		var fixture = new Fixture(true);
		fixture.lanes.committed(fixture.commit(OWNER));
		var frontier = new Frontier(fixture.generation(), 3,
			Map.of(wire(WEST), new Boundary(3, 0), wire(EAST), new Boundary(2, 0)), Set.of());
		var payload = new gladiatorsarius.coworld.common.hash.ResidentChangeRecord.Payload(
			new net.minecraft.core.BlockPos(2, 70, 3),
			new gladiatorsarius.coworld.common.hash.PlainSlotState("minecraft:stone"),
			new gladiatorsarius.coworld.common.hash.PlainSlotState("minecraft:andesite"), "a".repeat(64));
		var cycle = new Cycle(1, Map.of(UnitHistory.of(UNIT), frontier),
			Map.of(wire(WEST), new Change(wire(WEST), fixture.generation(), 3, 2,
				gladiatorsarius.coworld.common.hash.ResidentChangeRecord.encode(payload))));

		var received = fixture.lanes.receive(SESSION, cycle, 100).orElseThrow();

		assertTrue(received.admission().taken(), () -> "admission " + received.admission().admission());
		assertEquals(CycleInstaller.Outcome.INSTALLED, received.install(), "a readable record is carried to the slots");
		assertEquals(1, fixture.lanes.lane(SESSION).orElseThrow().installedSequence());
	}

	@Test
	void aSecondUnitKeepsTheFirstOnesInstalledFrontier() {
		var fixture = new Fixture();
		fixture.lanes.committed(fixture.commit(OWNER));
		fixture.lanes.receive(SESSION, fixture.heartbeat(1, 3, 2), 100);
		var other = new TransferUnit(WORLD, Set.of(new ChunkPos(5, 5)));

		fixture.lanes.committed(fixture.commit(OWNER, other));

		var lane = fixture.lanes.lane(SESSION).orElseThrow();
		assertEquals(1, lane.installedSequence(), "the sequence the lane installed survives the rebuild");
		assertEquals(3, lane.installed().get(UnitHistory.of(UNIT)).tick(),
			"the first unit keeps the frontier it installed, not the one the lane opened at");
		assertTrue(lane.installed().containsKey(UnitHistory.of(other)), "the new unit is in the same lane");
	}

	@Test
	void aLaneAnswersForItsOwnSessionAndInstalledFrontier() {
		var fixture = new Fixture();
		fixture.lanes.committed(fixture.commit(OWNER));
		var lane = fixture.lanes.lane(SESSION).orElseThrow();
		fixture.lanes.receive(SESSION, fixture.heartbeat(1, 3, 2), 100);

		assertEquals(OWNER, lane.session());
		assertEquals(Map.of(UnitHistory.of(UNIT), new Frontier(fixture.generation(), 3,
			Map.of(wire(WEST), new Boundary(2, 0), wire(EAST), new Boundary(2, 0)), Set.of())), lane.installed());
		assertFalse(lane.retired());
	}

	@Test
	void theRelayIsToldOnlyAboutACycleThatInstalled() {
		var fixture = new Fixture(true);
		fixture.lanes.committed(fixture.commit(OWNER));
		var relayed = new java.util.ArrayList<Long>();
		fixture.lanes.relay((producer, cycle, header) -> relayed.add(cycle.sequence()));
		var frontier = new Frontier(fixture.generation(), 3,
			Map.of(wire(WEST), new Boundary(3, 0), wire(EAST), new Boundary(2, 0)), Set.of());
		var payload = new gladiatorsarius.coworld.common.hash.ResidentChangeRecord.Payload(
			new net.minecraft.core.BlockPos(2, 70, 3),
			new gladiatorsarius.coworld.common.hash.PlainSlotState("minecraft:stone"),
			new gladiatorsarius.coworld.common.hash.PlainSlotState("minecraft:andesite"), "a".repeat(64));
		var cycle = new Cycle(1, Map.of(UnitHistory.of(UNIT), frontier),
			Map.of(wire(WEST), new Change(wire(WEST), fixture.generation(), 3, 2,
				gladiatorsarius.coworld.common.hash.ResidentChangeRecord.encode(payload))));

		fixture.lanes.receive(SESSION, cycle, 100);
		fixture.lanes.receive(SESSION, fixture.heartbeat(2, 4, 2), 101);

		assertEquals(java.util.List.of(1L), relayed, "only the installed cycle was relayed, not the heartbeat after it");
	}

	@Test
	void aTimeoutOfOneTickIsAccepted() {
		var ledger = new OwnershipLedger(10);
		var handovers = new HandoverCoordinator(ledger, offer -> false, owner -> null);

		assertDoesNotThrow(() -> new ServerCycleLanes(ledger, handovers, new ServerChunkInstall(new ServerChunkInstall.Slots() {
			@Override
			public void write(ServerChunkInstall.Write write) {
			}

			@Override
			public void restore(ServerChunkInstall.Write write) {
			}
		}, new ServerChunkVersions()), 1, () -> 0L));
	}

	@Test
	void aNonPositiveTimeoutIsRefused() {
		var ledger = new OwnershipLedger(10);
		var handovers = new HandoverCoordinator(ledger, offer -> false, owner -> null);

		assertThrows(IllegalArgumentException.class, () -> new ServerCycleLanes(ledger, handovers,
			new ServerChunkInstall(new ServerChunkInstall.Slots() {
				@Override
				public void write(ServerChunkInstall.Write write) {
				}

				@Override
				public void restore(ServerChunkInstall.Write write) {
				}
			}, new ServerChunkVersions()), 0, () -> 0L));
	}

	@Test
	void anExpiredLaneReclaimsItsSessionAndIsDropped() {
		var fixture = new Fixture();
		fixture.lanes.committed(fixture.commit(OWNER));
		fixture.lanes.receive(SESSION, fixture.heartbeat(1, 3, 2), 100);

		fixture.lanes.tick(100 + TIMEOUT - 1);
		assertTrue(fixture.lanes.active(SESSION), "the timer has not run out yet");

		var lane = fixture.lanes.lane(SESSION).orElseThrow();
		fixture.lanes.tick(100 + TIMEOUT);

		assertTrue(lane.retired(), "the lane that timed out knows it is retired");
		assertFalse(fixture.lanes.active(SESSION));
		assertEquals(OwnershipLedger.RealServer.INSTANCE, fixture.ledger.ownership(WORLD, WEST).owner());
	}

	@Test
	void aTimedOutLaneAnswersItsSessionSoTheCallerCanCloseIt() {
		var fixture = new Fixture();
		fixture.lanes.committed(fixture.commit(OWNER));
		fixture.lanes.receive(SESSION, fixture.heartbeat(1, 3, 2), 100);

		assertTrue(fixture.lanes.tick(100 + TIMEOUT - 1).isEmpty(), "the timer has not run out yet");

		var timedOut = fixture.lanes.tick(100 + TIMEOUT);

		assertEquals(1, timedOut.size(), "the lane that timed out is reported, so the caller can close its session");
		assertEquals(OWNER, timedOut.getFirst().gone());
		assertEquals(2, timedOut.getFirst().reclaimed().size(), "every member the session owned came home");
		assertTrue(timedOut.getFirst().kept().isEmpty());
	}

	@Test
	void aSessionThatKeptPublishingIsNotReportedAsTimedOut() {
		var fixture = new Fixture();
		fixture.lanes.committed(fixture.commit(OWNER));
		fixture.lanes.receive(SESSION, fixture.heartbeat(1, 3, 2), 100);

		assertTrue(fixture.lanes.tick(100 + TIMEOUT - 1).isEmpty());
		fixture.lanes.receive(SESSION, fixture.heartbeat(2, 4, 2), 100 + TIMEOUT - 1);

		assertTrue(fixture.lanes.tick(100 + TIMEOUT).isEmpty(),
			"a heartbeat resets the timer, so a healthy owner is never closed");
		assertTrue(fixture.lanes.active(SESSION));
	}

	@Test
	void aDisconnectDropsTheLaneWithoutReclaimingTheChunks() {
		var fixture = new Fixture();
		fixture.lanes.committed(fixture.commit(OWNER));

		fixture.lanes.disconnect(SESSION);

		assertFalse(fixture.lanes.active(SESSION));
		assertEquals(OWNER, fixture.ledger.ownership(WORLD, WEST).owner(),
			"the chunks stay the session's until the disconnect path reclaims them");
	}

	@Test
	void aWatermarkBecomesTheFloorTheNextCycleHasToCarry() {
		var fixture = new Fixture();
		fixture.lanes.inputs(fixture.inputs);
		fixture.lanes.committed(fixture.commit(OWNER));
		fixture.acknowledge(1);

		var below = fixture.lanes.receive(SESSION, fixture.heartbeat(1, 3, 2), 100).orElseThrow();

		assertEquals(CycleInstaller.Outcome.REFUSED_INPUT_FLOOR, below.install(),
			"the owner acknowledged sequence 1, so a cycle claiming nothing was applied here is refused");
		assertEquals(0, fixture.lanes.lane(SESSION).orElseThrow().installedSequence(), "nothing was installed");
	}

	@Test
	void aCycleCarryingTheAcknowledgedFloorInstalls() {
		var fixture = new Fixture();
		fixture.lanes.inputs(fixture.inputs);
		fixture.lanes.committed(fixture.commit(OWNER));
		fixture.acknowledge(1);
		var frontier = new Frontier(fixture.generation(), 3,
			Map.of(wire(WEST), new Boundary(2, 1), wire(EAST), new Boundary(2, 0)), Set.of());

		var received = fixture.lanes.receive(SESSION,
			new Cycle(1, Map.of(UnitHistory.of(UNIT), frontier), Map.of()), 100).orElseThrow();

		assertEquals(CycleInstaller.Outcome.INSTALLED, received.install(),
			"the cycle carries the sequence its owner acknowledged for the chunk it was routed");
		assertEquals(1, fixture.lanes.lane(SESSION).orElseThrow().installedSequence());
	}

	@Test
	void aDisconnectDropsTheSessionsInputRoutingToo() {
		var fixture = new Fixture();
		fixture.lanes.inputs(fixture.inputs);
		fixture.lanes.committed(fixture.commit(OWNER));
		assertTrue(fixture.inputs.routing(SESSION).isPresent(), "an open lane is a session that may acknowledge inputs");

		fixture.lanes.disconnect(SESSION);

		assertTrue(fixture.inputs.routing(SESSION).isEmpty(), "the routes do not outlive the lane they were assigned for");
	}

	@Test
	void aPlayerActionReachesTheOwnerAndItsAnswerHoldsTheNextCycleToIt() {
		var fixture = new Fixture();
		fixture.lanes.inputs(fixture.inputs);
		fixture.lanes.committed(fixture.commit(OWNER));
		var path = new ServerInputPath(chunk -> Optional.of(new gladiatorsarius.coworld.common.inputsync.InputScope<>(
			chunk, SESSION, fixture.generation())), fixture.inputs);

		var forwarding = path.action(WORLD, new net.minecraft.core.BlockPos(2, 70, 3), new UUID(0L, 9L),
			new UUID(0L, 0xBB),
			new gladiatorsarius.coworld.common.protocol.InputPackets.BlockUpdate(2, 70, 3, "minecraft:andesite"));
		var frame = forwarding.frame().orElseThrow();
		assertEquals(ServerInputForwarding.Decision.FORWARDED, forwarding.decision());

		var written = new java.util.ArrayList<gladiatorsarius.coworld.common.protocol.InputPackets.BlockUpdate>();
		var lane = new gladiatorsarius.coworld.server.subserver.SubServerInputLane(
			new gladiatorsarius.coworld.server.rejoin.ChunkHashComparer.ChunkKey(WORLD, WEST), SESSION,
			fixture.generation(), (chunk, update) -> written.add(update));
		var child = new gladiatorsarius.coworld.server.subserver.SubServerInputChannel(
			new gladiatorsarius.coworld.server.subserver.SubServerInputChannel.Lanes() {
				@Override
				public Optional<gladiatorsarius.coworld.server.subserver.SubServerInputLane> laneFor(
						gladiatorsarius.coworld.server.rejoin.ChunkHashComparer.ChunkKey chunk,
						java.util.UUID ownerSession, long generation) {
					return Optional.of(lane);
				}

				@Override
				public boolean owns(gladiatorsarius.coworld.server.rejoin.ChunkHashComparer.ChunkKey chunk,
						java.util.UUID ownerSession, long generation) {
					return true;
				}
			});

		assertEquals(gladiatorsarius.coworld.server.subserver.SubServerInputChannel.Routed.ACCEPTED,
			child.receive(frame));
		var answers = child.tick(1);

		assertEquals(1, answers.size(), "the lane applied the action at its tick boundary and answers once");
		assertEquals(1, written.size(), "the action reached the world edit exactly once");

		assertTrue(path.acknowledge(SESSION,
			gladiatorsarius.coworld.common.protocol.InputRelay.watermark(answers.get(0))));

		var below = fixture.lanes.receive(SESSION, fixture.heartbeat(1, 3, 2), 100).orElseThrow();
		assertEquals(CycleInstaller.Outcome.REFUSED_INPUT_FLOOR, below.install(),
			"a cycle that claims nothing was applied here cannot install once the owner acknowledged an input");
	}

	@Test
	void aRefusedWriteIsReportedWithItsRefusal() {
		var fixture = new Fixture(false);
		fixture.lanes.committed(fixture.commit(OWNER));
		var frontier = new Frontier(fixture.generation(), 3,
			Map.of(wire(WEST), new Boundary(3, 0), wire(EAST), new Boundary(2, 0)), Set.of());
		var payload = new gladiatorsarius.coworld.common.hash.ResidentChangeRecord.Payload(
			new net.minecraft.core.BlockPos(2, 70, 3),
			new gladiatorsarius.coworld.common.hash.PlainSlotState("minecraft:stone"),
			new gladiatorsarius.coworld.common.hash.PlainSlotState("minecraft:andesite"), "a".repeat(64));
		var cycle = new Cycle(1, Map.of(UnitHistory.of(UNIT), frontier),
			Map.of(wire(WEST), new Change(wire(WEST), fixture.generation(), 3, 2,
				gladiatorsarius.coworld.common.hash.ResidentChangeRecord.encode(payload))));

		var received = fixture.lanes.receive(SESSION, cycle, 100).orElseThrow();

		assertEquals(CycleInstaller.Outcome.FAILED, received.install());
		assertEquals(ServerChunkInstall.Refusal.NO_LEVEL, received.refusal(),
			"the refusal the install threw is reported, not lost");
		assertEquals(0, fixture.lanes.lane(SESSION).orElseThrow().installedSequence());
	}

	private static Chunk wire(ChunkPos position) {
		return new Chunk(WORLD.toString(), position.x(), position.z());
	}



	private static final class Fixture {
		private final OwnershipLedger ledger = new OwnershipLedger(10);
		private final ServerChunkVersions versions = new ServerChunkVersions();
		private final ServerInputLanes inputs = new ServerInputLanes();
		private final ServerCycleLanes lanes;
		private long generation;

		/** Route one block update for the west chunk at the committed generation and take the owner's acknowledgement. */
		private void acknowledge(long sequence) {
			var key = new gladiatorsarius.coworld.server.rejoin.ChunkHashComparer.ChunkKey(WORLD, WEST);
			inputs.routing(SESSION).orElseThrow().forward(key, SESSION, generation, new UUID(0L, 1L),
				new gladiatorsarius.coworld.common.protocol.InputPackets.BlockUpdate(2, 70, 3, "minecraft:andesite"));
			assertTrue(inputs.acknowledge(SESSION, new gladiatorsarius.coworld.common.protocol.InputPackets.Watermark(
				new gladiatorsarius.coworld.common.protocol.InputPackets.Scope(WORLD, WEST.x(), WEST.z(), SESSION, generation),
				sequence)), "the owner's own route accepts its watermark");
		}

		/** One no-change cycle at the committed generation, which is the epoch its frontier must name. */
		private Cycle heartbeat(long sequence, long tick, long version) {
			return new Cycle(sequence, Map.of(UnitHistory.of(UNIT), new Frontier(generation, tick,
				Map.of(wire(WEST), new Boundary(version, 0), wire(EAST), new Boundary(version, 0)), Set.of())),
				Map.of());
		}

		private Fixture() {
			this(false);
		}

		/** @param writesLand whether the fake slots accept a write, so a record cycle can install */
		private Fixture(boolean writesLand) {
			var ticks = new AtomicLong();
			var handovers = new HandoverCoordinator(ledger, offer -> false, owner -> null);
			lanes = new ServerCycleLanes(ledger, handovers, new ServerChunkInstall(new ServerChunkInstall.Slots() {
				@Override
				public void write(ServerChunkInstall.Write write) {
					if (!writesLand) {
						throw new ServerChunkInstall.Refused(ServerChunkInstall.Refusal.NO_LEVEL, "no level in this test");
					}
				}

				@Override
				public void restore(ServerChunkInstall.Write write) {
				}
			}, versions), (int) TIMEOUT, ticks::get);
		}

		/** A unit the real server hands to a child: readiness at (0,1), stop at 1, installed at (2,2). */
		private OwnershipLedger.Commit commit(OwnershipLedger.SubServer destination) {
			return transfer(OwnershipLedger.RealServer.INSTANCE, destination, 0, 1, 1, 2, 2);
		}

		/** A second unit the real server hands to the same child. */
		private OwnershipLedger.Commit commit(OwnershipLedger.SubServer destination, TransferUnit unit) {
			var offer = ledger.offer(unit, OwnershipLedger.RealServer.INSTANCE, destination, 0).orElseThrow();
			var boundary = new OwnershipLedger.Boundary(Map.of(new ChunkPos(5, 5), new OwnershipLedger.Frontier(0, 1)));
			var finalBoundary = new OwnershipLedger.Boundary(Map.of(new ChunkPos(5, 5), new OwnershipLedger.Frontier(1, 2)));
			var stopped = new FinalState(Map.of(new ChunkPos(5, 5), 0L), finalBoundary, new UUID(0L, 4L));
			assertTrue(ledger.ready(offer, destination, boundary, 0));
			assertTrue(ledger.requestStop(offer, true, 0));
			assertTrue(ledger.sourceStopped(offer, OwnershipLedger.RealServer.INSTANCE, stopped, 1));
			var commit = ledger.destinationInstalled(offer, destination, stopped, 2).orElseThrow();
			generation = commit.ownership().generation();
			return commit;
		}

		/** The same unit moving on from one child to another, from the boundary the first transfer installed. */
		private OwnershipLedger.Commit commit(OwnershipLedger.SubServer source, OwnershipLedger.SubServer destination) {
			return transfer(source, destination, 2, 2, 2, 3, 3);
		}

		private OwnershipLedger.Commit transfer(OwnershipLedger.Owner source, OwnershipLedger.SubServer destination,
				long readyTick, long readyVersion, long stopTick, long finalTick, long finalVersion) {
			var offer = ledger.offer(UNIT, source, destination, 0).orElseThrow();
			var boundary = new OwnershipLedger.Boundary(Map.of(WEST, new OwnershipLedger.Frontier(readyTick, readyVersion),
				EAST, new OwnershipLedger.Frontier(readyTick, readyVersion)));
			var finalBoundary = new OwnershipLedger.Boundary(Map.of(WEST, new OwnershipLedger.Frontier(finalTick, finalVersion),
				EAST, new OwnershipLedger.Frontier(finalTick, finalVersion)));
			var stopped = new FinalState(Map.of(WEST, stopTick, EAST, stopTick), finalBoundary, new UUID(0L, 3L));
			assertTrue(ledger.ready(offer, destination, boundary, 0));
			assertTrue(ledger.requestStop(offer, true, 0));
			assertTrue(ledger.sourceStopped(offer, source, stopped, 1));
			var commit = ledger.destinationInstalled(offer, destination, stopped, 2).orElseThrow();
			generation = commit.ownership().generation();
			return commit;
		}

		private long generation() {
			return generation;
		}
	}
}
