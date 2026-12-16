package com.mcalotm;

import de.jakob.lotm.util.BeyonderData;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.relationship.AgeState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * A Beyonder gathering: nearby Beyonder villagers walk to a spot, stand in a circle, face whoever is
 * speaking, and trade lines of conversation until the gathering ends.
 * Sessions live in memory only; if the server stops, the villagers simply go back to normal.
 */
@EventBusSubscriber(modid = "mcalotm")
public final class Gathering {

    private static final List<Session> SESSIONS = new ArrayList<>();
    private static final Map<UUID, Session> MEMBERS = new HashMap<>();
    private static final long TELEPORT_AFTER_TICKS = 400L; // stragglers are brought in after 20 seconds
    private static final double CHAT_RANGE = 48.0;

    private static final String[] LINES = {
            "Did your potion settle properly? Mine kept me awake for three nights.",
            "Never say your Sequence name out loud in the market. You never know who is listening.",
            "I felt my spirituality stir just before dawn. It is getting stronger.",
            "Digestion is everything. Rush the next potion and you will lose yourself.",
            "Have you noticed how the villagers go quiet when one of us walks by?",
            "The ingredients get harder to find the higher you climb.",
            "I dreamt of a grey fog and a long table last night. Strange.",
            "Keep your abilities hidden from the children. They talk.",
            "Somebody told me there is a gathering of our kind deep underground.",
            "The pathways are not equal, but none of them are safe.",
            "When the moon is full I can almost hear the potion formulas whispering.",
            "A friend of mine drank too early. We held a quiet funeral.",
            "Whatever you do, do not drink a potion that is not meant for you.",
            "It is good to talk with people who understand. Out in the street I have to pretend."
    };

    private static final class Session {
        final ResourceKey<Level> dimension;
        final Vec3 center;
        final long startTime;
        final long endTime;
        final Map<UUID, BlockPos> slots = new LinkedHashMap<>();
        long nextSpeech;
        UUID speaker;
        long speakerUntil;
        boolean gatheredStragglers;

        Session(ResourceKey<Level> dimension, Vec3 center, long startTime, long endTime) {
            this.dimension = dimension;
            this.center = center;
            this.startTime = startTime;
            this.endTime = endTime;
        }
    }

    /** Admin gathering (/mcalotm gathering): any available Beyonder villager nearby answers. */
    public static int start(ServerLevel level, Vec3 center, ServerPlayer host) {
        if (!Config.ENABLED.get()) {
            return 0;
        }
        double radius = Config.GATHERING_RADIUS.get();
        List<VillagerEntityMCA> candidates = new ArrayList<>(level.getEntitiesOfClass(
                VillagerEntityMCA.class, new AABB(center, center).inflate(radius), Gathering::eligible));
        return begin(level, center, candidates, null);
    }

    /**
     * Faction gathering (bell, /faction gather): only the host's recruited villagers are called.
     * Anyone who is too far away (or in another dimension, or not loaded) whispers to the host that
     * they cannot join.
     */
    public static int startFaction(ServerLevel level, Vec3 center, ServerPlayer host) {
        if (!Config.ENABLED.get()) {
            return 0;
        }
        MinecraftServer server = level.getServer();
        FactionData data = FactionData.get(server);
        Map<UUID, String> roster = new LinkedHashMap<>(data.members(host.getUUID()));
        if (roster.isEmpty()) {
            return 0;
        }
        double radius = Config.GATHERING_RADIUS.get();
        List<VillagerEntityMCA> joiners = new ArrayList<>();
        for (Map.Entry<UUID, String> e : roster.entrySet()) {
            VillagerEntityMCA v = findLoaded(server, e.getKey());
            String name = v != null ? v.getName().getString() : e.getValue();
            if (v != null && !host.getUUID().equals(FactionManager.ownerOf(v))) {
                data.removeMember(host.getUUID(), e.getKey()); // stale roster entry
                continue;
            }
            if (v == null || v.level() != level || v.distanceToSqr(center) > radius * radius) {
                whisper(host, name, "I am too far away to join the gathering.");
                continue;
            }
            if (!eligible(v)) {
                whisper(host, name, "I cannot join the gathering right now.");
                continue;
            }
            joiners.add(v);
        }
        return begin(level, center, joiners, host);
    }

    private static int begin(ServerLevel level, Vec3 center, List<VillagerEntityMCA> found, ServerPlayer host) {
        if (found.isEmpty()) {
            return 0;
        }
        List<VillagerEntityMCA> candidates = new ArrayList<>(found);
        candidates.sort(Comparator.comparingDouble(v -> v.position().distanceToSqr(center)));
        int max = Config.GATHERING_MAX.get();
        while (candidates.size() > max) {
            VillagerEntityMCA extra = candidates.remove(candidates.size() - 1);
            if (host != null) {
                whisper(host, extra.getName().getString(), "There is no room left in the circle.");
            }
        }

        long now = level.getGameTime();
        Session s = new Session(level.dimension(), center, now, now + Config.GATHERING_SECONDS.get() * 20L);
        int n = candidates.size();
        double ring = Math.max(2.5, 1.5 + 0.5 * n);
        for (int i = 0; i < n; i++) {
            double angle = (Math.PI * 2.0) * i / n;
            BlockPos slot = ground(level, center.x + Math.cos(angle) * ring, center.y, center.z + Math.sin(angle) * ring);
            VillagerEntityMCA v = candidates.get(i);
            s.slots.put(v.getUUID(), slot);
            MEMBERS.put(v.getUUID(), s);
        }
        s.nextSpeech = now + 60L;
        SESSIONS.add(s);
        broadcast(level, center, Component.literal("A Beyonder gathering begins...")
                .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
        return n;
    }

    public static boolean isParticipant(UUID villager) {
        return MEMBERS.containsKey(villager);
    }

    /** Finds a villager by UUID in any loaded dimension, or null if it is not loaded. */
    public static VillagerEntityMCA findLoaded(MinecraftServer server, UUID id) {
        for (ServerLevel l : server.getAllLevels()) {
            if (l.getEntity(id) instanceof VillagerEntityMCA v) {
                return v;
            }
        }
        return null;
    }

    private static void whisper(ServerPlayer host, String villagerName, String text) {
        host.sendSystemMessage(Component.literal(villagerName + " whispers to you: " + text)
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }

    /** Ends every running gathering. Returns how many were running. */
    public static int stopAll(MinecraftServer server) {
        int count = SESSIONS.size();
        for (Session s : new ArrayList<>(SESSIONS)) {
            end(server.getLevel(s.dimension), s);
        }
        SESSIONS.clear();
        return count;
    }

    private static boolean eligible(VillagerEntityMCA v) {
        if (!v.isAlive() || MEMBERS.containsKey(v.getUUID()) || v.getAgeState() != AgeState.ADULT) {
            return false;
        }
        VillagerBeyonderData d = v.getData(ModAttachments.DATA);
        return d.destined() && d.applied() && !PotionRitual.isDrinking(v);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (SESSIONS.isEmpty()) {
            return;
        }
        MinecraftServer server = event.getServer();
        Iterator<Session> it = SESSIONS.iterator();
        while (it.hasNext()) {
            Session s = it.next();
            ServerLevel level = server.getLevel(s.dimension);
            if (level == null || !tickSession(level, s)) {
                end(level, s);
                it.remove();
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        SESSIONS.clear();
        MEMBERS.clear();
    }

    /** @return false when the session is over. */
    private static boolean tickSession(ServerLevel level, Session s) {
        long now = level.getGameTime();
        if (now >= s.endTime || !Cfg.enabled) {
            return false;
        }

        Entity speaker = null;
        if (s.speaker != null && now < s.speakerUntil) {
            speaker = level.getEntity(s.speaker);
        }
        boolean bringStragglers = !s.gatheredStragglers && now - s.startTime >= TELEPORT_AFTER_TICKS;
        if (bringStragglers) {
            s.gatheredStragglers = true;
        }

        List<VillagerEntityMCA> present = new ArrayList<>();
        Iterator<Map.Entry<UUID, BlockPos>> it = s.slots.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, BlockPos> e = it.next();
            Entity ent = level.getEntity(e.getKey());
            if (!(ent instanceof VillagerEntityMCA v) || !v.isAlive() || shouldLeave(v)) {
                MEMBERS.remove(e.getKey());
                it.remove();
                continue;
            }
            BlockPos slot = e.getValue();
            if (bringStragglers && v.distanceToSqr(slot.getX() + 0.5, slot.getY(), slot.getZ() + 0.5) > 64.0) {
                v.teleportTo(slot.getX() + 0.5, slot.getY(), slot.getZ() + 0.5);
            }
            // steering four times a second is plenty; walking and looking persist between updates
            if (((now + v.getId()) & 3L) == 0L) {
                steer(v, slot, s.center, speaker);
            }
            present.add(v);
        }
        if (present.isEmpty()) {
            return false;
        }

        if (now >= s.nextSpeech) {
            speak(level, s, present, now);
        }
        if (now % 6 == 0) {
            level.sendParticles(ParticleTypes.END_ROD, s.center.x, s.center.y + 1.0, s.center.z, 2, 0.4, 0.4, 0.4, 0.01);
        }
        return true;
    }

    /** A villager that is fighting or being drawn into something else leaves the gathering. */
    private static boolean shouldLeave(VillagerEntityMCA v) {
        VillagerFight.State st = v.getData(ModAttachments.FIGHT_STATE);
        return st.fighting || v.getTarget() != null || PotionRitual.isDrinking(v);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void steer(VillagerEntityMCA v, BlockPos slot, Vec3 center, Entity speaker) {
        Brain brain = v.getBrain();
        if (v.isSleeping()) {
            v.stopSleeping();
        }
        if (v.distanceToSqr(slot.getX() + 0.5, slot.getY(), slot.getZ() + 0.5) > 2.25) {
            brain.setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(slot, 0.6f, 1));
        } else {
            brain.eraseMemory(MemoryModuleType.WALK_TARGET);
            v.getNavigation().stop();
        }
        if (speaker != null && speaker != v) {
            brain.setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(speaker, true));
        } else {
            brain.setMemory(MemoryModuleType.LOOK_TARGET, new BlockPosTracker(BlockPos.containing(center)));
        }
    }

    private static void speak(ServerLevel level, Session s, List<VillagerEntityMCA> present, long now) {
        VillagerEntityMCA v = present.get(level.random.nextInt(present.size()));
        if (present.size() > 1 && v.getUUID().equals(s.speaker)) {
            v = present.get(level.random.nextInt(present.size())); // one re-roll, so it rarely repeats
        }
        String title = BeyonderData.getSequenceName(BeyonderData.getPathway(v), BeyonderData.getSequence(v));
        String line = LINES[level.random.nextInt(LINES.length)];

        Component msg = Component.literal("<" + v.getName().getString() + " | " + title + "> ")
                .withStyle(ChatFormatting.LIGHT_PURPLE)
                .append(Component.literal(line).withStyle(ChatFormatting.GRAY));
        broadcast(level, s.center, msg);

        v.playSound(SoundEvents.VILLAGER_TRADE, 1.0f, 1.0f);
        level.sendParticles(ParticleTypes.ENCHANT, v.getX(), v.getEyeY() + 0.6, v.getZ(), 10, 0.3, 0.2, 0.3, 0.05);

        s.speaker = v.getUUID();
        s.speakerUntil = now + 70L;
        s.nextSpeech = now + 80L + level.random.nextInt(80);
    }

    private static void end(ServerLevel level, Session s) {
        for (UUID id : s.slots.keySet()) {
            MEMBERS.remove(id);
        }
        s.slots.clear();
        if (level != null) {
            broadcast(level, s.center, Component.literal("The gathering disperses.")
                    .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
        }
    }

    private static void broadcast(ServerLevel level, Vec3 center, Component msg) {
        for (ServerPlayer p : level.players()) {
            if (p.position().distanceToSqr(center) <= CHAT_RANGE * CHAT_RANGE) {
                p.sendSystemMessage(msg);
            }
        }
    }

    private static BlockPos ground(ServerLevel level, double x, double y, double z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(y), Mth.floor(z));
        for (int i = 0; i < 4 && !level.getBlockState(p).getCollisionShape(level, p).isEmpty(); i++) {
            p.move(0, 1, 0);
        }
        for (int i = 0; i < 6 && level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty(); i++) {
            p.move(0, -1, 0);
        }
        return p.immutable();
    }

    private Gathering() {
    }
}
