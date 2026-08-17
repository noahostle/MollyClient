package com.molly.client.mixin;

import com.molly.client.feature.ArrowDamageController;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiPlayerGameMode.class)
public abstract class ArrowDamage {
	@Inject(method = "releaseUsingItem", at = @At("HEAD"))
	private void molly$prepareArrowDamage(final Player player, final CallbackInfo ci) {
		if (player instanceof LocalPlayer localPlayer) {
			ArrowDamageController.beforeRelease(localPlayer);
		}
	}
}
