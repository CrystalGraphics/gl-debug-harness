package com.crystalgraphics.harness.scene.test;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import javax.annotation.Nullable;
import javax.imageio.ImageIO;

import com.crystalgraphics.api.canvas.CgCanvas;
import com.crystalgraphics.api.canvas.CgCanvasLayer;
import com.crystalgraphics.api.canvas.CgKeptLayer;
import com.crystalgraphics.api.canvas.CgPicture;
import com.crystalgraphics.api.paint.effect.CgBackdropFilter;
import com.crystalgraphics.api.paint.effect.CgFilter;
import com.crystalgraphics.api.paint.gradient.CgGradient;
import com.crystalgraphics.gpu.resource.CgFrameRing;
import com.crystalgraphics.harness.FrameInfo;
import com.crystalgraphics.harness.HarnessSceneLifecycle;
import com.crystalgraphics.harness.config.HarnessContext;
import com.crystalgraphics.harness.tool.DeviceErrors;
import com.crystalgraphics.harness.util.HarnessTarget;
import com.crystalgraphics.platform.PlatformServiceHarness;
import com.crystalgraphics.platform.rhi.CgRHI;
import com.crystalgraphics.render.graph.CgGraphTexture;
import com.crystalgraphics.render.graph.CgPass;
import com.crystalgraphics.render.graph.CgRasterPass;
import com.crystalgraphics.render.graph.CgRecording;
import com.crystalgraphics.render.host.CgStageHost;
import com.crystalgraphics.render.stage.CgRenderStage;

/**
 * Kept layers frame by frame: drawn whole, held (no pass reaches its texture), drawn under damage (every pass cut to
 * the damage, and the picture the same as one drawn whole), moved (held, the picture moved), a picture drawn inside
 * it moving (walked again, damaged only there), its thumbnail, and freed when idle. Then glass in one: the same as
 * over the target, the same drawn under damage as drawn whole whatever changed around it, blurred again only where
 * damage reaches what it reads, and where the picture holds nothing its fallback, or see-through.
 *
 * <p>Prints {@code [ui-kept] PASS} or {@code FAIL}; on Vulkan a validation error fails it.</p>
 */
public class CgUiKeptTestScene implements HarnessSceneLifecycle {

    private static final int W = 480, H = 320;
    private static final float X = 40, Y = 40, PW = 200, PH = 120;

    private final CgKeptLayer window = new CgKeptLayer();
    private final CgKeptLayer child = new CgKeptLayer();
    private final CgKeptLayer glassy = new CgKeptLayer();
    private final CgKeptLayer clear = new CgKeptLayer().seeThrough(true);
    private final CgKeptLayer.Placement mark = new CgKeptLayer.Placement();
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
        glass(ctx, failures);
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
        CgRenderStage.Registration counting = CgRenderStage.HUD.register(200, frame -> count(frame.recording(), window));
        CgStageHost.fireOverlay(CgRenderStage.HUD, W, H, 1f, target.external());
        drawing.close();
        counting.close();
        CgFrameRing.endFrame();
        if (file != null) target.captureToFile(ctx.getOutputDir(), file);
        target.unbind();
        target.delete();
    }

    /** The window: a panel, a block, a caret placed by its tenant, a kept child, and glass clear of the caret. */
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

    /** {@code layer}'s texture's passes in the frame just recorded, their damage, and the blurs behind its glass. */
    private void count(CgRecording recording, CgKeptLayer layer) {
        windowPasses = blurs = undamagedBlurs = 0;
        damages.clear();
        CgGraphTexture t = layer.texture();
        for (int i = 0; i < recording.passCount(); i++) {
            CgPass pass = recording.pass(i);
            if (pass instanceof CgRasterPass raster && t != null && raster.target() == t) {
                windowPasses++;
                if (raster.damage() != null) damages.add(raster.damage());
            } else if (pass.name().equals("canvas.backdrop.region.blur")) {
                blurs++;
                if (pass.skippedUndamaged()) undamagedBlurs++;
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
    }

    // ── Glass in a kept layer ────────────────────────────────────────────────

    /** The glass layer, in the target: its contents fill it. */
    private static final int GX = 40, GY = 32, GW = 400, GH = 260;
    private static final CgGradient SKY = CgGradient.linear(135).stop(0, 0xFF2040A0).stop(0.5f, 0xFFE06040)
            .stop(1, 0xFF40C080);
    /**
     * Two panes that read each other, and one that only the second reaches. None reads past the layer, where a target
     * has something behind it and a picture ends. No grain, which is each pixel's own.
     */
    private static final CgBackdropFilter FIRST = CgBackdropFilter.ACRYLIC.lens(CgBackdropFilter.Lens.NONE);
    private static final CgBackdropFilter SECOND = CgBackdropFilter.LIQUID.lens(CgBackdropFilter.Lens.LIQUID.grain(0f));

    /** Where the mark is drawn, and whether over the glass; none at a negative x. */
    private int markX, markY;
    private boolean markOver;
    private long glassRevision;
    /** The recording's blurs behind kept glass in the frame just drawn. */
    private int blurs;

    private void glass(HarnessContext ctx, List<String> failures) {
        // Over contents that fill it, a kept pane filters what a pane over the target does
        markX = -1;
        glassFrame(ctx, false, "glass-direct.png", failures);
        glassFrame(ctx, true, "glass-kept.png", failures);
        // The target's copy is RGBA8 and a picture's RGBA16F, which a strong colour step widens. Inside the layer: its
        // composite's own edge is not the glass's
        differ(ctx, "glass-direct.png", "glass-kept.png", GX, GY, GW, GH, 2, "kept glass against glass over the target",
                failures);

        // Held: nothing recorded
        glassWalk(ctx, "glass-held.png");
        if (walked || windowPasses != 0 || blurs != 0) {
            failures.add("a held layer with glass recorded " + windowPasses + " passes and " + blurs + " blurs");
        }

        // A change under a pane, over one, where only its blur reaches, between two that overlap, and clear of all three
        changed(ctx, "under", 70, 60, false, failures);
        changed(ctx, "over", 90, 80, true, failures);
        changed(ctx, "in-reach", 38, 70, false, failures);
        changed(ctx, "between", 182, 110, false, failures);
        changed(ctx, "to-clear-of-glass", 8, 238, false, failures);
        changed(ctx, "clear-of-glass", 30, 240, false, failures);
        // What it leaves and where it goes are both clear: counted before the whole walk after it
        if (cutBlurs == 0 || cutBlurs != cutUnneeded) {
            failures.add("a change clear of the glass left " + (cutBlurs - cutUnneeded) + " of " + cutBlurs
                    + " blurs to run");
        }

        // Glass in a layer of the frame, faded as a group, over the picture: the same rules
        grouped = true;
        glassy.invalidate();
        glassWalk(ctx, "glass-grouped.png");
        changed(ctx, "grouped-to-clear", 8, 238, false, failures);
        changed(ctx, "grouped-clear", 30, 240, false, failures);
        if (cutBlurs != 3 || cutUnneeded != 2) {
            failures.add("glass in a group: " + cutUnneeded + " of " + cutBlurs + " blurs skipped, not the 2 of 3 drawn"
                    + " straight into the picture");
        }
        changed(ctx, "grouped-under", 330, 60, false, failures);
        grouped = false;

        empties(ctx, failures);
    }

    /** Draws the pane apart in a layer of its own, half faded and blurred. */
    private boolean grouped;

    private int undamagedBlurs;
    /** The last {@link #changed}'s blurs under damage, and those not needed. */
    private int cutBlurs, cutUnneeded;

    /** The mark moved to a place: drawn under damage, then whole, the same picture. */
    private void changed(HarnessContext ctx, String what, int x, int y, boolean over, List<String> failures) {
        markX = x;
        markY = y;
        markOver = over;
        glassRevision++;
        glassWalk(ctx, "glass-" + what + ".png");
        cutBlurs = blurs;
        cutUnneeded = undamagedBlurs;
        int area = 0;
        for (int[] d : damages) area = Math.max(area, d[2] * d[3]);
        System.out.println("[ui-kept] glass, " + what + ": " + windowPasses + " passes, damage " + area + " px of "
                + GW * GH + ", " + blurs + " blurs, " + undamagedBlurs + " not needed");
        if (!walked || damages.size() != windowPasses || area == 0 || area >= GW * GH) {
            failures.add("glass, " + what + ": not cut to its damage: " + area + " px, " + damages.size() + " of "
                    + windowPasses + " passes");
        }
        glassy.invalidate();
        glassWalk(ctx, "glass-" + what + "-whole.png");
        differ(ctx, "glass-" + what + ".png", "glass-" + what + "-whole.png", 0, 0, W, H, 0,
                "glass, " + what + ": under damage against whole", failures);
    }

    private void glassWalk(HarnessContext ctx, String file) {
        frame(ctx, file, glassy, c -> {
            try (CgKeptLayer.Walk w = c.kept(glassy, GX, GY, GW, GH, glassRevision)) {
                walked = w.draws();
                if (w.draws()) glassContents(c, w);
            }
        });
    }

    private void glassFrame(HarnessContext ctx, boolean kept, String file, List<String> failures) {
        if (kept) {
            glassWalk(ctx, file);
            if (!walked) failures.add("the glass layer's first walk drew nothing");
        } else {
            frame(ctx, file, glassy, c -> glassContents(c, null));
        }
    }

    private void glassContents(CgCanvas c, @Nullable CgKeptLayer.Walk w) {
        c.box(GX, GY, GW, GH).fill(SKY).draw();
        for (int i = 0; i < 10; i++) c.fill(GX + 10 + i * 40, GY, 12, GH, i % 2 == 0 ? 0xFFF0F0F0 : 0xFF101010);
        if (!markOver) mark(c, w);
        c.box(GX + 60, GY + 40, 130, 90).radius(12).backdropFilter(FIRST).draw();
        c.box(GX + 170, GY + 90, 120, 90).radius(16).backdropFilter(SECOND).draw();
        if (grouped) {
            // Its blur spreads whatever is in the layer: what its pane samples has to be there whatever the damage
            try (CgCanvasLayer group = c.layer(GX + 300, GY + 40, 60, 50).opacity(0.5f).filter(CgFilter.blur(3f))) {
                c.box(GX + 300, GY + 40, 60, 50).backdropFilter(FIRST).fill(0x20FFFFFF).draw();
            }
        } else {
            c.box(GX + 300, GY + 40, 60, 50).backdropFilter(FIRST).fill(0x20FFFFFF).draw();
        }
        if (markOver) mark(c, w);
    }

    private void mark(CgCanvas c, @Nullable CgKeptLayer.Walk w) {
        if (markX < 0) return;
        if (w != null) mark.place(w, GX + markX, GY + markY, 14, 14);
        c.fill(GX + markX, GY + markY, 14, 14, 0xFF00FF40);
    }

    /** Over a flat see-through tint and over nothing: what each kind of layer's glass is. */
    private void empties(HarnessContext ctx, List<String> failures) {
        int behind = 0xFF204060, tint = 0x99161A23;
        CgBackdropFilter blur = CgBackdropFilter.of(CgFilter.blur(6f)).fallback(0xFF8A2BE2);
        CgBackdropFilter white = blur.tint(0x40FFFFFF);
        CgKeptLayer flat = new CgKeptLayer();
        for (CgKeptLayer layer : new CgKeptLayer[]{clear, flat}) {
            frame(ctx, layer == clear ? "empty-clear.png" : "empty-flat.png", layer, c -> {
                c.fill(0, 0, W, H, behind);
                try (CgKeptLayer.Walk w = c.kept(layer, 0, 0, W, H, 1L)) {
                    if (!w.draws()) return;
                    c.fill(0, 0, 240, H, tint);
                    c.box(60, 100, 100, 80).backdropFilter(blur).draw();
                    c.box(300, 40, 100, 80).backdropFilter(blur).draw();
                    c.box(300, 200, 100, 80).backdropFilter(white).draw();
                }
            });
        }
        BufferedImage seen = read(ctx, "empty-clear.png"), filled = read(ctx, "empty-flat.png");
        if (seen == null || filled == null) {
            failures.add("the empty glass captures could not be read");
            return;
        }
        // Blurring a flat tint changes nothing, its alpha included: drawn over it, the tint would count twice
        close(seen, 110, 140, seen.getRGB(20, 140), "see-through glass over a flat tint", failures);
        close(seen, 350, 80, behind, "see-through glass over nothing", failures);
        close(seen, 350, 240, over(0x40FFFFFF, behind), "see-through tinted glass over nothing", failures);
        close(filled, 350, 80, 0xFF8A2BE2, "glass over nothing is its fallback", failures);
        close(filled, 350, 240, 0xFF8A2BE2, "tinted glass over nothing is its fallback", failures);
        flat.delete();
    }

    private static int over(int argb, int under) {
        float a = (argb >>> 24) / 255f;
        int out = 0xFF;
        for (int s = 16; s >= 0; s -= 8) {
            out = out << 8 | Math.round((argb >> s & 0xFF) * a + (under >> s & 0xFF) * (1f - a));
        }
        return out;
    }

    private static void close(BufferedImage im, int x, int y, int want, String what, List<String> failures) {
        int got = im.getRGB(x, y), off = 0;
        for (int s = 16; s >= 0; s -= 8) off = Math.max(off, Math.abs((got >> s & 0xFF) - (want >> s & 0xFF)));
        System.out.printf("[ui-kept] %s: %06X, wanted %06X%n", what, got & 0xFFFFFF, want & 0xFFFFFF);
        if (off > 2) failures.add(String.format("%s is %06X, not %06X", what, got & 0xFFFFFF, want & 0xFFFFFF));
    }

    /** Fails where two captures differ by more than {@code most} on a channel, within {@code (x0, y0, w, h)}. */
    private static void differ(HarnessContext ctx, String a, String b, int x0, int y0, int w, int h, int most,
                               String what, List<String> failures) {
        BufferedImage ia = read(ctx, a), ib = read(ctx, b);
        if (ia == null || ib == null) {
            failures.add(what + ": a capture could not be read");
            return;
        }
        int differ = 0, worst = 0;
        for (int y = y0; y < y0 + h; y++) {
            for (int x = x0; x < x0 + w; x++) {
                int p = ia.getRGB(x, y), q = ib.getRGB(x, y), off = 0;
                for (int s = 16; s >= 0; s -= 8) off = Math.max(off, Math.abs((p >> s & 0xFF) - (q >> s & 0xFF)));
                worst = Math.max(worst, off);
                if (off > most) differ++;
            }
        }
        System.out.println("[ui-kept] " + what + ": " + differ + " pixels differ by more than " + most + ", the most "
                + worst);
        if (differ > 0) failures.add(what + ": " + differ + " pixels differ, by up to " + worst);
    }

    /** One frame of {@code draw}, {@code layer}'s passes counted. */
    private void frame(HarnessContext ctx, String file, CgKeptLayer layer, Consumer<CgCanvas> draw) {
        HarnessTarget target = HarnessTarget.create(W, H, false);
        target.bind();
        target.clear(0.05f, 0.05f, 0.07f, 1f);
        walked = false;
        CgRenderStage.Registration drawing = CgRenderStage.HUD.register(100, f -> draw.accept(f.canvas()));
        CgRenderStage.Registration counting = CgRenderStage.HUD.register(200, f -> count(f.recording(), layer));
        CgStageHost.fireOverlay(CgRenderStage.HUD, W, H, 1f, target.external());
        drawing.close();
        counting.close();
        CgFrameRing.endFrame();
        target.captureToFile(ctx.getOutputDir(), file);
        target.unbind();
        target.delete();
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
                    + " a picture's moved version walks it again there only; thumbnail, idle sweep; glass as over"
                    + " the target, exact under damage, see-through or its fallback over nothing");
        }
    }

    @Override
    public void dispose() {
        window.delete();
        child.delete();
        glassy.delete();
        clear.delete();
    }
}
