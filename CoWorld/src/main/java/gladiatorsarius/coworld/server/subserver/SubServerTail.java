package gladiatorsarius.coworld.server.subserver;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.Objects;
import java.util.function.BiPredicate;
import java.util.function.Consumer;

/**
 * The child's end-of-tick work, in the order the halves depend on each other.
 *
 * <p>{@code docs/entity-handover.md} installs a group before any member starts the next tick, and a chunk's install is
 * verified at a later tail once the engine has published the light it queued. So one tail verifies what an earlier
 * tail installed, then does the group work, then installs this tail's snapshots.
 *
 * <p>The group work is deliberately not conditional on a snapshot being pending. A settled child has no snapshot
 * waiting most of the time, and it still receives groups that must be installed before their members tick, and still
 * holds groups whose lead left and must be offered back. Putting the group work behind the snapshot guard meant
 * neither happened until an unrelated chunk install came along.
 *
 * <p>This is the seam a test can drive: the ordering lives here rather than inside the agent's tick handler, so a case
 * can queue a group with no snapshot pending and watch it install.
 */
public final class SubServerTail {
	/** How often a held group is checked for a lead that left this child's chunks. */
	public static final int GROUP_RETURN_INTERVAL_TICKS = 20;

	private final SubServerSnapshotInstall.Intake snapshots;
	private final SubServerGroupInstall groups;
	private final SubServerSnapshotInstall.Intake.Installer installer;
	private final SubServerSnapshotInstall.Intake.Verifier verifier;
	private final Consumer<SubServerSnapshotInstall.Intake.Attempt> settled;

	public SubServerTail(SubServerSnapshotInstall.Intake snapshots, SubServerGroupInstall groups,
			SubServerSnapshotInstall.Intake.Installer installer,
			SubServerSnapshotInstall.Intake.Verifier verifier,
			Consumer<SubServerSnapshotInstall.Intake.Attempt> settled) {
		this.snapshots = Objects.requireNonNull(snapshots, "snapshots");
		this.groups = Objects.requireNonNull(groups, "groups");
		this.installer = Objects.requireNonNull(installer, "installer");
		this.verifier = Objects.requireNonNull(verifier, "verifier");
		this.settled = Objects.requireNonNull(settled, "settled");
	}

	/**
	 * One tail at this tick.
	 *
	 * @param owned whether this child owns the chunk, which is what decides a group has left it
	 */
	public void tail(long tick, BiPredicate<Identifier, ChunkPos> owned) {
		Objects.requireNonNull(owned, "owned");
		for (var attempt : snapshots.verifyAtTickTail(verifier)) settled.accept(attempt);
		groups.drain();
		if (tick % GROUP_RETURN_INTERVAL_TICKS == 0) groups.returning(owned, tick);
		if (snapshots.waiting() == 0) return;
		for (var attempt : snapshots.drainAtTickTail(installer)) settled.accept(attempt);
	}
}
