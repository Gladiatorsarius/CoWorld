package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.config.CoWorldDefaults;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter;
import gladiatorsarius.coworld.server.ownership.ClaimRounds;
import gladiatorsarius.coworld.server.ownership.ClaimRounds.Seed;
import gladiatorsarius.coworld.server.ownership.LiveClaimFacts;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.FinalState;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Frontier;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Offer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import gladiatorsarius.coworld.server.ownership.OwnershipSessions;
import gladiatorsarius.coworld.server.ownership.SessionReadiness;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Status;
import gladiatorsarius.coworld.server.redstone.BorderTopology;
import gladiatorsarius.coworld.server.redstone.RedstoneSetGraph;
import gladiatorsarius.coworld.server.redstone.VanillaRuleRegistry;
import gladiatorsarius.coworld.server.redstone.capture.BorderBandCaptureDriver;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;

/**
 * The claim round of docs/multi-client-arbitration.md against a live border topology.
 *
 * <p>Every case captures real bands from a loaded level through {@link BorderBandCaptureDriver}, so the units the
 * round ranks are the sets the server actually holds, and the facts come from {@link LiveClaimFacts}, the same class
 * the server's own round samples with. Only the standing players are supplied by the test: a server game test has no
 * player, and a second real client cannot exist in the client game test job.
 */
public final class ArbitrationGameTest {
	/** The band is the whole column, so the fixture captures from the level's own build height. */
	private static final int MIN_Y = -64;
	private static final int HEIGHT = 384;
	/** Above the terrain the fixture builds on, so nothing natural reaches into the seam columns. */
	private static final int DUST_Y = 200;
	/**
	 * The row inside its chunk the line is built on. The notification rule keeps a boundary together when a receiver
	 * sits in a seam column, and a redstone wire is one of the receivers, so a line on its chunk row's first or last
	 * row connects every member to the row above or below: a three-chunk line then resolves as six. The middle row of
	 * the chunk is never a seam column of the boundary between two chunk rows.
	 */
	private static final int LINE_ROW = 8;
	/** A refused capture drops its boundary until something marks it again, so the fixture retries a few times. */
	private static final int CAPTURE_ATTEMPTS = 4;
	/** How many locations the fixture tries before it gives up on finding bands the rules accept. */
	private static final int LOCATIONS = 5;
	/**
	 * Where this class builds, relative to the test's own structure origin. Every game test shares one world, so an
	 * offset that another class also reaches puts two fixtures in the same cells, and this fixture requires its
	 * component to be exactly its own line: a neighbour's dust line joins the component and the case flips.
	 *
	 * <p>4096 is clear of every other fixture in the tree. It has to be: RedstoneDependencyGameTest's {@code origin()}
	 * adds its salt twice, so its second fixture builds at plot+2048 on both axes and leaves the blocks there, and
	 * ClaimRoundGameTest builds at plot+200..584. The stride keeps the five candidate locations from overlapping each
	 * other, which a three-chunk line and its two-chunk ring need.
	 */
	private static final int OFFSET = 4096;
	/** How far apart the candidate locations are, in blocks: a three-chunk line and its ring need the room. */
	private static final int LOCATION_STRIDE = 128;
	/**
	 * The z distance between two cases of this class. A batch puts several cases in one grid row, fifteen blocks apart
	 * in x, and every case builds its line at the same offset from its own plot origin. Two cases in one row therefore
	 * build two collinear dust lines fifteen blocks apart, and the borders of a three-chunk line land on the same
	 * absolute columns: the second line's first border is the first line's second one, at the same z, so both write the
	 * same cells. Identical cells cannot be two components, so the pair resolves as one set of four or more chunks, at
	 * every candidate location, because both lines move together. A row of its own per case keeps them apart in z,
	 * further than the ring of two chunks reaches.
	 */
	private static final int CASE_ROW = 1024;
	/** How many chunks around the set the fixture also tracks, so every member's borders are known. */
	private static final int RING = 2;
	/** How far a claimant that is meant to lose stands from the set, in blocks. */
	private static final double FAR = 40.0;

	@GameTest
	public void aLiveCaughtUpSessionWinsTheChunkItStandsIn(GameTestHelper helper) {
		try {
			var fixture = line(helper, OFFSET, 1, 0);
			var ledger = new OwnershipLedger(10);
			var rounds = new ClaimRounds(ledger, arbiter(), fixture.topology());
			var sessions = new OwnershipSessions();
			var player = UUID.randomUUID();
			var session = UUID.randomUUID();
			sessions.bind(player, session);
			var facts = facts(sessions, List.of(
				new Player(player, fixture.dimensionId(), centreX(fixture.first()) + 3, centreZ(fixture.first()), true)),
				(sessionId, unit) -> true, sessionId -> 8);

			var won = rounds.round(tick(helper), true, List.of(fixture.seed()), facts);

			helper.assertTrue(won.isPresent(), "a resolved chunk with a live caught-up session must be ranked, not refused");
			helper.assertTrue(won.get().size() == 1, "the caught-up session must win one offer, got " + won.get().size());
			var offer = won.get().getFirst().offer();
			helper.assertTrue(offer.source() == RealServer.INSTANCE, "a free chunk must come from the real server, got " + offer.source());
			helper.assertTrue(offer.destination().equals(new SubServer(session)),
				"the offer must go to the session the player is bound to, got " + offer.destination());
			helper.succeed();
		} finally {
			clear(helper.getLevel());
		}
	}

	@GameTest
	public void aSessionWithoutVerifiedStateIsNotRanked(GameTestHelper helper) {
		try {
			var fixture = line(helper, OFFSET, 1, CASE_ROW * 1);
			var ledger = new OwnershipLedger(10);
			var rounds = new ClaimRounds(ledger, arbiter(), fixture.topology());
			var sessions = new OwnershipSessions();
			var player = UUID.randomUUID();
			sessions.bind(player, UUID.randomUUID());
			var facts = facts(sessions, List.of(
				new Player(player, fixture.dimensionId(), centreX(fixture.first()) + 3, centreZ(fixture.first()), true)),
				(sessionId, unit) -> false, sessionId -> 8);

			var won = rounds.round(tick(helper), true, List.of(fixture.seed()), facts);

			helper.assertTrue(won.isPresent(), "a resolved unit must still close its round");
			helper.assertTrue(won.get().isEmpty(), "a session without verified state must claim nothing, got " + won.get().size());
			helper.succeed();
		} finally {
			clear(helper.getLevel());
		}
	}

	@GameTest
	public void aZeroEffectiveRadiusClaimsNothing(GameTestHelper helper) {
		try {
			var fixture = line(helper, OFFSET, 1, CASE_ROW * 2);
			var ledger = new OwnershipLedger(10);
			var rounds = new ClaimRounds(ledger, arbiter(), fixture.topology());
			var sessions = new OwnershipSessions();
			var player = UUID.randomUUID();
			sessions.bind(player, UUID.randomUUID());
			var facts = facts(sessions, List.of(
				new Player(player, fixture.dimensionId(), centreX(fixture.first()) + 3, centreZ(fixture.first()), true)),
				(sessionId, unit) -> true, sessionId -> 0);

			var won = rounds.round(tick(helper), true, List.of(fixture.seed()), facts);

			helper.assertTrue(won.isPresent(), "a resolved unit must still close its round");
			helper.assertTrue(won.get().isEmpty(), "a zero radius must request nothing, got " + won.get().size());
			helper.succeed();
		} finally {
			clear(helper.getLevel());
		}
	}

	@GameTest
	public void aPlayerWithoutAnAcceptedSessionIsNeverACandidate(GameTestHelper helper) {
		try {
			var fixture = line(helper, OFFSET, 1, CASE_ROW * 3);
			var ledger = new OwnershipLedger(10);
			var rounds = new ClaimRounds(ledger, arbiter(), fixture.topology());
			var sessions = new OwnershipSessions();
			var facts = facts(sessions, List.of(
				new Player(UUID.randomUUID(), fixture.dimensionId(), centreX(fixture.first()) + 3,
					centreZ(fixture.first()), true)),
				(sessionId, unit) -> true, sessionId -> 8);

			helper.assertTrue(facts.candidates().isEmpty(),
				"a modded player with no bound session must not be a candidate, got " + facts.candidates());
			var won = rounds.round(tick(helper), true, List.of(fixture.seed()), facts);
			helper.assertTrue(won.isPresent() && won.get().isEmpty(),
				"a round with no candidate must claim nothing");
			helper.succeed();
		} finally {
			clear(helper.getLevel());
		}
	}

	@GameTest
	public void aSessionWithoutARunningChildIsNotRanked(GameTestHelper helper) {
		try {
			var fixture = line(helper, OFFSET, 1, CASE_ROW * 4);
			var ledger = new OwnershipLedger(10);
			var rounds = new ClaimRounds(ledger, arbiter(), fixture.topology());
			var sessions = new OwnershipSessions();
			var player = UUID.randomUUID();
			sessions.bind(player, UUID.randomUUID());
			var facts = factsWithoutAChild(sessions, List.of(
				new Player(player, fixture.dimensionId(), centreX(fixture.first()) + 3, centreZ(fixture.first()), true)));

			helper.assertTrue(facts.candidates().isEmpty(),
				"a session whose child is not attested as running must not be a candidate, got " + facts.candidates());
			var won = rounds.round(tick(helper), true, List.of(fixture.seed()), facts);
			helper.assertTrue(won.isPresent() && won.get().isEmpty(),
				"a round with no attested child must claim nothing, got " + won.map(List::size));
			helper.succeed();
		} finally {
			clear(helper.getLevel());
		}
	}

	@GameTest
	public void theNearerPlayerWinsTheFreeChunk(GameTestHelper helper) {
		try {
			var fixture = line(helper, OFFSET, 1, CASE_ROW * 5);
			var ledger = new OwnershipLedger(10);
			var rounds = new ClaimRounds(ledger, arbiter(), fixture.topology());
			var sessions = new OwnershipSessions();
			var nearPlayer = UUID.randomUUID();
			var nearSession = UUID.randomUUID();
			var farPlayer = UUID.randomUUID();
			var farSession = UUID.randomUUID();
			sessions.bind(nearPlayer, nearSession);
			sessions.bind(farPlayer, farSession);
			var facts = facts(sessions, List.of(
				new Player(nearPlayer, fixture.dimensionId(), centreX(fixture.first()) + 3, centreZ(fixture.first()), true),
				new Player(farPlayer, fixture.dimensionId(), centreX(fixture.first()) + FAR, centreZ(fixture.first()), true)),
				(sessionId, unit) -> true, sessionId -> 8);

			var won = rounds.round(tick(helper), true, List.of(fixture.seed()), facts);

			helper.assertTrue(won.isPresent() && won.get().size() == 1,
				"two eligible claimants must win one offer, got " + won.map(List::size));
			helper.assertTrue(won.get().getFirst().offer().destination().equals(new SubServer(nearSession)),
				"the nearer claimant must win, got " + won.get().getFirst().offer().destination());
			helper.succeed();
		} finally {
			clear(helper.getLevel());
		}
	}

	@GameTest
	public void anExactDistanceTieGoesToTheLowestUnsignedPlayerUuid(GameTestHelper helper) {
		try {
			var fixture = line(helper, OFFSET, 1, CASE_ROW * 6);
			var ledger = new OwnershipLedger(10);
			var rounds = new ClaimRounds(ledger, arbiter(), fixture.topology());
			var sessions = new OwnershipSessions();
			// The higher unsigned id is negative as a signed long, so signed order would pick the wrong claimant.
			var highPlayer = new UUID(0x8000000000000000L, 0L);
			var lowPlayer = new UUID(0x7FFFFFFFFFFFFFFFL, 0L);
			var highSession = UUID.randomUUID();
			var lowSession = UUID.randomUUID();
			sessions.bind(highPlayer, highSession);
			sessions.bind(lowPlayer, lowSession);
			var facts = facts(sessions, List.of(
				new Player(highPlayer, fixture.dimensionId(), centreX(fixture.first()), centreZ(fixture.first()) - 5, true),
				new Player(lowPlayer, fixture.dimensionId(), centreX(fixture.first()), centreZ(fixture.first()) + 5, true)),
				(sessionId, unit) -> true, sessionId -> 8);

			var won = rounds.round(tick(helper), true, List.of(fixture.seed()), facts);

			helper.assertTrue(won.isPresent() && won.get().size() == 1,
				"an exact tie must still produce one offer, got " + won.map(List::size));
			helper.assertTrue(won.get().getFirst().offer().destination().equals(new SubServer(lowSession)),
				"an exact tie must go to the lowest unsigned player uuid, got "
					+ won.get().getFirst().offer().destination());
			helper.succeed();
		} finally {
			clear(helper.getLevel());
		}
	}

	@GameTest
	public void aWholeSetIsArbitratedOnceAndAnIncumbentKeepsIt(GameTestHelper helper) {
		try {
			var fixture = line(helper, OFFSET, 3, CASE_ROW * 7);
			var ledger = new OwnershipLedger(10);
			var rounds = new ClaimRounds(ledger, arbiter(), fixture.topology());
			var sessions = new OwnershipSessions();
			var incumbentPlayer = UUID.randomUUID();
			var incumbentSession = UUID.randomUUID();
			sessions.bind(incumbentPlayer, incumbentSession);
			var incumbent = new SubServer(incumbentSession);
			var outside = new Player(incumbentPlayer, fixture.dimensionId(),
				centreX(fixture.first()) + FAR, centreZ(fixture.first()), true);
			long tick = tick(helper);

			var first = rounds.round(tick, true, List.of(fixture.seed()), facts(sessions, List.of(outside),
				(sessionId, unit) -> true, sessionId -> 8));

			helper.assertTrue(first.isPresent() && first.get().size() == 1,
				"a set of " + fixture.chunks().size() + " chunks must be arbitrated once, got " + first.map(List::size));
			var offer = first.get().getFirst().offer();
			helper.assertTrue(offer.unit().chunks().size() == fixture.chunks().size(),
				"the offer must carry the whole set, got " + offer.unit().chunks());
			commit(helper, ledger, offer, incumbent, tick);

			var newcomerPlayer = UUID.randomUUID();
			var newcomerSession = UUID.randomUUID();
			sessions.bind(newcomerPlayer, newcomerSession);
			var middle = fixture.chunks().get(1);
			var second = rounds.round(tick + 1, true, List.of(fixture.seed()), facts(sessions, List.of(
				new Player(newcomerPlayer, fixture.dimensionId(), centreX(middle), centreZ(middle), true), outside),
				(sessionId, unit) -> true, sessionId -> 8));

			helper.assertTrue(second.isPresent() && second.get().isEmpty(),
				"a nearer newcomer must not displace an existing owner, got " + second.map(List::size));
			for (var chunk : fixture.chunks()) {
				helper.assertTrue(ledger.ownership(fixture.dimensionId(), new ChunkPos(chunk.x(), chunk.z())).owner()
						.equals(incumbent),
					"the incumbent must keep every member of the set, lost " + chunk);
			}
			helper.succeed();
		} finally {
			clear(helper.getLevel());
		}
	}

	@GameTest
	public void aSetAtTheCapIsOfferedAsOneUnit(GameTestHelper helper) {
		try {
			var fixture = line(helper, OFFSET, 3, CASE_ROW * 8);
			var ledger = new OwnershipLedger(10);
			var rounds = new ClaimRounds(ledger, new ClaimArbiter(fixture.chunks().size(), 12), fixture.topology());
			var sessions = new OwnershipSessions();
			var player = UUID.randomUUID();
			sessions.bind(player, UUID.randomUUID());
			var middle = fixture.chunks().get(1);

			var won = rounds.round(tick(helper), true, List.of(fixture.seed()), facts(sessions, List.of(
				new Player(player, fixture.dimensionId(), centreX(middle), centreZ(middle), true)),
				(sessionId, unit) -> true, sessionId -> 8));

			helper.assertTrue(won.isPresent() && won.get().size() == 1,
				"a set of exactly the cap must be offered once, got " + won.map(List::size));
			var unit = won.get().getFirst().offer().unit();
			helper.assertTrue(unit.chunks().size() == fixture.chunks().size(),
				"the offer must carry all " + fixture.chunks().size() + " members, got " + unit.chunks());
			for (var chunk : fixture.chunks()) {
				helper.assertTrue(ledger.ownership(fixture.dimensionId(), new ChunkPos(chunk.x(), chunk.z())).owner()
						== RealServer.INSTANCE,
					"reserving must leave every member with the real server, changed " + chunk);
			}
			helper.succeed();
		} finally {
			clear(helper.getLevel());
		}
	}

	@GameTest
	public void aSetLargerThanTheCapIsNotArbitrated(GameTestHelper helper) {
		try {
			var fixture = line(helper, OFFSET, 3, CASE_ROW * 9);
			var ledger = new OwnershipLedger(10);
			var rounds = new ClaimRounds(ledger, new ClaimArbiter(fixture.chunks().size() - 1, 12), fixture.topology());
			var sessions = new OwnershipSessions();
			var player = UUID.randomUUID();
			sessions.bind(player, UUID.randomUUID());
			var middle = fixture.chunks().get(1);

			var won = rounds.round(tick(helper), true, List.of(fixture.seed()), facts(sessions, List.of(
				new Player(player, fixture.dimensionId(), centreX(middle), centreZ(middle), true)),
				(sessionId, unit) -> true, sessionId -> 8));

			helper.assertTrue(won.isPresent() && won.get().isEmpty(),
				"a set larger than the cap must claim nothing, got " + won.map(List::size));
			for (var chunk : fixture.chunks()) {
				helper.assertTrue(ledger.ownership(fixture.dimensionId(), new ChunkPos(chunk.x(), chunk.z())).owner()
						== RealServer.INSTANCE,
					"a refused set must leave every member with the real server, changed " + chunk);
			}
			helper.succeed();
		} finally {
			clear(helper.getLevel());
		}
	}

	/** The one arbiter the server builds: the configured set cap and the occupied-chunk release distance. */
	private static ClaimArbiter arbiter() {
		return new ClaimArbiter(CoWorldDefaults.REDSTONE_TAKEOVER_MAX_CHUNKS, 12);
	}

	private static LiveClaimFacts facts(OwnershipSessions sessions, List<LiveClaimFacts.Standing> standing,
										SessionReadiness readiness, LiveClaimFacts.ClaimRadius radius) {
		return new LiveClaimFacts(standing, sessions, readiness, radius, sessionId -> true);
	}

	/** A facts set whose sessions have not attested a running child, which is what a fresh session looks like. */
	private static LiveClaimFacts factsWithoutAChild(OwnershipSessions sessions, List<LiveClaimFacts.Standing> standing) {
		return new LiveClaimFacts(standing, sessions, (sessionId, unit) -> true, sessionId -> 8, sessionId -> false);
	}

	/** Walks the ledger's own handover phases, so the incumbent is committed by the same path a real attempt uses. */
	private static void commit(GameTestHelper helper, OwnershipLedger ledger, Offer offer, SubServer destination, long tick) {
		var members = offer.unit().chunks();
		var ready = new LinkedHashMap<ChunkPos, Frontier>();
		for (var member : members) {
			ready.put(member, new Frontier(0, 0));
		}
		helper.assertTrue(ledger.ready(offer, destination, new OwnershipLedger.Boundary(ready), tick),
			"the destination could not report the snapshot and catch-up installed");
		helper.assertTrue(ledger.requestStop(offer, true, tick), "the stop could not be requested");
		var finalFrontier = new LinkedHashMap<ChunkPos, Frontier>();
		var atStop = new LinkedHashMap<ChunkPos, Long>();
		for (var member : members) {
			finalFrontier.put(member, new Frontier(1, 1));
			atStop.put(member, 0L);
		}
		var stopped = new FinalState(atStop, new OwnershipLedger.Boundary(finalFrontier), UUID.randomUUID());
		helper.assertTrue(ledger.sourceStopped(offer, RealServer.INSTANCE, stopped, tick + 1),
			"the real server's final marker was refused");
		helper.assertTrue(ledger.destinationInstalled(offer, destination, stopped, tick + 1).isPresent(),
			"the destination's install confirmation did not commit the unit");
	}

	private static long tick(GameTestHelper helper) {
		return helper.getLevel().getServer().getTickCount();
	}

	private static double centreX(Chunk chunk) {
		return 16.0 * chunk.x() + 8;
	}

	private static double centreZ(Chunk chunk) {
		return 16.0 * chunk.z() + 8;
	}

	/**
	 * Every cell a fixture of the running test placed. A game test shares its world with the tests around it, so a
	 * fixture hands its plot back instead of leaving a dust line for whatever runs next in those chunks.
	 */
	private static final List<BlockPos> PLACED = new ArrayList<>();

	/** Sets one cell and remembers it, so the plot can be cleared after the verdict. */
	private static void place(GameTestHelper helper, BlockPos pos, BlockState state) {
		helper.getLevel().setBlockAndUpdate(pos, state);
		PLACED.add(pos);
	}

	/** Hands the plot back as it was found: every cell this test placed becomes air again. */
	private static void clear(Level level) {
		for (var pos : PLACED) {
			level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
		}
		PLACED.clear();
	}

	/** A tracked line of chunks with a dust line across every border, captured through the live capture path. */
	private static Fixture line(GameTestHelper helper, int offset, int count, int row) {
		PLACED.clear();
		Status last = null;
		int lastSize = 0;
		for (int location = 0; location < LOCATIONS; location++) {
			var fixture = attempt(helper, offset + location * LOCATION_STRIDE, count, row);
			last = fixture.component().status();
			lastSize = fixture.component().chunks().size();
			if (last == Status.RESOLVED && lastSize == count) {
				return fixture;
			}
		}
		throw helper.assertionException("no location gave a resolved line of " + count + " chunks, last status " + last
			+ " with " + lastSize + " chunks");
	}

	private static Fixture attempt(GameTestHelper helper, int offset, int count, int row) {
		MinecraftServer server = helper.getLevel().getServer();
		// The production gate hashes the run directory's mods root, which a game-test run does not have, so the
		// test binds the same vanilla rule set to a fixed identity instead of going through it.
		var rules = VanillaRuleRegistry.vanilla();
		var registry = rules.registry("26.3", "gametest");
		var topology = new BorderTopology(registry);
		var driver = new BorderBandCaptureDriver(topology, rules);
		var dimensionId = helper.getLevel().dimension().identifier();
		String dimension = dimensionId.toString();
		// Away from the structure itself: the framework's own blocks in a band are unknown states to the
		// vanilla rules, and an unknown cell legitimately refuses the boundary.
		var origin = helper.absolutePos(new BlockPos(offset, DUST_Y, offset + row));
		int lineZ = (origin.getZ() & ~15) + LINE_ROW;
		var first = new Chunk(origin.getX() >> 4, lineZ >> 4);
		var chunks = new ArrayList<Chunk>(count);
		for (int index = 0; index < count; index++) {
			chunks.add(new Chunk(first.x() + index, first.z()));
		}
		var last = new Chunk(first.x() + count - 1, first.z());

		// Every side of every member must be known before the component can resolve, so track the ring too.
		for (int x = first.x() - RING; x <= last.x() + RING; x++) {
			for (int z = first.z() - RING; z <= first.z() + RING; z++) {
				// A band can only be captured from a resident chunk, so load the whole ring first.
				helper.getLevel().getChunk(x, z);
				driver.observe(dimension, MIN_Y, HEIGHT, new Chunk(x, z));
			}
		}
		// A dust line straddling each border along the fixture's own row, each cell supported by stone.
		for (int index = 1; index < count; index++) {
			int borderX = (first.x() + index) * 16;
			for (int dx = -2; dx <= 1; dx++) {
				var pos = new BlockPos(borderX + dx, DUST_Y, lineZ);
				place(helper, pos.below(), Blocks.STONE.defaultBlockState());
				place(helper, pos, Blocks.REDSTONE_WIRE.defaultBlockState());
			}
		}
		// A capture can be refused on a chunk the level has not finished preparing, and a refused boundary is
		// dropped until something marks it dirty again, so capture, retry and only then judge.
		for (int attempt = 0; attempt < CAPTURE_ATTEMPTS; attempt++) {
			for (int x = first.x() - RING; x <= last.x() + RING; x++) {
				for (int z = first.z() - RING; z <= first.z() + RING; z++) {
					driver.markDirty(dimension, new Chunk(x, z));
				}
			}
			for (int pass = 0; pass < 200 && driver.queued() > 0; pass++) {
				driver.tick(server);
			}
			// The whole line has to be one resolved component. A component that resolved with fewer members is the
			// case this fixture must not accept: one border of the line has not formed yet, and stopping there is
			// what made a three-chunk line report "resolved" with two chunks joined.
			var component = topology.graph(dimension).component(first);
			if (component.status() == Status.RESOLVED && component.chunks().size() == count) {
				break;
			}
		}
		if (driver.queued() > 0) {
			throw helper.assertionException("the capture left " + driver.queued() + " bands queued");
		}
		var graph = topology.graph(dimension);
		return new Fixture(topology, dimension, dimensionId, List.copyOf(chunks), graph.component(first));
	}

	/** A tracked line of chunks and the component the live graph holds for it. */
	private record Fixture(BorderTopology topology, String dimension, Identifier dimensionId, List<Chunk> chunks,
						   RedstoneSetGraph.Component component) {
		Chunk first() {
			return chunks.getFirst();
		}

		Seed seed() {
			return new Seed(dimensionId, new ChunkPos(first().x(), first().z()));
		}
	}

	/** One standing player, as the server samples it once per round. */
	private record Player(UUID playerId, Identifier dimension, double x, double z, boolean modded)
		implements LiveClaimFacts.Standing {
	}
}
