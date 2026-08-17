package com.molly.client.feature;

import com.mojang.authlib.GameProfile;
import com.molly.client.module.MollyModule;
import com.molly.client.module.ModuleManager;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.phys.Vec3;

public final class BlinkController {
	private static final int MAX_QUEUED_PACKETS = 2000;
	private static final EquipmentSlot[] FROZEN_SLOTS = {
		EquipmentSlot.MAINHAND,
		EquipmentSlot.OFFHAND,
		EquipmentSlot.FEET,
		EquipmentSlot.LEGS,
		EquipmentSlot.CHEST,
		EquipmentSlot.HEAD
	};
	private static final Deque<Packet<?>> QUEUE = new ArrayDeque<>();
	private static ClientCommonPacketListenerImpl listener;
	private static boolean replaying;
	private static BlinkGhostPlayer ghost;
	private static ClientLevel ghostLevel;
	private static int nextGhostId = -2_000_000_000;

	private BlinkController() {
	}

	public static synchronized boolean shouldCancel(final ClientCommonPacketListenerImpl source, final Packet<?> packet) {
		if (replaying) {
			return false;
		}
		if (!(packet instanceof ServerboundMovePlayerPacket)) {
			return false;
		}
		if (PacketTeleportController.isActive()) {
			return true;
		}
		if (!MollyModule.BLINK.isEnabled()) {
			return false;
		}

		listener = source;
		if (QUEUE.size() == MAX_QUEUED_PACKETS) {
			QUEUE.removeFirst();
		}
		QUEUE.addLast(AntiFallController.rewrite(AntiHungerController.rewrite(packet)));
		return true;
	}

	public static synchronized void onToggle(final boolean enabled) {
		if (enabled) {
			spawnGhost();
			return;
		}
		flush();
		removeGhost();
	}

	public static synchronized void flush() {
		List<Packet<?>> packets = new ArrayList<>(QUEUE);
		QUEUE.clear();
		if (listener != null && !packets.isEmpty()) {
			replaying = true;
			try {
				for (Packet<?> packet : packets) {
					listener.send(packet);
				}
			} finally {
				replaying = false;
			}
		}
		PacketTeleportController.finishRelease();
	}

	public static synchronized void sendImmediately(
		final ClientCommonPacketListenerImpl target,
		final Packet<?> packet
	) {
		boolean previouslyReplaying = replaying;
		replaying = true;
		try {
			target.send(packet);
		} finally {
			replaying = previouslyReplaying;
		}
	}

	public static void stageTeleport(final double x, final double y, final double z) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null) {
			ModuleManager.notify("Join a world before using packet TP.");
			return;
		}
		if (client.player.isPassenger()) {
			ModuleManager.notify("Dismount before using packet TP.");
			return;
		}
		Vec3 destination = new Vec3(x, y, z);
		int requiredPackets = PacketTeleportController.requiredPackets(client.player.position(), destination);
		if (requiredPackets > MAX_QUEUED_PACKETS) {
			ModuleManager.notify("Packet TP is too far: it needs " + requiredPackets + " packets; maximum is " + MAX_QUEUED_PACKETS + ".");
			return;
		}

		ModuleManager.setEnabled(MollyModule.BLINK, true);
		synchronized (BlinkController.class) {
			QUEUE.clear();
			listener = client.player.connection;
		}
		PacketTeleportController.begin(client.player, destination);
		ModuleManager.notify("Building a " + requiredPackets + "-packet TP path. Release is automatic.");
	}

	public static synchronized void queueTeleportPosition(
		final Vec3 position,
		final float yaw,
		final float pitch,
		final boolean onGround,
		final boolean horizontalCollision
	) {
		if (!PacketTeleportController.isActive()) {
			return;
		}
		if (QUEUE.size() == MAX_QUEUED_PACKETS) {
			QUEUE.removeFirst();
		}
		QUEUE.addLast(new ServerboundMovePlayerPacket.PosRot(position, yaw, pitch, onGround, horizontalCollision));
	}

	public static synchronized int queuedCount() {
		return QUEUE.size();
	}

	public static synchronized boolean isGhost(final Entity entity) {
		return entity != null && entity == ghost;
	}

	private static void spawnGhost() {
		removeGhost();
		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;
		if (player == null || client.level == null) {
			return;
		}

		GameProfile source = player.getGameProfile();
		GameProfile profile = new GameProfile(UUID.randomUUID(), source.name(), source.properties());
		BlinkGhostPlayer frozen = new BlinkGhostPlayer(client.level, profile, player.getSkin());
		frozen.setId(allocateGhostId(client.level));
		var entityData = player.getEntityData().getNonDefaultValues();
		if (entityData != null) {
			frozen.getEntityData().assignValues(entityData);
		}
		frozen.setPos(player.position());
		frozen.setYRot(player.getYRot());
		frozen.setXRot(player.getXRot());
		frozen.setYHeadRot(player.getYHeadRot());
		frozen.setYBodyRot(player.yBodyRot);
		frozen.yHeadRotO = player.yHeadRotO;
		frozen.yBodyRotO = player.yBodyRotO;
		frozen.setPose(player.getPose());
		frozen.setDeltaMovement(Vec3.ZERO);
		frozen.setOldPosAndRot();
		frozen.noPhysics = true;
		for (EquipmentSlot slot : FROZEN_SLOTS) {
			frozen.setItemSlot(slot, player.getItemBySlot(slot).copy());
		}

		ghost = frozen;
		ghostLevel = client.level;
		client.level.addEntity(frozen);
	}

	private static int allocateGhostId(final ClientLevel level) {
		while (nextGhostId == 0 || level.getEntity(nextGhostId) != null) {
			nextGhostId++;
		}
		return nextGhostId++;
	}

	private static void removeGhost() {
		if (ghost != null && ghostLevel != null && !ghost.isRemoved()) {
			ghostLevel.removeEntity(ghost.getId(), Entity.RemovalReason.DISCARDED);
		}
		ghost = null;
		ghostLevel = null;
	}

	private static final class BlinkGhostPlayer extends RemotePlayer {
		private final PlayerSkin frozenSkin;

		private BlinkGhostPlayer(
			final ClientLevel level,
			final GameProfile profile,
			final PlayerSkin frozenSkin
		) {
			super(level, profile);
			this.frozenSkin = frozenSkin;
		}

		@Override
		public PlayerSkin getSkin() {
			return this.frozenSkin;
		}

		@Override
		public void tick() {
			this.setDeltaMovement(Vec3.ZERO);
			this.setOldPosAndRot();
		}

		@Override
		public boolean isPickable() {
			return false;
		}

		@Override
		public boolean isPushable() {
			return false;
		}
	}
}
