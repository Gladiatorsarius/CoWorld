package gladiatorsarius.coworld.server.redstone.capture;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A block getter over one fact's own cells. Reading another cell fails, and so does any block-getter
 * method this probe does not model: a predicate that reads a fluid or a neighbour cannot be certified
 * from the fact alone, so the canary must see that as a drift instead of a default answer.
 *
 * <p>The block entity at the cell a predicate asks about is part of the fact input, because a
 * block-entity cell carries its collision shape in its key. A cell of the fact may therefore answer
 * {@code getBlockEntity}: the entity it models, or null when it models none. Any other cell still fails.
 */
final class ProbeGetter implements InvocationHandler {
	private final Map<BlockPos, BlockState> states;
	private final Map<BlockPos, BlockEntity> entities;
	private final Set<BlockPos> cells;
	private final List<BlockPos> reads = new ArrayList<>();

	private ProbeGetter(Map<BlockPos, BlockState> states, Map<BlockPos, BlockEntity> entities,
			Set<BlockPos> cells) {
		this.states = states;
		this.entities = entities;
		this.cells = cells;
	}

	/** A getter over the given cells, none of which models a block entity. */
	static BlockGetter of(Map<BlockPos, BlockState> states, Set<BlockPos> cells) {
		return of(states, Map.of(), cells);
	}

	static BlockGetter of(Map<BlockPos, BlockState> states, Map<BlockPos, BlockEntity> entities,
			Set<BlockPos> cells) {
		return (BlockGetter) Proxy.newProxyInstance(BlockGetter.class.getClassLoader(),
			new Class<?>[]{BlockGetter.class}, new ProbeGetter(states, entities, cells));
	}

	@Override
	public Object invoke(Object proxy, Method method, Object[] arguments) {
		if (arguments == null || arguments.length != 1 || !(arguments[0] instanceof BlockPos pos)) {
			throw new AssertionError("unmodelled block getter call: " + method.getName());
		}
		if (!cells.contains(pos)) throw new AssertionError("read outside the fact cells: " + pos);
		return switch (method.getName()) {
			case "getBlockState" -> {
				reads.add(pos);
				yield states.getOrDefault(pos, Blocks.AIR.defaultBlockState());
			}
			case "getBlockEntity" -> entity(pos);
			default -> throw new AssertionError("unmodelled block getter call: " + method.getName());
		};
	}

	/**
	 * A cell whose state has no block entity answers null from the state alone. A cell whose state has one
	 * answers only the entity it models, so a predicate that reads an entity the fact does not model fails
	 * here instead of receiving a default answer.
	 */
	private BlockEntity entity(BlockPos pos) {
		var state = states.getOrDefault(pos, Blocks.AIR.defaultBlockState());
		if (!state.hasBlockEntity()) return null;
		var entity = entities.get(pos);
		if (entity == null) throw new AssertionError("block entity not modelled: " + pos);
		return entity;
	}

	List<BlockPos> reads() {
		return List.copyOf(reads);
	}
}
