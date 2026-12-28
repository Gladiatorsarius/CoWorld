package gladiatorsarius.coworld.server.mixin;

import gladiatorsarius.coworld.server.sync.ServerChunkMarks;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Reports a block entity's own change to the snapshot change marks.
 *
 * <p>An inventory, a sign's text or a comparator's output changes a chunk's canonical state without touching a block
 * state, so the block-state hook cannot see it. {@code setChanged} is the one call every such change goes through:
 * vanilla calls it whenever a block entity's data becomes dirty. A block entity that is not in a level, or is in a
 * client level, marks nothing.
 */
@Mixin(BlockEntity.class)
public final class BlockEntitySetChangedMixin {
	@Inject(method = "setChanged", at = @At("RETURN"))
	private void coworld$markBlockEntityChanged(CallbackInfo ci) {
		BlockEntity self = (BlockEntity) (Object) this;
		Level level = self.getLevel();
		gladiatorsarius.coworld.client.log.CoWorldLog.info("[marks] setChanged fired pos={} level={} clientSide={}",
			self.getBlockPos(), level, level != null && level.isClientSide());
		if (level == null || level.isClientSide()) return;
		ServerChunkMarks.onBlockEntityChanged(level, self.getBlockPos());
	}
}
