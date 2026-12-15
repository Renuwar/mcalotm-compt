package com.mcalotm;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;

@Mod(McaLotmMod.MODID)
public class McaLotmMod {
    public static final String MODID = "mcalotm";

    public McaLotmMod(IEventBus modBus, ModContainer container) {
        ModAttachments.REGISTER.register(modBus);
        container.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }
}
