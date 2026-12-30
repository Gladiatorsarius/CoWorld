package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.log.CoWorldLog;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** A one-shot source capture at the next native Fabric tail for an exact level. */
public final class NativeTailCapture {
	private static final Map<ServerLevel, Pending> pending = new IdentityHashMap<>();
	private static boolean registered;

	private NativeTailCapture() {}

	public static synchronized void register() {
		if (registered) return;
		ServerTickEvents.END_LEVEL_TICK.register(NativeTailCapture::atLevelTail);
		ServerLevelEvents.UNLOAD.register((server, level) -> dropLevel(level));
		registered = true;
	}

	/** Observed native level time and detached canonical bytes, not a logical tick or ownership receipt. */
	public record Captured(long gameTime, byte[] canonicalBytes) {}

	/** Columns already reported as unreadable, so a column that stays queued is named once rather than every tail. */
	private static final java.util.Set<String> warnedColumns = java.util.concurrent.ConcurrentHashMap.newKeySet();

	@FunctionalInterface
	public interface Cancellation {
		/** Cancel this exact request on its server thread, if still pending. */
		boolean cancel();
	}

	/**
	 * Arm one request for this exact resident chunk and the level's next native tail. A mismatched native time,
	 * retired request, replaced/unloaded chunk or rejected adapter capture produces no result and is not retried.
	 * The sink runs synchronously in the tail callback only on success. It must not block or publish stale data.
	 *
	 * <p>The caller owns eligibility, including normal tick progress when required by its protocol, exact entity
	 * membership, and the authoritative RNG partition. The source light read excludes overlapping native publication;
	 * the caller still excludes relevant dispatcher/border work throughout the capture. The server-thread guard must
	 * accept only while those inputs and the current attempt remain valid. No caller may end that protection
	 * concurrently with the synchronous capture. The Fabric tail does not itself supply any of those guarantees,
	 * grant authority, pause the level, or start delta tracking. For a declined request no sink is invoked.
	 */
	public static Cancellation arm(ServerLevel level, LevelChunk chunk, long expectedGameTime,
			List<? extends Entity> entities, RngCapture.Partitions partitions, BooleanSupplier eligible,
			Consumer<Captured> sink) {
		requireThread(level);
		Objects.requireNonNull(partitions, "partitions");
		Objects.requireNonNull(eligible, "eligible");
		Objects.requireNonNull(sink, "sink");
		if (expectedGameTime < 0 || !resident(level, chunk)) {
			throw new IllegalArgumentException("expected native time and a resident chunk in the exact level");
		}
		var request = new Pending(chunk, expectedGameTime, List.copyOf(entities), partitions, eligible, sink);
		synchronized (NativeTailCapture.class) {
			if (!registered) throw new IllegalStateException("native tail capture is not registered");
			if (pending.putIfAbsent(level, request) != null) {
				throw new IllegalStateException("native tail capture is already armed for this level");
			}
		}
		return () -> cancel(level, request);
	}

	private static boolean cancel(ServerLevel level, Pending request) {
		requireThread(level);
		synchronized (NativeTailCapture.class) {
			if (request.running || pending.get(level) != request) return false;
			pending.remove(level);
			return true;
		}
	}

	private static synchronized void dropLevel(ServerLevel level) {
		pending.remove(level);
		// A level going away is the one moment this record can be dropped wholesale: the columns it names belong to
		// that world, and a static set otherwise outlives a server restart and stays quiet for columns it never saw.
		warnedColumns.clear();
	}

	private static void atLevelTail(ServerLevel level) {
		AdapterRngRouting.tick(level.getGameTime());
		Pending request;
		synchronized (NativeTailCapture.class) {
			request = pending.get(level);
			if (request == null || request.running) return;
			request.running = true;
		}
		try {
			requireThread(level);
			if (!matches(level, request) || !request.eligible.getAsBoolean()) return;
			byte[] bytes;
			try {
				bytes = ChunkSnapshotCapture.captureAtTickTail(level, request.chunk, request.expectedGameTime,
					request.entities, request.partitions);
			} catch (NeighborUpdateBoundary.Pending pending) {
				// One unit cannot be captured at this boundary: decline it with what the read saw rather than failing
				// the tail. The request is consumed either way, so the caller re-arms when it wants another try.
				CoWorldLog.debug("[adapter] native tail capture declined: neighbor updates pending stack={} "
					+ "addedThisLayer={} count={}", pending.counts().stack(), pending.counts().addedThisLayer(),
					pending.counts().count());
				return;
			} catch (PublishedLightGate.Busy busy) {
				if (busy.gate()) {
					CoWorldLog.debug("[adapter] native tail capture declined: light publication busy");
				} else if (warnedColumns.add(request.chunk.getLevel().dimension().identifier() + "@"
						+ request.chunk.getPos())) {
					// A column that has not settled is not the gate's expected one-shot refusal, so it is worth a
					// warning - once. A caller that re-arms every tick would otherwise say the same thing every tick
					// for as long as the column stays queued.
					CoWorldLog.warn("[adapter] native tail capture declined: {}", busy.getMessage());
				}
				return;
			}
			if (matches(level, request) && request.eligible.getAsBoolean()) {
				warnedColumns.remove(level.dimension().identifier() + "@" + request.chunk.getPos());
				request.sink.accept(new Captured(request.expectedGameTime, bytes));
			}
		} catch (RuntimeException failure) {
			CoWorldLog.warn("[adapter] native tail capture failed in capture or its callback");
		} finally {
			synchronized (NativeTailCapture.class) {
				if (pending.get(level) == request) pending.remove(level);
			}
		}
	}

	private static boolean matches(ServerLevel level, Pending request) {
		return level.getGameTime() == request.expectedGameTime && resident(level, request.chunk);
	}

	private static boolean resident(ServerLevel level, LevelChunk chunk) {
		var pos = chunk.getPos();
		return level.getServer().getLevel(level.dimension()) == level && chunk.getLevel() == level
			&& level.getChunkSource().getChunkNow(pos.x(), pos.z()) == chunk;
	}

	private static void requireThread(ServerLevel level) {
		if (!level.getServer().isSameThread()) throw new IllegalStateException("not the native level's server thread");
	}

	private static final class Pending {
		private final LevelChunk chunk;
		private final long expectedGameTime;
		private final List<? extends Entity> entities;
		private final RngCapture.Partitions partitions;
		private final BooleanSupplier eligible;
		private final Consumer<Captured> sink;
		private boolean running;

		private Pending(LevelChunk chunk, long expectedGameTime, List<? extends Entity> entities,
				RngCapture.Partitions partitions, BooleanSupplier eligible, Consumer<Captured> sink) {
			this.chunk = chunk;
			this.expectedGameTime = expectedGameTime;
			this.entities = entities;
			this.partitions = partitions;
			this.eligible = eligible;
			this.sink = sink;
		}
	}
}
