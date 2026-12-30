package dev.generatortests;

import static dev.cobblegenallthemodium.CobblegenAllthemodium.*;
import dev.cobblegenallthemodium.MachineEntity;
import dev.cobblegenallthemodium.MachineMenu;
import java.util.List;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(ID)
@PrefixGameTestTemplate(false)
public class MachineTests {
    private static final BlockPos POS = new BlockPos(3, 2, 2);

    private static MachineMenu menu(GameTestHelper h, BlockPos p, int power) {
        MachineEntity be = h.getBlockEntity(p);
        var player = h.makeMockPlayer(GameType.CREATIVE);
        player.setPos(h.absolutePos(p).getCenter());
        var menu = be.createMenu(1, player.getInventory(), player);
        h.assertTrue(menu != null && menu.clickMenuButton(player, power), "Power control failed");
        return menu;
    }

    private static MachineEntity setup(GameTestHelper h, int power) {
        h.setBlock(POS, SINGULARITY.get());
        h.setBlock(POS.below(), SOURCE.get());
        menu(h, POS.below(), power);
        var machine = menu(h, POS, 102400000);
        machine.getSlot(1).set(new ItemStack(Items.LAVA_BUCKET));
        machine.getSlot(2).set(new ItemStack(Items.WATER_BUCKET));
        return h.getBlockEntity(POS);
    }

    private static int stored(GameTestHelper h) {
        MachineEntity be = h.getBlockEntity(POS);
        return be.saveWithFullMetadata(h.getLevel().registryAccess()).getCompound("Machine").getInt("Count");
    }

    private static void measure(GameTestHelper h, int power, int expected) {
        var machine = setup(h, power);
        h.runAfterDelay(5, () -> {
            int before = stored(h);
            h.runAfterDelay(20, () -> {
                int made = stored(h) - before;
                System.out.println("Singularity at " + power + " FE/t produced " + made);
                h.assertTrue(Math.abs(made - expected) <= 1, "Expected " + expected + ", got " + made);
                h.assertTrue(machine.getEnergyStored() <= power && machine.getMaxEnergyStored() <= 102400000, "Excess reserve");
                var items = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(POS), Direction.NORTH);
                var stack = items.extractItem(0, 1000, false);
                h.assertTrue(stack.is(Items.COBBLESTONE) && stack.getCount() == 64, "Unsafe extraction");
                h.succeed();
            });
        });
    }

    @GameTest(template = "empty") public static void parity(GameTestHelper h) { measure(h, 6250, 512); }
    @GameTest(template = "empty") public static void midPower(GameTestHelper h) { measure(h, 100000, 2048); }
    @GameTest(template = "empty") public static void maximum(GameTestHelper h) { measure(h, 102400000, 65536); }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void fullStorage(GameTestHelper h) {
        var machine = setup(h, 102400000);
        h.runAfterDelay(330, () -> {
            h.assertTrue(stored(h) == 1048576, "Buffer capacity");
            h.assertTrue(machine.receiveEnergy(10000, true) == 0, "Full generator requested power");
            int energy = machine.getEnergyStored();
            h.runAfterDelay(10, () -> {
                h.assertTrue(stored(h) == 1048576 && machine.getEnergyStored() == energy, "Full machine still running");
                h.succeed();
            });
        });
    }

    @GameTest(template = "empty")
    public static void buckets(GameTestHelper h) {
        h.setBlock(POS, SINGULARITY.get());
        h.setBlock(POS.below(), SOURCE.get());
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absolutePos(POS).getCenter());
        MachineEntity be = h.getBlockEntity(POS);
        var menu = be.createMenu(1, player.getInventory(), player);
        menu.getSlot(0).set(new ItemStack(Items.BLACKSTONE));
        for (int i = 1; i <= 2; i++) {
            h.assertTrue(!menu.getSlot(i).mayPlace(new ItemStack(Items.STONE)) && menu.getSlot(i).getMaxStackSize() == 1, "Invalid bucket slot");
            menu.getSlot(3).set(new ItemStack(Items.LAVA_BUCKET));
            menu.quickMoveStack(player, 3);
            h.assertTrue(menu.getSlot(i).getItem().is(Items.LAVA_BUCKET), "Shift click did not fill both slots");
        }
        var tanks = h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, h.absolutePos(POS), Direction.UP);
        h.assertTrue(tanks.fill(new FluidStack(Fluids.LAVA, 1000), FluidAction.EXECUTE) == 0, "Accepted a third bucket");
        h.runAfterDelay(8, () -> {
            var items = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(POS), Direction.NORTH);
            h.assertTrue(items.getStackInSlot(0).is(Items.BLACKSTONE), "Two lava inputs did not produce blackstone");
            menu.quickMoveStack(player, 1);
            h.assertTrue(menu.getSlot(1).getItem().isEmpty() && menu.getSlot(2).getItem().is(Items.LAVA_BUCKET), "Buckets not independent");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void noIdleCharge(GameTestHelper h) {
        h.setBlock(POS, SINGULARITY.get());
        h.setBlock(POS.below(), SOURCE.get());
        menu(h, POS.below(), 102400000);
        MachineEntity be = h.getBlockEntity(POS);
        h.runAfterDelay(5, () -> {
            h.assertTrue(be.getEnergyStored() == 0 && be.receiveEnergy(1000000, true) == 0, "Charged with no recipe");
            var player = h.makeMockPlayer(GameType.CREATIVE);
            player.setPos(be.getBlockPos().getCenter());
            var gui = be.createMenu(1, player.getInventory(), player);
            gui.getSlot(1).set(new ItemStack(Items.LAVA_BUCKET));
            gui.getSlot(2).set(new ItemStack(Items.WATER_BUCKET));
            h.runAfterDelay(6, () -> {
                h.assertTrue(be.getMaxEnergyStored() == 100000 && stored(h) > 0, "Unsafe default draw");
                gui.getSlot(1).set(ItemStack.EMPTY);
                h.assertTrue(be.receiveEnergy(10000, true) == 0, "Still charging without bucket");
                h.succeed();
            });
        });
    }

    @GameTest(template = "empty")
    public static void demandMeter(GameTestHelper h) {
        h.setBlock(POS, SINGULARITY.get());
        var gui = menu(h, POS, 102400000);
        gui.getSlot(1).set(new ItemStack(Items.WATER_BUCKET));
        gui.getSlot(2).set(new ItemStack(Items.LAVA_BUCKET));
        MachineEntity be = h.getBlockEntity(POS);
        h.runAfterDelay(3, () -> {
            h.assertTrue(be.receiveEnergy(Integer.MAX_VALUE, true) == 102400000 && be.getEnergyStored() == 0,
                    "Simulation charged the machine");
            h.assertTrue(be.receiveEnergy(100000000, false) == 100000000
                    && be.receiveEnergy(100000000, false) == 2400000
                    && be.receiveEnergy(1, false) == 0, "Incorrect aggregate draw");
            h.runAfterDelay(1, () -> {
                h.assertTrue(be.getEnergyStored() == 0 && stored(h) == 3276, "One peak tick was not fully spent");
                h.runAfterDelay(3, () -> {
                    h.assertTrue(stored(h) == 3276, "Generated after FE stopped");
                    h.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty")
    public static void oldTanks(GameTestHelper h) {
        h.setBlock(POS, SINGULARITY.get());
        MachineEntity be = h.getBlockEntity(POS);
        var access = h.getLevel().registryAccess();
        var data = be.saveWithFullMetadata(access);
        var old = data.getCompound("Machine");
        old.remove("Bucket0");
        old.remove("Bucket1");
        var tank = new net.neoforged.neoforge.fluids.capability.templates.FluidTank(64000);
        tank.fill(new FluidStack(Fluids.LAVA, 3000), FluidAction.EXECUTE);
        old.put("Tank0", tank.writeToNBT(access, new net.minecraft.nbt.CompoundTag()));
        be.loadWithComponents(data, access);
        var gui = menu(h, POS, 0);
        h.assertTrue(gui.getSlot(1).getItem().is(Items.LAVA_BUCKET) && gui.getSlot(2).getItem().is(Items.LAVA_BUCKET), "Migration failed");
        gui.getSlot(2).set(new ItemStack(Items.BUCKET));
        menu(h, POS, -3);
        h.assertTrue(gui.getSlot(2).getItem().is(Items.LAVA_BUCKET), "Surplus lost");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void sinkBudget(GameTestHelper h) {
        h.setBlock(POS, SINK.get());
        MachineEntity sink = h.getBlockEntity(POS);
        var survival = h.makeMockPlayer(GameType.SURVIVAL);
        survival.setPos(sink.getBlockPos().getCenter());
        h.assertTrue(sink.createMenu(1, survival.getInventory(), survival) == null, "Survival accessed sink");
        var pos = h.absolutePos(POS);
        var level = h.getLevel();
        var top = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, Direction.UP);
        var west = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, Direction.WEST);
        h.assertTrue(level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP) == null
                && level.getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.UP) == null, "Sink inventory");
        h.assertTrue(top.canReceive() && !top.canExtract()
                && top.receiveEnergy(Integer.MAX_VALUE, true) == 1000000000, "Default load");
        h.assertTrue(west.receiveEnergy(900000000, false) == 900000000
                && top.receiveEnergy(200000000, false) == 100000000
                && west.receiveEnergy(1, false) == 0, "Sink shared budget");
        h.assertTrue(top.getEnergyStored() == 0 && top.extractEnergy(1000000000, false) == 0, "Sink stored energy");
        h.runAfterDelay(4, () -> {
            var gui = menu(h, POS, 123456);
            gui.broadcastChanges();
            int samples = gui.value(MachineMenu.SAMPLES);
            h.assertTrue(samples >= 3 && gui.value(MachineMenu.HIGH) == 1000000000
                    && gui.value(MachineMenu.LOW) == 0
                    && gui.value(MachineMenu.MEAN) == Math.round(1000000000.0 / samples), "Sink history");
            h.assertTrue(top.receiveEnergy(Integer.MAX_VALUE, false) == 123456, "Input limit");
            menu(h, POS, -1);
            h.runAfterDelay(2, () -> {
                h.assertTrue(top.receiveEnergy(1, false) == 0, "Redstone lock");
                h.succeed();
            });
        });
    }

    @GameTest(template = "empty")
    public static void sourceToSink(GameTestHelper h) {
        h.setBlock(POS, SINK.get());
        h.setBlock(POS.below(), SOURCE.get());
        var sink = menu(h, POS, 25000);
        var source = menu(h, POS.below(), 400000);
        h.runAfterDelay(8, () -> {
            var player = h.makeMockPlayer(GameType.CREATIVE);
            player.setPos(h.absolutePos(POS).getCenter());
            source.clickMenuButton(player, MachineMenu.WINDOW - 10);
            source.broadcastChanges();
            sink.broadcastChanges();
            h.assertTrue(sink.value(MachineMenu.HIGH) == 25000 && source.value(MachineMenu.HIGH) == 25000
                    && sink.value(MachineMenu.GRAPH + 49) == 25000, "Source and sink disagree");
            sink.clickMenuButton(player, MachineMenu.RESET);
            sink.broadcastChanges();
            h.assertTrue(sink.value(MachineMenu.SAMPLES) == 0, "Sink reset");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void statisticsWindows(GameTestHelper h) {
        var history = new dev.cobblegenallthemodium.EnergyHistory();
        history.record(123);
        for (int i = 0; i < 5980; i++) history.record(1000000000);
        for (int i = 0; i < 20; i++) history.record(i % 2 == 0 ? 0 : 500000000);
        var full = history.summarize(300);
        var last = history.summarize(1);
        h.assertTrue(full.count() == 6000 && full.mean() == 997500000 && full.high() == 1000000000
                && full.bars()[0] == 1000000000, "Five-minute wrap or overflow");
        h.assertTrue(last.mean() == 250000000 && last.low() == 0 && last.high() == 500000000
                && last.bars()[49] == 500000000, "One-second window");
        history.reset();
        history.record(555);
        var partial = history.summarize(17);
        h.assertTrue(partial.count() == 1 && partial.mean() == 555 && partial.low() == 555, "Partial window");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void statisticsTransfers(GameTestHelper h) {
        h.setBlock(POS, SOURCE.get());
        MachineEntity source = h.getBlockEntity(POS);
        var player = h.makeMockPlayer(GameType.CREATIVE);
        player.setPos(h.absolutePos(POS).getCenter());
        source.extractEnergy(90000, true);
        source.extractEnergy(70001, false);
        source.extractEnergy(123, false);
        h.runAfterDelay(4, () -> {
            var gui = source.createMenu(1, player.getInventory(), player);
            h.assertTrue(gui.clickMenuButton(player, MachineMenu.WINDOW - 17)
                    && !gui.clickMenuButton(player, MachineMenu.WINDOW - 301), "Window validation");
            gui.broadcastChanges();
            int samples = gui.value(MachineMenu.SAMPLES);
            h.assertTrue(samples >= 3 && gui.value(MachineMenu.HIGH) == 70124 && gui.value(MachineMenu.LOW) == 0
                    && gui.value(MachineMenu.MEAN) == Math.round(70124f / samples), "Closed-menu cable history");
            source.extractEnergy(50000, false);
            gui.clickMenuButton(player, MachineMenu.RESET);
            gui.broadcastChanges();
            h.assertTrue(gui.value(MachineMenu.SAMPLES) == 0 && source.extractEnergy(100000, true) == 50000,
                    "Reset changed power budget");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void statisticsPush(GameTestHelper h) {
        setup(h, 100000);
        h.runAfterDelay(8, () -> {
            MachineEntity source = h.getBlockEntity(POS.below());
            var player = h.makeMockPlayer(GameType.CREATIVE);
            player.setPos(source.getBlockPos().getCenter());
            var gui = source.createMenu(1, player.getInventory(), player);
            gui.clickMenuButton(player, MachineMenu.WINDOW - 10);
            gui.broadcastChanges();
            h.assertTrue(gui.value(MachineMenu.HIGH) == 100000 && gui.value(MachineMenu.MEAN) > 0,
                    "Direct energy delivery missing");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void sharedPowerBudget(GameTestHelper h) {
        h.setBlock(POS, SOURCE.get());
        menu(h, POS, 123456789);
        var pos = h.absolutePos(POS);
        var top = h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, pos, Direction.UP);
        var west = h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, pos, Direction.WEST);
        h.assertTrue(top.extractEnergy(Integer.MAX_VALUE, true) == 123456789, "Custom power");
        h.assertTrue(west.extractEnergy(123456780, false) == 123456780, "Power draw");
        h.assertTrue(top.extractEnergy(1000, false) == 9, "Duplicated budget");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void adjacentSources(GameTestHelper h) {
        h.setBlock(POS, SINGULARITY.get());
        h.setBlock(POS.below(), SOURCE.get());
        for (var side : new BlockPos[]{POS.north(), POS.south()}) {
            h.setBlock(side.below(), Blocks.GLASS);
            for (var dir : Direction.Plane.HORIZONTAL) {
                if (!side.relative(dir).equals(POS)) h.setBlock(side.relative(dir), Blocks.GLASS);
            }
        }
        h.setBlock(POS.north(), Blocks.WATER);
        h.setBlock(POS.south(), Blocks.LAVA);
        h.runAfterDelay(8, () -> {
            h.assertTrue(stored(h) > 0, "Adjacent recipe did not run");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void controls(GameTestHelper h) {
        setup(h, 0);
        h.setBlock(POS.above(), Blocks.BARREL);
        MachineEntity source = h.getBlockEntity(POS.below());
        var survival = h.makeMockPlayer(GameType.SURVIVAL);
        survival.setPos(h.absolutePos(POS.below()).getCenter());
        h.assertTrue(source.createMenu(1, survival.getInventory(), survival) == null, "Survival accessed test source");
        h.runAfterDelay(4, () -> {
            BarrelBlockEntity dest = h.getBlockEntity(POS.above());
            h.assertTrue(dest.isEmpty() && stored(h) == 0, "Produced without energy");
            menu(h, POS.below(), 400000);
            menu(h, POS, 25000);
            menu(h, POS, -1);
        });
        h.runAfterDelay(8, () -> {
            BarrelBlockEntity dest = h.getBlockEntity(POS.above());
            h.assertTrue(dest.isEmpty(), "Redstone lock failed");
            h.setBlock(POS.east(), Blocks.REDSTONE_BLOCK);
        });
        h.runAfterDelay(30, () -> {
            BarrelBlockEntity dest = h.getBlockEntity(POS.above());
            int n = dest.countItem(Items.COBBLESTONE);
            h.assertTrue(n >= 1024 && n <= 1150, "Wrong capped barrel output " + n);
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void carryAndConsume(GameTestHelper h) {
        var be = setup(h, 100000);
        menu(h, POS, 100000).getSlot(0).set(new ItemStack(Items.OBSIDIAN));
        h.runAfterDelay(8, () -> {
            var level = h.getLevel();
            var items = level.getCapability(Capabilities.ItemHandler.BLOCK, be.getBlockPos(), Direction.UP);
            h.assertTrue(items.getStackInSlot(0).is(Items.OBSIDIAN) && stored(h) == 1, "Consumed wrong amount");
            var drop = Block.getDrops(h.getBlockState(POS), level, be.getBlockPos(), be).getFirst();
            h.setBlock(POS, Blocks.AIR);
            h.setBlock(POS, SINGULARITY.get());
            MachineEntity placed = h.getBlockEntity(POS);
            placed.applyComponentsFromItemStack(drop);
            h.assertTrue(stored(h) == 1, "Lost buffer while moving the machine");
            var gui = menu(h, POS, 0);
            h.assertTrue(gui.getSlot(0).getItem().is(Items.OBSIDIAN), "Lost modifier");
            h.assertTrue(gui.getSlot(1).getItem().is(Items.BUCKET) && gui.getSlot(2).getItem().is(Items.WATER_BUCKET), "Bucket residue");
            var tanks = level.getCapability(Capabilities.FluidHandler.BLOCK, placed.getBlockPos(), Direction.UP);
            h.assertTrue(tanks.fill(new FluidStack(Fluids.LAVA, 3000), FluidAction.EXECUTE) == 1000, "Refill must stop at one bucket");
            h.succeed();
        });
    }

    private static ItemStack craft(GameTestHelper h, List<ItemStack> grid) {
        var input = CraftingInput.of(3, 3, grid);
        var level = h.getLevel();
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
        return recipe.value().assemble(input, level.registryAccess());
    }

    private static ItemStack metal(String name) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("allthemodium", name + "_block")));
    }

    @GameTest(template = "empty")
    public static void coreAndMachine(GameTestHelper h) {
        var grid = new ArrayList<ItemStack>();
        for (String tier : List.of("stone", "copper", "iron", "gold", "emerald", "diamond", "netherite")) {
            grid.add(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("cobblegengalore", "block_gen_" + tier))));
        }
        grid.add(new ItemStack(ALLTHEMODIUM.get()));
        grid.add(new ItemStack(VIBRANIUM.get()));
        var core = craft(h, grid);
        h.assertTrue(core.is(CORE.get()), "Wrong core");
        var star = new ItemStack(Items.NETHER_STAR);
        var result = craft(h, List.of(metal("unobtainium"), star, metal("unobtainium"),
                metal("allthemodium"), core, metal("vibranium"), star, new ItemStack(UNOBTAINIUM.get()), star));
        h.assertTrue(result.is(SINGULARITY.get().asItem()), "Wrong final generator");
        h.succeed();
    }
}
