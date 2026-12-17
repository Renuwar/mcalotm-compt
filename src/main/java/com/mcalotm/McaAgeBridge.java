package com.mcalotm;

import net.conczin.mca.entity.VillagerLike;
import net.conczin.mca.entity.ai.relationship.AgeState;
import net.minecraft.world.entity.LivingEntity;

/**
 * Bridges LOTMCraft's Error Pathway age abilities to MCA's authoritative age state.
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
     * Checks whether an MCA villager can receive one younger life stage.
     */
    public static boolean canMakeYounger(LivingEntity entity) {
        if (!(entity instanceof VillagerLike<?> villager)) {
            return false;
        }

        AgeState current = villager.getAgeState();
        return current != AgeState.UNASSIGNED && current != AgeState.BABY;
    }

    /**
     * Gives one MCA life stage back to a villager.
     *
     * @return true only when an MCA villager was actually made younger
     */
    public static boolean makeYounger(LivingEntity entity) {
        if (!(entity instanceof VillagerLike<?> villager) || !canMakeYounger(entity)) {
            return false;
        }

        AgeState current = villager.getAgeState();
        villager.setAgeState(AgeState.byId(current.ordinal() - 1));
        return true;
    }
}
