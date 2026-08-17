package com.molly.client.feature;

import com.molly.client.mixin.ClientConnectionInvoker;
import net.minecraft.client.Minecraft;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.phys.Vec3;

/**
 * Sends packets directly through Minecraft's Connection, bypassing the normal
 * ClientPacketListener send hook and any local position interpolation.
 */
public final class SendPosition {
	private SendPosition() {
	}

	public static void sendPosition(final Vec3 position) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null) {
			return;
		}
		sendPosition(position, client.player.onGround(), client.player.horizontalCollision);
	}

	public static void sendPosition(
		final Vec3 position,
		final boolean onGround,
		final boolean horizontalCollision
	) {
		sendImmediately(new ServerboundMovePlayerPacket.Pos(position, onGround, horizontalCollision));
	}

	public static void sendImmediately(final Packet<?> packet) {
		Connection connection = connection();
		if (connection == null || !connection.isConnected()) {
			return;
		}
		((ClientConnectionInvoker) connection).molly$sendImmediately(packet, null, true);
	}

	public static boolean isReady() {
		Connection connection = connection();
		return connection != null && connection.isConnected();
	}

	private static Connection connection() {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || client.player.connection == null) {
			return null;
		}
		return client.player.connection.getConnection();
	}
}
