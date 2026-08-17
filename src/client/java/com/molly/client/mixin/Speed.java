package com.molly.client.mixin;

import com.molly.client.feature.SpeedController;
import com.molly.client.module.MollyModule;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocalPlayer.class)
public abstract class Speed {
	@Inject(method = "aiStep", at = @At("TAIL"))
	private void molly$applySpeedSuite(final CallbackInfo ci) {
		SpeedController.tick((LocalPlayer) (Object) this);
	}

	@Inject(method = "isSlowDueToUsingItem", at = @At("HEAD"), cancellable = true)
	private void molly$removeUseSlowdown(final CallbackInfoReturnable<Boolean> cir) {
		if (MollyModule.SPEED.isEnabled()) {
			cir.setReturnValue(false);
		}
	}
}
