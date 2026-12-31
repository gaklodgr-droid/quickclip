package quickclip;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.*;
import java.util.List;

// Writes JPEG frames into an AVI video, no extra programs needed
public class Avi {
    public static void write(Path file, List<byte[]> frames, int w, int h, double fps) throws IOException {
        int count = frames.size(), biggest = 0, movie = 4;
        for (byte[] f : frames) {
            biggest = Math.max(biggest, f.length);
            movie += 8 + f.length + (f.length & 1);
        }
        int rate = (int) Math.max(1, Math.round(fps * 1000));

        ByteBuffer b = ByteBuffer.allocate(224).order(ByteOrder.LITTLE_ENDIAN);
        id(b, "RIFF").putInt(216 + movie + 8 + count * 16);
        id(b, "AVI ");
        id(b, "LIST").putInt(192);
        id(b, "hdrl");
        id(b, "avih").putInt(56);
        b.putInt((int) (1_000_000_000L / rate)).putInt(0).putInt(0).putInt(0x10).putInt(count)
         .putInt(0).putInt(1).putInt(biggest).putInt(w).putInt(h).putInt(0).putInt(0).putInt(0).putInt(0);
        id(b, "LIST").putInt(116);
        id(b, "strl");
        id(b, "strh").putInt(56);
        id(b, "vids");
        id(b, "MJPG").putInt(0).putInt(0).putInt(0).putInt(1000).putInt(rate).putInt(0).putInt(count)
         .putInt(biggest).putInt(-1).putInt(0).putShort((short) 0).putShort((short) 0).putShort((short) w).putShort((short) h);
        id(b, "strf").putInt(40);
        b.putInt(40).putInt(w).putInt(h).putShort((short) 1).putShort((short) 24);
        id(b, "MJPG").putInt(w * h * 3).putInt(0).putInt(0).putInt(0).putInt(0);
        id(b, "LIST").putInt(movie);
        id(b, "movi");

        ByteBuffer index = ByteBuffer.allocate(8 + count * 16).order(ByteOrder.LITTLE_ENDIAN);
        id(index, "idx1").putInt(count * 16);
        try (OutputStream out = new BufferedOutputStream(Files.newOutputStream(file))) {
            out.write(b.array(), 0, b.position());
            int offset = 4;
            for (byte[] f : frames) {
                ByteBuffer head = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN);
                id(head, "00dc").putInt(f.length);
                out.write(head.array());
                out.write(f);
                if ((f.length & 1) != 0) out.write(0);
                id(index, "00dc").putInt(0x10).putInt(offset).putInt(f.length);
                offset += 8 + f.length + (f.length & 1);
            }
            out.write(index.array());
        }
    }

    private static ByteBuffer id(ByteBuffer b, String s) {
        for (int i = 0; i < 4; i++) b.put((byte) s.charAt(i));
        return b;
    }
}
