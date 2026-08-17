package com.molly.client.mixin;

import com.molly.client.feature.ScaffoldController;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class Scaffold {
	@Inject(method = "tick", at = @At("TAIL"))
	private void molly$tickScaffold(final CallbackInfo ci) {
		ScaffoldController.tick((Minecraft) (Object) this);
	}
}
