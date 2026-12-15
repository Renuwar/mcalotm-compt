package com.mcalotm;

import java.util.function.Supplier;
import net.minecraft.core.Registry;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> REGISTER =
            DeferredRegister.create((Registry) NeoForgeRegistries.ATTACHMENT_TYPES, McaLotmMod.MODID);

    public static final Supplier<AttachmentType<VillagerBeyonderData>> DATA = REGISTER.register("villager_beyonder",
            () -> AttachmentType.builder(() -> VillagerBeyonderData.UNROLLED).serialize(VillagerBeyonderData.CODEC).build());

    public static final Supplier<AttachmentType<VillagerFight.State>> FIGHT_STATE = REGISTER.register("fight_state",
            () -> AttachmentType.builder(VillagerFight.State::new).build());

    /** NEW: potion ceremony state (serialized so it survives reloads). */
    public static final Supplier<AttachmentType<PotionCeremony>> CEREMONY = REGISTER.register("potion_ceremony",
            () -> AttachmentType.builder(() -> PotionCeremony.NONE).serialize(PotionCeremony.CODEC).build());

    /** NEW: faction membership (owner, task, post, carried items) of a recruited villager. */
    public static final Supplier<AttachmentType<FactionMember>> FACTION = REGISTER.register("faction_member",
            () -> AttachmentType.builder(() -> FactionMember.NONE).serialize(FactionMember.CODEC).build());

    private ModAttachments() {
    }
}
