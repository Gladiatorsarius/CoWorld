package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Boundary;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.inputsync.InputScope;
import gladiatorsarius.coworld.common.protocol.InputPackets;
import gladiatorsarius.coworld.common.protocol.InputRelay;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.subserver.SubServerInputChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The two directions of the input transport, as the bytes the real server and the child actually exchange: the frame
 * the real server sends for an action is one the child routes as a delivery, and the frame the owner answers with is
 * one the real server takes as the floor for that target.
 */
class InputDeliveryTransportTest {
	private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
	private static final ChunkPos POSITION = new ChunkPos(1, 2);
	private static final ChunkHashComparer.ChunkKey KEY = new ChunkHashComparer.ChunkKey(WORLD, POSITION);
	private static final Chunk CHUNK = new Chunk(WORLD.toString(), 1, 2);
	private static final UUID SESSION = new UUID(0L, 0xAA);
	private static final UUID HISTORY = new UUID(0L, 7L);
	private static final long GENERATION = 4;
	private static final BlockPos PLACE = new BlockPos(17, 70, 34);
	private static final UUID CAUSE = new UUID(0L, 1L);
	private static final UUID ACTOR = new UUID(0L, 0xBB);

	private static ServerInputPath path(ServerInputLanes lanes) {
		return new ServerInputPath(chunk -> Optional.of(new InputScope<>(KEY, SESSION, GENERATION)), lanes);
	}

	private static Map<History, Frontier> frontier(long appliedInput) {
		return Map.of(new History(WORLD.toString(), HISTORY),
			new Frontier(GENERATION, 5, Map.of(CHUNK, new Boundary(3, appliedInput)), Set.of()));
	}

	@Test
	void theFrameTheRealServerSendsIsOneTheChildRoutes() {
		var lanes = new ServerInputLanes();
		lanes.joined(SESSION);
		var frame = path(lanes).action(WORLD, PLACE, CAUSE, ACTOR,
			new InputPackets.BlockUpdate(17, 70, 34, "minecraft:andesite")).frame().orElseThrow();
		var child = new SubServerInputChannel(new SubServerInputChannel.Lanes() {
			@Override
			public java.util.Optional<gladiatorsarius.coworld.server.subserver.SubServerInputLane> laneFor(
					gladiatorsarius.coworld.server.rejoin.ChunkHashComparer.ChunkKey chunk,
					java.util.UUID ownerSession, long generation) {
				return java.util.Optional.empty();
			}

			@Override
			public boolean owns(gladiatorsarius.coworld.server.rejoin.ChunkHashComparer.ChunkKey chunk,
					java.util.UUID ownerSession, long generation) {
				return false;
			}
		});

		var routed = child.receive(frame);

		assertEquals(SubServerInputChannel.Routed.UNOWNED, routed,
			"the child reads the frame as a delivery for a chunk it does not own, not as an unknown frame");
		assertTrue(InputRelay.isDeliveryFrame(frame));
	}

	@Test
	void theFrameTheOwnerAnswersWithBecomesTheFloorForThatTarget() {
		var lanes = new ServerInputLanes();
		lanes.joined(SESSION);
		var path = path(lanes);
		var frame = path.action(WORLD, PLACE, CAUSE, ACTOR,
			new InputPackets.BlockUpdate(17, 70, 34, "minecraft:andesite")).frame().orElseThrow();
		var sent = InputRelay.delivery(frame);

		var answered = InputRelay.watermarkFrame(new InputPackets.Watermark(sent.scope(), sent.sequence()));
		var watermark = InputRelay.watermark(answered);

		assertTrue(path.acknowledge(SESSION, watermark), "the answer names the route it was sent on");
		assertEquals(Map.of(CHUNK, sent.sequence()), path.floors(SESSION, frontier(sent.sequence())),
			"the acknowledged sequence is the floor the next cycle has to carry");
	}
}
