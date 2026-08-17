package com.molly.client.feature;

import com.molly.client.module.MollyModule;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public final class CombatDamageController {
	private static final double MAX_ACCEPTED_VERTICAL_OFFSET = Math.sqrt(500.0);

	private CombatDamageController() {
	}

	public static void beforeCriticalAttack(final LocalPlayer player, final Entity target) {
		if (!MollyModule.CRITICALS.isEnabled()
			|| !(target instanceof LivingEntity)
			|| !player.onGround()
			|| player.isInWater()
			|| player.isInLava()
			|| MollyModule.MACE_DAMAGE.isEnabled() && player.getMainHandItem().is(Items.MACE)) {
			return;
		}

		sendFakeY(player, 0.0625, true);
		sendFakeY(player, 0.0, false);
		sendFakeY(player, 1.1E-5, false);
		sendFakeY(player, 0.0, false);
	}

	public static void beforeMaceAttack(final LocalPlayer player, final Entity target) {
		if (!MollyModule.MACE_DAMAGE.isEnabled() || !player.getMainHandItem().is(Items.MACE)) {
			return;
		}

		for (int packet = 0; packet < 4; packet++) {
			sendFakeY(player, 0.0, false);
		}
		sendFakeY(player, MAX_ACCEPTED_VERTICAL_OFFSET, false);
		sendFakeY(player, 0.0, false);
	}

	private static void sendFakeY(final LocalPlayer player, final double offset, final boolean onGround) {
		SendPosition.sendImmediately(new ServerboundMovePlayerPacket.Pos(
			new Vec3(player.getX(), player.getY() + offset, player.getZ()),
			onGround,
			player.horizontalCollision
		));
	}
}
