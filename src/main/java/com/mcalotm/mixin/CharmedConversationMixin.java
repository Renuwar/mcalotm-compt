package com.mcalotm.mixin;

import de.jakob.lotm.beyonders.abilities.demoness.common.CharmStacks;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.network.c2s.InteractionDialogueInitMessage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Gives the player a small MCA affection bonus when starting a conversation
 * with an MCA villager currently charmed by that same player.
 *
 * Works with both the active Demoness Charm ability and passive Charm Authority,
 * because both use LOTMCraft's shared CharmStacks state.
 */
@Mixin(value = InteractionDialogueInitMessage.class, remap = false)
public abstract class CharmedConversationMixin {

    @Inject(
        method = "handleServer(Lnet/minecraft/server/level/ServerPlayer;)V",
        at = @At("TAIL"),
        remap = false
    )
    private void mcalotm$rewardCharmedConversation(
        ServerPlayer player,
        CallbackInfo ci
    ) {
        InteractionDialogueInitMessage message =
            (InteractionDialogueInitMessage) (Object) this;
        Entity target = player.serverLevel().getEntity(message.villagerUUID());

        if (!(target instanceof VillagerEntityMCA villager)) {
            return;
        }

        if (CharmStacks.stacks(villager) <= 0
                || !player.getUUID().equals(CharmStacks.casterOf(villager))) {
            return;
        }

        // Use MCA's native reward path so its affection, mood and feedback
        // systems are updated normally.
        villager.getVillagerBrain().rewardHearts(player, 5);
    }
}
