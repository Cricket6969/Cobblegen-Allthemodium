package dev.cobblegenallthemodium;

import cy.jdkdigital.cobblegengalore.Config;
import cy.jdkdigital.cobblegengalore.common.block.BlockGenBlock;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public final class TieredGenerator extends BlockGenBlock {
    private final int cycles;

    TieredGenerator(Properties properties, int cycles) {
        super(properties, 64); // One Netherite operation per scheduled cycle.
        this.cycles = cycles;
    }

    // Count cycle boundaries crossed by this tick, including one at phase zero.
    // Works for non-divisible intervals and multiple operations per tick.
    public int operations(long time, int interval) {
        long phase = Math.floorMod(time, interval);
        return (int) (phase * cycles / interval - Math.floorDiv((phase - 1) * cycles, interval));
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        var ticker = super.getTicker(level, state, type);
        if (level.isClientSide || ticker == null) return ticker;
        return (world, pos, current, entity) -> {
            // Keep the normal tick even between operations for recipe loading and refresh.
            int count = operations(world.getGameTime(), Config.tickRate);
            ticker.tick(world, pos, current, entity);
            for (int i = 1; i < count && !entity.isRemoved(); i++) {
                ticker.tick(world, pos, current, entity);
            }
        };
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("block_gen.tooltip", modifier * cycles).withStyle(ChatFormatting.GOLD));
    }
}
