package com.crystalgraphics.harness;

import java.util.Arrays;
import java.util.ArrayList;
import com.crystalgraphics.loading.CgLoadingScreen;
import com.crystalgraphics.harness.scene.test.HarnessWorld;
import com.crystalgraphics.render.scene.renderer.CgSceneRenderer;
import com.crystalgraphics.render.view.CgView;
import com.crystalgraphics.render.scene.CgScene;
import com.crystalgraphics.lwjgl3.Lwjgl3AudioOutput;
import com.crystalgraphics.lwjgl3.StbVorbisDecoder;
import com.crystalgraphics.platform.audio.CgAudioDecoder;
import com.crystalgraphics.platform.audio.CgAudioOutput;
import com.crystalgraphics.lifecycle.CgEngineLifecycle;
import com.crystalgraphics.loading.task.CgLoadTracker;
import com.crystalgraphics.harness.config.*;
import com.crystalgraphics.harness.util.HarnessOutputDir;
import com.crystalgraphics.platform.CgPlatform;
import com.crystalgraphics.platform.service.CgCursorService;
import com.crystalgraphics.platform.service.CgDisplayScale;
import com.crystalgraphics.platform.world.CgCameraManager;
import com.crystalgraphics.harness.camera.HarnessCameraShake;
import com.crystalgraphics.lwjgl3.GlfwCursorService;
import com.crystalgraphics.lwjgl3.GlfwDisplayScale;
import com.crystalgraphics.lwjgl3.GlfwHostWindow;
import com.crystalgraphics.platform.service.CgHostWindow;
import com.crystalgraphics.harness.runtime.HarnessWindow;
import com.crystalgraphics.harness.runtime.RenderDoc;
import com.crystalgraphics.platform.PlatformServiceHarness;
import com.crystalgraphics.trace.CgTraceRun;
import com.crystalgraphics.util.CgRandom;
import com.crystalgui.lifecycle.CgUiStart;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.logging.Logger;

public final class FontDebugHarnessMain {

    private static final Logger LOGGER = Logger.getLogger(FontDebugHarnessMain.class.getName());

    public static void main(String[] args) {
        // CgRenderDemo is Minecraft's: in the harness it would draw a second showcase over vfx-spheres' own.
        if (System.getProperty("crystalgraphics.demo") == null) System.setProperty("crystalgraphics.demo", "false");
        // The harness is a dev run: the loading watchdog names every hold of the render thread
        if (System.getProperty("crystalgraphics.loading.logHolds") == null) System.setProperty("crystalgraphics.loading.logHolds", "true");
        // Every run, so a capture repeats (Unreal's -FixedSeed).
        CgRandom.fixedSeed(true);
        // The frame thread above the engine's helpers, as Minecraft's render thread (setPriority(10)) and Unreal's game
        // thread (TPri_AboveNormal over its workers): at equal priority a busy helper pool preempted it for milliseconds.
        Thread.currentThread().setPriority(Thread.MAX_PRIORITY);
        // Before the window: RenderDoc hooks context creation.
        RenderDoc.attachIfRequested(args);

        String mode = null;
        boolean listMode = false;
        boolean helpMode = false;

        for (String arg : args) {
            if (arg.startsWith("--mode=")) {
                mode = arg.substring("--mode=".length());
            } else if ("--list".equals(arg)) {
                listMode = true;
            } else if ("--help".equals(arg)) {
                helpMode = true;
            }
        }

        SceneRegistry registry = SceneRegistry.createDefault();

        if (helpMode) {
            printHelp(registry);
            return;
        }

        if (listMode) {
            printList(registry);
            return;
        }

        if (mode == null || mode.isEmpty()) {
            System.err.println("ERROR: No mode specified.");
            System.err.println();
            printHelp(registry);
            System.exit(1);
            return;
        }

        SceneRegistry.Entry entry = registry.lookup(mode);
        if (entry == null) {
            System.err.println("ERROR: Unknown mode '" + mode + "'");
            System.err.println();
            System.err.println("Valid modes:");
            printList(registry);
            System.exit(1);
            return;
        }

        LOGGER.info("[Harness] Selected mode: " + mode);
        mountKits(entry.getDescriptor());
        if (entry.getDescriptor().uiOnly() && !"false".equals(System.getProperty("crystalgraphics.harness.uiOnly"))) {
            CgLoadingScreen.waitOnly(id -> id.startsWith("crystalgui") || id.startsWith("harness") || id.startsWith("loading:"));
        }
        // It plays Goku and Kurama alone: the Nova kit is nothing of theirs
        if ("skinned-play".equals(mode)) skipAssets("novamod");
        // Its kits' VFX rehearsal is about 20 s behind the screen
        if ("skinned-play".equals(mode) && System.getProperty("crystalgraphics.vfx.rehearse") == null) {
            System.setProperty("crystalgraphics.vfx.rehearse", "false");
        }

        // Build the typed config (may be TextSceneConfig, AtlasDumpConfig, or base HarnessConfig)
        // from defaults → system properties → CLI args. This is the single resolution point;
        // scenes read the resolved config from HarnessContext.getSceneConfig() rather than
        // re-parsing raw CLI args from a global static.
        HarnessConfig config = createConfig(mode, args);
        HarnessOutputDir.ensureExists(config.getOutputDir());

        // Create scene-specific subdirectory: harness-output/{sceneName}/
        // All scene outputs go into their own subdirectory for organization.
        String sceneOutputDir = config.getOutputDir() + File.separator + mode;
        HarnessOutputDir.ensureExists(sceneOutputDir);
        LOGGER.info("[Harness] Output directory: " + sceneOutputDir);

        // Resolve the output name prefix: --output-name overrides the default (scene name)
        String outputName = config.getOutputName() != null ? config.getOutputName() : mode;
        LOGGER.info("[Harness] Output name prefix: " + outputName);
        RenderDoc.captureTo(Path.of(sceneOutputDir, "renderdoc", outputName));

        HarnessContext ctx = null;
        boolean shouldShutdown = true;
        try {
            // CrystalGUI's start needs no window or platform, and the loading screen waits on it: beside both
            CgUiStart.ahead();
            // The window first: a Vulkan device presents to it, so it must exist before the platform does.
            ctx = HarnessContext.create(config.getWidth(), config.getHeight(), !config.getRhi().equals("vulkan"));
            HarnessWindow.setTitle(mode + " [" + (config.getRhi().equals("vulkan") ? "vk" : config.getRhi()) + "]");
            // Registers input and sound along with the GL services -- one bundle, so the UI cannot
            // come up with a working backend and no keyboard.
            PlatformServiceHarness.onPreInit(config.getRhi(), ctx.getScreenWidth(), ctx.getScreenHeight());
            // The trace's run directory, as a game's pre-init opens it: its log, and report.txt at the end.
            CgTraceRun.open();
            // The cursor adapter is a TOOLKIT service, so it comes from CrystalGraphics' LWJGL 3 tier
            // rather than from a copy of our own. CrystalGUI's CursorService turns its keywords into
            // pictures and finds this through the slot; nothing here names either side of that.
            CgPlatform.provide(CgCursorService.SERVICE, new GlfwCursorService(HarnessWindow::handle));
            CgPlatform.provide(CgDisplayScale.SERVICE, new GlfwDisplayScale(HarnessWindow::handle));
            CgPlatform.provide(CgHostWindow.HOST, new GlfwHostWindow(HarnessWindow::handle));
            // CgCameraShake's offset, applied by HarnessWorld while C has it on.
            CgPlatform.provide(CgCameraManager.HOST, HarnessCameraShake.INSTANCE);
            // The engine's sound, on the default device: what a scene's CgAudioEngine plays sequences and cues through.
            CgPlatform.provide(CgAudioOutput.SERVICE, new Lwjgl3AudioOutput(() -> null));
            CgPlatform.provide(CgAudioDecoder.SERVICE, new StbVorbisDecoder());
            CgLoadTracker.key(mode);   // the bar's history is the last load of this scene
            CgEngineLifecycle.ensureGraphicsContext(ctx.getScreenWidth(), ctx.getScreenHeight());
            //HarnessDiagnostics.logStartup(ctx);

            // Populate context with all configuration — single source of truth
            ctx.setOutputSettings(new OutputSettings(sceneOutputDir, outputName));
            ctx.setSceneConfig(config);

            // Resolve world settings once from WorldConfig defaults and freeze
            // them for the entire run. No rendering code should call
            // WorldConfig.get() after this point.
            ctx.setWorldSettings(WorldSettings.resolveFromDefaults());

            // Armed here rather than at process start: the cap is on the SCENE, and everything above this
            // point is context creation and shader compilation, which varies by machine and is not what a
            // caller is trying to bound. Applies to every scene, interactive or managed.
            HarnessDeadline.arm(config.getSeconds());

            if (entry.getDescriptor().checksPixels()) CgView.main().override(CgSceneRenderer.SKIP_UNREADY, false);
            HarnessSceneLifecycle scene = entry.getFactory().create();
            boolean isInteractiveMode =
                    entry.getDescriptor().getLifecycleMode() == SceneDescriptor.LifecycleMode.INTERACTIVE;

            if (isInteractiveMode) {
                if (!(scene instanceof InteractiveSceneLifecycle)) {
                    throw new IllegalStateException(
                            "Mode '" + mode + "' is INTERACTIVE but scene does not implement InteractiveSceneLifecycle: "
                                    + scene.getClass().getName());
                }
                InteractiveSceneLifecycle interactive = (InteractiveSceneLifecycle) scene;
                InteractiveSceneRunner runner = new InteractiveSceneRunner(interactive, ctx);
                runner.run();
                shouldShutdown = runner.shouldShutdown();
            } else {
                scene.init(ctx);
                try {
                    scene.render(ctx, FrameInfo.SINGLE_FRAME);
                    PlatformServiceHarness.endDeviceFrame();
                } finally {
                    scene.dispose();
                }
            }
            String device = PlatformServiceHarness.deviceReport();
            if (device != null) LOGGER.info("[Harness] device: " + device);
            CgEngineLifecycle.shutdown();

            LOGGER.info("[Harness] Mode '" + mode + "' completed successfully.");
        } catch (Exception e) {
            System.err.println("ERROR: Harness failed in mode '" + mode + "': " + e.getMessage());
            e.printStackTrace();
            System.exit(2);
        } finally {
            PlatformServiceHarness.shutdown();
            if (ctx != null) {
                ctx.destroy();
            }
            LOGGER.info("[Harness] Shutdown complete.");
        }

        if (!shouldShutdown) {
            LOGGER.info("[Harness] Scene requested no shutdown — returning.");
        }
    }

    /**
     * Leaves the kits unmounted for a scene that plays none, before anything reads them: the engine's own character kit,
     * whose actor prefabs would otherwise load behind the loading screen, and the kit folders.
     */
    private static void mountKits(SceneDescriptor scene) {
        if (scene.playsKits()) return;
        if (!scene.usesEngineKit()) skipAssets("gokukit");
        String kits = System.getProperty("harness.kitRoots");
        String roots = System.getProperty("crystalgraphics.resourceOverrideDirs");
        if (kits == null || roots == null) return;
        List<String> kept = new ArrayList<>(Arrays.asList(roots.split(File.pathSeparator)));
        kept.removeAll(Arrays.asList(kits.split(File.pathSeparator)));
        System.setProperty("crystalgraphics.resourceOverrideDirs", String.join(File.pathSeparator, kept));
    }

    /** Leaves {@code namespace} unmounted, with whatever the command line already skips. */
    private static void skipAssets(String namespace) {
        String skipped = System.getProperty("crystalgraphics.assets.skip", "");
        System.setProperty("crystalgraphics.assets.skip", skipped.isEmpty() ? namespace : skipped + "," + namespace);
    }

    static HarnessConfig createConfigForMode(String mode, String[] args) {
        return createConfig(mode, args);
    }

    private static HarnessConfig createConfig(String mode, String[] args) {
        HarnessConfig config;
        if ("atlas-dump".equals(mode)) {
            config = AtlasDumpConfig.create(args);
        } else if ("text-2d".equals(mode)
                || "text-3d".equals(mode)) {
            // All text-related scenes share TextSceneConfig for font-size-px,
            // text content, and other text-rendering parameters.
            config = TextSceneConfig.create(args);
        } else {
            config = new HarnessConfig();
            config.applySystemProperties();
            config.applyCliArgs(HarnessConfig.parseCliArgs(args));
        }
        // Ensure --output-name is always propagated regardless of config type
        java.util.Map<String, String> parsedArgs = HarnessConfig.parseCliArgs(args);
        if (parsedArgs.containsKey("output-name") && config.getOutputName() == null) {
            config.setOutputName(parsedArgs.get("output-name"));
        }
        return config;
    }

    private static void printHelp(SceneRegistry registry) {
        System.out.println("CrystalGraphics Debug Harness");
        System.out.println();
        System.out.println("Usage: --mode=<mode> [options]");
        System.out.println("       --list          List all available modes");
        System.out.println("       --help          Show this help");
        System.out.println();
        System.out.println("Common options:");
        System.out.println("  --output-dir=<dir>     Output directory (default: gl-debug-harness/harness-output)");
        System.out.println("  --output-name=<prefix> Custom filename prefix for outputs (default: scene name)");
        System.out.println("  --font-path=<path>     Font file path (default: system font)");
        System.out.println("  --width=<n>            Width in pixels (default: 800)");
        System.out.println("  --height=<n>           Height in pixels (default: 600)");
        System.out.println("  --rhi=gl|vulkan          The device the engine draws through (default: gl). vulkan: CrystalGraphics'");
        System.out.println("                         own Vulkan device, presenting to the window, its validation layer on");
        System.out.println("  --renderdoc[=<library>] Attach RenderDoc's in-app API (default library: its install path);");
        System.out.println("                         captures go to harness-output/<scene>/renderdoc/, F12 or RenderDoc.java");
        System.out.println("  --seconds=<n>          Stop the scene after n seconds (default: run until closed).");
        System.out.println("                         Honoured by EVERY scene. Use it for any unattended run --");
        System.out.println("                         an interactive scene otherwise never returns. Fractional");
        System.out.println("                         values are allowed; exit code is 0 on reaching the cap.");
        System.out.println();
        System.out.println("Text-scene options:");
        System.out.println("  --pose-scale=<f>                 PoseStack scale factor (default: 1.0)");
        System.out.println("  --scales=<f,f,...>               Comma-separated scales for multi-scale comparison");
        System.out.println("  --output-filename=<name.png>     Custom output filename (default: text-scene.png)");
        System.out.println("  --text=<string>                  Test string");
        System.out.println("  --font-size-px=<n>               Font size in px (default: 32)");
        System.out.println("  --gui-scale=<n>                  Simulated MC GUI scale factor (default: 1)");
        System.out.println("  --mtsdf=<true|false>             Force MTSDF runtime rendering for distance-field text (default: false)");
        System.out.println();
        System.out.println("Atlas options (atlas-dump mode):");
        System.out.println("  --atlas-type=<bitmap|msdf|mtsdf|both>  Atlas type (default: both)");
        System.out.println("  --atlas-size=<n>                 Atlas texture size (default: 512)");
        System.out.println("  --bitmap-px-size=<n>             Bitmap atlas font size in px (default: 24)");
        System.out.println("  --msdf-px-size=<n>               MSDF atlas font size in px (default: 32, min: 32)");
        System.out.println("  --msdf-atlas-scale=<n>           MSDF atlas generation scale in px/EM (default: 64)");
        System.out.println("  --msdf-px-range=<f>              MSDF pixel range (default: 2.0)");
        System.out.println("  --font-size-px=<n>               Shared font size (overrides both bitmap/msdf)");
        System.out.println("  --text=<string>                  Test string");
        System.out.println();
        System.out.println("Parity / overflow options (atlas-dump mode):");
        System.out.println("  --parity-prewarm=<true|false>    Deterministic MSDF prewarm for parity (default: false)");
        System.out.println("  --prewarm-bitmap=<true|false>    Deterministic bitmap prewarm (default: false)");
        System.out.println("  --dump-all-pages=<true|false>    Dump all atlas pages, not just the first (default: false)");
        System.out.println("  --atlas-page-size=<n>            Override per-page atlas size (default: auto)");
        System.out.println("  --verify-msdf=<true|false>       Run CPU-side MSDF reconstruction verification (default: false)");
        System.out.println("  --msdf-verify-reference-px=<n>   Reference grayscale render size in px (default: 48)");
        System.out.println("  --msdf-verify-reconstruction-threshold=<f>  Reconstruction alpha threshold in [0,1] (default: 0.5)");
        System.out.println("  --msdf-verify-reference-threshold=<f>       Reference alpha threshold in [0,1] (default: 0.5)");
        System.out.println("  --msdf-verify-max-mismatch-ratio=<f>        Maximum allowed mismatch ratio in [0,1] (default: 0.02)");
        System.out.println("  --msdf-verify-dump-passing=<true|false>     Dump artifacts for passing glyphs too (default: false)");
        System.out.println("  --msdf-overlap-support=<true|false>         Enable overlap support during MSDF generation (default: true)");
        System.out.println("  --msdf-error-correction-mode=<n>            Error correction mode integer (default: 2)");
        System.out.println("  --msdf-distance-check-mode=<n>              Distance check mode integer (default: 1)");
        System.out.println("  --msdf-min-deviation-ratio=<f>              Minimum deviation ratio (default: 1.111111...)");
        System.out.println("  --msdf-min-improve-ratio=<f>                Minimum improvement ratio (default: 1.111111...)");
        System.out.println("  --msdf-spacing-px=<n>                       Atlas spacing in pixels (default: 0)");
        System.out.println("  --msdf-miter-limit=<f>                      Miter limit for layout bounds (default: 1.0)");
        System.out.println("  --msdf-align-origin-x=<true|false>          Pixel-align origin on X (default: false)");
        System.out.println("  --msdf-align-origin-y=<true|false>          Pixel-align origin on Y (default: true)");
        System.out.println("  --msdf-edge-coloring-mode=<simple|ink_trap|distance>  Edge coloring strategy (default: ink_trap)");
        System.out.println("  --msdf-edge-coloring-angle=<f>              Edge coloring angle threshold (default: 3.0)");
        System.out.println();
        System.out.println("Available modes:");
        printList(registry);
    }

    private static void printList(SceneRegistry registry) {
        List<SceneRegistry.Entry> entries = registry.allEntries();
        int maxIdLen = 0;
        for (SceneRegistry.Entry e : entries) {
            maxIdLen = Math.max(maxIdLen, e.getDescriptor().getId().length());
        }

        System.out.println();
        System.out.println("Rendering Scenes:");
        for (SceneRegistry.Entry e : entries) {
            SceneDescriptor d = e.getDescriptor();
            if (d.getCategory() == SceneDescriptor.Category.SCENE) {
                System.out.printf("  %-" + (maxIdLen + 2) + "s %s [%s]%n",
                        d.getId(), d.getDescription(), d.getLifecycleMode());
            }
        }

        System.out.println();
        System.out.println("Diagnostic Tools:");
        for (SceneRegistry.Entry e : entries) {
            SceneDescriptor d = e.getDescriptor();
            if (d.getCategory() == SceneDescriptor.Category.DIAGNOSTIC_TOOL) {
                System.out.printf("  %-" + (maxIdLen + 2) + "s %s%n",
                        d.getId(), d.getDescription());
            }
        }
        System.out.println();
    }
}
