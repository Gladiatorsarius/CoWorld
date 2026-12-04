package gladiatorsarius.coworld.common.hash;

import net.minecraft.world.entity.ai.behavior.SetEntityLookTargetSometimes.Ticker;
import org.apache.commons.lang3.mutable.MutableLong;

public interface OneShotAccess {
	MutableLong coworld$oneShotCooldown();
	String coworld$oneShotKind();
	void coworld$bindOneShot(String kind, MutableLong state);
	Ticker coworld$lookTicker();
	void coworld$bindLookTicker(Ticker ticker);
}
