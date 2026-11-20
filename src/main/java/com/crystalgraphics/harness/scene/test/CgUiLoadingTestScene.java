package com.crystalgraphics.harness.scene.test;

import com.crystalgraphics.harness.FrameInfo;
import com.crystalgraphics.harness.InteractiveSceneLifecycle;
import com.crystalgraphics.harness.config.HarnessContext;
import com.crystalgraphics.loading.view.CgLogoLoadingView;
import com.crystalgraphics.render.stage.CgRenderStage;

/**
 * The engine's loading view held on screen, three fifths loaded: its backdrop, lockup, glow and bar drawn by the canvas
 * outside any stage ({@code CgCanvas.beginNow}), as the loading screen draws. P4.1's UI10 check of the view's move onto
 * the canvas (steps/UI10.md).
 */
public class CgUiLoadingTestScene implements InteractiveSceneLifecycle {

    private final CgLogoLoadingView view = new CgLogoLoadingView();
    private CgRenderStage.Registration hud;

    @Override
    public void init(HarnessContext ctx) {
        view.warm(ctx.getScreenWidth(), ctx.getScreenHeight());
        // Drawn now, over the current target the stage fires into: the world the scene drew under it
        hud = CgRenderStage.HUD.register(0, frame -> {
            if (view.ready()) view.draw(frame.width(), frame.height(), 0.6f, 1f, 0f, null);
        });
    }

    @Override
    public void render(HarnessContext ctx, FrameInfo frame) {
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
        return false;
    }

    @Override
    public void dispose() {
        if (hud != null) hud.close();
    }
}
