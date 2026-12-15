package com.mcalotm;

import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Remembers which player hurt a Beyonder villager so VillagerFight can fight that player back. */
@EventBusSubscriber(modid = "mcalotm")
public final class VillagerRetaliation {

    @SubscribeEvent
    public static void onDamaged(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof VillagerEntityMCA villager)) {
            return;
        }
        if (villager.level().isClientSide()) {
            return;
        }
        if (!Config.ENABLED.get() || !Config.RETALIATE_AGAINST_PLAYERS.get()) {
            return;
        }
        // getEntity() is the real attacker, so arrows and other projectiles count as their owner.
        if (!(event.getSource().getEntity() instanceof Player player)) {
            return;
        }
        if (player.getUUID().equals(villager.getData(ModAttachments.FACTION).ownerUuid())) {
            return; // a recruit does not fight back against its own faction leader
        }
        VillagerBeyonderData data = villager.getData(ModAttachments.DATA);
        if (!(data.destined() && data.applied())) {
            return; // only Beyonder villagers fight back
        }
        VillagerFight.State state = villager.getData(ModAttachments.FIGHT_STATE);
        state.grudge = player.getUUID();
        state.grudgeUntil = villager.level().getGameTime() + Config.RETALIATION_SECONDS.get() * 20L;
    }

    private VillagerRetaliation() {
    }
}
