package com.mcalotm;

import de.jakob.lotm.beyonders.potions.BeyonderPotion;
import de.jakob.lotm.beyonders.potions.PotionItemHandler;
import de.jakob.lotm.damage.ModDamageTypes;
import de.jakob.lotm.util.BeyonderData;
import de.jakob.lotm.util.helper.AdvancementUtil;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.relationship.AgeState;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Feeding a Beyonder potion to an MCA villager.
 *
 * LOTMCraft's own AdvancementUtil.advance() only completes for players (its internal
 * activeAdvancements map is only filled for Player entities), so for villagers we run our own
 * ceremony and reuse LOTM's public pieces: the ascension visuals, the duration formula and the
 * "loosing control" damage type.
 */
public final class PotionRitual {

    /**
     * THE ALIGNMENT RULE. Change this one method to change what counts as "aligned".
     *
     * - Villager is already a Beyonder: potion must be the same pathway and exactly one step stronger.
     * - Villager is not a Beyonder: potion must match the pathway AND sequence they were rolled/destined for.
     *   (Ordinary villagers have no destiny, so any potion is misaligned for them.)
     */
    public static boolean isAligned(VillagerEntityMCA villager, VillagerBeyonderData data, String pathway, int sequence) {
        if (BeyonderData.isBeyonder(villager)) {
            return BeyonderData.getPathway(villager).equals(pathway)
                    && sequence == BeyonderData.getSequence(villager) - 1;
        }
        return data.destined() && data.pathway().equals(pathway) && data.sequence() == sequence;
    }

    /** True while this villager is in the middle of drinking a potion. */
    public static boolean isDrinking(VillagerEntityMCA villager) {
        return villager.hasData(ModAttachments.CEREMONY);
    }

    /** Called on the server when a player right-clicks a villager holding a Beyonder potion. */
    public static void feed(Player player, VillagerEntityMCA villager, ItemStack stack, BeyonderPotion potion) {
        String pathway = potion.getPathway();
        int sequence = potion.getSequence();
        String name = villager.getName().getString();

        if (isDrinking(villager)) {
            msg(player, name + " is already in the middle of an ascension.");
            return;
        }
        if (villager.getAgeState() != AgeState.ADULT) {
            msg(player, name + " is too young to drink this.");
            return;
        }
        if (AdvancementUtil.isWeakerPotionOfOwnPathway(villager, pathway, sequence)) {
            msg(player, name + " is already stronger than this potion.");
            return;
        }

        VillagerBeyonderData data = villager.getData(ModAttachments.DATA);
        boolean aligned = isAligned(villager, data, pathway, sequence);

        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
            ItemStack bottle = new ItemStack(PotionItemHandler.EMPTY_BOTTLE.get());
            if (!player.getInventory().add(bottle)) {
                player.drop(bottle, false);
            }
        }

        begin(villager, pathway, sequence, aligned);
        msg(player, name + " drinks the potion...");
    }

    private static void begin(VillagerEntityMCA villager, String pathway, int sequence, boolean aligned) {
        int duration = AdvancementUtil.calculateAdvancementDuration(sequence);

        villager.stopRiding();
        if (villager.isSleeping()) {
            villager.stopSleeping();
        }
        villager.getNavigation().stop();
        villager.playSound(SoundEvents.GENERIC_DRINK, 1.0f, 1.0f);

        // Hover a little above the ground like a player does, unless something is in the way.
        double hoverY = villager.getY();
        if (villager.level().noCollision(villager, villager.getBoundingBox().move(0.0, 1.5, 0.0))) {
            hoverY += 1.5;
        }

        villager.setData(ModAttachments.CEREMONY,
                new PotionCeremony(true, pathway, sequence, duration, duration, aligned,
                        villager.getX(), hoverY, villager.getZ()));
        AdvancementUtil.sendAscension(villager, pathway, sequence, duration, 0); // phase 0 = start
    }

    /** Runs every tick while a villager has an active ceremony. */
    public static void tick(VillagerEntityMCA villager) {
        if (!isDrinking(villager)) {
            return;
        }
        PotionCeremony c = villager.getData(ModAttachments.CEREMONY);
        if (!c.active()) {
            villager.removeData(ModAttachments.CEREMONY);
            return;
        }

        // Hold the villager in place for the whole animation.
        villager.getNavigation().stop();
        villager.setDeltaMovement(Vec3.ZERO);
        villager.teleportTo(c.x(), c.y(), c.z());
        villager.resetFallDistance();

        if (c.ticksLeft() > 0) {
            villager.setData(ModAttachments.CEREMONY, c.withTicksLeft(c.ticksLeft() - 1));
            return;
        }

        // Animation finished.
        villager.removeData(ModAttachments.CEREMONY);
        if (c.aligned()) {
            succeed(villager, c);
        } else {
            fail(villager, c);
        }
    }

    private static void succeed(VillagerEntityMCA villager, PotionCeremony c) {
        BeyonderData.setBeyonder(villager, c.pathway(), c.sequence());
        VillagerBeyonderData old = villager.getData(ModAttachments.DATA);
        villager.setData(ModAttachments.DATA,
                new VillagerBeyonderData(true, true, true, c.pathway(), c.sequence(), old.potential()));
        VillagerEvents.ensureGoals(villager);
        villager.resetFallDistance();
        AdvancementUtil.sendAscension(villager, c.pathway(), c.sequence(), c.totalTicks(), 1); // phase 1 = success
    }

    private static void fail(VillagerEntityMCA villager, PotionCeremony c) {
        AdvancementUtil.sendAscension(villager, c.pathway(), c.sequence(), c.totalTicks(), 2); // phase 2 = failure
        villager.hurt(ModDamageTypes.source(villager.level(), ModDamageTypes.LOOSING_CONTROL), Float.MAX_VALUE);
        if (villager.isAlive()) {
            villager.kill();
        }
    }

    private static void msg(Player player, String text) {
        player.displayClientMessage(Component.literal(text), true);
    }

    private PotionRitual() {
    }
}
