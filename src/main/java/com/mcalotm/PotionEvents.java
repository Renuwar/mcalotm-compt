package com.mcalotm;

import de.jakob.lotm.beyonders.potions.BeyonderPotion;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = "mcalotm")
public final class PotionEvents {

    /**
     * MCA opens its dialogue screen from VillagerEntityMCA.interactAt (server side), which NeoForge
     * fires as EntityInteractSpecific first. Cancelling it here, at highest priority, stops the
     * screen from opening when the player is holding a Beyonder potion.
     * The client is left alone on purpose: cancelling client-side would stop the packet reaching the server.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onInteract(PlayerInteractEvent.EntityInteractSpecific event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        if (!(event.getTarget() instanceof VillagerEntityMCA villager)) {
            return;
        }
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof BeyonderPotion potion)) {
            return;
        }
        if (!Config.ENABLED.get() || !Config.POTIONS_ENABLED.get()) {
            return;
        }

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        PotionRitual.feed(event.getEntity(), villager, stack, potion);
    }

    private PotionEvents() {
    }
}
