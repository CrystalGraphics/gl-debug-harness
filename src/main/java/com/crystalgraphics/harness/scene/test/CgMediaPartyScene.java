package com.crystalgraphics.harness.scene.test;

import com.crystalgraphics.gpu.resource.CgTexture2D;
import com.crystalgraphics.harness.FrameInfo;
import com.crystalgraphics.harness.config.HarnessContext;
import com.crystalgraphics.harness.InteractiveSceneLifecycle;
import com.crystalgraphics.harness.capture.HarnessCapture;
import com.crystalgraphics.platform.PlatformServiceHarness;
import com.crystalgraphics.harness.tool.DeviceErrors;
import com.crystalgraphics.harness.util.HarnessTarget;
import com.crystalgraphics.job.CgJob;
import com.crystalgraphics.job.CgJobLoop;
import com.crystalgraphics.media.CgMediaRef;
import com.crystalgraphics.media.CgMediaTrust;
import com.crystalgraphics.media.party.CgMediaConfig;
import com.crystalgraphics.media.party.CgPartyView;
import com.crystalgraphics.media.party.CgScreenSpec;
import com.crystalgraphics.media.party.CgWatchParties;
import com.crystalgraphics.media.party.CgWatchParty;
import com.crystalgraphics.net.object.CgNetTestRig;
import com.crystalgraphics.render.scene.CgScene;
import com.crystalgraphics.render.host.CgStageHost;
import com.crystalgraphics.render.view.CgView;
import com.crystalgraphics.storage.config.CgInMemoryConfigStorage;
import org.joml.Matrix4f;

import java.util.List;

/**
 * Ten watch party screens and a player who can see them all: only the nearest four load, one of them still asking to
 * be let at a web site. Prints {@code [media-party] PASS} or {@code FAIL} and writes {@code media-party.png}; run it on
 * {@code gl} and {@code vulkan}.
 */
public class CgMediaPartyScene implements InteractiveSceneLifecycle {

    private static final int W = 640, H = 360, BG = 0xFF14141A;
    private static final int GIVE_UP = 900;
    private static final String FILM = "harness:media/h264-aac.mp4";

    private CgNetTestRig rig;
    private CgView view;
    private boolean running = true;
    private int frames, settled;

    @Override
    public void init(HarnessContext ctx) {
        view = CgView.of(CgScene.client());
    }

    /* The server and its parties, made once the loading screen is gone: a rig's start ends the session it loads in */
    private void start() {
        CgMediaTrust.storage(new CgInMemoryConfigStorage());
        CgMediaConfig.use(CgMediaConfig.DEFAULTS);
        CgWatchParty.install();
        rig = CgNetTestRig.of(1);
        rig.client(0).moveTo(0, 0, 0);
        CgScreenSpec screen = CgScreenSpec.wall(CgScreenSpec.Facing.SOUTH, 3.2f, 1.8f).at(0, 0, 0);
        // Four in front, the nearest; six far behind them
        double[][] at = {{-1.8, 1.1, -5}, {1.8, 1.1, -5}, {-1.8, -1.1, -5}, {1.8, -1.1, -5},
                {-9, 4, -20}, {-3, 4, -20}, {3, 4, -20}, {9, 4, -20}, {-6, -4, -24}, {6, -4, -24}};
        for (int i = 0; i < at.length; i++) {
            CgWatchParty party = CgWatchParty.create(rig.at(at[i][0], at[i][1], at[i][2])).screen(screen).spawn();
            if (i == 3) {
                party.play(CgMediaRef.web("https://videos.example.com/film.mp4"));
                continue;
            }
            party.play(CgMediaRef.asset(FILM));
            for (int again = 0; again < 20; again++) party.queue(CgMediaRef.asset(FILM));
        }
    }

    /* A frame a call: pipelines are built between frames */
    @Override
    public void render(HarnessContext ctx, FrameInfo frame) {
        if (!running) return;
        if (rig == null) start();
        Matrix4f projection = new Matrix4f().perspective((float) Math.toRadians(60), (float) W / H, 0.1f, 100f);
        rig.tick(1);
        CgJob.drain();
        CgJobLoop.current().drain();
        CgWatchParty.clientTick();
        HarnessTarget host = HarnessTarget.create(W, H, true);
        host.bind();
        host.clear(0f, 0f, 0f, 1f);
        CgStageHost.frame(CgStageHost.WORLD_OPAQUE).set(0f, W, H, host.external()).camera()
                .set(0, 0, 0, new Matrix4f(), projection);
        HarnessWorld.fireCallbacks();
        host.unbind();
        host.delete();
        CgScene.client().environment().set(CgView.main().environment());
        view.camera().set(0, 0, 0, new Matrix4f(), projection);
        CgTexture2D picture = view.renderPicture(W, H, BG);

        int playing = 0, asking = 0, idle = 0;
        List<CgPartyView> views = CgWatchParties.views();
        for (CgPartyView party : views) {
            if (party.media() != null && party.media().currentTime() > 0.2) playing++;
            else if (party.status() == CgPartyView.Status.ASKING) asking++;
            else if (party.status() == CgPartyView.Status.IDLE) idle++;
        }
        boolean there = playing == 3 && asking == 1 && idle == 6;
        // A few frames more, so the picture shows what was counted
        if (there) settled++;
        if (settled < 10 && ++frames < GIVE_UP) return;
        HarnessCapture.texture(picture, 0, ctx.getOutputDir(), "media-party.png");
        if (DeviceErrors.checkAndLog("media-party") || PlatformServiceHarness.validationErrors() > 0) {
            finish("device errors, logged above");
        } else {
            finish(there ? null : views.size() + " screens: " + playing + " playing, " + asking + " asking, " + idle + " idle");
        }
    }

    private void finish(String wrong) {
        running = false;
        System.out.println(wrong == null ? "[media-party] PASS: the nearest four of ten screens loaded"
                : "[media-party] FAIL: " + wrong);
    }

    @Override
    public boolean uses3DCamera() {
        return false;
    }

    @Override
    public boolean shouldShutdownOnComplete() {
        return true;
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public void dispose() {
        if (view != null) view.releasePicture();
        if (rig != null) rig.close();
        CgMediaConfig.use(null);
    }
}
