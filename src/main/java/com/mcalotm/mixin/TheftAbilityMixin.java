package com.mcalotm.mixin;

import com.mcalotm.McaAgeBridge;
import de.jakob.lotm.beyonders.abilities.error.TheftAbility;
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
 * Adds Age Theft as a separate selectable Theft option. Its position is
 * resolved from the actual option list, so sequence-dependent LOTMCraft
 * options cannot hide it or cause another theft option to age the target.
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
        if (existing == null || Arrays.asList(existing).contains(MCALOTM$AGE_THEFT)) {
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
        if (level.isClientSide || !(user instanceof ServerPlayer player)) {
            return;
        }

        int sequence = AbilityUtil.getSeqWithArt(user, (TheftAbility) (Object) this);
        String[] options = ((TheftAbility) (Object) this).getSequenceDependantAbilityNames(sequence);
        int ageTheftIndex = options == null ? -1 : Arrays.asList(options).indexOf(MCALOTM$AGE_THEFT);

        // Only consume the exact Age Theft selection. Every native Theft option
        // continues through LOTMCraft unchanged.
        if (ageTheftIndex < 0 || selectedIndex != ageTheftIndex) {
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
