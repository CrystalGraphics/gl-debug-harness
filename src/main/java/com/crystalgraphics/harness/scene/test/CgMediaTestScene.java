package com.crystalgraphics.harness.scene.test;

import com.crystalgraphics.api.material.CgMaterial;
import com.crystalgraphics.api.material.CgMaterialInstance;
import com.crystalgraphics.api.mesh.CgMesh;
import com.crystalgraphics.api.texture.CgTexture;
import com.crystalgraphics.api.vertex.CgVertexFormat;
import com.crystalgraphics.camera.CgCamera;
import com.crystalgraphics.harness.FrameInfo;
import com.crystalgraphics.harness.HarnessSceneLifecycle;
import com.crystalgraphics.harness.config.HarnessContext;
import com.crystalgraphics.harness.tool.DeviceErrors;
import com.crystalgraphics.harness.util.HarnessTarget;
import com.crystalgraphics.job.CgJobLoop;
import com.crystalgraphics.job.reply.CgReply;
import com.crystalgraphics.media.CgMedia;
import com.crystalgraphics.media.CgMediaPicture;
import com.crystalgraphics.media.CgMediaPlayer;
import com.crystalgraphics.media.gpu.CgVideoTexture;
import com.crystalgraphics.media.video.CgVideoFrame;
import com.crystalgraphics.platform.PlatformServiceHarness;
import com.crystalgraphics.render.CgRenderer;
import com.crystalgraphics.render.draw.CgOrder;
import com.crystalgraphics.render.graph.CgGraphTexture;
import com.crystalgraphics.render.graph.CgLoad;
import com.crystalgraphics.render.graph.CgRasterPass;
import com.crystalgraphics.render.graph.CgRecording;
import org.joml.Matrix4f;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * Video pictures on the GPU: made-up frames of each layout (planar, NV12, 10 bit, P010, 4:4:4), red over blue, converted
 * and read back; a turned frame and a woven one; a PQ grey tone mapped; one H.264 file decoded and drawn through {@code CgMediaPlayer.frame()}, and one with an ASS track drawn over it.
 * Prints {@code [media] PASS} or {@code FAIL}; run it on {@code gl} and {@code vulkan}, and on Windows with
 * {@code -Dcrystalgraphics.media.hardware=on} too, where the file's picture stays on the card (zero copy).
 */
public class CgMediaTestScene implements HarnessSceneLifecycle {

    private static final int W = 64, H = 48, MARGIN = 8, TOLERANCE = 3;
    private static final int[] TOP = {220, 40, 30}, BOTTOM = {30, 60, 200};

    /** A layout to make a frame in: matrix and primaries as ISO/IEC 23091 numbers them. */
    private record Layout(String name, int depth, boolean semiPlanar, boolean halved, boolean full, int matrix) {
    }

    private static final Layout[] LAYOUTS = {
            new Layout("i420 bt709", 8, false, true, false, 1),
            new Layout("nv12 bt601", 8, true, true, false, 6),
            new Layout("10 bit bt709", 10, false, true, false, 1),
            new Layout("p010 bt2020", 10, true, true, false, 9),
            new Layout("i444 full bt601", 8, false, false, true, 5),
    };

    private final List<CgVideoTexture> pictures = new ArrayList<>();
    private final List<CgMaterialInstance> materials = new ArrayList<>();
    private CgMediaPlayer player, subtitled;
    private CgMesh square;

    @Override
    public void init(HarnessContext ctx) {
        square = CgMesh.build(CgVertexFormat.SPATIAL, m -> {
            int a = m.vertex().position(0, 0, 0).normal(0, 0, 1).uv(0, 0).end();
            int b = m.vertex().position(1, 0, 0).normal(0, 0, 1).uv(1, 0).end();
            int c = m.vertex().position(1, 1, 0).normal(0, 0, 1).uv(1, 1).end();
            int d = m.vertex().position(0, 1, 0).normal(0, 0, 1).uv(0, 1).end();
            m.quad(a, b, c, d);
        });
    }

    @Override
    public void render(HarnessContext ctx, FrameInfo frame) {
        int w = ctx.getScreenWidth(), h = ctx.getScreenHeight();
        List<CgTexture> textures = new ArrayList<>();
        for (Layout layout : LAYOUTS) textures.add(show(made(layout)));
        textures.add(show(pqGrey()));
        textures.add(decoded());
        CgMediaPicture snapshot = snapshot();
        textures.add(thumbnail());
        textures.add(subtitled());
        textures.add(show(turned()));
        textures.add(show(woven()));

        HarnessTarget target = HarnessTarget.create(w, h, false);
        target.bind();
        try {
            target.clear(0f, 0f, 0f, 1f);
            CgRenderer.executeNow(record(w, h, textures));
            target.captureToFile(ctx.getOutputDir(), "media.png");
        } finally {
            target.unbind();
            target.delete();
        }
        report(ctx, DeviceErrors.checkAndLog("media"), textures, snapshot);
    }

    private CgTexture show(CgVideoFrame frame) {
        CgVideoTexture picture = new CgVideoTexture();
        pictures.add(picture);
        CgRecording recording = new CgRecording();
        picture.show(frame, recording);
        CgRenderer.executeNow(recording);
        return picture.texture();
    }

    /** The file's first picture, waited for: the player reads and decodes on its own threads. */
    private CgTexture decoded() {
        player = CgMedia.open("harness:media/h264-aac.mp4");
        long until = System.currentTimeMillis() + 5000;
        CgRecording recording = new CgRecording();
        CgTexture[] picture = new CgTexture[1];
        Thread painter = new Thread(() -> {
            try {
                while (picture[0] == null && player.error() == null && System.currentTimeMillis() < until) {
                    picture[0] = player.frame(recording);
                    Thread.sleep(5);
                }
                // Again from a seek: only what is decoded once something draws stays on the card, where it can
                for (double to : new double[] {0.5, 0}) {
                    player.seek(to);
                    for (long at = System.currentTimeMillis() + 1500; System.currentTimeMillis() < at; Thread.sleep(5)) {
                        CgJobLoop.current().drain();
                        player.frame(recording);
                    }
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        painter.start();
        try {
            painter.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        CgRenderer.executeNow(recording);
        return picture[0];
    }

    /**
     * A red square an ASS event draws from 10, 10 to 30, 30 of a 96 by 64 picture, shown at twice that: the picture
     * is composed at the size shown.
     */
    private CgTexture subtitled() {
        subtitled = CgMedia.open("harness:media/ass.mkv");
        CgRecording recording = new CgRecording();
        CgTexture picture = null;
        // Long enough for libass to read the system's fonts, which nothing here is told of
        for (long until = System.currentTimeMillis() + 3000; System.currentTimeMillis() < until; pause()) {
            CgJobLoop.current().drain();
            if (subtitled.textTracks().isEmpty()) continue;
            subtitled.textTrack(0);
            CgTexture shown = subtitled.frame(recording, 192, 128);
            if (shown != null) picture = shown;
        }
        CgRenderer.executeNow(recording);
        return picture;
    }

    private CgMediaPicture snapshot() {
        CgReply<CgMediaPicture> reply = player.snapshot();
        for (long until = System.currentTimeMillis() + 5000; !reply.isDone() && System.currentTimeMillis() < until; ) {
            CgJobLoop.current().drain();
            pause();
        }
        return reply.isDone() && reply.error() == null ? reply.result() : null;
    }

    private CgTexture thumbnail() {
        CgTexture picture = null;
        for (long until = System.currentTimeMillis() + 5000; picture == null && System.currentTimeMillis() < until; ) {
            picture = player.thumbnails().at(0);
            pause();
        }
        return picture;
    }

    private static void pause() {
        try {
            Thread.sleep(5);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static CgVideoFrame made(Layout layout) {
        int size = 32, chroma = layout.halved() ? 16 : 32, bytes = layout.depth() > 8 ? 2 : 1;
        CgVideoFrame frame = new CgVideoFrame();
        frame.describe(0, 0, size, size, layout.depth());
        frame.colour(layout.matrix(), layout.full(), 1, 1, 2);
        frame.plane(0, size, size, size * size * bytes);
        if (layout.semiPlanar()) {
            frame.semiPlanar(true);
            frame.plane(1, chroma, chroma, chroma * chroma * 2 * bytes);
        } else {
            frame.plane(1, chroma, chroma, chroma * chroma * bytes);
            frame.plane(2, chroma, chroma, chroma * chroma * bytes);
        }
        ByteBuffer out = frame.pixels(frame.bytes());
        int[] top = yuv(layout, TOP), bottom = yuv(layout, BOTTOM);
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) put(out, layout, (y < size / 2 ? top : bottom)[0]);
        if (layout.semiPlanar()) {
            for (int y = 0; y < chroma; y++) {
                int[] c = y < chroma / 2 ? top : bottom;
                for (int x = 0; x < chroma; x++) {
                    put(out, layout, c[1]);
                    put(out, layout, c[2]);
                }
            }
        } else {
            for (int plane = 1; plane <= 2; plane++) {
                for (int y = 0; y < chroma; y++) {
                    for (int x = 0; x < chroma; x++) put(out, layout, (y < chroma / 2 ? top : bottom)[plane]);
                }
            }
        }
        out.flip();
        return frame;
    }

    /** Red over blue, to be shown a quarter turn clockwise: blue on the left, red on the right. */
    private static CgVideoFrame turned() {
        CgVideoFrame frame = made(LAYOUTS[0]);
        frame.shape(90, 1, false);
        return frame;
    }

    /** Fields of two greys in turn, which deinterlacing blends into one. */
    private static CgVideoFrame woven() {
        CgVideoFrame frame = new CgVideoFrame();
        frame.describe(0, 0, 32, 32, 8);
        frame.colour(1, false, 1, 1, 2);
        frame.plane(0, 32, 32, 32 * 32);
        frame.plane(1, 16, 16, 16 * 16);
        frame.plane(2, 16, 16, 16 * 16);
        frame.shape(0, 1, true);
        ByteBuffer out = frame.pixels(frame.bytes());
        for (int i = 0; i < 32 * 32; i++) out.put((byte) (i / 32 % 2 == 0 ? 60 : 180));
        for (int i = 0; i < 2 * 16 * 16; i++) out.put((byte) 128);
        out.flip();
        return frame;
    }

    private static void put(ByteBuffer out, Layout layout, int code) {
        if (layout.depth() == 8) {
            out.put((byte) code);
            return;
        }
        // P010 keeps its bits at the top of the 16
        int stored = layout.semiPlanar() ? code << (16 - layout.depth()) : code;
        out.put((byte) stored).put((byte) (stored >> 8));
    }

    /** {@code rgb}'s Y, U and V as the layout stores them, by the standards' own equations. */
    private static int[] yuv(Layout layout, int[] rgb) {
        double kr = layout.matrix() == 1 ? 0.2126 : layout.matrix() == 9 ? 0.2627 : 0.299;
        double kb = layout.matrix() == 1 ? 0.0722 : layout.matrix() == 9 ? 0.0593 : 0.114;
        double r = rgb[0] / 255.0, g = rgb[1] / 255.0, b = rgb[2] / 255.0;
        double y = kr * r + (1 - kr - kb) * g + kb * b;
        double u = (b - y) / (2 * (1 - kb)), v = (r - y) / (2 * (1 - kr));
        double step = 1 << (layout.depth() - 8), top = (1 << layout.depth()) - 1;
        if (layout.full()) {
            return new int[] {(int) Math.round(y * top), (int) Math.round(u * top + 128 * step),
                    (int) Math.round(v * top + 128 * step)};
        }
        return new int[] {(int) Math.round((16 + 219 * y) * step), (int) Math.round((128 + 224 * u) * step),
                (int) Math.round((128 + 224 * v) * step)};
    }

    /** A 10 bit PQ frame of 203 nits, HDR's white, which lands a little under SDR's. */
    private static CgVideoFrame pqGrey() {
        CgVideoFrame frame = new CgVideoFrame();
        frame.describe(0, 0, 32, 32, 10);
        frame.colour(9, false, 9, 16, 2);
        frame.plane(0, 32, 32, 32 * 32 * 2);
        frame.plane(1, 16, 16, 16 * 16 * 2);
        frame.plane(2, 16, 16, 16 * 16 * 2);
        ByteBuffer out = frame.pixels(frame.bytes());
        int y = (int) Math.round((16 + 219 * 0.5807) * 4);
        for (int i = 0; i < 32 * 32; i++) out.put((byte) y).put((byte) (y >> 8));
        for (int i = 0; i < 2 * 16 * 16; i++) out.put((byte) 0).put((byte) 2);
        out.flip();
        return frame;
    }

    private static int left(int quad) {
        return MARGIN + quad * (W + MARGIN);
    }

    private CgRecording record(int w, int h, List<CgTexture> textures) {
        CgRecording rec = new CgRecording();
        CgCamera constants = new CgCamera().resolution(w, h);
        constants.projection().set(CgCamera.orthographicMatrix(new Matrix4f(), 0, w, h, 0, -1, 1));
        CgRasterPass pass = rec.raster("mediaTestScene").color(CgGraphTexture.current(), CgLoad.load())
                .camera(constants).order(CgOrder.LOOKBACK);
        for (int q = 0; q < textures.size(); q++) {
            if (textures.get(q) == null) continue;
            CgMaterialInstance m = CgMaterial.load("assets/harness/shader/cooked_texture_test.shader").instance();
            materials.add(m);
            m.sampler("_MainTex", 0, textures.get(q));
            pass.draw(square, m).customData(0, left(q), MARGIN, W, 0f);
        }
        pass.end();
        return rec;
    }

    private void report(HarnessContext ctx, boolean glErrors, List<CgTexture> textures, CgMediaPicture snapshot) {
        if (glErrors || PlatformServiceHarness.validationErrors() > 0) {
            System.out.println("[media] FAIL: device errors, logged above");
            return;
        }
        BufferedImage picture;
        try {
            picture = ImageIO.read(new File(ctx.getOutputDir(), "media.png"));
        } catch (IOException e) {
            System.out.println("[media] FAIL: the capture could not be read: " + e);
            return;
        }
        List<String> wrong = new ArrayList<>();
        // The test's quad shows a texture's first row at its top, as the canvas draws an image
        for (int q = 0; q < LAYOUTS.length; q++) {
            check(wrong, LAYOUTS[q].name() + " top", picture.getRGB(left(q) + W / 2, MARGIN + H / 4), TOP);
            check(wrong, LAYOUTS[q].name() + " bottom", picture.getRGB(left(q) + W / 2, MARGIN + 3 * H / 4), BOTTOM);
        }
        int grey = picture.getRGB(left(LAYOUTS.length) + W / 2, MARGIN + H / 2);
        int r = grey >> 16 & 0xFF, g = grey >> 8 & 0xFF, b = grey & 0xFF;
        if (r < 225 || r > 252 || Math.abs(r - g) > TOLERANCE || Math.abs(r - b) > TOLERANCE) {
            wrong.add("PQ white came out " + r + "," + g + "," + b);
        }
        int turnedAt = left(LAYOUTS.length + 4);
        check(wrong, "the turned frame's left", picture.getRGB(turnedAt + W / 4, MARGIN + H / 2), BOTTOM);
        check(wrong, "the turned frame's right", picture.getRGB(turnedAt + 3 * W / 4, MARGIN + H / 2), TOP);
        for (int y = H / 4; y < H; y += H / 4) {
            check(wrong, "the woven frame at " + y, picture.getRGB(left(LAYOUTS.length + 5) + W / 2, MARGIN + y),
                    new int[] {121, 121, 121});
        }
        CgTexture file = textures.get(LAYOUTS.length + 1), thumbnail = textures.get(LAYOUTS.length + 2);
        if (textures.get(LAYOUTS.length + 3) == null) {
            wrong.add("the subtitled file gave no picture");
        } else if (textures.get(LAYOUTS.length + 3).getWidth() != 192) {
            wrong.add("the subtitled picture is " + textures.get(LAYOUTS.length + 3).getWidth() + " wide, not 192");
        } else {
            check(wrong, "the subtitle", picture.getRGB(left(LAYOUTS.length + 3) + 13, MARGIN + 15), new int[] {255, 0, 0});
        }
        if (file == null) {
            wrong.add("the H.264 file gave no picture: " + (player.error() == null ? "in time" : player.error().message()));
        } else if (file.getWidth() != 96 || file.getHeight() != 64) {
            wrong.add("the H.264 picture is " + file.getWidth() + "x" + file.getHeight());
        }
        // The first picture three ways: drawn by the shader, converted on the CPU, and as its thumbnail
        if (file != null) {
            int drawn = picture.getRGB(left(LAYOUTS.length + 1) + W / 2, MARGIN + H / 2);
            int[] expected = {drawn >> 16 & 0xFF, drawn >> 8 & 0xFF, drawn & 0xFF};
            if (snapshot == null || snapshot.width() != 96 || snapshot.height() != 64) {
                wrong.add("no snapshot of the file");
            } else {
                int at = (32 * 96 + 48) * 4;
                byte[] rgba = snapshot.rgba();
                check(wrong, "the snapshot's middle", (rgba[at] & 0xFF) << 16 | (rgba[at + 1] & 0xFF) << 8
                        | rgba[at + 2] & 0xFF, expected);
            }
            if (thumbnail == null || thumbnail.getWidth() != 160 || thumbnail.getHeight() != 107) {
                wrong.add("no thumbnail of the file");
            } else {
                check(wrong, "the thumbnail's middle",
                        picture.getRGB(left(LAYOUTS.length + 2) + W / 2, MARGIN + H / 2), expected);
            }
        }
        System.out.println(wrong.isEmpty() ? "[media] PASS: every layout converts, and the file decodes"
                : "[media] FAIL: " + String.join("; ", wrong));
    }

    private static void check(List<String> wrong, String what, int argb, int[] expected) {
        int r = argb >> 16 & 0xFF, g = argb >> 8 & 0xFF, b = argb & 0xFF;
        if (Math.abs(r - expected[0]) > TOLERANCE || Math.abs(g - expected[1]) > TOLERANCE
                || Math.abs(b - expected[2]) > TOLERANCE) {
            wrong.add(what + " is " + r + "," + g + "," + b + ", not " + expected[0] + "," + expected[1] + "," + expected[2]);
        }
    }

    @Override
    public void dispose() {
        if (player != null) player.release();
        if (subtitled != null) subtitled.release();
        for (CgVideoTexture picture : pictures) picture.release();
        for (CgMaterialInstance m : materials) m.delete();
        if (square != null) square.release();
    }
}
