package com.crystalgraphics.harness.scene.test;

import com.crystalgraphics.api.canvas.CgCanvas;
import com.crystalgraphics.api.canvas.CgCanvasLayer;
import com.crystalgraphics.api.material.CgMaterial;
import com.crystalgraphics.api.paint.effect.CgBackdropFilter;
import com.crystalgraphics.api.paint.effect.CgFilter;
import com.crystalgraphics.harness.FrameInfo;
import com.crystalgraphics.harness.InteractiveSceneLifecycle;
import com.crystalgraphics.harness.config.HarnessContext;
import com.crystalgraphics.harness.tool.DeviceErrors;
import com.crystalgraphics.harness.util.HarnessTarget;
import com.crystalgraphics.material.CgMaterialProxy;
import com.crystalgraphics.platform.PlatformServiceHarness;
import com.crystalgraphics.platform.rhi.CgRHI;
import com.crystalgraphics.render.draw.CgInstanceKind;
import com.crystalgraphics.render.draw.CgPipeline;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * The gate for a material filter ({@code CgFilter.material}), under a canvas scale of 2: one that changes nothing leaves
 * every pixel as it was and, precached, builds no pipeline at its draw, one draws exactly its {@code Reach} past the element and reads sizes in the canvas's units,
 * {@code cg_ui_uv_offset} reads the right way, and one of another primitive is left out. A second row puts the same
 * material over cards as a backdrop filter: unchanged under any rotation, after an invert and clipped to round corners,
 * reading off its pixel, and left out. The last row is layer transitions: a wipe, one partly clipped, one not begun,
 * one whose material cannot draw (a cross-fade) and one from nothing.
 *
 * <p>Prints {@code [filter-material] PASS} or {@code FAIL}; on Vulkan a validation error fails it.</p>
 */
public class CgFilterMaterialScene implements InteractiveSceneLifecycle {

    private static final int WIDTH = 1200, HEIGHT = 440, GREY = 0xFF202020;

    private final List<String> failures = new ArrayList<>();
    private boolean running = true;
    private CgMaterial probe, curve, wipe;
    private int frames;

    @Override
    public void init(HarnessContext ctx) {
        probe = CgMaterial.load("harness:shaders/filter_probe.shader");
        curve = CgMaterial.load("harness:shaders/filter_curve.shader");
        wipe = CgMaterial.load("harness:shaders/change_probe.shader");
    }

    @Override
    public void render(HarnessContext ctx, FrameInfo frame) {
        if (!running) return;
        // A filter's material still compiling is left out, so draw once both are built
        boolean ready = CgMaterialProxy.of(probe).pipeline(CgInstanceKind.ELEMENT).precache()
                & curve.precache() & CgMaterialProxy.of(wipe).pipeline(CgInstanceKind.ELEMENT).precache();
        if (!ready && ++frames < 600) return;
        try {
            long missed = CgPipeline.misses();
            check(ctx);
            long during = CgPipeline.misses() - missed;
            if (during != 0) failures.add(during + " pipelines built at their draw, with the filter material precached");
        } catch (Exception e) {
            failures.add(String.valueOf(e));
            e.printStackTrace();
        }
        report();
        running = false;
    }

    private void check(HarnessContext ctx) throws IOException {
        HarnessTarget target = HarnessTarget.create(WIDTH, HEIGHT, false);
        target.bind();
        CgCanvas canvas = new CgCanvas();
        canvas.beginNow(WIDTH, HEIGHT);
        canvas.fill(0, 0, WIDTH, HEIGHT, GREY);
        canvas.save().scale(2f, 2f);
        // Six 40 x 30 cards, 100 units apart: device x = 40 + 200 n, y = 40 to 100
        filtered(canvas, 20, CgFilter.NONE);
        filtered(canvas, 120, CgFilter.material(probe.instance().set1f("_Mode", 0f)));
        filtered(canvas, 220, CgFilter.material(probe.instance().set1f("_Mode", 1f)));
        filtered(canvas, 320, CgFilter.material(probe.instance().set1f("_Mode", 2f)));
        filtered(canvas, 420, CgFilter.material(curve));    // card 5, device 840
        card(canvas, 520);
        // Row two: panes over cards. Card 5 of this row is left alone, the reference
        for (int n = 0; n < 6; n++) card(canvas, 20 + 100 * n, 80);
        pane(canvas, 20, 0f, CgBackdropFilter.of(CgFilter.material(probe.instance().set1f("_Mode", 0f))));
        pane(canvas, 120, 8f, CgBackdropFilter.of(CgFilter.invert(1f)
                .then(CgFilter.material(probe.instance().set1f("_Mode", 0f)))));
        pane(canvas, 220, 0f, CgBackdropFilter.of(CgFilter.material(probe.instance().set1f("_Mode", 2f))));
        pane(canvas, 320, 0f, CgBackdropFilter.of(CgFilter.material(curve)));
        canvas.save().translate(440f, 95f).rotate(0.4f).translate(-440f, -95f);
        pane(canvas, 420, 0f, CgBackdropFilter.of(CgFilter.material(probe.instance().set1f("_Mode", 0f))));
        canvas.restore();
        // Row three, inside a layer with a filter: the pane reads that layer's picture. Card 2 is the reference
        for (int n = 0; n < 2; n++) {
            try (CgCanvasLayer layer = canvas.layer(20 + 100 * n, 130, 40, 30).filter(CgFilter.brightness(1f))) {
                card(canvas, 20 + 100 * n, 130);
                if (n == 0) {
                    canvas.box(20, 130, 40, 30).backdropFilter(CgBackdropFilter.of(CgFilter.invert(1f)
                            .then(CgFilter.material(probe.instance().set1f("_Mode", 0f))))).draw();
                }
            }
        }
        // Row four: layer transitions to a cyan card. Card 5 is left alone, the reference
        change(canvas, 20, wipe, 0.5f);
        canvas.save();
        canvas.clip(140, 180, 20, 30);
        change(canvas, 120, wipe, 0.75f);
        canvas.restore();
        change(canvas, 220, wipe, 0f);
        change(canvas, 320, curve, 0.5f);
        try (CgCanvasLayer layer = canvas.layer(420, 180, 40, 30).transition(wipe, 0.5f)) {
            layer.next();
            canvas.fill(420, 180, 40, 30, 0xFF00FFFF);
        }
        // In a plain layer, whose composite a transition's matches
        try (CgCanvasLayer layer = canvas.layer(520, 180, 40, 30)) {
            card(canvas, 520, 180);
        }
        canvas.restore();
        canvas.end();
        target.captureToFile(ctx.getOutputDir(), "filter-material.png");
        BufferedImage shot = ImageIO.read(new File(ctx.getOutputDir(), "filter-material.png"));

        int differ = 0;
        for (int y = 10; y < 130; y++) {
            for (int x = 10; x < 150; x++) {
                // A filter that changes nothing against no layer; one left out against a layer with no filter
                if (shot.getRGB(x + 200, y) != shot.getRGB(x + 1000, y)) differ++;
                if (shot.getRGB(x, y) != shot.getRGB(x + 800, y)) differ++;
            }
        }
        System.out.println("[filter-material] pixels differing from their references: " + differ);
        if (differ != 0) failures.add(differ + " pixels differ where a filter changes nothing or is left out");

        // Row two sits 120 device pixels lower, its reference 1000 right of the first
        same(shot, "a pane whose material changes nothing", 40, 1040);
        same(shot, "a rotated one", 840, 1040);
        same(shot, "a pane whose material is left out", 640, 1040);
        at(shot, "inverted under the material", 250, 170, 0x00FFFF);
        at(shot, "outside the round corner", 241, 161, 0xFF0000);
        for (int[] p : new int[][]{{450, 165}, {470, 165}}) {
            at(shot, "a pane reading 10 right and 6 down at " + p[0] + "," + p[1], p[0], p[1],
                    shot.getRGB(p[0] + 20 + 600, p[1] + 12) & 0xFFFFFF);
        }

        for (int[] p : new int[][]{{50, 270}, {110, 270}, {50, 310}}) {
            at(shot, "a pane in a filtered layer at " + p[0] + "," + p[1], p[0], p[1],
                    ~shot.getRGB(p[0] + 200, p[1]) & 0xFFFFFF);
        }

        at(shot, "a wipe's second picture", 50, 370, 0x00FFFF);
        at(shot, "a wipe's first picture", 100, 370, 0x00FF00);
        at(shot, "a clipped one, outside the clip", 260, 370, GREY & 0xFFFFFF);
        at(shot, "a clipped one, uv over all of its rect", 290, 370, 0x00FFFF);
        at(shot, "a clipped one, past the wipe", 310, 370, 0x00FF00);
        same(shot, "a transition not begun", 440, 1040, 360);
        at(shot, "a material that cannot draw cross-fades", 650, 370, 0x808080);
        at(shot, "from nothing, the second picture", 850, 370, 0x00FFFF);
        at(shot, "from nothing, past the wipe", 900, 370, GREY & 0xFFFFFF);

        // The third card's picture: 12 units, 24 pixels, past device 440..520 by 40..100
        at(shot, "inside the reach: size 64 x 54, local from the grown picture", 417, 17, 0x403603);
        at(shot, "past the reach", 415, 70, GREY & 0xFFFFFF);
        at(shot, "the reach's far corner", 543, 123, 0x4036FF);
        at(shot, "past the far corner", 544, 123, GREY & 0xFFFFFF);
        // The fourth reads 20 pixels right and 12 down of the pixel: the card's quadrants swap at x 80, y 70
        for (int[] p : new int[][]{{50, 45}, {70, 45}, {50, 62}, {70, 62}}) {
            at(shot, "read from 10 right and 6 down at " + p[0] + "," + p[1], p[0] + 600, p[1],
                    shot.getRGB(p[0] + 20, p[1] + 12) & 0xFFFFFF);
        }
        target.unbind();
        target.delete();
    }

    private static void card(CgCanvas canvas, float x) {
        card(canvas, x, 20);
    }

    private static void card(CgCanvas canvas, float x, float y) {
        canvas.fill(x, y, 20, 15, 0xFFFF0000);
        canvas.fill(x + 20, y, 20, 15, 0xFF00FF00);
        canvas.fill(x, y + 15, 20, 15, 0xFF0000FF);
        canvas.fill(x + 20, y + 15, 20, 15, 0x80FFFFFF);
    }

    private static void change(CgCanvas canvas, float x, CgMaterial material, float progress) {
        try (CgCanvasLayer layer = canvas.layer(x, 180, 40, 30).transition(material, progress)) {
            card(canvas, x, 180);
            layer.next();
            canvas.fill(x, 180, 40, 30, 0xFF00FFFF);
        }
    }

    private static void pane(CgCanvas canvas, float x, float radius, CgBackdropFilter filter) {
        canvas.box(x, 80, 40, 30).radius(radius).backdropFilter(filter).draw();
    }

    /** Row two's 80 x 60 device pixels at {@code x} against those at {@code reference}, with a margin around. */
    private void same(BufferedImage shot, String what, int x, int reference) {
        same(shot, what, x, reference, 160);
    }

    /** The same at device {@code y}. */
    private void same(BufferedImage shot, String what, int x, int reference, int y) {
        int differ = 0;
        // No margin below the window
        for (int dy = -10; dy < 70 && y + dy < shot.getHeight(); dy++) {
            for (int dx = -10; dx < 90; dx++) {
                int a = shot.getRGB(x + dx, y + dy), b = shot.getRGB(reference + dx, y + dy);
                for (int shift = 0; shift <= 16; shift += 8) {
                    if (Math.abs((a >> shift & 255) - (b >> shift & 255)) > 1) {
                        differ++;
                        break;
                    }
                }
            }
        }
        System.out.println("[filter-material] " + what + ": " + differ + " pixels differ");
        if (differ != 0) failures.add(what + ": " + differ + " pixels differ from the card under it");
    }

    private static void filtered(CgCanvas canvas, float x, CgFilter filter) {
        try (CgCanvasLayer layer = canvas.layer(x, 20, 40, 30).filter(filter)) {
            card(canvas, x);
        }
    }

    private void at(BufferedImage shot, String what, int x, int y, int rgb) {
        int got = shot.getRGB(x, y) & 0xFFFFFF;
        System.out.println("[filter-material] " + what + ": #" + String.format("%06x", got));
        for (int shift = 0; shift <= 16; shift += 8) {
            if (Math.abs((got >> shift & 255) - (rgb >> shift & 255)) > 1) {
                failures.add(what + ": #" + String.format("%06x", got) + " not #" + String.format("%06x", rgb));
                return;
            }
        }
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public boolean uses3DCamera() {
        return false;
    }

    @Override
    public boolean shouldShutdownOnComplete() {
        return true;
    }

    private void report() {
        CgRHI.Globals device = PlatformServiceHarness.deviceInfo();
        String on = device == null ? "gl" : device.name();
        if (DeviceErrors.checkAndLog("filter-material")) failures.add("GL errors, logged above");
        int validation = PlatformServiceHarness.validationErrors();
        if (validation > 0) failures.add(validation + " Vulkan validation errors, logged above");
        if (failures.isEmpty()) {
            System.out.println("[filter-material] PASS on " + on);
        } else {
            for (String failure : failures) System.out.println("[filter-material] FAIL on " + on + ": " + failure);
        }
    }

    @Override
    public void dispose() {
    }
}
