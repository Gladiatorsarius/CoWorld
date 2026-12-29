package gladiatorsarius.coworld.gametest.support;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.List;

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
	/** The first chunk the hold tries, this many chunks from the test's plot. */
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
	 * How many captures the settle may take before a fixture reports the work it is still waiting for. It is a budget,
	 * not a wait: the settle ends the first time a capture carries no scheduled rows.
	 */
	public static final int SETTLE_TICKS = 60;
	/**
	 * The radius the install hold is taken at: one puts the chunk at level 32, which is block ticking. The simulation
	 * graph covers the chunk's blocks there and not its entities, whose loop asks for the entity-ticking range one
	 * level closer, and random ticks are not in play either: they need natural spawning, which a ticket without that
	 * flag and a server with no players do not provide. So the chunk runs the work it has queued and nothing else.
	 */
	private static final int HOLD_RADIUS = 1;
	/**
	 * How many tails the hold may spend waiting for a chunk to generate and load, across every candidate: the budget
	 * is one, so a chunk that never arrives ends the prologue with its reason rather than eating the test's ticks.
	 */
	private static final int LOAD_TICKS = 150;
	/** How many chunks out from {@link #OFFSET} the hold tries before it reports the last reason it had. */
	private static final int CANDIDATES = 4;
	/** How far apart the candidates are, in chunks: the hold's own radius, so one candidate's ring cannot load the next. */
	private static final int CANDIDATE_STEP = 3;
	/**
	 * The columns an install fixture writes at, as offsets inside the chunk. The chunk the hold settles on has dry,
	 * solid ground at every one of them with air above: a water column would leave a fluid chain in the chunk and put
	 * the armour stand the entity fixture places in the water.
	 */
	private static final List<int[]> COLUMNS = List.of(new int[] {3, 3}, new int[] {4, 4}, new int[] {6, 6},
		new int[] {9, 9}, new int[] {10, 10}, new int[] {11, 11});

	/** One tail of the prologue: the chunk once it is ready, or why it is not. */
	public record Ready(LevelChunk chunk, String problem) {
	}

	private final ChunkPos plot;
	private int candidate;
	private boolean holding;
	private int waited;
	/** The chunk this hold handed over, kept so a later tail answers it without checking the chunk again. */
	private LevelChunk ready;

	private HeldChunk(ChunkPos plot) {
		this.plot = plot;
	}

	/** The hold for the plot this test runs in. */
	public static HeldChunk of(GameTestHelper helper) {
		var origin = helper.absolutePos(BlockPos.ZERO);
		return new HeldChunk(new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4));
	}

	/** The chunk the hold is on now: the one a fixture captures and installs once {@link #at} has handed it over. */
	public ChunkPos position() {
		return new ChunkPos(plot.x() + OFFSET + candidate * CANDIDATE_STEP,
			plot.z() + OFFSET + candidate * CANDIDATE_STEP);
	}

	/**
	 * One tail of the prologue. Call it exactly once per tail, in the tick callback, before anything else that tail
	 * does: it takes the hold on the first call, then answers the chunk once the ticket has loaded it, it is block
	 * ticking and its columns are dry ground with air above. A candidate that fails one of those is left for the next
	 * one, and the last reason is the problem once they run out. The tail asks rather than blocking the server thread on
	 * a generation it does not have to wait for, so a null chunk with no problem means this tail has nothing to hand
	 * over yet.
	 */
	public Ready at(ServerLevel level) {
		// Once the chunk is handed over it stays this fixture's: the fixture writes in the columns this hold checked,
		// so checking them again would read the fixture's own work as a reason to move on.
		if (ready != null) return new Ready(ready, null);
		if (!holding) {
			if (level.getChunkSource().getChunkNow(position().x(), position().z()) != null) {
				return new Ready(null, "the held chunk was loaded before the hold took it: " + position());
			}
			level.getChunkSource().addTicketWithRadius(HOLD, position(), HOLD_RADIUS);
			holding = true;
			return new Ready(null, null);
		}
		var chunk = level.getChunkSource().getChunk(position().x(), position().z(), ChunkStatus.FULL, false)
			instanceof LevelChunk loaded ? loaded : null;
		if (chunk == null) {
			if (++waited > LOAD_TICKS) {
				return new Ready(null, "the held chunk never loaded: " + position() + " after " + candidate
					+ " candidates before it");
			}
			return new Ready(null, null);
		}
		if (!chunk.getFullStatus().isOrAfter(FullChunkStatus.BLOCK_TICKING)) {
			// Without the simulation graph the light engine runs nothing for this chunk, and the light an install queues
			// there is never published.
			return next("the held chunk is not block ticking, so the hold is wrong: " + position());
		}
		var column = columnProblem(level);
		if (column != null) return next(column);
		ready = chunk;
		return new Ready(chunk, null);
	}

	/**
	 * The chunk's own scheduled work as a capture carries it, or null when it carries none. The install restores those
	 * rows, so a tick pending at the capture fires after the install, and the verdict would then blame a correct install
	 * for the change it made. The depth is the answer rather than a yes, so a fixture can say what it waited for.
	 */
	public static String scheduledWork(byte[] snapshot, CanonicalReader.Limits limits) {
		var root = CanonicalReader.decodeRoot(snapshot, limits);
		int blocks = root.getList("block_ticks").map(ListTag::size).orElse(0);
		int fluids = root.getList("fluid_ticks").map(ListTag::size).orElse(0);
		return blocks == 0 && fluids == 0 ? null : "block_ticks=" + blocks + " fluid_ticks=" + fluids;
	}

	/** Why this candidate's columns cannot hold the fixture, or null when they can. */
	private String columnProblem(ServerLevel level) {
		var position = position();
		for (var column : COLUMNS) {
			int x = position.getMinBlockX() + column[0];
			int z = position.getMinBlockZ() + column[1];
			int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
			var surface = level.getBlockState(new BlockPos(x, ground - 1, z));
			if (surface.isAir() || !surface.getFluidState().isEmpty()) {
				return "the held chunk's column " + column[0] + "," + column[1] + " has no dry ground: " + surface;
			}
			for (int y = ground; y <= ground + 1; y++) {
				var above = level.getBlockState(new BlockPos(x, y, z));
				if (!above.isAir()) {
					return "the held chunk's column " + column[0] + "," + column[1] + " is blocked at " + y + ": "
						+ above;
				}
			}
		}
		return null;
	}

	/** Leaves this candidate for the next one, and answers the reason once there is none left. */
	private Ready next(String reason) {
		candidate++;
		holding = false;
		if (candidate >= CANDIDATES) return new Ready(null, reason + " (" + CANDIDATES + " chunks tried)");
		return new Ready(null, null);
	}
}
