package com.crystalgraphics.harness.scene.test;

import com.crystalgraphics.harness.FrameInfo;
import com.crystalgraphics.harness.InteractiveSceneLifecycle;
import com.crystalgraphics.harness.config.HarnessContext;
import com.crystalgraphics.media.CgMedia;
import com.crystalgraphics.media.CgMediaPlayer;
import com.crystalgraphics.render.CgRenderer;
import com.crystalgraphics.render.graph.CgRecording;

import java.io.File;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * What playing video costs the thread that draws: looping players, each frame's {@code frame()} and its pass timed, the
 * bytes that thread allocated, and the pictures dropped.
 *
 * <pre>{@code
 * --mode=media-bench --seconds=20 -Dcrystalgraphics.harness.media.file=<video> -Dcrystalgraphics.harness.media.players=10
 * }</pre>
 */
public class CgMediaBenchScene implements InteractiveSceneLifecycle {

    private static final int PLAYERS = Integer.getInteger("crystalgraphics.harness.media.players", 1); // 0: the empty pass alone
    private static final int WARMUP = 240;

    private final com.sun.management.ThreadMXBean threads =
            (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    private final List<CgMediaPlayer> players = new ArrayList<>();
    private final long[] nanos = new long[1 << 14];
    private static final boolean SEEKS = Boolean.getBoolean("crystalgraphics.harness.media.seeks");
    private final List<Long> seeks = new ArrayList<>();
    private long seekStarted;
    private int frames, measured;
    private long allocated, droppedBefore;

    @Override
    public void init(HarnessContext ctx) {
        String file = new File(System.getProperty("crystalgraphics.harness.media.file",
                "harness-output/media-bench/1080p60.mp4")).getAbsolutePath();
        for (int i = 0; i < PLAYERS; i++) {
            players.add(CgMedia.open(file).muted(true).loop(true).play());
        }
    }

    @Override
    public void render(HarnessContext ctx, FrameInfo frame) {
        if (SEEKS) seek(frame);
        long bytes = threads.getCurrentThreadAllocatedBytes(), start = System.nanoTime();
        CgRecording recording = new CgRecording();
        for (int i = 0; i < players.size(); i++) players.get(i).frame(recording);
        CgRenderer.executeNow(recording);
        long took = System.nanoTime() - start;
        bytes = threads.getCurrentThreadAllocatedBytes() - bytes;
        if (++frames < WARMUP) {
            droppedBefore = dropped();
        } else if (measured < nanos.length) {
            nanos[measured++] = took;
            allocated += bytes;
        }
    }

    /** Every second a seek somewhere else in the first player, timed until its picture is ready. */
    private void seek(FrameInfo frame) {
        CgMediaPlayer player = players.get(0);
        if (seekStarted != 0 && !player.seeking()) {
            seeks.add(System.nanoTime() - seekStarted);
            seekStarted = 0;
        }
        if (seekStarted == 0 && frame.getFrameNumber() % 120 == 0 && player.duration() > 0) {
            // A different place each time, mid-way between keyframes as often as not
            player.seek(player.duration() * (seeks.size() * 37 % 100) / 100.0);
            seekStarted = System.nanoTime();
        }
    }

    private long dropped() {
        long sum = 0;
        for (CgMediaPlayer player : players) sum += player.droppedFrames();
        return sum;
    }

    @Override
    public void dispose() {
        long[] sorted = Arrays.copyOf(nanos, measured);
        Arrays.sort(sorted);
        for (CgMediaPlayer player : players) {
            if (player.error() != null) System.out.println("[media-bench] " + player.error().message());
        }
        if (measured > 0) {
            System.out.printf("[media-bench] players=%d frames=%d median=%.3fms p95=%.3fms allocated/frame=%d B "
                            + "dropped=%d size=%dx%d%n", PLAYERS, measured, sorted[measured / 2] / 1e6,
                    sorted[measured * 95 / 100] / 1e6, allocated / measured, dropped() - droppedBefore,
                    players.isEmpty() ? 0 : players.get(0).videoWidth(),
                    players.isEmpty() ? 0 : players.get(0).videoHeight());
        }
        if (!seeks.isEmpty()) {
            Long[] sorted2 = seeks.toArray(new Long[0]);
            Arrays.sort(sorted2);
            System.out.printf("[media-bench] seeks=%d median=%.0fms worst=%.0fms%n", sorted2.length,
                    sorted2[sorted2.length / 2] / 1e6, sorted2[sorted2.length - 1] / 1e6);
        }
        players.forEach(CgMediaPlayer::release);
    }

    @Override
    public boolean isRunning() {
        return true;
    }

    @Override
    public boolean uses3DCamera() {
        return false;
    }

    @Override
    public boolean shouldShutdownOnComplete() {
        return false;
    }
}
