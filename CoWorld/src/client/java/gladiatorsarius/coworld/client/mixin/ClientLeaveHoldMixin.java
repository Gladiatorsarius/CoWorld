package gladiatorsarius.coworld.client.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import gladiatorsarius.coworld.client.subserver.CleanShutdownGate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Holds the connection close a voluntary leave ends in while the real server takes this session's chunks back
 * (docs/disconnect.md).
 *
 * <p>{@code ClientLevel.disconnect} is the one place the client closes the connection to leave a world by itself, and
 * the callers around it do the local teardown in the same breath: the menu disconnect and the quit both call it before
 * {@code Minecraft.disconnect}, which clears the level. Holding here leaves the world at once and keeps only the
 * connection up, and the game loop keeps running at the title screen, so the reply or the timeout resumes the close.
 *
 * <p>A quit is not held. {@code exitWorldAndClose} runs after the loop has ended, where no tick and no queued reply can
 * run, so the close goes straight through there and the server's own disconnect path takes that session back.
 */
@Mixin(ClientLevel.class)
abstract class ClientLeaveHoldMixin {
	@WrapMethod(method = "disconnect", require = 1)
	private void coworld$holdLeave(Component message, Operation<Void> original) {
		var client = Minecraft.getInstance();
		if (client == null || !client.isRunning()) {
			original.call(message);
			return;
		}
		if (CleanShutdownGate.hold(() -> original.call(message))) return;
		original.call(message);
	}
}
