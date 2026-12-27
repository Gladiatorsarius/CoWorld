package gladiatorsarius.coworld.client.handshake;

import gladiatorsarius.coworld.common.simdistance.SimulationDistanceUpdate;

import java.util.Optional;
import java.util.UUID;

/**
 * Reports the client's simulation distance after Accept, once per change (coremodel.md, "Simulation
 * distance update").
 *
 * <p>The join-time Hello carries the first distance, so the sender records it when the Hello goes out and
 * reports only later changes. A change during the handshake is therefore reported once the session is
 * accepted instead of being lost. The sequence is per live session and restarts on the next Accept,
 * because it belongs to that session and the server keeps only the session's last accepted value.
 */
public final class SimulationDistanceSender {
	private UUID sessionId;
	private long sequence;
	private int reportedDistance = -1;

	/** Records the distance the join-time Hello carried. */
	public void hello(int simulationDistance) {
		reportedDistance = simulationDistance;
	}

	/** Binds the sender to a freshly accepted session. */
	public void accept(UUID acceptedSessionId) {
		sessionId = acceptedSessionId;
		sequence = 0;
	}

	public void disconnect() {
		sessionId = null;
		sequence = 0;
		reportedDistance = -1;
	}

	/** The update to send for this distance, or empty when there is no accepted session or nothing changed. */
	public Optional<SimulationDistanceUpdate> poll(int simulationDistance) {
		if (sessionId == null || simulationDistance == reportedDistance) return Optional.empty();
		reportedDistance = simulationDistance;
		sequence++;
		return Optional.of(SimulationDistanceUpdate.of(sessionId, simulationDistance, sequence));
	}
}
