package com.molly.client.feature;

import com.molly.client.module.MollyModule;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public final class ArrowDamageController {
	private static final double MOVEMENT_LIMIT = Math.sqrt(500.0);

	private ArrowDamageController() {
	}

	public static void beforeRelease(final LocalPlayer player) {
		if (!MollyModule.ARROW_DAMAGE.isEnabled() || !player.getMainHandItem().is(Items.BOW)) {
			return;
		}

		SendPosition.sendImmediately(new ServerboundPlayerCommandPacket(
			player,
			ServerboundPlayerCommandPacket.Action.START_SPRINTING
		));

		Vec3 origin = player.position();
		for (int packet = 0; packet < 4; packet++) {
			sendPosition(player, origin, true);
		}
		Vec3 look = player.getViewVector(1.0F).scale(MOVEMENT_LIMIT);
		sendPosition(player, new Vec3(origin.x - look.x, origin.y, origin.z - look.z), true);
		sendPosition(player, origin, false);
	}

	private static void sendPosition(final LocalPlayer player, final Vec3 position, final boolean onGround) {
		SendPosition.sendImmediately(new ServerboundMovePlayerPacket.Pos(
			position,
			onGround,
			player.horizontalCollision
		));
	}
}
