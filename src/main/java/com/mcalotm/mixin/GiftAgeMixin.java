package com.mcalotm.mixin;

import com.mcalotm.McaAgeBridge;
import de.jakob.lotm.beyonders.abilities.error.GiftAbility;
import de.jakob.lotm.beyonders.abilities.twilight_giant.handlers.TwilightAging;
import net.conczin.mca.entity.VillagerLike;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Makes LOTMCraft's dedicated Gift Age option transfer one MCA life stage
 * from the selected villager to the caster. Other Gift options are untouched.
 */
@Mixin(value = GiftAbility.class, remap = false)
public abstract class GiftAgeMixin {
    @Redirect(
        method = "giftAge(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;)V",
        at = @At(
            value = "INVOKE",
            target = "Lde/jakob/lotm/beyonders/abilities/twilight_giant/handlers/TwilightAging;years(Lnet/minecraft/world/entity/LivingEntity;)F",
            ordinal = 0,
            remap = false
        ),
        remap = false
    )
    private float mcalotm$getGiftableAge(LivingEntity target) {
        if (target instanceof VillagerLike<?>) {
            if (!McaAgeBridge.canMakeYounger(target)) {
                return 0f;
            }
            // GiftAbility requires at least ten LOTM years before it transfers age.
            // MCA life stages are separate from LOTM's stored year counter.
            return Math.max(10f, TwilightAging.years(target));
        }

        return TwilightAging.years(target);
    }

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
        if (!transferred) {
            return false;
        }

        if (target instanceof VillagerLike<?>) {
            return McaAgeBridge.makeYounger(target);
        }

        return true;
    }
}
