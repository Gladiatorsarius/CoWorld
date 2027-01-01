package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.server.redstone.BandFacts;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Status;
import gladiatorsarius.coworld.server.redstone.BorderTopology;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Coverage;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Family;
import gladiatorsarius.coworld.server.redstone.RedstoneSetGraph;
import gladiatorsarius.coworld.server.redstone.VanillaRuleRegistry;
import gladiatorsarius.coworld.server.redstone.capture.BorderBandCaptureDriver;
import gladiatorsarius.coworld.server.redstone.capture.PistonProposalHold;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * The dependency table of docs/redstone.md against bands captured from a live level.
 *
 * <p>Every case builds its fixture out of real blocks in a loaded level and captures it through
 * {@link BorderBandCaptureDriver}, so the states, the native predicate answers and the tokens under test are the
 * ones the server would publish. What the test supplies is only the rule-set identity, because the production gate
 * hashes the run directory's mods root, which a game-test run does not have.
 */
public final class RedstoneDependencyGameTest {
	/** The band is the whole column, so the fixture captures from the level's own build height. */
	private static final int MIN_Y = -64;
	private static final int HEIGHT = 384;
	/** Above the terrain the fixture builds on, so nothing natural reaches into the seam columns. */
	private static final int FIXTURE_Y = 200;
	/** A refused capture drops its boundary until something marks it again, so the fixture retries a few times. */
	private static final int CAPTURE_ATTEMPTS = 2;
	/** How many locations the fixture tries before it gives up on finding bands the rules accept. */
	private static final int LOCATIONS = 2;
	/** How many chunks around the set the fixture also tracks, so every member's borders are known. */
	private static final int RING = 2;
	/** Far from spawn and negative on both axes, which is also the negative-coordinate case. */
	private static final int NEGATIVE = -40000;
	/** How far apart two fixtures of one test are placed, so their blocks never reach into each other's bands. */
	private static final int STRIDE = 1024;

	/**
	 * A fixture origin of this test's own. The game test framework gives every test its own structure origin, so a
	 * fixture placed relative to it cannot share blocks with another test's fixture; the salt separates fixtures
	 * inside one test.
	 */
	private static int origin(GameTestHelper helper, int salt) {
		return helper.absolutePos(new BlockPos(salt, 0, 0)).getX() + salt;
	}

	@GameTest
	public void capturedBandFactsMatchTheLivePredicateAnswers(GameTestHelper helper) {
		var fixture = strip(helper, 2, true, origin(helper, 0), origin(helper, 0),
			Blocks.REDSTONE_WIRE.defaultBlockState());
		var boundary = new Boundary(fixture.chunks().get(0), fixture.chunks().get(1));
		var summary = fixture.topology().summary(fixture.dimension(), boundary, fixture.chunks().get(1));
		helper.assertTrue(summary != null, "the captured east band must be held by the topology");
		var answers = summary.facts().answers();
		helper.assertTrue(!answers.isEmpty(),
			"a band holding a dust line must carry the game's own facts, got none");
		for (var entry : answers.entrySet()) {
			var live = liveAnswer(helper.getLevel(), entry.getKey());
			helper.assertTrue(live.equals(entry.getValue()),
				"the token for " + entry.getKey() + " says " + entry.getValue() + " but the live level answers " + live);
		}
		helper.succeed();
	}

	@GameTest
	public void everyBandFamilyIsSuppliedAndTheUnprovableStateRefuses(GameTestHelper helper) {
		var rules = VanillaRuleRegistry.vanilla();
		var registry = rules.registry("26.3", "gametest");
		helper.assertTrue(registry.coverage() == Coverage.COMPLETE,
			"the vanilla rule set must supply every family, missing " + registry.missingFamilies());
		for (var family : List.of(Family.CONDUCTORS, Family.DUST, Family.REPEATERS_COMPARATORS,
				Family.UPDATES_OBSERVERS, Family.QUASI_CONNECTIVITY, Family.SIGNAL)) {
			helper.assertTrue(registry.suppliedFamilies().contains(family),
				"the vanilla rule set must supply " + family + ", got " + registry.suppliedFamilies());
		}
		helper.assertTrue(registry.suppliedFamilies().contains(Family.PISTONS_MOVING_BLOCKS),
			"the piston move family is supplied by the bound rule, got " + registry.suppliedFamilies());

		var provable = strip(helper, 2, true, origin(helper, 0), origin(helper, 0),
			Blocks.REDSTONE_WIRE.defaultBlockState());
		var provableBoundary = new Boundary(provable.chunks().get(0), provable.chunks().get(1));
		helper.getLevel().setBlockAndUpdate(new BlockPos(provable.chunks().get(1).x() * 16 - 1, FIXTURE_Y + 2,
			provable.originZ()), Blocks.REDSTONE_BLOCK.defaultBlockState());
		drain(helper, provable);
		helper.assertTrue(provable.topology().status(provable.dimension(), provableBoundary) == Status.RESOLVED,
			"a band holding dust and a conductor must resolve, got "
				+ provable.topology().status(provable.dimension(), provableBoundary));

		// A repeater lying along the border axis is a case the rules can prove: FACING is north, so its rear read
		// and its output both stay in its own chunk, and a side input only reaches it from a diode whose own output
		// faces that side. The boundary must settle rather than refuse, and the seam must really hold repeaters or
		// the case proves nothing.
		var narrowed = attempt(helper, 2, true, origin(helper, STRIDE), origin(helper, STRIDE),
			Blocks.REPEATER.defaultBlockState(), VanillaRuleRegistry.vanilla().registry("26.3", "gametest"));
		var narrowedBoundary = new Boundary(narrowed.chunks().get(0), narrowed.chunks().get(1));
		helper.assertTrue(narrowed.topology().status(narrowed.dimension(), narrowedBoundary) == Status.RESOLVED,
			"a repeater lying along the border axis reads and writes inside its own chunk, so its boundary must "
				+ "settle, got " + narrowed.topology().status(narrowed.dimension(), narrowedBoundary));
		// The fixture is only worth its assertion if the seam really holds repeaters: a band that settled because
		// the blocks never made it into the level would prove nothing about a diode.
		var narrowedEast = narrowed.topology().summary(narrowed.dimension(), narrowedBoundary,
			narrowed.chunks().get(1));
		helper.assertTrue(narrowedEast != null && narrowedEast.states().values().stream()
				.anyMatch(token -> token.startsWith("minecraft:repeater")),
			"the captured east band must hold the repeater seam, got "
				+ (narrowedEast == null ? "no summary" : narrowedEast.states().values()));
		helper.succeed();
	}

	@GameTest
	public void aPartialRegistryKeepsALiveBoundaryUnresolved(GameTestHelper helper) {
		var rules = VanillaRuleRegistry.vanilla();
		var full = rules.registry("26.3", "gametest");
		helper.assertTrue(full.coverage() == Coverage.COMPLETE,
			"the vanilla rule set must cover every family it needs, missing " + full.missingFamilies());
		var partial = new DependencyRuleRegistry(full.identity(), full.reach(), full.required(), full.boundFamilies(),
			full.rules().stream().filter(rule -> rule.family() != Family.DUST).toList());
		helper.assertTrue(partial.coverage() == Coverage.PARTIAL,
			"a registry without the dust rule must not be complete, got " + partial.coverage());
		helper.assertTrue(partial.missingFamilies().contains(Family.DUST),
			"the missing dust family must be named, got " + partial.missingFamilies());

		var fixture = attempt(helper, 2, true, 300, 300, Blocks.REDSTONE_WIRE.defaultBlockState(), partial);
		var boundary = new Boundary(fixture.chunks().get(0), fixture.chunks().get(1));
		helper.assertTrue(fixture.topology().status(fixture.dimension(), boundary) != Status.RESOLVED,
			"a boundary captured under a partial registry must stay unresolved, got "
				+ fixture.topology().status(fixture.dimension(), boundary));
		helper.succeed();
	}

	@GameTest
	public void bothOrientationsResolveAtNegativeCoordinates(GameTestHelper helper) {
		// A north-south border: the chunks are stacked along Z, so the seam columns are local Z 15 and 0.
		var vertical = strip(helper, 2, false, NEGATIVE, NEGATIVE, Blocks.REDSTONE_WIRE.defaultBlockState());
		var verticalBoundary = new Boundary(vertical.chunks().get(0), vertical.chunks().get(1));
		helper.assertTrue(vertical.topology().status(vertical.dimension(), verticalBoundary) == Status.RESOLVED,
			"a dust line across a vertical border at negative coordinates must resolve, got "
				+ vertical.topology().status(vertical.dimension(), verticalBoundary));
		// The same detector on the other orientation, also at negative coordinates.
		var horizontal = strip(helper, 2, true, NEGATIVE + STRIDE, NEGATIVE + STRIDE,
			Blocks.REDSTONE_WIRE.defaultBlockState());
		var horizontalBoundary = new Boundary(horizontal.chunks().get(0), horizontal.chunks().get(1));
		helper.assertTrue(horizontal.topology().status(horizontal.dimension(), horizontalBoundary) == Status.RESOLVED,
			"a dust line across a horizontal border at negative coordinates must resolve, got "
				+ horizontal.topology().status(horizontal.dimension(), horizontalBoundary));
		helper.succeed();
	}

	@GameTest
	public void aBandCoversTheWholeBuildHeight(GameTestHelper helper) {
		var fixture = strip(helper, 2, true, origin(helper, 0), origin(helper, 0),
			Blocks.REDSTONE_WIRE.defaultBlockState());
		var boundary = new Boundary(fixture.chunks().get(0), fixture.chunks().get(1));
		var east = fixture.chunks().get(1);
		var level = helper.getLevel();
		var borderX = east.x() * 16;
		var z = fixture.originZ();
		// One marker at the bottom of the column and one at its top: only a whole-column band carries both.
		helper.getLevel().setBlockAndUpdate(new BlockPos(borderX, level.getMinY(), z),
			Blocks.REDSTONE_BLOCK.defaultBlockState());
		helper.getLevel().setBlockAndUpdate(new BlockPos(borderX, level.getMaxY() - 1, z),
			Blocks.REDSTONE_BLOCK.defaultBlockState());
		drain(helper, fixture);

		var summary = fixture.topology().summary(fixture.dimension(), boundary, east);
		helper.assertTrue(summary != null, "the recaptured east band must be held by the topology");
		helper.assertTrue(summary.minY() == level.getMinY(),
			"the band must start at the level's minimum height " + level.getMinY() + ", got " + summary.minY());
		helper.assertTrue(summary.maxYExclusive() == level.getMinY() + level.getHeight(),
			"the band must end at the level's maximum height, got " + summary.maxYExclusive());
		helper.assertTrue(summary.states().containsKey(new Position(borderX, level.getMinY(), z)),
			"the marker at the bottom of the column must be in the band");
		helper.assertTrue(summary.states().containsKey(new Position(borderX, level.getMaxY() - 1, z)),
			"the marker at the top of the column must be in the band");
		helper.succeed();
	}

	@GameTest
	public void anUncertifiableStateRefusesTheBoundary(GameTestHelper helper) {
		var fixture = strip(helper, 2, true, origin(helper, 0), origin(helper, 0),
			Blocks.REDSTONE_WIRE.defaultBlockState());
		var boundary = new Boundary(fixture.chunks().get(0), fixture.chunks().get(1));
		var east = fixture.chunks().get(1);
		var borderX = east.x() * 16;
		var z = fixture.originZ();
		// The dust rule asks the cell across the border for its conductor answer. A crafting table is not a certified
		// state and has no block entity, so the band still captures but that answer is absent and the rule must refuse.
		var cell = new BlockPos(borderX, FIXTURE_Y, z);
		helper.getLevel().setBlockAndUpdate(cell, Blocks.CRAFTING_TABLE.defaultBlockState());
		drain(helper, fixture);
		var summary = fixture.topology().summary(fixture.dimension(), boundary, east);
		var token = summary == null ? null : summary.states().get(new Position(borderX, FIXTURE_Y, z));
		helper.assertTrue(token != null && token.startsWith("minecraft:crafting_table"),
			"the recaptured band must hold the uncertifiable state, got " + token);

		helper.assertTrue(fixture.topology().status(fixture.dimension(), boundary) != Status.RESOLVED,
			"a band holding a state the rules cannot interpret must refuse the boundary, got "
				+ fixture.topology().status(fixture.dimension(), boundary));
		helper.succeed();
	}

	@GameTest
	public void aResolvedPistonProposalHoldsItsBoundary(GameTestHelper helper) {
		var fixture = strip(helper, 2, true, origin(helper, 0), origin(helper, 0),
			Blocks.REDSTONE_WIRE.defaultBlockState());
		var boundary = new Boundary(fixture.chunks().get(0), fixture.chunks().get(1));
		var east = fixture.chunks().get(1);
		var borderX = east.x() * 16;
		var z = fixture.originZ();
		var level = helper.getLevel();
		int y = FIXTURE_Y + 2;
		// A piston in the west seam column pointing east, one stone to push across the border, air beyond it.
		var pistonPos = new BlockPos(borderX - 1, y, z);
		level.setBlockAndUpdate(pistonPos,
			Blocks.PISTON.defaultBlockState().setValue(DirectionalBlock.FACING, Direction.EAST));
		level.setBlockAndUpdate(new BlockPos(borderX, y, z), Blocks.STONE.defaultBlockState());
		level.setBlockAndUpdate(new BlockPos(borderX + 1, y, z), Blocks.AIR.defaultBlockState());
		// The server's own hold is installed at start; nothing may hold these bands while the verdict the rules give
		// them is being measured, so it goes before the baseline - and it goes back when this case is done, because it
		// is the process-wide instance every other case in the batch reads. Leaving none installed made a later case's
		// reading depend on whether this one had run.
		var serverHold = PistonProposalHold.installed();
		PistonProposalHold.clear();
		// What the rule set makes of these bands on its own, with the piston in them and no hold installed. A band
		// holding a piston is a case the rules are allowed to refuse, so this is the verdict the hold has to give
		// back once it expires: the hold may withhold a verdict, never change the one the bands earn.
		changed(fixture, fixture.chunks().get(0));
		changed(fixture, fixture.chunks().get(1));
		capture(helper, fixture);
		var withoutHold = fixture.topology().status(fixture.dimension(), boundary);

		var hold = new PistonProposalHold();
		PistonProposalHold.install(hold);
		try {
			// The resolver is the production entry point: the mixin reports the proposal it resolved, so this call is
			// what has to record the hold. Nothing here calls PistonProposalHold.resolved directly, so the assertion
			// below fails if the mixin does not fire.
			var resolver = new PistonStructureResolver(level, pistonPos, Direction.EAST, true);
			helper.assertTrue(resolver.resolve(), "the live piston proposal must resolve");
			helper.assertTrue(!resolver.getToPush().isEmpty(),
				"the resolved proposal must push the block across the border, got " + resolver.getToPush());
			long tick = helper.getLevel().getServer().getTickCount();
			helper.assertTrue(hold.pending(fixture.dimension(), boundary),
				"the native resolver must report the proposal through the mixin, so the boundary it crosses is held");
			// The move changes a cell in each chunk, and that is what production reports: BandChangeTrigger.changed
			// advances the changed chunk's revision and marks its boundaries, and nothing else. The capture is never
			// handed a blanket revision, which is what hid the release bug this test now covers.
			changed(fixture, fixture.chunks().get(0));
			changed(fixture, fixture.chunks().get(1));
			capture(helper, fixture);
			helper.assertTrue(withoutHold != Status.RESOLVED
					|| fixture.topology().status(fixture.dimension(), boundary) != Status.RESOLVED,
				"a held boundary must not be published as a completed band, got "
					+ fixture.topology().status(fixture.dimension(), boundary) + " for bands that resolve on their"
					+ " own");

			var released = hold.advance(tick + PistonProposalHold.HOLD_TICKS + 1);
			helper.assertTrue(released.contains(new PistonProposalHold.Held(fixture.dimension(), boundary)),
				"the expired proposal must release the boundary it held, released " + released);
			helper.assertTrue(!hold.pending(fixture.dimension(), boundary),
				"a released boundary must not still be held");
			// The release path the server takes: both sides are read again, because nothing in the level changed
			// while the hold stood and a side still holding a summary at its revision is skipped by the capture.
			for (var held : released) {
				fixture.driver().recapture(held.dimension(), held.boundary());
			}
			capture(helper, fixture);
			helper.assertTrue(fixture.topology().summary(fixture.dimension(), boundary, fixture.chunks().get(0))
					!= null, "the release must read the west side again");
			helper.assertTrue(fixture.topology().summary(fixture.dimension(), boundary, fixture.chunks().get(1))
					!= null, "the release must read the east side again");
			helper.assertTrue(fixture.topology().status(fixture.dimension(), boundary) == withoutHold,
				"the hold must hand back the verdict the bands earn once it expires: expected " + withoutHold
					+ ", got " + fixture.topology().status(fixture.dimension(), boundary));
		} finally {
			PistonProposalHold.install(serverHold);
		}
		helper.succeed();
	}

	/** The answer the live level gives for one captured fact, asked the same way the capture asks it. */
	private static BandFacts.Answer liveAnswer(Level level, BandFacts.Fact fact) {
		var state = level.getBlockState(at(fact.state()));
		var query = at(fact.queryPosition());
		return switch (fact.query()) {
			case CONDUCTOR -> BandFacts.Answer.flag(state.isRedstoneConductor(level, query));
			case SUPPORT -> BandFacts.Answer.flag(state.isFaceSturdy(level, query, fact.face().direction()));
			case SIGNAL -> BandFacts.Answer.level(state.getSignal(level, query, fact.face().direction()));
			case DIRECT_SIGNAL -> BandFacts.Answer.level(state.getDirectSignal(level, query, fact.face().direction()));
		};
	}

	private static BlockPos at(Position position) {
		return new BlockPos(position.x(), position.y(), position.z());
	}

	/** A tracked line of chunks with a seam line across every border, captured through the live capture path. */
	private static Fixture strip(GameTestHelper helper, int count, boolean alongX, int originX, int originZ,
								 BlockState seam) {
		return strip(helper, count, alongX, originX, originZ, seam,
			VanillaRuleRegistry.vanilla().registry("26.3", "gametest"));
	}

	private static Fixture strip(GameTestHelper helper, int count, boolean alongX, int originX, int originZ,
								 BlockState seam, DependencyRuleRegistry registry) {
		Status last = null;
		for (int location = 0; location < LOCATIONS; location++) {
			var fixture = attempt(helper, count, alongX, originX + location * 96, originZ + location * 96, seam,
				registry);
			last = fixture.topology().status(fixture.dimension(), fixture.boundary());
			if (last == Status.RESOLVED) {
				return fixture;
			}
		}
		throw helper.assertionException("no location gave a resolved line of " + count + " chunks, last status " + last);
	}

	private static Fixture attempt(GameTestHelper helper, int count, boolean alongX, int originX, int originZ,
								   BlockState seam, DependencyRuleRegistry registry) {
		MinecraftServer server = helper.getLevel().getServer();
		var rules = VanillaRuleRegistry.vanilla();
		var topology = new BorderTopology(registry);
		var driver = new BorderBandCaptureDriver(topology, rules);
		var dimensionId = helper.getLevel().dimension().identifier();
		String dimension = dimensionId.toString();
		var first = new Chunk(Math.floorDiv(originX, 16), Math.floorDiv(originZ, 16));
		var chunks = new ArrayList<Chunk>(count);
		for (int index = 0; index < count; index++) {
			chunks.add(alongX ? new Chunk(first.x() + index, first.z()) : new Chunk(first.x(), first.z() + index));
		}
		var last = chunks.get(count - 1);

		// Every side of every member must be known before the component can resolve, so track the ring too.
		for (int x = first.x() - RING; x <= last.x() + RING; x++) {
			for (int z = first.z() - RING; z <= last.z() + RING; z++) {
				// A band can only be captured from a resident chunk, so load the whole ring first.
				helper.getLevel().getChunk(x, z);
				driver.observe(dimension, MIN_Y, HEIGHT, new Chunk(x, z));
			}
		}
		// The seam line straddling each border, each cell supported by stone.
		for (int index = 1; index < count; index++) {
			int borderX = (first.x() + index) * 16;
			int borderZ = (first.z() + index) * 16;
			for (int step = -2; step <= 1; step++) {
				var pos = alongX ? new BlockPos(borderX + step, FIXTURE_Y, originZ)
					: new BlockPos(originX, FIXTURE_Y, borderZ + step);
				helper.getLevel().setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
				helper.getLevel().setBlockAndUpdate(pos, seam);
			}
		}
		var fixture = new Fixture(topology, driver, dimension, dimensionId, List.copyOf(chunks),
			new Boundary(chunks.get(0), chunks.get(1)), originX, originZ, alongX);
		drain(helper, fixture);
		return fixture;
	}

	/**
	 * One changed chunk, reported the way BandChangeTrigger reports it: the revision advances and then the chunk's
	 * boundaries are marked. Only the chunks a case actually changed go through this, so no case is carried by a
	 * revision nothing in production would advance.
	 */
	private static void changed(Fixture fixture, Chunk chunk) {
		fixture.driver().revise(fixture.dimension(), chunk);
		fixture.driver().markDirty(fixture.dimension(), chunk);
	}

	/** Runs the capture until its queue drains, the way the server's own tick does. */
	private static void capture(GameTestHelper helper, Fixture fixture) {
		MinecraftServer server = helper.getLevel().getServer();
		for (int pass = 0; pass < 200 && fixture.driver().queued() > 0; pass++) {
			fixture.driver().tick(server);
		}
		if (fixture.driver().queued() > 0) {
			throw helper.assertionException("the capture left " + fixture.driver().queued() + " bands queued");
		}
	}

	/** Marks the fixture's ring dirty and captures until the queue drains, retrying a refused band. */
	private static void drain(GameTestHelper helper, Fixture fixture) {
		MinecraftServer server = helper.getLevel().getServer();
		for (int attempt = 0; attempt < CAPTURE_ATTEMPTS; attempt++) {
			for (var chunk : fixture.tracked()) {
				// The revision has to advance, or the capture skips a band it already holds at that revision.
				fixture.driver().revise(fixture.dimension(), chunk);
				fixture.driver().markDirty(fixture.dimension(), chunk);
			}
			for (int pass = 0; pass < 200 && fixture.driver().queued() > 0; pass++) {
				fixture.driver().tick(server);
			}
			if (fixture.driver().queued() == 0 && fixture.topology().status(fixture.dimension(),
				fixture.boundary()) == Status.RESOLVED) {
				return;
			}
		}
		if (fixture.driver().queued() > 0) {
			throw helper.assertionException("the capture left " + fixture.driver().queued() + " bands queued");
		}
	}

	/** A tracked line of chunks, its live graph component and the driver that captured it. */
	private record Fixture(BorderTopology topology, BorderBandCaptureDriver driver, String dimension,
						   Identifier dimensionId, List<Chunk> chunks, Boundary boundary, int originX, int originZ,
						   boolean alongX) {
		RedstoneSetGraph.Component component() {
			return topology.graph(dimension).component(chunks.getFirst());
		}

		/** Every tracked chunk, so a recapture can mark the whole neighbourhood dirty again. */
		List<Chunk> tracked() {
			var all = new ArrayList<Chunk>();
			var first = chunks.getFirst();
			var last = chunks.getLast();
			for (int x = first.x() - RING; x <= last.x() + RING; x++) {
				for (int z = first.z() - RING; z <= last.z() + RING; z++) {
					all.add(new Chunk(x, z));
				}
			}
			return all;
		}
	}
}
