package com.mcalotm;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;

/** What a recruited villager is currently assigned to do. */
public enum FactionTask {
    IDLE("idle", "Idle: waits and answers gatherings"),
    FOLLOW("follow", "Following you and defending you"),
    GUARD("guard", "Guarding this spot"),
    HUNT("hunt", "Hunting hostile mobs around this spot"),
    GATHER("gather", "Collecting dropped items here and bringing them to you");

    public static final Codec<FactionTask> CODEC = Codec.STRING.xmap(id -> {
        FactionTask t = byId(id);
        return t == null ? IDLE : t;
    }, t -> t.id);

    public final String id;
    public final String label;

    FactionTask(String id, String label) {
        this.id = id;
        this.label = label;
    }

    public FactionTask next() {
        FactionTask[] all = values();
        return all[(ordinal() + 1) % all.length];
    }

    /** Tasks tied to a spot: the spot is wherever the player stood when assigning it. */
    public boolean needsPost() {
        return this == GUARD || this == HUNT || this == GATHER;
    }

    public static FactionTask byId(String id) {
        for (FactionTask t : values()) {
            if (t.id.equalsIgnoreCase(id)) {
                return t;
            }
        }
        return null;
    }

    public static List<String> ids() {
        List<String> out = new ArrayList<>();
        for (FactionTask t : values()) {
            out.add(t.id);
        }
        return out;
    }
}
