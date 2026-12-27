package dev.cobblegenallthemodium;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import static dev.cobblegenallthemodium.PreviousTierCondition.BUFFER;

// Store the quantity separately. Every stack exposed to Minecraft remains legal.
final class BulkOutput implements IItemHandler {
    ItemStack sample = ItemStack.EMPTY;
    int count;
    private final Runnable changed;

    BulkOutput(Runnable changed) { this.changed = changed; }

    int room(ItemStack item) {
        if (count > 0 && !ItemStack.isSameItemSameComponents(sample, item)) return 0;
        return Math.max(0, BUFFER.get() - count);
    }

    void add(ItemStack item, int amount) {
        if (count == 0) sample = item.copyWithCount(1);
        count += amount;
        changed.run();
    }

    @Override public int getSlots() { return 1; }
    @Override public ItemStack getStackInSlot(int slot) { return extractItem(slot, 64, true); }
    @Override public boolean isItemValid(int slot, ItemStack stack) { return false; }
    @Override public int getSlotLimit(int slot) { return 64; }
    @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }

    @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (slot != 0 || count == 0 || amount <= 0) return ItemStack.EMPTY;
        int n = Math.min(Math.min(count, amount), sample.getMaxStackSize());
        var stack = sample.copyWithCount(n);
        if (!simulate) {
            count -= n;
            if (count == 0) sample = ItemStack.EMPTY;
            changed.run();
        }
        return stack;
    }
}
