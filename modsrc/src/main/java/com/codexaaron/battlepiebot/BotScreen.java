package com.codexaaron.battlepiebot;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class BotScreen extends Screen {
    private EditBox startup, serverLoad, betweenCommands, betweenCycles, clickX, clickY, commands;
    private String status = "Stopped";

    public BotScreen() { super(Component.literal("BattlePie Bot")); }

    @Override
    protected void init() {
        int x = width / 2 - 150;
        int y = 42;
        MacroRunner.Settings s = MacroRunner.settings();
        startup = field(x, y, 300, Double.toString(s.startup())); y += 29;
        serverLoad = field(x, y, 300, Double.toString(s.serverLoad())); y += 29;
        betweenCommands = field(x, y, 300, Double.toString(s.betweenCommands())); y += 29;
        betweenCycles = field(x, y, 300, Double.toString(s.betweenCycles())); y += 29;
        clickX = field(x, y, 145, Integer.toString(s.clickX()));
        clickY = field(x + 155, y, 145, Integer.toString(s.clickY())); y += 29;
        commands = field(x, y, 300, s.commands().replace("\n", " | ")); y += 35;

        addRenderableWidget(Button.builder(Component.literal("Start"), b -> {
            apply();
            MacroRunner.start();
            status = "Running";
            net.minecraft.client.Minecraft.getInstance().setScreen(null);
        }).bounds(x, y, 90, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Stop"), b -> {
            MacroRunner.stop();
            status = "Stopped";
        }).bounds(x + 96, y, 90, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Emergency stop"), b -> {
            MacroRunner.emergencyStop();
            status = "Emergency stopped";
        }).bounds(x + 192, y, 108, 20).build());
        y += 27;
        addRenderableWidget(Button.builder(Component.literal("Send first command"), b -> {
            String first = commands.getValue().split("\\|", 2)[0].trim();
            MacroRunner.sendNow(first);
        }).bounds(x, y, 145, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Save settings"), b -> {
            apply();
            MacroRunner.save();
            status = "Settings saved";
        }).bounds(x + 155, y, 145, 20).build());
        y += 27;
        addRenderableWidget(Button.builder(Component.literal("Close"), b ->
            net.minecraft.client.Minecraft.getInstance().setScreen(null)
        ).bounds(x + 105, y, 90, 20).build());
    }

    private EditBox field(int x, int y, int w, String value) {
        EditBox box = new EditBox(font, x, y, w, 20, Component.empty());
        box.setValue(value);
        addRenderableWidget(box);
        return box;
    }

    private void apply() {
        MacroRunner.configure(new MacroRunner.Settings(
            number(startup.getValue(), 3.0), number(serverLoad.getValue(), 1.2),
            number(betweenCommands.getValue(), 0.5), number(betweenCycles.getValue(), 1.0),
            integer(clickX.getValue(), 1102), integer(clickY.getValue(), 390),
            commands.getValue().replace(" | ", "\n").replace("|", "\n")
        ));
    }

    private double number(String value, double fallback) {
        try { return Math.max(0, Math.min(600, Double.parseDouble(value.trim()))); }
        catch (Exception ignored) { return fallback; }
    }

    private int integer(String value, int fallback) {
        try { return Math.max(0, Math.min(20000, Integer.parseInt(value.trim()))); }
        catch (Exception ignored) { return fallback; }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        int x = width / 2 - 150;
        graphics.centeredText(font, title, width / 2, 15, 0xFFFFFFFF);
        graphics.text(font, "Startup delay (seconds)", x, 31, 0xFFFFFFFF);
        graphics.text(font, "Server load delay (seconds)", x, 60, 0xFFFFFFFF);
        graphics.text(font, "Between commands (seconds)", x, 89, 0xFFFFFFFF);
        graphics.text(font, "Between cycles (seconds)", x, 118, 0xFFFFFFFF);
        graphics.text(font, "Fullscreen screen coordinates: X / Y", x, 147, 0xFFFFFFFF);
        graphics.text(font, "Commands (separate with |)", x, 176, 0xFFFFFFFF);
        graphics.text(font, "Status: " + status, x, height - 25, 0xFFFFFFFF);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
