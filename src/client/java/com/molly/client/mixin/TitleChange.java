package com.molly.client.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public class TitleChange {

	@Inject(method = "updateTitle", at = @At("HEAD"), cancellable = true)
	private void molly$onUpdateTitle(CallbackInfo ci) {
		Minecraft minecraft = (Minecraft) (Object) this;

		minecraft.getWindow().setTitle("Molly!");

		// Stop Minecraft from immediately replacing our title.
		ci.cancel();
	}
}
