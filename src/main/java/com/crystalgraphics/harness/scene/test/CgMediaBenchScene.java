package com.crystalgraphics.harness.scene.test;

import com.crystalgraphics.harness.FrameInfo;
import com.crystalgraphics.harness.InteractiveSceneLifecycle;
import com.crystalgraphics.harness.config.HarnessContext;
import com.crystalgraphics.media.CgMedia;
import com.crystalgraphics.media.CgMediaPlayer;
import com.crystalgraphics.render.CgRenderer;
import com.crystalgraphics.render.graph.CgRecording;

import java.io.File;
import java.lang.management.BufferPoolMXBean;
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
 * --mode=media-bench ... -Dcrystalgraphics.harness.media.subtitles=true   // the first text track shown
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
    private static final boolean SUBTITLES = Boolean.getBoolean("crystalgraphics.harness.media.subtitles");
    private final List<Long> seeks = new ArrayList<>();
    private long seekStarted;
    private int frames, measured;
    private long allocated, droppedBefore;
    private final com.sun.management.OperatingSystemMXBean system =
            (com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
    private long opened, firstPicture, cpuFrom, wallFrom;

    @Override
    public void init(HarnessContext ctx) {
        CgMedia.warm(); // as the workbench does: FFmpeg and the shared video device are made once a run
    }

    /** At the first frame, not {@link #init}: that runs behind the loading screen, which the first picture would count. */
    private void open() {
        String file = new File(System.getProperty("crystalgraphics.harness.media.file",
                "harness-output/media-bench/1080p60.mp4")).getAbsolutePath();
        opened = System.nanoTime();
        for (int i = 0; i < PLAYERS; i++) {
            players.add(CgMedia.open(file).muted(true).loop(true).play());
        }
    }

    @Override
    public void render(HarnessContext ctx, FrameInfo frame) {
        if (opened == 0) open();
        if (SEEKS) seek(frame);
        if (SUBTITLES) {
            for (CgMediaPlayer player : players) {
                if (player.textTrack() < 0 && !player.textTracks().isEmpty()) player.textTrack(0);
            }
        }
        long bytes = threads.getCurrentThreadAllocatedBytes(), start = System.nanoTime();
        CgRecording recording = new CgRecording();
        boolean picture = false;
        for (int i = 0; i < players.size(); i++) picture |= players.get(i).frame(recording) != null;
        CgRenderer.executeNow(recording);
        if (picture && firstPicture == 0) firstPicture = System.nanoTime() - opened;
        long took = System.nanoTime() - start;
        bytes = threads.getCurrentThreadAllocatedBytes() - bytes;
        if (++frames < WARMUP) {
            droppedBefore = dropped();
            // Every thread's: software decoding is none of the drawing thread's time
            cpuFrom = system.getProcessCpuTime();
            wallFrom = System.nanoTime();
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
        if (!players.isEmpty()) {
            CgMediaPlayer first = players.get(0);
            System.out.printf("[media-bench] first player at %.1f of %.1fs, paused=%b texts=%d shown=%d%n", first.currentTime(),
                    first.duration(), first.paused(), first.textTracks().size(), first.textTrack());
            StringBuilder at = new StringBuilder("[media-bench] each at");
            for (CgMediaPlayer p : players) at.append(String.format(" %.1f %s", p.currentTime(), p.readyState()));
            System.out.println(at);
        }
        if (measured > 0) {
            System.out.printf("[media-bench] players=%d frames=%d median=%.3fms p95=%.3fms allocated/frame=%d B "
                            + "dropped=%d size=%dx%d%n", PLAYERS, measured, sorted[measured / 2] / 1e6,
                    sorted[measured * 95 / 100] / 1e6, allocated / measured, dropped() - droppedBefore,
                    players.isEmpty() ? 0 : players.get(0).videoWidth(),
                    players.isEmpty() ? 0 : players.get(0).videoHeight());
        }
        if (measured > 0) {
            System.out.printf("[media-bench] cpu=%.1f ms/s first-picture=%.0fms gpu-decoded=%b%n",
                    (system.getProcessCpuTime() - cpuFrom) * 1e3 / (System.nanoTime() - wallFrom), firstPicture / 1e6,
                    !players.isEmpty() && players.get(0).hardwareDecoding());
        }
        if (!seeks.isEmpty()) {
            Long[] sorted2 = seeks.toArray(new Long[0]);
            Arrays.sort(sorted2);
            System.out.printf("[media-bench] seeks=%d median=%.0fms worst=%.0fms%n", sorted2.length,
                    sorted2[sorted2.length / 2] / 1e6, sorted2[sorted2.length - 1] / 1e6);
        }
        System.gc();
        long direct = ManagementFactory.getPlatformMXBeans(BufferPoolMXBean.class).stream()
                .filter(pool -> pool.getName().equals("direct")).mapToLong(BufferPoolMXBean::getMemoryUsed).sum();
        System.out.printf("[media-bench] heap=%d MB direct=%d MB%n",
                ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed() >> 20, direct >> 20);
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
