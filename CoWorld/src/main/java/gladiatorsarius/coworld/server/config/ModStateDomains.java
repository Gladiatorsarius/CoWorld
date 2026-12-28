package gladiatorsarius.coworld.server.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import gladiatorsarius.coworld.server.log.CoWorldLog;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * The mod-declared state domains of docs/handover.md: every mod says, per state domain, whether CoWorld may transfer
 * it, must leave it to the real server, or cannot support it at all.
 *
 * <p>handover.md requires the declaration and pins a chunk whose required behaviour is unknown. This reads
 * {@code config/coworld/state-domains.json} and answers one question per chunk: may a unit holding it move? A mod
 * nobody declared is unknown and pins, a mod that declares any unsupported domain pins, and a mod whose domains are
 * server-owned stays transferable while the state itself stays authoritative on the real server. Vanilla and CoWorld
 * are known without a declaration, because the adapter covers vanilla and a mod does not declare itself.
 *
 * <p>A missing file declares nothing, which pins every modded chunk and leaves a vanilla server exactly as it was. A
 * malformed file fails closed: every chunk pins and the reason is logged once, because a declaration nobody can read
 * is not evidence that anything is transferable.
 */
public final class ModStateDomains {
	/** What a mod says about one state domain. */
	public enum Mode {
		/** CoWorld captures, restores and deltas this domain. */
		TRANSFERABLE,
		/** The real server keeps this state authoritative; owners reach it through ordered inputs and results. */
		SERVER_OWNED,
		/** CoWorld cannot continue this state across a handover, so a chunk that needs it stays on the real server. */
		UNSUPPORTED
	}

	/** One domain a mod declared. */
	public record Domain(String domain, String name, Mode mode) {
		public Domain {
			Objects.requireNonNull(domain, "domain");
			Objects.requireNonNull(name, "name");
			Objects.requireNonNull(mode, "mode");
		}
	}

	/** The answer for one chunk: whether its unit may move, and why not when it may not. */
	public record Verdict(boolean transferable, boolean serverOwned, String reason) {
		private static Verdict allowed(boolean serverOwned) {
			return new Verdict(true, serverOwned, "declared");
		}

		private static Verdict pinned(String reason) {
			return new Verdict(false, false, reason);
		}
	}

	/** The mods CoWorld knows without a declaration: the adapter covers vanilla, and a mod does not declare itself. */
	private static final Set<String> KNOWN = Set.of("minecraft", "coworld");

	private final Map<String, List<Domain>> declared;
	private final String failure;

	private ModStateDomains(Map<String, List<Domain>> declared, String failure) {
		this.declared = Map.copyOf(declared);
		this.failure = failure;
	}

	/** An empty declaration set: nothing is declared, so every modded chunk pins. */
	public static ModStateDomains empty() {
		return new ModStateDomains(Map.of(), null);
	}

	/** The declaration file a server reads, or an empty set when it does not exist. */
	public static ModStateDomains load(Path file) {
		Objects.requireNonNull(file, "file");
		if (!Files.isRegularFile(file)) return empty();
		try {
			return parse(Files.readString(file, StandardCharsets.UTF_8));
		} catch (IOException unreadable) {
			return broken("state-domains.json is unreadable: " + unreadable.getMessage());
		}
	}

	/** A failed declaration set: every chunk pins, and the reason is kept for the one log line. */
	public static ModStateDomains broken(String reason) {
		return new ModStateDomains(Map.of(), reason == null ? "state-domains.json is invalid" : reason);
	}

	/** Parse one declaration file. A malformed file never throws out of a server start; it fails closed instead. */
	public static ModStateDomains parse(String json) {
		Objects.requireNonNull(json, "json");
		try {
			var root = JsonParser.parseString(json);
			if (!root.isJsonObject()) return broken("state-domains.json is not an object");
			var mods = root.getAsJsonObject().get("mods");
			if (mods == null || !mods.isJsonArray()) return broken("state-domains.json has no mods array");
			var declared = new LinkedHashMap<String, List<Domain>>();
			for (var entry : mods.getAsJsonArray()) {
				var parsed = parseMod(entry);
				if (parsed == null) return broken("state-domains.json has a malformed mod entry");
				if (declared.putIfAbsent(parsed.modId(), parsed.domains()) != null) {
					return broken("state-domains.json declares " + parsed.modId() + " twice");
				}
			}
			return new ModStateDomains(declared, null);
		} catch (JsonParseException | IllegalStateException | UnsupportedOperationException malformed) {
			return broken("state-domains.json is not valid JSON: " + malformed.getMessage());
		}
	}

	private record ParsedMod(String modId, List<Domain> domains) {
	}

	private static ParsedMod parseMod(JsonElement element) {
		if (!element.isJsonObject()) return null;
		JsonObject mod = element.getAsJsonObject();
		var id = mod.get("modid");
		if (id == null || !id.isJsonPrimitive() || !id.getAsJsonPrimitive().isString()) return null;
		var modId = id.getAsString();
		if (modId.isBlank()) return null;
		var domains = mod.get("domains");
		if (domains == null || !domains.isJsonArray()) return null;
		var parsed = new ArrayList<Domain>();
		for (var entry : domains.getAsJsonArray()) {
			if (!entry.isJsonObject()) return null;
			var domain = entry.getAsJsonObject();
			var kind = string(domain, "domain");
			var name = string(domain, "name");
			var mode = string(domain, "mode");
			if (kind == null || name == null || mode == null) return null;
			Mode parsedMode;
			try {
				parsedMode = Mode.valueOf(mode.toUpperCase(java.util.Locale.ROOT));
			} catch (IllegalArgumentException unknown) {
				return null;
			}
			parsed.add(new Domain(kind, name, parsedMode));
		}
		if (parsed.isEmpty()) return null;
		return new ParsedMod(modId, List.copyOf(parsed));
	}

	private static String string(JsonObject object, String key) {
		var value = object.get(key);
		return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()
			? value.getAsString() : null;
	}

	/** Whether this declaration set failed to load, and why. */
	public java.util.Optional<String> failure() {
		return java.util.Optional.ofNullable(failure);
	}

	/** The domains one mod declared, or an empty list when it declared none. */
	public List<Domain> declared(String modId) {
		return declared.getOrDefault(modId, List.of());
	}

	/**
	 * The answer for one chunk, given every mod that owns state in it. Unknown pins, unsupported pins, server-owned
	 * stays on the real server and does not pin, and a chunk of known mods alone is transferable.
	 */
	public Verdict answerFor(Set<String> modIdsInChunk) {
		Objects.requireNonNull(modIdsInChunk, "modIdsInChunk");
		if (failure != null) return Verdict.pinned(failure);
		boolean serverOwned = false;
		for (var modId : modIdsInChunk) {
			if (KNOWN.contains(modId)) continue;
			var domains = declared.get(modId);
			if (domains == null || domains.isEmpty()) return Verdict.pinned("undeclared mod " + modId);
			for (var domain : domains) {
				if (domain.mode() == Mode.UNSUPPORTED) {
					return Verdict.pinned("unsupported domain " + modId + ":" + domain.name());
				}
				if (domain.mode() == Mode.SERVER_OWNED) serverOwned = true;
			}
		}
		return Verdict.allowed(serverOwned);
	}

	/** The mod ids this file declares, for a startup line and a test. */
	public Set<String> mods() {
		return new LinkedHashSet<>(declared.keySet());
	}

	/** Log the outcome once at startup: nothing declared is quiet, a failed file is loud and pins everything. */
	public void report() {
		if (failure != null) {
			CoWorldLog.warn("[ownership] state-domains.json failed closed: {}", failure);
			return;
		}
		if (declared.isEmpty()) {
			CoWorldLog.debug("[ownership] no state domains declared; modded chunks pin");
			return;
		}
		CoWorldLog.debug("[ownership] state domains declared for {} mods", declared.size());
	}
}
