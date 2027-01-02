package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static gladiatorsarius.coworld.common.sync.CacheUseIndexTest.FIRST;
import static gladiatorsarius.coworld.common.sync.CacheUseIndexTest.SECOND;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CacheEvictionOrderTest {
	private static final SyncIdentity THIRD = new SyncIdentity(FIRST.serverId(),
		UUID.fromString("00000000-0000-4000-8000-000000000003"));
	private static final SyncIdentity HIGH_WORLD = new SyncIdentity(FIRST.serverId(),
		UUID.fromString("80000000-0000-4000-8000-000000000000"));
	private static final SyncIdentity HIGH_SERVER = new SyncIdentity(HIGH_WORLD.worldId(), FIRST.worldId());

	@TempDir Path root;
	private final SyncAllowance allowance = new SyncAllowance(512);

	@Test
	void choosesNeverUsedThenLeastRecentlyUsedFromSuppliedInventory() throws IOException, SyncFailure {
		var index = new CacheUseIndex(root);
		index.initialize(allowance);
		index.recordUse(FIRST, allowance);
		index.recordUse(SECOND, allowance);
		index.recordUse(HIGH_WORLD, allowance);
		index.recordUse(FIRST, allowance);

		var order = new CacheEvictionOrder(index, new CachePins());

		assertEquals(List.of(THIRD, SECOND, FIRST), order.candidates(List.of(FIRST, SECOND, THIRD, FIRST)));
	}

	@Test
	void breaksTiesByUnsignedServerThenUnsignedWorld() throws IOException, SyncFailure {
		var index = new CacheUseIndex(root);
		index.initialize(allowance);
		var order = new CacheEvictionOrder(index, new CachePins());

		assertEquals(List.of(FIRST, HIGH_WORLD, HIGH_SERVER),
			order.candidates(List.of(HIGH_SERVER, HIGH_WORLD, FIRST)));
	}

	@Test
	void excludesWholeWorldUntilItsLastPinIsReleased() throws IOException, SyncFailure {
		var index = new CacheUseIndex(root);
		index.initialize(allowance);
		var pins = new CachePins();
		var order = new CacheEvictionOrder(index, pins);

		try (var first = pins.acquire(index.directory(FIRST));
			 var second = pins.acquire(index.directory(FIRST))) {
			first.close();
			assertEquals(List.of(SECOND), order.candidates(List.of(FIRST, SECOND)));
		}
		assertEquals(List.of(FIRST, SECOND), order.candidates(List.of(FIRST, SECOND)));
	}

	@Test
	void corruptIndexCannotMakeCandidatesAppearNeverUsed() throws IOException, SyncFailure {
		var index = new CacheUseIndex(root);
		index.initialize(allowance);
		Files.writeString(root.resolve(CacheUseIndex.FILE), "invalid");
		var order = new CacheEvictionOrder(index, new CachePins());

		assertThrows(IOException.class, () -> order.candidates(List.of(FIRST)));
	}

	@Test
	void missingIndexCannotMakeCandidatesAppearNeverUsed() {
		var order = new CacheEvictionOrder(new CacheUseIndex(root), new CachePins());

		assertThrows(IOException.class, () -> order.candidates(List.of(FIRST)));
	}

	@Test
	void theSameOrderIsAnsweredFromAVerifiedRootHandle() throws Exception {
		var index = new CacheUseIndex(root);
		index.initialize(allowance);
		index.recordUse(FIRST, allowance);
		index.recordUse(SECOND, allowance);
		index.recordUse(FIRST, allowance);
		var order = new CacheEvictionOrder(index, new CachePins());
		var expected = order.candidates(List.of(FIRST, SECOND));

		try (var stream = Files.newDirectoryStream(root)) {
			@SuppressWarnings("unchecked")
			var secure = (java.nio.file.SecureDirectoryStream<Path>) stream;
			assertEquals(expected, order.candidates(List.of(FIRST, SECOND), secure),
				"the verified root handle answers the same order as the index path");
		}
	}

}
