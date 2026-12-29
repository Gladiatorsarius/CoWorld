package gladiatorsarius.coworld.server.redstone.capture;

import gladiatorsarius.coworld.server.log.CoWorldLog;
import gladiatorsarius.coworld.server.redstone.BandFactSource.PlannedFact;
import gladiatorsarius.coworld.server.redstone.BandFacts;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.PoweredBlock;
import net.minecraft.world.level.block.RedstoneTorchBlock;
import net.minecraft.world.level.block.RedstoneWallTorchBlock;
import net.minecraft.world.level.block.RedstoneWireBlock;
import net.minecraft.world.level.block.RepeaterBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Startup pin for the certified band-fact set, per redstone.md. The facts are the game's own answers, so
 * the adapter has to prove that the members it calls are still the ones it inspected in the pinned 26.3
 * artifact: the predicate, shape and block-entity declarations it uses, the {@code Direction.UP}/{@code DOWN}
 * step and opposite relation that the below-cell shape check and the directed-signal facts rely on, the
 * certified and source class sets, the plan's narrowings, and the documented answers for known air, a dust
 * cell and a redstone block.
 *
 * <p>A drift is fail-closed: the warning names the target, member and reason, and every band fact stays
 * refused, so each boundary that needs one remains unsupported instead of receiving a plausible wrong
 * answer. The canary pins the API surface and those relations; it cannot prove that every state of every
 * certified block reads only the fact's own cells, so the certified set is still re-inspected per version.
 */
public final class BandFactCanary {
	private static final BlockPos PROBE = new BlockPos(0, 0, 0);
	private static final BlockPos ABOVE = new BlockPos(0, 1, 0);
	private static final Position CELL = new Position(0, 0, 0);
	private static final Position ABOVE_CELL = new Position(0, 1, 0);

	private static final List<Declaration> DECLARATIONS = List.of(
		new Declaration(BlockState.class, "isRedstoneConductor", boolean.class,
			BlockGetter.class, BlockPos.class),
		new Declaration(BlockState.class, "isFaceSturdy", boolean.class,
			BlockGetter.class, BlockPos.class, Direction.class),
		new Declaration(BlockState.class, "getSignal", int.class,
			BlockGetter.class, BlockPos.class, Direction.class),
		new Declaration(BlockState.class, "getDirectSignal", int.class,
			BlockGetter.class, BlockPos.class, Direction.class),
		new Declaration(BlockState.class, "getCollisionShape", VoxelShape.class,
			BlockGetter.class, BlockPos.class),
		new Declaration(VoxelShape.class, "isEmpty", boolean.class),
		new Declaration(BlockState.class, "hasBlockEntity", boolean.class),
		new Declaration(LevelChunk.class, "getBlockState", BlockState.class, BlockPos.class),
		new Declaration(LevelChunk.class, "getBlockEntities", Map.class));

	/** One sample state per certified class; the key set must equal the set the source certifies. */
	private static final Map<Class<?>, BlockState> CERTIFIED = Map.of(
		Block.class, Blocks.STONE.defaultBlockState(),
		PoweredBlock.class, Blocks.REDSTONE_BLOCK.defaultBlockState(),
		RedstoneWireBlock.class, Blocks.REDSTONE_WIRE.defaultBlockState(),
		RepeaterBlock.class, Blocks.REPEATER.defaultBlockState(),
		ComparatorBlock.class, Blocks.COMPARATOR.defaultBlockState(),
		ObserverBlock.class, Blocks.OBSERVER.defaultBlockState(),
		RedstoneTorchBlock.class, Blocks.REDSTONE_TORCH.defaultBlockState(),
		RedstoneWallTorchBlock.class, Blocks.REDSTONE_WALL_TORCH.defaultBlockState(),
		ShulkerBoxBlock.class, Blocks.SHULKER_BOX.defaultBlockState());

	private static final Map<Class<?>, BlockState> SOURCES = Map.of(
		PoweredBlock.class, Blocks.REDSTONE_BLOCK.defaultBlockState(),
		RedstoneWireBlock.class, Blocks.REDSTONE_WIRE.defaultBlockState(),
		RepeaterBlock.class, Blocks.REPEATER.defaultBlockState(),
		ObserverBlock.class, Blocks.OBSERVER.defaultBlockState(),
		RedstoneTorchBlock.class, Blocks.REDSTONE_TORCH.defaultBlockState(),
		RedstoneWallTorchBlock.class, Blocks.REDSTONE_WALL_TORCH.defaultBlockState());

	private static final Map<Class<?>, BlockState> UNCERTIFIED = Map.of(
		Block.class, Blocks.AIR.defaultBlockState(),
		ChestBlock.class, Blocks.CHEST.defaultBlockState());

	private static volatile boolean certified;

	private BandFactCanary() {
	}

	/** Runs once at server start; a drift leaves every band fact refused and warns once. */
	public static void verify() {
		Drift drift;
		try {
			drift = check();
		} catch (Throwable failure) {
			// A missing class, a denied reflective call or a probe that threw is a drift, never a startup abort.
			drift = new Drift(failure.getClass().getName(), "canary",
				failure.getClass().getSimpleName() + ": " + failure.getMessage());
		}
		if (drift != null) {
			CoWorldLog.warn("[redstone] band facts canary drift target={} member={} reason={}",
				drift.target(), drift.member(), drift.reason());
			return;
		}
		certified = true;
		CoWorldLog.debug("[redstone] band facts verified certified={}", CERTIFIED.size());
	}

	/** Whether the certified set matched the running artifact, so facts may be captured at all. */
	public static boolean certified() {
		return certified;
	}

	/** The first mismatch against the running artifact, or null when the certified set still holds. */
	static Drift check() {
		for (Declaration declaration : DECLARATIONS) {
			Drift drift = declared(declaration);
			if (drift != null) return drift;
		}
		Drift drift = faces();
		if (drift != null) return drift;
		drift = classes();
		if (drift != null) return drift;
		drift = narrowing();
		if (drift != null) return drift;
		drift = answers();
		if (drift != null) return drift;
		drift = emptyShape();
		if (drift != null) return drift;
		return probes();
	}

	private static Drift declared(Declaration declaration) {
		Method method;
		try {
			method = declaration.owner().getMethod(declaration.name(), declaration.parameters());
		} catch (NoSuchMethodException exception) {
			return new Drift(declaration.owner().getName(), declaration.name(), "method missing");
		}
		return method.getReturnType() == declaration.returns() ? null
			: new Drift(declaration.owner().getName(), declaration.name(), "method return type");
	}

	/**
	 * The plan calls the state above a lower dust cell with the dust's own position and face {@code UP}, and
	 * the signal facts name every face, so the game's {@code UP} must stay the positive Y step and the
	 * opposite of {@code DOWN}. The game's own predicate names the face it reads toward, so this is the
	 * convention the captured answers are keyed by.
	 */
	private static Drift faces() {
		if (Direction.UP.getStepY() != 1 || Direction.DOWN.getStepY() != -1) {
			return new Drift(Direction.class.getName(), "UP/DOWN", "step Y");
		}
		if (Direction.UP.getOpposite() != Direction.DOWN || Direction.DOWN.getOpposite() != Direction.UP) {
			return new Drift(Direction.class.getName(), "UP/DOWN", "opposite");
		}
		for (BandFacts.Face face : BandFacts.Face.values()) {
			if (BandFacts.Face.of(face.direction()) != face) {
				return new Drift(BandFacts.Face.class.getName(), face.name(), "face mapping");
			}
		}
		return null;
	}

	private static Drift classes() {
		if (!CERTIFIED.keySet().equals(VanillaBandFacts.certifiedClasses())) {
			return new Drift(VanillaBandFacts.class.getName(), "certifiedClasses",
				"canary sample set and certified set disagree");
		}
		for (var entry : CERTIFIED.entrySet()) {
			Drift drift = certified(entry.getKey(), entry.getValue());
			if (drift != null) return drift;
		}
		for (var entry : UNCERTIFIED.entrySet()) {
			if (VanillaBandFacts.certified(entry.getValue())) {
				return new Drift(entry.getKey().getName(), "certified", "certified set changed");
			}
		}
		for (var entry : SOURCES.entrySet()) {
			if (!VanillaBandFacts.signals(entry.getValue())) {
				return new Drift(entry.getKey().getName(), "signals", "source not planned");
			}
		}
		if (VanillaBandFacts.signals(Blocks.STONE.defaultBlockState())) {
			return new Drift(Block.class.getName(), "signals", "non-source planned");
		}
		if (VanillaBandFacts.signals(Blocks.COMPARATOR.defaultBlockState())) {
			return new Drift(ComparatorBlock.class.getName(), "signals", "block-entity output planned");
		}
		return null;
	}

	/**
	 * The three narrowings that keep every captured answer inside the fact: a dust cell keeps only its up
	 * and down faces, a comparator keeps no signal fact because its output reads block-entity state, and a
	 * redstone block keeps all six because it answers from its own state alone.
	 */
	private static Drift narrowing() {
		if (!VanillaBandFacts.signalFaces(Blocks.REDSTONE_WIRE.defaultBlockState())
			.equals(List.of(BandFacts.Face.UP, BandFacts.Face.DOWN))) {
			return new Drift(RedstoneWireBlock.class.getName(), "signalFaces", "dust horizontals planned");
		}
		if (!VanillaBandFacts.signalFaces(Blocks.COMPARATOR.defaultBlockState()).isEmpty()) {
			return new Drift(ComparatorBlock.class.getName(), "signalFaces", "block-entity output planned");
		}
		if (!VanillaBandFacts.signalFaces(Blocks.REDSTONE_BLOCK.defaultBlockState())
			.equals(List.of(BandFacts.Face.values()))) {
			return new Drift(PoweredBlock.class.getName(), "signalFaces", "powered block faces narrowed");
		}
		return null;
	}

	/**
	 * The one relation the block-entity read branches on: an empty shape answers {@code isEmpty}. The read used to ask
	 * such a shape for its bounds, which throws, so this is what the guard is allowed to assume.
	 */
	private static Drift emptyShape() {
		if (!Shapes.empty().isEmpty()) return new Drift("VoxelShape", "isEmpty", "an empty shape did not answer empty");
		var box = Shapes.box(0.0, 0.0, 0.0, 1.0, 1.0, 1.0);
		if (box.isEmpty()) return new Drift("VoxelShape", "isEmpty", "a full box answered empty");
		try {
			box.bounds();
		} catch (UnsupportedOperationException thrown) {
			return new Drift("VoxelShape", "bounds", "a non-empty box refused its bounds");
		}
		return null;
	}

	/**
	 * Every planned fact of every certified class, read through a getter that holds only that fact's own
	 * cells: the cell alone for its own facts, and the cell with the dust below it for the below-cell
	 * shape-check facts. A predicate that reads a neighbour, a fluid or a block entity the fact does not
	 * model throws, so re-widening the plan fails here.
	 */
	private static Drift probes() {
		for (var entry : CERTIFIED.entrySet()) {
			BlockState state = entry.getValue();
			BlockEntity entity = modelledEntity(state);
			String token = "canary:" + entry.getKey().getName();
			var plan = VanillaBandFacts.planFacts(Map.of(CELL, token), -64,
				candidate -> candidate.equals(token) ? state : null);
			if (plan == null || plan.isEmpty()) {
				return new Drift(entry.getKey().getName(), "plan", "no planned fact");
			}
			Drift drift = read(entry.getKey(), plan, getter(state, entity, PROBE));
			if (drift != null) return drift;
			drift = probesBelow(entry.getKey(), state, entity);
			if (drift != null) return drift;
		}
		return null;
	}

	/**
	 * The shape-check facts a dust cell below adds to the cell above it. That fact is keyed at the lower
	 * cell and asks the state above about it, so both cells are part of it. A shulker box above the dust
	 * asks for the block entity at the dust cell, which models none.
	 */
	private static Drift probesBelow(Class<?> type, BlockState state, BlockEntity entity) {
		var plan = VanillaBandFacts.planFacts(Map.of(ABOVE_CELL, "canary:above", CELL, "canary:below"), CELL.y(),
			candidate -> switch (candidate) {
				case "canary:above" -> state;
				case "canary:below" -> Blocks.REDSTONE_WIRE.defaultBlockState();
				default -> null;
			});
		if (plan == null || plan.isEmpty()) {
			return new Drift(type.getName(), "below plan", "no planned fact");
		}
		var getter = ProbeGetter.of(
			Map.of(ABOVE, state, PROBE, Blocks.REDSTONE_WIRE.defaultBlockState()),
			entities(entity, ABOVE), Set.of(ABOVE, PROBE));
		return read(type, plan, getter);
	}

	private static Drift read(Class<?> type, List<PlannedFact> plan, BlockGetter getter) {
		for (var planned : plan) {
			var fact = planned.fact();
			try {
				VanillaBandFacts.read(getter, fact);
			} catch (Throwable failure) {
				// The failure is the only diagnostic a drift carries, so the warning names it.
				return new Drift(type.getName(), fact.query().name() + "/" + fact.face(),
					failure.getClass().getSimpleName() + ": " + failure.getMessage());
			}
		}
		return null;
	}

	private static BlockGetter getter(BlockState state, BlockEntity entity, BlockPos pos) {
		return ProbeGetter.of(Map.of(pos, state), entities(entity, pos), Set.of(pos));
	}

	private static Map<BlockPos, BlockEntity> entities(BlockEntity entity, BlockPos pos) {
		return entity == null ? Map.of() : Map.of(pos, entity);
	}

	/**
	 * The block entity a probed cell models, or null when it models none. A shulker box is closed, which is
	 * the shape its canonical collision bounds describe; an open box is a different fact input.
	 */
	private static BlockEntity modelledEntity(BlockState state) {
		return state.getBlock() instanceof ShulkerBoxBlock ? new ShulkerBoxBlockEntity(PROBE, state) : null;
	}

	private static Drift certified(Class<?> type, BlockState state) {
		if (state.getBlock().getClass() != type) {
			return new Drift(type.getName(), "block class", "token class changed");
		}
		return VanillaBandFacts.certified(state) ? null
			: new Drift(type.getName(), "certified", "certified set changed");
	}

	/**
	 * The documented answers the rules may rely on without a captured fact: known air is false, false, zero
	 * and zero, a dust cell signals upward but never downward with its direct signal repeating the up face,
	 * and a redstone block answers fifteen toward every face and zero as a direct signal.
	 */
	private static Drift answers() {
		BlockGetter air = ProbeGetter.of(Map.of(PROBE, Blocks.AIR.defaultBlockState()), Set.of(PROBE));
		for (BandFacts.Face face : BandFacts.Face.values()) {
			Drift drift = probe(air, new BandFacts.Fact(BandFacts.Query.SUPPORT, CELL, CELL, face),
				BandFacts.Answer.flag(false));
			if (drift != null) return drift;
			drift = probe(air, new BandFacts.Fact(BandFacts.Query.SIGNAL, CELL, CELL, face),
				BandFacts.Answer.level(0));
			if (drift != null) return drift;
			drift = probe(air, new BandFacts.Fact(BandFacts.Query.DIRECT_SIGNAL, CELL, CELL, face),
				BandFacts.Answer.level(0));
			if (drift != null) return drift;
		}
		Drift drift = probe(air, new BandFacts.Fact(BandFacts.Query.CONDUCTOR, CELL, CELL, null),
			BandFacts.Answer.flag(false));
		if (drift != null) return drift;

		BlockState wire = Blocks.REDSTONE_WIRE.defaultBlockState().setValue(RedstoneWireBlock.POWER, 15);
		BlockGetter dust = ProbeGetter.of(Map.of(PROBE, wire), Set.of(PROBE));
		int up = wire.getSignal(dust, PROBE, Direction.UP);
		if (wire.getDirectSignal(dust, PROBE, Direction.UP) != up) {
			return new Drift(RedstoneWireBlock.class.getName(), "getDirectSignal", "dust up face");
		}
		if (wire.getSignal(dust, PROBE, Direction.DOWN) != 0
			|| wire.getDirectSignal(dust, PROBE, Direction.DOWN) != 0) {
			return new Drift(RedstoneWireBlock.class.getName(), "getSignal", "dust down face");
		}

		BlockState powered = Blocks.REDSTONE_BLOCK.defaultBlockState();
		BlockGetter redstone = ProbeGetter.of(Map.of(PROBE, powered), Set.of(PROBE));
		for (BandFacts.Face face : BandFacts.Face.values()) {
			if (powered.getSignal(redstone, PROBE, face.direction()) != 15) {
				return new Drift(PoweredBlock.class.getName(), "SIGNAL/" + face, "powered block face");
			}
			if (powered.getDirectSignal(redstone, PROBE, face.direction()) != 0) {
				return new Drift(PoweredBlock.class.getName(), "DIRECT_SIGNAL/" + face, "powered block face");
			}
		}

		if (!Blocks.SHULKER_BOX.defaultBlockState().hasBlockEntity()
			|| Blocks.STONE.defaultBlockState().hasBlockEntity()) {
			return new Drift(BlockState.class.getName(), "hasBlockEntity", "block-entity cells changed");
		}
		return null;
	}

	private static Drift probe(BlockGetter getter, BandFacts.Fact fact, BandFacts.Answer expected) {
		return expected.equals(VanillaBandFacts.read(getter, fact)) ? null
			: new Drift(BlockState.class.getName(), fact.query().name(), "known answer changed");
	}

	private record Declaration(Class<?> owner, String name, Class<?> returns, Class<?>... parameters) {
		private Declaration {
			parameters = parameters.clone();
		}
	}

	/** One mismatch between the coded assumptions and the running artifact. */
	record Drift(String target, String member, String reason) {
	}
}
