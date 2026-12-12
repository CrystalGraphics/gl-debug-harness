package com.crystalgraphics.harness.scene.test;

import java.util.List;

import org.joml.Quaternionf;

import com.crystalgraphics.api.font.CgFont;
import com.crystalgraphics.api.font.CgFontStyle;
import com.crystalgraphics.api.canvas.CgPictureField;
import com.crystalgraphics.api.canvas.CgPictureFields;
import com.crystalgraphics.api.texture.CgTextures;
import com.crystalgraphics.api.material.CgBlendMode;
import com.crystalgraphics.api.material.CgMaterial;
import com.crystalgraphics.api.material.CgShadingModels;
import com.crystalgraphics.api.material.CgSurfaceMaterial;
import com.crystalgraphics.api.paint.CgColor;
import java.util.ArrayList;
import com.crystalgraphics.api.paint.brush.CgBrush;
import com.crystalgraphics.api.paint.effect.CgBackdropFilter;
import com.crystalgraphics.api.paint.gradient.CgGradient;
import com.crystalgraphics.svg.SvgPicture;
import com.crystalgraphics.harness.FrameInfo;
import com.crystalgraphics.harness.InteractiveSceneLifecycle;
import com.crystalgraphics.harness.camera.Camera3D;
import com.crystalgraphics.harness.config.HarnessContext;
import com.crystalgraphics.harness.util.HarnessFontUtil;
import com.crystalgraphics.render.debug.CgDebugDraw;
import com.crystalgraphics.render.scene.CgScene;
import com.crystalgraphics.render.scene.component.CgPrimitiveComponent;
import com.crystalgraphics.render.scene.component.CgQuadComponent;
import com.crystalgraphics.api.paint.effect.CgEffect;
import com.crystalgraphics.text.style.CgTextStyle;
import com.crystalgraphics.widget.CgUserWidget;
import com.crystalgraphics.widget.CgWidget;
import com.crystalgraphics.widget.CgWidgetSlot;
import com.crystalgraphics.widget.CgWidgetTree;

/**
 * The world side of the UI renderer, a station per feature on the harness floor (P4.1's UI11; UI0's 3D gate): quads
 * turned and facing, coloured, textured and translucent; quads the 2D canvas paints at their size on screen; glass
 * that sees glass behind it; a user widget; the debug draw. Scene id {@code ui-world}.
 *
 * <pre>{@code
 * ./gradlew :gl-debug-harness:runHarness --args="--mode=ui-world --rhi=vulkan"
 * }</pre>
 */
public final class CgUiWorldTestScene implements InteractiveSceneLifecycle {

    private static final String LOGO = "crystalgraphics:textures/gui/logo.png";

    private final List<CgPrimitiveComponent<?>> spawned = new ArrayList<>();
    private Camera3D camera;
    private CgUserWidget board;
    private int banner;
    private CgFont debugFont;
    private CgQuadComponent boardQuad;

    @Override
    public void init(HarnessContext ctx) {
        camera = ctx.getCamera3D();
        camera.moveCamera(0f, 1.6f, 4f);
        camera.setYaw(0f);
        camera.setPitch(0f);
        camera.setMoveSpeed(6f);
        quads(CgScene.client());
        pictures(CgScene.client());
        glass(CgScene.client());
        widget(CgScene.client());
        debugFont = CgFont.load(HarnessFontUtil.LATIN_FONT, CgFontStyle.REGULAR, 32);
        CgDebugDraw.font(debugFont);
        CgDebugDraw.sphere(-5.2, 3.4, -3, 0.6, 0xFF4080FF, CgDebugDraw.FOREVER);
    }

    /**
     * Station 5, far left: the debug draw. A box, an arrow, a point and a label each frame, the sphere above drawn once
     * for good; a line through the red quad tested against its depth, and the same line in the foreground over it.
     */
    private static void debug() {
        CgDebugDraw.box(-6, 0.5, -3.5, -4.6, 1.9, -2.5, 0xFF40FF60);
        CgDebugDraw.arrow(-6, 2.4, -3, -4.4, 2.4, -3, 0xFFFFD040);
        CgDebugDraw.point(-5.3, 1.2, -3, 0.3, 0xFFFF40FF);
        CgDebugDraw.text(-5.3, 4.4, -3, "CgDebugDraw", 0xFFFFFFFF);
        CgDebugDraw.line(-4.4, 1.0, -2.6, -2.6, 1.4, -1.4, 0xFFFF4040);
        CgDebugDraw.foreground().drawLine(-4.4, 1.3, -2.6, -2.6, 1.7, -1.4, 0xFFFFFFFF);
    }

    /**
     * Station 4, right: a user widget on a turned quad, its label counting every 60 frames and its banner stepping
     * every 30: a picture repainted on change only, a pose change included.
     */
    private void widget(CgScene scene) {
        CgTextStyle label = CgTextStyle.builder("harness:ui_world_label").font(HarnessFontUtil.LATIN_FONT).size(24f)
                .effect(CgEffect.stroke("outline").width(4f).paint(0xFF000000))
                .effect(CgEffect.fill("fill").paint(0xFFFFFFFF)).build();
        board = CgWidgetTree.of(CgWidget.canvas("Root")
                .child(CgWidget.border("Panel")
                        .slot(CgWidgetSlot.builder().anchors(0f, 0f).offsets(0f, 0f, 400f, 120f).build())
                        .brush(CgBrush.WHITE).brushColour(CgColor.argb(0xFF203048))
                        .child(CgWidget.horizontalBox("Row")
                                .slot(CgWidgetSlot.builder().padding(12f, 12f, 12f, 12f).build())
                                .child(CgWidget.image("Icon").brush(CgBrush.svg("harness:svg/badge.svg").size(96f, 96f)))
                                .child(CgWidget.text("Count").style(label).text("Count 0"))))
                .child(CgWidget.image("Banner")
                        .slot(CgWidgetSlot.builder().anchors(0f, 0f).offsets(90f, 150f, 220f, 60f).build())
                        .brush(CgBrush.WHITE.tint(CgColor.argb(0xFFE08030))).pivot(0.5f, 0.5f))
                .build()).newInstance();
        banner = board.tree().index("Banner");
        boardQuad = scene.quad(2f, 1.05f, null).widget(board, 400f, 210f).at(5.2, 1.6, -3)
                .rotation(new Quaternionf().rotateY(-0.35f)).spawn();
        spawned.add(boardQuad);
    }

    /**
     * Station 3, above: two panes over a striped wall, the nearer overlapping the farther, so it shows that pane through
     * itself, blurred with the wall.
     */
    private void glass(CgScene scene) {
        int[] colours = {0xFFE04040, 0xFFF0C030, 0xFF40C060, 0xFF3080F0, 0xFFA050E0};
        spawned.add(scene.quad(4f, 1.6f, null).paint((canvas, w, h) -> {
            float stripe = w / 20f;
            for (int k = 0; k < 20; k++) canvas.box(k * stripe, 0f, stripe, h).fill(colours[k % colours.length]).draw();
        }).at(0, 3.6, -5).spawn());
        // A pixel of the look tuned on screen is a 64th of a block here
        spawned.add(scene.quad(1.4f, 1.0f, null).radii(0.15f).backdropFilter(CgBackdropFilter.FROSTED.scaled(1 / 64f))
                .at(-0.45, 3.65, -4.3).spawn());
        spawned.add(scene.quad(1.4f, 1.0f, null).radii(0.2f).backdropFilter(CgBackdropFilter.LIQUID.scaled(1 / 64f))
                .at(0.05, 3.45, -3.7).spawn());
    }

    /**
     * Station 2, right of centre: quads the canvas paints, at the size each stands on screen: a gradient, an SVG facing
     * the camera near and far, a rounded panel with a border, and the logo with a stroke and glow from its silhouette,
     * on a quad with room for them; it shows once the logo's field is built, the quad painting itself again till then.
     */
    private void pictures(CgScene scene) {
        SvgPicture badge = SvgPicture.of("harness:svg/badge.svg");
        spawned.add(scene.quad(1.2f, 0.8f, null)
                .fill(CgGradient.linear(90).stop(0f, 0xFFFF8040).stop(1f, 0xFF4060FF)).at(1.2, 1.4, -2).spawn());
        spawned.add(scene.quad(0.6f, 0.6f, null).fill(CgBrush.svg(badge)).facing(CgQuadComponent.Facing.CAMERA)
                .at(2.4, 1.4, -1.5).spawn());
        spawned.add(scene.quad(0.6f, 0.6f, null).fill(CgBrush.svg(badge)).facing(CgQuadComponent.Facing.CAMERA)
                .at(4.0, 2.4, -14).spawn());
        spawned.add(scene.quad(1.6f, 0.6f, null).paint((canvas, w, h) ->
                canvas.box(0f, 0f, w, h).fill(0xD0203048).radius(h * 0.25f).border(h * 0.06f, 0xFFE0E8FF).draw())
                .at(1.8, 0.6, -2.2).rotation(new Quaternionf().rotateY(-0.5f)).spawn());
        float design = 100f, room = LOOK.reach(), side = 0.8f * (design + 2 * room) / design;
        spawned.add(scene.quad(side, side, null).paint((canvas, w, h) -> {
            float u = w / (design + 2 * room);
            canvas.save().scale(u, u).translate(room, room);
            CgPictureField field = CgPictureFields.of(LOGO, canvas.deviceSize(design, design),
                    canvas.deviceLength(LOOK.reach()));
            if (field == null) canvas.loading();   // built after this frame: the quad paints again
            else canvas.pictureEffects(field, 0, 0, design, design, LOOK, 0xFFFFFFFF, false);
            canvas.box(0, 0, design, design).fill(CgTextures.of(LOGO)).draw();
            if (field != null) canvas.pictureEffects(field, 0, 0, design, design, LOOK, 0xFFFFFFFF, true);
            canvas.restore();
        }).facing(CgQuadComponent.Facing.CAMERA).at(3.3, 1.5, -1.8).spawn());
    }

    /** The logo's look on station 2: a stroke outside it and a glow past that, in the picture's design units. */
    private static final CgEffect LOOK = CgEffect.of(
            CgEffect.outerGlow("glow").blur(6f).spread(2f).paint(0xFFFF40C0).blend(CgBlendMode.ADDITIVE),
            CgEffect.stroke("stroke").width(3f).paint(0xFFFFFFFF).align(CgEffect.Align.OUTSIDE),
            CgEffect.fill("picture"));

    /** Station 1, left of centre: a quad of each facing, coloured, textured and translucent. */
    private void quads(CgScene scene) {
        CgMaterial red = CgSurfaceMaterial.of("harness:ui_world_red").tint(0xFFE04040)
                .shading(CgShadingModels.UNLIT).twoSided().build();
        CgMaterial logo = CgSurfaceMaterial.of("harness:ui_world_logo", LOGO).blend(CgBlendMode.ALPHA)
                .shading(CgShadingModels.UNLIT).twoSided().build();
        CgMaterial veil = CgSurfaceMaterial.of("harness:ui_world_veil").tint(0x804080FF).blend(CgBlendMode.ALPHA)
                .shading(CgShadingModels.UNLIT).twoSided().build();
        // Turned: a plane, kept, drawing velocity
        spawned.add(scene.quad(1f, 0.6f, red).at(-3.5, 1.2, -2).rotation(new Quaternionf().rotateY(0.6f)).spawn());
        spawned.add(scene.quad(1f, 1f, logo).at(-2.2, 1.2, -2).spawn());
        // Facing: square to the screen, and upright about Y
        spawned.add(scene.quad(0.8f, 0.8f, logo).facing(CgQuadComponent.Facing.CAMERA).at(-1.0, 2.2, -3).spawn());
        spawned.add(scene.quad(0.6f, 1.2f, red).facing(CgQuadComponent.Facing.UPRIGHT).at(-1.0, 0.7, -3).spawn());
        // Translucent, over the logo behind it
        spawned.add(scene.quad(1.2f, 0.5f, veil).at(-2.2, 1.0, -1.6).spawn());
    }

    @Override
    public void render(HarnessContext ctx, FrameInfo frame) {
        long n = frame.getFrameNumber();
        debug();
        // Off the gate's capture at 120: a new digit's glyph generates for a frame before it shows
        if (n % 60 == 30) board.text("Count", "Count " + n / 60);
        if (n % 30 == 15) board.translation(banner, (n / 30) % 2 == 0 ? 0f : 40f, 0f);
        HarnessWorld.fire(ctx, camera.getViewMatrix(), ctx.getProjection());
    }

    @Override
    public void dispose() {
        CgDebugDraw.clear();
        if (debugFont != null) debugFont.dispose();
        for (CgPrimitiveComponent<?> c : spawned) c.remove();
        spawned.clear();
    }

    @Override public boolean isRunning() { return true; }
    @Override public boolean uses3DCamera() { return true; }
    @Override public boolean shouldShutdownOnComplete() { return false; }
}
