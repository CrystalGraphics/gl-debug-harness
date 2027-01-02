package com.crystalgraphics.platform;

import com.crystalgraphics.mc.render.CgHostPictures;
import com.crystalgraphics.mc.entity.CgClientEntities;
import com.crystalgraphics.mc.entity.CgStandInEntities;
import com.crystalgraphics.platform.world.CgLevels;
import com.crystalgraphics.mc.render.CgStandInPictures;
import com.crystalgraphics.mc.render.item.CgItemIcons;
import com.crystalgraphics.mc.render.tooltip.CgTooltips;
import com.crystalgraphics.mc.render.tooltip.CgStandInTooltips;
import com.crystalgraphics.mc.render.block.CgBlockPictures;
import com.crystalgraphics.mc.render.block.CgStandInBlockPictures;
import com.crystalgraphics.mc.render.entity.CgEntityPictures;
import com.crystalgraphics.mc.render.entity.CgStandInEntityPictures;
import com.crystalgraphics.mc.render.world.CgPocketLevel;
import com.crystalgraphics.mc.render.world.CgStandInPocketLevels;
import com.crystalgraphics.mc.render.item.CgStandInItemIcons;
import com.crystalgraphics.render.CgDepthConvention;
import com.crystalgraphics.platform.gl.driver.CgGLDriver;
import com.crystalgraphics.platform.gl.driver.GLC;
import com.crystalgraphics.platform.rhi.CgDeviceSection;
import com.crystalgraphics.lifecycle.CgEngineLifecycle;
import com.crystalgraphics.platform.world.CgWorldBegin;
import com.crystalgraphics.harness.HarnessExtensions;
import com.crystalgraphics.harness.runtime.HarnessWindow;
import com.crystalgraphics.job.CgJob;
import com.crystalgraphics.job.CgJobLane;
import com.crystalgraphics.lifecycle.CgGraphicsLifecycle;
import com.crystalgraphics.lwjgl3.ClipboardGlfw;
import com.crystalgraphics.lwjgl3.InputGlfw;
import com.crystalgraphics.platform.CgDesktopLibrary;
import com.crystalgraphics.platform.input.CgClipboard;
import com.crystalgraphics.lwjgl3.GlfwNativeWindow;
import com.crystalgraphics.platform.input.CgInput;
import com.crystalgraphics.platform.input.CgInputListener;
import com.crystalgraphics.platform.input.CgInputStage;
import com.crystalgraphics.platform.input.CgKeyBindings;
import com.crystalgraphics.platform.input.CgKeyCodes;
import com.crystalgraphics.platform.input.CgSystemInput;
import com.crystalgraphics.trace.CgTrace;
import com.crystalgraphics.util.trace.CgChannels;
import com.crystalgraphics.lwjgl3.Lwjgl3GLDriver;
import com.crystalgraphics.platform.rhi.CgRHI;
import com.crystalgraphics.platform.gl.CgGLDevice;
import com.crystalgraphics.platform.service.CgCacheDirectory;
import com.crystalgraphics.vulkan.CgVulkanDevice;
import com.crystalgraphics.vulkan.host.CgVulkanHost;
import com.crystalgraphics.vulkan.host.CgVulkanImage;
import com.crystalgraphics.vulkan.host.OwnedVulkanHost;
import com.crystalgraphics.platform.gl.pipeline.GLNativeGlslCompiler;
import com.crystalgraphics.platform.gl.pipeline.GLNativeTranslator;
import com.crystalgraphics.vulkan.shader.ShadercGlslCompiler;
import com.crystalgraphics.vulkan.shader.SpvcGlslTranslator;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkInstance;
import org.lwjgl.vulkan.VkPhysicalDevice;
import org.lwjgl.vulkan.VkQueue;

/**
 * The harness as a host: its platform services, the device it runs ({@code --rhi=gl|vulkan}) and the host section
 * round each frame ({@link CgDeviceSection}). The one layer of the harness that speaks to a device directly, as a
 * Minecraft host's platform classes do.
 *
 * <pre>{@code
 * PlatformServiceHarness.onPreInit("vulkan", w, h);   // after the window exists
 * CgDeviceSection.begin();                            // each frame: the host section
 * try { frame(); } finally { CgDeviceSection.end(); }
 * PlatformServiceHarness.endFrame();                  // the engine's frame tick, then the device's frame
 * PlatformServiceHarness.shutdown();                  // before the window goes
 * }</pre>
 */
public final class PlatformServiceHarness implements CgPlatformService {
    
    // ── Singleton ─────────────────────────────────────────────────────────────
    private static PlatformServiceHarness INSTANCE;
    
    public static void init() {
        if (INSTANCE != null) return;
        INSTANCE = new PlatformServiceHarness();
        // No camera hook: the world's frame runs at the first opaque firing, after the scene's own logic, as before.
        CgWorldBegin.atStage();
    }
    public static PlatformServiceHarness getInstance() { if (INSTANCE == null) init(); return INSTANCE;}
    
    // ── --rhi=gl and --rhi=vulkan ─────────────────────────────────────────────
    private OwnedVulkanHost vulkanHost;
    private boolean vulkanValidated;
    private CgVulkanDevice vulkanDevice;
    private CgGLDevice glDevice;
    
    // ── Lifecycle ─────────────────────────────────────────────────────────────

    /**
     * FML preInit phase. Constructs and registers all platform services with {@link CgPlatform}.
     * Safe to call before any GL context exists.
     */
    public static void onPreInit() {
        onPreInit("gl", 0, 0);
    }

    /**
     * @param rhi {@code gl}: the GL device in the window's context; {@code vulkan}: CrystalGraphics' Vulkan device,
     *            presenting to the window, which must already exist
     */
    public static void onPreInit(String rhi, int width, int height) {
        PlatformServiceHarness p = getInstance();
        if (rhi.equals("vulkan")) {
            // -Dcrystalgraphics.harness.vulkanValidation=false for a timing run: the layer checks every command.
            boolean validate = !"false".equals(System.getProperty("crystalgraphics.harness.vulkanValidation"));
            p.vulkanValidated = validate;
            p.vulkanHost = new OwnedVulkanHost(HarnessWindow.handle(), validate);
            p.vulkanDevice = new CgVulkanDevice(new PresentTimed(p.vulkanHost), width, height, CgCacheDirectory.of("vulkan"))
                    .install(new ShadercGlslCompiler(CgCacheDirectory.of("spirv")));
        } else {
            // The GL device owns the window's context: nothing else draws in it. Under crystalgraphics.shader.native the
            // driver compiles, as a GL-era Minecraft's first start does
            boolean nativeGlsl = Boolean.getBoolean("crystalgraphics.shader.native");
            GLNativeTranslator translator = new GLNativeTranslator();
            if (!nativeGlsl) translator.spirv(new SpvcGlslTranslator());
            p.glDevice = new CgGLDevice(new Lwjgl3GLDriver(), translator, width, height, false);
            // As a game's GL host does (CgToolchainDevice): a run after the first loads its programs instead of compiling them
            p.glDevice.programCache(CgCacheDirectory.of("glprogram"), CgJob.executor(CgJobLane.BACKGROUND));
            p.glDevice.linkWorker();
            p.glDevice.install(nativeGlsl ? new GLNativeGlslCompiler(p.glDevice.driver())
                    : new ShadercGlslCompiler(CgCacheDirectory.of("spirv")));
        }
        CgPlatform.register(p);
        // The harness draws as the engine does, its window included: Unreal's reversed Z
        CgDepthConvention.host(true);
        CgDepthConvention.world(true);
        CgPlatform.provide(CgInput.HOST, new InputGlfw(HarnessWindow::handle, HarnessWindow::focused));
        CgPlatform.provide(CgClipboard.HOST, new ClipboardGlfw(HarnessWindow::handle));
        // No controls screen here: each binding is on its default key, with no screen up as a game's are
        CgPlatform.provide(CgKeyBindings.HOST, binding -> CgInputStage.WORLD.register(1000, new CgInputListener() {
            @Override
            public boolean key(CgSystemInput.Keyboard.Event event) {
                if (event.pressed() && !event.repeat() && binding.defaultKey() != CgKeyCodes.KEY_NONE
                        && event.key() == binding.defaultKey()) binding.press();
                return false;
            }
        }));
        // Over the toolkit's clipboard, where the library is on the classpath and loads (Windows so far)
        CgDesktopLibrary.installIfPresent(GlfwNativeWindow.of(HarnessWindow::handle), GlfwNativeWindow::display);
        // No Minecraft: pictures draw with the engine's own canvas, so everything above the draw point runs as in game
        // -Dcrystalgraphics.pictures.twoClears=true: drawn over black and white, as a GUI that writes alpha raw
        CgPlatform.provide(CgHostPictures.HOST, new CgStandInPictures(Boolean.getBoolean("crystalgraphics.pictures.twoClears")));
        CgPlatform.provide(CgItemIcons.HOST, new CgStandInItemIcons());
        CgPlatform.provide(CgTooltips.HOST, new CgStandInTooltips());
        CgPlatform.provide(CgClientEntities.HOST, new CgStandInEntities());
        CgPlatform.provide(CgLevels.HOST, CgStandInEntities.levels(CgLevels.Host.NONE));
        CgPlatform.provide(CgEntityPictures.HOST, new CgStandInEntityPictures());
        CgPlatform.provide(CgBlockPictures.HOST, new CgStandInBlockPictures());
        CgPlatform.provide(CgPocketLevel.HOST, new CgStandInPocketLevels());
        // No resource packs: CgIO reads the classpath and the asset roots
        // Always a client: the graphics start's GL-free work begins beside the rest of the harness's start
        CgEngineLifecycle.clientStarting();
        CgEngineLifecycle.preInit();   // every listener's pre-init, as a game's loader fires it; post-init is the graphics start's
        HarnessExtensions.start();     // and each project's own
        // NATIVE CONTENT IS NOT DECLARED HERE, and it used to be.
        //
        // `com.crystalgui.ui.elements.slot` lives only on core's `native-content-slots` branch, which
        // was never merged to master -- so this branch of the harness has not compiled against master
        // core since it was written, and `cgui-slot` went with it. The declaration is worth restoring
        // the moment that branch lands: a native-content slot refuses to paint on a platform that
        // never said whether it renders items, and the harness is genuinely such a platform, so
        // saying so out loud is what separates it from a loader that forgot.
    }

    /** The harness's host section: everything a frame draws is the engine's, so the section's close repairs nothing. */
    /** The device: its name, vendor and driver; null before {@link #onPreInit}. */
    public static CgRHI.Globals deviceInfo() {
        return CgRHI.installed() ? CgRHI.get().globals() : null;
    }

    /** The GL device's driver: the harness's own GL calls go through it. */
    private static CgGLDriver gl() {
        if (INSTANCE == null || INSTANCE.glDevice == null) throw new IllegalStateException("no GL device: --rhi=gl");
        return INSTANCE.glDevice.driver();
    }


    private static long presentNanos;

    /**
     * Time spent presenting since the last call, and reset: the owned host's {@code endFrame} — acquire, the copy
     * onto the swapchain image, submit, present and the frame fence. 0 on any other device.
     */
    public static long takePresentNanos() {
        long n = presentNanos;
        presentNanos = 0;
        return n;
    }

    /** The owned host, its {@code endFrame} timed: presentation, which a host inside Minecraft does not do. */
    private record PresentTimed(CgVulkanHost host) implements CgVulkanHost {
        @Override public VkInstance instance() { return host.instance(); }
        @Override public VkPhysicalDevice physicalDevice() { return host.physicalDevice(); }
        @Override public VkDevice device() { return host.device(); }
        @Override public VkQueue queue() { return host.queue(); }
        @Override public int queueFamily() { return host.queueFamily(); }
        @Override public int apiVersion() { return host.apiVersion(); }
        @Override public int framesInFlight() { return host.framesInFlight(); }
        @Override public VkCommandBuffer commandBuffer() { return host.commandBuffer(); }
        @Override public VkCommandBuffer setupCommandBuffer() { return host.setupCommandBuffer(); }
        @Override public long frameIndex() { return host.frameIndex(); }
        @Override public long retiredFrame() { return host.retiredFrame(); }
        @Override public void whenFrameRetired(long frame, Runnable action) { host.whenFrameRetired(frame, action); }
        @Override public boolean ownsSubmission() { return host.ownsSubmission(); }
        @Override public void submitAndWait() { host.submitAndWait(); }
        @Override public void waitRetired(long frame) { host.waitRetired(frame); }
        @Override public int validationErrors() { return host.validationErrors(); }
        @Override public boolean namesObjects() { return host.namesObjects(); }
        @Override public boolean bresenhamLines() { return host.bresenhamLines(); }
        @Override public boolean multiDrawIndirect() { return host.multiDrawIndirect(); }
        @Override public boolean indirectCount() { return host.indirectCount(); }
        @Override public boolean indirectFirstInstance() { return host.indirectFirstInstance(); }
        @Override public boolean drawParameters() { return host.drawParameters(); }
        @Override public boolean independentBlend() { return host.independentBlend(); }
        @Override public boolean bindless() { return host.bindless(); }
        @Override public boolean textureCompressionBC() { return host.textureCompressionBC(); }
        @Override public boolean externalMemoryWin32() { return host.externalMemoryWin32(); }
        @Override public boolean checkpoints() { return host.checkpoints(); }
        @Override public boolean deviceFault() { return host.deviceFault(); }
        @Override public boolean bufferAddresses() { return host.bufferAddresses(); }
        @Override public VkQueue[] queues() { return host.queues(); }
        @Override public boolean asyncCompute() { return host.asyncCompute(); }
        @Override public int asyncFamily() { return host.asyncFamily(); }
        @Override public void beginAsync() { host.beginAsync(); }
        @Override public long endAsync() { return host.endAsync(); }
        @Override public void waitAsync(long point) { host.waitAsync(point); }
        @Override public boolean asyncTransfer() { return host.asyncTransfer(); }
        @Override public int transferFamily() { return host.transferFamily(); }
        @Override public VkCommandBuffer transferCommandBuffer() { return host.transferCommandBuffer(); }
        @Override public long submitTransfers() { return host.submitTransfers(); }
        @Override public void waitTransfers(long point) { host.waitTransfers(point); }

        @Override
        public void endFrame(CgVulkanImage output) {
            long t0 = System.nanoTime();
            host.endFrame(output);
            presentNanos += System.nanoTime() - t0;
        }
    }

    /** Validation errors the Vulkan device has seen so far; 0 on any other device. */
    public static int validationErrors() {
        return INSTANCE == null || INSTANCE.vulkanDevice == null ? 0 : INSTANCE.vulkanDevice.validationErrors();
    }

    // ── GPU fences, for a probe timing the GPU against the CPU ────────────────

    /** A fence over everything issued so far; poll it with {@link #fenceSignalled}, then {@link #deleteFence}. */
    public static long fence() {
        return gl().glFenceSync();
    }

    /** Whether {@code fence}'s work has finished on the GPU; never waits. */
    public static boolean fenceSignalled(long fence) {
        return gl().glClientWaitSync(fence, 0, 0L) != GLC.GL_TIMEOUT_EXPIRED;
    }

    public static void deleteFence(long fence) {
        gl().glDeleteSync(fence);
    }

    /** Whether this run's device is Vulkan, where the fences above signal at the frame's submit and not before. */
    public static boolean vulkan() {
        return INSTANCE != null && INSTANCE.vulkanDevice != null;
    }

    /**
     * Waits until the GPU has finished everything issued so far, spinning: a Windows sleep wakes up to 15.6 ms late. GL
     * only: on Vulkan nothing is submitted mid-frame, so it would never return.
     */
    public static void finishGpu() {
        CgGLDriver gl = gl();
        long sync = gl.glFenceSync();
        int flags = GLC.GL_SYNC_FLUSH_COMMANDS_BIT;
        while (gl.glClientWaitSync(sync, flags, 0L) == GLC.GL_TIMEOUT_EXPIRED) flags = 0;
        gl.glDeleteSync(sync);
    }

    /** Copies the Vulkan device has recorded on its transfer queue so far; 0 on any other device or without one. */
    public static int transferCopies() {
        return INSTANCE == null || INSTANCE.vulkanDevice == null ? 0 : INSTANCE.vulkanDevice.transferCopies;
    }

    /** The device's surface follows the window's framebuffer. Nothing on GL. */
    public static void resizeSurface(int width, int height) {
        if (INSTANCE != null && INSTANCE.glDevice != null) INSTANCE.glDevice.resize(width, height);
        if (INSTANCE != null && INSTANCE.vulkanDevice != null) INSTANCE.vulkanDevice.resize(width, height);
    }

    /** Closes the Vulkan device and its host; before the window goes. Nothing otherwise. */
    public static void shutdown() {
        if (INSTANCE != null && INSTANCE.glDevice != null) {
            INSTANCE.glDevice.fromHost();
            INSTANCE.glDevice.close();
            INSTANCE.glDevice.toHost();
            INSTANCE.glDevice = null;
        }
        if (INSTANCE == null || INSTANCE.vulkanDevice == null) return;
        INSTANCE.vulkanDevice.close();
        // After the device, so what its teardown raised is counted.
        System.out.println("[Harness] vulkan after teardown: validationErrors=" + INSTANCE.vulkanHost.validationErrors());
        INSTANCE.vulkanHost.close();
        INSTANCE.vulkanDevice = null;
    }

    private static final int DEVICE_END = CgTrace.name("frame.deviceEnd");

    /** The frame's end, once a frame after everything drawn in it: the engine's frame tick, then the device's frame. */
    public static void endFrame() {
        CgGraphicsLifecycle.tickFrame();
        try (CgTrace.Zone z = CgTrace.zone(CgChannels.MISC, DEVICE_END)) {
            endDeviceFrame();
        }
    }

    /**
     * Ends the device's frame, once a frame after everything drawn in it: its frames retire what its draws used (its
     * rings, views, framebuffers) by fence, and the Vulkan device's submits and presents.
     */
    public static void endDeviceFrame() {
        if (INSTANCE == null) return;
        if (INSTANCE.vulkanDevice != null) INSTANCE.vulkanDevice.endFrame();
        else if (INSTANCE.glDevice != null) INSTANCE.glDevice.endFrame();
    }

    /** Whether this run's Vulkan device asked for the validation layer: its CPU times are the layer's, not ours. */
    public static boolean vulkanValidated() {
        return INSTANCE.vulkanHost != null && INSTANCE.vulkanValidated;
    }

    /** What the Vulkan device did over the run, for the log; null on GL. */
    public static String deviceReport() {
        if (INSTANCE == null || INSTANCE.vulkanDevice == null) return null;
        String device = INSTANCE.vulkanDevice.globals().name() + " barriers=" + INSTANCE.vulkanDevice.barriers()
                        + " pushes=" + INSTANCE.vulkanDevice.pushes + " pushWrites=" + INSTANCE.vulkanDevice.pushWrites + " pushesSkipped=" + INSTANCE.vulkanDevice.pushesSkipped
                        + " validationErrors=" + INSTANCE.vulkanDevice.validationErrors()
                        + " transferCopies=" + INSTANCE.vulkanDevice.transferCopies
                        + " transferBufferCopies=" + INSTANCE.vulkanDevice.transferBufferCopies
                        + " frameCopies=" + INSTANCE.vulkanDevice.frameCopies
                        + " frameCopyCalls=" + INSTANCE.vulkanDevice.frameCopyCalls;
        return "frames=" + INSTANCE.vulkanDevice.frameIndex() + " " + device;
    }
}
