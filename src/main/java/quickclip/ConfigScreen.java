package quickclip;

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
        row(3, () -> "Size: " + (Config.scale == 1 ? "Full" : Config.scale == 2 ? "Half" : "Quarter"),
                () -> Config.scale = Config.scale >= 4 ? 1 : Config.scale * 2);
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
                .bounds(width / 2 - 100, height / 4 + 110, 200, 20).build());
    }

    private void row(int n, Supplier<String> label, Runnable change) {
        addRenderableWidget(Button.builder(Component.literal(label.get()), b -> {
            change.run();
            b.setMessage(Component.literal(label.get()));
        }).bounds(width / 2 - 100, height / 4 + n * 24, 200, 20).build());
    }

    @Override
    public void onClose() {
        Config.save();
        Recorder.clear();
        super.onClose();
    }
}
