package gladiatorsarius.coworld.common.mixin;

import gladiatorsarius.coworld.common.hash.OneShotAccess;
import gladiatorsarius.coworld.common.hash.TriggerGateAccess;
import it.unimi.dsi.fastutil.longs.Long2LongMap;
import net.minecraft.world.entity.ai.behavior.ShufflingList;

import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.world.entity.ai.behavior.OneShot;
import net.minecraft.world.entity.ai.behavior.SetEntityLookTargetSometimes.Ticker;
import net.minecraft.world.level.pathfinder.Node;
import org.apache.commons.lang3.mutable.MutableInt;
import org.apache.commons.lang3.mutable.MutableLong;
import org.apache.commons.lang3.mutable.MutableObject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(OneShot.class)
abstract class OneShotStateMixin implements OneShotAccess, TriggerGateAccess {
	// Site 10. Holds the running state, cooldown, ticker and cache a factory-returned one-shot keeps only in its own
	// instance, which is what the one_shot, trigger_gate and look_target_ticker envelopes carry across a handover.
	@Unique private MutableLong coworld$oneShotCooldown;
	@Unique private Ticker coworld$lookTicker;
	@Unique private Long2LongMap coworld$recentHomes;
	@Unique private String coworld$oneShotKind;
	@Unique private BooleanSupplier coworld$retriesEmpty;
	@Unique private DoorInteraction coworld$doorInteraction;
	@Unique private MutableInt coworld$ticksHidden;

	@Unique private ShufflingList<?> coworld$triggerGate;
	@Unique private List<?> coworld$initialBehaviorOrder;

	@Override
	public boolean coworld$canSnapshotOneShot() {
		return coworld$retriesEmpty == null || coworld$retriesEmpty.getAsBoolean();
	}

	@Override
	public void coworld$bindPoiAcquisition(String kind, MutableLong nextStart, BooleanSupplier retriesEmpty) {
		coworld$bindOneShot(kind, nextStart);
		coworld$retriesEmpty = retriesEmpty;
	}

	@Override
	public Long2LongMap coworld$homeCache() {
		return coworld$recentHomes;
	}

	@Override
	public void coworld$bindHomeSearch(MutableLong lastUpdate, Long2LongMap cache) {
		coworld$bindOneShot("home_search", lastUpdate);
		coworld$recentHomes = cache;
	}

	@Override
	public DoorInteraction coworld$doorInteraction() {
		return coworld$doorInteraction;
	}

	@Override
	public void coworld$bindDoorInteraction(MutableObject<Node> lastNode, MutableInt cooldown) {
		coworld$oneShotKind = "interact_with_door";
		coworld$doorInteraction = new DoorInteraction(lastNode, cooldown);
	}

	@Override
	public MutableInt coworld$ticksHidden() {
		return coworld$ticksHidden;
	}

	@Override
	public void coworld$bindHiddenTicks(MutableInt ticksHidden) {
		coworld$oneShotKind = "set_hidden_state";
		coworld$ticksHidden = ticksHidden;
	}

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
