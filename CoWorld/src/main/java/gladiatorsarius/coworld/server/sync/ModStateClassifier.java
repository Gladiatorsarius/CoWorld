package gladiatorsarius.coworld.server.sync;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

import gladiatorsarius.coworld.common.types.TransferUnit;

/**
 * Classifies the real server's required mod behavior against supplied compatibility declarations.
 * The caller establishes the exact selected bytes, complete requirement inventory, localization and
 * applicability of declarations to the active environment. Reclassify when that evidence changes.
 * Classification does not verify adapters, admit a loader, grant ownership or select files to copy.
 */
final class ModStateClassifier {
	private static final Pattern SHA_256 = Pattern.compile("[0-9a-f]{64}");

	private ModStateClassifier() {
	}

	/** Canonical lowercase SHA-256 of the exact selected mod bytes, not its name or version label. */
	record Revision(String modId, String contentSha256) {
		Revision {
			if (modId.isBlank() || !SHA_256.matcher(contentSha256).matches()) {
				throw new IllegalArgumentException("expected a mod ID and exact SHA-256 digest");
			}
		}
	}

	/**
	 * Independently identified required behavior names and all their affected transfer units.
	 * An empty unit set means world-wide or not safely localized, never "no effect". An empty
	 * inventory denotes a required mod whose behavior could not be identified.
	 */
	record RequiredMod(Revision revision, Map<String, Set<TransferUnit>> requirements) {
		RequiredMod {
			Objects.requireNonNull(revision);
			Map<String, Set<TransferUnit>> copy = new HashMap<>();
			requirements.forEach((name, units) -> {
				if (name.isBlank()) throw new IllegalArgumentException("blank required behavior");
				copy.put(name, Set.copyOf(units));
			});
			requirements = Map.copyOf(copy);
		}
	}

	enum Policy {
		/** Complete persistent and transient continuation state follows the committed simulator. */
		TRANSFERABLE_SIMULATION,
		/** World state stays authoritative on the real server, with supported ordered inputs/results. */
		AUTHORITATIVE_ORDERED_INPUTS_RESULTS,
		/** World state stays authoritative on the real server under an explicit partition/transfer contract. */
		AUTHORITATIVE_PARTITION_TRANSFER,
		/**
		 * A safe mode or adapter keeps the service and effects on the real server. Any effect triggered
		 * by simulation is produced there only after its corresponding result cycle is accepted.
		 */
		HOST_ONLY_SERVICE,
		UNSUPPORTED
	}

	sealed interface Decision permits Classified, Declined { }

	record Classified(Set<TransferUnit> pinnedUnits, Map<Revision, Map<String, Policy>> policies) implements Decision { }

	/** An empty behavior means the required mod has no grounded behavior inventory. */
	record Declined(Revision revision, Optional<String> behavior) implements Decision { }

	/** Only exact revision and behavior matches supply a policy; unmatched declarations prove nothing. */
	static Decision classify(List<RequiredMod> selected, Map<Revision, Map<String, Policy>> declarations) {
		Set<String> selectedIds = new HashSet<>();
		for (RequiredMod mod : selected) {
			if (!selectedIds.add(mod.revision().modId())) {
				throw new IllegalArgumentException("ambiguous selected mod ID: " + mod.revision().modId());
			}
		}

		Set<TransferUnit> pinned = new HashSet<>();
		Map<Revision, Map<String, Policy>> policies = new HashMap<>();
		for (RequiredMod mod : selected) {
			if (mod.requirements().isEmpty()) return new Declined(mod.revision(), Optional.empty());
			var declared = declarations.getOrDefault(mod.revision(), Map.of());
			Map<String, Policy> matched = new HashMap<>();
			for (var requirement : mod.requirements().entrySet()) {
				Policy policy = declared.get(requirement.getKey());
				if (policy != null && policy != Policy.UNSUPPORTED) {
					matched.put(requirement.getKey(), policy);
				} else if (requirement.getValue().isEmpty()) {
					return new Declined(mod.revision(), Optional.of(requirement.getKey()));
				} else {
					pinned.addAll(requirement.getValue());
				}
			}
			if (!matched.isEmpty()) policies.put(mod.revision(), Map.copyOf(matched));
		}
		return new Classified(Set.copyOf(pinned), Map.copyOf(policies));
	}
}
