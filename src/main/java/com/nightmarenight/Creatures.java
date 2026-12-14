package com.nightmarenight;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.entity.EntityType;

/** The full roster: 15 nightmares, 8 saviours and 1 minion. Every one has exactly 3 abilities. */
public final class Creatures {
    private Creatures() {}

    public enum Kind { NIGHTMARE, MINION, SAVIOUR }

    public record Ab(String name, Effect effect, int cooldown, double power) {}

    public record Def(String id, String display, Kind kind, String lore,
                      double health, double damage, double speed,
                      float width, float height, boolean flying, Ab[] abilities) {}

    public static final List<Def> ALL = new ArrayList<>();
    public static final List<Def> NIGHTMARES = new ArrayList<>();
    public static final List<Def> SAVIOURS = new ArrayList<>();
    public static Def SHADE;

    private static final Map<String, Def> BY_ID = new HashMap<>();
    private static final Map<EntityType<?>, Def> BY_TYPE = new HashMap<>();

    public static Def byId(String id) { return BY_ID.get(id); }
    public static Def of(EntityType<?> type) { return BY_TYPE.get(type); }
    public static void bind(EntityType<?> type, Def def) { BY_TYPE.put(type, def); }

    private static Ab ab(String name, Effect e, int cooldownSeconds, double power) {
        return new Ab(name, e, cooldownSeconds, power);
    }

    private static Def add(Def d) {
        ALL.add(d);
        BY_ID.put(d.id(), d);
        if (d.kind() == Kind.NIGHTMARE) NIGHTMARES.add(d);
        if (d.kind() == Kind.SAVIOUR) SAVIOURS.add(d);
        return d;
    }

    private static void nm(String id, String name, String lore, double hp, double dmg, double spd,
                           float w, float h, boolean fly, Ab a, Ab b, Ab c) {
        add(new Def(id, name, Kind.NIGHTMARE, lore, hp, dmg, spd, w, h, fly, new Ab[]{a, b, c}));
    }

    private static void sv(String id, String name, String lore, double hp, double dmg, double spd,
                           float w, float h, boolean fly, Ab a, Ab b, Ab c) {
        add(new Def(id, name, Kind.SAVIOUR, lore, hp, dmg, spd, w, h, fly, new Ab[]{a, b, c}));
    }

    static {
        // ------------------------------------------------------------ NIGHTMARES
        nm("teke_teke", "Teke Teke", "Japanese urban legend: a girl cut in half by a train, dragging herself after you.",
                70, 6, 0.36, 0.7f, 1.1f, false,
                ab("Crawl Rush", Effect.DASH, 6, 1.7),
                ab("Scissor Slash", Effect.SPIN_SLASH, 8, 6),
                ab("Rail Screech", Effect.FEAR_HOWL, 16, 0));
        nm("kuchisake_onna", "Kuchisake-onna", "Japanese 'slit-mouthed woman' who asks 'Am I pretty?'",
                80, 7, 0.30, 0.6f, 1.95f, false,
                ab("Am I Pretty?", Effect.CURSE, 12, 0),
                ab("Slit Slash", Effect.SPIN_SLASH, 7, 8),
                ab("Mask Off", Effect.ENRAGE, 25, 0));
        nm("skinwalker", "Skinwalker", "Navajo legend of a malevolent, shapeshifting witch.",
                90, 7, 0.33, 0.7f, 2.2f, false,
                ab("Shapeshift", Effect.SHADOW_STEP, 9, 0),
                ab("Mimic Cry", Effect.FEAR_HOWL, 15, 0),
                ab("Hunter's Leap", Effect.LEAP_STRIKE, 7, 0.9));
        nm("jersey_devil", "Jersey Devil", "New Jersey Pine Barrens legend: a winged, hooved beast.",
                80, 6, 0.30, 1.0f, 1.9f, true,
                ab("Barrens Screech", Effect.BLIND_PULSE, 14, 0),
                ab("Dive Bomb", Effect.DASH, 8, 2.2),
                ab("Devil's Fire", Effect.IGNITE, 10, 3));
        nm("doppelganger", "Doppelgänger", "German folklore: the ghostly double of a living person.",
                80, 6, 0.30, 0.6f, 1.9f, false,
                ab("Swap Places", Effect.SHADOW_STEP, 8, 0),
                ab("Mirror Drain", Effect.LIFE_DRAIN, 9, 5),
                ab("Hollow Stare", Effect.VANISH, 20, 0));
        nm("black_shuck", "Black Shuck", "East Anglian folklore: a huge spectral black dog with burning eyes.",
                100, 8, 0.34, 1.3f, 1.4f, false,
                ab("Hellhound Howl", Effect.FEAR_HOWL, 15, 0),
                ab("Spectral Pounce", Effect.LEAP_STRIKE, 6, 1.1),
                ab("Burning Eyes", Effect.IGNITE, 9, 3));
        nm("wendigo", "Wendigo", "Algonquian folklore: a spirit of winter, hunger and greed.",
                140, 10, 0.28, 0.8f, 2.8f, false,
                ab("Famine Touch", Effect.LIFE_DRAIN, 8, 8),
                ab("Winter's Hunger", Effect.FREEZE_TOUCH, 11, 5),
                ab("Frenzy", Effect.ENRAGE, 25, 0));
        nm("slender_man", "Slender Man", "Internet creepypasta born on the Something Awful forums in 2009.",
                110, 8, 0.28, 0.6f, 2.9f, false,
                ab("Tendril Grab", Effect.CHAIN_PULL, 8, 0),
                ab("Static Burst", Effect.BLIND_PULSE, 13, 0),
                ab("Stalk", Effect.SHADOW_STEP, 6, 0));
        nm("la_llorona", "La Llorona", "Latin American legend of the weeping woman who lost her children to the river.",
                90, 6, 0.28, 0.7f, 2.0f, false,
                ab("Weeping Wail", Effect.FEAR_HOWL, 12, 0),
                ab("Drowning Tears", Effect.VENOM, 9, 0),
                ab("Mist Veil", Effect.VANISH, 18, 0));
        nm("baba_yaga", "Baba Yaga", "Slavic folklore: a witch whose hut walks on chicken legs.",
                100, 6, 0.24, 0.7f, 1.8f, false,
                ab("Mortar Strike", Effect.SHOCKWAVE, 10, 7),
                ab("Hex", Effect.CURSE, 11, 0),
                ab("Call the Shades", Effect.SUMMON_SHADES, 20, 2));
        nm("banshee", "Banshee", "Irish folklore: a wailing spirit whose cry foretells death.",
                80, 5, 0.30, 0.6f, 2.0f, false,
                ab("Death Keen", Effect.FEAR_HOWL, 11, 0),
                ab("Soul Bolt", Effect.SOUL_BOLT, 7, 6),
                ab("Spectral Veil", Effect.HARDEN, 20, 0));
        nm("krampus", "Krampus", "Alpine folklore: a horned, goat-legged beast that punishes the wicked.",
                150, 10, 0.27, 1.0f, 2.5f, false,
                ab("Chain Lash", Effect.CHAIN_PULL, 8, 0),
                ab("Birch Rod Whip", Effect.SPIN_SLASH, 6, 7),
                ab("Hellfire Stomp", Effect.SHOCKWAVE, 12, 8));
        nm("headless_horseman", "Headless Horseman", "American folklore: a rider who hunts without a head.",
                130, 9, 0.30, 0.8f, 2.3f, false,
                ab("Jack-o'-Lantern Toss", Effect.IGNITE, 12, 4),
                ab("Gallop Charge", Effect.DASH, 7, 2.0),
                ab("Midnight Thunder", Effect.LIGHTNING, 14, 0));
        nm("nuckelavee", "Nuckelavee", "Orkney folklore: a skinless horse-and-rider demon from the sea.",
                160, 9, 0.30, 1.4f, 2.4f, false,
                ab("Plague Breath", Effect.VENOM, 8, 0),
                ab("Rampage", Effect.DASH, 7, 1.9),
                ab("Skinless Roar", Effect.FEAR_HOWL, 15, 0));
        nm("mothman", "Mothman", "West Virginia legend: a huge winged figure with glowing red eyes.",
                100, 7, 0.28, 1.2f, 2.1f, true,
                ab("Red Eyes", Effect.BLIND_PULSE, 12, 0),
                ab("Omen Dive", Effect.DASH, 8, 2.2),
                ab("Wing Gale", Effect.SHOCKWAVE, 11, 5));

        // ------------------------------------------------------------ MINION
        SHADE = add(new Def("shade", "Shade", Kind.MINION, "A scrap of nightmare.",
                14, 3, 0.30, 0.5f, 1.2f, false, new Ab[]{
                ab("Chill Touch", Effect.FREEZE_TOUCH, 9, 2),
                ab("Wisp Dash", Effect.DASH, 7, 1.2),
                ab("Fade", Effect.VANISH, 15, 0)}));

        // ------------------------------------------------------------ SAVIOURS
        sv("el_silbon", "El Silbón", "Venezuelan Llanos legend: a whistling ghost who carries a sack of bones.",
                350, 14, 0.32, 0.7f, 2.2f, false,
                ab("Whistle of Bones", Effect.SMITE, 10, 8),
                ab("Bone Barrage", Effect.SOUL_BOLT, 6, 9),
                ab("Haunting Whistle", Effect.BATTLE_CRY, 18, 0));
        sv("kitsune", "Kitsune of Inari", "Japanese fox spirits, messengers of the god Inari.",
                300, 12, 0.38, 1.0f, 1.3f, false,
                ab("Foxfire", Effect.IGNITE, 8, 4),
                ab("Inari's Blessing", Effect.HEAL_PULSE, 14, 6),
                ab("Fox Trick", Effect.SHADOW_STEP, 8, 0));
        sv("domovoi", "Domovoi", "Slavic household spirit that guards the home and its people.",
                260, 10, 0.30, 0.6f, 1.3f, false,
                ab("Hearth Ward", Effect.WARD, 16, 0),
                ab("Household Mending", Effect.HEAL_PULSE, 12, 8),
                ab("Poltergeist Fling", Effect.LEVITATE_LIFT, 10, 0));
        sv("shisa", "Shisa", "Okinawan lion-dog guardians that ward off evil spirits.",
                450, 15, 0.28, 1.2f, 1.5f, false,
                ab("Guardian Roar", Effect.FEAR_HOWL, 12, 0),
                ab("Stone Slam", Effect.SHOCKWAVE, 9, 9),
                ab("Stoneskin", Effect.HARDEN, 20, 0));
        sv("garuda", "Garuda", "Hindu and Buddhist divine bird, sworn enemy of serpents.",
                330, 14, 0.30, 1.2f, 2.1f, true,
                ab("Talon Dive", Effect.DASH, 7, 2.2),
                ab("Gale Wing", Effect.SHOCKWAVE, 10, 6),
                ab("Serpent Bane", Effect.CLEANSE, 16, 0));
        sv("valkyrie", "Valkyrie", "Norse myth: a chooser of the slain who guards the worthy.",
                340, 16, 0.32, 0.6f, 1.95f, false,
                ab("Spear Throw", Effect.SOUL_BOLT, 7, 12),
                ab("Chooser of the Slain", Effect.RESCUE, 14, 0),
                ab("Shield Wall", Effect.WARD, 18, 0));
        sv("anubis", "Anubis", "Egyptian god of the dead, weigher of hearts and guardian of the lost.",
                380, 15, 0.30, 0.7f, 2.3f, false,
                ab("Weighing of the Heart", Effect.LIFE_DRAIN, 9, 9),
                ab("Judgement", Effect.LIGHTNING, 13, 0),
                ab("Purify", Effect.CLEANSE, 16, 0));
        sv("qilin", "Qilin", "Chinese auspicious beast that appears to protect the good.",
                400, 14, 0.34, 1.3f, 1.9f, false,
                ab("Sacred Flame", Effect.IGNITE, 8, 4),
                ab("Auspicious Omen", Effect.BATTLE_CRY, 16, 0),
                ab("Benevolent Gallop", Effect.DASH, 7, 2.0));
    }
}
