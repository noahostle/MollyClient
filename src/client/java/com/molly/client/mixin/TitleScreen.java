package com.molly.client.mixin;

import net.minecraft.client.gui.components.SplashRenderer;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(net.minecraft.client.gui.screens.TitleScreen.class)
public class TitleScreen {

	@Shadow
	private @Nullable SplashRenderer splash;

	@Inject(method = "init", at = @At("HEAD"))
	private void molly$setCustomSplash(CallbackInfo ci) {
		this.splash = new SplashRenderer(Component.literal("NOAH PLS MAKE CUSTOM LAUNCHER PAGE!"));
	}
}
