package dev.cobblegenallthemodium;

import static dev.cobblegenallthemodium.CobblegenAllthemodium.*;
import static dev.cobblegenallthemodium.PreviousTierCondition.*;

import cy.jdkdigital.cobblegengalore.CobbleGenGalore;
import cy.jdkdigital.cobblegengalore.common.recipe.BlockGenRecipe;
import cy.jdkdigital.cobblegengalore.util.RecipeHelper;
import net.minecraft.core.*;
import net.minecraft.core.component.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.ItemHandlerHelper;

public final class MachineEntity extends BlockEntity implements MenuProvider, IEnergyStorage {
    static final Direction[] SIDES = {Direction.UP, Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
    static final int METER_MAX = 1_000_000_000;
    final MachineBlock.Kind kind;
    final EnergyHistory history;
    final BulkOutput output = new BulkOutput(this::setChanged);
    final InputTanks fluids = new InputTanks(this::inputsChanged);
    final SimpleContainer modifier = new SimpleContainer(1);
    int limit, redstone, sideMask = 63;
    int energy, received, used, rate, status;
    private int demand, accepted;
    ItemStack product = ItemStack.EMPTY;
    private double fraction;
    private long budgetTick = Long.MIN_VALUE;
    private int transferred;
    private final int[] recent = new int[20];
    private int cursor;

    public MachineEntity(BlockPos pos, BlockState state) {
        super(MACHINE.get(), pos, state);
        kind = ((MachineBlock) state.getBlock()).kind();
        history = kind.meter() ? new EnergyHistory() : null;
        limit = switch (kind) {
            case SOURCE -> 100000;
            case SINK -> METER_MAX;
            case GENERATOR -> Math.min(DEFAULT_LIMIT.get(), MAX_POWER.get());
        };
        modifier.addListener(container -> inputsChanged());
    }

    private void inputsChanged() {
        demand = 0;
        setChanged();
    }

    boolean access(Player player) {
        return !isRemoved() && (!kind.meter() || player.isCreative()) && player.level() == level
                && level.getBlockEntity(worldPosition) == this && player.canInteractWithBlock(worldPosition, 4);
    }

    @Override public Component getDisplayName() { return getBlockState().getBlock().getName(); }
    @Override public MachineMenu createMenu(int id, Inventory inv, Player player) {
        return access(player) ? new MachineMenu(id, inv, this) : null;
    }

    private boolean enabled() {
        return redstone == 0 || level.hasNeighborSignal(worldPosition) == (redstone == 1);
    }

    // One /tick budget shared by every face, including cable pulls and active pushes.
    private int available() {
        if (level == null || level.isClientSide) return 0;
        if (budgetTick != level.getGameTime()) {
            // Close the previous budget only once, including pulls after supply().
            if (kind.meter() && budgetTick != Long.MIN_VALUE) {
                history.record(transferred);
                used = transferred;
            }
            budgetTick = level.getGameTime();
            transferred = 0;
        }
        return enabled() ? Math.max(0, limit - transferred) : 0;
    }

    @Override public boolean canExtract() { return kind == MachineBlock.Kind.SOURCE; }
    @Override public boolean canReceive() { return !canExtract(); }
    @Override public int getMaxEnergyStored() { return kind.meter() ? limit : Math.max(energy, Math.min(demand, limit)); }
    @Override public int getEnergyStored() { return canExtract() ? available() : energy; }
    @Override public int extractEnergy(int amount, boolean simulate) {
        if (!canExtract() || amount <= 0) return 0;
        int n = Math.min(amount, available());
        if (!simulate) transferred += n;
        return n;
    }
    @Override public int receiveEnergy(int amount, boolean simulate) {
        if (!canReceive() || amount <= 0) return 0;
        if (kind == MachineBlock.Kind.SINK) {
            // A load with no buffer. Simulations must not spend any of the tick budget.
            int n = Math.min(amount, available());
            if (!simulate) transferred += n;
            return n;
        }
        if (output.count >= BUFFER.get()) return 0;
        // Request only the next productive tick. Energy already in flight (including
        // old saves) is spent first and never refilled as a standing reserve.
        int n = Math.min(amount, Math.min(available(), getMaxEnergyStored() - energy));
        if (!simulate && n > 0) {
            transferred += n;
            accepted += n;
            energy += n;
            setChanged();
        }
        return n;
    }

    private void supply() {
        for (var side : SIDES) {
            int remaining = available();
            if (remaining == 0) break;
            var target = worldPosition.relative(side);
            if (!level.hasChunkAt(target)) continue;
            var sink = level.getCapability(Capabilities.EnergyStorage.BLOCK, target, side.getOpposite());
            if (sink != null && sink.canReceive()) transferred += sink.receiveEnergy(remaining, false);
        }
    }

    void tick() {
        if (kind.meter()) {
            if (canExtract()) supply();
            else available(); // Finish the previous sample even on idle ticks.
            updateStage();
            return;
        }
        used = 0;
        received = accepted;
        accepted = 0;
        demand = 0;
        int made = 0;
        if (enabled()) {
            made = generate();
            eject();
        } else status = 1;
        rate += made - recent[cursor];
        recent[cursor] = made;
        cursor = (cursor + 1) % recent.length;
        updateStage();
    }

    private void updateStage() {
        if (level.getGameTime() % 10 != 0) return;
        int stage = used == 0 ? 0 : used < 100000 ? 1 : used < 1600000 ? 2 : used < 25600000 ? 3 : 4;
        var state = getBlockState();
        if (state.getValue(MachineBlock.STAGE) != stage)
            level.setBlock(worldPosition, state.setValue(MachineBlock.STAGE, stage), Block.UPDATE_CLIENTS);
    }

    private void eject() {
        // Bound work even for handlers that accept a single item at a time.
        int attempts = 128;
        for (int i = 0; i < SIDES.length && output.count > 0 && attempts > 0; i++) {
            if ((sideMask & (1 << i)) == 0) continue;
            var target = worldPosition.relative(SIDES[i]);
            if (!level.hasChunkAt(target)) continue;
            var dest = level.getCapability(Capabilities.ItemHandler.BLOCK, target, SIDES[i].getOpposite());
            if (dest == null || dest == output) continue;
            while (attempts > 0 && output.count > 0) {
                attempts--;
                var stack = output.getStackInSlot(0);
                int initial = stack.getCount();
                var remaining = ItemHandlerHelper.insertItem(dest, stack, false);
                int moved = initial - remaining.getCount();
                if (moved <= 0) break;
                output.extractItem(0, moved, false);
                if (!remaining.isEmpty()) break;
            }
        }
    }

    private record Input(BlockState state, Direction side, int tank) {}

    private Input input(int tank, Direction side) {
        if (!fluids.getItem(tank).isEmpty()) {
            var fluid = fluids.getFluidInTank(tank).getFluid();
            return new Input(fluid.defaultFluidState().createLegacyBlock(), null, tank);
        }
        return new Input(RecipeHelper.getStateAtPos(level, worldPosition, side), side, -1);
    }

    private int consume(Input input, int requested, boolean simulate) {
        if (input.tank >= 0) {
            if (requested <= 0 || fluids.getFluidInTank(input.tank).isEmpty()) return 0;
            if (!simulate) fluids.setItem(input.tank, new ItemStack(Items.BUCKET));
            return 1;
        }
        var pos = worldPosition.relative(input.side);
        var handler = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, input.side.getOpposite());
        if (handler != null) {
            if (handler.getTanks() == 0) return 0;
            var fluid = handler.getFluidInTank(0);
            int n = Math.min(requested, fluid.getAmount() / 1000);
            if (n == 0) return 0;
            var drained = handler.drain(fluid.copyWithAmount(n * 1000), FluidAction.SIMULATE);
            n = drained.getAmount() / 1000;
            if (simulate || n == 0) return n;
            return handler.drain(fluid.copyWithAmount(n * 1000), FluidAction.EXECUTE).getAmount() / 1000;
        }
        if (level.getBlockEntity(pos) != null || input.state.isAir() || input.state.getDestroySpeed(level, pos) < 0
                || (!input.state.getFluidState().isEmpty() && !input.state.getFluidState().isSource())) return 0;
        return RecipeHelper.consumeFluid(level, worldPosition, input.side, requested, simulate);
    }

    private BlockGenRecipe find(Input a, Input b, BlockState base) {
        BlockGenRecipe fallback = null;
        for (var holder : level.getRecipeManager().getAllRecipesFor(CobbleGenGalore.BLOCKGEN_RECIPE_TYPE.get())) {
            var recipe = holder.value();
            if (recipe.matches(a.state, b.state, base)) {
                if (!recipe.modifier.isAir()) return recipe;
                if (fallback == null) fallback = recipe;
            }
        }
        return fallback;
    }

    private int generate() {
        var slot = modifier.getItem(0);
        var base = slot.getItem() instanceof BlockItem block ? block.getBlock().defaultBlockState()
                : RecipeHelper.getStateAtPos(level, worldPosition, Direction.DOWN);
        Input a = input(0, Direction.NORTH), b = input(1, Direction.SOUTH);
        var recipe = find(a, b, base);
        if (recipe == null) {
            a = input(0, Direction.EAST);
            b = input(1, Direction.WEST);
            recipe = find(a, b, base);
        }
        if (recipe == null || recipe.result.isEmpty() || recipe.speed <= 0) {
            product = ItemStack.EMPTY;
            status = 2;
            fraction = 0;
            return 0;
        }
        if (!ItemStack.isSameItemSameComponents(product, recipe.result)) fraction = 0;
        product = recipe.result;
        int room = output.room(product);
        if (room == 0) { status = 3; return 0; }
        boolean reversed = (!recipe.left.isAir() && !a.state.is(recipe.left.getBlock()))
                || (!recipe.right.isAir() && !b.state.is(recipe.right.getBlock()));
        Input left = reversed ? b : a, right = reversed ? a : b;
        int possible = Math.min(room, (MAX_RATE.get() + 19) / 20);
        if (recipe.consumeLeft) possible = Math.min(possible, consume(left, possible, true));
        if (recipe.consumeRight && possible > 0) possible = Math.min(possible, consume(right, possible, true));
        if (possible == 0) { status = 5; return 0; }

        // Invert the production curve to avoid buying power for an entire batch
        // when only one bucket or a few free output slots remain.
        double factor = Math.min(product.getMaxStackSize(), 64.0 * recipe.speed * product.getCount()) / 64.0;
        double ratio = Math.min(MAX_RATE.get(), possible * 20) / (512 * factor);
        demand = Math.min(limit, (int) Math.ceil(BASE_POWER.get() * ratio * ratio));
        int power = Math.min(energy, demand);
        if (power <= 0) { status = 4; return 0; }
        double perTick = Math.min(MAX_RATE.get(), 512 * Math.sqrt((double) power / BASE_POWER.get()) * factor) / 20;
        int wanted = (int) (perTick + fraction);
        int n = Math.min(wanted, possible);
        if (n > 0 && recipe.consumeLeft) n = consume(left, n, false);
        if (n > 0 && recipe.consumeRight) n = consume(right, n, false);
        if (wanted > 0 && n == 0) { status = 5; return 0; }
        fraction = n == wanted ? perTick + fraction - wanted : 0;
        used = n == wanted ? power : (int) Math.ceil((double) power * n / wanted);
        energy -= used;
        if (n > 0) output.add(product, n);
        if (n > 0 && (recipe.consumeLeft || recipe.consumeRight || output.room(product) == 0)) demand = 0;
        status = 0;
        setChanged();
        return n;
    }

    private CompoundTag writeMachine(HolderLookup.Provider access) {
        var tag = new CompoundTag();
        tag.putInt("Limit", limit);
        tag.putInt("Mode", redstone);
        tag.putInt("Sides", sideMask);
        tag.putInt("Energy", energy);
        tag.putInt("Count", output.count);
        tag.put("Sample", output.sample.saveOptional(access));
        tag.put("Modifier", modifier.getItem(0).saveOptional(access));
        fluids.save(tag, access);
        return tag;
    }

    private void readMachine(CompoundTag tag, HolderLookup.Provider access) {
        if (!tag.contains("Limit")) return;
        limit = Math.clamp(tag.getInt("Limit"), 0, kind.meter() ? METER_MAX : MAX_POWER.get());
        redstone = Math.clamp(tag.getInt("Mode"), 0, 2);
        sideMask = tag.getInt("Sides") & 63;
        energy = kind.meter() ? 0 : Math.max(0, tag.getInt("Energy"));
        output.sample = ItemStack.parseOptional(access, tag.getCompound("Sample"));
        output.count = output.sample.isEmpty() ? 0 : Math.max(0, tag.getInt("Count"));
        modifier.setItem(0, ItemStack.parseOptional(access, tag.getCompound("Modifier")));
        fluids.load(tag, access);
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider access) {
        super.saveAdditional(tag, access);
        tag.put("Machine", writeMachine(access));
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider access) {
        super.loadAdditional(tag, access);
        readMachine(tag.getCompound("Machine"), access);
    }

    @Override protected void collectImplicitComponents(DataComponentMap.Builder builder) {
        super.collectImplicitComponents(builder);
        if (!kind.meter() && level != null) builder.set(DataComponents.CUSTOM_DATA, CustomData.of(writeMachine(level.registryAccess())));
    }

    @Override protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        var data = input.get(DataComponents.CUSTOM_DATA);
        if (!kind.meter() && data != null && level != null) readMachine(data.copyTag(), level.registryAccess());
    }
}
