package quickclip;

import java.io.IOException;
import java.nio.file.Files;
import java.util.function.Supplier;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class ConfigScreen extends Screen {
    public ConfigScreen() {
        super(Component.literal("Quick Clip"));
    }

    @Override
    protected void init() {
        row(0, () -> "Recording: " + (Config.enabled ? "ON" : "OFF"), () -> Config.enabled = !Config.enabled);
        row(1, () -> "Clip length: " + Config.seconds + "s", () -> Config.seconds = Config.seconds >= 120 ? 15 : Config.seconds * 2);
        row(2, () -> "Clip FPS: " + Config.fps, () -> Config.fps = Config.fps >= 30 ? 10 : Config.fps + 5);
        row(3, () -> "Size: " + Config.height + "p",
                () -> Config.height = Config.height == 360 ? 480 : Config.height == 480 ? 720 : Config.height == 720 ? 1080 : 360);
        row(4, () -> "Picture quality: " + Config.quality + "%",
                () -> Config.quality = Config.quality == 75 ? 85 : Config.quality == 85 ? 90 : Config.quality == 90 ? 95 : 75);
        row(5, () -> "Open clips folder", ConfigScreen::openFolder);
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
                .bounds(width / 2 - 100, height / 4 + 158, 200, 20).build());
    }

    private void row(int n, Supplier<String> label, Runnable change) {
        addRenderableWidget(Button.builder(Component.literal(label.get()), b -> {
            change.run();
            b.setMessage(Component.literal(label.get()));
        }).bounds(width / 2 - 100, height / 4 + n * 24, 200, 20).build());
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
        Recorder.clear();
        super.onClose();
    }
}
