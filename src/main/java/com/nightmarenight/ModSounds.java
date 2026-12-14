package com.nightmarenight;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Every sound is a custom .ogg in assets/nightmarenight/sounds (generated, swap them for your own any time). */
public final class ModSounds {
    private ModSounds() {}

    public record Voice(SoundEvent ambient, SoundEvent hurt, SoundEvent death, SoundEvent cast) {}

    private static final Map<String, Voice> VOICES = new HashMap<>();

    public static SoundEvent NIGHTMARE_START;
    public static SoundEvent NIGHTMARE_DAWN;
    public static SoundEvent VOTE_PING;
    public static SoundEvent HEARTBEAT;
    public static SoundEvent WHISPER;
    public static SoundEvent GLITCH;
    public static SoundEvent WHEEL_TICK;
    public static SoundEvent WHEEL_LAND;

    private static SoundEvent reg(String name) {
        Identifier id = Identifier.fromNamespaceAndPath(NightmareNightMod.MOD_ID, name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    public static Voice voice(String creatureId) {
        return VOICES.get(creatureId);
    }

    public static void register() {
        NIGHTMARE_START = reg("nightmare_start");
        NIGHTMARE_DAWN = reg("nightmare_dawn");
        VOTE_PING = reg("vote_ping");
        HEARTBEAT = reg("heartbeat");
        WHISPER = reg("whisper");
        GLITCH = reg("glitch");
        WHEEL_TICK = reg("wheel_tick");
        WHEEL_LAND = reg("wheel_land");

        for (Creatures.Def d : Creatures.ALL) {
            VOICES.put(d.id(), new Voice(
                    reg(d.id() + "_ambient"),
                    reg(d.id() + "_hurt"),
                    reg(d.id() + "_death"),
                    reg(d.id() + "_cast")));
        }
    }
}
