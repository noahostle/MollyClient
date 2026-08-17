package com.molly.client.feature;

import com.molly.client.module.MollyModule;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityTypes;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class EspController {
	private static final int SCAN_INTERVAL_TICKS = 10;
	private static final int MAX_CHUNK_RADIUS = 16;
	private static final double PLAYER_LABEL_SIDE_GAP = 0.28;
	private static final double PLAYER_LABEL_LINE_SPACING = 0.24;
	private static final float PLAYER_LABEL_SCALE = 0.65F;
	private static final TextGizmo.Style ARMOR_LABEL_STYLE = labelStyle(0xFF70B8FF);
	private static final TextGizmo.Style HELD_ITEM_LABEL_STYLE = labelStyle(0xFFFFD060);
	private static volatile Map<BlockPos, StorageKind> storageBlocks = Map.of();
	private static ClientLevel lastLevel;
	private static int scanDelay;
	private static boolean initialized;

	private EspController() {
	}

	public static void initialize() {
		if (initialized) {
			return;
		}
		initialized = true;
		LevelRenderEvents.BEFORE_GIZMOS.register(context -> renderHighlights());
	}

	public static void tick(final Minecraft client) {
		if (client.level != lastLevel) {
			lastLevel = client.level;
			storageBlocks = Map.of();
			scanDelay = 0;
		}
		if (!MollyModule.ESP.isEnabled() || client.level == null || client.player == null) {
			storageBlocks = Map.of();
			return;
		}
		if (scanDelay-- > 0) {
			return;
		}
		scanDelay = SCAN_INTERVAL_TICKS;

		int centerChunkX = client.player.blockPosition().getX() >> 4;
		int centerChunkZ = client.player.blockPosition().getZ() >> 4;
		int radius = Math.min(MAX_CHUNK_RADIUS, Math.max(2, client.options.getEffectiveRenderDistance()));
		Map<BlockPos, StorageKind> found = new HashMap<>();
		for (int chunkX = centerChunkX - radius; chunkX <= centerChunkX + radius; chunkX++) {
			for (int chunkZ = centerChunkZ - radius; chunkZ <= centerChunkZ + radius; chunkZ++) {
				LevelChunk chunk = client.level.getChunkSource().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
				if (chunk == null) {
					continue;
				}
				for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
					StorageKind kind = StorageKind.from(blockEntity.getType());
					if (kind != null) {
						found.put(blockEntity.getBlockPos().immutable(), kind);
					}
				}
			}
		}
		storageBlocks = Map.copyOf(found);
	}

	private static void renderHighlights() {
		if (!MollyModule.ESP.isEnabled()) {
			return;
		}

		renderPlayers();
		for (Map.Entry<BlockPos, StorageKind> entry : storageBlocks.entrySet()) {
			Gizmos.cuboid(entry.getKey(), GizmoStyle.stroke(entry.getValue().color(), 2.5F)).setAlwaysOnTop();
		}
	}

	private static void renderPlayers() {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || client.level == null) {
			return;
		}

		float partialTick = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Vec3 cameraPosition = client.gameRenderer.mainCamera().position();
		for (AbstractClientPlayer target : client.level.players()) {
			if (
				target == client.player
					|| target.isRemoved()
					|| !target.isAlive()
					|| target.getHealth() <= 0.0F
					|| BlinkController.isGhost(target)
			) {
				continue;
			}

			Vec3 interpolatedPosition = target.getPosition(partialTick);
			AABB box = target.getBoundingBox()
				.move(interpolatedPosition.subtract(target.position()))
				.inflate(0.05);
			int color = distanceColor(client.player.distanceTo(target));
			Gizmos.cuboid(box, GizmoStyle.stroke(color, 2.25F)).setAlwaysOnTop();
			Gizmos.line(cameraPosition, box.getCenter(), color, 1.5F).setAlwaysOnTop();
			renderPlayerStatus(target, box, cameraPosition);
		}
	}

	private static void renderPlayerStatus(
		final AbstractClientPlayer target,
		final AABB box,
		final Vec3 cameraPosition
	) {
		Vec3 boxCenter = box.getCenter();
		Vec3 cameraToPlayer = boxCenter.subtract(cameraPosition);
		Vec3 screenRight = new Vec3(-cameraToPlayer.z, 0.0, cameraToPlayer.x);
		if (screenRight.lengthSqr() < 1.0E-6) {
			screenRight = new Vec3(1.0, 0.0, 0.0);
		} else {
			screenRight = screenRight.normalize();
		}

		Vec3 labelPosition = new Vec3(boxCenter.x, box.maxY - 0.12, boxCenter.z)
			.add(screenRight.scale(box.getXsize() * 0.5 + PLAYER_LABEL_SIDE_GAP));
		float health = target.getHealth();
		float maxHealth = target.getMaxHealth();
		float absorption = target.getAbsorptionAmount();
		String healthLabel = absorption > 0.0F
			? String.format(Locale.ROOT, "HP %.1f/%.1f +%.1f", health, maxHealth, absorption)
			: String.format(Locale.ROOT, "HP %.1f/%.1f", health, maxHealth);

		renderLabel(healthLabel, labelPosition, healthLabelStyle(health, maxHealth));
		renderLabel(
			"ARMOR " + target.getArmorValue(),
			labelPosition.add(0.0, -PLAYER_LABEL_LINE_SPACING, 0.0),
			ARMOR_LABEL_STYLE
		);
		renderLabel(
			heldItemLabel(target),
			labelPosition.add(0.0, -PLAYER_LABEL_LINE_SPACING * 2.0, 0.0),
			HELD_ITEM_LABEL_STYLE
		);
	}

	private static void renderLabel(final String text, final Vec3 position, final TextGizmo.Style style) {
		Gizmos.billboardText(text, position, style).setAlwaysOnTop();
	}

	private static TextGizmo.Style labelStyle(final int color) {
		return TextGizmo.Style.forColor(color).withScale(PLAYER_LABEL_SCALE).withLeftAlignment(0.0F);
	}

	private static TextGizmo.Style healthLabelStyle(final float health, final float maxHealth) {
		float ratio = maxHealth > 0.0F ? Mth.clamp(health / maxHealth, 0.0F, 1.0F) : 0.0F;
		int red = Math.round((1.0F - ratio) * 255.0F);
		int green = Math.round(ratio * 255.0F);
		return labelStyle(0xFF000000 | red << 16 | green << 8);
	}

	private static String heldItemLabel(final AbstractClientPlayer target) {
		ItemStack stack = target.getMainHandItem();
		boolean offhand = false;
		if (stack.isEmpty()) {
			stack = target.getOffhandItem();
			offhand = true;
		}
		if (stack.isEmpty()) {
			return "HELD Empty";
		}

		StringBuilder label = new StringBuilder();
		if (offhand) {
			label.append("OFF ");
		}
		label.append(stack.getItem() instanceof BlockItem ? "BLOCK " : "HELD ");
		label.append(stack.getHoverName().getString());
		if (stack.getCount() > 1) {
			label.append(" x").append(stack.getCount());
		}
		return label.toString();
	}

	private static int distanceColor(final float distance) {
		float scale = distance / 20.0F;
		int red = Math.round(Mth.clamp(2.0F - scale, 0.0F, 1.0F) * 255.0F);
		int green = Math.round(Mth.clamp(scale, 0.0F, 1.0F) * 255.0F);
		return 0xCC000000 | red << 16 | green << 8;
	}

	private enum StorageKind {
		CHEST(0xFFFFAA00),
		ENDER_CHEST(0xFFB050FF),
		SHULKER(0xFF55FFFF);

		private final int color;

		StorageKind(final int color) {
			this.color = color;
		}

		int color() {
			return this.color;
		}

		static StorageKind from(final BlockEntityType<?> type) {
			if (type == BlockEntityTypes.CHEST || type == BlockEntityTypes.TRAPPED_CHEST) {
				return CHEST;
			}
			if (type == BlockEntityTypes.ENDER_CHEST) {
				return ENDER_CHEST;
			}
			if (type == BlockEntityTypes.SHULKER_BOX) {
				return SHULKER;
			}
			return null;
		}
	}
}
