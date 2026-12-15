package com.mcalotm;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * What this mod remembers about a villager.
 *
 * rolled    - both checks have been performed (never rolled twice)
 * destined  - check 1 succeeded: this villager is meant to be a Beyonder
 * applied   - the pathway/sequence has actually been written into LOTMCraft's data
 *             (children are only "destined" until they grow up)
 * potential - hidden 0..1 value, inherited from parents like MCA's genes
 */
public record VillagerBeyonderData(boolean rolled, boolean destined, boolean applied,
                                   String pathway, int sequence, float potential) {

    public static final VillagerBeyonderData UNROLLED =
            new VillagerBeyonderData(false, false, false, "none", 10, 0.5f);

    public static final Codec<VillagerBeyonderData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.optionalFieldOf("rolled", false).forGetter(VillagerBeyonderData::rolled),
            Codec.BOOL.optionalFieldOf("destined", false).forGetter(VillagerBeyonderData::destined),
            Codec.BOOL.optionalFieldOf("applied", false).forGetter(VillagerBeyonderData::applied),
            Codec.STRING.optionalFieldOf("pathway", "none").forGetter(VillagerBeyonderData::pathway),
            Codec.INT.optionalFieldOf("sequence", 10).forGetter(VillagerBeyonderData::sequence),
            Codec.FLOAT.optionalFieldOf("potential", 0.5f).forGetter(VillagerBeyonderData::potential)
    ).apply(i, VillagerBeyonderData::new));

    public static VillagerBeyonderData ordinary(float potential) {
        return new VillagerBeyonderData(true, false, false, "none", 10, potential);
    }

    public static VillagerBeyonderData destined(String pathway, int sequence, float potential) {
        return new VillagerBeyonderData(true, true, false, pathway, sequence, potential);
    }

    public VillagerBeyonderData withApplied() {
        return new VillagerBeyonderData(rolled, destined, true, pathway, sequence, potential);
    }
}
