package dev.cobblegenallthemodium;

import static dev.cobblegenallthemodium.CobblegenAllthemodium.*;

import cy.jdkdigital.cobblegengalore.compat.jei.CobbleGenGaloreJeiPlugin;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

@JeiPlugin
public final class GeneratorJeiPlugin implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(ID, "generators");
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(new ItemStack(SINGULARITY.get()), CobbleGenGaloreJeiPlugin.BLOCK_GEN_TYPE);
        for (var tier : List.of(ALLTHEMODIUM, VIBRANIUM, UNOBTAINIUM)) {
            registration.addRecipeCatalyst(new ItemStack(tier.get()), CobbleGenGaloreJeiPlugin.BLOCK_GEN_TYPE);
        }
    }
}
