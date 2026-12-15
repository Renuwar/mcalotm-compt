package com.mcalotm;

import java.util.EnumSet;

import de.jakob.lotm.util.helper.AbilityUtil;
import net.conczin.mca.entity.ai.MemoryModuleTypeMCA;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;

/**
 * LOTMCraft's NPC combat AI reads Mob#getTarget(). MCA villagers keep their enemy in the
 * vanilla Brain instead (ATTACK_TARGET / MCA's NEAREST_GUARD_ENEMY), so Mob#getTarget() is always null.
 * This goal copies the brain's enemy into Mob#setTarget() so AbilityUseGoal has something to aim at.
 * Non-guard villagers that get hurt also defend themselves against whatever hurt them.
 */
public class BrainTargetBridgeGoal extends Goal {
    private static final int SELF_DEFENCE_TICKS = 200;

    private final Villager villager;

    public BrainTargetBridgeGoal(Villager villager) {
        this.villager = villager;
        this.setFlags(EnumSet.noneOf(Flag.class)); // never blocks movement or looking
    }

    @Override
    public boolean canUse() {
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        return true;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return false;
    }

    @Override
    public void tick() {
        LivingEntity target = villager.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
        if (target == null) {
            target = villager.getBrain().getMemory(MemoryModuleTypeMCA.NEAREST_GUARD_ENEMY).orElse(null);
        }
        if (target == null) {
            LivingEntity attacker = villager.getLastHurtByMob();
            if (attacker != null && villager.tickCount - villager.getLastHurtByMobTimestamp() < SELF_DEFENCE_TICKS) {
                target = attacker;
            }
        }
        if (target != null && !isAcceptable(target)) {
            target = null;
        }
        if (villager.getTarget() != target) {
            villager.setTarget(target);
        }
    }

    private boolean isAcceptable(LivingEntity target) {
        if (!target.isAlive()) return false;
        if (target instanceof AbstractVillager) return false;
        if (target instanceof Player && !Config.TARGET_PLAYERS.get()) return false;
        return AbilityUtil.mayTarget(villager, target); // LOTMCraft's own ally / subordinate rules
    }
}
