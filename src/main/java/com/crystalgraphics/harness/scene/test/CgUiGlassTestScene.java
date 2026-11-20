package com.crystalgraphics.harness.scene.test;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.annotation.Nullable;
import javax.imageio.ImageIO;

import com.crystalgraphics.api.canvas.CgCanvas;
import com.crystalgraphics.api.canvas.CgCanvasLayer;
import com.crystalgraphics.api.paint.effect.CgBackdropFilter;
import com.crystalgraphics.api.paint.effect.CgFilter;
import com.crystalgraphics.api.paint.gradient.CgGradient;
import com.crystalgraphics.gpu.resource.CgFrameRing;
import com.crystalgraphics.gpu.resource.CgTexture2D;
import com.crystalgraphics.harness.FrameInfo;
import com.crystalgraphics.harness.HarnessSceneLifecycle;
import com.crystalgraphics.harness.config.HarnessContext;
import com.crystalgraphics.harness.tool.DeviceErrors;
import com.crystalgraphics.harness.util.HarnessTarget;
import com.crystalgraphics.platform.PlatformServiceHarness;
import com.crystalgraphics.platform.rhi.CgRHI;
import com.crystalgraphics.render.host.CgStageHost;
import com.crystalgraphics.render.stage.CgRenderStage;
import org.joml.Matrix4f;
import com.crystalgraphics.render.view.CgView;
import com.crystalgraphics.render.scene.CgScene;
import com.crystalgraphics.render.scene.renderer.CgSceneRenderer;
import com.crystalgraphics.gpu.resource.CgReadback;
import com.crystalgraphics.camera.CgCamera;
import com.crystalgraphics.api.mesh.CgMeshShapes;
import com.crystalgraphics.api.material.CgMaterial;

/**
 * The UI canvas's glass, preset by preset: the same backdrop, a pane through each, captured for the gate to compare
 * with its last run. Then two panes in layers, against the same panes drawn without them: an empty layer changes
 * nothing, and a pane sees what its layer drew under it. Last, a lab scene's view in an element, and the canvas's
 * photograph of it against the capture. P4.1's gate for {@code backdropFilter}, {@code view} and {@code photograph}.
 *
 * <p>Prints {@code [ui-glass] PASS} or {@code FAIL}; on Vulkan a validation error fails it. Captures land in its output
 * directory.</p>
 */
public class CgUiGlassTestScene implements HarnessSceneLifecycle {

    private static final int W = 480, H = 320;
    private static final float X = 90, Y = 60, PW = 300, PH = 200, R = 24;

    private static final String[] NAMES = {"default", "clear", "frosted", "liquid", "acrylic", "mica", "prism"};
    private static final CgBackdropFilter[] FILTERS = {CgBackdropFilter.DEFAULT, CgBackdropFilter.CLEAR,
            CgBackdropFilter.FROSTED, CgBackdropFilter.LIQUID, CgBackdropFilter.ACRYLIC, CgBackdropFilter.MICA,
            CgBackdropFilter.PRISM};

    private static final CgGradient SKY = CgGradient.linear(135).stop(0, 0xFF2040A0).stop(0.5f, 0xFFE06040).stop(1, 0xFF40C080);

    private enum Draw { NEW, NEW_IN_LAYER, RED_UNDER, RED_UNDER_IN_LAYER, VIEW, CHAIN_PANE, CHAIN_LAYER }

    /** CSS's {@code backdrop-filter: grayscale(1) contrast(1.2) blur(8px)}, and the same chain as a layer's filter. */
    private static final CgFilter CSS_CHAIN = CgFilter.grayscale(1f).then(CgFilter.contrast(1.2f)).then(CgFilter.blur(8f));

    private static final Matrix4f PROJECTION = CgCamera.perspectiveMatrix(new Matrix4f(), 60f, PW / PH, 0.05f, 100f);
    private final CgScene labScene = new CgScene();
    private final CgView lab = CgView.of(labScene);
    @Nullable private byte[] photo;

    private CgTexture2D logo;

    @Override
    public void init(HarnessContext ctx) {
        logo = CgTexture2D.create("crystalgraphics:textures/gui/logo.png");
        CgMaterial solid = CgMaterial.load("assets/harness/shader/dual_path_test.shader");
        labScene.mesh(CgMeshShapes.sphere(16, 24), solid).at(0, 0, -3).customData(0, 0.1f, 1f, 0.1f, 1f).spawn();
        lab.override(CgSceneRenderer.SKIP_UNREADY, false);   // drawn once: wait for the ball's pipeline
    }

    @Override
    public void render(HarnessContext ctx, FrameInfo frame) {
        List<String> failures = new ArrayList<>();
        for (int i = 0; i < NAMES.length; i++) draw(ctx, Draw.NEW, i, "new_" + NAMES[i] + ".png");
        draw(ctx, Draw.NEW_IN_LAYER, 3, "layer_liquid.png");
        // A layer's picture is one more blend through half floats: a level of rounding, never more
        compare(ctx, "new_liquid.png", "layer_liquid.png", "a pane in an empty layer", 1, failures);
        draw(ctx, Draw.RED_UNDER, 2, "red_frosted.png");
        draw(ctx, Draw.RED_UNDER_IN_LAYER, 2, "red_frosted_layer.png");
        compare(ctx, "red_frosted.png", "red_frosted_layer.png", "a pane over its layer's drawing", 1, failures);
        draw(ctx, Draw.CHAIN_PANE, 0, "chain_pane.png");
        draw(ctx, Draw.CHAIN_LAYER, 0, "chain_layer.png");
        // The pane blurs on the backdrop's half-resolution ladder, the layer by an exact Gaussian: over hard stripes they
        // part by a few levels. A wrong sigma or step order parts them by tens.
        compareInside(ctx, "chain_pane.png", "chain_layer.png", "a CSS chain as a pane and as a layer's filter", 24, 20,
                3f, failures);
        draw(ctx, Draw.VIEW, 0, "view.png");
        // A managed scene renders once, so no device frame ends by itself: the photograph lands when one does
        for (int f = 0; f < 10 && photo == null; f++) {
            CgRHI.get().endFrame();
            CgReadback.poll();
        }
        checkView(ctx, failures);
        report(failures, DeviceErrors.checkAndLog("ui-glass"));
    }

    /** The backdrop, then preset {@code i}'s pane as {@code how} says, into a capture named {@code file}. */
    private void draw(HarnessContext ctx, Draw how, int i, String file) {
        HarnessTarget target = HarnessTarget.create(W, H, false);
        target.bind();
        target.clear(0.05f, 0.05f, 0.07f, 1f);
        CgRenderStage.Registration drawing = CgRenderStage.HUD.register(100, frame -> {
            CgCanvas c = frame.canvas();
            c.fill(0, 0, W, H, SKY);
            for (int k = 0; k < 12; k++) c.fill(20 + k * 38, 0, 12, H, (k & 1) == 0 ? 0xFFFFFFFF : 0xFF101010);
            c.image(logo, 150, 90, 140, 140);
            boolean red = how == Draw.RED_UNDER || how == Draw.RED_UNDER_IN_LAYER;
            switch (how) {
                case NEW, RED_UNDER -> {
                    if (red) c.fill(X + 40, Y + 40, 120, 80, 0xFFFF2020);
                    c.box(X, Y, PW, PH).radius(R).backdropFilter(FILTERS[i]).draw();
                }
                case VIEW -> {
                    labScene.tick(1.0 / 60.0);
                    lab.camera().set(0, 0, 0, new Matrix4f(), PROJECTION);
                    c.view(lab, X, Y, PW, PH);
                    c.box(X, Y, PW, PH).border(2, 0xFFFFFFFF).draw();
                    c.photograph(W, (w, h, rgb) -> photo = rgb);
                }
                case CHAIN_PANE -> c.box(X, Y, PW, PH).backdropFilter(CgBackdropFilter.of(CSS_CHAIN)).draw();
                case CHAIN_LAYER -> {
                    // What is behind the pane, drawn again through the chain inside the pane's rect
                    try (CgCanvasLayer l = c.layer(X, Y, PW, PH).filter(CSS_CHAIN)) {
                        c.fill(0, 0, W, H, SKY);
                        for (int k = 0; k < 12; k++) c.fill(20 + k * 38, 0, 12, H, (k & 1) == 0 ? 0xFFFFFFFF : 0xFF101010);
                        c.image(logo, 150, 90, 140, 140);
                    }
                }
                case NEW_IN_LAYER, RED_UNDER_IN_LAYER -> {
                    try (CgCanvasLayer l = c.layer()) {
                        if (red) c.fill(X + 40, Y + 40, 120, 80, 0xFFFF2020);
                        c.box(X, Y, PW, PH).radius(R).backdropFilter(FILTERS[i]).draw();
                    }
                }
            }
        });
        CgStageHost.fireOverlay(CgRenderStage.HUD, W, H, 1f, target.external());
        drawing.close();
        CgFrameRing.endFrame();
        target.captureToFile(ctx.getOutputDir(), file);
        target.unbind();
        target.delete();
    }

    /** The ball in the view's middle, the backdrop outside it, and the photograph the capture, pixel for pixel. */
    private void checkView(HarnessContext ctx, List<String> failures) {
        BufferedImage view = read(ctx, "view.png");
        if (view == null) {
            failures.add("the view's capture could not be read");
            return;
        }
        int mid = view.getRGB((int) (X + PW / 2), (int) (Y + PH / 2));
        int r = mid >> 16 & 0xFF, g = mid >> 8 & 0xFF, b = mid & 0xFF;
        System.out.println("[ui-glass] the view's middle is (" + r + ", " + g + ", " + b + ")");
        if (g < 128 || r > g / 2 || b > g / 2) failures.add("the view's middle is (" + r + ", " + g + ", " + b + "), not the green ball");
        if (photo == null) {
            failures.add("the photograph never arrived");
            return;
        }
        int differ = 0;
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                int at = (y * W + x) * 3, px = view.getRGB(x, y);
                if ((photo[at] & 0xFF) != (px >> 16 & 0xFF) || (photo[at + 1] & 0xFF) != (px >> 8 & 0xFF)
                        || (photo[at + 2] & 0xFF) != (px & 0xFF)) {
                    differ++;
                }
            }
        }
        System.out.println("[ui-glass] the photograph: " + differ + " pixels differ from the capture");
        if (differ > 0) failures.add("the photograph differs from the capture at " + differ + " pixels");
    }

    /**
     * Fails {@code what} when, inside the pane's rect inset by {@code inset} pixels, a channel of the two captures
     * differs by more than {@code tolerance} levels or by more than {@code meanTolerance} on average.
     */
    private static void compareInside(HarnessContext ctx, String a, String b, String what, int inset, int tolerance,
                                      float meanTolerance, List<String> failures) {
        BufferedImage ia = read(ctx, a), ib = read(ctx, b);
        if (ia == null || ib == null) {
            failures.add(what + ": a capture could not be read");
            return;
        }
        int differ = 0, worst = 0;
        long sum = 0, n = 0;
        for (int y = (int) Y + inset; y < (int) (Y + PH) - inset; y++) {
            for (int x = (int) X + inset; x < (int) (X + PW) - inset; x++) {
                int pa = ia.getRGB(x, y), pb = ib.getRGB(x, y), d = 0;
                for (int shift = 0; shift <= 16; shift += 8) d = Math.max(d, Math.abs((pa >> shift & 0xFF) - (pb >> shift & 0xFF)));
                if (d > 0) differ++;
                worst = Math.max(worst, d);
                sum += d;
                n++;
            }
        }
        System.out.println("[ui-glass] " + what + ": " + differ + " of " + n + " pixels differ, by at most " + worst
                + ", mean " + String.format(Locale.ROOT, "%.2f", sum / (double) n));
        double mean = sum / (double) n;
        if (worst > tolerance || mean > meanTolerance) {
            failures.add(what + " differs inside at " + differ + " pixels, by up to " + worst + ", mean "
                    + String.format(Locale.ROOT, "%.2f", mean));
        }
    }

    /** Fails {@code what} when any channel of the two captures differs by more than {@code tolerance} levels. */
    private static void compare(HarnessContext ctx, String a, String b, String what, int tolerance, List<String> failures) {
        BufferedImage ia = read(ctx, a), ib = read(ctx, b);
        if (ia == null || ib == null) {
            failures.add(what + ": a capture could not be read");
            return;
        }
        int differ = 0, worst = 0;
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                int pa = ia.getRGB(x, y), pb = ib.getRGB(x, y);
                int d = 0;
                for (int shift = 0; shift <= 16; shift += 8) d = Math.max(d, Math.abs((pa >> shift & 0xFF) - (pb >> shift & 0xFF)));
                if (d > 0) differ++;
                worst = Math.max(worst, d);
            }
        }
        System.out.println("[ui-glass] " + what + ": " + differ + " pixels differ, by at most " + worst);
        if (worst > tolerance) failures.add(what + " differs at " + differ + " pixels, by up to " + worst);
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
            System.out.println("[ui-glass] FAIL on " + on + ": GL errors, logged above");
        } else if (validation > 0) {
            System.out.println("[ui-glass] FAIL on " + on + ": " + validation + " Vulkan validation errors, logged above");
        } else if (!failures.isEmpty()) {
            for (String failure : failures) System.out.println("[ui-glass] FAIL on " + on + ": " + failure);
        } else {
            System.out.println("[ui-glass] PASS on " + on + ": every preset's pane drawn; a pane in a layer as without it,"
                    + " to a level; a lab view drawn, its photograph exact");
        }
    }

    @Override
    public void dispose() {
    }
}
