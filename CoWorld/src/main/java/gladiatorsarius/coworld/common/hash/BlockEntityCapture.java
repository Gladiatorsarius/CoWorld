package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.hash.AdapterAccessor.FieldAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.TagValueOutput;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Streams the {@code block_entities} root list, per adapter.md. Live and pending block entities
 * share canonical normalization without promoting pending entities into the level.
 */
public final class BlockEntityCapture {
	static final int SITE = 6;
	static final String PISTON_ID = "minecraft:piston";
	static final Comparator<BlockPos> BY_YZX = Comparator.comparingInt((BlockPos pos) -> pos.getY())
		.thenComparingInt(pos -> pos.getZ())
		.thenComparingInt(pos -> pos.getX());

	private static FieldAccessor progress;
	private static FieldAccessor progressO;
	private static FieldAccessor lastTicked;
	private static FieldAccessor deathTicks;
	private static volatile boolean verified;

	private BlockEntityCapture() {
	}

	public static synchronized void verify() throws AdapterAccessor.Mismatch {
		if (verified) return;
		progress = AdapterAccessor.field(SITE, PistonMovingBlockEntity.class, "progress", float.class);
		progressO = AdapterAccessor.field(SITE, PistonMovingBlockEntity.class, "progressO", float.class);
		lastTicked = AdapterAccessor.field(SITE, PistonMovingBlockEntity.class, "lastTicked", long.class);
		deathTicks = AdapterAccessor.field(SITE, PistonMovingBlockEntity.class, "deathTicks", int.class);
		verified = true;
	}

	/** Writes the chunk's block entities and answers how many rows it wrote. */
	public static int capture(LevelChunk chunk, CanonicalWriter writer) {
		List<BlockPos> positions = new ArrayList<>(chunk.getBlockEntitiesPos());
		positions.sort(BY_YZX);
		HolderLookup.Provider registries = chunk.getLevel().registryAccess();
		Map<BlockPos, BlockEntity> liveEntities = chunk.getBlockEntities();
		writer.beginList("block_entities");
		for (BlockPos pos : positions) {
			BlockEntity live = liveEntities.get(pos);
			CompoundTag data;
			if (live == null || live.isRemoved()) {
				data = chunk.getBlockEntityNbt(pos);
				if (data == null) throw new IllegalStateException("missing block entity data");
				if (isPiston(data)) throw new IllegalStateException("pending piston overlay");
			} else {
				data = saveWithOverlay(live, registries);
			}
			writeEntry(writer, pos.getX(), pos.getY(), pos.getZ(), data);
		}
		writer.end();
		return positions.size();
	}

	static void writeEntry(CanonicalWriter writer, int x, int y, int z, CompoundTag source) {
		CompoundTag data = normalize(source);
		if (!data.contains("id")) throw new IllegalStateException("block entity missing id");
		writer.addCompound();
		writer.putInt("x", x).putInt("y", y).putInt("z", z);
		CanonicalNbt.put("data", data, writer);
		writer.end();
	}

	static CompoundTag savedCanonicalData(BlockEntity entity, HolderLookup.Provider registries) {
		return normalize(saveWithOverlay(entity, registries));
	}

	private static CompoundTag saveWithOverlay(BlockEntity entity, HolderLookup.Provider registries) {
		var problems = new ProblemReporter.Collector();
		var output = TagValueOutput.createWithContext(problems, registries);
		entity.saveWithFullMetadata(output);
		CompoundTag data = checkedSaveResult(output, problems);
		if (entity instanceof PistonMovingBlockEntity piston) writePistonOverlay(data, capturePistonState(piston));
		return data;
	}

	static CompoundTag checkedSaveResult(TagValueOutput output, ProblemReporter.Collector problems) {
		var result = output.buildResult();
		if (!problems.isEmpty()) throw new IllegalStateException("native block entity save reported an encode problem");
		return result;
	}

	static CompoundTag normalize(CompoundTag source) {
		CompoundTag data = source.copy();
		data.remove("keepPacked");
		data.remove("x");
		data.remove("y");
		data.remove("z");
		return data;
	}

	static boolean isPiston(CompoundTag data) {
		return PISTON_ID.equals(data.getStringOr("id", ""));
	}

	static void writePistonOverlay(CompoundTag data, PistonState state) {
		data.putFloat("progress", state.progress());
		data.putFloat("progress_o", state.progressO());
		data.putLong("last_ticked", state.lastTicked());
		data.putInt("death_ticks", state.deathTicks());
	}

	static PistonState readPistonOverlay(CompoundTag data) {
		return new PistonState(
			data.getFloat("progress").orElseThrow(() -> missing("progress")),
			data.getFloat("progress_o").orElseThrow(() -> missing("progress_o")),
			data.getLong("last_ticked").orElseThrow(() -> missing("last_ticked")),
			data.getInt("death_ticks").orElseThrow(() -> missing("death_ticks")));
	}

	static void restorePistonOverlay(CompoundTag data, PistonMovingBlockEntity piston) {
		ensureVerified();
		PistonState state = readPistonOverlay(data);
		progress.set(piston, state.progress());
		progressO.set(piston, state.progressO());
		lastTicked.set(piston, state.lastTicked());
		deathTicks.set(piston, state.deathTicks());
	}

	private static PistonState capturePistonState(PistonMovingBlockEntity piston) {
		ensureVerified();
		return new PistonState((float) progress.get(piston), (float) progressO.get(piston),
			(long) lastTicked.get(piston), (int) deathTicks.get(piston));
	}

	private static IllegalStateException missing(String field) {
		return new IllegalStateException("missing piston overlay " + field);
	}

	private static void ensureVerified() {
		if (verified) return;
		try {
			verify();
		} catch (AdapterAccessor.Mismatch mismatch) {
			throw new IllegalStateException("accessor mismatch site=" + mismatch.site()
				+ " target=" + mismatch.target() + " member=" + mismatch.member(), mismatch);
		}
	}

	record PistonState(float progress, float progressO, long lastTicked, int deathTicks) {
	}
}
