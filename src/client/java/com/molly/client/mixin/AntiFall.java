package com.molly.client.mixin;

import com.molly.client.feature.AntiFallController;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = ClientCommonPacketListenerImpl.class, priority = 1200)
public abstract class AntiFall {
	@ModifyVariable(method = "send", at = @At("HEAD"), argsOnly = true)
	private Packet<?> molly$groundFallingPosition(final Packet<?> packet) {
		return AntiFallController.rewrite(packet);
	}
}
