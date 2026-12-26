package gladiatorsarius.coworld.common.hash;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ResidentChunkTerrainInstallTest {
	@Test
	void verifiesOnlyAfterAllWrites() {
		var trace = new ArrayList<String>();
		ResidentChunkTerrainInstall.applyVerified(List.of(change(trace, "blocks"), change(trace, "biomes")),
			() -> trace.add("readback"), () -> trace.add("rollback readback"));
		assertEquals(List.of("blocks", "biomes", "readback"), trace);
	}

	@Test
	void unwindsTheSetterThatThrewAfterMutating() {
		var trace = new ArrayList<String>();
		var fault = new IllegalStateException("injected native setter failure");
		var second = new ResidentChunkTerrainInstall.Mutation(() -> {
			trace.add("biomes");
			throw fault;
		}, () -> trace.add("undo biomes"));
		var result = assertThrows(ResidentChunkTerrainInstall.RolledBack.class, () ->
			ResidentChunkTerrainInstall.applyVerified(List.of(change(trace, "blocks"), second, change(trace, "maps")),
				() -> trace.add("readback"), () -> trace.add("rollback readback")));
		assertSame(fault, result.getCause());
		assertEquals(List.of("blocks", "biomes", "undo biomes", "undo blocks", "rollback readback"), trace);
	}

	@Test
	void failedReadbackRestoresEveryDomainInReverseOrder() {
		var trace = new ArrayList<String>();
		assertThrows(ResidentChunkTerrainInstall.RolledBack.class, () ->
			ResidentChunkTerrainInstall.applyVerified(List.of(change(trace, "blocks"), change(trace, "biomes"),
				change(trace, "maps")), () -> { throw new IllegalStateException("readback mismatch"); },
				() -> trace.add("rollback readback")));
		assertEquals(List.of("blocks", "biomes", "maps", "undo maps", "undo biomes", "undo blocks", "rollback readback"), trace);
	}

	@Test
	void failedUndoStillAttemptsEarlierUndoAndReportsUnverifiedRestoration() {
		var trace = new ArrayList<String>();
		var broken = new ResidentChunkTerrainInstall.Mutation(() -> trace.add("biomes"),
			() -> { throw new IllegalStateException("undo fault"); });
		var result = assertThrows(ResidentChunkTerrainInstall.RecoveryRequired.class, () ->
			ResidentChunkTerrainInstall.applyVerified(List.of(change(trace, "blocks"), broken),
				() -> { throw new IllegalStateException("readback mismatch"); },
				() -> trace.add("rollback readback")));
		assertEquals(List.of("blocks", "biomes", "undo blocks", "rollback readback"), trace);
		assertInstanceOf(IllegalStateException.class, result.getCause().getSuppressed()[0]);
	}

	private static ResidentChunkTerrainInstall.Mutation change(ArrayList<String> trace, String name) {
		return new ResidentChunkTerrainInstall.Mutation(() -> trace.add(name), () -> trace.add("undo " + name));
	}
}
