package com.codexaaron.battlepiebot;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Properties;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

public final class MacroRunner {
    public record Settings(double startup, double serverLoad, double betweenCommands,
                           double betweenCycles, int clickX, int clickY, String commands) {}

    private static final ScheduledExecutorService EXEC = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "BattlePieBot-Macro");
        t.setDaemon(true);
        return t;
    });
    private static volatile Settings settings = load();
    private static volatile boolean running;
    private static ScheduledFuture<?> current;

    private MacroRunner() {}
    public static Settings settings() { return settings; }
    public static boolean isRunning() { return running; }
    public static synchronized void configure(Settings next) { settings = next; }

    public static synchronized void start() {
        if (running) return;
        running = true;
        debug("START requested; startup delay=" + settings.startup() + "s");
        current = EXEC.schedule(MacroRunner::runCycle, millis(settings.startup()), TimeUnit.MILLISECONDS);
    }

    public static synchronized void stop() {
        running = false;
        if (current != null) current.cancel(true);
        debug("STOP requested");
    }

    public static void emergencyStop() { stop(); }

    public static void sendNow(String command) {
        debug("Send-first-command requested: " + command);
        sendCommand(command);
    }

    private static void runCycle() {
        try {
            if (!running) return;
            debug("Cycle started; dispatching Minecraft-native input");
            tapC();
            sleep(200);
            rightClickAtCurrentPointer();
            sleep(400);
            Settings s = settings;
            debug("Clicking Minecraft GUI at saved screen point " + s.clickX() + "," + s.clickY());
            leftClickAtScreenPoint(s.clickX(), s.clickY());
            sleep(500);
            debug("Waiting server-load delay");
            sleep(millis(settings.serverLoad()));

            String[] list = settings.commands().split("\\R|\\|");
            for (int i = 0; i < list.length && running; i++) {
                String command = list[i].trim();
                if (!command.isEmpty()) sendCommand(command);
                if (i + 1 < list.length) sleep(millis(settings.betweenCommands()));
            }
            debug("Cycle finished");
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
            debug("Cycle interrupted");
        } catch (Exception ex) {
            debug("ERROR: " + ex.getClass().getName() + ": " + ex.getMessage());
            for (StackTraceElement line : ex.getStackTrace()) debug(" at " + line);
            stop();
            return;
        } finally {
            if (running) {
                current = EXEC.schedule(MacroRunner::runCycle,
                    millis(settings.betweenCycles()), TimeUnit.MILLISECONDS);
            }
        }
    }

    private static void tapC() throws InterruptedException {
        runOnClient(() -> {
            KeyMapping.click(InputConstants.getKey("key.keyboard.c"));
            debug("Triggered Minecraft key mapping for C");
        });
    }

    private static void rightClickAtCurrentPointer() throws InterruptedException {
        runOnClient(() -> {
            Minecraft mc = Minecraft.getInstance();
            Screen screen = mc.screen;
            if (screen == null) {
                debug("Right-click skipped: no Minecraft GUI screen is open");
                return;
            }
            double x = mc.mouseHandler.xpos() * mc.getWindow().getGuiScaledWidth() / mc.getWindow().getWidth();
            double y = mc.mouseHandler.ypos() * mc.getWindow().getGuiScaledHeight() / mc.getWindow().getHeight();
            screen.mouseMoved(x, y);
            MouseButtonEvent event = new MouseButtonEvent(x, y, new MouseButtonInfo(1, 0));
            screen.mouseClicked(event, false);
            screen.mouseReleased(event);
            debug("Dispatched GUI right-click at " + x + "," + y);
        });
    }

    private static void leftClickAtScreenPoint(int screenX, int screenY) throws InterruptedException {
        runOnClient(() -> {
            Minecraft mc = Minecraft.getInstance();
            Screen screen = mc.screen;
            if (screen == null) {
                debug("Left-click skipped: no Minecraft GUI screen is open");
                return;
            }
            double x = screenX * mc.getWindow().getGuiScaledWidth() / (double) mc.getWindow().getScreenWidth();
            double y = screenY * mc.getWindow().getGuiScaledHeight() / (double) mc.getWindow().getScreenHeight();
            screen.mouseMoved(x, y);
            MouseButtonEvent event = new MouseButtonEvent(x, y, new MouseButtonInfo(0, 0));
            screen.mouseClicked(event, false);
            screen.mouseReleased(event);
            debug("Dispatched GUI left-click at scaled coordinates " + x + "," + y);
        });
    }

    private static void runOnClient(Runnable action) throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<RuntimeException> failure = new AtomicReference<>();
        Minecraft.getInstance().execute(() -> {
            try { action.run(); }
            catch (RuntimeException ex) { failure.set(ex); }
            finally { latch.countDown(); }
        });
        if (!latch.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("Minecraft client thread did not respond");
        if (failure.get() != null) throw failure.get();
    }

    private static void sendCommand(String raw) {
        String command = raw.trim();
        if (command.startsWith("/")) command = command.substring(1);
        if (command.isEmpty() || command.startsWith("/")) return;
        final String safeCommand = command;
        Minecraft.getInstance().execute(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.getConnection() != null) {
                debug("Sending server command: " + safeCommand);
                mc.getConnection().sendCommand(safeCommand);
            } else {
                debug("Command not sent: player or connection is null");
            }
        });
    }

    private static void sleep(long millis) throws InterruptedException {
        Thread.sleep(Math.max(0L, millis));
    }

    private static long millis(double seconds) {
        if (!Double.isFinite(seconds)) return 0L;
        return Math.max(0L, Math.min(600_000L, (long)(seconds * 1000)));
    }

    private static void debug(String message) {
        String line = java.time.Instant.now() + " [" + Thread.currentThread().getName() + "] " + message
            + System.lineSeparator();
        try {
            Path file = Minecraft.getInstance().gameDirectory.toPath().resolve("config/battlepiebot-debug.log");
            Files.createDirectories(file.getParent());
            Files.writeString(file, line, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Exception ex) {
            System.err.print("[BattlePieBot] " + line);
            System.err.println("[BattlePieBot] Could not write debug log: " + ex);
        }
    }

    public static synchronized void save() {
        try {
            Path file = Minecraft.getInstance().gameDirectory.toPath().resolve("config/battlepiebot.properties");
            Files.createDirectories(file.getParent());
            Properties p = new Properties();
            p.setProperty("startup", Double.toString(settings.startup()));
            p.setProperty("serverLoad", Double.toString(settings.serverLoad()));
            p.setProperty("betweenCommands", Double.toString(settings.betweenCommands()));
            p.setProperty("betweenCycles", Double.toString(settings.betweenCycles()));
            p.setProperty("clickX", Integer.toString(settings.clickX()));
            p.setProperty("clickY", Integer.toString(settings.clickY()));
            p.setProperty("commands", settings.commands());
            try (OutputStream out = Files.newOutputStream(file)) { p.store(out, "BattlePie Bot"); }
        } catch (Exception ignored) {}
    }

    private static Settings load() {
        Properties p = new Properties();
        try {
            Path file = Minecraft.getInstance().gameDirectory.toPath().resolve("config/battlepiebot.properties");
            if (Files.exists(file)) try (InputStream in = Files.newInputStream(file)) { p.load(in); }
        } catch (Exception ignored) {}
        return new Settings(number(p, "startup", 3.0), number(p, "serverLoad", 1.2),
            number(p, "betweenCommands", 0.5), number(p, "betweenCycles", 1.0),
            integer(p, "clickX", 1102), integer(p, "clickY", 390),
            p.getProperty("commands", "/claim sellblocks 100\\n/hub"));
    }

    private static double number(Properties p, String key, double fallback) {
        try { return Double.parseDouble(p.getProperty(key, Double.toString(fallback))); }
        catch (Exception ignored) { return fallback; }
    }

    private static int integer(Properties p, String key, int fallback) {
        try { return Integer.parseInt(p.getProperty(key, Integer.toString(fallback))); }
        catch (Exception ignored) { return fallback; }
    }
}
