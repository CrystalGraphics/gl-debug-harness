package com.crystalgraphics.harness.scene;

import com.crystalgraphics.camera.CgCamera;
import com.crystalgraphics.api.PoseStack;
import com.crystalgraphics.api.font.CgFont;
import com.crystalgraphics.api.font.CgFontStyle;
import com.crystalgraphics.text.cache.CgFontRegistry;
import com.crystalgraphics.text.atlas.CgGlyphAtlas;
import com.crystalgraphics.text.atlas.CgGlyphAtlasPage;
import com.crystalgraphics.render.canvas.CgCanvas;
import com.crystalgraphics.text.msdf.CgMsdfAtlasConfig;
import com.crystalgraphics.harness.FrameInfo;
import com.crystalgraphics.harness.HarnessSceneLifecycle;
import com.crystalgraphics.harness.config.HarnessContext;
import com.crystalgraphics.harness.config.TextSceneConfig;
import com.crystalgraphics.harness.util.HarnessCanvas;
import com.crystalgraphics.harness.util.HarnessFontUtil;
import com.crystalgraphics.harness.util.HarnessOutputDir;
import com.crystalgraphics.harness.capture.HarnessCapture;
import com.crystalgraphics.harness.util.HarnessTarget;
import com.crystalgraphics.api.text.CgShapedRun;
import com.crystalgraphics.api.text.CgTextLayout;


import java.io.File;
import java.util.List;
import java.util.logging.Logger;

public class TextScene2D implements HarnessSceneLifecycle {

    private static final Logger LOGGER = Logger.getLogger(TextScene2D.class.getName());

    // The 2D label of the font demo this scene replaced: a pose-independent line over the scaled bands
    private static final String TOP_LABEL_TEXT = "2D UI text: logical size stable, raster scales with pose";
    // Green, 0xAAFFAAFF packed RGBA
    private static final int TOP_LABEL_COLOR = 0xAAFFAAFF;

    @Override
    public void init(HarnessContext ctx) {
    }

    @Override
    public void render(HarnessContext ctx, FrameInfo frame) {
        // Typed config is resolved before execution in FontDebugHarnessMain
        // and set on the context — no scene-side CLI parsing needed.
        TextSceneConfig config = (TextSceneConfig) ctx.getSceneConfig();
        run(ctx, ctx.getOutputDir(), config);
    }

    @Override
    public void dispose() {
    }

    void run(HarnessContext ctx, String outputDir, TextSceneConfig config) {
        String fontPath = HarnessFontUtil.resolveFontPath(config.getFontPath());
        int fontSizePx = config.getFontSizePx();
        String text = config.getText();
        int fboWidth = config.getWidth();
        int guiScale = config.getGuiScale();
        List<Float> scales = config.getEffectiveScales();

        // Logical UI width mirrors Minecraft's ScaledResolution: the overlay
        // coordinate space is [0, scaledWidth] where scaledWidth = displayWidth / guiScale.
        int logicalWidth = fboWidth / guiScale;
        int logicalHeight = config.getHeight() / guiScale;

        String outputFilename = config.getOutputFilename() != null
                ? config.getOutputFilename()
                : "text-scene.png";

        LOGGER.info("[Harness] Text scene: font=" + fontPath);
        LOGGER.info("[Harness] Text scene: size=" + fontSizePx + "px, text=\"" + text + "\"");
        LOGGER.info("[Harness] Text scene: scales=" + scales + ", guiScale=" + guiScale
                + ", logicalWidth=" + logicalWidth + ", output=" + outputFilename);

        CgFont font = CgFont.load(fontPath, CgFontStyle.REGULAR, fontSizePx);
        LOGGER.info("[Harness] Font loaded: " + font.getKey());
        LOGGER.info("[Harness] Font metrics: ascender=" + font.getMetrics().getAscender()
                + ", descender=" + font.getMetrics().getDescender()
                + ", lineHeight=" + font.getMetrics().getLineHeight());

        CgMsdfAtlasConfig msdfConfig = config.buildMsdfAtlasConfig();
        CgFontRegistry registry = new CgFontRegistry(config.getAtlasSize(), msdfConfig);

        CgTextLayout topLabelLayout = CgTextLayout.of(TOP_LABEL_TEXT, font)
                .maxWidth((float) fboWidth)
                .build();
        int topLabelBandHeight = (int) Math.ceil(topLabelLayout.totalHeight()) + 20;
        LOGGER.info("[Harness] Top label: layout " + topLabelLayout.lines().size()
                + " lines, width=" + topLabelLayout.totalWidth()
                + ", height=" + topLabelLayout.totalHeight()
                + ", wrapWidth=" + fboWidth + " (full FBO, identity pose)");

        // Measurement pass: compute per-band pixel height based on actual
        // layout line count and pose scale, with padding for margin.
        int bandPadding = 20; // 10px top + 10px bottom margin
        String[] labels = new String[scales.size()];
        CgTextLayout[] layouts = new CgTextLayout[scales.size()];
        int[] bandHeights = new int[scales.size()];
        int[] bandYOffsets = new int[scales.size()];
        int totalBandHeight = topLabelBandHeight;
        for (int i = 0; i < scales.size(); i++) {
            float scale = scales.get(i);
            labels[i] = text + " [base " + fontSizePx + "px, pose "
                    + String.format("%.1f", scale) + "x]";
            float logicalMaxWidth = fboWidth / scale;
            layouts[i] = CgTextLayout.of(labels[i], font).maxWidth(logicalMaxWidth).build();
            // The layout reports logical height; the pose scale magnifies it on screen.
            float scaledHeight = layouts[i].totalHeight() * scale;
            bandHeights[i] = (int) Math.ceil(scaledHeight) + bandPadding;
            bandYOffsets[i] = totalBandHeight;
            totalBandHeight += bandHeights[i];
            LOGGER.info("[Harness] Scale " + scale + "x: layout " + layouts[i].lines().size()
                    + " lines, width=" + layouts[i].totalWidth()
                    + ", height=" + layouts[i].totalHeight()
                    + ", bandPixelH=" + bandHeights[i]);
        }

        int fboHeight = config.isMultiScaleMode()
                ? totalBandHeight
                : config.getHeight();

        HarnessTarget target = HarnessTarget.create(fboWidth, fboHeight, false);
        target.bind();
        target.clear(0.15f, 0.15f, 0.2f, 1.0f);

        CgCamera screen = HarnessCanvas.screen(fboWidth, fboHeight);
        // A canvas a band: a batch's raster history is per font, and each band picks its size afresh.
        CgCanvas topCanvas = new CgCanvas().camera(screen);
        CgCanvas[] bandCanvases = new CgCanvas[scales.size()];
        for (int i = 0; i < bandCanvases.length; i++) bandCanvases[i] = new CgCanvas().camera(screen);
        long frame = 1;

        if (config.isMtsdf()) {
            frame = prewarmDistanceFieldGlyphs(topCanvas, bandCanvases, registry, target,
                    font,
                    topLabelLayout, 20.0f, 20.0f, TOP_LABEL_COLOR,
                    labels, layouts, bandYOffsets, scales,
                    frame);
        }

        // The top label: identity pose, at (20, 20)
        PoseStack topLabelPose = new PoseStack();
        topCanvas.text().layout(topLabelLayout).font(font).at(20.0f, 20.0f)
                .color(TOP_LABEL_COLOR).pose(topLabelPose.last().pose()).submit();
        topCanvas.flush();
        frame++;

        for (int bandIdx = 0; bandIdx < scales.size(); bandIdx++) {
            float scale = scales.get(bandIdx);
            CgTextLayout layout = layouts[bandIdx];

            if (bandIdx == 0) {
                logGlyphDiagnostics(layout, labels[bandIdx]);
            }

            PoseStack poseStack = new PoseStack();
            float xDraw = 20.0f;
            float yDraw = config.isMultiScaleMode()
                    ? bandYOffsets[bandIdx] + 10.0f
                    : 40.0f;

            if (scale != 1.0f) {
                poseStack.last().pose().scale(scale, scale, 1.0f);
                // Compensate draw coords: pose scale multiplies them, so divide
                // to keep the final screen position stable across scales
                xDraw /= scale;
                yDraw /= scale;
            }

            bandCanvases[bandIdx].text().layout(layout).font(font).at(xDraw, yDraw).color(0xFFFFFF).pose(poseStack.last().pose()).submit();
            bandCanvases[bandIdx].flush();
            frame++;
        }

        target.captureToFile(outputDir, outputFilename);

        if (config.isDumpBitmapAtlas()) {
            String atlasDir = outputDir + File.separator + "atlas";
            HarnessOutputDir.ensureExists(atlasDir);
            String filename = "atlas-dump-" + fontSizePx + "px.png";
            CgGlyphAtlasPage bitmapAtlas = registry.findPopulatedBitmapPage(font.getKey());
            if (bitmapAtlas != null) {
                LOGGER.info("[Harness] Bitmap atlas captured: texture=" + bitmapAtlas.getTextureId()
                        + ", layer=" + bitmapAtlas.getPageIndex()
                        + ", size=" + bitmapAtlas.getPageWidth() + "x" + bitmapAtlas.getPageHeight());
                HarnessCapture.texture(CgGlyphAtlas.texture(bitmapAtlas.getAtlasId()), bitmapAtlas.getPageIndex(),
                        atlasDir, filename);
            } else {
                LOGGER.warning("[Harness] Bitmap atlas not available after rendering");
            }
        }

        target.unbind();
        registry.releaseAll();
        font.dispose();
        target.delete();

        LOGGER.info("[Harness] Text scene complete.");
    }

    private long prewarmDistanceFieldGlyphs(CgCanvas topCanvas,
                                            CgCanvas[] bandCanvases,
                                            CgFontRegistry registry,
                                            HarnessTarget target,
                                            CgFont font,
                                            CgTextLayout topLabelLayout,
                                            float topLabelX,
                                            float topLabelY,
                                            int topLabelColor,
                                            String[] labels,
                                            CgTextLayout[] layouts,
                                            int[] bandYOffsets,
                                            List<Float> scales,
                                            long frame) {
        int totalChars = TOP_LABEL_TEXT.length();
        for (String label : labels) {
            totalChars += label.length();
        }
        int warmupFrames = Math.max(8, (totalChars / 4) + 6);

        for (int i = 0; i < warmupFrames; i++) {
            long drawFrame = frame + i;
            registry.tickFrame(drawFrame);

            PoseStack topLabelPose = new PoseStack();
            topCanvas.text().layout(topLabelLayout).font(font).at(topLabelX, topLabelY)
                    .color(topLabelColor).pose(topLabelPose.last().pose()).submit();
            topCanvas.flush();

            for (int bandIdx = 0; bandIdx < scales.size(); bandIdx++) {
                float scale = scales.get(bandIdx);
                PoseStack poseStack = new PoseStack();
                float xDraw = 20.0f;
                float yDraw = bandYOffsets[bandIdx] + 10.0f;
                if (scale != 1.0f) {
                    poseStack.last().pose().scale(scale, scale, 1.0f);
                    xDraw /= scale;
                    yDraw /= scale;
                }
                bandCanvases[bandIdx].text().layout(layouts[bandIdx]).font(font).at(xDraw, yDraw)
                        .color(0xFFFFFF).pose(poseStack.last().pose()).submit();
                bandCanvases[bandIdx].flush();
            }
        }

        target.clear(0.15f, 0.15f, 0.2f, 1.0f);
        return frame + warmupFrames;
    }

    private void logGlyphDiagnostics(CgTextLayout layout, String text) {
        int charIdx = 0;
        for (int lineIdx = 0; lineIdx < layout.lines().size(); lineIdx++) {
            List<CgShapedRun> line = layout.lines().get(lineIdx);
            float penX = 0;
            for (CgShapedRun run : line) {
                float[] advances = run.advancesX();
                float[] offsetsX = run.offsetsX();
                int[] glyphIds = run.glyphIds();
                for (int i = 0; i < glyphIds.length; i++) {
                    char ch = charIdx < text.length() ? text.charAt(charIdx) : '?';
                    LOGGER.info(String.format("[Diag] glyph[%d] '%c' glyphId=%d penX=%.3f advance=%.3f offsetX=%.3f",
                            charIdx, ch, glyphIds[i], penX, advances[i], offsetsX[i]));
                    penX += advances[i];
                    charIdx++;
                }
            }
        }
    }
}
