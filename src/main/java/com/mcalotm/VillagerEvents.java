package com.mcalotm;

import de.jakob.lotm.entity.goals.AbilityUseGoal;
import de.jakob.lotm.util.BeyonderData;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.relationship.AgeState;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

@EventBusSubscriber(modid = "mcalotm")
public final class VillagerEvents {
    @SubscribeEvent
    public static void onTick(EntityTickEvent.Post event) {
        Entity entity = event.getEntity();
        if (!(entity instanceof VillagerEntityMCA villager)) {
            return;
        }
        Level level = villager.level();
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }

        // NEW: a villager mid-potion is frozen and does nothing else until the ceremony ends.
        // Runs even if the master switch was turned off, so nobody is left floating forever.
        if (villager.getData(ModAttachments.CEREMONY).active()) {
            PotionRitual.tick(villager);
            return;
        }

        if (!Config.ENABLED.get()) {
            return;
        }
        VillagerBeyonderData data = villager.getData(ModAttachments.DATA);
        if (data.destined() && data.applied()) {
            FactionTasks.tick(villager, serverLevel);
            VillagerFight.tick(villager);
        }
        if (villager.tickCount < 20 || villager.tickCount % 20 != 0) {
            return;
        }
        if (!data.rolled()) {
            if (BeyonderData.isBeyonder((LivingEntity) villager)) {
                villager.setData(ModAttachments.DATA, new VillagerBeyonderData(true, false, true,
                        BeyonderData.getPathway((LivingEntity) villager),
                        BeyonderData.getSequence((LivingEntity) villager), 0.5f));
                return;
            }
            data = BeyonderRoller.roll(villager, serverLevel);
            villager.setData(ModAttachments.DATA, data);
        }
        // NEW: autoAwaken=false keeps destined villagers dormant until a potion/command awakens them.
        if (Config.AUTO_AWAKEN.get() && data.destined() && !data.applied() && villager.getAgeState() == AgeState.ADULT) {
            BeyonderData.setBeyonder((LivingEntity) villager, data.pathway(), data.sequence());
            data = data.withApplied();
            villager.setData(ModAttachments.DATA, data);
        }
        if (data.applied() && data.destined()) {
            ensureGoals(villager);
        }
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        if (event.getEntity() instanceof VillagerEntityMCA villager) {
            VillagerBeyonderData data = villager.getData(ModAttachments.DATA);
            if (data.destined() && data.applied()) {
                ensureGoals(villager);
            }
        }
    }

    public static void ensureGoals(VillagerEntityMCA villager) {
        if (!Config.USE_ABILITIES.get()) {
            return;
        }
        boolean attached = villager.goalSelector.getAvailableGoals().stream()
                .anyMatch(w -> w.getGoal() instanceof AbilityUseGoal);
        if (!attached) {
            villager.goalSelector.addGoal(4, (Goal) new AbilityUseGoal((Mob) villager));
        }
    }

    private VillagerEvents() {
    }
}
