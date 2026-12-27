package dev.generatortests;

import static dev.cobblegenallthemodium.CobblegenAllthemodium.*;

import cy.jdkdigital.cobblegengalore.CobbleGenGalore;
import cy.jdkdigital.cobblegengalore.Config;
import cy.jdkdigital.cobblegengalore.common.block.entity.BlockGenBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import java.util.List;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ID)
@PrefixGameTestTemplate(false)
public class GeneratorTests {
    private static BlockPos setup(GameTestHelper h, int x, Block block, Block base, boolean storage) {
        BlockPos p = new BlockPos(x, 2, 2);
        for (var side : new BlockPos[]{p.north(), p.south()}) {
            h.setBlock(side.below(), Blocks.GLASS);
            for (var dir : Direction.Plane.HORIZONTAL) {
                if (!side.relative(dir).equals(p)) h.setBlock(side.relative(dir), Blocks.GLASS);
            }
        }
        h.setBlock(p.below(), base);
        h.setBlock(p, block);
        if (storage) h.setBlock(p.above(), Blocks.BARREL);
        h.setBlock(p.north(), Blocks.WATER);
        h.setBlock(p.south(), Blocks.LAVA);
        BlockGenBlockEntity be = h.getBlockEntity(p);
        h.assertTrue(be.getType().isValid(be.getBlockState()), "Invalid generator type");
        return p;
    }

    @GameTest(template = "empty")
    public static void production(GameTestHelper h) {
        Block[] blocks = {CobbleGenGalore.BLOCKGEN_NETHERITE_BLOCK.get(),
                ALLTHEMODIUM.get(), VIBRANIUM.get(), UNOBTAINIUM.get()};
        for (int i = 0; i < blocks.length; i++) {
            var p = setup(h, 1 + 2 * i, blocks[i], Blocks.GLASS, true);
            int expected = 64 << i;
            h.runAfterDelay(Config.tickRate, () -> {
                BarrelBlockEntity output = h.getBlockEntity(p.above());
                int actual = output.countItem(Items.COBBLESTONE);
                System.out.println(h.getBlockState(p) + " produced " + actual);
                h.assertTrue(actual == expected, "Expected " + expected + ", got " + actual);
            });
        }
        h.runAfterDelay(Config.tickRate + 1, h::succeed);
    }

    @GameTest(template = "empty")
    public static void blockedAndReloaded(GameTestHelper h) {
        var p = setup(h, 2, UNOBTAINIUM.get(), Blocks.GLASS, false);
        h.runAfterDelay(Config.tickRate * 2, () -> {
            BlockGenBlockEntity be = h.getBlockEntity(p);
            h.assertTrue(be.getBuffer().getCount() == 64, "Blocked generator should hold one stack");
            var access = h.getLevel().registryAccess();
            var saved = be.saveWithFullMetadata(access);
            var restored = (BlockGenBlockEntity) net.minecraft.world.level.block.entity.BlockEntity.loadStatic(
                    be.getBlockPos(), be.getBlockState(), saved, access);
            h.assertTrue(restored != null && restored.getBuffer().getCount() == 64, "Lost buffer on reload");
            h.setBlock(p.above(), Blocks.BARREL);
        });
        h.runAfterDelay(Config.tickRate * 3, () -> {
            BarrelBlockEntity output = h.getBlockEntity(p.above());
            h.assertTrue(output.countItem(Items.COBBLESTONE) == 512, "Unexpected catch-up or lost output");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void consumesLava(GameTestHelper h) {
        var p = setup(h, 2, UNOBTAINIUM.get(), Blocks.OBSIDIAN, true);
        h.runAfterDelay(Config.tickRate, () -> {
            BarrelBlockEntity output = h.getBlockEntity(p.above());
            h.assertTrue(output.countItem(Items.OBSIDIAN) == 1, "One lava source must yield one obsidian");
            h.assertTrue(h.getBlockState(p.south()).isAir(), "Lava source was not consumed");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void craftingAndDrops(GameTestHelper h) {
        boolean direct = Boolean.getBoolean("test.directCrafting");
        System.out.println("Testing requirePreviousTier = " + !direct);
        ItemStack previous = new ItemStack(CobbleGenGalore.BLOCKGEN_NETHERITE_BLOCK.get());
        for (var entry : List.of(ALLTHEMODIUM, VIBRANIUM, UNOBTAINIUM)) {
            var block = entry.get();
            String metal = entry.getId().getPath().substring("block_gen_".length());
            var ingot = new ItemStack(BuiltInRegistries.ITEM.get(
                    ResourceLocation.fromNamespaceAndPath("allthemodium", metal + "_ingot")));
            var glass = new ItemStack(Items.GLASS);
            var basic = CraftingInput.of(3, 3, List.of(ingot, ingot, ingot, glass, ItemStack.EMPTY, glass,
                    ingot, ingot, ingot));
            var upgrade = CraftingInput.of(3, 3, List.of(ingot, ingot, ingot,
                    new ItemStack(Items.WATER_BUCKET), previous, new ItemStack(Items.LAVA_BUCKET),
                    ingot, ingot, ingot));
            var grid = direct ? basic : upgrade;
            var level = h.getLevel();
            h.assertTrue(level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, direct ? upgrade : basic, level)
                    .isEmpty(), metal + " disabled recipe still works");
            var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level).orElseThrow();
            var item = recipe.value().assemble(grid, level.registryAccess());
            previous = item;
            if (!direct) {
                var remainder = recipe.value().getRemainingItems(grid);
                h.assertTrue(remainder.get(3).is(Items.BUCKET) && remainder.get(5).is(Items.BUCKET)
                        && remainder.get(4).isEmpty(), metal + " upgrade leftovers");
            }
            h.assertTrue(item.is(block.asItem()) && item.is(CobbleGenGalore.BLOCK_GENERATORS), metal + " item or tag");
            h.assertTrue(block.defaultBlockState().is(BlockTags.MINEABLE_WITH_PICKAXE), metal + " pickaxe tag");
            var p = new BlockPos(2, 2, 2);
            h.setBlock(p, block);
            var drops = Block.getDrops(h.getBlockState(p), level, h.absolutePos(p), h.getBlockEntity(p));
            h.assertTrue(drops.size() == 1 && drops.getFirst().is(block.asItem()), metal + " drops");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void customIntervals(GameTestHelper h) {
        int cycles = 2;
        for (var entry : List.of(ALLTHEMODIUM, VIBRANIUM, UNOBTAINIUM)) {
            for (int interval = 1; interval <= 113; interval++) {
                int total = 0;
                for (int t = 0; t < interval; t++) {
                    total += entry.get().operations(1234567890123L + t, interval);
                }
                h.assertTrue(total == cycles, "Bad cycle count for interval " + interval);
            }
            cycles *= 2;
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void slowRecipe(GameTestHelper h) {
        var p = setup(h, 2, VIBRANIUM.get(), Blocks.GOLD_BLOCK, true);
        h.runAfterDelay(Config.tickRate, () -> {
            BarrelBlockEntity output = h.getBlockEntity(p.above());
            h.assertTrue(output.countItem(Items.GOLD_NUGGET) == 64, "Expected four 16-item batches");
            h.succeed();
        });
    }
}

