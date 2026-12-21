package com.crystalgraphics.harness.capture;

import com.crystalgraphics.gpu.resource.CgReadback;
import com.crystalgraphics.gpu.resource.CgTexelConvert;
import com.crystalgraphics.gpu.resource.CgTextureAbstract;
import com.crystalgraphics.platform.rhi.CgExternalTarget;
import com.crystalgraphics.platform.rhi.format.CgFormat;
import com.crystalgraphics.platform.rhi.resource.CgGpuTexture;
import com.crystalgraphics.platform.rhi.resource.CgTextureRegion;
import com.crystalgraphics.platform.rhi.resource.CgTextureView;
import com.crystalgraphics.trace.CgTrace;
import com.crystalgraphics.util.trace.CgChannels;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

/**
 * Photographs to PNG, each a readback through CrystalGraphics that waits for the GPU ({@link CgReadback#now}): a target,
 * the frame's own target, a texture or one layer of an array.
 *
 * <pre>{@code
 * HarnessCapture.target(target.external(), dir, "frame.png");     // a target, top row first
 * HarnessCapture.target(ctx.getTarget(), dir, "final.png");       // the frame's own target
 * HarnessCapture.texture(atlas, 3, dir, "page3.png");             // layer 3 of an array, its rows as uploaded
 * BufferedImage drawn = HarnessCapture.image(target.external());  // read back, no file
 * }</pre>
 *
 * <ul>
 *   <li>Render thread, after what it photographs was drawn.</li>
 *   <li>A target's rows are flipped, its row 0 being the picture's bottom; a texture's are not, being as uploaded.</li>
 * </ul>
 */
public final class HarnessCapture {

    private static final Logger LOGGER = Logger.getLogger(HarnessCapture.class.getName());

    private HarnessCapture() {}

    /** {@code target}'s colour, top row first. */
    public static void target(CgExternalTarget target, String outputDir, String filename) {
        write(image(target), outputDir, filename);
    }

    /**
     * {@code target}'s colour, read back without waiting for the GPU and written as a PNG by a worker: what a clip of
     * every frame needs, where {@link #target}'s wait and encode (about 150 ms at 1080p) would slow the run it records.
     * The bytes arrive a few frames later and the file after that, so a scene that reads its own captures during the
     * run takes them with {@link #target}.
     *
     * <pre>{@code
     * HarnessCapture.queue(ctx.getTarget(), dir, "open-007.png");   // a frame of a clip
     * HarnessCapture.drain();                                        // every queued file written
     * }</pre>
     *
     * <ul>
     *   <li>At most {@link #QUEUED} wait to be written; past that the capture writes its own, so none is dropped.</li>
     *   <li>Stop asking a few frames before the run ends: a read still on the GPU at teardown never arrives, and
     *       {@link #drain} names how many.</li>
     * </ul>
     */
    public static void queue(CgExternalTarget target, String outputDir, String filename) {
        int w = target.width(), h = target.height();
        CgGpuTexture source = target.color().texture();
        CgFormat format = source.desc().format();
        INFLIGHT.incrementAndGet();
        try (CgTrace.Zone ignored = CgTrace.zone(CgChannels.MISC, "capture.readback")) {
            CgReadback.texture(source, new CgTextureRegion(target.color().baseMip(), 0, 0, 0, w, h, 1), new CgReadback.Sink() {
                @Override
                public void accept(ByteBuffer data) {
                    // Valid only during the call: copied out here, converted and encoded by the worker
                    byte[] raw = new byte[data.remaining()];
                    data.get(data.position(), raw);
                    INFLIGHT.decrementAndGet();
                    writer().execute(() -> {
                        try (CgTrace.Zone ignored = CgTrace.zone(CgChannels.MISC, "capture.encode")) {
                            ByteBuffer rgba = ByteBuffer.allocate(w * h * 4).order(ByteOrder.nativeOrder());
                            CgTexelConvert.toRgba8(ByteBuffer.wrap(raw).order(ByteOrder.nativeOrder()), format, w * h, rgba);
                            writeQuick(image(rgba, w, h, true), outputDir, filename);
                        }
                    });
                }

                @Override
                public void failed(String reason) {
                    INFLIGHT.decrementAndGet();
                    LOGGER.warning("[Harness] " + filename + " was never read back: " + reason);
                }
            });
        }
    }

    /** Reads asked for by {@link #queue} that have not arrived. */
    private static final AtomicInteger INFLIGHT = new AtomicInteger();

    /** Returns once every {@link #queue}d PNG whose bytes arrived is written. The runner calls it as a scene ends. */
    public static synchronized void drain() {
        int lost = INFLIGHT.getAndSet(0);
        if (lost > 0) LOGGER.warning("[Harness] " + lost + " queued captures were still on the GPU at the end: not written");
        if (writer == null) return;
        writer.shutdown();
        try {
            if (!writer.awaitTermination(5, TimeUnit.MINUTES)) LOGGER.warning("[Harness] queued captures still writing");
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
        writer = null;
    }

    /** Frames waiting to be written: about 8 MB each at 1080p. */
    private static final int QUEUED = 16;
    /** Half the cores, as every background pool here: a 1080p frame takes a writer tens of milliseconds. */
    private static final int WRITERS = Math.max(1, Math.min(6, Runtime.getRuntime().availableProcessors() / 2));
    private static ThreadPoolExecutor writer;

    private static synchronized ThreadPoolExecutor writer() {
        if (writer == null) {
            writer = new ThreadPoolExecutor(WRITERS, WRITERS, 0, TimeUnit.SECONDS, new ArrayBlockingQueue<>(QUEUED), work -> {
                Thread thread = new Thread(work, "harness-capture-writer");
                thread.setDaemon(true);
                return thread;
            }, new ThreadPoolExecutor.CallerRunsPolicy());
        }
        return writer;
    }

    /** {@code target}'s colour as a picture, top row first, written nowhere: for a scene that scores what it drew. */
    public static BufferedImage image(CgExternalTarget target) {
        int w = target.width(), h = target.height();
        return image(CgReadback.now(target.color(), 0, 0, w, h, false), w, h, true);
    }

    /** {@code texture} (an array's {@code layer}), its rows as uploaded. */
    public static void texture(CgTextureAbstract texture, int layer, String outputDir, String filename) {
        texture.getId();   // lands what is queued
        CgTextureView view = CgTextureView.attachment(texture.rhiTexture(), 0, layer);
        write(image(CgReadback.now(view, 0, 0, texture.getWidth(), texture.getHeight(), false), texture.getWidth(),
                texture.getHeight(), false), outputDir, filename);
    }

    /** RGBA8 rows into an image, bottom row first when {@code flip}. */
    public static BufferedImage image(ByteBuffer rgba, int width, int height, boolean flip) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        int[] argb = new int[width * height];
        for (int y = 0; y < height; y++) {
            int row = flip ? height - 1 - y : y;
            for (int x = 0; x < width; x++) {
                int i = (row * width + x) * 4;
                int r = rgba.get(i) & 0xFF, g = rgba.get(i + 1) & 0xFF, b = rgba.get(i + 2) & 0xFF;
                int a = rgba.get(i + 3) & 0xFF;
                argb[y * width + x] = (a << 24) | (r << 16) | (g << 8) | b;
            }
        }
        // One call: a pixel at a time through setRGB was most of a capture's cost
        image.setRGB(0, 0, width, height, argb, 0, width);
        return image;
    }

    /** As {@link #write}, deflated fast: a clip's frames are many, and read once to make the clip. */
    private static void writeQuick(BufferedImage image, String outputDir, String filename) {
        File file = new File(outputDir, filename);
        ImageWriter png = ImageIO.getImageWritersByFormatName("png").next();
        try (ImageOutputStream out = ImageIO.createImageOutputStream(file)) {
            ImageWriteParam param = png.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(0.75f);   // less deflate than the default: quicker, larger
            png.setOutput(out);
            png.write(null, new IIOImage(image, null, null), param);
        } catch (IOException e) {
            throw new RuntimeException("Failed to write PNG: " + file.getAbsolutePath(), e);
        } finally {
            png.dispose();
        }
    }

    public static void write(BufferedImage image, String outputDir, String filename) {
        File file = new File(outputDir, filename);
        try {
            ImageIO.write(image, "PNG", file);
            LOGGER.info("[Harness] Wrote " + filename + " (" + file.length() + " bytes) to " + file.getAbsolutePath());
        } catch (IOException e) {
            throw new RuntimeException("Failed to write PNG: " + file.getAbsolutePath(), e);
        }
    }
}
