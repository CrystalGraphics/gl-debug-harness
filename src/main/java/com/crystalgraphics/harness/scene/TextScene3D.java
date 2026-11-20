package com.crystalgraphics.harness.scene;

import com.crystalgraphics.api.font.*;
import com.crystalgraphics.api.text.*;
import com.crystalgraphics.text.cache.CgFontRegistry;
import com.crystalgraphics.text.render.CgTextDraw;
import com.crystalgraphics.text.style.CgTextLayer;
import com.crystalgraphics.text.style.CgTextStyle;
import com.crystalgraphics.trace.CgTrace;
import com.crystalgraphics.util.trace.CgChannels;
import com.crystalgraphics.harness.trace.TraceDump;
import com.crystalgraphics.harness.trace.TraceReport;
import com.crystalgraphics.platform.input.CgSystemInput;
import com.crystalgraphics.platform.input.CgKeyCodes;
import com.crystalgraphics.harness.FrameInfo;
import com.crystalgraphics.harness.InteractiveSceneLifecycle;
import com.crystalgraphics.harness.camera.Camera3D;
import com.crystalgraphics.harness.config.HarnessContext;
import com.crystalgraphics.harness.config.TextSceneConfig;
import com.crystalgraphics.harness.scene.test.HarnessWorld;
import com.crystalgraphics.render.scene.CgScene;
import com.crystalgraphics.render.scene.component.CgTextComponent;
import com.crystalgraphics.harness.tool.AtlasDumper;
import com.crystalgraphics.harness.util.HarnessFontUtil;
import lombok.Getter;
import lombok.Setter;

import java.awt.*;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;


/**
 * Interactive 3D world text scene for the {@code text-3d} mode.
 *
 * <p>Provides a continuous render loop with first-person camera controls
 * for inspecting world-space text from any angle. The scene includes:
 * world-text labels, HUD overlay, pause support, and scheduled screenshot
 * capture for automated validation.</p>
 *
 * <h3>Output</h3>
 * <ul>
 *   <li>{@code harness-output/text-3d/{name}-normal.png}</li>
 *   <li>{@code harness-output/text-3d/{name}-paused.png}</li>
 *   <li>{@code harness-output/text-3d/{name}-topdown.png}</li>
 * </ul>
 *
 * <h3>Validation sequence</h3>
 * The scene schedules three automated screenshots:
 * <ol>
 *   <li><b>normal</b> (t=1.0s) — Front view: floor, text, HUD visible</li>
 *   <li><b>paused</b> (t=1.5s) — Same view, paused: the cursor free and the camera held</li>
 *   <li><b>topdown</b> (t=2.0s) — Camera looking straight down at floor + text</li>
 * </ol>
 */
public class TextScene3D implements InteractiveSceneLifecycle, CgSystemInput.Keyboard {

    private static final Logger LOGGER = Logger.getLogger(TextScene3D.class.getName());
    
    // ── Interactive mode state ──
    @Getter
    private boolean running = true;
    @Setter
    private boolean shutdownOnComplete = false;

    private HarnessContext ctx;
    private CgFont kanjiFont;
    private CgTextLayout kanjiWorldLayout;
    private int kanjiFontSizePx;

    // ── Trace instrumentation for the kanji world-text draw call (see class javadoc's
    // "Kanji warmup profiling" section) — scoped strictly to this one draw call and everything
    // it calls into; nothing else in this scene is instrumented. ──
    private static final double PROFILE_WINDOW_SECONDS = 10;

    private final List<String> profileCsvRows = new ArrayList<>();
    private final List<String> profileTreeDumps = new ArrayList<>();
    /** Whole-second mark of the last captured tree dump, so one lands per second of the window. */
    private int lastTreeDumpSecond = -1;

    /**
     * Running totals from the JVM's garbage collectors, sampled once per frame so the CSV can
     * carry a per-frame delta.
     *
     * <p>Exists to settle a hypothesis rather than to optimise anything: several warmup frames
     * cost 20-30 ms with <em>every</em> trace zone reading ~0, which is the
     * signature of time being spent outside any instrumented code. A GC pause is the obvious
     * candidate, but "obvious candidate" is exactly what was wrong twice already this session
     * (the half-float and shader-compile hypotheses), so this measures it directly: if a slow
     * frame coincides with a collection-count increment, it is GC; if collections are flat
     * across those frames, it is not and the search continues elsewhere.</p>
     */
    private long lastGcCount = -1;
    private long lastGcTimeMs = -1;
    private long frameGcCountDelta;
    private long frameGcTimeDelta;

    /** Samples cumulative GC counters and updates this frame's deltas. */
    private void sampleGc() {
        long count = 0;
        long timeMs = 0;
        for (java.lang.management.GarbageCollectorMXBean gc
                : java.lang.management.ManagementFactory.getGarbageCollectorMXBeans()) {
            long c = gc.getCollectionCount();
            long t = gc.getCollectionTime();
            if (c > 0) count += c;
            if (t > 0) timeMs += t;
        }
        frameGcCountDelta = lastGcCount < 0 ? 0 : count - lastGcCount;
        frameGcTimeDelta = lastGcTimeMs < 0 ? 0 : timeMs - lastGcTimeMs;
        lastGcCount = count;
        lastGcTimeMs = timeMs;
    }

    @Override
    public void init(HarnessContext ctx) {
        this.ctx = ctx;
        Camera3D camera = ctx.getCamera3D();
        camera.moveCamera(0, 0.1f, 0.75F);

        CgTrace.enable("crystalgraphics");
        // Its columns read the steps inside binds, flushes, uploads and text draws, which a prefix leaves off.
        CgTrace.setEnabled(CgChannels.GL_DETAIL, true);
        CgTrace.setEnabled(CgChannels.TEXT_DETAIL, true);

        // Typed config is resolved before execution and available via context.
        // For interactive scenes, the config is set on ctx before init() is called.
        TextSceneConfig config = (TextSceneConfig) ctx.getSceneConfig();
        String fontPath = HarnessFontUtil.resolveFontPath(config.getFontPath());
        int fontSizePx = config.getFontSizePx();
        int layoutWidth = config.getWidth();

        LOGGER.info("[Harness] World text scene (interactive): font=" + fontPath);
        LOGGER.info("[Harness] World text scene (interactive): size=" + fontSizePx + "px" + ", mtsdf=" + config.isMtsdf());
        
        //jp  "さあ 剽悍な双眸を エーカム そうさ 先頭に e"
        kanjiFontSizePx = fontSizePx;
        kanjiFont = CgFont.load(HarnessFontUtil.JAPANESE_FONT, CgFontStyle.REGULAR, fontSizePx);
        kanjiWorldLayout = CgTextLayout.of(config.kanji, kanjiFont).maxWidth((float) layoutWidth).build();

        // STYLES
        String latinPath = HarnessFontUtil.LATIN_FONT;
        String minecraftPath = HarnessFontUtil.MINECRAFT_FONT;

        labelFont = CgFont.load(latinPath, CgFontStyle.REGULAR, LABEL_FONT_SIZE_PX);
        minecraftFont = CgFont.load(minecraftPath, CgFontStyle.REGULAR, FONT_SIZE_PX);

        // Turned in the world, not facing the camera, their top-left at the point, a pixel WORLD_SCALE blocks: the
        // kanji centred across x, the two printable sets 2112 px below it
        float left = -kanjiWorldLayout.totalWidth() * WORLD_SCALE * 0.5f, below = 10f - 2112f * WORLD_SCALE;
        CgScene scene = CgScene.client();
        texts[0] = scene.text("").font(kanjiFont).turned(true).anchor(0f, 1f).at(left, 10f, -0.2f).spawn();
        texts[0].draw().layout(kanjiWorldLayout);
        texts[1] = scene.text(ARIAL_PRINTABLE_CHARS).font(labelFont).turned(true).anchor(0f, 1f).at(left, below, -0.2f)
                .spawn();
        texts[2] = scene.text(ARIAL_PRINTABLE_CHARS).font(minecraftFont).turned(true).anchor(0f, 1f)
                .at(left, below, -0.2f).spawn();
        for (CgTextComponent text : texts) {
            if (text != texts[0]) text.draw().constraints(500, 0);
            withShadow(text.draw());
            text.height(text.draw().basePx() * WORLD_SCALE);
        }
        LOGGER.info("[Harness] World text scene (interactive) initialized.");
    }

    private static final int FONT_SIZE_PX = 22;
    private static final int LABEL_FONT_SIZE_PX = 14;
    /** A pixel of the text, in blocks. */
    private static final float WORLD_SCALE = 0.005f;

    CgFont labelFont;
    CgFont minecraftFont;
    /** The kanji, then the printable set in Arial and in the Minecraft face. */
    private final CgTextComponent[] texts = new CgTextComponent[3];

    /**
     * The full printable-Arial string, built once.
     *
     * <p>{@link #getArialPrintableChars()} walks all 65,504 non-surrogate BMP codepoints calling
     * {@code java.awt.Font.canDisplay} on each, and it was being invoked <em>twice per frame from
     * inside the profiled draw scope</em>. Measured: 59 ms on the first call and 3.2 ms warm, per
     * invocation — so ~62 ms of frame 1 and ~6 ms of every steady-state frame was AWT font
     * introspection being billed to the text engine.
     *
     * <p>It also set the scale of everything downstream: the string is 3363 characters, which is
     * where {@code queried = 3406} (3363 + 43 kanji glyphs) came from. Any per-frame cost read off
     * this scene before this was hoisted is inflated.
     */
    private static final String ARIAL_PRINTABLE_CHARS = getArialPrintableChars();

    public static String getArialPrintableChars() {
        // Initialize the Arial font
        Font arial = new Font("Arial", Font.PLAIN, 12);
        StringBuilder arialChars = new StringBuilder();

        // Loop through the Basic Multilingual Plane (BMP) starting past control codes
        for (int i = 32; i <= Character.MAX_VALUE; i++) {
            // Skip control characters and surrogates
            if (Character.isISOControl(i) || Character.isSurrogate((char) i)) {
                continue;
            }

            char c = (char) i;
            // Verify if Arial can display this specific character
            if (arial.canDisplay(c)) {
                arialChars.append(c);
            }
        }

        return arialChars.toString();
    }

    @Override
    public void render(HarnessContext ctx, FrameInfo frame) {
        try (CgTrace.Zone ignored = CgTrace.zone(CgChannels.MISC, "kanjiWorldDraw")) {
            HarnessWorld.fire(ctx, ctx.getCamera3D().getViewMatrix(), ctx.getProjection());
        }
    }

    /**
     * Captures this frame's profile row. Deliberately runs here rather than at the end of
     * {@link #render}, because at that point the frame is only partly done: the HUD/overlay pass,
     * {@code onFrameRendered} (which runs the glyph-commit drain), the buffer swap and the sync
     * sleep all still lie ahead, and closing the profiler frame before them pushed their cost into
     * the following row. {@code FrameInfo}'s delta is likewise the <em>previous</em> frame's when
     * read inside {@code render()}.
     *
     * <p>Both were live defects, not theoretical: a row could show a 117 ms {@code drawTotal}
     * against a 7 ms delta, and the 40x-380x stall that produced it got read as belonging to the
     * next frame. The {@code frame} passed here carries the true wall duration of the frame whose
     * scopes are being recorded, so a row is now internally consistent.</p>
     */
    @Override
    public void onFrameEnd(HarnessContext ctx, FrameInfo frame) {
        if (!CgTrace.isEnabled(CgChannels.MISC)) return;

        sampleGc();
        int pendingAsync = CgFontRegistry.get().getPendingAsyncGlyphCount();
        CgTrace.counter(CgChannels.ASYNC, "async.pendingGlyphs", pendingAsync);
        recordProfileFrame(frame, TraceReport.lastFrame(), pendingAsync);

        if (frame.getElapsedTime() >= PROFILE_WINDOW_SECONDS) {
            dumpProfile(ctx);
            // Dump the atlases alongside the profile so packing efficiency is captured from
            // the same converged state the timings describe, rather than needing the '['
            // keybind pressed by hand at an arbitrary moment (which makes before/after
            // packing comparisons non-reproducible).
            // dumpAtlases();
            CgTrace.disable("crystalgraphics"); // one mask test per call site from here on
            //running = false;
        }
    }

    public void dispose() {
        for (CgTextComponent text : texts) if (text != null) text.remove();
    }

    public boolean shouldShutdownOnComplete() {return shutdownOnComplete;}

    public void requestStop() {running = false;}

    @Override
    public boolean isRunning() {return running;}

    public boolean uses3DCamera() {return true;}

    // ── text-shadow on world text: G cycles the look, to see whether a shadow survives perspective ──

    private static final String[] SHADOW_MODES = {"off", "glow", "stroked glow", "drop shadow", "inset"};
    private int shadowMode = 1;

    /** One style per mode, at 75 pt (100 px), so every length is hundredths of an em and scales with each draw. */
    private static final CgTextStyle[] SHADOW_STYLES = {
            CgTextStyle.PLAIN,
            CgTextStyle.builder("harness:glow").size(75f)
                    .layer(CgTextLayer.shadow("glow").blur(12f).paint(0xFF4FC3F7))
                    .layer(CgTextLayer.fill("fill")).build(),
            CgTextStyle.builder("harness:stroked_glow").size(75f)
                    .layer(CgTextLayer.shadow("halo").blur(20f).spread(3f).paint(0xFF4FC3F7))
                    .layer(CgTextLayer.shadow("rim").blur(5f).paint(0xFFFFFFFF))
                    .layer(CgTextLayer.outline("outline").width(4f).paint(0xFF0B5D8F))
                    .layer(CgTextLayer.fill("fill")).build(),
            CgTextStyle.builder("harness:drop").size(75f)
                    .layer(CgTextLayer.shadow("drop").offset(6f, 6f).blur(4f).paint(0xCC000000))
                    .layer(CgTextLayer.fill("fill")).build(),
            CgTextStyle.builder("harness:inset").size(75f)
                    .layer(CgTextLayer.fill("fill"))
                    .layer(CgTextLayer.shadow("inset").offset(5f, 5f).blur(3f).inset(true).paint(0xD9000000)).build(),
    };

    /** This draw in the current shadow mode's style. */
    private CgTextDraw withShadow(CgTextDraw draw) {
        return draw.style(SHADOW_STYLES[shadowMode]);
    }

    @Override
    public boolean consumeKeyboardEvent(CgSystemInput.Keyboard.Event event) {
        if (event.pressed() && !event.repeat() && event.key() == CgKeyCodes.KEY_G) {
            shadowMode = (shadowMode + 1) % SHADOW_MODES.length;
            LOGGER.info("[Harness] world text shadow: " + SHADOW_MODES[shadowMode]);
            for (CgTextComponent text : texts) withShadow(text.draw());
        }
        // Braced deliberately: without them only dumpAtlases() was guarded, and
        // dumpMsdfGenerationProfile() ran on *every* keyboard event including key-up and repeats.
        if (event.pressed() && !event.repeat() && event.key() == CgKeyCodes.KEY_LBRACKET) {
            dumpAtlases();
            dumpMsdfGenerationProfile();
        }
        return true;
    }

    /**
     * Dumps every populated atlas page via {@link AtlasDumper#dumpAtlases}. Bound to {@code [} —
     * see {@link #consumeKeyboardEvent}.
     *
     * <p>Covers every font this scene draws, not just the kanji one: the atlases are global and
     * shared, so a dump is inherently whole-process rather than per-font.
     */
    /**
     * Dumps MSDF generation cost across <em>every</em> thread, not just the render thread.
     *
     * <p>Glyph generation runs on the background executor, so a render-thread-only report shows
     * none of it — the whole reason this path has never been measured despite being what made
     * warmup slow in the first place. Totals are divided by the number of glyphs actually
     * generated, which is the number that matters: it sets how long the atlas takes to converge.
     */
    private void dumpMsdfGenerationProfile() {
        java.util.Map<String, TraceReport> all = TraceReport.allThreadsSince(0L);
        double prepareTotal = 0;
        long prepareCalls = 0;
        java.util.Map<String, double[]> stages = new java.util.LinkedHashMap<>();

        for (java.util.Map.Entry<String, TraceReport> entry : all.entrySet()) {
            for (TraceReport.ScopeEntry scope : entry.getValue().scopes()) {
                if (!scope.name().startsWith("msdfgen.")) continue;
                double ms = scope.totalNanos() / 1_000_000.0;
                double[] acc = stages.computeIfAbsent(scope.name(), k -> new double[2]);
                acc[0] += ms;
                acc[1] += scope.callCount();
                if (scope.name().equals("msdfgen.prepareGlyph")) {
                    prepareTotal += ms;
                    prepareCalls += scope.callCount();
                }
            }
        }

        if (prepareCalls == 0) {
            LOGGER.info("[msdfgen] no glyphs generated this run");
            return;
        }

        StringBuilder out = new StringBuilder();
        out.append(String.format(Locale.ROOT,
                "%n=== MSDF generation: %d glyphs across %d thread(s), %.1f ms total, %.2f ms/glyph ===%n",
                prepareCalls, all.size(), prepareTotal, prepareTotal / prepareCalls));
        out.append(String.format(Locale.ROOT, "  %-24s %10s %8s %12s %8s%n",
                "stage", "total ms", "calls", "ms/glyph", "% "));
        final long calls = prepareCalls;
        final double total = prepareTotal;
        stages.entrySet().stream()
                .sorted((a, b) -> Double.compare(b.getValue()[0], a.getValue()[0]))
                .forEach(e -> out.append(String.format(Locale.ROOT, "  %-24s %10.1f %8.0f %12.3f %7.1f%%%n",
                        e.getKey(), e.getValue()[0], e.getValue()[1],
                        e.getValue()[0] / Math.max(1, calls),
                        100.0 * e.getValue()[0] / total)));
        System.out.println(out);
    }

    private void dumpAtlases() {
        File harnessOutputRoot = new File(ctx.getOutputDir()).getParentFile();
        AtlasDumper.dumpAtlases(harnessOutputRoot.getPath());
    }

    // ────────────────────────────────────────────────────────────────
    //  Kanji warmup profiling (see the CgTrace.zone(CgChannels.MISC, "kanjiWorldDraw") call in render())
    // ────────────────────────────────────────────────────────────────

    private static final String[] PROFILE_CSV_HEADER = {
            "frame", "elapsedSec", "frameDtMs", "drawTotalMs", "resolveGlyphsMs", "flattenMs",
            "resolvePlacementsMs", "msdfGenMs", "freetypeRasterMs", "submitQuadsMs", "glFlushMs",
            "materialTransitionMs", "tickFrameMs", "drainMs",
            "glyphCount", "glFlushCount", "materialTransitions",
            "cacheHit", "cacheMiss", "missEffectiveTargetPx", "missResultDistanceField",
            "msdfAtlasHit", "msdfSyncGenerated", "msdfBudgetExhaustedOrFailed",
            "msdfFellBackToBitmap", "bitmapAtlasHit", "bitmapSyncRasterized",
            "asyncGlyphsUploaded", "asyncBytesUploaded", "pendingAsyncGlyphs",
            "growCount", "growMs", "reallocMs", "replayMs", "replayLayers", "replayBytes",
            "reusedDF", "queried",
            "visScanMs", "decorMs", "sortMs", "syncProjMs", "quadLoopMs",
            "matRecompileMs", "matCompileVariantMs", "matDoBindMs",
            "uboMapMs", "uboWriteMs", "uboCommitMs", "uboBytes",
            "vtxMapMs", "vtxWriteMs", "vtxCommitMs", "vtxBytes",
            "ssboMapMs", "ssboCommitMs", "ssboBytes",
            "uboSmallUploads", "gcCount", "gcTimeMs",
            // The glTexSubImage3D calls themselves, isolated from the surrounding commit
            // bookkeeping in drainMs (atlas packing/allocation, which dominates it).
            //
            // Use texSubImageCalls, NOT asyncGlyphsUploaded, whenever the question is "how much
            // upload work is this actually doing" — the latter counts commits attempted, and
            // commitGeneratedGlyph early-returns for glyphs already resident or with no geometry.
            // They differ by ~16x in practice (61787 vs 3752 in one run), and reading the wrong
            // one is what justified an upload-batching optimisation that turned out to be worth
            // 5 us/frame. See CgFontRegistry#drainCompletedGlyphs.
            "texSubImageMs", "texSubImageCalls",
            // Whole-frame accounting. Before these existed the only instrumented part of the frame
            // was kanjiWorldDraw, so 60-110 ms of a warmup frame belonged to no scope at all and
            // could not be argued about. worldPass/textContext/scene/overlay/onFrameRendered/swap
            // should now sum to roughly frameMs; whatever gap remains is real unmeasured time.
            //
            // swap vs. sync is the load-bearing distinction: swap blocking means the GPU is behind
            // the CPU, while a large sync means the frame finished EARLY and is sleeping to hold
            // TARGET_FPS. Summing them would make an idle frame indistinguishable from a stalled one.
            "worldPassMs", "textContextMs", "sceneMs", "overlayMs", "onFrameRenderedMs",
            "swapMs", "syncMs", "accountedMs", "unaccountedMs",
            // Second-level accounting, for the same reason as the first: drawTotal has exactly two
            // child scopes (resolveGlyphs, submitSortedQuads), and on a cold frame they accounted
            // for only 34 of its 110 ms. The residue is layout work -- the draw builds a
            // CgTextLayout from raw text for the two printable-ASCII strings, so shaping and line
            // breaking run inside the draw call rather than ahead of it.
            "drawResidueMs", "shapeRunsMs", "shapeBidiMs", "shapeHarfbuzzMs", "hbShapeMs",
            "wrapBreakLinesMs", "layoutCacheHit", "layoutCacheMiss",
            "lbFastPath", "lbReshape", "lbReshapeMs",
            "lbCollectMs", "lbIterCreateMs", "lbFindBoundaryMs", "lbSplitCalls", "lbSegmentChars",
            "lbSafeBoundaryMs", "lbSliceCalls", "lbSlicedGlyphs",
            "lbSliceMs", "lbFragReshapeMs", "lbFragReshapes", "lbGraphemeCalls", "quadsEmitted", "drawsCulled", "cullTested", "cullRejected", "lbGCollectMs", "lbGFindMs", "lbGBoundaries", "qlMaxIterUs", "qlMaxIterIdx", "qlSlowIters",
            "dbWireMs", "dbStateSaveMs", "dbPropsUpMs", "dbUboBindMs", "dbSamplersMs", "dbRenderStateMs", "dbShaderBindMs"
    };

    /** Appends one CSV row (and, for a couple of representative frames, a full indented
     * {@link TraceReport#format()} tree dump) summarizing this frame's
     * {@code "kanjiWorldDraw"} scope tree/counters/samples — buffered in memory and flushed once
     * by {@link #dumpProfile} so the file I/O itself never pollutes the very timings being
     * measured. */
    private void recordProfileFrame(FrameInfo frame, TraceReport report, int pendingAsync) {
        if (report == null) return; // CgTrace.isEnabled(CgChannels.MISC) was already checked by the caller

        if (profileCsvRows.isEmpty()) {
            profileCsvRows.add(String.join(",", PROFILE_CSV_HEADER));
        }

        // Paths, not bare names -- and they are one level deeper than they look: the runner now
        // wraps scene.render() in "frame.scene" and onFrameRendered() in "frame.onFrameRendered",
        // so every path below is prefixed accordingly. Getting this wrong does not fail, it
        // silently reads 0.000 for a column that has a real cost in it, which has already
        // inverted one conclusion in this file (see the gcCount/gcTimeMs comment below).
        String draw = "frame.scene/kanjiWorldDraw";
        String resolveGlyphs = draw + "/resolveGlyphs";
        String resolvePlacements = resolveGlyphs + "/resolvePlacements";
        String submitQuads = draw + "/submitSortedQuads";
        String tickFrame = "frame.onFrameRendered/registry.tickFrame";

        profileCsvRows.add(String.format(Locale.ROOT,
                "%d,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,"
                        + "%.0f,%d,%d,%d,%d,%.1f,%.2f,%d,%d,%d,%d,%d,%d,%d,%d,%d",
                frame.getFrameNumber(), frame.getElapsedTime(), frame.getDeltaTime() * 1000.0,
                scopeTotalMillis(report, draw),
                scopeTotalMillis(report, resolveGlyphs),
                scopeTotalMillis(report, resolveGlyphs + "/flatten"),
                scopeTotalMillis(report, resolvePlacements),
                scopeTotalMillis(report, resolvePlacements + "/msdfgen.generate"),
                scopeTotalMillis(report, resolvePlacements + "/freetype.rasterize"),
                scopeTotalMillis(report, submitQuads),
                scopeTotalMillis(report, submitQuads + "/glFlush"),
                scopeTotalMillis(report, submitQuads + "/materialTransition"),
                scopeTotalMillis(report, tickFrame),
                scopeTotalMillis(report, tickFrame + "/drainCompletedGlyphs"),
                sampleValue(report, "draw.glyphCount"),
                counterValue(report, "glFlush.count"),
                counterValue(report, "materialTransition"),
                counterValue(report, "placementCache.hit"), counterValue(report, "placementCache.miss"),
                sampleValue(report, "placementCache.miss.effectiveTargetPx"),
                sampleValue(report, "placementCache.miss.resultDistanceField"),
                counterValue(report, "glyph.msdf.atlasHit"), counterValue(report, "glyph.msdf.syncGenerated"),
                counterValue(report, "glyph.msdf.syncBudgetExhaustedOrFailed"),
                counterValue(report, "glyph.msdf.fellBackToBitmap"),
                counterValue(report, "glyph.bitmap.atlasHit"), counterValue(report, "glyph.bitmap.syncRasterized"),
                counterValue(report, "asyncCommit.glyphsUploaded"), counterValue(report, "asyncCommit.bytesUploaded"),
                (long) pendingAsync)
                // Growth diagnostics appended separately -- these scopes fire from wherever the
                // triggering glyph commit happened (registry.tickFrame's drain, or inside the
                // draw), so they are looked up by bare scope name across the whole frame rather
                // than at one fixed path.
                + String.format(Locale.ROOT, ",%d,%.3f,%.3f,%.3f,%.0f,%d",
                counterValue(report, "atlas.growCapacity.count"),
                anyScopeTotalMillis(report, "atlas.growCapacity"),
                anyScopeTotalMillis(report, "texArray.realloc"),
                anyScopeTotalMillis(report, "texArray.replayLayers"),
                sampleValue(report, "texArray.replayLayers.count"),
                counterValue(report, "texArray.replayLayers.bytes"))
                + String.format(Locale.ROOT, ",%d,%d",
                counterValue(report, "resolvePlacements.reusedDistanceField"),
                counterValue(report, "resolvePlacements.queried"))
                // submitSortedQuads internals + material compile — looked up by bare scope name
                // since a material bind can fire from more than one path in a frame.
                + String.format(Locale.ROOT, ",%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f",
                anyScopeTotalMillis(report, "visibilityScan"),
                anyScopeTotalMillis(report, "resolveDecorations"),
                anyScopeTotalMillis(report, "sortKeys"),
                anyScopeTotalMillis(report, "syncProjection"),
                anyScopeTotalMillis(report, "quadLoop"),
                anyScopeTotalMillis(report, "material.recompile"),
                anyScopeTotalMillis(report, "material.getOrCompileVariant"),
                anyScopeTotalMillis(report, "material.doBind"))
                // Stream-buffer upload path, split by GL target — tells us whether any stall is
                // UBO-specific (a usage-pattern problem) or spread across vertex/SSBO too (a
                // problem in the shared streaming machinery every buffer sits on).
                + String.format(Locale.ROOT, ",%.3f,%.3f,%.3f,%d,%.3f,%.3f,%.3f,%d,%.3f,%.3f,%d",
                anyScopeTotalMillis(report, "streamBuffer.ubo.map"),
                anyScopeTotalMillis(report, "streamBuffer.ubo.write"),
                anyScopeTotalMillis(report, "streamBuffer.ubo.commit"),
                counterValue(report, "streamBuffer.ubo.bytes"),
                anyScopeTotalMillis(report, "streamBuffer.vertex.map"),
                anyScopeTotalMillis(report, "streamBuffer.vertex.write"),
                anyScopeTotalMillis(report, "streamBuffer.vertex.commit"),
                counterValue(report, "streamBuffer.vertex.bytes"),
                anyScopeTotalMillis(report, "streamBuffer.ssbo.map"),
                anyScopeTotalMillis(report, "streamBuffer.ssbo.commit"),
                counterValue(report, "streamBuffer.ssbo.bytes"))
                // gcCount/gcTimeMs MUST be emitted here, between uboSmallUploads and the doBind
                // block, to match PROFILE_CSV_HEADER. They were once omitted, which silently
                // shifted every later column left by two: the field labelled gcTimeMs actually
                // carried doBind.stateSave, and the two doBind columns at the end read empty.
                // That inverted a real conclusion -- stateSave (0.96ms, 96% of doBind) was read
                // as 0.001ms and dismissed, while a GC cost that does not exist was investigated.
                // If you add a column, add it to BOTH lists and check the field counts match.
                + String.format(Locale.ROOT, ",%d,%d,%.3f",
                counterValue(report, "streamBuffer.ubo.smallUpload"),
                frameGcCountDelta, (double) frameGcTimeDelta)
                + String.format(Locale.ROOT, ",%.3f,%d",
                anyScopeTotalMillis(report, "texArray.upload.texSubImage"),
                anyScopeCalls(report, "texArray.upload.texSubImage"))
                + formatFrameAccounting(report, frame)
                + String.format(Locale.ROOT, ",%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%d,%d",
                scopeTotalMillis(report, draw)
                        - scopeTotalMillis(report, resolveGlyphs)
                        - scopeTotalMillis(report, submitQuads),
                anyScopeTotalMillis(report, "shape.runs"),
                anyScopeTotalMillis(report, "shape.bidi"),
                anyScopeTotalMillis(report, "shape.harfbuzz"),
                anyScopeTotalMillis(report, "hb.shape"),
                anyScopeTotalMillis(report, "wrap.breakLines"),
                counterValue(report, "layoutCache.hit"),
                counterValue(report, "layoutCache.miss"))
                + String.format(Locale.ROOT, ",%d,%d,%.3f",
                counterValue(report, "lineBreak.measureFastPath"),
                counterValue(report, "lineBreak.measureReshape"),
                anyScopeTotalMillis(report, "lineBreak.reshape"))
                + String.format(Locale.ROOT, ",%.3f,%.3f,%.3f,%d,%d",
                anyScopeTotalMillis(report, "lineBreak.collectBoundaries"),
                anyScopeTotalMillis(report, "lineBreak.iteratorCreate"),
                anyScopeTotalMillis(report, "lineBreak.findBoundary"),
                counterValue(report, "lineBreak.splitCalls"),
                counterValue(report, "lineBreak.segmentChars"))
                + String.format(Locale.ROOT, ",%.3f,%d,%d",
                anyScopeTotalMillis(report, "lineBreak.safeGlyphBoundary"),
                counterValue(report, "lineBreak.sliceCalls"),
                counterValue(report, "lineBreak.slicedGlyphs"))
                + String.format(Locale.ROOT, ",%.3f,%.3f,%d",
                anyScopeTotalMillis(report, "lineBreak.sliceRun"),
                anyScopeTotalMillis(report, "lineBreak.fragmentReshape"),
                counterValue(report, "lineBreak.fragmentReshapes"))
                + String.format(Locale.ROOT, ",%d,%d",
                counterValue(report, "lineBreak.graphemeFallbacks"),
                counterValue(report, "draw.quadsEmitted"))
                + String.format(Locale.ROOT, ",%d,%d,%d",
                counterValue(report, "text.drawsCulled"),
                counterValue(report, "cull.tested"),
                counterValue(report, "cull.rejected"))
                + String.format(Locale.ROOT, ",%.3f,%.3f,%d",
                anyScopeTotalMillis(report, "lineBreak.graphemeCollect"),
                anyScopeTotalMillis(report, "lineBreak.graphemeFind"),
                counterValue(report, "lineBreak.graphemeBoundaries"))
                + String.format(Locale.ROOT, ",%.1f,%.0f,%.0f",
                sampleValue(report, "quadLoop.maxIterUs"),
                sampleValue(report, "quadLoop.maxIterIndex"),
                sampleValue(report, "quadLoop.slowIters"))
                + String.format(Locale.ROOT, ",%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f",
                anyScopeTotalMillis(report, "doBind.wire"),
                anyScopeTotalMillis(report, "doBind.stateSave"),
                anyScopeTotalMillis(report, "doBind.propsUpload"),
                anyScopeTotalMillis(report, "doBind.uboBind"),
                anyScopeTotalMillis(report, "doBind.samplers"),
                anyScopeTotalMillis(report, "doBind.renderState"),
                anyScopeTotalMillis(report, "doBind.shaderBind")));

        // Full indented tree for the first few frames (worst case) plus one per second across the
        // whole warmup window -- everything else only needs the CSV's numbers.
        boolean isEarlyFrame = frame.getFrameNumber() <= 3;
        boolean isNewSecond = (int) frame.getElapsedTime() > lastTreeDumpSecond;
        if (isEarlyFrame || isNewSecond) {
            profileTreeDumps.add("=== frame " + frame.getFrameNumber()
                    + " (elapsed " + String.format(Locale.ROOT, "%.2f", frame.getElapsedTime()) + "s"
                    + ", dt " + String.format(Locale.ROOT, "%.1f", frame.getDeltaTime() * 1000.0) + "ms"
                    + ", pendingAsync " + pendingAsync + ") ===\n"
                    + report.format());
            if (isNewSecond) lastTreeDumpSecond = (int) frame.getElapsedTime();
        }
    }

    /** Sums every scope whose path ends in {@code name}, wherever it nested this frame — for
     * scopes that can fire from more than one call path (see the growth diagnostics). */
    private static double anyScopeTotalMillis(TraceReport report, String name) {
        double total = 0;
        for (TraceReport.ScopeEntry entry : report.scopes()) {
            if (entry.name().equals(name)) total += entry.totalNanos() / 1_000_000.0;
        }
        return total;
    }

    /**
     * The whole-frame accounting block: each top-level loop step, their sum, and the residue
     * against the frame's true wall duration.
     *
     * <p>{@code unaccounted} is the column to watch. It is the honest answer to "is the profiler
     * actually seeing this frame?" — a large value means time is going somewhere with no scope on
     * it, and any conclusion drawn from the other columns is unsupported until it is explained.
     * It should sit near zero; a few tenths of a ms is loop overhead and input polling.</p>
     */
    private String formatFrameAccounting(TraceReport report, FrameInfo frame) {
        double world = anyScopeTotalMillis(report, "frame.worldPass");
        double textCtx = anyScopeTotalMillis(report, "frame.textContext");
        double scene = anyScopeTotalMillis(report, "frame.scene");
        double overlay = anyScopeTotalMillis(report, "frame.overlay");
        double tick = anyScopeTotalMillis(report, "frame.onFrameRendered");
        double swap = anyScopeTotalMillis(report, "frame.swap");
        double sync = anyScopeTotalMillis(report, "frame.sync");
        double accounted = world + textCtx + scene + overlay + tick + swap + sync;
        return String.format(Locale.ROOT, ",%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f",
                world, textCtx, scene, overlay, tick, swap, sync,
                accounted, frame.getDeltaTime() * 1000.0 - accounted);
    }

    /** Call count for a scope, summed across every path it appears at. */
    private static long anyScopeCalls(TraceReport report, String name) {
        long total = 0;
        for (TraceReport.ScopeEntry entry : report.scopes()) {
            if (entry.name().equals(name)) total += entry.callCount();
        }
        return total;
    }

    private static double scopeTotalMillis(TraceReport report, String path) {
        for (TraceReport.ScopeEntry entry : report.scopes()) {
            if (entry.path().equals(path)) return entry.totalNanos() / 1_000_000.0;
        }
        return 0.0;
    }

    private static long counterValue(TraceReport report, String name) {
        Long value = report.counters().get(name);
        return value != null ? value : 0L;
    }

    private static double sampleValue(TraceReport report, String name) {
        TraceReport.SampleSummary summary = report.samples().get(name);
        return summary != null ? summary.last() : Double.NaN;
    }

    /** Flushes the buffered per-frame CSV rows and tree-dump snapshots to
     * {@code harness-output/text-3d/} once, when the {@link #PROFILE_WINDOW_SECONDS} warmup
     * window has elapsed. */
    private void dumpProfile(HarnessContext ctx) {
        String outputDirPath = ctx.getOutputDir();
        File dir = new File(outputDirPath != null ? outputDirPath : "harness-output/text-3d");
        dir.mkdirs();

        File csvFile = new File(dir, "kanji-warmup-profile.csv");
        File treeFile = new File(dir, "kanji-warmup-profile-trees.txt");
        try {
            try (PrintWriter pw = new PrintWriter(new FileWriter(csvFile))) {
                for (String row : profileCsvRows) pw.println(row);
            }
            try (PrintWriter pw = new PrintWriter(new FileWriter(treeFile))) {
                for (String dump : profileTreeDumps) pw.println(dump);
            }
            LOGGER.info("[Harness] Kanji warmup profile written: " + csvFile.getAbsolutePath()
                    + " (" + (profileCsvRows.size() - 1) + " frames), " + treeFile.getAbsolutePath());
        } catch (IOException e) {
            LOGGER.log(Level.WARNING, "Failed to write kanji warmup profile", e);
        }

        // Also emitted here, not only from the '[' key binding: generation runs on background
        // threads, so this is the only report that shows it at all, and a key binding cannot fire
        // in an automated run — which is exactly when the number is wanted.
        dumpMsdfGenerationProfile();

        // Every scope in the CSV and the tree dumps above is render-thread only, because both come
        // from TraceReport.lastFrame()/report(), which are thread-local by construction. Work that
        // happens on the glyph-generation workers -- worker.rasterizeBitmap, msdfgen.prepareGlyph
        // and everything under them -- therefore appears NOWHERE in them, which reads as "the async
        // path isn't running" rather than "you are looking at the wrong thread". That misreading is
        // recorded in PERFORMANCE_TODO; this file is the fix for it.
        //
        // Note the totals here are for the WHOLE RUN the ring still holds, not per frame.
        try {
            File allThreads = TraceDump.dumpAllThreads(dir, "text-3d-all-threads", 0L);
            if (allThreads != null) {
                LOGGER.info("[Harness] Cross-thread profile written: " + allThreads.getAbsolutePath());
            }
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Failed to write cross-thread profile", e);
        }
    }
}
