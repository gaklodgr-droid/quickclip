package quickclip;

import java.io.*;
import java.nio.file.*;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

public class Config {
    public static volatile boolean enabled = true;
    public static volatile int seconds = 30, fps = 15, height = 720, quality = 90, memory = 300;
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("quickclip3.properties");

    static {
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(FILE)) {
            p.load(in);
            enabled = Boolean.parseBoolean(p.getProperty("enabled", "true"));
            seconds = Math.clamp(Integer.parseInt(p.getProperty("seconds", "30")), 15, 120);
            fps = Math.clamp(Integer.parseInt(p.getProperty("fps", "15")), 10, 60);
            height = Math.clamp(Integer.parseInt(p.getProperty("height", "720")), 0, 1080);
            memory = Math.clamp(Integer.parseInt(p.getProperty("memory", "300")), 300, 1000);
            quality = Math.clamp(Integer.parseInt(p.getProperty("quality", "90")), 75, 100);
        } catch (IOException | NumberFormatException ignored) {
        }
    }

    public static void save() {
        Properties p = new Properties();
        p.setProperty("enabled", "" + enabled);
        p.setProperty("seconds", "" + seconds);
        p.setProperty("fps", "" + fps);
        p.setProperty("height", "" + height);
        p.setProperty("memory", "" + memory);
        p.setProperty("quality", "" + quality);
        try (OutputStream out = Files.newOutputStream(FILE)) {
            p.store(out, null);
        } catch (IOException ignored) {
        }
    }
}
