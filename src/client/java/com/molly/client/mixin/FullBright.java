package com.molly.client.mixin;

import com.molly.client.module.MollyModule;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LightmapRenderStateExtractor.class)
public abstract class FullBright {
	@Inject(method = "extract", at = @At("TAIL"))
	private void molly$forceFullBrightness(
		final LightmapRenderState renderState,
		final float partialTick,
		final CallbackInfo ci
	) {
		if (!MollyModule.FULL_BRIGHT.isEnabled() || !renderState.needsUpdate) {
			return;
		}

		renderState.blockFactor = 1.4F;
		renderState.skyFactor = 1.0F;
		renderState.brightness = 1.0F;
		renderState.darknessEffectScale = 0.0F;
		renderState.nightVisionEffectIntensity = 1.0F;
		renderState.bossOverlayWorldDarkening = 0.0F;
		renderState.blockLightTint = LightmapRenderStateExtractor.WHITE;
		renderState.skyLightColor = LightmapRenderStateExtractor.WHITE;
		renderState.ambientColor = LightmapRenderStateExtractor.WHITE;
		renderState.nightVisionColor = LightmapRenderStateExtractor.WHITE;
	}
}
