package com.link.idcopier;

import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.ingredients.IIngredientHelper;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.runtime.IClickableIngredient;
import mezz.jei.api.runtime.IIngredientManager;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.Optional;
import java.util.stream.Stream;

public class JEIIntegration {
    public static String getHoveredId(Screen screen, double mouseX, double mouseY) {
        IJeiRuntime runtime = IDCopierJeiPlugin.getRuntime();
        if (runtime == null) return null;

        Stream<IClickableIngredient<?>> clickableIngredients = runtime.getScreenHelper().getClickableIngredientUnderMouse(screen, mouseX, mouseY);
        Optional<ITypedIngredient<?>> typedIngredientOpt = clickableIngredients.findFirst().map(IClickableIngredient::getTypedIngredient);

        if (typedIngredientOpt.isEmpty()) {
            typedIngredientOpt = runtime.getIngredientListOverlay().getIngredientUnderMouse();
        }
        if (typedIngredientOpt.isEmpty()) {
            typedIngredientOpt = runtime.getBookmarkOverlay().getIngredientUnderMouse();
        }

        if (typedIngredientOpt.isPresent()) {
            ITypedIngredient<?> typedIngredient = typedIngredientOpt.get();

            // Check Item
            Optional<ItemStack> itemStackOpt = typedIngredient.getIngredient(VanillaTypes.ITEM_STACK);
            if (itemStackOpt.isPresent() && !itemStackOpt.get().isEmpty()) {
                return BuiltInRegistries.ITEM.getKey(itemStackOpt.get().getItem()).toString();
            }

            // Check Fluid
            Optional<FluidStack> fluidStackOpt = typedIngredient.getIngredient(NeoForgeTypes.FLUID_STACK);
            if (fluidStackOpt.isPresent() && !fluidStackOpt.get().isEmpty()) {
                return BuiltInRegistries.FLUID.getKey(fluidStackOpt.get().getFluid()).toString();
            }

            // Generic fallback (e.g. Mekanism ChemicalStack and other modded JEI ingredients)
            return extractIngredientId(runtime.getIngredientManager(), typedIngredient);
        }

        return null;
    }

    private static <T> String extractIngredientId(IIngredientManager ingredientManager, ITypedIngredient<T> typedIngredient) {
        IIngredientHelper<T> helper = ingredientManager.getIngredientHelper(typedIngredient.getType());
        T ingredient = typedIngredient.getIngredient();
        if (!helper.isValidIngredient(ingredient)) {
            return null;
        }
        ResourceLocation id = helper.getResourceLocation(ingredient);
        if (id == null || "mekanism:empty".equals(id.toString())) {
            return null;
        }
        return id.toString();
    }
}
