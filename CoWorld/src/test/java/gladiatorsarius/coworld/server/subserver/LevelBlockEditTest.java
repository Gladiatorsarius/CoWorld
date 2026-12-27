package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.protocol.InputPackets;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;

class LevelBlockEditTest {
	private static final Identifier DIMENSION = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final ChunkHashComparer.ChunkKey CHUNK =
		new ChunkHashComparer.ChunkKey(DIMENSION, new ChunkPos(0, -1));

	@Test
	void aPositionInTheChunkIsAccepted() {
		LevelBlockEdit.requireInside(CHUNK, new BlockPos(0, 64, -16));
		LevelBlockEdit.requireInside(CHUNK, new BlockPos(15, -64, -1));
	}

	@Test
	void aPositionInAnotherChunkIsRefused() {
		assertThrows(IllegalArgumentException.class,
			() -> LevelBlockEdit.requireInside(CHUNK, new BlockPos(16, 64, -16)));
		assertThrows(IllegalArgumentException.class,
			() -> LevelBlockEdit.requireInside(CHUNK, new BlockPos(0, 64, 0)));
		assertThrows(IllegalArgumentException.class,
			() -> LevelBlockEdit.requireInside(CHUNK, new BlockPos(-1, 64, -16)));
	}

	@Test
	void anEditWithNoLevelIsRefused() {
		var edit = new LevelBlockEdit(dimension -> null);

		assertThrows(IllegalArgumentException.class,
			() -> edit.setBlock(CHUNK, new InputPackets.BlockUpdate(1, 64, -16, "minecraft:stone")));
	}

	@Test
	void aPositionOutsideTheChunkIsRefusedBeforeTheLevelIsAsked() {
		var edit = new LevelBlockEdit(dimension -> {
			throw new AssertionError("the level must not be asked for an out-of-chunk position");
		});

		assertThrows(IllegalArgumentException.class,
			() -> edit.setBlock(CHUNK, new InputPackets.BlockUpdate(16, 64, -16, "minecraft:stone")));
	}

	@Test
	void refusesToWorkWithoutItsInputs() {
		assertThrows(NullPointerException.class, () -> new LevelBlockEdit(null));
		var edit = new LevelBlockEdit(dimension -> null);
		assertThrows(NullPointerException.class,
			() -> edit.setBlock(null, new InputPackets.BlockUpdate(1, 64, -16, "minecraft:stone")));
		assertThrows(NullPointerException.class, () -> edit.setBlock(CHUNK, null));
	}
}
