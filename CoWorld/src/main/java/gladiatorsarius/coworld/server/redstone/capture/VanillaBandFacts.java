package gladiatorsarius.coworld.server.redstone.capture;

import gladiatorsarius.coworld.server.redstone.BandFactSource;
import gladiatorsarius.coworld.server.redstone.BandFacts;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;
import gladiatorsarius.coworld.server.redstone.VanillaObserverRule;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.PoweredBlock;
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
import java.util.Set;
import java.util.function.Function;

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
 * <p>{@link BandFactCanary} pins this certified set and the declarations it calls against the running 26.3
 * artifact at server start. A drift refuses every band fact, so no boundary receives an answer the adapter
 * cannot still vouch for.
 *
 * <p>Block-entity cells always carry their collision shape, so a cell whose block entity opens or animates
 * is a different fact input without any block-state change. The facts themselves are still the game's own
 * answers, so the shape never has to be modelled here.
 *
 * <p>A redstone block is the one certified source whose answer is constant: it signals fifteen toward every
 * face and zero as a direct signal, from its own state alone, so it carries a signal fact per face.
 */
public final class VanillaBandFacts implements BandFactSource {
	private static final Comparator<Position> BY_YZX = Comparator.comparingInt(Position::y)
		.thenComparingInt(Position::z).thenComparingInt(Position::x);
	private static final List<BandFacts.Face> ALL_FACES = List.of(BandFacts.Face.values());
	private static final List<BandFacts.Face> DUST_FACES = List.of(BandFacts.Face.UP, BandFacts.Face.DOWN);
	/** The certified classes, and the one set {@link BandFactCanary} iterates so none can slip through. */
	private static final Set<Class<?>> CERTIFIED_CLASSES = Set.of(
		Block.class, PoweredBlock.class, RedstoneWireBlock.class, RepeaterBlock.class,
		ComparatorBlock.class, ObserverBlock.class, RedstoneTorchBlock.class,
		RedstoneWallTorchBlock.class, ShulkerBoxBlock.class);

	private final LevelChunk chunk;
	private final VanillaObserverRule.StateResolver resolver;
	private final Function<BlockPos, String> entityTypes;

	public VanillaBandFacts(LevelChunk chunk, VanillaObserverRule.StateResolver resolver) {
		this.chunk = Objects.requireNonNull(chunk);
		this.resolver = Objects.requireNonNull(resolver);
		// Plain map read, never the create-on-demand getter: a capture may not add a block entity.
		this.entityTypes = pos -> {
			var entity = this.chunk.getBlockEntities().get(pos);
			return entity == null ? null : entity.getClass().getName();
		};
	}

	@Override
	public Chunk chunk() {
		var pos = chunk.getPos();
		return new Chunk(pos.x(), pos.z());
	}

	@Override
	public List<PlannedFact> plan(Map<Position, String> states, int minY, int maxYExclusive) {
		return planVerified(BandFactCanary.certified(), states, minY, resolver);
	}

	/** A failed canary refuses the whole plan, which refuses the band instead of publishing guessed facts. */
	static List<PlannedFact> planVerified(boolean canaryPassed, Map<Position, String> states, int minY,
			VanillaObserverRule.StateResolver resolver) {
		return canaryPassed ? planFacts(states, minY, resolver) : null;
	}

	/** The plan itself, free of the resident chunk so it can be checked without a running level. */
	static List<PlannedFact> planFacts(Map<Position, String> states, int minY,
			VanillaObserverRule.StateResolver resolver) {
		var facts = new ArrayList<PlannedFact>();
		for (var cell : states.keySet().stream().sorted(BY_YZX).toList()) {
			var state = resolver.resolve(states.get(cell));
			if (state == null || !certified(state)) continue;
			facts.add(PlannedFact.of(new BandFacts.Fact(BandFacts.Query.CONDUCTOR, cell, cell, null)));
			for (var face : BandFacts.Face.values()) {
				facts.add(PlannedFact.of(new BandFacts.Fact(BandFacts.Query.SUPPORT, cell, cell, face)));
			}
			for (var face : signalFaces(state)) {
				facts.add(PlannedFact.of(new BandFacts.Fact(BandFacts.Query.SIGNAL, cell, cell, face)));
				facts.add(PlannedFact.of(new BandFacts.Fact(BandFacts.Query.DIRECT_SIGNAL, cell, cell, face)));
			}
			// The shape check reads the state above a dust cell and asks it about the dust's own position.
			// BandFactCanary pins the UP step and the UP/DOWN opposition this below-cell key relies on.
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
		return read(chunk, fact);
	}

	/** The read path itself, so the canary and tests can drive it through any in-band block getter. */
	static BandFacts.Answer read(BlockGetter getter, BandFacts.Fact fact) {
		var state = getter.getBlockState(at(fact.state()));
		var query = at(fact.queryPosition());
		return switch (fact.query()) {
			case CONDUCTOR -> BandFacts.Answer.flag(state.isRedstoneConductor(getter, query));
			case SUPPORT -> BandFacts.Answer.flag(state.isFaceSturdy(getter, query, fact.face().direction()));
			case SIGNAL -> signal(state.getSignal(getter, query, fact.face().direction()));
			case DIRECT_SIGNAL -> signal(state.getDirectSignal(getter, query, fact.face().direction()));
		};
	}

	@Override
	public BandFacts.BlockEntityShape blockEntity(Position position) {
		return blockEntity(chunk, position, entityTypes);
	}

	/** The shape read itself, so tests can drive it through any in-band block getter and entity lookup. */
	static BandFacts.BlockEntityShape blockEntity(BlockGetter getter, Position position,
			Function<BlockPos, String> entityType) {
		var at = at(position);
		var state = getter.getBlockState(at);
		if (!state.hasBlockEntity()) return null;
		var type = entityType.apply(at);
		if (type == null) throw new BandFactSource.UnreadableFacts("block entity not materialised");
		var collision = state.getCollisionShape(getter, at);
		// A block entity can have no collision box at all: a sign or a banner is the everyday case. Asking an empty
		// shape for its bounds throws, so the emptiness is encoded as the fact rather than refused, which keeps a
		// band that merely contains such a cell readable instead of refusing it forever.
		if (collision.isEmpty()) {
			if (state.is(Blocks.MOVING_PISTON)) {
				// A moving piston answers its shape from the block it carries, which the fact key does not name, so
				// "empty" would collapse every moving piston into one input. Vanilla reaches this on its own too: the
				// moving-piston block returns an empty shape when the block entity at the cell is absent or of another
				// type, so the emptiness cannot be attributed to the block the piston carries. A pushed block with an
				// empty collision box would be a modded pushable block, since vanilla refuses to push block entities.
				// Refuse it instead: the boundary is
				// refused for the few ticks a piston moves, and the piston hook already holds it until the move ends.
				throw new BandFactSource.UnreadableFacts("moving piston without a collision shape");
			}
			return new BandFacts.BlockEntityShape(type, BandFacts.BlockEntityShape.EMPTY);
		}
		return new BandFacts.BlockEntityShape(type, shape(collision.bounds()));
	}

	private static boolean isWire(String token, VanillaObserverRule.StateResolver resolver) {
		if (token == null) return false;
		var state = resolver.resolve(token);
		return state != null && state.is(Blocks.REDSTONE_WIRE);
	}

	/**
	 * The certified set, not an allow-list of what a boundary may contain: everything else keeps its facts
	 * absent, which refuses. Families extend this set only with blocks whose four predicates they inspected;
	 * {@link BandFactCanary} iterates this same set, so a class added here without a canary sample drifts.
	 */
	static Set<Class<?>> certifiedClasses() {
		return CERTIFIED_CLASSES;
	}

	static boolean certified(BlockState state) {
		return CERTIFIED_CLASSES.contains(state.getBlock().getClass());
	}

	/** Whether a certified cell plans any signal fact at all. */
	static boolean signals(BlockState state) {
		return !signalFaces(state).isEmpty();
	}

	/**
	 * The faces whose signal answer the fact alone can prove in 26.3. A dust cell answers {@code UP} with its
	 * power and {@code DOWN} with zero without walking its connections; its horizontal faces call the
	 * connection state, which reads cells outside the fact. A comparator's output reads block-entity state
	 * that the fact key does not carry. Both stay absent, so a boundary that needs them refuses instead of
	 * receiving an answer from reads the fact never named. A redstone block answers from its own state alone,
	 * so every face is provable.
	 */
	static List<BandFacts.Face> signalFaces(BlockState state) {
		var type = state.getBlock().getClass();
		if (type == RedstoneWireBlock.class) return DUST_FACES;
		if (type == PoweredBlock.class || type == RepeaterBlock.class || type == ObserverBlock.class
			|| type == RedstoneTorchBlock.class || type == RedstoneWallTorchBlock.class) return ALL_FACES;
		return List.of();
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
