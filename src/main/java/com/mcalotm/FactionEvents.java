package com.mcalotm;

import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

@EventBusSubscriber(modid = "mcalotm")
public final class FactionEvents {

    /**
     * Gathering Bell on a villager (otherwise MCA's dialogue would open and swallow the click):
     * sneak + click recruits it, or cycles a member's task; a plain click rings the bell.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onBellOnVillager(PlayerInteractEvent.EntityInteractSpecific event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        if (!(event.getTarget() instanceof VillagerEntityMCA villager)) {
            return;
        }
        if (!(event.getItemStack().getItem() instanceof GatheringBellItem)) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (player.isShiftKeyDown()) {
            FactionManager.interact(player, villager);
        } else {
            GatheringBellItem.ring(level, player);
        }
    }

    /** A fallen member is removed from the roster, drops what it carried, and its owner is told. */
    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof VillagerEntityMCA villager) || villager.level().isClientSide()) {
            return;
        }
        if (FactionManager.ownerOf(villager) == null) {
            return;
        }
        FactionMember m = villager.getData(ModAttachments.FACTION);
        for (ItemStack s : m.carried()) {
            villager.spawnAtLocation(s.copy());
        }
        MinecraftServer server = villager.level().getServer();
        if (server == null) {
            return;
        }
        FactionData.get(server).removeMember(m.ownerUuid(), villager.getUUID());
        ServerPlayer owner = server.getPlayerList().getPlayer(m.ownerUuid());
        if (owner != null) {
            owner.sendSystemMessage(Component.literal(villager.getName().getString() + " has fallen.")
                    .withStyle(ChatFormatting.RED));
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        FactionTasks.clear();
    }

    private FactionEvents() {
    }
}
