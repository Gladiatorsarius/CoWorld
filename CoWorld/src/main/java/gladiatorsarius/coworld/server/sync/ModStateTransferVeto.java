package gladiatorsarius.coworld.server.sync;

import java.util.Collections;
import java.util.Objects;
import java.util.Set;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.sync.ModStateClassifier.Classified;
import gladiatorsarius.coworld.server.sync.ModStateClassifier.Decision;
import gladiatorsarius.coworld.server.sync.ModStateClassifier.Declined;

/** A mod-state policy veto for a whole offloading candidate, not for hand-back to the real server. */
final class ModStateTransferVeto {
	private ModStateTransferVeto() {
	}

	/**
	 * The caller must supply the exact whole unit and establish complete, current and applicable
	 * classification evidence before use in a live flow. If that cannot be established, it must
	 * decline offloading. A false result means only that this policy did not veto the unit;
	 * it establishes neither loader readiness, adapter support nor ownership permission.
	 */
	static boolean vetoes(Decision decision, TransferUnit candidate) {
		Objects.requireNonNull(candidate, "candidate");
		return switch (decision) {
			case Declined ignored -> true;
			case Classified classified -> overlapsPin(classified.pinnedUnits(), candidate);
		};
	}

	private static boolean overlapsPin(Set<TransferUnit> pinnedUnits, TransferUnit candidate) {
		for (TransferUnit pin : pinnedUnits) {
			if (candidate.dimension().equals(pin.dimension())
				&& !Collections.disjoint(candidate.chunks(), pin.chunks())) return true;
		}
		return false;
	}
}
