package com.mcalotm;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * The faction bell.
 * - Right-click: ring it; your recruited villagers gather around you.
 * - Sneak + right-click a villager: recruit it, or cycle a member's task.
 */
public class GatheringBellItem extends Item {

    public GatheringBellItem(Item.Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
            ring(serverLevel, serverPlayer);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    /** Rings the bell for this player. Only the player's own recruited villagers answer. */
    public static void ring(ServerLevel level, ServerPlayer player) {
        Item bell = ModItems.GATHERING_BELL.get();
        if (player.getCooldowns().isOnCooldown(bell)) {
            return;
        }
        player.getCooldowns().addCooldown(bell, 100);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 1.0f, 1.0f);
        int joined = Gathering.startFaction(level, player.position(), player);
        if (joined == 0) {
            player.displayClientMessage(Component.literal("None of your villagers answer the bell."), true);
        }
    }
}
