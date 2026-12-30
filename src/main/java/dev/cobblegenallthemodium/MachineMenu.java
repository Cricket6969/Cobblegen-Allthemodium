package dev.cobblegenallthemodium;

import static dev.cobblegenallthemodium.PreviousTierCondition.*;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;

public final class MachineMenu extends AbstractContainerMenu {
    static final int MODE = -1, TAKE = -2, RECOVER = -3, SIDE = -10;
    static final int LIMIT = 0, MAX = 1, USED = 2, RECEIVED = 3, SURPLUS = 4, COUNT = 5, SIZE = 6, RATE = 7,
            ITEM = 8, STATUS = 9, REDSTONE = 10, MASK = 11, VALUES = 12;
    public static final int RESET = -20, CLOSE_STATS = -21, WINDOW = -100;
    public static final int SAMPLES = VALUES, MEAN = VALUES + 1, LOW = VALUES + 2, HIGH = VALUES + 3, GRAPH = VALUES + 4;
    private EnergyHistory.Summary stats;
    private int seconds;
    private long nextRefresh;
    static final int DEFAULT_SECONDS = 10;
    final boolean meter, sink;
    private final MachineEntity machine;
    private final ContainerData data;

    public MachineMenu(int id, Inventory inv, MachineBlock.Kind kind) { this(id, inv, null, kind); }
    MachineMenu(int id, Inventory inv, MachineEntity be) { this(id, inv, be, be.kind); }

    private MachineMenu(int id, Inventory inv, MachineEntity be, MachineBlock.Kind kind) {
        super(CobblegenAllthemodium.MENU.get(), id);
        machine = be;
        meter = kind.meter();
        sink = kind == MachineBlock.Kind.SINK;
        if (sink) seconds = DEFAULT_SECONDS;
        // Vanilla menu data packets use signed shorts. Split large FE and item counts.
        int slots = (meter ? GRAPH + EnergyHistory.COLUMNS : VALUES) * 2;
        data = be == null ? new SimpleContainerData(slots) : new ContainerData() {
            public int getCount() { return slots; }
            public void set(int index, int value) {}
            public int get(int index) { return (short) (read(index / 2) >>> (16 * (index % 2))); }
        };
        addDataSlots(data);
        if (meter) return;
        addSlot(new Slot(be == null ? new SimpleContainer(1) : be.modifier, 0, 141, 105) {
            @Override public boolean mayPlace(ItemStack stack) { return stack.getItem() instanceof BlockItem; }
            @Override public int getMaxStackSize() { return 1; }
        });
        var buckets = be == null ? new SimpleContainer(2) : be.fluids;
        for (int i = 0; i < 2; i++) {
            addSlot(new Slot(buckets, i, 11 + i * 22, 105) {
                @Override public boolean mayPlace(ItemStack stack) { return InputTanks.accepts(stack); }
                @Override public int getMaxStackSize() { return 1; }
            });
        }
        for (int row = 0; row < 4; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inv, (row == 3 ? 0 : (row + 1) * 9) + col, 10 + col * 18, 139 + row * 18 + (row == 3 ? 4 : 0)));
            }
        }
    }

    @Override public void broadcastChanges() {
        if (machine != null && seconds > 0) {
            long tick = machine.getLevel().getGameTime();
            if (tick >= nextRefresh) {
                stats = machine.history.summarize(seconds);
                nextRefresh = tick + 5;
            }
        }
        super.broadcastChanges();
    }

    private int read(int id) {
        if (id >= VALUES) {
            if (stats == null) return 0;
            return switch (id) {
                case SAMPLES -> stats.count();
                case MEAN -> stats.mean();
                case LOW -> stats.low();
                case HIGH -> stats.high();
                default -> stats.bars()[id - GRAPH];
            };
        }
        var be = machine;
        return switch (id) {
            case LIMIT -> be.limit;
            case MAX -> meter ? MachineEntity.METER_MAX : MAX_POWER.get();
            case USED -> be.used;
            case RECEIVED -> be.received;
            case SURPLUS -> be.fluids.surplus();
            case COUNT -> be.output.count;
            case SIZE -> BUFFER.get();
            case RATE -> be.rate;
            case ITEM -> Item.getId((be.output.count > 0 ? be.output.sample : be.product).getItem());
            case STATUS -> be.status;
            case REDSTONE -> be.redstone;
            case MASK -> be.sideMask;
            default -> 0;
        };
    }

    public int value(int id) { return (data.get(id * 2) & 65535) | (data.get(id * 2 + 1) << 16); }

    @Override public boolean stillValid(Player player) { return machine == null || machine.access(player); }

    @Override public boolean clickMenuButton(Player player, int action) {
        if (machine == null || !stillValid(player)) return false;
        if (meter && action == RESET) {
            machine.history.reset();
            nextRefresh = 0;
            return true;
        }
        if (meter && (action == CLOSE_STATS || (action < WINDOW && action >= WINDOW - EnergyHistory.SECONDS))) {
            seconds = action == CLOSE_STATS ? 0 : WINDOW - action;
            nextRefresh = 0;
            return true;
        }
        if (action >= 0) machine.limit = Math.min(read(MAX), action);
        else if (action == MODE) machine.redstone = (machine.redstone + 1) % 3;
        else if (!meter && action == RECOVER) machine.fluids.recoverSurplus();
        else if (!meter && action <= SIDE && action > SIDE - 6) machine.sideMask ^= 1 << (SIDE - action);
        else if (!meter && action == TAKE) {
            var stack = machine.output.getStackInSlot(0);
            int before = stack.getCount();
            if (before == 0) return false;
            player.getInventory().add(stack);
            machine.output.extractItem(0, before - stack.getCount(), false);
        } else return false;
        machine.setChanged();
        return true;
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (meter || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        var slot = slots.get(index);
        var stack = slot.getItem();
        var original = stack.copy();
        if (index < 3 ? !moveItemStackTo(stack, 3, slots.size(), true) : !moveItemStackTo(stack, 0, 3, false))
            return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return original;
    }
}
