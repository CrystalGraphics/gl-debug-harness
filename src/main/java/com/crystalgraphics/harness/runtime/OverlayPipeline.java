package com.crystalgraphics.harness.runtime;

import com.crystalgraphics.render.host.CgStageHost;
import com.crystalgraphics.harness.camera.HUDRenderer;
import com.crystalgraphics.harness.config.HarnessContext;
import com.crystalgraphics.render.stage.CgRenderStage;

import java.util.logging.Logger;

/**
 * The harness's GUI stages: its HUD text on {@link CgRenderStage#HUD}, fired as a game's host fires it, after the scene
 * pass and the post-scene GL reset, when the scene has a 3D camera; then {@link CgRenderStage#SCREEN} while a screen is
 * up. The text draws at {@link #HUD_ORDER} unless F1 hid it,
 * then anything else drawing over the HUD: the engine's subtitles, CrystalGUI's pinned windows. It sizes itself
 * from the window each frame.
 */
public final class OverlayPipeline {

    private static final Logger LOGGER = Logger.getLogger(OverlayPipeline.class.getName());

    /** Where the HUD text draws on {@link CgRenderStage#HUD}: under the engine's subtitles. */
    public static final int HUD_ORDER = 0;

    private final HUDRenderer hudRenderer;
    private CgRenderStage.Registration hudStage;
    /** The context of the firing under way, for the HUD text. */
    private HarnessContext firing;

    /**
     * Creates the overlay pipeline owning the given HUD renderer.
     *
     * <p>The pipeline takes ownership of both renderer instances — callers
     * should not init, render, resize, or delete them directly after passing
     * them to this constructor.</p>
     *
     * @param hudRenderer   the HUD overlay renderer (must not be null)
     */
    public OverlayPipeline(HUDRenderer hudRenderer) {
        if (hudRenderer == null) {
            throw new IllegalArgumentException("hudRenderer must not be null");
        }
        this.hudRenderer = hudRenderer;
    }

    /**
     * Initializes all overlay renderers' GL resources.
     *
     * <p>Must be called once with a valid GL context before any rendering.
     * Delegates to each renderer's init method in dependency order.</p>
     */
    public void init(HarnessContext ctx) {
        initHud(ctx);
    }

    /** The HUD text's half of {@link #init}: its place on the HUD stage. */
    public void initHud(HarnessContext ctx) {
        hudStage = CgRenderStage.HUD.register(HUD_ORDER, frame -> {
            if (!hudHidden) hudRenderer.render(frame.canvas(), firing);
        });
    }

    /**
     * Fires the GUI stages over the frame's target as a game's host fires them: {@link CgRenderStage#HUD} when the scene
     * has a 3D camera, then {@link CgRenderStage#SCREEN} when a screen is up -- a 2D scene, which is one, or the desktop
     * over a 3D scene. Their pipelines declare their own state. The harness's GUI is unscaled.
     */
    public void renderOverlays(HarnessContext ctx, boolean uses3DCamera, boolean screenUp) {
        firing = ctx;
        if (uses3DCamera) {
            CgStageHost.fireOverlay(CgRenderStage.HUD, ctx.getScreenWidth(), ctx.getScreenHeight(), 1f, ctx.getTarget());
        }
        if (screenUp) {
            CgStageHost.fireOverlay(CgRenderStage.SCREEN, ctx.getScreenWidth(), ctx.getScreenHeight(), 1f, ctx.getTarget());
        }
    }

    private boolean hudHidden;

    /** F1: the harness's HUD text hidden or shown again; the stage still fires, so the engine's subtitles stay. */
    public void toggleHud() {
        hudHidden = !hudHidden;
    }


    /** Releases the HUD's stage and its renderer: at the runner's shutdown. */
    public void delete() {
        if (hudStage != null) hudStage.close();
        hudRenderer.delete();
        LOGGER.info("[OverlayPipeline] All overlay renderers deleted.");
    }

    /**
     * Returns the HUD renderer owned by this pipeline.
     *
     * <p><b>Internal use only</b> — exposed for the orchestrator and
     * resize handler during the migration period. External code should
     * interact with the pipeline, not individual renderers.</p>
     *
     * @return the HUD renderer
     */
    HUDRenderer getHudRenderer() {
        return hudRenderer;
    }


    @Override
    public String toString() {
        return "OverlayPipeline[hud=" + hudRenderer + "]";
    }
}
