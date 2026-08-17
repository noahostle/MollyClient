package com.molly.client.mixin;

import com.molly.client.module.MollyModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.AttackRange;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Removes the click-handler range checks that run after the extended raycast. */
@Mixin(Minecraft.class)
public abstract class ReachActions {
	@Redirect(
		method = "startAttack",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/item/component/AttackRange;isInRange(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;)Z"
		)
	)
	private boolean molly$allowExtendedWeaponAttack(
		final AttackRange range,
		final LivingEntity attacker,
		final Vec3 hitLocation
	) {
		boolean normallyInRange = range.isInRange(attacker, hitLocation);
		if (normallyInRange || !MollyModule.REACH.isEnabled()) {
			return normallyInRange;
		}

		// Preserve weapons with a minimum attack distance; Reach only removes
		// the maximum-distance side of this client check.
		double minimumRange = range.effectiveMinRange(attacker) - range.hitboxMargin();
		return hitLocation.distanceTo(attacker.getEyePosition()) >= minimumRange;
	}

	@Redirect(
		method = "startUseItem",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/player/LocalPlayer;isWithinEntityInteractionRange(Lnet/minecraft/world/entity/Entity;D)Z"
		)
	)
	private boolean molly$allowExtendedEntityInteraction(
		final LocalPlayer player,
		final Entity target,
		final double bonus
	) {
		return MollyModule.REACH.isEnabled() || player.isWithinEntityInteractionRange(target, bonus);
	}
}
