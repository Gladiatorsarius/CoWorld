package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.inputsync.InputScope;
import gladiatorsarius.coworld.common.inputsync.InputSequencer;
import gladiatorsarius.coworld.common.inputsync.InputWatermark;
import gladiatorsarius.coworld.common.protocol.InputPackets;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The real server's side of the input lane: assign the sequence, forward the action, and keep the floor the owner
 * acknowledged.
 *
 * <p>docs/delta-sync.md fixes the shape. Each target chunk has one authoritative sequence history that outlives an
 * owner generation; the same action retried keeps its ID and sequence; and the owner's acknowledgement is what the
 * real server holds it to. {@link InputSequencer} holds that history per target, and this class keeps one sequencer
 * per chunk, turns a submitted action into the {@link InputPackets.Delivery} to forward, and turns the returned
 * {@link InputPackets.Watermark} back into the acknowledged floor {@link BaselineInputFloors} projects from.
 *
 * <p>Forwarding is scoped: an action for a chunk this class has no route to, or for an owner session and generation
 * that is not the one that target is routed to, is not forwarded at all rather than sent to an owner that would
 * refuse it. A retry of an already acknowledged action has nothing to forward, because the owner has applied it; a
 * retry of a retained one is forwarded again with its original sequence.
 *
 * <p>Moving a target to a new owner generation is a handover decision - the sequencer's {@code commit} with the exact
 * installed snapshot's watermark - and this class does not take it. Nothing here sends a packet, owns a connection,
 * proves the owner applied what it acknowledged, or installs anything; the caller owns all of that, and nothing
 * constructs one yet.
 */
public final class InputRouting {
	/** What happened to one submitted action. */
	public enum Forwarded {
		/** A delivery is ready to send to this target's owner. */
		SENT,
		/** This target is not routed to that owner session and generation, so nothing was assigned. */
		UNROUTED,
		/** The owner already acknowledged this action, so there is nothing left to forward. */
		ALREADY_APPLIED,
		/** The target is paused for a handover: the action is retained and forwarded once routing resumes. */
		HELD
	}

	/** One submitted action and, when it is to be forwarded, the message that carries it. */
	public record Result(Forwarded forwarded, Optional<InputPackets.Delivery> delivery) {
		public Result {
			Objects.requireNonNull(forwarded, "forwarded");
			Objects.requireNonNull(delivery, "delivery");
			if ((forwarded == Forwarded.SENT) != delivery.isPresent()) {
				throw new IllegalArgumentException("a delivery is present exactly when one is forwarded");
			}
		}
	}

	private final Map<ChunkHashComparer.ChunkKey, InputSequencer<ChunkHashComparer.ChunkKey,
		InputPackets.BlockUpdate>> sequencers = new HashMap<>();
	/** Scopes held for a handover, including targets nothing was ever sequenced for yet. */
	private final java.util.Set<InputScope<ChunkHashComparer.ChunkKey>> paused = new java.util.HashSet<>();

	/**
	 * Assign this action a sequence for its target and produce the delivery for that target's owner.
	 *
	 * @param chunk the target chunk, which is the sequencer's target
	 * @param ownerSession the owner session the target is routed to
	 * @param generation that owner's generation
	 * @param cause the stable cause ID the source supplied; a retry keeps it
	 */
	public Result forward(ChunkHashComparer.ChunkKey chunk, UUID ownerSession, long generation, UUID cause,
			InputPackets.BlockUpdate update) {
		Objects.requireNonNull(chunk, "chunk");
		Objects.requireNonNull(ownerSession, "ownerSession");
		Objects.requireNonNull(cause, "cause");
		Objects.requireNonNull(update, "update");
		var scope = new InputScope<>(chunk, ownerSession, generation);
		var sequencer = sequencers.get(chunk);
		if (sequencer == null) {
			sequencer = new InputSequencer<>(scope);
			sequencers.put(chunk, sequencer);
		}
		boolean routed = sequencer.acknowledged().scope().equals(scope);
		if (!routed) return new Result(Forwarded.UNROUTED, Optional.empty());
		long sequence = sequencer.submit(cause, update);
		if (paused.contains(scope)) {
			// The pause may have been remembered before this target had a sequencer, so the sequencer is told now:
			// otherwise the action would be held here and still handed to a resend by the sequencer's own retention.
			sequencer.pause(scope);
			return new Result(Forwarded.HELD, Optional.empty());
		}
		var assigned = sequencer.delivery(scope, sequence);
		if (assigned.isEmpty()) {
			return new Result(sequence <= sequencer.acknowledged().lastAppliedSequence()
				? Forwarded.ALREADY_APPLIED : Forwarded.HELD, Optional.empty());
		}
		var delivery = assigned.get();
		return new Result(Forwarded.SENT, Optional.of(new InputPackets.Delivery(wireScope(delivery.scope()),
			delivery.sequence(), delivery.cause(), encode(delivery.payload()))));
	}

	/**
	 * The deliveries this owner has not acknowledged yet, in target-local order, for a resend. Retention is the only
	 * record of an action the owner never answered: a delivery lost on the way leaves the sequence unacknowledged, so
	 * the same action goes out again with the same sequence and the same cause, and the owner's deduplication keeps it
	 * to one application.
	 */
	public java.util.List<InputPackets.Delivery> replay(UUID ownerSession) {
		Objects.requireNonNull(ownerSession, "ownerSession");
		var deliveries = new java.util.ArrayList<InputPackets.Delivery>();
		for (var sequencer : sequencers.values()) {
			var scope = sequencer.acknowledged().scope();
			if (!scope.ownerSession().equals(ownerSession)) continue;
			for (var delivery : sequencer.replay(scope)) {
				deliveries.add(new InputPackets.Delivery(wireScope(delivery.scope()), delivery.sequence(),
					delivery.cause(), encode(delivery.payload())));
			}
		}
		return deliveries;
	}

	/**
	 * Take one acknowledgement from an owner.
	 *
	 * @return false when the watermark names another target, a scope this target is not routed to, or a sequence the
	 * 	sequencer never assigned, in which case nothing is acknowledged
	 */
	public boolean acknowledge(InputPackets.Watermark watermark) {
		Objects.requireNonNull(watermark, "watermark");
		InputPackets.Scope scope = watermark.scope();
		var chunk = new ChunkHashComparer.ChunkKey(scope.dimension(),
			new net.minecraft.world.level.ChunkPos(scope.x(), scope.z()));
		var sequencer = sequencers.get(chunk);
		if (sequencer == null) return false;
		return sequencer.acknowledge(new InputWatermark<>(
			new InputScope<>(chunk, scope.ownerSession(), scope.generation()),
			watermark.lastAppliedSequence()));
	}

	/**
	 * Hold this target's inputs for a handover. Actions submitted while paused keep their sequence and are forwarded
	 * once routing resumes; the owner that ends up committed receives them.
	 *
	 * @return false when this target is not routed to that owner session and generation
	 */
	public boolean pause(ChunkHashComparer.ChunkKey chunk, UUID ownerSession, long generation) {
		Objects.requireNonNull(chunk, "chunk");
		var scope = scopeOf(chunk, ownerSession, generation);
		// A target that has never been sequenced has no sequencer to pause, and the first action of a handover can
		// arrive before anything was ever sent for the chunk. The pause is remembered anyway, so that action is held
		// instead of being forwarded to the owner that is stopping.
		var sequencer = sequencers.get(chunk);
		if (sequencer == null) {
			paused.add(scope);
			return true;
		}
		if (!sequencer.pause(scope)) {
			paused.remove(scope);
			return false;
		}
		paused.add(scope);
		return true;
	}

	/**
	 * Whether this target is held for a handover right now, so an action waiting for it is waiting for the routing
	 * rather than for an answer from an owner that is stopping.
	 */
	public boolean paused(ChunkHashComparer.ChunkKey chunk) {
		Objects.requireNonNull(chunk, "chunk");
		for (var scope : paused) {
			if (scope.target().equals(chunk)) return true;
		}
		return false;
	}

	/** Resume a paused target without reassigning it. */
	public boolean resume(ChunkHashComparer.ChunkKey chunk, UUID ownerSession, long generation) {
		Objects.requireNonNull(chunk, "chunk");
		var scope = scopeOf(chunk, ownerSession, generation);
		paused.remove(scope);
		var sequencer = sequencers.get(chunk);
		return sequencer == null || sequencer.resume(scope);
	}

	/**
	 * Move one target to a new owner generation, on the exact snapshot watermark the caller installed.
	 *
	 * <p>The installed watermark is the only evidence of what the new owner starts from, so it must name this target
	 * and the session that is handing it over, and the sequencer refuses one that does not cover every payload it has
	 * already discarded or that reaches past what it ever assigned. That is what keeps a handover from dropping an
	 * input or handing one over twice.
	 *
	 * @return false when this target was never sequenced, is not routed to the expected session and generation, the
	 * 	next scope does not advance the generation, or the installed watermark is not this target's own
	 */
	public boolean commit(ChunkHashComparer.ChunkKey chunk, UUID expectedSession, long expectedGeneration,
			UUID nextSession, long nextGeneration, InputPackets.Watermark installed) {
		Objects.requireNonNull(chunk, "chunk");
		Objects.requireNonNull(expectedSession, "expectedSession");
		Objects.requireNonNull(nextSession, "nextSession");
		Objects.requireNonNull(installed, "installed");
		var sequencer = sequencers.get(chunk);
		if (sequencer == null) return false;
		InputPackets.Scope baseline = installed.scope();
		if (!baseline.dimension().equals(chunk.dimension()) || baseline.x() != chunk.position().x()
			|| baseline.z() != chunk.position().z()) return false;
		if (!baseline.ownerSession().equals(expectedSession)) return false;
		return sequencer.commit(scopeOf(chunk, expectedSession, expectedGeneration),
			scopeOf(chunk, nextSession, nextGeneration),
			new InputWatermark<>(scopeOf(chunk, baseline.ownerSession(), baseline.generation()),
				installed.lastAppliedSequence()));
	}

	/**
	 * Take this target out of this routing so another session's routing can own it, committed to the next scope on the
	 * floor this routing itself acknowledged.
	 *
	 * <p>A handover moves a target between sessions, and each session has its own routing, so the sequence history has
	 * to travel with the target: leaving it here would route the new owner's actions to a session that no longer owns
	 * the chunk. The watermark is built here, from this routing's own acknowledged floor, because that is the only
	 * evidence the real server has of what the owner applied before it let go.
	 *
	 * @return the sequencer to adopt, or null when this routing has no such target or it is not routed to that session
	 */
	InputSequencer take(ChunkHashComparer.ChunkKey chunk, UUID expectedSession, UUID nextSession, long nextGeneration) {
		var sequencer = sequencers.get(Objects.requireNonNull(chunk, "chunk"));
		if (sequencer == null) return null;
		var current = sequencer.acknowledged().scope();
		if (!current.ownerSession().equals(expectedSession)) return null;
		var installed = new InputPackets.Watermark(new InputPackets.Scope(chunk.dimension(),
			chunk.position().x(), chunk.position().z(), current.ownerSession(), current.generation()),
			sequencer.acknowledged().lastAppliedSequence());
		if (!commit(chunk, current.ownerSession(), current.generation(), nextSession, nextGeneration, installed)) {
			return null;
		}
		sequencers.remove(chunk);
		paused.remove(current);
		return sequencer;
	}

	/** Adopt a target another routing handed over, so this session's routing answers for it from now on. */
	void adopt(ChunkHashComparer.ChunkKey chunk, InputSequencer sequencer) {
		Objects.requireNonNull(chunk, "chunk");
		Objects.requireNonNull(sequencer, "sequencer");
		sequencers.put(chunk, sequencer);
	}

	/**
	 * The acknowledged floor per target, which is the map {@link BaselineInputFloors#project} takes as its
	 * authoritative watermarks. A target with nothing acknowledged yet reports a floor of zero, which is a real floor.
	 */
	public Map<ChunkHashComparer.ChunkKey, InputWatermark<ChunkHashComparer.ChunkKey>> floors() {
		var floors = new HashMap<ChunkHashComparer.ChunkKey, InputWatermark<ChunkHashComparer.ChunkKey>>();
		for (var entry : sequencers.entrySet()) floors.put(entry.getKey(), entry.getValue().acknowledged());
		return Map.copyOf(floors);
	}

	/** The scope one target is routed to, or empty when nothing has been submitted for it. */
	public Optional<InputScope<ChunkHashComparer.ChunkKey>> route(ChunkHashComparer.ChunkKey chunk) {
		var sequencer = sequencers.get(Objects.requireNonNull(chunk, "chunk"));
		return sequencer == null ? Optional.empty() : Optional.of(sequencer.acknowledged().scope());
	}

	private static InputScope<ChunkHashComparer.ChunkKey> scopeOf(ChunkHashComparer.ChunkKey chunk, UUID ownerSession,
			long generation) {
		return new InputScope<>(chunk, Objects.requireNonNull(ownerSession, "ownerSession"), generation);
	}

	private static InputPackets.Scope wireScope(InputScope<ChunkHashComparer.ChunkKey> scope) {
		return new InputPackets.Scope(scope.target().dimension(), scope.target().position().x(),
			scope.target().position().z(), scope.ownerSession(), scope.generation());
	}

	private static byte[] encode(InputPackets.BlockUpdate update) {
		FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
		try {
			InputPackets.BlockUpdate.CODEC.encode(buf, update);
			byte[] bytes = new byte[buf.readableBytes()];
			buf.readBytes(bytes);
			return bytes;
		} finally {
			buf.release();
		}
	}
}
