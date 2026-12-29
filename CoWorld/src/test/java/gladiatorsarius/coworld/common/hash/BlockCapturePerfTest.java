package gladiatorsarius.coworld.common.hash;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.Strategy;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.util.Map;

/**
 * Before/after harness for the sectioned {@code blocks} format: the format-2 per-block row writer and row reader
 * against the format-3 section writer and section reader, on one pinned workload.
 *
 * <p>Not part of CI. Run it with {@code COWORLD_PERF=true ./gradlew test --tests '*BlockCapturePerfTest*'}.
 * It measures the blocks field only - encode to canonical bytes, and decode back to native palettes - on a synthetic
 * chunk whose sections are built once and never change. It says nothing about entity, block-entity or tick capture,
 * about hashing, or about the network; it is the blocks field's own before and after.
 */
@EnabledIfEnvironmentVariable(named = "COWORLD_PERF", matches = "true")
class BlockCapturePerfTest {
	private static final int SECTIONS = 24;
	private static final int WARMUP = 30;
	private static final int ROUNDS = 30;
	private static final LevelHeightAccessor HEIGHT = LevelHeightAccessor.create(-64, SECTIONS * 16);
	private static final Strategy<BlockState> BLOCKS = Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY);

	@BeforeAll
	static void bootstrapRegistries() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void theSectionWriterAndReaderAgainstThePerBlockOnes() {
		var sections = typicalChunk();
		for (int round = 0; round < WARMUP; round++) {
			perBlock(sections);
			sectioned(sections);
		}
		long perBlockNanos = 0;
		long sectionedNanos = 0;
		byte[] perBlockBytes = null;
		byte[] sectionedBytes = null;
		for (int round = 0; round < ROUNDS; round++) {
			long start = System.nanoTime();
			perBlockBytes = perBlock(sections);
			perBlockNanos += System.nanoTime() - start;
			start = System.nanoTime();
			sectionedBytes = sectioned(sections);
			sectionedNanos += System.nanoTime() - start;
		}
		long perBlockRead = 0;
		long sectionedRead = 0;
		for (int round = 0; round < ROUNDS; round++) {
			long start = System.nanoTime();
			readPerBlock(perBlockBytes);
			perBlockRead += System.nanoTime() - start;
			start = System.nanoTime();
			readSectioned(sectionedBytes);
			sectionedRead += System.nanoTime() - start;
		}
		System.out.printf("blocks write: per-block %.2f ms, sectioned %.2f ms, %.2fx%n",
			perBlockNanos / 1e6 / ROUNDS, sectionedNanos / 1e6 / ROUNDS,
			(double) perBlockNanos / sectionedNanos);
		System.out.printf("blocks read:  per-block %.2f ms, sectioned %.2f ms, %.2fx%n",
			perBlockRead / 1e6 / ROUNDS, sectionedRead / 1e6 / ROUNDS, (double) perBlockRead / sectionedRead);
		System.out.printf("blocks bytes: per-block %d, sectioned %d, %.1fx%n",
			perBlockBytes.length, sectionedBytes.length, (double) perBlockBytes.length / sectionedBytes.length);
	}

	/** A plains-shaped chunk: 12 terrain sections over 12 air sections, four states, 98,304 cells. */
	private static LevelChunkSection[] typicalChunk() {
		var sections = new LevelChunkSection[SECTIONS];
		for (int index = 0; index < SECTIONS; index++) {
			var blocks = new PalettedContainer<>(Blocks.AIR.defaultBlockState(), BLOCKS);
			if (index < 12) {
				for (int y = 0; y < 16; y++) {
					BlockState state = y < 6 ? Blocks.STONE.defaultBlockState()
						: y < 9 ? Blocks.DIRT.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState();
					for (int z = 0; z < 16; z++) {
						for (int x = 0; x < 16; x++) blocks.getAndSetUnchecked(x, y, z, state);
					}
				}
			}
			sections[index] = new LevelChunkSection(blocks, SectionFixture.of(Blocks.AIR.defaultBlockState(), Map.of())
				.getBiomes().recreate());
		}
		return sections;
	}

	private static byte[] perBlock(LevelChunkSection[] sections) {
		var writer = new CanonicalWriter().rootCompound();
		PerBlockCapture.capture(sections, HEIGHT.getMinY(), writer);
		return writer.end().toByteArray();
	}

	private static byte[] sectioned(LevelChunkSection[] sections) {
		var writer = new CanonicalWriter().rootCompound();
		BlockCapture.capture(sections, HEIGHT.getMinY(), writer);
		return writer.end().toByteArray();
	}

	private static void readPerBlock(byte[] bytes) {
		var blocks = CanonicalReader.decodeRoot(bytes, LIMITS).getList("blocks").orElseThrow();
		PerBlockRestore.stage(blocks, HEIGHT);
	}

	private static void readSectioned(byte[] bytes) {
		var blocks = CanonicalReader.decodeRoot(bytes, LIMITS).getList("blocks").orElseThrow();
		BlockSnapshotRestore.stage(blocks, HEIGHT);
	}

	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(1 << 26, 8, 1 << 26);

}
