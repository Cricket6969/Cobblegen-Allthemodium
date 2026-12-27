package dev.cobblegenallthemodium;

import static dev.cobblegenallthemodium.MachineMenu.*;

import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = CobblegenAllthemodium.ID, value = Dist.CLIENT)
public final class MachineScreen extends AbstractContainerScreen<MachineMenu> {
    private static final int TEXT = 0xffeff2ff, DIM = 0xffb0bad1, CYAN = 0xff59e7dc, GOLD = 0xffffc461;
    private static final String[] STATES = {"Running", "Redstone off", "No recipe", "Check output", "No power", "Needs fluid"};
    private final Button[] sides = new Button[6];
    private Button redstone, recover;
    private EditBox input;
    private PowerSlider slider;
    private boolean draggingPower;
    private int lastLimit = -1;

    @SubscribeEvent public static void register(RegisterMenuScreensEvent event) {
        event.register(CobblegenAllthemodium.MENU.get(), MachineScreen::new);
    }

    @SubscribeEvent public static void registerRenderer(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(CobblegenAllthemodium.MACHINE.get(), CoreRenderer::new);
    }

    public MachineScreen(MachineMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = menu.source ? 220 : 310;
        imageHeight = menu.source ? 184 : 220;
    }

    private int v(int key) { return menu.value(key); }
    private static String num(int n) { return String.format(Locale.US, "%,d", n); }
    private void send(int n) {
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, n);
    }
    private Button button(int x, int y, int width, String label, Runnable action) {
        return addRenderableWidget(Button.builder(Component.literal(label), b -> action.run())
                .bounds(leftPos + x, topPos + y, width, 16).build());
    }

    @Override protected void init() {
        super.init();
        lastLimit = -1;
        draggingPower = false;
        int x = menu.source ? 12 : 182, w = imageWidth - x - 10;
        slider = addRenderableWidget(new PowerSlider(leftPos + x, topPos + 45, w));
        input = addRenderableWidget(new EditBox(font, leftPos + x + 1, topPos + 66, w - 39, 15, Component.literal("FE/t")));
        input.setMaxLength(10);
        input.setFilter(s -> s.matches("[0-9]*"));
        button(x + w - 35, 65, 35, "Set", this::apply);
        int[] values = {0, 6250, 25000, 100000, 400000, 1600000, 6400000, 25600000, 102400000};
        String[] names = {"Off", "6250", "25k", "100k", "400k", "1.6M", "6.4M", "25.6M", "Max"};
        for (int i = 0; i < values.length; i++) {
            int index = i;
            int width = (w + 2) / 3;
            button(x + width * (i % 3), 86 + 18 * (i / 3), width - 2, names[i],
                    () -> send(index == 8 ? v(MAX) : values[index]));
        }
        redstone = button(x, menu.source ? 157 : 193, w, "", () -> send(MODE));
        if (!menu.source) {
            button(55, 105, 66, "Take stack", () -> send(TAKE));
            recover = button(55, 87, 66, "Recover", () -> send(RECOVER));
            for (int i = 0; i < sides.length; i++) {
                int index = i;
                sides[i] = button(x + i * 20, 171, 18, "", () -> send(SIDE - index));
                sides[i].setTooltip(Tooltip.create(Component.literal("Toggle output: " + MachineEntity.SIDES[i].getName())));
            }
        }
        updateControls();
    }

    private void apply() {
        if (!input.getValue().isBlank()) {
            int amount = (int) Math.min(v(MAX), Long.parseLong(input.getValue()));
            send(amount);
            input.setValue(String.valueOf(amount));
        }
        setFocused(null);
    }

    // AbstractContainerScreen handles inventory drags itself. Capture a press
    // on the power control until release, even if the pointer leaves its track.
    @Override public boolean mouseClicked(double x, double y, int button) {
        if (button == 0 && slider.isMouseOver(x, y)) {
            draggingPower = true;
            setFocused(slider);
            return slider.mouseClicked(x, y, button);
        }
        return super.mouseClicked(x, y, button);
    }

    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (draggingPower && button == 0) return slider.mouseDragged(x, y, button, dx, dy);
        return super.mouseDragged(x, y, button, dx, dy);
    }

    @Override public boolean mouseReleased(double x, double y, int button) {
        if (draggingPower && button == 0) {
            draggingPower = false;
            slider.mouseReleased(x, y, button);
            send(slider.amount());
            return true;
        }
        return super.mouseReleased(x, y, button);
    }

    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (input.isFocused() && key != 256) {
            if (key == 257 || key == 335) apply();
            else input.keyPressed(key, scan, mods);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override protected void containerTick() {
        super.containerTick();
        updateControls();
    }

    private void updateControls() {
        if (!draggingPower && v(LIMIT) != lastLimit) {
            lastLimit = v(LIMIT);
            input.setValue(String.valueOf(lastLimit));
            slider.sync(lastLimit);
        }
        if (!menu.source) {
            recover.visible = v(SURPLUS) >= 1000;
            if (recover.visible) recover.setTooltip(Tooltip.create(Component.literal(
                    "Put empty buckets in the slots to recover old tank contents (" + num(v(SURPLUS)) + " mB).")));
        }
        redstone.setMessage(Component.literal(switch (v(REDSTONE)) {
            case 1 -> "Needs signal";
            case 2 -> "No signal";
            default -> "Always on";
        }));
        if (!menu.source) for (int i = 0; i < sides.length; i++) {
            sides[i].setMessage(Component.literal("UDNSWE".substring(i, i + 1)));
            sides[i].setFGColor((v(MASK) & (1 << i)) != 0 ? CYAN : 0xff84848e);
        }
    }

    private final class PowerSlider extends AbstractSliderButton {
        PowerSlider(int x, int y, int w) { super(x, y, w, 16, Component.empty(), 0); }
        private int amount() { return (int) Math.round(Math.expm1(value * Math.log1p(v(MAX)))); }
        void sync(int amount) {
            value = Math.log1p(amount) / Math.log1p(Math.max(1, v(MAX)));
            updateMessage();
        }
        @Override protected void updateMessage() { setMessage(Component.literal(num(amount()))); }
        @Override protected void applyValue() {
            input.setValue(String.valueOf(amount()));
            if (!draggingPower) send(amount());
        }
    }

    @Override protected void renderBg(GuiGraphics g, float partialTick, int mx, int my) {
        int x = leftPos, y = topPos, w = imageWidth, h = imageHeight;
        g.fill(x, y, x + w, y + h, 0xff777599);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xff181d30);
        g.fill(x + 1, y + 1, x + w - 1, y + 3, menu.source ? GOLD : CYAN);
        if (!menu.source) {
            g.fill(x + 175, y + 23, x + 176, y + h - 8, 0xff464561);
            for (var s : menu.slots) {
                g.fill(x+s.x-1, y+s.y-1, x+s.x+17, y+s.y+17, 0xff49506c);
                g.fill(x+s.x, y+s.y, x+s.x+16, y+s.y+16, 0xff101322);
            }
        }
    }

    private void line(GuiGraphics g, String text, int x, int y, int color) {
        g.drawString(font, text, x, y, color, false);
    }
    private void meter(GuiGraphics g, int y, int amount, int max, int color) {
        g.fill(10, y, 170, y + 4, 0xff080c16);
        g.fill(10, y, 10 + (int)(160L * Math.min(amount, max) / Math.max(1, max)), y + 4, color);
    }
    @Override protected void renderLabels(GuiGraphics g, int mx, int my) {
        line(g, title.getString(), 10, 10, TEXT);
        if (menu.source) {
            line(g, "Output limit  /  FE per tick", 12, 29, GOLD);
            line(g, "Delivered: " + num(v(USED)) + " FE/t", 12, 143, CYAN);
            return;
        }
        line(g, "Power limit  /  FE/t", 182, 29, GOLD);
        line(g, "Using " + num(v(USED)), 182, 143, GOLD);
        line(g, "Auto-output sides", 182, 159, DIM);
        var item = new ItemStack(Item.byId(v(ITEM)));
        if (!item.isEmpty()) {
            g.renderItem(item, 10, 24);
            line(g, font.plainSubstrByWidth(item.getHoverName().getString(), 133), 31, 24, TEXT);
        }
        line(g, num(v(RATE)) + "/s", 31, 36, CYAN);
        String status = STATES[v(STATUS)];
        line(g, status, 170 - font.width(status), 36, DIM);
        line(g, "Input  " + num(v(RECEIVED)) + " FE/t", 10, 50, GOLD);
        meter(g, 60, v(RECEIVED), v(LIMIT), GOLD);
        line(g, "Buffer  " + num(v(COUNT)) + " / " + num(v(SIZE)), 10, 69, CYAN);
        meter(g, 79, v(COUNT), v(SIZE), CYAN);
        line(g, "Buckets", 10, 92, DIM);
        line(g, "Modifier", 127, 92, DIM);
    }

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        renderTooltip(g, mx, my);
    }
}
