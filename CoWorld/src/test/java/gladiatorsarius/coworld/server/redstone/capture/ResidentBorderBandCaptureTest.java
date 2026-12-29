package gladiatorsarius.coworld.server.redstone.capture;

import gladiatorsarius.coworld.server.redstone.BandFactSource;
import gladiatorsarius.coworld.server.redstone.BandFacts;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Revision;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Summary;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Identity;
import gladiatorsarius.coworld.server.redstone.VanillaPistonMoveFootprint;
import gladiatorsarius.coworld.server.redstone.capture.ResidentBorderBandCapture.Request;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.IdMapper;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSpecialEffects;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.Strategy;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResidentBorderBandCaptureTest {
	private static final Chunk CHUNK = new Chunk(-2, -3);
	private static final Boundary EAST = new Boundary(CHUNK, new Chunk(-1, -3));
	private static final Boundary WEST = new Boundary(CHUNK, new Chunk(-3, -3));
	private static final Boundary NORTH = new Boundary(CHUNK, new Chunk(-2, -4));
	private static final Boundary SOUTH = new Boundary(CHUNK, new Chunk(-2, -2));

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void rejectsNativeMismatchBeforeSeekingCallerProofOrReadingSections() {
		assertTrue(ResidentBorderBandCapture.captureVerified(() -> false,
			() -> { throw new AssertionError("caller proof was requested"); },
			() -> { throw new AssertionError("sections were read"); }).isEmpty());
	}

	@Test
	void rejectsMissingCallerTailProofBeforeReadingSections() {
		assertTrue(ResidentBorderBandCapture.captureVerified(() -> true, () -> false,
			() -> { throw new AssertionError("sections were read"); }).isEmpty());
	}

	@Test
	void discardsCompleteBandWhenNativeEvidenceChangesDuringCapture() {
		var nativeMatch = new AtomicBoolean(true);
		var band = ResidentBorderBandCapture.captureVerified(nativeMatch::get, () -> true,
			() -> captureThenInvalidate(nativeMatch));
		assertTrue(band.isEmpty());
	}

	@Test
	void discardsCompleteBandWhenCallerTailProofExpiresDuringCapture() {
		var verified = new AtomicBoolean(true);
		var band = ResidentBorderBandCapture.captureVerified(() -> true, verified::get,
			() -> captureThenInvalidate(verified));
		assertTrue(band.isEmpty());
	}

	@Test
	void returnsCompleteBandWhenBothProofsHoldThroughoutCapture() {
		var band = ResidentBorderBandCapture.captureVerified(() -> true, () -> true,
			ResidentBorderBandCaptureTest::emptyBand);
		assertEquals(request(EAST, CHUNK).revision(), band.orElseThrow().revision());
	}

	@Test
	void eastBandCapturesBothColumnsAtBothHeightExtremesWithoutReadingInterior() {
		var bottom = emptySection();
		var top = emptySection();
		bottom.setBlockState(14, 0, 0, Blocks.STONE.defaultBlockState());
		top.setBlockState(15, 15, 15, Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, true));
		bottom.setBlockState(13, 0, 0, Blocks.BEDROCK.defaultBlockState());
		var request = request(EAST, CHUNK);

		var band = ResidentBorderBandCapture.captureBand(request, -16, 32,
			new LevelChunkSection[]{bottom, top}, ResidentBorderBandCaptureTest::token).orElseThrow();

		assertEquals(Map.of(new Position(-18, -16, -48), "minecraft:stone",
			new Position(-17, 15, -33), "minecraft:redstone_lamp[lit=true]"), band.states());
		assertEquals(-16, band.minY());
		assertEquals(16, band.maxYExclusive());
		assertEquals(request.dimension(), band.dimension());
		assertEquals(request.chunk(), band.chunk());
		assertEquals(request.boundary(), band.boundary());
		assertEquals(request.revision(), band.revision());
		assertEquals(request.rules(), band.rules());
	}

	@Test
	void aCaptureCarriesTheProposalLayerThatNamesItsBoundary() {
		var section = emptySection();
		section.setBlockState(15, 0, 0, Blocks.STONE.defaultBlockState());
		var sections = new LevelChunkSection[]{section};
		var base = new Position(CHUNK.x() * 16 + 15, 0, CHUNK.z() * 16 + 8);
		var head = new Position(base.x() + 1, base.y(), base.z());
		var footprint = VanillaPistonMoveFootprint.restore(-16, 16, base, head,
			List.of(new VanillaPistonMoveFootprint.Move(head, new Position(head.x() + 1, head.y(), head.z()))),
			List.of());

		var carried = ResidentBorderBandCapture.captureBand(request(EAST, CHUNK), -16, 16, sections,
			ResidentBorderBandCaptureTest::token, null, footprint).orElseThrow();
		assertEquals(footprint, carried.proposal());

		// A proposal that names no boundary of this capture is not its layer: the layer is the move that touches the
		// boundary, and a move in the chunk's interior touches none.
		var interior = new Position(CHUNK.x() * 16 + 8, 0, CHUNK.z() * 16 + 8);
		var unrelated = VanillaPistonMoveFootprint.restore(-16, 16, interior, interior, List.of(), List.of());
		var withoutLayer = ResidentBorderBandCapture.captureBand(request(EAST, CHUNK), -16, 16, sections,
			ResidentBorderBandCaptureTest::token, null, unrelated).orElseThrow();
		assertNull(withoutLayer.proposal(), "a proposal that names no boundary of this capture is not its layer");
	}

	@Test
	void westAndNorthBandsIncludeTheirSharedCornerWithoutReadingEitherInterior() {
		var section = emptySection();
		section.setBlockState(0, 0, 0, Blocks.STONE.defaultBlockState());
		section.setBlockState(1, 1, 8, Blocks.STONE.defaultBlockState());
		section.setBlockState(8, 2, 1, Blocks.STONE.defaultBlockState());
		section.setBlockState(2, 0, 2, Blocks.BEDROCK.defaultBlockState());
		var sections = new LevelChunkSection[]{section};

		var west = ResidentBorderBandCapture.captureBand(request(WEST, CHUNK), -32, 16,
			sections, ResidentBorderBandCaptureTest::token).orElseThrow();
		var north = ResidentBorderBandCapture.captureBand(request(NORTH, CHUNK), -32, 16,
			sections, ResidentBorderBandCaptureTest::token).orElseThrow();

		var corner = new Position(-32, -32, -48);
		assertEquals(Map.of(corner, "minecraft:stone", new Position(-31, -31, -40), "minecraft:stone"), west.states());
		assertEquals(Map.of(corner, "minecraft:stone", new Position(-24, -30, -47), "minecraft:stone"), north.states());
	}

	@Test
	void southBandCapturesItsTwoHighZColumnsAcrossTheFullXRange() {
		var section = emptySection();
		section.setBlockState(15, 0, 14, Blocks.STONE.defaultBlockState());
		section.setBlockState(0, 15, 15, Blocks.STONE.defaultBlockState());
		section.setBlockState(0, 15, 13, Blocks.BEDROCK.defaultBlockState());

		var band = ResidentBorderBandCapture.captureBand(request(SOUTH, CHUNK), 16, 16,
			new LevelChunkSection[]{section}, ResidentBorderBandCaptureTest::token).orElseThrow();

		assertEquals(Map.of(new Position(-17, 16, -34), "minecraft:stone",
			new Position(-32, 31, -33), "minecraft:stone"), band.states());
	}

	@Test
	void allKnownAirStillRequiresAnAdapterResultForEveryCell() {
		var reads = new AtomicInteger();

		var band = ResidentBorderBandCapture.captureBand(request(EAST, CHUNK), -16, 16,
			new LevelChunkSection[]{emptySection()}, state -> countToken(reads, state)).orElseThrow();

		assertTrue(band.states().isEmpty());
		assertEquals(2 * 16 * 16, reads.get());
	}

	@Test
	void neverPublishesAPartialBandWhenOneCellIsUnsupported() {
		var section = emptySection();
		section.setBlockState(14, 0, 0, Blocks.STONE.defaultBlockState());
		section.setBlockState(15, 15, 15, Blocks.BEDROCK.defaultBlockState());

		assertTrue(ResidentBorderBandCapture.captureBand(request(EAST, CHUNK), 0, 16,
			new LevelChunkSection[]{section}, ResidentBorderBandCaptureTest::token).isEmpty());
	}

	@Test
	void refusesAnIncompleteDimensionPaletteInsteadOfTreatingItAsAir() {
		assertTrue(ResidentBorderBandCapture.captureBand(request(EAST, CHUNK), -16, 32,
			new LevelChunkSection[]{emptySection(), null}, ResidentBorderBandCaptureTest::token).isEmpty());
	}

	@Test
	void refusesAChunkOutsideTheRequestedBoundaryWithoutReadingAnyCells() {
		var section = emptySection();
		assertTrue(ResidentBorderBandCapture.captureBand(request(EAST, new Chunk(-2, -2)), -16, 16,
			new LevelChunkSection[]{section}, state -> { throw new AssertionError("unrelated chunk read"); }).isEmpty());
	}

	@Test
	void refusesAnAirTokenForANonAirState() {
		var section = emptySection();
		section.setBlockState(14, 0, 0, Blocks.STONE.defaultBlockState());
		assertTrue(ResidentBorderBandCapture.captureBand(request(EAST, CHUNK), 0, 16,
			new LevelChunkSection[]{section}, state -> "minecraft:air").isEmpty());
	}

	@Test
	void refusesBlankTokenRatherThanPublishingACompleteBand() {
		assertTrue(ResidentBorderBandCapture.captureBand(request(EAST, CHUNK), -16, 16,
			new LevelChunkSection[]{emptySection()}, state -> "  ").isEmpty());
	}

	@Test
	void refusesHeightAndSectionCountMismatchWithoutReadingAnyCells() {
		assertTrue(ResidentBorderBandCapture.captureBand(request(EAST, CHUNK), -16, 32,
			new LevelChunkSection[]{emptySection()}, state -> { throw new AssertionError("short palette read"); }).isEmpty());
	}

	@Test
	void capturesEveryPlannedFactIntoTheBand() {
		var section = emptySection();
		section.setBlockState(14, 0, 0, Blocks.STONE.defaultBlockState());
		var cell = new Position(-18, -16, -48);
		var fact = new BandFacts.Fact(BandFacts.Query.CONDUCTOR, cell, cell, null);

		var band = ResidentBorderBandCapture.captureBand(request(EAST, CHUNK), -16, 16,
			new LevelChunkSection[]{section}, ResidentBorderBandCaptureTest::token,
			source(List.of(BandFactSource.PlannedFact.of(fact)),
				Map.of(fact, BandFacts.Answer.flag(true)), Map.of())).orElseThrow();

		assertEquals(BandFacts.Answer.flag(true), band.facts().answers().get(fact));
	}

	@Test
	void keepsABandWithAnEmptyPlanCaptured() {
		var band = ResidentBorderBandCapture.captureBand(request(EAST, CHUNK), -16, 16,
			new LevelChunkSection[]{emptySection()}, ResidentBorderBandCaptureTest::token,
			source(List.of(), Map.of(), Map.of())).orElseThrow();

		assertTrue(band.facts().captured());
		assertTrue(band.facts().answers().isEmpty());
	}

	@Test
	void keepsTheCompletedStateOnlyBandFreeOfFacts() {
		var band = ResidentBorderBandCapture.captureBand(request(EAST, CHUNK), -16, 16,
			new LevelChunkSection[]{emptySection()}, ResidentBorderBandCaptureTest::token).orElseThrow();

		assertEquals(BandFacts.NONE, band.facts());
	}

	@Test
	void refusesTheWholeBandWhenAPlannedFactLeavesTheBand() {
		var inside = new Position(-18, -16, -48);
		var outside = new Position(-19, -16, -48);
		var fact = new BandFacts.Fact(BandFacts.Query.CONDUCTOR, outside, inside, null);

		assertTrue(ResidentBorderBandCapture.captureBand(request(EAST, CHUNK), -16, 16,
			new LevelChunkSection[]{emptySection()}, ResidentBorderBandCaptureTest::token,
			source(List.of(BandFactSource.PlannedFact.of(fact)), Map.of(), Map.of())).isEmpty());
	}

	@Test
	void refusesTheWholeBandWhenADeclaredReadLeavesTheBand() {
		var inside = new Position(-18, -16, -48);
		var fact = new BandFacts.Fact(BandFacts.Query.CONDUCTOR, inside, inside, null);
		var planned = new BandFactSource.PlannedFact(fact, List.of(new Position(-19, -16, -48)));

		assertTrue(ResidentBorderBandCapture.captureBand(request(EAST, CHUNK), -16, 16,
			new LevelChunkSection[]{emptySection()}, ResidentBorderBandCaptureTest::token,
			source(List.of(planned), Map.of(), Map.of())).isEmpty());
	}

	@Test
	void refusesTheWholeBandWhenTheSourceIsBoundToAnotherChunk() {
		var inside = new Position(-18, -16, -48);
		var fact = new BandFacts.Fact(BandFacts.Query.CONDUCTOR, inside, inside, null);
		var source = new BandFactSource() {
			@Override
			public Chunk chunk() {
				return new Chunk(-2, -2);
			}

			@Override
			public List<BandFactSource.PlannedFact> plan(Map<Position, String> states, int minY, int maxYExclusive) {
				return List.of(BandFactSource.PlannedFact.of(fact));
			}

			@Override
			public BandFacts.Answer read(BandFacts.Fact fact) {
				return BandFacts.Answer.flag(true);
			}

			@Override
			public BandFacts.BlockEntityShape blockEntity(Position position) {
				return null;
			}
		};

		assertTrue(ResidentBorderBandCapture.captureBand(request(EAST, CHUNK), -16, 16,
			new LevelChunkSection[]{emptySection()}, ResidentBorderBandCaptureTest::token, source).isEmpty());
	}

	@Test
	void refusesTheWholeBandWhenTheSourceCannotDescribeABlockEntity() {
		var source = new BandFactSource() {
			@Override
			public Chunk chunk() {
				return CHUNK;
			}

			@Override
			public List<BandFactSource.PlannedFact> plan(Map<Position, String> states, int minY, int maxYExclusive) {
				return List.of();
			}

			@Override
			public BandFacts.Answer read(BandFacts.Fact fact) {
				return BandFacts.Answer.unknown();
			}

			@Override
			public BandFacts.BlockEntityShape blockEntity(Position position) {
				throw new BandFactSource.UnreadableFacts("not materialised");
			}
		};
		var section = emptySection();
		section.setBlockState(14, 0, 0, Blocks.STONE.defaultBlockState());

		assertTrue(ResidentBorderBandCapture.captureBand(request(EAST, CHUNK), -16, 16,
			new LevelChunkSection[]{section}, ResidentBorderBandCaptureTest::token, source).isEmpty());
	}

	@Test
	void recordsTheBlockEntityShapeOfAnEntityCell() {
		var section = emptySection();
		section.setBlockState(14, 0, 0, Blocks.SHULKER_BOX.defaultBlockState());
		var cell = new Position(-18, -16, -48);
		var shape = new BandFacts.BlockEntityShape("test:shulker", "0,0,0,1,1,1");

		var band = ResidentBorderBandCapture.captureBand(request(EAST, CHUNK), -16, 16,
			new LevelChunkSection[]{section}, ResidentBorderBandCaptureTest::shulkerToken,
			source(List.of(), Map.of(), Map.of(cell, shape))).orElseThrow();

		assertTrue(band.facts().captured());
		assertEquals(shape, band.facts().blockEntities().get(cell));
	}

	private static String shulkerToken(BlockState state) {
		return state.is(Blocks.SHULKER_BOX) ? "minecraft:shulker_box" : token(state);
	}

	private static BandFactSource source(List<BandFactSource.PlannedFact> plan,
			Map<BandFacts.Fact, BandFacts.Answer> answers, Map<Position, BandFacts.BlockEntityShape> shapes) {
		return new BandFactSource() {
			@Override
			public Chunk chunk() {
				return CHUNK;
			}

			@Override
			public List<BandFactSource.PlannedFact> plan(Map<Position, String> states, int minY,
					int maxYExclusive) {
				return plan;
			}

			@Override
			public BandFacts.Answer read(BandFacts.Fact fact) {
				return answers.getOrDefault(fact, BandFacts.Answer.unknown());
			}

			@Override
			public BandFacts.BlockEntityShape blockEntity(Position position) {
				return shapes.get(position);
			}
		};
	}

	private static Optional<Summary> captureThenInvalidate(AtomicBoolean gate) {
		var band = emptyBand();
		gate.set(false);
		return band;
	}

	private static Optional<Summary> emptyBand() {
		return ResidentBorderBandCapture.captureBand(request(EAST, CHUNK), -16, 16,
			new LevelChunkSection[]{emptySection()}, ResidentBorderBandCaptureTest::token);
	}

	private static Request request(Boundary boundary, Chunk chunk) {
		return new Request("test:dimension", boundary, chunk, new Revision(8, 19), new Identity("26.3", "test", 1), 91);
	}

	private static String countToken(AtomicInteger reads, BlockState state) {
		reads.incrementAndGet();
		return token(state);
	}

	private static String token(BlockState state) {
		if (state.isAir()) return "minecraft:air";
		if (state.is(Blocks.STONE)) return "minecraft:stone";
		if (state.is(Blocks.REDSTONE_LAMP)) return "minecraft:redstone_lamp[lit=" + state.getValue(RedstoneLampBlock.LIT) + "]";
		return null;
	}

	private static LevelChunkSection emptySection() {
		var blocks = new PalettedContainer<>(Blocks.AIR.defaultBlockState(), Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY));
		var biome = new Biome.BiomeBuilder().temperature(0.5f).downfall(0.3f)
			.specialEffects(new BiomeSpecialEffects.Builder().waterColor(0x123456).build())
			.mobSpawnSettings(MobSpawnSettings.EMPTY).generationSettings(BiomeGenerationSettings.EMPTY).build();
		var holder = Holder.direct(biome);
		var holders = new IdMapper<Holder<Biome>>();
		holders.add(holder);
		return new LevelChunkSection(blocks, new PalettedContainer<>(holder, Strategy.createForBiomes(holders)));
	}
}
