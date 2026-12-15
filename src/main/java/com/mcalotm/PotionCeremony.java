package com.mcalotm;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Saved state of a villager that is in the middle of drinking a Beyonder potion.
 * Stored as an attachment so the ceremony survives chunk unloads and world reloads.
 */
public record PotionCeremony(boolean active, String pathway, int sequence, int ticksLeft, int totalTicks,
                             boolean aligned, double x, double y, double z) {

    public static final PotionCeremony NONE = new PotionCeremony(false, "none", 10, 0, 0, false, 0, 0, 0);

    public static final Codec<PotionCeremony> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.optionalFieldOf("active", false).forGetter(PotionCeremony::active),
            Codec.STRING.optionalFieldOf("pathway", "none").forGetter(PotionCeremony::pathway),
            Codec.INT.optionalFieldOf("sequence", 10).forGetter(PotionCeremony::sequence),
            Codec.INT.optionalFieldOf("ticksLeft", 0).forGetter(PotionCeremony::ticksLeft),
            Codec.INT.optionalFieldOf("totalTicks", 0).forGetter(PotionCeremony::totalTicks),
            Codec.BOOL.optionalFieldOf("aligned", false).forGetter(PotionCeremony::aligned),
            Codec.DOUBLE.optionalFieldOf("x", 0.0).forGetter(PotionCeremony::x),
            Codec.DOUBLE.optionalFieldOf("y", 0.0).forGetter(PotionCeremony::y),
            Codec.DOUBLE.optionalFieldOf("z", 0.0).forGetter(PotionCeremony::z)
    ).apply(i, PotionCeremony::new));

    public PotionCeremony withTicksLeft(int ticks) {
        return new PotionCeremony(active, pathway, sequence, ticks, totalTicks, aligned, x, y, z);
    }
}
