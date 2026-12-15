package com.mcalotm;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import de.jakob.lotm.util.BeyonderData;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.relationship.EntityRelationship;
import net.conczin.mca.server.world.data.FamilyTreeNode;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** The two checks, plus inheritance from parents. */
public final class BeyonderRoller {

    public static VillagerBeyonderData roll(VillagerEntityMCA villager, ServerLevel level) {
        RandomSource rng = villager.getRandom();
        List<LivingEntity> parents = findParents(villager, level);

        float potential = rollPotential(parents, rng);

        // ---- CHECK 1: does this villager become a Beyonder? ----
        double chance = Config.BEYONDER_CHANCE.get() * (0.5 + potential);
        List<String> parentPathways = new ArrayList<>();
        for (LivingEntity parent : parents) {
            if (BeyonderData.isBeyonder(parent)) {
                chance *= Config.PARENT_CHANCE_MULTIPLIER.get();
                parentPathways.add(BeyonderData.getPathway(parent));
            }
        }
        chance = Math.min(1.0, chance);
        if (rng.nextDouble() >= chance) {
            return VillagerBeyonderData.ordinary(potential);
        }

        // ---- pathway: inherited from a Beyonder parent, otherwise random ----
        String pathway;
        if (!parentPathways.isEmpty() && rng.nextDouble() < Config.PARENT_PATHWAY_CHANCE.get()) {
            pathway = parentPathways.get(rng.nextInt(parentPathways.size()));
        } else {
            List<String> all = BeyonderData.implementedPathways;
            pathway = all.get(rng.nextInt(all.size()));
        }

        // ---- CHECK 2: which sequence? (lower number = stronger) ----
        int strongest = Math.max(Config.HIGHEST_SEQUENCE.get(), BeyonderData.getHighestImplementedSequence(pathway));
        strongest = Mth.clamp(strongest, 0, 9);
        // Higher potential -> larger exponent -> stronger results more often.
        double exponent = Config.SEQUENCE_SKEW.get() * (0.7 + 0.7 * potential);
        int sequence = strongest + (int) Math.floor(Math.pow(rng.nextDouble(), exponent) * (10 - strongest));
        sequence = Mth.clamp(sequence, strongest, 9);

        return VillagerBeyonderData.destined(pathway, sequence, potential);
    }

    /** Same blending idea as MCA's Genetics.Gene.mutate(): random mix of both parents plus a small mutation. */
    private static float rollPotential(List<LivingEntity> parents, RandomSource rng) {
        if (parents.isEmpty()) {
            return (rng.nextFloat() + rng.nextFloat()) / 2.0f; // bell-ish curve around 0.5
        }
        float m = potentialOf(parents.get(0));
        float f = parents.size() > 1 ? potentialOf(parents.get(1)) : 0.5f;
        float mix = rng.nextFloat();
        float mutation = (rng.nextFloat() - 0.5f) * 0.2f;
        return Mth.clamp(m * mix + f * (1.0f - mix) + mutation, 0.0f, 1.0f);
    }

    private static float potentialOf(LivingEntity parent) {
        VillagerBeyonderData d = parent.getData(ModAttachments.DATA);
        return d.rolled() ? d.potential() : 0.5f;
    }

    /** Parents that are currently loaded. Unloaded or unknown parents are simply ignored. */
    private static List<LivingEntity> findParents(VillagerEntityMCA villager, ServerLevel level) {
        List<LivingEntity> result = new ArrayList<>();
        EntityRelationship.of(villager).ifPresent(rel -> {
            FamilyTreeNode node = rel.getFamilyEntry();
            for (UUID id : new UUID[]{node.mother(), node.father()}) {
                if (!FamilyTreeNode.isValid(id)) continue;
                Entity e = level.getEntity(id);
                if (e instanceof LivingEntity living) result.add(living);
            }
        });
        return result;
    }

    private BeyonderRoller() {}
}
