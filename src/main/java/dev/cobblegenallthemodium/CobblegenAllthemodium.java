package dev.cobblegenallthemodium;

import cy.jdkdigital.cobblegengalore.CobbleGenGalore;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import java.util.function.Supplier;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(CobblegenAllthemodium.ID)
public final class CobblegenAllthemodium {
    public static final String ID = "cobblegenallthemodium";
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    public static final DeferredBlock<TieredGenerator> ALLTHEMODIUM = tier("allthemodium", 2);
    public static final DeferredBlock<TieredGenerator> VIBRANIUM = tier("vibranium", 4);
    public static final DeferredBlock<TieredGenerator> UNOBTAINIUM = tier("unobtainium", 8);
    public static final Supplier<Item> CORE = ITEMS.registerSimpleItem("generator_core");
    public static final DeferredBlock<MachineBlock> SINGULARITY = machine("singularity_generator");
    public static final DeferredBlock<MachineBlock> SOURCE = machine("creative_energy_source");
    public static final DeferredBlock<MachineBlock> SINK = machine("creative_energy_sink");
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
    public static final Supplier<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup." + ID))
            .icon(() -> {
                // Only the tab's stack uses the logo. Keep the normal core model for crafting.
                var icon = CORE.get().getDefaultInstance();
                icon.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(730003));
                return icon;
            })
            .displayItems((params, output) -> ITEMS.getEntries().forEach(item -> output.accept(item.get())))
            .build());
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    public static final Supplier<BlockEntityType<MachineEntity>> MACHINE = ENTITIES.register("machine", () ->
            BlockEntityType.Builder.of(MachineEntity::new, SINGULARITY.get(), SOURCE.get(), SINK.get()).build(null));
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);
    public static final Supplier<MenuType<MachineMenu>> MENU = MENUS.register("machine", () ->
            IMenuTypeExtension.create((id, inv, buf) -> new MachineMenu(id, inv, buf.readEnum(MachineBlock.Kind.class))));

    private static DeferredBlock<MachineBlock> machine(String name) {
        var block = BLOCKS.register(name, () -> new MachineBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.NETHERITE_BLOCK)
                .lightLevel(state -> 3 + 3 * state.getValue(MachineBlock.STAGE)).noOcclusion()));
        ITEMS.registerSimpleBlockItem(block, new Item.Properties().stacksTo(1));
        return block;
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, MACHINE.get(), (be, side) -> be);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, MACHINE.get(), (be, side) -> be.kind.meter() ? null : be.output);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, MACHINE.get(), (be, side) -> be.kind.meter() ? null : be.fluids);
    }

    private static DeferredBlock<TieredGenerator> tier(String metal, int cycles) {
        var block = BLOCKS.register("block_gen_" + metal, () -> new TieredGenerator(
                BlockBehaviour.Properties.ofFullCopy(Blocks.NETHERITE_BLOCK).noOcclusion(), cycles));
        ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    public CobblegenAllthemodium(IEventBus bus, ModContainer container) {
        PreviousTierCondition.register(bus, container);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        TABS.register(bus);
        ENTITIES.register(bus);
        MENUS.register(bus);
        bus.addListener(CobblegenAllthemodium::capabilities);
        bus.addListener(CobblegenAllthemodium::extendGeneratorType);
        bus.addListener(CobblegenAllthemodium::addItems);
    }

    private static void extendGeneratorType(BlockEntityTypeAddBlocksEvent event) {
        event.modify(CobbleGenGalore.BLOCKGEN_BLOCKENTITY.get(),
                ALLTHEMODIUM.get(), VIBRANIUM.get(), UNOBTAINIUM.get());
    }

    private static void addItems(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            ITEMS.getEntries().forEach(item -> event.accept(item.get()));
        }
    }
}
