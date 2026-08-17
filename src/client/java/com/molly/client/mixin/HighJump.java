package com.molly.client.mixin;

import com.molly.client.feature.SpeedController;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class HighJump {
	@Inject(method = "jumpFromGround", at = @At("TAIL"))
	private void molly$amplifyLocalJump(final CallbackInfo ci) {
		if ((Object) this instanceof LocalPlayer player) {
			SpeedController.amplifyJump(player);
		}
	}
}
