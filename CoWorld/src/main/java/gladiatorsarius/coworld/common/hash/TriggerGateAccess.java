package gladiatorsarius.coworld.common.hash;

import net.minecraft.world.entity.ai.behavior.ShufflingList;

public interface TriggerGateAccess extends CompositeBehaviorAccess {
	void coworld$bindTriggerGate(ShufflingList<?> list);
	ShufflingList<?> coworld$triggerGate();
}
