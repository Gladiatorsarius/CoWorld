package gladiatorsarius.coworld.server.sync;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SessionSnapshotsIdentitiesTest {
	private static final Identifier DIMENSION = Identifier.fromNamespaceAndPath("minecraft", "overworld");

	@Test
	void theReaderAsksThePlanForTheDimensionBeingSent() {
		var asked = new ArrayList<String>();
		var identity = new UUID(0L, 5L);
		var chunks = new SessionSnapshots.Chunks() {
			@Override
			public SessionChunkSets.Sets forSession(UUID session, Identifier dimension, ChunkPos center) {
				throw new UnsupportedOperationException("this case reads identities only");
			}

			@Override
			public List<UUID> identitiesOf(Identifier dimension, ChunkPos chunk) {
				asked.add(dimension + "@" + chunk);
				return List.of(identity);
			}
		};

		var identities = new SessionSnapshots.Identities(chunks, DIMENSION).apply(new ChunkPos(3, 4));

		assertEquals(List.of(identity), identities, "the reader answers what the plan answered");
		assertEquals(List.of(DIMENSION + "@" + new ChunkPos(3, 4)), asked,
			"and it asks for the dimension being sent, not another one");
	}
}
