package com.molly.client.mixin;

import com.molly.client.feature.FreecamController;
import com.molly.client.feature.RemoteViewController;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(MouseHandler.class)
public abstract class FreecamLook {
	@Redirect(
		method = "turnPlayer",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V")
	)
	private void molly$turnFreecamCamera(final LocalPlayer player, final double yawDelta, final double pitchDelta) {
		if (RemoteViewController.locksPlayerControls()) {
			return;
		}
		if (!FreecamController.turnCamera(yawDelta, pitchDelta)) {
			player.turn(yawDelta, pitchDelta);
		}
	}
}
