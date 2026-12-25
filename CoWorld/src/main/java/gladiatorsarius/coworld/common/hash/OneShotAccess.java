package gladiatorsarius.coworld.common.hash;

import it.unimi.dsi.fastutil.longs.Long2LongMap;
import net.minecraft.world.entity.ai.behavior.SetEntityLookTargetSometimes.Ticker;
import net.minecraft.world.level.pathfinder.Node;
import org.apache.commons.lang3.mutable.MutableInt;
import org.apache.commons.lang3.mutable.MutableLong;
import org.apache.commons.lang3.mutable.MutableObject;

import java.util.function.BooleanSupplier;

public interface OneShotAccess {
	MutableLong coworld$oneShotCooldown();
	String coworld$oneShotKind();
	void coworld$bindOneShot(String kind, MutableLong state);
	Long2LongMap coworld$homeCache();
	void coworld$bindHomeSearch(MutableLong lastUpdate, Long2LongMap cache);
	default boolean coworld$canSnapshotOneShot() { return true; }
	default void coworld$bindPoiAcquisition(String kind, MutableLong nextStart, BooleanSupplier retriesEmpty) {
		throw new UnsupportedOperationException();
	}
	record DoorInteraction(MutableObject<Node> lastNode, MutableInt cooldown) {}
	default DoorInteraction coworld$doorInteraction() { return null; }
	default void coworld$bindDoorInteraction(MutableObject<Node> lastNode, MutableInt cooldown) {
		throw new UnsupportedOperationException();
	}
	default MutableInt coworld$ticksHidden() { return null; }
	default void coworld$bindHiddenTicks(MutableInt ticksHidden) {
		throw new UnsupportedOperationException();
	}
	Ticker coworld$lookTicker();
	void coworld$bindLookTicker(Ticker ticker);
}
