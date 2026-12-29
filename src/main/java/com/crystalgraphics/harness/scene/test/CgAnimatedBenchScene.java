package com.crystalgraphics.harness.scene.test;

import java.io.IOException;
import java.io.UncheckedIOException;
import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.logging.Logger;

import com.crystalgraphics.api.canvas.CgCanvas;
import com.crystalgraphics.api.emoji.CgEmojiPacks;
import com.crystalgraphics.api.font.CgFont;
import com.crystalgraphics.api.font.CgFontFamily;
import com.crystalgraphics.api.font.CgFontStyle;
import com.crystalgraphics.api.text.CgText;
import com.crystalgraphics.harness.FrameInfo;
import com.crystalgraphics.harness.InteractiveSceneLifecycle;
import com.crystalgraphics.harness.config.HarnessContext;
import com.crystalgraphics.harness.util.HarnessFontUtil;
import com.crystalgraphics.media.image.CgImage;
import com.crystalgraphics.media.image.CgImages;
import com.crystalgraphics.media.image.codec.webp.CgWebpMux;
import com.crystalgraphics.render.stage.CgRenderStage;

/**
 * The animated image engine's load: 200 animated emoji (eight pictures in text) and 20 animated backgrounds (nineteen
 * of 128 pixels held decoded and one of 640x360 drawn whole, which streams). Prints the render thread's bytes allocated and time spent in
 * the draw, over the frames after {@code .warmup}; {@code -Dcrystalgraphics.harness.animatedBench.still=true} gives
 * every picture one frame, the baseline.
 */
public final class CgAnimatedBenchScene implements InteractiveSceneLifecycle {

    private static final Logger LOGGER = Logger.getLogger(CgAnimatedBenchScene.class.getName());
    private static final boolean STILL = Boolean.getBoolean("crystalgraphics.harness.animatedBench.still");
    private static final int WARMUP = Integer.getInteger("crystalgraphics.harness.animatedBench.warmup", 200);
    private static final int MEASURED = Integer.getInteger("crystalgraphics.harness.animatedBench.frames", 300);

    private final ThreadMXBean threads =
            (ThreadMXBean) ManagementFactory.getThreadMXBean();
    private CgRenderStage.Registration hud;
    private CgFont font;
    private CgText[] lines;
    private final CgImage[] backgrounds = new CgImage[20];
    private int frame;
    private long bytes, nanos;

    @Override
    public void init(HarnessContext ctx) {
        font = CgFont.load(HarnessFontUtil.resolveFontPath(HarnessFontUtil.LATIN_FONT), CgFontStyle.REGULAR, 18);
        CgFontFamily family = CgFontFamily.of(font);
        CgEmojiPacks.mount(writePack(Paths.get(ctx.getOutputDir(), "bench")));
        lines = new CgText[10];
        for (int i = 0; i < lines.length; i++) {
            StringBuilder line = new StringBuilder();
            for (int j = 0; j < 20; j++) line.append("<bench:e").append((i + j) % 8).append('>');
            lines[i] = CgText.of(line.toString()).family(family).size(32);
        }
        for (int i = 0; i < backgrounds.length; i++) {
            boolean large = i == backgrounds.length - 1;
            backgrounds[i] = CgImages.of("bench-" + i + ".webp",
                    large ? animation(640, 360, 60, i) : animation(128, 128, 12, i));
        }
        hud = CgRenderStage.HUD.register(0, f -> draw(f.canvas()));
    }

    private void draw(CgCanvas canvas) {
        long allocated = threads.getCurrentThreadAllocatedBytes(), start = System.nanoTime();
        int small = backgrounds.length - 1;
        for (int i = 0; i < small; i++) {
            canvas.box(8 + (i % 10) * 90, 8 + (i / 10) * 90, 80, 80).fill(backgrounds[i]).draw();
        }
        // Large enough to decode whole, which is over the resident budget
        canvas.box(720, 200, 640, 360).fill(backgrounds[small]).draw();
        for (int i = 0; i < lines.length; i++) canvas.text(lines[i], 8, 200 + i * 40, 0xFFFFFFFF);
        long took = System.nanoTime() - start;
        long made = threads.getCurrentThreadAllocatedBytes() - allocated;
        frame++;
        if (frame > WARMUP && frame <= WARMUP + MEASURED) {
            bytes += made;
            nanos += took;
        }
        if (frame == WARMUP + MEASURED) {
            LOGGER.info(String.format(Locale.ROOT, "[animated-bench] %s: %d frames, %.1f bytes and %.3f ms a frame in the draw",
                    STILL ? "still" : "animated", MEASURED, (double) bytes / MEASURED, nanos / 1e6 / MEASURED));
        }
    }

    private static Path writePack(Path folder) {
        try {
            Files.createDirectories(folder);
            for (int i = 0; i < 8; i++) {
                Files.write(folder.resolve("e" + i + ".webp"), animation(64, 64, 10 + i, i));
            }
            return folder;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** A bar sweeping across a tinted ground, 50 ms a frame. */
    private static byte[] animation(int w, int h, int frames, int hue) {
        CgWebpMux mux = new CgWebpMux(w, h);
        if (STILL) frames = 1;
        byte[] canvas = new byte[w * h * 4];
        for (int f = 0; f < frames; f++) {
            int bar = f * w / frames;
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int at = (y * w + x) * 4;
                    boolean on = x >= bar && x < bar + w / 6;
                    canvas[at] = (byte) (on ? 255 : 40 + hue * 11);
                    canvas[at + 1] = (byte) (on ? 220 : 60 + (y * 120 / h));
                    canvas[at + 2] = (byte) (on ? 80 : 200 - hue * 7);
                    canvas[at + 3] = -1;
                }
            }
            mux.add(canvas, 50);
        }
        return mux.finish(0);
    }

    @Override
    public void render(HarnessContext ctx, FrameInfo info) {
    }

    @Override
    public void dispose() {
        if (hud != null) hud.close();
        for (CgImage image : backgrounds) if (image != null) image.release();
        if (font != null) font.dispose();
    }

    @Override
    public boolean isRunning() {
        return true;
    }

    @Override
    public boolean uses3DCamera() {
        return true;
    }

    @Override
    public boolean shouldShutdownOnComplete() {
        return true;
    }
}
