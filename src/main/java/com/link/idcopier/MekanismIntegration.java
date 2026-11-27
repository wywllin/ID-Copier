package com.link.idcopier;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.function.BiFunction;

/**
 * Zero-dependency fallback for extracting hovered ingredients (such as Mekanism chemicals)
 * directly from Mekanism GUIs when JEI is absent or disabled alongside EMI.
 */
public final class MekanismIntegration {
    private static volatile boolean initialized;
    private static boolean available;

    private static Class<?> guiMekanismClass;
    private static Method getClickableIngredientMethod;
    private static Class<?> chemicalStackClass;
    private static Method chemicalIsEmptyMethod;
    private static Method chemicalGetHolderMethod;

    private MekanismIntegration() {
    }

    private static void init() {
        if (initialized) {
            return;
        }
        synchronized (MekanismIntegration.class) {
            if (initialized) {
                return;
            }
            try {
                guiMekanismClass = Class.forName("mekanism.client.gui.GuiMekanism");
                Class<?> guiElementHandlerClass = Class.forName("mekanism.client.recipe_viewer.GuiElementHandler");
                getClickableIngredientMethod = guiElementHandlerClass.getMethod(
                        "getClickableIngredientUnderMouse",
                        guiMekanismClass,
                        double.class,
                        double.class,
                        BiFunction.class
                );
                chemicalStackClass = Class.forName("mekanism.api.chemical.ChemicalStack");
                chemicalIsEmptyMethod = chemicalStackClass.getMethod("isEmpty");
                chemicalGetHolderMethod = chemicalStackClass.getMethod("getChemicalHolder");
                available = true;
            } catch (Throwable t) {
                available = false;
            } finally {
                initialized = true;
            }
        }
    }

    public static String getHoveredId(Screen screen, double mouseX, double mouseY) {
        init();
        if (!available || !guiMekanismClass.isInstance(screen)) {
            return null;
        }
        try {
            BiFunction<Object, Object, Object> identityWrapper = (helper, ingredient) -> ingredient;
            Object result = getClickableIngredientMethod.invoke(null, screen, mouseX, mouseY, identityWrapper);
            if (!(result instanceof Optional<?> opt) || opt.isEmpty()) {
                return null;
            }
            Object ingredient = opt.get();
            if (ingredient instanceof ItemStack stack && !stack.isEmpty()) {
                return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            }
            if (ingredient instanceof FluidStack stack && !stack.isEmpty()) {
                return BuiltInRegistries.FLUID.getKey(stack.getFluid()).toString();
            }
            if (chemicalStackClass.isInstance(ingredient)) {
                if ((Boolean) chemicalIsEmptyMethod.invoke(ingredient)) {
                    return null;
                }
                Object holderObj = chemicalGetHolderMethod.invoke(ingredient);
                if (holderObj instanceof Holder<?> holder) {
                    String name = holder.getRegisteredName();
                    if (name != null && !name.isEmpty()
                            && !"mekanism:empty".equals(name)
                            && !"[unregistered]".equals(name)) {
                        return name;
                    }
                }
            }
        } catch (Throwable ignored) {
            return null;
        }
        return null;
    }
}
