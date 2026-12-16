package com.mcalotm;

import net.conczin.mca.entity.VillagerLike;
import net.conczin.mca.entity.ai.relationship.AgeState;
import net.minecraft.world.entity.LivingEntity;

/**
 * Bridges LOTMCraft's age-transfer abilities to MCA's authoritative age state.
 */
public final class McaAgeBridge {
    private McaAgeBridge() {}

    public static void ageUp(LivingEntity entity) {
        if (!(entity instanceof VillagerLike<?> villager)) {
            return;
        }

        AgeState current = villager.getAgeState();
        if (current == AgeState.UNASSIGNED || current == AgeState.ADULT) {
            return;
        }

        villager.setAgeState(current.getNext());
    }

    public static void makeYounger(LivingEntity entity) {
        if (!(entity instanceof VillagerLike<?> villager)) {
            return;
        }

        AgeState current = villager.getAgeState();
        if (current == AgeState.UNASSIGNED || current == AgeState.BABY) {
            return;
        }

        villager.setAgeState(AgeState.byId(current.ordinal() - 1));
    }
}
