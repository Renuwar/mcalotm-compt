package com.mcalotm.mixin;

import com.mcalotm.McaAgeBridge;
import de.jakob.lotm.beyonders.abilities.error.handler.ThoroughTheftHandler;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Thorough Theft is a multi-pick session. A villager ages once per session,
 * after the first non-empty item is actually transferred to the player.
 */
@Mixin(value = ThoroughTheftHandler.class, remap = false)
public abstract class ThoroughTheftHandlerMixin {
    @Shadow @Final
    private static Map<UUID, ?> sessions;

    @Unique
    private static final Set<UUID> mcalotm$agedSessions = ConcurrentHashMap.newKeySet();

    @Inject(
        method = "open(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/LivingEntity;Lde/jakob/lotm/beyonders/abilities/core/Ability;)V",
        at = @At("RETURN"),
        remap = false
    )
    private static void mcalotm$resetSessionAgeFlag(
        ServerPlayer player,
        LivingEntity target,
        de.jakob.lotm.beyonders.abilities.core.Ability ability,
        CallbackInfo ci
    ) {
        mcalotm$agedSessions.remove(player.getUUID());
    }

    @Inject(
        method = "pick(Lnet/minecraft/server/level/ServerPlayer;I)V",
        at = @At(
            value = "INVOKE",
            target = "Lde/jakob/lotm/beyonders/abilities/error/handler/ErrorUtil;giveOrDrop(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;)V",
            shift = At.Shift.AFTER,
            remap = false
        ),
        remap = false
    )
    private static void mcalotm$ageAfterFirstSuccessfulPick(ServerPlayer player, int slot, CallbackInfo ci) {
        if (!mcalotm$agedSessions.add(player.getUUID())) {
            return;
        }

        Object session = sessions.get(player.getUUID());
        if (session == null) {
            return;
        }

        UUID targetId = ((ThoroughTheftSessionAccessor) session).mcalotm$getTarget();
        Entity target = player.serverLevel().getEntity(targetId);
        if (target instanceof LivingEntity livingTarget) {
            McaAgeBridge.ageUp(livingTarget);
        }
    }

    @Inject(
        method = "close(Lnet/minecraft/server/level/ServerPlayer;)V",
        at = @At("RETURN"),
        remap = false
    )
    private static void mcalotm$clearSessionAgeFlag(ServerPlayer player, CallbackInfo ci) {
        mcalotm$agedSessions.remove(player.getUUID());
    }
}
