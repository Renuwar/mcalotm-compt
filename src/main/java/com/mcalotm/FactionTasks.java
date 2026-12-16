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

/**
 * Per-tick behaviour for recruited villagers. Fighting itself is left to VillagerFight: these tasks
 * only pick targets for it and handle movement (follow, return to post, collect and deliver items).
 *
 * Cost model: villagers that are not recruited (or are idle) leave after a single attachment
 * existence check. Entity searches run at most every 10-20 ticks and movement orders every few ticks.
 */
public final class FactionTasks {

    private static final int CARRY_STACKS = 16;
    private static final double VERTICAL_SEARCH = 12.0;
    /** villager UUID -> the dropped item it is currently walking to. */
    private static final Map<UUID, UUID> ITEM_TARGETS = new HashMap<>();

    public static void tick(VillagerEntityMCA v, ServerLevel level) {
        if (!v.hasData(ModAttachments.FACTION)) {
            return; // the vast majority of villagers stop here
        }
        FactionMember m = v.getData(ModAttachments.FACTION);
        FactionTask task = m.task();
        if (task == FactionTask.IDLE || !m.isMember()) {
            return;
        }
        if (Gathering.isParticipant(v.getUUID())) {
            return; // a gathering takes priority over any task
        }
        switch (task) {
            case FOLLOW -> follow(v, level, m);
            case GUARD, HUNT -> patrol(v, level, m);
            case GATHER -> gather(v, level, m);
            default -> {
            }
        }
    }

    public static void clear() {
        ITEM_TARGETS.clear();
    }

    private static boolean every(VillagerEntityMCA v, int ticks) {
        return (v.tickCount + v.getId()) % ticks == 0;
    }

    private static ServerPlayer ownerOf(ServerLevel level, FactionMember m) {
        return level.getServer().getPlayerList().getPlayer(m.owner());
    }

    // ---------------------------------------------------------------- follow / guard / hunt

    private static void follow(VillagerEntityMCA v, ServerLevel level, FactionMember m) {
        ServerPlayer owner = ownerOf(level, m);
        if (owner == null || owner.level() != level) {
            return; // owner offline or in another dimension: stay put
        }
        double d2 = v.distanceToSqr(owner);
        if (d2 > 1600.0) { // 40+ blocks behind: catch up
            v.teleportTo(owner.getX(), owner.getY(), owner.getZ());
            return;
        }
        if (d2 > 36.0 && every(v, 2)) {
            BehaviorUtils.setWalkAndLookTargetMemories((LivingEntity) v, owner, 0.7f, 3);
        }
        seekMonsters(v, level, m, owner);
    }

    private static void patrol(VillagerEntityMCA v, ServerLevel level, FactionMember m) {
        boolean engaged = seekMonsters(v, level, m, null);
        if (!engaged && m.hasPost() && every(v, 5) && v.distanceToSqr(m.px(), m.py(), m.pz()) > 64.0) {
            walkTo(v, BlockPos.containing(m.px(), m.py(), m.pz()));
        }
    }

    /** Hands a hostile mob to VillagerFight as the current threat. Returns true while fighting one. */
    private static boolean seekMonsters(VillagerEntityMCA v, ServerLevel level, FactionMember m, ServerPlayer owner) {
        if (!Cfg.fightBack) {
            return false; // VillagerFight would not act on the target anyway
        }
        VillagerFight.State st = v.getData(ModAttachments.FIGHT_STATE);
        if (st.threat instanceof Monster current && current.isAlive()) {
            st.memory = 100;
            return true;
        }
        FactionTask task = m.task();
        if (!every(v, task == FactionTask.HUNT ? 20 : 10)) {
            return false;
        }
        double x;
        double y;
        double z;
        if (task == FactionTask.FOLLOW) {
            x = owner.getX();
            y = owner.getY();
            z = owner.getZ();
        } else {
            if (!m.hasPost()) {
                return false;
            }
            x = m.px();
            y = m.py();
            z = m.pz();
        }
        double r = task == FactionTask.HUNT ? Config.HUNT_RADIUS.get() : Config.GUARD_RADIUS.get();
        double vr = Math.min(r, VERTICAL_SEARCH);
        AABB box = new AABB(x - r, y - vr, z - r, x + r, y + vr, z + r);
        Monster best = null;
        double bestDist = Double.MAX_VALUE;
        for (Monster mob : level.getEntitiesOfClass(Monster.class, box, mob -> mob.isAlive() && AbilityUtil.mayTarget((LivingEntity) v, mob))) {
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

    private static void gather(VillagerEntityMCA v, ServerLevel level, FactionMember m) {
        boolean full = m.carried().size() >= CARRY_STACKS;

        ItemEntity item = null;
        if (!full) {
            item = currentItem(level, v);
            if (item == null && every(v, 20)) {
                item = scanItems(v, level, m);
            }
        }
        if (item != null) {
            if (v.distanceToSqr(item) < 4.0) {
                pickUp(v, m, item);
                ITEM_TARGETS.remove(v.getUUID());
            } else if (every(v, 2)) {
                BehaviorUtils.setWalkAndLookTargetMemories((LivingEntity) v, item, 0.7f, 1);
            }
            return;
        }
        if (!m.carried().isEmpty()) {
            deliver(v, level, m);
            return;
        }
        if (m.hasPost() && every(v, 5) && v.distanceToSqr(m.px(), m.py(), m.pz()) > 64.0) {
            walkTo(v, BlockPos.containing(m.px(), m.py(), m.pz()));
        }
    }

    private static ItemEntity currentItem(ServerLevel level, VillagerEntityMCA v) {
        UUID id = ITEM_TARGETS.get(v.getUUID());
        if (id == null) {
            return null;
        }
        if (level.getEntity(id) instanceof ItemEntity item && item.isAlive()) {
            return item;
        }
        ITEM_TARGETS.remove(v.getUUID());
        return null;
    }

    private static ItemEntity scanItems(VillagerEntityMCA v, ServerLevel level, FactionMember m) {
        double x = m.hasPost() ? m.px() : v.getX();
        double y = m.hasPost() ? m.py() : v.getY();
        double z = m.hasPost() ? m.pz() : v.getZ();
        double r = Config.ITEM_COLLECT_RADIUS.get();
        double vr = Math.min(r, VERTICAL_SEARCH);
        AABB box = new AABB(x - r, y - vr, z - r, x + r, y + vr, z + r);
        ItemEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (ItemEntity i : level.getEntitiesOfClass(ItemEntity.class, box, i -> i.isAlive() && !i.hasPickUpDelay())) {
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

    private static void deliver(VillagerEntityMCA v, ServerLevel level, FactionMember m) {
        ServerPlayer owner = ownerOf(level, m);
        if (owner == null || owner.level() != level) {
            return; // wait until the owner is around
        }
        if (v.distanceToSqr(owner) > 9.0) {
            if (every(v, 2)) {
                BehaviorUtils.setWalkAndLookTargetMemories((LivingEntity) v, owner, 0.7f, 2);
            }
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
