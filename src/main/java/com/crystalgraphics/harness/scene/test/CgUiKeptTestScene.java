package com.crystalgraphics.harness.scene.test;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;
import javax.imageio.ImageIO;

import com.crystalgraphics.api.canvas.CgCanvas;
import com.crystalgraphics.api.canvas.CgKeptLayer;
import com.crystalgraphics.api.canvas.CgPicture;
import com.crystalgraphics.api.paint.effect.CgBackdropFilter;
import com.crystalgraphics.gpu.resource.CgFrameRing;
import com.crystalgraphics.harness.FrameInfo;
import com.crystalgraphics.harness.HarnessSceneLifecycle;
import com.crystalgraphics.harness.config.HarnessContext;
import com.crystalgraphics.harness.tool.DeviceErrors;
import com.crystalgraphics.harness.util.HarnessTarget;
import com.crystalgraphics.platform.PlatformServiceHarness;
import com.crystalgraphics.platform.rhi.CgRHI;
import com.crystalgraphics.render.graph.CgGraphTexture;
import com.crystalgraphics.render.graph.CgRasterPass;
import com.crystalgraphics.render.graph.CgRecording;
import com.crystalgraphics.render.host.CgStageHost;
import com.crystalgraphics.render.stage.CgRenderStage;

/**
 * Kept layers frame by frame: drawn whole, held (no pass reaches its texture), drawn under damage (every pass cut to
 * the damage, and the picture the same as one drawn whole), moved (held, the picture moved), a picture drawn inside
 * it moving (walked again, damaged only there), its thumbnail, glass flat inside it, and freed when idle. P4.1's UI9
 * gate; the picture step is P4.2's NR2.
 *
 * <p>Prints {@code [ui-kept] PASS} or {@code FAIL}; on Vulkan a validation error fails it.</p>
 */
public class CgUiKeptTestScene implements HarnessSceneLifecycle {

    private static final int W = 480, H = 320;
    private static final float X = 40, Y = 40, PW = 200, PH = 120;

    private final CgKeptLayer window = new CgKeptLayer();
    private final CgKeptLayer child = new CgKeptLayer();
    private final CgKeptLayer.Placement caret = new CgKeptLayer.Placement();
    /** A picture drawn in the window whose version the scene moves: an animated icon, as a kept layer sees one. */
    private final Ticking ticking = new Ticking();

    /** What the passes of the frame just drawn did to the window's texture: their count and damage rects. */
    private int windowPasses;
    private final List<int[]> damages = new ArrayList<>();
    private boolean walked;

    @Override
    public void init(HarnessContext ctx) {
    }

    @Override
    public void render(HarnessContext ctx, FrameInfo frame) {
        List<String> failures = new ArrayList<>();

        draw(ctx, 0f, 1L, 0, false, "drawn.png");
        if (!walked || windowPasses == 0) failures.add("the first walk drew nothing into the window");

        draw(ctx, 0f, 1L, 0, false, "held.png");
        System.out.println("[ui-kept] held: walked " + walked + ", " + windowPasses + " passes into its texture");
        if (walked || windowPasses != 0) failures.add("an unchanged kept layer recorded " + windowPasses + " passes");
        compare(ctx, "drawn.png", "held.png", 0, 0, "held", failures);

        draw(ctx, 0f, 2L, 30, false, "damaged.png");
        int area = 0;
        for (int[] d : damages) area = Math.max(area, d[2] * d[3]);
        System.out.println("[ui-kept] damaged: " + windowPasses + " passes, the largest damage " + area + " px of "
                + window.pictureWidth() * window.pictureHeight());
        if (windowPasses == 0 || damages.size() != windowPasses || area == 0
                || area >= window.pictureWidth() * window.pictureHeight()) {
            failures.add("a damaged walk's passes were not cut to its damage: " + damages.size() + " of " + windowPasses);
        }
        window.invalidate();
        draw(ctx, 0f, 2L, 30, false, "whole.png");
        compare(ctx, "damaged.png", "whole.png", 0, 0, "a damaged walk against one drawn whole", failures);

        draw(ctx, 37f, 2L, 30, false, "moved.png");
        if (walked) failures.add("a kept layer moved by translation was drawn again");
        compare(ctx, "whole.png", "moved.png", 37, 0, "moved", failures);

        // A picture drawn in it: held while its version stands; walked again, damaged only where it lies, once it moves
        draw(ctx, 0f, 2L, 30, false, null);
        if (walked) failures.add("held with its picture unchanged, it walked");
        ticking.version++;
        draw(ctx, 0f, 2L, 30, false, null);
        int pictureDamage = 0;
        for (int[] d : damages) pictureDamage = Math.max(pictureDamage, d[2] * d[3]);
        System.out.println("[ui-kept] its picture moved: walked " + walked + ", " + windowPasses + " passes, the largest "
                + "damage " + pictureDamage + " px");
        // Cut, never drawn whole; the caret, placed every walk, damages its own place in the same rect
        int whole = window.pictureWidth() * window.pictureHeight();
        if (!walked || windowPasses == 0 || damages.size() != windowPasses || pictureDamage == 0 || pictureDamage >= whole) {
            failures.add("a picture's version moving did not walk it again damaged only where the picture lies: walked "
                    + walked + ", " + damages.size() + " of " + windowPasses + " passes cut, " + pictureDamage + " px");
        }

        draw(ctx, 0f, 2L, 30, true, "thumbnail.png");
        checkThumbnail(ctx, failures);

        // Idle: a canvas frees it after 300 frames nobody asked
        for (int f = 0; f < 340; f++) draw(ctx, 0f, 2L, 30, false, null, false);
        System.out.println("[ui-kept] after 340 idle frames it holds a picture: " + window.hasPicture());
        if (window.hasPicture()) failures.add("an idle kept layer was not freed");
        report(failures, DeviceErrors.checkAndLog("ui-kept"));
    }

    private void draw(HarnessContext ctx, float dx, long revision, int caretX, boolean thumb, @Nullable String file) {
        draw(ctx, dx, revision, caretX, thumb, file, true);
    }

    /** One frame: the window at {@code dx}, its contents at {@code revision} with the caret {@code caretX} in. */
    private void draw(HarnessContext ctx, float dx, long revision, int caretX, boolean thumb, @Nullable String file,
                      boolean walk) {
        HarnessTarget target = HarnessTarget.create(W, H, false);
        target.bind();
        target.clear(0.05f, 0.05f, 0.07f, 1f);
        walked = false;
        CgRenderStage.Registration drawing = CgRenderStage.HUD.register(100, frame -> {
            CgCanvas c = frame.canvas();
            c.fill(0, 0, W, H, 0xFF181A20);
            if (!walk) return;
            try (CgKeptLayer.Walk w = c.kept(window, X + dx, Y, PW, PH, revision)) {
                walked = w.draws();
                if (w.draws()) contents(c, w, caretX);
            }
            if (thumb) c.thumbnail(window, 300, 200, 50, 30);
        });
        CgRenderStage.Registration counting = CgRenderStage.HUD.register(200, frame -> count(frame.recording()));
        CgStageHost.fireOverlay(CgRenderStage.HUD, W, H, 1f, target.external());
        drawing.close();
        counting.close();
        CgFrameRing.endFrame();
        if (file != null) target.captureToFile(ctx.getOutputDir(), file);
        target.unbind();
        target.delete();
    }

    /** The window: a panel, a block, a caret placed by its tenant, a kept child, and glass, which draws flat here. */
    private void contents(CgCanvas c, CgKeptLayer.Walk w, int caretX) {
        c.fill(X, Y, PW, PH, 0xFF305080);
        c.fill(X + 10, Y + 10, 80, 40, 0xFFE0A030);
        caret.place(w, X + 20 + caretX, Y + 70, 4, 20);
        c.fill(X + 20 + caretX, Y + 70, 4, 20, 0xFFFFFFFF);
        try (CgKeptLayer.Walk inner = c.kept(child, X + 120, Y + 60, 60, 40, 1L)) {
            if (inner.draws()) c.fill(X + 120, Y + 60, 60, 40, 0xFF40C060);
        }
        c.box(X + 100, Y + 10, 90, 40).radius(6).backdropFilter(CgBackdropFilter.ACRYLIC).draw();
        c.picture(ticking, X + 150, Y + 100, 16, 16);
    }

    /** Shows nothing; its version is the scene's to move. */
    private static final class Ticking implements CgPicture {
        long version;

        @Override
        @Nullable
        public CgPicture.Image image(int deviceWidth, int deviceHeight, float scale) {
            return null;
        }

        @Override
        public long version() {
            return version;
        }
    }

    /** The window's texture's passes in the frame just recorded, and their damage. */
    private void count(CgRecording recording) {
        windowPasses = 0;
        damages.clear();
        CgGraphTexture t = window.texture();
        if (t == null) return;
        for (int i = 0; i < recording.passCount(); i++) {
            if (recording.pass(i) instanceof CgRasterPass raster && raster.target() == t) {
                windowPasses++;
                if (raster.damage() != null) damages.add(raster.damage());
            }
        }
    }

    private void checkThumbnail(HarnessContext ctx, List<String> failures) {
        BufferedImage im = read(ctx, "thumbnail.png");
        if (im == null) {
            failures.add("the thumbnail's capture could not be read");
            return;
        }
        // The window's blue at its middle, filtered: never the background
        int p = im.getRGB(300 + 25, 200 + 22);
        int r = p >> 16 & 0xFF, g = p >> 8 & 0xFF, b = p & 0xFF;
        System.out.println("[ui-kept] the thumbnail's lower middle is (" + r + ", " + g + ", " + b + ")");
        if (b < 100 || r > b) failures.add("the thumbnail is (" + r + ", " + g + ", " + b + ") where the window's blue is");
        // Glass inside the window drew its fallback, flat
        int glass = im.getRGB((int) (X + 145), (int) (Y + 30)) & 0xFFFFFF;
        System.out.printf("[ui-kept] the glass inside it is %06X%n", glass);
        if (glass != 0x2B2D30) failures.add(String.format("glass in a kept layer is %06X, not its fallback 2B2D30", glass));
    }

    /** Fails when {@code b} offset by {@code (dx, dy)} differs from {@code a} anywhere in the window. */
    private static void compare(HarnessContext ctx, String a, String b, int dx, int dy, String what, List<String> failures) {
        BufferedImage ia = read(ctx, a), ib = read(ctx, b);
        if (ia == null || ib == null) {
            failures.add(what + ": a capture could not be read");
            return;
        }
        int differ = 0;
        for (int y = (int) Y; y < Y + PH; y++) {
            for (int x = (int) X; x < X + PW; x++) {
                if (ia.getRGB(x, y) != ib.getRGB(x + dx, y + dy)) differ++;
            }
        }
        System.out.println("[ui-kept] " + what + ": " + differ + " pixels differ");
        if (differ > 0) failures.add(what + ": " + differ + " pixels differ");
    }

    @Nullable
    private static BufferedImage read(HarnessContext ctx, String file) {
        try {
            return ImageIO.read(new File(ctx.getOutputDir(), file));
        } catch (IOException e) {
            return null;
        }
    }

    private static void report(List<String> failures, boolean glErrors) {
        CgRHI.Globals device = PlatformServiceHarness.deviceInfo();
        String on = device == null ? "gl" : device.name();
        int validation = PlatformServiceHarness.validationErrors();
        if (glErrors) {
            System.out.println("[ui-kept] FAIL on " + on + ": GL errors, logged above");
        } else if (validation > 0) {
            System.out.println("[ui-kept] FAIL on " + on + ": " + validation + " Vulkan validation errors, logged above");
        } else if (!failures.isEmpty()) {
            for (String failure : failures) System.out.println("[ui-kept] FAIL on " + on + ": " + failure);
        } else {
            System.out.println("[ui-kept] PASS on " + on + ": held executes nothing; damage cut and exact; moved held;"
                    + " a picture's moved version walks it again there only; thumbnail, flat glass, idle sweep");
        }
    }

    @Override
    public void dispose() {
        window.delete();
        child.delete();
    }
}
