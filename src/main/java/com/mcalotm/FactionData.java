package com.mcalotm;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * World-saved roster of every player's faction (name + member villagers), so the roster is known
 * even while a villager is in an unloaded chunk or its owner is offline.
 */
public class FactionData extends SavedData {

    public static final class Faction {
        public String name = "";
        public final Map<UUID, String> members = new LinkedHashMap<>();
    }

    private final Map<UUID, Faction> factions = new HashMap<>();

    public static FactionData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(FactionData::new, FactionData::load, null), "mcalotm_factions");
    }

    private static FactionData load(CompoundTag tag, HolderLookup.Provider registries) {
        FactionData data = new FactionData();
        ListTag list = tag.getList("factions", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag f = list.getCompound(i);
            Faction faction = new Faction();
            faction.name = f.getString("name");
            ListTag members = f.getList("members", Tag.TAG_COMPOUND);
            for (int j = 0; j < members.size(); j++) {
                CompoundTag m = members.getCompound(j);
                try {
                    faction.members.put(UUID.fromString(m.getString("id")), m.getString("name"));
                } catch (IllegalArgumentException ignored) {
                    // skip a corrupted entry
                }
            }
            try {
                data.factions.put(UUID.fromString(f.getString("owner")), faction);
            } catch (IllegalArgumentException ignored) {
                // skip a corrupted faction
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Map.Entry<UUID, Faction> e : factions.entrySet()) {
            CompoundTag f = new CompoundTag();
            f.putString("owner", e.getKey().toString());
            f.putString("name", e.getValue().name);
            ListTag members = new ListTag();
            for (Map.Entry<UUID, String> m : e.getValue().members.entrySet()) {
                CompoundTag mt = new CompoundTag();
                mt.putString("id", m.getKey().toString());
                mt.putString("name", m.getValue());
                members.add(mt);
            }
            f.put("members", members);
            list.add(f);
        }
        tag.put("factions", list);
        return tag;
    }

    public Map<UUID, String> members(UUID owner) {
        Faction f = factions.get(owner);
        return f == null ? Map.of() : f.members;
    }

    public void addMember(UUID owner, UUID villager, String name) {
        factions.computeIfAbsent(owner, k -> new Faction()).members.put(villager, name);
        setDirty();
    }

    public void removeMember(UUID owner, UUID villager) {
        Faction f = factions.get(owner);
        if (f != null && f.members.remove(villager) != null) {
            setDirty();
        }
    }

    public String name(UUID owner, String fallbackPlayerName) {
        Faction f = factions.get(owner);
        if (f == null || f.name.isEmpty()) {
            return fallbackPlayerName + "'s Faction";
        }
        return f.name;
    }

    public void setName(UUID owner, String name) {
        factions.computeIfAbsent(owner, k -> new Faction()).name = name;
        setDirty();
    }
}
