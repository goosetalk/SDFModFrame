package sdfmf.ikunwdf;

import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;
import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.SymbolLookup;
import java.lang.invoke.MethodHandle;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Mod(SDFMF.MODID)
public class SDFMF {
    public static final String MODID = "sdfmf";
    private static final Logger LOGGER = LogUtils.getLogger();

    // 全局 Arena，用于管理整个游戏生命周期的 Native 内存
    public static final Arena GLOBAL_ARENA = Arena.ofShared();
    public SDFMF() {

        FMLJavaModLoadingContext.get().getModEventBus().addListener(this::setup);
    }
    private void setup(final FMLCommonSetupEvent event) {
        LOGGER.info("[SDFMF] Scanning for C++ plugins in /sdf_plugins...");
        loadExternalPlugins();
    }
    private void loadExternalPlugins() {
        Path pluginPath = Paths.get("sdf_plugins");
        try {
            if (!Files.exists(pluginPath)) Files.createDirectories(pluginPath);

            Files.list(pluginPath)
                    .filter(p -> p.toString().endsWith(".dll"))
                    .forEach(dll -> {
                        try {
                            // 动态加载每个插件
                            SymbolLookup plugin = SymbolLookup.libraryLookup(dll, GLOBAL_ARENA);

                            // 寻找你规划的入口点 "sdf_main"
                            plugin.find("sdf_main").ifPresentOrElse(entry -> {
                                try {
                                    MethodHandle mainFunc = Linker.nativeLinker().downcallHandle(
                                            entry, FunctionDescriptor.ofVoid()
                                    );
                                    mainFunc.invoke();
                                    LOGGER.info("[SDFMF] Successfully loaded plugin: {}", dll.getFileName());
                                } catch (Throwable e) {
                                    LOGGER.error("Plugin {} is too Fucked to load.", dll.getFileName());
                                }
                            }, () -> LOGGER.warn("Abandoned {}: No sdf_main found.", dll.getFileName()));

                        } catch (Exception e) {
                            LOGGER.error("Failed to map DLL: {}", dll.getFileName());
                        }
                    });
        } catch (Exception e) {
            LOGGER.error("Could not access sdf_plugins folder. Did your 5150 eat the disk?");
        }
    }
}
