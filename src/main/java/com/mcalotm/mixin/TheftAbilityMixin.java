package com.mcalotm.mixin;

import com.mcalotm.McaAgeBridge;
import de.jakob.lotm.beyonders.abilities.core.Ability;
import de.jakob.lotm.beyonders.abilities.error.TheftAbility;
import de.jakob.lotm.beyonders.abilities.error.handler.TheftHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Ages an MCA villager up only when LOTMCraft confirms a successful theft.
 */
@Mixin(value = TheftAbility.class, remap = false)
public abstract class TheftAbilityMixin {
    @Redirect(
        method = "quickTheft(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/server/level/ServerPlayer;)V",
        at = @At(
            value = "INVOKE",
            target = "Lde/jakob/lotm/beyonders/abilities/error/handler/TheftHandler;stealRandomItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/player/Player;Lde/jakob/lotm/beyonders/abilities/core/Ability;)Z",
            remap = false
        ),
        remap = false
    )
    private boolean mcalotm$ageAfterQuickTheft(LivingEntity target, Player thief, Ability ability) {
        boolean stolen = TheftHandler.stealRandomItem(target, thief, ability);
        if (stolen) {
            McaAgeBridge.ageUp(target);
        }
        return stolen;
    }

    @Redirect(
        method = "spiritualTheft(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/server/level/ServerPlayer;)V",
        at = @At(
            value = "INVOKE",
            target = "Lde/jakob/lotm/beyonders/abilities/error/handler/TheftHandler;stealSpiritualItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/player/Player;Lde/jakob/lotm/beyonders/abilities/core/Ability;)Z",
            remap = false
        ),
        remap = false
    )
    private boolean mcalotm$ageAfterSpiritualTheft(LivingEntity target, Player thief, Ability ability) {
        boolean stolen = TheftHandler.stealSpiritualItem(target, thief, ability);
        if (stolen) {
            McaAgeBridge.ageUp(target);
        }
        return stolen;
    }
}
