package com.crystalgraphics.harness;

import com.crystalgraphics.harness.config.SceneDescriptor;
import com.crystalgraphics.harness.scene.*;
import com.crystalgraphics.harness.scene.test.CgComputeGraphTestScene;
import com.crystalgraphics.harness.scene.test.CgDeviceMeshTestScene;
import com.crystalgraphics.harness.scene.test.CgDeviceSetsTestScene;
import com.crystalgraphics.harness.scene.test.CgRhiTestScene;
import com.crystalgraphics.harness.scene.test.CgHdrSceneTestScene;
import com.crystalgraphics.harness.scene.test.CgRasterLayersTestScene;
import com.crystalgraphics.harness.scene.test.CgPostCaptureScene;
import com.crystalgraphics.harness.scene.test.CgPostLooksTestScene;
import com.crystalgraphics.harness.scene.test.CgPostEffectsTestScene;
import com.crystalgraphics.harness.scene.test.CgAsyncComputeTestScene;
import com.crystalgraphics.harness.scene.test.CgUploadStressScene;
import com.crystalgraphics.harness.scene.test.CgGpuGroupsTestScene;
import com.crystalgraphics.harness.scene.test.CgOverdrawTestScene;
import com.crystalgraphics.harness.scene.test.CgCustomDepthTestScene;
import com.crystalgraphics.harness.scene.test.CgDistortionTestScene;
import com.crystalgraphics.harness.scene.test.CgComputeCheckTestScene;
import com.crystalgraphics.harness.scene.test.CgGpuBudgetTestScene;
import com.crystalgraphics.harness.scene.test.CgReadbackTestScene;
import com.crystalgraphics.harness.scene.test.CgVfxCascadeCollideScene;
import com.crystalgraphics.harness.scene.test.CgVfxRibbonsScene;
import com.crystalgraphics.harness.scene.test.CgVfxTrailHeadsScene;
import com.crystalgraphics.harness.scene.test.CgVfxSpawnFromScene;
import com.crystalgraphics.harness.scene.test.CgVfxMeshFacingScene;
import com.crystalgraphics.harness.scene.test.CgVfxMeshSectionsScene;
import com.crystalgraphics.harness.scene.test.CgVfxCollideScene;
import com.crystalgraphics.harness.scene.test.CgVfxEventsScene;
import com.crystalgraphics.harness.scene.test.CgVfxSequenceScene;
import com.crystalgraphics.harness.scene.test.CgVfxInputsScene;
import com.crystalgraphics.harness.scene.test.CgVfxRangeScene;
import com.crystalgraphics.harness.scene.test.CgVfxWorldScene;
import com.crystalgraphics.harness.scene.test.CgMaterialLibraryScene;
import com.crystalgraphics.harness.scene.test.CgLightsBenchScene;
import com.crystalgraphics.harness.scene.test.CgLightsGridScene;
import com.crystalgraphics.harness.scene.test.CgVfxBeamsScene;
import com.crystalgraphics.harness.scene.test.CgVfxFieldsScene;
import com.crystalgraphics.harness.scene.test.CgVfxFormsScene;
import com.crystalgraphics.harness.scene.test.CgVfxStackScene;
import com.crystalgraphics.harness.scene.test.CgVfxHashesScene;
import com.crystalgraphics.harness.scene.test.CgVolumeTestScene;
import com.crystalgraphics.harness.scene.test.CgComputeTiersTestScene;
import com.crystalgraphics.harness.scene.test.CgGpuOpsCostScene;
import com.crystalgraphics.harness.scene.test.CgGpuOpsTestScene;
import com.crystalgraphics.harness.scene.test.CgGpuCullTestScene;
import com.crystalgraphics.harness.scene.test.CgSceneVisibilityTestScene;
import com.crystalgraphics.harness.scene.test.CgMeshPassesTestScene;
import com.crystalgraphics.harness.scene.test.CgIndirectDrawTestScene;
import com.crystalgraphics.harness.scene.test.CgSkinnedBenchScene;
import com.crystalgraphics.harness.scene.test.CgSkinnedMeshTestScene;
import com.crystalgraphics.harness.scene.test.CgSkinnedPlayScene;
import com.crystalgraphics.harness.scene.test.CgMultiDrawTestScene;
import com.crystalgraphics.harness.scene.test.CgCookedTextureTestScene;
import com.crystalgraphics.harness.scene.test.CgMediaBenchScene;
import com.crystalgraphics.harness.scene.test.CgMediaPartyScene;
import com.crystalgraphics.harness.scene.test.CgMediaScreenScene;
import com.crystalgraphics.harness.scene.test.CgMediaTestScene;
import com.crystalgraphics.harness.scene.test.CgSamplerBindingTestScene;
import com.crystalgraphics.harness.scene.test.CgFlipbookTestScene;
import com.crystalgraphics.harness.scene.test.CgGlobalParametersTestScene;
import com.crystalgraphics.harness.scene.test.CgPropertyTableScene;
import com.crystalgraphics.harness.scene.test.CgTextureCubeScene;
import com.crystalgraphics.harness.scene.test.CgPostTransitionsScene;
import com.crystalgraphics.harness.scene.test.CgVfxPrefabScene;
import com.crystalgraphics.harness.scene.test.CgVfxBooksScene;
import com.crystalgraphics.harness.scene.test.CgVfxPrecacheScene;
import com.crystalgraphics.harness.scene.test.CgVfxKamehamehaScene;
import com.crystalgraphics.harness.scene.test.CgVfxDeclaredScene;
import com.crystalgraphics.harness.scene.test.CgVfxKitPlayScene;
import com.crystalgraphics.harness.scene.test.CgSequenceSpawnScene;
import com.crystalgraphics.harness.scene.test.CgKitCuesScene;
import com.crystalgraphics.harness.scene.test.CgAnimDemoScene;
import com.crystalgraphics.harness.scene.test.CgVfxNovaScene;
import com.crystalgraphics.harness.scene.test.CgVfxBenchArenaScene;
import com.crystalgraphics.harness.scene.test.CgKitShadingScene;
import com.crystalgraphics.harness.scene.test.CgVfxLightsScene;
import com.crystalgraphics.harness.scene.test.CgAnimatedBenchScene;
import com.crystalgraphics.harness.scene.test.CgEmojiPackScene;
import com.crystalgraphics.harness.scene.test.CgFontSheetScene;
import com.crystalgraphics.harness.scene.test.CgUiCanvasScene;
import com.crystalgraphics.harness.scene.test.CgVfxRenderersScene;
import com.crystalgraphics.harness.scene.test.CgVfxShapesScene;
import com.crystalgraphics.harness.scene.test.CgVfxSortGroupScene;
import com.crystalgraphics.harness.scene.test.CgSecondLayerTestScene;
import com.crystalgraphics.harness.scene.test.CgBloomOcclusionTestScene;
import com.crystalgraphics.harness.scene.test.CgUiGlassTestScene;
import com.crystalgraphics.harness.scene.test.CgUiKeptTestScene;
import com.crystalgraphics.harness.scene.test.CgUiLoadingTestScene;
import com.crystalgraphics.harness.scene.test.CgUiWorldTestScene;
import com.crystalgraphics.harness.scene.test.CgUiWidgetsTestScene;
import com.crystalgraphics.harness.scene.test.CgLightsCastersScene;
import com.crystalgraphics.harness.scene.test.CgLightsShadowsBenchScene;
import com.crystalgraphics.harness.scene.test.CgLightsShadowScene;
import com.crystalgraphics.harness.scene.test.CgLitSpheresScene;
import com.crystalgraphics.harness.scene.test.CgLightsSunScene;
import com.crystalgraphics.harness.scene.test.CgLightsTorchScene;
import com.crystalgraphics.harness.scene.test.CgLightsVolumeScene;
import com.crystalgraphics.harness.scene.test.CgLightsAirScene;
import com.crystalgraphics.harness.scene.test.CgLightsAirQualityScene;
import com.crystalgraphics.harness.scene.test.CgLightsDemoBisectScene;
import com.crystalgraphics.harness.scene.test.CgLightsDemoScene;
import com.crystalgraphics.harness.scene.test.CgDepthOfFieldLabScene;
import com.crystalgraphics.harness.scene.test.CgDepthOfFieldTestScene;
import com.crystalgraphics.harness.scene.test.CgScreenPercentageTestScene;
import com.crystalgraphics.harness.scene.test.CgTemporalUpscaleTestScene;
import com.crystalgraphics.harness.scene.test.CgKitLooksTestScene;
import com.crystalgraphics.harness.scene.test.CgAmbientOcclusionTestScene;
import com.crystalgraphics.harness.scene.test.CgMotionBlurTestScene;
import com.crystalgraphics.harness.scene.test.CgTemporalUpscaleTimingScene;
import com.crystalgraphics.harness.scene.test.CgTemporalAALabScene;
import com.crystalgraphics.harness.scene.test.CgUpscaleLabScene;
import com.crystalgraphics.harness.scene.test.CgTemporalAATestScene;
import com.crystalgraphics.harness.scene.test.CgVelocityConformanceScene;
import com.crystalgraphics.harness.scene.test.CgAnimatedPicturesScene;
import com.crystalgraphics.harness.scene.test.CgBoxShadowScene;
import com.crystalgraphics.harness.scene.test.CgFilterMaterialScene;
import com.crystalgraphics.harness.scene.test.CgMaterialBufferTestScene;
import com.crystalgraphics.harness.scene.test.CgRasterLevelsTestScene;
import com.crystalgraphics.harness.scene.test.CgComputeSeamTestScene;
import com.crystalgraphics.harness.scene.test.CgGpuHangTestScene;
import com.crystalgraphics.harness.scene.test.CgTextColdScene;
import com.crystalgraphics.harness.scene.test.CgTextThreadedTestScene;
import com.crystalgraphics.harness.scene.test.CgGraphExecutorTestScene;
import com.crystalgraphics.harness.scene.test.CgForwardRendererScene;
import com.crystalgraphics.harness.scene.test.CgSceneColorScene;
import com.crystalgraphics.harness.scene.test.CgScenePrefabScene;
import com.crystalgraphics.harness.scene.test.CgSceneCaptureScene;
import com.crystalgraphics.harness.scene.test.CgSecondViewScene;
import com.crystalgraphics.harness.scene.test.CgMeshDrawsScene;
import com.crystalgraphics.harness.scene.test.CgMeshLodsScene;
import com.crystalgraphics.harness.scene.test.CgMeshFrameStressScene;
import com.crystalgraphics.harness.scene.test.CgVfxFluidScene;
import com.crystalgraphics.harness.scene.test.CgVfxModulesScene;
import com.crystalgraphics.harness.scene.test.CgWarmFrameLoadScene;
import com.crystalgraphics.harness.scene.test.CgCanvasWorldScene;
import com.crystalgraphics.harness.scene.test.CgWorldLabelsScene;
import com.crystalgraphics.harness.scene.test.CgTextDemoScene;
import com.crystalgraphics.harness.scene.test.CgVfxBlastsScene;
import com.crystalgraphics.harness.scene.test.CgVfxParticlesScene;
import com.crystalgraphics.harness.scene.test.CgVfxBlastFlashScene;
import com.crystalgraphics.harness.scene.test.CgVfxShowcaseScene;
import com.crystalgraphics.harness.scene.test.CgVfxTrailsScene;
import com.crystalgraphics.harness.scene.test.CgCollisionShapesScene;
import com.crystalgraphics.harness.tool.CapabilityReport;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Explicit, registration-order-preserving registry of harness scenes and diagnostic modes.
 *
 * <p>No reflection, no annotation scanning. The harness's own entries are registered explicitly
 * in {@link #createDefault()}; a {@link HarnessExtension} adds its own after them.</p>
 */
public final class SceneRegistry {

    /**
     * A registered entry: descriptor + scene factory.
     */
    public static final class Entry {
        private final SceneDescriptor descriptor;
        private final HarnessSceneFactory factory;

        public Entry(SceneDescriptor descriptor, HarnessSceneFactory factory) {
            this.descriptor = descriptor;
            this.factory = factory;
        }

        public SceneDescriptor getDescriptor() { return descriptor; }
        public HarnessSceneFactory getFactory() { return factory; }
    }

    private final Map<String, Entry> entries = new LinkedHashMap<String, Entry>();

    public void register(SceneDescriptor descriptor, HarnessSceneFactory factory) {
        if (entries.containsKey(descriptor.getId())) {
            throw new IllegalStateException("Duplicate scene id: " + descriptor.getId());
        }
        entries.put(descriptor.getId(), new Entry(descriptor, factory));
    }

    public Entry lookup(String modeId) {
        return entries.get(modeId);
    }

    public List<Entry> allEntries() {
        return Collections.unmodifiableList(new ArrayList<Entry>(entries.values()));
    }

    public List<String> allIds() {
        return Collections.unmodifiableList(new ArrayList<String>(entries.keySet()));
    }

    public boolean contains(String modeId) {
        return entries.containsKey(modeId);
    }

    public int size() {
        return entries.size();
    }

    /**
     * Creates the default registry with all maintained scenes and diagnostic modes.
     */
    public static SceneRegistry createDefault() {
        SceneRegistry reg = new SceneRegistry();

        // Hand-written GL scenes: raw LWJGL, the GL device only
        // ── Rendering scenes ──
        
        reg.register(
            SceneDescriptor.builder("text-2d")
                .description("Full text scene to text-scene.png + atlas/atlas-dump-<size>px.png")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .clearColor(0.15f, 0.15f, 0.2f, 1.0f)
                .build(),
                () -> new TextScene2D()
        );

        reg.register(
            SceneDescriptor.builder("text-3d")
                .description("Interactive 3D world-space text with camera controls, floor plane, and task scheduler")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(true)
                .clearColor(0.1f, 0.1f, 0.15f, 1.0f)
                .build(),
                () -> new TextScene3D()
        );
        


        reg.register(
            SceneDescriptor.builder("graph-executor-test")
                .description("render-graph G1: one picture drawn by an immediate canvas, by a recording executed now, and by a frame built on a worker thread -- three PNGs that must match")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(false)
                .defaultWidth(900)
                .defaultHeight(700)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgGraphExecutorTestScene()
        );

        reg.register(
            SceneDescriptor.builder("compute-seam").checksPixels()
                .description("gpu-compute C1 and C2: kernels write a buffer drawn as quads and an image a draw samples, beside an indirect draw, through CgRHI; the picture must match one from CPU-written data, and a .compute's kernels run through the graph its bytes")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(false)
                .defaultWidth(900)
                .defaultHeight(700)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgComputeSeamTestScene()
        );

        reg.register(
            SceneDescriptor.builder("gpu-hang")
                .description("hangs the GPU on purpose to check the lost-device report; needs -Dcrystalgraphics.harness.gpuHang=true")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(false)
                .defaultWidth(400)
                .defaultHeight(300)
                .clearColor(0.2f, 0.05f, 0.05f, 1.0f)
                .build(),
            () -> new CgGpuHangTestScene()
        );

        reg.register(
            SceneDescriptor.builder("compute-graph").checksPixels()
                .description("gpu-compute C3: compute and raster passes in one frame graph built on a worker, a history stepped twice and an image painted through an indirect dispatch, every barrier derived; the picture, and the frame executed again, must match the CPU's")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(false)
                .defaultWidth(160)
                .defaultHeight(160)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgComputeGraphTestScene()
        );

        reg.register(
            SceneDescriptor.builder("rhi-scene").checksPixels()
                .description("rhi S1: a kernel writes a square's corners and a draw pulls them, coloured through a binding set and a push constant, read back without a stall: through CgRHI alone on Vulkan, through GL on GL; both must match the picture worked out on the CPU")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(false)
                .defaultWidth(64)
                .defaultHeight(64)
                .clearColor(0f, 0f, 0f, 1.0f)
                .build(),
            () -> new CgRhiTestScene()
        );

        reg.register(
            SceneDescriptor.builder("device-sets")
                .description("rhi GL6: every shipped material's set 2 made on the device from its recorded bindings, against its device pipeline's layout: no slot defaulted, a second frame making none, a changed block making one")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(false)
                .defaultWidth(64)
                .defaultHeight(64)
                .clearColor(0f, 0f, 0f, 1.0f)
                .build(),
            () -> new CgDeviceSetsTestScene()
        );

        reg.register(
            SceneDescriptor.builder("device-mesh").checksPixels()
                .description("rhi GL6: meshes drawn through CgMeshStore's device draws (a slab's indexed mesh, an unindexed one, a ring frame mesh, two joined into one indirect call) read back and compared with the picture worked out on the CPU")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(false)
                .defaultWidth(64)
                .defaultHeight(64)
                .clearColor(0f, 0f, 0f, 1.0f)
                .build(),
            () -> new CgDeviceMeshTestScene()
        );

        reg.register(
            SceneDescriptor.builder("indirect-draw").checksPixels()
                .description("gpu-compute C4: a kernel writes counts four indirect draws read in the same frame, one per CgIndirect mode and one past its mesh; each must match a direct draw of what its count means, in a graph, executed again, and through the world renderer. C9b: a draw of object records a kernel wrote, its count held to the records given")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(false)
                .defaultWidth(320)
                .defaultHeight(240)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgIndirectDrawTestScene()
        );

        reg.register(
            SceneDescriptor.builder("skinned-mesh").checksPixels()
                .description("B2: a bar of three bones bent at both joints, skinned on the GPU from a palette beside its CPU-skinned twin (CgSkinning); positions and normals must match")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(false)
                .defaultWidth(640)
                .defaultHeight(320)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgSkinnedMeshTestScene()
        );

        reg.register(SceneDescriptor.builder("skinned-bench")
                .description("B2: what skinning costs a pass: 200 dense bars bending from palettes each frame, or (skinned.static=true) their CPU-skinned twins as static meshes")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsDepthBuffer(true)
                .clearColor(0.1f, 0.1f, 0.1f, 1.0f)
                .build(),
            () -> new CgSkinnedBenchScene()
        );

        reg.register(SceneDescriptor.builder("skinned-play").playsKits()
                .description("Goku and Kurama playing their clips, posed by CgAnimation and skinned on the GPU: Tab actor, N/B clip, P pause, , . frame, I/O rate, R restart")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsDepthBuffer(true)
                .build(),
            () -> new CgSkinnedPlayScene()
        );

        reg.register(
            SceneDescriptor.builder("gpu-cull").checksPixels()
                .description("gpu-compute C9b: spheres in rows at four distances, half behind a wall, culled by the world renderer on the CPU and by CgGpuOps.cull against a depth pyramid on the GPU; the pictures must match byte for byte and each level's count lie within the wall's bounds; prints each path's draw cost")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(true)
                .defaultWidth(480)
                .defaultHeight(270)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgGpuCullTestScene()
        );

        reg.register(
            SceneDescriptor.builder("scene-visibility")
                .description("renderer R10: a scene's visibility made once a frame over both world firings, its CPU frustum's counts, and its instanced grid culled on the GPU (CgInstanceCulling) by the frustum alone as the CPU's and against a wall's depth pyramid within the wall's bounds")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(true)
                .defaultWidth(480)
                .defaultHeight(270)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgSceneVisibilityTestScene()
        );

        reg.register(
            SceneDescriptor.builder("mesh-passes").checksPixels()
                .description("renderer R11: the client scene through the engine's mesh passes (depth, base, custom depth, velocity, decal, translucent) and a consumer's pass type, from cached draw commands with no chunk: colours, a decal on the floor, a custom depth stencil, velocity at the moving cube alone, the consumer's mark on the flagged cube alone, read back")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(true)
                .defaultWidth(480)
                .defaultHeight(270)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgMeshPassesTestScene()
        );

        reg.register(
            SceneDescriptor.builder("multi-draw").checksPixels()
                .description("gpu-compute C9: 76 draws of distinct meshes under one pipeline and bindings, indexed and not, in slabs and on the frame ring, drawn with multi-draw on and off; the pictures must match byte for byte, and joined they must take 4 calls where separate take 77")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(false)
                .defaultWidth(416)
                .defaultHeight(336)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgMultiDrawTestScene()
        );

        reg.register(
            SceneDescriptor.builder("sampler-binding").checksPixels()
                .description("G0.2: one 4x4 texture, one upload, drawn on four quads in one pass through a binding's sampler each (nearest wrapped, clamped, mirrored, and the texture's own); every quad must read the colour its address mode gives at u -0.25")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(false)
                .defaultWidth(424)
                .defaultHeight(112)
                .clearColor(0f, 0f, 0f, 1.0f)
                .build(),
            () -> new CgSamplerBindingTestScene()
        );

        reg.register(
            SceneDescriptor.builder("cooked-texture").checksPixels()
                .description("G0.3: one image from its PNG and from its BC7 .cgtex, colour and alpha, at 3x and at a quarter (a lower mip); every cooked quad must match its PNG twin. Blocks where BPTC is, decoded to RGBA8 on mac41")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(false)
                .defaultWidth(808)
                .defaultHeight(184)
                .clearColor(0f, 0f, 0f, 1.0f)
                .build(),
            () -> new CgCookedTextureTestScene()
        );

        reg.register(
            SceneDescriptor.builder("media-bench")
                .description("What looping video players cost the drawing thread: -Dcrystalgraphics.harness.media.players=N")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .build(),
            () -> new CgMediaBenchScene()
        );

        reg.register(
            SceneDescriptor.builder("media-screen").checksPixels()
                .description("One video player on a lit screen and a camera-facing quad in the world, through CgMediaScreen")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(false)
                .defaultWidth(320)
                .defaultHeight(180)
                .clearColor(0f, 0f, 0f, 1.0f)
                .build(),
            () -> new CgMediaScreenScene()
        );

        reg.register(
            SceneDescriptor.builder("media-party").checksPixels()
                .description("Ten watch party screens: only the nearest four load, one of them asking for a web site")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(false)
                .defaultWidth(640)
                .defaultHeight(360)
                .clearColor(0f, 0f, 0f, 1.0f)
                .build(),
            () -> new CgMediaPartyScene()
        );

        reg.register(
            SceneDescriptor.builder("media").checksPixels()
                .description("Video frames of each layout (planar, NV12, 10 bit, P010, 4:4:4, PQ) converted on the GPU and read back, and one H.264 file through CgMediaPlayer.frame()")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(false)
                .defaultWidth(664)
                .defaultHeight(72)
                .clearColor(0f, 0f, 0f, 1.0f)
                .build(),
            () -> new CgMediaTestScene()
        );

        reg.register(
            SceneDescriptor.builder("second-layer").checksPixels()
                .description("G0.4: a glTF quad's second UV set and vertex colour loaded into SPATIAL, drawn by one shader at its first UV and, under SECOND_LAYER, at its second; each quad must read the texel and tint due")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(false)
                .defaultWidth(216)
                .defaultHeight(112)
                .clearColor(0f, 0f, 0f, 1.0f)
                .build(),
            () -> new CgSecondLayerTestScene()
        );

        reg.register(
            SceneDescriptor.builder("flipbook").checksPixels()
                .description("G0.5: a flipbook's frames through lib/vfx/particle.glsl, as sprite.shader draws them: a rect table looped at 30 a second, the grid over a life, a range looped, random frames and a blend; every particle must show the frame due")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(false)
                .defaultWidth(264)
                .defaultHeight(168)
                .clearColor(0f, 0f, 0f, 1.0f)
                .build(),
            () -> new CgFlipbookTestScene()
        );

        reg.register(
            SceneDescriptor.builder("global-parameters").checksPixels()
                .description("G0.6: a parameter collection's value set once, read by two materials through the world renderer and ignored by a third; each quad must read the colour due")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(false)
                .defaultWidth(176)
                .defaultHeight(64)
                .clearColor(0f, 0f, 0f, 1.0f)
                .build(),
            () -> new CgGlobalParametersTestScene()
        );

        reg.register(
            SceneDescriptor.builder("texture-cube").checksPixels()
                .description("A stacked-faces cube sampled along each axis, and a .hdr read as half floats: each face i the device's face i")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(false)
                .defaultWidth(116)
                .defaultHeight(20)
                .clearColor(0f, 0f, 0f, 1.0f)
                .build(),
            () -> new CgTextureCubeScene()
        );

        reg.register(
            SceneDescriptor.builder("property-table").checksPixels()
                .description("A material's vec4[64] read on the GPU: 64 quads, each its own element's colour, across the table's four chunks")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(false)
                .defaultWidth(132)
                .defaultHeight(132)
                .clearColor(0f, 0f, 0f, 1.0f)
                .build(),
            () -> new CgPropertyTableScene()
        );

        reg.register(
            SceneDescriptor.builder("vfx-sort-group").checksPixels()
                .description("G0.7: two effects in one sort group keep their layers' authored order whichever is nearer; an ungrouped pair sorts by distance")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(false)
                .defaultWidth(240)
                .defaultHeight(80)
                .clearColor(0f, 0f, 0f, 1.0f)
                .build(),
            () -> new CgVfxSortGroupScene()
        );

        reg.register(
            SceneDescriptor.builder("vfx-mesh-sections").checksPixels()
                .description("A mesh renderer's material_overrides: each section with its override, one past them with the renderer's own")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(320)
                .defaultHeight(120)
                .clearColor(0f, 0f, 0f, 1.0f)
                .build(),
            () -> new CgVfxMeshSectionsScene()
        );

        reg.register(
            SceneDescriptor.builder("vfx-prefab").checksPixels()
                .description("G0.9: a 458-node prefab drawn a ball a node, a subtree cut by opacity 0 and a chain dimmed by 0.5; evaluating it takes a few microseconds")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(false)
                .clearColor(0f, 0f, 0f, 1.0f)
                .build(),
            () -> new CgVfxPrefabScene()
        );

        reg.register(
            SceneDescriptor.builder("post-transitions").checksPixels()
                .description("G0.10: a post material by its weight, a fade in both composite forms, a cut's held frame crossfaded out; each firing's pixel checked")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(false)
                .clearColor(0f, 0f, 0f, 1.0f)
                .build(),
            () -> new CgPostTransitionsScene()
        );

        reg.register(
            SceneDescriptor.builder("depth-of-field").checksPixels()
                .description("Depth of field's gate: a board in focus keeps its edges, a far board and a BeforeDOF ring blur, an AfterDOF ring stays sharp")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(true)
                .defaultWidth(960)
                .defaultHeight(540)
                .clearColor(0.02f, 0.02f, 0.03f, 1.0f)
                .build(),
            () -> new CgDepthOfFieldTestScene()
        );

        reg.register(
            SceneDescriptor.builder("bloom-occlusion").checksPixels()
                .description("The world bloom's gate: an emissive ball behind a wall must bloom nowhere and one in front must bloom, at two target sizes and bloom scales 1 and 0.5")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(true)
                .defaultWidth(320)
                .defaultHeight(240)
                .clearColor(0.05f, 0.05f, 0.07f, 1.0f)
                .build(),
            () -> new CgBloomOcclusionTestScene()
        );


        reg.register(
            SceneDescriptor.builder("ui-glass").checksPixels()
                .description("The UI canvas's glass against the old canvas's, every preset pixel for pixel; a pane in a layer as without it")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(false)
                .defaultWidth(480)
                .defaultHeight(320)
                .clearColor(0.05f, 0.05f, 0.07f, 1.0f)
                .build(),
            () -> new CgUiGlassTestScene()
        );

        reg.register(
            SceneDescriptor.builder("ui-kept").checksPixels()
                .description("Kept layers: held executes nothing, damage cut and exact, moved held, thumbnail, idle sweep; glass in one")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(false)
                .defaultWidth(480)
                .defaultHeight(320)
                .clearColor(0.05f, 0.05f, 0.07f, 1.0f)
                .build(),
            () -> new CgUiKeptTestScene()
        );

        reg.register(
            SceneDescriptor.builder("ui-widgets")
                .description("A widget tree of every kind with a banner turned and faded by a sequence, at three times side by side")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .clearColor(0.05f, 0.05f, 0.07f, 1.0f)
                .build(),
            () -> new CgUiWidgetsTestScene()
        );

        reg.register(
            SceneDescriptor.builder("ui-loading")
                .description("The engine's loading view held three fifths loaded, drawn by the canvas outside any stage")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .clearColor(0.05f, 0.05f, 0.07f, 1.0f)
                .build(),
            () -> new CgUiLoadingTestScene()
        );

        reg.register(
            SceneDescriptor.builder("ui-world")
                .description("The UI renderer's world side, a station per feature: quads turned and facing")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.05f, 0.05f, 0.07f, 1.0f)
                .build(),
            () -> new CgUiWorldTestScene()
        );

        reg.register(
            SceneDescriptor.builder("animated-pictures").checksPixels()
                .description("A GIF, an APNG, a WebP and a streamed animation drawn by the canvas, a kept layer, a brush and a material, and 1,000 quads each at its own time; every pixel against the decoded frame")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(400)
                .defaultHeight(320)
                .clearColor(0.0f, 0.0f, 0.0f, 1.0f)
                .build(),
            () -> new CgAnimatedPicturesScene()
        );

        reg.register(
            SceneDescriptor.builder("box-shadow").checksPixels()
                .description("A canvas box's shadows, outer and inset, spread, elliptical corners and lists, every pixel against a Gaussian integrated on the CPU, and both CSS clips")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(1280)
                .defaultHeight(960)
                .clearColor(0.0f, 0.0f, 0.0f, 1.0f)
                .build(),
            () -> new CgBoxShadowScene()
        );

        reg.register(
            SceneDescriptor.builder("filter-material").checksPixels()
                .description("Material filters and backdrop filters: unchanged pixels, Reach, canvas units, cg_ui_uv_offset, a wrong primitive left out")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(1200)
                .defaultHeight(440)
                .clearColor(0.0f, 0.0f, 0.0f, 1.0f)
                .build(),
            () -> new CgFilterMaterialScene()
        );

        reg.register(
            SceneDescriptor.builder("material-buffer").checksPixels()
                .description("A material reads a kernel's buffers: records written and compacted on the GPU, a quad per live cell placed and coloured from them through one indirect draw, in a graph and through the world renderer; every cell must match Java's")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(false)
                .defaultWidth(96)
                .defaultHeight(96)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgMaterialBufferTestScene()
        );

        reg.register(
            SceneDescriptor.builder("raster-levels").checksPixels()
                .description("Raster passes into mip levels: a chain drawn level by level in one texture, each level reading the one above through a level view; every texel of every level must match Java's")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(64)
                .defaultHeight(64)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgRasterLevelsTestScene()
        );

        reg.register(
            SceneDescriptor.builder("raster-layers").checksPixels()
                .description("Raster passes into array layers: 2 to 5 layers of one array drawn each frame and summed through a sampler2DArray; every layer and the sum must match Java's, on one storage throughout")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(64)
                .defaultHeight(64)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgRasterLayersTestScene()
        );

        reg.register(
            SceneDescriptor.builder("hdr-scene").checksPixels()
                .description("render-hdr-scene H0: an 8-bit host decoded into a linear scene and encoded back, timed on the GPU at 1080p and 4K, RGBA16F and R11G11B10F; the RGBA16F round trip must be byte-identical; prints a table and exits")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(320)
                .defaultHeight(180)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgHdrSceneTestScene()
        );

        reg.register(
            SceneDescriptor.builder("post-looks").checksPixels()
                .description("The post chain's volumes and looks: flash, vignette, impact frames, aberration, each through a volume; weight 0, out of reach and flashes 0 change nothing, priority overrides")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(320)
                .defaultHeight(240)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgPostLooksTestScene()
        );

        reg.register(
            SceneDescriptor.builder("post-capture").checksPixels().playsKits()
                .description("A kit sequence's post spawnables played over a game capture's frame before its post, at the captured tick, scored against the frame after it")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .clearColor(0.0f, 0.0f, 0.0f, 1.0f)
                .build(),
            () -> new CgPostCaptureScene()
        );

        reg.register(
            SceneDescriptor.builder("post-effects").checksPixels()
                .description("The post chain's mod SPI: an effect at each point, checked to run in order round the composite, by order within a point, and to leave nothing once closed")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(320)
                .defaultHeight(240)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgPostEffectsTestScene()
        );

        reg.register(
            SceneDescriptor.builder("compute-tiers").checksPixels()
                .description("gpu-compute C5/C6: one kernel per shape, every buffer and image checked against Java's arithmetic, on GL and the Vulkan device")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(false)
                .defaultWidth(64)
                .defaultHeight(64)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgComputeTiersTestScene()
        );

        reg.register(
            SceneDescriptor.builder("gpu-ops").checksPixels()
                .description("gpu-compute C7: every CgGpuOps op at counts 0 to 70000, fixed and read from the GPU, checked bit for bit against Java; run at each forced tier, all must agree")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(false)
                .defaultWidth(64)
                .defaultHeight(64)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgGpuOpsTestScene()
        );

        reg.register(
            SceneDescriptor.builder("gpu-ops-cost")
                .description("gpu-compute C7: what each CgGpuOps op costs on the GPU and the CPU, at a million elements and a 1920x1080 chain; prints a table and exits")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(320)
                .defaultHeight(180)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgGpuOpsCostScene()
        );

        reg.register(
            SceneDescriptor.builder("compute-check").checksPixels()
                .description("gpu-compute C10: checked mode (-Dcrystalgraphics.compute.checked=true) names a write past a buffer, an add past it and a texel past an image, each at its line, and not a kernel inside its buffer")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(64)
                .defaultHeight(64)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgComputeCheckTestScene()
        );

        reg.register(
            SceneDescriptor.builder("readback").checksPixels()
                .description("gpu-compute C8: buffer words, float and unaligned byte targets and a mip level read back through the frame graph each frame, every delivery checked against the frame that recorded it")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(160)
                .defaultHeight(120)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgReadbackTestScene()
        );

        reg.register(
            SceneDescriptor.builder("volumes").checksPixels()
                .description("gpu-compute E3: 3D textures in the frame graph, filled and spread by 3d image kernels, sampled as sampler3D by a kernel and a material, updated and read back by boxes, every texel checked against Java")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(160)
                .defaultHeight(120)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgVolumeTestScene()
        );

        reg.register(
            SceneDescriptor.builder("material-library").checksPixels()
                .description("The material library: DepthFade, Panner, Rotator, ParticleSubUV, RotateAboutAxis against Unreal's formulas")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(160)
                .defaultHeight(120)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgMaterialLibraryScene()
        );

        reg.register(
            SceneDescriptor.builder("vfx-hashes").checksPixels()
                .description("The spawn hash: fx_rand on the GPU bit for bit against the Java an emitter's books use")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(160)
                .defaultHeight(120)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgVfxHashesScene()
        );

        reg.register(
            SceneDescriptor.builder("vfx-forms").checksPixels()
                .description("Module inputs in forms: each form's lanes on the GPU against its Java evaluation")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(160)
                .defaultHeight(120)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgVfxFormsScene()
        );

        reg.register(
            SceneDescriptor.builder("vfx-stack").checksPixels()
                .description("Stacked shapes: definitions run in a wider shape's kernel, each particle written to match a run without")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(160)
                .defaultHeight(120)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgVfxStackScene()
        );

        reg.register(
            SceneDescriptor.builder("vfx-fields").checksPixels()
                .description("Force fields: each node, placement and target on the GPU against the Java mirror")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(160)
                .defaultHeight(120)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgVfxFieldsScene()
        );

        reg.register(
            SceneDescriptor.builder("vfx-beams").checksPixels()
                .description("Beams: each beam's ends, noise and drawn points on the GPU against a Java simulation of Cascade's")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(160)
                .defaultHeight(120)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgVfxBeamsScene()
        );

        reg.register(
            SceneDescriptor.builder("lights-bench")
                .description("Effect lights' cost: n point lights over the floor (crystalgraphics.harness.lights, 1,000)")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .build(),
            () -> new CgLightsBenchScene()
        );

        reg.register(
            SceneDescriptor.builder("lights-grid").checksPixels()
                .description("The world's light list and grid read back against Java: CPU and appended lights, Unreal's binning")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .build(),
            () -> new CgLightsGridScene()
        );

        reg.register(
            SceneDescriptor.builder("vfx-range").checksPixels()
                .description("vfx-gpu §13.4: Range culls a pool's particles against a view and writes the records a look reads, checked against the CPU's cull and writeRecords")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(160)
                .defaultHeight(120)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgVfxRangeScene()
        );

        reg.register(
            SceneDescriptor.builder("lit-spheres").checksPixels()
                .description("DefaultLit under the scene's lights: a ball lit from every light its grid cell lists, eight adding more than four")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(320)
                .defaultHeight(240)
                .clearColor(0f, 0f, 0f, 1.0f)
                .build(),
            () -> new CgLitSpheresScene()
        );

        reg.register(
            SceneDescriptor.builder("lights-shadow").checksPixels()
                .description("The world lights' shadows: a light beside a wall of blocks, its light behind the wall withheld and in the open kept")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(320)
                .defaultHeight(240)
                .clearColor(0.05f, 0.05f, 0.07f, 1.0f)
                .build(),
            () -> new CgLightsShadowScene()
        );

        reg.register(
            SceneDescriptor.builder("lights-volume").checksPixels()
                .description("The world lights on transparent surfaces: two glass panes by a light, the one in the open lit by the translucency lighting volume, the one behind a wall not")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(320)
                .defaultHeight(240)
                .clearColor(0.05f, 0.05f, 0.07f, 1.0f)
                .build(),
            () -> new CgLightsVolumeScene()
        );

        reg.register(
            SceneDescriptor.builder("lights-air").checksPixels()
                .description("The world lights in the air: a light in a haze beside a tall wall, the air by it glowing and the air in the wall's shadow not")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(320)
                .defaultHeight(240)
                .clearColor(0.05f, 0.05f, 0.07f, 1.0f)
                .build(),
            () -> new CgLightsAirScene()
        );

        reg.register(
            SceneDescriptor.builder("lights-air-quality")
                .description("How the lit air looks, as numbers: the lights demo's searchlight in its haze, its base's frame-to-frame jitter and its beam side-on from 10 and 40 blocks")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(640)
                .defaultHeight(360)
                .clearColor(0.01f, 0.01f, 0.02f, 1.0f)
                .build(),
            () -> new CgLightsAirQualityScene()
        );

        reg.register(
            SceneDescriptor.builder("lights-demo-bisect")
                .description("The lights demo at midnight, captured with the lit air, the shadows and the transparent volume left out in turn")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.01f, 0.01f, 0.03f, 1.0f)
                .build(),
            () -> new CgLightsDemoBisectScene()
        );

        reg.register(
            SceneDescriptor.builder("lights-demo-steady")
                .description("The lights demo at midnight, every pass on, held at one moment until closed: to profile")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.01f, 0.01f, 0.03f, 1.0f)
                .build(),
            () -> new CgLightsDemoBisectScene(true)
        );

        reg.register(
            SceneDescriptor.builder("taa-lab")
                .description("Temporal AA to play with: a fan of wires and a far fence that alias, a spinning bar that must not ghost, dithered panes that settle")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.02f, 0.02f, 0.03f, 1.0f)
                .build(),
            () -> new CgTemporalAALabScene()
        );

        reg.register(
            SceneDescriptor.builder("upscale-lab")
                .description("Screen percentage to play with: taa-lab's wires, fence and spinner over a fine checker floor, drawn at 50 to 100% and upscaled")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.02f, 0.02f, 0.03f, 1.0f)
                .build(),
            () -> new CgUpscaleLabScene()
        );

        reg.register(
            SceneDescriptor.builder("screen-percentage").checksPixels()
                .description("Screen percentage's gate: the world drawn at 50% through each upscale filter against 100%, OVERLAY at full size, a host's own world at 100%")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(true)
                .defaultWidth(640)
                .defaultHeight(360)
                .clearColor(0.02f, 0.02f, 0.03f, 1.0f)
                .build(),
            () -> new CgScreenPercentageTestScene()
        );
        reg.register(
            SceneDescriptor.builder("temporal-upscale").checksPixels()
                .description("TSR's gate: a still frame rebuilt from 50% and 67% against temporal AA at 100%, and against temporal AA at 50% upscaled")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(true)
                .defaultWidth(640)
                .defaultHeight(360)
                .clearColor(0.02f, 0.02f, 0.03f, 1.0f)
                .build(),
            () -> new CgTemporalUpscaleTestScene()
        );
        reg.register(
            SceneDescriptor.builder("kit-looks").checksPixels()
                .description("R14g's gate: two kits' looks per pixel through TSR and TAA, an aura, smoke, a masked card and depth of field")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(true)
                .defaultWidth(480)
                .defaultHeight(270)
                .clearColor(0.02f, 0.02f, 0.03f, 1.0f)
                .build(),
            () -> new CgKitLooksTestScene()
        );
        reg.register(
            SceneDescriptor.builder("motion-blur").checksPixels()
                .description("R14c's gate: a moving bar, a camera pan and a spinner blur by a frame's motion; an AfterMotionBlur card stays sharp")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(true)
                .defaultWidth(480)
                .defaultHeight(270)
                .clearColor(0.02f, 0.02f, 0.03f, 1.0f)
                .build(),
            () -> new CgMotionBlurTestScene()
        );
        reg.register(
            SceneDescriptor.builder("ambient-occlusion").checksPixels()
                .description("R13a's gate: SSAO and GTAO darken a wall's foot and a box's side, leave open floor lit; GTAO matches a ray-cast's half; Low runs none")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(true)
                .defaultWidth(480)
                .defaultHeight(270)
                .clearColor(0.02f, 0.02f, 0.03f, 1.0f)
                .build(),
            () -> new CgAmbientOcclusionTestScene()
        );
        reg.register(
            SceneDescriptor.builder("temporal-upscale-timing")
                .description("Temporal AA against TSR at each quality, 100% and auto, at a 1440p output: GPU ms a frame")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(true)
                .defaultWidth(640)
                .defaultHeight(360)
                .clearColor(0.02f, 0.02f, 0.03f, 1.0f)
                .build(),
            () -> new CgTemporalUpscaleTimingScene()
        );

        reg.register(
            SceneDescriptor.builder("temporal-aa").checksPixels()
                .description("Temporal AA's gate: a dithered pane settles, a turned bar's edges resolve, a moved bar leaves no ghost")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(true)
                .defaultWidth(640)
                .defaultHeight(360)
                .clearColor(0.02f, 0.02f, 0.02f, 1.0f)
                .build(),
            () -> new CgTemporalAATestScene()
        );

        reg.register(
            SceneDescriptor.builder("velocity-conformance").checksPixels()
                .description("The velocity layer's gate: rigid, attached, instanced and skinned motion as projected")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(true)
                .needsDepthBuffer(true)
                .defaultWidth(640)
                .defaultHeight(360)
                .clearColor(0f, 0f, 0f, 1.0f)
                .build(),
            () -> new CgVelocityConformanceScene()
        );

        reg.register(
            SceneDescriptor.builder("dof-lab")
                .description("Depth of field to play with: pillars down the floor, lights blurring to the aperture's shape, a ring a translucency pass")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.02f, 0.02f, 0.04f, 1.0f)
                .build(),
            () -> new CgDepthOfFieldLabScene()
        );

        reg.register(
            SceneDescriptor.builder("lights-demo")
                .description("The lights demo (CgRenderDemo's lights) playing live on the harness world's white ground at night, to fly round")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.01f, 0.01f, 0.03f, 1.0f)
                .build(),
            () -> new CgLightsDemoScene()
        );

        reg.register(
            SceneDescriptor.builder("lights-sun").checksPixels()
                .description("The sun's shadows: our box shadows the host's ground, blocks the host never draws shadow our box, at noon against no sun")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(320)
                .defaultHeight(240)
                .clearColor(0.05f, 0.05f, 0.07f, 1.0f)
                .build(),
            () -> new CgLightsSunScene()
        );

        reg.register(
            SceneDescriptor.builder("lights-casters").checksPixels()
                .description("Our meshes casting through their distance fields: a box over the host's ground and a ball over our slab under a low sun, against no sun")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(320)
                .defaultHeight(240)
                .clearColor(0.05f, 0.05f, 0.07f, 1.0f)
                .build(),
            () -> new CgLightsCastersScene()
        );

        reg.register(
            SceneDescriptor.builder("lights-shadows-bench")
                .description("The world shadows' cost: the shadows demo on the host's ground under the sun, the camera over a shadow")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.55f, 0.7f, 1.0f, 1.0f)
                .build(),
            () -> new CgLightsShadowsBenchScene()
        );

        reg.register(
            SceneDescriptor.builder("lights-torch").checksPixels()
                .description("Minecraft's block light: a torch on the host's ground, our box beside it shadowing the ground behind it, against no box")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(320)
                .defaultHeight(240)
                .clearColor(0.05f, 0.05f, 0.07f, 1.0f)
                .build(),
            () -> new CgLightsTorchScene()
        );

        reg.register(
            SceneDescriptor.builder("vfx-world").checksPixels()
                .description("vfx-gpu X4: a world of its own in the voxel window; GPU debris rests on its stairs and overhang, and Range lights a blast at a cave's mouth from it")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(160)
                .defaultHeight(120)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgVfxWorldScene()
        );

        reg.register(
            SceneDescriptor.builder("vfx-events").checksPixels()
                .description("vfx-gpu X5: debris's landings, an age and its deaths as events; a child pool spawning from them in the same step, every child checked against Java from the rows the CPU heard")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(160)
                .defaultHeight(120)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgVfxEventsScene()
        );

        reg.register(
            SceneDescriptor.builder("vfx-sequence").checksPixels()
                .description("G2.1: a particle playing a clip, its part drawn where its node is and gone once faded; an event at the node, the clip's burst and stream spawning children and theirs grandchildren, every row checked against Java")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(320)
                .defaultHeight(240)
                .clearColor(0f, 0f, 0f, 1.0f)
                .build(),
            () -> new CgVfxSequenceScene()
        );

        reg.register(
            SceneDescriptor.builder("vfx-collide").checksPixels()
                .description("vfx-gpu X6: debris bounced off a ground and a wall by a GLSL kind given as text over the window's distance field; its collisions and a rate as repeating events, every row and child checked against Java")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(160)
                .defaultHeight(120)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgVfxCollideScene()
        );

        reg.register(
            SceneDescriptor.builder("vfx-cascade-collide").checksPixels()
                .description("A collider's Cascade response: per-axis damping rolled per particle, a count with freeze, halt and kill, and a delay, each group checked against Java")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(160)
                .defaultHeight(120)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgVfxCascadeCollideScene()
        );

        reg.register(
            SceneDescriptor.builder("vfx-spawn-from").checksPixels()
                .description("Particles born on another emitter's: random on still sources, sequential inheriting moving sources' velocity, an empty source's at the origin, checked against the seeded sources")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(160)
                .defaultHeight(120)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgVfxSpawnFromScene()
        );

        reg.register(
            SceneDescriptor.builder("vfx-ribbons").checksPixels()
                .description("The ribbon generation: Niagara's ribbon, a shaped one broken by its link gap and Cascade's trail in one pool, the packed run and draw counts held to a Java twin of every stage")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(160)
                .defaultHeight(120)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgVfxRibbonsScene()
        );

        reg.register(
            SceneDescriptor.builder("vfx-trail-heads").checksPixels()
                .description("Trails behind another emitter's particles, their heads worked out on the GPU: three trails on three moving particles held to a Java twin of Cascade's trail spawning")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(160)
                .defaultHeight(120)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgVfxTrailHeadsScene()
        );

        reg.register(
            SceneDescriptor.builder("vfx-mesh-facing").checksPixels()
                .description("Mesh particles facing: Niagara's modes and locked axis, Cascade's ups, rolls and pre-rotations, each mesh's turn against Java")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(160)
                .defaultHeight(120)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgVfxMeshFacingScene()
        );

        reg.register(
            SceneDescriptor.builder("vfx-inputs").checksPixels()
                .description("vfx-gpu X6: module kinds sampling a 3D vector field, a 2D heightfield and the scene's depth, each pool checked against Java")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(160)
                .defaultHeight(120)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgVfxInputsScene()
        );

        reg.register(
            SceneDescriptor.builder("gpu-budget").checksPixels()
                .description("gpu-compute C11: a pass of fills charged to a CgGpuBudget and sized by its scale, held under a budget a third of its full cost")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(160)
                .defaultHeight(120)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgGpuBudgetTestScene()
        );

        reg.register(
            SceneDescriptor.builder("async-compute").checksPixels()
                .description("gpu-compute C8: blurs in a compute pass beside fill-bound drawing, timed alone, in order and async(); the outputs of both orders compared byte for byte")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(320)
                .defaultHeight(180)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgAsyncComputeTestScene()
        );

        reg.register(
            SceneDescriptor.builder("upload-stress").checksPixels()
                .description("render-async-uploads U0: bursts of textures and a volume uploaded from workers and from the render thread, for what an upload costs each thread and the GPU")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(640)
                .defaultHeight(360)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgUploadStressScene()
        );

        reg.register(
            SceneDescriptor.builder("gpu-groups").checksPixels()
                .description("render-distortion T1: a timed pass of three materials costing 1 : 2 : 4, split by crystalgraphics.gpu.groups, the groups summing to the pass; then the channel off")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(320)
                .defaultHeight(180)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgGpuGroupsTestScene()
        );

        reg.register(
            SceneDescriptor.builder("overdraw-count").checksPixels()
                .description("render-distortion T3: transparent planes in front of and behind a wall, one discarding half, counted by the overdraw view and read back exactly")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .defaultWidth(320)
                .defaultHeight(240)
                .clearColor(0.05f, 0.05f, 0.07f, 1.0f)
                .build(),
            () -> new CgOverdrawTestScene()
        );

        reg.register(
            SceneDescriptor.builder("second-view").checksPixels()
                .description("Views of one's own: the game's view, a second view of the client scene from its side (renderInto), and a view of a scene of its own, each seeing only its scene, the main picture untouched")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .defaultWidth(320)
                .defaultHeight(240)
                .clearColor(0.05f, 0.05f, 0.07f, 1.0f)
                .build(),
            () -> new CgSecondViewScene()
        );

        reg.register(
            SceneDescriptor.builder("scene-prefab").checksPixels()
                .description("A prefab spawned into a scene as components, a node riding its parent, and the engine's base surface material: unlit, masked, translucent two-sided, lit, and a decal")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .defaultWidth(320)
                .defaultHeight(240)
                .clearColor(0.05f, 0.05f, 0.07f, 1.0f)
                .build(),
            () -> new CgScenePrefabScene()
        );

        reg.register(
            SceneDescriptor.builder("scene-capture").checksPixels()
                .description("Render targets and scene capture: a capture on demand and every frame into a target a material samples, a camera copied from a view, a material drawn into a target with no scene")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .defaultWidth(320)
                .defaultHeight(240)
                .clearColor(0.05f, 0.05f, 0.07f, 1.0f)
                .build(),
            () -> new CgSceneCaptureScene()
        );

        reg.register(
            SceneDescriptor.builder("custom-depth").checksPixels()
                .description("aaa-milestones OL2: CustomDepth and CustomStencil, a hidden cube still written, a partial mask over a full one, a skinned quad, each stencil byte read back exactly")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .defaultWidth(320)
                .defaultHeight(240)
                .clearColor(0.05f, 0.05f, 0.07f, 1.0f)
                .build(),
            () -> new CgCustomDepthTestScene()
        );

        reg.register(
            SceneDescriptor.builder("distortion").checksPixels()
                .description("render-distortion D1-D2: quads bending a coordinate backdrop, checked pixel by pixel: adding, hidden by a wall, mirrored, the leak guard, the split, and the after-distortion queue")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .defaultWidth(256)
                .defaultHeight(192)
                .clearColor(0f, 0f, 0f, 1.0f)
                .build(),
            () -> new CgDistortionTestScene()
        );

        reg.register(
            SceneDescriptor.builder("text-threaded").checksPixels()
                .description("render-graph G2.2a: text recorded on a worker while the render thread draws text in the same faces; a converged text drawn both ways must match")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(1200)
                .defaultHeight(800)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgTextThreadedTestScene()
        );

        reg.register(
            SceneDescriptor.builder("text-cold")
                .description("A face at a size nothing has drawn: frames and ms until a list of labels draws whole (crystalgraphics.harness.textCold.*)")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(800)
                .defaultHeight(600)
                .clearColor(0.08f, 0.08f, 0.1f, 1.0f)
                .build(),
            () -> new CgTextColdScene()
        );


        reg.register(
            SceneDescriptor.builder("forward-renderer")
                .description("Phase 1 render pipeline: depth prepass + opaque auto-instancing + transparent depth order")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.05f, 0.05f, 0.08f, 1.0f)
                .build(),
            () -> new CgForwardRendererScene()
        );

        reg.register(
            SceneDescriptor.builder("mesh-draws-test")
                .description("mesh rewrite M4: quads and strips with no vertex data, index ranges, submeshes, stated cull bounds")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.05f, 0.05f, 0.08f, 1.0f)
                .build(),
            () -> new CgMeshDrawsScene()
        );

        reg.register(
            SceneDescriptor.builder("mesh-lods-test")
                .description("mesh rewrite M6: 720 spheres, the finest level then levels per screen height; logs vertices a frame")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.05f, 0.05f, 0.08f, 1.0f)
                .build(),
            () -> new CgMeshLodsScene()
        );

        reg.register(
            SceneDescriptor.builder("mesh-frame-stress")
                .description("64 FRAME meshes rewritten every frame on the frame ring")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.05f, 0.05f, 0.08f, 1.0f)
                .build(),
            () -> new CgMeshFrameStressScene()
        );

        reg.register(
            SceneDescriptor.builder("scene-color-test")
                .description("cg_SceneColor: a lens over a row of cubes, showing the scene behind it rippled and inverted")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.05f, 0.05f, 0.08f, 1.0f)
                .build(),
            () -> new CgSceneColorScene()
        );

        reg.register(
            SceneDescriptor.builder("vfx-spheres")
                .description("VFX showcase: sixteen effect spheres (PBR metals, glass, plasma, a black hole...) on a neon floor")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.0f, 0.0f, 0.0f, 1.0f)
                .build(),
            () -> new CgVfxShowcaseScene()
        );

        reg.register(
            SceneDescriptor.builder("vfx-spheres-stress")
                .description("vfx-spheres with 30 beams firing at once: the baseline for a frame full of effects")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.0f, 0.0f, 0.0f, 1.0f)
                .build(),
            CgVfxShowcaseScene::stress
        );

        reg.register(
            SceneDescriptor.builder("vfx-blasts")
                .description("Blasts as particles alone (CgVfxBlasts), no billows or rings: about 360k particles (-Dcrystalgraphics.harness.vfx.blasts=<n>)")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.0f, 0.0f, 0.0f, 1.0f)
                .build(),
            () -> new CgVfxBlastsScene()
        );

        reg.register(
            SceneDescriptor.builder("vfx-particles")
                .description("Particles alone: the explosion kit bursting on the showcase floor; P switches 60 Hz and 120 Hz steps")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.0f, 0.0f, 0.0f, 1.0f)
                .build(),
            () -> new CgVfxParticlesScene()
        );

        reg.register(
            SceneDescriptor.builder("vfx-blast-flash")
                .description("The energy wave's blast every second, for judging its flash: F double/single/off, I impact frame, T slow motion, , . period")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.0f, 0.0f, 0.0f, 1.0f)
                .build(),
            () -> new CgVfxBlastFlashScene()
        );

        reg.register(
            SceneDescriptor.builder("vfx-modules")
                .description("X6's particle modules, a station each: forces, colliders, speed, flipbooks and facing; V switches CPU and GPU")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.0f, 0.0f, 0.0f, 1.0f)
                .build(),
            () -> new CgVfxModulesScene()
        );

        reg.register(
            SceneDescriptor.builder("warm-frame-load")
                .description("The loading screen's 256x256 warm frame under every module station, 900 frames: no stage firing past crystalgraphics.gpu.slowZoneMillis on the GPU")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.0f, 0.0f, 0.0f, 1.0f)
                .build(),
            () -> new CgWarmFrameLoadScene()
        );

        reg.register(
            SceneDescriptor.builder("vfx-fluid")
                .description("Gas and smoke: Flow's and Mantaflow's scenes, a CS2 grenade, particles pushing fluids, grids, a mushroom cloud; N/M tour")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.0f, 0.0f, 0.0f, 1.0f)
                .build(),
            () -> new CgVfxFluidScene()
        );

        reg.register(
            SceneDescriptor.builder("text-demo")
                .description("CgTextDemo's text styles under VFX Lab's sky and floor: gradients, outlines, shadows, shader paints, Kakarot's damage number and Critical!")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .build(),
            () -> new CgTextDemoScene()
        );

        reg.register(
            SceneDescriptor.builder("canvas-world")
                .description("Canvas paintings standing in the world beside the same painting on the HUD")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.0f, 0.0f, 0.0f, 1.0f)
                .build(),
            () -> new CgCanvasWorldScene()
        );

        reg.register(
            SceneDescriptor.builder("world-labels")
                .description("Scene labels under load: a grid of outlined, shadowed labels (-Dcrystalgraphics.harness.labels=<n>)")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.0f, 0.0f, 0.0f, 1.0f)
                .build(),
            () -> new CgWorldLabelsScene()
        );

        reg.register(
            SceneDescriptor.builder("vfx-trails")
                .description("Many ki streaks: Cascade ribbon trails behind sources their effects move, each strip generated on the GPU")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.0f, 0.0f, 0.0f, 1.0f)
                .build(),
            () -> new CgVfxTrailsScene()
        );

        reg.register(
            SceneDescriptor.builder("vfx-precache")
                .description("G0.8: a move's looks precached together, then played: their first 1200 frames must compile nothing")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.0f, 0.0f, 0.0f, 1.0f)
                .build(),
            () -> new CgVfxPrecacheScene()
        );

        reg.register(
            SceneDescriptor.builder("vfx-nova").playsKits()
                .description("A3: the Nova Cannon played from its files once its bundle is READY: no compile, sync load or texture load after")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.0f, 0.0f, 0.0f, 1.0f)
                .build(),
            () -> new CgVfxNovaScene()
        );

        reg.register(
            SceneDescriptor.builder("sequence-spawn").checksPixels().playsKits()
                .description("A sequence played from its files, its systems, prefabs and post volumes spawned by the engine (the Nova Cannon by default): each system on its ticks, nothing loaded while playing, the sequencer's worst frame")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.0f, 0.0f, 0.0f, 1.0f)
                .build(),
            () -> new CgSequenceSpawnScene()
        );

        reg.register(
            SceneDescriptor.builder("kit-cues").playsKits()
                .description("A kit's cues fired at a dummy on a floor through the engine's cue manager and sequencer, its look on: a mod's hit sparks without Minecraft")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.45f, 0.62f, 0.88f, 1.0f)
                .build(),
            () -> new CgKitCuesScene()
        );

        reg.register(
            SceneDescriptor.builder("anim-demo").usesEngineKit()
                .description("The animation demo: a station per feature (clips, IK, retargeting, warping...), each on its own set, Kakarot's Goku beside RPG-Core's bodies")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.45f, 0.62f, 0.88f, 1.0f)
                .build(),
            () -> new CgAnimDemoScene()
        );

        reg.register(
            SceneDescriptor.builder("vfx-kit-play").playsKits()
                .description("A kit's systems played from its files by id once their bundle is READY (Kakarot's Kamehameha by default): no compile, sync load or texture load after, each holding particles")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.0f, 0.0f, 0.0f, 1.0f)
                .build(),
            () -> new CgVfxKitPlayScene()
        );

        reg.register(
            SceneDescriptor.builder("vfx-declared")
                .description("Looks a mod only declares (registered, and an owner's precache from another thread), played after a title screen's frames: no compile wait or texture load at their first play")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.0f, 0.0f, 0.0f, 1.0f)
                .build(),
            () -> new CgVfxDeclaredScene()
        );

        reg.register(
            SceneDescriptor.builder("vfx-kamehameha").playsKits()
                .description("Kakarot's Kamehameha from its kit: the battle path's eight systems at stations, N/Shift+N to fly between them, M the row, R replay; the HUD names each")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.0f, 0.0f, 0.0f, 1.0f)
                .build(),
            () -> new CgVfxKamehamehaScene()
        );

        reg.register(
            SceneDescriptor.builder("vfx-books").checksPixels()
                .description("The books against the GPU: under a 200 ms frame no slot closes while its particles live")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.0f, 0.0f, 0.0f, 1.0f)
                .build(),
            () -> new CgVfxBooksScene()
        );

        reg.register(
            SceneDescriptor.builder("bench-arena")
                .description("The arena's frame-thread load: 8 generated moves (180 emitters, 106 shapes, 163 layers each) playing, 30 palettes precached; EFFECTS and SUBMIT per frame")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.0f, 0.0f, 0.0f, 1.0f)
                .build(),
            () -> new CgVfxBenchArenaScene()
        );

        reg.register(
            SceneDescriptor.builder("bench-duel")
                .description("Two ultimates at once: 67 shapes alive in each, starting together; every frame under the target")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.0f, 0.0f, 0.0f, 1.0f)
                .build(),
            () -> CgVfxBenchArenaScene.duel()
        );

        reg.register(
            SceneDescriptor.builder("bench-brawl")
                .description("The arena plus 300 one-off puffs a second: no allocation, no compile")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.0f, 0.0f, 0.0f, 1.0f)
                .build(),
            () -> CgVfxBenchArenaScene.brawl()
        );

        reg.register(
            SceneDescriptor.builder("vfx-shapes")
                .description("G0.11: 30 emitters each its own shape, so 30 pools of few particles: the particle frame's fixed cost per pool, on gl and vulkan")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.0f, 0.0f, 0.0f, 1.0f)
                .build(),
            () -> new CgVfxShapesScene()
        );

        reg.register(
            SceneDescriptor.builder("vfx-renderers").checksPixels()
                .description("An emitter's renderers drawing from material definitions: four kinds over 100 effects, each one merged draw")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.0f, 0.0f, 0.0f, 1.0f)
                .build(),
            () -> new CgVfxRenderersScene()
        );

        reg.register(
            SceneDescriptor.builder("animated-bench")
                .description("200 animated emoji and 20 animated backgrounds, with the draw's allocation and time")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(1400)
                .defaultHeight(700)
                .clearColor(0.19f, 0.2f, 0.22f, 1.0f)
                .build(),
            () -> new CgAnimatedBenchScene()
        );

        reg.register(
            SceneDescriptor.builder("emoji-pack")
                .description("An emoji pack's pictures among text: sizes, wrapping, tint, shadows, an outline, beside Twemoji")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(900)
                .defaultHeight(900)
                .clearColor(0.19f, 0.2f, 0.22f, 1.0f)
                .build(),
            () -> new CgEmojiPackScene()
        );

        reg.register(
            SceneDescriptor.builder("font-sheet")
                .description("Every font in a folder drawn alone onto captured pages: all emoji, or ASCII; -Dcrystalgraphics.harness.fontSheet.dir")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .defaultWidth(900)
                .defaultHeight(700)
                .clearColor(0.19f, 0.2f, 0.22f, 1.0f)
                .build(),
            () -> new CgFontSheetScene()
        );

        reg.register(
            SceneDescriptor.builder("ui-canvas")
                .description("The UI canvas: fills, corners, borders, gradients, grids, shadows, transforms, clips, snapping, order")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .clearColor(0.0f, 0.0f, 0.0f, 1.0f)
                .build(),
            () -> new CgUiCanvasScene()
        );

        reg.register(
            SceneDescriptor.builder("vfx-lights").checksPixels()
                .description("Particles as lights: a light module's embers over the floor, the firing's light list against a Java gather")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.0f, 0.0f, 0.0f, 1.0f)
                .build(),
            () -> new CgVfxLightsScene()
        );

        reg.register(
            SceneDescriptor.builder("kit-shading").checksPixels().playsKits()
                .description("A kit's shading models drawing: its shading.yaml registered, one of its materials compiled from the kit and drawn")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.0f, 0.0f, 0.0f, 1.0f)
                .build(),
            () -> new CgKitShadingScene()
        );

        reg.register(
            SceneDescriptor.builder("collision-shapes")
                .description("CgCollisionDemo on the floor: every collision shape as debug lines, a cast, rays and a ring hitbox")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.0f, 0.0f, 0.0f, 1.0f)
                .build(),
            () -> new CgCollisionShapesScene()
        );

        reg.register(
            SceneDescriptor.builder("text-stress")
                .description("CrystalGraphics text engine benchmark: 1000 shaped labels, no CrystalGUI — canvas text + FreeType/HarfBuzz")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .clearColor(0.1f, 0.1f, 0.1f, 1.0f)
                .build(),
            () -> new CgTextStressScene()
        );

        reg.register(
            SceneDescriptor.builder("text-feature-stress")
                .description("Text paths no other benchmark exercises: RTL/BiDi, font fallback chains, synthetic bold/italic, decorations")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(false)
                .clearColor(0.1f, 0.1f, 0.1f, 1.0f)
                .build(),
            () -> new CgTextFeatureStressScene()
        );

        // ── Diagnostic modes ──
        reg.register(
            SceneDescriptor.builder("atlas-dump")
                .description("Generate glyph atlas dump to atlas/ subdir (atlas-dump-<size>px.png)")
                .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .build(),
                () -> new AtlasDumpScene()
        );
        
        reg.register(
            SceneDescriptor.builder("camera-3d")
                .description("3D camera validation: renders cube + floor, captures 4 angle screenshots")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.1f, 0.1f, 0.15f, 1.0f)
                .build(),
                () -> new CameraScene3D()
        );

        reg.register(
            SceneDescriptor.builder("mesh-test")
                .description("3D mesh test: CgMeshShapes, OBJ, GLB, and a two-part glTF drawn a material per part")
                .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
                .category(SceneDescriptor.Category.SCENE)
                .needsFbo(false)
                .needsDepthBuffer(true)
                .clearColor(0.08f, 0.08f, 0.12f, 1.0f)
                .build(),
            new HarnessSceneFactory() {
                public HarnessSceneLifecycle create() { return new MeshTestScene(); }
            }
        );


        reg.register(
            SceneDescriptor.builder("capability-report")
                .description("Write a capability summary report")
                .lifecycleMode(SceneDescriptor.LifecycleMode.DIAGNOSTIC)
                .category(SceneDescriptor.Category.DIAGNOSTIC_TOOL)
                .needsFbo(false)
                .build(),
                () -> new CapabilityReport()
        );

        for (HarnessExtension extension : HarnessExtensions.all()) {
            extension.registerScenes(reg);
        }

        return reg;
    }
}
