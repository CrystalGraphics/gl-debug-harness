package com.crystalgraphics.harness.scene.test;

import com.crystalgraphics.harness.FrameInfo;
import com.crystalgraphics.harness.InteractiveSceneLifecycle;
import com.crystalgraphics.harness.config.HarnessContext;
import com.crystalgraphics.platform.rhi.CgDeviceSection;
import com.crystalgraphics.platform.rhi.CgRHI;
import com.crystalgraphics.platform.rhi.binding.CgBindingLayout;
import com.crystalgraphics.platform.rhi.binding.CgBindings;
import com.crystalgraphics.platform.rhi.command.CgCommandList;
import com.crystalgraphics.platform.rhi.command.CgComputePass;
import com.crystalgraphics.platform.rhi.pipeline.CgComputePipeline;
import com.crystalgraphics.platform.rhi.pipeline.CgPipelineLayout;
import com.crystalgraphics.platform.rhi.resource.CgGpuBuffer;
import com.crystalgraphics.platform.rhi.shader.CgGlslCompiler;
import com.crystalgraphics.platform.rhi.shader.CgShaderModule;

import java.util.List;

/**
 * Hangs the GPU on purpose, with a kernel that never returns, to check what a lost device leaves behind: on Vulkan,
 * {@code gpu-crash-<time>.txt} naming the {@code gpu-hang} dispatch. <b>The driver resets and every screen goes black
 * for a second</b>, taking other programs' GPU work with it, so it does nothing without its switch.
 *
 * <pre>
 *   ./gradlew :gl-debug-harness:runHarness --args="--mode=gpu-hang --rhi=vulkan" -Dcrystalgraphics.harness.gpuHang=true
 * </pre>
 */
public class CgGpuHangTestScene implements InteractiveSceneLifecycle {

    private static final boolean ARMED = Boolean.getBoolean("crystalgraphics.harness.gpuHang");
    /** Ordinary frames first, so the report has markers before the one that hangs. */
    private static final int HANG_AT = 30, GIVE_UP_AT = 600;

    /** Never ends: the buffer's second word stays zero, which the compiler cannot know. */
    private static final String SPIN = "#version 450\n"
            + "layout(local_size_x = 1) in;\n"
            + "layout(set = 0, binding = 0) coherent volatile buffer State { uint data[]; };\n"
            + "void main() { while (data[1] == 0u) data[0]++; }\n";

    private int frame;
    private boolean running = true;

    @Override
    public void init(HarnessContext ctx) {
        if (ARMED) return;
        System.out.println("[gpu-hang] not armed: pass -Dcrystalgraphics.harness.gpuHang=true to hang the GPU");
        running = false;
    }

    @Override
    public void render(HarnessContext ctx, FrameInfo info) {
        if (!running) return;
        int now = frame++;
        if (now == HANG_AT) hang();
        if (now == GIVE_UP_AT) {
            System.out.println("[gpu-hang] FAIL: the device was not lost");
            running = false;
        }
    }

    private void hang() {
        System.out.println("[gpu-hang] dispatching a kernel that never returns");
        CgRHI rhi = CgRHI.get();
        CgDeviceSection.begin();
        try {
            CgBindingLayout layout = rhi.createBindingLayout("gpu-hang",
                    List.of(new CgBindingLayout.Slot(0, CgBindingLayout.Type.STORAGE_BUFFER)), true);
            CgShaderModule module = rhi.createShaderModule(CgShaderModule.Stage.COMPUTE,
                    CgGlslCompiler.get().compileExplicitCompute(SPIN, "gpu-hang").spirv(), "gpu-hang");
            CgComputePipeline spin = rhi.createComputePipeline("gpu-hang", module,
                    new CgPipelineLayout(List.of(layout), 0));
            CgGpuBuffer state = rhi.createBuffer(new CgGpuBuffer.Desc("gpu-hang state", 16, CgGpuBuffer.Usage.ALL, false));
            CgCommandList cmd = rhi.encoder();
            cmd.fillBuffer(state, 0, 16, 0);
            CgComputePass pass = cmd.beginCompute("gpu-hang");
            pass.setPipeline(spin);
            pass.pushBindings(new CgBindings().buffer(0, CgBindingLayout.Type.STORAGE_BUFFER, state, 0, 16));
            pass.dispatch(1, 1, 1);
            pass.end();
            // Nothing is released: the device is gone before the scene is
        } finally {
            CgDeviceSection.end();
        }
    }

    @Override
    public void dispose() {}

    @Override public boolean isRunning() { return running; }
    @Override public boolean uses3DCamera() { return false; }
    @Override public boolean shouldShutdownOnComplete() { return true; }
}
