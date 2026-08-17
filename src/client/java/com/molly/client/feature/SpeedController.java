package com.molly.client.feature;

import com.mojang.blaze3d.platform.InputConstants;
import com.molly.client.mixin.InvWalkCreative;
import com.molly.client.mixin.InvWalkKeys;
import com.molly.client.module.MollyModule;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.lwjgl.glfw.GLFW;

public final class SpeedController {
	private static final double HIGH_JUMP_ADDITIONAL_MOTION = 0.6;
	private static final double MAX_STEP_HEIGHT = 1.0;
	private static boolean inventoryWalking;

	private SpeedController() {
	}

	public static void tick(final LocalPlayer player) {
		if (!MollyModule.SPEED.isEnabled() || MollyModule.FREECAM.isEnabled() || MollyModule.FLIGHT.isEnabled()) {
			return;
		}

		Input input = player.input.keyPresses;
		tryPacketStep(player, input);
		Vec3 horizontal = MovementMath.horizontal(player, input.sprint() ? 0.48 : 0.38);
		Vec3 current = player.getDeltaMovement();
		double vertical = current.y;
		if (horizontal.lengthSqr() > 0.0) {
			player.setSprinting(true);
		}
		if (player.isInWater() && !input.shift()) {
			vertical = Math.max(vertical, 0.12);
		}
		player.setDeltaMovement(horizontal.x, vertical, horizontal.z);
		player.resetFallDistance();
	}

	public static void amplifyJump(final LocalPlayer player) {
		if (!suiteCanMovePlayer()) {
			return;
		}
		Vec3 movement = player.getDeltaMovement();
		player.setDeltaMovement(movement.x, movement.y + HIGH_JUMP_ADDITIONAL_MOTION, movement.z);
	}

	public static void tickInventoryWalk(final Minecraft client) {
		Screen screen = client.gui.screen();
		boolean allowed = MollyModule.SPEED.isEnabled()
			&& client.player != null
			&& isAllowedInventoryScreen(screen);
		if (!allowed) {
			if (inventoryWalking) {
				setMovementKeys(client, false);
				inventoryWalking = false;
				if (screen == null) {
					KeyMapping.setAll();
				}
			}
			return;
		}

		inventoryWalking = true;
		updatePhysicalState(client, client.options.keyUp);
		updatePhysicalState(client, client.options.keyDown);
		updatePhysicalState(client, client.options.keyLeft);
		updatePhysicalState(client, client.options.keyRight);
		updatePhysicalState(client, client.options.keyJump);
		updatePhysicalState(client, client.options.keyShift);
		updatePhysicalState(client, client.options.keySprint);
	}

	private static void tryPacketStep(final LocalPlayer player, final Input input) {
		if (!player.horizontalCollision
			|| !player.onGround()
			|| player.onClimbable()
			|| player.isInWater()
			|| player.isInLava()
			|| input.jump()
			|| !hasHorizontalInput(input)) {
			return;
		}

		AABB scanBox = player.getBoundingBox().move(0.0, 0.05, 0.0).inflate(0.05);
		if (!player.level().noCollision(player, scanBox.move(0.0, MAX_STEP_HEIGHT, 0.0))) {
			return;
		}

		double collisionTop = Double.NEGATIVE_INFINITY;
		for (VoxelShape shape : player.level().getBlockCollisions(player, scanBox)) {
			for (AABB collision : shape.toAabbs()) {
				collisionTop = Math.max(collisionTop, collision.maxY);
			}
		}
		double stepHeight = collisionTop - player.getY();
		if (!Double.isFinite(stepHeight) || stepHeight <= 0.0 || stepHeight > MAX_STEP_HEIGHT) {
			return;
		}

		double x = player.getX();
		double y = player.getY();
		double z = player.getZ();
		SendPosition.sendPosition(
			new Vec3(x, y + 0.42 * stepHeight, z),
			player.onGround(),
			player.horizontalCollision
		);
		SendPosition.sendPosition(
			new Vec3(x, y + 0.753 * stepHeight, z),
			player.onGround(),
			player.horizontalCollision
		);
		player.setPos(x, y + stepHeight, z);
	}

	private static boolean suiteCanMovePlayer() {
		return MollyModule.SPEED.isEnabled()
			&& !MollyModule.FREECAM.isEnabled()
			&& !MollyModule.FLIGHT.isEnabled();
	}

	private static boolean hasHorizontalInput(final Input input) {
		return input.forward() || input.backward() || input.left() || input.right();
	}

	private static boolean isAllowedInventoryScreen(final Screen screen) {
		if (screen instanceof InventoryScreen) {
			return true;
		}
		if (screen instanceof CreativeModeInventoryScreen) {
			return InvWalkCreative.molly$getSelectedTab() != CreativeModeTabs.searchTab();
		}
		return screen instanceof AbstractContainerScreen<?>
			&& screen.children().stream().noneMatch(EditBox.class::isInstance);
	}

	private static void updatePhysicalState(final Minecraft client, final KeyMapping mapping) {
		InputConstants.Key key = ((InvWalkKeys) (Object) mapping).molly$getBoundKey();
		boolean down = !mapping.isUnbound() && switch (key.getType()) {
			case KEYSYM -> InputConstants.isKeyDown(client.getWindow(), key.getValue());
			case MOUSE -> GLFW.glfwGetMouseButton(client.getWindow().handle(), key.getValue()) == GLFW.GLFW_PRESS;
			case SCANCODE -> false;
		};
		mapping.setDown(down);
	}

	private static void setMovementKeys(final Minecraft client, final boolean down) {
		client.options.keyUp.setDown(down);
		client.options.keyDown.setDown(down);
		client.options.keyLeft.setDown(down);
		client.options.keyRight.setDown(down);
		client.options.keyJump.setDown(down);
		client.options.keyShift.setDown(down);
		client.options.keySprint.setDown(down);
	}
}
