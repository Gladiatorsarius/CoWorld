package gladiatorsarius.coworld.client.deltasync;

import net.minecraft.world.level.block.state.BlockState;

/**
 * What this client should do with one relayed record at one position, given what its own copy holds.
 *
 * <p>A player's own action is predicted locally before the real server answers, so by the time the authoritative
 * record comes back the client may already hold the state the record names. That is not a mismatch to drop: the
 * prediction and the server agree, and the record is simply applied already. Anything else that is not the state the
 * record expects is a real mismatch, and the client refuses it rather than forcing a state onto a slot it does not
 * understand.
 */
public final class RelayedSlotReconciliation {
	/** What to do with one record. */
	public enum Decision {
		/** The slot holds the state the record expects: write the record's target state. */
		WRITE,
		/** The slot already holds the target state, which is what a prediction leaves behind: nothing to do. */
		ALREADY_APPLIED,
		/** The slot holds neither: the record is refused. */
		REFUSED
	}

	private RelayedSlotReconciliation() {
	}

	/** Decide one record against the state this client's copy holds now. */
	public static Decision decide(BlockState current, BlockState from, BlockState to) {
		if (current == from) return Decision.WRITE;
		if (current == to) return Decision.ALREADY_APPLIED;
		return Decision.REFUSED;
	}
}
