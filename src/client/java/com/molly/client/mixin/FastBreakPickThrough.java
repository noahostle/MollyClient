package com.molly.client.mixin;

import com.molly.client.feature.FastBreakController;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Makes pending FastBreak blocks absent only from the client's outline raycast. */
@Mixin(ClipContext.class)
public abstract class FastBreakPickThrough {
	@Shadow
	@Final
	private ClipContext.Block block;

	@Inject(method = "getBlockShape", at = @At("HEAD"), cancellable = true)
	private void molly$ignorePendingBlockForPicking(
		final BlockState state,
		final BlockGetter level,
		final BlockPos pos,
		final CallbackInfoReturnable<VoxelShape> cir
	) {
		if (
			this.block == ClipContext.Block.OUTLINE
				&& level instanceof ClientLevel
				&& FastBreakController.isPending(pos)
		) {
			cir.setReturnValue(Shapes.empty());
		}
	}
}
