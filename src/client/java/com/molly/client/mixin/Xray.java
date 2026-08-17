package com.molly.client.mixin;

import com.molly.client.module.MollyModule;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RenderSectionRegion.class)
public abstract class Xray {
	@Inject(method = "getBlockState", at = @At("RETURN"), cancellable = true)
	private void molly$filterRenderedBlock(final BlockPos pos, final CallbackInfoReturnable<BlockState> cir) {
		BlockState state = cir.getReturnValue();
		if (MollyModule.XRAY.isEnabled() && !molly$isVisible(state)) {
			cir.setReturnValue(Blocks.AIR.defaultBlockState());
		}
	}

	private static boolean molly$isVisible(final BlockState state) {
		return state.isAir()
			|| state.hasBlockEntity()
			|| state.is(BlockTags.GOLD_ORES)
			|| state.is(BlockTags.IRON_ORES)
			|| state.is(BlockTags.COPPER_ORES)
			|| state.is(Blocks.COAL_ORE)
			|| state.is(Blocks.DEEPSLATE_COAL_ORE)
			|| state.is(Blocks.DIAMOND_ORE)
			|| state.is(Blocks.DEEPSLATE_DIAMOND_ORE)
			|| state.is(Blocks.EMERALD_ORE)
			|| state.is(Blocks.DEEPSLATE_EMERALD_ORE)
			|| state.is(Blocks.LAPIS_ORE)
			|| state.is(Blocks.DEEPSLATE_LAPIS_ORE)
			|| state.is(Blocks.REDSTONE_ORE)
			|| state.is(Blocks.DEEPSLATE_REDSTONE_ORE)
			|| state.is(Blocks.NETHER_QUARTZ_ORE)
			|| state.is(Blocks.ANCIENT_DEBRIS)
			|| state.is(Blocks.BUDDING_AMETHYST)
			|| state.is(Blocks.AMETHYST_CLUSTER);
	}
}
