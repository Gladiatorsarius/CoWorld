package gladiatorsarius.coworld.gametest.support;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * A chunk no plot shares, held for one test.
 *
 * <p>The gametest area lays its 16x16 plots out in one grid from an origin that is not chunk-aligned, and the grid only
 * grows away from that origin, so every chunk inside it holds parts of up to four plots: a neighbouring plot's writes
 * land in any chunk an install owns, and they change its blocks and requeue the light of its sections. {@link #OFFSET}
 * chunks from the test's own plot is outside that grid in both directions, so no plot is in the held chunk and no test
 * but the holder writes there. Nothing here can measure the grid, so the invariant lives in this comment and in
 * {@link #OFFSET}: the plots are 16 blocks wide and the area is a few dozen of them at most.
 *
 * <p>Two holds, because a fixture needs one of two things from the chunk. {@link #INERT} loads it and keeps it resident
 * without simulating it, so its content cannot change and a capture of it can be hashed twice. {@link #HOLD} also puts
 * it in the simulation graph, which is what an install needs: an inert chunk is generated and lit, but the light engine
 * runs no update for a chunk nothing simulates, so the light an install queues there is never published and the install
 * can only wait for it.
 */
public final class HeldChunk {
	/** How far the held chunk sits from the test's plot, in chunks: dozens of plots away in both directions. */
	public static final int OFFSET = 48;
	/**
	 * The hold an install fixture takes: the chunk is loaded and simulated, and the ticket expires on its own.
	 *
	 * <p>The ticket's timeout is its release, because nothing here removes a ticket and a run that outlives the test
	 * must not keep a chunk loaded for the life of the server. It is longer than any test that holds it may run, so the
	 * chunk cannot unload under a fixture.
	 */
	public static final TicketType HOLD = new TicketType(400,
		TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION);
	/** The hold a capture-only fixture takes: loaded and never simulated, so what it hashes cannot change. */
	public static final TicketType INERT = new TicketType(400, TicketType.FLAG_LOADING);
	/**
	 * The radius the install hold is taken at: one puts the chunk at level 32, which is block ticking. Its scheduled
	 * work runs there, and its entities and random ticks do not, which is exactly what a fixture wants.
	 */
	private static final int HOLD_RADIUS = 1;
	/** How long the hold may take to generate and load before a test reports that instead of timing out. */
	private static final int LOAD_TICKS = 120;
	/**
	 * How many ticks the chunk is given after it loads before a fixture captures it, so the scheduled work its own
	 * generation left behind - water finding its level - runs before the snapshot is taken. A tick the install re-bases
	 * would otherwise fire after it and change a block the verdict compares.
	 */
	private static final int SETTLE_TICKS = 10;

	/** One tail of the prologue: the chunk once it is ready, or why it is not. */
	public record Ready(LevelChunk chunk, String problem) {
	}

	private final ChunkPos plot;
	private final ChunkPos position;
	private boolean holding;
	private int waited;
	private int settled;

	private HeldChunk(ChunkPos plot, ChunkPos position) {
		this.plot = plot;
		this.position = position;
	}

	/** The hold for the plot this test runs in. */
	public static HeldChunk of(GameTestHelper helper) {
		var origin = helper.absolutePos(BlockPos.ZERO);
		var plot = new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4);
		return new HeldChunk(plot, new ChunkPos(plot.x() + OFFSET, plot.z() + OFFSET));
	}

	/** The chunk the hold is for, which is the one a test captures and installs. */
	public ChunkPos position() {
		return position;
	}

	/**
	 * One tail of the prologue: it takes the hold on the first call, then answers the chunk once the ticket has loaded
	 * it and it has settled. The tail asks rather than blocking the server thread on a generation it does not have to
	 * wait for, so a null chunk means this tail has nothing to hand over yet.
	 */
	public Ready at(ServerLevel level) {
		if (!holding) {
			level.getChunkSource().addTicketWithRadius(HOLD, position, HOLD_RADIUS);
			holding = true;
			return new Ready(null, null);
		}
		if (position.equals(plot)) {
			return new Ready(null, "the held chunk is the plot's own chunk, so another plot shares it: " + position);
		}
		var chunk = level.getChunkSource().getChunk(position.x(), position.z(), ChunkStatus.FULL, false)
			instanceof LevelChunk loaded ? loaded : null;
		if (chunk == null) {
			if (++waited > LOAD_TICKS) return new Ready(null, "the held chunk never loaded: " + position);
			return new Ready(null, null);
		}
		if (!chunk.getFullStatus().isOrAfter(FullChunkStatus.BLOCK_TICKING)) {
			// Without the simulation graph the light engine runs nothing for this chunk, and the light an install queues
			// there is never published.
			return new Ready(null, "the held chunk is not block ticking, so the hold is wrong: " + position);
		}
		if (++settled <= SETTLE_TICKS) return new Ready(null, null);
		return new Ready(chunk, null);
	}
}
