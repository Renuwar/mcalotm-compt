package com.mcalotm;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.item.ItemStack;

/**
 * Saved on a villager that has been recruited: who owns it, what it is doing, where its post is,
 * and any items it is carrying for its owner (gather task).
 * Only recruited villagers carry this attachment at all (it is removed on dismissal).
 */
public record FactionMember(UUID owner, FactionTask task, boolean hasPost, double px, double py, double pz,
                            List<ItemStack> carried) {

    private static final UUID NO_OWNER = new UUID(0L, 0L);

    public static final FactionMember NONE = new FactionMember(NO_OWNER, FactionTask.IDLE, false, 0, 0, 0, List.of());

    public static final Codec<FactionMember> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.STRING_CODEC.optionalFieldOf("owner", NO_OWNER).forGetter(FactionMember::owner),
            FactionTask.CODEC.optionalFieldOf("task", FactionTask.IDLE).forGetter(FactionMember::task),
            Codec.BOOL.optionalFieldOf("hasPost", false).forGetter(FactionMember::hasPost),
            Codec.DOUBLE.optionalFieldOf("px", 0.0).forGetter(FactionMember::px),
            Codec.DOUBLE.optionalFieldOf("py", 0.0).forGetter(FactionMember::py),
            Codec.DOUBLE.optionalFieldOf("pz", 0.0).forGetter(FactionMember::pz),
            ItemStack.CODEC.listOf().optionalFieldOf("carried", List.of()).forGetter(FactionMember::carried)
    ).apply(i, FactionMember::new));

    public static FactionMember recruited(UUID owner) {
        return new FactionMember(owner, FactionTask.IDLE, false, 0, 0, 0, List.of());
    }

    public boolean isMember() {
        return !NO_OWNER.equals(owner);
    }

    /** The owner's UUID, or null if this is not a member. */
    public UUID ownerUuid() {
        return isMember() ? owner : null;
    }

    public FactionTask taskType() {
        return task;
    }

    public FactionMember withTask(FactionTask t) {
        return new FactionMember(owner, t, hasPost, px, py, pz, carried);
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
