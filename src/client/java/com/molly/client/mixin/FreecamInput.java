package com.molly.client.mixin;

import com.molly.client.feature.FreecamController;
import com.molly.client.feature.RemoteViewController;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public abstract class FreecamInput extends ClientInput {
	@Inject(method = "tick", at = @At("TAIL"))
	private void molly$keepInputOffThePlayer(final CallbackInfo ci) {
		if (FreecamController.isActive()
			|| RemoteViewController.locksPlayerControls()) {
			this.keyPresses = Input.EMPTY;
			this.moveVector = Vec2.ZERO;
		}
	}
}
