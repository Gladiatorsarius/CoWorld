package gladiatorsarius.coworld.server.redstone.capture;

import gladiatorsarius.coworld.server.redstone.BandFactSource;
import gladiatorsarius.coworld.server.redstone.BandFacts;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;
import gladiatorsarius.coworld.server.redstone.VanillaObserverRule;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.RepeaterBlock;
import net.minecraft.world.level.block.RedstoneWallTorchBlock;
import net.minecraft.world.level.block.RedstoneTorchBlock;
import net.minecraft.world.level.block.RedstoneWireBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Partial Minecraft 26.3 band facts: support, conductor and per-face signal answers for cells whose block
 * this adapter has certified, plus the canonical collision shape of every cell that has a block entity.
 *
 * <p>Certification is what makes containment provable. The certified blocks answer these four predicates
 * from the state they are called on, the state at the query position and, for a shape that comes from a
 * block entity, the block entity at the query position. Every one of those cells is validated to lie in
 * the resident chunk's two band columns before the predicate runs, and the predicates are evaluated against
 * that resident chunk, never the level, so no read can load, alias or reach a neighbouring chunk. Any other
 * block keeps no facts at all: its boundary stays unresolved instead of receiving an optimistic answer.
 *
 * <p>This certified set is unpinned: its predicate behaviour was inspected once in the 26.3 bundle and is
 * not re-verified by a startup accessor or canary, so re-verify it per game version (S4 follow-up).
 *
 * <p>Block-entity cells always carry their collision shape, so a cell whose block entity opens or animates
 * is a different fact input without any block-state change. The facts themselves are still the game's own
 * answers, so the shape never has to be modelled here.
 */
public final class VanillaBandFacts implements BandFactSource {
	private static final Comparator<Position> BY_YZX = Comparator.comparingInt(Position::y)
		.thenComparingInt(Position::z).thenComparingInt(Position::x);

	private final LevelChunk chunk;
	private final VanillaObserverRule.StateResolver resolver;

	public VanillaBandFacts(LevelChunk chunk, VanillaObserverRule.StateResolver resolver) {
		this.chunk = Objects.requireNonNull(chunk);
		this.resolver = Objects.requireNonNull(resolver);
	}

	@Override
	public Chunk chunk() {
		var pos = chunk.getPos();
		return new Chunk(pos.x(), pos.z());
	}

	@Override
	public List<PlannedFact> plan(Map<Position, String> states, int minY, int maxYExclusive) {
		return planFacts(states, minY, resolver);
	}

	/** The plan itself, free of the resident chunk so it can be checked without a running level. */
	public static List<PlannedFact> planFacts(Map<Position, String> states, int minY,
			VanillaObserverRule.StateResolver resolver) {
		var facts = new ArrayList<PlannedFact>();
		for (var cell : states.keySet().stream().sorted(BY_YZX).toList()) {
			var state = resolver.resolve(states.get(cell));
			if (state == null || !certified(state)) continue;
			facts.add(PlannedFact.of(new BandFacts.Fact(BandFacts.Query.CONDUCTOR, cell, cell, null)));
			for (var face : BandFacts.Face.values()) {
				facts.add(PlannedFact.of(new BandFacts.Fact(BandFacts.Query.SUPPORT, cell, cell, face)));
			}
			if (signals(state)) {
				for (var face : BandFacts.Face.values()) {
					facts.add(PlannedFact.of(new BandFacts.Fact(BandFacts.Query.SIGNAL, cell, cell, face)));
					facts.add(PlannedFact.of(new BandFacts.Fact(BandFacts.Query.DIRECT_SIGNAL, cell, cell, face)));
				}
			}
			// The shape check reads the state above a dust cell and asks it about the dust's own position.
			// Inspected in the 26.3 bundle by the lane 9 analysis; re-verify with the S4 canary.
			if (cell.y() > minY && isWire(states.get(new Position(cell.x(), cell.y() - 1, cell.z())), resolver)) {
				var below = new Position(cell.x(), cell.y() - 1, cell.z());
				facts.add(PlannedFact.of(new BandFacts.Fact(BandFacts.Query.CONDUCTOR, cell, below, null)));
				facts.add(PlannedFact.of(new BandFacts.Fact(BandFacts.Query.SUPPORT, cell, below, BandFacts.Face.UP)));
			}
		}
		return List.copyOf(facts);
	}

	@Override
	public BandFacts.Answer read(BandFacts.Fact fact) {
		var state = chunk.getBlockState(at(fact.state()));
		var query = at(fact.queryPosition());
		return switch (fact.query()) {
			case CONDUCTOR -> BandFacts.Answer.flag(state.isRedstoneConductor(chunk, query));
			case SUPPORT -> BandFacts.Answer.flag(state.isFaceSturdy(chunk, query, fact.face().direction()));
			case SIGNAL -> signal(state.getSignal(chunk, query, fact.face().direction()));
			case DIRECT_SIGNAL -> signal(state.getDirectSignal(chunk, query, fact.face().direction()));
		};
	}

	@Override
	public BandFacts.BlockEntityShape blockEntity(Position position) {
		var at = at(position);
		var state = chunk.getBlockState(at);
		if (!state.hasBlockEntity()) return null;
		// Plain map read, never the create-on-demand getter: a capture may not add a block entity.
		var entity = chunk.getBlockEntities().get(at);
		if (entity == null) throw new BandFactSource.UnreadableFacts("block entity not materialised");
		return new BandFacts.BlockEntityShape(entity.getClass().getName(), shape(state.getCollisionShape(chunk, at).bounds()));
	}

	private static boolean isWire(String token, VanillaObserverRule.StateResolver resolver) {
		if (token == null) return false;
		var state = resolver.resolve(token);
		return state != null && state.is(Blocks.REDSTONE_WIRE);
	}

	/**
	 * The certified set, not an allow-list of what a boundary may contain: everything else keeps its facts
	 * absent, which refuses. Families extend this set only with blocks whose four predicates they inspected.
	 */
	private static boolean certified(BlockState state) {
		var type = state.getBlock().getClass();
		return type == Block.class || type == RedstoneWireBlock.class || type == RepeaterBlock.class
			|| type == ComparatorBlock.class || type == ObserverBlock.class || type == RedstoneTorchBlock.class
			|| type == RedstoneWallTorchBlock.class || type == ShulkerBoxBlock.class;
	}

	/** Certified blocks that are potential signal sources; planned by class so a false report cannot hide one. */
	private static boolean signals(BlockState state) {
		var type = state.getBlock().getClass();
		return type == RedstoneWireBlock.class || type == RepeaterBlock.class || type == ComparatorBlock.class
			|| type == ObserverBlock.class || type == RedstoneTorchBlock.class
			|| type == RedstoneWallTorchBlock.class;
	}

	private static BandFacts.Answer signal(int value) {
		return value < 0 || value > 15 ? BandFacts.Answer.unknown() : BandFacts.Answer.level(value);
	}

	// Four decimals is finer than any vanilla collision box step and stays a stable canonical string.
	private static String shape(AABB bounds) {
		return String.format(Locale.ROOT, "%.4f,%.4f,%.4f,%.4f,%.4f,%.4f",
			bounds.minX, bounds.minY, bounds.minZ, bounds.maxX, bounds.maxY, bounds.maxZ);
	}

	private static BlockPos at(Position position) {
		return new BlockPos(position.x(), position.y(), position.z());
	}
}
