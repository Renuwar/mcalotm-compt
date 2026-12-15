package com.mcalotm;

import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items REGISTER = DeferredRegister.createItems(McaLotmMod.MODID);

    public static final DeferredItem<GatheringBellItem> GATHERING_BELL =
            REGISTER.registerItem("gathering_bell", GatheringBellItem::new);

    private ModItems() {
    }
}
