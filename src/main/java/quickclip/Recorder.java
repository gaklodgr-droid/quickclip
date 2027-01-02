package quickclip;

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.nio.ByteBuffer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL30;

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

    private static final int[] buffers = new int[2];
    private static final long[] times = new long[2];
    private static int fbo, texture, width, height, slot;
    private static ByteBuffer pixels;

    public static Path folder() {
        return Path.of(System.getProperty("user.home"), "Videos", "MinecraftClips");
    }

    // Called once per frame on the render thread
    public static void capture(Minecraft mc) {
        if (!Config.enabled || mc.level == null) return;
        long now = System.nanoTime();
        if (now - last < 1_000_000_000L / Config.fps || waiting.get() >= 2) return;
        last = now;

        int srcW = mc.getWindow().getWidth(), srcH = mc.getWindow().getHeight();
        if (srcW < 64 || srcH < 64) return;
        int h = Math.min(Config.height, srcH) & ~1;
        int w = (int) ((long) srcW * h / srcH) & ~3;

        // Remember the game's graphics settings so they can be put back
        int read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int draw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int tex = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        int pack = GL11.glGetInteger(GL21.GL_PIXEL_PACK_BUFFER_BINDING);
        int row = GL11.glGetInteger(GL11.GL_PACK_ROW_LENGTH);
        int align = GL11.glGetInteger(GL11.GL_PACK_ALIGNMENT);
        int skipX = GL11.glGetInteger(GL11.GL_PACK_SKIP_PIXELS);
        int skipY = GL11.glGetInteger(GL11.GL_PACK_SKIP_ROWS);
        boolean scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);

        if (w != width || h != height) resize(w, h);

        GL11.glDisable(GL11.GL_SCISSOR_TEST);
        GL11.glPixelStorei(GL11.GL_PACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 4);
        GL11.glPixelStorei(GL11.GL_PACK_SKIP_PIXELS, 0);
        GL11.glPixelStorei(GL11.GL_PACK_SKIP_ROWS, 0);

        // Shrink on the graphics card
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, 0);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, fbo);
        GL30.glBlitFramebuffer(0, 0, srcW, srcH, 0, 0, w, h, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR);

        // Start copying this frame; it is collected next time so the game never waits
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, fbo);
        GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, buffers[slot]);
        GL11.glReadPixels(0, 0, w, h, GL12.GL_BGR, GL11.GL_UNSIGNED_BYTE, 0L);
        times[slot] = now;
        slot ^= 1;

        if (times[slot] != 0) {
            GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, buffers[slot]);
            pixels.clear();
            GL15.glGetBufferSubData(GL21.GL_PIXEL_PACK_BUFFER, 0L, pixels);
            byte[] data = new byte[w * h * 3];
            pixels.get(data);
            long time = times[slot];
            waiting.incrementAndGet();
            worker.execute(() -> {
                try {
                    encode(time, data, w, h);
                } finally {
                    waiting.decrementAndGet();
                }
            });
        }

        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, draw);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, tex);
        GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, pack);
        GL11.glPixelStorei(GL11.GL_PACK_ROW_LENGTH, row);
        GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, align);
        GL11.glPixelStorei(GL11.GL_PACK_SKIP_PIXELS, skipX);
        GL11.glPixelStorei(GL11.GL_PACK_SKIP_ROWS, skipY);
        if (scissor) GL11.glEnable(GL11.GL_SCISSOR_TEST);
    }

    private static void resize(int w, int h) {
        if (fbo == 0) {
            fbo = GL30.glGenFramebuffers();
            texture = GL11.glGenTextures();
            buffers[0] = GL15.glGenBuffers();
            buffers[1] = GL15.glGenBuffers();
        }
        width = w;
        height = h;
        times[0] = times[1] = 0;
        pixels = BufferUtils.createByteBuffer(w * h * 3);
        GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, 0);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGB8, w, h, 0, GL11.GL_RGB, GL11.GL_UNSIGNED_BYTE, 0L);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, fbo);
        GL30.glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, texture, 0);
        for (int buffer : buffers) {
            GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, buffer);
            GL15.glBufferData(GL21.GL_PIXEL_PACK_BUFFER, (long) w * h * 3, GL15.GL_STREAM_READ);
        }
    }

    private static void encode(long time, byte[] data, int w, int h) {
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_3BYTE_BGR);
        byte[] target = ((DataBufferByte) out.getRaster().getDataBuffer()).getData();
        // OpenGL gives the rows upside down
        for (int y = 0; y < h; y++) {
            System.arraycopy(data, (h - 1 - y) * w * 3, target, y * w * 3, w * 3);
        }
        try {
            ByteArrayOutputStream jpeg = new ByteArrayOutputStream();
            ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
            ImageWriteParam settings = writer.getDefaultWriteParam();
            settings.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            settings.setCompressionQuality(Config.quality / 100f);
            try (ImageOutputStream stream = ImageIO.createImageOutputStream(jpeg)) {
                writer.setOutput(stream);
                writer.write(null, new IIOImage(out, null, null), settings);
            } finally {
                writer.dispose();
            }
            Frame frame = new Frame(time, jpeg.toByteArray(), w, h);
            Frame newest = frames.peekLast();
            if (newest != null && (newest.width != w || newest.height != h)) reset();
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
        Path folder = folder();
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
                    message = "Saved " + folder.resolve(name);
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
