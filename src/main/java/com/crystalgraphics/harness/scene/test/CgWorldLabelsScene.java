package com.crystalgraphics.harness.scene.test;

import com.crystalgraphics.render.scene.CgScene;
import com.crystalgraphics.render.scene.component.CgLabelComponent;
import com.crystalgraphics.api.font.CgFont;
import com.crystalgraphics.api.font.CgFontStyle;
import com.crystalgraphics.harness.FrameInfo;
import com.crystalgraphics.harness.InteractiveSceneLifecycle;
import com.crystalgraphics.harness.config.HarnessContext;
import com.crystalgraphics.harness.util.HarnessFontUtil;
import com.crystalgraphics.text.style.CgTextLayer;
import com.crystalgraphics.text.style.CgTextStyle;

/**
 * World labels under load: a square grid of {@code -Dcrystalgraphics.harness.labels=<n>} (400) labels, each outlined
 * and shadowed, near ones large and far ones small, so a frame mixes raster tiers and shadow cells. Profile it with the
 * {@code crystalgraphics.text} and {@code crystalgraphics.gl} channels for flushes and transitions per frame.
 *
 * <p>Each is a spawned {@code CgLabelComponent}: captured once, a matrix a frame after. {@code .labels.changing=true}
 * makes some change, for the retained labels' rewrites: every 16th counts up every 4 frames, every 32nd changes colour
 * every 30, and the last eighth are hidden for frames 90 to 179 of every 180.</p>
 */
public final class CgWorldLabelsScene implements InteractiveSceneLifecycle {

    private static final int COUNT = Integer.getInteger("crystalgraphics.harness.labels", 400);
    private static final boolean CHANGING = Boolean.getBoolean("crystalgraphics.harness.labels.changing");
    private static final float SPACING = 3f;
    /**
     * Outlined 0.08 em in black over a soft drop shadow, at the font's 48 px: lengths in pixels at that size, so the
     * shadow sits 3 px down and right with a sigma of 2.
     */
    private static final CgTextStyle LABEL = CgTextStyle.builder("harness:world_label").size(48f * 72f / 96f)
            .layer(CgTextLayer.shadow("drop").offset(3f, 3f).blur(2f).paint(0xC0000000))
            .layer(CgTextLayer.outline("outline").width(0.08f * 48f).paint(0xFF000000))
            .layer(CgTextLayer.fill("fill")).build();

    private final CgLabelComponent[] labels = new CgLabelComponent[COUNT];
    private CgFont font;

    @Override
    public void init(HarnessContext ctx) {
        int side = (int) Math.ceil(Math.sqrt(COUNT));
        ctx.getCamera3D().moveCamera(0f, 6f, side * SPACING * 0.5f + 8f);
        ctx.getCamera3D().setPitch(-12f);
        ctx.getCamera3D().setMoveSpeed(12f);
        font = CgFont.load(HarnessFontUtil.LATIN_FONT, CgFontStyle.REGULAR, 48);
        float half = (side - 1) * SPACING * 0.5f;
        CgScene scene = CgScene.client();
        for (int i = 0; i < COUNT; i++) {
            int col = i % side, row = i / side;
            labels[i] = scene.label("label " + i).font(font).height((i & 3) == 0 ? 0.9f : 0.4f)
                    .at(col * SPACING - half, 1.5, row * SPACING - half).spawn();
            labels[i].draw().style(LABEL).color(0xFFFFFFFF);
        }
    }

    @Override
    public void render(HarnessContext ctx, FrameInfo frame) {
        long n = frame.getFrameNumber();
        if (CHANGING) {
            int shown = (n / 90) % 2 == 1 ? COUNT - COUNT / 8 : COUNT;
            for (int i = 0; i < COUNT; i++) {
                CgLabelComponent label = labels[i];
                if (i % 16 == 7 && n % 4 == 0) label.text("label " + i + ": " + n / 4);
                if (i % 32 == 3 && n % 30 == 0) label.draw().color((n / 30) % 2 == 1 ? 0xFFFFD040 : 0xFFFFFFFF);
                label.visible(i < shown);
            }
        }
        HarnessWorld.fire(ctx, ctx.getCamera3D().getViewMatrix(), ctx.getProjection());
    }

    @Override
    public void dispose() {
        for (CgLabelComponent label : labels) if (label != null) label.remove();
        if (font != null) font.dispose();
    }

    @Override public boolean isRunning() { return true; }
    @Override public boolean uses3DCamera() { return true; }
    @Override public boolean shouldShutdownOnComplete() { return false; }
}
