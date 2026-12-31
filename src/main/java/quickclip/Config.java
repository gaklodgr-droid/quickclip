package quickclip;

import java.io.*;
import java.nio.file.*;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

public class Config {
    public static volatile boolean enabled = true;
    public static volatile int seconds = 30, fps = 20, scale = 2;
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("quickclip.properties");

    static {
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(FILE)) {
            p.load(in);
            enabled = Boolean.parseBoolean(p.getProperty("enabled", "true"));
            seconds = Math.clamp(Integer.parseInt(p.getProperty("seconds", "30")), 15, 120);
            fps = Math.clamp(Integer.parseInt(p.getProperty("fps", "20")), 10, 30);
            scale = Math.clamp(Integer.parseInt(p.getProperty("scale", "2")), 1, 4);
        } catch (IOException | NumberFormatException ignored) {
        }
    }

    public static void save() {
        Properties p = new Properties();
        p.setProperty("enabled", "" + enabled);
        p.setProperty("seconds", "" + seconds);
        p.setProperty("fps", "" + fps);
        p.setProperty("scale", "" + scale);
        try (OutputStream out = Files.newOutputStream(FILE)) {
            p.store(out, null);
        } catch (IOException ignored) {
        }
    }
}
