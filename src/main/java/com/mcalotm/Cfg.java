package com.mcalotm;

import net.neoforged.fml.event.config.ModConfigEvent;

/**
 * Plain-field copies of the config values that are read every tick. A ModConfigSpec value goes
 * through several checks on every get(); a static field read costs nothing. The copies are
 * refreshed whenever the config file is loaded or reloaded.
 */
public final class Cfg {
    public static volatile boolean enabled = true;
    public static volatile boolean fightBack = true;
    public static volatile boolean useAbilities = true;
    public static volatile boolean targetPlayers = false;
    public static volatile boolean retaliate = true;
    public static volatile boolean autoAwaken = true;
    public static volatile double fleeBelowHealth = 0.3;

    public static void refresh() {
        enabled = Config.ENABLED.get();
        fightBack = Config.FIGHT_BACK.get();
        useAbilities = Config.USE_ABILITIES.get();
        targetPlayers = Config.TARGET_PLAYERS.get();
        retaliate = Config.RETALIATE_AGAINST_PLAYERS.get();
        autoAwaken = Config.AUTO_AWAKEN.get();
        fleeBelowHealth = Config.FLEE_BELOW_HEALTH.get();
    }

    public static void onLoading(ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() == Config.SPEC) {
            refresh();
        }
    }

    public static void onReloading(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == Config.SPEC) {
            refresh();
        }
    }

    private Cfg() {
    }
}
