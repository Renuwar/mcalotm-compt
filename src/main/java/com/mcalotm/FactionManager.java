package com.mcalotm;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.relationship.AgeState;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Recruit / dismiss / assign tasks. Every method tells the player what happened. */
public final class FactionManager {

    public static String factionName(MinecraftServer server, ServerPlayer player) {
        return FactionData.get(server).name(player.getUUID(), player.getName().getString());
    }

    /** The owner's UUID, or null. Never creates an attachment on villagers that have none. */
    public static UUID ownerOf(VillagerEntityMCA v) {
        return v.hasData(ModAttachments.FACTION) ? v.getData(ModAttachments.FACTION).ownerUuid() : null;
    }

    public static boolean owns(ServerPlayer player, VillagerEntityMCA v) {
        UUID owner = ownerOf(v);
        return owner != null && owner.equals(player.getUUID());
    }

    public static boolean recruit(ServerPlayer player, VillagerEntityMCA v) {
        String name = v.getName().getString();
        if (ownerOf(v) != null) {
            msg(player, owns(player, v) ? name + " is already in your faction." : name + " already follows someone else.");
            return false;
        }
        VillagerBeyonderData d = v.getData(ModAttachments.DATA);
        if (!(d.destined() && d.applied())) {
            msg(player, name + " is not a Beyonder, so they cannot join.");
            return false;
        }
        if (v.getAgeState() != AgeState.ADULT) {
            msg(player, name + " is too young to join.");
            return false;
        }
        int hearts = v.getVillagerBrain().getMemoriesForPlayer(player).getHearts();
        int needed = Config.RECRUIT_MIN_HEARTS.get();
        if (hearts < needed) {
            msg(player, name + " does not trust you enough yet (" + hearts + "/" + needed + " hearts).");
            return false;
        }
        MinecraftServer server = player.getServer();
        FactionData data = FactionData.get(server);
        if (data.members(player.getUUID()).size() >= Config.FACTION_MAX_MEMBERS.get()) {
            msg(player, "Your faction is full (" + Config.FACTION_MAX_MEMBERS.get() + " members).");
            return false;
        }
        v.setData(ModAttachments.FACTION, FactionMember.recruited(player.getUUID()));
        data.addMember(player.getUUID(), v.getUUID(), name);
        if (v.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, v.getX(), v.getEyeY() + 0.3, v.getZ(), 12, 0.4, 0.4, 0.4, 0.02);
        }
        msg(player, name + " joins " + factionName(server, player) + ".");
        return true;
    }

    public static boolean dismiss(ServerPlayer player, VillagerEntityMCA v) {
        String name = v.getName().getString();
        if (!owns(player, v)) {
            msg(player, name + " is not in your faction.");
            return false;
        }
        FactionMember m = v.getData(ModAttachments.FACTION);
        for (ItemStack s : m.carried()) {
            v.spawnAtLocation(s.copy());
        }
        v.removeData(ModAttachments.FACTION);
        FactionData.get(player.getServer()).removeMember(player.getUUID(), v.getUUID());
        msg(player, name + " leaves your faction.");
        return true;
    }

    /** Assigns a task; the post is where the player is standing. */
    public static boolean setTask(ServerPlayer player, VillagerEntityMCA v, FactionTask task, boolean quiet) {
        if (!owns(player, v)) {
            if (!quiet) {
                msg(player, v.getName().getString() + " is not in your faction.");
            }
            return false;
        }
        FactionMember m = v.getData(ModAttachments.FACTION).withTask(task);
        if (task.needsPost()) {
            m = m.withPost(player.getX(), player.getY(), player.getZ());
        }
        v.setData(ModAttachments.FACTION, m);
        if (!quiet) {
            msg(player, v.getName().getString() + ": " + task.label);
        }
        return true;
    }

    /** Sneak-clicking a villager with the Gathering Bell: recruit it, or cycle a member's task. */
    public static void interact(ServerPlayer player, VillagerEntityMCA v) {
        UUID owner = ownerOf(v);
        if (owner == null) {
            recruit(player, v);
        } else if (owner.equals(player.getUUID())) {
            setTask(player, v, v.getData(ModAttachments.FACTION).taskType().next(), false);
        } else {
            msg(player, v.getName().getString() + " already follows someone else.");
        }
    }

    public static VillagerEntityMCA nearestMember(ServerPlayer player, double radius) {
        return nearest(player, radius, true);
    }

    public static VillagerEntityMCA nearestFree(ServerPlayer player, double radius) {
        return nearest(player, radius, false);
    }

    private static VillagerEntityMCA nearest(ServerPlayer player, double radius, boolean members) {
        ServerLevel level = (ServerLevel) player.level();
        List<VillagerEntityMCA> list = level.getEntitiesOfClass(VillagerEntityMCA.class, player.getBoundingBox().inflate(radius),
                v -> v.isAlive() && (members ? owns(player, v) : ownerOf(v) == null));
        return list.stream().min(Comparator.comparingDouble(v -> v.distanceToSqr(player))).orElse(null);
    }

    private static void msg(ServerPlayer player, String text) {
        player.displayClientMessage(Component.literal(text), true);
    }

    private FactionManager() {
    }
}
