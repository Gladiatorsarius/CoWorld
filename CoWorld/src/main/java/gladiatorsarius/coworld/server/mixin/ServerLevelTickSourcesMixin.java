package gladiatorsarius.coworld.server.mixin;

import gladiatorsarius.coworld.server.sync.ServerChunkMarks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.CustomSpawner;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.resources.ResourceKey;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.concurrent.Executor;

/**
 * Tells the change marks which dimension each level's scheduled-tick containers belong to.
 *
 * <p>Registered when the level exists rather than from a list of levels, because a dimension is created when it is
 * first needed, not at startup. The containers are the level's own, so the registration cannot miss one.
 */
@Mixin(ServerLevel.class)
public final class ServerLevelTickSourcesMixin {
	@Inject(method = "<init>", at = @At("RETURN"))
	private void coworld$registerTickSources(MinecraftServer server, Executor executor,
			LevelStorageSource.LevelStorageAccess storage, ServerLevelData data,
			ResourceKey<net.minecraft.world.level.Level> dimension, LevelStem stem, boolean debug,
			long seed, List<CustomSpawner> spawners, boolean tickTime, CallbackInfo ci) {
		ServerLevel self = (ServerLevel) (Object) this;
		ServerChunkMarks.registerTickSource(self.getBlockTicks(), self.dimension().identifier());
		ServerChunkMarks.registerTickSource(self.getFluidTicks(), self.dimension().identifier());
	}
}
