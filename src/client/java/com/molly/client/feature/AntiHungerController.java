package com.molly.client.feature;

import com.molly.client.module.MollyModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;

public final class AntiHungerController {
	private static final float SAFE_FALL_DISTANCE = 0.5F;

	private AntiHungerController() {
	}

	public static Packet<?> rewrite(final Packet<?> packet) {
		if (!(packet instanceof ServerboundMovePlayerPacket movement) || !movement.isOnGround()) {
			return packet;
		}

		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;
		if (
			!MollyModule.ANTI_HUNGER.isEnabled()
				|| player == null
				|| client.gameMode == null
				|| !player.onGround()
				|| player.fallDistance > SAFE_FALL_DISTANCE
				|| client.gameMode.isDestroying()
				|| PacketTeleportController.isActive()
		) {
			return packet;
		}

		double x = movement.getX(player.getX());
		double y = movement.getY(player.getY());
		double z = movement.getZ(player.getZ());
		float yaw = movement.getYRot(player.getYRot());
		float pitch = movement.getXRot(player.getXRot());
		boolean horizontalCollision = movement.horizontalCollision();

		if (movement.hasPosition() && movement.hasRotation()) {
			return new ServerboundMovePlayerPacket.PosRot(
				x,
				y,
				z,
				yaw,
				pitch,
				false,
				horizontalCollision
			);
		}
		if (movement.hasPosition()) {
			return new ServerboundMovePlayerPacket.Pos(x, y, z, false, horizontalCollision);
		}
		if (movement.hasRotation()) {
			return new ServerboundMovePlayerPacket.Rot(yaw, pitch, false, horizontalCollision);
		}
		return new ServerboundMovePlayerPacket.StatusOnly(false, horizontalCollision);
	}
}
