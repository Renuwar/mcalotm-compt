package com.mcalotm;

import de.jakob.lotm.util.helper.AbilityUtil;
import java.util.UUID;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.MemoryModuleTypeMCA;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.schedule.Activity;

public final class VillagerFight {
    private static final int SELF_DEFENCE_TICKS = 200;
    /** An idle villager only looks around this often (in ticks). Fighting runs every tick. */
    private static final int IDLE_SCAN_INTERVAL = 5;

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void tick(VillagerEntityMCA v) {
        State st = v.getData(ModAttachments.FIGHT_STATE);
        // Nothing going on: only scan for threats a few times a second instead of every tick.
        boolean busy = st.threat != null || st.fighting || st.memory > 0;
        if (!busy && (v.tickCount + v.getId()) % IDLE_SCAN_INTERVAL != 0) {
            return;
        }

        Brain brain = v.getBrain();
        LivingEntity seen = findThreat(v, st, brain);
        if (seen != null) {
            st.threat = seen;
            st.memory = 100;
        } else if (st.memory > 0) {
            --st.memory;
        } else {
            st.threat = null;
        }
        LivingEntity threat = st.threat;
        if (threat != null && (!threat.isAlive() || threat.level() != v.level() || v.distanceToSqr((Entity) threat) > 576.0)) {
            st.threat = null;
            st.memory = 0;
            threat = null;
        }
        // A player we are no longer allowed to fight (grudge expired) is dropped immediately.
        if (threat instanceof Player && !acceptable(v, st, threat)) {
            st.threat = null;
            st.memory = 0;
            threat = null;
        }
        if (v.getTarget() != threat) {
            v.setTarget(threat);
        }
        boolean fight = Cfg.fightBack && threat != null && !v.hasIgnitedCreeperThreat()
                && (double) v.getHealth() >= (double) v.getMaxHealth() * Cfg.fleeBelowHealth;
        if (!fight) {
            if (st.fighting) {
                st.fighting = false;
                if (threat != null) {
                    brain.setMemory(MemoryModuleType.NEAREST_HOSTILE, threat);
                }
            }
            return;
        }
        st.fighting = true;
        if (v.isSleeping()) {
            v.stopSleeping();
        }
        brain.eraseMemory(MemoryModuleType.NEAREST_HOSTILE);
        brain.eraseMemory(MemoryModuleType.HURT_BY);
        brain.eraseMemory(MemoryModuleType.HURT_BY_ENTITY);
        if (brain.isActive(Activity.PANIC)) {
            brain.setActiveActivityIfPossible(Activity.IDLE);
            brain.eraseMemory(MemoryModuleType.PATH);
            v.getNavigation().stop();
        }
        double distance = v.distanceTo((Entity) threat);
        if (threat instanceof Creeper) {
            BehaviorUtils.lookAtEntity((LivingEntity) v, (LivingEntity) threat);
            brain.setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(v.blockPosition(), 0.5f, 1));
            return;
        }
        if (distance > 3.0) {
            BehaviorUtils.setWalkAndLookTargetMemories((LivingEntity) v, (Entity) threat, 0.65f, 3);
        } else {
            BehaviorUtils.lookAtEntity((LivingEntity) v, (LivingEntity) threat);
            brain.setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(v.blockPosition(), 0.5f, 1));
        }
        double reach = 2.5 + (double) threat.getBbWidth() / 2.0;
        if (distance <= reach && v.hasLineOfSight((Entity) threat) && !brain.hasMemoryValue(MemoryModuleType.ATTACK_COOLING_DOWN)) {
            v.swing(InteractionHand.MAIN_HAND);
            v.doHurtTarget((Entity) threat);
            brain.setMemoryWithExpiry(MemoryModuleType.ATTACK_COOLING_DOWN, true, 20L);
        }
    }

    private static LivingEntity findThreat(VillagerEntityMCA v, State st, Brain<?> brain) {
        LivingEntity t = null;
        // The player who hit us comes first, so we focus them instead of a nearby zombie.
        if (st.grudge != null) {
            if (v.level().getGameTime() <= st.grudgeUntil) {
                t = v.level().getPlayerByUUID(st.grudge);
            } else {
                st.grudge = null; // expired
            }
        }
        if (!acceptable(v, st, t)) {
            t = brain.getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
        }
        if (!acceptable(v, st, t)) {
            t = brain.getMemory(MemoryModuleTypeMCA.NEAREST_GUARD_ENEMY).orElse(null);
        }
        if (!acceptable(v, st, t)) {
            t = brain.getMemory(MemoryModuleType.NEAREST_HOSTILE).orElse(null);
        }
        if (!acceptable(v, st, t)) {
            t = brain.getMemory(MemoryModuleType.HURT_BY_ENTITY).orElse(null);
        }
        if (!acceptable(v, st, t)) {
            LivingEntity attacker = v.getLastHurtByMob();
            t = attacker != null && v.tickCount - v.getLastHurtByMobTimestamp() < SELF_DEFENCE_TICKS ? attacker : null;
        }
        return acceptable(v, st, t) ? t : null;
    }

    private static boolean acceptable(VillagerEntityMCA v, State st, LivingEntity t) {
        if (t == null || !t.isAlive()) {
            return false;
        }
        if (t instanceof AbstractVillager) {
            return false;
        }
        if (t instanceof Player player) {
            if (isOwner(v, player)) {
                return false; // recruits never turn on the player who recruited them
            }
            if (!Cfg.targetPlayers && !hasGrudge(v, st, player)) {
                return false;
            }
        }
        return AbilityUtil.mayTarget((LivingEntity) v, t);
    }

    private static boolean isOwner(VillagerEntityMCA v, Player player) {
        UUID owner = FactionManager.ownerOf(v);
        return owner != null && owner.equals(player.getUUID());
    }

    /** True while this player recently hurt the villager and retaliation is enabled. */
    private static boolean hasGrudge(VillagerEntityMCA v, State st, Player player) {
        return Cfg.retaliate
                && player.getUUID().equals(st.grudge)
                && v.level().getGameTime() <= st.grudgeUntil;
    }

    private VillagerFight() {
    }

    public static final class State {
        LivingEntity threat;
        int memory;
        boolean fighting;
        /** The player to fight back against, and the game time the grudge runs out. */
        UUID grudge;
        long grudgeUntil;
        /** The ability goal is attached; it is only re-verified every 10 seconds. */
        boolean goalsAttached;
    }
}
