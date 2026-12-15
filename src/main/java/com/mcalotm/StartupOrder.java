package com.mcalotm;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import de.jakob.lotm.attachments.NewPlayerComponent;
import de.jakob.lotm.gamerule.ModGameRules;
import de.jakob.lotm.gui.custom.pathway_selection.PathwaySelectionMenu;
import de.jakob.lotm.item.ModItems;
import net.conczin.mca.server.ServerInteractionManager;
import net.conczin.mca.server.world.data.PlayerSaveData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Both mods react to PlayerLoggedInEvent for a brand-new player: MCA sends its destiny screen and
 * LOTMCraft opens its pathway-selection menu. They reach the client in the same tick and the second
 * screen replaces the first.
 *
 * Fix, entirely on the server:
 *  - just BEFORE the two handlers run, make LOTMCraft believe the player already got their perks, so it
 *    skips its menu (and its book) this once;
 *  - just AFTER, put the flags back exactly as they were;
 *  - once MCA's destiny session is over, do what LOTMCraft would have done: give the guiding book if
 *    missing and open the pathway menu. (LOTMCraft only marks the perks as received when the player
 *    actually picks a pathway, so opening it later is safe.)
 */
@EventBusSubscriber(modid = McaLotmMod.MODID)
public final class StartupOrder {
    private static final long TIMEOUT_TICKS = 20L * 60 * 10; // never wait more than 10 minutes

    private static final Map<UUID, Boolean> SAVED_BOOK_FLAG = new HashMap<>();
    private static final Map<UUID, Long> WAITING = new HashMap<>();

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void before(PlayerEvent.PlayerLoggedInEvent event) {
        if (!Config.DELAY_PATHWAY_MENU.get()) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!mcaWillOpenDestiny(player)) return;

        NewPlayerComponent component = player.getData(de.jakob.lotm.attachments.ModAttachments.BOOK_COMPONENT);
        if (component.isHasReceivedNewPlayerPerks()) return; // LOTMCraft would not open a menu anyway
        if (!player.serverLevel().getGameRules().getBoolean(ModGameRules.SPAWN_WITH_STARTING_CHARACTERISTIC)) return;

        SAVED_BOOK_FLAG.put(player.getUUID(), component.isHasReceivedGuidingBook());
        component.setHasReceivedNewPlayerPerks(true); // LOTMCraft now skips its menu
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void after(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Boolean hadBook = SAVED_BOOK_FLAG.remove(player.getUUID());
        if (hadBook == null) return;

        NewPlayerComponent component = player.getData(de.jakob.lotm.attachments.ModAttachments.BOOK_COMPONENT);
        component.setHasReceivedNewPlayerPerks(false);
        component.setHasReceivedGuidingBook(hadBook);
        WAITING.put(player.getUUID(), player.serverLevel().getGameTime());
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (WAITING.isEmpty() || server.getTickCount() % 20 != 0) return;

        ServerInteractionManager mca = ServerInteractionManager.getInstance();
        Iterator<Map.Entry<UUID, Long>> it = WAITING.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Long> entry = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null) {
                it.remove(); // left the game; LOTMCraft will offer the menu again next login
                continue;
            }
            boolean destinyBusy = mca.hasActiveDestinySession(player) || mca.hasPendingDestinyTeleport(player);
            boolean timedOut = player.serverLevel().getGameTime() - entry.getValue() > TIMEOUT_TICKS;
            if (destinyBusy && !timedOut) continue;

            it.remove();
            deliverPathwayMenu(player);
        }
    }

    /** Mirrors LOTMCraft's own new-player branch. */
    private static void deliverPathwayMenu(ServerPlayer player) {
        NewPlayerComponent component = player.getData(de.jakob.lotm.attachments.ModAttachments.BOOK_COMPONENT);
        if (component.isHasReceivedNewPlayerPerks()) return;
        if (!component.isHasReceivedGuidingBook()) {
            ItemStack book = new ItemStack(ModItems.GUIDING_BOOK.get());
            if (!player.getInventory().add(book)) {
                player.drop(book, false);
            }
            component.setHasReceivedGuidingBook(true);
        }
        PathwaySelectionMenu.openWithAllPathways(player);
    }

    /** Same condition MCA checks in ServerInteractionManager#onPlayerJoin. */
    private static boolean mcaWillOpenDestiny(ServerPlayer player) {
        if (!net.conczin.mca.Config.getInstance().launchIntoDestiny) return false;
        PlayerSaveData data = PlayerSaveData.get(player);
        return !data.hasUnreadableSavedData() && !data.isEntityDataSet();
    }

    private StartupOrder() {}
}
