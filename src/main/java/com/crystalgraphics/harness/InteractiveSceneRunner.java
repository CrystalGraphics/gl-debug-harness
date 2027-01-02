package com.crystalgraphics.harness;

import com.crystalgraphics.render.scene.renderer.CgSceneRenderer;
import com.crystalgraphics.render.post.aa.CgTemporalAA;
import com.crystalgraphics.render.post.upscale.CgAntiAliasing;
import com.crystalgraphics.render.scene.renderer.feature.ao.CgAmbientOcclusion;
import com.crystalgraphics.settings.CgGraphicsSettings;
import com.crystalgraphics.settings.CgQuality;
import com.crystalgraphics.settings.CgSetting;
import com.crystalgraphics.render.view.CgView;
import com.crystalgraphics.render.scene.CgScene;
import com.crystalgraphics.render.CgFrameClock;
import com.crystalgraphics.lifecycle.CgEngineLifecycle;
import com.crystalgraphics.lifecycle.CgGraphicsLifecycle;
import com.crystalgraphics.loading.CgLoadingScreen;
import com.crystalgraphics.loading.task.CgLoadPlan;
import com.crystalgraphics.platform.input.CgInput;
import com.crystalgraphics.mc.render.CgHostPictures;
import com.crystalgraphics.platform.rhi.CgDeviceSection;
import com.crystalgraphics.platform.PlatformServiceHarness;
import com.crystalgraphics.trace.CgTrace;
import com.crystalgraphics.util.io.CgIO;
import com.crystalgraphics.util.trace.CgChannels;
import com.crystalgraphics.harness.trace.TraceDump;
import com.crystalgraphics.platform.input.CgSystemInput;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

import com.crystalgraphics.harness.camera.Camera3D;
import com.crystalgraphics.harness.camera.FloorRenderer;
import com.crystalgraphics.harness.camera.HUDRenderer;
import com.crystalgraphics.harness.camera.HarnessCameraShake;
import com.crystalgraphics.render.post.CgPost;
import com.crystalgraphics.render.post.debug.CgPostDebug;
import com.crystalgraphics.variable.CgVar;
import com.crystalgraphics.render.post.settings.CgPostSettings;
import com.crystalgraphics.harness.capture.ArtifactService;
import com.crystalgraphics.harness.capture.CaptureCallback;
import com.crystalgraphics.harness.capture.HarnessCapture;
import com.crystalgraphics.harness.config.HarnessContext;
import com.crystalgraphics.harness.config.OutputSettings;
import com.crystalgraphics.harness.config.RuntimeServices;
import com.crystalgraphics.harness.config.ViewportState;
import com.crystalgraphics.harness.config.WorldSettings;
import com.crystalgraphics.harness.debug.HarnessDebugTools;
import com.crystalgraphics.harness.runtime.FrameClock;
import com.crystalgraphics.harness.runtime.InputPauseHandler;
import com.crystalgraphics.platform.input.CgInputStage;
import com.crystalgraphics.harness.runtime.MainTarget;
import com.crystalgraphics.harness.runtime.MotionProbe;
import com.crystalgraphics.harness.runtime.OverlayCaptureOrchestrator;
import com.crystalgraphics.harness.runtime.OverlayPipeline;
import com.crystalgraphics.harness.runtime.RenderDoc;
import com.crystalgraphics.harness.runtime.ResizeHandler;
import com.crystalgraphics.harness.runtime.HarnessEnvironment;
import com.crystalgraphics.harness.runtime.WorldPassCoordinator;
import com.crystalgraphics.harness.scheduler.TaskScheduler;
import com.crystalgraphics.harness.util.HarnessProjectionUtil;
import com.crystalgraphics.harness.ui.HarnessUi;
import com.crystalgraphics.mc.CgAssetReloader;
import com.crystalgraphics.platform.input.CgKeyCodes;
import com.crystalgraphics.harness.runtime.FrameBench;
import com.crystalgraphics.harness.runtime.HarnessWindow;
import com.crystalgui.lifecycle.CgUiStart;
import com.crystalgui.style.theme.UiThemeManager;

import org.joml.Matrix4f;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.logging.Logger;
import java.util.stream.Stream;

/**
 * Drives the render loop for interactive scene implementations.
 *
 * <p>Drives scenes through the unified {@link InteractiveSceneLifecycle}
 * contract.</p>
 *
 * <p>This runner composes focused runtime service collaborators, each owning
 * a single concern:</p>
 * <ul>
 *   <li>{@link FrameClock} — frame timing (delta, elapsed, frame number)</li>
 *   <li>{@link InputPauseHandler} — keyboard pause toggle and mouse grab</li>
 *   <li>{@link ResizeHandler} — display resize detection and propagation</li>
 *   <li>{@link OverlayCaptureOrchestrator} — overlay rendering and capture callbacks</li>
 * </ul>
 *
 * <p>The runner itself remains a slim sequencer that calls these services
 * in the correct order each frame. It wraps the scene's lifecycle methods
 * (init → render → dispose) and provides the debug tools for LLM-driven
 * validation.</p>
 *
 * <p><b>Frame ordering contract</b> (preserved exactly):</p>
 * <ol>
 *   <li>Frame clock tick (timing)</li>
 *   <li>Resize check and propagation</li>
 *   <li>Input: poll keyboard for pause toggle</li>
 *   <li>Camera update (skipped when paused)</li>
 *   <li>Task scheduler tick</li>
 *   <li>World pass GL state setup (depth ON, blend OFF)</li>
 *   <li>Clear framebuffer (sky color from resolved {@link WorldSettings})</li>
 *   <li>Floor rendering (if uses3DCamera)</li>
 *   <li>Scene pass GL state setup</li>
 *   <li>Scene content: {@code scene.render()}</li>
 *   <li>Post-scene GL state reset → HUD → capture callback</li>
 *   <li>Buffer swap + frame sync</li>
 * </ol>
 *
 * <p>Supports a pause mode toggled by ESCAPE or T keys. When paused:
 * the mouse cursor is unlocked, camera updates are disabled, and a
 * semi-transparent overlay is rendered at the bottom of the screen.
 * Pressing ESCAPE or T again resumes normal operation.</p>
 *
 * <p>For non-interactive scenes, this class is not used;
 * the existing single-shot execution path in FontDebugHarnessMain handles them.</p>
 */
public final class InteractiveSceneRunner implements CaptureCallback {

    private static final Logger LOGGER = Logger.getLogger(InteractiveSceneRunner.class.getName());

    /**
     * The frame limiter, and {@code -Dcrystalgraphics.harness.fps=0} takes it off.
     *
     * <p>{@link Display#sync} sleeps to hold a rate, and it holds it from BELOW — its sleep granularity
     * means a 120 target settles at about 117, which reads as a ceiling the engine imposed. It is not:
     * uncapped, a scene runs as fast as it can, which is what a headroom measurement wants. Capped is
     * the right default for a human at the keyboard, since a UI scene otherwise spins a core to draw a
     * picture nobody asked to be redrawn.</p>
     */
    private static final int TARGET_FPS = Integer.getInteger("crystalgraphics.harness.fps", 120);

    /**
     * The rate of a window nobody is at: a left-open one at the full rate costs most of a core. Never while loading: a
     * load task's render part runs a slice a frame, so a quarter of the frames is a screen several times as long.
     */
    private static final int IDLE_FPS = 30;

    /** A run that measures or captures keeps its rate, focused or not: timed, profiled, benched, captured, or paced by hand. */
    private static final boolean KEEPS_RATE = Stream.of("fps", "captureAt", "profile", "bench")
            .anyMatch(name -> System.getProperty("crystalgraphics.harness." + name) != null);

    private static int frameRate() {
        return KEEPS_RATE || HarnessDeadline.isArmed() || HarnessWindow.isFocused()
                || CgLoadingScreen.shown() || CgLoadPlan.get().busy() ? TARGET_FPS : IDLE_FPS;
    }

    /** Frames discarded before {@code -Dcrystalgraphics.harness.profile} starts counting: the first
     * few carry every lazy allocation and every shader variant's first compile, which is a scene's
     * startup cost rather than its frame cost. {@code .profile.warmup=<frames>} for a scene that keeps
     * loading longer -- the desktop generates glyphs and starts the language stack for seconds. */
    private static final int PROFILE_WARMUP_FRAMES = Integer.getInteger("crystalgraphics.harness.profile.warmup", 30);
    /** {@code .profile.keepOpen=true}: write the report and keep the scene running, for a profile someone pilots. */
    private static final boolean PROFILE_KEEP_OPEN = Boolean.getBoolean("crystalgraphics.harness.profile.keepOpen");
    /**
     * {@code .profile.splitAt=<marker>}: two more reports beside the profile, {@code -before} and {@code -after} the
     * frame holding that marker's first appearance: a scene's two phases from one run ({@code vfx.blast}).
     */
    private static final String PROFILE_SPLIT_AT = System.getProperty("crystalgraphics.harness.profile.splitAt");

    /** The swap blocks when the GPU is behind, and the sync sleeps to hold the rate: waits, not work. */
    private static final int SWAP = CgTrace.waitName("frame.swap");    private static final int SYNC = CgTrace.waitName("frame.sync");

    /** Zones a profiled frame may hold, per thread: the ring is sized so no profiled frame loses its own. */
    private static final int PROFILE_ZONES_PER_FRAME =
            Integer.getInteger("crystalgraphics.harness.profile.zonesPerFrame", 16_384);
    /** {@code -Dcrystalgraphics.harness.hitchDumpMs=<ms>}: a profile of the frames before each frame slower than it. */
    private static final long HITCH_DUMP_MS = Long.getLong("crystalgraphics.harness.hitchDumpMs", 0L);
    /** The frames a hitch's profile covers, the hitch last; and the most a run writes. */
    private static final int HITCH_FRAMES = 240, HITCH_DUMPS = 5;
    private int hitchDumps;
    private long hitchAt;
    /** {@code -Dcrystalgraphics.harness.captureAt=<frame>}: photograph that frame and stop -- an unattended
     * picture of any interactive scene. Pair with {@code fixedDelta} for one that repeats run to run. Live input
     * is ignored meanwhile: a pointer crossing the window would otherwise grab it and turn the camera. */
    private static final int CAPTURE_AT = Integer.getInteger("crystalgraphics.harness.captureAt", 0);
    /** {@code -Dcrystalgraphics.harness.reloadAt=<frame>}: Ctrl+R's reload at that frame, unattended. With
     * {@code .reloadStage=<dir>}, that directory's files are first copied over the first override root
     * ({@code crystalgraphics.resourceOverrideDirs}): an edit saved, then reloaded. */
    private static final int RELOAD_AT = Integer.getInteger("crystalgraphics.harness.reloadAt", 0);
    /**
     * {@code -Dcrystalgraphics.harness.keyAt=<frame>:<key>[,<frame>:<key>...]}: presses that key ({@code CgKeyCodes}'s
     * name less {@code KEY_}) at that frame, as the window would: a binding tried unattended, or profiled either side.
     */
    private static final String KEY_AT = System.getProperty("crystalgraphics.harness.keyAt");
    /** {@code -Dcrystalgraphics.harness.renderDocAt=<frame>[,<frame>...]}: a RenderDoc capture of each, under {@code --renderdoc}. */
    private static final String RENDERDOC_AT = System.getProperty("crystalgraphics.harness.renderDocAt");
    /** {@code -Dcrystalgraphics.harness.resizeAt=<frame>:<width>x<height>}: resizes the window at that frame. */
    private static final String RESIZE_AT = System.getProperty("crystalgraphics.harness.resizeAt");
    /** {@code -Dcrystalgraphics.harness.camera=<x>,<y>,<z>,<yaw>,<pitch>}: the camera after the scene placed it, as the
     * HUD's Pos and Rot read: a capture from where a human was looking. */
    private static final String CAMERA = System.getProperty("crystalgraphics.harness.camera");
    /** {@code -Dcrystalgraphics.harness.cameraDrift=<dx>,<dy>,<dz>,<dyaw>,<dpitch>}: added to the camera every frame, a
     * steady strafe or pan an unattended run repeats (motion under temporal anti-aliasing). */
    private static final String CAMERA_DRIFT = System.getProperty("crystalgraphics.harness.cameraDrift");
    /** {@code -Dcrystalgraphics.harness.screenPercentage=<n>}: the main view's screen percentage every frame, for scenes
     * with no key of their own for it. */
    private static final String SCREEN_PERCENTAGE = System.getProperty("crystalgraphics.harness.screenPercentage");
    /** {@code -Dcrystalgraphics.harness.antiAliasingQuality=<LOW|MEDIUM|HIGH|ULTRA>}: the anti-aliasing quality setting,
     * set once at start. */
    private static final String AA_QUALITY = System.getProperty("crystalgraphics.harness.antiAliasingQuality");
    /** {@code -Dcrystalgraphics.harness.frameTimes=<frames>}: after {@value #FRAME_TIME_WARMUP} frames, times that
     * many frame to frame, logs the median, mean and 95th percentile, and stops. Pair with {@code .fps=0}, or the
     * pacing is what gets measured. Live input is ignored, as under {@code captureAt}: a turned camera is a
     * different frame to time. */
    private static final int FRAME_TIMES = Integer.getInteger("crystalgraphics.harness.frameTimes", 0);
    private static final int FRAME_TIME_WARMUP = 60;
    /** {@code -Dcrystalgraphics.harness.motion=<frames>}: after {@code .motion.from} frames (180), logs how much the
     * scene changes frame to frame for that many ({@link MotionProbe}), and stops. Live input is ignored. */
    private static final int MOTION = Integer.getInteger("crystalgraphics.harness.motion", 0);
    private static final int MOTION_FROM = Integer.getInteger("crystalgraphics.harness.motion.from", 180);
    /**
     * A capture, a timing run or a gate ({@code -Dcrystalgraphics.harness.unattended=true}): nobody is at the keyboard,
     * and a hand on the mouse must not change the picture. A gate that checks what is in view needs it.
     */
    private static final boolean UNATTENDED = CAPTURE_AT > 0 || FRAME_TIMES > 0 || MOTION > 0
            || Boolean.getBoolean("crystalgraphics.harness.unattended");
    /** The scene's own world view this frame, where it has one ({@code InteractiveSceneLifecycle.worldView}). */
    private final Matrix4f worldView = new Matrix4f(), worldProjection = new Matrix4f();
    /**
     * The scene driven by this runner, accessed through the unified lifecycle contract.
     */
    private final InteractiveSceneLifecycle scene;
    private final HarnessContext ctx;
    private final MainTarget mainTarget = new MainTarget();

    // ── Core subsystems (domain objects, not runtime lifecycle concerns) ──
    private Camera3D camera;
    private TaskScheduler scheduler;
    private HarnessDebugTools debugTools;
    private ArtifactService artifactService;

    // Immutable world settings resolved once from context at run start.
    // Used for sky clear color each frame — avoids calling mutable singleton mid-render.
    private WorldSettings worldSettings;

    // ── Runtime service collaborators ──
    // Each owns a single runtime concern, composed here for sequencing.
    // Extracted from the monolithic runner to isolate input handling,
    // frame timing, resize propagation, and overlay/capture orchestration.
    private FrameClock frameClock;
    private InputPauseHandler inputPauseHandler;
    private ResizeHandler resizeHandler;
    private OverlayCaptureOrchestrator overlayCaptureOrchestrator;
    private OverlayPipeline overlayPipeline;
    private WorldPassCoordinator worldPassCoordinator;

    private List<CgSystemInput.Mouse> mouseListeners = new ArrayList<>();
    private List<CgSystemInput.Keyboard> keyboardListeners = new ArrayList<>();
    /** CrystalGUI over a 3D scene, or null in a 2D one; the runtime's for the run. */
    private HarnessUi ui;
    /** Whether it was up last frame, so the cursor is grabbed or freed once per change. */
    private boolean uiShown;

    public InteractiveSceneRunner(InteractiveSceneLifecycle scene, HarnessContext ctx) {
        this.scene = scene;
        this.ctx = ctx;
    }

    /**
     * Runs the full interactive scene lifecycle: init → render loop → cleanup.
     *
     * <p>Creates all runtime service collaborators, populates the context
     * with references, then enters the render loop. The loop runs until the
     * scene signals completion via {@link InteractiveSceneLifecycle#isRunning()}
     * returning false, or the window is closed.</p>
     */
    private void renderScene(HarnessContext ctx, FrameInfo info) {
        // The frame's time from the harness's own clock, so a fixed delta gives the same capture on every run.
        CgFrameClock.set(loadingSeconds + info.getElapsedTime());
        scene.render(ctx, info);
    }

    public void run() {
        int currentWidth = ctx.getScreenWidth();
        int currentHeight = ctx.getScreenHeight();
        
        // ── Create core subsystems ──
        camera = new Camera3D();
        HUDRenderer hudRenderer = new HUDRenderer();
        hudRenderer.sceneLines(scene::hudLine);
        hudRenderer.shakeAndGlow(scene.hudShowsShakeAndGlow());
        overlayPipeline = new OverlayPipeline(hudRenderer);
        scheduler = new TaskScheduler();

        // Resolve immutable world settings from context (frozen at startup).
        // All rendering reads go through this field, not WorldConfig.get().
        worldSettings = ctx.getWorldSettings();
        if (worldSettings == null) {
            throw new IllegalStateException(
                    "WorldSettings must be set on HarnessContext before running an interactive scene");
        }
        worldPassCoordinator = new WorldPassCoordinator(new FloorRenderer(), worldSettings);
        HarnessEnvironment.INSTANCE.enabled(scene.uses3DCamera() && (scene.editorEnvironment() || HarnessEnvironment.FORCED));

        // ── Create runtime service collaborators ──
        frameClock = new FrameClock();
        inputPauseHandler = new InputPauseHandler(scene.uses3DCamera());
        if (scene.uses3DCamera()) ui = new HarnessUi(ctx);
        // The UI first: a screen or window that is up takes the input aimed at it before the scene sees it.
        if (ui != null) registerInputHandler(ui);
        registerInputHandler(scene);
        registerInputHandler(inputPauseHandler);
        resizeHandler = new ResizeHandler(ctx);
        overlayCaptureOrchestrator = new OverlayCaptureOrchestrator(ctx, overlayPipeline);

        // Populate context with shared subsystem references so scenes
        // can access them via ctx.getCamera3D(), ctx.getRuntimeServices(), etc.\
        ctx.setProjection(HarnessProjectionUtil.perspective(currentWidth, currentHeight));
        ctx.setCamera3D(camera);
        ctx.setTaskScheduler(scheduler);
        ctx.setRuntimeServices(new RuntimeServices(this));

        // Create the framework-owned artifact service for centralized capture.
        // Uses the runner as the CaptureCallback so captures are scheduled
        // as post-render callbacks in the frame pipeline.
        OutputSettings outputSettings = ctx.getOutputSettings();
        ViewportState viewport = ctx.getViewport();
        artifactService = new ArtifactService(outputSettings, viewport, this, ctx::getTarget);
        ctx.setArtifactService(artifactService);


        debugTools = new HarnessDebugTools(camera, artifactService);

        // The loading screen from launch: the scene's init runs behind its first frame, a reason of its own.
        try (CgLoadingScreen.Task starting = CgLoadingScreen.task("starting " + ctx.getOutputName())) {
            presentLoadingFrame();
            // CrystalGUI's start (its registries and sheets) and the projects' own end on their threads first, the screen
            // drawing meanwhile: a scene's init would otherwise run them, or build beside them
            while (!(CgUiStart.done() && HarnessExtensions.started()) && !HarnessWindow.shouldClose()) loadingFrame();
            try (CgTrace.Zone ignored = CgTrace.zone(CgChannels.MISC, "scene.init")) {
                init();
            }
        }
        HarnessDeadline.restart();

        LOGGER.info("[InteractiveSceneRunner] Entering render loop for: "
                + scene.getClass().getSimpleName());

        // ── Render loop ──
        // Frame ordering is explicitly documented and must be preserved exactly.
        // Each step delegates to the responsible service collaborator.
        // HarnessDeadline is tested alongside the scene's own exit conditions so a capped run shuts down
        // through the ordinary path, with GL teardown and any artifact writes intact. The watchdog inside
        // HarnessDeadline is the backstop for a scene that never gets back here at all.
        // -Dcrystalgraphics.harness.profile=<frames>: profile ANY interactive scene over that many
        // frames, dump, and stop -- the measurement a scene with its own profiling flag makes, without
        // every scene having to grow one. Unattended, so two builds can be compared back to back, which
        // is the only way these numbers mean anything: run to run on one machine they spread further
        // than most differences worth finding.
        // CrystalGraphics' own channels always; anything else -- a project on top of it, the GPU -- through
        // -Dcrystalgraphics.trace.channels, which the engine applied at launch.
        int profileFrames = Integer.getInteger("crystalgraphics.harness.profile", 0);
        if (profileFrames > 0) {
            if (PlatformServiceHarness.vulkanValidated()) {
                System.out.println("[harness] WARNING: profiling Vulkan with the validation layer on: its CPU times are the"
                        + " layer's. Time with -Dcrystalgraphics.harness.vulkanValidation=false");
            }
            // Every profiled frame keeps its zones: at the default ceiling a dense channel wraps a thread's arena
            // within a dozen frames. After the scene's init, so a viewer's saved ring and stop-after-hitch cannot
            // cut a profile short.
            CgTrace.configure(0, PROFILE_WARMUP_FRAMES + profileFrames + 8, PROFILE_ZONES_PER_FRAME);
            CgTrace.stopAfterHitch(0L, 0);
            CgTrace.enable("crystalgraphics");
        }
        // -Dcrystalgraphics.harness.hitchDumpMs=<ms>: the trace kept running, and the frames before each frame slower
        // than that written as a profile (at most HITCH_DUMPS a run): a rare hitch in a hand-driven session, caught.
        if (PROFILE_RING > 0 && profileFrames == 0) {
            CgTrace.configure(0, PROFILE_RING, PROFILE_ZONES_PER_FRAME);
            CgTrace.stopAfterHitch(0L, 0);
            CgTrace.enable("crystalgraphics");
        }
        if (HITCH_DUMP_MS > 0 && profileFrames == 0) {
            CgTrace.configure(0, HITCH_FRAMES + 8, PROFILE_ZONES_PER_FRAME);
            CgTrace.stopAfterHitch(0L, 0);
            CgTrace.enable("crystalgraphics");
        }
        long warmupFrom = 0L;
        long profileFrom = -1L;   // until the warm-up is over
        // THE HARNESS IS THE HOST, so it brackets each loop as a trace frame -- unless the scene frames
        // itself (a UIDocument does), which it notices the first time the index moves under a render.
        boolean sceneFrames = false;
        FrameBench bench = FrameBench.fromProperty();
        boolean wasLoading = true;

        while (!HarnessWindow.shouldClose() && scene.isRunning() && !HarnessDeadline.expired()) {
            // While the loading screen shows the world still fires, so warm-ups advance, but the scene waits:
            // its frame 1 is the first after the hide, and --seconds times it from there.
            if (CgLoadingScreen.shown()) {
                loadingFrame();
                HarnessDeadline.restart();   // a loading frame longer than the cap must not end the run
                continue;
            }
            if (wasLoading) {
                wasLoading = false;
                frameClock.restart();
                warmupFrom = CgTrace.currentFrameIndex() + 1;
            }
            if (bench != null) bench.begin();
            if (profileFrames > 0) {
                if (frameClock.getFrameNumber() == PROFILE_WARMUP_FRAMES) profileFrom = CgTrace.currentFrameIndex() + 1;
                if (frameClock.getFrameNumber() == PROFILE_WARMUP_FRAMES + profileFrames) {
                    writeProfile(profileFrames, profileFrom, null);
                    profileFrames = 0;   // written: the loop's end has nothing left to write
                    if (!PROFILE_KEEP_OPEN) break;
                }
            }

            // 1. Frame clock tick — compute delta, elapsed, frame number
            frameClock.tick();
            if (!sceneFrames) CgTrace.frameBegin();
            clientTicks();
            if (FRAME_TIMES > 0 && timeFrame(frameClock.getFrameNumber())) break;
            if (motionDone) break;
            if (RELOAD_AT > 0 && frameClock.getFrameNumber() == RELOAD_AT) {
                stageEdits();
                reloadAssets();
            }
            if (RESIZE_AT != null) resizeIfDue(frameClock.getFrameNumber());

            // 2. Handle window resize events — update context and notify renderers.
            //    Also notifies the scene via the unified lifecycle onResize hook.
            if (resizeHandler.checkAndPropagate()) {
                ViewportState vp = ctx.getViewport();
                PlatformServiceHarness.resizeSurface(vp.getWidth(), vp.getHeight());
                CgGraphicsLifecycle.onResize(vp.getWidth(), vp.getHeight());
                scene.onResize(vp.getWidth(), vp.getHeight());
                ctx.setProjection(HarnessProjectionUtil.perspective(vp.getWidth(), vp.getHeight()));
            }

            // 3. Input, before the camera reads it. The OS message pump is here, and it can block.
            try (CgTrace.Zone ignored = CgTrace.zone(CgChannels.MISC, "frame.input")) {
                pollInput();
            }

            // 4. Camera update (skipped when paused, and in an unattended capture)
            boolean shown = ui != null && ui.shown();
            if (shown != uiShown) {
                uiShown = shown;
                HarnessWindow.setGrabbed(!shown && !inputPauseHandler.isPaused());
            }
            if (scene.uses3DCamera() && !inputPauseHandler.isPaused() && !shown && !UNATTENDED) {
                camera.update(frameClock.getDeltaTime());
            }
            if (CAMERA_DRIFT != null && scene.uses3DCamera()) drift(ctx.getCamera3D());
            if (AA_QUALITY != null && CgGraphicsSettings.ANTI_ALIASING.get() != CgQuality.valueOf(AA_QUALITY)) {
                CgGraphicsSettings.ANTI_ALIASING.set(CgQuality.valueOf(AA_QUALITY));
            }
            if (SCREEN_PERCENTAGE != null) {
                CgView.main().screenPercentageAuto(false).screenPercentage(Float.parseFloat(SCREEN_PERCENTAGE));
            }

            HarnessEnvironment.INSTANCE.tick(frameClock.getDeltaTime());

            // 5. Fire any scheduled tasks that are due (even when paused)
            try (CgTrace.Zone ignored = CgTrace.zone(CgChannels.MISC, "frame.scheduler")) {
                scheduler.tick(frameClock.getElapsedTime());
            }

            // ── Frame render pipeline ──
            // Pass ordering: world → scene → overlays → capture. Every draw is the engine's, under its pipelines' state.

            // Every step below carries a trace zone. Before they did, a profiling scene
            // could only see its own render() call -- typically a third of the frame -- and the
            // rest showed up as time belonging to no scope at all. On text-3d that unattributed
            // remainder was 60-110 ms on individual warmup frames, i.e. larger than everything
            // that WAS measured, which makes "the draw is fast" an unsupportable claim no matter
            // how good the draw numbers look. The scopes are no-ops unless a scene enabled the
            // profiler.
            long frameStartNanos = System.nanoTime();

            // The draw point, before the frame's section as a game's host has it at its GUI firings' head: pictures
            // shown last frame are drawn now
            CgHostPictures.drawPoint();
            // THE FRAME IS ONE HOST SECTION: the harness is the host, as Minecraft's paint host brackets the UI's whole
            // frame. The lifecycle's own brackets nest inside.
            CgDeviceSection.begin();
            try {
                try (CgTrace.Zone ignored = CgTrace.zone(CgChannels.MISC, "frame.begin")) {
                    ctx.setTarget(mainTarget.begin(ctx.getScreenWidth(), ctx.getScreenHeight()));
                }

                try (CgTrace.Zone ignored = CgTrace.zone(CgChannels.MISC, "frame.worldPass")) {
                    boolean own = scene.worldView(ctx, worldView, worldProjection);
                    worldPassCoordinator.executeWorldPass(ctx.getTarget(), ctx.getScreenWidth(),
                            ctx.getScreenHeight(), own ? worldView : camera.getViewMatrix(),
                            own ? worldProjection : ctx.getProjection(), scene.uses3DCamera());
                }

                // 9. Scene pass
                long framedAs = CgTrace.currentFrameIndex();
                FrameInfo info = new FrameInfo(frameClock.getDeltaTime(),
                        frameClock.getElapsedTime(), frameClock.getFrameNumber());
                if (sceneFrames) {
                    // A scene that frames itself begins its trace frame inside this call, so a zone around it
                    // would straddle every boundary: force-closed each frame, with the scene's work orphaned.
                    renderScene(ctx, info);
                } else {
                    try (CgTrace.Zone ignored = CgTrace.zone(CgChannels.MISC, "frame.scene")) {
                        renderScene(ctx, info);
                    }
                }
                if (CgTrace.currentFrameIndex() != framedAs) sceneFrames = true;
                if (CAPTURE_AT > 0 && frameClock.getFrameNumber() == CAPTURE_AT) {
                    artifactService.requestCapture("frame" + CAPTURE_AT);
                }
                // Before the HUD, whose readouts change every frame.
                if (motion != null) {
                    motionDone = motion.sample(frameClock.getFrameNumber(), ctx.getTarget(), ctx.getScreenWidth(),
                            ctx.getScreenHeight());
                }

                mainTarget.overlays();
                // The desktop's client work and server, as a game's tick runs before it draws its GUI.
                if (ui != null) ui.tick(info);
                // 10-13. Post-scene sequence: HUD → SCREEN (a 2D scene, or the desktop) → capture callback
                //        Delegated to OverlayCaptureOrchestrator which owns this entire sequence.
                try (CgTrace.Zone ignored = CgTrace.zone(CgChannels.MISC, "frame.overlay")) {
                    // The UI over the HUD, so it is never under the readout.
                    overlayCaptureOrchestrator.executePostSceneSequence(scene.uses3DCamera(),
                            !scene.uses3DCamera() || ui != null && ui.shown(), ui == null ? null : () -> ui.afterFrame(info));
                }
                drawLoadingScreen();   // its fade-out
                try (CgTrace.Zone ignored = CgTrace.zone(CgChannels.MISC, "frame.mainTarget")) {
                    mainTarget.end();
                }
            } finally {
                CgDeviceSection.end();
            }

            // 13b. The whole frame is drawn: the engine's frame tick, never feature code's.
            try (CgTrace.Zone ignored = CgTrace.zone(CgChannels.MISC, "frame.onFrameRendered")) {
                PlatformServiceHarness.endFrame();
            }
            // The CPU mark: everything above was the frame's own work, and the swap below is waiting.
            if (!sceneFrames) CgTrace.frameEnd();

            // 14. Buffer swap + frame sync.
            //
            // Separately scoped, and the distinction matters: the swap is where a GPU that has fallen
            // behind the CPU shows up as a block; sync() is a deliberate sleep to hold TARGET_FPS, and
            // being large there means the frame finished EARLY. Lumping them together would make an
            // idle frame look like a stalled one.
            long swapStart = System.nanoTime();
            try (CgTrace.Zone ignored = CgTrace.zone(CgChannels.MISC, SWAP)) {
                HarnessWindow.swapBuffers();
            }
            swapNanos += System.nanoTime() - swapStart;
            if (TARGET_FPS > 0) {
                try (CgTrace.Zone ignored = CgTrace.zone(CgChannels.MISC, SYNC)) {
                    HarnessWindow.sync(frameRate());
                }
            }

            // 15. Frame is genuinely over -- hand the scene its true wall duration. See
            //     InteractiveSceneLifecycle#onFrameEnd for why profiling from inside render()
            //     misattributes both the duration and every post-render step.
            try (CgTrace.Zone ignored = CgTrace.zone(CgChannels.MISC, "frame.onFrameEnd")) {
                scene.onFrameEnd(ctx, new FrameInfo(
                        (float) ((System.nanoTime() - frameStartNanos) / 1_000_000_000.0),
                        frameClock.getElapsedTime(), frameClock.getFrameNumber()));
            }
            if (HITCH_DUMP_MS > 0 && hitchDumps < HITCH_DUMPS) {
                long took = (System.nanoTime() - frameStartNanos) / 1_000_000L;
                if (hitchAt == 0 && frameClock.getFrameNumber() > HITCH_FRAMES && took > HITCH_DUMP_MS) {
                    hitchAt = frameClock.getFrameNumber();
                    LOGGER.info("[InteractiveSceneRunner] a " + took + " ms frame at " + hitchAt);
                } else if (hitchAt != 0 && frameClock.getFrameNumber() >= hitchAt + 2) {
                    // Two frames on: a wait after the frame's end (its swap, its sync) is booked to the frame after it.
                    File report = TraceDump.profile(new File(ctx.getOutputDir()), "hitch-" + hitchAt,
                            CgTrace.currentFrameIndex() - HITCH_FRAMES);
                    LOGGER.info("[InteractiveSceneRunner] hitch at " + hitchAt + ": report=" + report);
                    hitchDumps++;
                    hitchAt = 0;
                }
            }
            if (CAPTURE_AT > 0 && frameClock.getFrameNumber() >= CAPTURE_AT) break;
            if (bench != null && bench.end()) {
                bench.report(scene.getClass().getSimpleName());
                break;
            }
        }

        LOGGER.info("[InteractiveSceneRunner] Render loop exited after "
                + frameClock.getFrameNumber() + " frames");
        if (profileFrames > 0) writeCutShortProfile(profileFrames, warmupFrom, profileFrom);

        // Ensure cursor is released on exit
        inputPauseHandler.releaseCursor();

        scene.dispose();
        if (ui != null) ui.dispose();
        // Every clip frame on disk before anything after the run reads them
        HarnessCapture.drain();
        mainTarget.delete();
        overlayCaptureOrchestrator.deletePipeline();

        LOGGER.info("[InteractiveSceneRunner] Cleanup complete. shouldShutdown="
                + scene.shouldShutdownOnComplete());
    }

    /**
     * The engine's clock across the loading screen, which the scene's elapsed time starts after: wall time, or none
     * under {@code fixedDelta}, so a capture's frame is the same picture however long the load took.
     */
    private double loadingSeconds;
    private long loadingAt;

    /** Minecraft's tick: 20 a second, at most 10 caught up after a stall. */
    private static final long TICK_NANOS = 50_000_000L;
    private static final int MAX_CATCH_UP = 10;
    private long nextTickAt;

    /** The engine's client ticks this frame owes, as Minecraft's game loop fires them: its jobs land at each. */
    private void clientTicks() {
        long now = System.nanoTime();
        if (nextTickAt == 0L || now - nextTickAt > MAX_CATCH_UP * TICK_NANOS) nextTickAt = now;
        while (now - nextTickAt >= 0L) {
            CgEngineLifecycle.clientTick();
            nextTickAt += TICK_NANOS;
        }
    }

    /**
     * A frame under the loading screen: the scene and input wait. Paced as the scene's are, so the cores go to the work
     * it waits on rather than to drawing it a thousand times a second.
     */
    private void loadingFrame() {
        HarnessDeadline.restart();
        CgTrace.frameBegin();
        clientTicks();
        HarnessWindow.pollEvents();
        HarnessWindow.drainMouse();
        HarnessWindow.drainKeyboard();
        if (resizeHandler.checkAndPropagate()) {
            ViewportState vp = ctx.getViewport();
            PlatformServiceHarness.resizeSurface(vp.getWidth(), vp.getHeight());
            CgGraphicsLifecycle.onResize(vp.getWidth(), vp.getHeight());
            scene.onResize(vp.getWidth(), vp.getHeight());
            ctx.setProjection(HarnessProjectionUtil.perspective(vp.getWidth(), vp.getHeight()));
        }
        long now = System.nanoTime();
        if (ui != null && loadingAt != 0L) ui.tickLoading((float) ((now - loadingAt) / 1e9));
        if (!FrameClock.fixed() && loadingAt != 0L) loadingSeconds += (now - loadingAt) / 1e9;
        loadingAt = now;
        CgFrameClock.set(loadingSeconds);
        // No world of the scene's: the screen fires its own, where pipelines settle and effects warm and rehearse.
        CgDeviceSection.begin();
        try {
            ctx.setTarget(mainTarget.begin(ctx.getScreenWidth(), ctx.getScreenHeight()));
            drawLoadingScreen();
            mainTarget.end();
        } finally {
            CgDeviceSection.end();
        }
        PlatformServiceHarness.endFrame();
        CgTrace.frameEnd();
        try (CgTrace.Zone ignored = CgTrace.zone(CgChannels.MISC, SWAP)) {
            HarnessWindow.swapBuffers();
        }
        if (TARGET_FPS > 0) {
            try (CgTrace.Zone ignored = CgTrace.zone(CgChannels.MISC, SYNC)) {
                HarnessWindow.sync(frameRate());
            }
        }
    }

    /** The loading screen alone, before the scene's init: what the window shows while it runs. */
    private void presentLoadingFrame() {
        CgFrameClock.set(loadingSeconds);   // the harness's clock from the first world frame: it never runs backwards
        CgDeviceSection.begin();
        try {
            ctx.setTarget(mainTarget.begin(ctx.getScreenWidth(), ctx.getScreenHeight()));
            drawLoadingScreen();
            mainTarget.end();
        } finally {
            CgDeviceSection.end();
        }
        PlatformServiceHarness.endFrame();
        HarnessWindow.swapBuffers();
    }

    /** Over the frame's target, after the overlays and the capture callback, so no capture holds it. */
    private void drawLoadingScreen() {
        try (CgTrace.Zone ignored = CgTrace.zone(CgChannels.MISC, "frame.loadingScreen")) {
            CgLoadingScreen.draw(ctx.getTarget(), ctx.getScreenWidth(), ctx.getScreenHeight());
        }
    }

    /* Playing: a 3D camera, the cursor held and no UI up. The harness is then the game with no screen in front */
    private boolean inTheWorld() {
        return scene.uses3DCamera() && !inputPauseHandler.isPaused() && (ui == null || !ui.shown());
    }

    private static boolean taken(CgSystemInput.Mouse.Event event) {
        if (!CgInputStage.WORLD.wanted()) return false;
        if (event.wheelDelta() != 0) return CgInputStage.WORLD.scrolled(event);
        if (event.button() >= 0) return CgInputStage.WORLD.mouseButton(event);
        return CgInputStage.WORLD.mouseMoved(event);
    }

    private void pollInput() {
        HarnessWindow.pollEvents();
        if (RENDERDOC_AT != null && Arrays.asList(RENDERDOC_AT.split(",")).contains(Long.toString(frameClock.getFrameNumber()))) {
            RenderDoc.captureNextFrames(1);
        }
        // Unattended, live input is dropped; scripted input is the run's own, so it still reaches the scene
        List<CgSystemInput.Mouse.Event> pointer = HarnessWindow.drainMouse();
        List<CgSystemInput.Keyboard.Event> typed = HarnessWindow.drainKeyboard();
        if (UNATTENDED) {
            pointer.clear();
            typed.clear();
        }
        pointer.addAll(HarnessWindow.drainScriptedMouse());
        typed.addAll(HarnessWindow.drainScriptedKeyboard());
        boolean world = inTheWorld();
        for (CgSystemInput.Mouse.Event event : pointer) {
            if (world && taken(event)) continue;
            for (CgSystemInput.Mouse listener : mouseListeners) {
                if (!listener.consumeMouseEvent(event)) break;
            }
        }
        List<CgSystemInput.Keyboard.Event> keys = withScriptedKeys(typed);

        // Every scene's keyboard events pass the global binding below, whether or not the scene listens:
        // it has to work in every scene or it is a binding nobody can rely on.
        for (CgSystemInput.Keyboard.Event event : keys) {
            if (inTheWorld() && CgInputStage.WORLD.wanted() && CgInputStage.WORLD.key(event)) continue;
            // Ctrl+R: re-read every asset from disk -- textures, shaders, materials, and whatever the
            // extensions and reload listeners keep.
            //
            // Handled HERE rather than in a scene, and consumed, for two reasons. It works in every
            // scene rather than only the ones that remembered to implement it; and `r` is an ordinary
            // character that a focused TextEditor would otherwise type into the document.
            //
            // Ignores auto-repeat, or holding the key re-reads the files once a frame.
            if (event.pressed() && !event.repeat() && event.key() == CgKeyCodes.KEY_R && isCtrlDown()) {
                reloadAssets();
            }
            boolean letters = scene.uses3DCamera() && (ui == null || !ui.shown());
            // C: camera shake on and off. Only with a 3D camera, since a UI scene's text field types the letter, and
            // only where the HUD shows the shake: a scene hiding it takes C for its own.
            if (event.pressed() && !event.repeat() && event.key() == CgKeyCodes.KEY_C && !isCtrlDown()
                    && letters && scene.hudShowsShakeAndGlow()) {
                HarnessCameraShake.INSTANCE.toggle();
            }
            // L: bloom on or off.
            if (event.pressed() && !event.repeat() && event.key() == CgKeyCodes.KEY_L && !isCtrlDown()
                    && letters) {
                toggleBloom();
            }
            // [ ]: emission, the HDR scene's glow gain, down or up; - =: bloom's intensity, while it is on. Held, they repeat.
            if (event.pressed() && !isCtrlDown() && letters) {
                CgScene scene = CgScene.client();
                CgPostSettings bloom = CgPost.client().settings();
                if (event.key() == CgKeyCodes.KEY_LBRACKET) CgView.main().override(CgSceneRenderer.SCENE_EMISSION, CgView.main().flag(CgSceneRenderer.SCENE_EMISSION) / 1.25f);
                if (event.key() == CgKeyCodes.KEY_RBRACKET) CgView.main().override(CgSceneRenderer.SCENE_EMISSION, CgView.main().flag(CgSceneRenderer.SCENE_EMISSION) * 1.25f);
                if (event.key() == CgKeyCodes.KEY_MINUS && bloom.bloomIntensity() > 0f) bloom.bloomIntensity(bloom.bloomIntensity() / 1.25f);
                if (event.key() == CgKeyCodes.KEY_EQUALS && bloom.bloomIntensity() > 0f) bloom.bloomIntensity(bloom.bloomIntensity() * 1.25f);
            }
            // H: half-resolution draws (the beams' glow and light volumes) at half size, or at full size to compare.
            if (event.pressed() && !event.repeat() && event.key() == CgKeyCodes.KEY_H && !isCtrlDown()
                    && letters) {
                CgView.main().override(CgSceneRenderer.HALF_RESOLUTION, !CgView.main().flag(CgSceneRenderer.HALF_RESOLUTION));
            }
            // F1: the HUD hidden or shown.
            if (event.pressed() && !event.repeat() && event.key() == CgKeyCodes.KEY_F1 && overlayPipeline != null) {
                overlayPipeline.toggleHud();
            }
            // F6: kit looks on or off in every scene, as the Minecraft demo's X: a kit's draws graded by its own look, or the frame's
            if (event.pressed() && !event.repeat() && event.key() == CgKeyCodes.KEY_F6) {
                CgView.main().override(CgSceneRenderer.GRADE_DRAWS, !CgView.main().flag(CgSceneRenderer.GRADE_DRAWS));
            }
            // F7: temporal AA and its jitter on the main view, in every scene: to compare a scene with and without.
            if (event.pressed() && !event.repeat() && event.key() == CgKeyCodes.KEY_F7) {
                CgTemporalAA.enable(CgView.main(), !CgTemporalAA.enabled(CgView.main()));
            }
            // F8: temporal AA's sharpening (RCAS) on and off, in every scene.
            if (event.pressed() && !event.repeat() && event.key() == CgKeyCodes.KEY_F8) {
                CgTemporalAA.sharpening(!CgTemporalAA.sharpening());
            }
            // F11: the main view's temporal method, TAA or TSR, in every scene.
            if (event.pressed() && !event.repeat() && event.key() == CgKeyCodes.KEY_F11) {
                CgView view = CgView.main();
                view.antiAliasing(view.antiAliasing() == CgAntiAliasing.TSR ? CgAntiAliasing.TAA : CgAntiAliasing.TSR);
            }
            // Ctrl+F12: the ambient occlusion itself on screen, turned on if it was off, or back to the picture.
            // Ctrl+Alt+F12: the method in use run smaller (CACAO's downsampled presets, GTAO at half size) and back.
            if (event.pressed() && !event.repeat() && event.key() == CgKeyCodes.KEY_F12 && isCtrlDown() && isAltDown()) {
                CgSetting.Toggle downsample = CgAmbientOcclusion.downsampleSetting();
                if (downsample != null) downsample.set(!downsample.get());
            }
            // Ctrl+Shift+F12: the occlusion's intensity, a quarter to full, round (Unreal's default is half).
            if (event.pressed() && !event.repeat() && event.key() == CgKeyCodes.KEY_F12 && isCtrlDown() && isShiftDown() && !isAltDown()) {
                CgPostSettings settings = CgView.main().post().settings();
                float next = (Math.round(settings.ambientOcclusionIntensity() * 4f) % 4 + 1) / 4f;
                settings.ambientOcclusionIntensity(next);
            }
            if (event.pressed() && !event.repeat() && event.key() == CgKeyCodes.KEY_F12 && isCtrlDown() && !isShiftDown() && !isAltDown()) {
                boolean show = !CgPostDebug.VIEW.get().equals("ao");
                if (show) CgGraphicsSettings.AMBIENT_OCCLUSION.set(true);
                CgPostDebug.VIEW.set(CgVar.Source.CONSOLE, show ? "ao" : "");
            }
            // F12: ambient occlusion off, SSAO, GTAO, CACAO (shift: back), as the Minecraft render demo's F12.
            // Alt+F12: its quality, Unreal's five shader levels (CACAO's presets), round; with shift, back.
            if (event.pressed() && !event.repeat() && event.key() == CgKeyCodes.KEY_F12 && isAltDown() && !isCtrlDown()) {
                CgPostSettings settings = CgView.main().post().settings();
                int next = (CgAmbientOcclusion.shaderLevel(settings) + (isShiftDown() ? 4 : 1)) % 5;
                settings.ambientOcclusionQuality(CgAmbientOcclusion.LEVEL_QUALITIES[next]);
            }
            if (event.pressed() && !event.repeat() && event.key() == CgKeyCodes.KEY_F12 && !isCtrlDown() && !isAltDown()) {
                int now = !CgGraphicsSettings.AMBIENT_OCCLUSION.get() ? 0 : 1 + Math.round(CgGraphicsSettings.AMBIENT_OCCLUSION_METHOD.get());
                int next = (now + (isShiftDown() ? 3 : 1)) % 4;
                CgGraphicsSettings.AMBIENT_OCCLUSION.set(next != 0);
                if (next != 0) CgGraphicsSettings.AMBIENT_OCCLUSION_METHOD.set((float) (next - 1));
            }
            // F9: day and night under VFX Lab's sky, where the scene plays under it.
            if (event.pressed() && !event.repeat() && event.key() == CgKeyCodes.KEY_F9 && HarnessEnvironment.INSTANCE.enabled()) {
                HarnessEnvironment.INSTANCE.toggleNight();
            }
            // J: the distortion target at half size, or at full size to compare.
            if (event.pressed() && !event.repeat() && event.key() == CgKeyCodes.KEY_J && !isCtrlDown()
                    && letters) {
                CgScene scene = CgScene.client();
                CgView.main().override(CgSceneRenderer.DISTORTION_SCALE, CgView.main().flag(CgSceneRenderer.DISTORTION_SCALE) < 1f ? 1f : 0.5f);
            }
            for (CgSystemInput.Keyboard listener : keyboardListeners) {
                if (!listener.consumeKeyboardEvent(event)) break;
            }
        }
    }

    /** {@code drained}, and the {@link #KEY_AT} presses due this frame after it. */
    private List<CgSystemInput.Keyboard.Event> withScriptedKeys(List<CgSystemInput.Keyboard.Event> drained) {
        if (KEY_AT == null) return drained;
        List<CgSystemInput.Keyboard.Event> out = null;
        for (String press : KEY_AT.split(",")) {
            int colon = press.indexOf(':');
            if (Long.parseLong(press.substring(0, colon).trim()) != frameClock.getFrameNumber()) continue;
            String name = press.substring(colon + 1).trim().toUpperCase();
            int key;
            try {
                key = CgKeyCodes.class.getField("KEY_" + name).getInt(null);
            } catch (ReflectiveOperationException e) {
                throw new IllegalArgumentException("crystalgraphics.harness.keyAt: no key " + name, e);
            }
            if (out == null) out = new ArrayList<>(drained);
            out.add(new CgSystemInput.Keyboard.Event(name.length() == 1 ? Character.toLowerCase(name.charAt(0)) : 0,
                    key, true, false, System.currentTimeMillis()));
            LOGGER.info("[InteractiveSceneRunner] keyAt: " + name + " at frame " + frameClock.getFrameNumber());
        }
        return out == null ? drained : out;
    }

    /**
     * {@code -Dcrystalgraphics.harness.profile.ring=<frames>}: the trace kept running over that many frames, for a scene
     * that profiles its own ranges ({@link #profileBegin}): an event's frames, however long the run takes to reach it.
     */
    private static final int PROFILE_RING = Integer.getInteger("crystalgraphics.harness.profile.ring", 0);
    /** The range a scene opened, and the trace frame it starts at; null while none is open. */
    private String rangeLabel;
    private long rangeFrom;

    /**
     * Starts a profile of the frames from the next one until {@link #profileEnd}, written as
     * {@code profile-<label>/report.txt}: a scene's own event, found by the scene rather than by frame numbers. Needs
     * {@code profile.ring}; without it, nothing is recorded and this does nothing.
     */
    public void profileBegin(String label) {
        if (PROFILE_RING <= 0) return;
        rangeLabel = label;
        rangeFrom = CgTrace.currentFrameIndex() + 1;
    }

    /** Ends the range {@link #profileBegin} opened, with this frame, and writes its report. */
    public void profileEnd() {
        if (rangeLabel == null) return;
        long to = CgTrace.currentFrameIndex() + 1;
        File report = TraceDump.profile(new File(ctx.getOutputDir()), rangeLabel, rangeFrom, to);
        LOGGER.info("[InteractiveSceneRunner] profile " + rangeLabel + " report=" + report);
        rangeLabel = null;
    }

    /** The profile of {@code asked} frames, from {@code from} on; {@code cutShort} as {@link TraceDump} takes it. */
    private void writeProfile(int asked, long from, String cutShort) {
        String label = "harness-" + asked + "f";
        File report = TraceDump.profile(new File(ctx.getOutputDir()), label, from, Long.MAX_VALUE, cutShort);
        LOGGER.info("[InteractiveSceneRunner] profile report=" + report);
        if (PROFILE_SPLIT_AT != null) splitProfile(ctx, label, from, cutShort);
    }

    /**
     * The profile of a run that ended before its {@code asked} frames: those it recorded, or the warm-up's when it
     * recorded none. {@code profileFrom} is negative when the warm-up never ended.
     */
    private void writeCutShortProfile(int asked, long warmupFrom, long profileFrom) {
        int recorded = profileFrom < 0L ? 0 : TraceDump.framesSince(profileFrom);
        int warmup = recorded > 0 ? 0 : TraceDump.framesSince(warmupFrom);
        if (recorded + warmup == 0) {
            LOGGER.warning("[InteractiveSceneRunner] no profile: the run ended before it recorded a frame");
            return;
        }
        String cutShort = recorded > 0
                ? "CUT SHORT  the run ended with " + recorded + " of the " + asked + " frames asked for recorded"
                : "WARM-UP FRAMES ONLY  the run ended inside its warm-up of " + PROFILE_WARMUP_FRAMES + " frames, with none"
                        + " of the " + asked + " asked for: these are " + warmup + " warm-up frames, start-up costs included";
        LOGGER.warning("[InteractiveSceneRunner] profile: " + cutShort);
        writeProfile(asked, recorded > 0 ? profileFrom : warmupFrom, cutShort);
    }

    /** The profile from {@code from} split at {@link #PROFILE_SPLIT_AT}'s first marker into {@code -before} and {@code -after}. */
    private static void splitProfile(HarnessContext ctx, String label, long from, String cutShort) {
        long split = TraceDump.firstMarkerFrame(PROFILE_SPLIT_AT, from);
        if (split <= from) {
            LOGGER.warning("[InteractiveSceneRunner] profile.splitAt: no '" + PROFILE_SPLIT_AT
                    + "' marker after the profile's first frame; nothing split");
            return;
        }
        File before = TraceDump.profile(new File(ctx.getOutputDir()), label + "-before", from, split, cutShort);
        File after = TraceDump.profile(new File(ctx.getOutputDir()), label + "-after", split, Long.MAX_VALUE,
                cutShort);
        LOGGER.info("[InteractiveSceneRunner] profile split at frame " + split + ": before=" + before + " after=" + after);
    }

    /** The intensity L's off state put aside, given back when it turns bloom on again. */
    private static float bloomIntensity = 1f;

    /** Off (intensity 0, its value kept), or back on at that value. */
    private static void toggleBloom() {
        CgPostSettings bloom = CgPost.client().settings();
        if (bloom.bloomIntensity() == 0f) {
            bloom.bloomIntensity(bloomIntensity);
        } else {
            bloomIntensity = bloom.bloomIntensity();
            bloom.bloomIntensity(0f);
        }
    }

    private static boolean isCtrlDown() {
        return CgInput.isKeyDown(CgKeyCodes.KEY_LCONTROL) || CgInput.isKeyDown(CgKeyCodes.KEY_RCONTROL);
    }

    private static boolean isAltDown() {
        return CgInput.isKeyDown(CgKeyCodes.KEY_LMENU) || CgInput.isKeyDown(CgKeyCodes.KEY_RMENU);
    }

    private static boolean isShiftDown() {
        return CgInput.isKeyDown(CgKeyCodes.KEY_LSHIFT) || CgInput.isKeyDown(CgKeyCodes.KEY_RSHIFT);
    }

    /**
     * What F3+T does in a game: CrystalGUI's theme files and each extension's {@link HarnessExtension#beforeReload}
     * step, then CrystalGraphics' asset reload, which re-reads textures, shaders and materials and then calls every
     * {@code CgReloadListener} -- CrystalGUI's stylesheets, icons and sprites among them.
     *
     * <p>Where the files are read FROM is {@code CgIO}'s business: {@code runHarness} points
     * {@code crystalgraphics.resourceOverrideDirs} at the source trees, so an edited file is what the reload
     * sees rather than the copy {@code processResources} made at build time.</p>
     */
    private long[] frameNanos, workNanos;
    private final MotionProbe motion = MOTION > 0 ? new MotionProbe(MOTION, MOTION_FROM) : null;
    private boolean motionDone;
    private long lastFrameStart, swapNanos;

    /**
     * One frame-to-frame interval into {@link #FRAME_TIMES}' sample, and the same without presentation — GL's swap,
     * the Vulkan host's submit and present — which is what a host that presents for us would pay. True once full.
     */
    private boolean timeFrame(long frame) {
        long now = System.nanoTime();
        long present = swapNanos + PlatformServiceHarness.takePresentNanos();
        swapNanos = 0;
        if (frame > FRAME_TIME_WARMUP) {
            if (frameNanos == null) {
                frameNanos = new long[FRAME_TIMES];
                workNanos = new long[FRAME_TIMES];
            }
            int i = (int) (frame - FRAME_TIME_WARMUP - 1);
            frameNanos[i] = now - lastFrameStart;
            workNanos[i] = frameNanos[i] - present;
            if (i == FRAME_TIMES - 1) {
                LOGGER.info("[frame-times] " + FRAME_TIMES + " frames: " + summary(frameNanos)
                        + "; without presentation: " + summary(workNanos));
                return true;
            }
        }
        lastFrameStart = now;
        return false;
    }

    private static String summary(long[] nanos) {
        long[] sorted = nanos.clone();
        Arrays.sort(sorted);
        double mean = Arrays.stream(sorted).average().orElse(0);
        return String.format("median %.3f ms, mean %.3f ms, p95 %.3f ms",
                sorted[sorted.length / 2] / 1e6, mean / 1e6, sorted[sorted.length * 95 / 100] / 1e6);
    }

    /** {@link #RELOAD_AT}'s staged edit: every file under {@code .reloadStage} over the first override root. */
    private static void stageEdits() {
        String stage = System.getProperty("crystalgraphics.harness.reloadStage");
        if (stage == null || CgIO.overrideRoots().isEmpty()) return;
        Path from = Paths.get(stage), to = CgIO.overrideRoots().get(0).toPath();
        try (Stream<Path> files = Files.walk(from)) {
            for (Path file : (Iterable<Path>) files.filter(Files::isRegularFile)::iterator) {
                Path target = to.resolve(from.relativize(file).toString());
                Files.createDirectories(target.getParent());
                Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("staging " + stage + " into " + to, e);
        }
    }

    private static void resizeIfDue(long frame) {
        String[] at = RESIZE_AT.split(":");
        if (Long.parseLong(at[0]) != frame) return;
        String[] size = at[1].split("x");
        HarnessWindow.setSize(Integer.parseInt(size[0]), Integer.parseInt(size[1]));
    }

    private void reloadAssets() {
        try {
            // Themes first: a theme takes its token table at registration, so the sheets the reload re-reads would
            // otherwise substitute the old one.
            int themes = UiThemeManager.getInstance().reloadFromDisk();
            LOGGER.info("[InteractiveSceneRunner] Ctrl+R: reloaded " + themes + " theme file(s)");
            for (HarnessExtension extension : HarnessExtensions.all()) {
                extension.beforeReload();
            }
            CgAssetReloader.reload();
            LOGGER.info("[InteractiveSceneRunner] Ctrl+R: assets reloaded");
        } catch (Throwable t) {
            // Never let a bad file take the harness down -- a half-written file mid-save is the normal
            // case for this key, not an exceptional one.
            LOGGER.log(java.util.logging.Level.SEVERE, "[InteractiveSceneRunner] Ctrl+R: reload failed", t);
        }
    }

    private void registerInputHandler
(Object objectToProcess) {
        if (objectToProcess instanceof CgSystemInput.Mouse mouseHandler)
            this.mouseListeners.add(mouseHandler);

        if (objectToProcess instanceof CgSystemInput.Keyboard keyboardHandler)
            this.keyboardListeners.add(keyboardHandler);
    }

    private static void drift(Camera3D camera) {
        String[] v = CAMERA_DRIFT.split(",");
        camera.moveCamera(camera.getPosX() + Float.parseFloat(v[0].trim()), camera.getPosY() + Float.parseFloat(v[1].trim()),
                camera.getPosZ() + Float.parseFloat(v[2].trim()));
        camera.rotateCamera(Float.parseFloat(v[3].trim()), Float.parseFloat(v[4].trim()));
    }

    public void init() {
        try (CgTrace.Zone ignored = CgTrace.zone(CgChannels.MISC, "scene.init.scene")) {
            scene.init(ctx);
        }
        if (CAMERA != null) {
            String[] v = CAMERA.split(",");
            Camera3D camera = ctx.getCamera3D();
            camera.moveCamera(Float.parseFloat(v[0].trim()), Float.parseFloat(v[1].trim()), Float.parseFloat(v[2].trim()));
            camera.setYaw(Float.parseFloat(v[3].trim()));
            camera.setPitch(Float.parseFloat(v[4].trim()));
        }
        if (!CgLoadingScreen.shown()) {
            overlayPipeline.init(ctx);
            worldPassCoordinator.init();
            return;
        }
        // Behind the screen, a renderer a slice: the HUD's fonts held the scene's init 190 ms. Its glyphs are made as
        // it first draws, on workers, so its text may land a few frames after the scene
        Runnable[] parts = {() -> overlayPipeline.initHud(ctx), worldPassCoordinator::init};
        int[] next = {0};
        CgLoadPlan.get().task("harness:overlays").render(task -> {
            if (next[0] < parts.length) {
                parts[next[0]++].run();
                task.progress(next[0] / (parts.length + 1f));
                return next[0] == parts.length;
            }
            return true;
        }).start();
    }
    /**
     * Returns the debug tools for LLM-driven camera control and screenshot capture.
     */
    public HarnessDebugTools getDebugTools() {
        return debugTools;
    }

    /**
     * Returns the active camera.
     */
    public Camera3D getCamera() {
        return camera;
    }

    /**
     * Returns the current viewport width.
     */
    public int getCurrentWidth() {
        return ctx.getScreenWidth();
    }

    /**
     * Returns the current viewport height.
     */
    public int getCurrentHeight() {
        return ctx.getScreenHeight();
    }

    /**
     * Returns the task scheduler.
     */
    public TaskScheduler getScheduler() {
        return scheduler;
    }

    /**
     * Returns the output name prefix for filenames.
     */
    public String getOutputName() {
        return ctx.getOutputName();
    }

    /**
     * Returns whether the scene wants the program to shut down after completion.
     */
    public boolean shouldShutdown() {
        return scene.shouldShutdownOnComplete();
    }

    /**
     * Returns whether the runner is currently in paused state.
     * Delegates to the {@link InputPauseHandler} service.
     */
    public boolean isPaused() {
        return inputPauseHandler.isPaused();
    }

    /**
     * Programmatically sets the paused state. Used by test scenes to
     * trigger pause without keyboard input. Handles mouse grab/ungrab
     * and drains accumulated mouse delta to prevent camera jumps.
     * Delegates to the {@link InputPauseHandler} service.
     */
    public void setPaused(boolean paused) {
        inputPauseHandler.setPaused(paused);
    }

    /** CrystalGUI over this scene, or null in a 2D one. */
    public HarnessUi ui() {
        return ui;
    }

    /**
     * Schedules a one-shot callback to fire after the CURRENT frame finishes
     * rendering (floor and HUD drawn) but BEFORE the buffer
     * swap. This is the correct point to capture screenshots that show the
     * current frame's content.
     * Delegates to the {@link OverlayCaptureOrchestrator} service.
     */
    public void setPostRenderCallback(Runnable callback) {
        overlayCaptureOrchestrator.setPostRenderCallback(callback);
    }

    // ── CaptureCallback implementation ──

    @Override
    public void schedulePostRenderCapture(Runnable capture) {
        setPostRenderCallback(capture);
    }

    /**
     * Returns the framework-owned artifact service for this run.
     */
    public ArtifactService getArtifactService() {
        return artifactService;
    }

    /**
     * Returns the active harness context.
     *
     * @return the context used by this runner
     */
    public HarnessContext getContext() {
        return ctx;
    }

    // ── Service accessors for RuntimeServices and other consumers ──

    /**
     * Returns the frame clock service.
     *
     * <p>Provides access to delta time, elapsed time, and frame number
     * without requiring the caller to know about the runner's internals.</p>
     *
     * @return the frame clock, never null after {@link #run()} begins
     */
    public FrameClock getFrameClock() {
        return frameClock;
    }

    /**
     * Returns the input/pause handler service.
     *
     * <p>Provides access to pause state and programmatic pause control.</p>
     *
     * @return the input handler, never null after {@link #run()} begins
     */
    public InputPauseHandler getInputPauseHandler() {
        return inputPauseHandler;
    }

    /**
     * Returns the resize handler service.
     *
     * <p>Provides access to the resize propagation mechanism.</p>
     *
     * @return the resize handler, never null after {@link #run()} begins
     */
    public ResizeHandler getResizeHandler() {
        return resizeHandler;
    }

    /**
     * Returns the overlay and capture orchestrator service.
     *
     * <p>Provides access to post-render callback scheduling and overlay
     * rendering sequence.</p>
     *
     * @return the orchestrator, never null after {@link #run()} begins
     */
    public OverlayCaptureOrchestrator getOverlayCaptureOrchestrator() {
        return overlayCaptureOrchestrator;
    }

}
