package com.molly.client.mixin;

import com.molly.client.module.MollyModule;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LocalPlayer.class)
public abstract class Reach {
	private static final double MOLLY_REACH = 14.0;

	@Redirect(
		method = "raycastHitResult",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;blockInteractionRange()D")
	)
	private double molly$blockReach(final LocalPlayer player) {
		return MollyModule.REACH.isEnabled()
			? MOLLY_REACH
			: player.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE);
	}

	@Redirect(
		method = "raycastHitResult",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;entityInteractionRange()D")
	)
	private double molly$entityReach(final LocalPlayer player) {
		return MollyModule.REACH.isEnabled()
			? MOLLY_REACH
			: player.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE);
	}
}
