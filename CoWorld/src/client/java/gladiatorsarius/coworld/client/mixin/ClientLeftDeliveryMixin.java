package gladiatorsarius.coworld.client.mixin;

import gladiatorsarius.coworld.client.subserver.CleanShutdownGate;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets the one answer a held leave waits for through the listener that leave has already closed (docs/disconnect.md).
 *
 * <p>A leave holds the connection close, but the level teardown that follows it in the same breath still closes the
 * packet listener: {@code Minecraft.disconnect} calls {@code ClientPacketListener.close()}, which sets {@code closed},
 * and {@code PacketListener.shouldHandleMessage} then refuses every packet before it reaches its handler. The answer
 * {@code coworld:left} arrives after that, so without this it would be dropped and every leave would sit out the whole
 * bounded wait. Only that payload passes, and only while a close is held: the level is already gone, so nothing else
 * queued for this listener is safe to run, and the wait is the only thing that has a reason to want one.
 */
@Mixin(ClientCommonPacketListenerImpl.class)
abstract class ClientLeftDeliveryMixin {
	@Inject(method = "shouldHandleMessage", at = @At("RETURN"), cancellable = true)
	private void coworld$takeTheLeaveAnswer(Packet<?> packet, CallbackInfoReturnable<Boolean> result) {
		if (result.getReturnValueZ() || !CleanShutdownGate.holding()) return;
		if (packet instanceof ClientboundCustomPayloadPacket custom
			&& custom.payload() instanceof CoWorldPackets.Left) {
			result.setReturnValue(true);
		}
	}
}
