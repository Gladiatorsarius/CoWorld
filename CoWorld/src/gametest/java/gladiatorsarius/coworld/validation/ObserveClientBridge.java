package gladiatorsarius.coworld.validation;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "gladiatorsarius.coworld.client.sync.ClientSyncBridge")
abstract class ObserveClientBridge {
	@Inject(method = "register", at = @At("HEAD"))
	private void observeBridgeRegistration(CallbackInfo ignored) {
		ListenerLifecycleTest.bridge = this;
	}
}
