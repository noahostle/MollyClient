package com.molly.client.mixin;

import com.molly.client.module.MollyModule;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class AntiKnockback {
	@Inject(
		method = "handleSetEntityMotion",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getEntity(I)Lnet/minecraft/world/entity/Entity;"),
		cancellable = true
	)
	private void molly$cancelPlayerVelocity(final ClientboundSetEntityMotionPacket packet, final CallbackInfo ci) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (MollyModule.ANTI_KNOCKBACK.isEnabled() && player != null && packet.id() == player.getId()) {
			ci.cancel();
		}
	}

	@Redirect(
		method = "handleExplosion",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/game/ClientboundExplodePacket;playerKnockback()Ljava/util/Optional;")
	)
	private Optional<Vec3> molly$removeExplosionVelocity(final ClientboundExplodePacket packet) {
		return MollyModule.ANTI_KNOCKBACK.isEnabled() ? Optional.empty() : packet.playerKnockback();
	}
}
