package com.molly.client.mixin;

import com.molly.client.module.MollyModule;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class Esp {
	@Inject(method = "bobView", at = @At("HEAD"), cancellable = true)
	private void molly$steadyPlayerTracers(
		final CameraRenderState cameraState,
		final PoseStack poseStack,
		final CallbackInfo ci
	) {
		if (MollyModule.ESP.isEnabled()) {
			ci.cancel();
		}
	}
}
