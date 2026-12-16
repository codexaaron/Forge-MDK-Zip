package com.codexaaron.battlepiebot;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.common.MinecraftForge;
import org.lwjgl.glfw.GLFW;

@Mod(BattlePieBot.MOD_ID)
public final class BattlePieBot {
    public static final String MOD_ID = "battlepiebot";
    private static final KeyMapping OPEN_GUI = new KeyMapping(
        "key.battlepiebot.open_gui",
        InputConstants.Type.KEYSYM,
        GLFW.GLFW_KEY_F6,
        KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"))
    );

    public BattlePieBot() {
        FMLJavaModLoadingContext.get().getModEventBus().addListener(BattlePieBot::registerKeys);
        MinecraftForge.EVENT_BUS.addListener(this::onClientTick);
    }

    private static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(OPEN_GUI);
    }

    private void onClientTick(TickEvent.ClientTickEvent.Post event) {
        while (OPEN_GUI.consumeClick()) {
            Minecraft.getInstance().setScreen(new BotScreen());
        }
    }
}
