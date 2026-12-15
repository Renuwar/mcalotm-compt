package com.mcalotm;

import de.jakob.lotm.util.helper.AbilityUtil;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.MemoryModuleTypeMCA;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.schedule.Activity;

/**
 * Makes a Beyonder villager fight instead of run.
 *
 * Why villagers run: the first behaviour in every adult villager's CORE package is VillagerPanicTrigger.
 * Whenever a NEAREST_HOSTILE or HURT_BY memory exists it switches the brain to Activity.PANIC, whose
 * behaviours walk away from the threat. MCA guards avoid this; ordinary villagers do not.
 *
 * What we do, once per tick AFTER the brain has run:
 *  1. find the threat (brain memories, MCA guard enemy, whoever hurt us) and remember it ourselves,
 *  2. publish it with Mob#setTarget so LOTMCraft's AbilityUseGoal has something to aim at,
 *  3. if healthy enough, wipe the "scary" memories, undo any panic that started this tick,
 *     walk toward the threat and melee it when close.
 * Below the health threshold we stop interfering, so MCA's normal flee logic takes over.
 */
public final class VillagerFight {
    private static final double SIGHT = 24.0;
    private static final double HOLD_DISTANCE = 3.0;
    private static final double MELEE_REACH = 2.5;
    private static final int MEMORY_TICKS = 100;
    private static final int SELF_DEFENCE_TICKS = 200;
    private static final long MELEE_COOLDOWN = 20L;

    /** Per-villager runtime state (attached but never saved). */
    public static final class State {
        LivingEntity threat;
        int memory;
        boolean fighting;
    }

    public static void tick(VillagerEntityMCA v) {
        State st = v.getData(ModAttachments.FIGHT_STATE);
        Brain<?> brain = v.getBrain();

        // 1. who are we afraid of / angry at?
        LivingEntity seen = findThreat(v, brain);
        if (seen != null) {
            st.threat = seen;
            st.memory = MEMORY_TICKS;
        } else if (st.memory > 0) {
            st.memory--;
        } else {
            st.threat = null;
        }
        LivingEntity threat = st.threat;
        if (threat != null && (!threat.isAlive() || threat.level() != v.level()
                || v.distanceToSqr(threat) > SIGHT * SIGHT)) {
            st.threat = null;
            st.memory = 0;
            threat = null;
        }

        // 2. abilities aim at Mob#getTarget()
        if (v.getTarget() != threat) {
            v.setTarget(threat);
        }

        // 3. decide: stand and fight, or leave it to MCA (which makes the villager flee)
        boolean fight = Config.FIGHT_BACK.get()
                && threat != null
                && !v.hasIgnitedCreeperThreat()
                && v.getHealth() >= v.getMaxHealth() * Config.FLEE_BELOW_HEALTH.get();

        if (!fight) {
            if (st.fighting) {
                st.fighting = false;
                if (threat != null) {
                    // we were hiding the danger; show it again so the villager panics right away
                    brain.setMemory(MemoryModuleType.NEAREST_HOSTILE, threat);
                }
            }
            return;
        }
        st.fighting = true;

        if (v.isSleeping()) {
            v.stopSleeping();
        }

        // hide the danger from VillagerPanicTrigger and undo any panic that started this tick
        brain.eraseMemory(MemoryModuleType.NEAREST_HOSTILE);
        brain.eraseMemory(MemoryModuleType.HURT_BY);
        brain.eraseMemory(MemoryModuleType.HURT_BY_ENTITY);
        if (brain.isActive(Activity.PANIC)) {
            brain.setActiveActivityIfPossible(Activity.IDLE);
            brain.eraseMemory(MemoryModuleType.PATH);
            v.getNavigation().stop();
        }

        // steer: close in to melee range, or hold position. (Never walk up to a creeper.)
        double distance = v.distanceTo(threat);
        if (threat instanceof Creeper) {
            BehaviorUtils.lookAtEntity(v, threat);
            brain.setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(v.blockPosition(), 0.5f, 1));
            return;
        }
        if (distance > HOLD_DISTANCE) {
            BehaviorUtils.setWalkAndLookTargetMemories(v, threat, 0.65f, (int) HOLD_DISTANCE);
        } else {
            BehaviorUtils.lookAtEntity(v, threat);
            // keeps strolling/chore behaviours from starting (they need WALK_TARGET to be absent)
            brain.setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(v.blockPosition(), 0.5f, 1));
        }

        // melee, same call MCA's own attack task makes
        double reach = MELEE_REACH + threat.getBbWidth() / 2.0;
        if (distance <= reach && v.hasLineOfSight(threat)
                && !brain.hasMemoryValue(MemoryModuleType.ATTACK_COOLING_DOWN)) {
            v.swing(InteractionHand.MAIN_HAND);
            v.doHurtTarget(threat);
            brain.setMemoryWithExpiry(MemoryModuleType.ATTACK_COOLING_DOWN, true, MELEE_COOLDOWN);
        }
    }

    private static LivingEntity findThreat(VillagerEntityMCA v, Brain<?> brain) {
        LivingEntity t = brain.getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
        if (!acceptable(v, t)) t = brain.getMemory(MemoryModuleTypeMCA.NEAREST_GUARD_ENEMY).orElse(null);
        if (!acceptable(v, t)) t = brain.getMemory(MemoryModuleType.NEAREST_HOSTILE).orElse(null);
        if (!acceptable(v, t)) t = brain.getMemory(MemoryModuleType.HURT_BY_ENTITY).orElse(null);
        if (!acceptable(v, t)) {
            LivingEntity attacker = v.getLastHurtByMob();
            t = (attacker != null && v.tickCount - v.getLastHurtByMobTimestamp() < SELF_DEFENCE_TICKS) ? attacker : null;
        }
        return acceptable(v, t) ? t : null;
    }

    private static boolean acceptable(VillagerEntityMCA v, LivingEntity t) {
        if (t == null || !t.isAlive()) return false;
        if (t instanceof AbstractVillager) return false;
        if (t instanceof Player && !Config.TARGET_PLAYERS.get()) return false;
        return AbilityUtil.mayTarget(v, t); // LOTMCraft's own ally / subordinate rules
    }

    private VillagerFight() {}
}
