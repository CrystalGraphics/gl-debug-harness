package com.crystalgraphics.harness.scene.test;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;

import javax.imageio.ImageIO;

import com.crystalgraphics.api.canvas.CgCanvas;
import com.crystalgraphics.api.emoji.CgEmojiPacks;
import com.crystalgraphics.api.font.CgFont;
import com.crystalgraphics.api.font.CgFontFamily;
import com.crystalgraphics.api.font.CgSystemFonts;
import com.crystalgraphics.api.font.CgFontStyle;
import com.crystalgraphics.api.paint.effect.CgEffect;
import com.crystalgraphics.api.text.CgText;
import com.crystalgraphics.harness.FrameInfo;
import com.crystalgraphics.harness.InteractiveSceneLifecycle;
import com.crystalgraphics.harness.config.HarnessContext;
import com.crystalgraphics.harness.util.HarnessFontUtil;
import com.crystalgraphics.render.stage.CgRenderStage;
import com.crystalgraphics.text.style.CgTextStyle;

/**
 * Picture emoji of a pack among text: a pack of drawn pictures made in the output folder and mounted as a player's is,
 * then written into lines at several sizes, wrapped, beside Twemoji, tinted, faded, and under sharp and blurred
 * shadows and an outline.
 */
public final class CgEmojiPackScene implements InteractiveSceneLifecycle {

    private static final String SMILE = "<:smile:harnesspack>", HEART = "<:heart:harnesspack>",
            RING = "<:ring:harnesspack>", WIDE = "<:wide:harnesspack>";

    private static final CgTextStyle SHADOW = CgTextStyle.builder("harness:emoji/shadow")
            .effect(CgEffect.dropShadow("shadow").offset(3f, 3f).paint(0xFF000000))
            .effect(CgEffect.fill("fill").paint(0xFFFFFFFF))
            .build();
    private static final CgTextStyle SOFT = CgTextStyle.builder("harness:emoji/soft")
            .effect(CgEffect.dropShadow("shadow").offset(0f, 3f).blur(6f).paint(0xE0000000))
            .effect(CgEffect.fill("fill").paint(0xFFFFFFFF))
            .build();
    private static final CgTextStyle OUTLINED = CgTextStyle.builder("harness:emoji/outlined")
            .effect(CgEffect.stroke("outline").width(2f).paint(0xFF000000))
            .effect(CgEffect.fill("fill").paint(0xFFFFD040))
            .build();

    private CgRenderStage.Registration hud;
    private CgFont font;
    private CgFontFamily family;

    @Override
    public void init(HarnessContext ctx) {
        font = CgFont.load(HarnessFontUtil.resolveFontPath(HarnessFontUtil.LATIN_FONT), CgFontStyle.REGULAR, 18);
        family = CgFontFamily.of(font).withFallback(CgSystemFonts.get().fallback(Locale.ROOT));
        CgEmojiPacks.mount(writePack(Paths.get(ctx.getOutputDir(), "harnesspack")));
        hud = CgRenderStage.HUD.register(0, frame -> draw(frame.canvas()));
    }

    private void draw(CgCanvas canvas) {
        canvas.box(0, 0, 900, 700).fill(0xFF313338).draw();
        CgText line = CgText.of("a pack " + SMILE + HEART + " in text " + RING + " " + WIDE + " beside 😀❤️ ok").family(family);
        float y = 30;
        for (int size : new int[]{12, 18, 32, 64}) {
            canvas.text(line.size(size), 20, y, 0xFFFFFFFF);
            y += size * 1.6f;
        }
        canvas.text(line.size(18).text("tinted red, half faded: " + SMILE + HEART + RING), 20, y, 0x80FF4040);
        y += 40;
        canvas.text(line.size(32).style(SHADOW).text("sharp shadow " + SMILE + HEART + RING), 20, y, 0xFFFFFFFF);
        y += 55;
        canvas.text(line.size(32).style(SOFT).text("soft shadow " + SMILE + HEART + RING), 20, y, 0xFFFFFFFF);
        y += 55;
        canvas.text(line.size(32).style(OUTLINED).text("outlined " + SMILE + HEART + RING), 20, y, 0xFFFFFFFF);
        y += 55;
        canvas.text(line.size(22).maxWidth(260).text("wrapped lines never cut a token in two " + SMILE + SMILE + HEART
                + HEART + RING + RING + " " + WIDE + " " + WIDE + " and <:missing:harnesspack> stays"), 20, y, 0xFFFFFFFF);
    }

    /** smile, heart, ring (see-through middle) and a 400x200 picture, shrunk as it loads. */
    private static Path writePack(Path folder) {
        try {
            Files.createDirectories(folder);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        picture(folder, "smile", 128, 128, g -> {
            g.setColor(new Color(0xFFCC4D));
            g.fillOval(4, 4, 120, 120);
            g.setColor(new Color(0x664500));
            g.fillOval(36, 40, 16, 22);
            g.fillOval(76, 40, 16, 22);
            g.setStroke(new BasicStroke(9, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawArc(32, 44, 64, 56, 200, 140);
        });
        picture(folder, "heart", 128, 128, g -> {
            g.setColor(new Color(0xDD2E44));
            g.fillOval(6, 14, 66, 66);
            g.fillOval(56, 14, 66, 66);
            g.fillPolygon(new int[]{12, 64, 116}, new int[]{66, 122, 66}, 3);
        });
        picture(folder, "ring", 128, 128, g -> {
            g.setStroke(new BasicStroke(20));
            g.setColor(new Color(0x3B88C3));
            g.drawOval(16, 16, 96, 96);
        });
        picture(folder, "wide", 400, 200, g -> {
            g.setColor(new Color(0x5865F2));
            g.fillRoundRect(0, 0, 400, 200, 80, 80);
            g.setColor(Color.WHITE);
            for (int i = 0; i < 4; i++) g.fillOval(30 + i * 95, 60, 60, 80);
        });
        return folder;
    }

    private interface Painter {
        void paint(Graphics2D g);
    }

    private static void picture(Path folder, String name, int w, int h, Painter painter) {
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        painter.paint(g);
        g.dispose();
        try {
            ImageIO.write(image, "png", folder.resolve(name + ".png").toFile());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void render(HarnessContext ctx, FrameInfo frame) {
    }

    @Override
    public void dispose() {
        if (hud != null) hud.close();
        if (font != null) font.dispose();
    }

    @Override
    public boolean isRunning() {
        return true;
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
