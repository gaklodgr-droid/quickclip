package quickclip;

import java.io.IOException;
import java.nio.file.Files;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class ConfigScreen extends Screen {
    private static final int W = 280, H = 226;
    private int left, top;

    public ConfigScreen() {
        super(Component.literal("Quick Clip"));
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = Math.max(2, (height - H) / 2);

        preset(0, "Potato", 480, 15, 85);
        preset(1, "Balanced", 720, 30, 90);
        preset(2, "Maximum", 0, 60, 100);

        setting(0, 0, "Length", () -> Config.seconds + "s", () -> Config.seconds = next(Config.seconds, 15, 30, 60, 120));
        setting(1, 0, "FPS", () -> "" + Config.fps, () -> Config.fps = next(Config.fps, 10, 15, 20, 30, 45, 60));
        setting(0, 1, "Size", () -> Config.height == 0 ? "Full" : Config.height + "p",
                () -> Config.height = next(Config.height, 360, 480, 720, 1080, 0));
        setting(1, 1, "Quality", () -> Config.quality + "%", () -> Config.quality = next(Config.quality, 75, 85, 90, 95, 100));
        setting(0, 2, "Memory", () -> Config.memory + "MB", () -> Config.memory = next(Config.memory, 300, 600, 1000));
        setting(1, 2, "Record", () -> Config.enabled ? "ON" : "OFF", () -> {
            Config.enabled = !Config.enabled;
            if (!Config.enabled) Recorder.clear();
        });

        action(0, "Save clip now", () -> Recorder.saveClip(minecraft));
        action(1, "Open folder", ConfigScreen::openFolder);
        action(2, "Done", this::onClose);
    }

    // Goes to the option after the current one
    private static int next(int current, int... options) {
        for (int i = 0; i < options.length; i++) {
            if (options[i] == current) return options[(i + 1) % options.length];
        }
        return options[0];
    }

    private void preset(int column, String label, int size, int fps, int quality) {
        BooleanSupplier active = () -> Config.height == size && Config.fps == fps && Config.quality == quality;
        addRenderableWidget(new FlatButton(left + 10 + column * 88, top + 58, 84, () -> label, () -> "", active, () -> {
            Config.height = size;
            Config.fps = fps;
            Config.quality = quality;
        }));
    }

    private void setting(int column, int row, String label, Supplier<String> value, Runnable change) {
        addRenderableWidget(new FlatButton(left + 10 + column * 132, top + 96 + row * 22, 128, () -> label, value, () -> false, change));
    }

    private void action(int column, String label, Runnable run) {
        addRenderableWidget(new FlatButton(left + 10 + column * 88, top + 196, 84, () -> label, () -> "", () -> false, run));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, width, height, 0x99000000);
        g.fill(left - 1, top - 1, left + W + 1, top + H + 1, 0xFFFF4D5E);
        g.fillGradient(left, top, left + W, top + H, 0xFF191C2B, 0xFF0C0D15);

        // Blinking record dot
        boolean blink = Config.enabled && System.currentTimeMillis() / 600 % 2 == 0;
        int dot = blink ? 0xFFFF3B4E : 0xFF6B2A33;
        g.fill(left + 12, top + 10, left + 18, top + 18, dot);
        g.fill(left + 11, top + 11, left + 19, top + 17, dot);
        g.drawString(font, "QUICK CLIP", left + 26, top + 10, 0xFFFFFFFF);
        String stats = String.format("%.0fs ready  %.0f MB", Recorder.bufferedSeconds, Recorder.bufferedMB);
        g.drawString(font, stats, left + W - 10 - font.width(stats), top + 10, 0xFF8F97B8);

        // How full the recording is
        double full = Math.min(1.0, Recorder.bufferedSeconds / Config.seconds);
        g.fill(left + 10, top + 26, left + W - 10, top + 32, 0xFF2B2F42);
        g.fillGradient(left + 10, top + 26, left + 10 + (int) ((W - 20) * full), top + 32, 0xFFFF7A59, 0xFFFF3B6B);

        g.drawString(font, "PRESETS", left + 10, top + 46, 0xFF8F97B8);
        g.drawString(font, "ADVANCED", left + 10, top + 84, 0xFF8F97B8);
        g.drawCenteredString(font, "F8 save clip  |  J menu", left + W / 2, top + 174, 0xFF8F97B8);
    }

    private static void openFolder() {
        try {
            Files.createDirectories(Recorder.folder());
            new ProcessBuilder("explorer.exe", Recorder.folder().toString()).start();
        } catch (IOException ignored) {
        }
    }

    @Override
    public void onClose() {
        Config.save();
        super.onClose();
    }
}
