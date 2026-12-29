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
 * <p>The hold loads the chunk and keeps it resident without ticking it, which is the hold the rejoin capture's test
 * takes on a chunk it means to hash: a chunk that does not tick cannot change under the capture, so the only writes the
 * fixture sees are its own.
 */
public final class HeldChunk {
	/** How far the held chunk sits from the test's plot, in chunks: dozens of plots away in both directions. */
	public static final int OFFSET = 48;
	/**
	 * The ticket: it loads the chunk, never ticks it, and expires on its own after this many ticks. Its timeout is its
	 * release, because nothing here removes a ticket and a run that outlives the test must not keep the chunk loaded for
	 * the life of the server. It is longer than any test that holds it may run, so the chunk cannot unload under a
	 * fixture.
	 */
	public static final TicketType HOLD = new TicketType(400, TicketType.FLAG_LOADING);
	/** How long the hold may take to generate and load before a test reports that instead of timing out. */
	private static final int LOAD_TICKS = 120;

	/** One tail of the prologue: the chunk once it is ready, or why it is not. */
	public record Ready(LevelChunk chunk, String problem) {
	}

	private final ChunkPos plot;
	private final ChunkPos position;
	private boolean holding;
	private int waited;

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
	 * it. The tail asks rather than blocking the server thread on a generation it does not have to wait for, so a null
	 * chunk means this tail has nothing to hand over yet.
	 */
	public Ready at(ServerLevel level) {
		if (!holding) {
			level.getChunkSource().addTicketWithRadius(HOLD, position, 0);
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
		if (chunk.getFullStatus().isOrAfter(FullChunkStatus.BLOCK_TICKING)) {
			// The fixture rests on this: a ticking chunk can change between the capture and the verdict.
			return new Ready(null, "the held chunk is ticking, so the hold is wrong: " + position);
		}
		return new Ready(chunk, null);
	}
}
