package gladiatorsarius.coworld.common.mixin;

import gladiatorsarius.coworld.common.hash.OneShotAccess;
import gladiatorsarius.coworld.common.hash.TriggerGateAccess;
import net.minecraft.world.entity.ai.behavior.ShufflingList;

import java.util.List;
import net.minecraft.world.entity.ai.behavior.OneShot;
import net.minecraft.world.entity.ai.behavior.SetEntityLookTargetSometimes.Ticker;
import org.apache.commons.lang3.mutable.MutableLong;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(OneShot.class)
abstract class OneShotStateMixin implements OneShotAccess, TriggerGateAccess {
	@Unique private MutableLong coworld$oneShotCooldown;
	@Unique private Ticker coworld$lookTicker;
	@Unique private String coworld$oneShotKind;

	@Unique private ShufflingList<?> coworld$triggerGate;
	@Unique private List<?> coworld$initialBehaviorOrder;

	@Override
	public Ticker coworld$lookTicker() {
		return coworld$lookTicker;
	}

	@Override
	public void coworld$bindLookTicker(Ticker ticker) {
		coworld$oneShotKind = "look_target_ticker";
		coworld$lookTicker = ticker;
	}

	@Override
	public void coworld$bindTriggerGate(ShufflingList<?> list) {
		coworld$triggerGate = list;
		coworld$initialBehaviorOrder = list.stream().toList();
	}

	@Override
	public ShufflingList<?> coworld$triggerGate() {
		return coworld$triggerGate;
	}

	@Override
	public List<?> coworld$initialBehaviorOrder() {
		return coworld$initialBehaviorOrder;
	}

	@Override
	public MutableLong coworld$oneShotCooldown() {
		return coworld$oneShotCooldown;
	}

	@Override
	public String coworld$oneShotKind() {
		return coworld$oneShotKind;
	}

	@Override
	public void coworld$bindOneShot(String kind, MutableLong state) {
		coworld$oneShotKind = kind;
		coworld$oneShotCooldown = state;
	}
}
