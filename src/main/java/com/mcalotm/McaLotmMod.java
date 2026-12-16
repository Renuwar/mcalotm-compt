package com.mcalotm;

import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

@Mod(McaLotmMod.MODID)
public class McaLotmMod {
    public static final String MODID = "mcalotm";

    public McaLotmMod(IEventBus modBus, ModContainer container) {
        ModAttachments.REGISTER.register(modBus);
        ModItems.REGISTER.register(modBus);
        modBus.addListener(McaLotmMod::addToCreativeTab);
        modBus.addListener(Cfg::onLoading);
        modBus.addListener(Cfg::onReloading);
        container.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(ModItems.GATHERING_BELL.get());
        }
    }
}
