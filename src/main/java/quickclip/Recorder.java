package quickclip;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;

public class Recorder {
    private record Frame(long time, byte[] jpeg, int width, int height) {}

    private static final long MAX_BYTES = 300L * 1024 * 1024;
    // Only the worker thread touches these
    private static final ArrayDeque<Frame> frames = new ArrayDeque<>();
    private static long bytes;

    private static final ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
        Thread t = new Thread(task, "quickclip");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });
    private static final AtomicInteger waiting = new AtomicInteger();
    private static long last;

    // Called once per frame on the render thread
    public static void capture(Minecraft mc) {
        if (!Config.enabled || mc.level == null) return;
        long now = System.nanoTime();
        // Skip frames if the PC can't keep up
        if (now - last < 1_000_000_000L / Config.fps || waiting.get() >= 2) return;
        last = now;

        RenderTarget target = mc.getMainRenderTarget();
        int scale = Config.scale;
        boolean fits = target.width % scale == 0 && target.height % scale == 0;
        int gpuScale = fits ? scale : 1;
        int rest = fits ? 1 : scale;
        waiting.incrementAndGet();
        Screenshot.takeScreenshot(target, gpuScale, image -> {
            int w = image.getWidth(), h = image.getHeight();
            int[] pixels;
            try (image) {
                pixels = image.getPixelsABGR();
            }
            worker.execute(() -> {
                try {
                    encode(now, pixels, w, h, rest);
                } finally {
                    waiting.decrementAndGet();
                }
            });
        });
    }

    private static void encode(long time, int[] pixels, int w, int h, int step) {
        int outW = w / step, outH = h / step;
        int[] rgb = new int[outW * outH];
        for (int y = 0; y < outH; y++) {
            for (int x = 0; x < outW; x++) {
                int p = pixels[y * step * w + x * step];
                rgb[y * outW + x] = (p & 0xFF) << 16 | (p & 0xFF00) | (p >> 16 & 0xFF);
            }
        }
        BufferedImage out = new BufferedImage(outW, outH, BufferedImage.TYPE_INT_RGB);
        out.setRGB(0, 0, outW, outH, rgb, 0, outW);
        try {
            ByteArrayOutputStream data = new ByteArrayOutputStream();
            ImageIO.write(out, "jpg", data);
            Frame frame = new Frame(time, data.toByteArray(), outW, outH);
            Frame newest = frames.peekLast();
            // A resized window starts a new recording
            if (newest != null && (newest.width != outW || newest.height != outH)) reset();
            frames.add(frame);
            bytes += frame.jpeg.length;
            while (!frames.isEmpty() && (time - frames.peekFirst().time > Config.seconds * 1_000_000_000L || bytes > MAX_BYTES)) {
                bytes -= frames.removeFirst().jpeg.length;
            }
        } catch (IOException ignored) {
        }
    }

    private static void reset() {
        frames.clear();
        bytes = 0;
    }

    public static void clear() {
        worker.execute(Recorder::reset);
    }

    public static void saveClip(Minecraft mc) {
        Path folder = mc.gameDirectory.toPath().resolve("clips");
        worker.execute(() -> {
            String message;
            try {
                if (frames.size() < 2) {
                    message = "Nothing recorded yet";
                } else {
                    Files.createDirectories(folder);
                    String name = "clip-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")) + ".avi";
                    List<byte[]> list = new ArrayList<>();
                    for (Frame f : frames) list.add(f.jpeg);
                    double length = (frames.peekLast().time - frames.peekFirst().time) / 1e9;
                    Avi.write(folder.resolve(name), list, frames.peekLast().width, frames.peekLast().height, (list.size() - 1) / length);
                    message = "Saved clips/" + name;
                }
            } catch (IOException e) {
                message = "Could not save the clip: " + e.getMessage();
            }
            String text = message;
            mc.execute(() -> {
                if (mc.player != null) mc.player.displayClientMessage(Component.literal(text), false);
            });
        });
    }
}
