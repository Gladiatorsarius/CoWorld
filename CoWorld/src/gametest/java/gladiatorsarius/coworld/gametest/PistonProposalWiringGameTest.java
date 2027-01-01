package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.gametest.support.GameTestCapture;
import gladiatorsarius.coworld.server.redstone.BandFacts;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Revision;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Status;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Summary;
import gladiatorsarius.coworld.server.redstone.BorderTopology;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Family;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Identity;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Reach;
import gladiatorsarius.coworld.server.redstone.VanillaPistonMoveFootprint;
import gladiatorsarius.coworld.server.redstone.capture.PistonProposalHold;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonStructureResolver;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

/**
 * A boundary a piston move holds is evaluated, once the hold releases it, with the proposal its capture carried.
 *
 * <p>docs/redstone.md keeps the piston move family out of the band-summary rules and gives it the resolved proposal
 * beside the two bands, and it keeps a boundary a pending move touches unresolved. So the evaluation that binds the
 * proposal is the one after the release: the mixin proves the footprint when the move resolves, the hold keeps the
 * boundary held and the footprint readable past it, and the capture that follows carries the layer. This drives that
 * whole path on a live level: a piston in its chunk's last column pushes east, so the move's base and head sit on
 * opposite sides of one boundary, and the family is consulted with that footprint only after the release.
 */
public final class PistonProposalWiringGameTest {
	private static final Identity RULES = new Identity("26.3", "coworld-gametest", 1);

	@GameTest
	public void aHeldBoundaryIsEvaluatedWithItsProposalAfterTheRelease(GameTestHelper helper) {
		var level = helper.getLevel();
		var target = helper.absolutePos(new BlockPos(2, 2, 2));
		var position = new ChunkPos(target.getX() >> 4, target.getZ() >> 4);
		var base = new BlockPos(position.getMaxBlockX(), target.getY(), target.getZ());
		level.setBlockAndUpdate(base, Blocks.STONE.defaultBlockState());
		level.setBlockAndUpdate(base.east(), Blocks.STONE.defaultBlockState());
		level.setBlockAndUpdate(base.east(2), Blocks.AIR.defaultBlockState());
		// The proof covers every chunk the proposal touches, so the chunk across the boundary has to be resident.
		level.getChunk(position.x() + 1, position.z());

		var outcome = new AtomicReference<String>("not run");
		GameTestCapture.atServerTail(() -> {
			// The hold is the server's process-wide instance and another case in the batch may have taken it away or
			// left entries on this boundary. This case drives the production wiring, so it starts from a hold of its
			// own and puts the server's back when it is done: what it proves must not depend on which case ran first.
			var serverHold = PistonProposalHold.installed();
			PistonProposalHold.install(new PistonProposalHold());
			try {
				var resolver = new PistonStructureResolver(level, base, Direction.EAST, true);
				if (!resolver.resolve()) {
					outcome.set("the fixture piston move did not resolve");
					return;
				}
				var dimension = level.dimension().identifier().toString();
				var here = new Chunk(position.x(), position.z());
				var east = new Chunk(position.x() + 1, position.z());
				var boundary = new Boundary(here, east);
				var proven = PistonProposalHold.proposalsFor(dimension, boundary);
				if (proven.isEmpty()) {
					outcome.set("no proven footprint reached the hold");
					return;
				}
				var footprint = proven.getFirst();
				if (!footprint.bands().containsKey(boundary)) {
					outcome.set("the proven footprint does not name the boundary the move crosses");
					return;
				}

				// The bound family records the proposal each evaluation handed it, so the test can tell the held
				// evaluation from the released one instead of only reading the status.
				var consulted = new AtomicReference<VanillaPistonMoveFootprint.Footprint>();
				var rules = new DependencyRuleRegistry(RULES, Reach.BOUNDED, Set.of(),
					Set.of(Family.PISTONS_MOVING_BLOCKS), List.of(),
					List.of((bands, proposal) -> {
						consulted.set(proposal);
						return List.of();
					}));
				var topology = new BorderTopology(rules);
				int minY = level.getMinY();
				int height = level.getHeight();
				var first = topology.observe(dimension, minY, height, here);
				var second = topology.observe(dimension, minY, height, east);

				var heldFirst = topology.accept(band(dimension, boundary, here, first, minY, height, proven));
				var heldSecond = topology.accept(band(dimension, boundary, east, second, minY, height, List.of()));
				if (heldFirst != Status.MISSING || heldSecond != Status.MISSING) {
					outcome.set("a held boundary was evaluated: " + heldFirst + "/" + heldSecond);
					return;
				}
				if (consulted.get() != null) {
					outcome.set("the bound family ran while the boundary was held");
					return;
				}

				// The release recaptures both sides; the capture of the released boundary carries the proposal,
				// which has to stay readable until that capture happens.
				var hold = PistonProposalHold.installed();
				if (hold == null) {
					outcome.set("no proposal hold is installed");
					return;
				}
				hold.advance(level.getServer().getTickCount() + PistonProposalHold.HOLD_TICKS);
				var carried = PistonProposalHold.proposalsFor(dimension, boundary);
				if (carried.isEmpty()) {
					outcome.set("the release dropped the proposal before its capture");
					return;
				}
				var rereadFirst = topology.revise(dimension, here);
				var rereadSecond = topology.revise(dimension, east);
				var released = topology.accept(band(dimension, boundary, here, rereadFirst, minY, height, carried));
				var releasedSecond = topology.accept(band(dimension, boundary, east, rereadSecond, minY, height,
					List.of()));
				if (released != Status.MISSING || releasedSecond != Status.RESOLVED) {
					outcome.set("the released boundary did not resolve: " + released + "/" + releasedSecond);
					return;
				}
				if (consulted.get() == null) {
					outcome.set("the bound family was not consulted after the release");
					return;
				}
				if (!consulted.get().bands().containsKey(boundary)) {
					outcome.set("the layer the evaluation bound names no boundary");
					return;
				}
				if (!PistonProposalHold.proposalsFor(dimension, boundary).isEmpty()) {
					outcome.set("the evaluation did not consume the layer it bound");
					return;
				}
				outcome.set("ok");
			} catch (RuntimeException failed) {
				outcome.set("failed: " + failed);
			} finally {
				PistonProposalHold.install(serverHold);
			}
		});

		helper.succeedWhen(() -> {
			helper.assertTrue("ok".equals(outcome.get()), "piston proposal: " + outcome.get());
			helper.succeed();
		});
	}

	/** One side of the boundary as a capture of it would carry it: no facts, and the layers it was given. */
	private static Summary band(String dimension, Boundary boundary, Chunk chunk, Revision revision, int minY,
			int height, List<VanillaPistonMoveFootprint.Footprint> proposals) {
		return new Summary(dimension, boundary, chunk, revision, RULES, minY, minY + height, Map.of(),
			BandFacts.NONE, proposals);
	}
}
