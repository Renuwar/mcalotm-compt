package com.mcalotm.mixin;

import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "de.jakob.lotm.beyonders.abilities.error.handler.ThoroughTheftHandler$Session", remap = false)
public interface ThoroughTheftSessionAccessor {
    @Accessor(value = "target", remap = false)
    UUID mcalotm$getTarget();
}
