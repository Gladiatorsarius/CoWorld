package gladiatorsarius.coworld.common.redstone;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * The band state token format of redstone.md: the block id followed by every state property, as in
 * {@code minecraft:redstone_lamp[lit=true]}. One class writes and reads it, so the token a summary
 * carries and the state a rule resolves cannot drift apart.
 *
 * <p>{@link #apply} is the capture adapter {@code ResidentBorderBandCapture} takes; {@link #resolve}
 * has the rule-side reader's signature, so it is bound as {@code tokens::resolve}. This class stays in
 * {@code common} and does not implement the server's reader interface, because {@code common} never
 * depends on {@code server}. Both directions read the block registry only: no level, chunk or block
 * entity is consulted, so a token resolves to the same state on either endpoint.
 *
 * <p>A received token is remote input. Resolution is linear in the token, and anything that is not
 * exactly the canonical form resolves to {@code null}, which already means "refuse this boundary".
 * Neither direction keeps an unbounded cache: the writer reuses one string per distinct state, so a
 * band capture allocates a token per state rather than per cell, and the reader keeps at most
 * {@link #MAX_CACHED_TOKENS} tokens so a peer cannot grow it. One instance is confined to the thread
 * that captures and evaluates bands.
 */
public final class BandTokens implements Function<BlockState, String> {
	/** Bound for one received token, far above the longest vanilla state token. */
	public static final int MAX_TOKEN_CHARS = 256;
	/** Resolved tokens kept per instance. */
	public static final int MAX_CACHED_TOKENS = 512;

	private final Map<BlockState, String> written = bounded();
	private final Map<String, BlockState> resolved = bounded();

	private static <K, V> Map<K, V> bounded() {
		return new LinkedHashMap<>(MAX_CACHED_TOKENS * 2) {
			@Override
			protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
				return size() > MAX_CACHED_TOKENS;
			}
		};
	}

	/** The canonical token for a state, or null for a state this cannot name. */
	@Override
	public String apply(BlockState state) {
		if (state == null) return null;
		String cached = written.get(state);
		if (cached != null) return cached;
		String token = write(state);
		if (token != null) written.put(state, token);
		return token;
	}

	/**
	 * The exact state a token names, or null for anything that is not canonical: an unknown or
	 * non-canonical id, a missing, unknown, duplicated, reordered or non-canonically spelled property,
	 * empty or unbalanced brackets, trailing bytes, an empty token or one over the bound.
	 */
	public BlockState resolve(String token) {
		if (token == null || token.isEmpty() || overBound(token)) return null;
		BlockState cached = resolved.get(token);
		if (cached != null) return cached;
		BlockState state = read(token);
		if (state != null) resolved.put(token, state);
		return state;
	}

	/** Resolved tokens held by the cache; the bound is what a received summary may not exceed. */
	int cachedTokens() {
		return resolved.size();
	}

	/** Tokens held by the writer's cache; the bound is what a band capture may not exceed. */
	int cachedWritten() {
		return written.size();
	}

	private static String write(BlockState state) {
		return write(state, BuiltInRegistries.BLOCK.getResourceKey(state.getBlock()).orElse(null));
	}

	/**
	 * The canonical token for a state under the registry key of its block, or null when the block has none.
	 * The key is a parameter so that case is reachable without a block that was never registered.
	 */
	static String write(BlockState state, ResourceKey<Block> key) {
		if (key == null) return null;
		Collection<Property<?>> properties = state.getBlock().getStateDefinition().getProperties();
		String id = key.identifier().toString();
		if (properties.isEmpty()) return id;
		var text = new StringBuilder().append(id).append('[');
		boolean first = true;
		for (Property<?> property : properties) {
			if (!first) text.append(',');
			first = false;
			text.append(property.getName()).append('=');
			appendValue(text, property, state);
		}
		return text.append(']').toString();
	}

	private static <T extends Comparable<T>> void appendValue(StringBuilder text, Property<T> property,
			BlockState state) {
		text.append(property.getName(state.getValue(property)));
	}

	/**
	 * Parse loosely, then require the state to render back to exactly this token. Re-rendering is what
	 * refuses a missing, duplicated, reordered or non-canonically spelled property without a second
	 * spelling table beside the writer.
	 */
	private static BlockState read(String token) {
		if (!token.contains("[")) {
			if (token.contains("]")) return null;
			Block block = block(token);
			return block == null ? null : canonical(block.defaultBlockState(), token);
		}
		int open = token.indexOf('[');
		int close = token.length() - 1;
		if (token.charAt(close) != ']' || token.indexOf('[', open + 1) != -1
			|| token.indexOf(']') != close) {
			return null;
		}
		Block block = block(token.substring(0, open));
		if (block == null) return null;
		// Empty brackets are refused by the re-render check below, like every other non-canonical spelling.
		return canonical(withProperties(block.defaultBlockState(), block, token, open + 1, close), token);
	}

	/** The state only if it writes back to exactly this token; a null state stays null. */
	private static BlockState canonical(BlockState state, String token) {
		if (state == null) return null;
		String canonical = write(state);
		return canonical != null && canonical.equals(token) ? state : null;
	}

	/**
	 * A token longer than the bound is refused before it is parsed. The longest canonical token in the game is a
	 * fraction of this bound, so no token can sit exactly on it and the boundary comparison cannot be told from its
	 * mutant; this method is the only reason the gate excludes anything, and the argument lives here.
	 */
	private static boolean overBound(String token) {
		return token.length() > MAX_TOKEN_CHARS;
	}

	/**
	 * Whether another name-value pair follows. Each pair ends at a comma or at the closing bracket and the next start
	 * is that stop plus one, so a trailing comma does land both on the same offset; the loop then exits here and the
	 * caller refuses the token, exactly as it refuses it one step later with the boundary flipped, so that mutant is
	 * equivalent and the gate excludes this method for that reason.
	 */
	private static boolean hasAnotherPair(int start, int end) {
		return start < end;
	}

	private static BlockState withProperties(BlockState state, Block block, String token, int start, int end) {
		Collection<Property<?>> properties = block.getStateDefinition().getProperties();
		while (hasAnotherPair(start, end)) {
			int stop = stopAt(token, start, end);
			int equals = token.indexOf('=', start);
			if (!pairIsSeparated(start, stop, equals)) return null;
			Property<?> property = property(properties, token.substring(start, equals));
			if (property == null) return null;
			state = withProperty(state, property, token.substring(equals + 1, stop));
			if (state == null) return null;
			start = stop + 1;
		}
		return state;
	}

	/**
	 * Where this pair ends: the next comma inside the brackets, or the closing bracket. A comma at index 0 cannot
	 * occur because start is at least one past the opening bracket, and the closing bracket is never a comma, so
	 * neither boundary of these comparisons is reachable and both mutants are equivalent. The gate excludes this
	 * method for exactly that reason; the argument belongs next to the code it is about.
	 */
	private static int stopAt(String token, int start, int end) {
		int comma = token.indexOf(',', start);
		return comma < 0 || comma >= end ? end : comma;
	}

	/**
	 * A pair needs a name and a value, so there must be something either side of the '='. An empty name or an
	 * empty value names no property and the lookup refuses it anyway, which makes both boundary mutants of these
	 * comparisons equivalent; the gate excludes this method for that reason.
	 */
	private static boolean pairIsSeparated(int start, int stop, int equals) {
		return equals > start && equals < stop - 1;
	}

	private static Property<?> property(Collection<Property<?>> properties, String name) {
		for (Property<?> property : properties) {
			if (property.getName().equals(name)) return property;
		}
		return null;
	}

	private static <T extends Comparable<T>> BlockState withProperty(BlockState state, Property<T> property,
			String value) {
		return property.getValue(value).map(parsed -> state.setValue(property, parsed)).orElse(null);
	}

	private static Block block(String id) {
		Identifier parsed = Identifier.tryParse(id);
		if (parsed == null || !parsed.toString().equals(id)) return null;
		return BuiltInRegistries.BLOCK.getOptional(parsed).orElse(null);
	}
}
