package com.crystalgraphics.harness.scene.test;

import com.crystalgraphics.api.material.CgMaterial;
import com.crystalgraphics.api.material.CgMaterialInstance;
import com.crystalgraphics.api.mesh.CgMeshShapes;
import com.crystalgraphics.gpu.resource.CgTexture2D;
import com.crystalgraphics.harness.FrameInfo;
import com.crystalgraphics.harness.InteractiveSceneLifecycle;
import com.crystalgraphics.harness.capture.HarnessCapture;
import com.crystalgraphics.harness.config.HarnessContext;
import com.crystalgraphics.harness.tool.DeviceErrors;
import com.crystalgraphics.harness.util.HarnessTarget;
import com.crystalgraphics.render.host.CgStageHost;
import com.crystalgraphics.job.CgJobLoop;
import com.crystalgraphics.media.CgMedia;
import com.crystalgraphics.media.CgMediaPlayer;
import com.crystalgraphics.media.CgMediaScreen;
import com.crystalgraphics.platform.PlatformServiceHarness;
import com.crystalgraphics.render.scene.CgScene;
import com.crystalgraphics.render.view.CgView;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

/**
 * One player on two things in the world: a screen to the left, and a quad turned to face the camera to the right, small
 * enough to be drawn from the picture's mips. Prints {@code [media-screen] PASS} or {@code FAIL}; run it on {@code gl}
 * and {@code vulkan}.
 */
public class CgMediaScreenScene implements InteractiveSceneLifecycle {

    private static final int W = 320, H = 180, BG = 0xFF14141A;
    /* The columns each quad's middle lands in */
    private static final int SCREEN_AT = 105, BILLBOARD_AT = 215;

    private final CgScene world = new CgScene();
    private final CgView view = CgView.of(world);
    private static final int GIVE_UP = 600;

    private boolean running = true;
    private int frames;
    private CgMediaPlayer player;
    private CgMediaScreen screen;
    private CgMaterialInstance wall, billboard;

    @Override
    public void init(HarnessContext ctx) {
        wall = CgMaterial.load("assets/harness/shader/media_screen_lit.shader").instance();
        billboard = CgMaterial.load("assets/harness/shader/media_screen.shader").instance();
        player = CgMedia.open("harness:media/h264-aac.mp4");
        player.muted(true).loop(true).play();
        screen = CgMediaScreen.of(player).show(wall, "_MainTex").show(billboard, "_MainTex");
        world.mesh(CgMeshShapes.quad(), wall).at(-1.4, 0, -4).scale(2.4f, 1.6f, 1).spawn();
        world.mesh(CgMeshShapes.quad(), billboard).at(1.4, 0, -4).rotation(new Quaternionf().rotationY((float) -Math.atan2(1.4, 4)))
                .scale(1.2f, 0.8f, 1).spawn();
    }

    /* A frame a call: pipelines are built between frames */
    @Override
    public void render(HarnessContext ctx, FrameInfo frame) {
        if (!running) return;
        Matrix4f projection = new Matrix4f().perspective((float) Math.toRadians(60), (float) W / H, 0.1f, 100f);
        CgJobLoop.current().drain();
        // A host frame stands before the view draws, as a game's does: the screen's PREPARE runs with it
        HarnessTarget host = HarnessTarget.create(W, H, true);
        host.bind();
        host.clear(0f, 0f, 0f, 1f);
        CgStageHost.frame(CgStageHost.WORLD_OPAQUE).set(0f, W, H, host.external()).camera()
                .set(0, 0, 0, new Matrix4f(), projection);
        HarnessWorld.fireCallbacks();
        host.unbind();
        host.delete();
        world.environment().set(CgView.main().environment());
        world.tick(1.0 / 60.0);
        view.camera().set(0, 0, 0, new Matrix4f(), projection);
        CgTexture2D picture = view.renderPicture(W, H, BG);
        BufferedImage shot = null;
        if (player.currentTime() > 0.3) {
            try {
                HarnessCapture.texture(picture, 0, ctx.getOutputDir(), "media-screen.png");
                shot = ImageIO.read(new File(ctx.getOutputDir(), "media-screen.png"));
            } catch (IOException e) {
                finish("the capture could not be read: " + e);
                return;
            }
        }
        boolean drawn = shot != null && lit(shot, SCREEN_AT) && lit(shot, BILLBOARD_AT);
        if (!drawn && ++frames < GIVE_UP) return;
        if (DeviceErrors.checkAndLog("media-screen") || PlatformServiceHarness.validationErrors() > 0) {
            finish("device errors, logged above");
        } else if (shot == null) {
            finish("the film never played: " + player.error());
        } else if (!lit(shot, SCREEN_AT)) {
            finish("the screen shows nothing");
        } else {
            finish(drawn ? null : "the billboard shows nothing");
        }
    }

    private void finish(String wrong) {
        running = false;
        System.out.println(wrong == null ? "[media-screen] PASS: one film on a screen and a billboard"
                : "[media-screen] FAIL: " + wrong);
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

    /* Whether anything but the background is drawn in the row through the middle, around column x */
    private static boolean lit(BufferedImage shot, int x) {
        int found = 0;
        for (int at = x - 20; at <= x + 20; at++) {
            int rgb = shot.getRGB(at, H / 2);
            if ((rgb & 0xFF0000) > 0x280000 || (rgb & 0xFF00) > 0x2800 || (rgb & 0xFF) > 0x30) found++;
        }
        return found > 10;
    }

    @Override
    public void dispose() {
        if (screen != null) screen.close();
        if (player != null) player.release();
        view.releasePicture();
        if (wall != null) wall.delete();
        if (billboard != null) billboard.delete();
    }
}
