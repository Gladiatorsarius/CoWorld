package gladiatorsarius.coworld.client.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import gladiatorsarius.coworld.client.subserver.CleanShutdownGate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Holds the close a player asked for while the real server takes this session's chunks back (docs/disconnect.md).
 *
 * <p>Both ways out of a world come through here: the menu disconnect and quitting the game. The call is deferred, not
 * cancelled, so the client keeps ticking and the reply or the timeout can resume it; a second request runs the held
 * closes at once.
 */
@Mixin(Minecraft.class)
abstract class ClientQuitHoldMixin {
	@WrapMethod(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;ZZ)V", require = 1)
	private void coworld$holdDisconnect(Screen screen, boolean saving, boolean progress, Operation<Void> original) {
		if (CleanShutdownGate.hold(() -> original.call(screen, saving, progress))) return;
		original.call(screen, saving, progress);
	}

	@WrapMethod(method = "close", require = 1)
	private void coworld$holdClose(Operation<Void> original) {
		if (CleanShutdownGate.hold(() -> original.call())) return;
		original.call();
	}
}
