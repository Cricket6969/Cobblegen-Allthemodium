package dev.cobblegenallthemodium;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

// Select one vanilla shaped recipe per tier when the server loads recipes.
record PreviousTierCondition(boolean required) implements ICondition {
    private static final MapCodec<PreviousTierCondition> CODEC = Codec.BOOL.fieldOf("required")
            .xmap(PreviousTierCondition::new, PreviousTierCondition::required);
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    private static final ModConfigSpec.BooleanValue REQUIRE_PREVIOUS = BUILDER
            .comment("Use water and lava buckets plus the previous generator instead of two glass blocks.",
                    "Restart the game or server after changing this setting.")
            .define("requirePreviousTier", true);
    static final ModConfigSpec.IntValue MAX_POWER = BUILDER.defineInRange("maxEnergyPerTick", 102400000, 1, 1000000000);
    static final ModConfigSpec.IntValue MAX_RATE = BUILDER.defineInRange("maxBlocksPerSecond", 65536, 1, 1000000);
    static final ModConfigSpec.IntValue BASE_POWER = BUILDER.comment("FE/t required for 512 cobblestone per second.")
            .defineInRange("powerAtUnobtainiumSpeed", 6250, 1, 1000000000);
    static final ModConfigSpec.IntValue DEFAULT_LIMIT = BUILDER.comment("Initial FE/t limit on newly placed Singularity generators.")
            .defineInRange("defaultPowerLimit", 100000, 0, 1000000000);
    static final ModConfigSpec.IntValue BUFFER = BUILDER.defineInRange("outputBufferSize", 1048576, 64, 100000000);
    private static final ModConfigSpec SPEC = BUILDER.build();

    static void register(IEventBus bus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, SPEC);
        var conditions = DeferredRegister.create(NeoForgeRegistries.CONDITION_SERIALIZERS,
                CobblegenAllthemodium.ID);
        conditions.register("previous_tier", () -> CODEC);
        conditions.register(bus);
    }

    @Override
    public boolean test(IContext context) {
        return REQUIRE_PREVIOUS.get() == required;
    }

    @Override
    public MapCodec<PreviousTierCondition> codec() {
        return CODEC;
    }
}

