package com.mcalotm.mixin;

import de.jakob.lotm.beyonders.abilities.demoness.common.CharmStacks;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.network.c2s.InteractionDialogueInitMessage;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Gives exponentially increasing MCA affection when the charmer starts
 * conversations with an MCA villager that is currently charmed by them.
 *
 * Works with both the active Demoness Charm ability and passive Charm Authority,
 * because both use LOTMCraft's shared CharmStacks state.
 */
@Mixin(value = InteractionDialogueInitMessage.class, remap = false)
public abstract class CharmedConversationMixin {

    private static final String CHARM_PLAYER_TAG = "mcalotm_charm_conversation_player";
    private static final String CHARM_COUNT_TAG = "mcalotm_charm_conversation_count";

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

        // Keep a separate conversation streak for the current charmer.
        // If another player charms the villager, their sequence starts at +5.
        CompoundTag data = villager.getPersistentData();
        String playerId = player.getUUID().toString();
        if (!playerId.equals(data.getString(CHARM_PLAYER_TAG))) {
            data.putString(CHARM_PLAYER_TAG, playerId);
            data.putInt(CHARM_COUNT_TAG, 0);
        }

        int conversationCount = Math.max(0, data.getInt(CHARM_COUNT_TAG));
        long doubledReward = 5L * (1L << Math.min(conversationCount, 29));
        int affectionReward = (int) Math.min(Integer.MAX_VALUE, doubledReward);

        // Advance the sequence after calculating this conversation's reward.
        data.putInt(CHARM_COUNT_TAG, Math.min(conversationCount + 1, 30));

        // Use MCA's native reward path so its affection, mood and feedback
        // systems are updated normally.
        villager.getVillagerBrain().rewardHearts(player, affectionReward);
    }
}
