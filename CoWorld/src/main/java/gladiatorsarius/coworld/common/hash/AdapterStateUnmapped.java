package gladiatorsarius.coworld.common.hash;

/**
 * The adapter's mapping cannot describe this piece of a chunk's own state at all: a behavior with no bridge into this
 * build's tables, an entry that is not a behavior, a random source kind the mapping does not name, or a snapshot whose
 * shape and entries this build could not have written. The capture of that state is refused rather than written short,
 * and it is its own type because the refusal is permanent - none of those is a property of the tick, so a later attempt
 * at the same state meets the same refusal.
 *
 * <p>What is deliberately <em>not</em> this type is a child the mapping has no entry for that is running at that tail.
 * Its state cannot be carried this tick, but an idle child with no entry is skipped rather than refused, and the next
 * tail may find it idle, so that refusal stays an ordinary {@link IllegalStateException} and stays retryable.
 * {@link CompositeBehaviorCapture#runningUnmapped} is that one.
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
