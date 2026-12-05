package com.crystalgraphics.harness.scene.test;

import com.crystalgraphics.api.canvas.CgCanvas;
import com.crystalgraphics.api.material.CgMaterial;
import com.crystalgraphics.api.material.CgMaterialInstance;
import com.crystalgraphics.api.paint.effect.CgShadow;
import com.crystalgraphics.api.vector.CgCornerRadii;
import com.crystalgraphics.harness.FrameInfo;
import com.crystalgraphics.harness.InteractiveSceneLifecycle;
import com.crystalgraphics.harness.config.HarnessContext;
import com.crystalgraphics.harness.tool.DeviceErrors;
import com.crystalgraphics.harness.util.HarnessTarget;
import com.crystalgraphics.platform.PlatformServiceHarness;
import com.crystalgraphics.platform.rhi.CgRHI;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * The gate for a canvas box's shadows: CSS's {@code box-shadow}, outer and inset, circular and elliptical corners,
 * spread, hard edges and lists, every pixel against a Gaussian integrated on the CPU. Then both clips on a see-through
 * box. Then the same cases painted by a black {@code Element} material, which must match them, and what a material is
 * handed under a canvas scale: sizes in the canvas's units, and a shadow's distance.
 *
 * <p>{@code -Dcrystalgraphics.harness.boxShadow.cost=<radius>} draws twenty large shadows of that corner radius every
 * frame instead (-1 for none), to time with {@code -Dcrystalgraphics.harness.bench=600 -Dcrystalgraphics.harness.fps=0}.</p>
 *
 * <p>Prints {@code [box-shadow] PASS} or {@code FAIL}; on Vulkan a validation error fails it.</p>
 */
public class CgBoxShadowScene implements InteractiveSceneLifecycle {

    private static final int CELL_W = 320, CELL_H = 240, COLUMNS = 4;
    private static final int WHITE = 0xFFFFFFFF, BLACK = 0xFF000000;

    /** Radii per corner, x then y: top-left, top-right, bottom-right, bottom-left. */
    private static float[] round(float r) {
        return new float[]{r, r, r, r, r, r, r, r};
    }

    private static final class Case {
        final String name;
        final int w, h;
        final float[] radii;
        final CgShadow shadow;
        final int border;
        /** The most a pixel may differ, of 255. */
        final int allowed;

        Case(String name, int w, int h, float[] radii, CgShadow shadow, int border, int allowed) {
            this.name = name;
            this.w = w;
            this.h = h;
            this.radii = radii;
            this.shadow = shadow;
            this.border = border;
            this.allowed = allowed;
        }
    }

    private static CgShadow shadow(float dx, float dy, float blur, float spread) {
        return new CgShadow(dx, dy, blur, spread, BLACK, false);
    }

    private static final Case[] CASES = {
            new Case("square card blur 16", 160, 100, round(0), shadow(0, 8, 16, 0), 0, 2),
            new Case("card r8 blur 24", 160, 100, round(8), shadow(0, 8, 24, 0), 0, 2),
            new Case("popup r6 blur 36", 160, 120, round(6), shadow(0, 12, 36, 0), 0, 2),
            new Case("card r24 blur 8", 160, 100, round(24), shadow(6, 10, 8, 0), 0, 7),
            new Case("pill blur 8", 120, 32, round(16), shadow(20, 20, 8, 0), 0, 2),
            new Case("circle blur 12", 48, 48, round(24), shadow(30, 30, 12, 0), 0, 2),
            new Case("chip blur 20", 40, 20, round(10), shadow(0, 30, 20, 0), 0, 2),
            new Case("spread 12 over r4", 140, 80, round(4), shadow(0, 0, 6, 12), 0, 4),
            new Case("spread -8 r20", 160, 100, round(20), shadow(30, 30, 10, -8), 0, 3),
            new Case("elliptical corners", 160, 100, new float[]{40, 20, 10, 30, 60, 30, 0, 0}, shadow(10, 10, 20, 0), 0, 4),
            new Case("hard, offset", 140, 80, round(16), shadow(24, 24, 0, 0), 0, 2),
            new Case("inset blur 16 r16", 160, 100, round(16), shadow(0, 6, 16, 0).inset(), 0, 3),
            new Case("inset spread 8 r24", 160, 100, round(24), shadow(0, 0, 8, 8).inset(), 0, 7),
            new Case("inset, border 10 r24", 160, 100, round(24), shadow(0, 8, 12, 0).inset(), 10, 7),
            new Case("inset square blur 12", 160, 100, round(0), shadow(8, 8, 12, 0).inset(), 6, 2),
            new Case("inset hard", 160, 100, round(20), shadow(12, 12, 0, 0).inset(), 4, 2),
    };

    private final List<String> failures = new ArrayList<>();
    private boolean running = true;
    private final String cost = System.getProperty("crystalgraphics.harness.boxShadow.cost");
    private final CgCanvas screen = new CgCanvas();

    @Override
    public void init(HarnessContext ctx) {
    }

    @Override
    public void render(HarnessContext ctx, FrameInfo frame) {
        if (!running) return;
        if (cost != null) {
            drawCost(ctx, Float.parseFloat(cost));
            return;
        }
        try {
            checkCases(ctx, null);
            CgMaterial probe = CgMaterial.load("harness:shaders/element_probe.shader");
            checkCases(ctx, probe);
            checkList(ctx);
            checkInputs(ctx, probe);
        } catch (Exception e) {
            failures.add(String.valueOf(e));
            e.printStackTrace();
        }
        report();
        running = false;
    }

    /** @param material what colours each shadow, black as the plain ones are; null for plain ones */
    private void checkCases(HarnessContext ctx, CgMaterial material) throws IOException {
        int width = CELL_W * COLUMNS, height = CELL_H * ((CASES.length + COLUMNS - 1) / COLUMNS);
        HarnessTarget target = HarnessTarget.create(width, height, false);
        target.bind();
        CgCanvas canvas = new CgCanvas();
        canvas.beginNow(width, height);
        canvas.fill(0, 0, width, height, WHITE);
        for (int i = 0; i < CASES.length; i++) {
            Case c = CASES[i];
            float[] r = c.radii;
            canvas.box(x(i, c), y(i, c), c.w, c.h)
                    .radii(new CgCornerRadii(r[0], r[1], r[2], r[3], r[4], r[5], r[6], r[7]))
                    .border(c.border, 0)
                    .shadow(material == null ? c.shadow : c.shadow.material(material))
                    .draw();
        }
        canvas.end();
        String name = material == null ? "box-shadow-cases.png" : "box-shadow-material-cases.png";
        BufferedImage shot = capture(ctx, target, name);
        BufferedImage truth = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < CASES.length; i++) check(shot, truth, i, CASES[i]);
        ImageIO.write(truth, "png", new File(ctx.getOutputDir(), "box-shadow-truth.png"));
        target.unbind();
        target.delete();
    }

    private static int x(int i, Case c) {
        return i % COLUMNS * CELL_W + (CELL_W - c.w) / 2;
    }

    private static int y(int i, Case c) {
        return i / COLUMNS * CELL_H + (CELL_H - c.h) / 2;
    }

    /** Every pixel of the case's cell, but those within a pixel and a half of a hard edge, where coverage is the ramp's. */
    private void check(BufferedImage shot, BufferedImage truth, int i, Case c) {
        CgShadow s = c.shadow;
        float bx = x(i, c), by = y(i, c);
        float[] box = {bx, by, bx + c.w, by + c.h};
        float[] clip, shape, shapeRadii, clipRadii;
        if (s.inside()) {
            clip = new float[]{box[0] + c.border, box[1] + c.border, box[2] - c.border, box[3] - c.border};
            clipRadii = c.radii.clone();
            for (int k = 0; k < 8; k++) clipRadii[k] = Math.max(0, clipRadii[k] - c.border);
            float sp = s.spread();
            shape = new float[]{clip[0] + sp + s.dx(), clip[1] + sp + s.dy(), clip[2] - sp + s.dx(), clip[3] - sp + s.dy()};
            shapeRadii = spread(clipRadii, clip[2] - clip[0], clip[3] - clip[1], -sp);
        } else {
            clip = box;
            clipRadii = c.radii;
            float sp = s.spread();
            shape = new float[]{box[0] - sp + s.dx(), box[1] - sp + s.dy(), box[2] + sp + s.dx(), box[3] + sp + s.dy()};
            shapeRadii = spread(c.radii, c.w, c.h, sp);
        }
        double sigma = s.blur() / 2.0;
        int worst = 0, wx = 0, wy = 0, got = 0, want = 0;
        for (int py = i / COLUMNS * CELL_H; py < (i / COLUMNS + 1) * CELL_H; py++) {
            for (int px = i % COLUMNS * CELL_W; px < (i % COLUMNS + 1) * CELL_W; px++) {
                double x = px + 0.5, y = py + 0.5;
                boolean outer = inside(x, y, clip, clipRadii, 1.5), inner = inside(x, y, clip, clipRadii, -1.5);
                if (outer && !inner) continue;
                boolean in = inner;
                double coverage;
                if (in != s.inside()) {
                    coverage = 0;
                } else if (sigma == 0) {
                    if (inside(x, y, shape, shapeRadii, 1.5) && !inside(x, y, shape, shapeRadii, -1.5)) continue;
                    boolean hit = inside(x, y, shape, shapeRadii, 0);
                    coverage = (hit != s.inside()) ? 1 : 0;
                } else {
                    double blurred = blurred(x, y, shape, shapeRadii, sigma);
                    coverage = s.inside() ? 1 - blurred : blurred;
                }
                int expected = (int) Math.round(255 * (1 - coverage));
                truth.setRGB(px, py, expected * 0x010101);
                int seen = shot.getRGB(px, py) & 0xFF;
                if (Math.abs(seen - expected) > worst) {
                    worst = Math.abs(seen - expected);
                    wx = px - (int) bx;
                    wy = py - (int) by;
                    got = seen;
                    want = expected;
                }
            }
        }
        System.out.println("[box-shadow] " + c.name + ": worst " + worst + " of 255");
        if (worst > c.allowed) {
            failures.add(c.name + ": " + got + " not " + want + " at " + wx + "," + wy + " from the box's corner (allowed "
                    + c.allowed + ")");
        }
    }

    /** CSS Backgrounds' outset-adjusted radii, written here apart from the engine's. */
    private static float[] spread(float[] radii, float w, float h, float by) {
        float[] out = radii.clone();
        if (by == 0) return out;
        for (int i = 0; i < 8; i += 2) {
            float rx = radii[i], ry = radii[i + 1];
            if (rx == 0 && ry == 0) continue;
            float cover = 2 * Math.min(rx / w, ry / h);
            for (int a = 0; a < 2; a++) {
                float r = radii[i + a];
                if (r > by || cover > 1) out[i + a] = Math.max(0, r + by);
                else out[i + a] = (float) (r + by * (1 - Math.pow(1 - r / by, 3) * (1 - Math.pow(cover, 3))));
            }
        }
        return out;
    }

    /** The left and right edges of the rounded rect on row {@code y}, or null off it. */
    private static double[] row(double y, float[] rect, float[] radii, double grow) {
        double top = rect[1] - grow, bottom = rect[3] + grow;
        if (y < top || y > bottom) return null;
        double left = rect[0] - grow, right = rect[2] + grow;
        return new double[]{left + indent(y, top, bottom, radii[0], radii[1], radii[6], radii[7], grow),
                right - indent(y, top, bottom, radii[2], radii[3], radii[4], radii[5], grow)};
    }

    private static double indent(double y, double top, double bottom, float topX, float topY, float bottomX,
            float bottomY, double grow) {
        double rx, ry, dy;
        double ty = Math.max(0, topY + grow), by = Math.max(0, bottomY + grow);
        if (topX > 0 && y < top + ty) {
            rx = Math.max(0, topX + grow);
            ry = ty;
            dy = y - top;
        } else if (bottomX > 0 && y > bottom - by) {
            rx = Math.max(0, bottomX + grow);
            ry = by;
            dy = bottom - y;
        } else {
            return 0;
        }
        if (ry <= 0) return 0;
        double t = 1 - dy / ry;
        return rx * (1 - Math.sqrt(Math.max(0, 1 - t * t)));
    }

    private static boolean inside(double x, double y, float[] rect, float[] radii, double grow) {
        double[] edges = row(y, rect, radii, grow);
        return edges != null && x >= edges[0] && x <= edges[1];
    }

    /** The shape blurred by a Gaussian, at a point: rows integrated numerically, each row's run exactly. */
    private static double blurred(double x, double y, float[] rect, float[] radii, double sigma) {
        if (rect[2] <= rect[0] || rect[3] <= rect[1]) return 0;
        double lo = Math.max(rect[1], y - 5 * sigma), hi = Math.min(rect[3], y + 5 * sigma);
        if (hi <= lo) return 0;
        int n = 96;
        double step = (hi - lo) / n, total = 0;
        for (int i = 0; i < n; i++) {
            double v = lo + (i + 0.5) * step;
            double[] edges = row(v, rect, radii, 0);
            if (edges == null || edges[1] <= edges[0]) continue;
            double z = (v - y) / sigma;
            total += Math.exp(-0.5 * z * z) / (sigma * Math.sqrt(2 * Math.PI))
                    * (cdf((edges[1] - x) / sigma) - cdf((edges[0] - x) / sigma)) * step;
        }
        return Math.min(1, total);
    }

    private static double cdf(double z) {
        double x = z / Math.sqrt(2), t = 1 / (1 + 0.5 * Math.abs(x));
        double erfc = t * Math.exp(-x * x - 1.26551223 + t * (1.00002368 + t * (0.37409196 + t * (0.09678418
                + t * (-0.18628806 + t * (0.27886807 + t * (-1.13520398 + t * (1.48851587 + t * (-0.82215223
                + t * 0.17087277)))))))));
        return x >= 0 ? 1 - erfc / 2 : erfc / 2;
    }

    /** A list's first shadow is on top; an opaque box over its own shadow leaves no light seam round its corners. */
    private void checkList(HarnessContext ctx) throws IOException {
        HarnessTarget target = HarnessTarget.create(400, 200, false);
        target.bind();
        CgCanvas canvas = new CgCanvas();
        canvas.beginNow(400, 200);
        canvas.fill(0, 0, 400, 200, WHITE);
        canvas.box(40, 40, 80, 80).shadows(new CgShadow(20, 20, 0, 0, 0xFFFF0000, false),
                new CgShadow(40, 40, 0, 0, 0xFF0000FF, false),
                new CgShadow(10, 10, 0, 0, 0xFF00FF00, true), new CgShadow(20, 20, 0, 0, 0xFFFF00FF, true)).draw();
        // Black on black: the box and its shadow, so a seam would show as grey
        canvas.box(220, 40, 100, 100).fill(BLACK).radius(30).shadow(CgShadow.of(0, 0, 0, 12, BLACK)).draw();
        canvas.end();
        BufferedImage shot = capture(ctx, target, "box-shadow-list.png");
        expect(shot, "the first outer shadow is on top", 130, 130, 0xFF0000);
        expect(shot, "the second shows where the first does not", 150, 150, 0x0000FF);
        expect(shot, "nothing outer inside a see-through box", 100, 100, 0xFFFFFF);
        expect(shot, "the first inset shadow is on top", 45, 45, 0x00FF00);
        expect(shot, "the second inset shadow past it", 55, 55, 0xFF00FF);
        int light = 0;
        for (int y = 30; y < 150; y++) {
            for (int x = 210; x < 330; x++) {
                double dx = Math.max(0, Math.max(250 - x - 0.5, x + 0.5 - 290)), dy = Math.max(0, Math.max(70 - y - 0.5, y + 0.5 - 110));
                if (Math.hypot(dx, dy) < 36) light = Math.max(light, shot.getRGB(x, y) & 0xFF);
            }
        }
        System.out.println("[box-shadow] seam round an opaque box: " + light + " of 255");
        if (light > 8) failures.add("a seam round an opaque box over its shadow: " + light);
        target.unbind();
        target.delete();
    }

    /** Under a scale of 2: what a box's material and a shadow's read, and that the box's never paints its shadow. */
    private void checkInputs(HarnessContext ctx, CgMaterial probe) throws IOException {
        HarnessTarget target = HarnessTarget.create(400, 200, false);
        target.bind();
        CgCanvas canvas = new CgCanvas();
        canvas.beginNow(400, 200);
        canvas.fill(0, 0, 400, 200, WHITE);
        canvas.save().scale(2f, 2f);
        CgMaterialInstance box = probe.instance().set1f("_Mode", 1f);
        CgMaterialInstance shade = probe.instance().set1f("_Mode", 2f);
        // 40x40 at device (20, 20), radius 8; its plain red shadow 10 to the right must stay red
        canvas.box(10, 10, 40, 40).radius(8).fill(WHITE).material(box)
                .shadow(CgShadow.of(40, 0, 0, 0xFFFF0000)).draw();
        // 40x40 at device (220, 40), its shadow spread 10: 60 wide
        canvas.box(110, 20, 40, 40).shadow(CgShadow.of(0, 0, 0, 10, WHITE).material(shade)).draw();
        canvas.restore();
        canvas.end();
        BufferedImage shot = capture(ctx, target, "box-shadow-inputs.png");
        // device (40.5, 60.5): local (10.25, 20.25), nearest corner radius 8
        near(shot, "a box's size, local and radius are the canvas's units", 40, 60, 40, 10, 8);
        near(shot, "a box's material does not paint its shadow", 110, 60, 255, 0, 0);
        // device (210.5, 80.5): 5.25 units inside the shadow's left edge, 2 screen pixels a unit, 60 wide
        near(shot, "a shadow's distance, screen pixels a unit and size", 210, 80, 42, 64, 60);
        target.unbind();
        target.delete();
    }

    private void near(BufferedImage shot, String what, int x, int y, int r, int g, int b) {
        int got = shot.getRGB(x, y);
        int gr = got >> 16 & 255, gg = got >> 8 & 255, gb = got & 255;
        System.out.println("[box-shadow] " + what + ": " + gr + ", " + gg + ", " + gb);
        if (Math.abs(gr - r) > 1 || Math.abs(gg - g) > 1 || Math.abs(gb - b) > 1) {
            failures.add(what + ": " + gr + ", " + gg + ", " + gb + " not " + r + ", " + g + ", " + b + " at " + x + "," + y);
        }
    }

    private void expect(BufferedImage shot, String what, int x, int y, int rgb) {
        int got = shot.getRGB(x, y) & 0xFFFFFF;
        if (got != rgb) failures.add(what + ": #" + Integer.toHexString(got) + " at " + x + "," + y);
    }

    private void drawCost(HarnessContext ctx, float radius) {
        int width = ctx.getScreenWidth(), height = ctx.getScreenHeight();
        screen.beginNow(width, height);
        screen.fill(0, 0, width, height, WHITE);
        for (int i = 0; radius >= 0 && i < 20; i++) {
            screen.box(40 + i, 100 + i, width - 140, height - 260).radius(radius)
                    .shadow(CgShadow.of(0, 12, 36, 0x20000000)).draw();
        }
        screen.end();
    }

    private static BufferedImage capture(HarnessContext ctx, HarnessTarget target, String name) throws IOException {
        target.captureToFile(ctx.getOutputDir(), name);
        return ImageIO.read(new File(ctx.getOutputDir(), name));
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
        if (DeviceErrors.checkAndLog("box-shadow")) failures.add("GL errors, logged above");
        int validation = PlatformServiceHarness.validationErrors();
        if (validation > 0) failures.add(validation + " Vulkan validation errors, logged above");
        if (failures.isEmpty()) {
            System.out.println("[box-shadow] PASS on " + on);
        } else {
            for (String failure : failures) System.out.println("[box-shadow] FAIL on " + on + ": " + failure);
        }
    }

    @Override
    public void dispose() {
    }
}
