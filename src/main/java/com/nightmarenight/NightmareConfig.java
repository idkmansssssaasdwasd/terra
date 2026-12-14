package com.nightmarenight;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/** Settings saved to config/nightmarenight.json. Change them with /nightmare commands or edit the file. */
public final class NightmareConfig {
    private NightmareConfig() {}

    public static boolean randomEnabled = true;     // random nightmare nights on/off
    public static double nightChance = 0.25;        // chance per in-game dusk
    public static double specialChance = 0.20;      // chance the wheel lands on ALL NIGHTMARES
    public static int voteSeconds = 30;
    public static int fightSeconds = 300;
    public static boolean teleportToSite = true;    // pull players to the saviour's grove
    public static boolean glitches = true;          // fourth-wall effects
    public static int maxPlayersNearSite = 1;       // site must have at most this many players within 160 blocks
    public static int mercyRevives = 1;             // times a player can "refuse to die" per event

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final class Data {
        boolean randomEnabled = NightmareConfig.randomEnabled;
        double nightChance = NightmareConfig.nightChance;
        double specialChance = NightmareConfig.specialChance;
        int voteSeconds = NightmareConfig.voteSeconds;
        int fightSeconds = NightmareConfig.fightSeconds;
        boolean teleportToSite = NightmareConfig.teleportToSite;
        boolean glitches = NightmareConfig.glitches;
        int maxPlayersNearSite = NightmareConfig.maxPlayersNearSite;
        int mercyRevives = NightmareConfig.mercyRevives;
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("nightmarenight.json");
    }

    public static void load() {
        Path p = path();
        try {
            if (Files.exists(p)) {
                Data d = GSON.fromJson(Files.readString(p), Data.class);
                if (d != null) {
                    randomEnabled = d.randomEnabled;
                    nightChance = d.nightChance;
                    specialChance = d.specialChance;
                    voteSeconds = d.voteSeconds;
                    fightSeconds = d.fightSeconds;
                    teleportToSite = d.teleportToSite;
                    glitches = d.glitches;
                    maxPlayersNearSite = d.maxPlayersNearSite;
                    mercyRevives = d.mercyRevives;
                }
            }
        } catch (Exception e) {
            NightmareNightMod.LOGGER.warn("Could not read nightmarenight.json, using defaults", e);
        }
        save();
    }

    public static void save() {
        try {
            Files.writeString(path(), GSON.toJson(new Data()));
        } catch (IOException e) {
            NightmareNightMod.LOGGER.warn("Could not write nightmarenight.json", e);
        }
    }
}
