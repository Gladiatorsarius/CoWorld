package gladiatorsarius.coworld.validation.mixin;

import gladiatorsarius.coworld.validation.ListenerLifecycleTest;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "gladiatorsarius.coworld.client.sync.ClientSyncBridge", remap = false)
abstract class ObserveClientBridge {
	@Inject(method = "register", at = @At("HEAD"), remap = false)
	private void observeBridgeRegistration(CallbackInfo ignored) {
		ListenerLifecycleTest.captureBridge(this);
	}
}
