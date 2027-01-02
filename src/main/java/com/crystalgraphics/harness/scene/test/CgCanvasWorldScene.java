package com.crystalgraphics.harness.scene.test;

import com.crystalgraphics.api.paint.CgColor;
import com.crystalgraphics.api.paint.brush.CgBrush;
import com.crystalgraphics.api.paint.effect.CgBackdropFilter;
import com.crystalgraphics.api.paint.effect.CgEffect;
import com.crystalgraphics.text.style.CgTextStyle;
import com.crystalgraphics.widget.CgUserWidget;
import com.crystalgraphics.widget.CgWidget;
import com.crystalgraphics.widget.CgWidgetSlot;
import com.crystalgraphics.widget.CgWidgetTree;
import com.crystalgraphics.api.canvas.CgCanvasLayer;
import com.crystalgraphics.api.canvas.CgCanvas;
import com.crystalgraphics.api.paint.CgPaint;
import com.crystalgraphics.api.font.CgFont;
import com.crystalgraphics.api.font.CgFontStyle;
import com.crystalgraphics.api.vector.CgStroke;
import com.crystalgraphics.api.vector.CgVectorPath;
import com.crystalgraphics.harness.FrameInfo;
import com.crystalgraphics.harness.InteractiveSceneLifecycle;
import com.crystalgraphics.harness.config.HarnessContext;
import com.crystalgraphics.harness.util.HarnessFontUtil;
import com.crystalgraphics.render.scene.CgScene;
import com.crystalgraphics.render.scene.component.CgCanvasComponent;
import com.crystalgraphics.render.scene.component.CgCanvasPainter;
import com.crystalgraphics.render.scene.component.CgQuadComponent;
import com.crystalgraphics.render.scene.sort.CgSortLayer;
import com.crystalgraphics.render.stage.CgRenderStage;

import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

/**
 * Canvas paintings standing in the world beside the same painting on the HUD: one upright, one turned and tilted, one
 * with a see-through pane before it and one behind it; one screen-sized at the window's middle, a pixel a pixel for
 * comparing with the HUD's; one facing the camera, one over a solid pane ({@code foreground}), one asked for a frame at
 * a time, and one whose painter throws. {@code -Dcrystalgraphics.harness.canvasWorld.spin=true} turns the left one,
 * for temporal anti-aliasing over moving text ({@code .canvasWorld.spinAfterPost=true}
 * draws it after post). {@code .canvasWorld.labels=<n>} spawns n small paintings instead, and
 * {@code .canvasWorld.texts=<n>} n text components in the same places, to time one against the other.
 */
public final class CgCanvasWorldScene implements InteractiveSceneLifecycle {

    private static final float W = 240f, H = 150f;
    private CgUserWidget board;
    private int count;
    private static final int LABELS = Integer.getInteger("crystalgraphics.harness.canvasWorld.labels", 0);
    private static final int TEXTS = Integer.getInteger("crystalgraphics.harness.canvasWorld.texts", 0);
    private static final boolean SPIN = Boolean.getBoolean("crystalgraphics.harness.canvasWorld.spin");

    private final List<CgCanvasComponent> signs = new ArrayList<>();
    private final List<CgQuadComponent> panes = new ArrayList<>();
    private CgRenderStage.Registration hud;
    private CgCanvasComponent oneFrame;

    private CgFont title, small;
    private final CgCanvasPainter painter = this::paint;

    private void paint(CgCanvas canvas, float w, float h) {
        canvas.box(0, 0, w, h).fill(0xFF25262A).radius(14).border(2, 0xFF5A5F6A).draw();
        canvas.box(12, 12, 96, 40).fill(0xFF3D7EDB).radius(8).draw();
        canvas.box(120, 12, 40, 40).fill(0xFFE0483D).radius(20).draw();
        canvas.textDraw().text("Canvas in world").font(title).at(12, 62).color(0xFFFFFFFF).submit();
        canvas.textDraw().text("boxes, clips, text, paths").font(small).at(12, 80).color(0xFFB0B6C0).submit();
        canvas.save();
        canvas.clip(170, 12, 56, 40);
        canvas.box(150, 20, 100, 100).fill(0xFF40A55C).radius(50).draw();
        canvas.restore();
        canvas.fill(CgVectorPath.builder().moveTo(20, 136).lineTo(48, 102).lineTo(76, 136).close().build(), 0xFFE9B831);
        canvas.stroke(CgVectorPath.builder().moveTo(90, 130).cubicTo(120, 80, 160, 170, 220, 104).build(),
                CgStroke.of(4f), 0xFF8E5BD0);
        canvas.spline().line(12, 96, 228, 96).width(1.5f).color(0xFF5A5F6A).draw();
    }

    @Override
    public void init(HarnessContext ctx) {
        ctx.getCamera3D().moveCamera(0f, 2.2f, 2f);
        ctx.getCamera3D().setPitch(-6f);
        title = CgFont.load(HarnessFontUtil.LATIN_FONT, CgFontStyle.REGULAR, 16);
        small = CgFont.load(HarnessFontUtil.LATIN_FONT, CgFontStyle.REGULAR, 12);
        CgScene scene = CgScene.client();
        if (LABELS + TEXTS > 0) {
            int n = Math.max(LABELS, TEXTS), side = (int) Math.ceil(Math.sqrt(n));
            ctx.getCamera3D().moveCamera(0f, 10f, 0f);
            ctx.getCamera3D().setPitch(-16f);
            for (int i = 0; i < n; i++) {
                String text = "label " + i;
                double x = (i % side - side * 0.5) * 1.5, z = -6 - (i / side) * 1.5;
                if (TEXTS > 0) {
                    scene.text(text).font(small).height(0.3f).at(x, 1, z).spawn();
                } else {
                    signs.add(scene.canvas((canvas, w, h) -> canvas.textDraw().text(text).font(small).at(2, 2).submit())
                            .size(1.2f, 0.4f).pixelsPerBlock(50f).facing(CgQuadComponent.Facing.CAMERA).at(x, 1, z).spawn());
                }
            }
            return;
        }
        signs.add(scene.canvas(painter).size(2.4f, 1.5f).at(-2.7, 2.2, -4).spawn());
        signs.add(scene.canvas(painter).size(2.4f, 1.5f).at(0, 2.2, -4)
                .rotation(new Quaternionf().rotateY(0.8f).rotateX(-0.3f)).spawn());
        signs.add(scene.canvas(painter).size(2.4f, 1.5f).at(2.7, 2.2, -4).spawn());
        signs.add(scene.canvas(painter).size(2.4f, 1.5f).at(0, 4.2, -5).spawn());
        panes.add(scene.quad(1f, 1.9f, null).fill(CgPaint.color(0x8040C0FF)).at(2.1, 2.2, -3.4).spawn());
        panes.add(scene.quad(1f, 1.9f, null).fill(CgPaint.color(0xFFC040FF)).at(3.5, 2.2, -4.6).spawn());
        // Straight ahead of the camera, 4 blocks: its top left lands on a whole pixel at the window's middle less half
        double pitch = Math.toRadians(6);
        signs.add(scene.canvas(painter).screenSize(W, H)
                .at(0, 2.2 - 4 * Math.sin(pitch), 2 - 4 * Math.cos(pitch)).spawn());
        signs.add(scene.canvas(painter).size(1.2f, 0.75f).pixelsPerBlock(200f).facing(CgQuadComponent.Facing.CAMERA).at(-3.2, 0.7, -4.5)
                .rotation(new Quaternionf().rotateY(1.2f)).spawn());
        panes.add(scene.quad(1.6f, 1f, null).fill(CgPaint.color(0xFF808890)).at(3f, 0.7, -3.8).spawn());
        signs.add(scene.canvas(painter).size(1.2f, 0.75f).pixelsPerBlock(200f).foreground(true).at(3f, 0.7, -4.4).spawn());
        signs.add(scene.canvas((canvas, w, h) -> {
            canvas.box(0, 0, w, h).fill(0xFFFF0000).draw();
            throw new IllegalStateException("a painter that throws, on purpose");
        }).size(1f, 1f).at(0, 0.4, -4).spawn());
        // A solid sign with a pane behind it that sorts after it, so depth alone can hide the pane; a see-through one
        // beside it for contrast
        signs.add(scene.canvas(painter).solid(14f).at(-1.6, 3.9, -4).spawn().size(1.2f, 0.75f).pixelsPerBlock(200f));
        signs.add(scene.canvas(painter).size(1.2f, 0.75f).pixelsPerBlock(200f).at(1.6, 3.9, -4).spawn());
        for (double x : new double[]{-1.2, 2.0}) {
            panes.add(scene.quad(0.8f, 0.8f, null).fill(CgPaint.color(0xFF30E0D0)).at(x, 3.9, -4.4)
                    .layer(CgSortLayer.EFFECTS).spawn());
        }
        // A layer has no form on a plane, so this one is painted into a picture: the two boxes fade as one
        signs.add(scene.canvas((canvas, w, h) -> {
            canvas.box(0, 0, w, h).fill(0xFF26282E).radius(10).draw();
            try (CgCanvasLayer group = canvas.layer().opacity(0.5f)) {
                canvas.box(20, 20, 130, 80).fill(0xFFE5484D).draw();
                canvas.box(90, 50, 130, 80).fill(0xFF3B82F6).draw();
            }
            canvas.textDraw().text("layer: a picture").font(small).at(12, 128).color(0xFFFFFFFF).submit();
        }).size(1.2f, 0.75f).pixelsPerBlock(200f).at(-1.6, -0.3, -4).spawn());
        // Glass: the scene behind, here two panes, seen through the painting's own pane
        panes.add(scene.quad(0.3f, 1f, null).fill(CgPaint.color(0xFFF2B93B)).at(-0.15, -0.3, -4.5).spawn());
        panes.add(scene.quad(0.3f, 1f, null).fill(CgPaint.color(0xFF3BB273)).at(0.25, -0.3, -4.5).spawn());
        signs.add(scene.canvas((canvas, w, h) -> canvas.textDraw().text("glass").font(title).at(12, 12).color(0xFFFFFFFF)
                .submit()).backdropFilter(CgBackdropFilter.FROSTED, 16f).size(1.2f, 0.75f).pixelsPerBlock(200f)
                .at(0, -0.3, -4).spawn());
        // A widget as content, changed while it stands
        CgTextStyle label = CgTextStyle.builder("harness:canvas_world_label").font(HarnessFontUtil.LATIN_FONT).size(24f)
                .effect(CgEffect.fill("fill").paint(0xFFFFFFFF)).build();
        board = CgWidgetTree.of(CgWidget.canvas("Root")
                .child(CgWidget.border("Panel")
                        .slot(CgWidgetSlot.builder().anchors(0f, 0f).offsets(0f, 0f, 240f, 150f).build())
                        .brush(CgBrush.WHITE).brushColour(CgColor.argb(0xFF203048))
                        .child(CgWidget.text("Count").style(label).text("widget 0")))
                .build()).newInstance();
        count = board.tree().index("Count");
        signs.add(scene.canvas(board, 240f, 150f).size(1.2f, 0.75f).pixelsPerBlock(200f).at(1.6, -0.3, -4).spawn());
        // Screen-sized and drawn after post: the HUD copy's colours, and no ghosting under temporal AA
        signs.add(scene.canvas(painter).screenSize(W, H).facing(CgQuadComponent.Facing.CAMERA).afterPost(true)
                .at(-3.6, -0.3, -4).spawn());
        // Behind the solid sign, so its left part alone shows
        signs.add(scene.canvas(painter).size(1.2f, 0.75f).pixelsPerBlock(200f).afterPost(true).at(-2.3, 4.05, -4.4).spawn());
        oneFrame = scene.canvas(painter).size(1.2f, 0.75f).pixelsPerBlock(200f).at(1.4, 0.5, -4.5);
        hud = CgRenderStage.HUD.register(CgRenderStage.SCREEN_WIDGETS, frame -> {
            CgCanvas canvas = frame.canvas();
            canvas.save();
            canvas.translate(16, canvas.clipBounds(new float[4])[3] - H - 16);
            painter.paint(canvas, W, H);
            canvas.restore();
        });
    }

    @Override
    public void render(HarnessContext ctx, FrameInfo frame) {
        if (oneFrame != null) oneFrame.once();
        if (board != null) board.text(count, "widget " + frame.getFrameNumber() / 30);
        if (SPIN) signs.get(0).afterPost(Boolean.getBoolean("crystalgraphics.harness.canvasWorld.spinAfterPost")).rotation(new Quaternionf().rotateZ(frame.getFrameNumber() * 0.02f));
        HarnessWorld.fire(ctx, ctx.getCamera3D().getViewMatrix(), ctx.getProjection());
    }

    @Override
    public void dispose() {
        signs.forEach(CgCanvasComponent::remove);
        panes.forEach(CgQuadComponent::remove);
        if (hud != null) hud.close();
        if (title != null) title.dispose();
        if (small != null) small.dispose();
    }

    @Override public boolean isRunning() { return true; }
    @Override public boolean uses3DCamera() { return true; }
    @Override public boolean shouldShutdownOnComplete() { return false; }
}
