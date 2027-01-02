package com.crystalgraphics.harness.runtime;

import com.crystalgraphics.platform.gl.GLDebug;
import com.crystalgraphics.platform.input.CgInput;
import com.crystalgraphics.platform.gl.CgDisabledExtensions;
import com.crystalgraphics.platform.input.CgKeyCodes;
import com.crystalgraphics.platform.input.CgMouseCodes;
import com.crystalgraphics.platform.input.CgSystemInput;

import org.lwjgl.glfw.Callbacks;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWErrorCallback;
import org.lwjgl.glfw.GLFWImage;
import org.lwjgl.glfw.GLFWNativeWin32;
import org.lwjgl.system.Platform;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL43C;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import javax.imageio.ImageIO;

/**
 * The harness's one window and GL context, on GLFW: creation, the frame's swap, poll and pacing, resize,
 * the cursor grab, and the input the runner hands to scenes.
 *
 * <pre>{@code
 * HarnessWindow.create(1920, 1080, "CrystalGraphics Debug Harness");
 * while (!HarnessWindow.shouldClose()) {
 *     HarnessWindow.pollEvents();
 *     for (CgSystemInput.Keyboard.Event key : HarnessWindow.drainKeyboard()) scene.consumeKeyboardEvent(key);
 *     for (CgSystemInput.Mouse.Event pointer : HarnessWindow.drainMouse()) scene.consumeMouseEvent(pointer);
 *     render();
 *     HarnessWindow.swapBuffers();
 *     HarnessWindow.sync(120);
 * }
 * HarnessWindow.destroy();
 * }</pre>
 *
 * <ul>
 *   <li>Static, like the LWJGL 2 {@code Display} it replaces: the harness has one window, and the platform
 *       services take {@link #handle()} as a supplier before the window exists (0 until {@link #create}).</li>
 *   <li>Sizes and pointer coordinates are the FRAMEBUFFER's, top-left origin, which is what every scene
 *       and {@code glViewport} expect; on a HiDPI display the window's own size is smaller.</li>
 *   <li>A key and its character arrive as two events, as GLFW reports them and as CrystalGUI's modern hosts
 *       deliver them: the key with no character, then the character with {@link CgKeyCodes#KEY_NONE}.</li>
 *   <li>Key state is read through {@code CgInput}, not from here.</li>
 * </ul>
 */
public final class HarnessWindow {

    private static long window;
    /** False for a window a Vulkan device presents to: no GL context, and no buffers of its own to swap. */
    private static boolean glContext = true;
    /** The window's icon: the engine's logo, beside its shaders. */
    private static final String ICON = "/assets/crystalgraphics/textures/gui/logo.png";
    private static int framebufferWidth;
    private static int framebufferHeight;
    private static boolean resized;
    private static volatile boolean focused = true;

    private static final ArrayDeque<CgSystemInput.Keyboard.Event> keyboard = new ArrayDeque<>();
    private static final ArrayDeque<CgSystemInput.Mouse.Event> mouse = new ArrayDeque<>();

    private static double cursorX;
    private static double cursorY;
    /** Pointer travel since {@link #takeMouseDelta} last read it, for a grabbed-cursor camera. */
    private static double travelX;
    private static double travelY;
    private static boolean grabbed;
    /** What the last {@link #setGrabbed} asked for: held back while another program's window is in front. */
    private static boolean grabWanted;

    private static long nextFrameNanos;

    /**
     * Asked for newest first. A driver grants the version asked rather than its newest, so asking for 3.3 on
     * a 4.6 card hides every 4.x path from {@code CgCapabilities}. 4.1 is macOS's ceiling.
     */
    private static final int[][] CORE_VERSIONS = coreVersions();

    /**
     * Newest first; {@code -Dcrystalgraphics.harness.gl=3.2} asks for that one alone, to stand in for a host's context
     * (3.2 core is Minecraft 1.17 to 1.21.4's, 4.1 core macOS's).
     */
    private static int[][] coreVersions() {
        String asked = System.getProperty("crystalgraphics.harness.gl");
        if (asked == null) return new int[][]{{4, 6}, {4, 5}, {4, 3}, {4, 1}, {3, 3}};
        String[] parts = asked.trim().split("[.]");
        return new int[][]{{Integer.parseInt(parts[0]), Integer.parseInt(parts[1])}};
    }

    private HarnessWindow() {}

    /**
     * The GL context's pending errors, drained and named; none for a Vulkan device's window. The host's own question of
     * its context, which nothing above this layer may ask it directly. @see com.crystalgraphics.harness.tool.DeviceErrors
     */
    public static List<String> drainGlErrors() {
        List<String> errors = new ArrayList<>();
        if (!glContext || window == 0L) return errors;
        for (int error; (error = GL11C.glGetError()) != GL11C.GL_NO_ERROR; ) {
            errors.add("0x" + Integer.toHexString(error) + " (" + glErrorName(error) + ")");
            if (errors.size() > 64) {
                errors.add("... (stopped after 64)");
                break;
            }
        }
        return errors;
    }

    /** Whether the window's context has {@code GL_FRAMEBUFFER_SRGB} on: a host's encode the engine must not double. */
    public static boolean framebufferSrgb() {
        return GL11C.glIsEnabled(GL30C.GL_FRAMEBUFFER_SRGB);
    }

    /** The context's version, vendor and renderer, as its driver names them; "none (Vulkan)" each without one. */
    public static String[] describeContext() {
        if (!glContext) return new String[]{"none (Vulkan)", "none (Vulkan)", "none (Vulkan)"};
        return new String[]{GL11C.glGetString(GL11C.GL_VERSION), GL11C.glGetString(GL11C.GL_VENDOR),
                GL11C.glGetString(GL11C.GL_RENDERER)};
    }

    private static String glErrorName(int error) {
        switch (error) {
            case GL11C.GL_INVALID_ENUM: return "GL_INVALID_ENUM";
            case GL11C.GL_INVALID_VALUE: return "GL_INVALID_VALUE";
            case GL11C.GL_INVALID_OPERATION: return "GL_INVALID_OPERATION";
            case GL11C.GL_STACK_OVERFLOW: return "GL_STACK_OVERFLOW";
            case GL11C.GL_STACK_UNDERFLOW: return "GL_STACK_UNDERFLOW";
            case GL11C.GL_OUT_OF_MEMORY: return "GL_OUT_OF_MEMORY";
            case GL30C.GL_INVALID_FRAMEBUFFER_OPERATION: return "GL_INVALID_FRAMEBUFFER_OPERATION";
            default: return "unknown";
        }
    }

    /**
     * A downlevel context lists only its keep-list's extensions, the rest removed by Mesa or disabled in the engine; one
     * in neither means Mesa now lists something {@code downlevel/mesa.txt} does not, and the context is not the one asked.
     */
    private static void checkDownlevel(String name) {
        Set<String> known = new HashSet<>(Arrays.asList(System.getProperty("crystalgraphics.harness.downlevel.keep", "").split(",")));
        known.addAll(Arrays.asList(CgDisabledExtensions.DISABLED.get().split("[,\\s]+")));
        Set<String> unknown = new TreeSet<>();
        int listed = GL11C.glGetInteger(GL30C.GL_NUM_EXTENSIONS);
        for (int i = 0; i < listed; i++) {
            String extension = GL30C.glGetStringi(GL11C.GL_EXTENSIONS, i);
            if (!known.contains(extension)) unknown.add(extension);
        }
        if (!unknown.isEmpty()) {
            throw new IllegalStateException("downlevel " + name + ": Mesa lists " + unknown
                    + ", which gl-debug-harness/downlevel/mesa.txt does not; add them there");
        }
        System.out.println("[harness] downlevel " + name + ": " + GL11C.glGetString(GL11C.GL_VERSION) + " on "
                + GL11C.glGetString(GL11C.GL_RENDERER) + ", " + listed + " extensions listed");
    }

    /**
     * Opens the window and makes current the newest OpenGL core context the driver grants, 4.6 down to 3.3.
     *
     * @throws IllegalStateException when GLFW cannot start or the driver refuses the context
     */
    public static void create(int width, int height, String title) {
        create(width, height, title, true);
    }

    /** @param gl false for a Vulkan device's window: no context, and {@link #swapBuffers()} does nothing */
    public static void create(int width, int height, String title, boolean gl) {
        GLFWErrorCallback.createPrint(System.err).set();
        // Mesa's, for a downlevel context (build.gradle.kts): loaded first, GLFW's and LWJGL's loads find it.
        String opengl32 = System.getProperty("crystalgraphics.harness.opengl32");
        if (gl && opengl32 != null) System.load(opengl32);
        if (!GLFW.glfwInit()) throw new IllegalStateException("GLFW failed to initialise");
        glContext = gl;
        if (!gl) {
            GLFW.glfwDefaultWindowHints();
            GLFW.glfwWindowHint(GLFW.GLFW_CLIENT_API, GLFW.GLFW_NO_API);
            GLFW.glfwWindowHint(GLFW.GLFW_RESIZABLE, GLFW.GLFW_TRUE);
            GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
            window = GLFW.glfwCreateWindow(width, height, title, 0L, 0L);
            if (window == 0L) {
                GLFW.glfwTerminate();
                throw new IllegalStateException("GLFW could not create a " + width + "x" + height + " window");
            }
            afterCreate();
            return;
        }

        // A refused version is expected on the way down; only the last refusal is worth printing.
        GLFWErrorCallback print = GLFW.glfwSetErrorCallback(null);
        for (int[] version : CORE_VERSIONS) {
            GLFW.glfwDefaultWindowHints();
            GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR, version[0]);
            GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR, version[1]);
            GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_PROFILE, GLFW.GLFW_OPENGL_CORE_PROFILE);
            // macOS hands out a core context above 2.1 only when it is forward-compatible.
            GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_FORWARD_COMPAT, GLFW.GLFW_TRUE);
            GLFW.glfwWindowHint(GLFW.GLFW_RESIZABLE, GLFW.GLFW_TRUE);
            GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
            // The driver's performance messages (crystalgraphics.gl.debugPerf) come only from a debug context.
            if (GLDebug.DEBUG_PERF.get() || SYNCHRONOUS) {
                GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_DEBUG_CONTEXT, GLFW.GLFW_TRUE);
            }
            if (version == CORE_VERSIONS[CORE_VERSIONS.length - 1]) GLFW.glfwSetErrorCallback(print);
            window = GLFW.glfwCreateWindow(width, height, title, 0L, 0L);
            if (window != 0L) break;
        }
        GLFW.glfwSetErrorCallback(print);
        if (window == 0L) {
            GLFW.glfwTerminate();
            throw new IllegalStateException("GLFW could not create a " + width + "x" + height
                    + " window with an OpenGL core context of " + CORE_VERSIONS[CORE_VERSIONS.length - 1][0] + "."
                    + CORE_VERSIONS[CORE_VERSIONS.length - 1][1] + " or newer");
        }
        GLFW.glfwMakeContextCurrent(window);
        GL.createCapabilities();
        if (SYNCHRONOUS) {
            GL11C.glEnable(GL43C.GL_DEBUG_OUTPUT);
            GL11C.glEnable(GL43C.GL_DEBUG_OUTPUT_SYNCHRONOUS);
        }
        String downlevel = System.getProperty("crystalgraphics.harness.downlevel");
        if (downlevel != null) checkDownlevel(downlevel);
        // Unsynchronised, as LWJGL 2's Display was: sync(fps) paces the loop.
        GLFW.glfwSwapInterval(0);
        afterCreate();
    }

    /**
     * {@code -Dcrystalgraphics.harness.glSynchronous=true}: the driver does each call's work inside the call, not on a
     * thread of its own, so a profile's zones hold what their GL calls cost instead of the next fence holding all of
     * it. For finding which calls cost, never for a frame rate.
     */
    private static final boolean SYNCHRONOUS = Boolean.getBoolean("crystalgraphics.harness.glSynchronous");

    /** The size and input callbacks, the same for either kind of window. */
    private static void afterCreate() {
        int[] w = new int[1];
        int[] h = new int[1];
        GLFW.glfwGetFramebufferSize(window, w, h);
        framebufferWidth = w[0];
        framebufferHeight = h[0];

        GLFW.glfwSetFramebufferSizeCallback(window, (win, fw, fh) -> {
            if (fw == 0 || fh == 0) return;   // minimised: keep drawing at the last real size
            framebufferWidth = fw;
            framebufferHeight = fh;
            resized = true;
        });
        GLFW.glfwSetKeyCallback(window, (win, key, scancode, action, mods) -> {
            int local = CgInput.key(key);
            keyboard.add(new CgSystemInput.Keyboard.Event((char) 0, local, action != GLFW.GLFW_RELEASE,
                    action == GLFW.GLFW_REPEAT, System.currentTimeMillis()));
        });
        GLFW.glfwSetCharCallback(window, (win, codepoint) -> {
            for (char c : Character.toChars(codepoint)) {
                keyboard.add(new CgSystemInput.Keyboard.Event(c, CgKeyCodes.KEY_NONE, true, false,
                        System.currentTimeMillis()));
            }
        });
        GLFW.glfwSetCursorPosCallback(window, (win, x, y) -> {
            double scale = framebufferScale();
            double fx = x * scale;
            double fy = y * scale;
            travelX += fx - cursorX;
            travelY += fy - cursorY;
            int dx = (int) Math.round(fx - cursorX);
            int dy = (int) Math.round(fy - cursorY);
            cursorX = fx;
            cursorY = fy;
            mouse.add(new CgSystemInput.Mouse.Event((int) fx, (int) fy, dx, dy, CgMouseCodes.NONE, false, 0f, -1L));
        });
        GLFW.glfwSetMouseButtonCallback(window, (win, button, action, mods) ->
                mouse.add(new CgSystemInput.Mouse.Event((int) cursorX, (int) cursorY, 0, 0,
                        CgInput.mouseButton(button), action == GLFW.GLFW_PRESS, 0f,
                        System.currentTimeMillis())));
        GLFW.glfwSetScrollCallback(window, (win, dx, dy) -> {
            // GLFW reports a roll away from the user as positive; the event's convention is the reverse.
            mouse.add(new CgSystemInput.Mouse.Event((int) cursorX, (int) cursorY, 0, 0, CgMouseCodes.NONE, false,
                    (float) -dy, -1L));
        });

        GLFW.glfwSetWindowFocusCallback(window, (win, now) -> focused = now);
        setIcon();
        // Background runs (gates, sweeps) never show the window: no white first frame raised over the user's.
        if (!Boolean.getBoolean("crystalgraphics.harness.background")) GLFW.glfwShowWindow(window);
    }

    /** The engine's logo as the window's icon, at the sizes Windows asks for (title bar, taskbar, Alt+Tab). */
    private static void setIcon() {
        BufferedImage logo;
        try (InputStream in = HarnessWindow.class.getResourceAsStream(ICON)) {
            logo = in == null ? null : ImageIO.read(in);
        } catch (IOException e) {
            logo = null;
        }
        if (logo == null) return;
        int[] sizes = {16, 32, 48, 256};
        GLFWImage.Buffer images = GLFWImage.malloc(sizes.length);
        ByteBuffer[] pixels = new ByteBuffer[sizes.length];
        try {
            for (int i = 0; i < sizes.length; i++) {
                int n = sizes[i];
                BufferedImage scaled = new BufferedImage(n, n, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = scaled.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                g.drawImage(logo.getScaledInstance(n, n, Image.SCALE_SMOOTH), 0, 0, null);
                g.dispose();
                ByteBuffer rgba = pixels[i] = MemoryUtil.memAlloc(n * n * 4);
                for (int y = 0; y < n; y++) {
                    for (int x = 0; x < n; x++) {
                        int argb = scaled.getRGB(x, y);
                        rgba.put((byte) (argb >> 16)).put((byte) (argb >> 8)).put((byte) argb).put((byte) (argb >>> 24));
                    }
                }
                rgba.flip();
                images.position(i).width(n).height(n).pixels(rgba);
            }
            images.position(0);
            GLFW.glfwSetWindowIcon(window, images);   // copies the pixels
        } finally {
            for (ByteBuffer b : pixels) MemoryUtil.memFree(b);
            images.free();
        }
    }

    /** Whether the window has the keyboard, as its focus callback last said. Any thread. */
    public static boolean focused() {
        return focused;
    }

    /** The GLFW handle, or 0 before {@link #create}. What the platform's input and cursor services read. */
    public static long handle() {
        return window;
    }

    public static boolean shouldClose() {
        return window != 0L && GLFW.glfwWindowShouldClose(window);
    }

    public static void pollEvents() {
        GLFW.glfwPollEvents();
        if (grabWanted && !grabbed) applyGrab();
    }

    public static void swapBuffers() {
        if (glContext) GLFW.glfwSwapBuffers(window);
    }

    /** Whether the window has keyboard focus. */
    public static boolean isFocused() {
        return GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_FOCUSED) == GLFW.GLFW_TRUE;
    }

    /** Whether the window has a GL context: false when a Vulkan device presents to it. */
    public static boolean hasGlContext() {
        return glContext;
    }

    /**
     * Sleeps until the next frame is due at {@code fps}, as LWJGL 2's {@code Display.sync} did. A loop that
     * has fallen behind starts again from now rather than racing to catch up.
     */
    public static void sync(int fps) {
        long frame = 1_000_000_000L / fps;
        long now = System.nanoTime();
        if (nextFrameNanos == 0L || now - nextFrameNanos > frame) {
            // Behind by more than a frame: re-anchor and do not sleep, or every overrun frame is doubled.
            nextFrameNanos = now;
            return;
        }
        nextFrameNanos += frame;
        long wait;
        while ((wait = nextFrameNanos - System.nanoTime()) > 0L) {
            if (wait > 2_000_000L) {
                try {
                    Thread.sleep((wait - 1_000_000L) / 1_000_000L);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            } else {
                Thread.onSpinWait();
            }
        }
    }

    /** Resizes the window; the framebuffer callback follows, and the runner's resize handling with it. */
    public static void setSize(int width, int height) {
        GLFW.glfwSetWindowSize(window, width, height);
    }

    public static void setTitle(String title) {
        if (window != 0L) GLFW.glfwSetWindowTitle(window, title);
    }

    /** Framebuffer width in pixels. */
    public static int width() {
        return framebufferWidth;
    }

    /** Framebuffer height in pixels. */
    public static int height() {
        return framebufferHeight;
    }

    /** Whether the framebuffer changed size since the last call, which clears it. */
    public static boolean takeResized() {
        boolean was = resized;
        resized = false;
        return was;
    }

    private static final List<CgSystemInput.Mouse.Event> scriptedMouse = new ArrayList<>();
    private static final List<CgSystemInput.Keyboard.Event> scriptedKeyboard = new ArrayList<>();

    /**
     * Queues a pointer event a script made, dispatched next frame the way a real one is, in unattended runs too.
     *
     * <pre>{@code
     * HarnessWindow.script(new CgSystemInput.Mouse.Event(800, 450, 0, 0, 0, true, 0f, System.currentTimeMillis()));
     * }</pre>
     */
    public static void script(CgSystemInput.Mouse.Event event) {
        scriptedMouse.add(event);
    }

    /** As {@link #script(CgSystemInput.Mouse.Event)}, for a key or a typed character. */
    public static void script(CgSystemInput.Keyboard.Event event) {
        scriptedKeyboard.add(event);
    }

    public static List<CgSystemInput.Mouse.Event> drainScriptedMouse() {
        List<CgSystemInput.Mouse.Event> events = new ArrayList<>(scriptedMouse);
        scriptedMouse.clear();
        return events;
    }

    public static List<CgSystemInput.Keyboard.Event> drainScriptedKeyboard() {
        List<CgSystemInput.Keyboard.Event> events = new ArrayList<>(scriptedKeyboard);
        scriptedKeyboard.clear();
        return events;
    }

    /** The keyboard events since the last drain, oldest first. */
    public static List<CgSystemInput.Keyboard.Event> drainKeyboard() {
        List<CgSystemInput.Keyboard.Event> events = new ArrayList<>(keyboard);
        keyboard.clear();
        return events;
    }

    /** The pointer events since the last drain, oldest first. */
    public static List<CgSystemInput.Mouse.Event> drainMouse() {
        List<CgSystemInput.Mouse.Event> events = new ArrayList<>(mouse);
        mouse.clear();
        return events;
    }

    /**
     * Hides and captures the cursor for a mouse-look camera, or gives it back. A capture asked while another
     * program's window is in front waits until this one is.
     */
    public static void setGrabbed(boolean grab) {
        grabWanted = grab;
        applyGrab();
    }

    private static void applyGrab() {
        grabbed = grabWanted && inFront();
        if (window != 0L) {
            GLFW.glfwSetInputMode(window, GLFW.GLFW_CURSOR,
                    grabbed ? GLFW.GLFW_CURSOR_DISABLED : GLFW.GLFW_CURSOR_NORMAL);
        }
        takeMouseDelta();
    }

    /** Windows' GetForegroundWindow, which LWJGL does not bind; null elsewhere. */
    private static final MethodHandle FOREGROUND = Platform.get() != Platform.WINDOWS ? null
            : Linker.nativeLinker().downcallHandle(
                    SymbolLookup.libraryLookup("user32", Arena.global()).find("GetForegroundWindow").orElseThrow(),
                    FunctionDescriptor.of(ValueLayout.ADDRESS));

    /**
     * Whether this is the window the user is in. GLFW's own focus on Windows is the thread's active window, true
     * of a new window Windows did not bring forward, and a cursor captured then is fenced into a window behind.
     */
    private static boolean inFront() {
        if (window == 0L || FOREGROUND == null) return window != 0L && isFocused();
        try {
            MemorySegment front = (MemorySegment) FOREGROUND.invokeExact();
            return front.address() == GLFWNativeWin32.glfwGetWin32Window(window);
        } catch (Throwable e) {
            throw new IllegalStateException("GetForegroundWindow failed", e);
        }
    }

    public static boolean isGrabbed() {
        return grabbed;
    }

    /**
     * The pointer's travel since the last call, in framebuffer pixels, y down; and resets it. A camera
     * calls this once a frame, and once when it grabs, so the jump to the grab point is not a turn.
     */
    public static int[] takeMouseDelta() {
        int[] delta = {(int) Math.round(travelX), (int) Math.round(travelY)};
        travelX = 0;
        travelY = 0;
        return delta;
    }

    public static void destroy() {
        if (window == 0L) return;
        Callbacks.glfwFreeCallbacks(window);
        GLFW.glfwDestroyWindow(window);
        window = 0L;
        GLFW.glfwTerminate();
        GLFWErrorCallback previous = GLFW.glfwSetErrorCallback(null);
        if (previous != null) previous.free();
    }

    private static double framebufferScale() {
        int[] w = new int[1];
        int[] h = new int[1];
        GLFW.glfwGetWindowSize(window, w, h);
        return w[0] == 0 ? 1.0 : (double) framebufferWidth / w[0];
    }
}
