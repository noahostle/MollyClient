package com.molly.client.mixin;

import com.molly.client.feature.AntiHungerController;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = ClientCommonPacketListenerImpl.class, priority = 1100)
public abstract class AntiHunger {
	@ModifyVariable(method = "send", at = @At("HEAD"), argsOnly = true)
	private Packet<?> molly$spoofSafeGroundedMovement(final Packet<?> packet) {
		return AntiHungerController.rewrite(packet);
	}
}
