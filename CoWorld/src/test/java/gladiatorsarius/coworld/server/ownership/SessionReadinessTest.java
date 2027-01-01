package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;

class SessionReadinessTest {
	private static final UUID SESSION = new UUID(0L, 0xAA);
	private static final TransferUnit UNIT = new TransferUnit(Identifier.parse("minecraft:overworld"),
		java.util.Set.of(new ChunkPos(0, 0)));

	@Test
	void aReadinessThatOnlyAnswersCatchUpAdmitsNoSession() {
		SessionReadiness readiness = (sessionId, unit) -> true;

		assertFalse(readiness.admitted(SESSION),
			"a readiness that does not answer admission offered a session a unit before its catch-up");
	}

	@Test
	void theNeverReadinessAttestsNothingAndAdmitsNothing() {
		assertFalse(SessionReadiness.NONE.caughtUp(SESSION, UNIT), "the never readiness attested a unit");
		assertFalse(SessionReadiness.NONE.admitted(SESSION), "the never readiness admitted a session");
	}
}
