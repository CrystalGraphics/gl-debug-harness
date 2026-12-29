package com.crystalgraphics.harness.scene.test;

import com.crystalgraphics.api.canvas.CgCanvas;
import com.crystalgraphics.api.canvas.CgKeptLayer;
import com.crystalgraphics.api.canvas.CgPaintChunk;
import com.crystalgraphics.api.material.CgMaterial;
import com.crystalgraphics.api.material.CgMaterialInstance;
import com.crystalgraphics.material.CgMaterialProxy;
import com.crystalgraphics.api.mesh.CgMesh;
import com.crystalgraphics.api.mesh.CgMeshShapes;
import com.crystalgraphics.api.paint.brush.CgBrush;
import com.crystalgraphics.api.texture.CgSampler;
import com.crystalgraphics.camera.CgCamera;
import com.crystalgraphics.harness.FrameInfo;
import com.crystalgraphics.harness.InteractiveSceneLifecycle;
import com.crystalgraphics.harness.capture.HarnessCapture;
import com.crystalgraphics.harness.config.HarnessContext;
import com.crystalgraphics.harness.tool.DeviceErrors;
import com.crystalgraphics.harness.util.HarnessTarget;
import com.crystalgraphics.media.image.CgImage;
import com.crystalgraphics.media.image.frames.CgImageFrames;
import com.crystalgraphics.media.image.CgImages;
import com.crystalgraphics.media.image.codec.webp.CgWebpMux;
import com.crystalgraphics.platform.PlatformServiceHarness;
import com.crystalgraphics.platform.rhi.CgRHI;
import com.crystalgraphics.render.CgFrameClock;
import com.crystalgraphics.render.CgRenderer;
import com.crystalgraphics.settings.CgGraphicsSettings;
import com.crystalgraphics.variable.CgVar;
import com.crystalgraphics.render.precache.CgPipelinePrecache;
import com.crystalgraphics.gpu.resource.CgTexture2D;
import com.crystalgraphics.render.view.CgView;
import com.crystalgraphics.render.host.CgStageHost;
import com.crystalgraphics.render.scene.CgScene;
import com.crystalgraphics.render.graph.CgGraphTexture;
import com.crystalgraphics.render.graph.CgLoad;
import com.crystalgraphics.render.graph.CgRasterPass;
import com.crystalgraphics.render.graph.CgRecording;
import com.sun.management.ThreadMXBean;
import org.joml.Matrix4f;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The gate for pictures on the GPU: a GIF, an APNG and a WebP drawn by the canvas, by a kept layer, by a brush and by
 * a material on a quad (in a raster pass and in the world), plus a streamed animation, at times that cross frames, loops and a finite end. Every drawing is
 * checked against the decoded frame the CPU says shows then. 1,000 instanced quads, each at its own time, are checked
 * the same way through {@code CG_IMAGE_FRAME_AT}. Steady frames report the bytes they allocate beside the same draws of
 * still pictures of the same sizes.
 *
 * <p>Prints {@code [animated-pictures] PASS} or {@code FAIL}; on Vulkan a validation error fails it.</p>
 */
public class CgAnimatedPicturesScene implements InteractiveSceneLifecycle {

    private static final int W = 400, H = 320;
    private static final int BG = 0xFF14141A;
    private static final double[] TIMES = {0, 0.02, 0.05, 0.11, 0.2, 0.31, 0.47, 0.64, 0.93, 1.31, 1.95, 3.0};
    private static final String[] FILES = {"emoji-bounce.gif", "apng-delays.png", "webp-anim-lossless.webp"};
    /** Where each file draws across a row. */
    private static final int[] COLUMN = {0, 140, 180};
    private static final int[] WORLD_X = {0, 240, 280};
    /** The distance a 60 degree view shows one unit as one pixel of the picture. */
    private static final double EYE = H / 2.0 / Math.tan(Math.toRadians(30));
    private static final Matrix4f WORLD_PROJECTION = new Matrix4f().perspective((float) Math.toRadians(60),
            (float) W / H, 1f, 1000f);
    private static final int CANVAS_ROW = 0, KEPT_ROW = 132, BRUSH_ROW = 170, MATERIAL_ROW = 200, STREAM_X = 220;
    private static final int STREAM_FRAMES = 300, GIVE_UP = 900;
    private static final int QUADS = 1000, QUAD_ROW = 236, PER_ROW = 80;

    private final CgImage[] pictures = new CgImage[FILES.length];
    private final CgMaterialInstance[] materials = new CgMaterialInstance[FILES.length];
    private final CgKeptLayer kept = new CgKeptLayer(), outer = new CgKeptLayer(), inner = new CgKeptLayer();
    private final CgScene world = new CgScene();
    private final CgView view = CgView.of(world);
    private CgImage streamed;
    /** One frame of each, the same size: what steady frames are measured against. */
    private final CgImage[] stills = new CgImage[FILES.length + 1];
    private final CgMaterialInstance[] stillMaterials = new CgMaterialInstance[FILES.length];
    private CgMaterialInstance stillTimes;
    private final CgBrush[][] brushes = new CgBrush[2][FILES.length];
    private long revision = 1;
    private CgMaterialInstance times;
    private final CgMaterialInstance[] worldMaterials = new CgMaterialInstance[FILES.length];
    private final List<String> failures = new ArrayList<>();
    private boolean running = true;
    private int frames;

    @Override
    public void init(HarnessContext ctx) {
        for (int i = 0; i < FILES.length; i++) {
            pictures[i] = CgImages.of("harness:textures/animated/" + FILES[i]);
            materials[i] = CgMaterial.load("assets/harness/shader/animated_picture.shader").instance();
            materials[i].sampler("_Picture", 0, pictures[i], CgSampler.NEAREST_CLAMP);
            worldMaterials[i] = CgMaterial.load("assets/harness/shader/animated_world.shader").instance();
        }
        times = CgMaterial.load("assets/harness/shader/animated_times.shader").instance();
        times.sampler("_Picture", 0, pictures[2], CgSampler.NEAREST_CLAMP);
        times.set1i("_Texel", 16 + 256 * 12);
    }

    /** Warms the world materials' pipelines, which are built over frames, then checks everything in one. */
    @Override
    public void render(HarnessContext ctx, FrameInfo frame) {
        if (!running) return;
        try {
            if (streamed == null) {
                loadStreamed();
                for (CgImage picture : pictures) await(picture);
                loadStills();
                placeWorld();
            }
            if (frames < GIVE_UP && !(worldMaterials[1].precache() & CgPipelinePrecache.remaining() == 0
                    && frames >= 60)) {
                clock(40 + frames++ / 60.0);
                drawWorld(ctx, "animated-pictures-warm.png");
                return;
            }
            if (frames >= GIVE_UP) failures.add("pipelines never precached: " + CgPipelinePrecache.remaining());
            for (int i = 1; i < FILES.length; i++) {
                worldMaterials[i].sampler("_Picture", 0, pictures[i], CgSampler.NEAREST_CLAMP);
            }
            checkFrames(ctx);
            checkStreamedRefusal();
            checkPlayback(ctx);
            checkAllocation();
        } catch (Exception e) {
            failures.add(String.valueOf(e));
            e.printStackTrace();
        }
        report();
        running = false;
    }

    /** A streamed picture has one layer, so a material asking it for a time of its own must be refused. */
    private void checkStreamedRefusal() {
        CgMaterialInstance times = CgMaterial.load("assets/harness/shader/animated_times.shader").instance();
        times.sampler("_Picture", 0, streamed, CgSampler.NEAREST_CLAMP);
        try {
            CgMaterialProxy.of(times).bindings();
            failures.add("a streamed picture was given to CG_IMAGE_FRAME_AT");
        } catch (IllegalStateException expected) {
            if (!expected.getMessage().contains("streams")) failures.add("refused as: " + expected.getMessage());
        }
    }

    /**
     * A paused picture is kept by a kept layer and a paint chunk, and both redraw it on a seek, with the clock still;
     * with animation turned off every drawing shows the first frame, the quads at their own times too.
     */
    private void checkPlayback(HarnessContext ctx) throws IOException {
        HarnessTarget target = HarnessTarget.create(W, H, false);
        target.bind();
        CgCanvas canvas = new CgCanvas();
        CgPaintChunk chunk = new CgPaintChunk();
        CgImage picture = pictures[2];
        int last = picture.timeline().count() - 1, a = 1, b = last;
        clock(300);
        try {
            picture.playback().seek(startOf(picture, a));
            picture.playback().pause();
            // The seek was while playing, so it is at its time still: the clock has not moved
            boolean replayed = playbackFrame(ctx, target, canvas, chunk, "paused", a);
            if (replayed) failures.add("playback: a chunk replayed before it held anything");
            clock(301);
            if (!playbackFrame(ctx, target, canvas, chunk, "held", a)) failures.add("playback: a held picture was not kept");

            picture.playback().seek(startOf(picture, b));
            if (playbackFrame(ctx, target, canvas, chunk, "sought", b)) failures.add("playback: a chunk replayed past a seek");

            CgGraphicsSettings.ANIMATE_PICTURES.var().set(CgVar.Source.CONSOLE, false);
            if (playbackFrame(ctx, target, canvas, chunk, "off", 0)) failures.add("playback: a chunk replayed past the setting");
            BufferedImage off = ImageIO.read(new File(ctx.getOutputDir(), "animated-pictures-playback-off.png"));
            CgImageFrames frames = picture.frames();
            expect(off, "material, animation off", COLUMN[2], MATERIAL_ROW, frames, 0, 1f);
            int texel = 12 * frames.width() + 16;
            ByteBuffer px = frames.pixels(0);
            int first = (px.get(texel * 4) & 0xFF) << 16 | (px.get(texel * 4 + 1) & 0xFF) << 8 | px.get(texel * 4 + 2) & 0xFF;
            for (int q = 0; q < QUADS; q++) {
                int got = off.getRGB(q % PER_ROW * 5 + 2, QUAD_ROW + q / PER_ROW * 5 + 2) & 0xFFFFFF;
                if (!near(got, first, 1)) {
                    failures.add("playback: quad " + q + " moved with animation off: " + hex(got));
                    break;
                }
            }

            CgGraphicsSettings.ANIMATE_PICTURES.var().clear(CgVar.Source.CONSOLE);
            playbackFrame(ctx, target, canvas, chunk, "on", b);
            picture.playback().play();
            playbackFrame(ctx, target, canvas, chunk, "playing", b);
            if (chunk.kept()) failures.add("playback: a playing picture was kept in a chunk");
        } finally {
            CgGraphicsSettings.ANIMATE_PICTURES.var().clear(CgVar.Source.CONSOLE);
            picture.playback().restart();
        }
        System.out.println("[animated-pictures] playback checked: frames " + a + " and " + b + " of " + (last + 1));
        target.unbind();
        target.delete();
    }

    private static long startOf(CgImage picture, int frame) {
        long ms = 0;
        while (picture.timeline().frameAt(ms) != frame) ms++;
        return ms;
    }

    /** Draws the frame with the chunk beside it, checks frame {@code frame} of picture 2, and says if it replayed. */
    private boolean playbackFrame(HarnessContext ctx, HarnessTarget target, CgCanvas canvas, CgPaintChunk chunk,
            String name, int frame) throws IOException {
        target.clear(0, 0, 0, 1);
        draw(canvas, true, false);
        CgImage picture = pictures[2];
        canvas.beginNow(W, H);
        boolean replayed = canvas.replay(chunk);
        if (!replayed) {
            canvas.beginChunk();
            canvas.image(picture, STREAM_X, KEPT_ROW, picture.width(), picture.height());
            canvas.endChunk(chunk);
        }
        // The outer layer is walked again with the inner one held, then holds it: it must still hear a seek
        try (CgKeptLayer.Walk walk = canvas.kept(outer, STREAM_X + 60, KEPT_ROW, 60, 38, name.equals("paused") ? 1 : 2)) {
            if (walk.draws()) {
                try (CgKeptLayer.Walk nested = canvas.kept(inner, STREAM_X + 60, KEPT_ROW, 50, 34, 1)) {
                    if (nested.draws()) {
                        canvas.image(picture, STREAM_X + 60, KEPT_ROW, picture.width(), picture.height());
                    }
                }
            }
        }
        canvas.end();
        String file = "animated-pictures-playback-" + name + ".png";
        target.captureToFile(ctx.getOutputDir(), file);
        BufferedImage shot = ImageIO.read(new File(ctx.getOutputDir(), file));
        CgImageFrames frames = picture.frames();
        expect(shot, "canvas, " + name, COLUMN[2], CANVAS_ROW, frames, frame);
        expect(shot, "kept layer, " + name, COLUMN[2], KEPT_ROW, frames, frame);
        expect(shot, "paint chunk, " + name, STREAM_X, KEPT_ROW, frames, frame);
        expect(shot, "nested kept layer, " + name, STREAM_X + 60, KEPT_ROW, frames, frame);
        expect(shot, "material, " + name, COLUMN[2], MATERIAL_ROW, frames, frame, 1f);
        return replayed;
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

    /** More frames than an array has layers, so it streams; frame f is a solid colour of its own. */
    private void loadStreamed() {
        CgWebpMux mux = new CgWebpMux(32, 24);
        byte[] canvas = new byte[32 * 24 * 4];
        for (int f = 0; f < STREAM_FRAMES; f++) {
            for (int p = 0; p < 32 * 24; p++) {
                canvas[p * 4] = (byte) f;
                canvas[p * 4 + 1] = (byte) (f * 7);
                canvas[p * 4 + 2] = (byte) (f * 31);
                canvas[p * 4 + 3] = -1;
            }
            mux.add(canvas, 33);
        }
        streamed = CgImages.of("animated-pictures:streamed.webp", mux.finish(0));
        await(streamed);
        if (streamed.stream() == null) failures.add("the streamed handle is resident");
    }

    private void loadStills() {
        for (int i = 0; i <= FILES.length; i++) {
            CgImage like = i < FILES.length ? pictures[i] : streamed;
            CgWebpMux mux = new CgWebpMux(like.width(), like.height());
            byte[] canvas = new byte[like.width() * like.height() * 4];
            for (int p = 3; p < canvas.length; p += 4) canvas[p] = -1;
            mux.add(canvas, 100);
            stills[i] = CgImages.of("animated-pictures:still" + i + ".webp", mux.finish(0));
            await(stills[i]);
            if (i < FILES.length) {
                brushes[0][i] = CgBrush.image(pictures[i]);
                brushes[1][i] = CgBrush.image(stills[i]);
            }
            if (i == FILES.length) continue;
            stillMaterials[i] = CgMaterial.load("assets/harness/shader/animated_picture.shader").instance();
            stillMaterials[i].sampler("_Picture", 0, stills[i], CgSampler.NEAREST_CLAMP);
        }
        stillTimes = CgMaterial.load("assets/harness/shader/animated_times.shader").instance();
        stillTimes.sampler("_Picture", 0, stills[2], CgSampler.NEAREST_CLAMP);
    }

    private static void await(CgImage image) {
        long until = System.currentTimeMillis() + 20_000;
        while (!image.ready()) {
            if (image.error() != null) throw new IllegalStateException(image.error());
            if (System.currentTimeMillis() > until) throw new IllegalStateException("not decoded: " + image.name());
            try {
                Thread.sleep(2);
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    private void checkFrames(HarnessContext ctx) throws IOException {
        HarnessTarget target = HarnessTarget.create(W, H, false);
        target.bind();
        CgCanvas canvas = new CgCanvas();
        List<Set<Integer>> seen = new ArrayList<>();
        for (int i = 0; i < FILES.length + 1; i++) seen.add(new HashSet<>());
        double base = 100;
        for (double t : TIMES) {
            clock(base + t);
            target.clear(0, 0, 0, 1);
            draw(canvas, true, true);
            String name = "animated-pictures-" + Math.round(t * 1000) + "ms.png";
            target.captureToFile(ctx.getOutputDir(), name);
            BufferedImage shot = ImageIO.read(new File(ctx.getOutputDir(), name));
            BufferedImage worldShot = drawWorld(ctx, "animated-pictures-world-" + Math.round(t * 1000) + "ms.png");
            target.bind();

            for (int i = 0; i < FILES.length; i++) {
                CgImageFrames frames = pictures[i].frames();
                int now = pictures[i].timeline().frameAt((long) Math.floor(t * 1000 + 1e-3));
                if (pictures[i].currentFrame() != now) {
                    failures.add(FILES[i] + " at " + t + ": currentFrame " + pictures[i].currentFrame() + ", not " + now);
                }
                seen.get(i).add(now);
                expect(shot, FILES[i] + " canvas at " + t, COLUMN[i], CANVAS_ROW, frames, now);
                expect(shot, FILES[i] + " kept layer at " + t, COLUMN[i], KEPT_ROW, frames, now);
                if (i > 0) expect(shot, FILES[i] + " brush at " + t, COLUMN[i], BRUSH_ROW, frames, now);
                // The world blends in linear light, so only its opaque and clear texels are the same colours
                if (i > 0) expect(worldShot, FILES[i] + " world quad at " + t, WORLD_X[i], MATERIAL_ROW, frames, now,
                        1f, true);
                // The GIF's 128 rows would run into the quads: its material draws its top 32
                expect(shot, FILES[i] + " material at " + t, COLUMN[i], MATERIAL_ROW, frames, now,
                        i == 0 ? 0.25f : 1f);
            }
            int shown = streamed.stream().shown();
            seen.get(FILES.length).add(shown);
            int colour = (shown & 0xFF) << 16 | (shown * 7 & 0xFF) << 8 | shown * 31 & 0xFF;
            int got = shot.getRGB(STREAM_X + 16, CANVAS_ROW + 12) & 0xFFFFFF;
            if (!near(got, colour, 2)) failures.add("streamed at " + t + ": " + hex(got) + " for frame " + shown);
            checkQuads(shot, t);
        }
        for (int i = 0; i < seen.size(); i++) {
            if (seen.get(i).size() < 3) failures.add((i < FILES.length ? FILES[i] : "streamed") + " showed only " + seen.get(i));
        }
        System.out.println("[animated-pictures] frames seen: " + seen);
        target.unbind();
        target.delete();
    }

    private static void clock(double seconds) {
        CgFrameClock.set(seconds);
        CgFrameClock.advance();
    }

    private void draw(CgCanvas canvas, boolean animated, boolean streaming) {
        canvas.beginNow(W, H);
        canvas.fill(0, 0, W, H, BG);
        CgImage[] shown = animated ? pictures : stills;
        for (int i = 0; i < FILES.length; i++) {
            canvas.image(shown[i], COLUMN[i], CANVAS_ROW, shown[i].width(), shown[i].height());
        }
        CgImage tail = animated && streaming ? streamed : stills[FILES.length];
        canvas.image(tail, STREAM_X, CANVAS_ROW, tail.width(), tail.height());
        // The still baseline redraws its layer every frame too, as an animated one's does
        try (CgKeptLayer.Walk walk = canvas.kept(kept, 0, KEPT_ROW, 220, 38, animated ? 0 : revision++)) {
            if (walk.draws()) {
                for (int i = 0; i < FILES.length; i++) {
                    canvas.image(shown[i], COLUMN[i], KEPT_ROW, shown[i].width(), shown[i].height());
                }
            }
        }
        for (int i = 1; i < FILES.length; i++) {
            canvas.box(COLUMN[i], BRUSH_ROW, shown[i].width(), shown[i].height()).fill(brushes[animated ? 0 : 1][i]).draw();
        }
        canvas.end();

        CgRecording rec = new CgRecording();
        CgCamera camera = new CgCamera().resolution(W, H).time(CgFrameClock.seconds());
        camera.projection().set(CgCamera.orthographicMatrix(new Matrix4f(), 0, W, H, 0, -1, 1));
        CgRasterPass pass = rec.raster("animated.materials").color(CgGraphTexture.current(), CgLoad.load()).camera(camera);
        for (int i = 0; i < FILES.length; i++) {
            pass.draw(CgMesh.quads(1), animated ? materials[i] : stillMaterials[i])
                    .customData(0, COLUMN[i], MATERIAL_ROW, pictures[i].width(), pictures[i].height());
        }
        for (int q = 0; q < QUADS; q++) {
            pass.draw(CgMesh.quads(1), animated ? times : stillTimes)
                    .customData(0, q % PER_ROW * 5, QUAD_ROW + q / PER_ROW * 5, quadSeconds(q), 0);
        }
        pass.end();
        CgRenderer.executeNow(rec);
    }

    /** Surface materials of the same pictures on quads in a scene of its own, drawn into its view's picture. */
    private BufferedImage drawWorld(HarnessContext ctx, String name) throws IOException {
        // A host frame stands before the view draws, as a game's does
        HarnessTarget host = HarnessTarget.create(W, H, true);
        host.bind();
        host.clear(0f, 0f, 0f, 1f);
        CgStageHost.frame(CgStageHost.WORLD_OPAQUE).set(0f, W, H, host.external()).camera()
                .set(0, 0, 0, new Matrix4f(), WORLD_PROJECTION);
        HarnessWorld.fireCallbacks();
        host.unbind();
        host.delete();
        world.environment().set(CgView.main().environment());
        world.tick(1.0 / 60.0);
        view.camera().set(0, 0, 0, new Matrix4f(), WORLD_PROJECTION);
        CgTexture2D picture = view.renderPicture(W, H, BG);
        HarnessCapture.texture(picture, 0, ctx.getOutputDir(), name);
        // A view's picture has its origin at the bottom left
        BufferedImage up = ImageIO.read(new File(ctx.getOutputDir(), name));
        BufferedImage down = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < H; y++) down.setRGB(0, y, W, 1, up.getRGB(0, H - 1 - y, W, 1, null, 0, W), 0, W);
        return down;
    }

    /** A quad per picture, kept: still pictures while pipelines warm, so no checked clock starts early. */
    private void placeWorld() {
        for (int i = 1; i < FILES.length; i++) {
            worldMaterials[i].sampler("_Picture", 0, stills[i], CgSampler.NEAREST_CLAMP);
            int w = pictures[i].width(), h = pictures[i].height();
            world.mesh(CgMeshShapes.quad(), worldMaterials[i])
                    .at(WORLD_X[i] + w / 2.0 - W / 2.0, H / 2.0 - MATERIAL_ROW - h / 2.0, -EYE)
                    .scale(w, h, 1)
                    .spawn();
        }
    }

    /** A time per quad, half a millisecond clear of every frame boundary. */
    private static float quadSeconds(int q) {
        return (q * 7 % 4001 + 0.5f) / 1000f;
    }

    private void checkQuads(BufferedImage shot, double t) {
        CgImageFrames frames = pictures[2].frames();
        int texel = 12 * frames.width() + 16;
        int wrong = 0;
        for (int q = 0; q < QUADS; q++) {
            int frame = pictures[2].timeline().frameAt((long) Math.floor(quadSeconds(q) * 1000 + 0.05));
            ByteBuffer px = frames.pixels(frame);
            int expected = (px.get(texel * 4) & 0xFF) << 16 | (px.get(texel * 4 + 1) & 0xFF) << 8 | px.get(texel * 4 + 2) & 0xFF;
            int got = shot.getRGB(q % PER_ROW * 5 + 2, QUAD_ROW + q / PER_ROW * 5 + 2) & 0xFFFFFF;
            if (!near(got, expected, 1) && wrong++ < 3) {
                failures.add("quad " + q + " (" + quadSeconds(q) + " s) at " + t + ": " + hex(got) + " for frame " + frame
                        + ", " + hex(expected));
            }
        }
        if (wrong > 3) failures.add("quads at " + t + ": " + wrong + " wrong");
    }

    private void expect(BufferedImage shot, String what, int x, int y, CgImageFrames frames, int frame) {
        expect(shot, what, x, y, frames, frame, 1f);
    }

    /** Samples a spread of texels of {@code frame} drawn 1:1 at (x, y), over its top {@code part}. */
    private void expect(BufferedImage shot, String what, int x, int y, CgImageFrames frames, int frame, float part) {
        expect(shot, what, x, y, frames, frame, part, false);
    }

    private void expect(BufferedImage shot, String what, int x, int y, CgImageFrames frames, int frame, float part,
            boolean wholeAlphaOnly) {
        ByteBuffer px = frames.pixels(frame);
        int w = frames.width(), h = Math.min(frames.height(), y == KEPT_ROW ? 32 : y == MATERIAL_ROW ? 32 : frames.height());
        if (part < 1) h = (int) (frames.height() * part);
        for (int sy = 1; sy < h; sy += Math.max(1, h / 7)) {
            for (int sx = 1; sx < w; sx += Math.max(1, w / 11)) {
                int p = (sy * w + sx) * 4;
                int a = px.get(p + 3) & 0xFF;
                if (wholeAlphaOnly && a > 0 && a < 255) continue;
                int expected = 0;
                for (int c = 0; c < 3; c++) {
                    int src = px.get(p + c) & 0xFF, bg = BG >> (16 - c * 8) & 0xFF;
                    expected = expected << 8 | (src * a + bg * (255 - a) + 127) / 255;
                }
                int got = shot.getRGB(x + sx, y + sy) & 0xFFFFFF;
                if (!near(got, expected, 2)) {
                    failures.add(what + " frame " + frame + " at " + sx + "," + sy + ": " + hex(got) + ", not " + hex(expected));
                    return;
                }
            }
        }
    }

    private static boolean near(int a, int b, int by) {
        for (int shift = 0; shift < 24; shift += 8) {
            if (Math.abs((a >> shift & 0xFF) - (b >> shift & 0xFF)) > by) return false;
        }
        return true;
    }

    private static String hex(int rgb) {
        return String.format("#%06x", rgb);
    }

    /** Bytes a steady frame allocates with the pictures, beside the same frame drawn with still pictures. */
    private void checkAllocation() {
        HarnessTarget target = HarnessTarget.create(W, H, false);
        target.bind();
        CgCanvas canvas = new CgCanvas();
        ThreadMXBean threads = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        long[] each = new long[3];
        double t = 200;
        // Rounds, so each variant is measured with the others warm too
        for (int round = 0, pass = 0; round < 3; round += pass == 2 ? 1 : 0, pass = (pass + 1) % 3) {
            boolean animated = pass < 2;
            for (int f = 0; f < 200; f++) {
                clock(t += 1 / 60.0);
                draw(canvas, animated, pass == 0);
            }
            long before = threads.getCurrentThreadAllocatedBytes();
            for (int f = 0; f < 120; f++) {
                clock(t += 1 / 60.0);
                draw(canvas, animated, pass == 0);
            }
            each[pass] = (threads.getCurrentThreadAllocatedBytes() - before) / 120;
            System.out.println("[animated-pictures] round " + round + " variant " + pass + ": " + each[pass]);
        }
        System.out.println("[animated-pictures] bytes a steady frame: animated " + each[0] + " with the streamed one, "
                + each[1] + " without, still pictures " + each[2]);
        target.unbind();
        target.delete();
    }

    private void report() {
        CgRHI.Globals device = PlatformServiceHarness.deviceInfo();
        String on = device == null ? "gl" : device.name();
        if (DeviceErrors.checkAndLog("animated-pictures")) failures.add("GL errors, logged above");
        int validation = PlatformServiceHarness.validationErrors();
        if (validation > 0) failures.add(validation + " Vulkan validation errors, logged above");
        if (failures.isEmpty()) {
            System.out.println("[animated-pictures] PASS on " + on + ": " + TIMES.length + " times of GIF, APNG, WebP and a"
                    + " streamed WebP, " + QUADS + " quads at their own times");
        } else {
            for (int i = 0; i < Math.min(25, failures.size()); i++) {
                System.out.println("[animated-pictures] FAIL on " + on + ": " + failures.get(i));
            }
            System.out.println("[animated-pictures] FAIL: " + failures.size() + " failures");
        }
    }

    @Override
    public void dispose() {
        kept.delete();
        outer.delete();
        inner.delete();
        view.releasePicture();
    }
}
