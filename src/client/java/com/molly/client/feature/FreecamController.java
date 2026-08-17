package com.molly.client.feature;

import com.molly.client.module.MollyModule;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Holds a camera transform that is completely independent from the local player.
 * The real player remains Minecraft's camera entity so vanilla keeps all normal
 * player rendering and simulation state; the Camera mixin only replaces the
 * final render transform.
 */
public final class FreecamController {
	private static LocalPlayer subject;
	private static Vec3 previousPosition;
	private static Vec3 position;
	private static float yaw;
	private static float pitch;

	private FreecamController() {
	}

	public static void onToggle(final boolean enabled) {
		Minecraft client = Minecraft.getInstance();
		if (enabled && client.player != null && client.level != null) {
			capture(client.player);
		} else {
			clear();
		}
	}

	public static void tickCamera(final Minecraft client) {
		if (!MollyModule.FREECAM.isEnabled()) {
			clear();
			return;
		}
		if (client.player == null || client.level == null) {
			clear();
			return;
		}

		ensureCaptured(client.player);
		previousPosition = position;
		if (client.gui.screen() != null) {
			return;
		}

		double forwardAmount = down(client.options.keyUp) - down(client.options.keyDown);
		double strafeAmount = down(client.options.keyLeft) - down(client.options.keyRight);
		double verticalAmount = down(client.options.keyJump) - down(client.options.keyShift);
		if (forwardAmount == 0.0 && strafeAmount == 0.0 && verticalAmount == 0.0) {
			return;
		}

		double yawRadians = Math.toRadians(yaw);
		double pitchRadians = Math.toRadians(pitch);
		double cosPitch = Math.cos(pitchRadians);
		Vec3 forward = new Vec3(
			-Math.sin(yawRadians) * cosPitch,
			-Math.sin(pitchRadians),
			Math.cos(yawRadians) * cosPitch
		);
		Vec3 left = new Vec3(Math.cos(yawRadians), 0.0, Math.sin(yawRadians));
		Vec3 movement = forward.scale(forwardAmount)
			.add(left.scale(strafeAmount))
			.add(0.0, verticalAmount, 0.0);
		if (movement.lengthSqr() > 1.0) {
			movement = movement.normalize();
		}

		double sprintMultiplier = client.options.keySprint.isDown() ? 2.0 : 1.0;
		position = position.add(movement.scale(FlightController.movementSpeed() * sprintMultiplier));
	}

	public static boolean turnCamera(final double yawDelta, final double pitchDelta) {
		if (!isActive()) {
			return false;
		}

		yaw += (float) yawDelta * 0.15F;
		pitch = Mth.clamp(pitch + (float) pitchDelta * 0.15F, -90.0F, 90.0F);
		return true;
	}

	public static CameraTransform renderTransform(final float partialTick) {
		if (!isActive()) {
			return null;
		}
		float interpolation = Mth.clamp(partialTick, 0.0F, 1.0F);
		return new CameraTransform(previousPosition.lerp(position, interpolation), yaw, pitch);
	}

	public static boolean isActive() {
		return MollyModule.FREECAM.isEnabled()
			&& subject != null
			&& subject == Minecraft.getInstance().player
			&& position != null
			&& previousPosition != null;
	}

	private static void ensureCaptured(final LocalPlayer player) {
		if (subject != player || position == null || previousPosition == null) {
			capture(player);
		}
	}

	private static void capture(final LocalPlayer player) {
		subject = player;
		position = player.getEyePosition();
		previousPosition = position;
		yaw = player.getYRot();
		pitch = player.getXRot();
	}

	private static double down(final KeyMapping key) {
		return key.isDown() ? 1.0 : 0.0;
	}

	private static void clear() {
		subject = null;
		position = null;
		previousPosition = null;
	}

	public record CameraTransform(Vec3 position, float yaw, float pitch) {
	}
}
