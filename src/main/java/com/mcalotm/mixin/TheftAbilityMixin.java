package com.mcalotm.mixin;

import com.mcalotm.McaAgeBridge;
import de.jakob.lotm.beyonders.abilities.error.TheftAbility;
import de.jakob.lotm.util.BeyonderData;
import de.jakob.lotm.util.helper.AbilityUtil;
import java.util.Arrays;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Adds Age Theft as a separate selectable Theft option. Ordinary item theft
 * no longer changes MCA villager age.
 */
@Mixin(value = TheftAbility.class, remap = false)
public abstract class TheftAbilityMixin {
    private static final String MCALOTM$AGE_THEFT = "ability.mcalotm.theft.age";

    @Inject(
        method = "getSequenceDependantAbilityNames(I)[Ljava/lang/String;",
        at = @At("RETURN"),
        cancellable = true,
        remap = false
    )
    private void mcalotm$addAgeTheftOption(int sequence, CallbackInfoReturnable<String[]> cir) {
        String[] existing = cir.getReturnValue();
        if (existing == null) {
            return;
        }

        String[] expanded = Arrays.copyOf(existing, existing.length + 1);
        expanded[existing.length] = MCALOTM$AGE_THEFT;
        cir.setReturnValue(expanded);
    }

    @Inject(
        method = "castSelectedAbility(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;I)V",
        at = @At("HEAD"),
        cancellable = true,
        remap = false
    )
    private void mcalotm$castAgeTheft(Level level, LivingEntity user, int selectedIndex, CallbackInfo ci) {
        if (!(level instanceof net.minecraft.server.level.ServerLevel serverLevel)
            || !(user instanceof ServerPlayer player)) {
            return;
        }

        int sequence = AbilityUtil.getSeqWithArt(user, (TheftAbility) (Object) this);
        int ageTheftIndex = sequence > 6 ? 1 : 2;
        if (selectedIndex != ageTheftIndex) {
            return;
        }

        if (BeyonderData.getSequence(user) <= 0) {
            return;
        }

        LivingEntity target = AbilityUtil.getTargetEntity(player, 50, 1.5F);
        if (target == null) {
            AbilityUtil.sendActionBar(player, Component.translatable("ability.lotmcraft.theft.no_target"));
        } else if (McaAgeBridge.ageUp(target)) {
            AbilityUtil.sendActionBar(player, Component.translatable("ability.mcalotm.theft.age.success"));
        } else {
            AbilityUtil.sendActionBar(player, Component.translatable("ability.mcalotm.theft.age.failed"));
        }

        ci.cancel();
    }
}
