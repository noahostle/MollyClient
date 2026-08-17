package com.molly.client.feature;

import com.molly.client.module.MollyModule;
import com.molly.client.module.ModuleManager;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public final class RemoteViewController {
	private static Entity target;

	private RemoteViewController() {
	}

	public static boolean prepareEnable() {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || client.level == null) {
			ModuleManager.notify("Join a world before using Remote View.");
			return false;
		}
		if (!isValid(client, target)) {
			target = findNearest(client);
		}
		if (target == null) {
			ModuleManager.notify("Could not find a valid living entity to view.");
			return false;
		}
		return true;
	}

	public static void onToggle(final boolean enabled) {
		if (!enabled) {
			target = null;
			return;
		}
		if (target != null) {
			ModuleManager.notify("Now viewing " + target.getName().getString() + ".");
		}
	}

	public static void tick(final Minecraft client) {
		if (!MollyModule.REMOTE_VIEW.isEnabled()) {
			return;
		}
		if (isValid(client, target)) {
			return;
		}

		ModuleManager.notify("Remote View target is no longer available.");
		ModuleManager.setEnabled(MollyModule.REMOTE_VIEW, false);
	}

	public static boolean selectNamedTarget(final String requestedName) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || client.level == null) {
			return false;
		}

		String name = requestedName.trim().toLowerCase(Locale.ROOT);
		if (name.isEmpty()) {
			return false;
		}
		Entity nearest = null;
		double nearestDistance = Double.POSITIVE_INFINITY;
		for (Entity candidate : client.level.entitiesForRendering()) {
			if (!isValidCandidate(client, candidate)) {
				continue;
			}
			if (!candidate.getName().getString().toLowerCase(Locale.ROOT).equals(name)) {
				continue;
			}
			double distance = candidate.getBoundingBox().distanceToSqr(client.player.getEyePosition());
			if (distance < nearestDistance) {
				nearest = candidate;
				nearestDistance = distance;
			}
		}
		target = nearest;
		return target != null;
	}

	public static CameraTransform renderTransform(final float partialTick) {
		Minecraft client = Minecraft.getInstance();
		if (!MollyModule.REMOTE_VIEW.isEnabled() || !isValid(client, target)) {
			return null;
		}
		return new CameraTransform(
			target.getEyePosition(partialTick),
			target.getViewYRot(partialTick),
			target.getViewXRot(partialTick)
		);
	}

	public static boolean locksPlayerControls() {
		return MollyModule.REMOTE_VIEW.isEnabled();
	}

	public static boolean isViewedEntity(final Entity entity) {
		return MollyModule.REMOTE_VIEW.isEnabled() && entity == target;
	}

	private static Entity findNearest(final Minecraft client) {
		Entity nearest = null;
		double nearestDistance = Double.POSITIVE_INFINITY;
		Vec3 eye = client.player.getEyePosition();
		for (Entity candidate : client.level.entitiesForRendering()) {
			if (!isValidCandidate(client, candidate)) {
				continue;
			}
			double distance = candidate.getBoundingBox().distanceToSqr(eye);
			if (distance < nearestDistance) {
				nearest = candidate;
				nearestDistance = distance;
			}
		}
		return nearest;
	}

	private static boolean isValid(final Minecraft client, final Entity candidate) {
		return client.level != null
			&& isValidCandidate(client, candidate)
			&& client.level.getEntity(candidate.getId()) == candidate;
	}

	private static boolean isValidCandidate(final Minecraft client, final Entity candidate) {
		return candidate instanceof LivingEntity living
			&& candidate != client.player
			&& !candidate.isRemoved()
			&& living.isAlive()
			&& living.getHealth() > 0.0F;
	}

	public record CameraTransform(Vec3 position, float yaw, float pitch) {
	}
}
