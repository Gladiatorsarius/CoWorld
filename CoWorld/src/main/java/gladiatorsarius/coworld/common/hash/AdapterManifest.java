package gladiatorsarius.coworld.common.hash;

import com.google.gson.JsonElement;

import java.util.List;
import java.util.Set;

public record AdapterManifest(String schemaId, int schemaVersion, List<Entry> entries) {
	static final Set<String> KINDS = Set.of("root", "class", "goal", "block_entity", "entity", "random");
	static final Set<String> ROOTS = Set.of("blocks", "block_entities", "entities", "block_ticks",
		"fluid_ticks", "redstone", "random", "mod_data", "extra");
	static final Set<String> TYPES = Set.of("Byte", "Short", "Int", "Long", "Float", "Double",
		"ByteArray", "String", "List", "Compound", "IntArray", "LongArray");
	static final Set<String> ABSENT = Set.of("omit", "default", "fail");

	public AdapterManifest {
		entries = List.copyOf(entries);
	}

	public record Entry(String kind, String target, List<Field> fields, boolean failClosed) {
		public Entry {
			fields = List.copyOf(fields);
		}
	}

	public record Field(String name, String type, int order, DefaultValue defaultValue, String absent,
						boolean required) {
	}

	public record DefaultValue(String type, JsonElement value) {
	}
}
