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

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageOutputStream;

import com.crystalgraphics.api.canvas.CgCanvas;
import com.crystalgraphics.api.emoji.CgEmoji;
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
import com.crystalgraphics.media.image.codec.webp.CgWebpMux;
import com.crystalgraphics.render.stage.CgRenderStage;
import com.crystalgraphics.text.style.CgTextStyle;

/**
 * Picture emoji of a pack among text: a pack of drawn pictures made in the output folder and mounted as a player's is,
 * then written into lines at several sizes, wrapped, beside Twemoji, tinted, faded, and under sharp and blurred
 * shadows and an outline. A spinning WebP and a pulsing GIF play at several sizes, the last line's WebP held on its
 * eighth frame.
 */
public final class CgEmojiPackScene implements InteractiveSceneLifecycle {

    private static final String SMILE = "<harnesspack:smile>", HEART = "<harnesspack:heart>",
            RING = "<harnesspack:ring>", WIDE = "<harnesspack:wide>", SPIN = "<harnesspack:spin>",
            PULSE = "<harnesspack:pulse>", HELD = "<harnesspack:held>";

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
        canvas.box(0, 0, 900, 900).fill(0xFF313338).draw();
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
        for (int size : new int[]{18, 32, 64}) {
            canvas.text(line.size(size).text("playing " + SPIN + PULSE + " held " + HELD), 20, y, 0xFFFFFFFF);
            y += size * 1.4f;
        }
        CgEmoji held = CgEmojiPacks.find("harnesspack", "held");
        if (held != null && !held.playback().paused()) {
            held.playback().pause();
            held.playback().seek(held.timeline().startMs(7));
        }
        canvas.text(line.size(22).maxWidth(260).text("wrapped lines never cut a token in two " + SMILE + SMILE + HEART
                + HEART + RING + RING + " " + WIDE + " " + WIDE + " and <harnesspack:missing> stays"), 20, y, 0xFFFFFFFF);
    }

    /** smile, heart, ring (see-through middle) and a wide picture, then the two animated ones. */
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
        picture(folder, "wide", 128, 64, g -> {
            g.setColor(new Color(0x5865F2));
            g.fillRoundRect(0, 0, 128, 64, 26, 26);
            g.setColor(Color.WHITE);
            for (int i = 0; i < 4; i++) g.fillOval(10 + i * 30, 19, 19, 26);
        });
        animations(folder);
        return folder;
    }

    /** Twelve frames each: an arm turning round a dot as WebP, a disc growing and shrinking as GIF. */
    private static void animations(Path folder) {
        int frames = 12;
        try {
            CgWebpMux spin = new CgWebpMux(128, 128);
            for (int i = 0; i < frames; i++) {
                double turn = i * 2 * Math.PI / frames;
                spin.add(rgba(frame(128, g -> {
                    g.setColor(new Color(0x43B581));
                    g.setStroke(new BasicStroke(16, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g.drawLine(64, 64, 64 + (int) (48 * Math.sin(turn)), 64 - (int) (48 * Math.cos(turn)));
                    g.fillOval(48, 48, 32, 32);
                })), 80);
            }
            byte[] webp = spin.finish(0);
            Files.write(folder.resolve("spin.webp"), webp);
            Files.write(folder.resolve("held.webp"), webp);
            ImageWriter gif = ImageIO.getImageWritersByFormatName("gif").next();
            try (ImageOutputStream out = ImageIO.createImageOutputStream(folder.resolve("pulse.gif").toFile())) {
                gif.setOutput(out);
                gif.prepareWriteSequence(null);
                for (int i = 0; i < frames; i++) {
                    int radius = 16 + 44 * Math.min(i, frames - i) / (frames / 2);
                    BufferedImage picture = frame(128, g -> {
                        g.setColor(new Color(0xF04747));
                        g.fillOval(64 - radius, 64 - radius, radius * 2, radius * 2);
                    });
                    gif.writeToSequence(new IIOImage(picture, null, delayed(gif, picture, 8)), null);
                }
                gif.endWriteSequence();
            } finally {
                gif.dispose();
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** A GIF frame's metadata: shown {@code centiseconds}, cleared before the next. */
    private static IIOMetadata delayed(ImageWriter gif, BufferedImage picture, int centiseconds) throws IOException {
        IIOMetadata metadata = gif.getDefaultImageMetadata(new ImageTypeSpecifier(picture), null);
        String format = metadata.getNativeMetadataFormatName();
        IIOMetadataNode root = (IIOMetadataNode) metadata.getAsTree(format);
        IIOMetadataNode control = (IIOMetadataNode) root.getElementsByTagName("GraphicControlExtension").item(0);
        control.setAttribute("disposalMethod", "restoreToBackgroundColor");
        control.setAttribute("delayTime", String.valueOf(centiseconds));
        metadata.setFromTree(format, root);
        return metadata;
    }

    private static byte[] rgba(BufferedImage image) {
        int w = image.getWidth(), h = image.getHeight();
        byte[] out = new byte[w * h * 4];
        for (int i = 0; i < w * h; i++) {
            int argb = image.getRGB(i % w, i / w);
            out[i * 4] = (byte) (argb >> 16);
            out[i * 4 + 1] = (byte) (argb >> 8);
            out[i * 4 + 2] = (byte) argb;
            out[i * 4 + 3] = (byte) (argb >>> 24);
        }
        return out;
    }

    private static BufferedImage frame(int side, Painter painter) {
        BufferedImage image = new BufferedImage(side, side, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        painter.paint(g);
        g.dispose();
        return image;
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
