package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/**
 * Restricted producer tracking for one resident chunk slot after a verified complete native baseline.
 *
 * <p>The track holds its previous complete canonical capture privately and compares it with the next complete
 * capture at the real completed tick tail. It reports either an exact consecutive tick that was checked and
 * unchanged apart from the level-global sub-tick counter, or one change whose only remaining difference from the
 * previous capture is the selected interior slot between two supported plain block states. Everything else retires
 * the track instead of reporting the tick as unchanged: a missed tick, a change outside the selected slot, an
 * unsupported slot state, a sub-tick counter that regresses, a failed authority or eligibility guard, and any
 * capture failure. A retired track needs a fresh complete snapshot.
 *
 * <p>This restriction matters for which chunks the proof covers. A chunk whose own required state changes without a
 * supported slot change retires the track; one example is the inhabited time that the server increments for chunks in
 * its spawning path, which this class does not model. The proof therefore covers chunks outside that mutation path
 * with otherwise stable non-slot state, not every actively ticking chunk.
 *
 * <p>A destination that verifies its own complete capture with only the slot replaced has to hold the producer's
 * sub-tick counter value already. The change's full-result digest covers the counter, and the change does not carry
 * its value separately. This class cannot prove that alignment; a destination that differs refuses the change rather
 * than installing it.
 *
 * <p>Every capture it takes carries no published light section: reading the light takes the engine's publication gate,
 * which a produce tail may not wait on or fail for, and the light belongs to the destination that publishes it. The
 * track therefore decodes its captures through the light-less envelope check, and the change it reports proves a
 * substitution that does not move the light.
 *
 * <p>It captures the complete chunk on every tracked tick. That is acceptable for this restricted proof path and is
 * not a production performance design.
 *
 * <p>This class is not a tick subscriber, a history, a transport, a pause or an ownership proof, and it does not
 * install, acknowledge, deliver or prove catch-up. The caller owns the real tail call site, producer and attempt
 * authority, the complete eligible native entity and RNG inputs, exclusion of relevant queued, border and light
 * work, serialization against replacement and retirement, and delivery of every emitted change in order. No
 * production coordinator constructs one yet.
 */
public final class ResidentChunkSourceTrack {
	private final ServerLevel level;
	private final LevelChunk target;
	private final ChunkCatchUp.Scope scope;
	private final BlockPos selected;
	private final RngCapture.Partitions partitions;
	private final CanonicalReader.Limits limits;
	private final BooleanSupplier current;
	/** The child level tick the last capture read, which is the clock the native queue and the captures use. */
	private long childTick;
	/** Logical tick minus child tick, fixed at the baseline and unchanged while both advance one per completed tick. */
	private final long offset;
	private byte[] previous;
	private ChunkCatchUp.Boundary boundary;

	private ResidentChunkSourceTrack(ServerLevel level, LevelChunk target, ChunkCatchUp.Scope scope, BlockPos selected,
			RngCapture.Partitions partitions, CanonicalReader.Limits limits, BooleanSupplier current, byte[] initial,
			ChunkCatchUp.Boundary boundary, long childTick, long offset) {
		this.level = level;
		this.target = target;
		this.scope = scope;
		this.selected = selected;
		this.partitions = partitions;
		this.limits = limits;
		this.current = current;
		this.previous = initial;
		this.boundary = boundary;
		this.childTick = childTick;
		this.offset = offset;
	}

	/** One detached first baseline for the recipient, with the matching source track already initialized. */
	public record Started(ResidentChunkSourceTrack track, ChunkCatchUp.Boundary boundary, byte[] canonicalBytes) {
		public Started {
			Objects.requireNonNull(track, "track");
			Objects.requireNonNull(boundary, "boundary");
			canonicalBytes = Objects.requireNonNull(canonicalBytes, "canonicalBytes").clone();
		}

		@Override
		public byte[] canonicalBytes() {
			return canonicalBytes.clone();
		}
	}

	/**
	 * Call only on the real completed level tail, for the level, chunk, scope and boundary it is given. The caller
	 * owns current producer and attempt authority, the complete eligible native entities and RNG partitions, and
	 * exclusion of relevant queued, border and light work for this exact boundary. The supplied guard must be stable
	 * and non-reentrant, must represent that authority and eligibility, and is read before and after every capture.
	 * The baseline bytes are handed over together with the initialized track so the two stay paired at this API.
	 * Nothing here prevents a caller from discarding the track afterwards, and that caller then needs a fresh
	 * complete snapshot.
	 */
	public static Started startAtTickTail(ServerLevel level, LevelChunk target, ChunkCatchUp.Scope scope, BlockPos selected,
			ChunkCatchUp.Boundary boundary, List<? extends Entity> entities, RngCapture.Partitions partitions,
			CanonicalReader.Limits limits, BooleanSupplier current) {
		Objects.requireNonNull(level, "level");
		Objects.requireNonNull(target, "target");
		Objects.requireNonNull(scope, "scope");
		Objects.requireNonNull(boundary, "boundary");
		Objects.requireNonNull(entities, "entities");
		Objects.requireNonNull(partitions, "partitions");
		Objects.requireNonNull(limits, "limits");
		requireThread(level);
		BlockPos slot = Objects.requireNonNull(selected, "selected").immutable();
		ChunkPos position = target.getPos();
		if (!scope.dimension().equals(level.dimension().identifier()) || !scope.position().equals(position)
			|| target.getLevel() != level || !BlockEventCapture.inChunk(slot, position.x(), position.z())
			|| target.isOutsideBuildHeight(slot) || onChunkEdgeLive(slot)) {
			throw new IllegalArgumentException("native source track requires the selected interior resident singleton");
		}
		// The capture reads this level at the tick it just finished; the boundary it reports is the logical tick the
		// snapshot stated. The difference between the two is the chunk's offset, and every later capture keeps it.
		long captureTick = level.getGameTime();
		long offset = Math.subtractExact(boundary.completedTick(), captureTick);
		byte[] bytes = ScheduledTickClock.shifted(captureLive(level, target, captureTick, entities, partitions, current),
			offset, limits);
		CompoundTag root = SnapshotAdapter.decodeRootWithoutPublishedLight(bytes, limits, scope.dimension(), position);
		slotState(entryLive(root, slot));
		return new Started(new ResidentChunkSourceTrack(level, target, scope, slot, partitions, limits, current, bytes,
			boundary, captureTick, offset), boundary, bytes);
	}

	/** The boundary of the last captured completed tick; it advances with every checked tick, changed or not. */
	public ChunkCatchUp.Boundary boundary() {
		requireThread(level);
		return boundary;
	}

	/**
	 * Captures this exact consecutive completed tick on the source's server thread, reading the level at its own next
	 * completed tick and reporting {@code logical} as the boundary. An empty result means the tick
	 * was checked and the complete capture is identical apart from the level-global sub-tick counter, so the version
	 * is kept and only the completed boundary advances. Otherwise the one supported slot change is returned with the previous boundary's version as its base
	 * version; the boundary record itself is not carried. Any other difference, a missed or repeated tick, an
	 * unusable argument, a refused guard or a capture failure retires the track and throws, and a later or repeated
	 * call then reports the retired track instead of the tick as unchanged. A call on another thread is refused
	 * before any state changes, so it neither retires the track nor counts as a lost tick.
	 */
	public Optional<ResidentChunkDeltaInstall.Change> captureNextAtTickTail(long logical, List<? extends Entity> entities) {
		requireThread(level);
		byte[] previous = this.previous;
		if (previous == null) throw new IllegalStateException("native source track is retired");
		try {
			Objects.requireNonNull(entities, "entities");
			if (boundary.completedTick() == Long.MAX_VALUE || logical != boundary.completedTick() + 1) {
				// The numbers travel with the refusal: a track anchored at one boundary and a driver asking for another
				// is a different fault from a tail that ran late, and the line is the only place that can tell them apart.
				throw new IllegalArgumentException("native source missed the exact next completed tick asked=" + logical
					+ " boundary=" + boundary.completedTick());
			}
			long captureTick = level.getGameTime();
			if (childTick == Long.MAX_VALUE || captureTick != childTick + 1) {
				throw new IllegalArgumentException("native source missed the level's exact next completed tick expected="
					+ (childTick == Long.MAX_VALUE ? -1 : childTick + 1) + " level=" + captureTick);
			}
			byte[] bytes = ScheduledTickClock.shifted(captureLive(level, target, captureTick, entities, partitions, current),
				offset, limits);
			CompoundTag oldRoot = SnapshotAdapter.decodeRootWithoutPublishedLight(previous, limits, scope.dimension(),
				scope.position());
			CompoundTag newRoot = SnapshotAdapter.decodeRootWithoutPublishedLight(bytes, limits, scope.dimension(),
				scope.position());
			// A decode is not promised to be lossless for every native float payload, so the substitution proof
			// needs the untouched previous capture to reproduce its own bytes first.
			CanonicalWriter roundTrip = new CanonicalWriter().rootCompound();
			CanonicalNbt.putAll(oldRoot, roundTrip);
			if (!Arrays.equals(roundTrip.end().toByteArray(), previous)) {
				throw new IllegalArgumentException("native source capture does not round-trip byte for byte");
			}
			// The level-global sub-tick counter advances through Level.nextSubTickCount whenever the level assigns a
			// sub-tick order, including for work in other chunks, so it is not part of this chunk's change. Every
			// other field in the root still has to match. A counter that regresses is refused; an equal counter is
			// accepted, because the level may simply have had no sub-tick work between the two captures.
			long previousSubTicks = oldRoot.getCompound("extra").orElseThrow().getLongOr("sub_tick_count", -1L);
			long completedSubTicks = newRoot.getCompound("extra").orElseThrow().getLongOr("sub_tick_count", -1L);
			if (previousSubTicks < 0 || completedSubTicks < 0) {
				throw new IllegalArgumentException("native source capture has no sub-tick count");
			}
			if (completedSubTicks < previousSubTicks) {
				throw new IllegalArgumentException("native source sub-tick counter regressed");
			}
			oldRoot.getCompound("extra").orElseThrow().putLong("sub_tick_count", completedSubTicks);
			CanonicalWriter unchanged = new CanonicalWriter().rootCompound();
			CanonicalNbt.putAll(oldRoot, unchanged);
			if (Arrays.equals(unchanged.end().toByteArray(), bytes)) {
				this.previous = bytes;
				this.childTick = captureTick;
				boundary = new ChunkCatchUp.Boundary(logical, boundary.version());
				return Optional.empty();
			}
			List<ResidentChunkDeltaInstall.Slot> changes = changedSlotsLive(oldRoot, newRoot);
			var blockList = oldRoot.getList("blocks")
				.orElseThrow(() -> new IllegalArgumentException("the chunk capture carries no block list"));
			for (var slot : changes) {
				var position = slot.position();
				BlockSectionFormat.setState(blockList, sectionY(position.getY()),
					BlockSectionFormat.cellIndex(position.getX() & 15, position.getY() & 15, position.getZ() & 15),
					slot.to().id(), new CompoundTag());
			}
			CanonicalWriter writer = new CanonicalWriter().rootCompound();
			CanonicalNbt.putAll(oldRoot, writer);
			if (!Arrays.equals(writer.end().toByteArray(), bytes)) {
				// The cells themselves did change, so this is not a change elsewhere in the chunk: writing every one of
				// them did not reproduce the capture, which means the tick carries more than those writes.
				throw new IllegalArgumentException(
					"native source cannot express the tick's slot changes in one record");
			}
			ChunkCatchUp.Boundary result = new ChunkCatchUp.Boundary(logical, Math.incrementExact(boundary.version()));
			ChunkCatchUp.Delta metadata = new ChunkCatchUp.Delta(scope, boundary.version(), result);
			ResidentChunkDeltaInstall.Change change = new ResidentChunkDeltaInstall.Change(metadata, changes,
				CanonicalChunkHasher.hex(CanonicalChunkHasher.hash(bytes)));
			this.previous = bytes;
			this.childTick = captureTick;
			boundary = result;
			return Optional.of(change);
		} catch (RuntimeException | Error failure) {
			this.previous = null;
			throw failure;
		}
	}

	/**
	 * The chunk's authority or eligibility expired between the tail and the capture - the unit changed hands while this
	 * row was being produced. It is a refusal of this chunk's row, not a fault: the caller drops the track and the child
	 * keeps ticking, because a throw from the produce tail ends the child and every link after it fails with "no child
	 * link". It is its own type so the track's own wrong-thread and precondition checks, which run outside the read,
	 * still end the tick loudly; a throw the read makes is contained instead, and {@link CaptureUnavailable} says why.
	 */
	public static final class SourceExpired extends IllegalStateException {
		public SourceExpired(String message) {
			super(message);
		}
	}

	/**
	 * The chunk's own state cannot be read as a canonical capture at all - an entity's brain holds a composite
	 * behavior whose child the adapter has no mapping for, or another part of the adapter meets state it cannot
	 * describe. It is a refusal of this chunk's row, not a fault of the tick: the sync path meets the same throw and
	 * contains it as a warning, so a caller contains this one the same way instead of ending its tick, which on a child
	 * takes every link after it down with it.
	 *
	 * <p>Every throw the read itself makes arrives here, and that is deliberate rather than precise. The capture's own
	 * guards - a completed tick the level is not at, a chunk the level no longer holds, an adapter that is not loaded, a
	 * neighbour update still queued - are not told apart from an unmapped state, because failing visibly on a child
	 * means dying, and one chunk's row is worth less than the session. A wrong call site therefore reads as a warning
	 * and a refused row rather than as a crash. What stays loud is outside the read: the track's thread and
	 * precondition checks before it, and a reentrant or wrong-thread call on the driver.
	 */
	public static final class CaptureUnavailable extends RuntimeException {
		public CaptureUnavailable(String message, Throwable cause) {
			super(message, cause);
		}
	}

	/** Drops the held baseline; later captures are refused until a fresh snapshot is started. */
	public void retire() {
		requireThread(level);
		previous = null;
	}

	private static byte[] captureLive(ServerLevel level, LevelChunk target, long completed, List<? extends Entity> entities,
			RngCapture.Partitions partitions, BooleanSupplier current) {
		Objects.requireNonNull(current, "current");
		if (target.getClass() != LevelChunk.class) throw new IllegalArgumentException("not a plain native level chunk");
		if (!current.getAsBoolean()) throw new SourceExpired("native source authority or eligibility expired");
		// The produce tail's capture leaves the published light out: the light is the destination's to publish, and
		// reading it here would take the publication gate, which a produce tail may not wait on or fail for.
		byte[] bytes;
		try {
			bytes = ChunkSnapshotCapture.captureAtTickTailWithoutPublishedLight(level, target, completed,
				List.copyOf(entities), partitions);
		} catch (IllegalArgumentException refusal) {
			// The track's own preconditions and the boundaries it proves keep their type, so a caller that names a
			// refusal still names the reason the track gave.
			throw refusal;
		} catch (RuntimeException unreadable) {
			throw new CaptureUnavailable("the chunk's state could not be captured: " + unreadable.getMessage(),
				unreadable);
		}
		if (!current.getAsBoolean()) throw new SourceExpired("native source authority or eligibility expired");
		return bytes;
	}

	/**
	 * Every cell these two captures disagree about, in canonical order, bounded by what one record carries. The caller
	 * proves the tick by substituting all of them; a cell the source may not carry - an edge cell another owner's border
	 * decides, an unsupported state, a block entity's slot - refuses the whole tick instead of being skipped, because a
	 * partial change set would install a state the producer never produced.
	 */
	private List<ResidentChunkDeltaInstall.Slot> changedSlotsLive(CompoundTag before, CompoundTag after) {
		var beforeRows = before.getList("blocks")
			.orElseThrow(() -> new IllegalArgumentException("the chunk capture carries no block list"));
		var afterRows = after.getList("blocks")
			.orElseThrow(() -> new IllegalArgumentException("the chunk capture carries no block list"));
		if (beforeRows.size() != afterRows.size()) {
			throw new IllegalArgumentException("native source changed the chunk's section rows");
		}
		var changes = new ArrayList<ResidentChunkDeltaInstall.Slot>();
		for (int row = 0; row < beforeRows.size(); row++) {
			var beforeSection = BlockSectionFormat.decodeSection((CompoundTag) beforeRows.get(row));
			var afterSection = BlockSectionFormat.decodeSection((CompoundTag) afterRows.get(row));
			if (beforeSection.y() != afterSection.y()) {
				throw new IllegalArgumentException("native source changed the chunk's section order");
			}
			BlockSectionFormat.differingCells(beforeSection, afterSection, cell -> {
				// A section row carries its own block Y, so a cell's Y is that row's Y plus the cell's index inside it.
				var position = new BlockPos((target.getPos().x() << 4) + (cell & 15),
					beforeSection.y() + (cell >> 8), (target.getPos().z() << 4) + ((cell >> 4) & 15));
				// An edge cell is the border band's, not this record's: the destination's own restore refuses an edge
				// position, so a record that carried one could never be installed. The tick is refused whole instead
				// of being split, and the chain takes its documented recovery, a fresh snapshot of the chunk.
				if (onChunkEdgeLive(position)) {
					throw new IllegalArgumentException(
						"native source changed an edge cell another owner's border decides");
				}
				if (target.isOutsideBuildHeight(position)) {
					throw new IllegalArgumentException("native source changed a cell outside the chunk's height");
				}
				changes.add(new ResidentChunkDeltaInstall.Slot(position, slotState(beforeSection.entry(cell)),
					slotState(afterSection.entry(cell))));
				if (changes.size() > ResidentChangeRecord.MAX_SLOTS) {
					throw new IllegalArgumentException(
						"native source changed more slots in one tick than one record carries");
				}
				return true;
			});
		}
		if (changes.isEmpty()) throw new IllegalArgumentException("native source changed outside the supported slots");
		return changes;
	}

	private static BlockSectionFormat.PaletteEntry entryLive(CompoundTag root, BlockPos slot) {
		var blocks = root.getList("blocks")
			.orElseThrow(() -> new IllegalArgumentException("the chunk capture carries no block list"));
		return BlockSectionFormat.entryAt(blocks, sectionY(slot.getY()),
			BlockSectionFormat.cellIndex(slot.getX() & 15, slot.getY() & 15, slot.getZ() & 15));
	}

	/** The absolute Y of the section one block Y belongs to. */
	private static int sectionY(int y) {
		return y & ~(BlockSectionFormat.SECTION_HEIGHT - 1);
	}

	private static ResidentChunkDeltaInstall.SlotState slotState(BlockSectionFormat.PaletteEntry entry) {
		if (entry.properties().size() != 0) {
			throw new IllegalArgumentException("native source slot is not a supported plain block");
		}
		return switch (entry.state()) {
			case "minecraft:stone" -> ResidentChunkDeltaInstall.SlotState.STONE;
			case "minecraft:andesite" -> ResidentChunkDeltaInstall.SlotState.ANDESITE;
			default -> throw new IllegalArgumentException("native source slot is not a supported plain block");
		};
	}

	private static boolean onChunkEdgeLive(BlockPos slot) {
		return (slot.getX() & 15) == 0 || (slot.getX() & 15) == 15 || (slot.getZ() & 15) == 0 || (slot.getZ() & 15) == 15;
	}

	private static void requireThread(ServerLevel level) {
		if (!level.getServer().isSameThread()) throw new IllegalStateException("not the native source's server thread");
	}
}
