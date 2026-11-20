package com.crystalgraphics.harness.scene.test;

import com.crystalgraphics.api.canvas.CgCanvas;
import com.crystalgraphics.render.CgRenderer;
import com.crystalgraphics.harness.FrameInfo;
import com.crystalgraphics.harness.HarnessSceneLifecycle;
import com.crystalgraphics.harness.config.HarnessContext;
import com.crystalgraphics.harness.tool.DeviceErrors;
import com.crystalgraphics.harness.util.HarnessTarget;
import com.crystalgraphics.camera.CgCamera;
import com.crystalgraphics.render.graph.CgExecutor;
import com.crystalgraphics.render.graph.CgFrame;
import com.crystalgraphics.render.graph.CgFrameBuilder;
import com.crystalgraphics.render.graph.CgFrameGraph;
import com.crystalgraphics.render.graph.CgGraphTexture;
import com.crystalgraphics.render.graph.CgLoad;
import com.crystalgraphics.render.graph.CgRecording;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * render-graph G1's gate on a real driver: one picture drawn two ways, a recording executed now
 * ({@link CgRenderer#executeNow}) and a frame recorded and built on a worker thread then executed here, into two PNGs
 * that must be identical. A grid of flat quads and a row of rotated ones, deterministic.
 */
public class CgGraphExecutorTestScene implements HarnessSceneLifecycle {

    private static final Logger LOG = LogManager.getLogger("CrystalGraphics.GraphExecutorTest");

    private static final int COLS = 16, ROWS = 10, SPINNERS = 6;
    private static final float SIZE = 32f, SPACING = 44f, ORIGIN = 20f, SPINNER = 60f;

    @Override
    public void init(HarnessContext ctx) {
    }

    @Override
    public void render(HarnessContext ctx, FrameInfo frame) {
        int w = ctx.getScreenWidth(), h = ctx.getScreenHeight();
        String dir = ctx.getOutputDir();

        HarnessTarget graph = HarnessTarget.create(w, h, false);
        graph.bind();
        graph.clear(0.08f, 0.08f, 0.1f, 1f);
        CgRecording now = new CgRecording();
        record(now, w, h);
        CgRenderer.executeNow(now);
        graph.captureToFile(dir, "graph-executor-graph.png");
        graph.unbind();
        graph.delete();

        HarnessTarget threaded = HarnessTarget.create(w, h, false);
        threaded.bind();
        threaded.clear(0.08f, 0.08f, 0.1f, 1f);
        CgFrameBuilder builder = new CgFrameBuilder();
        ExecutorService worker = Executors.newSingleThreadExecutor();
        try {
            CgFrame built = worker.submit(() -> {
                CgRecording rec = new CgRecording();
                record(rec, w, h);
                return builder.build(new CgFrameGraph().add(rec.seal()));
            }).get();
            CgExecutor.execute(built);
            builder.recycle(built);
        } catch (Exception e) {
            throw new IllegalStateException("building on the worker failed", e);
        } finally {
            worker.shutdownNow();
        }
        threaded.captureToFile(dir, "graph-executor-threaded.png");
        threaded.unbind();
        threaded.delete();

        LOG.info("[graph-executor] two captures written; glError={}", DeviceErrors.checkAndLog("graph-executor"));
    }

    /** A grid of boxes and a row of turned spinners, on a canvas over whatever is bound. */
    private static void record(CgRecording rec, int w, int h) {
        CgCanvas canvas = new CgCanvas();
        canvas.begin(rec, CgGraphTexture.current(), CgLoad.load(), CgCamera.screen(w, h), 1f);
        for (int row = 0; row < ROWS; row++) {
            for (int col = 0; col < COLS; col++) {
                canvas.fill(ORIGIN + col * SPACING, ORIGIN + row * SPACING, SIZE, SIZE, colour(col, row));
            }
        }
        for (int i = 0; i < SPINNERS; i++) {
            canvas.save();
            canvas.translate(ORIGIN + 60f + i * 120f, ORIGIN + ROWS * SPACING + 60f)
                    .rotate((float) Math.toDegrees(0.4f + i * 0.7f)).translate(-SPINNER * 0.5f, -SPINNER * 0.5f);
            canvas.fill(0, 0, SPINNER, SPINNER, colour(i, ROWS));
            canvas.restore();
        }
        canvas.end();
    }

    private static int colour(int a, int b) {
        float hue = ((a + b * COLS) * 0.05f) % 1f;
        float r = clamp(Math.abs(hue * 6f - 3f) - 1f), g = clamp(2f - Math.abs(hue * 6f - 2f)), bl = clamp(2f - Math.abs(hue * 6f - 4f));
        return 0xFF000000 | ((int) (r * 255f) << 16) | ((int) (g * 255f) << 8) | (int) (bl * 255f);
    }

    private static float clamp(float v) {
        return v < 0f ? 0f : Math.min(1f, v);
    }

    @Override
    public void dispose() {
    }
}
