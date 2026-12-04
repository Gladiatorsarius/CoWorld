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

final class OneShotCapture {
	private static FieldAccessor status;

	private OneShotCapture() {
	}

	static void verify() throws AdapterAccessor.Mismatch {
		status = AdapterAccessor.field(EntityCapture.NAVIGATION_SITE, OneShot.class, "status", Behavior.Status.class);
	}

	static boolean supports(BehaviorControl<?> behavior) {
		return behavior instanceof OneShot<?> && behavior instanceof OneShotAccess state
			&& state.coworld$oneShotKind() != null
			&& (state.coworld$oneShotCooldown() != null || state.coworld$oneShotKind().equals("interact_with"));
	}

	static String key(BehaviorControl<?> behavior) {
		return ((OneShotAccess) behavior).coworld$oneShotCooldown() == null ? "one_shot" : "poi_stroll";
	}

	static CompoundTag capture(BehaviorControl<?> behavior) {
		OneShotAccess state = (OneShotAccess) behavior;
		CompoundTag snapshot = new CompoundTag();
		snapshot.putString("kind", state.coworld$oneShotKind());
		snapshot.putBoolean("running", behavior.getStatus() == Behavior.Status.RUNNING);
		if (state.coworld$oneShotCooldown() != null) snapshot.putLong("cooldown", state.coworld$oneShotCooldown().longValue());
		return snapshot;
	}

	static Runnable prepare(BehaviorControl<?> behavior, Tag tag) {
		OneShotAccess target = (OneShotAccess) behavior;
		boolean hasCooldown = target.coworld$oneShotCooldown() != null;
		if (!(tag instanceof CompoundTag state) || state.size() != (hasCooldown ? 3 : 2)
			|| !StringTag.valueOf(target.coworld$oneShotKind()).equals(state.get("kind"))
			|| !(state.get("running") instanceof ByteTag running) || (running.value() != 0 && running.value() != 1)
			|| (hasCooldown && !(state.get("cooldown") instanceof LongTag))) {
			throw new IllegalStateException("invalid one-shot behavior state");
		}
		long cooldown = hasCooldown ? ((LongTag) state.get("cooldown")).value() : 0L;
		return () -> {
			if (hasCooldown) target.coworld$oneShotCooldown().setValue(cooldown);
			status.set(behavior, running.value() == 1 ? Behavior.Status.RUNNING : Behavior.Status.STOPPED);
		};
	}
}
