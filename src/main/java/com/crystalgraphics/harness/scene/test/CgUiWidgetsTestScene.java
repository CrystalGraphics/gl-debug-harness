package com.crystalgraphics.harness.scene.test;

import java.util.Map;


import com.crystalgraphics.api.canvas.CgCanvas;
import com.crystalgraphics.asset.codec.CgAssetYaml;
import com.crystalgraphics.asset.kind.CgSequenceKinds;
import com.crystalgraphics.asset.tree.CgAssetData;
import com.crystalgraphics.frame.CgWorld;
import com.crystalgraphics.harness.FrameInfo;
import com.crystalgraphics.harness.InteractiveSceneLifecycle;
import com.crystalgraphics.harness.config.HarnessContext;
import com.crystalgraphics.harness.util.HarnessFontUtil;
import com.crystalgraphics.render.stage.CgRenderStage;
import com.crystalgraphics.sequence.CgSequencer;
import com.crystalgraphics.sequence.definition.CgSequenceDefinition;
import com.crystalgraphics.text.style.CgTextLayer;
import com.crystalgraphics.text.style.CgTextStyle;
import com.crystalgraphics.widget.CgLinearColour;
import com.crystalgraphics.widget.CgUserWidget;
import com.crystalgraphics.widget.CgWidget;
import com.crystalgraphics.widget.CgWidgetBrush;
import com.crystalgraphics.widget.CgWidgetSlot;
import com.crystalgraphics.widget.CgWidgetTree;

/**
 * A widget tree of every kind the engine draws (a canvas, a border, a horizontal box, images, a scale box, text, a
 * retainer box blurred) with a banner a sequence turns and fades in, drawn three times side by side at three points of
 * its animation. P4.1's UI10 gate: the capture is compared with the old painter's (steps/UI10.md).
 *
 * <p>Below them a live panel, with no retainer box and an SVG icon, plays the same turn and fade over and over: its drawing is replayed
 * and only its nodes' values change. Prints {@code [ui-widgets] PASS} when it repainted nothing for
 * {@value #WATCHED} frames while its banner moved, or {@code FAIL}.</p>
 */
public class CgUiWidgetsTestScene implements InteractiveSceneLifecycle {

    private static final float PANEL = 480f, TOP = 240f;
    private static final float[] TIMES = {0.25f, 0.5f, 1f};
    private static final float LIVE_TOP = TOP + 330f;
    private static final int WARM = 30, WATCHED = 60;

    private static final CgTextStyle LABEL = CgTextStyle.builder("harness:ui_widgets_label")
            .font(HarnessFontUtil.LATIN_FONT).size(24f)
            .layer(CgTextLayer.outline("outline").width(4f).paint(0xFF000000))
            .layer(CgTextLayer.fill("fill").paint(0xFFFFFFFF))
            .build();

    /** Over a second the banner turns from -6.5 to 0 degrees and fades in. */
    private static final String POP = """
            _v: 1
            tick_resolution: 1000
            display_rate: 50
            range: [0, 1000]
            roles:
              - { id: r1, name: panel, kind: caster }
            tracks:
              - { id: t1, kind: property, binding: { role: panel, node: Banner }, property: angle,
                  sections: [ { id: s1, range: [0, 1000], value: { keys: [[0, -6.5, linear], [1000, 0.0, linear]] } } ] }
              - { id: t2, kind: property, binding: { role: panel, node: Banner }, property: colour_and_opacity,
                  sections: [ { id: s2, range: [0, 1000], value: { a: { keys: [[0, 0.0, linear], [1000, 1.0, linear]] } } } ] }
            """;

    private final CgUserWidget[] panels = new CgUserWidget[TIMES.length];
    /** A world each: a world holds one sequencer, and each panel is held at its own time. */
    private final CgWorld[] worlds = new CgWorld[TIMES.length];
    private CgRenderStage.Registration hud;
    private CgUserWidget live;
    private CgWorld liveWorld;
    private CgSequencer liveSequencer;
    private CgSequenceDefinition pop;
    private double played;
    private long last;
    private int frames;
    private long warmRepaints;
    private float firstAngle;

    @Override
    public void init(HarnessContext ctx) {
        CgWidgetTree tree = CgWidgetTree.of(CgWidget.canvas("Root")
                .child(CgWidget.border("Panel")
                        .slot(CgWidgetSlot.builder().anchors(0f, 0f).offsets(20f, 20f, 380f, 140f).build())
                        .brush(CgWidgetBrush.WHITE).brushColour(CgLinearColour.argb(0xFF203048))
                        .child(CgWidget.horizontalBox("Row")
                                .slot(CgWidgetSlot.builder().padding(10f, 10f, 10f, 10f).build())
                                .child(CgWidget.image("Logo")
                                        .brush(CgWidgetBrush.texture("crystalgraphics:textures/gui/logo.png", 96f, 96f)))
                                .child(CgWidget.scaleBox("Small", 0.5f)
                                        .child(CgWidget.image("Logo2")
                                                .brush(CgWidgetBrush.texture("crystalgraphics:textures/gui/logo.png", 96f, 96f))))
                                .child(CgWidget.text("Label").style(LABEL).text("Widgets, Ag"))))
                .child(CgWidget.image("Banner")
                        .slot(CgWidgetSlot.builder().anchors(0f, 0f).offsets(40f, 180f, 220f, 60f).build())
                        .brush(CgWidgetBrush.WHITE.tint(CgLinearColour.argb(0xFFE08030))).pivot(0.5f, 0.5f))
                .child(CgWidget.retainerBox("Blurred")
                        .slot(CgWidgetSlot.builder().anchors(0f, 0f).offsets(290f, 180f, 160f, 80f).build())
                        .blur(2f)
                        .child(CgWidget.text("Soft").style(LABEL).text("Soft")))
                .build());
        pop = CgSequenceDefinition.compile(CgAssetData.of("harness:ui_widgets_pop",
                CgSequenceKinds.SEQUENCE, (Map<?, ?>) CgAssetYaml.read(POP), null));
        for (int i = 0; i < TIMES.length; i++) {
            panels[i] = tree.newInstance();
            panels[i].allot(PANEL, 320f);
            worlds[i] = new CgWorld();
            CgSequencer sequencer = worlds[i].add(new CgSequencer());
            sequencer.play(pop, Map.of("panel", panels[i]));
            sequencer.evaluate(0f);
            sequencer.evaluate(TIMES[i]);
        }
        live = CgWidgetTree.of(CgWidget.canvas("Root")
                .child(CgWidget.border("Panel")
                        .slot(CgWidgetSlot.builder().anchors(0f, 0f).offsets(20f, 20f, 380f, 140f).build())
                        .brush(CgWidgetBrush.WHITE).brushColour(CgLinearColour.argb(0xFF203048))
                        .child(CgWidget.horizontalBox("LiveRow")
                                .slot(CgWidgetSlot.builder().padding(10f, 10f, 10f, 10f).build())
                                .child(CgWidget.image("Icon")
                                        .brush(CgWidgetBrush.svg("harness:svg/badge.svg", 64f, 64f)))
                                .child(CgWidget.text("Label").style(LABEL).text("Replayed"))))
                .child(CgWidget.image("Banner")
                        .slot(CgWidgetSlot.builder().anchors(0f, 0f).offsets(40f, 180f, 220f, 60f).build())
                        .brush(CgWidgetBrush.WHITE.tint(CgLinearColour.argb(0xFFE08030))).pivot(0.5f, 0.5f))
                .build()).newInstance().allot(PANEL, 260f);
        liveWorld = new CgWorld();
        liveSequencer = liveWorld.add(new CgSequencer());
        hud = CgRenderStage.HUD.register(0, frame -> {
            animateLive();
            CgCanvas canvas = CgCanvas.on(frame);
            for (int i = 0; i < panels.length; i++) {
                canvas.save().translate(i * PANEL, TOP);
                panels[i].paint(canvas);
                canvas.restore();
            }
            canvas.save().translate(0f, LIVE_TOP);
            live.paint(canvas);
            canvas.restore();
            check();
        });
    }

    /** The live panel's sequence, played again from its start each time it ends. */
    private void animateLive() {
        long now = System.nanoTime();
        float dt = last == 0 ? 0f : Math.min(0.1f, (now - last) / 1e9f);
        last = now;
        played += dt;
        if (frames == 0 || played > 1.0) {
            played = 0;
            liveSequencer.play(pop, Map.of("panel", live));
            liveSequencer.evaluate(0f);
        } else {
            liveSequencer.evaluate(dt);
        }
    }

    /** After a warm-up, the live panel repaints nothing while its banner turns and fades. */
    private void check() {
        frames++;
        float angle = live.transform(live.tree().index("Banner"), new float[7])[6];
        if (frames == WARM) {
            warmRepaints = live.repaints();
            firstAngle = angle;
        } else if (frames == WARM + WATCHED) {
            long repainted = live.repaints() - warmRepaints;
            boolean moved = angle != firstAngle;
            System.out.println("[ui-widgets] " + (repainted == 0 && moved ? "PASS" : "FAIL") + ": the live panel repainted "
                    + repainted + " times in " + WATCHED + " frames while its banner turned " + firstAngle + " -> "
                    + angle + " degrees and faded; " + live.repaints() + " repaints in all");
        }
    }

    @Override
    public void render(HarnessContext ctx, FrameInfo frame) {
    }

    @Override
    public boolean isRunning() {
        return true;
    }

    @Override
    public boolean uses3DCamera() {
        // The harness fires its HUD stage for 3D scenes alone; the world under it is empty
        return true;
    }

    @Override
    public boolean shouldShutdownOnComplete() {
        return false;
    }

    @Override
    public void dispose() {
        if (hud != null) hud.close();
        for (CgWorld w : worlds) if (w != null) w.close();
        if (liveWorld != null) liveWorld.close();
    }
}
