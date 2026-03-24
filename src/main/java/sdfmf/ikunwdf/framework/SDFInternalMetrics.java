package sdfmf.ikunwdf.framework;

import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.server.ServerLifecycleHooks;
import java.lang.foreign.*;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodHandle;

public class SDFInternalMetrics {

    // 获取当前客户端 FPS
    public static int getFPS() {
        return Minecraft.getInstance().getFps();
    }

    // 获取当前服务端 TPS (1.20.1 逻辑)
    public static float getTPS() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return 20.0f;
        // 计算平均每 tick 耗时，转换成 TPS
        double mspt = server.getAverageTickTime();
        return (float) Math.min(20.0, 1000.0 / mspt);
    }

    // 获取当前显存占用
    public static long getUsedMemory() {
        return (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / 1024 / 1024;
    }

    // --- Panama Upcall 包装 ---

    private static final Linker LINKER = Linker.nativeLinker();

    public static MemorySegment createMetricsBus(Arena arena) throws Exception {
        // 定义 C++ 结构体布局: { int (*getFPS)(), float (*getTPS)(), long (*getMem)() }
        // 注意：在 64 位系统上，函数指针是 ADDRESS
        StructLayout busLayout = MemoryLayout.structLayout(
                ValueLayout.ADDRESS.withName("getFPS"),
                ValueLayout.ADDRESS.withName("getTPS"),
                ValueLayout.ADDRESS.withName("getUsedMemory")
        );

        MemorySegment bus = arena.allocate(busLayout);

        // 将 Java 方法转换为 C++ 函数指针
        MethodHandle fpsHandle = MethodHandles.lookup().findStatic(SDFInternalMetrics.class, "getFPS", java.lang.invoke.MethodType.methodType(int.class));
        MemorySegment fpsStub = LINKER.upcallStub(fpsHandle, FunctionDescriptor.of(ValueLayout.JAVA_INT), arena);

        MethodHandle tpsHandle = MethodHandles.lookup().findStatic(SDFInternalMetrics.class, "getTPS", java.lang.invoke.MethodType.methodType(float.class));
        MemorySegment tpsStub = LINKER.upcallStub(tpsHandle, FunctionDescriptor.of(ValueLayout.JAVA_FLOAT), arena);

        MethodHandle memHandle = MethodHandles.lookup().findStatic(SDFInternalMetrics.class, "getUsedMemory", java.lang.invoke.MethodType.methodType(long.class));
        MemorySegment memStub = LINKER.upcallStub(memHandle, FunctionDescriptor.of(ValueLayout.JAVA_LONG), arena);

        // 写入结构体
        bus.set(ValueLayout.ADDRESS, busLayout.byteOffset(MemoryLayout.PathElement.groupElement("getFPS")), fpsStub);
        bus.set(ValueLayout.ADDRESS, busLayout.byteOffset(MemoryLayout.PathElement.groupElement("getTPS")), tpsStub);
        bus.set(ValueLayout.ADDRESS, busLayout.byteOffset(MemoryLayout.PathElement.groupElement("getUsedMemory")), memStub);

        return bus;
    }
}