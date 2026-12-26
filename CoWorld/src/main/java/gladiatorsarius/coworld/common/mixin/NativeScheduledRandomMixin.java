package gladiatorsarius.coworld.common.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import gladiatorsarius.coworld.common.hash.NativeScheduledRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Pins only the RNG argument of the 26.3 scheduled block call, not any read of Level.random. */
@Mixin(ServerLevel.class)
abstract class NativeScheduledRandomMixin implements NativeScheduledRandom.Access {
	@Unique private NativeScheduledRandom.Claim coworld$scheduledRandom;

	@Shadow private void tickBlock(BlockPos pos, Block type) { throw new AssertionError(); }

	@Override
	public void coworld$runScheduledRandom(NativeScheduledRandom.Claim claim) {
		if (coworld$scheduledRandom != null) throw new IllegalStateException("nested scheduled random claim");
		coworld$scheduledRandom = claim;
		try {
			tickBlock(claim.pos(), Blocks.FROSTED_ICE);
			if (!claim.consumed()) throw new IllegalStateException("native scheduled random call not reached");
		} finally {
			coworld$scheduledRandom = null;
		}
	}

	@ModifyExpressionValue(method = "tickBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;)V",
		at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
			target = "Lnet/minecraft/server/level/ServerLevel;random:Lnet/minecraft/util/RandomSource;"),
		require = 1, allow = 1)
	private RandomSource coworld$useScheduledRandom(RandomSource vanilla, @Local BlockState state,
			@Local(argsOnly = true) BlockPos pos) {
		return NativeScheduledRandom.select(coworld$scheduledRandom, pos, vanilla, state);
	}
}
