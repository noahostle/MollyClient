package com.molly.client.mixin;

import com.molly.client.feature.RemoteViewController;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class RemoteView {
	@Shadow
	private boolean detached;

	@Shadow
	protected abstract void setRotation(float yaw, float pitch);

	@Shadow
	protected abstract void setPosition(Vec3 position);

	@Inject(method = "alignWithEntity", at = @At("TAIL"))
	private void molly$followViewedEntity(final float partialTick, final CallbackInfo ci) {
		RemoteViewController.CameraTransform transform = RemoteViewController.renderTransform(partialTick);
		if (transform == null) {
			return;
		}

		this.setRotation(transform.yaw(), transform.pitch());
		this.setPosition(transform.position());
		this.detached = true;
	}
}
