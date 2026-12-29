package gladiatorsarius.coworld.client.rejoin;

import gladiatorsarius.coworld.common.protocol.RejoinPackets;
import gladiatorsarius.coworld.common.protocol.RejoinPackets.ChunkHashes;
import gladiatorsarius.coworld.server.rejoin.ActiveCacheArea;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

import net.minecraft.world.level.ChunkPos;

/**
 * What this client declares on a rejoin: one hash for every chunk in its active cache area that it can still restore.
 *
 * <p>{@code docs/rejoin.md} fixes the area and the message: "The active area is the union of the requested ownership
 * square and the player's current view area in the current dimension, not the sum of the two radii", and "The client
 * sends one hash for each completed cached chunk in this area, keyed by dimension and chunk X/Z." {@link ActiveCacheArea}
 * computes that union; this class walks it and asks {@link CachedChunkDigests} which chunks may be declared.
 *
 * <p>A message carries at most {@link RejoinPackets#MAX_CHUNKS} chunks, so a wide view distance sends several messages
 * rather than one oversized one. A chunk nothing can be declared for is simply left out: a hash the client cannot
 * stand behind is worse than no hash, because the server would skip a send on the strength of it.
 *
 * <p>Client thread only, and it sends nothing itself beyond handing each message to the caller.
 */
public final class CachedChunkDeclaration {
	private CachedChunkDeclaration() {
	}

	/**
	 * Declare what the client can still restore in this area.
	 *
	 * @param perMessage how many chunks one message may name, from 1 to {@link RejoinPackets#MAX_CHUNKS}
	 * @return how many chunks were declared across all the messages sent
	 */
	public static int declare(CachedChunkDigests digests, ActiveCacheArea area, UUID sessionId, int perMessage,
			Consumer<ChunkHashes> send) {
		Objects.requireNonNull(digests, "digests");
		Objects.requireNonNull(area, "area");
		Objects.requireNonNull(sessionId, "sessionId");
		Objects.requireNonNull(send, "send");
		if (perMessage < 1 || perMessage > RejoinPackets.MAX_CHUNKS) {
			throw new IllegalArgumentException("a declaration message carries 1 to " + RejoinPackets.MAX_CHUNKS);
		}
		int declared = 0;
		var batch = new ArrayList<ChunkPos>(perMessage);
		for (ChunkPos position : area(area)) {
			batch.add(position);
			if (batch.size() < perMessage) continue;
			declared += declareBatch(digests, area, sessionId, batch, send);
			batch = new ArrayList<>(perMessage);
		}
		declared += declareBatch(digests, area, sessionId, batch, send);
		return declared;
	}

	private static int declareBatch(CachedChunkDigests digests, ActiveCacheArea area, UUID sessionId,
			List<ChunkPos> batch, Consumer<ChunkHashes> send) {
		if (batch.isEmpty()) return 0;
		var entries = digests.declarable(area.dimension(), batch, batch.size());
		if (entries.isEmpty()) return 0;
		send.accept(new ChunkHashes(sessionId, area.dimension(), entries));
		return entries.size();
	}

	/**
	 * Every chunk position of the area's square, in a fixed order so two runs declare the same thing.
	 * {@link ChildHashQuestions} asks the child about exactly these positions, so the walk lives here once.
	 */
	static List<ChunkPos> area(ActiveCacheArea area) {
		int radius = Math.max(area.baseOwnershipRadius(), area.viewRadius());
		var positions = new ArrayList<ChunkPos>((2 * radius + 1) * (2 * radius + 1));
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				var position = new ChunkPos(area.center().x() + dx, area.center().z() + dz);
				if (area.contains(area.dimension(), position)) positions.add(position);
			}
		}
		return positions;
	}
}
