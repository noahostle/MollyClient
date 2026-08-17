package com.molly.client.feature;

import com.molly.client.module.MollyModule;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.EggItem;
import net.minecraft.world.item.EnderpearlItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.SnowballItem;
import net.minecraft.world.item.ThrowablePotionItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class TrajectoriesController {
	private static final double SIMULATION_STEP = 0.2;
	private static final int MAX_STEPS = 500;
	private static final double MAX_ENTITY_DISTANCE_SQUARED = 256.0 * 256.0;
	private static final int MISS_COLOR = 0xD0A0A0A0;
	private static final int ENTITY_COLOR = 0xD0FF4040;
	private static final int BLOCK_COLOR = 0xD055FF55;
	private static boolean initialized;

	private TrajectoriesController() {
	}

	public static void initialize() {
		if (initialized) {
			return;
		}
		initialized = true;
		LevelRenderEvents.BEFORE_GIZMOS.register(context -> renderTrajectory());
	}

	private static void renderTrajectory() {
		if (!MollyModule.TRAJECTORIES.isEnabled()) {
			return;
		}

		Trajectory trajectory = calculateTrajectory();
		if (trajectory.path().size() < 2) {
			return;
		}

		int color = switch (trajectory.type()) {
			case ENTITY -> ENTITY_COLOR;
			case BLOCK -> BLOCK_COLOR;
			case MISS -> MISS_COLOR;
		};
		Gizmos.addGizmo((primitives, alpha) -> {
			for (int index = 1; index < trajectory.path().size(); index++) {
				primitives.addLine(
					trajectory.path().get(index - 1),
					trajectory.path().get(index),
					color,
					2.0F
				);
			}
		}).setAlwaysOnTop();

		Vec3 end = trajectory.path().getLast();
		AABB marker = new AABB(end.subtract(0.2), end.add(0.2));
		int fill = 0x40000000 | color & 0x00FFFFFF;
		Gizmos.cuboid(marker, GizmoStyle.strokeAndFill(color, 2.0F, fill)).setAlwaysOnTop();
	}

	private static Trajectory calculateTrajectory() {
		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;
		if (player == null || client.level == null) {
			return Trajectory.EMPTY;
		}

		InteractionHand hand = InteractionHand.MAIN_HAND;
		ItemStack stack = player.getMainHandItem();
		if (!isThrowable(stack)) {
			hand = InteractionHand.OFF_HAND;
			stack = player.getOffhandItem();
			if (!isThrowable(stack)) {
				return Trajectory.EMPTY;
			}
		}

		Item item = stack.getItem();
		float partialTick = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		double yaw = Math.toRadians(player.getViewYRot(partialTick));
		double pitch = Math.toRadians(player.getViewXRot(partialTick));
		Vec3 start = player.getPosition(partialTick).add(handOffset(client, player, hand, yaw));
		Vec3 position = start;
		Vec3 motion = startingMotion(yaw, pitch, throwPower(player, item));
		double gravity = projectileGravity(item);
		double friction = Math.pow(0.99, SIMULATION_STEP);
		ClipContext.Fluid fluid = item instanceof FishingRodItem
			? ClipContext.Fluid.ANY
			: ClipContext.Fluid.NONE;

		List<Vec3> path = new ArrayList<>(MAX_STEPS + 1);
		path.add(position);
		for (int step = 0; step < MAX_STEPS; step++) {
			Vec3 next = position.add(motion.scale(SIMULATION_STEP));
			HitResult collision = nearestCollision(client, player, position, next, fluid);
			if (collision != null) {
				path.add(collision.getLocation());
				return new Trajectory(path, collision.getType());
			}

			position = next;
			path.add(position);
			motion = motion.scale(friction).add(0.0, -gravity * SIMULATION_STEP, 0.0);
			if (position.distanceToSqr(start) > MAX_ENTITY_DISTANCE_SQUARED) {
				break;
			}
		}
		return new Trajectory(path, HitResult.Type.MISS);
	}

	private static HitResult nearestCollision(
		final Minecraft client,
		final LocalPlayer player,
		final Vec3 from,
		final Vec3 to,
		final ClipContext.Fluid fluid
	) {
		BlockHitResult blockHit = client.level.clip(
			new ClipContext(from, to, ClipContext.Block.COLLIDER, fluid, player)
		);
		Predicate<Entity> target = entity -> entity != player && !entity.isSpectator() && entity.isPickable();
		EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
			player,
			from,
			to,
			new AABB(from, to).inflate(1.0),
			target,
			MAX_ENTITY_DISTANCE_SQUARED
		);

		double blockDistance = blockHit.getType() == HitResult.Type.MISS
			? Double.POSITIVE_INFINITY
			: from.distanceToSqr(blockHit.getLocation());
		double entityDistance = entityHit == null
			? Double.POSITIVE_INFINITY
			: from.distanceToSqr(entityHit.getLocation());
		if (entityDistance < blockDistance) {
			return entityHit;
		}
		return blockDistance < Double.POSITIVE_INFINITY ? blockHit : null;
	}

	private static boolean isThrowable(final ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}
		Item item = stack.getItem();
		return item instanceof ProjectileWeaponItem
			|| item instanceof SnowballItem
			|| item instanceof EggItem
			|| item instanceof EnderpearlItem
			|| item instanceof ThrowablePotionItem
			|| item instanceof FishingRodItem
			|| item instanceof TridentItem;
	}

	private static double throwPower(final LocalPlayer player, final Item item) {
		if (!(item instanceof ProjectileWeaponItem)) {
			return item instanceof TridentItem ? 2.5 : 1.5;
		}

		float use = (72_000 - player.getUseItemRemainingTicks()) / 20.0F;
		float power = use * use + use * 2.0F;
		return power > 3.0F || power <= 0.3F ? 3.0 : power;
	}

	private static double projectileGravity(final Item item) {
		if (item instanceof ProjectileWeaponItem) {
			return 0.05;
		}
		if (item instanceof ThrowablePotionItem) {
			return 0.4;
		}
		if (item instanceof FishingRodItem) {
			return 0.15;
		}
		if (item instanceof TridentItem) {
			return 0.015;
		}
		return 0.03;
	}

	private static Vec3 handOffset(
		final Minecraft client,
		final LocalPlayer player,
		final InteractionHand hand,
		final double yaw
	) {
		HumanoidArm mainArm = client.options.mainHand().get();
		boolean rightSide = mainArm == HumanoidArm.RIGHT && hand == InteractionHand.MAIN_HAND
			|| mainArm == HumanoidArm.LEFT && hand == InteractionHand.OFF_HAND;
		double side = rightSide ? -1.0 : 1.0;
		return new Vec3(
			Math.cos(yaw) * 0.16 * side,
			player.getEyeHeight() - 0.1,
			Math.sin(yaw) * 0.16 * side
		);
	}

	private static Vec3 startingMotion(final double yaw, final double pitch, final double power) {
		double cosPitch = Math.cos(pitch);
		return new Vec3(
			-Math.sin(yaw) * cosPitch,
			-Math.sin(pitch),
			Math.cos(yaw) * cosPitch
		).normalize().scale(power);
	}

	private record Trajectory(List<Vec3> path, HitResult.Type type) {
		private static final Trajectory EMPTY = new Trajectory(List.of(), HitResult.Type.MISS);
	}
}
