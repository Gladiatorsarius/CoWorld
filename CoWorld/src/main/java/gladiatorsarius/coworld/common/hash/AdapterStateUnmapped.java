package gladiatorsarius.coworld.common.hash;

/**
 * The adapter's mapping has no entry for this piece of a chunk's own state at all - the class is one it does not name,
 * or the state does not have the shape the mapping describes - so the capture of that state is refused rather than
 * written short. It is its own type because that refusal is permanent: a missing entry is a property of the adapter and
 * the state, not of the tick, so a later attempt at the same state meets the same refusal.
 *
 * <p>What is deliberately <em>not</em> this type is a child the adapter does map but that is running right now: its
 * state exists and cannot be carried this tick, and a later tail may find it idle, so that refusal stays an ordinary
 * {@link IllegalStateException} and stays retryable. {@link CompositeBehaviorCapture#runningUnmapped} is that one.
 *
 * <p>A caller that only has to survive it contains it the way it contains any read, and
 * {@link ResidentChunkSourceTrack} wraps every throw from its own capture in
 * {@link ResidentChunkSourceTrack.CaptureUnavailable}; the install's own recaptures let it arrive as itself, so the
 * destination reads it as the one refusal it can never recover from.
 */
public final class AdapterStateUnmapped extends IllegalStateException {
	public AdapterStateUnmapped(String message) {
		super(message);
	}
}
