package gladiatorsarius.coworld.common.hash;

/**
 * The adapter has no mapping for a piece of a chunk's own state, so the capture of that state is refused rather than
 * written short. It is its own type because the refusal is permanent for that state: the mapping is a property of the
 * adapter and the state, not of the tick, so a later attempt at the same state meets the same refusal.
 *
 * <p>It is thrown from the capture classes where a decoded state does not have the shape the mapping describes. A
 * caller that only has to survive it contains it the way it contains any read, and
 * {@link ResidentChunkSourceTrack} wraps every throw from its own capture in
 * {@link ResidentChunkSourceTrack.CaptureUnavailable}; the install's own recaptures let it arrive as itself, so the
 * destination reads it as the one refusal it can never recover from.
 */
public final class AdapterStateUnmapped extends IllegalStateException {
	public AdapterStateUnmapped(String message) {
		super(message);
	}
}
