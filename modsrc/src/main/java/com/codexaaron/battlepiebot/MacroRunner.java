package com.codexaaron.battlepiebot;

import net.minecraft.client.Minecraft;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public final class MacroRunner {
    public record Settings(double startup, double serverLoad, double betweenCommands,
                           double betweenCycles, String commands) {}

    private static final ScheduledExecutorService EXEC = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "BattlePieBot-Commands");
        t.setDaemon(true);
        return t;
    });
    private static volatile Settings settings = load();
    private static volatile boolean running;
    private static ScheduledFuture<?> current;

    private MacroRunner() {}

    public static Settings settings() { return settings; }
    public static boolean isRunning() { return running; }

    public static synchronized void configure(Settings next) {
        settings = next;
    }

    public static synchronized void start() {
        if (running) return;
        running = true;
        current = EXEC.schedule(MacroRunner::runCycle,
            millis(settings.startup()), TimeUnit.MILLISECONDS);
    }

    public static synchronized void stop() {
        running = false;
        if (current != null) current.cancel(true);
    }

    public static void emergencyStop() { stop(); }

    public static void sendNow(String command) {
        sendCommand(command);
    }

    private static void runCycle() {
        try {
            if (!running) return;
            Thread.sleep(millis(settings.serverLoad()));
            String[] list = settings.commands().split("\\R");
            for (String line : list) {
                if (!running) return;
                String command = line.trim();
                if (!command.isEmpty()) sendCommand(command);
                Thread.sleep(millis(settings.betweenCommands()));
            }
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        } finally {
            if (running) {
                current = EXEC.schedule(MacroRunner::runCycle,
                    millis(settings.betweenCycles()), TimeUnit.MILLISECONDS);
            }
        }
    }

    private static void sendCommand(String raw) {
        String command = raw.trim();
        if (command.startsWith("/")) command = command.substring(1);
        if (command.isEmpty() || command.startsWith("/")) return;
        String safe = command;
        Minecraft.getInstance().execute(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.getConnection() != null) {
                mc.getConnection().sendCommand(safe);
            }
        });
    }

    private static long millis(double seconds) {
        if (!Double.isFinite(seconds)) return 0L;
        return Math.max(0L, Math.min(600_000L, (long)(seconds * 1000)));
    }

    public static synchronized void save() {
        try {
            Path file = Minecraft.getInstance().gameDirectory.toPath()
                .resolve("config/battlepiebot.properties");
            Files.createDirectories(file.getParent());
            Properties p = new Properties();
            p.setProperty("startup", Double.toString(settings.startup()));
            p.setProperty("serverLoad", Double.toString(settings.serverLoad()));
            p.setProperty("betweenCommands", Double.toString(settings.betweenCommands()));
            p.setProperty("betweenCycles", Double.toString(settings.betweenCycles()));
            p.setProperty("commands", settings.commands());
            try (OutputStream out = Files.newOutputStream(file)) { p.store(out, "BattlePie Bot"); }
        } catch (Exception ignored) {}
    }

    private static Settings load() {
        Properties p = new Properties();
        try {
            Path file = Minecraft.getInstance().gameDirectory.toPath()
                .resolve("config/battlepiebot.properties");
            if (Files.exists(file)) try (InputStream in = Files.newInputStream(file)) { p.load(in); }
        } catch (Exception ignored) {}
        return new Settings(number(p, "startup", 3.0), number(p, "serverLoad", 1.2),
            number(p, "betweenCommands", 0.5), number(p, "betweenCycles", 1.0),
            p.getProperty("commands", "/claim sellblocks 100\n/hub"));
    }

    private static double number(Properties p, String key, double fallback) {
        try { return Double.parseDouble(p.getProperty(key, Double.toString(fallback))); }
        catch (Exception ignored) { return fallback; }
    }
}
