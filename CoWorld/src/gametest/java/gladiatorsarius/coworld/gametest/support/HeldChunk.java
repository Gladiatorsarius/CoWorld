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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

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
 *
 * <p>Everything a chunk can be refused for lives here, and so does the answer: a candidate that was loaded before the
 * hold took it, that is not block ticking, whose columns are not dry, or whose own scheduled work does not run in time is
 * left for the next candidate, and the last reason is the problem once they run out. A fixture only asks for a chunk and
 * then for a capture to be accepted or waited for.
 */
public final class HeldChunk {
	/** The first chunk the hold tries, this many chunks from the test's plot. */
	public static final int OFFSET = 48;
	/**
	 * The hold an install fixture takes: the chunk is loaded and simulated, and the ticket expires on its own.
	 *
	 * <p>The ticket's timeout is its release, because nothing here removes a ticket and a run that outlives the test
	 * must not keep a chunk loaded for the life of the server. 400 ticks is longer than the fixtures that hold it may
	 * run - their {@code maxTicks} is 320 - so the chunk cannot unload under a fixture; a fixture with a longer
	 * {@code maxTicks} has to raise this with it, and there is nothing here that can check that.
	 */
	public static final TicketType HOLD = new TicketType(400,
		TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION);
	/** The hold a capture-only fixture takes: loaded and never simulated, so what it hashes cannot change. */
	public static final TicketType INERT = new TicketType(400, TicketType.FLAG_LOADING);
	/**
	 * The radius the install hold is taken at: one puts the chunk at level 32, which is block ticking. The simulation
	 * graph covers the chunk's blocks there and not its entities, whose loop asks for the entity-ticking range one
	 * level closer, and random ticks are not in play either: they need natural spawning, which a ticket without that
	 * flag and a server with no players do not provide. So the chunk runs the work it has queued and nothing else.
	 */
	private static final int HOLD_RADIUS = 1;
	/**
	 * How many tails the hold may spend waiting for a chunk to generate and load, across every candidate: the budget is
	 * one, so a chunk that never arrives ends the prologue with its reason rather than eating the test's ticks.
	 */
	private static final int LOAD_TICKS = 120;
	/**
	 * How many captures the settle may take before the hold leaves the candidate: it is a budget, not a wait, and the
	 * settle ends the first time a capture carries no scheduled rows. It is shared across candidates, like the load
	 * budget, so the prologue cannot spend more tails than the test's deadline allows.
	 */
	private static final int SETTLE_TICKS = 60;
	/** How many chunks out from {@link #OFFSET} the hold tries before it reports the last reason it had. */
	private static final int CANDIDATES = 4;
	/** How far apart the candidates are, in chunks: the hold's own radius, so one candidate's ring cannot load the next. */
	private static final int CANDIDATE_STEP = 3;
	/**
	 * The columns an install fixture writes at, as offsets inside the chunk. The chunk the hold settles on has ground
	 * that is not a fluid at every one of them with no fluid above: a water column would leave a fluid chain in the
	 * chunk and put the armour stand the entity fixture places in the water.
	 */
	private static final List<int[]> COLUMNS = List.of(new int[] {3, 3}, new int[] {4, 4}, new int[] {6, 6},
		new int[] {9, 9}, new int[] {10, 10}, new int[] {11, 11});

	/** One tail of the prologue: the chunk once it is ready, or why it is not. */
	public record Ready(LevelChunk chunk, String problem) {
	}

	/** What a capture is worth to the fixture. */
	public enum Settle {
		/** The capture carries no scheduled work, so it can be the snapshot. */
		READY,
		/** The chunk's own scheduled work has not run yet: ask again at the next tail. */
		WAITING,
		/** The budget is spent and the hold has left the candidate: ask {@link #at} again for the next one. */
		MOVED
	}

	private final ChunkPos plot;
	private final boolean inert;
	private final Map<Long, Integer> grounds = new HashMap<>();
	private int candidate;
	private boolean holding;
	private int waited;
	private int settled;
	private LevelChunk ready;
	private boolean exhausted;
	private String lastProblem = "no candidate was tried";

	private HeldChunk(ChunkPos plot, boolean inert) {
		this.plot = plot;
		this.inert = inert;
	}

	/** The hold for the plot this test runs in: loaded and simulated, which is what an install needs. */
	public static HeldChunk of(GameTestHelper helper) {
		return new HeldChunk(plotOf(helper), false);
	}

	/**
	 * The hold for a fixture that only captures: loaded and never simulated, so its content cannot change between two
	 * captures. It takes the same candidates and the same guards as an install fixture, minus the one that asks for the
	 * simulation graph.
	 */
	public static HeldChunk inert(GameTestHelper helper) {
		return new HeldChunk(plotOf(helper), true);
	}

	private static ChunkPos plotOf(GameTestHelper helper) {
		var origin = helper.absolutePos(BlockPos.ZERO);
		return new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4);
	}

	/** The chunk the hold is on now: the one a fixture captures and installs once {@link #at} has handed it over. */
	public ChunkPos position() {
		// Out of the grid along each axis, on the side the plot is already on. A fixed offset in the positive direction
		// would put two neighbouring plots' held chunks one chunk apart, which is the same as sharing one: two tests
		// would then hold the same chunk and the run's order would decide whether that is noticed.
		int step = OFFSET + candidate * CANDIDATE_STEP;
		return new ChunkPos(plot.x() + (plot.x() < 0 ? -step : step), plot.z() + (plot.z() < 0 ? -step : step));
	}

	/**
	 * One tail of the prologue. Call it exactly once per tail, in the tick callback, before anything else that tail
	 * does: it takes the hold on the first call, then answers the chunk once the ticket has loaded it, it is block
	 * ticking and its columns are dry. A candidate that fails one of those is left for the next one, and the last
	 * reason is the problem once they run out. The tail asks rather than blocking the server thread on a generation it
	 * does not have to wait for, so a null chunk with no problem means this tail has nothing to hand over yet.
	 */
	public Ready at(ServerLevel level) {
		// Once the chunk is handed over it stays this fixture's: the fixture writes in the columns this hold checked,
		// so checking them again would read the fixture's own work as a reason to move on.
		if (ready != null) return new Ready(ready, null);
		if (!holding) {
			if (level.getChunkSource().getChunkNow(position().x(), position().z()) != null) {
				// A second run of the same fixture in one server session finds its own chunk still held, and the next
				// candidate is what it should take instead.
				return next("the held chunk was loaded before the hold took it: " + position());
			}
			// The radius is the chunk's level, and the level is what getFullStatus() reports: radius one puts the
			// chunk at level 32, which reads as block ticking whether or not the ticket's flags put it in the
			// simulation graph. An install hold wants that level; a capture-only hold must stay at FULL, which is
			// radius zero (level 33), or the fixture asserts a tick that the ticket itself caused.
			level.getChunkSource().addTicketWithRadius(inert ? INERT : HOLD, position(), inert ? 0 : HOLD_RADIUS);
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
		if (!inert && !chunk.getFullStatus().isOrAfter(FullChunkStatus.BLOCK_TICKING)) {
			// Without the simulation graph the light engine runs nothing for this chunk, and the light an install queues
			// there is never published. A capture-only fixture wants the opposite, so it does not ask for it.
			return next("the held chunk is not block ticking, so the hold is wrong: " + position());
		}
		var column = columnProblem(level);
		if (column != null) return next(column);
		ready = chunk;
		return new Ready(chunk, null);
	}

	/**
	 * What a capture is worth: {@link Settle#READY} when it carries no scheduled work, {@link Settle#WAITING} while the
	 * chunk's own work has not run, and {@link Settle#MOVED} once the budget for it is spent, which leaves the candidate
	 * for the next one. A tick pending at the capture is restored by the install and fires after it, so the verdict would
	 * otherwise blame a correct install for the change it made.
	 */
	public Settle settle(byte[] snapshot, CanonicalReader.Limits limits) {
		var pending = scheduledWork(snapshot, limits);
		if (pending == null) return Settle.READY;
		if (++settled <= SETTLE_TICKS) return Settle.WAITING;
		next("the held chunk still carried " + pending + " after " + SETTLE_TICKS + " captures");
		return Settle.MOVED;
	}

	/** Whether the hold has tried every candidate: a fixture reports {@link #lastProblem} instead of asking again. */
	public boolean exhausted() {
		return exhausted;
	}

	/** The last reason the hold left a candidate, which is the problem once {@link #exhausted} is true. */
	public String lastProblem() {
		return lastProblem;
	}

	/**
	 * The ground y this hold validated at an offset inside the chunk, which a fixture writes one block above. An offset
	 * the hold did not check is a programming error, not a condition to work around.
	 */
	public int ground(int offsetX, int offsetZ) {
		var ground = grounds.get(key(offsetX, offsetZ));
		if (ground == null) {
			throw new IllegalArgumentException("the hold did not check column " + offsetX + "," + offsetZ);
		}
		return ground;
	}

	/**
	 * The chunk's own scheduled work as a capture carries it, or null when it carries none. The install restores those
	 * rows, so a tick pending at the capture fires after the install, and the verdict would then blame a correct install
	 * for the change it made. The depth is the answer rather than a yes, so a fixture can say what it waited for.
	 */
	private static String scheduledWork(byte[] snapshot, CanonicalReader.Limits limits) {
		var root = CanonicalReader.decodeRoot(snapshot, limits);
		int blocks = root.getList("block_ticks").map(ListTag::size).orElse(0);
		int fluids = root.getList("fluid_ticks").map(ListTag::size).orElse(0);
		var extra = root.getCompound("extra").orElse(null);
		// Block events go back into the level's own queue on the install, so one pending here fires after it exactly as
		// a scheduled tick does.
		int events = extra == null ? 0 : extra.getList("block_events").map(ListTag::size).orElse(0);
		return blocks == 0 && fluids == 0 && events == 0 ? null
			: "block_ticks=" + blocks + " fluid_ticks=" + fluids + " block_events=" + events;
	}

	/** Why this candidate's columns cannot hold the fixture, or null when they can, recording the ground it found. */
	private String columnProblem(ServerLevel level) {
		var position = position();
		grounds.clear();
		for (var column : COLUMNS) {
			int x = position.getMinBlockX() + column[0];
			int z = position.getMinBlockZ() + column[1];
			int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
			var surface = level.getBlockState(new BlockPos(x, ground - 1, z));
			if (surface.isAir() || !surface.getFluidState().isEmpty()) {
				return "the held chunk's column " + column[0] + "," + column[1] + " has no dry ground: " + surface;
			}
			// The height is MOTION_BLOCKING, so a plant or a torch at or below it is not part of what was measured: it
			// stays where it is, and the fixtures write above the height, which is why only a fluid in those two
			// blocks is a reason to leave - a water column leaves one behind, and it flows on its own schedule.
			for (int y = ground; y <= ground + 1; y++) {
				var above = level.getBlockState(new BlockPos(x, y, z));
				if (!above.getFluidState().isEmpty()) {
					return "the held chunk's column " + column[0] + "," + column[1] + " is a fluid at " + y + ": "
						+ above;
				}
			}
			grounds.put(key(column[0], column[1]), ground);
		}
		return null;
	}

	/**
	 * Leaves this candidate for the next one, and answers the reason once there is none left. The position stays on the
	 * last chunk that was tried, so a fixture reporting the hold's answer still names a chunk that exists.
	 */
	private Ready next(String reason) {
		lastProblem = reason;
		holding = false;
		ready = null;
		grounds.clear();
		if (candidate + 1 >= CANDIDATES) {
			exhausted = true;
			return new Ready(null, reason + " (" + CANDIDATES + " chunks tried)");
		}
		candidate++;
		return new Ready(null, null);
	}

	/** One column offset as a map key, which is only ever built from the six offsets in {@link #COLUMNS}. */
	private static long key(int offsetX, int offsetZ) {
		return ((long) offsetX << 32) | (offsetZ & 0xffffffffL);
	}
}
