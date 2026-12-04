package com.crystalgraphics.harness.scene.test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.crystalgraphics.text.cache.CgFontRegistry;
import com.crystalgraphics.api.canvas.CgCanvas;
import com.crystalgraphics.api.font.CgEmojiShortcodes;
import com.crystalgraphics.api.font.CgFont;
import com.crystalgraphics.api.font.CgFontFamily;
import com.crystalgraphics.api.font.CgFontStyle;
import com.crystalgraphics.api.text.CgShapedRun;
import com.crystalgraphics.api.text.CgText;
import com.crystalgraphics.api.text.CgTextLayout;
import com.crystalgraphics.harness.FrameInfo;
import com.crystalgraphics.harness.InteractiveSceneLifecycle;
import com.crystalgraphics.harness.capture.ArtifactService;
import com.crystalgraphics.harness.config.HarnessContext;
import com.crystalgraphics.harness.util.HarnessFontUtil;
import com.crystalgraphics.render.stage.CgRenderStage;

/**
 * Every font file in a folder, each drawn alone (no fallback to hide a gap) onto pages captured as PNGs: all the
 * emoji the picker lists for an emoji font, printable ASCII for any other. {@code report.txt} says what each font
 * loaded as and how many characters it had no glyph for, or did not shape into one glyph.
 *
 * <pre>{@code
 * --mode=font-sheet --width=1280 --height=960 -Dcrystalgraphics.harness.keyAt=1:F1 -Dcrystalgraphics.harness.fontSheet.dir=<folder of fonts>
 * }</pre>
 */
public final class CgFontSheetScene implements InteractiveSceneLifecycle {

    private static final int SIZE = 28, CELL = 34, HEADER = 40;
    /** Frames a page is drawn before its capture: glyphs are generated off the frame. */
    private static final int SETTLE = 240;

    private record Page(String suffix, String title, List<CgText> cells) {
    }

    private final List<Page> pages = new ArrayList<>();
    private final List<String> report = new ArrayList<>();
    private final List<CgFont> fonts = new ArrayList<>();

    private CgRenderStage.Registration hud;
    private CgFont label;
    private CgFontFamily labels;
    private ArtifactService artifacts;
    private Path outputDir;
    private int page, frames;
    private int columns, rows;
    private boolean running = true;

    @Override
    public void init(HarnessContext ctx) {
        artifacts = ctx.getArtifactService();
        outputDir = Paths.get(ctx.getOutputDir());
        columns = ctx.getViewport().getWidth() / CELL;
        rows = (ctx.getViewport().getHeight() - HEADER) / CELL;
        label = CgFont.load(HarnessFontUtil.resolveFontPath(HarnessFontUtil.LATIN_FONT), CgFontStyle.REGULAR, 18);
        labels = CgFontFamily.of(label);

        String dir = System.getProperty("crystalgraphics.harness.fontSheet.dir");
        if (dir == null) throw new IllegalArgumentException("-Dcrystalgraphics.harness.fontSheet.dir=<folder of fonts>");
        for (Path file : files(Paths.get(dir))) prepare(file);
        hud = CgRenderStage.HUD.register(0, frame -> draw(frame.canvas()));
    }

    private static List<Path> files(Path dir) {
        try (Stream<Path> files = Files.list(dir)) {
            return files.filter(p -> p.getFileName().toString().matches("(?i).*\\.(ttf|otf|ttc|woff2?)"))
                    .sorted().collect(Collectors.toList());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Loads {@code file}, shapes what it should draw and lays out its pages; a failure becomes its report line. */
    private void prepare(Path file) {
        String name = file.getFileName().toString();
        String stem = name.replace('.', '-');
        try {
            long start = System.nanoTime();
            CgFont font = CgFont.load(file.toString(), CgFontStyle.REGULAR, SIZE);
            fonts.add(font);
            CgFontFamily family = CgFontFamily.of(font);

            List<String> emoji = new ArrayList<>();
            for (CgEmojiShortcodes.Category category : CgEmojiShortcodes.categories()) {
                for (CgEmojiShortcodes.Match match : category.emoji()) emoji.add(match.emoji());
            }
            boolean isEmoji = !missing(shape("😀", family));
            List<String> wanted = emoji;
            if (!isEmoji) {
                wanted = new ArrayList<>();
                for (char c = '!'; c <= '~'; c++) wanted.add(String.valueOf(c));
            }

            int missed = 0, split = 0;
            String firstMissed = "", firstSplit = "";
            List<CgText> cells = new ArrayList<>(wanted.size());
            for (String text : wanted) {
                List<CgShapedRun> runs = shape(text, family);
                if (missing(runs)) {
                    missed++;
                    if (firstMissed.isEmpty()) firstMissed = hex(text);
                } else if (glyphs(runs) > 1) {
                    split++;
                    if (firstSplit.isEmpty()) firstSplit = hex(text);
                }
                cells.add(CgText.of(text).family(family).size(SIZE));
            }
            String summary = name + ": " + wanted.size() + (isEmoji ? " emoji" : " ASCII") + ", " + missed
                    + " without a glyph" + (missed > 0 ? " (first " + firstMissed + ")" : "") + ", " + split
                    + " drawn as more than one" + (split > 0 ? " (first " + firstSplit + ")" : "") + ", loaded and shaped in "
                    + (System.nanoTime() - start) / 1_000_000 + " ms";
            report.add(summary);

            int per = columns * rows, count = (cells.size() + per - 1) / per;
            for (int i = 0; i < count; i++) {
                pages.add(new Page(stem + "-p" + (i + 1), summary + "   [" + (i + 1) + "/" + count + "]",
                        cells.subList(i * per, Math.min(cells.size(), (i + 1) * per))));
            }
        } catch (RuntimeException e) {
            report.add(name + ": FAILED " + e.getClass().getSimpleName() + ": " + e.getMessage());
            pages.add(new Page(stem + "-failed", report.get(report.size() - 1), new ArrayList<>()));
        }
    }

    private static List<CgShapedRun> shape(String text, CgFontFamily family) {
        List<CgShapedRun> runs = new ArrayList<>();
        for (List<CgShapedRun> line : CgTextLayout.of(text, family).build().lines()) runs.addAll(line);
        return runs;
    }

    private static boolean missing(List<CgShapedRun> runs) {
        for (CgShapedRun run : runs) {
            for (int glyph : run.glyphIds()) if (glyph == 0) return true;
        }
        return runs.isEmpty();
    }

    private static int glyphs(List<CgShapedRun> runs) {
        int n = 0;
        for (CgShapedRun run : runs) {
            // A variation selector or joiner left over is a glyph that takes no room
            for (float advance : run.advancesX()) if (advance > 0f) n++;
        }
        return n;
    }

    private static String hex(String text) {
        return text.codePoints().mapToObj(c -> String.format("U+%04X", c)).collect(Collectors.joining(" "));
    }

    private void draw(CgCanvas canvas) {
        if (page >= pages.size()) return;
        Page current = pages.get(page);
        canvas.box(0, 0, columns * CELL + CELL, rows * CELL + HEADER + CELL).fill(0xFF313338).draw();
        canvas.text(CgText.of(current.title()).family(labels).size(14), 6, 20, 0xFFFFFFFF);
        for (int i = 0; i < current.cells().size(); i++) {
            canvas.text(current.cells().get(i), i % columns * CELL + 3, HEADER + (i / columns) * CELL + 3, 0xFFFFFFFF);
        }
    }

    @Override
    public void render(HarnessContext ctx, FrameInfo frame) {
        if (page >= pages.size()) return;
        frames++;
        // Held at the settle frame while workers still make glyphs: a painting takes milliseconds each
        if (frames == SETTLE && CgFontRegistry.get().getPendingAsyncGlyphCount() > 0) frames--;
        if (frames == SETTLE) artifacts.requestCapture(pages.get(page).suffix());
        // A frame later, so the capture above has this page
        if (frames == SETTLE + 2) {
            frames = 0;
            if (++page == pages.size()) {
                finish();
            }
        }
    }

    private void finish() {
        try {
            Files.write(outputDir.resolve("report.txt"), report, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        report.forEach(line -> System.out.println("[font-sheet] " + line));
        running = false;
    }

    @Override
    public void dispose() {
        if (hud != null) hud.close();
        for (CgFont font : fonts) font.dispose();
        if (label != null) label.dispose();
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public boolean uses3DCamera() {
        // The harness fires its HUD stage for 3D scenes alone
        return true;
    }

    @Override
    public boolean shouldShutdownOnComplete() {
        return true;
    }
}
