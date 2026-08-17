package com.molly.client.feature;

import com.molly.client.module.MollyModule;
import com.molly.client.module.ModuleManager;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec3;

public final class FlightController {
	private static final double MIN_SPEED = 0.1;
	private static final double MAX_SPEED = 3.0;
	private static final double SPEED_STEP = 0.1;
	private static boolean previousNoGravity;
	private static boolean captured;
	private static double movementSpeed = 0.55;

	private FlightController() {
	}

	public static void onToggle(final boolean enabled) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null) {
			captured = false;
			return;
		}
		if (enabled) {
			previousNoGravity = player.isNoGravity();
			captured = true;
			player.setNoGravity(true);
		} else if (captured) {
			player.setNoGravity(previousNoGravity);
			player.setDeltaMovement(Vec3.ZERO);
			captured = false;
		}
	}

	public static void tick(final LocalPlayer player) {
		if (!MollyModule.FLIGHT.isEnabled() || MollyModule.FREECAM.isEnabled()) {
			return;
		}
		if (!captured) {
			previousNoGravity = player.isNoGravity();
			captured = true;
		}

		Input input = player.input.keyPresses;
		double speed = movementSpeed * (input.sprint() ? 1.65 : 1.0);
		Vec3 horizontal = MovementMath.horizontal(player, speed);
		double vertical = (input.jump() ? movementSpeed : 0.0) - (input.shift() ? movementSpeed : 0.0);
		player.setDeltaMovement(horizontal.x, vertical, horizontal.z);
		player.setNoGravity(true);
		player.resetFallDistance();
	}

	public static void adjustSpeed(final int direction) {
		double adjusted = movementSpeed + Math.signum(direction) * SPEED_STEP;
		movementSpeed = Math.round(Math.max(MIN_SPEED, Math.min(MAX_SPEED, adjusted)) * 10.0) / 10.0;
		ModuleManager.notify(String.format(Locale.ROOT, "Flight/freecam speed: %.1f", movementSpeed));
	}

	public static double movementSpeed() {
		return movementSpeed;
	}
}
