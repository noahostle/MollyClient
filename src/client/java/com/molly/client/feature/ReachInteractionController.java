package com.molly.client.feature;

import com.molly.client.module.MollyModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundAttackPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.component.AttackRange;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Performs an immediate position, interaction, position transaction adapted
 * from JorianWoltjer's MIT-licensed LiveOverflowMod Reach hack.
 *
 * <p>Minecraft 26.2 measures repeated movement packets from the server tick's
 * first accepted position rather than independently. A single bounded
 * approach is therefore more reliable than the source hack's old 9.9-block
 * multi-waypoint queue and does not require holding normal player movement.</p>
 */
public final class ReachInteractionController {
	private static final double BLOCK_RANGE_BONUS = 1.0;
	private static final double ENTITY_RANGE_BONUS = 3.0;
	private static final double RANGE_SAFETY_MARGIN = 0.5;
	private static final double MAX_APPROACH_DISTANCE = 9.25;
	private static final double DISTANCE_EPSILON = 1.0E-6;

	private ReachInteractionController() {
	}

	public static boolean trySendExtendedInteraction(final Packet<?> actionPacket) {
		Minecraft client = Minecraft.getInstance();
		if (!canUseReach(client) || !isSupportedAction(actionPacket)) {
			return false;
		}

		InteractionTarget target = resolveTarget(client, actionPacket);
		if (target == null) {
			return false;
		}

		LocalPlayer player = client.player;
		Vec3 origin = player.position();
		Vec3 eyeOffset = player.getEyePosition().subtract(origin);
		double serverRange = serverInteractionRange(player, target);
		if (!Double.isFinite(serverRange) || serverRange <= RANGE_SAFETY_MARGIN) {
			return false;
		}

		double desiredRange = serverRange - RANGE_SAFETY_MARGIN;
		double currentDistanceSquared = target.bounds().distanceToSqr(origin.add(eyeOffset));
		if (currentDistanceSquared < desiredRange * desiredRange) {
			return false;
		}

		Vec3 approach = calculateApproach(origin, eyeOffset, target.bounds(), desiredRange);
		double approachDistanceSquared = approach.distanceToSqr(origin);
		if (
			!isFinite(approach)
				|| approachDistanceSquared > MAX_APPROACH_DISTANCE * MAX_APPROACH_DISTANCE
		) {
			return true;
		}

		SendPosition.sendPosition(approach, player.onGround(), false);
		try {
			SendPosition.sendImmediately(actionPacket);
		} finally {
			SendPosition.sendPosition(origin, player.onGround(), player.horizontalCollision);
		}
		return true;
	}

	private static Vec3 calculateApproach(
		final Vec3 origin,
		final Vec3 eyeOffset,
		final AABB bounds,
		final double desiredRange
	) {
		Vec3 eye = origin.add(eyeOffset);
		Vec3 nearest = closestPoint(bounds, eye);
		Vec3 eyeToTarget = nearest.subtract(eye);
		double distance = eyeToTarget.length();
		if (distance <= desiredRange) {
			return origin;
		}

		// Keep the spoofed feet at the real feet height whenever the target's
		// hitbox can be reached horizontally. This avoids moving the server-side
		// player down into the floor when punching a same-level entity.
		double horizontalDistance = Math.hypot(eyeToTarget.x, eyeToTarget.z);
		if (horizontalDistance > DISTANCE_EPSILON && Math.abs(eyeToTarget.y) < desiredRange) {
			double allowedHorizontalDistance = Math.sqrt(
				Math.max(0.0, desiredRange * desiredRange - eyeToTarget.y * eyeToTarget.y)
			);
			double horizontalMovement = horizontalDistance - allowedHorizontalDistance;
			if (horizontalMovement > 0.0) {
				Vec3 candidate = origin.add(
					eyeToTarget.x / horizontalDistance * horizontalMovement,
					0.0,
					eyeToTarget.z / horizontalDistance * horizontalMovement
				);
				if (
					bounds.distanceToSqr(candidate.add(eyeOffset))
						<= desiredRange * desiredRange + DISTANCE_EPSILON
				) {
					return candidate;
				}
			}
		}

		// Targets substantially above or below the player require a vertical
		// component. This is the minimum-length fallback needed to enter range.
		return origin.add(eyeToTarget.scale((distance - desiredRange) / distance));
	}

	private static Vec3 closestPoint(final AABB bounds, final Vec3 point) {
		return new Vec3(
			Math.clamp(point.x, bounds.minX, bounds.maxX),
			Math.clamp(point.y, bounds.minY, bounds.maxY),
			Math.clamp(point.z, bounds.minZ, bounds.maxZ)
		);
	}

	private static double serverInteractionRange(final LocalPlayer player, final InteractionTarget target) {
		return switch (target.kind()) {
			case ATTACK -> {
				AttackRange attackRange = player.getAttackRangeWith(player.getMainHandItem());
				yield attackRange.effectiveMaxRange(target.entity())
					+ attackRange.hitboxMargin()
					+ ENTITY_RANGE_BONUS;
			}
			case ENTITY_INTERACT -> player.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE)
				+ ENTITY_RANGE_BONUS;
			case BLOCK -> player.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE)
				+ BLOCK_RANGE_BONUS;
		};
	}

	private static InteractionTarget resolveTarget(final Minecraft client, final Packet<?> packet) {
		if (client.level == null) {
			return null;
		}
		if (packet instanceof ServerboundAttackPacket attack) {
			return entityTarget(client, attack.entityId(), InteractionKind.ATTACK);
		}
		if (packet instanceof ServerboundInteractPacket interact) {
			return entityTarget(client, interact.entityId(), InteractionKind.ENTITY_INTERACT);
		}
		if (packet instanceof ServerboundUseItemOnPacket useItemOn) {
			BlockPos pos = useItemOn.getHitResult().getBlockPos();
			return new InteractionTarget(new AABB(pos), InteractionKind.BLOCK, null);
		}
		if (packet instanceof ServerboundPlayerActionPacket action && isBlockAction(action.getAction())) {
			return new InteractionTarget(new AABB(action.getPos()), InteractionKind.BLOCK, null);
		}
		return null;
	}

	private static InteractionTarget entityTarget(
		final Minecraft client,
		final int entityId,
		final InteractionKind kind
	) {
		Entity entity = client.level.getEntity(entityId);
		return entity == null ? null : new InteractionTarget(entity.getBoundingBox(), kind, entity);
	}

	private static boolean isSupportedAction(final Packet<?> packet) {
		return packet instanceof ServerboundAttackPacket
			|| packet instanceof ServerboundInteractPacket
			|| packet instanceof ServerboundUseItemOnPacket
			|| packet instanceof ServerboundPlayerActionPacket action && isBlockAction(action.getAction());
	}

	private static boolean isBlockAction(final ServerboundPlayerActionPacket.Action action) {
		return action == ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK
			|| action == ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK
			|| action == ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK;
	}

	private static boolean canUseReach(final Minecraft client) {
		return MollyModule.REACH.isEnabled()
			&& !MollyModule.BLINK.isEnabled()
			&& !PacketTeleportController.isActive()
			&& client.player != null
			&& client.level != null
			&& !client.player.isPassenger()
			&& SendPosition.isReady();
	}

	private static boolean isFinite(final Vec3 position) {
		return Double.isFinite(position.x)
			&& Double.isFinite(position.y)
			&& Double.isFinite(position.z);
	}

	private enum InteractionKind {
		ATTACK,
		ENTITY_INTERACT,
		BLOCK
	}

	private record InteractionTarget(AABB bounds, InteractionKind kind, Entity entity) {
	}
}
