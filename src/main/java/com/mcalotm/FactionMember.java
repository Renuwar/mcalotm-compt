package com.mcalotm;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.world.item.ItemStack;

/**
 * Saved on a villager that has been recruited: who owns it, what it is doing, where its post is,
 * and any items it is carrying for its owner (gather task).
 */
public record FactionMember(String owner, String task, boolean hasPost, double px, double py, double pz,
                            List<ItemStack> carried) {

    public static final FactionMember NONE = new FactionMember("", "idle", false, 0, 0, 0, List.of());

    public static final Codec<FactionMember> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("owner", "").forGetter(FactionMember::owner),
            Codec.STRING.optionalFieldOf("task", "idle").forGetter(FactionMember::task),
            Codec.BOOL.optionalFieldOf("hasPost", false).forGetter(FactionMember::hasPost),
            Codec.DOUBLE.optionalFieldOf("px", 0.0).forGetter(FactionMember::px),
            Codec.DOUBLE.optionalFieldOf("py", 0.0).forGetter(FactionMember::py),
            Codec.DOUBLE.optionalFieldOf("pz", 0.0).forGetter(FactionMember::pz),
            ItemStack.CODEC.listOf().optionalFieldOf("carried", List.of()).forGetter(FactionMember::carried)
    ).apply(i, FactionMember::new));

    public static FactionMember recruited(UUID owner) {
        return new FactionMember(owner.toString(), "idle", false, 0, 0, 0, List.of());
    }

    public boolean isMember() {
        return ownerUuid() != null;
    }

    public UUID ownerUuid() {
        if (owner.isEmpty()) {
            return null;
        }
        try {
            return UUID.fromString(owner);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public FactionTask taskType() {
        FactionTask t = FactionTask.byId(task);
        return t == null ? FactionTask.IDLE : t;
    }

    public FactionMember withTask(FactionTask t) {
        return new FactionMember(owner, t.id, hasPost, px, py, pz, carried);
    }

    public FactionMember withPost(double x, double y, double z) {
        return new FactionMember(owner, task, true, x, y, z, carried);
    }

    public FactionMember withCarried(List<ItemStack> items) {
        return new FactionMember(owner, task, hasPost, px, py, pz, items);
    }

    /** Deep copy of the carried stacks, safe to modify. */
    public List<ItemStack> copyCarried() {
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack s : carried) {
            out.add(s.copy());
        }
        return out;
    }
}
