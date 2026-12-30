package dev.cobblegenallthemodium;

import static dev.cobblegenallthemodium.CobblegenAllthemodium.*;

import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.core.BlockPos;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

public final class MachineBlock extends BaseEntityBlock {
    private static final MapCodec<MachineBlock> CODEC = simpleCodec(MachineBlock::new);
    static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 4);

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STAGE);
    }

    public enum Kind {
        GENERATOR, SOURCE, SINK;

        public boolean meter() { return this != GENERATOR; }
    }

    Kind kind() {
        return this == SOURCE.get() ? Kind.SOURCE : this == SINK.get() ? Kind.SINK : Kind.GENERATOR;
    }

    MachineBlock(Properties properties) { super(properties); }

    @Override protected MapCodec<MachineBlock> codec() { return CODEC; }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new MachineEntity(pos, state); }

    @Override public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        String key = switch (kind()) {
            case SOURCE -> "source";
            case SINK -> "sink";
            case GENERATOR -> "singularity";
        };
        lines.add(Component.translatable("tooltip.cobblegenallthemodium." + key).withStyle(ChatFormatting.GOLD));
        if (kind().meter()) {
            lines.add(Component.translatable("tooltip.cobblegenallthemodium.controls").withStyle(ChatFormatting.GRAY));
        }
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (kind().meter() && (context.getPlayer() == null || !context.getPlayer().isCreative())) return null;
        return super.getStateForPlacement(context);
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, MACHINE.get(), (world, pos, s, be) -> be.tick());
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof MachineEntity be && be.access(player)) {
            player.openMenu(be, buf -> buf.writeEnum(be.kind));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
