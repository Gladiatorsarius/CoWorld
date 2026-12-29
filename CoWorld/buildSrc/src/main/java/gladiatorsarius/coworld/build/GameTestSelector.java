package gladiatorsarius.coworld.build;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * What the game test server does with a selector, from {@code ResourceSelectorArgument} in 26.3: read the leading
 * characters allowed in an identifier plus {@code *} and {@code ?}, read a missing namespace as {@code minecraft:},
 * then wildcard-match that pattern against the id.
 */
public final class GameTestSelector {
	private static final String ALLOWED = "0123456789abcdefghijklmnopqrstuvwxyz_:/.-*?";
	private static final String RESERVED = "\\^$.|+()[]{}";

	private GameTestSelector() {
	}

	/** The pattern the server reads out of a selector: everything up to the first character it does not allow. */
	public static String pattern(String selector) {
		int end = 0;
		while (end < selector.length() && ALLOWED.indexOf(selector.charAt(end)) >= 0) end++;
		String pattern = selector.substring(0, end);
		return pattern.contains(":") ? pattern : "minecraft:" + pattern;
	}

	/** The wildcard pattern as a regular expression for a full match. */
	public static String glob(String pattern) {
		StringBuilder regex = new StringBuilder();
		for (int i = 0; i < pattern.length(); i++) {
			char character = pattern.charAt(i);
			if (character == '*') {
				regex.append(".*");
			} else if (character == '?') {
				regex.append('.');
			} else {
				if (RESERVED.indexOf(character) >= 0) regex.append('\\');
				regex.append(character);
			}
		}
		return regex.toString();
	}

	/** The ids a selector matches, in the order they were given. */
	public static List<String> select(List<String> ids, String selector) {
		return matching(ids, pattern(selector));
	}

	/** The ids a pattern the server already read matches, for a caller that had to read it anyway. */
	public static List<String> matching(List<String> ids, String pattern) {
		Pattern match = Pattern.compile(glob(pattern));
		List<String> chosen = new ArrayList<>();
		for (String id : ids) {
			if (match.matcher(id).matches()) chosen.add(id);
		}
		return chosen;
	}
}
