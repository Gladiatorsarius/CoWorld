package gladiatorsarius.coworld.common.cyclesync;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Admission for one authenticated owner session, run on the same thread as ownership commits and
 * result installation. This is not the single-chunk cache receiver, a packet codec or a native writer.
 */
public final class CompletedCycles {

	/** A stable logical history within a transfer unit; joined units need not share a logical tick. */
	public record History(String dimension, UUID id) {
		public History {
			Objects.requireNonNull(dimension);
			Objects.requireNonNull(id);
		}
	}

	public sealed interface Target permits Chunk, Group { }

	public record Chunk(String dimension, int x, int z) implements Target {
		public Chunk {
			Objects.requireNonNull(dimension);
		}
	}

	public record Group(String dimension, UUID id) implements Target {
		public Group {
			Objects.requireNonNull(dimension);
			Objects.requireNonNull(id);
		}
	}

	/** Input sequence zero means no sequenced outside input has been applied. */
	public record Boundary(long version, long lastAppliedInput) {
		public Boundary {
			if (version < 0 || lastAppliedInput < 0) throw new IllegalArgumentException("negative boundary");
		}
	}

	public record Frontier(long generation, long tick, Map<Chunk, Boundary> chunks, Set<UUID> entityGroups) {
		public Frontier {
			if (generation < 0 || tick < 0) throw new IllegalArgumentException("negative frontier");
			chunks = Map.copyOf(chunks);
			entityGroups = Set.copyOf(entityGroups);
			if (chunks.isEmpty() && entityGroups.isEmpty()) throw new IllegalArgumentException("empty history");
		}
	}

	/** Inventory lists exactly the changed chunk and independently owned group records. Account bytes from the received envelope, not a peer-declared size. */
	public record Header(long sequence, Map<History, Frontier> frontiers, Set<? extends Target> inventory, long accountedBytes) {
		public Header {
			if (sequence < 1 || accountedBytes < 1) throw new IllegalArgumentException("invalid header size or sequence");
			frontiers = Map.copyOf(frontiers);
			inventory = Set.copyOf(inventory);
		}
	}

	/** Chunk versions step by one. Independently owned groups use their generation and completed logical tick. */
	public record Change(Target target, long generation, long tick, OptionalLong baseVersion, byte[] encoded) {
		public Change {
			Objects.requireNonNull(target);
			if (generation < 0 || tick < 0 || encoded.length == 0
				|| baseVersion.isPresent() != (target instanceof Chunk)
				|| baseVersion.isPresent() && (baseVersion.getAsLong() < 0 || baseVersion.getAsLong() == Long.MAX_VALUE)) {
				throw new IllegalArgumentException("invalid change boundary or payload");
			}
			encoded = encoded.clone();
		}

		public Change(Chunk chunk, long generation, long tick, long baseVersion, byte[] encoded) {
			this(chunk, generation, tick, OptionalLong.of(baseVersion), encoded);
		}

		public static Change group(Group group, long generation, long tick, byte[] encoded) {
			return new Change(group, generation, tick, OptionalLong.empty(), encoded);
		}

		@Override
		public byte[] encoded() {
			return encoded.clone();
		}

		/**
		 * The payload itself, not a copy. A record never writes to it after construction, and both wire
		 * encoders only read it, so copying it per record per message is the largest allocation a cycle
		 * makes for no safety: the copy would be discarded before anything could observe it.
		 *
		 * <p>A caller must not modify the returned array: it is the record's own bytes, the same array this
		 * record's {@link #length()} and every later encode read, so writing to it changes the record. A caller that
		 * needs to write uses {@link #encoded()}, which copies.
		 */
		public byte[] encodedPayload() {
			return encoded;
		}

		/** Encoded payload size without copying the payload. */
		public int length() {
			return encoded.length;
		}
	}

	public enum Admission {
		ADVANCED, ADVANCED_UNBUFFERED, BUFFERED, DUPLICATE, STALE, WRONG_SESSION,
		INVALID, NEED_HEADER, BUFFER_FULL, SNAPSHOT_REQUIRED, BEYOND_FENCE
	}

	/** Immutable, identity-bound candidate. Only the exact outstanding object can be acknowledged. */
	public static final class Candidate {
		private final Header header;
		private final Map<Target, Change> records;

		private Candidate(Pending pending) {
			header = pending.header;
			records = Map.copyOf(pending.records);
		}

		public Header header() { return header; }
		public Map<Target, Change> records() { return records; }
	}

	/** Identity-bound authority to attest a snapshot at one fixed source-held sequence. */
	public static final class BaselineFence {
		private final long sequence;

		private BaselineFence(long sequence) { this.sequence = sequence; }
		public long sequence() { return sequence; }
	}

	private static final class Pending {
		final Header header;
		final Map<Target, Change> records = new HashMap<>();
		long bytes;
		boolean finalMarker;

		Pending(Header header) {
			this.header = header;
			bytes = header.accountedBytes();
		}
	}

	private final UUID session;
	private final long timeoutTicks;
	private final int maxBufferedCycles;
	private final long maxBufferedBytes;
	private final int maxEvidenceHeaders;
	// An acknowledged heartbeat pins its exact header even when assembly cannot keep its payload.
	private final TreeMap<Long, Header> evidence = new TreeMap<>();
	private final TreeMap<Long, Pending> buffered = new TreeMap<>();
	private Map<History, Frontier> installed = Map.of();
	private Map<Target, History> owners = Map.of();
	private Set<History> paused = Set.of();
	private Header advertised;
	private long highestHeartbeat;
	private long installedSequence;
	private long lastProgressAt;
	private long bufferedBytes;
	private boolean needsSnapshot;
	private Candidate candidate;
	private BaselineFence baselineFence;

	public CompletedCycles(UUID session, long sequence, Map<History, Frontier> baseline, Set<History> paused,
		Map<Chunk, Long> acknowledgedInputs, long realTick, long timeoutTicks, int maxBufferedCycles, long maxBufferedBytes) {
		this(session, sequence, baseline, paused, acknowledgedInputs, realTick, timeoutTicks, maxBufferedCycles,
			maxBufferedBytes, Math.max(16, maxBufferedCycles));
	}

	public CompletedCycles(UUID session, long sequence, Map<History, Frontier> baseline, Set<History> paused,
		Map<Chunk, Long> acknowledgedInputs, long realTick, long timeoutTicks, int maxBufferedCycles, long maxBufferedBytes,
		int maxEvidenceHeaders) {
		this.session = Objects.requireNonNull(session);
		if (timeoutTicks < 1 || maxBufferedCycles < 1 || maxBufferedBytes < 1 || maxEvidenceHeaders < 1) {
			throw new IllegalArgumentException("non-positive limits");
		}
		this.timeoutTicks = timeoutTicks;
		this.maxBufferedCycles = maxBufferedCycles;
		this.maxBufferedBytes = maxBufferedBytes;
		this.maxEvidenceHeaders = maxEvidenceHeaders;
		publishBaseline(sequence, baseline, paused, acknowledgedInputs, realTick);
	}

	/** Only after all authority has left this session; queued old results cannot revive the retired scope. */
	public void retireOwnership(long realTick) {
		publishBaseline(installedSequence, Map.of(), Set.of(), Map.of(), realTick);
	}

	/**
	 * Call only after the authenticated source agrees to hold result publication at this completed sequence.
	 * The cut must cover old-epoch results already advertised. Results through the cut may still arrive;
	 * above-cut traffic contradicts the hold and cannot change the cut or renew liveness. The coordinator
	 * holds the source through the native transaction and acknowledgment, or explicitly aborts the hold.
	 */
	public BaselineFence beginBaselineFence(long sequence) {
		if (baselineFence != null) throw new IllegalStateException("source already fenced");
		if (sequence < highestHeartbeat) throw new IllegalArgumentException("fence does not cover the old epoch");
		baselineFence = new BaselineFence(sequence);
		return baselineFence;
	}

	/** Abort without publishing any state; the coordinator may release the old source and request missing cycles. */
	public boolean abortBaselineFence(BaselineFence fence) {
		if (fence == null || fence != baselineFence) return false;
		baselineFence = null;
		return true;
	}

	/** Local catch-up alone proves nothing about in-flight cycles; check it only against an active source fence. */
	public boolean isFenceDrained(BaselineFence fence) {
		return fence != null && fence == baselineFence && !needsSnapshot && installedSequence == fence.sequence;
	}

	/**
	 * Attest a serialized ownership or pause change after draining the source-confirmed old epoch to its cut.
	 * Caller still validates scope and sequencer floors before the native change. No snapshot is needed when
	 * the old state is already installed through the cut; the new scope starts with the next sequence.
	 */
	public boolean noteDrainedBaselineInstalled(BaselineFence fence, Map<History, Frontier> baseline, Set<History> paused,
		Map<Chunk, Long> acknowledgedInputs, long realTick) {
		return isFenceDrained(fence) && noteFencedBaselineInstalled(fence, baseline, paused, acknowledgedInputs, realTick);
	}

	/**
	 * Attest a complete authoritative snapshot atomically installed at the exact active fence. Before native
	 * changes, caller checks the current attempt, owner/generation, coverage and
	 * {@link #baselineIncludesAcknowledgedInputs(Map, Map)} under the same serialized operation. The caller
	 * releases publication only after success; subsequent cycles start at the sequence after the fence.
	 * Old pending records and receipts are discarded, and no existing reclaim timer is renewed.
	 */
	public boolean noteFencedBaselineInstalled(BaselineFence fence, Map<History, Frontier> baseline, Set<History> paused,
		Map<Chunk, Long> acknowledgedInputs, long realTick) {
		if (fence == null || fence != baselineFence) return false;
		publishBaseline(fence.sequence, baseline, paused, acknowledgedInputs, realTick);
		return true;
	}

	private void publishBaseline(long sequence, Map<History, Frontier> baseline, Set<History> paused,
		Map<Chunk, Long> acknowledgedInputs, long realTick) {
		if (sequence < installedSequence || realTick < lastProgressAt) throw new IllegalArgumentException("stale baseline");
		var scope = Map.copyOf(baseline);
		var stopped = Set.copyOf(paused);
		if (!baselineIncludesAcknowledgedInputs(scope, acknowledgedInputs)) {
			throw new IllegalArgumentException("missing input floor or stale snapshot watermark");
		}
		if (!scope.keySet().containsAll(stopped)) throw new IllegalArgumentException("paused history not owned");
		var nextOwners = new HashMap<Target, History>();
		for (var unit : scope.entrySet()) {
			for (var chunk : unit.getValue().chunks().keySet()) {
				if (!unit.getKey().dimension().equals(chunk.dimension()) || nextOwners.putIfAbsent(chunk, unit.getKey()) != null) {
					throw new IllegalArgumentException("ambiguous chunk ownership");
				}
			}
			for (var group : unit.getValue().entityGroups()) {
				if (nextOwners.putIfAbsent(new Group(unit.getKey().dimension(), group), unit.getKey()) != null) throw new IllegalArgumentException("ambiguous entity group ownership");
			}
		}
		if (installed.isEmpty() && !scope.isEmpty()) lastProgressAt = realTick;
		advertised = null;
		installed = scope;
		installedSequence = sequence;
		highestHeartbeat = Math.max(highestHeartbeat, sequence);
		owners = nextOwners;
		this.paused = stopped;
		clearPending();
		evidence.clear();
		needsSnapshot = false;
		baselineFence = null;
	}


	/** An absent floor is not zero: supply the authoritative sequencer floor for every baseline chunk. */
	public boolean baselineIncludesAcknowledgedInputs(Map<History, Frontier> baseline, Map<Chunk, Long> acknowledgedInputs) {
		for (Frontier frontier : baseline.values()) {
			for (var chunk : frontier.chunks().entrySet()) {
				long input = chunk.getValue().lastAppliedInput();
				Long floor = acknowledgedInputs.get(chunk.getKey());
				if (floor == null || floor < 0 || input < floor) return false;
				History previous = owners.get(chunk.getKey());
				if (previous != null && input < installed.get(previous).chunks().get(chunk.getKey()).lastAppliedInput()) return false;
			}
		}
		return true;
	}

	/** Point-in-time installed metadata, not proof that the live source has stopped or caught up. */
	public record InstalledScope(long sequence, Map<History, Frontier> frontiers, Set<History> paused) {
		public InstalledScope {
			frontiers = Map.copyOf(frontiers);
			paused = Set.copyOf(paused);
		}
	}

	/** Read on the owner thread, serialized with installation, baseline fences and ownership changes. */
	public Optional<InstalledScope> installedScope(UUID expectedSession) {
		if (!session.equals(expectedSession) || needsSnapshot || baselineFence != null) return Optional.empty();
		return Optional.of(new InstalledScope(installedSequence, installed, paused));
	}

	public Map<History, Frontier> installed() { return installed; }
	public long installedSequence() { return installedSequence; }
	public Optional<Header> advertised() { return Optional.ofNullable(advertised); }
	public boolean needsSnapshot() { return needsSnapshot; }

	/** Caller evaluates on real-server ticks and serializes expiration/reclaim with admission. */
	public boolean timedOut(long realTick) {
		return !installed.isEmpty() && reachedProgress(realTick) && realTick - lastProgressAt >= timeoutTicks;
	}

	/**
	 * Whether the clock has reached the last tick this cycle showed progress at. The comparison is equivalent under
	 * mutation: it differs only at {@code realTick == lastProgressAt}, and there only for a timeout of zero, which the
	 * constructor refuses - so the gate excludes this helper alone rather than the whole timeout.
	 */
	/**
	 * The reference below this sequence: the advertised heartbeat when it sits below it. The comparison is equivalent
	 * under mutation - a header at exactly the advertised sequence is answered before this point unless it equals the
	 * advertised one, and a header compared with itself is a valid step at any gap - so the gate excludes this helper.
	 */
	private static Header referenceBelow(Header advertised, Header lower, long sequence) {
		return advertised.sequence() < sequence ? advertised : lower;
	}

	/** The reference above this sequence, with the same equivalence argument as {@link #referenceBelow}. */
	private static Header referenceAbove(Header advertised, Header upper, long sequence) {
		return advertised.sequence() > sequence ? advertised : upper;
	}

	private boolean reachedProgress(long realTick) {
		return realTick >= lastProgressAt;
	}

	public Admission offerHeader(UUID session, Header header, long realTick) {
		if (!this.session.equals(session)) return Admission.WRONG_SESSION;
		long sequence = header.sequence();
		if (sequence <= installedSequence) return Admission.STALE;
		if (baselineFence != null && sequence > baselineFence.sequence) return Admission.BEYOND_FENCE;
		if (realTick < lastProgressAt || installed.size() == paused.size() || !sameScope(installed, header.frontiers())) {
			return Admission.INVALID;
		}
		for (Target target : header.inventory()) {
			History owner = owners.get(target);
			if (owner == null || paused.contains(owner)) return Admission.INVALID;
		}
		Header known = evidence.get(sequence);
		if (known == null && advertised != null && advertised.sequence() == sequence) known = advertised;
		if (known != null && (!known.frontiers().equals(header.frontiers()) || !known.inventory().equals(header.inventory()))) {
			return requireSnapshot();
		}
		if (buffered.containsKey(sequence)) return Admission.DUPLICATE;

		var lowerEntry = evidence.lowerEntry(sequence);
		var upperEntry = evidence.higherEntry(sequence);
		Header lower = lowerEntry == null ? null : lowerEntry.getValue();
		Header upper = upperEntry == null ? null : upperEntry.getValue();
		if (needsSnapshot && advertised != null) {
			lower = referenceBelow(advertised, lower, sequence);
			upper = referenceAbove(advertised, upper, sequence);
		}
		if (!validStep(lower == null ? installedSequence : lower.sequence(), lower == null ? installed : lower.frontiers(), header)
			|| upper != null && !validStep(sequence, header.frontiers(), upper)) return Admission.INVALID;

		boolean advances = sequence > highestHeartbeat;
		if (advances) {
			highestHeartbeat = sequence;
			lastProgressAt = realTick;
			advertised = header;
		}
		if (needsSnapshot) return Admission.SNAPSHOT_REQUIRED;
		if (known == null && evidence.size() >= maxEvidenceHeaders) return requireSnapshot();
		evidence.putIfAbsent(sequence, header);
		long distance = sequence - installedSequence;
		if (header.accountedBytes() > maxBufferedBytes && distance == 1) return requireSnapshot();
		if (distance > maxBufferedCycles || !makeRoom(sequence, header.accountedBytes())) {
			return advances ? Admission.ADVANCED_UNBUFFERED : Admission.BUFFER_FULL;
		}
		buffered.put(sequence, new Pending(header));
		bufferedBytes += header.accountedBytes();
		return advances ? Admission.ADVANCED : Admission.BUFFERED;
	}

	public Admission offerRecord(UUID session, long sequence, Change change) {
		if (!this.session.equals(session)) return Admission.WRONG_SESSION;
		if (sequence <= installedSequence) return Admission.STALE;
		if (baselineFence != null && sequence > baselineFence.sequence) return Admission.BEYOND_FENCE;
		if (needsSnapshot) return Admission.SNAPSHOT_REQUIRED;
		Pending next = buffered.get(sequence);
		if (next == null) return Admission.NEED_HEADER;
		Target target = change.target();
		if (!next.header.inventory().contains(target)) return Admission.INVALID;
		var frontier = next.header.frontiers().get(owners.get(target));
		if (change.generation() != frontier.generation() || change.tick() != frontier.tick()) return Admission.INVALID;
		if (target instanceof Chunk chunk && change.baseVersion().orElseThrow() + 1 != frontier.chunks().get(chunk).version()) {
			return Admission.INVALID;
		}
		Change known = next.records.get(target);
		if (known != null) return Arrays.equals(known.encoded, change.encoded) ? Admission.DUPLICATE : requireSnapshot();
		if (change.encoded.length > maxBufferedBytes - next.bytes) {
			return sequence - installedSequence == 1 ? requireSnapshot() : Admission.BUFFER_FULL;
		}
		if (!makeRoom(sequence, change.encoded.length)) return Admission.BUFFER_FULL;
		next.records.put(target, change);
		next.bytes += change.encoded.length;
		bufferedBytes += change.encoded.length;
		return Admission.BUFFERED;
	}

	/** A marker received before its header is not retained; reverse-order delivery asks for resend. */
	public Admission offerFinalMarker(UUID session, long sequence) {
		if (!this.session.equals(session)) return Admission.WRONG_SESSION;
		if (sequence <= installedSequence) return Admission.STALE;
		if (baselineFence != null && sequence > baselineFence.sequence) return Admission.BEYOND_FENCE;
		if (needsSnapshot) return Admission.SNAPSHOT_REQUIRED;
		Pending next = buffered.get(sequence);
		if (next == null) return Admission.NEED_HEADER;
		if (next.finalMarker) return Admission.DUPLICATE;
		next.finalMarker = true;
		return Admission.BUFFERED;
	}

	public Optional<Candidate> ready() {
		if (candidate != null) return Optional.of(candidate);
		var first = buffered.firstEntry();
		if (first == null || first.getKey() - installedSequence != 1) return Optional.empty();
		Pending next = first.getValue();
		if (!next.finalMarker || next.records.size() != next.header.inventory().size()) return Optional.empty();
		candidate = new Candidate(next);
		return Optional.of(candidate);
	}

	/**
	 * Only after the caller has validated the payloads and issued input watermarks, and atomically
	 * installed every record and the complete frontier. Serialize ready/apply/ack with ownership and recovery.
	 */
	public boolean noteInstalled(Candidate receipt) {
		if (receipt == null || receipt != candidate) return false;
		Pending done = buffered.pollFirstEntry().getValue();
		bufferedBytes -= done.bytes;
		installedSequence = done.header.sequence();
		evidence.remove(installedSequence);
		installed = done.header.frontiers();
		candidate = null;
		return true;
	}

	/** Caller reports a failed transaction. No retry of the failed receipt; recover with a fresh baseline. */
	public boolean noteInstallFailed(Candidate receipt) {
		if (receipt == null || receipt != candidate) return false;
		requireSnapshot();
		return true;
	}

	/** Under pressure preserve predecessors over speculative successors. Evicted cycles need a whole resend. */
	private boolean makeRoom(long sequence, long bytes) {
		if (bytes > maxBufferedBytes) return false;
		while (bytes > maxBufferedBytes - bufferedBytes) {
			var tail = buffered.lastEntry();
			if (tail.getKey() <= sequence) return false;
			bufferedBytes -= buffered.pollLastEntry().getValue().bytes;
		}
		return true;
	}

	private Admission requireSnapshot() {
		clearPending();
		evidence.clear();
		needsSnapshot = true;
		return Admission.SNAPSHOT_REQUIRED;
	}

	private void clearPending() {
		buffered.clear();
		bufferedBytes = 0;
		candidate = null;
	}

	private static boolean sameScope(Map<History, Frontier> previous, Map<History, Frontier> next) {
		if (!previous.keySet().equals(next.keySet())) return false;
		for (var entry : previous.entrySet()) {
			Frontier before = entry.getValue();
			Frontier after = next.get(entry.getKey());
			if (before.generation() != after.generation() || !before.entityGroups().equals(after.entityGroups())
				|| !before.chunks().keySet().equals(after.chunks().keySet())) return false;
		}
		return true;
	}

	private boolean validStep(long previousSequence, Map<History, Frontier> previous, Header next) {
		long gap = next.sequence() - previousSequence;
		for (var entry : previous.entrySet()) {
			Frontier before = entry.getValue();
			Frontier after = next.frontiers().get(entry.getKey());
			boolean stopped = paused.contains(entry.getKey());
			if (after.tick() - before.tick() != (stopped ? 0 : gap)) return false;
			for (var chunk : before.chunks().entrySet()) {
				Boundary prior = chunk.getValue();
				Boundary current = after.chunks().get(chunk.getKey());
				boolean changed = next.inventory().contains(chunk.getKey());
				long versions = current.version() - prior.version();
				if (stopped) {
					if (changed || !current.equals(prior)) return false;
				} else if (versions < (changed ? 1 : 0) || versions > (changed ? gap : gap - 1)
					|| current.lastAppliedInput() < prior.lastAppliedInput()) return false;
			}
		}
		return true;
	}
}
