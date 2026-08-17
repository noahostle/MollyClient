package com.molly.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.molly.client.module.MollyModule;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class Trajectories {
	@Inject(method = "bobView", at = @At("HEAD"), cancellable = true)
	private void molly$keepPredictionAlignedWithAim(
		final CameraRenderState cameraState,
		final PoseStack poseStack,
		final CallbackInfo ci
	) {
		if (MollyModule.TRAJECTORIES.isEnabled()) {
			ci.cancel();
		}
	}
}
