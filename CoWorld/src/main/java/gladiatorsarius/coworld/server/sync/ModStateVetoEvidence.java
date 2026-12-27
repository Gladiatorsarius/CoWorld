package gladiatorsarius.coworld.server.sync;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.sync.SyncIdentity;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.sync.ModStateClassifier.Decision;
import gladiatorsarius.coworld.server.sync.ModStateClassifier.Policy;
import gladiatorsarius.coworld.server.sync.ModStateClassifier.RequiredMod;
import gladiatorsarius.coworld.server.sync.ModStateClassifier.Revision;

/** Detached evidence for the mod-state veto on new offloading, never on hand-back. */
final class ModStateVetoEvidence {
	/**
	 * Local identity for one applicable authoritative inventory (including localization) and set of
	 * compatibility declarations. The caller owns this identity: replace it whenever either source
	 * or its applicability changes, and supply no current scope when either source is unverified.
	 * Obtain the current identity independently of stored evidence. Neither matching execution files
	 * nor a cache receipt establishes it.
	 */
	static final class Applicability { }

	static final class Scope {
		private final SyncIdentity identity;
		private final byte[] executionRevision;
		private final Applicability applicability;

		/** Use the authoritative sync manifest's existing revision ID, not a new policy hash. */
		Scope(SyncIdentity identity, byte[] executionRevision, Applicability applicability) {
			this.identity = Objects.requireNonNull(identity, "identity");
			if (executionRevision == null || executionRevision.length != SyncPackets.HASH_BYTES) {
				throw new IllegalArgumentException("invalid execution revision");
			}
			this.executionRevision = executionRevision.clone();
			this.applicability = Objects.requireNonNull(applicability, "applicability");
		}

		private boolean matches(Scope current) {
			return applicability == current.applicability && identity.equals(current.identity)
				&& Arrays.equals(executionRevision, current.executionRevision);
		}
	}

	private final Scope scope;
	private final Decision decision;

	private ModStateVetoEvidence(Scope scope, Decision decision) {
		this.scope = scope;
		this.decision = decision;
	}

	/** Classify the complete authoritative inputs from the same caller-established scope. */
	static ModStateVetoEvidence classify(Scope scope, List<RequiredMod> selected,
			Map<Revision, Map<String, Policy>> declarations) {
		Objects.requireNonNull(scope, "scope");
		Objects.requireNonNull(selected, "selected");
		Objects.requireNonNull(declarations, "declarations");
		return new ModStateVetoEvidence(scope, ModStateClassifier.classify(selected, declarations));
	}

	/**
	 * The caller must use the current authoritative scope and exact whole candidate at the offloading
	 * check and keep that scope current while using the result. A false result only means this policy
	 * did not veto, not loader or adapter readiness or any ownership permission.
	 */
	static boolean vetoes(ModStateVetoEvidence evidence, Scope current, TransferUnit candidate) {
		return evidence == null || current == null || candidate == null || !evidence.scope.matches(current)
			|| ModStateTransferVeto.vetoes(evidence.decision, candidate);
	}
}
