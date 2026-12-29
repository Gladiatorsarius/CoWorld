package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Boundary;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.inputsync.InputScope;
import gladiatorsarius.coworld.common.inputsync.InputSnapshotCodec;
import gladiatorsarius.coworld.common.protocol.InputPackets;
import gladiatorsarius.coworld.common.protocol.InputRelay;
import gladiatorsarius.coworld.server.deltasync.ServerInputLanes;
import gladiatorsarius.coworld.server.deltasync.ServerInputPath;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.subserver.LevelBlockEdit;
import gladiatorsarius.coworld.server.subserver.SubServerInputChannel;
import gladiatorsarius.coworld.server.subserver.SubServerInputLane;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The input half of a completed cycle against a live server: the real server sequences an action for the owner, the
 * child's own lane applies it at a completed tick boundary through the real level edit, and the acknowledgement comes
 * back as the floor the next cycle has to carry.
 *
 * <p>A unit test cannot reach this. {@link LevelBlockEdit} refuses while the level is handling a tick, so every apply
 * here runs inside the end-of-tick event, and the write lands in a loaded chunk of the live level. The ordering and
 * the deduplication are the lane's own: the test only watches which states reached the world and in what order.
 */
public final class DeltaInputGameTest {
	/** The player whose actions these are; the owner session is the child that receives them. */
	private static final UUID PLAYER = new UUID(0L, 0xBB);
	private static final UUID SESSION = new UUID(0L, 0xB1);
	private static final long GENERATION = 6;
	private static final String ANDESITE = "minecraft:andesite";
	private static final String STONE = "minecraft:stone";

	@GameTest
	public void anActionIsSequencedForItsOwnerAndItsAnswerBecomesTheFloor(GameTestHelper helper) {
		var slot = interior(helper, 8, 8);
		var chunk = new ChunkPos(slot.getX() >> 4, slot.getZ() >> 4);
		var dimension = helper.getLevel().dimension().identifier();
		var outcome = new AtomicReference<String>();
		var step = new AtomicInteger();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (outcome.get() != null) return;
			try {
				if (step.getAndIncrement() != 0) return;
				var level = helper.getLevel();
				level.setBlockAndUpdate(slot, Blocks.DIRT.defaultBlockState());
				var key = new ChunkHashComparer.ChunkKey(dimension, chunk);
				var lanes = new ServerInputLanes();
				lanes.joined(SESSION);
				var path = new ServerInputPath(c -> Optional.of(new InputScope<>(c, SESSION, GENERATION)), lanes);
				var first = path.action(dimension, slot, new UUID(0L, 1L), PLAYER, update(slot, ANDESITE));
				var second = path.action(dimension, slot, new UUID(0L, 2L), PLAYER, update(slot, STONE));
				long firstSequence = InputRelay.delivery(first.frame().orElseThrow()).sequence();
				long secondSequence = InputRelay.delivery(second.frame().orElseThrow()).sequence();
				var lane = new SubServerInputLane(key, SESSION, GENERATION, new LevelBlockEdit(d -> level));
				var child = channelFor(lane);
				var routed = child.receive(first.frame().orElseThrow());
				var answers = child.tick(1);
				var acknowledged = path.acknowledge(SESSION, InputRelay.watermark(answers.get(0)));
				var floors = path.floors(SESSION, Map.of(new History(dimension.toString(), new UUID(0L, 0x99)),
					new Frontier(GENERATION, 1, Map.of(wire(chunk, dimension), new Boundary(1, 1)), Set.of())));
				outcome.set(first.decision() + "/" + firstSequence + "/" + secondSequence + "/" + routed + "/"
					+ answers.size() + "/" + acknowledged + "/" + floors.get(wire(chunk, dimension)) + "/"
					+ level.getBlockState(slot));
			} catch (RuntimeException failed) {
				outcome.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(6, () -> {
			helper.assertTrue(("FORWARDED/1/2/ACCEPTED/1/true/1/" + Blocks.ANDESITE.defaultBlockState())
					.equals(outcome.get()),
				"an action must be sequenced per target chunk, reach the owner, apply at the tail and come back as the"
					+ " floor: " + outcome.get());
			helper.succeed();
		});
	}

	@GameTest
	public void theChildAppliesEachActionOnceAndInSequence(GameTestHelper helper) {
		var slot = interior(helper, 8, 8);
		var chunk = new ChunkPos(slot.getX() >> 4, slot.getZ() >> 4);
		var dimension = helper.getLevel().dimension().identifier();
		var outcome = new AtomicReference<String>();
		var step = new AtomicInteger();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (outcome.get() != null) return;
			try {
				if (step.getAndIncrement() != 0) return;
				var level = helper.getLevel();
				level.setBlockAndUpdate(slot, Blocks.DIRT.defaultBlockState());
				var key = new ChunkHashComparer.ChunkKey(dimension, chunk);
				var lanes = new ServerInputLanes();
				lanes.joined(SESSION);
				var path = new ServerInputPath(c -> Optional.of(new InputScope<>(c, SESSION, GENERATION)), lanes);
				var first = path.action(dimension, slot, new UUID(0L, 1L), PLAYER, update(slot, ANDESITE)).frame().orElseThrow();
				var second = path.action(dimension, slot, new UUID(0L, 2L), PLAYER, update(slot, STONE)).frame().orElseThrow();
				var writes = new ArrayList<String>();
				var edit = new LevelBlockEdit(d -> level);
				var lane = new SubServerInputLane(key, SESSION, GENERATION, (target, update) -> {
					writes.add(update.state());
					edit.setBlock(target, update);
				});
				var child = channelFor(lane);
				// The second action arrives first, so the lane holds it behind the gap instead of applying it.
				var buffered = child.receive(second);
				var nothingYet = child.tick(1);
				var ready = child.receive(first);
				var applied = child.tick(2);
				var again = child.receive(first);
				var afterReplay = child.tick(3);
				outcome.set(buffered + "/" + nothingYet.size() + "/" + ready + "/" + applied.size() + "/" + writes
					+ "/" + level.getBlockState(slot) + "/" + again + "/" + afterReplay.size());
			} catch (RuntimeException failed) {
				outcome.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(6, () -> {
			helper.assertTrue(("ACCEPTED/0/ACCEPTED/1/[" + ANDESITE + ", " + STONE + "]/"
					+ Blocks.STONE.defaultBlockState() + "/DUPLICATE/0").equals(outcome.get()),
				"the child must hold an out-of-order action, apply both once in sequence at the tail, and refuse the"
					+ " replay: " + outcome.get());
			helper.succeed();
		});
	}

	@GameTest
	public void theAppliedBookkeepingRoundTripsThroughItsSnapshotCodec(GameTestHelper helper) {
		var slot = interior(helper, 8, 8);
		var chunk = new ChunkPos(slot.getX() >> 4, slot.getZ() >> 4);
		var dimension = helper.getLevel().dimension().identifier();
		var outcome = new AtomicReference<String>();
		var step = new AtomicInteger();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (outcome.get() != null) return;
			try {
				if (step.getAndIncrement() != 0) return;
				var level = helper.getLevel();
				level.setBlockAndUpdate(slot, Blocks.DIRT.defaultBlockState());
				var key = new ChunkHashComparer.ChunkKey(dimension, chunk);
				var lanes = new ServerInputLanes();
				lanes.joined(SESSION);
				var path = new ServerInputPath(c -> Optional.of(new InputScope<>(c, SESSION, GENERATION)), lanes);
				var first = path.action(dimension, slot, new UUID(0L, 1L), PLAYER, update(slot, ANDESITE)).frame().orElseThrow();
				var third = path.action(dimension, slot, new UUID(0L, 3L), PLAYER, update(slot, STONE)).frame().orElseThrow();
				var lane = new SubServerInputLane(key, SESSION, GENERATION, new LevelBlockEdit(d -> level));
				var child = channelFor(lane);
				child.receive(first);
				child.tick(1);
				// A third action behind a missing second one is exactly the pending work the format has to carry.
				child.receive(third);
				var snapshot = lane.snapshot();
				var codec = new InputSnapshotCodec<>(
					new InputSnapshotCodec.Limits(64 * 1024, 64, 64, 4096), TARGETS, PAYLOADS);
				var bytes = codec.encode(snapshot);
				var decoded = codec.decode(bytes, snapshot.watermark());
				outcome.set(decoded.watermark().lastAppliedSequence() + "/" + decoded.appliedCauses().size() + "/"
					+ decoded.pendingInputs().size());
			} catch (RuntimeException | IOException failed) {
				outcome.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(6, () -> {
			helper.assertTrue("1/1/1".equals(outcome.get()),
				"the applied watermark, its cause and the pending action above it must survive the format: "
					+ outcome.get());
			helper.succeed();
		});
	}

	/**
	 * The child's channel over the one lane this test built. A channel asks two questions of the child that owns a
	 * chunk - the lane for a delivery's scope, and whether that scope is still owned - so the lane's own scope answers
	 * both: this child owns the one chunk the lane was built for, at that lane's session and generation.
	 */
	private static SubServerInputChannel channelFor(SubServerInputLane lane) {
		return new SubServerInputChannel(new SubServerInputChannel.Lanes() {
			@Override
			public Optional<SubServerInputLane> laneFor(ChunkHashComparer.ChunkKey chunk, UUID ownerSession,
					long generation) {
				return Optional.of(lane);
			}

			@Override
			public boolean owns(ChunkHashComparer.ChunkKey chunk, UUID ownerSession, long generation) {
				return true;
			}
		});
	}

	private static InputPackets.BlockUpdate update(BlockPos slot, String state) {
		return new InputPackets.BlockUpdate(slot.getX(), slot.getY(), slot.getZ(), state);
	}

	private static Chunk wire(ChunkPos position, Identifier dimension) {
		return new Chunk(dimension.toString(), position.x(), position.z());
	}

	/** An interior slot of the structure's chunk, so an applied edit cannot fall on a chunk edge. */
	private static BlockPos interior(GameTestHelper helper, int x, int z) {
		var origin = helper.absolutePos(new BlockPos(0, 1, 0));
		var position = new BlockPos(origin.getX() + x, origin.getY() + 1, origin.getZ() + z);
		var chunk = new ChunkPos(position.getX() >> 4, position.getZ() >> 4);
		helper.getLevel().getChunk(chunk.x(), chunk.z());
		return position;
	}

	/** A chunk key's own bytes: the dimension name, then the chunk's X and Z. */
	private static final InputSnapshotCodec.ValueCodec<ChunkHashComparer.ChunkKey> TARGETS =
		new InputSnapshotCodec.ValueCodec<>() {
			@Override
			public void write(DataOutput out, ChunkHashComparer.ChunkKey value) throws IOException {
				out.writeUTF(value.dimension().toString());
				out.writeInt(value.position().x());
				out.writeInt(value.position().z());
			}

			@Override
			public ChunkHashComparer.ChunkKey read(DataInput in) throws IOException {
				return new ChunkHashComparer.ChunkKey(Identifier.parse(in.readUTF()),
					new ChunkPos(in.readInt(), in.readInt()));
			}
		};

	/** One block update's own bytes: the position, then the canonical state name. */
	private static final InputSnapshotCodec.ValueCodec<InputPackets.BlockUpdate> PAYLOADS =
		new InputSnapshotCodec.ValueCodec<>() {
			@Override
			public void write(DataOutput out, InputPackets.BlockUpdate value) throws IOException {
				out.writeInt(value.x());
				out.writeInt(value.y());
				out.writeInt(value.z());
				out.writeUTF(value.state());
			}

			@Override
			public InputPackets.BlockUpdate read(DataInput in) throws IOException {
				return new InputPackets.BlockUpdate(in.readInt(), in.readInt(), in.readInt(), in.readUTF());
			}
		};
}
