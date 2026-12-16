package com.mcalotm.mixin;

import com.mcalotm.McaAgeBridge;
import de.jakob.lotm.beyonders.abilities.error.handler.ThoroughTheftHandler;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Thorough Theft only ages the target after a non-empty selected slot is
 * actually transferred to the thief.
 */
@Mixin(value = ThoroughTheftHandler.class, remap = false)
public abstract class ThoroughTheftHandlerMixin {
    @Shadow @Final
    private static Map<UUID, ?> sessions;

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
    private static void mcalotm$ageAfterSuccessfulPick(ServerPlayer player, int slot, CallbackInfo ci) {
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
}
