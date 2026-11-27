package com.link.idcopier;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.lwjgl.glfw.GLFW;

@Mod(IDCopierMod.MOD_ID)
public class IDCopierMod {
    public static final String MOD_ID = "idcopier";

    public IDCopierMod() {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            ClientHandler.register();
        }
    }

    private static final class ClientHandler {
        private static final KeyMapping COPY_KEY = new KeyMapping(
                "key.idcopier.copy",
                GLFW.GLFW_KEY_C,
                "key.categories.idcopier"
        );

        private static void register() {
            FMLJavaModLoadingContext.get().getModEventBus().addListener(ClientHandler::registerKeyBindings);
            MinecraftForge.EVENT_BUS.register(ClientHandler.class);
        }

        private static void registerKeyBindings(RegisterKeyMappingsEvent event) {
            event.register(COPY_KEY);
        }

        @SubscribeEvent
        public static void onKeyPressed(ScreenEvent.KeyPressed.Pre event) {
            if (COPY_KEY.isActiveAndMatches(InputConstants.getKey(event.getKeyCode(), event.getScanCode()))) {
                if (handleCopy(event.getScreen())) {
                    event.setCanceled(true);
                }
            }
        }

        @SubscribeEvent
        public static void onMousePressed(ScreenEvent.MouseButtonPressed.Pre event) {
            if (COPY_KEY.isActiveAndMatches(InputConstants.Type.MOUSE.getOrCreate(event.getButton()))) {
                if (handleCopy(event.getScreen())) {
                    event.setCanceled(true);
                }
            }
        }

        private static boolean handleCopy(Screen screen) {
            Minecraft mc = Minecraft.getInstance();
            double mouseX = mc.mouseHandler.xpos() * (double) mc.getWindow().getGuiScaledWidth() / (double) mc.getWindow().getScreenWidth();
            double mouseY = mc.mouseHandler.ypos() * (double) mc.getWindow().getGuiScaledHeight() / (double) mc.getWindow().getScreenHeight();

            String id = null;

            // 1. Vanilla Container Hover
            if (screen instanceof AbstractContainerScreen<?> containerScreen) {
                Slot slot = containerScreen.getSlotUnderMouse();
                if (slot != null && slot.hasItem()) {
                    ItemStack stack = slot.getItem();
                    id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
                }
            }

            // 2. JEI Integration (Items, Fluids, Chemicals, and other JEI ingredients)
            if (id == null && ModList.get().isLoaded("jei")) {
                id = getJeiHover(screen, mouseX, mouseY);
            }

            // 3. Mekanism GUI Fallback (when JEI is absent or disabled alongside EMI)
            if (id == null && ModList.get().isLoaded("mekanism")) {
                id = getMekanismHover(screen, mouseX, mouseY);
            }

            if (id != null) {
                mc.keyboardHandler.setClipboard(id);
                if (mc.player != null) {
                    final String copiedId = id;
                    Component message = Component.translatable("message.idcopier.copied")
                            .append(Component.literal(copiedId).withStyle(style -> style
                                    .withColor(ChatFormatting.GOLD)
                                    .withUnderlined(true)
                                    .withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, copiedId))
                                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("chat.copy.click")))
                            ));
                    mc.player.displayClientMessage(message, false);
                }
                return true;
            }
            return false;
        }

        private static String getJeiHover(Screen screen, double mouseX, double mouseY) {
            try {
                return JEIIntegration.getHoveredId(screen, mouseX, mouseY);
            } catch (Throwable t) {
                return null;
            }
        }

        private static String getMekanismHover(Screen screen, double mouseX, double mouseY) {
            try {
                return MekanismIntegration.getHoveredId(screen, mouseX, mouseY);
            } catch (Throwable t) {
                return null;
            }
        }
    }
}
