package com.molly.client.mixin;

import com.molly.client.feature.ReachInteractionController;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class ReachPackets {
	@Inject(method = "send", at = @At("HEAD"), cancellable = true)
	private void molly$replaceLongRangeAction(final Packet<?> packet, final CallbackInfo ci) {
		if (ReachInteractionController.trySendExtendedInteraction(packet)) {
			ci.cancel();
		}
	}
}
