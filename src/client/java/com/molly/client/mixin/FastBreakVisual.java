package com.molly.client.mixin;

import com.molly.client.feature.FastBreakController;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RenderSectionRegion.class)
public abstract class FastBreakVisual {
	@Inject(method = "getBlockState", at = @At("RETURN"), cancellable = true)
	private void molly$hidePredictedBreak(
		final BlockPos pos,
		final CallbackInfoReturnable<BlockState> cir
	) {
		if (FastBreakController.isPending(pos)) {
			cir.setReturnValue(Blocks.AIR.defaultBlockState());
		}
	}
}
