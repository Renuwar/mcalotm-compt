package com.mcalotm.mixin;

import com.mcalotm.McaAgeBridge;
import de.jakob.lotm.beyonders.abilities.error.GiftAbility;
import de.jakob.lotm.beyonders.abilities.twilight_giant.handlers.TwilightAging;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * LOTMCraft transfers ten years from the selected target to the caster.
 * Only after that transfer succeeds do we move an MCA villager one stage younger.
 */
@Mixin(value = GiftAbility.class, remap = false)
public abstract class GiftAgeMixin {
    @Redirect(
        method = "giftAge(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;)V",
        at = @At(
            value = "INVOKE",
            target = "Lde/jakob/lotm/beyonders/abilities/twilight_giant/handlers/TwilightAging;setYears(Lnet/minecraft/world/entity/LivingEntity;F)Z",
            ordinal = 1,
            remap = false
        ),
        remap = false
    )
    private boolean mcalotm$rejuvenateMcaVillager(LivingEntity target, float years) {
        boolean transferred = TwilightAging.setYears(target, years);
        if (transferred) {
            McaAgeBridge.makeYounger(target);
        }
        return transferred;
    }
}
