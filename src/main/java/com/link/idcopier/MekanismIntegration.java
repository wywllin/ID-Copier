package com.link.idcopier;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;

/**
 * Zero-dependency fallback for extracting hovered ingredients (such as Mekanism 1.20.1
 * Gas / InfuseType / Pigment / Slurry) directly from Mekanism GUIs when JEI is absent.
 */
public final class MekanismIntegration {
    private static volatile boolean initialized;
    private static boolean available;

    private static Class<?> guiMekanismClass;
    private static Method getWindowHoveringMethod;
    private static Class<?> ingredientHelperClass;
    private static Method getIngredientMethod;
    private static Class<?> chemicalStackClass;
    private static Method chemicalIsEmptyMethod;
    private static Method chemicalGetRegistryNameMethod;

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
                getWindowHoveringMethod = guiMekanismClass.getMethod("getWindowHovering", double.class, double.class);
                ingredientHelperClass = Class.forName("mekanism.client.jei.interfaces.IJEIIngredientHelper");
                getIngredientMethod = ingredientHelperClass.getMethod("getIngredient", double.class, double.class);
                chemicalStackClass = Class.forName("mekanism.api.chemical.ChemicalStack");
                chemicalIsEmptyMethod = chemicalStackClass.getMethod("isEmpty");
                chemicalGetRegistryNameMethod = chemicalStackClass.getMethod("getTypeRegistryName");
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
        GuiEventListener focused = screen.getFocused();
        if (focused instanceof EditBox || (focused instanceof ContainerEventHandler handler && handler.getFocused() instanceof EditBox)) {
            return null;
        }
        try {
            Object window = getWindowHoveringMethod.invoke(screen, mouseX, mouseY);
            List<? extends GuiEventListener> children = (window instanceof ContainerEventHandler win)
                    ? win.children()
                    : screen.children();
            return findHoveredIngredientId(children, mouseX, mouseY);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static String findHoveredIngredientId(List<? extends GuiEventListener> children, double mouseX, double mouseY) throws Throwable {
        for (GuiEventListener child : children) {
            if (child instanceof AbstractWidget widget) {
                if (!widget.visible) {
                    continue;
                }
                if (widget instanceof ContainerEventHandler eventHandler) {
                    String nested = findHoveredIngredientId(eventHandler.children(), mouseX, mouseY);
                    if (nested != null) {
                        return nested;
                    }
                }
            }
            if (ingredientHelperClass.isInstance(child) && child.isMouseOver(mouseX, mouseY)) {
                Object result = getIngredientMethod.invoke(child, mouseX, mouseY);
                if (result instanceof Optional<?> opt && opt.isPresent()) {
                    return extractId(opt.get());
                }
                return null;
            }
        }
        return null;
    }

    private static String extractId(Object ingredient) throws Throwable {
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
            Object rlObj = chemicalGetRegistryNameMethod.invoke(ingredient);
            if (rlObj instanceof ResourceLocation rl) {
                String id = rl.toString();
                if (!"mekanism:empty".equals(id)) {
                    return id;
                }
            }
        }
        return null;
    }
}
