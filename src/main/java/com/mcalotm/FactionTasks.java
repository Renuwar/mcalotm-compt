package com.mcalotm;

import de.jakob.lotm.util.helper.AbilityUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Per-tick behaviour for recruited villagers. Fighting itself is left to VillagerFight: these tasks
 * only pick targets for it and handle movement (follow, return to post, collect and deliver items).
 */
public final class FactionTasks {

    private static final int CARRY_STACKS = 16;
    /** villager UUID -> the dropped item it is currently walking to. */
    private static final Map<UUID, UUID> ITEM_TARGETS = new HashMap<>();

    public static void tick(VillagerEntityMCA v, ServerLevel level) {
        FactionMember m = v.getData(ModAttachments.FACTION);
        if (!m.isMember() || m.taskType() == FactionTask.IDLE) {
            return;
        }
        if (Gathering.isParticipant(v.getUUID())) {
            return; // a gathering takes priority over any task
        }
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(m.ownerUuid());
        switch (m.taskType()) {
            case FOLLOW -> follow(v, level, owner);
            case GUARD, HUNT -> patrol(v, level, m);
            case GATHER -> gather(v, level, m, owner);
            default -> {
            }
        }
    }

    public static void clear() {
        ITEM_TARGETS.clear();
    }

    // ---------------------------------------------------------------- follow / guard / hunt

    private static void follow(VillagerEntityMCA v, ServerLevel level, ServerPlayer owner) {
        if (owner == null || owner.level() != level) {
            return; // owner offline or in another dimension: stay put
        }
        double d2 = v.distanceToSqr(owner);
        if (d2 > 1600.0) { // 40+ blocks behind: catch up
            v.teleportTo(owner.getX(), owner.getY(), owner.getZ());
            return;
        }
        if (d2 > 36.0) {
            BehaviorUtils.setWalkAndLookTargetMemories((LivingEntity) v, owner, 0.7f, 3);
        }
        seekMonsters(v, level, owner.position(), Config.GUARD_RADIUS.get());
    }

    private static void patrol(VillagerEntityMCA v, ServerLevel level, FactionMember m) {
        Vec3 post = m.hasPost() ? new Vec3(m.px(), m.py(), m.pz()) : v.position();
        double radius = m.taskType() == FactionTask.HUNT ? Config.HUNT_RADIUS.get() : Config.GUARD_RADIUS.get();
        boolean engaged = seekMonsters(v, level, post, radius);
        if (!engaged && v.distanceToSqr(post) > 64.0) {
            walkTo(v, BlockPos.containing(post));
        }
    }

    /** Hands a hostile mob to VillagerFight as the current threat. Returns true while fighting one. */
    private static boolean seekMonsters(VillagerEntityMCA v, ServerLevel level, Vec3 anchor, double radius) {
        if (!Config.FIGHT_BACK.get()) {
            return false; // VillagerFight would not act on the target anyway
        }
        VillagerFight.State st = v.getData(ModAttachments.FIGHT_STATE);
        if (st.threat instanceof Monster current && current.isAlive()) {
            st.memory = 100;
            return true;
        }
        if ((v.tickCount + v.getId()) % 10 != 0) {
            return false;
        }
        Monster best = null;
        double bestDist = Double.MAX_VALUE;
        List<Monster> mobs = level.getEntitiesOfClass(Monster.class, new AABB(anchor, anchor).inflate(radius),
                mob -> mob.isAlive() && AbilityUtil.mayTarget((LivingEntity) v, mob));
        for (Monster mob : mobs) {
            double d = v.distanceToSqr(mob);
            if (d < bestDist) {
                bestDist = d;
                best = mob;
            }
        }
        if (best == null) {
            return false;
        }
        st.threat = best;
        st.memory = 100;
        return true;
    }

    // ---------------------------------------------------------------- gather

    private static void gather(VillagerEntityMCA v, ServerLevel level, FactionMember m, ServerPlayer owner) {
        Vec3 post = m.hasPost() ? new Vec3(m.px(), m.py(), m.pz()) : v.position();
        boolean full = m.carried().size() >= CARRY_STACKS;

        ItemEntity item = null;
        if (!full) {
            item = currentItem(level, v);
            if (item == null && (v.tickCount + v.getId()) % 10 == 0) {
                item = scanItems(v, level, post);
            }
        }
        if (item != null) {
            if (v.distanceToSqr(item) < 4.0) {
                pickUp(v, m, item);
                ITEM_TARGETS.remove(v.getUUID());
            } else {
                BehaviorUtils.setWalkAndLookTargetMemories((LivingEntity) v, item, 0.7f, 1);
            }
            return;
        }
        if (!m.carried().isEmpty()) {
            deliver(v, level, m, owner);
            return;
        }
        if (v.distanceToSqr(post) > 64.0) {
            walkTo(v, BlockPos.containing(post));
        }
    }

    private static ItemEntity currentItem(ServerLevel level, VillagerEntityMCA v) {
        UUID id = ITEM_TARGETS.get(v.getUUID());
        if (id != null && level.getEntity(id) instanceof ItemEntity item && item.isAlive()) {
            return item;
        }
        ITEM_TARGETS.remove(v.getUUID());
        return null;
    }

    private static ItemEntity scanItems(VillagerEntityMCA v, ServerLevel level, Vec3 post) {
        double radius = Config.ITEM_COLLECT_RADIUS.get();
        List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, new AABB(post, post).inflate(radius),
                i -> i.isAlive() && !i.hasPickUpDelay());
        ItemEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (ItemEntity i : items) {
            double d = v.distanceToSqr(i);
            if (d < bestDist) {
                bestDist = d;
                best = i;
            }
        }
        if (best != null) {
            ITEM_TARGETS.put(v.getUUID(), best.getUUID());
        }
        return best;
    }

    private static void pickUp(VillagerEntityMCA v, FactionMember m, ItemEntity item) {
        List<ItemStack> carried = m.copyCarried();
        ItemStack in = item.getItem().copy();
        for (ItemStack s : carried) {
            if (ItemStack.isSameItemSameComponents(s, in) && s.getCount() < s.getMaxStackSize()) {
                int move = Math.min(in.getCount(), s.getMaxStackSize() - s.getCount());
                s.grow(move);
                in.shrink(move);
                if (in.isEmpty()) {
                    break;
                }
            }
        }
        if (!in.isEmpty()) {
            carried.add(in);
        }
        item.discard();
        v.setData(ModAttachments.FACTION, m.withCarried(carried));
    }

    private static void deliver(VillagerEntityMCA v, ServerLevel level, FactionMember m, ServerPlayer owner) {
        if (owner == null || owner.level() != level) {
            return; // wait until the owner is around
        }
        if (v.distanceToSqr(owner) > 9.0) {
            BehaviorUtils.setWalkAndLookTargetMemories((LivingEntity) v, owner, 0.7f, 2);
            return;
        }
        int total = 0;
        for (ItemStack s : new ArrayList<>(m.carried())) {
            total += s.getCount();
            ItemStack copy = s.copy();
            if (!owner.getInventory().add(copy)) {
                owner.drop(copy, false);
            }
        }
        v.setData(ModAttachments.FACTION, m.withCarried(List.of()));
        owner.displayClientMessage(Component.literal(v.getName().getString() + " delivered " + total + " items."), true);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void walkTo(VillagerEntityMCA v, BlockPos pos) {
        Brain brain = v.getBrain();
        brain.setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(pos, 0.6f, 2));
    }

    private FactionTasks() {
    }
}
