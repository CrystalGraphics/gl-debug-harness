package com.crystalgraphics.harness.scene.test;

import java.nio.ByteBuffer;

import com.crystalgraphics.api.canvas.CgCanvas;
import com.crystalgraphics.api.canvas.CgCanvasFrame;
import com.crystalgraphics.api.canvas.CgCanvasLayer;
import com.crystalgraphics.api.canvas.CgCanvasPresenter;
import com.crystalgraphics.api.canvas.CgCanvasRecorder;
import com.crystalgraphics.api.canvas.CgPaintChunk;
import com.crystalgraphics.api.font.CgFont;
import com.crystalgraphics.api.font.CgFontStyle;
import com.crystalgraphics.api.material.CgBlendMode;
import com.crystalgraphics.api.paint.brush.CgBrush;
import com.crystalgraphics.api.paint.effect.CgFilter;
import com.crystalgraphics.api.paint.effect.CgShadow;
import com.crystalgraphics.api.paint.gradient.CgGradient;
import com.crystalgraphics.api.paint.pattern.CgGrid;
import com.crystalgraphics.api.text.CgText;
import com.crystalgraphics.media.audio.CgAudioEngine;
import com.crystalgraphics.api.vector.CgCornerRadii;
import com.crystalgraphics.render.ui.path.CgPathCache;
import com.crystalgraphics.api.vector.CgVectorPath;
import com.crystalgraphics.api.vector.CgStrokeJoin;
import com.crystalgraphics.api.vector.CgStrokeCap;
import com.crystalgraphics.api.vector.CgStroke;
import com.crystalgraphics.api.vector.CgFillRule;
import com.crystalgraphics.svg.SvgPicture;
import com.crystalgraphics.api.texture.CgSampler;
import com.crystalgraphics.gpu.resource.CgTexture2D;
import com.crystalgraphics.gpu.resource.CgTexture2DArray;
import com.crystalgraphics.gpu.resource.CgTextureDesc;
import com.crystalgraphics.platform.gl.driver.GLC;
import com.crystalgraphics.platform.rhi.format.CgFormat;
import com.crystalgraphics.harness.FrameInfo;
import com.crystalgraphics.harness.InteractiveSceneLifecycle;
import com.crystalgraphics.harness.config.HarnessContext;
import com.crystalgraphics.harness.util.HarnessFontUtil;
import com.crystalgraphics.render.stage.CgRenderStage;
import com.crystalgraphics.render.stage.CgStageFrame;
import com.crystalgraphics.text.render.CgTextGamma;
import com.crystalgraphics.frame.CgWorld;

/**
 * The UI canvas, a station per feature on a HUD stage: fills, corners, borders, gradients, grids, shadows, opacity
 * and intensity, transforms, clips at depth, pixel snapping and paint order, a 2D array's layers and a blend per box
 * (each blend over the same grey, its pixels checked by {@code UI0/canvas_checks.py}). Each station is labelled by its place:
 * row by row, left to right, as {@link #STATIONS} lists them. P4.1's gate for the 2D canvas.
 */
public final class CgUiCanvasScene implements InteractiveSceneLifecycle {

    /** The stations, in drawing order. */
    static final String[] STATIONS = {
            "flat", "radii", "elliptical", "border", "split border", "linear", "radial", "conic",
            "two-point", "repeat", "grid", "checker", "shadow", "inset", "opacity", "rotated",
            "clip nest", "round clip", "rotated clip", "snap", "order", "many", "chunk", "frame", "image", "mask",
            "text", "text draw", "text turned", "text chunk",
            "path fill", "path even-odd", "path gradient", "joins", "caps", "dashes", "trim", "hairline",
            "path turned", "path large", "cached", "uncached", "path circle", "box circle", "shared A", "shared B",
            "layer fade", "layer blur", "layer shadow", "layer matrix", "layer mask", "mask paint", "clip path",
            "brush path", "nested", "glow", "svg shadow",
            "array image", "array mask", "add", "multiply", "subtract", "blend mask"};

    private static final float CELL = 150f, PAD = 20f, SIZE = 110f;
    private static final int COLUMNS = 12;

    private static final CgGradient LINEAR = CgGradient.linear(90).stop(0, 0xFF2050FF).stop(0.5f, 0xFFFFFFFF).stop(1, 0xFFFF4020);
    private static final CgGradient RADIAL = CgGradient.radial(0.5f, 0.5f, 0.5f, 0.5f).stop(0, 0xFFFFE070).stop(1, 0x00FF2060);
    private static final CgGradient CONIC = CgGradient.conic(0.5f, 0.5f, 0).stop(0, 0xFFFF0000).stop(0.33f, 0xFF00FF00)
            .stop(0.66f, 0xFF0000FF).stop(1, 0xFFFF0000);
    private static final CgGradient TWO_POINT = CgGradient.between(0.1f, 0.1f, 0.9f, 0.9f).stop(0, 0xFF101010).stop(1, 0xFF40E0D0);
    private static final CgGradient REPEAT = CgGradient.linear(45).stop(0, 0xFF303030).stop(0.1f, 0xFFE0E0E0).repeat();
    private static final SvgPicture SHADOW_SVG = SvgPicture.of("harness:svg/shadow.svg");
    private static final CgGrid GRID = CgGrid.lines(0xFF80FFA0).cell(16, 16).width(1, 1);
    private static final CgGrid CHECKER = CgGrid.checker(0xFFC0C0C0, 0xFF404040).cell(10, 10);

    // UI6's paths
    private static final CgVectorPath STAR = star(SIZE / 2, SIZE / 2, SIZE / 2, SIZE / 5, 5);
    private static final CgVectorPath BADGE = CgVectorPath.builder()
            .addRoundRect(5, 15, 100, 80, CgCornerRadii.of(16)).addCircle(80, 40, 18).addCircle(30, 70, 12)
            .fillRule(CgFillRule.EVEN_ODD).build();
    private static final CgVectorPath ZIGZAG = CgVectorPath.builder()
            .moveTo(8, 20).lineTo(35, 2).lineTo(60, 20).lineTo(85, 2).lineTo(105, 20).build();
    private static final CgVectorPath LINE = CgVectorPath.builder().moveTo(10, 10).lineTo(100, 10).build();
    private static final CgVectorPath RING = CgVectorPath.builder().addCircle(SIZE / 2, SIZE / 2, SIZE / 2 - 8).build();
    private static final CgVectorPath CIRCLE = CgVectorPath.builder().addCircle(SIZE / 2, SIZE / 2, SIZE / 2).build();
    private static final CgVectorPath GIANT = star(SIZE * 1.6f, SIZE * 1.6f, SIZE * 1.6f, SIZE * 0.7f, 7);

    private static CgVectorPath star(float cx, float cy, float outer, float inner, int points) {
        CgVectorPath.Builder b = CgVectorPath.builder();
        for (int i = 0; i < points * 2; i++) {
            double a = Math.PI * i / points - Math.PI / 2;
            float r = i % 2 == 0 ? outer : inner;
            float x = cx + r * (float) Math.cos(a), y = cy + r * (float) Math.sin(a);
            if (i == 0) b.moveTo(x, y);
            else b.lineTo(x, y);
        }
        return b.close().build();
    }

    private CgRenderStage.Registration hud;
    private static CgTexture2D logo;
    /** Four 8 x 8 layers: red, green, blue, and white opaque in its top half alone. */
    private static CgTexture2DArray layers;
    private boolean running = true;
    private int turns;

    // UI4: a kept chunk replayed every frame, checked against a fresh paint once
    private final CgPaintChunk kept = new CgPaintChunk(), fresh = new CgPaintChunk();
    private CgPaintChunk.Refusal keptWhy;
    private int replays;
    private String check = "not run";
    // UI4: a frame recorded off the render thread once, then moved by its values alone
    private final CgCanvasRecorder recorder = new CgCanvasRecorder();
    private final CgCanvasPresenter presenter = new CgCanvasPresenter();
    private int recorded, redrawn, scroller;
    // UI5: one text value on the new canvas, on the old for comparison, transformed, and kept in a chunk
    private CgText text;
    private final CgPaintChunk keptText = new CgPaintChunk();
    private CgPaintChunk.Refusal keptTextWhy;
    private int textReplays, textDegraded, textStale;
    // UI6: two recorders on two threads drawing one path: one builds the cell, the other draws its own until it is ready
    private final CgCanvasRecorder sharedA = new CgCanvasRecorder(), sharedB = new CgCanvasRecorder();
    private final CgCanvasPresenter showA = new CgCanvasPresenter(), showB = new CgCanvasPresenter();
    private int claimsBefore = -1;
    // UI5: the engine's plain subtitle line, which draws on the new canvas
    private CgAudioEngine audio;
    private long subtitle;

    @Override
    public void init(HarnessContext ctx) {
        logo = CgTexture2D.create("crystalgraphics:textures/gui/logo.png");
        layers = CgTexture2DArray.create("harness:ui-canvas-layers", CgTextureDesc.array(8, 8, 4, CgFormat.RGBA8_UNORM));
        int[] colours = {0xFFFF0000, 0xFF00FF00, 0xFF0000FF, 0xFFFFFFFF};
        for (int l = 0; l < 4; l++) {
            ByteBuffer b = ByteBuffer.allocateDirect(8 * 8 * 4);
            for (int i = 0; i < 64; i++) {
                int c = colours[l];
                // The canvas shows the first row written at the top: layer 3 is transparent below its fourth
                int a = l == 3 && i / 8 >= 4 ? 0 : c >>> 24;
                b.put((byte) (c >> 16)).put((byte) (c >> 8)).put((byte) c).put((byte) a);
            }
            layers.uploadLayerRegion(l, 0, 0, 8, 8, GLC.GL_RGBA, GLC.GL_UNSIGNED_BYTE, b.flip());
        }
        CgFont font = CgFont.load(HarnessFontUtil.resolveFontPath(HarnessFontUtil.LATIN_FONT), CgFontStyle.REGULAR, 18);
        text = CgText.of("Wrapped text, Ag 18").font(font).size(18).maxWidth(SIZE);
        CgWorld client = CgWorld.client();
        if (client.subsystem(CgAudioEngine.class) == null) client.add(new CgAudioEngine());
        audio = client.subsystem(CgAudioEngine.class);
        subtitle = audio.subtitles().key();
        audio.subtitles().queueDriven(subtitle, "A plain subtitle line, on the new canvas", null, null, 3600.0);
        hud = CgRenderStage.HUD.register(0, frame -> {
            turns++;
            audio.subtitles().drive(subtitle, turns / 60.0);
            CgCanvas canvas = frame.canvas();
            draw(canvas);
            chunkStation(canvas);
            frameStation(frame, canvas);
            textStations(frame, canvas);
            sharedStations(frame);
        });
    }

    @Override
    public void render(HarnessContext ctx, FrameInfo frame) {
    }

    private static void draw(CgCanvas c) {
        c.fill(0, 0, COLUMNS * CELL + PAD, (STATIONS.length + COLUMNS - 1) / COLUMNS * CELL + PAD, 0xFF181A20);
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
            case "image" -> {
                c.fill(0, 0, SIZE, SIZE, CHECKER);
                c.image(logo, 0, 0, SIZE, SIZE);
            }
            case "mask" -> {
                c.fill(0, 0, SIZE, SIZE, 0xFF303030);
                c.box(0, 0, SIZE, SIZE).mask(logo, 0xFFFFC040).draw();
            }
            case "path fill" -> c.fill(STAR, 0xFFFFC040);
            case "path even-odd" -> c.fill(BADGE, 0xFF40C0FF);
            case "path gradient" -> c.fill(STAR, LINEAR);
            case "joins" -> {
                c.stroke(ZIGZAG, CgStroke.of(8f).join(CgStrokeJoin.MITER), 0xFFFF6060);
                c.save().translate(0, 35);
                c.stroke(ZIGZAG, CgStroke.of(8f).join(CgStrokeJoin.ROUND), 0xFF60FF60);
                c.translate(0, 35);
                c.stroke(ZIGZAG, CgStroke.of(8f).join(CgStrokeJoin.BEVEL), 0xFF6060FF);
                c.restore();
            }
            case "caps" -> {
                c.stroke(LINE, CgStroke.of(10f).cap(CgStrokeCap.BUTT), 0xFFE0E0E0);
                c.save().translate(0, 35);
                c.stroke(LINE, CgStroke.of(10f).cap(CgStrokeCap.ROUND), 0xFFE0E0E0);
                c.translate(0, 35);
                c.stroke(LINE, CgStroke.of(10f).cap(CgStrokeCap.SQUARE), 0xFFE0E0E0);
                c.restore();
            }
            case "dashes" -> {
                c.stroke(RING, CgStroke.of(4f).dash(12f, 6f), 0xFFFFA0E0);
                c.stroke(LINE, CgStroke.of(6f).cap(CgStrokeCap.ROUND).dash(0f, 12f), 0xFFFFFFFF);
            }
            case "trim" -> c.stroke(RING, CgStroke.of(6f).cap(CgStrokeCap.ROUND).trim(0f, 0.65f), 0xFF80FF80);
            case "hairline" -> {
                for (int i = 0; i < 5; i++) {
                    c.save().translate(0, i * 20f);
                    c.stroke(LINE, CgStroke.of(0.2f + i * 0.2f), 0xFFFFFFFF);
                    c.restore();
                }
            }
            case "path turned" -> {
                c.save().translate(SIZE / 2, SIZE / 2).rotate(25).scale(1.2f, 0.8f).translate(-SIZE / 2, -SIZE / 2);
                c.fill(STAR, LINEAR);
                c.stroke(STAR, CgStroke.of(3f).join(CgStrokeJoin.ROUND), 0xFFFFFFFF);
                c.restore();
            }
            case "path large" -> {
                c.save().scale(0.3f, 0.3f);
                c.fill(GIANT, 0xFF9080FF);
                c.restore();
            }
            case "cached" -> c.fill(BADGE, 0xFFFFFFFF);
            case "uncached" -> {
                // The same path at the same whole-pixel place, unsnapped: rasterised for this frame, and must match
                c.save().pixelSnap(false);
                c.fill(BADGE, 0xFFFFFFFF);
                c.restore();
            }
            case "path circle" -> c.fill(CIRCLE, 0xFFFFFFFF);
            // UI8's layers: each against what the same drawing does without one
            case "layer fade" -> {
                // Faded as one picture: the overlap is not seen through
                try (CgCanvasLayer l = c.layer(0, 0, SIZE, SIZE).opacity(0.5f)) {
                    c.fill(0, 0, 70, 70, 0xFFFF4040);
                    c.fill(40, 40, 70, 70, 0xFF4080FF);
                }
            }
            case "layer blur" -> {
                try (CgCanvasLayer l = c.layer(10, 10, SIZE - 20, SIZE - 20).filter(CgFilter.blur(4f))) {
                    c.fill(STAR, 0xFFFFE070);
                }
            }
            case "layer shadow" -> {
                try (CgCanvasLayer l = c.layer(10, 10, SIZE - 20, SIZE - 20).filter(CgFilter.dropShadow(4, 6, 8, 0xC0000000))) {
                    c.fill(STAR, 0xFFFFE070);
                }
            }
            case "layer matrix" -> {
                try (CgCanvasLayer l = c.layer(0, 0, SIZE, SIZE).filter(CgFilter.grayscale(1f).then(CgFilter.brightness(1.3f)))) {
                    c.fill(0, 0, SIZE, SIZE, CONIC);
                }
            }
            case "layer mask" -> {
                try (CgCanvasLayer l = c.layer().mask(CIRCLE)) {
                    c.fill(0, 0, SIZE, SIZE, CHECKER);
                }
            }
            case "mask paint" -> {
                try (CgCanvasLayer l = c.layer(0, 0, SIZE, SIZE).mask(CgGradient.linear(90).stop(0, 0xFFFFFFFF).stop(1, 0x00FFFFFF))) {
                    c.image(logo, 0, 0, SIZE, SIZE);
                }
            }
            case "clip path" -> {
                c.save().clip(STAR);
                c.fill(0, 0, SIZE, SIZE, LINEAR);
                c.fill(0, SIZE / 2, SIZE, 4, 0xFFFFFFFF);
                c.restore();
            }
            case "brush path" -> {
                c.fill(BADGE, CgBrush.texture(logo));
                c.stroke(RING, CgStroke.of(10f), GRID);
            }
            case "nested" -> {
                try (CgCanvasLayer outer = c.layer(0, 0, SIZE, SIZE).opacity(0.6f)) {
                    try (CgCanvasLayer inner = c.layer(0, 0, 70, 70).filter(CgFilter.blur(3f))) {
                        c.fill(10, 10, 50, 50, 0xFF40FF80);
                    }
                    c.box(40, 40, 60, 60).fill(0xFFFF60C0).radius(10).draw();
                }
            }
            case "glow" -> {
                c.fill(STAR, 0xFF2060A0);
                try (CgCanvasLayer l = c.layer(0, 0, SIZE, SIZE).blend(CgBlendMode.ADDITIVE).filter(CgFilter.blur(6f))) {
                    c.fill(STAR, 0xFF40C0FF);
                }
            }
            // A square with an feDropShadow under a circle without one: the shadow under the square alone
            case "svg shadow" -> c.svg(SHADOW_SVG, 0, 0, SIZE, SIZE);
            case "array image" -> {
                c.box(0, 0, SIZE / 2, SIZE).fill(CgBrush.texture(layers)).draw();
                c.box(SIZE / 2, 0, SIZE / 2, SIZE).fill(CgBrush.texture(layers).layer(2)).draw();
            }
            case "array mask" -> {
                c.fill(0, 0, SIZE, SIZE, 0xFF303030);
                c.box(0, 0, SIZE, SIZE).mask(CgBrush.texture(layers).layer(3).sampler(CgSampler.NEAREST_CLAMP), 0xFFFFC040)
                        .draw();
            }
            // Each blend of a box over the same grey: its centre is the blend's equation of the two
            case "add", "multiply", "subtract", "blend mask" -> {
                c.fill(0, 0, SIZE, SIZE, 0xFF808080);
                CgBlendMode mode = switch (name) {
                    case "add" -> CgBlendMode.ADDITIVE;
                    case "multiply" -> CgBlendMode.MODULATE;
                    case "subtract" -> CgBlendMode.SUBTRACT;
                    default -> CgBlendMode.MASK;
                };
                c.box(20, 20, 70, 70).fill(mode == CgBlendMode.MASK ? 0x80FFFFFF : 0xFF404040).blend(mode).draw();
            }
            case "box circle" -> c.box(0, 0, SIZE, SIZE).fill(0xFFFFFFFF).radius(SIZE / 2).draw();
            case "chunk", "frame", "text", "text draw", "text turned", "text chunk", "shared A", "shared B" -> {
                // drawn after the grid: see chunkStation, frameStation and textStations
            }
            default -> throw new IllegalStateException(name);
        }
    }

    /** Where station {@code name} sits. */
    private static float[] at(String name) {
        for (int i = 0; i < STATIONS.length; i++) {
            if (STATIONS[i].equals(name)) return new float[] {PAD + (i % COLUMNS) * CELL, PAD + (i / COLUMNS) * CELL};
        }
        throw new IllegalArgumentException(name);
    }

    /** A gradient, a rotated bordered box and a rounded clip: every renumbering a replay makes. */
    private static void chunkPaint(CgCanvas c) {
        c.save().clip(0, 0, SIZE, SIZE, CgCornerRadii.of(18));
        c.fill(0, 0, SIZE, SIZE, CONIC);
        c.translate(SIZE / 2, SIZE / 2).rotate(15).translate(-30, -30);
        c.box(0, 0, 60, 60).fill(LINEAR).radius(8).border(2, 0xFFFFFFFF).draw();
        c.restore();
    }

    private void chunkStation(CgCanvas c) {
        float[] p = at("chunk");
        c.save().translate(p[0], p[1]);
        if (!kept.kept() || !c.replay(kept)) {
            c.beginChunk();
            chunkPaint(c);
            keptWhy = c.endChunk(kept);
        } else {
            replays++;
        }
        if (turns == 200) {
            // The check mode: a fresh paint captured on the side must match what is kept
            c.beginChunk();
            chunkPaint(c);
            c.endChunk(fresh);
            String differs = kept.differs(fresh);
            check = differs == null ? "same" : differs;
        }
        c.restore();
    }

    private void frameStation(CgStageFrame stage, CgCanvas c) {
        float[] p = at("frame");
        // Where the frame's box was recorded: an outline drawn straight on the stage's canvas
        c.box(p[0], p[1], 60, 60).fill(0).border(1, 0xFFFFFFFF).draw();
        if (presenter.presented() == null) {
            int w = stage.width(), h = stage.height();
            CgCanvasFrame[] sealed = new CgCanvasFrame[1];
            Thread worker = new Thread(() -> {
                CgCanvas f = recorder.begin(w, h);
                f.save().translate(p[0], p[1]);
                scroller = f.movable();
                f.box(0, 0, 60, 60).fill(0xFF20C0FF).radius(10).draw();
                // A rounded clip under the node: moved by values, it must move with it
                f.save().clip(0, 0, 30, 60, CgCornerRadii.of(6));
                f.box(0, 0, 60, 60).fill(0xFFFFC040).draw();
                f.restore();
                f.restore();
                sealed[0] = recorder.seal();
            }, "ui-canvas-recorder");
            worker.start();
            try {
                worker.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
            recorded++;
            presenter.present(stage, sealed[0]);
            return;
        }
        presenter.presented().values().translate(scroller, 40f, 30f);
        if (presenter.redraw(stage)) redrawn++;
    }

    private void textStations(CgStageFrame stage, CgCanvas c) {
        float[] p = at("text");
        c.text(text, p[0], p[1]);
        // The same text as the canvas's CgTextDraw, at the same place in its cell: the two cells must match
        float[] o = at("text draw");
        c.textDraw().text(text.text()).font(text.font()).targetPx(text.size()).constraints(SIZE, 0).at(o[0], o[1])
                .submit();
        float[] t = at("text turned");
        c.save().translate(t[0] + 10, t[1] + 30).rotate(-12).scale(1.4f, 1.4f).opacity(0.8f);
        c.text(text.maxWidth(80), 0, 0, 0xFFFFD040);
        c.restore();
        float[] k = at("text chunk");
        c.save().translate(k[0], k[1]);
        // From turn 250 another gamma: the kept glyph quads are stale once, then kept again
        c.textGamma(turns < 250 ? CgTextGamma.initial() : CgTextGamma.NONE);
        boolean wasKept = keptText.kept();
        if (!wasKept || !c.replay(keptText)) {
            if (wasKept && keptText.refusal() == CgPaintChunk.Refusal.STALE_TEXT) textStale++;
            c.beginChunk();
            c.box(0, 0, SIZE, SIZE).fill(0xFF283040).radius(10).draw();
            c.text(text, 6, 6, 0xFF80E0FF);
            keptTextWhy = c.endChunk(keptText);
            if (keptTextWhy == CgPaintChunk.Refusal.DEGRADED) textDegraded++;
        } else {
            textReplays++;
        }
        c.restore();
    }

    private void sharedStations(CgStageFrame stage) {
        if (claimsBefore < 0) claimsBefore = CgPathCache.SHARED.claims();
        int w = stage.width(), h = stage.height();
        float[] pa = at("shared A"), pb = at("shared B");
        CgCanvasFrame[] sealed = new CgCanvasFrame[2];
        Thread a = new Thread(() -> sealed[0] = shared(sharedA, w, h, pa), "ui-canvas-shared-a");
        Thread b = new Thread(() -> sealed[1] = shared(sharedB, w, h, pb), "ui-canvas-shared-b");
        a.start();
        b.start();
        try {
            a.join();
            b.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return;
        }
        showA.present(stage, sealed[0]);
        showB.present(stage, sealed[1]);
    }

    private static CgCanvasFrame shared(CgCanvasRecorder recorder, int w, int h, float[] at) {
        CgCanvas f = recorder.begin(w, h);
        f.save().translate(at[0], at[1]);
        f.fill(SHARED_PATH, 0xFFFF8040);
        f.restore();
        return recorder.seal();
    }

    /** Drawn by the two recorders alone, so its one cell is theirs to share. */
    private static final CgVectorPath SHARED_PATH = star(SIZE / 2, SIZE / 2, SIZE / 2 - 4, SIZE / 4, 9);

    @Override
    public void dispose() {
        if (hud != null) hud.close();
        System.out.println("[ui-canvas] HUD turns: " + turns);
        System.out.println("[ui-canvas] chunk: kept " + keptWhy + ", replayed " + replays + ", check " + check);
        System.out.println("[ui-canvas] frame: recorded " + recorded + ", redrawn " + redrawn + " under moved values");
        System.out.println("[ui-canvas] text chunk: kept " + keptTextWhy + ", refused degraded " + textDegraded
                + ", stale " + textStale + ", replayed " + textReplays);
        System.out.println("[ui-canvas] shared path: cells claimed by the two recorders " + (CgPathCache.SHARED.claims()
                - claimsBefore) + ", atlas resets " + CgPathCache.SHARED.resets());
        showA.release();
        showB.release();
        sharedA.release();
        sharedB.release();
        presenter.release();
        recorder.release();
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
