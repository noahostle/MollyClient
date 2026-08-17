package com.molly.client.feature;

import com.molly.client.module.MollyModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;

public final class AntiFallController {
	private static final float SPOOF_THRESHOLD = 0.5F;

	private AntiFallController() {
	}

	public static Packet<?> rewrite(final Packet<?> packet) {
		if (!(packet instanceof ServerboundMovePlayerPacket movement)) {
			return packet;
		}

		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;
		if (
			!MollyModule.ANTI_FALL.isEnabled()
				|| player == null
				|| !movement.hasPosition()
				|| movement.isOnGround()
				|| player.onGround()
				|| player.isPassenger()
				|| player.getAbilities().flying
				|| player.isFallFlying()
				|| player.fallDistance <= SPOOF_THRESHOLD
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
		player.resetFallDistance();

		if (movement.hasRotation()) {
			return new ServerboundMovePlayerPacket.PosRot(
				x,
				y,
				z,
				yaw,
				pitch,
				true,
				horizontalCollision
			);
		}
		return new ServerboundMovePlayerPacket.Pos(x, y, z, true, horizontalCollision);
	}
}
