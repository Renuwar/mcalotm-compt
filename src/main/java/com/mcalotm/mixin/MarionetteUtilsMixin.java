package com.mcalotm.mixin;

import de.jakob.lotm.beyonders.abilities.fool.marionettes.MarionetteUtils;
import net.conczin.mca.Config;
import net.conczin.mca.entity.VillagerLike;
import net.conczin.mca.entity.ai.Memories;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * On successful conversion, set the controller's native MCA hearts to the
 * highest configured relationship threshold. Memories persists through MCA's
 * normal villager save data; no family or other player records are modified.
 */
@Mixin(value = MarionetteUtils.class, remap = false)
public abstract class MarionetteUtilsMixin {
    @Inject(
        method = "turnEntityIntoMarionette(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/player/Player;)Z",
        at = @At("RETURN"),
        remap = false
    )
    private static void mcalotm$maxControllerAffection(
        LivingEntity target,
        Player controller,
        CallbackInfoReturnable<Boolean> cir
    ) {
        if (!cir.getReturnValueZ() || !(target instanceof VillagerLike<?> villager)) {
            return;
        }

        Config config = Config.getInstance();
        int highestConfiguredThreshold = Math.max(
            Math.max(config.marriageHeartsRequirement, config.heartsToBeConsideredAsFriend),
            Math.max(config.engagementHeartsRequirement, Math.max(config.bouquetHeartsRequirement, config.greetHeartsThreshold))
        );

        Memories memories = villager.getVillagerBrain().getMemoriesForPlayer(controller);
        memories.setHearts(highestConfiguredThreshold);
    }
}
