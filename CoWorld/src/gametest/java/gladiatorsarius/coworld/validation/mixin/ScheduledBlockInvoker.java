package gladiatorsarius.coworld.validation.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ServerLevel.class)
public interface ScheduledBlockInvoker {
	@Invoker("tickBlock")
	void coworld$invokeTickBlock(BlockPos pos, Block type);
}
