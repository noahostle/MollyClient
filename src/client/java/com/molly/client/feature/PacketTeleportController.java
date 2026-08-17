package com.molly.client.feature;

import com.molly.client.module.MollyModule;
import com.molly.client.module.ModuleManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

public final class PacketTeleportController {
	private static final double MAX_SEGMENT_DISTANCE = 8.0;
	private static final int PACKETS_PER_TICK = 4;
	private static boolean active;
	private static Vec3 origin;
	private static Vec3 destination;
	private static Vec3 lastQueuedPosition;
	private static boolean previousNoPhysics;
	private static boolean previousNoGravity;
	private static int totalPackets;
	private static int queuedPackets;

	private PacketTeleportController() {
	}

	public static void begin(final LocalPlayer player, final Vec3 destination) {
		origin = player.position();
		PacketTeleportController.destination = destination;
		lastQueuedPosition = origin;
		previousNoPhysics = player.noPhysics;
		previousNoGravity = player.isNoGravity();
		totalPackets = requiredPackets(origin, destination);
		queuedPackets = 0;
		active = true;
		freezePlayer(player);
		showProgress(Minecraft.getInstance(), 0);
	}

	public static void tick(final Minecraft client) {
		if (!active) {
			return;
		}
		LocalPlayer player = client.player;
		if (player == null || !MollyModule.BLINK.isEnabled()) {
			cancelWithoutMoving(player);
			return;
		}

		freezePlayer(player);
		Vec3 path = destination.subtract(origin);
		int targetCount = Math.min(totalPackets, queuedPackets + PACKETS_PER_TICK);
		while (queuedPackets < targetCount) {
			queuedPackets++;
			double progress = (double) queuedPackets / totalPackets;
			lastQueuedPosition = origin.add(path.scale(progress));
			BlinkController.queueTeleportPosition(
				lastQueuedPosition,
				player.getYRot(),
				player.getXRot(),
				player.onGround(),
				player.horizontalCollision
			);
		}

		showProgress(client, queuedPackets * 100 / totalPackets);
		if (queuedPackets >= totalPackets) {
			client.gui.hud.setOverlayMessage(Component.literal("[Molly TP] Sending queued movement…"), false);
			ModuleManager.setEnabled(MollyModule.BLINK, false);
		}
	}

	public static int requiredPackets(final Vec3 from, final Vec3 to) {
		return Math.max(1, (int) Math.ceil(from.distanceTo(to) / MAX_SEGMENT_DISTANCE));
	}

	public static boolean isActive() {
		return active;
	}

	public static void finishRelease() {
		if (!active) {
			return;
		}
		LocalPlayer player = Minecraft.getInstance().player;
		if (player != null && lastQueuedPosition != null) {
			player.setPos(lastQueuedPosition);
			player.setOldPosAndRot();
			player.setDeltaMovement(Vec3.ZERO);
			player.noPhysics = previousNoPhysics;
			player.setNoGravity(previousNoGravity);
		}
		Minecraft.getInstance().gui.hud.setOverlayMessage(Component.literal("[Molly TP] Released"), false);
		clearState();
	}

	private static void freezePlayer(final LocalPlayer player) {
		if (origin == null) {
			return;
		}
		player.setPos(origin);
		player.setOldPosAndRot(origin, player.getYRot(), player.getXRot());
		player.setDeltaMovement(Vec3.ZERO);
		player.noPhysics = true;
		player.setNoGravity(true);
		player.resetFallDistance();
	}

	private static void cancelWithoutMoving(final LocalPlayer player) {
		if (player != null) {
			if (origin != null) {
				player.setPos(origin);
				player.setOldPosAndRot();
			}
			player.noPhysics = previousNoPhysics;
			player.setNoGravity(previousNoGravity);
		}
		clearState();
	}

	private static void clearState() {
		active = false;
		origin = null;
		destination = null;
		lastQueuedPosition = null;
		totalPackets = 0;
		queuedPackets = 0;
	}

	private static void showProgress(final Minecraft client, final int percent) {
		int filled = Math.min(10, Math.max(0, percent / 10));
		String bar = "#".repeat(filled) + "-".repeat(10 - filled);
		client.gui.hud.setOverlayMessage(Component.literal("[Molly TP] [" + bar + "] " + percent + "%"), false);
	}
}
