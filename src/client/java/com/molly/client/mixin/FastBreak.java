package com.molly.client.mixin;

import com.molly.client.feature.FastBreakController;
import com.molly.client.module.MollyModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.multiplayer.prediction.PredictiveAction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(MultiPlayerGameMode.class)
public abstract class FastBreak {
	@Shadow
	@Final
	private Minecraft minecraft;

	@Shadow
	@Final
	private ClientPacketListener connection;

	@Shadow
	private BlockPos destroyBlockPos;

	@Shadow
	private float destroyProgress;

	@Shadow
	private float destroyTicks;

	@Shadow
	private int destroyDelay;

	@Shadow
	private boolean isDestroying;

	@Invoker("startPrediction")
	protected abstract void molly$startPrediction(ClientLevel level, PredictiveAction action);

	@Invoker("ensureHasSentCarriedItem")
	protected abstract void molly$ensureHasSentCarriedItem();

	@Inject(method = "tick", at = @At("HEAD"))
	private void molly$tickFastBreak(final CallbackInfo ci) {
		if (MollyModule.FAST_BREAK.isEnabled()) {
			this.destroyDelay = 0;
		}
		FastBreakController.tick(this.minecraft, this::molly$sendAction);
	}

	@Inject(method = "startDestroyBlock", at = @At("HEAD"), cancellable = true)
	private void molly$queueStart(
		final BlockPos pos,
		final Direction direction,
		final CallbackInfoReturnable<Boolean> cir
	) {
		if (!this.molly$shouldManage()) {
			return;
		}
		this.molly$resetVanillaMiningState();
		this.molly$ensureHasSentCarriedItem();
		cir.setReturnValue(FastBreakController.requestBreak(this.minecraft, pos, direction, this::molly$sendAction));
	}

	@Inject(method = "continueDestroyBlock", at = @At("HEAD"), cancellable = true)
	private void molly$queueContinuation(
		final BlockPos pos,
		final Direction direction,
		final CallbackInfoReturnable<Boolean> cir
	) {
		if (!this.molly$shouldManage()) {
			return;
		}
		this.molly$resetVanillaMiningState();
		this.molly$ensureHasSentCarriedItem();
		cir.setReturnValue(FastBreakController.requestBreak(this.minecraft, pos, direction, this::molly$sendAction));
	}

	@Inject(method = "stopDestroyBlock", at = @At("HEAD"), cancellable = true)
	private void molly$keepQueuedBreaksAlive(final CallbackInfo ci) {
		if (!this.molly$shouldManage()) {
			return;
		}
		this.molly$resetVanillaMiningState();
		ci.cancel();
	}

	private boolean molly$shouldManage() {
		return MollyModule.FAST_BREAK.isEnabled()
			&& this.minecraft.player != null
			&& this.minecraft.level != null
			&& !this.minecraft.player.getAbilities().instabuild;
	}

	private void molly$sendAction(
		final ServerboundPlayerActionPacket.Action action,
		final BlockPos pos,
		final Direction direction
	) {
		this.molly$ensureHasSentCarriedItem();
		if (action == ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK) {
			this.connection.send(new ServerboundPlayerActionPacket(action, pos, direction));
			return;
		}
		this.molly$startPrediction(
			this.minecraft.level,
			sequence -> new ServerboundPlayerActionPacket(action, pos, direction, sequence)
		);
	}

	private void molly$resetVanillaMiningState() {
		if (this.isDestroying && this.minecraft.level != null && this.minecraft.player != null) {
			this.minecraft.level.destroyBlockProgress(this.minecraft.player.getId(), this.destroyBlockPos, -1);
		}
		this.isDestroying = false;
		this.destroyProgress = 0.0F;
		this.destroyTicks = 0.0F;
		this.destroyDelay = 0;
	}
}
