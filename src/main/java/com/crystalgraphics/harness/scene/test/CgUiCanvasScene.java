package com.crystalgraphics.harness.scene.test;

import com.crystalgraphics.api.canvas.CgCanvas;
import com.crystalgraphics.api.paint.effect.CgShadow;
import com.crystalgraphics.api.paint.gradient.CgGradient;
import com.crystalgraphics.api.paint.pattern.CgGrid;
import com.crystalgraphics.api.vector.CgCornerRadii;
import com.crystalgraphics.harness.FrameInfo;
import com.crystalgraphics.harness.InteractiveSceneLifecycle;
import com.crystalgraphics.harness.config.HarnessContext;
import com.crystalgraphics.render.stage.CgRenderStage;

/**
 * The UI canvas, a station per feature on a HUD stage: fills, corners, borders, gradients, grids, shadows, opacity
 * and intensity, transforms, clips at depth, pixel snapping and paint order. Each station is labelled by its place:
 * row by row, left to right, as {@link #STATIONS} lists them. P4.1's gate for the 2D canvas.
 */
public final class CgUiCanvasScene implements InteractiveSceneLifecycle {

    /** The stations, in drawing order. */
    static final String[] STATIONS = {
            "flat", "radii", "elliptical", "border", "split border", "linear", "radial", "conic",
            "two-point", "repeat", "grid", "checker", "shadow", "inset", "opacity", "rotated",
            "clip nest", "round clip", "rotated clip", "snap", "order", "many"};

    private static final float CELL = 150f, PAD = 20f, SIZE = 110f;
    private static final int COLUMNS = 8;

    private static final CgGradient LINEAR = CgGradient.linear(90).stop(0, 0xFF2050FF).stop(0.5f, 0xFFFFFFFF).stop(1, 0xFFFF4020);
    private static final CgGradient RADIAL = CgGradient.radial(0.5f, 0.5f, 0.5f, 0.5f).stop(0, 0xFFFFE070).stop(1, 0x00FF2060);
    private static final CgGradient CONIC = CgGradient.conic(0.5f, 0.5f, 0).stop(0, 0xFFFF0000).stop(0.33f, 0xFF00FF00)
            .stop(0.66f, 0xFF0000FF).stop(1, 0xFFFF0000);
    private static final CgGradient TWO_POINT = CgGradient.between(0.1f, 0.1f, 0.9f, 0.9f).stop(0, 0xFF101010).stop(1, 0xFF40E0D0);
    private static final CgGradient REPEAT = CgGradient.linear(45).stop(0, 0xFF303030).stop(0.1f, 0xFFE0E0E0).repeat();
    private static final CgGrid GRID = CgGrid.lines(0xFF80FFA0).cell(16, 16).width(1, 1);
    private static final CgGrid CHECKER = CgGrid.checker(0xFFC0C0C0, 0xFF404040).cell(10, 10);

    private CgRenderStage.Registration hud;
    private boolean running = true;
    private int turns;

    @Override
    public void init(HarnessContext ctx) {
        hud = CgRenderStage.HUD.register(0, frame -> {
            turns++;
            draw(CgCanvas.on(frame));
        });
    }

    @Override
    public void render(HarnessContext ctx, FrameInfo frame) {
    }

    private static void draw(CgCanvas c) {
        c.fill(0, 0, COLUMNS * CELL + PAD, 3 * CELL + PAD, 0xFF181A20);
        for (int i = 0; i < STATIONS.length; i++) {
            float x = PAD + (i % COLUMNS) * CELL, y = PAD + (i / COLUMNS) * CELL;
            c.save().translate(x, y);
            station(c, STATIONS[i]);
            c.restore();
        }
    }

    private static void station(CgCanvas c, String name) {
        switch (name) {
            case "flat" -> c.fill(0, 0, SIZE, SIZE, 0xFF3070E0);
            case "radii" -> c.box(0, 0, SIZE, SIZE).fill(0xFF30C080).radius(24).draw();
            case "elliptical" -> c.box(0, 0, SIZE, SIZE).fill(0xFFE0A030)
                    .radii(new CgCornerRadii(50, 20, 10, 40, 30, 30, 0, 0)).draw();
            case "border" -> c.box(0, 0, SIZE, SIZE).fill(0xFF202838).radius(12).border(6, 0xFFFFFFFF).draw();
            case "split border" -> c.box(0, 0, SIZE, SIZE).fill(0xFF303030)
                    .border(4, 10, 16, 22, 0xFFFF4040, 0xFF40FF40, 0xFF4080FF, 0xFFFFE040).draw();
            case "linear" -> c.fill(0, 0, SIZE, SIZE, LINEAR);
            case "radial" -> c.box(0, 0, SIZE, SIZE).fill(RADIAL).radius(SIZE / 2).draw();
            case "conic" -> c.box(0, 0, SIZE, SIZE).fill(CONIC).radius(SIZE / 2).draw();
            case "two-point" -> c.fill(0, 0, SIZE, SIZE, TWO_POINT);
            case "repeat" -> c.fill(0, 0, SIZE, SIZE, REPEAT);
            case "grid" -> {
                c.fill(0, 0, SIZE, SIZE, 0xFF102018);
                c.fill(0, 0, SIZE, SIZE, GRID);
            }
            case "checker" -> c.box(0, 0, SIZE, SIZE).fill(CHECKER).radius(16).draw();
            case "shadow" -> c.box(15, 15, 80, 80).fill(0xFFF0F0F0).radius(10)
                    .shadow(CgShadow.of(6, 8, 16, 0xC0000000)).draw();
            case "inset" -> c.box(0, 0, SIZE, SIZE).fill(0xFF5080C0).radius(14)
                    .shadow(CgShadow.of(0, 4, 12, 0xE0000000).inset()).draw();
            case "opacity" -> {
                c.fill(0, 0, SIZE, SIZE, 0xFFFFFFFF);
                c.save().opacity(0.5f);
                c.fill(20, 20, 70, 70, 0xFFE02020);
                c.restore();
            }
            case "rotated" -> {
                c.save().translate(SIZE / 2, SIZE / 2).rotate(30).translate(-35, -35);
                c.box(0, 0, 70, 70).fill(0xFFC040E0).radius(8).border(3, 0xFFFFFFFF).draw();
                c.restore();
            }
            case "clip nest" -> {
                c.save();
                for (int k = 0; k < 8; k++) c.clip(k * 6, k * 4, SIZE - k * 8, SIZE - k * 6);
                c.fill(0, 0, SIZE, SIZE, LINEAR);
                c.restore();
            }
            case "round clip" -> {
                c.save().clip(0, 0, SIZE, SIZE, CgCornerRadii.of(30));
                c.fill(-20, -20, SIZE + 40, SIZE + 40, CONIC);
                c.restore();
            }
            case "rotated clip" -> {
                c.save().translate(SIZE / 2, SIZE / 2).rotate(-20).translate(-40, -40).clip(0, 0, 80, 80, CgCornerRadii.of(12));
                c.fill(-30, -30, 140, 140, GRID);
                c.restore();
            }
            case "snap" -> {
                // Fractional rects: edges on device pixels, abutting tiles leave no seam
                for (int k = 0; k < 10; k++) c.fill(k * 10.4f, 0.3f, 10.4f, SIZE - 0.6f, (k & 1) == 0 ? 0xFF808080 : 0xFF909090);
            }
            case "order" -> {
                // Overlapping items of two looks: the later always on top, however they batch
                for (int k = 0; k < 5; k++) {
                    c.fill(k * 18, k * 18, 40, 40, 0xFF2080FF);
                    c.box(k * 18 + 10, k * 18 + 10, 40, 40).fill(0xFFFF8020).radius(6).draw();
                }
            }
            case "many" -> {
                // A thousand small items of alternating looks that overlap nothing: one batch each look
                for (int k = 0; k < 1000; k++) {
                    float px = (k % 40) * 2.75f, py = (k / 40) * 4.4f;
                    if ((k & 1) == 0) c.fill(px, py, 2f, 3f, 0xFF40E080);
                    else c.box(px, py, 2f, 3f).fill(0xFFE04080).radius(1).draw();
                }
            }
            default -> throw new IllegalStateException(name);
        }
    }

    @Override
    public void dispose() {
        if (hud != null) hud.close();
        System.out.println("[ui-canvas] HUD turns: " + turns);
        running = false;
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public boolean uses3DCamera() {
        // The harness fires its HUD stage for 3D scenes alone; the world under it is empty
        return true;
    }

    @Override
    public boolean shouldShutdownOnComplete() {
        return true;
    }
}
