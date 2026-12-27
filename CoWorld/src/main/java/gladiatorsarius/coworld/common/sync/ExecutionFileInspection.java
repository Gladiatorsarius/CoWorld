package gladiatorsarius.coworld.common.sync;

import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Revalidates and retains one cache revision while reading its runtime file description. */
public final class ExecutionFileInspection {
	/** File metadata only: no path, open pin, compatibility decision or startup authority. */
	public record Details(UUID session, String revision, String minecraft, String runtimeArtifact,
						  long artifactBytes, int selectedFiles) { }

	private final CachePins pins;

	public ExecutionFileInspection() {
		this(CachePins.SHARED);
	}

	ExecutionFileInspection(CachePins pins) {
		this.pins = pins;
	}

	/** Called on the client thread. Only the lock-free retention probe may run on the writer. */
	public void inspect(SyncAttempt attempt, BooleanSupplier retained, BooleanSupplier liveOnClient,
						Consumer<Optional<Details>> completion) {
		SyncAttempt.VerifiedRevision expected = liveOnClient.getAsBoolean()
			? attempt.verifiedRevision().orElse(null) : null;
		attempt.prepareRevision(expected, pins, retained, result -> {
			Optional<Details> details = Optional.empty();
			if (result.isPresent()) {
				try (var prepared = result.orElseThrow()) {
					if (liveOnClient.getAsBoolean()) {
						details = prepared.currentRevision().map(ExecutionFileInspection::describe);
					}
				}
			}
			completion.accept(details.isPresent() && liveOnClient.getAsBoolean() ? details : Optional.empty());
		});
	}

	private static Details describe(SyncAttempt.VerifiedRevision verified) {
		var manifest = verified.manifest();
		var artifact = manifest.runtimeArtifact();
		return new Details(manifest.sessionId(), HexFormat.of().formatHex(manifest.revisionId()),
			manifest.minecraftVersion(), artifact.name(), artifact.storedLength(), manifest.manifest().size());
	}
}
