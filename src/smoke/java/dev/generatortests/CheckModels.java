package dev.generatortests;

import static dev.cobblegenallthemodium.CobblegenAllthemodium.*;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import dev.cobblegenallthemodium.MachineMenu;
import dev.cobblegenallthemodium.MachineBlock.Kind;
import dev.cobblegenallthemodium.MachineScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Items;
import net.minecraft.client.gui.components.AbstractSliderButton;

@EventBusSubscriber(modid = "generatortests", value = Dist.CLIENT)
public class CheckModels {
    private static int frame;
    @SubscribeEvent
    public static void onRender(ScreenEvent.Render.Post event) {
        Minecraft client = Minecraft.getInstance();
        if (client.getOverlay() != null || client.screen == null || frame >= 3) return;
        var models = client.getModelManager();
        var renderer = client.getItemRenderer();
        var icon = renderer.getModel(TAB.get().getIconItem(), null, null, 0);
        if (!icon.getParticleIcon().contents().name().toString().equals(ID + ":item/tab_icon")
                || icon == renderer.getModel(CORE.get().getDefaultInstance(), null, null, 0)
                || !TAB.get().getDisplayName().getString().equals("Cobblegen Allthemodium")) {
            throw new AssertionError("Creative tab icon, core or title mismatch");
        }
        int speed = 128;
        for (var entry : List.of(ALLTHEMODIUM, VIBRANIUM, UNOBTAINIUM)) {
            var stack = new ItemStack(entry.get());
            var lines = new ArrayList<Component>();
            stack.getItem().appendHoverText(stack, Item.TooltipContext.EMPTY, lines, TooltipFlag.NORMAL);
            var expected = Component.translatable("block_gen.tooltip", speed).withStyle(ChatFormatting.GOLD);
            if (!lines.equals(List.of(expected))) {
                throw new AssertionError("Unexpected tooltip for " + entry.getId() + ": " + lines);
            }
            System.out.println(entry.getId() + " " + expected.getString());
            speed *= 2;
            var block = client.getBlockRenderer().getBlockModel(entry.get().defaultBlockState());
            var item = models.getModel(new ModelResourceLocation(entry.getId(), "inventory"));
            for (var model : List.of(block, item)) {
                if (model == models.getMissingModel() || !model.getParticleIcon().contents().name().getNamespace().equals("allthemodium")) {
                    throw new AssertionError("Missing model or metal texture for " + entry.getId());
                }
            }
        }
        for (var entry : List.of(SINGULARITY, SOURCE, SINK)) {
            for (var state : entry.get().getStateDefinition().getPossibleStates()) {
                if (client.getBlockRenderer().getBlockModel(state) == models.getMissingModel())
                    throw new AssertionError("Missing machine state " + state);
            }
        }
        for (String id : List.of("generator_core", "singularity_generator", "creative_energy_source", "creative_energy_sink")) {
            var name = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ID, id);
            if (models.getModel(new ModelResourceLocation(name, "inventory")) == models.getMissingModel())
                throw new AssertionError("Missing inventory model " + name);
        }
        if (net.minecraft.client.gui.screens.MenuScreens.getScreenFactory(MENU.get()).isEmpty())
            throw new AssertionError("Missing machine screen registration");
        Kind kind = Kind.values()[frame++];
        boolean sink = kind == Kind.SINK;
        {
            var inv = new Inventory(null);
            var menu = new MachineMenu(1, inv, kind);
            int[] values = {100000, kind.meter() ? 1000000000 : 102400000, 100000, 100000, 0,
                    423650, 1048576, 2048, Item.getId(Items.BLACKSTONE), 0, 0, 63};
            if (!kind.meter()) {
                menu.getSlot(0).set(new ItemStack(Items.BLACKSTONE));
                menu.getSlot(1).set(new ItemStack(Items.LAVA_BUCKET));
                menu.getSlot(2).set(new ItemStack(Items.LAVA_BUCKET));
            }
            for (int i = 0; i < values.length; i++) {
                menu.setData(i * 2, (short) values[i]);
                menu.setData(i * 2 + 1, (short) (values[i] >>> 16));
            }
            var screen = new MachineScreen(menu, inv, (sink ? SINK : kind.meter() ? SOURCE : SINGULARITY).get().getName());
            var graphics = event.getGuiGraphics();
            screen.init(client, graphics.guiWidth(), graphics.guiHeight());
            // This preview shares a framebuffer with the title screen.
            graphics.flush();
            com.mojang.blaze3d.systems.RenderSystem.clear(256, Minecraft.ON_OSX);
            screen.render(graphics, -1, -1, 0);
            graphics.flush();
            try (var image = net.minecraft.client.Screenshot.takeScreenshot(client.getMainRenderTarget())) {
                image.writeToFile(new java.io.File("../" + (sink ? "sink" : kind.meter() ? "source" : "singularity") + ".png"));
            } catch (java.io.IOException e) { throw new RuntimeException(e); }
            java.util.function.Consumer<String> press = label -> screen.children().stream()
                    .filter(net.minecraft.client.gui.components.Button.class::isInstance)
                    .map(net.minecraft.client.gui.components.Button.class::cast)
                    .filter(b -> b.active && b.getMessage().getString().equals(label))
                    .findFirst().orElseThrow().onPress();
            if (sink) press.accept("Energy Input");
            var slider = (AbstractSliderButton) screen.children().stream().filter(AbstractSliderButton.class::isInstance)
                    .findFirst().orElseThrow();
            int x = slider.getX(), y = slider.getY() + 6, w = slider.getWidth();
            screen.mouseClicked(x + 4, y, 0);
            String start = slider.getMessage().getString();
            screen.mouseDragged(x + w / 2, y + 24, 0, w / 2 - 4, 24);
            String mid = slider.getMessage().getString();
            screen.mouseDragged(x + w + 5, y, 0, w / 2 + 5, -24);
            screen.mouseReleased(x + w + 5, y, 0);
            String end = slider.getMessage().getString();
            if (!start.equals("0") || start.equals(mid) || mid.equals(end)
                    || !end.equals(kind.meter() ? "1,000,000,000" : "102,400,000"))
                throw new AssertionError("Slider failed: " + start + ", " + mid + ", " + end);
            if (kind.meter()) {
                press.accept("Statistics");
                press.accept("5 min");
                press.accept("10s");
                int[] stats = {200, 50000, 0, 100000};
                for (int i = 0; i < 54; i++) {
                    int n = i < 4 ? stats[i] : (i - 4) * 2000;
                    int slot = (MachineMenu.SAMPLES + i) * 2;
                    menu.setData(slot, (short) n);
                    menu.setData(slot + 1, (short) (n >>> 16));
                }
                com.mojang.blaze3d.systems.RenderSystem.clear(256, Minecraft.ON_OSX);
                screen.render(graphics, -1, -1, 0);
                graphics.flush();
                try (var image = net.minecraft.client.Screenshot.takeScreenshot(client.getMainRenderTarget())) {
                    image.writeToFile(new java.io.File(sink ? "../sink-statistics.png" : "../statistics.png"));
                } catch (java.io.IOException e) { throw new RuntimeException(e); }
                press.accept("Reset Statistics");
                press.accept(sink ? "Energy Input" : "Energy Output");
            }
            System.out.println("Slider drag: " + start + " -> " + mid + " -> " + end);
        }
        if (!sink) return;
        System.out.println("Generator client models passed");
        client.stop();
    }
}
