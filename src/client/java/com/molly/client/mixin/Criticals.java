package com.molly.client.mixin;

import com.molly.client.feature.CombatDamageController;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiPlayerGameMode.class)
public abstract class Criticals {
	@Inject(method = "attack", at = @At("HEAD"))
	private void molly$prepareCritical(final Player player, final Entity target, final CallbackInfo ci) {
		if (player instanceof LocalPlayer localPlayer) {
			CombatDamageController.beforeCriticalAttack(localPlayer, target);
		}
	}
}
