package com.mcalotm;

import net.conczin.mca.entity.VillagerLike;
import net.conczin.mca.entity.ai.relationship.AgeState;
import net.minecraft.world.entity.LivingEntity;

/**
 * Bridges LOTMCraft's Error Pathway age theft to MCA's authoritative age state.
 */
public final class McaAgeBridge {
    private McaAgeBridge() {}

    /**
     * Steals one MCA life stage from a villager.
     *
     * @return true only when an MCA villager was actually aged up
     */
    public static boolean ageUp(LivingEntity entity) {
        if (!(entity instanceof VillagerLike<?> villager)) {
            return false;
        }

        AgeState current = villager.getAgeState();
        if (current == AgeState.UNASSIGNED || current == AgeState.ADULT) {
            return false;
        }

        villager.setAgeState(current.getNext());
        return true;
    }

    /**
     * Gives one MCA life stage back to a villager.
     *
     * @return true only when an MCA villager was actually made younger
     */
    public static boolean makeYounger(LivingEntity entity) {
        if (!(entity instanceof VillagerLike<?> villager)) {
            return false;
        }

        AgeState current = villager.getAgeState();
        if (current == AgeState.UNASSIGNED || current == AgeState.BABY) {
            return false;
        }

        villager.setAgeState(AgeState.byId(current.ordinal() - 1));
        return true;
    }
}
