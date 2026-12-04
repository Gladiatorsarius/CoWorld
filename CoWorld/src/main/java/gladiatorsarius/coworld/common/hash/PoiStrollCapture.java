package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.hash.AdapterAccessor.FieldAccessor;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.OneShot;

final class PoiStrollCapture {
	private static FieldAccessor status;

	private PoiStrollCapture() {
	}

	static void verify() throws AdapterAccessor.Mismatch {
		status = AdapterAccessor.field(EntityCapture.NAVIGATION_SITE, OneShot.class, "status", Behavior.Status.class);
	}

	static boolean supports(BehaviorControl<?> behavior) {
		return behavior instanceof OneShot<?> && behavior instanceof PoiStrollAccess state
			&& state.coworld$poiStrollCooldown() != null && state.coworld$poiStrollKind() != null;
	}

	static CompoundTag capture(BehaviorControl<?> behavior) {
		PoiStrollAccess state = (PoiStrollAccess) behavior;
		CompoundTag snapshot = new CompoundTag();
		snapshot.putString("kind", state.coworld$poiStrollKind());
		snapshot.putBoolean("running", behavior.getStatus() == Behavior.Status.RUNNING);
		snapshot.putLong("cooldown", state.coworld$poiStrollCooldown().longValue());
		return snapshot;
	}

	static Runnable prepare(BehaviorControl<?> behavior, Tag tag) {
		PoiStrollAccess target = (PoiStrollAccess) behavior;
		if (!(tag instanceof CompoundTag state) || state.size() != 3
			|| !StringTag.valueOf(target.coworld$poiStrollKind()).equals(state.get("kind"))
			|| !(state.get("running") instanceof ByteTag running) || (running.value() != 0 && running.value() != 1)
			|| !(state.get("cooldown") instanceof LongTag cooldown)) {
			throw new IllegalStateException("invalid POI stroll state");
		}
		return () -> {
			target.coworld$poiStrollCooldown().setValue(cooldown.value());
			status.set(behavior, running.value() == 1 ? Behavior.Status.RUNNING : Behavior.Status.STOPPED);
		};
	}
}
