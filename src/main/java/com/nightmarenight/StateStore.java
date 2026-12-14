package com.nightmarenight;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;

/** Remembers where players came from, so a crash or restart mid-event can never strand anybody. */
public final class StateStore {
    private StateStore() {}

    public static class Origin {
        public double x, y, z;
        public float yaw, pitch;

        public Origin() {}

        public Origin(ServerPlayer p) {
            this.x = p.getX();
            this.y = p.getY();
            this.z = p.getZ();
            this.yaw = p.getYRot();
            this.pitch = p.getXRot();
        }
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type TYPE = new TypeToken<Map<String, Origin>>() {}.getType();

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("nightmarenight_origins.json");
    }

    public static void save(Map<UUID, Origin> origins) {
        Map<String, Origin> out = new HashMap<>();
        origins.forEach((k, v) -> out.put(k.toString(), v));
        try {
            Files.writeString(path(), GSON.toJson(out, TYPE));
        } catch (IOException e) {
            NightmareNightMod.LOGGER.warn("Could not save origins", e);
        }
    }

    public static Map<UUID, Origin> load() {
        Map<UUID, Origin> result = new HashMap<>();
        try {
            if (Files.exists(path())) {
                Map<String, Origin> in = GSON.fromJson(Files.readString(path()), TYPE);
                if (in != null) in.forEach((k, v) -> result.put(UUID.fromString(k), v));
            }
        } catch (Exception e) {
            NightmareNightMod.LOGGER.warn("Could not read origins", e);
        }
        return result;
    }
}
