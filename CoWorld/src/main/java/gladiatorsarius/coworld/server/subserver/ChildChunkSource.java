package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.hash.CanonicalChunkHasher;
import gladiatorsarius.coworld.common.hash.CanonicalMemberDigests;
import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import net.minecraft.nbt.StreamTagVisitor;
import net.minecraft.nbt.TagType;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The child's own world, answering the two questions a rejoin answer needs: does this chunk exist here, and what is
 * its canonical digest.
 *
 * <p>Nothing here loads a chunk to find out whether it exists. The region file is read through the level's own chunk
 * scanner, which opens the file without creating it and never touches a chunk that is not in it, and that read happens
 * on the scanner's thread - which is why the answer is {@link ChildChunkHashes.Presence#UNKNOWN} until it comes back.
 *
 * <p>A chunk that does exist is held with a loading-only ticket: it is loaded and stays resident, and it is not
 * simulated, so nothing about it changes while it waits to be hashed. The digest is the same canonical capture the
 * real server makes, over the partition this child adopted when it installed that chunk, and it is the comparison
 * digest the server settles a declaration with: the level-global sub-tick counter is left out of it, because this
 * child's level carries its own and the chunk's content is the same either way. A chunk whose content the child kept
 * therefore produces the digest the server expects.
 *
 * <p>The capture refuses anything that is not a loaded chunk at a completed tick tail; a refusal is an empty answer,
 * and the hold then runs into its timeout in {@link ChildChunkHashes} rather than being retried forever.
 *
 * <p>Server thread only, except the scanner's completion, which only records an answer.
 */
public final class ChildChunkSource implements ChildChunkHashes.Source {
	/** The child's own levels, by dimension. */
	public interface Levels {
		ServerLevel level(Identifier dimension);
	}

	/** The entities that belong to one chunk at the captured boundary. */
	public interface Entities {
		List<? extends Entity> entities(ServerLevel level, ChunkPos position);
	}

	/**
	 * A chunk held for hashing: the chunk loads and stays resident, and it does not simulate, so its content cannot
	 * change under the capture that is about to read it.
	 */
	private static final class Hold {
		/** Built on first use: a ticket type touches the game's registries, which a unit test has none of. */
		private static final TicketType TICKET = new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING);
	}

	/** The most region-file answers kept; past this the map is dropped, and every chunk is simply asked about again. */
	public static final int MAX_ANSWERS = 4096;

	private record Key(Identifier dimension, long position) {
		private static Key of(Identifier dimension, ChunkPos position) {
			return new Key(dimension, position.pack());
		}
	}

	private final Levels levels;
	private final Entities entities;
	private final SubServerChunkRandoms randoms;
	private final Installed installed;
	private final CanonicalReader.Limits limits;
	private final Scan scan;
	/**
	 * How long a question may wait on a scan before it is answered absent.
	 *
	 * <p>The scanner is the only thing that can say a chunk is there, and a scan that never completes leaves the
	 * question open for ever: run 52927617638 asked twenty times about sixty-four chunks and every one came back
	 * UNKNOWN, so the answer the client waits for could never carry them. A chunk this child cannot prove it holds is
	 * answered absent, which is the safe direction - the real server sends it.
	 */
	static final long PROBE_TIMEOUT_NANOS = 20_000_000_000L;
	private final java.util.function.LongSupplier clock;
	private final Map<Key, Long> askingSince = new ConcurrentHashMap<>();
	private final Map<Key, ChildChunkHashes.Presence> answers = new ConcurrentHashMap<>();
	private final Set<Key> asking = ConcurrentHashMap.newKeySet();
	private final Set<Key> holding = ConcurrentHashMap.newKeySet();

	/**
	 * Where a chunk's presence is asked from: the child level's own scanner, or a test's answer.
	 *
	 * <p>It is a seam because the scanner answers on the IO thread, so the one thing worth testing about a question -
	 * that it is held until its scan finishes - cannot be seen unless the test holds the scan.
	 */
	interface Scan {
		/** Ask about one position, or null when there is no level to ask. */
		java.util.concurrent.CompletableFuture<Void> scan(Identifier dimension, ChunkPos position,
			net.minecraft.nbt.StreamTagVisitor visitor);
	}

	/**
	 * Whether this child installed a chunk and verified it, which is the question the region files cannot answer for a
	 * child that has not saved yet.
	 *
	 * <p>The install recaptures a chunk before it anchors it, so an anchor is the proof that the content this child
	 * holds is the content the server sent - not a chunk the child generated, and not one whose install is still in
	 * flight. Answering from the files alone made a child that had just received its world answer "absent" for every
	 * chunk it was asked about, which is an empty answer however honest it is (run 53147338590: `asked=64 held=0
	 * present=0 absent=0 unknown=64` four times, one second after `Loading 0 persistent chunks...`, and the client
	 * waited out its whole window).
	 */
	interface Installed {
		boolean verified(Identifier dimension, ChunkPos position);

		/** A child that records nothing installed: every question goes to the files. */
		Installed NONE = (dimension, position) -> false;
	}

	public ChildChunkSource(Levels levels, Entities entities, SubServerChunkRandoms randoms,
			CanonicalReader.Limits limits) {
		this(levels, entities, randoms, Installed.NONE, limits);
	}

	public ChildChunkSource(Levels levels, Entities entities, SubServerChunkRandoms randoms, Installed installed,
			CanonicalReader.Limits limits) {
		this(levels, entities, randoms, installed, limits, (dimension, position, visitor) -> {
			ServerLevel level = levels.level(dimension);
			if (level == null) return null;
			return level.getChunkSource().chunkScanner().scanChunk(position, visitor);
		});
	}

	ChildChunkSource(Levels levels, Entities entities, SubServerChunkRandoms randoms,
			CanonicalReader.Limits limits, Scan scan) {
		this(levels, entities, randoms, Installed.NONE, limits, scan);
	}

	ChildChunkSource(Levels levels, Entities entities, SubServerChunkRandoms randoms, Installed installed,
			CanonicalReader.Limits limits, Scan scan) {
		this(levels, entities, randoms, installed, limits, scan, System::nanoTime);
	}

	ChildChunkSource(Levels levels, Entities entities, SubServerChunkRandoms randoms,
			CanonicalReader.Limits limits, Scan scan, java.util.function.LongSupplier clock) {
		this(levels, entities, randoms, Installed.NONE, limits, scan, clock);
	}

	ChildChunkSource(Levels levels, Entities entities, SubServerChunkRandoms randoms, Installed installed,
			CanonicalReader.Limits limits, Scan scan, java.util.function.LongSupplier clock) {
		this.levels = Objects.requireNonNull(levels, "levels");
		this.entities = Objects.requireNonNull(entities, "entities");
		this.randoms = Objects.requireNonNull(randoms, "randoms");
		this.installed = Objects.requireNonNull(installed, "installed");
		this.limits = Objects.requireNonNull(limits, "limits");
		this.scan = Objects.requireNonNull(scan, "scan");
		this.clock = Objects.requireNonNull(clock, "clock");
	}

	/** How many chunk questions are waiting on a scan: a key that never leaves is a chunk never asked about again. */
	int asking() {
		return asking.size();
	}

	/**
	 * Drop a question this child never answered: the key is released so a later question can probe the chunk again,
	 * and the chunk is recorded absent, which is the answer a chunk this child cannot prove it holds gets.
	 */
	@Override
	public void forget(Identifier dimension, ChunkPos position) {
		Key key = Key.of(dimension, position);
		asking.remove(key);
		// The scan's clock goes with it, or a chunk asked about again after it was forgotten would be aged against the
		// first question's stamp and answered absent without a probe.
		askingSince.remove(key);
		answers.put(key, ChildChunkHashes.Presence.ABSENT);
	}

	@Override
	public ChildChunkHashes.Presence exists(Identifier dimension, ChunkPos position) {
		Objects.requireNonNull(dimension, "dimension");
		Objects.requireNonNull(position, "position");
		Key key = Key.of(dimension, position);
		// The child's own record comes first, and it outranks a cached file answer: a chunk forgotten while it was
		// unprobed is recorded absent, and a chunk that is installed and verified after that would otherwise keep
		// answering from that stale record - a false negative that costs the reuse the answer exists to find.
		if (installed.verified(dimension, position)) {
			return answerable(dimension, position, ChildChunkHashes.Presence.PRESENT);
		}
		ChildChunkHashes.Presence answered = answers.get(key);
		if (answered != null) return answerable(dimension, position, answered);
		if (answers.size() >= MAX_ANSWERS) answers.clear();
		if (!asking.add(key)) {
			Long since = askingSince.get(key);
			if (since != null && clock.getAsLong() - since < PROBE_TIMEOUT_NANOS) {
				return ChildChunkHashes.Presence.UNKNOWN;
			}
			// The scanner has not answered in the whole window, so this chunk is not proven present: it is answered
			// absent and the question about it can be asked again later.
			asking.remove(key);
			askingSince.remove(key);
			answers.put(key, ChildChunkHashes.Presence.ABSENT);
			return ChildChunkHashes.Presence.ABSENT;
		}
		askingSince.put(key, clock.getAsLong());
		java.util.concurrent.CompletableFuture<Void> scan;
		try {
			scan = this.scan.scan(dimension, position, new PresenceProbe(key));
		} catch (RuntimeException refused) {
			asking.remove(key);
			CoWorldLog.debug("[rejoin] child hash unreadable chunk={},{} reason={}", position.getMinBlockX() >> 4,
				position.getMinBlockZ() >> 4, refused.getMessage());
			answers.put(key, ChildChunkHashes.Presence.ABSENT);
			return ChildChunkHashes.Presence.ABSENT;
		}
		if (scan == null) {
			// No level to ask: nothing is known about this chunk, and nothing is asked.
			asking.remove(key);
			return ChildChunkHashes.Presence.ABSENT;
		}
		// The scan is asynchronous, so the key is released when it finishes rather than when it is queued: releasing
		// at submit time would let the next tick queue the same chunk again, one scan per tick for a chunk the
		// scanner is still reading. The probe clears the key for both answers it can give, but a scan can end without
		// either - a chunk the scanner never opens runs no visitor at all - and that key would then answer UNKNOWN
		// for ever, with the chunk never probed again.
		scan.whenComplete((done, failed) -> {
			asking.remove(key);
			askingSince.remove(key);
			if (failed != null) {
				CoWorldLog.debug("[rejoin] child hash unreadable chunk={},{} reason={}", position.getMinBlockX() >> 4,
					position.getMinBlockZ() >> 4, failed.getMessage());
				answers.put(key, ChildChunkHashes.Presence.ABSENT);
				return;
			}
			// A scan that ran no visitor at all found nothing to visit, which is the same answer visitEnd records for
			// a chunk whose data is not there. Recording it is what stops the question being asked again next tick:
			// released without an answer, it would be re-probed on every tick until something else ended it.
			answers.putIfAbsent(key, ChildChunkHashes.Presence.ABSENT);
		});
		return ChildChunkHashes.Presence.UNKNOWN;
	}

	/**
	 * What this child can actually say about a chunk that is in its world. A chunk exists here for two reasons: a
	 * snapshot installed it, in which case the partition came with it, or the child's own world generated it. The
	 * second kind has no partition, so no canonical digest can be produced for it - and a digest is the whole answer.
	 * A chunk this child cannot hash is therefore not present as far as a rejoin is concerned: the real server sends
	 * it, which is what an absent chunk gets, instead of the question waiting out its hold and the answer carrying
	 * nothing at all (run 52854837676: 755 captures refused for a missing partition, 256 chunks given up on timeout,
	 * and a reply of zero chunks).
	 */
	private ChildChunkHashes.Presence answerable(Identifier dimension, ChunkPos position,
			ChildChunkHashes.Presence answered) {
		if (answered != ChildChunkHashes.Presence.PRESENT) return answered;
		return randoms.holds(dimension, position) ? answered : ChildChunkHashes.Presence.ABSENT;
	}

	@Override
	public Optional<byte[]> digest(Identifier dimension, ChunkPos position) {
		Objects.requireNonNull(dimension, "dimension");
		Objects.requireNonNull(position, "position");
		ServerLevel level = levels.level(dimension);
		if (level == null) return Optional.empty();
		Key key = Key.of(dimension, position);
		if (holding.add(key)) {
			// First sight of this chunk: take the hold, and let a later tick capture it once it is resident.
			level.getChunkSource().addTicketWithRadius(Hold.TICKET, position, 0);
			return Optional.empty();
		}
		LevelChunk chunk = level.getChunkSource().getChunkNow(position.getMinBlockX() >> 4,
			position.getMinBlockZ() >> 4);
		if (chunk == null) return Optional.empty();
		if (!level.getServer().isSameThread() || level.isHandlingTick()) return Optional.empty();
		try {
			byte[] canonical = ChunkSnapshotCapture.captureAtTickTail(level, chunk, level.getGameTime(),
				entities.entities(level, position), randoms.partitions(dimension));
			if (canonical.length > limits.bytes()) {
				CoWorldLog.debug("[rejoin] child hash capture refused chunk={},{} reason=size", position.getMinBlockX()
					>> 4, position.getMinBlockZ() >> 4);
				return Optional.empty();
			}
			if (CoWorldLog.isDebugEnabled()) {
				// The real server logs the same members for the capture it compares against, so a chunk answered
				// REPLACEMENT names the member that differs instead of only the fact that one does.
				CoWorldLog.debug("[rejoin] child digest chunk={},{} members={}", position.x(), position.z(),
					CanonicalMemberDigests.line(canonical));
			}
			return Optional.of(CanonicalChunkHasher.comparison(canonical));
		} catch (RuntimeException refused) {
			CoWorldLog.debug("[rejoin] child hash capture refused chunk={},{} reason={}", position.getMinBlockX() >> 4,
				position.getMinBlockZ() >> 4, refused.getMessage());
			return Optional.empty();
		}
	}

	@Override
	public void release(Identifier dimension, ChunkPos position) {
		Objects.requireNonNull(dimension, "dimension");
		Objects.requireNonNull(position, "position");
		Key key = Key.of(dimension, position);
		if (!holding.remove(key)) return;
		ServerLevel level = levels.level(dimension);
		if (level != null) level.getChunkSource().removeTicketWithRadius(Hold.TICKET, position, 0);
	}

	/** How many chunks this source is holding loaded for an answer. */
	public int holding() {
		return holding.size();
	}

	/** The session ended: every hold is given back and every answer is dropped. */
	public void clear() {
		for (Key key : Set.copyOf(holding)) {
			holding.remove(key);
			ServerLevel level = levels.level(key.dimension());
			if (level != null) level.getChunkSource().removeTicketWithRadius(Hold.TICKET,
				new ChunkPos(ChunkPos.getX(key.position()), ChunkPos.getZ(key.position())), 0);
		}
		answers.clear();
		asking.clear();
	}

	/**
	 * Whether the region file holds anything for this position. The scanner only calls a visitor once it has opened a
	 * chunk's own data, so the root entry being announced is the whole answer, and halting there reads nothing more.
	 */
	private final class PresenceProbe implements StreamTagVisitor {
		private final Key key;
		private boolean seen;

		private PresenceProbe(Key key) {
			this.key = key;
		}

		@Override
		public ValueResult visitRootEntry(TagType<?> type) {
			seen = true;
			// The answer is recorded as soon as the chunk's own data was opened, and the read then runs to its end
			// rather than halting: a visitor that stops mid-chunk leaves the scan's own future unfinished, and a
			// question whose scans never finish is answered with nothing at all (run 52839055187: every probe stayed
			// unknown until it was given up). Reading one chunk's tags is the price of an answer that arrives.
			answers.put(key, ChildChunkHashes.Presence.PRESENT);
			asking.remove(key);
			return ValueResult.CONTINUE;
		}

		@Override
		public ValueResult visitEnd() {
			if (!seen) {
				answers.put(key, ChildChunkHashes.Presence.ABSENT);
				asking.remove(key);
			}
			return ValueResult.CONTINUE;
		}

		@Override
		public ValueResult visit(String name) {
			return ValueResult.CONTINUE;
		}

		@Override
		public ValueResult visit(byte value) {
			return ValueResult.CONTINUE;
		}

		@Override
		public ValueResult visit(short value) {
			return ValueResult.CONTINUE;
		}

		@Override
		public ValueResult visit(int value) {
			return ValueResult.CONTINUE;
		}

		@Override
		public ValueResult visit(long value) {
			return ValueResult.CONTINUE;
		}

		@Override
		public ValueResult visit(float value) {
			return ValueResult.CONTINUE;
		}

		@Override
		public ValueResult visit(double value) {
			return ValueResult.CONTINUE;
		}

		@Override
		public ValueResult visit(byte[] value) {
			return ValueResult.CONTINUE;
		}

		@Override
		public ValueResult visit(int[] value) {
			return ValueResult.CONTINUE;
		}

		@Override
		public ValueResult visit(long[] value) {
			return ValueResult.CONTINUE;
		}

		@Override
		public ValueResult visitList(TagType<?> type, int size) {
			return ValueResult.CONTINUE;
		}

		@Override
		public EntryResult visitEntry(TagType<?> type) {
			return EntryResult.ENTER;
		}

		@Override
		public EntryResult visitEntry(TagType<?> type, String name) {
			return EntryResult.ENTER;
		}

		@Override
		public EntryResult visitElement(TagType<?> type, int index) {
			return EntryResult.ENTER;
		}

		@Override
		public ValueResult visitContainerEnd() {
			return ValueResult.CONTINUE;
		}
	}
}
