package com.mcalotm;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class Config {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();
    public static final ModConfigSpec.BooleanValue ENABLED = B.comment("Master switch. When false, no villager is rolled and no goals are attached.").define("enabled", true);
    public static final ModConfigSpec.DoubleValue BEYONDER_CHANCE = B.comment("CHECK 1: base chance that a villager becomes a Beyonder.", "Scaled by the villager's hidden potential (x0.5 .. x1.5) and by Beyonder parents.").defineInRange("beyonderChance", 0.1, 0.0, 1.0);
    public static final ModConfigSpec.IntValue HIGHEST_SEQUENCE = B.comment("CHECK 2: the strongest sequence a villager can roll (lower number = stronger).", "5 means Sequence 5 at best. Pathways that only implement weaker sequences are clamped further.").defineInRange("highestSequence", 5, 0, 9);
    public static final ModConfigSpec.DoubleValue SEQUENCE_SKEW = B.comment("CHECK 2 curve. Smaller = more villagers land on weak sequences (9, 8...).", "Roughly: 0.3 gives about 52% Seq 9, 30% Seq 8, 13% Seq 7, 4% Seq 6, <1% Seq 5.").defineInRange("sequenceSkew", 0.3, 0.05, 1.0);
    public static final ModConfigSpec.DoubleValue PARENT_CHANCE_MULTIPLIER = B.comment("CHECK 1 multiplier applied once per Beyonder parent of a newborn villager.").defineInRange("parentBeyonderChanceMultiplier", 3.0, 1.0, 20.0);
    public static final ModConfigSpec.DoubleValue PARENT_PATHWAY_CHANCE = B.comment("If a Beyonder child has a Beyonder parent, chance it takes that parent's pathway.").defineInRange("parentPathwayChance", 0.7, 0.0, 1.0);
    public static final ModConfigSpec.BooleanValue USE_ABILITIES = B.comment("Beyonder villagers use their abilities when fighting or defending themselves.").define("useAbilities", true);
    public static final ModConfigSpec.BooleanValue FIGHT_BACK = B.comment("Beyonder villagers stand and fight hostile mobs instead of fleeing (they still flee when badly hurt).").define("fightBack", true);
    public static final ModConfigSpec.DoubleValue FLEE_BELOW_HEALTH = B.comment("Health fraction below which a Beyonder villager stops fighting and runs away like a normal villager.").defineInRange("fleeBelowHealth", 0.3, 0.0, 1.0);
    public static final ModConfigSpec.BooleanValue DELAY_PATHWAY_MENU = B.comment("New players: show MCA's destiny screen first and open LOTMCraft's pathway menu afterwards,", "so the two start screens do not overwrite each other.").define("delayPathwayMenuAfterDestiny", true);
    public static final ModConfigSpec.BooleanValue TARGET_PLAYERS = B.comment("Allow Beyonder villagers to use abilities against players. Off by default (it is deadly).").define("targetPlayers", false);

    // ---- NEW ----
    public static final ModConfigSpec.BooleanValue POTIONS_ENABLED = B.comment(
            "Right-clicking an adult MCA villager with a Beyonder potion makes them drink it.",
            "Matching the villager's destiny (pathway + sequence), or advancing a Beyonder villager by exactly one step, makes them a Beyonder.",
            "Anything else kills them when the animation ends.").define("potionsEnabled", true);
    public static final ModConfigSpec.BooleanValue AUTO_AWAKEN = B.comment(
            "true (default, old behaviour): destined villagers become Beyonders on their own as soon as they are adults.",
            "false: destined villagers stay ordinary until someone gives them the matching potion (or uses /mcalotm awaken).").define("autoAwaken", true);

    public static final ModConfigSpec.BooleanValue RETALIATE_AGAINST_PLAYERS = B.comment(
            "A Beyonder villager that is hurt by a player fights back against that player (abilities included).",
            "Only that one player is targeted, and only for retaliationSeconds after the last hit.",
            "Separate from targetPlayers, which lets villagers attack players unprovoked.").define("retaliateAgainstPlayers", true);
    public static final ModConfigSpec.IntValue RETALIATION_SECONDS = B.comment(
            "How long a Beyonder villager keeps fighting a player after that player last hurt it.").defineInRange("retaliationSeconds", 30, 1, 600);

    public static final ModConfigSpec.IntValue GATHERING_RADIUS = B.comment(
            "How far (in blocks) a gathering call reaches for Beyonder villagers.").defineInRange("gatheringRadius", 48, 8, 128);
    public static final ModConfigSpec.IntValue GATHERING_SECONDS = B.comment(
            "How long a Beyonder gathering lasts.").defineInRange("gatheringSeconds", 60, 10, 600);
    public static final ModConfigSpec.IntValue GATHERING_MAX = B.comment(
            "Most villagers that can join a single gathering (the closest ones are chosen).").defineInRange("gatheringMaxParticipants", 12, 2, 40);

    public static final ModConfigSpec.IntValue FACTION_MAX_MEMBERS = B.comment(
            "Most villagers a single player can recruit.").defineInRange("factionMaxMembers", 16, 1, 100);
    public static final ModConfigSpec.IntValue RECRUIT_MIN_HEARTS = B.comment(
            "MCA hearts a villager needs with you before it will join your faction. 0 = anyone can be recruited.").defineInRange("recruitMinHearts", 0, 0, 100);
    public static final ModConfigSpec.IntValue GUARD_RADIUS = B.comment(
            "Guard and follow tasks: how far from the post (or from you) villagers look for hostile mobs.").defineInRange("guardRadius", 12, 4, 48);
    public static final ModConfigSpec.IntValue HUNT_RADIUS = B.comment(
            "Hunt task: how far from the post villagers go looking for hostile mobs.").defineInRange("huntRadius", 32, 8, 96);
    public static final ModConfigSpec.IntValue ITEM_COLLECT_RADIUS = B.comment(
            "Gather task: how far from the post villagers look for dropped items to bring you.").defineInRange("itemCollectRadius", 24, 4, 64);

    public static final ModConfigSpec SPEC = B.build();

    private Config() {
    }
}
