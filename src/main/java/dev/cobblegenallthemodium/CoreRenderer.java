package dev.cobblegenallthemodium;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

final class CoreRenderer implements BlockEntityRenderer<MachineEntity> {
    private final ItemRenderer renderer;
    private final ItemStack core = new ItemStack(CobblegenAllthemodium.CORE.get());

    CoreRenderer(BlockEntityRendererProvider.Context context) { renderer = context.getItemRenderer(); }

    @Override public void render(MachineEntity machine, float partial, PoseStack pose, MultiBufferSource buffers,
                                 int light, int overlay) {
        if (machine.kind.meter() || machine.getLevel() == null) return;
        int stage = machine.getBlockState().getValue(MachineBlock.STAGE);
        float time = machine.getLevel().getGameTime() % 3600 + partial;
        pose.pushPose();
        pose.translate(0.5, 0.5 + 0.007 * stage * Math.sin(time * Math.PI / 20), 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(time * stage * 1.5f));
        pose.scale(0.62f, 0.62f, 0.62f);
        renderer.renderStatic(core, ItemDisplayContext.NONE, light, overlay, pose, buffers, machine.getLevel(), 0);
        pose.popPose();
    }
}
