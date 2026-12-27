package dev.cobblegenallthemodium;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

// A filled bucket IS the input. Pipes may refill an empty bucket, never create one.
final class InputTanks extends SimpleContainer implements IFluidHandler {
    private final FluidTank[] legacy = {new FluidTank(64000), new FluidTank(64000)};

    InputTanks(Runnable changed) {
        super(2);
        addListener(container -> changed.run());
    }

    static boolean accepts(ItemStack stack) {
        return stack.is(Items.BUCKET) || (stack.getItem() instanceof BucketItem bucket
                && !(bucket instanceof MobBucketItem) && bucket.content.getBucket() == bucket);
    }

    @Override public int getMaxStackSize() { return 1; }
    @Override public int getTanks() { return 2; }
    @Override public int getTankCapacity(int slot) { return 1000; }
    @Override public FluidStack getFluidInTank(int slot) {
        var item = getItem(slot);
        if (item.isEmpty() || item.is(Items.BUCKET)) return FluidStack.EMPTY;
        return FluidUtil.getFluidContained(item).orElse(FluidStack.EMPTY);
    }

    private static ItemStack bucket(FluidStack fluid) {
        if (fluid.getAmount() < 1000) return ItemStack.EMPTY;
        var stack = FluidUtil.getFilledBucket(fluid.copyWithAmount(1000));
        if (!accepts(stack)) return ItemStack.EMPTY;
        var contained = FluidUtil.getFluidContained(stack).orElse(FluidStack.EMPTY);
        return FluidStack.isSameFluidSameComponents(contained, fluid) ? stack : ItemStack.EMPTY;
    }

    @Override public boolean isFluidValid(int slot, FluidStack fluid) {
        return !fluid.isEmpty() && !bucket(fluid.copyWithAmount(1000)).isEmpty();
    }

    @Override public int fill(FluidStack fluid, FluidAction action) {
        var filled = bucket(fluid);
        if (filled.isEmpty()) return 0;
        for (int i = 0; i < 2; i++) {
            if (!getItem(i).is(Items.BUCKET)) continue;
            if (action.execute()) setItem(i, filled);
            return 1000;
        }
        return 0;
    }

    @Override public FluidStack drain(FluidStack resource, FluidAction action) {
        if (resource.getAmount() < 1000) return FluidStack.EMPTY;
        for (int i = 0; i < 2; i++) {
            var fluid = getFluidInTank(i);
            if (FluidStack.isSameFluidSameComponents(fluid, resource)) {
                if (action.execute()) setItem(i, new ItemStack(Items.BUCKET));
                return fluid;
            }
        }
        return FluidStack.EMPTY;
    }

    @Override public FluidStack drain(int amount, FluidAction action) {
        if (amount < 1000) return FluidStack.EMPTY;
        var first = getFluidInTank(0);
        return drain(first.isEmpty() ? getFluidInTank(1) : first, action);
    }

    // The old two 64-bucket tanks are read only for migration. Never discard surplus.
    void load(CompoundTag tag, HolderLookup.Provider access) {
        boolean migrate = !tag.contains("Bucket0");
        for (int i = 0; i < 2; i++) {
            legacy[i].readFromNBT(access, tag.getCompound("Tank" + i));
            setItem(i, ItemStack.parseOptional(access, tag.getCompound("Bucket" + i)));
        }
        if (migrate) {
            for (int i = 0; i < 2; i++) recover(i, legacy[i]);
            for (int i = 0; i < 2; i++) if (getItem(i).isEmpty()) recover(i, legacy[1 - i]);
        }
    }

    private void recover(int slot, FluidTank tank) {
        var filled = bucket(tank.getFluid());
        if (!filled.isEmpty()) {
            tank.drain(1000, FluidAction.EXECUTE);
            setItem(slot, filled);
        }
    }

    int surplus() { return legacy[0].getFluidAmount() + legacy[1].getFluidAmount(); }

    void recoverSurplus() {
        for (int i = 0; i < 2; i++) {
            if (!getItem(i).is(Items.BUCKET)) continue;
            for (var tank : legacy) {
                recover(i, tank);
                if (!getItem(i).is(Items.BUCKET)) break;
            }
        }
    }

    void save(CompoundTag tag, HolderLookup.Provider access) {
        for (int i = 0; i < 2; i++) {
            tag.put("Bucket" + i, getItem(i).saveOptional(access));
            if (!legacy[i].isEmpty()) tag.put("Tank" + i, legacy[i].writeToNBT(access, new CompoundTag()));
        }
    }
}
