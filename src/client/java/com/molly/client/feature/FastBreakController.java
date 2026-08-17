package com.molly.client.feature;

import com.molly.client.module.MollyModule;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Owns FastBreak's two server-side mining lanes.
 *
 * <p>Vanilla has one active destroy position and one optional delayed destroy
 * position. Molly uses both without ever sending a third START that would
 * overwrite the active position. Any additional clicked blocks remain grey,
 * click-through pending targets until one of those two lanes becomes safe.</p>
 */
public final class FastBreakController {
	private static final float FINISH_THRESHOLD = 0.72F;
	private static final int MAX_PENDING_BLOCKS = 64;
	private static final int MAX_ACTIVE_ATTEMPTS = 2;
	private static final long ACK_GRACE_TICKS = 40L;
	private static final int GHOST_STROKE_COLOR = 0xC0A8A8A8;
	private static final int GHOST_FILL_COLOR = 0x50787878;
	private static final Map<BlockPos, PendingBreak> PENDING = new LinkedHashMap<>();
	private static volatile Map<BlockPos, BlockState> renderSnapshot = Map.of();
	private static ClientLevel lastLevel;
	private static PendingBreak activeLane;
	private static PendingBreak delayedLane;
	private static long clientTicks;
	private static boolean initialized;

	private FastBreakController() {
	}

	public static void initialize() {
		if (initialized) {
			return;
		}
		initialized = true;
		LevelRenderEvents.BEFORE_GIZMOS.register(context -> renderPendingBlocks());
	}

	/** Greys a target immediately and pipelines it whenever a server lane is safe. */
	public static boolean requestBreak(
		final Minecraft client,
		final BlockPos pos,
		final Direction direction,
		final ActionSender sender
	) {
		if (!canManage(client)) {
			return false;
		}
		synchronizeLevel(client);

		BlockPos immutable = pos.immutable();
		PendingBreak existing = PENDING.get(immutable);
		if (existing != null) {
			existing.direction = direction;
			return true;
		}
		if (PENDING.size() >= MAX_PENDING_BLOCKS) {
			return false;
		}

		BlockState state = client.level.getBlockState(immutable);
		if (
			state.isAir()
				|| state.getDestroyProgress(client.player, client.level, immutable) <= 0.0F
				|| !client.level.getWorldBorder().isWithinBounds(immutable)
		) {
			return false;
		}

		PendingBreak pending = new PendingBreak(immutable, direction, state);
		PENDING.put(immutable, pending);
		publishSnapshot();
		markDirty(client, immutable);
		scheduleLanes(client, sender);
		return true;
	}

	/** Called from MultiPlayerGameMode.tick so packet sequencing stays on the client thread. */
	public static void tick(final Minecraft client, final ActionSender sender) {
		clientTicks++;
		if (!canManage(client)) {
			if (!PENDING.isEmpty()) {
				clearInternal(client, client.level != null && client.level == lastLevel);
			}
			return;
		}
		synchronizeLevel(client);
		removeServerChangedQueuedBlocks(client);

		if (
			delayedLane != null
				&& serverChangedBlock(client.level.getBlockState(delayedLane.pos), delayedLane.initialState)
		) {
			completeDelayedLane(client);
		}
		if (
			activeLane != null
				&& serverChangedBlock(client.level.getBlockState(activeLane.pos), activeLane.initialState)
		) {
			completeActiveLane(client);
		}

		tickDelayedLane(client);
		tickActiveLane(client, sender);
		scheduleLanes(client, sender);
	}

	public static boolean isPending(final BlockPos pos) {
		return MollyModule.FAST_BREAK.isEnabled() && renderSnapshot.containsKey(pos);
	}

	public static void clear() {
		Minecraft client = Minecraft.getInstance();
		// ABORT only affects the server's active position. Vanilla exposes no
		// packet that cancels an already-created delayed destroy position.
		if (activeLane != null && client.getConnection() != null) {
			client.getConnection().send(
				new ServerboundPlayerActionPacket(
					ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK,
					activeLane.pos,
					activeLane.direction
				)
			);
		}
		clearInternal(client, true);
	}

	private static boolean canManage(final Minecraft client) {
		return MollyModule.FAST_BREAK.isEnabled()
			&& client.player != null
			&& client.level != null
			&& client.gameMode != null
			&& !client.player.getAbilities().instabuild;
	}

	private static void synchronizeLevel(final Minecraft client) {
		if (client.level == lastLevel) {
			return;
		}
		clearInternal(client, false);
		lastLevel = client.level;
	}

	/**
	 * Fills the active lane, then promotes it into the delayed lane only when
	 * another queued target is ready. STOP followed by START is FIFO on the
	 * connection, so the old target is either destroyed or becomes delayed
	 * before the new target becomes active.
	 */
	private static void scheduleLanes(final Minecraft client, final ActionSender sender) {
		if (activeLane == null) {
			startNextActive(client, sender);
		}
		if (
			delayedLane == null
				&& activeLane != null
				&& firstQueued() != null
				&& shouldPipeline(client, activeLane)
		) {
			promoteActiveToDelayed(client, sender);
			startNextActive(client, sender);
		}
	}

	/**
	 * Delaying the current block trades its 72% finish for a 100% finish while
	 * queued work runs in parallel. Only take that trade when the queued 72%
	 * work is at least as large as the extra delayed-lane time. Once STOP has
	 * already been sent, opening the active lane has no additional cost.
	 */
	private static boolean shouldPipeline(final Minecraft client, final PendingBreak current) {
		if (current.phase != Phase.MINING) {
			return true;
		}

		BlockState currentState = client.level.getBlockState(current.pos);
		float currentDelta = currentState.getDestroyProgress(client.player, client.level, current.pos);
		if (currentDelta <= 0.0F) {
			return false;
		}
		long delayedPenalty = requiredFullTicks(currentDelta) - requiredFinishTicks(currentDelta);
		if (delayedPenalty <= 0L) {
			return true;
		}

		long queuedWork = 0L;
		for (PendingBreak pending : PENDING.values()) {
			if (pending.phase != Phase.QUEUED) {
				continue;
			}
			BlockState state = client.level.getBlockState(pending.pos);
			float delta = state.getDestroyProgress(client.player, client.level, pending.pos);
			if (delta <= 0.0F) {
				continue;
			}
			queuedWork += requiredFinishTicks(delta);
			if (queuedWork >= delayedPenalty) {
				return true;
			}
		}
		return false;
	}

	private static void startNextActive(final Minecraft client, final ActionSender sender) {
		while (activeLane == null) {
			PendingBreak next = firstQueued();
			if (next == null) {
				return;
			}

			BlockState state = client.level.getBlockState(next.pos);
			if (serverChangedBlock(state, next.initialState)) {
				removePending(client, next);
				continue;
			}

			activeLane = next;
			startActive(sender, next);
		}
	}

	private static void promoteActiveToDelayed(final Minecraft client, final ActionSender sender) {
		PendingBreak promoted = activeLane;
		if (promoted.phase == Phase.MINING) {
			sender.send(
				ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK,
				promoted.pos,
				promoted.direction
			);
		}

		promoted.phase = Phase.WAITING_DELAYED_CONFIRMATION;
		promoted.confirmationDeadline = delayedDeadline(client, promoted);
		delayedLane = promoted;
		activeLane = null;
	}

	private static void tickActiveLane(final Minecraft client, final ActionSender sender) {
		if (activeLane == null) {
			return;
		}

		BlockState state = client.level.getBlockState(activeLane.pos);
		float progressPerTick = state.getDestroyProgress(client.player, client.level, activeLane.pos);
		if (progressPerTick <= 0.0F) {
			failActiveLane(client, sender);
			return;
		}

		if (activeLane.phase == Phase.MINING) {
			long elapsed = Math.max(0L, clientTicks - activeLane.startedAtTick);
			float projectedProgress = progressPerTick * (elapsed + 1L);
			if (projectedProgress >= FINISH_THRESHOLD) {
				sender.send(
					ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK,
					activeLane.pos,
					activeLane.direction
				);
				activeLane.phase = Phase.WAITING_ACTIVE_CONFIRMATION;
				activeLane.confirmationDeadline = expectedFullTick(activeLane, progressPerTick) + ACK_GRACE_TICKS;
			}
			return;
		}

		if (
			activeLane.phase == Phase.WAITING_ACTIVE_CONFIRMATION
				&& clientTicks >= expectedFullTick(activeLane, progressPerTick)
		) {
			// If the 72% STOP reached a lagging server early while its delayed
			// slot was occupied, the target remains active. A single full-time
			// STOP finishes that case without packet spam.
			sender.send(
				ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK,
				activeLane.pos,
				activeLane.direction
			);
			activeLane.phase = Phase.WAITING_FINAL_CONFIRMATION;
			activeLane.confirmationDeadline = clientTicks + ACK_GRACE_TICKS;
			return;
		}

		if (
			activeLane.phase == Phase.WAITING_FINAL_CONFIRMATION
				&& clientTicks >= activeLane.confirmationDeadline
		) {
			if (activeLane.attempts < MAX_ACTIVE_ATTEMPTS) {
				sender.send(
					ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK,
					activeLane.pos,
					activeLane.direction
				);
				startActive(sender, activeLane);
			} else {
				failActiveLane(client, sender);
			}
		}
	}

	private static void tickDelayedLane(final Minecraft client) {
		if (delayedLane == null) {
			return;
		}

		BlockState state = client.level.getBlockState(delayedLane.pos);
		float progressPerTick = state.getDestroyProgress(client.player, client.level, delayedLane.pos);
		if (progressPerTick <= 0.0F) {
			failDelayedLane(client);
			return;
		}

		// Recalculate if the held tool or mining modifiers changed. This is a
		// deliberately generous deadline because restarting a delayed target
		// would overwrite whichever target currently occupies the active lane.
		delayedLane.confirmationDeadline = delayedDeadline(client, delayedLane);
		if (clientTicks >= delayedLane.confirmationDeadline) {
			failDelayedLane(client);
		}
	}

	private static void startActive(final ActionSender sender, final PendingBreak target) {
		target.attempts++;
		target.phase = Phase.MINING;
		target.startedAtTick = clientTicks;
		target.confirmationDeadline = Long.MAX_VALUE;
		sender.send(ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK, target.pos, target.direction);
	}

	private static long expectedFullTick(final PendingBreak target, final float progressPerTick) {
		return target.startedAtTick + requiredFullTicks(progressPerTick) - 1L;
	}

	private static long delayedDeadline(final Minecraft client, final PendingBreak target) {
		float progressPerTick = client.level
			.getBlockState(target.pos)
			.getDestroyProgress(client.player, client.level, target.pos);
		if (progressPerTick <= 0.0F) {
			return clientTicks;
		}
		return target.startedAtTick + requiredFullTicks(progressPerTick) * 2L + ACK_GRACE_TICKS;
	}

	private static long requiredFullTicks(final float progressPerTick) {
		return Math.max(1L, (long)Math.ceil(1.0F / progressPerTick));
	}

	private static long requiredFinishTicks(final float progressPerTick) {
		return Math.max(1L, (long)Math.ceil(FINISH_THRESHOLD / progressPerTick));
	}

	private static void completeActiveLane(final Minecraft client) {
		PendingBreak completed = activeLane;
		activeLane = null;
		removePending(client, completed);
	}

	private static void completeDelayedLane(final Minecraft client) {
		PendingBreak completed = delayedLane;
		delayedLane = null;
		removePending(client, completed);
	}

	private static void failActiveLane(final Minecraft client, final ActionSender sender) {
		PendingBreak failed = activeLane;
		sender.send(
			ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK,
			failed.pos,
			failed.direction
		);
		activeLane = null;
		removePending(client, failed);
	}

	private static void failDelayedLane(final Minecraft client) {
		PendingBreak failed = delayedLane;
		delayedLane = null;
		removePending(client, failed);
	}

	private static PendingBreak firstQueued() {
		for (PendingBreak pending : PENDING.values()) {
			if (pending.phase == Phase.QUEUED) {
				return pending;
			}
		}
		return null;
	}

	private static void removeServerChangedQueuedBlocks(final Minecraft client) {
		boolean changed = false;
		Iterator<Map.Entry<BlockPos, PendingBreak>> iterator = PENDING.entrySet().iterator();
		while (iterator.hasNext()) {
			Map.Entry<BlockPos, PendingBreak> entry = iterator.next();
			PendingBreak pending = entry.getValue();
			if (pending == activeLane || pending == delayedLane) {
				continue;
			}
			if (serverChangedBlock(client.level.getBlockState(entry.getKey()), pending.initialState)) {
				iterator.remove();
				markDirty(client, entry.getKey());
				changed = true;
			}
		}
		if (changed) {
			publishSnapshot();
		}
	}

	private static void removePending(final Minecraft client, final PendingBreak pending) {
		PENDING.remove(pending.pos);
		publishSnapshot();
		markDirty(client, pending.pos);
	}

	private static boolean serverChangedBlock(final BlockState current, final BlockState initial) {
		return current.isAir() || current.getBlock() != initial.getBlock();
	}

	private static void publishSnapshot() {
		Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
		for (PendingBreak pending : PENDING.values()) {
			blocks.put(pending.pos, pending.initialState);
		}
		renderSnapshot = Map.copyOf(blocks);
	}

	private static void renderPendingBlocks() {
		if (!MollyModule.FAST_BREAK.isEnabled() || renderSnapshot.isEmpty()) {
			return;
		}

		Minecraft client = Minecraft.getInstance();
		if (client.level == null) {
			return;
		}
		for (Map.Entry<BlockPos, BlockState> entry : renderSnapshot.entrySet()) {
			BlockPos pos = entry.getKey();
			BlockState state = entry.getValue();
			VoxelShape shape = state.getShape(client.level, pos);
			if (shape.isEmpty()) {
				Gizmos.cuboid(new AABB(pos), GizmoStyle.strokeAndFill(GHOST_STROKE_COLOR, 1.5F, GHOST_FILL_COLOR));
				continue;
			}
			for (AABB part : shape.toAabbs()) {
				Gizmos.cuboid(
					part.move(pos.getX(), pos.getY(), pos.getZ()),
					GizmoStyle.strokeAndFill(GHOST_STROKE_COLOR, 1.5F, GHOST_FILL_COLOR)
				);
			}
		}
	}

	private static void clearInternal(final Minecraft client, final boolean refreshWorld) {
		if (PENDING.isEmpty()) {
			activeLane = null;
			delayedLane = null;
			renderSnapshot = Map.of();
			return;
		}
		PENDING.clear();
		activeLane = null;
		delayedLane = null;
		renderSnapshot = Map.of();
		if (refreshWorld && client.level != null) {
			client.levelExtractor.allChanged();
		}
	}

	private static void markDirty(final Minecraft client, final BlockPos pos) {
		if (client.level == null) {
			return;
		}
		client.levelExtractor.setSectionDirtyWithNeighbors(
			pos.getX() >> 4,
			pos.getY() >> 4,
			pos.getZ() >> 4
		);
	}

	@FunctionalInterface
	public interface ActionSender {
		void send(ServerboundPlayerActionPacket.Action action, BlockPos pos, Direction direction);
	}

	private enum Phase {
		QUEUED,
		MINING,
		WAITING_ACTIVE_CONFIRMATION,
		WAITING_FINAL_CONFIRMATION,
		WAITING_DELAYED_CONFIRMATION
	}

	private static final class PendingBreak {
		private final BlockPos pos;
		private Direction direction;
		private final BlockState initialState;
		private Phase phase = Phase.QUEUED;
		private int attempts;
		private long startedAtTick;
		private long confirmationDeadline = Long.MAX_VALUE;

		private PendingBreak(final BlockPos pos, final Direction direction, final BlockState initialState) {
			this.pos = pos;
			this.direction = direction;
			this.initialState = initialState;
		}
	}
}
