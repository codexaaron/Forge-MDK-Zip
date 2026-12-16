package com.codexaaron.battlepiebot;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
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
        MinecraftForge.EVENT_BUS.register(this);
    }

    @Mod.EventBusSubscriber(modid = MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        @SubscribeEvent
        public static void registerKeys(RegisterKeyMappingsEvent event) {
            event.register(OPEN_GUI);
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent.Post event) {
        while (OPEN_GUI.consumeClick()) {
            Minecraft.getInstance().setScreen(new BotScreen());
        }
    }
}
