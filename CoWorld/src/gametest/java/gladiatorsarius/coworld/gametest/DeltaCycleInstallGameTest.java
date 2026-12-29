package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.client.deltasync.DeltaProducer;
import gladiatorsarius.coworld.client.deltasync.HeartbeatEmitter;
import gladiatorsarius.coworld.client.deltasync.ResendHistory;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Boundary;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.cyclesync.CycleEnvelopeCodec;
import gladiatorsarius.coworld.common.cyclesync.UnitHistory;
import gladiatorsarius.coworld.common.hash.FixedChunkCycleFacts.ScopeState;
import gladiatorsarius.coworld.common.hash.ResidentChangeRecord;
import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.ResidentChunkDeltaInstall;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceDriver;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.common.hash.ResidentOutputCycleFacts;
import gladiatorsarius.coworld.common.protocol.CyclePackets;
import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.deltasync.CycleInstaller;
import gladiatorsarius.coworld.server.deltasync.LevelChunkSlots;
import gladiatorsarius.coworld.server.deltasync.ServerChunkInstall;
import gladiatorsarius.coworld.server.deltasync.ServerCycleLanes;
import gladiatorsarius.coworld.server.handover.HandoverCoordinator;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.sync.ServerChunkVersions;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.LegacyRandomSource;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The completed-cycle return path as a live server runs it: an owner's cycle is produced by the real producer, crosses
 * the real envelope codec, is admitted by the real lane and is written into the real server's own chunk.
 *
 * <p>A unit test cannot reach this. {@link LevelChunkSlots} writes a section of a loaded chunk and refuses while the
 * level is handling a tick, so every step runs inside the end-of-tick event; the ledger commit that opens the lane is
 * the real one, so the boundary a cycle continues is the boundary a handover installed rather than a value the test
 * invented. The change itself is the one the producer carries: one slot between stone and andesite.
 *
 * <p>The block a record names is put in place before the cycle is admitted, because the install checks that the slot
 * still holds the state the record says it held. That check is why a cycle computed on other state cannot land here,
 * and a test that skipped it would prove nothing about the write.
 */
public final class DeltaCycleInstallGameTest {
	/** The disconnect timeout the lane runs with, so an aged clock reaches the reclaim. */
	private static final long TIMEOUT_TICKS = 600;
	/** The session the ledger commits the unit to, which is the session every cycle is admitted for. */
	private static final UUID SESSION = new UUID(0L, 0xA1);
	/** The completed tick and version the commit hands the destination, which its first cycle continues. */
	private static final long BASE_TICK = 4;
	private static final long BASE_VERSION = 2;
	/** One completed cycle later: the tick always moves, and a changed chunk advances its version by exactly one. */
	private static final long NEXT_TICK = BASE_TICK + 1;
	private static final long NEXT_VERSION = BASE_VERSION + 1;
	/** A digest of the shape a record carries. The producer owns its meaning; the record format only bounds it. */
	private static final String RESULT_SHA256 = "a".repeat(64);
	/** The canonical reader's limits, the same the child's snapshot path uses. */
	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);
	/** The hold a child takes on a chunk it means to capture: loaded, and never ticking. */
	private static final TicketType HOLD = new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING);

	@GameTest
	public void aProducedCycleInstallsItsChangeOnTheRealServer(GameTestHelper helper) {
		var slot = interior(helper, 8, 8);
		var chunk = new ChunkPos(slot.getX() >> 4, slot.getZ() >> 4);
		var live = new AtomicReference<Fixture>();
		var outcome = new AtomicReference<String>();
		var step = new AtomicInteger();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (outcome.get() != null) return;
			try {
				if (step.getAndIncrement() != 0) return;
				helper.getLevel().setBlockAndUpdate(slot, Blocks.STONE.defaultBlockState());
				var fixture = new Fixture(helper.getLevel(), Set.of(chunk), slot);
				live.set(fixture);
				var cycle = fixture.changedCycle(NEXT_TICK, NEXT_VERSION, BASE_VERSION);
				var received = fixture.lanes.receive(SESSION, cycle, fixture.clock.get())
					.orElseThrow(() -> new IllegalStateException("the session has no lane"));
				outcome.set(received.admission().admission() + "/" + received.install());
			} catch (RuntimeException failed) {
				outcome.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(6, () -> {
			// A whole cycle arrives as one message, so its admission is the final marker's, which is BUFFERED:
			// the install outcome and the anchored frontier are what say the cycle advanced.
			helper.assertTrue(("BUFFERED/" + CycleInstaller.Outcome.INSTALLED).equals(outcome.get()),
				"the produced cycle was not installed: " + outcome.get());
			helper.assertTrue(helper.getLevel().getBlockState(slot).is(Blocks.ANDESITE),
				"the cycle's change did not reach the real server's chunk: " + helper.getLevel().getBlockState(slot));
			var key = new ChunkHashComparer.ChunkKey(helper.getLevel().dimension().identifier(), chunk);
			var anchored = live.get().versions.boundary(key).orElse(null);
			helper.assertTrue(anchored != null, "the installed cycle anchored no boundary");
			helper.assertTrue(anchored.completedTick() == NEXT_TICK && anchored.version() == NEXT_VERSION,
				"the anchored boundary is not the one the cycle named: " + anchored);
			helper.assertTrue(live.get().lanes.installedTick(SESSION) == NEXT_TICK,
				"the installed state is not the frontier the next cycle would continue: "
					+ live.get().lanes.installedTick(SESSION));
			helper.succeed();
		});
	}

	@GameTest
	public void aNoChangeTickSendsTheHeartbeatAlone(GameTestHelper helper) {
		var slot = interior(helper, 8, 8);
		var chunk = new ChunkPos(slot.getX() >> 4, slot.getZ() >> 4);
		var outcome = new AtomicReference<String>();
		var step = new AtomicInteger();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (outcome.get() != null) return;
			try {
				if (step.getAndIncrement() != 0) return;
				helper.getLevel().setBlockAndUpdate(slot, Blocks.STONE.defaultBlockState());
				var fixture = new Fixture(helper.getLevel(), Set.of(chunk), slot);
				// One changed tick, then one tick that changed nothing: the second is the heartbeat alone.
				var changed = fixture.emit(NEXT_TICK, NEXT_VERSION, BASE_VERSION, true);
				var heartbeat = fixture.emit(NEXT_TICK + 1, NEXT_VERSION, NEXT_VERSION, false);
				outcome.set(changed.bundled() + "/" + heartbeat.bundled() + "/" + changed.sequence() + "/"
					+ heartbeat.sequence() + "/" + fixture.receive(changed.encoded()) + "/"
					+ fixture.receive(heartbeat.encoded()));
			} catch (RuntimeException failed) {
				outcome.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(6, () -> {
			var answer = outcome.get();
			helper.assertTrue(answer != null && answer.startsWith("true/false/1/2/BUFFERED/INSTALLED/BUFFERED/INSTALLED"),
				"a changed tick must carry its record and a no-change tick must send the heartbeat alone, with the"
					+ " sequence advancing by one: " + answer);
			helper.assertTrue(helper.getLevel().getBlockState(slot).is(Blocks.ANDESITE),
				"the changed cycle's record did not reach the real server's chunk");
			helper.succeed();
		});
	}

	@GameTest
	public void aReplayedHeartbeatIsStaleAndNeverResetsTheReclaimTimer(GameTestHelper helper) {
		var slot = interior(helper, 8, 8);
		var chunk = new ChunkPos(slot.getX() >> 4, slot.getZ() >> 4);
		var outcome = new AtomicReference<String>();
		var step = new AtomicInteger();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (outcome.get() != null) return;
			try {
				if (step.getAndIncrement() != 0) return;
				helper.getLevel().setBlockAndUpdate(slot, Blocks.STONE.defaultBlockState());
				var fixture = new Fixture(helper.getLevel(), Set.of(chunk), slot);
				var heartbeat = fixture.emit(NEXT_TICK, BASE_VERSION, BASE_VERSION, false);
				var first = fixture.receive(heartbeat.encoded());
				var replayAt = fixture.clock.get() + TIMEOUT_TICKS - 1;
				var replay = fixture.lanes.receive(SESSION, fixture.cycle(heartbeat.encoded()), replayAt)
					.orElseThrow(() -> new IllegalStateException("the session has no lane"));
				// The timer started at the commit and only an accepted cycle moves it, so the replay leaves the
				// session one tick short of its reclaim.
				fixture.lanes.tick(replayAt);
				var alive = fixture.lanes.active(SESSION);
				fixture.lanes.tick(replayAt + 1);
				outcome.set(first + "/" + replay.admission().admission() + "/" + replay.admission().taken() + "/"
					+ alive + "/" + fixture.lanes.active(SESSION) + "/"
					+ fixture.ledger.ownership(fixture.dimension, chunk).owner());
			} catch (RuntimeException failed) {
				outcome.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(6, () -> {
			helper.assertTrue(("BUFFERED/INSTALLED/STALE/false/true/false/" + OwnershipLedger.RealServer.INSTANCE)
					.equals(outcome.get()),
				"a replay must be stale, must not renew the timer, and the expired session must hand its chunk back: "
					+ outcome.get());
			helper.succeed();
		});
	}

	@GameTest
	public void aCycleThatNamesAnotherGenerationIsRefused(GameTestHelper helper) {
		var slot = interior(helper, 8, 8);
		var chunk = new ChunkPos(slot.getX() >> 4, slot.getZ() >> 4);
		var outcome = new AtomicReference<String>();
		var step = new AtomicInteger();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (outcome.get() != null) return;
			try {
				if (step.getAndIncrement() != 0) return;
				helper.getLevel().setBlockAndUpdate(slot, Blocks.STONE.defaultBlockState());
				var fixture = new Fixture(helper.getLevel(), Set.of(chunk), slot);
				var stale = fixture.changedCycle(NEXT_TICK, NEXT_VERSION, BASE_VERSION, fixture.generation + 1);
				var received = fixture.lanes.receive(SESSION, stale, fixture.clock.get())
					.orElseThrow(() -> new IllegalStateException("the session has no lane"));
				outcome.set(received.admission().admission() + "/" + received.admission().taken() + "/"
					+ helper.getLevel().getBlockState(slot).is(Blocks.STONE));
			} catch (RuntimeException failed) {
				outcome.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(6, () -> {
			helper.assertTrue("INVALID/false/true".equals(outcome.get()),
				"a cycle naming another generation must be refused and write nothing: " + outcome.get());
			helper.succeed();
		});
	}

	@GameTest
	public void aCycleWithOneRefusedRecordWritesNoneOfItsBlocks(GameTestHelper helper) {
		var slot = interior(helper, 8, 8);
		var neighbour = interior(helper, 8, 24);
		var chunk = new ChunkPos(slot.getX() >> 4, slot.getZ() >> 4);
		var other = new ChunkPos(neighbour.getX() >> 4, neighbour.getZ() >> 4);
		var outcome = new AtomicReference<String>();
		var step = new AtomicInteger();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (outcome.get() != null) return;
			try {
				if (step.getAndIncrement() != 0) return;
				helper.getLevel().setBlockAndUpdate(slot, Blocks.STONE.defaultBlockState());
				// The second chunk holds a state its record does not name, so that record refuses and the whole cycle
				// has to come back out of the first chunk.
				helper.getLevel().setBlockAndUpdate(neighbour, Blocks.DIRT.defaultBlockState());
				var fixture = new Fixture(helper.getLevel(), Set.of(chunk, other), slot);
				var cycle = fixture.twoRecordCycle(other, neighbour);
				var received = fixture.lanes.receive(SESSION, cycle, fixture.clock.get())
					.orElseThrow(() -> new IllegalStateException("the session has no lane"));
				outcome.set(received.admission().admission() + "/" + received.install() + "/" + received.refusal()
					+ "/" + helper.getLevel().getBlockState(slot).is(Blocks.STONE) + "/"
					+ helper.getLevel().getBlockState(neighbour).is(Blocks.DIRT) + "/"
					+ fixture.lanes.installedTick(SESSION));
			} catch (RuntimeException failed) {
				outcome.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(6, () -> {
			helper.assertTrue(("BUFFERED/" + CycleInstaller.Outcome.FAILED + "/"
					+ ServerChunkInstall.Refusal.STATE_MISMATCH + "/true/true/" + BASE_TICK).equals(outcome.get()),
				"a refused record must leave every block of the cycle where it was: " + outcome.get());
			helper.succeed();
		});
	}

	@GameTest
	public void aCycleIsOnlyAdmissibleForTheSessionThatOwnsTheUnit(GameTestHelper helper) {
		var slot = interior(helper, 8, 8);
		var chunk = new ChunkPos(slot.getX() >> 4, slot.getZ() >> 4);
		var outcome = new AtomicReference<String>();
		var step = new AtomicInteger();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (outcome.get() != null) return;
			try {
				if (step.getAndIncrement() != 0) return;
				helper.getLevel().setBlockAndUpdate(slot, Blocks.STONE.defaultBlockState());
				var fixture = new Fixture(helper.getLevel(), Set.of(chunk), slot);
				var heartbeat = fixture.emit(NEXT_TICK, BASE_VERSION, BASE_VERSION, false);
				// The lane belongs to the session the commit named, so another session has no frontier to continue.
				var other = fixture.lanes.receive(new UUID(0L, 0xC1), fixture.cycle(heartbeat.encoded()),
					fixture.clock.get());
				outcome.set(other.isPresent() + "/" + fixture.receive(heartbeat.encoded()) + "/"
					+ fixture.lanes.sessions().contains(new UUID(0L, 0xC1)));
			} catch (RuntimeException failed) {
				outcome.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(6, () -> {
			helper.assertTrue("false/BUFFERED/INSTALLED/false".equals(outcome.get()),
				"only the session the commit named may report a cycle: " + outcome.get());
			helper.succeed();
		});
	}

	/**
	 * The change a record carries is one the real resident source captured at a completed tail, not a boundary the test
	 * made up: the producing driver reads the chunk before and after the edit, and its own projection decides the base
	 * version, the tick and the resulting version.
	 */
	@GameTest(maxTicks = 200)
	public void aCapturedChangeBecomesTheRecordTheServerInstalls(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(0, 1, 0));
		// Away from the structure and held without ticking, so nothing but the edit can change the chunk between tails.
		var held = new ChunkPos((origin.getX() >> 4) + 32, (origin.getZ() >> 4) + 32);
		var slot = new AtomicReference<BlockPos>();
		var built = new AtomicReference<Fixture>();
		var scope = new AtomicReference<ChunkCatchUp.Scope>();
		var driver = new AtomicReference<ResidentChunkSourceDriver>();
		var attempt = new AtomicReference<ResidentChunkSourceDriver.Attempt>();
		var outputs = new java.util.ArrayList<ResidentChunkSourceDriver.Output>();
		var outcome = new AtomicReference<String>();
		var step = new AtomicInteger();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (outcome.get() != null) return;
			try {
				var level = helper.getLevel();
				switch (step.get()) {
					case 0 -> {
						level.getChunkSource().addTicketWithRadius(HOLD, held, 0);
						step.set(1);
					}
					case 1 -> {
						var loaded = level.getChunkSource().getChunk(held.x(), held.z(), ChunkStatus.FULL, false);
						if (!(loaded instanceof LevelChunk chunk)) return;
						var position = new BlockPos(held.getMinBlockX() + 8, origin.getY() + 40,
							held.getMinBlockZ() + 8);
						level.setBlockAndUpdate(position, Blocks.STONE.defaultBlockState());
						slot.set(position);
						// The commit hands the destination the boundary the capture continues from, one tick ahead of
						// the tail the baseline is taken at.
						long tick = level.getGameTime() + 1;
						var fixture = new Fixture(level, Set.of(held), position, tick, 0L);
						built.set(fixture);
						var captureScope = new ChunkCatchUp.Scope(new UUID(0L, 0x55), level.dimension().identifier(),
							held, fixture.generation);
						scope.set(captureScope);
						var partitions = new RngCapture.Partitions();
						partitions.install(held, new RngCapture.PartitionState(
							RngCapture.capture(new LegacyRandomSource(42)).orElseThrow(), 0));
						var source = new ResidentChunkSourceDriver(level, LIMITS);
						driver.set(source);
						attempt.set(source.begin(chunk, captureScope, position, new ChunkCatchUp.Boundary(tick, 0),
							partitions, () -> true, (token, output) -> {
								outputs.add(output);
								return true;
							}));
						if (!source.onTail(attempt.get(), tick, List.of())) {
							outcome.set("the baseline tail was refused");
							return;
						}
						step.set(2);
					}
					case 2 -> {
						level.setBlockAndUpdate(slot.get(), Blocks.ANDESITE.defaultBlockState());
						long logical = level.getGameTime() + 1;
						if (!driver.get().onTail(attempt.get(), logical, List.of())) {
							outcome.set("the changed tail was refused");
							return;
						}
						step.set(3);
					}
					case 3 -> {
						var output = outputs.size() > 1 ? outputs.get(1) : null;
						if (!(output instanceof ResidentChunkSourceDriver.Changed changed)) {
							outcome.set("the second tail did not produce a change: " + output);
							return;
						}
						// The real server's copy is the state before the change, which is what the record names.
						level.setBlockAndUpdate(slot.get(), Blocks.STONE.defaultBlockState());
						var fixture = built.get();
						var chunk = wire(held, fixture.dimension);
						var facts = ResidentOutputCycleFacts.projectAccepted(output, scope.get(), fixture.history,
							chunk, fixture.previous, OptionalLong.of(0));
						if (facts.isEmpty()) {
							outcome.set("the projection refused the captured change");
							return;
						}
						var record = ResidentChangeRecord.record(changed.change());
						var produced = fixture.producer.produce(ScopeState.FIXED_ACTIVE, fixture.previous,
							List.of(facts.get()), List.of(record), 0, fixture.clock.get());
						if (produced.isEmpty()) {
							outcome.set("the producer refused the captured change");
							return;
						}
						var received = fixture.lanes.receive(SESSION, fixture.cycle(produced.get().encoded()),
							fixture.clock.get())
							.orElseThrow(() -> new IllegalStateException("the session has no lane"));
						var metadata = changed.change().metadata();
						outcome.set(metadata.baseVersion() + "/" + metadata.result().completedTick() + "/"
							+ metadata.result().version() + "/" + metadata.scope().generation() + "/"
							+ received.admission().admission() + "/" + received.install());
						step.set(4);
					}
					default -> { }
				}
			} catch (RuntimeException failed) {
				outcome.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(180, () -> {
			var answer = outcome.get();
			helper.assertTrue(answer != null, "the captured change never reached the install");
			var fixture = built.get();
			helper.assertTrue(fixture != null, "the fixture was never built: " + answer);
			// The capture starts at version zero on the commit's boundary, so its one change is tick + 1 and version 1.
			helper.assertTrue(("0/" + (fixture.baseTick + 1) + "/1/" + fixture.generation + "/BUFFERED/INSTALLED")
					.equals(answer),
				"the captured change is not the one the server installed: " + answer);
			helper.assertTrue(helper.getLevel().getBlockState(slot.get()).is(Blocks.ANDESITE),
				"the installed record did not reach the real server's chunk: "
					+ helper.getLevel().getBlockState(slot.get()));
			helper.succeed();
		});
	}

	/** An interior slot of a chunk near the structure, so a section write cannot fall on a chunk edge. */
	private static BlockPos interior(GameTestHelper helper, int x, int z) {
		var origin = helper.absolutePos(new BlockPos(0, 1, 0));
		var position = new BlockPos(origin.getX() + x, origin.getY() + 1, origin.getZ() + z);
		var chunk = new ChunkPos(position.getX() >> 4, position.getZ() >> 4);
		helper.getLevel().getChunk(chunk.x(), chunk.z());
		return position;
	}

	private static Chunk wire(ChunkPos position, Identifier dimension) {
		return new Chunk(dimension.toString(), position.x(), position.z());
	}

	/** One live server with a unit committed to a child: the real ledger, the real lane registry, the real slots. */
	private static final class Fixture {
		private final ServerLevel level;
		private final BlockPos slot;
		private final OwnershipLedger ledger = new OwnershipLedger(TIMEOUT_TICKS);
		private final ServerChunkVersions versions = new ServerChunkVersions();
		private final AtomicLong clock = new AtomicLong(100);
		private final ServerCycleLanes lanes;
		private final TransferUnit unit;
		private final History history;
		private final Identifier dimension;
		private final DeltaProducer producer;
		private final HeartbeatEmitter heartbeats;
		private final long generation;
		private final long baseTick;
		private final long baseVersion;
		/** The frontier the next emitted cycle continues: the commit's, then whatever the last cycle produced. */
		private Map<History, Frontier> previous;

		private Fixture(ServerLevel level, Set<ChunkPos> chunks, BlockPos slot) {
			this(level, chunks, slot, BASE_TICK, BASE_VERSION);
		}

		private Fixture(ServerLevel level, Set<ChunkPos> chunks, BlockPos slot, long baseTick, long baseVersion) {
			this.baseTick = baseTick;
			this.baseVersion = baseVersion;
			this.level = level;
			this.dimension = level.dimension().identifier();
			this.unit = new TransferUnit(dimension, chunks);
			this.slot = slot;
			var handovers = new HandoverCoordinator(ledger, offer -> false, owner -> null);
			this.lanes = new ServerCycleLanes(ledger, handovers,
				new ServerChunkInstall(new LevelChunkSlots(
					d -> level.getServer().getLevel(LevelChunkSlots.key(d))), versions),
				(int) TIMEOUT_TICKS, clock::get);
			var session = new OwnershipLedger.SubServer(SESSION);
			var offer = ledger.offer(unit, OwnershipLedger.RealServer.INSTANCE, session, 0)
				.orElseThrow(() -> new IllegalStateException("the ledger reserved no offer"));
			var boundaries = new HashMap<ChunkPos, OwnershipLedger.Frontier>();
			var readyBoundaries = new HashMap<ChunkPos, OwnershipLedger.Frontier>();
			var stoppedTicks = new HashMap<ChunkPos, Long>();
			for (var member : chunks) {
				// The commit hands the destination the frontier one tick past the tick the source last completed, and
				// the readiness the source advertised before the stop sits at or behind that completed tick.
				readyBoundaries.put(member, new OwnershipLedger.Frontier(baseTick - 1, baseVersion));
				boundaries.put(member, new OwnershipLedger.Frontier(baseTick, baseVersion));
				stoppedTicks.put(member, baseTick - 1);
			}
			var boundary = new OwnershipLedger.Boundary(boundaries);
			var ready = new OwnershipLedger.Boundary(readyBoundaries);
			var stopped = new OwnershipLedger.FinalState(stoppedTicks, boundary, new UUID(0L, 0x77));
			if (!ledger.ready(offer, session, ready, 0)) throw new IllegalStateException("not ready");
			if (!ledger.requestStop(offer, true, 0)) throw new IllegalStateException("no stop");
			if (!ledger.sourceStopped(offer, OwnershipLedger.RealServer.INSTANCE, stopped, 1)) {
				throw new IllegalStateException("the source did not stop");
			}
			var commit = ledger.destinationInstalled(offer, session, stopped, 2)
				.orElseThrow(() -> new IllegalStateException("the destination was not installed"));
			this.generation = commit.ownership().generation();
			this.history = UnitHistory.of(unit);
			this.previous = Map.of(history, frontierOf(commit, generation));
			lanes.committed(commit);
			this.producer = new DeltaProducer(new CycleEnvelopeCodec(), new ResendHistory(200, 8L * 1024 * 1024));
			this.heartbeats = new HeartbeatEmitter(producer);
		}

		/** One completed tick with the one chunk this fixture's first cycle changes. */
		private CyclePackets.Cycle changedCycle(long tick, long version, long baseVersion) {
			return changedCycle(tick, version, baseVersion, generation);
		}

		/** The same cycle, with the frontier and the record naming a generation the ledger did not commit. */
		private CyclePackets.Cycle changedCycle(long tick, long version, long baseVersion, long namedGeneration) {
			var from = previous;
			if (namedGeneration != generation) {
				var before = previous.get(history);
				from = Map.of(history, new Frontier(namedGeneration, before.tick(), before.chunks(), Set.of()));
			}
			var emitted = emit(tick, version, baseVersion, true, from);
			return cycle(emitted.encoded());
		}

		private HeartbeatEmitter.Emitted emit(long tick, long version, long baseVersion, boolean changed) {
			return emit(tick, version, baseVersion, changed, previous);
		}

		/**
		 * Emit the one heartbeat for the tick after {@code from}. A changed tick carries the record the real record
		 * factory builds from a resident change; a no-change tick carries the frontier alone.
		 */
		private HeartbeatEmitter.Emitted emit(long tick, long version, long baseVersion, boolean changed,
				Map<History, Frontier> from) {
			var chunk = wire(new ChunkPos(slot.getX() >> 4, slot.getZ() >> 4), dimension);
			long named = from.get(history).generation();
			var row = new ResidentOutputCycleFacts.Facts(history, chunk, named, tick, new Boundary(version, 0), changed);
			var records = new ArrayList<CompletedCycles.Change>();
			if (changed) {
				records.add(ResidentChangeRecord.record(residentChange(chunk, tick, version, baseVersion, named, slot)));
			}
			var emitted = heartbeats.emit(ScopeState.FIXED_ACTIVE, from, List.of(row), records, 0, clock.get())
				.orElseThrow(() -> new IllegalStateException("the producer refused the tick"));
			// The frontier this cycle produced is the one the next cycle has to continue.
			this.previous = Map.of(history, new Frontier(named, tick, Map.of(chunk, new Boundary(version, 0)), Set.of()));
			return emitted;
		}

		/** Admit one emitted cycle the way the live server does: the connection's session, the real lane. */
		private String receive(byte[] encoded) {
			var received = lanes.receive(SESSION, cycle(encoded), clock.get())
				.orElseThrow(() -> new IllegalStateException("the session has no lane"));
			return received.admission().admission() + "/" + received.install();
		}

		/** The envelope the producer wrote, decoded by the codec the wire uses. */
		private CyclePackets.Cycle cycle(byte[] encoded) {
			var envelope = new CycleEnvelopeCodec().decode(encoded);
			return new CyclePackets.Cycle(envelope.header().sequence(), envelope.header().frontiers(),
				envelope.records());
		}

		/** Two chunks, one record that lands and one whose slot does not hold the state it names. */
		private CyclePackets.Cycle twoRecordCycle(ChunkPos other, BlockPos neighbour) {
			var good = wire(new ChunkPos(slot.getX() >> 4, slot.getZ() >> 4), dimension);
			var bad = wire(other, dimension);
			var goodRow = new ResidentOutputCycleFacts.Facts(history, good, generation, NEXT_TICK,
				new Boundary(NEXT_VERSION, 0), true);
			var badRow = new ResidentOutputCycleFacts.Facts(history, bad, generation, NEXT_TICK,
				new Boundary(NEXT_VERSION, 0), true);
			var records = new ArrayList<CompletedCycles.Change>();
			records.add(ResidentChangeRecord.record(residentChange(good, NEXT_TICK, NEXT_VERSION, BASE_VERSION,
				generation, slot)));
			records.add(ResidentChangeRecord.record(residentChange(bad, NEXT_TICK, NEXT_VERSION, BASE_VERSION,
				generation, neighbour)));
			var produced = producer.produce(ScopeState.FIXED_ACTIVE, previous, List.of(goodRow, badRow), records, 0,
				clock.get()).orElseThrow(() -> new IllegalStateException("the producer refused the two-chunk tick"));
			return cycle(produced.encoded());
		}

		private ResidentChunkDeltaInstall.Change residentChange(Chunk target, long tick, long version,
				long baseVersion, long named, BlockPos selected) {
			var scope = new ChunkCatchUp.Scope(new UUID(0L, 0x55), dimension, new ChunkPos(target.x(), target.z()), named);
			var metadata = new ChunkCatchUp.Delta(scope, baseVersion, new ChunkCatchUp.Boundary(tick, version));
			return new ResidentChunkDeltaInstall.Change(metadata, selected, ResidentChunkDeltaInstall.SlotState.STONE,
				ResidentChunkDeltaInstall.SlotState.ANDESITE, RESULT_SHA256);
		}
	}

	/** One committed unit's frontier, built the way the lane builds it when the commit opens it. */
	private static Frontier frontierOf(OwnershipLedger.Commit commit, long generation) {
		var dimension = commit.offer().unit().dimension().toString();
		var chunks = new HashMap<Chunk, Boundary>();
		long tick = 0;
		for (var entry : commit.installed().boundary().chunks().entrySet()) {
			chunks.put(new Chunk(dimension, entry.getKey().x(), entry.getKey().z()),
				new Boundary(entry.getValue().version(), 0));
			tick = Math.max(tick, entry.getValue().completedTick());
		}
		return new Frontier(generation, tick, chunks, Set.of());
	}
}
