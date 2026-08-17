package com.molly.client.mixin;

import com.molly.client.feature.RemoteViewController;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderDispatcher.class)
public abstract class RemoteViewRender {
	@Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
	private void molly$hideViewedEntity(
		final Entity entity,
		final Frustum frustum,
		final double cameraX,
		final double cameraY,
		final double cameraZ,
		final CallbackInfoReturnable<Boolean> cir
	) {
		if (RemoteViewController.isViewedEntity(entity)) {
			cir.setReturnValue(false);
		}
	}
}
