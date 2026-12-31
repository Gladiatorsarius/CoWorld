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
		if (token == null || token.isEmpty() || token.length() > MAX_TOKEN_CHARS) return null;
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

	private static String write(BlockState state) {
		ResourceKey<Block> key = BuiltInRegistries.BLOCK.getResourceKey(state.getBlock()).orElse(null);
		if (key == null) return null;
		Collection<Property<?>> properties = state.getBlock().getStateDefinition().getProperties();
		String id = key.identifier().toString();
		if (properties.isEmpty()) return id;
		var text = tokenText(id, properties.size()).append('[');
		boolean first = true;
		for (Property<?> property : properties) {
			if (!first) text.append(',');
			first = false;
			text.append(property.getName()).append('=');
			appendValue(text, property, state);
		}
		return text.append(']').toString();
	}

	/** The builder a token is written into, sized once for its id and one name-and-value per property. */
	private static StringBuilder tokenText(String id, int propertyCount) {
		return new StringBuilder(id.length() + 2 + propertyCount * 16).append(id);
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
		int open = token.indexOf('[');
		int close = token.length() - 1;
		if (open < 0) {
			if (token.indexOf(']') >= 0) return null;
		} else if (token.charAt(close) != ']' || token.indexOf('[', open + 1) >= 0
			|| token.indexOf(']') != close) {
			return null;
		}
		Block block = block(open < 0 ? token : token.substring(0, open));
		if (block == null) return null;
		BlockState state = block.defaultBlockState();
		if (open >= 0) {
			if (open + 1 == close) return null;
			state = withProperties(state, block, token, open + 1, close);
			if (state == null) return null;
		}
		String canonical = write(state);
		return canonical != null && canonical.equals(token) ? state : null;
	}

	private static BlockState withProperties(BlockState state, Block block, String token, int start, int end) {
		Collection<Property<?>> properties = block.getStateDefinition().getProperties();
		while (start < end) {
			int comma = token.indexOf(',', start);
			int stop = comma < 0 || comma >= end ? end : comma;
			int equals = token.indexOf('=', start);
			if (equals <= start || equals >= stop - 1) return null;
			Property<?> property = property(properties, token.substring(start, equals));
			if (property == null) return null;
			state = withProperty(state, property, token.substring(equals + 1, stop));
			if (state == null) return null;
			start = stop + 1;
		}
		return state;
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
