package com.molly.client.feature;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec3;

public final class MovementMath {
	private MovementMath() {
	}

	public static Vec3 horizontal(final LocalPlayer player, final double speed) {
		Input input = player.input.keyPresses;
		double forward = (input.forward() ? 1.0 : 0.0) - (input.backward() ? 1.0 : 0.0);
		double strafe = (input.left() ? 1.0 : 0.0) - (input.right() ? 1.0 : 0.0);
		double length = Math.hypot(forward, strafe);
		if (length < 1.0E-6) {
			return Vec3.ZERO;
		}

		forward /= length;
		strafe /= length;
		double yaw = Math.toRadians(player.getYRot());
		double sin = Math.sin(yaw);
		double cos = Math.cos(yaw);
		double x = (-sin * forward + cos * strafe) * speed;
		double z = (cos * forward + sin * strafe) * speed;
		return new Vec3(x, 0.0, z);
	}
}
