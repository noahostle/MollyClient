package com.molly.client.mixin;

import com.molly.client.feature.BlinkController;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class Blink {
	@Inject(method = "send", at = @At("HEAD"), cancellable = true)
	private void molly$holdMovementPacket(final Packet<?> packet, final CallbackInfo ci) {
		if (BlinkController.shouldCancel((ClientCommonPacketListenerImpl) (Object) this, packet)) {
			ci.cancel();
		}
	}
}
