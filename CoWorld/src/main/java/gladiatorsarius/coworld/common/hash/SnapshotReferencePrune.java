package gladiatorsarius.coworld.common.hash;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import gladiatorsarius.coworld.common.log.CoWorldLog;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/**
 * One pass over a unit's snapshot that leaves out the saved references to identities the handover cannot carry.
 *
 * <p>A snapshot can name an entity that is not part of the unit and is not in the destination - a mob that was chasing
 * something across the unit's edge, a fish it was hunting in a chunk the unit does not carry, a player the destination
 * does not hold. The destination can never resolve such a reference, so refusing the chunk over it refuses the unit for
 * good (run 53213974524: chunk 6,-5 and a nautilus whose target was neither a member nor level-held). The reference is
 * therefore taken out of the snapshot before the install, once, so the restore and the recapture comparison work on the
 * same rows: the destination then has to equal the snapshot as pruned, and everything the prune did not touch still has
 * to match byte for byte.
 *
 * <p>The prune works on identities, not on fields: a reference to one identity is taken out of every place the adapter
 * stores it - the mob's target, the brain's attack, look and walk targets, entity-valued memories, the visibility cache,
 * and the entity-valued fields of goal state - so one identity is never dropped in one field and refused in another.
 * A reference lives in one of three shapes, and each is removed in the way that leaves a valid row:
 *
 * <ul>
 * <li>a bare 16-byte UUID tag under a key ({@code target}, a goal field): the key goes;</li>
 * <li>a memory envelope {@code {value, ttl}} whose value names the identity, or whose value compound carries an
 *     {@code entity} the identity names: the whole envelope goes, which is exactly what a mob without that memory
 *     writes, and what its recapture reads back;</li>
 * <li>a list of UUID tags, or a list of compounds carrying one ({@code visible_mobs}): the entries naming the
 *     identity go.</li>
 * </ul>
 */
public final class SnapshotReferencePrune {
	/** What the prune needs from the destination, and where it reports what it took out. */
	public interface Context {
		/**
		 * Whether the handover carries this identity: a member of the unit - any of its chunks, not the chunk being
		 * installed - or a destination entity that stays, which is every entity in the unit's chunks that the unit does
		 * not replace.
		 */
		boolean carried(UUID id);

		/** One reference left out, for the line that names it: which member, which field, and which identity. */
		void notCarried(ChunkPos chunk, UUID member, String type, String field, UUID id);
	}

	private static final int UUID_BYTES = 16;

	private SnapshotReferencePrune() {
	}

	/**
	 * The unit's snapshot with every reference to an identity the handover cannot carry taken out of its entity rows.
	 *
	 * <p>The rows are copied first: the caller's snapshot is left exactly as it arrived, so a refusal further on still
	 * has the bytes the child sent.
	 */
	public static SnapshotEnvelopeBatch prune(SnapshotEnvelopeBatch batch, Context context) {
		Objects.requireNonNull(batch, "batch");
		Objects.requireNonNull(context, "context");
		var records = new ArrayList<SnapshotEnvelopeBatch.Envelope>(batch.unit().chunks().size());
		for (ChunkPos position : batch.unit().chunks()) {
			var record = batch.copyRecord(position).orElseThrow(() -> new IllegalStateException(
				"the unit names a chunk the batch does not hold: " + position));
			var root = record.root().copy();
			root.getList("entities").ifPresent(rows -> {
				for (int index = 0; index < rows.size(); index++) {
					rows.getCompound(index).ifPresent(row -> pruneRow(position, row, context));
				}
			});
			records.add(new SnapshotEnvelopeBatch.Envelope(record.position(), record.completedTick(),
				record.version(), record.generation(), root));
		}
		return SnapshotEnvelopeBatch.stage(batch.unit(), records);
	}

	/**
	 * The same prune over one chunk's root, for the per-chunk install that receives a chunk at a time.
	 *
	 * @return whether anything was taken out, so a caller that would have to re-encode the snapshot can skip it
	 */
	public static boolean pruneRoot(CompoundTag root, ChunkPos position, Context context) {
		Objects.requireNonNull(root, "root");
		Objects.requireNonNull(context, "context");
		var rows = root.getList("entities").orElse(null);
		if (rows == null) return false;
		var counter = new Counting(context);
		for (int index = 0; index < rows.size(); index++) {
			rows.getCompound(index).ifPresent(row -> pruneRow(position, row, counter));
		}
		return counter.count > 0;
	}

	/** Counts what one prune took out, and forwards the line to the caller's context. */
	private static final class Counting implements Context {
		private final Context delegate;
		private int count;

		private Counting(Context delegate) {
			this.delegate = delegate;
		}

		@Override
		public boolean carried(UUID id) {
			return delegate.carried(id);
		}

		@Override
		public void notCarried(ChunkPos chunk, UUID member, String type, String field, UUID id) {
			count++;
			delegate.notCarried(chunk, member, type, field, id);
		}
	}

	/**
	 * The context a chunk install uses: the snapshot's own unit members, and the destination entities that stay.
	 *
	 * <p>A destination entity in the chunk being installed that the unit does not carry is a copy this install removes,
	 * so a reference to it is a reference to something about to be gone and is not carried. An entity in another chunk
	 * is staying as far as this chunk's install can tell.
	 */
	public static Context installContext(ServerLevel level, ChunkPos installing, java.util.Set<UUID> unitMembers) {
		Objects.requireNonNull(level, "level");
		Objects.requireNonNull(installing, "installing");
		var members = unitMembers == null ? java.util.Set.<UUID>of() : java.util.Set.copyOf(unitMembers);
		return new Context() {
			@Override
			public boolean carried(UUID id) {
				if (members.contains(id)) return true;
				var entity = level.getEntity(id);
				if (entity == null || entity.isRemoved()) return false;
				return !entity.chunkPosition().equals(installing);
			}

			@Override
			public void notCarried(ChunkPos chunk, UUID member, String type, String field, UUID id) {
				var entity = level.getEntity(id);
				var server = level.getServer();
				var player = server == null ? null : server.getPlayerList().getPlayer(id);
				CoWorldLog.info("[install] target not carried chunk={} member={} type={} field={} target={}"
						+ " unit_member={} level={} player={}", installing.x() + "," + installing.z(), member, type,
					field, id, members.contains(id),
					entity == null ? "absent" : entity.isRemoved() ? "removed" : "live " + entity.chunkPosition(),
					player == null ? "absent" : "present");
			}
		};
	}

	/** One entity row: its identity, its type, and the references its data carries. */
	private static void pruneRow(ChunkPos position, CompoundTag row, Context context) {
		var data = row.getCompound("data").orElse(null);
		var identity = row.get("uuid");
		if (data == null || identity == null) return;
		pruneCompound(position, EntityCapture.readUuid(identity), data.getStringOr("id", ""), "", data, context);
	}

	private static void pruneCompound(ChunkPos position, UUID member, String type, String path, CompoundTag data,
			Context context) {
		for (String key : new ArrayList<>(data.keySet())) {
			var value = data.get(key);
			if (value == null) continue;
			var field = path.isEmpty() ? key : path + "." + key;
			if (value instanceof CompoundTag compound && isEnvelope(compound)) {
				var inner = compound.get("value");
				if (inner == null) continue;
				var reference = named(inner);
				if (reference != null) {
					drop(data, key, position, member, type, field, reference, context);
					continue;
				}
				if (inner instanceof CompoundTag valueCompound) {
					// A look or walk target names an entity inside its value compound: the envelope is the reference's
					// unit here, because a tracker without its entity is not a state the adapter can write.
					var entity = valueCompound.get("entity");
					if (entity != null) {
						var id = named(entity);
						if (id != null && !context.carried(id)) {
							drop(data, key, position, member, type, field, id, context);
							continue;
						}
					}
					pruneCompound(position, member, type, field + ".value", valueCompound, context);
				}
				continue;
			}
			if (value instanceof ListTag list) {
				pruneList(position, member, type, field, list, context);
				continue;
			}
			if (value instanceof CompoundTag compound) {
				pruneCompound(position, member, type, field, compound, context);
				continue;
			}
			var reference = named(value);
			if (reference != null) drop(data, key, position, member, type, field, reference, context);
		}
	}

	/** A list of references: the entries naming an identity the handover cannot carry go, compound entries included. */
	private static void pruneList(ChunkPos position, UUID member, String type, String field, ListTag list,
			Context context) {
		for (int index = list.size() - 1; index >= 0; index--) {
			var element = list.get(index);
			if (element == null) continue;
			if (element instanceof CompoundTag compound) {
				var identity = compound.get("uuid");
				var id = identity == null ? null : named(identity);
				if (id != null && !context.carried(id)) {
					list.remove(index);
					context.notCarried(position, member, type, field, id);
					continue;
				}
				pruneCompound(position, member, type, field, compound, context);
				continue;
			}
			var id = named(element);
			if (id != null && !context.carried(id)) {
				list.remove(index);
				context.notCarried(position, member, type, field, id);
			}
		}
	}

	/** A memory envelope: {@code {value, ttl}} and nothing else, which is how every brain and entity memory is written. */
	private static boolean isEnvelope(CompoundTag compound) {
		return compound.size() == 2 && compound.get("ttl") != null && compound.get("value") != null;
	}

	/** The identity a tag names, or null when the tag is not a 16-byte UUID. */
	private static UUID named(Tag tag) {
		if (!(tag instanceof ByteArrayTag bytes) || bytes.getAsByteArray().length != UUID_BYTES) return null;
		return EntityCapture.readUuid(tag);
	}

	private static void drop(CompoundTag data, String key, ChunkPos position, UUID member, String type, String field,
			UUID id, Context context) {
		if (context.carried(id)) return;
		data.remove(key);
		context.notCarried(position, member, type, field, id);
	}
}
