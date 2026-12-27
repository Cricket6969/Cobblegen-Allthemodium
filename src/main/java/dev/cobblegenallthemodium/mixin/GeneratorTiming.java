package dev.cobblegenallthemodium.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import cy.jdkdigital.cobblegengalore.common.block.entity.BlockGenBlockEntity;
import dev.cobblegenallthemodium.TieredGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BlockGenBlockEntity.class, remap = false)
abstract class GeneratorTiming {
    // Only change the interval read by the production gate. Every original
    // boundary is also an addon boundary. Never mutate the shared config.
    @ModifyExpressionValue(method = "serverTick", at = @At(value = "FIELD",
            target = "Lcy/jdkdigital/cobblegengalore/Config;tickRate:I"), require = 1)
    private static int cobblegenallthemodium$interval(int interval, Level level, BlockPos pos,
                                                     BlockState state, BlockGenBlockEntity entity) {
        return state.getBlock() instanceof TieredGenerator tier && tier.operations(level.getGameTime(), interval) > 0
                ? 1 : interval;
    }
}
