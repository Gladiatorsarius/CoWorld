package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.server.playerborder.CrossingPredictor.Assignment;
import gladiatorsarius.coworld.server.playerborder.CrossingPredictor.OwnerLookup;
import gladiatorsarius.coworld.server.playerborder.CrossingPredictor.Position;

import java.util.Objects;

/**
 * Per-player policy on the coordinator thread that commits ownership changes and grants ticks.
 * The caller orders chunk-owner commits before the grant or after the granted tick, never during it.
 * Simulator identities must distinguish authenticated sessions if an install is lost on reconnect.
 * No simulation, state I/O or chunk changes happen here.
 */
public final class PlayerAuthorityTracker<T> {
    /** Cancel before starting a replacement standby. A null side needs no action. */
    public record StandbyChange<T>(T cancel, T start) {
    }

    /** Keep this exact ticket on the final-state install path. Tick N belongs to source. */
    public record Transfer<T>(T source, T destination, long destinationGeneration, long completedTick,
                              Position position, boolean teleport) {
    }

    /** Only non-null simulator grants a tick. A new transfer, if present, supersedes the previous one. */
    public record TickStart<T>(T simulator, T cancelStandby, Transfer<T> transfer) {
    }

    /** Cancel any superseded standby first, then send a transfer if present. */
    public record TickCompletion<T>(T cancelStandby, Transfer<T> transfer) {
    }

    private final OwnerLookup<T> owners;
    private final int predictionTicks;
    private final StandbyChange<T> noStandbyChange = new StandbyChange<>(null, null);
    private final TickCompletion<T> unchanged = new TickCompletion<>(null, null);
    private final TickStart<T> blocked = new TickStart<>(null, null, null);
    private T owner;
    private TickStart<T> grant;
    private T standby;
    private Transfer<T> pending;
    private Position lastPosition;
    private long nextTick;
    private boolean lastTeleport;
    private boolean inTick;
    private boolean installed;
    /** The last committed answer this tracker read, kept while the ledger says nothing has moved. */
    private Assignment<T> readAssignment;
    private String readDimension;
    private int readChunkX;
    private int readChunkZ;
    private long readCommits;

    /** Source holds the initial state through firstTick - 1, including at bootstrap with firstTick = 0. */
    public PlayerAuthorityTracker(T owner, Position initialPosition, long firstTick, int predictionTicks,
                                  OwnerLookup<T> owners) {
        if (firstTick < 0 || firstTick == Long.MAX_VALUE || predictionTicks < 0) {
            throw new IllegalArgumentException("Invalid first tick or prediction horizon");
        }
        this.owner = Objects.requireNonNull(owner);
        this.grant = new TickStart<>(owner, null, null);
        this.lastPosition = Objects.requireNonNull(initialPosition);
        nextTick = firstTick;
        this.predictionTicks = predictionTicks;
        this.owners = Objects.requireNonNull(owners);
    }

    /** The current player authority. Only tryBeginTick grants permission to simulate a tick. */
    public T owner() {
        return owner;
    }

    public StandbyChange<T> updateStandby(Position position, double velocityX, double velocityZ) {
        if (pending != null) {
            return noStandbyChange;
        }
        T predicted = CrossingPredictor.destination(position, velocityX, velocityZ, predictionTicks, owner, owners);
        if (Objects.equals(standby, predicted)) {
            return noStandbyChange;
        }
        var change = new StandbyChange<>(standby, predicted);
        standby = predicted;
        return change;
    }

    /** Claims the exact next tick once, after rechecking its occupied chunk against committed ownership. */
    public TickStart<T> tryBeginTick(long tick) {
        if (tick != nextTick || tick == Long.MAX_VALUE || inTick) {
            return blocked;
        }
        Assignment<T> destination = committedAssignment(lastPosition);
        Transfer<T> previous = pending;
        T cancel = reviseTransfer(destination, lastPosition, tick - 1, lastTeleport);
        if (pending != null && !installed) {
            return previous == pending && cancel == null ? blocked : new TickStart<>(null, cancel, pending);
        }
        if (pending != null) {
            owner = pending.destination();
            grant = new TickStart<>(owner, null, null);
            pending = null;
            installed = false;
            standby = null;
        }
        inTick = true;
        return startWith(cancel);
    }

    /**
     * The start this tick answers: the grant it already had, or a start that carries the standby it cancelled. The
     * comparison is equivalent under mutation - both answers carry the same three fields whenever a grant exists, and
     * the state where they differ is one where the only caller dereferences a null answer anyway - so the gate excludes
     * this helper alone rather than the whole tick.
     */
    private TickStart<T> startWith(T cancel) {
        return cancel == null ? grant : new TickStart<>(owner, cancel, null);
    }

    /**
     * Call after the source finishes all of N. Teleports are part of that authoritative tick;
     * a caller receiving an out-of-tick teleport must order it into an authoritative tick first.
     */
    public TickCompletion<T> completeTick(T simulator, long tick, Position position, boolean teleport) {
        if (!inTick || tick != nextTick || !owner.equals(simulator)) {
            throw new IllegalStateException("Only the active simulator can complete its claimed tick");
        }
        Assignment<T> destination = committedAssignment(position);
        T cancel = reviseTransfer(destination, position, tick, teleport);
        if (teleport && standby != null) {
            cancel = standby;
            standby = null;
        }
        lastPosition = position;
        lastTeleport = teleport;
        inTick = false;
        nextTick++;
        return cancel == null && pending == null ? unchanged : new TickCompletion<>(cancel, pending);
    }

    /**
     * The committed assignment at a position, read again only when it can have changed. The ledger counts every move of
     * committed ownership and says nothing else can change a chunk's owner or generation, so the last answer stands
     * while that count does not move and the player is still in the same chunk. A player who stands still therefore
     * reads the ledger once instead of twice per tick, and the tick's own read answers the next tick's grant as well.
     */
    private Assignment<T> committedAssignment(Position position) {
        long commits = owners.commits();
        int chunkX = position.chunkX();
        int chunkZ = position.chunkZ();
        if (commits >= 0 && commits == readCommits && readAssignment != null
                && chunkX == readChunkX && chunkZ == readChunkZ && position.dimension().equals(readDimension)) {
            return readAssignment;
        }
        Assignment<T> assignment = CrossingPredictor.assignmentAt(owners, position.dimension(), chunkX, chunkZ);
        readAssignment = assignment;
        readDimension = position.dimension();
        readChunkX = chunkX;
        readChunkZ = chunkZ;
        readCommits = commits;
        return assignment;
    }

    private T reviseTransfer(Assignment<T> assignment, Position position, long completedTick, boolean teleport) {
        T destination = assignment.owner();
        boolean crossing = !owner.equals(destination);
        if (crossing && pending != null && pending.destination().equals(destination)
                && pending.destinationGeneration() == assignment.generation()) {
            return null;
        }
        boolean superseded = pending != null;
        pending = crossing ? new Transfer<>(owner, destination, assignment.generation(), completedTick, position, teleport) : null;
        installed = false;
        if (standby != null && (superseded || (crossing && !standby.equals(destination)))) {
            T cancel = standby;
            standby = null;
            return cancel;
        }
        return null;
    }

    /**
     * Trusted coordinator only: first authenticate the destination session and match the ack to
     * this player, this ticket (including destination generation) and its installed-through tick.
     * The ack must follow the full install.
     */
    public boolean confirmFinalInstall(T destination, Transfer<T> transfer) {
        if (pending == null || transfer != pending || installed || !pending.destination().equals(destination)) {
            return false;
        }
        installed = true;
        return true;
    }
}
