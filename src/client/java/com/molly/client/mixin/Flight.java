package com.molly.client.mixin;

import com.molly.client.feature.FlightController;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
public abstract class Flight {
	@Inject(method = "aiStep", at = @At("TAIL"))
	private void molly$applyFlight(final CallbackInfo ci) {
		FlightController.tick((LocalPlayer) (Object) this);
	}
}
