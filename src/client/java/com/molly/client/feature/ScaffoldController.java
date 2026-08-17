package com.molly.client.feature;

import com.molly.client.module.MollyModule;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class ScaffoldController {
	private static int delay;

	private ScaffoldController() {
	}

	public static void tick(final Minecraft client) {
		if (!MollyModule.SCAFFOLD.isEnabled() || client.player == null || client.level == null || client.gameMode == null || client.gui.screen() != null) {
			return;
		}
		if (delay-- > 0 || !(client.player.getMainHandItem().getItem() instanceof BlockItem)) {
			return;
		}

		BlockPos target = BlockPos.containing(client.player.getX(), client.player.getY() - 0.5, client.player.getZ());
		if (!client.level.getBlockState(target).canBeReplaced()) {
			return;
		}

		for (Direction direction : Direction.values()) {
			BlockPos neighbor = target.relative(direction);
			if (client.level.getBlockState(neighbor).canBeReplaced()) {
				continue;
			}

			Direction face = direction.getOpposite();
			Vec3 hitLocation = Vec3.atCenterOf(neighbor).add(face.getUnitVec3().scale(0.5));
			BlockHitResult hit = new BlockHitResult(hitLocation, face, neighbor, false);
			client.gameMode.useItemOn(client.player, InteractionHand.MAIN_HAND, hit);
			client.player.swing(InteractionHand.MAIN_HAND);
			delay = 2;
			return;
		}
	}

	public static void reset() {
		delay = 0;
	}
}
