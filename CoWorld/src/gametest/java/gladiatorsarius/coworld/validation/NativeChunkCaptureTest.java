package gladiatorsarius.coworld.validation;

import gladiatorsarius.coworld.common.hash.NativeTailCapture;
import net.fabricmc.fabric.api.event.Event;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

import gladiatorsarius.coworld.common.hash.AdapterAccessor;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import gladiatorsarius.coworld.common.hash.BlockCapture;
import gladiatorsarius.coworld.common.hash.BlockEventCapture;
import gladiatorsarius.coworld.common.hash.BlockSnapshotRestore;
import gladiatorsarius.coworld.common.hash.ChunkSectionRestore;
import gladiatorsarius.coworld.common.hash.ChunkLightRestore;
import gladiatorsarius.coworld.common.hash.ChunkHeightmapRestore;
import gladiatorsarius.coworld.common.hash.ChunkBlockEntityRestore;
import gladiatorsarius.coworld.common.hash.SnapshotArmorStandRestore;
import gladiatorsarius.coworld.common.hash.SnapshotEntityGraph;
import gladiatorsarius.coworld.common.hash.SnapshotEnvelopeBatch;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.common.hash.CanonicalChunkHasher;
import gladiatorsarius.coworld.common.hash.CanonicalNbt;
import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.CanonicalWriter;
import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.common.hash.NativeScheduledQueueRestore;
import gladiatorsarius.coworld.common.hash.ExtraCapture;
import gladiatorsarius.coworld.common.hash.ScheduledTickCapture;
import gladiatorsarius.coworld.common.hash.ResidentChunkMetadataRestore;
import gladiatorsarius.coworld.common.hash.ResidentChunkBiomeRestore;
import gladiatorsarius.coworld.common.hash.ResidentChunkBlockRestore;
import gladiatorsarius.coworld.common.hash.ResidentChunkSnapshotInstall;
import gladiatorsarius.coworld.common.hash.ResidentChunkDeltaInstall;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceTrack;
import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import gladiatorsarius.coworld.common.sync.ChunkCatchUpSession;
import gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver;
import gladiatorsarius.coworld.common.hash.ResidentChunkLightBoundary;
import gladiatorsarius.coworld.validation.mixin.BlockEventQueueAccess;
import gladiatorsarius.coworld.common.hash.SnapshotAdapter;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ThreadedLevelLightEngine;
import net.minecraft.util.thread.ConsecutiveExecutor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockEventData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.LightChunk;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.lighting.LayerLightSectionStorage;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.lighting.LightEngine;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.ticks.LevelChunkTicks;

/**
 * Validation fixture only. It drives the production capture classes from real
 * {@code ServerLevel} tick tails in a disposable game-test world. Production code does not reference
 * this class. Its partition is fixture data, not an authoritative partition or live RNG routing.
 * The restored native sections, light layers, packed heightmaps, block entities and tick containers remain detached. Nothing here installs a chunk.
 */
public final class NativeChunkCaptureTest implements ModInitializer {
	private static final int PRIMARY_DELAY = 5;
	private static final int CONTROL_DELAY = 40;
	private static final int FLUID_DELAY = 60;
	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(16 * 1024 * 1024, 64, 1_500_000);
	private static volatile Run active;
	private static volatile SourceTrack sourceTrack;
	private static volatile ReconciliationProbe reconcileProbe;

	@Override
	public void onInitialize() {
		ServerTickEvents.START_LEVEL_TICK.register(NativeChunkCaptureTest::startLevelTick);
		var end = ServerTickEvents.END_LEVEL_TICK;
		var before = gladiatorsarius.coworld.common.CoWorldCommon.id("fixture_before_capture");
		var after = gladiatorsarius.coworld.common.CoWorldCommon.id("fixture_after_capture");
		end.addPhaseOrdering(before, Event.DEFAULT_PHASE);
		end.addPhaseOrdering(Event.DEFAULT_PHASE, after);
		end.register(before, NativeChunkCaptureTest::holdLightForTail);
		end.register(after, level -> {
			SourceTrack track = sourceTrack;
			if (track != null && track.test.getLevel() == level) sourceTrackTail(level, track);
			verifyNativeTailCapture(level);
			endLevelTick(level);
		});
	}

	@GameTest(maxTicks = 100, required = true)
	public void recordsNativeBlocksAndPendingTicks(GameTestHelper test) {
		require(active == null, "fixture already active");
		gladiatorsarius.coworld.common.log.CoWorldLog.configure("debug");
		require(SnapshotAdapter.load().isPresent(), "production snapshot adapter unavailable");
		verifyPriorRoot("before", true, test.getLevel());
		verifyPriorRoot("after", false, test.getLevel());
		verifyPriorLight("before", test.getLevel());
		verifyPriorLight("after", test.getLevel());
		verifyLightEngineBoundaries(test.getLevel());
		BlockPos primary = test.absolutePos(new BlockPos(3, 2, 3));
		int dx = Math.floorMod(primary.getX(), 16) <= 13 ? 2 : -2;
		active = new Run(test, primary, primary.offset(dx, 0, 0));
		System.out.println("COWORLD_NATIVE_CAPTURE fixture started at " + primary + " control " + active.control
			+ " level " + test.getLevel().dimension().identifier() + " gameTime " + test.getLevel().getGameTime());
	}

	private static void startLevelTick(ServerLevel level) {
		SourceTrack source = sourceTrack;
		if (source != null && source.test.getLevel() == level) sourceTrackStart(level, source);
		Run run = active;
		if (run == null || run.test.getLevel() != level) return;
		require(level.getServer().isSameThread() && level.isHandlingTick(), "not inside the expected level tick");
		if (run.armedAt < 0) {
			boolean ticking = ticking(level, run.primary) && ticking(level, run.control);
			boolean loaded = level.getChunkSource().getChunkNow(Math.floorDiv(run.primary.getX(), 16),
				Math.floorDiv(run.primary.getZ(), 16)) != null;
			if (run.waited++ % 10 == 0) {
				System.out.println("COWORLD_NATIVE_CAPTURE waiting tick " + run.waited + " gameTime " + level.getGameTime()
					+ " handling " + level.isHandlingTick() + " ticking " + ticking + " loaded " + loaded
					+ " dimension " + level.dimension().identifier());
			}
			if (!run.forced) {
				run.forced = true;
				System.out.println("COWORLD_NATIVE_CAPTURE forcing chunk " + level.setChunkForced(
					Math.floorDiv(run.primary.getX(), 16), Math.floorDiv(run.primary.getZ(), 16), true));
			}
			if (!ticking && !loaded) return;
			var lit = Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, true);
			require(level.setBlock(run.primary, lit, Block.UPDATE_CLIENTS), "could not set the primary fixture lamp");
			require(level.setBlock(run.control, lit, Block.UPDATE_CLIENTS), "could not set the control fixture lamp");
			require(!level.hasNeighborSignal(run.primary) && !level.hasNeighborSignal(run.control), "fixture lamps have power");
			run.armedAt = level.getGameTime();
			require(level.setBlock(run.axisMarker, Blocks.GOLD_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS),
				"could not place asymmetric fixture block");
			require(level.setBlock(run.chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.WATERLOGGED, true), Block.UPDATE_CLIENTS),
				"could not place fixture chest");
			var chest = (ChestBlockEntity) level.getBlockEntity(run.chest);
			require(chest != null, "fixture did not create a live chest");
			var namedChest = new ItemStack(Items.CHEST);
			namedChest.set(DataComponents.CUSTOM_NAME, Component.literal("CoWorld fixture chest"));
			chest.applyComponentsFromItemStack(namedChest);
			chest.setItem(4, new ItemStack(Items.DIAMOND, 3));
			chest.setItem(19, new ItemStack(Items.COPPER_INGOT, 2));
			var chunk = level.getChunkAt(run.primary);
			run.secondChest = new BlockPos(chunk.getPos().getMinBlockX() + 8, run.chest.getY() + 12, chunk.getPos().getMinBlockZ() + 6);
			require(level.setBlock(run.secondChest, Blocks.CHEST.defaultBlockState(), Block.UPDATE_CLIENTS),
				"could not create a second independent fixture chest");
			require(chunk.getHeight(Heightmap.Types.WORLD_SURFACE, 4, 13) < 63
				&& chunk.getHeight(Heightmap.Types.WORLD_SURFACE, 13, 4) < 63, "fixture height marker would not be asymmetric");
			var heightMarker = new BlockPos(chunk.getPos().getMinBlockX() + 4, 63, chunk.getPos().getMinBlockZ() + 13);
			require(level.setBlock(heightMarker, Blocks.IRON_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS),
				"could not place asymmetric height marker");
			require(level.setBlock(residentBlockMarker(chunk.getPos()), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS),
				"could not place the native block restore marker");
			var registry = level.registryAccess().lookupOrThrow(Registries.BIOME);
			var plains = registry.getOrThrow(Biomes.PLAINS);
			var desert = registry.getOrThrow(Biomes.DESERT);
			// The disposable source chunk gets its two real biome holders through the native resolver.
			var markerSection = chunk.getSection(level.getSectionIndex(run.axisMarker.getY()));
			markerSection.fillBiomesFromNoise((x, y, z) -> x == 1 && y == 2 && z == 3 ? desert : plains, 0, 0, 0);
			var above = chunk.getSection(level.getSectionIndex(run.axisMarker.getY()) + 1);
			above.fillBiomesFromNoise((x, y, z) -> x == 3 && y == 0 && z == 2 ? plains : desert, 0, 0, 0);
			ArmorStand stand = Objects.requireNonNull(EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.COMMAND));
			stand.setPos(run.control.getX() + 0.5, run.control.getY() + 2, run.control.getZ() + 0.5);
			stand.setNoGravity(true);
			stand.setShowArms(true);
			stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
			require(level.addFreshEntity(stand), "could not add fixture armor stand");
			run.stand = stand;
			level.scheduleTick(run.fluid, Fluids.WATER, FLUID_DELAY);
			run.armedTicking = ticking;
			level.scheduleTick(run.primary, Blocks.REDSTONE_LAMP, PRIMARY_DELAY);
			level.scheduleTick(run.control, Blocks.REDSTONE_LAMP, CONTROL_DELAY);
			System.out.println("COWORLD_NATIVE_CAPTURE armed at gameTime " + run.armedAt + " entityTicking " + ticking
				+ " after " + run.waited + " ticks; primary due " + (run.armedAt + PRIMARY_DELAY)
				+ " control due " + (run.armedAt + CONTROL_DELAY));
		}
		run.startLevelTick = level.getGameTime();
		run.startServerTick = level.getServer().getTickCount();
		run.startPending = lit(level, run.primary) && scheduled(level, run.primary);
		armNativeTailCapture(level, run);
	}

	private static void armNativeTailCapture(ServerLevel level, Run run) {
		int phase = Math.toIntExact(run.startLevelTick - run.armedAt);
		require(phase >= 0 && phase < PRIMARY_DELAY, "unexpected native-tail start phase");
		if (phase == 1) require(!run.tailWrongTime.cancel(), "wrong-time request remained pending for a later tail");
		var chunk = level.getChunkAt(run.primary);
		if (run.tailPartitions == null) {
			run.tailPartitions = new RngCapture.Partitions();
			run.tailPartitions.install(chunk.getPos(), new RngCapture.PartitionState(
				new RngCapture.State(RngCapture.State.LEGACY, 41, false, -0.0), -17));
		}
		// The standalone fixture entity and its detached RNG input stay in this exact column.
		require(run.stand.chunkPosition().equals(chunk.getPos()), "tail fixture entity left the source chunk");
		run.tailAttemptCurrent = true;
		run.tailResult = null;
		if (phase == 0) {
			var cancelled = NativeTailCapture.arm(level, chunk, run.startLevelTick + 1, List.of(run.stand),
				run.tailPartitions, () -> true, ignored -> { throw new AssertionError("cancelled request delivered bytes"); });
			require(cancelled.cancel() && !cancelled.cancel(), "cancellation did not remove the exact request once");
		}
		long expected = run.startLevelTick + (phase == 0 ? 100 : 1);
		var armed = NativeTailCapture.arm(level, chunk, expected, List.of(run.stand), run.tailPartitions,
			() -> run.tailAttemptCurrent && run.tailLightResume != null && !run.tailLightTimedOut.get(), captured -> {
				require(run.tailResult == null && run.tailLightResume != null && !level.isHandlingTick(),
					"capture did not run once at the real Fabric tail with the worker held");
				run.tailResult = captured;
			});
		require(run.tailResult == null, "arming before native level completion exposed bytes");
		if (phase == 1) run.tailAttemptCurrent = false;
		if (phase == 0) {
			// Leave the mismatched request armed. The exact handle must be expired after this tail.
			run.tailWrongTime = armed;
		}
	}

	private static void holdLightForTail(ServerLevel level) {
		Run run = active;
		if (run == null || run.test.getLevel() != level || run.armedAt < 0) return;
		require(run.tailResult == null, "bytes escaped before the default Fabric tail phase");
		long phase = run.startLevelTick - run.armedAt;
		boolean first = phase == 0;
		if (first) verifyBusyNativePublication(level, run);
		if (phase == 2) {
			var pass = beginNativePublication(level, run, LightLayer.SKY);
			run.skyPass = pass;
			run.tailLightResume = pass.probe().leave();
			run.tailLightTimedOut = pass.probe().timedOut();
			return;
		}
		var parked = new CountDownLatch(1);
		var resume = new CountDownLatch(1);
		var timedOut = new java.util.concurrent.atomic.AtomicBoolean();
		run.tailLightTimedOut = timedOut;
		try {
			var worker = (ConsecutiveExecutor) AdapterAccessor.field(2, ThreadedLevelLightEngine.class,
				"consecutiveExecutor", ConsecutiveExecutor.class).get(level.getLightEngine());
			worker.schedule(() -> {
				parked.countDown();
				timedOut.set(!awaitFixtureLight(resume, 25));
			});
			require(awaitFixtureLight(parked, 4), "fixture could not hold the native light worker for native tail");
			run.tailLightResume = resume;
			if (first) verifyIdleForeignQueue(level, run);
			if (run.replayBaselines != null && level.getGameTime() == run.armedAt + PRIMARY_DELAY) {
				setReplaySlot(level.getChunkAt(run.primary), Blocks.STONE.defaultBlockState(), Blocks.ANDESITE.defaultBlockState());
			}
		} catch (AdapterAccessor.Mismatch failure) {
			resume.countDown();
			throw new AssertionError("fixture native light worker accessor mismatch", failure);
		} catch (RuntimeException | Error failure) {
			resume.countDown();
			throw failure;
		}
	}

	private record ReconciliationProbe(LayerLightSectionStorage<?> storage, CountDownLatch reached,
			CountDownLatch leave, java.util.concurrent.atomic.AtomicBoolean armed,
			java.util.concurrent.atomic.AtomicBoolean timedOut) {}

	public static void atNativeReconciliation(LayerLightSectionStorage<?> storage) {
		var probe = reconcileProbe;
		if (probe == null || probe.storage() != storage || !probe.armed().compareAndSet(true, false)) return;
		probe.reached().countDown();
		probe.timedOut().set(!awaitFixtureLight(probe.leave(), 10));
	}

	private static NativePass beginNativePublication(ServerLevel level, Run run, LightLayer layer) {
		var engine = (ThreadedLevelLightEngine) level.getLightEngine();
		var finish = new CountDownLatch(1);
		var failed = new java.util.concurrent.atomic.AtomicReference<Throwable>();
		var chunk = level.getChunkAt(run.primary);
		try {
			var storage = (LayerLightSectionStorage<?>) AdapterAccessor.field(2, LightEngine.class, "storage",
				LayerLightSectionStorage.class).get(engine.getLayerListener(layer));
			var worker = (ConsecutiveExecutor) AdapterAccessor.field(2, ThreadedLevelLightEngine.class,
				"consecutiveExecutor", ConsecutiveExecutor.class).get(engine);
			var update = AdapterAccessor.method(2, ThreadedLevelLightEngine.class, "runUpdate", void.class);
			var probe = new ReconciliationProbe(storage, new CountDownLatch(1), new CountDownLatch(1),
				new java.util.concurrent.atomic.AtomicBoolean(false), new java.util.concurrent.atomic.AtomicBoolean());
			reconcileProbe = probe;
			worker.schedule(() -> {
				try {
					withForeignQueuedRow(engine, chunk, layer, false, () -> {
						probe.armed().set(true);
						update.invoke(engine);
					});
				} catch (Throwable failure) {
					failed.set(failure);
				} finally {
					finish.countDown();
				}
			});
			try {
				require(awaitFixtureLight(probe.reached(), 5), "worker did not enter real native light reconciliation");
				return new NativePass(probe, finish, failed);
			} catch (RuntimeException | Error failure) {
				probe.leave().countDown();
				reconcileProbe = null;
				throw failure;
			}
		} catch (AdapterAccessor.Mismatch failure) {
			throw new AssertionError("fixture native light reconciliation accessor mismatch", failure);
		}
	}

	private record NativePass(ReconciliationProbe probe, CountDownLatch finish,
			java.util.concurrent.atomic.AtomicReference<Throwable> failed) {
		void checkStillHeld() {
			require(!probe.timedOut().get() && finish.getCount() == 1, "fixture native publication was no longer held");
		}

		void finishAndCheck() {
			probe.leave().countDown();
			reconcileProbe = null;
			require(awaitFixtureLight(finish, 5) && failed.get() == null,
				"fixture native publication did not finish cleanly: " + failed.get());
		}
	}

	private static void verifyBusyNativePublication(ServerLevel level, Run run) {
		var pass = beginNativePublication(level, run, LightLayer.BLOCK);
		try {
			try {
				ChunkSnapshotCapture.captureAtTickTail(level, level.getChunkAt(run.primary), level.getGameTime(),
					List.of(run.stand), run.tailPartitions);
				throw new AssertionError("capture returned bytes during native light reconciliation");
			} catch (IllegalStateException decline) {
				require("native light reconciliation is in progress".equals(decline.getMessage()),
					"capture did not decline without waiting on native publication: " + decline);
				pass.checkStillHeld();
			}
		} finally {
			pass.finishAndCheck();
		}
		System.out.println("COWORLD_NATIVE_LIGHT_RECONCILIATION busy native pass refused without bytes at " + level.getGameTime());
	}

	private static void verifyIdleForeignQueue(ServerLevel level, Run run) {
		var engine = (ThreadedLevelLightEngine) level.getLightEngine();
		var chunk = level.getChunkAt(run.primary);
		var initial = ChunkSnapshotCapture.captureAtTickTail(level, chunk, level.getGameTime(), List.of(run.stand), run.tailPartitions);
		withForeignQueuedRow(engine, chunk, LightLayer.BLOCK, true, () -> {
			var captured = ChunkSnapshotCapture.captureAtTickTail(level, chunk, level.getGameTime(), List.of(run.stand), run.tailPartitions);
			require(Arrays.equals(initial, captured), "a non-reconciling foreign queue entry changed the target bytes");
		});
		System.out.println("COWORLD_NATIVE_LIGHT_RECONCILIATION idle foreign pending row allowed at " + level.getGameTime());
	}

	private static void withForeignQueuedRow(ThreadedLevelLightEngine engine, LevelChunk target, LightLayer layer, boolean workerHeld, Runnable action) {
		var listener = engine.getLayerListener(layer);
		var foreign = new ChunkPos(target.getPos().x() + 64, target.getPos().z() + 64);
		var section = SectionPos.of(foreign, engine.getMinLightSection());
		long key = section.asLong();
		try {
			var storage = AdapterAccessor.field(2, LightEngine.class, "storage", LayerLightSectionStorage.class).get(listener);
			var queued = (Long2ObjectMap<?>) AdapterAccessor.field(2, LayerLightSectionStorage.class, "queuedSections",
				Long2ObjectMap.class).get(storage);
			var queue = AdapterAccessor.method(2, LayerLightSectionStorage.class, "queueSectionData", void.class, long.class, DataLayer.class);
			require(!queued.containsKey(key) && listener.getDataLayerData(section) == null,
				"fixture foreign light row already occupied");
			var dirty = AdapterAccessor.field(2, LayerLightSectionStorage.class, "hasInconsistencies", boolean.class);
			boolean wasDirty = (boolean) dirty.get(storage);
			queue.invoke(storage, key, new DataLayer());
			try {
				require(queued.containsKey(key), "fixture did not queue a foreign light row");
				action.run();
			} finally {
				queue.invoke(storage, key, (Object) null);
				if (workerHeld) dirty.set(storage, wasDirty);
			}
		} catch (AdapterAccessor.Mismatch failure) {
			throw new AssertionError("fixture native foreign light queue accessor mismatch", failure);
		}
	}

	private static void verifyNativeTailCapture(ServerLevel level) {
		Run run = active;
		if (run == null || run.test.getLevel() != level || run.armedAt < 0) return;
		require(run.tailLightResume != null && !run.tailLightTimedOut.get(), "fixture lacked light exclusion");
		try {
			long now = level.getGameTime();
			int phase = Math.toIntExact(run.startLevelTick - run.armedAt);
			require(now == run.startLevelTick + 1, "fixture did not exercise normal native tick advancement");
			if (phase < 2) {
				require(run.tailResult == null, "wrong-time or retired capture delivered bytes");
				System.out.println("COWORLD_NATIVE_TAIL_CAPTURE refused " + (phase == 0 ? "wrong time" : "retired attempt") + " at " + now);
			} else if (phase == 2) {
				require(run.tailResult == null, "native tail delivered bytes while sky publication was busy");
				run.skyPass.checkStillHeld();
				System.out.println("COWORLD_NATIVE_SKY_PUBLICATION refused armed tail without bytes at " + now);
			} else {
				var result = run.tailResult;
				require(result != null && result.gameTime() == now, "positive tail did not deliver exact native time");
				var direct = ChunkSnapshotCapture.captureAtTickTail(level, level.getChunkAt(run.primary), now,
					List.of(run.stand), run.tailPartitions);
				require(Arrays.equals(result.canonicalBytes(), direct), "tail path changed the canonical root bytes");
				System.out.println("COWORLD_NATIVE_TAIL_CAPTURE byte-exact native tail " + now);
			}
		} finally {
			if (run.skyPass != null) {
				var pass = run.skyPass;
				run.skyPass = null;
				pass.finishAndCheck();
			} else {
				run.tailLightResume.countDown();
			}
			run.tailLightResume = null;
		}

	}

	private static void endLevelTick(ServerLevel level) {
		Run run = active;
		if (run == null || run.test.getLevel() != level || run.armedAt < 0) return;
		require(level.getServer().isSameThread() && !level.isHandlingTick(), "not at the expected level tick tail");
		long now = level.getGameTime();
		long serverTick = level.getServer().getTickCount();
		long due = run.armedAt + PRIMARY_DELAY;
		require(lit(level, run.control) && scheduled(level, run.control), "not-yet-due control changed");
		if (now == due - 1) {
			require(run.beforeServerTick < 0, "duplicate before capture");
			require(lit(level, run.primary) && scheduled(level, run.primary), "missing pending primary lamp at tail");
			run.beforeServerTick = serverTick;
			level.blockEvent(run.chest, Blocks.CHEST, 1, 2);
			level.blockEvent(run.chest, Blocks.CHEST, 1, 0);
			writeCapture("before", level, run, -1, -1);
		} else if (now == due) {
			require(run.startServerTick == serverTick && run.startPending,
				"the consuming tick did not start inside the same server tick with the primary still queued");
			require(!lit(level, run.primary) && !scheduled(level, run.primary), "primary native tick was not consumed");
			require(run.nativeChestEventParams.equals(List.of(2, 0)) && run.nativeChestEventTick == now,
				"restored chest events did not execute exactly once in original native order at the next tick");
			require(eventRows(level, level.getChunkAt(run.chest).getPos()).isEmpty(), "native chest events remained queued after consumption");
			writeCapture("after", level, run, run.startServerTick, run.startLevelTick);
			System.out.println("COWORLD_NATIVE_BLOCK_EVENT_RESTORE consumed [2, 0] in native order at " + now);
			active = null;
			System.out.println("COWORLD_NATIVE_CAPTURE two consecutive real ServerLevel tails verified");
			run.test.succeed();
		} else if (now > due) {
			throw new AssertionError("fixture missed the exact native due tick");
		}
	}

	private static boolean ticking(ServerLevel level, BlockPos pos) {
		return level.isPositionTickingWithEntitiesLoaded(pos.asLong());
	}

	private static boolean lit(ServerLevel level, BlockPos pos) {
		var state = level.getBlockState(pos);
		require(state.is(Blocks.REDSTONE_LAMP), "fixture block replaced");
		return state.getValue(RedstoneLampBlock.LIT);
	}

	private static boolean scheduled(ServerLevel level, BlockPos pos) {
		return level.getBlockTicks().hasScheduledTick(pos, Blocks.REDSTONE_LAMP);
	}

	private static void writeCapture(String file, ServerLevel level, Run run, long dueStartServerTick, long dueStartLevelTick) {
		LevelChunk chunk = level.getChunkAt(run.primary);
		require(chunk.getPos().equals(level.getChunkAt(run.control).getPos()), "control is not in the captured chunk");
		long tick = level.getGameTime();
		var entities = new ArrayList<Entity>();
		for (Entity entity : level.getAllEntities()) {
			if (entity.chunkPosition().equals(chunk.getPos())) entities.add(entity);
		}
		require(entities.size() == 1 && entities.getFirst() == run.stand
			&& !run.stand.isPassenger() && !run.stand.isVehicle(), "unexpected fixture entity membership");
		if (run.partition == null) {
			run.partition = new RngCapture.Partitions();
			try {
				ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities, run.partition);
				throw new AssertionError("capture accepted a missing fixture partition");
			} catch (IllegalStateException missing) {
				require("missing chunk random partition".equals(missing.getMessage()), "unexpected decline " + missing);
			}
			run.partition.install(chunk.getPos(), new RngCapture.PartitionState(
				new RngCapture.State(RngCapture.State.LEGACY, 41, false, -0.0), -17));
		}
		run.stand.setYRot(360.0F);
		byte[] fullCapture = ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities, run.partition);
		// This isolated fixture owns the disposable native source queues and restores their registration in finally.
		chunk.unregisterTickContainerFromLevel(level);
		try {
			ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities, run.partition);
			throw new AssertionError("capture accepted unregistered native queues");
		} catch (IllegalStateException expected) {
			require("native scheduler container does not match loaded chunk".equals(expected.getMessage()), "unexpected decline " + expected);
		} finally {
			chunk.registerTickContainerInLevel(level);
		}
		require(Arrays.equals(fullCapture, ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities, run.partition)),
			"re-registering the original queues changed the captured root");
		System.out.println("COWORLD_NATIVE_SCHEDULER_BOUNDARY fresh " + tick
			+ " accepted scheduled native queues, declined missing registration, and recaptured the same root after cleanup");
		verifyRootAndDetachedTicks(fullCapture, level, chunk, run, tick);
		if (run.beforeServerTick == level.getServer().getTickCount()) {
			verifyResidentMetadata(fullCapture, level, chunk, run, entities, tick);
			verifyResidentBiomes(fullCapture, level, chunk, run, entities, tick);
			verifyResidentBlocks(fullCapture, level, chunk, run, entities, tick);
			verifyResidentBaseline(fullCapture, level, chunk, run, entities, tick);
			verifyPublishedLightFlag(fullCapture, level, chunk, run, entities, tick);
			verifyRegisteredRestore(fullCapture, level, chunk, run, entities, tick);
			verifyNativeBlockEvents(fullCapture, level, chunk, run, tick);
		} else {
			verifyResidentDelta(fullCapture, level, chunk, run, entities, tick);
		}
		var writer = new CanonicalWriter().rootCompound()
			.putLong("level_tick", tick).putLong("server_tick", level.getServer().getTickCount())
			.putLong("due_start_server_tick", dueStartServerTick).putLong("due_start_level_tick", dueStartLevelTick)
			.putInt("primary_ticking", run.armedTicking ? 1 : 0)
			.putInt("chunk_x", chunk.getPos().x()).putInt("chunk_z", chunk.getPos().z())
			.putInt("min_y", chunk.getMinY()).putInt("sections", chunk.getSections().length)
			.putString("dimension", level.dimension().identifier().toString())
			.putString("stand_uuid", run.stand.getUUID().toString());
		writePos(writer, "chest", run.chest, 0);
		writePos(writer, "fluid", run.fluid, run.armedAt + FLUID_DELAY);
		writePos(writer, "primary", run.primary, run.armedAt + PRIMARY_DELAY);
		writePos(writer, "control", run.control, run.armedAt + CONTROL_DELAY);
		BlockCapture.capture(chunk, writer);
		ScheduledTickCapture.captureBlockTicks(chunk, tick, writer);
		byte[] capture = writer.end().toByteArray();
		Path directory = Path.of(Objects.requireNonNull(System.getenv("COWORLD_CAPTURE_DIR"), "missing fixture output directory"));
		try {
			Files.write(directory.resolve(file + ".canonical"), capture, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
			Files.write(directory.resolve(file + ".full.canonical"), fullCapture,
				StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
		} catch (IOException failure) {
			throw new UncheckedIOException(failure);
		}
	}

	private static void verifyRootAndDetachedTicks(byte[] canonical, ServerLevel level, LevelChunk chunk,
			Run run, long tick) {
		var root = byteIdenticalRoot(canonical, level.dimension().identifier(), chunk.getPos());
		verifyLight(root, level, "fresh " + tick);
		verifyHeightmaps(root, chunk, tick);
		verifyArmorStand(root, level, chunk.getPos(), (ArmorStand) run.stand, tick);
		var rows = root.getList("blocks").orElseThrow();
		if (tick == run.armedAt + PRIMARY_DELAY - 1) {
			try {
				BlockSnapshotRestore.stage(rows, LevelHeightAccessor.create(level.getMinY() + 16, level.getHeight()));
				throw new AssertionError("restore accepted shifted-Y destination at identical height");
			} catch (IllegalArgumentException shifted) {
				require("invalid snapshot block row 0".equals(shifted.getMessage()), "unexpected shifted-Y decline " + shifted);
			}
			System.out.println("COWORLD_NATIVE_BLOCK_STAGE rejected shifted-Y destination");
		}
		var biomeRows = root.getCompound("extra").orElseThrow().getList("biomes").orElseThrow();
		var biomes = level.registryAccess().lookupOrThrow(Registries.BIOME);
		var staged = ChunkSectionRestore.stage(rows, biomeRows, level, biomes);
		verifyDetachedChest(root, staged, level, chunk, run, tick);
		var live = chunk.getSections();
		var atMarkerSection = staged.get(level.getSectionIndex(run.axisMarker.getY()));
		require(atMarkerSection.getBlockState(5, 7, 12).is(Blocks.GOLD_BLOCK), "asymmetric gold marker moved");
		require(!atMarkerSection.getBlockState(12, 7, 5).is(Blocks.GOLD_BLOCK), "axes swapped on asymmetric gold marker");
		require(atMarkerSection.getNoiseBiome(1, 2, 3) == biomes.getOrThrow(Biomes.DESERT)
			&& atMarkerSection.getNoiseBiome(3, 2, 1) == biomes.getOrThrow(Biomes.PLAINS), "asymmetric holder moved");
		var above = staged.get(level.getSectionIndex(run.axisMarker.getY()) + 1);
		require(above.getNoiseBiome(3, 0, 2) == biomes.getOrThrow(Biomes.PLAINS)
			&& above.getNoiseBiome(2, 0, 3) == biomes.getOrThrow(Biomes.DESERT), "asymmetric upper holder moved");
		require(above.getNoiseBiome(0, 0, 0) != atMarkerSection.getNoiseBiome(0, 0, 0), "adjacent rows lost distinct backgrounds");
		var atChestSection = staged.get(level.getSectionIndex(run.chest.getY()));
		require(atChestSection.hasFluid() && atChestSection.getFluidState(run.chest.getX() & 15,
			run.chest.getY() & 15, run.chest.getZ() & 15).isSourceOfType(Fluids.WATER), "waterlogged chest lost its fluid");
		require(staged.size() == live.length, "restored section count mismatch");
		for (int section = 0; section < live.length; section++) {
			var restored = staged.get(section);
			var source = live[section];
			require(restored != source && restored.hasOnlyAir() == source.hasOnlyAir()
				&& restored.hasFluid() == source.hasFluid()
				&& restored.isRandomlyTickingBlocks() == source.isRandomlyTickingBlocks()
				&& restored.isRandomlyTickingFluids() == source.isRandomlyTickingFluids(), "native section counters diverge");
			for (int y = 0; y < 16; y++) {
				for (int z = 0; z < 16; z++) {
					for (int x = 0; x < 16; x++) {
						require(restored.getBlockState(x, y, z) == source.getBlockState(x, y, z),
							"restored block palette cell differs from native chunk");
					}
				}
			}
			for (int y = 0; y < 4; y++) {
				for (int z = 0; z < 4; z++) {
					for (int x = 0; x < 4; x++) {
						require(restored.getNoiseBiome(x, y, z) == source.getNoiseBiome(x, y, z),
							"restored quart holder differs from native chunk");
					}
				}
			}
		}
		System.out.println("COWORLD_NATIVE_SECTION_STAGE matched " + (live.length * 4096) + " blocks and "
			+ (live.length * 64) + " biome cells, flag parity and asymmetric live holders at gameTime " + tick);
		ListTag blocks = root.getList("block_ticks").orElseThrow();
		var restoredBlocks = ScheduledTickCapture.restoreBlockTicks(chunk.getPos(), blocks);
		require(restoredBlocks.hasScheduledTick(run.primary, Blocks.REDSTONE_LAMP) == scheduled(level, run.primary),
			"restored primary lamp queue membership diverged");
		require(restoredBlocks.hasScheduledTick(run.control, Blocks.REDSTONE_LAMP), "restored control tick missing");
		compareRestoredTicks(blocks, restoredBlocks, block -> BuiltInRegistries.BLOCK.getKey(block));

		ListTag fluids = root.getList("fluid_ticks").orElseThrow();
		var restoredFluids = ScheduledTickCapture.restoreFluidTicks(chunk.getPos(), fluids);
		require(restoredFluids.hasScheduledTick(run.fluid, Fluids.WATER), "restored future fluid tick missing");
		compareRestoredTicks(fluids, restoredFluids, fluid -> BuiltInRegistries.FLUID.getKey(fluid));
		System.out.println("COWORLD_NATIVE_DECODE_ROOT byte-identical at gameTime " + tick
			+ "; detached scheduled ticks restored and drained: block " + blocks.size() + ", fluid " + fluids.size());
	}

	private static void verifyPriorRoot(String phase, boolean primaryExpected, ServerLevel target) {
		Path prior = Path.of(Objects.requireNonNull(System.getenv("COWORLD_PRIOR_ROOT_DIR"), "missing prior root dir"));
		var position = new ChunkPos(12411, 421364);
		byte[] canonical;
		try {
			canonical = Files.readAllBytes(prior.resolve(phase + ".full.canonical"));
		} catch (IOException failure) {
			throw new UncheckedIOException(failure);
		}
		var root = byteIdenticalRoot(canonical, Identifier.withDefaultNamespace("overworld"), position);
		var staged = ChunkSectionRestore.stage(root.getList("blocks").orElseThrow(),
			root.getCompound("extra").orElseThrow().getList("biomes").orElseThrow(),
			LevelHeightAccessor.create(-64, 384), target.registryAccess().lookupOrThrow(Registries.BIOME));
		require(staged.size() == 24, "prior restored section count mismatch");
		var lamp = Blocks.REDSTONE_LAMP.defaultBlockState();
		// Original fixture witnesses: x low bits 0/2, z low bits 11, world Y 8 is section 4 local Y 8.
		require(staged.get(4).getBlockState(0, 8, 11) == lamp.setValue(RedstoneLampBlock.LIT, primaryExpected),
			"prior restored primary lamp state mismatch");
		require(staged.get(4).getBlockState(2, 8, 11) == lamp.setValue(RedstoneLampBlock.LIT, true),
			"prior restored control lamp state mismatch");
		System.out.println("COWORLD_PRIOR_BLOCK_STAGE " + phase + " native palettes and lamp states verified");
		var blocks = root.getList("block_ticks").orElseThrow();
		var restoredBlocks = ScheduledTickCapture.restoreBlockTicks(position, blocks);
		require(restoredBlocks.hasScheduledTick(new BlockPos(198576, 8, 6741835), Blocks.REDSTONE_LAMP)
			== primaryExpected, "prior restored primary tick mismatch");
		require(restoredBlocks.hasScheduledTick(new BlockPos(198578, 8, 6741835), Blocks.REDSTONE_LAMP),
			"prior restored future control missing");
		compareRestoredTicks(blocks, restoredBlocks, block -> BuiltInRegistries.BLOCK.getKey(block));
		var fluids = root.getList("fluid_ticks").orElseThrow();
		var restoredFluids = ScheduledTickCapture.restoreFluidTicks(position, fluids);
		require(restoredFluids.hasScheduledTick(new BlockPos(198578, 11, 6741835), Fluids.WATER),
			"prior restored future fluid tick missing");
		compareRestoredTicks(fluids, restoredFluids, fluid -> BuiltInRegistries.FLUID.getKey(fluid));
		System.out.println("COWORLD_PRIOR_ROOT " + phase + " byte-identical; detached block " + blocks.size()
			+ ", fluid " + fluids.size());
	}

	private static void verifyPriorLight(String phase, ServerLevel target) {
		var prior = Path.of(Objects.requireNonNull(System.getenv("COWORLD_PRIOR_SECTION_ROOT_DIR")));
		try {
			byte[] source = Files.readAllBytes(prior.resolve(phase + ".full.canonical"));
			// Fixed envelope from the digest-verified hosted #32 fixture.
			var root = byteIdenticalRoot(source, Identifier.withDefaultNamespace("overworld"), new ChunkPos(60467, -480983));
			verifyLight(root, target, "recorded " + phase);
			var recorded = ChunkHeightmapRestore.stage(root.getCompound("extra").orElseThrow()
				.getList("heightmaps").orElseThrow(), LevelHeightAccessor.create(-64, 384));
			require(recorded.size() == 4 && recorded.stream().allMatch(layer -> layer.cells().getRaw().length == 37
				&& layer.cells().getSize() == 256), "recorded heightmap shape changed");
			System.out.println("COWORLD_NATIVE_HEIGHTMAP_STAGE recorded " + phase + " four native types and 37 words each");
		} catch (IOException failure) {
			throw new UncheckedIOException(failure);
		}
	}

	private static void verifyLight(CompoundTag root, ServerLevel target, String label) {
		var engine = target.getLightEngine();
		var rows = root.getCompound("extra").orElseThrow().getList("light").orElseThrow();
		var staged = ChunkLightRestore.stage(rows, engine);
		require(staged.size() == rows.size() && !staged.isEmpty()
			&& staged.size() < engine.getLightSectionCount() * 2, "missing light turned into zero layers");
		boolean block = false;
		boolean sky = false;
		boolean padding = false;
		boolean nonUniform = false;
		boolean includedZero = false;
		for (int i = 0; i < rows.size(); i++) {
			var row = rows.getCompound(i).orElseThrow();
			var light = staged.get(i);
			var expected = row.getByteArray("data").orElseThrow();
			int nativeY = row.getInt("y").orElseThrow();
			var nativeLayer = "block".equals(row.getString("layer").orElseThrow()) ? LightLayer.BLOCK : LightLayer.SKY;
			require(light.sectionY() * 16 == nativeY && light.light() == nativeLayer
				&& Arrays.equals(expected, light.data().getData()), "staged light identity differs from capture");
			block |= nativeLayer == LightLayer.BLOCK;
			sky |= nativeLayer == LightLayer.SKY;
			padding |= nativeY < target.getMinY() || nativeY > target.getMaxY();
			boolean allZero = true;
			for (int cell = 0; cell < 4096; cell++) {
				int raw = expected[cell >>> 1] & 0xff;
				int nibble = (raw >>> ((cell & 1) * 4)) & 15;
				require(light.data().get(cell & 15, cell >>> 8, (cell >>> 4) & 15) == nibble,
					"staged light nibble moved");
				nonUniform |= nibble != (expected[0] & 15);
				allZero &= nibble == 0;
			}
			includedZero |= allZero;
		}
		require(block && sky && padding && includedZero, "fixture must include block, sky, padding and a present zero layer");
		if (label.startsWith("recorded ")) require(nonUniform, "recorded light must include non-uniform data");
		System.out.println("COWORLD_NATIVE_LIGHT_STAGE " + label + " present " + staged.size()
			+ " layers; block, sky, padding, omitted layers and all " + (4096 * staged.size()) + " nibbles verified");
	}

	private static void verifyLightEngineBoundaries(ServerLevel target) {
		var engine = new LevelLightEngine(new LightChunkGetter() {
			@Override
			public LightChunk getChunkForLighting(int x, int z) {
				throw new AssertionError("light staging looked up a live chunk");
			}

			@Override
			public ServerLevel getLevel() {
				return target;
			}
		}, true, false) {
			@Override
			public void queueSectionData(LightLayer layer, SectionPos section, DataLayer data) {
				throw new AssertionError("light staging queued destination data");
			}
		};
		int min = target.getLightEngine().getMinLightSection();
		int maxExclusive = target.getLightEngine().getMaxLightSection();
		require(engine.getMinLightSection() == min && engine.getMaxLightSection() == maxExclusive
			&& min == target.getMinSectionY() - 1 && maxExclusive == target.getMaxSectionY() + 2,
			"unexpected native light padding");
		var edges = lightRow(min, "block");
		edges.add(lightRow(maxExclusive - 1, "block").getFirst());
		var staged = ChunkLightRestore.stage(edges, engine);
		require(staged.size() == 2 && staged.getFirst().sectionY() == min
			&& staged.getLast().sectionY() == maxExclusive - 1
			&& staged.stream().allMatch(layer -> layer.light() == LightLayer.BLOCK && layer.data().get(5, 7, 12) == 0),
			"padding endpoint lost or absent layers replaced with zero data");
		for (ListTag refused : List.of(lightRow(min - 1, "block"), lightRow(maxExclusive, "block"), lightRow(min, "sky"))) {
			try {
				ChunkLightRestore.stage(refused, engine);
				throw new AssertionError("staging accepted unsupported layer or outside padding");
			} catch (IllegalArgumentException expected) {
				require("snapshot light row outside destination support".equals(expected.getMessage()), "wrong decline " + expected);
			}
		}
		require(!engine.hasLightWork(), "light staging created pending work");
		System.out.println("COWORLD_NATIVE_LIGHT_STAGE actual padded endpoints and permitted kinds verified; no queued work");
	}

	private static ListTag lightRow(int section, String kind) {
		var row = new CompoundTag();
		row.putInt("y", section * 16);
		row.putString("layer", kind);
		row.putByteArray("data", new byte[DataLayer.SIZE]);
		var result = new ListTag();
		result.add(row);
		return result;
	}

	private static void verifyHeightmaps(CompoundTag root, LevelChunk chunk, long tick) {
		var rows = root.getCompound("extra").orElseThrow().getList("heightmaps").orElseThrow();
		var staged = ChunkHeightmapRestore.stage(rows, chunk);
		var nativeMaps = chunk.getHeightmaps();
		require(staged.size() == nativeMaps.size() && !staged.isEmpty(), "stage added or dropped native types");
		require(!chunk.hasPrimedHeightmap(Heightmap.Types.WORLD_SURFACE_WG)
			&& staged.stream().noneMatch(layer -> layer.type() == Heightmap.Types.WORLD_SURFACE_WG), "omitted generation map was primed");
		boolean sawAsymmetric = false;
		for (var layer : staged) {
			var actual = nativeMaps.stream().filter(entry -> entry.getKey() == layer.type()).findFirst().orElseThrow().getValue();
			require(Arrays.equals(layer.cells().getRaw(), actual.getRawData()), "staged words differ from native heightmap");
			for (int z = 0; z < 16; z++) {
				for (int x = 0; x < 16; x++) {
					require(layer.cells().get(z * 16 + x) + chunk.getMinY() == actual.getFirstAvailable(x, z),
						"staged column differs from native height");
				}
			}
			if (layer.type() == Heightmap.Types.WORLD_SURFACE) {
				require(layer.cells().get(13 * 16 + 4) + chunk.getMinY() == 64
					&& layer.cells().get(4 * 16 + 13) + chunk.getMinY() < 64, "height marker moved or was clamped");
				sawAsymmetric = true;
			}
		}
		require(sawAsymmetric, "missing world surface heightmap");
		System.out.println("COWORLD_NATIVE_HEIGHTMAP_STAGE fresh " + tick + " matched exact words and "
			+ (256 * staged.size()) + " columns against native maps; asymmetric marker and omitted map verified");
	}

	private static void verifyDetachedChest(CompoundTag root, List<LevelChunkSection> terrain, ServerLevel level,
			LevelChunk chunk, Run run, long tick) {
		// The captured root includes GameTest scaffolding. This witness covers only the two real chest rows.
		var blockEntities = new ListTag();
		for (var node : root.getList("block_entities").orElseThrow()) {
			var row = (CompoundTag) node;
			var position = new BlockPos(row.getInt("x").orElseThrow(), row.getInt("y").orElseThrow(), row.getInt("z").orElseThrow());
			if (position.equals(run.chest) || position.equals(run.secondChest)) blockEntities.add(row);
		}
		var staged = ChunkBlockEntityRestore.stage(blockEntities, terrain, chunk.getPos(), level, level.registryAccess());
		require(staged.size() == 2 && staged.getFirst() instanceof ChestBlockEntity
			&& staged.getLast() instanceof ChestBlockEntity && staged.getLast().getBlockPos().equals(run.secondChest)
			&& staged.getLast().getLevel() == null, "wrong staged block entity set");
		var restored = (ChestBlockEntity) staged.getFirst();
		var source = (ChestBlockEntity) chunk.getBlockEntity(run.chest);
		require(source != null && restored != source && restored.getLevel() == null && !restored.isRemoved()
			&& restored.getBlockPos().equals(run.chest) && restored.getBlockState() == source.getBlockState(),
			"restored chest was not detached at the exact native state and position");
		require(restored.getCustomName() != null && "CoWorld fixture chest".equals(restored.getCustomName().getString())
			&& restored.getItem(4).getItem() == Items.DIAMOND && restored.getItem(4).getCount() == 3
			&& restored.getItem(19).getItem() == Items.COPPER_INGOT && restored.getItem(19).getCount() == 2,
			"saved fixture chest content changed");
		for (int slot = 0; slot < restored.getContainerSize(); slot++) {
			require(ItemStack.matches(restored.getItem(slot), source.getItem(slot)), "restored chest inventory differs from live source");
		}
		var malformed = blockEntities.copy();
		malformed.getCompound(0).orElseThrow().getCompound("data").orElseThrow().putString("unexpected_fixture_key", "no default");
		try {
			ChunkBlockEntityRestore.stage(malformed, terrain, chunk.getPos(), level, level.registryAccess());
			throw new AssertionError("block entity staging allowed dropped data");
		} catch (IllegalArgumentException expected) {
			require("snapshot block entity data changed on native round trip".equals(expected.getMessage()), "wrong decline " + expected);
		}
		var invalidName = blockEntities.copy();
		invalidName.getCompound(0).orElseThrow().getCompound("data").orElseThrow().putIntArray("CustomName", new int[] {1, 2});
		try {
			ChunkBlockEntityRestore.stage(invalidName, terrain, chunk.getPos(), level, level.registryAccess());
			throw new AssertionError("block entity staging ignored a native load problem");
		} catch (IllegalArgumentException expected) {
			require("could not read detached snapshot block entity data".equals(expected.getMessage()), "wrong decline " + expected);
		}
		var reversed = new ListTag();
		reversed.add(blockEntities.getLast());
		reversed.add(blockEntities.getFirst());
		try {
			ChunkBlockEntityRestore.stage(reversed, terrain, chunk.getPos(), level, level.registryAccess());
			throw new AssertionError("block entity staging accepted distinct out-of-order positions");
		} catch (IllegalArgumentException expected) {
			require("outside, duplicate or unordered snapshot block entity position".equals(expected.getMessage()), "wrong decline " + expected);
		}
		System.out.println("COWORLD_NATIVE_BLOCK_ENTITY_STAGE fresh " + tick
			+ " verified detached named chest, all inventory slots, native load problem and distinct out-of-order refusal");
	}

	private static void verifyArmorStand(CompoundTag root, ServerLevel level, ChunkPos position, ArmorStand live, long tick) {
		var uuid = live.getUUID();
		var unit = new TransferUnit(level.dimension().identifier(), Set.of(position));
		var graph = SnapshotEntityGraph.stage(SnapshotEnvelopeBatch.stage(unit,
			List.of(new SnapshotEnvelopeBatch.Envelope(position, tick, 0, 0, root))));
		require(level.getEntity(uuid) == live, "original armor stand not found in the live level");
		var stand = SnapshotArmorStandRestore.stage(graph, position, uuid, level);
		require(stand != live && stand.level() == level && stand.getUUID().equals(uuid)
			&& stand.position().equals(live.position()) && stand.getYRot() == 360.0F
			&& stand.getXRot() == live.getXRot() && stand.tickCount == live.tickCount
			&& stand.getItemBySlot(EquipmentSlot.HEAD).is(Items.DIAMOND_HELMET)
			&& stand.showArms() && !stand.isPassenger() && !stand.isVehicle(), "stand native state did not round trip");
		require(level.getEntity(uuid) == live, "staging replaced the registered armor stand");
		for (var indexed : level.getAllEntities()) require(indexed != stand, "staging registered armor stand");
		var altered = root.copy();
		altered.getList("entities").orElseThrow().getCompound(0).orElseThrow().getCompound("data").orElseThrow()
			.putInt("unused_coworld_fixture_field", 1);
		var bad = SnapshotEntityGraph.stage(SnapshotEnvelopeBatch.stage(unit,
			List.of(new SnapshotEnvelopeBatch.Envelope(position, tick, 0, 0, altered))));
		try {
			SnapshotArmorStandRestore.stage(bad, position, uuid, level);
			throw new AssertionError("armor stand staging accepted data dropped by native load");
		} catch (IllegalArgumentException expected) {
			require("snapshot armor stand data changed on native round trip".equals(expected.getMessage()), "unexpected decline " + expected);
		}
		require(level.getEntity(uuid) == live, "declined staging changed live armor stand");
		System.out.println("COWORLD_NATIVE_ARMOR_STAND_STAGE fresh " + tick
			+ " restored exact live state, raw yaw and diamond helmet without registration, and declined a dropped field");
	}

	private static ChunkAccess metadataFaultTarget;
	private static Runnable checkAppliedBeforeFault;

	public static void afterInhabitedTime(ChunkAccess chunk) {
		if (chunk != metadataFaultTarget) return;
		metadataFaultTarget = null;
		checkAppliedBeforeFault.run();
		throw new IllegalStateException("fixture fault after writing native inhabited time");
	}

	private static LevelChunkSection biomeFaultTarget;
	private static Runnable checkBiomesBeforeFault;

	public static void afterBiomeFill(LevelChunkSection section) {
		if (section != biomeFaultTarget) return;
		biomeFaultTarget = null;
		checkBiomesBeforeFault.run();
		throw new IllegalStateException("fixture fault after filling the second native biome palette");
	}

	private static ChunkAccess lightFlagFaultTarget;
	private static boolean enteredLightFlagFault;

	public static void afterPublishedLightFlag(ChunkAccess chunk, boolean correct) {
		if (chunk != lightFlagFaultTarget) return;
		lightFlagFaultTarget = null;
		require(chunk.isLightCorrect() == correct, "light flag fault ran before the native setter completed");
		enteredLightFlagFault = true;
		throw new IllegalStateException("fixture fault after setting native light flag");
	}

	private static void verifyPublishedLightFlag(byte[] baseline, ServerLevel level, LevelChunk chunk,
			Run run, List<Entity> entities, long tick) {
		var pos = chunk.getPos();
		var dimension = level.dimension().identifier();
		var unit = new TransferUnit(dimension, Set.of(pos));
		var root = SnapshotAdapter.decodeRoot(baseline, LIMITS, dimension, pos);
		var engine = level.getLightEngine();
		var distinct = ChunkLightRestore.stage(root.getCompound("extra").orElseThrow().getList("light").orElseThrow(), engine);
		require(!distinct.isEmpty(), "fixture needs published native layers");
		var rawLayers = distinct.stream().map(row -> engine.getLayerListener(row.light())
			.getDataLayerData(SectionPos.of(pos, row.sectionY()))).toList();
		boolean correct = chunk.isLightCorrect();
		chunk.setLightCorrect(!correct);
		byte[] disturbed = ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities, run.partition);
		require(!Arrays.equals(disturbed, baseline), "fixture did not actually change the native light flag");
		var wrongBytes = root.copy();
		var affected = wrongBytes.getCompound("extra").orElseThrow().getList("light").orElseThrow().getCompound(0).orElseThrow();
		var bytes = affected.getByteArray("data").orElseThrow();
		bytes[17] ^= (byte) 0x20;
		affected.putByteArray("data", bytes);
		var missing = root.copy();
		missing.getCompound("extra").orElseThrow().getList("light").orElseThrow().remove(0);
		rejectPublishedLightFlag(level, chunk, unit, tick - 1, root, "native light flag restore tick mismatch");
		rejectPublishedLightFlag(level, chunk, unit, tick, wrongBytes, "published native light bytes differ from snapshot");
		rejectPublishedLightFlag(level, chunk, unit, tick, missing, "published native light inventory differs from snapshot");
		verifyResidentQueueRefusal(level, chunk, unit, tick, root, distinct, run, entities);
		require(Arrays.equals(disturbed, ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities, run.partition)),
			"invalid published light input changed the disturbed root");
		var batch = SnapshotEnvelopeBatch.stage(unit, List.of(new SnapshotEnvelopeBatch.Envelope(pos, tick, 0, 0, root)));
		lightFlagFaultTarget = chunk;
		enteredLightFlagFault = false;
		try {
			ResidentChunkLightBoundary.restoreFlagAtPausedTickTail(level, chunk, batch);
			throw new AssertionError("fixture did not exercise native light flag rollback");
		} catch (IllegalStateException result) {
			require(enteredLightFlagFault && "native light flag replacement failed and was rolled back".equals(result.getMessage())
				&& "fixture fault after setting native light flag".equals(result.getCause().getMessage()), "unexpected native light flag rollback result " + result);
		} finally {
			lightFlagFaultTarget = null;
		}
		require(Arrays.equals(disturbed, ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities, run.partition)),
			"light flag rollback did not restore the disturbed root");
		chunk.tryMarkSaved();
		ResidentChunkLightBoundary.restoreFlagAtPausedTickTail(level, chunk, batch);
		require(chunk.isLightCorrect() == correct && chunk.isUnsaved(), "flag did not restore or did not mark the chunk unsaved");
		for (int i = 0; i < distinct.size(); i++) {
			var row = distinct.get(i);
			require(engine.getLayerListener(row.light()).getDataLayerData(SectionPos.of(pos, row.sectionY())) == rawLayers.get(i),
				"the flag boundary replaced live light storage");
		}
		require(Arrays.equals(baseline, ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities, run.partition)),
			"published light flag retry did not reproduce the full snapshot bytes");
		System.out.println("COWORLD_NATIVE_PUBLISHED_LIGHT_FLAG fresh " + tick + " checked " + distinct.size()
			+ " published layers without changes; three mutation-free refusals, exact flag rollback and byte-exact retry");
	}

	private static void verifyResidentQueueRefusal(ServerLevel level, LevelChunk chunk, TransferUnit unit, long tick,
			CompoundTag root, List<ChunkLightRestore.Layer> layers, Run run, List<Entity> entities) {
		var engine = (ThreadedLevelLightEngine) level.getLightEngine();
		var listener = engine.getLayerListener(LightLayer.BLOCK);
		var zone = layers.stream().filter(layer -> layer.light() == LightLayer.BLOCK).findFirst().orElseThrow();
		var pos = chunk.getPos();
		var section = SectionPos.of(pos, zone.sectionY());
		var point = new BlockPos(pos.getMinBlockX() + 5, zone.sectionY() * 16 + 7, pos.getMinBlockZ() + 12);
		try {
			int fixtureSite = 2;
			var worker = (ConsecutiveExecutor) AdapterAccessor.field(fixtureSite, ThreadedLevelLightEngine.class,
				"consecutiveExecutor", ConsecutiveExecutor.class).get(engine);
			var storage = AdapterAccessor.field(fixtureSite, LightEngine.class, "storage", LayerLightSectionStorage.class).get(listener);
			var inconsistent = AdapterAccessor.field(fixtureSite, LayerLightSectionStorage.class, "hasInconsistencies", boolean.class);
			var queued = (Long2ObjectMap<?>) AdapterAccessor.field(fixtureSite, LayerLightSectionStorage.class,
				"queuedSections", Long2ObjectMap.class).get(storage);
			var queue = AdapterAccessor.method(fixtureSite, LayerLightSectionStorage.class,
				"queueSectionData", void.class, long.class, DataLayer.class);
			var parked = new CountDownLatch(1);
			var resume = new CountDownLatch(1);
			var timedOut = new java.util.concurrent.atomic.AtomicBoolean();
			worker.schedule(() -> {
				parked.countDown();
				timedOut.set(!awaitFixtureLight(resume, 25));
			});
			try {
				require(awaitFixtureLight(parked, 4), "fixture could not hold the native light worker");
				// Only this disposable fixture holds its light worker here. This calls the native storage queue directly,
				// not the public threaded dispatcher. It does not test dispatcher ordering or flag restore's caller exclusion.
				var published = listener.getDataLayerData(section);
				int visible = listener.getLightValue(point);
				require(published != null && published.get(5, 7, 12) == visible, "fixture target is not published block light");
				var pending = published.copy();
				pending.set(5, 7, 12, (visible + 1) & 15);
				boolean wasInconsistent = (boolean) inconsistent.get(storage);
				long key = section.asLong();
				require(!queued.containsKey(key), "fixture would overwrite a native pending layer");
				try {
					queue.invoke(storage, key, pending);
					require(listener.getDataLayerData(section) == pending && listener.getLightValue(point) == visible,
						"queued resident row did not shadow the storage getter while gameplay kept old light");
					rejectPublishedLightFlag(level, chunk, unit, tick, root, "native target light still has queued layers");
					try {
						ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities, run.partition);
						throw new AssertionError("capture returned bytes for a queued native light shadow");
					} catch (IllegalStateException expected) {
						require("native target light still has queued layers".equals(expected.getMessage()),
							"unexpected native capture refusal " + expected);
					}
					System.out.println("COWORLD_NATIVE_PUBLISHED_LIGHT_CAPTURE refused queued shadow without snapshot bytes at " + tick);
				} finally {
					queue.invoke(storage, key, (Object) null);
					inconsistent.set(storage, wasInconsistent);
				}
				require(listener.getDataLayerData(section) == published && listener.getLightValue(point) == visible && !timedOut.get(),
					"fixture did not clean native queued light without changing its published bytes");
				System.out.println("COWORLD_NATIVE_PUBLISHED_LIGHT_QUEUE fresh " + tick
					+ " queued resident shadow refused; visible nibble and original layer unchanged");
			} finally {
				resume.countDown();
			}
		} catch (AdapterAccessor.Mismatch failure) {
			throw new AssertionError("fixture native light queue access mismatch", failure);
		}
	}

	private static boolean awaitFixtureLight(CountDownLatch latch, int seconds) {
		try {
			return latch.await(seconds, TimeUnit.SECONDS);
		} catch (InterruptedException failure) {
			Thread.currentThread().interrupt();
			return false;
		}
	}

	private static void rejectPublishedLightFlag(ServerLevel level, LevelChunk chunk, TransferUnit unit,
			long tick, CompoundTag root, String reason) {
		var batch = SnapshotEnvelopeBatch.stage(unit, List.of(new SnapshotEnvelopeBatch.Envelope(chunk.getPos(), tick, 0, 0, root)));
		try {
			ResidentChunkLightBoundary.restoreFlagAtPausedTickTail(level, chunk, batch);
			throw new AssertionError("invalid published light input accepted: " + reason);
		} catch (IllegalArgumentException | IllegalStateException expected) {
			require(reason.equals(expected.getMessage()), "unexpected published light refusal " + expected);
		}
	}

	private record ReplayBaselines(ChunkCatchUpSession good, ChunkCatchUp.Scope goodScope,
			ChunkCatchUpSession rejected, ChunkCatchUp.Scope rejectedScope, ChunkCatchUp.Boundary installed) {}

	private static void setReplaySlot(LevelChunk chunk, BlockState from, BlockState to) {
		var slot = residentBlockMarker(chunk.getPos());
		var section = chunk.getSection(chunk.getSectionIndex(slot.getY()));
		require(section.setBlockState(slot.getX() & 15, slot.getY() & 15, slot.getZ() & 15, to) == from,
			"fixture replay slot did not hold the expected state");
	}

	private static void verifyResidentDelta(byte[] producer, ServerLevel level, LevelChunk chunk,
			Run run, List<Entity> entities, long tick) {
		var baselines = Objects.requireNonNull(run.replayBaselines, "fixture first receiver was not installed");
		var before = baselines.installed();
		require(tick == before.completedTick() + 1, "fixture producer delta did not come from the next native tick");
		var after = new ChunkCatchUp.Boundary(tick, before.version() + 1);
		var slot = residentBlockMarker(chunk.getPos());
		var stone = Blocks.STONE.defaultBlockState();
		var andesite = Blocks.ANDESITE.defaultBlockState();
		require(level.getBlockState(slot) == andesite, "source result did not hold the native producer change");
		String producerHash = CanonicalChunkHasher.hex(CanonicalChunkHasher.hash(producer));
		// This one disposable world emulates the paused destination by removing only the producer's slot change.
		// All other genuine tick results stay in place, including the scheduled lamp and block-event changes.
		setReplaySlot(chunk, andesite, stone);
		chunk.tryMarkSaved();
		var destinationBefore = ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities, run.partition);
		String badHash = CanonicalChunkHasher.hex(CanonicalChunkHasher.hash(destinationBefore));
		require(!producerHash.equals(badHash), "fixture producer and destination unexpectedly match before replay");
		var good = baselines.good();
		var receiver = good.receiver().orElseThrow();
		var gap = new ChunkCatchUp.Delta(baselines.goodScope(), after.version(), new ChunkCatchUp.Boundary(tick + 1, after.version() + 1));
		require(receiver.offer(gap, 32).kind() == ChunkDeltaReceiver.Kind.BUFFERED && receiver.pending().isEmpty()
			&& receiver.applied().equals(before) && level.getBlockState(slot) == stone,
			"future version applied before its predecessor");
		var wrongScope = new ChunkCatchUp.Scope(baselines.goodScope().baselineId(), baselines.goodScope().dimension(),
			chunk.getPos(), baselines.goodScope().generation() + 1);
		var foreign = new ChunkCatchUp.Delta(wrongScope, before.version(), after);
		require(receiver.offer(foreign, 32).kind() == ChunkDeltaReceiver.Kind.WRONG_SCOPE && receiver.pending().isEmpty(),
			"foreign generation issued a native admission");
		var rejectedSession = baselines.rejected();
		var rejected = rejectedSession.receiver().orElseThrow();
		var wrongResult = new ChunkCatchUp.Delta(baselines.rejectedScope(), before.version(), after);
		var badReceipt = rejected.offer(wrongResult, 32).receipt();
		var badPayload = new ResidentChunkDeltaInstall.Change(wrongResult, slot, ResidentChunkDeltaInstall.SlotState.STONE,
			ResidentChunkDeltaInstall.SlotState.ANDESITE, badHash);
		rejectResidentBaseline(() -> ResidentChunkDeltaInstall.applyNextAtPausedTickTail(level, chunk, rejectedSession,
			rejectedSession.attempt(), badReceipt, badPayload, LIMITS, entities, run.partition),
			"resident delta complete result differs before write");
		require(rejected.applied().equals(before) && rejected.pending().orElseThrow().receipt() == badReceipt
			&& level.getBlockState(slot) == stone && !chunk.isUnsaved()
			&& Arrays.equals(destinationBefore, ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities, run.partition)),
			"wrong complete producer result wrote or advanced the destination");
		try {
			ResidentChunkDeltaInstall.applyNextAtPausedTickTail(level, chunk, rejectedSession, rejectedSession.attempt(),
				badReceipt, new ResidentChunkDeltaInstall.Change(wrongResult, slot, ResidentChunkDeltaInstall.SlotState.STONE,
					ResidentChunkDeltaInstall.SlotState.ANDESITE, producerHash), LIMITS, entities, run.partition);
			throw new AssertionError("fixture retried a terminal admission");
		} catch (IllegalArgumentException failure) {
			require("the pending admission is already claimed".equals(failure.getMessage()), "unexpected terminal admission error " + failure);
		}
		var delta = new ChunkCatchUp.Delta(baselines.goodScope(), before.version(), after);
		var ready = receiver.offer(delta, 32);
		require(ready.kind() == ChunkDeltaReceiver.Kind.READY && receiver.applied().equals(before), "valid next version advanced on metadata alone");
		var payload = new ResidentChunkDeltaInstall.Change(delta, slot, ResidentChunkDeltaInstall.SlotState.STONE,
			ResidentChunkDeltaInstall.SlotState.ANDESITE, producerHash);
		ResidentChunkDeltaInstall.applyNextAtPausedTickTail(level, chunk, good, good.attempt(), ready.receipt(), payload,
			LIMITS, entities, run.partition);
		require(receiver.applied().equals(after) && good.installed().orElseThrow().equals(before)
			&& receiver.pending().orElseThrow().delta().equals(gap), "native replay failed to advance exactly one version and promote its successor");
		rejectResidentBaseline(() -> ResidentChunkDeltaInstall.applyNextAtPausedTickTail(level, chunk, good,
			good.attempt(), ready.receipt(), payload, LIMITS, entities, run.partition), "resident delta does not match the current admission");
		require(level.getBlockState(slot) == andesite && chunk.isUnsaved() && receiver.applied().equals(after)
			&& Arrays.equals(producer, ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities, run.partition)),
			"native replay or duplicate refusal did not preserve complete producer bytes and advancement");
		System.out.println("COWORLD_NATIVE_RESIDENT_DELTA fresh " + tick + " advanced " + before.version() + " -> " + after.version()
			+ "; gap buffered; foreign generation and wrong full result refused; duplicate receipt refused; byte-exact native replay");
	}

	private static LevelChunk snapshotReadFaultTarget;
	private static ChunkCatchUpSession snapshotReadFaultSession;
	private static int snapshotReadsBeforeFault;

	public static void beforeResidentSnapshotRead(ServerLevel level, LevelChunk chunk) {
		if (chunk != snapshotReadFaultTarget || --snapshotReadsBeforeFault != 0) return;
		snapshotReadFaultTarget = null;
		require(level.getBlockState(residentBlockMarker(chunk.getPos())) == Blocks.STONE.defaultBlockState(),
			"fixture readback fault did not occur after the native write");
		require(snapshotReadFaultSession.receiver().isEmpty(), "fixture saw a receiver before full-root verification");
		throw new IllegalStateException("fixture interrupted post-write full-root readback");
	}

	private static void verifyResidentBaseline(byte[] baseline, ServerLevel level, LevelChunk chunk,
			Run run, List<Entity> entities, long tick) {
		var pos = chunk.getPos();
		var slot = residentBlockMarker(pos);
		var dimension = level.dimension().identifier();
		var section = chunk.getSection(chunk.getSectionIndex(slot.getY()));
		var andesite = Blocks.ANDESITE.defaultBlockState();
		var stone = Blocks.STONE.defaultBlockState();
		section.setBlockState(slot.getX() & 15, slot.getY() & 15, slot.getZ() & 15, andesite);
		chunk.tryMarkSaved();
		var disturbed = ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities, run.partition);
		var attempt = new UUID(53, 1);
		var scope = new ChunkCatchUp.Scope(new UUID(53, 2), dimension, pos, 3);
		var boundary = new ChunkCatchUp.Boundary(tick, 8);
		var expected = new ResidentChunkSnapshotInstall.ExpectedBaseline(attempt, scope, boundary, slot, andesite);
		var session = new ChunkCatchUpSession(attempt);
		var wrongAttempt = new ChunkCatchUpSession(new UUID(53, 3));
		rejectResidentBaseline(() -> ResidentChunkSnapshotInstall.installFirstAtPausedTickTail(level, chunk, wrongAttempt,
			expected, 3, boundary, baseline, LIMITS, entities, run.partition), "resident snapshot baseline or attempt mismatch");
		require(wrongAttempt.receiver().isEmpty(), "wrong attempt published a receiver");
		rejectResidentBaseline(() -> ResidentChunkSnapshotInstall.installFirstAtPausedTickTail(level, chunk, session,
			expected, 3, new ChunkCatchUp.Boundary(tick, 9), baseline, LIMITS, entities, run.partition),
			"resident snapshot baseline or attempt mismatch");
		var wrongRoot = SnapshotAdapter.decodeRoot(baseline, LIMITS, dimension, pos);
		wrongRoot.getCompound("random").orElseThrow().putInt("position_state", -18);
		var writer = new CanonicalWriter().rootCompound();
		CanonicalNbt.putAll(wrongRoot, writer);
		var wrongBytes = writer.end().toByteArray();
		rejectResidentBaseline(() -> ResidentChunkSnapshotInstall.installFirstAtPausedTickTail(level, chunk, session,
			expected, 3, boundary, wrongBytes, LIMITS, entities, run.partition), "resident snapshot differs outside the selected slot");
		require(session.receiver().isEmpty() && !chunk.isUnsaved()
			&& Arrays.equals(disturbed, ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities, run.partition)),
			"resident baseline refusal changed the installed frontier or disturbed root");
		snapshotReadFaultTarget = chunk;
		snapshotReadFaultSession = session;
		snapshotReadsBeforeFault = 2;
		try {
			ResidentChunkSnapshotInstall.installFirstAtPausedTickTail(level, chunk, session, expected, 3, boundary,
				baseline, LIMITS, entities, run.partition);
			throw new AssertionError("fixture did not interrupt the post-write full-root verification");
		} catch (IllegalStateException failure) {
			require("native block replacement failed and was rolled back".equals(failure.getMessage())
				&& "fixture interrupted post-write full-root readback".equals(failure.getCause().getMessage()),
				"unexpected resident baseline rollback result " + failure);
		} finally {
			snapshotReadFaultTarget = null;
			snapshotReadFaultSession = null;
		}
		require(session.state() == ChunkCatchUpSession.State.AWAITING_SNAPSHOT && session.receiver().isEmpty()
			&& level.getBlockState(slot) == andesite && !chunk.isUnsaved()
			&& Arrays.equals(disturbed, ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities, run.partition)),
			"post-write failure did not restore exact prior state before leaving the receiver unpublished");
		ResidentChunkSnapshotInstall.installFirstAtPausedTickTail(level, chunk, session, expected, 3, boundary,
			baseline, LIMITS, entities, run.partition);
		var receiver = session.receiver().orElseThrow();
		require(session.installed().orElseThrow().equals(boundary) && receiver.applied().equals(boundary)
			&& receiver.pending().isEmpty() && level.getBlockState(slot) == stone && chunk.isUnsaved()
			&& Arrays.equals(baseline, ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities, run.partition)),
			"receiver did not publish on the byte-exact native baseline");
		rejectResidentBaseline(() -> ResidentChunkSnapshotInstall.installFirstAtPausedTickTail(level, chunk, session,
			expected, 3, boundary, baseline, LIMITS, entities, run.partition), "resident snapshot baseline or attempt mismatch");
		require(session.receiver().orElseThrow() == receiver, "repeat first install replaced the receiver");
		chunk.tryMarkSaved();
		var unchangedAttempt = new UUID(53, 4);
		var unchangedScope = new ChunkCatchUp.Scope(new UUID(53, 5), dimension, pos, 3);
		var unchangedSession = new ChunkCatchUpSession(unchangedAttempt);
		ResidentChunkSnapshotInstall.installFirstAtPausedTickTail(level, chunk, unchangedSession,
			new ResidentChunkSnapshotInstall.ExpectedBaseline(unchangedAttempt, unchangedScope, boundary, slot, stone),
			3, boundary, baseline, LIMITS, entities, run.partition);
		require(unchangedSession.receiver().orElseThrow().applied().equals(boundary) && !chunk.isUnsaved(),
			"already-exact root failed to publish without a write");
		run.replayBaselines = new ReplayBaselines(session, scope, unchangedSession, unchangedScope, boundary);
		System.out.println("COWORLD_NATIVE_RESIDENT_BASELINE fresh " + tick
			+ " three mutation-free refusals; full-root readback fault rolled back before publication; native retry and already-exact read published the expected receiver");
	}

	private static void rejectResidentBaseline(Runnable action, String reason) {
		try {
			action.run();
			throw new AssertionError("invalid resident baseline accepted: " + reason);
		} catch (IllegalArgumentException expected) {
			require(reason.equals(expected.getMessage()), "unexpected resident baseline refusal " + expected);
		}
	}

	private static LevelChunkSection blockFaultTarget;
	private static BlockPos blockFaultPos;

	public static void afterNativeBlockSetter(LevelChunkSection section, int x, int y, int z, BlockState state) {
		if (section != blockFaultTarget || (blockFaultPos.getX() & 15) != x || (blockFaultPos.getY() & 15) != y
			|| (blockFaultPos.getZ() & 15) != z || state != Blocks.STONE.defaultBlockState()) return;
		blockFaultTarget = null;
		require(section.getBlockState(x, y, z) == state, "fixture fault preceded the native block setter");
		throw new IllegalStateException("fixture fault after native block setter");
	}

	private static void verifyResidentBlocks(byte[] baseline, ServerLevel level, LevelChunk chunk,
			Run run, List<Entity> entities, long tick) {
		var pos = chunk.getPos();
		var slot = residentBlockMarker(pos);
		var dimension = level.dimension().identifier();
		var unit = new TransferUnit(dimension, Set.of(pos));
		var root = SnapshotAdapter.decodeRoot(baseline, LIMITS, dimension, pos);
		var baselineSections = chunk.getSections().clone();
		var index = chunk.getSectionIndex(slot.getY());
		var section = baselineSections[index];
		var biomes = section.getBiomes();
		var palette = section.getStates();
		var stone = Blocks.STONE.defaultBlockState();
		var andesite = Blocks.ANDESITE.defaultBlockState();
		require(level.getBlockState(slot) == stone, "native fixture marker did not enter gameplay state");
		section.setBlockState(slot.getX() & 15, slot.getY() & 15, slot.getZ() & 15, andesite);
		chunk.tryMarkSaved();
		require(level.getBlockState(slot) == andesite, "fixture disturbance not visible through gameplay block lookup");
		byte[] disturbed = ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities, run.partition);
		require(!Arrays.equals(disturbed, baseline), "fixture block disturbance did not enter live capture");
		var batch = blockBatch(unit, pos, tick, root);
		rejectResidentBlockRestore(level, chunk, slot, andesite, blockBatch(unit, pos, tick - 1, root), "native block restore tick mismatch");
		rejectResidentBlockRestore(level, chunk, slot, stone, batch, "native block restore old state mismatch");
		var wrongPair = root.copy();
		blockRow(wrongPair, chunk, slot).putString("state", "minecraft:dirt");
		rejectResidentBlockRestore(level, chunk, slot, andesite, blockBatch(unit, pos, tick, wrongPair),
			"native block restore unsupported block pair");
		var secondChange = root.copy();
		var second = blockRow(secondChange, chunk, slot.above());
		second.putString("state", second.getStringOr("state", "").equals("minecraft:stone") ? "minecraft:andesite" : "minecraft:stone");
		second.put("properties", new CompoundTag());
		rejectResidentBlockRestore(level, chunk, slot, andesite, blockBatch(unit, pos, tick, secondChange),
			"native block restore found other block differences");
		require(!chunk.isUnsaved() && Arrays.equals(disturbed, ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities, run.partition)),
			"refused resident block replacement changed the canonical root or dirty bit");
		blockFaultTarget = section;
		blockFaultPos = slot;
		try {
			ResidentChunkBlockRestore.replaceAtPausedTickTail(level, chunk, slot, andesite, batch);
			throw new AssertionError("fixture did not exercise the native block setter rollback");
		} catch (IllegalStateException expected) {
			require("native block replacement failed and was rolled back".equals(expected.getMessage())
				&& "fixture fault after native block setter".equals(expected.getCause().getMessage()),
				"unexpected native block rollback result " + expected);
		} finally {
			blockFaultTarget = null;
			blockFaultPos = null;
		}
		require(level.getBlockState(slot) == andesite && !chunk.isUnsaved()
			&& Arrays.equals(disturbed, ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities, run.partition)),
			"native rollback did not restore the exact disturbed root and original clean state");
		ResidentChunkBlockRestore.replaceAtPausedTickTail(level, chunk, slot, andesite, batch);
		require(chunk.isUnsaved() && level.getBlockState(slot) == stone && Arrays.equals(baselineSections, chunk.getSections())
			&& section.getBiomes() == biomes && section.getStates() == palette,
			"native replacement did not preserve section and palette identity and expose the saved replacement");
		require(Arrays.equals(baseline, ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities, run.partition)),
			"native block retry did not reproduce full canonical snapshot bytes");
		System.out.println("COWORLD_NATIVE_RESIDENT_BLOCK fresh " + tick
			+ " installed one stone/andesite slot; four mutation-free refusals; exact setter rollback and byte-exact retry");
	}

	private static SnapshotEnvelopeBatch blockBatch(TransferUnit unit, ChunkPos pos, long tick, CompoundTag root) {
		return SnapshotEnvelopeBatch.stage(unit, List.of(new SnapshotEnvelopeBatch.Envelope(pos, tick, 0, 0, root)));
	}

	private static CompoundTag blockRow(CompoundTag root, LevelChunk chunk, BlockPos pos) {
		int row = ((pos.getY() - chunk.getMinY()) << 8) + ((pos.getZ() & 15) << 4) + (pos.getX() & 15);
		return root.getList("blocks").orElseThrow().getCompound(row).orElseThrow();
	}

	private static BlockPos residentBlockMarker(ChunkPos chunk) {
		return new BlockPos(chunk.getMinBlockX() + 7, 37, chunk.getMinBlockZ() + 9);
	}

	private static void rejectResidentBlockRestore(ServerLevel level, LevelChunk chunk, BlockPos slot,
			BlockState old, SnapshotEnvelopeBatch batch, String reason) {
		try {
			ResidentChunkBlockRestore.replaceAtPausedTickTail(level, chunk, slot, old, batch);
			throw new AssertionError("invalid resident block batch accepted: " + reason);
		} catch (IllegalArgumentException expected) {
			require(reason.equals(expected.getMessage()), "unexpected native block refusal " + expected);
		}
	}

	private static void verifyResidentBiomes(byte[] baseline, ServerLevel level, LevelChunk chunk,
			Run run, List<Entity> entities, long tick) {
		var pos = chunk.getPos();
		var dimension = level.dimension().identifier();
		var unit = new TransferUnit(dimension, Set.of(pos));
		var root = SnapshotAdapter.decodeRoot(baseline, LIMITS, dimension, pos);
		var baselineSections = chunk.getSections().clone();
		var blockPalettes = Arrays.stream(baselineSections).map(LevelChunkSection::getStates).toList();
		var originalBiomes = Arrays.stream(baselineSections).map(LevelChunkSection::getBiomes).toList();
		var registry = level.registryAccess().lookupOrThrow(Registries.BIOME);
		var desert = registry.getOrThrow(Biomes.DESERT);
		var plains = registry.getOrThrow(Biomes.PLAINS);
		int firstIndex = 0, secondIndex = 2;
		int[][] quartCells = {{1, 2, 3}, {3, 0, 1}};
		int[] sectionIndices = {firstIndex, secondIndex};
		int x = QuartPos.fromBlock(pos.getMinBlockX());
		int z = QuartPos.fromBlock(pos.getMinBlockZ());
		int minY = QuartPos.fromBlock(chunk.getMinY());
		require(minY < 0, "fixture needs a negative quart height origin");
		for (int i = 0; i < sectionIndices.length; i++) {
			int index = sectionIndices[i];
			int[] cell = quartCells[i];
			int y = minY + 4 * index;
			var original = originalBiomes.get(index);
			var old = original.get(cell[0], cell[1], cell[2]);
			var replacement = old == desert ? plains : desert;
			baselineSections[index].fillBiomesFromNoise((cx, cy, cz) -> {
				int qx = cx - x, qy = cy - y, qz = cz - z;
				return qx == cell[0] && qy == cell[1] && qz == cell[2] ? replacement : original.get(qx, qy, qz);
			}, x, y, z);
			require(baselineSections[index].getNoiseBiome(cell[0], cell[1], cell[2]) == replacement,
				"fixture did not change the marked native biome cell");
		}
		byte[] disturbed = ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities, run.partition);
		require(!Arrays.equals(disturbed, baseline), "fixture biome disturbance did not enter live capture");
		var malformed = root.copy();
		malformed.getCompound("extra").orElseThrow().getList("biomes").orElseThrow().getCompound(secondIndex).orElseThrow()
			.putIntArray("data", new int[63]);
		rejectResidentBiomeRestore(level, chunk, unit, tick - 1, root, "native chunk biome restore tick mismatch");
		rejectResidentBiomeRestore(level, chunk, unit, tick, malformed, "invalid snapshot biome section " + secondIndex);
		require(Arrays.equals(disturbed, ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities, run.partition)),
			"invalid resident biome batch changed the disturbed snapshot");
		var batch = SnapshotEnvelopeBatch.stage(unit, List.of(new SnapshotEnvelopeBatch.Envelope(pos, tick, 0, 0, root)));
		biomeFaultTarget = baselineSections[secondIndex];
		checkBiomesBeforeFault = () -> {
			for (int i = 0; i < sectionIndices.length; i++) {
				var cell = quartCells[i];
				int index = sectionIndices[i];
				require(baselineSections[index].getNoiseBiome(cell[0], cell[1], cell[2])
					== originalBiomes.get(index).get(cell[0], cell[1], cell[2]), "fixture fault ran before both native palettes changed");
			}
		};
		try {
			ResidentChunkBiomeRestore.replaceAtPausedTickTail(level, chunk, batch);
			throw new AssertionError("fixture did not exercise native biome rollback");
		} catch (IllegalStateException expected) {
			require("native biome replacement failed and was rolled back".equals(expected.getMessage())
				&& "fixture fault after filling the second native biome palette".equals(expected.getCause().getMessage()),
				"unexpected native biome rollback result " + expected);
		} finally {
			biomeFaultTarget = null;
			checkBiomesBeforeFault = null;
		}
		require(Arrays.equals(disturbed, ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities, run.partition)),
			"native biome rollback did not restore the exact disturbed root");
		chunk.tryMarkSaved();
		ResidentChunkBiomeRestore.replaceAtPausedTickTail(level, chunk, batch);
		require(chunk.isUnsaved(), "native biome replacement did not mark the changed chunk unsaved");
		for (int i = 0; i < baselineSections.length; i++) {
			var section = chunk.getSection(i);
			require(section == baselineSections[i] && section.getStates() == blockPalettes.get(i), "native section or block palette identity changed");
			if (i != firstIndex && i != secondIndex) require(section.getBiomes() == originalBiomes.get(i), "unaffected biome palette identity changed");
			for (int cell = 0; cell < 64; cell++) {
				int qx = cell & 3, qy = cell >>> 4, qz = (cell >>> 2) & 3;
				require(section.getNoiseBiome(qx, qy, qz) == originalBiomes.get(i).get(qx, qy, qz), "restored native biome holder differs");
			}
		}
		require(Arrays.equals(baseline, ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities, run.partition)),
			"native biome retry did not reproduce the full snapshot bytes");
		System.out.println("COWORLD_NATIVE_RESIDENT_BIOMES fresh " + tick
			+ " two asymmetric quart cells in separate negative-Y sections; two mutation-free refusals; exact rollback and byte-exact retry");
	}

	private static void rejectResidentBiomeRestore(ServerLevel level, LevelChunk chunk, TransferUnit unit,
			long tick, CompoundTag root, String reason) {
		var batch = SnapshotEnvelopeBatch.stage(unit, List.of(new SnapshotEnvelopeBatch.Envelope(chunk.getPos(), tick, 0, 0, root)));
		try {
			ResidentChunkBiomeRestore.replaceAtPausedTickTail(level, chunk, batch);
			throw new AssertionError("invalid resident biome batch accepted: " + reason);
		} catch (IllegalArgumentException expected) {
			require(reason.equals(expected.getMessage()), "unexpected native biome refusal " + expected);
		}
	}

	private static void verifyResidentMetadata(byte[] baseline, ServerLevel level, LevelChunk chunk,
			Run run, List<Entity> entities, long tick) {
		var pos = chunk.getPos();
		var dimension = level.dimension().identifier();
		var unit = new TransferUnit(dimension, Set.of(pos));
		var root = SnapshotAdapter.decodeRoot(baseline, LIMITS, dimension, pos);
		var metadata = root.getCompound("extra").orElseThrow();
		var rows = metadata.getList("heightmaps").orElseThrow();
		var staged = ChunkHeightmapRestore.stage(rows, chunk);
		var objects = new EnumMap<Heightmap.Types, Heightmap>(Heightmap.Types.class);
		for (var entry : chunk.getHeightmaps()) objects.put(entry.getKey(), entry.getValue());
		require(objects.size() == 4 && staged.size() == 4, "fixture needs exactly four resident maps");
		int cell = 13 * 16 + 4;
		var disturbed = new EnumMap<Heightmap.Types, Integer>(Heightmap.Types.class);
		for (var layer : staged) {
			int value = layer.cells().get(cell);
			var changed = new SimpleBitStorage(layer.cells().getBits(), 256, layer.cells().getRaw().clone());
			int wrong = (value + 5) % (chunk.getHeight() + 1);
			changed.set(cell, wrong);
			chunk.setHeightmap(layer.type(), changed.getRaw());
			disturbed.put(layer.type(), objects.get(layer.type()).getFirstAvailable(4, 13));
			require(disturbed.get(layer.type()) == chunk.getMinY() + wrong && wrong != value,
				"fixture did not actually modify the asymmetrical native height column");
		}
		long originalTime = chunk.getInhabitedTime();
		long disturbedTime = Math.addExact(originalTime, 31);
		chunk.setInhabitedTime(disturbedTime);
		byte[] beforeBad = ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities, run.partition);
		require(!Arrays.equals(beforeBad, baseline), "fixture did not actually change native metadata");
		var badInventory = root.copy();
		var optional = new CompoundTag();
		optional.putString("type", Heightmap.Types.WORLD_SURFACE_WG.getSerializationKey());
		optional.putLongArray("data", staged.getFirst().cells().getRaw().clone());
		var inventory = new ArrayList<CompoundTag>();
		for (var row : rows) inventory.add(((CompoundTag) row).copy());
		inventory.add(optional);
		inventory.sort(Comparator.comparing(row -> row.getString("type").orElseThrow()));
		var wrongInventory = new ListTag();
		wrongInventory.addAll(inventory);
		badInventory.getCompound("extra").orElseThrow().put("heightmaps", wrongInventory);
		var badPacking = root.copy();
		badPacking.getCompound("extra").orElseThrow().getList("heightmaps").orElseThrow()
			.getCompound(0).orElseThrow().putLongArray("data", new long[1]);
		var negativeTime = root.copy();
		negativeTime.getCompound("extra").orElseThrow().putLong("inhabited_time", -1);
		rejectResidentMetadata(level, chunk, unit, tick - 1, root, "native chunk metadata restore tick mismatch");
		rejectResidentMetadata(level, chunk, unit, tick, badInventory, "native heightmap inventory differs from the resident chunk");
		rejectResidentMetadata(level, chunk, unit, tick, negativeTime, "negative inhabited time");
		rejectResidentMetadata(level, chunk, unit, tick, badPacking, "invalid snapshot heightmap row");
		require(Arrays.equals(beforeBad, ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities, run.partition)),
			"invalid native metadata changed the disturbed root");
		var batch = SnapshotEnvelopeBatch.stage(unit, List.of(new SnapshotEnvelopeBatch.Envelope(pos, tick, 0, 0, root)));
		metadataFaultTarget = chunk;
		checkAppliedBeforeFault = () -> {
			require(chunk.getInhabitedTime() == originalTime, "fault ran before the native time setter returned");
			for (var layer : staged) require(Arrays.equals(layer.cells().getRaw(), objects.get(layer.type()).getRawData()),
				"fault ran before the native heightmap copies completed");
		};
		try {
			ResidentChunkMetadataRestore.replaceAtPausedTickTail(level, chunk, batch);
			throw new AssertionError("fixture did not exercise rollback");
		} catch (IllegalStateException expected) {
			require("native chunk metadata replacement failed and was rolled back".equals(expected.getMessage())
				&& "fixture fault after writing native inhabited time".equals(expected.getCause().getMessage()),
				"unexpected rollback result " + expected);
		} finally {
			metadataFaultTarget = null;
			checkAppliedBeforeFault = null;
		}
		require(Arrays.equals(beforeBad, ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities, run.partition)),
			"rollback did not restore the exact disturbed root");
		chunk.tryMarkSaved(); // This GameTest controls the disposable chunk's dirty baseline.
		ResidentChunkMetadataRestore.replaceAtPausedTickTail(level, chunk, batch);
		require(chunk.getInhabitedTime() == originalTime && chunk.isUnsaved() && chunk.getHeightmaps().size() == objects.size(),
			"native metadata changed live map inventory, lost time, or did not mark the chunk unsaved");
		for (var entry : chunk.getHeightmaps()) require(objects.get(entry.getKey()) == entry.getValue(), "live map object was replaced");
		for (var layer : staged) {
			require(objects.get(layer.type()).getFirstAvailable(4, 13) != disturbed.get(layer.type())
				&& Arrays.equals(layer.cells().getRaw(), objects.get(layer.type()).getRawData()), "wrong native packed map or marker column");
		}
		require(Arrays.equals(baseline, ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities, run.partition)),
			"metadata replacement changed another native component or did not restore exact root");
		System.out.println("COWORLD_NATIVE_RESIDENT_METADATA fresh " + tick
			+ " restored four original map objects and inhabited time " + disturbedTime + " -> " + originalTime
			+ "; four mutation-free refusals, exact rollback after a native setter fault, and byte-exact full root on retry");
	}

	private static void rejectResidentMetadata(ServerLevel level, LevelChunk chunk, TransferUnit unit, long tick,
			CompoundTag root, String reason) {
		var batch = SnapshotEnvelopeBatch.stage(unit, List.of(new SnapshotEnvelopeBatch.Envelope(chunk.getPos(), tick, 0, 0, root)));
		try {
			ResidentChunkMetadataRestore.replaceAtPausedTickTail(level, chunk, batch);
			throw new AssertionError("invalid resident metadata was accepted: " + reason);
		} catch (IllegalArgumentException expected) {
			require(reason.equals(expected.getMessage()), "unexpected resident metadata refusal " + expected);
		}
	}

	public static void afterBlockEvent(ServerLevel level, BlockEventData event, boolean accepted) {
		Run run = active;
		if (run == null || run.test.getLevel() != level || !event.pos().equals(run.chest) || event.block() != Blocks.CHEST) return;
		require(level.isHandlingTick() && accepted && event.paramA() == 1, "native chest event was not accepted in a real level tick");
		run.nativeChestEventParams.add(event.paramB());
		run.nativeChestEventTick = level.getGameTime();
	}

	private static void verifyNativeBlockEvents(byte[] source, ServerLevel level, LevelChunk chunk, Run run, long tick) {
		var pos = chunk.getPos();
		var dimension = level.dimension().identifier();
		var unit = new TransferUnit(dimension, Set.of(pos));
		var root = SnapshotAdapter.decodeRoot(source, LIMITS, dimension, pos);
		var captured = root.getCompound("extra").orElseThrow().getList("block_events").orElseThrow();
		require(captured.size() == 2 && captured.getCompound(0).orElseThrow().getInt("param_b").orElseThrow() == 2
			&& captured.getCompound(1).orElseThrow().getInt("param_b").orElseThrow() == 0, "fixture did not capture ordered native chest events");
		var outsideA = new BlockPos(pos.getMaxBlockX() + 1, run.chest.getY(), run.chest.getZ());
		var outsideB = new BlockPos(pos.getMaxBlockX() + 2, run.chest.getY(), run.chest.getZ());
		var foreignA = new BlockEventData(outsideA, Blocks.CHEST, 1, 3);
		var foreignB = new BlockEventData(outsideB, Blocks.CHEST, 1, 4);
		var stale = new BlockEventData(run.chest, Blocks.CHEST, 1, 99);
		var live = ((BlockEventQueueAccess) (Object) level).coworldFixtureEvents();
		level.blockEvent(outsideA, Blocks.CHEST, 1, 3);
		live.removeIf(event -> event.pos().equals(run.chest));
		level.blockEvent(run.chest, Blocks.CHEST, 1, 99);
		level.blockEvent(outsideB, Blocks.CHEST, 1, 4);
		var disturbed = List.copyOf(live);
		require(disturbed.contains(foreignA) && disturbed.indexOf(foreignA) < disturbed.indexOf(stale)
			&& disturbed.indexOf(stale) < disturbed.indexOf(foreignB),
			"fixture did not create interleaved native event rows");
		try {
			rejectBlockEvents(level, chunk, unit, tick - 1, root, "native block event restore tick mismatch", disturbed);
			var duplicate = root.copy();
			duplicate.getCompound("extra").orElseThrow().getList("block_events").orElseThrow()
				.add(captured.getCompound(0).orElseThrow().copy());
			rejectBlockEvents(level, chunk, unit, tick, duplicate, "duplicate captured block event", disturbed);
			var outside = root.copy();
			outside.getCompound("extra").orElseThrow().getList("block_events").orElseThrow().getCompound(0).orElseThrow()
				.putInt("x", outsideA.getX());
			rejectBlockEvents(level, chunk, unit, tick, outside, "block event outside destination chunk", disturbed);
			var batch = SnapshotEnvelopeBatch.stage(unit, List.of(new SnapshotEnvelopeBatch.Envelope(pos, tick, 0, 0, root)));
			BlockEventCapture.replaceAtPausedTickTail(level, chunk, batch);
			var after = List.copyOf(live);
			var expected = new ArrayList<>(disturbed);
			expected.remove(stale);
			expected.add(new BlockEventData(run.chest, Blocks.CHEST, 1, 2));
			expected.add(new BlockEventData(run.chest, Blocks.CHEST, 1, 0));
			require(after.equals(expected) && eventRows(level, pos).equals(captured), "replacement changed foreign order or target native rows");
		} finally {
			// Keep these loaded-state-independent foreign sentinels out of the next native dispatch.
			require(live.remove(foreignA) && live.remove(foreignB), "foreign fixture sentinels disappeared");
		}
		System.out.println("COWORLD_NATIVE_BLOCK_EVENT_RESTORE exact [2, 0] rows at " + tick
			+ "; wrong tick, duplicate and outside refused; foreign order unchanged");
	}

	private static ListTag eventRows(ServerLevel level, ChunkPos pos) {
		var writer = new CanonicalWriter().rootCompound();
		BlockEventCapture.capture(level, pos, writer);
		return CanonicalReader.decodeRoot(writer.end().toByteArray(), LIMITS).getList("block_events").orElseThrow();
	}

	private static void rejectBlockEvents(ServerLevel level, LevelChunk chunk, TransferUnit unit, long tick, CompoundTag root,
			String reason, List<BlockEventData> untouched) {
		var batch = SnapshotEnvelopeBatch.stage(unit, List.of(new SnapshotEnvelopeBatch.Envelope(chunk.getPos(), tick, 0, 0, root)));
		try {
			BlockEventCapture.replaceAtPausedTickTail(level, chunk, batch);
			throw new AssertionError("invalid native block events were accepted: " + reason);
		} catch (IllegalArgumentException expected) {
			require(reason.equals(expected.getMessage()), "unexpected block event refusal " + expected);
		}
		require(List.copyOf(((BlockEventQueueAccess) (Object) level).coworldFixtureEvents()).equals(untouched),
			"block event refusal modified the native queue");
	}

	private static void verifyRegisteredRestore(byte[] source, ServerLevel level, LevelChunk chunk, Run run,
			List<Entity> entities, long tick) {
		var pos = chunk.getPos();
		var dimension = level.dimension().identifier();
		var root = SnapshotAdapter.decodeRoot(source, LIMITS, dimension, pos);
		var unit = new TransferUnit(dimension, Set.of(pos));
		long capturedOrder = root.getCompound("extra").orElseThrow().getLong("sub_tick_count").orElseThrow();
		var outside = new BlockPos(pos.getMaxBlockX() + 1, run.control.getY(), run.control.getZ());
		var neighbor = level.getChunkAt(outside);
		level.scheduleTick(outside, Blocks.REDSTONE_LAMP, 80);
		var beforeNeighbor = captureQueues(neighbor, tick);
		require(level.getBlockTicks().hasScheduledTick(outside, Blocks.REDSTONE_LAMP), "neighbor lacks its scheduled witness");
		level.getBlockTicks().clearArea(new BoundingBox(run.primary));
		level.getFluidTicks().clearArea(new BoundingBox(run.fluid));
		level.scheduleTick(run.fluid, Fluids.WATER, 88);
		var disturbed = captureQueues(chunk, tick);
		var orderWriter = new CanonicalWriter().rootCompound();
		ExtraCapture.capture(chunk, orderWriter);
		long disturbedOrder = CanonicalReader.decodeRoot(orderWriter.end().toByteArray(), LIMITS)
			.getCompound("extra").orElseThrow().getLong("sub_tick_count").orElseThrow();
		require(!disturbed.get("block_ticks").equals(root.get("block_ticks"))
			&& !disturbed.get("fluid_ticks").equals(root.get("fluid_ticks")), "fixture did not disturb both native queues");
		var wrongTick = SnapshotEnvelopeBatch.stage(unit, List.of(new SnapshotEnvelopeBatch.Envelope(pos, tick - 1, 0, 0, root)));
		try {
			NativeScheduledQueueRestore.replaceAtPausedTickTail(level, chunk, wrongTick);
			throw new AssertionError("native scheduled queue restore accepted a wrong tick");
		} catch (IllegalArgumentException expected) {
			require("native scheduled restore tick mismatch".equals(expected.getMessage()), "unexpected refusal " + expected);
		}
		require(captureQueues(chunk, tick).equals(disturbed), "wrong-tick refusal changed native queues");
		var batch = SnapshotEnvelopeBatch.stage(unit, List.of(new SnapshotEnvelopeBatch.Envelope(pos, tick, 0, 0, root)));
		NativeScheduledQueueRestore.replaceAtPausedTickTail(level, chunk, batch);
		var recaptured = SnapshotAdapter.decodeRoot(ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities,
			run.partition), LIMITS, dimension, pos);
		require(root.get("block_ticks").equals(recaptured.get("block_ticks")) && root.get("fluid_ticks").equals(recaptured.get("fluid_ticks")),
			"registered native queues differ from their captured rows");
		long keptOrder = recaptured.getCompound("extra").orElseThrow().getLong("sub_tick_count").orElseThrow();
		require(disturbedOrder > capturedOrder && keptOrder == disturbedOrder
			&& captureQueues(neighbor, tick).equals(beforeNeighbor), "replacement rewound the shared counter or changed neighbor");
		System.out.println("COWORLD_NATIVE_REGISTERED_QUEUE_RESTORE fresh " + tick
			+ " replaced both real registered queues exactly; wrong tick refused, counter kept, neighbor unchanged");
	}

	private static CompoundTag captureQueues(LevelChunk chunk, long tick) {
		var writer = new CanonicalWriter().rootCompound();
		ScheduledTickCapture.captureBlockTicks(chunk, tick, writer);
		ScheduledTickCapture.captureFluidTicks(chunk, tick, writer);
		return CanonicalReader.decodeRoot(writer.end().toByteArray(), LIMITS);
	}

	private static CompoundTag byteIdenticalRoot(byte[] input, Identifier dimension, ChunkPos position) {
		var root = SnapshotAdapter.decodeRoot(input, LIMITS, dimension, position);
		var reencoded = new CanonicalWriter().rootCompound();
		CanonicalNbt.putAll(root, reencoded);
		require(Arrays.equals(input, reencoded.end().toByteArray()), "native root bytes changed after decoding");
		return root;
	}

	private static <T> void compareRestoredTicks(ListTag expected, LevelChunkTicks<T> restored,
			Function<T, Identifier> registryKey) {
		require(restored.count() == expected.size(), "restored queue count mismatch");
		for (var node : expected) {
			var row = (CompoundTag) node;
			var actual = Objects.requireNonNull(restored.poll(), "restored tick missing");
			require(registryKey.apply(actual.type()).toString().equals(row.getString("target").orElseThrow())
				&& actual.pos().getX() == row.getInt("x").orElseThrow()
				&& actual.pos().getY() == row.getInt("y").orElseThrow()
				&& actual.pos().getZ() == row.getInt("z").orElseThrow()
				&& actual.triggerTick() == row.getLong("due_tick").orElseThrow()
				&& actual.priority().getValue() == row.getInt("priority").orElseThrow()
				&& actual.subTickOrder() == row.getLong("order").orElseThrow(), "restored queue state or order mismatch");
		}
		require(restored.poll() == null, "unexpected restored tick");
	}

	private static void writePos(CanonicalWriter writer, String key, BlockPos pos, long due) {
		writer.beginCompound(key).putInt("x", pos.getX()).putInt("y", pos.getY()).putInt("z", pos.getZ())
			.putLong("due_tick", due).end();
	}

	private static void require(boolean condition, String detail) {
		if (!condition) throw new AssertionError(detail);
	}

	@GameTest(maxTicks = 160, required = true)
	public void tracksOneNativeSourceSlot(GameTestHelper test) {
		require(sourceTrack == null, "source fixture already active");
		gladiatorsarius.coworld.common.log.CoWorldLog.configure("debug");
		require(SnapshotAdapter.load().isPresent(), "production snapshot adapter unavailable");
		BlockPos marker = test.absolutePos(new BlockPos(3, 2, 3));
		sourceTrack = new SourceTrack(test, marker);
		System.out.println("COWORLD_NATIVE_SOURCE_TRACK fixture started at " + marker
			+ " level " + test.getLevel().dimension().identifier() + " gameTime " + test.getLevel().getGameTime());
	}

	private static void sourceTrackStart(ServerLevel level, SourceTrack track) {
		require(level.getServer().isSameThread() && level.isHandlingTick(), "not inside the expected level tick");
		// The other fixture in this class runs in its own structure and owns the shared light worker while active.
		if (active != null) return;
		if (!track.forced) {
			track.forced = true;
			System.out.println("COWORLD_NATIVE_SOURCE_TRACK forcing chunk "
				+ level.setChunkForced(track.chunk(level).getPos().x(), track.chunk(level).getPos().z(), true));
		}
		if (track.slot == null) track.slot = residentBlockMarker(track.chunk(level).getPos());
		boolean ticking = ticking(level, track.slot);
		boolean loaded = level.getChunkSource().getChunkNow(track.chunk(level).getPos().x(),
			track.chunk(level).getPos().z()) != null;
		if (track.waited++ % 10 == 0) {
			System.out.println("COWORLD_NATIVE_SOURCE_TRACK waiting tick " + track.waited + " gameTime "
				+ level.getGameTime() + " ticking " + ticking + " loaded " + loaded);
		}
		if (!ticking && !loaded) return;
		if (!track.placed) {
			require(level.setBlock(track.slot, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS),
				"could not place the tracked source slot");
			track.placed = true;
		}
		if (track.partitions == null) {
			track.partitions = new RngCapture.Partitions();
			track.partitions.install(track.chunk(level).getPos(), new RngCapture.PartitionState(
				new RngCapture.State(RngCapture.State.LEGACY, 41, false, -0.0), -17));
		}
		if (track.armedAt < 0) return;
		// Fabric start still observes the previous completed tick; the resulting tail is one tick later.
		long phase = (level.getGameTime() + 1) - track.armedAt;
		LevelChunk chunk = level.getChunkAt(track.slot);
		if (phase == 5) {
			System.out.println("COWORLD_NATIVE_SOURCE_TRACK mutating at " + level.getGameTime() + " live before "
				+ chunk.getBlockState(track.slot) + " chunk instance " + System.identityHashCode(chunk));
			setSourceSlot(chunk, track.slot, Blocks.STONE.defaultBlockState(), Blocks.ANDESITE.defaultBlockState());
			System.out.println("COWORLD_NATIVE_SOURCE_TRACK mutated live after " + chunk.getBlockState(track.slot));
		} else if (phase == 6) {
			setSourceSlot(chunk, track.slot.offset(1, 0, 0), Blocks.AIR.defaultBlockState(), Blocks.STONE.defaultBlockState());
		} else if (phase == 9) {
			setSourceSlot(chunk, track.slot, Blocks.ANDESITE.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState());
		} else if (phase == 10) {
			setSourceSlot(chunk, track.slot, Blocks.COBBLESTONE.defaultBlockState(), Blocks.ANDESITE.defaultBlockState());
		}
	}

	private static void sourceTrackTail(ServerLevel level, SourceTrack track) {
		require(level.getServer().isSameThread() && !level.isHandlingTick(), "not at the expected level tick tail");
		if (active != null || track.partitions == null || track.slot == null) return;
		long now = level.getGameTime();
		LevelChunk chunk = level.getChunkAt(track.slot);
		List<Entity> entities = sourceEntities(level, chunk);
		ChunkCatchUp.Scope scope = track.scope(level, chunk);
		byte[] direct = ChunkSnapshotCapture.captureAtTickTail(level, chunk, now, entities, track.partitions);
		if (track.armedAt < 0) {
			// The other fixture in this class shares this chunk; its scheduled fluid work keeps flowing after it
			// finishes, so the tracked baseline starts only after the chunk has settled.
			track.stable = track.lastDirect != null && sameApartFromCounter(track.lastDirect, direct)
				? track.stable + 1 : 0;
			track.lastDirect = direct;
			System.out.println("COWORLD_NATIVE_SOURCE_TRACK settling " + now + " stable " + track.stable + " digest "
				+ CanonicalChunkHasher.hex(CanonicalChunkHasher.hash(direct)));
			if (track.stable < 3) return;
			track.armedAt = now;
			track.lastDirect = null;
			System.out.println("COWORLD_NATIVE_SOURCE_TRACK armed at gameTime " + now + " slot " + track.slot);
			return;
		}
		long phase = now - track.armedAt;
		System.out.println("COWORLD_NATIVE_SOURCE_TRACK tail " + now + " phase " + phase + " digest "
			+ CanonicalChunkHasher.hex(CanonicalChunkHasher.hash(direct)));
		System.out.println("COWORLD_NATIVE_SOURCE_TRACK slot live " + chunk.getBlockState(track.slot)
			+ " captured " + blockRow(CanonicalReader.decodeRoot(direct, LIMITS), chunk, track.slot)
				.getStringOr("state", "?")
			+ " chunk " + chunk.getPos() + " instance " + System.identityHashCode(chunk));
		if (track.lastDirect != null && !Arrays.equals(track.lastDirect, direct)) {
			reportSourceDifference(track.lastDirect, direct, track.slot);
		}
		track.lastDirect = direct;
		if (phase == 3) {
			ChunkCatchUp.Boundary boundary = new ChunkCatchUp.Boundary(now, 7);
			rejectSourceStart(level, chunk, scope, new BlockPos(chunk.getPos().getMinBlockX(), track.slot.getY(),
				chunk.getPos().getMinBlockZ()), boundary, entities, track.partitions, () -> true,
				"native source track requires the selected interior resident singleton");
			rejectSourceStart(level, chunk, new ChunkCatchUp.Scope(scope.baselineId(), scope.dimension(),
				new ChunkPos(chunk.getPos().x() + 1, chunk.getPos().z()), scope.generation()), track.slot, boundary,
				entities, track.partitions, () -> true,
				"native source track requires the selected interior resident singleton");
			rejectSourceStart(level, chunk, scope, track.slot.offset(1, 0, 0), boundary, entities, track.partitions,
				() -> true, "native source slot is not a supported plain block");
			rejectSourceStart(level, chunk, scope, track.slot, boundary, entities, track.partitions, () -> false,
				"native source authority or eligibility expired");
			var started = ResidentChunkSourceTrack.startAtTickTail(level, chunk, scope, track.slot, boundary, entities,
				track.partitions, LIMITS, () -> track.guard);
			require(started.boundary().equals(boundary), "source baseline boundary changed");
			require(Arrays.equals(started.canonicalBytes(), direct), "source baseline differs from the native capture");
			byte[] copy = started.canonicalBytes();
			copy[0] ^= 1;
			require(!Arrays.equals(copy, started.canonicalBytes()), "source baseline bytes are not detached");
			track.track = started.track();
			System.out.println("COWORLD_NATIVE_SOURCE_TRACK baseline at " + now + " version " + boundary.version()
				+ "; interior singleton, foreign scope, unsupported baseline slot and expired guard refused");
		} else if (phase == 4) {
			require(track.track.captureNextAtTickTail(now, entities).isEmpty(), "unchanged native tick emitted a change");
			require(track.track.boundary().equals(new ChunkCatchUp.Boundary(now, 7)),
				"unchanged tick did not keep the chunk version");
			System.out.println("COWORLD_NATIVE_SOURCE_TRACK checked unchanged at " + now);
		} else if (phase == 5) {
			require(chunk.getBlockState(track.slot) == Blocks.ANDESITE.defaultBlockState(),
				"fixture did not place andesite by the changed tick tail");
			var change = track.track.captureNextAtTickTail(now, entities)
				.orElseThrow(() -> new AssertionError("native slot change emitted no delta"));
			require(change.selected().equals(track.slot), "delta selected another slot");
			require(change.from() == ResidentChunkDeltaInstall.SlotState.STONE
				&& change.to() == ResidentChunkDeltaInstall.SlotState.ANDESITE, "delta states are not the native change");
			require(change.metadata().baseVersion() == 7 && change.metadata().scope().equals(scope)
				&& change.metadata().result().equals(new ChunkCatchUp.Boundary(now, 8)),
				"delta metadata is not the next version of this scope");
			require(change.fullResultSha256().equals(CanonicalChunkHasher.hex(CanonicalChunkHasher.hash(direct))),
				"delta digest is not the complete native result digest");
			require(track.track.boundary().equals(new ChunkCatchUp.Boundary(now, 8)),
				"changed tick did not advance exactly one version");
			System.out.println("COWORLD_NATIVE_SOURCE_TRACK one supported change at " + now + " version 7 -> 8");
		} else if (phase == 6) {
			rejectSourceCapture(track.track, now, entities, IllegalArgumentException.class,
				"native source changed outside the supported slot");
			rejectSourceCapture(track.track, now, entities, IllegalStateException.class,
				"native source track is retired");
			rejectSourceCapture(track.track, now + 1, entities, IllegalStateException.class,
				"native source track is retired");
			System.out.println("COWORLD_NATIVE_SOURCE_TRACK refused foreign change at " + now);
		} else if (phase == 7) {
			var missed = ResidentChunkSourceTrack.startAtTickTail(level, chunk, scope, track.slot,
				new ChunkCatchUp.Boundary(now, 9), entities, track.partitions, LIMITS, () -> true).track();
			rejectSourceCapture(missed, now + 2, entities, IllegalArgumentException.class,
				"native source missed the exact next completed tick");
			rejectSourceCapture(missed, now + 1, entities, IllegalStateException.class, "native source track is retired");
			var guard = new java.util.concurrent.atomic.AtomicBoolean(true);
			var expiring = ResidentChunkSourceTrack.startAtTickTail(level, chunk, scope, track.slot,
				new ChunkCatchUp.Boundary(now, 10), entities, track.partitions, LIMITS, guard::get).track();
			guard.set(false);
			rejectSourceCapture(expiring, now + 1, entities, IllegalStateException.class,
				"native source authority or eligibility expired");
			System.out.println("COWORLD_NATIVE_SOURCE_TRACK refused missed tick and expired guard at " + now);
		} else if (phase == 8) {
			track.track = ResidentChunkSourceTrack.startAtTickTail(level, chunk, scope, track.slot,
				new ChunkCatchUp.Boundary(now, 11), entities, track.partitions, LIMITS, () -> true).track();
			require(track.track.boundary().equals(new ChunkCatchUp.Boundary(now, 11)), "source baseline boundary changed");
		} else if (phase == 9) {
			rejectSourceCapture(track.track, now, entities, IllegalArgumentException.class,
				"native source slot is not a supported plain block");
			rejectSourceCapture(track.track, now, entities, IllegalStateException.class,
				"native source track is retired");
			rejectSourceCapture(track.track, now + 1, entities, IllegalStateException.class,
				"native source track is retired");
			System.out.println("COWORLD_NATIVE_SOURCE_TRACK refused unsupported slot at " + now);
		} else if (phase == 10) {
			track.track = ResidentChunkSourceTrack.startAtTickTail(level, chunk, scope, track.slot,
				new ChunkCatchUp.Boundary(now, 12), entities, track.partitions, LIMITS, () -> true).track();
			rejectSourceCapture(track.track, now + 1, null, NullPointerException.class, "entities");
			rejectSourceCapture(track.track, now + 1, entities, IllegalStateException.class,
				"native source track is retired");
			System.out.println("COWORLD_NATIVE_SOURCE_TRACK refused unusable argument and retired at " + now);
		} else if (phase == 11) {
			track.track = ResidentChunkSourceTrack.startAtTickTail(level, chunk, scope, track.slot,
				new ChunkCatchUp.Boundary(now, 13), entities, track.partitions, LIMITS, () -> true).track();
			track.counter = CanonicalReader.decodeRoot(direct, LIMITS).getCompound("extra").orElseThrow()
				.getLongOr("sub_tick_count", -1L);
			require(track.counter >= 0, "fixture baseline carried no sub-tick count");
		} else if (phase == 12) {
			// The held capture has to advance with the counter, so a later lower value is a regression.
			setFixtureCounter(level, track.counter + 2);
			require(track.track.captureNextAtTickTail(now, entities).isEmpty(),
				"counter-only native tick emitted a change");
			System.out.println("COWORLD_NATIVE_SOURCE_TRACK accepted a counter-only tick at " + now);
		} else if (phase == 13) {
			setFixtureCounter(level, track.counter + 1);
			rejectSourceCapture(track.track, now, entities, IllegalArgumentException.class,
				"native source sub-tick counter regressed");
			rejectSourceCapture(track.track, now + 1, entities, IllegalStateException.class,
				"native source track is retired");
			sourceTrack = null;
			System.out.println("COWORLD_NATIVE_SOURCE_TRACK refused counter regression at " + now);
			System.out.println("COWORLD_NATIVE_SOURCE_TRACK one source slot tracked across consecutive native tails");
			track.test.succeed();
		} else if (phase > 13) {
			throw new AssertionError("fixture missed the exact native source tail phase " + phase);
		}
	}

	private static boolean sameApartFromCounter(byte[] previous, byte[] next) {
		CompoundTag left = CanonicalReader.decodeRoot(previous, LIMITS);
		CompoundTag right = CanonicalReader.decodeRoot(next, LIMITS);
		left.getCompound("extra").orElseThrow().putLong("sub_tick_count",
			right.getCompound("extra").orElseThrow().getLongOr("sub_tick_count", -1L));
		var writer = new CanonicalWriter().rootCompound();
		CanonicalNbt.putAll(left, writer);
		return Arrays.equals(writer.end().toByteArray(), next);
	}

	private static void setFixtureCounter(ServerLevel level, long value) {
		try {
			AdapterAccessor.field(ExtraCapture.SITE, Level.class, "subTickCount", long.class).set(level, value);
		} catch (AdapterAccessor.Mismatch failure) {
			throw new AssertionError("fixture sub-tick counter accessor mismatch", failure);
		}
	}

	private static void reportSourceDifference(byte[] previous, byte[] next, BlockPos slot) {
		CompoundTag left = CanonicalReader.decodeRoot(previous, LIMITS);
		CompoundTag right = CanonicalReader.decodeRoot(next, LIMITS);
		for (String key : List.of("blocks", "block_entities", "entities", "block_ticks", "fluid_ticks",
				"scheduled_block_ticks", "scheduled_fluid_ticks", "extra", "random", "light", "heightmaps", "biomes")) {
			if (!Objects.equals(left.get(key), right.get(key))) {
				System.out.println("COWORLD_NATIVE_SOURCE_TRACK differs key " + key + " selected " + slot);
			}
		}
		CompoundTag oldExtra = left.getCompound("extra").orElseThrow();
		CompoundTag newExtra = right.getCompound("extra").orElseThrow();
		for (String key : List.of("chunk_status", "inhabited_time", "light_correct", "sub_tick_count",
				"block_events", "biomes", "light", "heightmaps")) {
			if (!Objects.equals(oldExtra.get(key), newExtra.get(key))) {
				System.out.println("COWORLD_NATIVE_SOURCE_TRACK differs extra " + key + " selected " + slot);
			}
		}
		if (left.getList("blocks").isPresent() && right.getList("blocks").isPresent()) {
			ListTag oldRows = left.getList("blocks").orElseThrow();
			ListTag newRows = right.getList("blocks").orElseThrow();
			int shown = 0;
			for (int index = 0; index < Math.min(oldRows.size(), newRows.size()) && shown < 6; index++) {
				CompoundTag oldRow = oldRows.getCompound(index).orElseThrow();
				CompoundTag newRow = newRows.getCompound(index).orElseThrow();
				if (!Objects.equals(oldRow, newRow)) {
					System.out.println("COWORLD_NATIVE_SOURCE_TRACK differs row " + index + " at "
						+ oldRow.getIntOr("x", -1) + "," + oldRow.getIntOr("y", Integer.MIN_VALUE) + ","
						+ oldRow.getIntOr("z", -1) + " " + oldRow.getStringOr("state", "?") + " -> "
						+ newRow.getStringOr("state", "?") + " selected " + slot);
					shown++;
				}
			}
		}
	}

	private static List<Entity> sourceEntities(ServerLevel level, LevelChunk chunk) {
		var entities = new ArrayList<Entity>();
		for (Entity entity : level.getAllEntities()) {
			if (entity.chunkPosition().equals(chunk.getPos())) entities.add(entity);
		}
		require(entities.isEmpty(), "unexpected fixture entity in the tracked source chunk");
		return List.copyOf(entities);
	}

	private static void setSourceSlot(LevelChunk chunk, BlockPos slot, BlockState from, BlockState to) {
		var section = chunk.getSection(chunk.getSectionIndex(slot.getY()));
		require(section.setBlockState(slot.getX() & 15, slot.getY() & 15, slot.getZ() & 15, to) == from,
			"fixture source slot did not hold the expected state");
	}

	private static void rejectSourceStart(ServerLevel level, LevelChunk chunk, ChunkCatchUp.Scope scope, BlockPos slot,
			ChunkCatchUp.Boundary boundary, List<Entity> entities, RngCapture.Partitions partitions,
			java.util.function.BooleanSupplier current, String reason) {
		try {
			ResidentChunkSourceTrack.startAtTickTail(level, chunk, scope, slot, boundary, entities, partitions, LIMITS, current);
			throw new AssertionError("invalid native source start accepted: " + reason);
		} catch (IllegalArgumentException | IllegalStateException expected) {
			require(reason.equals(expected.getMessage()), "unexpected native source start refusal " + expected);
		}
	}

	private static void rejectSourceCapture(ResidentChunkSourceTrack track, long completed, List<Entity> entities,
			Class<? extends RuntimeException> kind, String reason) {
		try {
			track.captureNextAtTickTail(completed, entities);
			throw new AssertionError("invalid native source capture accepted: " + reason);
		} catch (RuntimeException expected) {
			require(kind.isInstance(expected) && reason.equals(expected.getMessage()),
				"unexpected native source refusal " + expected);
		}
	}

	private static final class SourceTrack {
		final GameTestHelper test;
		final BlockPos marker;
		final UUID baselineId = UUID.randomUUID();
		RngCapture.Partitions partitions;
		ResidentChunkSourceTrack track;
		BlockPos slot;
		byte[] lastDirect;
		long counter = -1;
		boolean placed;
		int stable;
		boolean forced;
		boolean guard = true;
		int waited;
		long armedAt = -1;

		SourceTrack(GameTestHelper test, BlockPos marker) {
			this.test = test;
			this.marker = marker;
		}

		LevelChunk chunk(ServerLevel level) {
			return level.getChunkAt(marker);
		}

		ChunkCatchUp.Scope scope(ServerLevel level, LevelChunk chunk) {
			return new ChunkCatchUp.Scope(baselineId, level.dimension().identifier(), chunk.getPos(), 3);
		}
	}

	private static final class Run {
		final GameTestHelper test;
		final BlockPos primary;
		final BlockPos control;
		final BlockPos chest;
		final BlockPos axisMarker;
		final BlockPos fluid;
		BlockPos secondChest;
		Entity stand;
		RngCapture.Partitions partition;
		RngCapture.Partitions tailPartitions;
		NativeTailCapture.Captured tailResult;
		NativePass skyPass;
		NativeTailCapture.Cancellation tailWrongTime;
		boolean tailAttemptCurrent;
		CountDownLatch tailLightResume;
		java.util.concurrent.atomic.AtomicBoolean tailLightTimedOut;
		boolean forced;
		boolean armedTicking;
		int waited;
		long armedAt = -1;
		long beforeServerTick = -1;
		ReplayBaselines replayBaselines;
		long startLevelTick = -1;
		long startServerTick = -1;
		boolean startPending;
		final List<Integer> nativeChestEventParams = new ArrayList<>();
		long nativeChestEventTick = -1;

		Run(GameTestHelper test, BlockPos primary, BlockPos control) {
			this.test = test;
			this.primary = primary;
			this.control = control;
			this.chest = primary.above();
			this.axisMarker = new BlockPos(Math.floorDiv(primary.getX(), 16) * 16 + 5, 7,
				Math.floorDiv(primary.getZ(), 16) * 16 + 12);
			this.fluid = control.above(3);
		}
	}
}
