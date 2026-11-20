package com.crystalgraphics.harness.scene.test;

import com.crystalgraphics.api.canvas.CgCanvas;
import com.crystalgraphics.api.texture.CgTextures;
import com.crystalgraphics.api.texture.CgTexture;
import com.crystalgraphics.compute.CgCompute;
import com.crystalgraphics.gpu.resource.CgTexture2D;
import com.crystalgraphics.harness.FrameInfo;
import com.crystalgraphics.harness.HarnessSceneLifecycle;
import com.crystalgraphics.harness.config.HarnessContext;
import com.crystalgraphics.harness.tool.DeviceErrors;
import com.crystalgraphics.harness.util.HarnessTarget;
import com.crystalgraphics.platform.PlatformServiceHarness;
import com.crystalgraphics.platform.rhi.CgRHI;
import com.crystalgraphics.render.CgRenderer;
import com.crystalgraphics.camera.CgCamera;
import com.crystalgraphics.render.graph.CgBufferDesc;
import com.crystalgraphics.render.graph.CgBufferUsage;
import com.crystalgraphics.render.graph.CgComputePass;
import com.crystalgraphics.render.graph.CgExecutor;
import com.crystalgraphics.render.graph.CgFrame;
import com.crystalgraphics.render.graph.CgFrameBuilder;
import com.crystalgraphics.render.graph.CgFrameGraph;
import com.crystalgraphics.render.graph.CgGraphBuffer;
import com.crystalgraphics.render.graph.CgGraphTexture;
import com.crystalgraphics.render.graph.CgLoad;
import com.crystalgraphics.render.graph.CgRecording;
import com.crystalgraphics.gpu.resource.CgTextureDesc;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import com.crystalgraphics.platform.rhi.format.CgFormat;
import com.crystalgraphics.api.texture.CgSampler;

/**
 * gpu-compute C3's gate: a chain of compute and raster passes in one frame graph, recorded and built on a worker
 * thread, every barrier derived by the executor. Kernels seed a history and step it twice, write an indirect
 * dispatch's group counts, and paint an image from the history's newest two versions through that dispatch; a raster
 * pass samples the image. Beside it, a texture history two dispatches write as an image, each adding 64 to the version
 * before: 128 only if each dispatch made the next version. {@code compute-graph.png} must match
 * {@code compute-graph-ref.png}, the same raster passes over the expected pixels written on the CPU, and so must
 * {@code compute-graph-again.png}, the frame executed again: the steps skipped, the arguments and the image made again.
 *
 * <p>Prints {@code [compute-graph] PASS} or {@code FAIL}; on Vulkan a validation error fails it. With
 * {@code -Dcrystalgraphics.graph.barriers=false} and {@code -Dcrystalgraphics.vulkan.syncValidation=true} the
 * synchronization checks must report hazards: the proof the clean run's barriers were the executor's.</p>
 */
public class CgComputeGraphTestScene implements HarnessSceneLifecycle {

    private static final int SIZE = 64, ORIGIN = 32, BESIDE = ORIGIN + SIZE + 16;

    private CgCompute kernels;

    @Override
    public void init(HarnessContext ctx) {
        kernels = CgCompute.load("harness:shaders/compute_graph.compute");
        for (String kernel : new String[]{"Args", "Seed", "Step", "Paint", "Accumulate"}) kernels.kernel(kernel).precache();
    }

    @Override
    public void render(HarnessContext ctx, FrameInfo frame) {
        int w = ctx.getScreenWidth(), h = ctx.getScreenHeight();
        CgGraphBuffer state = CgGraphBuffer.history("state", CgBufferDesc.elements(SIZE * SIZE, 16, CgBufferUsage.STORAGE));
        CgGraphTexture accum = CgGraphTexture.history("accum", CgTextureDesc.of(SIZE, SIZE, CgFormat.RGBA8_UNORM));
        CgFrameBuilder builder = new CgFrameBuilder();
        CgFrame built;
        ExecutorService worker = Executors.newSingleThreadExecutor();
        try {
            built = worker.submit(() -> builder.build(new CgFrameGraph().add(record(state, accum, w, h).seal()))).get();
        } catch (Exception e) {
            throw new IllegalStateException("recording or building on the worker failed", e);
        } finally {
            worker.shutdownNow();
        }

        HarnessTarget target = HarnessTarget.create(w, h, false);
        target.bind();
        target.clear(0.08f, 0.08f, 0.1f, 1f);
        CgExecutor.execute(built);
        target.captureToFile(ctx.getOutputDir(), "compute-graph.png");
        target.clear(0.08f, 0.08f, 0.1f, 1f);
        CgExecutor.executeAgain(built, false);
        target.captureToFile(ctx.getOutputDir(), "compute-graph-again.png");
        builder.recycle(built);

        CgRecording release = new CgRecording();
        release.release(state);
        release.release(accum);
        CgRenderer.executeNow(release);

        target.clear(0.08f, 0.08f, 0.1f, 1f);
        CgTexture2D reference = reference(), accumulated = accumulated();
        CgRecording rec = new CgRecording();
        show(rec, reference, accumulated, w, h);
        CgRenderer.executeNow(rec);
        target.captureToFile(ctx.getOutputDir(), "compute-graph-ref.png");
        reference.delete();
        accumulated.delete();
        target.unbind();
        target.delete();

        compare(ctx, DeviceErrors.checkAndLog("compute-graph"));
    }

    /**
     * The frame: arguments, a seeded history stepped twice, an image painted from it, a texture history accumulated
     * twice by kernels, both drawn.
     */
    private CgRecording record(CgGraphBuffer state, CgGraphTexture accum, int w, int h) {
        CgGraphBuffer args = CgGraphBuffer.transientBuffer("args",
                CgBufferDesc.of(16, CgBufferUsage.STORAGE, CgBufferUsage.INDIRECT));
        CgGraphTexture picture = CgGraphTexture.transientTexture("picture", CgTextureDesc.of(SIZE, SIZE, CgFormat.RGBA8_UNORM));
        CgRecording rec = new CgRecording();

        CgComputePass sizes = rec.compute("args");
        sizes.dispatch(kernels.kernel("Args"), 1).bind("ARGS", args);
        sizes.end();

        CgComputePass seed = rec.compute("seed");
        seed.dispatch(kernels.kernel("Seed"), SIZE, SIZE, 1).bind("OUT", state);
        seed.end();

        CgComputePass simulate = rec.compute("simulate");
        for (int i = 0; i < 2; i++) {
            simulate.dispatch(kernels.kernel("Step"), SIZE, SIZE, 1).bind("IN", state).bind("OUT", state);
        }
        simulate.end();

        CgComputePass paint = rec.compute("paint");
        paint.dispatchIndirect(kernels.kernel("Paint"), args, 0)
                .bind("IN", state)
                .bind("BEFORE", state.previous())
                .image("PICTURE", picture);
        paint.end();

        for (int i = 0; i < 2; i++) {
            CgComputePass accumulate = rec.compute("accumulate");
            accumulate.dispatch(kernels.kernel("Accumulate"), SIZE, SIZE, 1).image("ACCUM", accum).values()
                    .sampler("_Last", 0, accum.previous());
            accumulate.end();
        }

        show(rec, picture, accum, w, h);
        return rec;
    }

    /** {@code left} and {@code right} drawn texel for pixel at ORIGIN and BESIDE, over whatever is bound. */
    private static void show(CgRecording rec, CgTexture left, CgTexture right, int w, int h) {
        CgCanvas canvas = new CgCanvas();
        canvas.begin(rec, CgGraphTexture.current(), CgLoad.load(), CgCamera.screen(w, h), 1f);
        canvas.image(left, ORIGIN, ORIGIN, SIZE, SIZE);
        canvas.image(right, BESIDE, ORIGIN, SIZE, SIZE);
        canvas.end();
    }

    /** What the kernels must paint: red and green from the texel, blue 64 and 32 from the two versions. */
    private static CgTexture2D reference() {
        ByteBuffer pixels = ByteBuffer.allocateDirect(SIZE * SIZE * 4);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) pixels.put((byte) (x * 4)).put((byte) (y * 4)).put((byte) 96).put((byte) 255);
        }
        pixels.flip();
        CgTexture2D texture = CgTextures.of("harness.computeGraph.picture", CgTextureDesc.of(SIZE, SIZE, CgFormat.RGBA8_UNORM))
                .sampler(CgSampler.NEAREST_CLAMP);
        texture.write(0, 0, 0, SIZE, SIZE, CgFormat.RGBA8_UNORM, pixels);
        return texture;
    }

    /** What the texture history must hold after its two dispatches: 64 twice. */
    private static CgTexture2D accumulated() {
        ByteBuffer pixels = ByteBuffer.allocateDirect(SIZE * SIZE * 4);
        for (int i = 0; i < SIZE * SIZE; i++) pixels.put((byte) 128).put((byte) 128).put((byte) 128).put((byte) 255);
        pixels.flip();
        CgTexture2D texture = CgTextures.of("harness.computeGraph.accum", CgTextureDesc.of(SIZE, SIZE, CgFormat.RGBA8_UNORM))
                .sampler(CgSampler.NEAREST_CLAMP);
        texture.write(0, 0, 0, SIZE, SIZE, CgFormat.RGBA8_UNORM, pixels);
        return texture;
    }

    private static void compare(HarnessContext ctx, boolean glErrors) {
        CgRHI.Globals device = PlatformServiceHarness.deviceInfo();
        String on = device == null ? "gl" : device.name();
        int validation = PlatformServiceHarness.validationErrors();
        if (glErrors) {
            System.out.println("[compute-graph] FAIL on " + on + ": GL errors, logged above");
            return;
        }
        if (validation > 0) {
            System.out.println("[compute-graph] FAIL on " + on + ": " + validation + " Vulkan validation errors, logged above");
            return;
        }
        try {
            BufferedImage ref = ImageIO.read(new File(ctx.getOutputDir(), "compute-graph-ref.png"));
            boolean pass = true;
            for (String capture : List.of("compute-graph.png", "compute-graph-again.png")) {
                BufferedImage made = ImageIO.read(new File(ctx.getOutputDir(), capture));
                int differing = 0, firstX = -1, firstY = -1;
                for (int y = 0; y < ref.getHeight(); y++) {
                    for (int x = 0; x < ref.getWidth(); x++) {
                        if (made.getRGB(x, y) == ref.getRGB(x, y)) continue;
                        if (differing++ == 0) { firstX = x; firstY = y; }
                    }
                }
                if (differing > 0) {
                    pass = false;
                    System.out.println("[compute-graph] FAIL on " + on + ": " + capture + " differs in " + differing
                            + " pixels, the first at (" + firstX + ", " + firstY + "): 0x"
                            + Integer.toHexString(made.getRGB(firstX, firstY)) + " where the reference has 0x"
                            + Integer.toHexString(ref.getRGB(firstX, firstY)));
                }
            }
            if (pass) System.out.println("[compute-graph] PASS on " + on + ": the graph's picture, and again, match the reference");
        } catch (IOException e) {
            System.out.println("[compute-graph] FAIL: the captures could not be read: " + e);
        }
    }

    @Override
    public void dispose() {
    }
}
