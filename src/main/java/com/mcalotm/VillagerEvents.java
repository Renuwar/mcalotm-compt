package com.mcalotm;

import de.jakob.lotm.entity.goals.AbilityUseGoal;
import de.jakob.lotm.util.BeyonderData;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.relationship.AgeState;
import net.minecraft.server.level.ServerLevel;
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

    /**
     * Runs for every entity in the world every tick, so the first lines must reject everything that
     * is not an MCA villager as cheaply as possible. Per villager the fast path is: one attachment
     * existence check, one config flag, one attachment read. Everything slower runs once a second.
     */
    @SubscribeEvent
    public static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof VillagerEntityMCA villager)) {
            return;
        }
        Level level = villager.level();
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }

        // A villager mid-potion is frozen and does nothing else until the ceremony ends.
        // Runs even if the master switch was turned off, so nobody is left floating forever.
        if (PotionRitual.isDrinking(villager)) {
            PotionRitual.tick(villager);
            return;
        }

        if (!Cfg.enabled) {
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
        slowTick(villager, serverLevel, data);
    }

    /** Once-a-second work: roll, awaken, attach goals. Ordinary villagers stop here after their roll. */
    private static void slowTick(VillagerEntityMCA villager, ServerLevel serverLevel, VillagerBeyonderData data) {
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
        if (!data.destined()) {
            return; // ordinary villager: nothing more to do, ever
        }
        if (!data.applied()) {
            if (Cfg.autoAwaken && villager.getAgeState() == AgeState.ADULT) {
                BeyonderData.setBeyonder((LivingEntity) villager, data.pathway(), data.sequence());
                villager.setData(ModAttachments.DATA, data.withApplied());
            } else {
                return;
            }
        }
        ensureGoals(villager);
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

    /** Attaches the ability goal once. Afterwards the goal list is only re-checked every 10 seconds. */
    public static void ensureGoals(VillagerEntityMCA villager) {
        if (!Cfg.useAbilities) {
            return;
        }
        VillagerFight.State st = villager.getData(ModAttachments.FIGHT_STATE);
        if (st.goalsAttached && villager.tickCount % 200 != 0) {
            return;
        }
        boolean attached = false;
        for (var wrapped : villager.goalSelector.getAvailableGoals()) {
            if (wrapped.getGoal() instanceof AbilityUseGoal) {
                attached = true;
                break;
            }
        }
        if (!attached) {
            villager.goalSelector.addGoal(4, (Goal) new AbilityUseGoal((Mob) villager));
        }
        st.goalsAttached = true;
    }

    private VillagerEvents() {
    }
}
