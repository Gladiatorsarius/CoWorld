package gladiatorsarius.coworld.common.hash;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import gladiatorsarius.coworld.common.protocol.ProtocolVersion;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class AdapterManifestLoader {
	private AdapterManifestLoader() {
	}

	public static AdapterManifest load(Reader reader) throws AdapterManifestException {
		JsonElement element;
		try {
			element = JsonParser.parseReader(reader);
		} catch (JsonParseException exception) {
			throw malformed(exception);
		}
		JsonObject root = object(element);
		JsonElement schema = root.get("schema_id");
		if (schema == null || !schema.isJsonPrimitive() || !schema.getAsJsonPrimitive().isString()
			|| !ProtocolVersion.V1_SCHEMA_ID.equals(schema.getAsString())) {
			throw new AdapterManifestException("schema id");
		}
		JsonElement version = root.get("schema_version");
		if (schemaVersion(version) != ProtocolVersion.V1_SCHEMA_VERSION) {
			throw new AdapterManifestException("schema version");
		}
		JsonElement entriesElement = root.get("entries");
		if (entriesElement == null || !entriesElement.isJsonArray()) throw malformed(null);
		List<AdapterManifest.Entry> entries = entries(entriesElement.getAsJsonArray());
		for (int index = 1; index < entries.size(); index++) {
			AdapterManifest.Entry previous = entries.get(index - 1);
			AdapterManifest.Entry current = entries.get(index);
			int byKind = previous.kind().compareTo(current.kind());
			if (byKind > 0 || (byKind == 0 && previous.target().compareTo(current.target()) > 0)) {
				throw new AdapterManifestException("unsorted entries");
			}
		}
		for (AdapterManifest.Entry entry : entries) {
			if ("class".equals(entry.kind()) || "block_entity".equals(entry.kind())
				|| "entity".equals(entry.kind())) {
				requireClass(entry.target());
			}
		}
		return new AdapterManifest(schema.getAsString(), version.getAsInt(), entries);
	}

	public static AdapterManifest loadResource(String resource) throws AdapterManifestException {
		try (InputStream stream = AdapterManifestLoader.class.getResourceAsStream(resource)) {
			if (stream == null) throw new AdapterManifestException("manifest missing");
			return load(new InputStreamReader(stream, StandardCharsets.UTF_8));
		} catch (IOException exception) {
			throw new AdapterManifestException("manifest missing", exception);
		}
	}

	private static List<AdapterManifest.Entry> entries(JsonArray array) throws AdapterManifestException {
		List<AdapterManifest.Entry> entries = new ArrayList<>(array.size());
		Set<String> targets = new HashSet<>();
		for (JsonElement element : array) {
			JsonObject entry = object(element);
			String kind = optionalString(entry, "kind");
			if (kind == null || !AdapterManifest.KINDS.contains(kind)) {
				throw new AdapterManifestException("unknown kind");
			}
			String target = string(entry, "target");
			if (target.isEmpty()) throw malformed(null);
			if (!targets.add(kind + '\0' + target)) {
				throw new AdapterManifestException("duplicate target");
			}
			boolean failClosed = !entry.has("fail_closed") || bool(entry, "fail_closed");
			JsonElement fieldsElement = entry.get("fields");
			if (fieldsElement == null || !fieldsElement.isJsonArray()) throw malformed(null);
			entries.add(new AdapterManifest.Entry(kind, target, fields(fieldsElement.getAsJsonArray()), failClosed));
		}
		return entries;
	}

	private static List<AdapterManifest.Field> fields(JsonArray array) throws AdapterManifestException {
		List<AdapterManifest.Field> fields = new ArrayList<>(array.size());
		Set<Integer> orders = new HashSet<>();
		for (JsonElement element : array) {
			JsonObject field = object(element);
			String name = string(field, "name");
			if (name.isEmpty()) throw malformed(null);
			String type = optionalString(field, "type");
			if (type == null || !AdapterManifest.TYPES.contains(type)) {
				throw new AdapterManifestException("unknown type");
			}
			int order = integer(field, "order");
			if (!orders.add(order)) throw new AdapterManifestException("duplicate order");
			String absent = optionalString(field, "absent");
			if (absent == null || !AdapterManifest.ABSENT.contains(absent)) {
				throw new AdapterManifestException("unknown absent");
			}
			AdapterManifest.DefaultValue defaultValue = defaultValue(field);
			if ("default".equals(absent) && defaultValue == null) {
				throw new AdapterManifestException("missing default");
			}
			fields.add(new AdapterManifest.Field(name, type, order, defaultValue, absent,
				bool(field, "required")));
		}
		return fields;
	}

	private static AdapterManifest.DefaultValue defaultValue(JsonObject field) throws AdapterManifestException {
		JsonElement element = field.get("default");
		if (element == null) return null;
		JsonObject value = object(element);
		String type = optionalString(value, "type");
		if (type == null || !AdapterManifest.TYPES.contains(type)) {
			throw new AdapterManifestException("unknown type");
		}
		JsonElement content = value.get("value");
		if (content == null) throw new AdapterManifestException("missing default");
		return new AdapterManifest.DefaultValue(type, content);
	}

	private static void requireClass(String target) throws AdapterManifestException {
		try {
			Class.forName(target, false, AdapterManifestLoader.class.getClassLoader());
		} catch (ClassNotFoundException | LinkageError exception) {
			throw new AdapterManifestException("unknown class", exception);
		}
	}

	private static int schemaVersion(JsonElement element) throws AdapterManifestException {
		if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
			throw new AdapterManifestException("schema version");
		}
		try {
			return element.getAsBigDecimal().intValueExact();
		} catch (ArithmeticException | NumberFormatException exception) {
			throw new AdapterManifestException("schema version", exception);
		}
	}

	private static JsonObject object(JsonElement element) throws AdapterManifestException {
		if (element == null || !element.isJsonObject()) throw malformed(null);
		return element.getAsJsonObject();
	}

	private static String string(JsonObject object, String key) throws AdapterManifestException {
		String value = optionalString(object, key);
		if (value == null) throw malformed(null);
		return value;
	}

	private static String optionalString(JsonObject object, String key) {
		JsonElement element = object.get(key);
		if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
			return null;
		}
		return element.getAsString();
	}

	private static int integer(JsonObject object, String key) throws AdapterManifestException {
		JsonElement element = object.get(key);
		if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
			throw malformed(null);
		}
		try {
			return element.getAsBigDecimal().intValueExact();
		} catch (ArithmeticException | NumberFormatException exception) {
			throw malformed(exception);
		}
	}

	private static boolean bool(JsonObject object, String key) throws AdapterManifestException {
		JsonElement element = object.get(key);
		if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isBoolean()) {
			throw malformed(null);
		}
		return element.getAsBoolean();
	}

	private static AdapterManifestException malformed(Throwable cause) {
		return cause == null ? new AdapterManifestException("malformed manifest")
			: new AdapterManifestException("malformed manifest", cause);
	}
}
