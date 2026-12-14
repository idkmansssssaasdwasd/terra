package com.nightmarenight;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;

/** All Nightmare Night state and logic. Everything runs on the server thread. */
public final class NightmareManager {
    private NightmareManager() {}

    private enum Phase { IDLE, VOTING, WHEEL_SAVIOUR, WHEEL_NIGHTMARE, ACTIVE }
    private enum Outcome { VICTORY, RETREAT, ABORT }

    private static Phase phase = Phase.IDLE;
    private static long lastRolledDay = -1;

    private static final Map<UUID, Boolean> votes = new HashMap<>();
    private static long voteEnd;

    private static boolean special;
    private static long lockedTime;
    private static Wheel wheel;
    private static Creatures.Def saviourDef;
    private static Creatures.Def leadDef;
    private static UUID saviourId;
    private static boolean saviourReported;
    private static final List<UUID> nightmareIds = new ArrayList<>();
    private static long fightEnd;
    private static long nextGlitch;

    /** Where each participant stood before being pulled to the grove. */
    private static final Map<UUID, StateStore.Origin> origins = new LinkedHashMap<>();
    /** Players who still have to be sent home (event over, or they were offline). */
    private static final Map<UUID, StateStore.Origin> pending = new HashMap<>();
    private static final Set<UUID> participants = new HashSet<>();
    private static final Set<UUID> fallen = new HashSet<>();
    private static final Map<UUID, Integer> mercyUsed = new HashMap<>();

    // ------------------------------------------------------------------ public api
    public static boolean blocksSleep() {
        return phase == Phase.WHEEL_SAVIOUR || phase == Phase.WHEEL_NIGHTMARE || phase == Phase.ACTIVE;
    }

    public static boolean isIdle() { return phase == Phase.IDLE; }

    public static String status() { return phase.name(); }

    public static void tick(MinecraftServer server) {
        Glitch.tick(server);
        if (phase != Phase.IDLE && server.getPlayerCount() == 0) {
            finish(server, Outcome.ABORT);
            return;
        }
        switch (phase) {
            case IDLE -> rollForNight(server);
            case VOTING -> tickVoting(server);
            case WHEEL_SAVIOUR -> {
                if (wheel.tick(server)) startNightmareWheel(server);
            }
            case WHEEL_NIGHTMARE -> {
                if (wheel.tick(server)) beginFight(server);
            }
            case ACTIVE -> tickFight(server);
        }
    }

    public static boolean startVote(MinecraftServer server) {
        if (phase != Phase.IDLE) return false;
        votes.clear();
        phase = Phase.VOTING;
        voteEnd = server.getTickCount() + NightmareConfig.voteSeconds * 20L;

        broadcast(server, Component.literal(
                "A nightmare is coming to invade you, do you accept the nightmare night or do you ignore it?")
                .withStyle(ChatFormatting.DARK_RED).withStyle(ChatFormatting.BOLD));
        broadcast(server, Component.literal("  ")
                .append(button("[ ACCEPT ]", ChatFormatting.GREEN, "/nightmareAccept", "Accept the nightmare night"))
                .append(Component.literal("   "))
                .append(button("[ IGNORE ]", ChatFormatting.RED, "/nightmareIgnore", "Ignore it and sleep soundly"))
                .append(Component.literal("   or type /nightmareAccept  /nightmareIgnore").withStyle(ChatFormatting.GRAY)));
        broadcast(server, voteStatus(server));
        playAll(server, ModSounds.VOTE_PING, 1.0f, 1.0f);
        return true;
    }

    /** Skips the vote (admin / testing). Pass null to let the special wave roll randomly. */
    public static boolean forceNight(MinecraftServer server, Boolean forceSpecial) {
        if (phase != Phase.IDLE && phase != Phase.VOTING) return false;
        beginNightmareNight(server, forceSpecial);
        return true;
    }

    public static boolean abort(MinecraftServer server) {
        if (phase == Phase.IDLE) return false;
        finish(server, Outcome.ABORT);
        return true;
    }

    public static void castVote(MinecraftServer server, ServerPlayer player, boolean accept) {
        if (phase != Phase.VOTING) {
            player.sendSystemMessage(Component.literal("There is no nightmare vote right now.")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }
        votes.put(player.getUUID(), accept);
        broadcast(server, Component.literal(player.getName().getString() + " voted ")
                .withStyle(ChatFormatting.YELLOW)
                .append(Component.literal(accept ? "ACCEPT" : "IGNORE")
                        .withStyle(accept ? ChatFormatting.GREEN : ChatFormatting.RED))
                .append(Component.literal("  -  ").withStyle(ChatFormatting.DARK_GRAY))
                .append(voteStatus(server)));
        evaluateVote(server, false);
    }

    // ------------------------------------------------------------------ events from the mod
    /** Called when a player is about to die. Returns false to cancel the death (mercy). */
    public static boolean allowDeath(ServerPlayer p) {
        if (phase != Phase.ACTIVE || !participants.contains(p.getUUID())) return true;
        int used = mercyUsed.getOrDefault(p.getUUID(), 0);
        if (used < NightmareConfig.mercyRevives) {
            mercyUsed.put(p.getUUID(), used + 1);
            p.setHealth(8.0f);
            p.setRemainingFireTicks(0);
            p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 100, 3));
            p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 2));
            p.sendSystemMessage(Component.literal("A saviour's mercy: you refuse to die... once.")
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
            return false;
        }
        fallen.add(p.getUUID());
        return true;
    }

    public static void onJoin(MinecraftServer server, ServerPlayer p) {
        StateStore.Origin o = pending.remove(p.getUUID());
        if (o != null) {
            teleport(server, p, o.x, o.y, o.z, o.yaw, o.pitch);
            persist();
            p.sendSystemMessage(Component.literal("You wake up exactly where you were. Was it a dream?")
                    .withStyle(ChatFormatting.GRAY));
        }
    }

    public static void recover(MinecraftServer server) {
        pending.putAll(StateStore.load());
        if (!pending.isEmpty()) {
            NightmareNightMod.LOGGER.info("{} player(s) will be sent home when they join.", pending.size());
        }
    }

    // ------------------------------------------------------------------ dusk roll
    private static void rollForNight(MinecraftServer server) {
        if (!NightmareConfig.randomEnabled) return;
        ServerLevel overworld = server.overworld();
        long dayTime = overworld.getDayTime();
        long day = dayTime / 24000L;
        long tod = dayTime % 24000L;
        if (tod >= 13000L && tod < 14000L && day != lastRolledDay) {
            lastRolledDay = day;
            if (server.getPlayerCount() > 0 && ThreadLocalRandom.current().nextDouble() < NightmareConfig.nightChance) {
                startVote(server);
            }
        }
    }

    // ------------------------------------------------------------------ voting
    private static int count(MinecraftServer server, boolean accept) {
        int c = 0;
        for (Map.Entry<UUID, Boolean> e : votes.entrySet()) {
            if (server.getPlayerList().getPlayer(e.getKey()) != null && e.getValue() == accept) c++;
        }
        return c;
    }

    private static Component voteStatus(MinecraftServer server) {
        int n = server.getPlayerCount();
        return Component.literal("Accept " + count(server, true) + "/" + n)
                .withStyle(ChatFormatting.GREEN)
                .append(Component.literal("  |  ").withStyle(ChatFormatting.DARK_GRAY))
                .append(Component.literal("Ignore " + count(server, false) + "/" + n)
                        .withStyle(ChatFormatting.RED));
    }

    private static void tickVoting(MinecraftServer server) {
        long now = server.getTickCount();
        if (now % 20 == 0) {
            long secs = Math.max(0, (voteEnd - now) / 20);
            MutableComponent bar = Component.literal("Nightmare vote (" + secs + "s)  ")
                    .withStyle(ChatFormatting.GOLD).append(voteStatus(server));
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                p.connection.send(new ClientboundSetActionBarTextPacket(bar));
            }
        }
        evaluateVote(server, now >= voteEnd);
    }

    private static void evaluateVote(MinecraftServer server, boolean timeUp) {
        if (phase != Phase.VOTING) return;
        int n = Math.max(1, server.getPlayerCount());
        int a = count(server, true);
        int i = count(server, false);

        boolean accept;
        if (a * 2 > n) accept = true;
        else if (i * 2 > n) accept = false;
        else if (a + i >= n || timeUp) accept = a > i;   // ties go to ignore
        else return;

        if (accept) {
            broadcast(server, Component.literal("The vote passed. Nightmare night is ACCEPTED.")
                    .withStyle(ChatFormatting.DARK_RED));
            beginNightmareNight(server, null);
        } else {
            broadcast(server, Component.literal("The nightmare was ignored... this time.")
                    .withStyle(ChatFormatting.GRAY));
            phase = Phase.IDLE;
            votes.clear();
        }
    }

    // ------------------------------------------------------------------ night setup + wheels
    private static void beginNightmareNight(MinecraftServer server, Boolean forceSpecial) {
        ServerLevel level = server.overworld();
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        votes.clear();

        special = forceSpecial != null ? forceSpecial : rnd.nextDouble() < NightmareConfig.specialChance;

        // Full moon: moon phase = (dayTime / 24000) % 8, phase 0 = full moon. Jump to midnight of the next such day.
        long t = level.getDayTime();
        long day = t / 24000L;
        long targetDay = (day % 8 == 0 && (t % 24000L) <= 18000L) ? day : ((day / 8) + 1) * 8;
        lockedTime = targetDay * 24000L + 18000L;
        runCommand(server, "time set " + lockedTime);
        runCommand(server, "weather clear");

        saviourDef = Creatures.SAVIOURS.get(rnd.nextInt(Creatures.SAVIOURS.size()));
        leadDef = special ? null : Creatures.NIGHTMARES.get(rnd.nextInt(Creatures.NIGHTMARES.size()));

        broadcast(server, Component.literal("NIGHTMARE NIGHT HAS BEGUN. The moon is full and nobody can sleep until dawn.")
                .withStyle(ChatFormatting.DARK_RED).withStyle(ChatFormatting.BOLD));
        playAll(server, ModSounds.NIGHTMARE_START, 1.0f, 1.0f);

        List<String> names = new ArrayList<>();
        for (Creatures.Def s : Creatures.SAVIOURS) names.add(s.display());
        wheel = new Wheel("SAVIOUR", names, Creatures.SAVIOURS.indexOf(saviourDef), ChatFormatting.AQUA);
        phase = Phase.WHEEL_SAVIOUR;
    }

    private static void startNightmareWheel(MinecraftServer server) {
        broadcast(server, Component.literal("Your saviour: ").withStyle(ChatFormatting.AQUA)
                .append(Component.literal(saviourDef.display()).withStyle(ChatFormatting.WHITE))
                .append(Component.literal(" - " + saviourDef.lore()).withStyle(ChatFormatting.GRAY)));

        List<String> names = new ArrayList<>();
        for (Creatures.Def n : Creatures.NIGHTMARES) names.add(n.display());
        names.add("ALL NIGHTMARES");
        int result = special ? names.size() - 1 : Creatures.NIGHTMARES.indexOf(leadDef);
        wheel = new Wheel("NIGHTMARE", names, result, ChatFormatting.RED);
        phase = Phase.WHEEL_NIGHTMARE;
    }

    // ------------------------------------------------------------------ the fight
    private static void beginFight(MinecraftServer server) {
        ServerLevel level = server.overworld();
        ThreadLocalRandom rnd = ThreadLocalRandom.current();

        List<ServerPlayer> players = new ArrayList<>();
        for (ServerPlayer p : level.players()) if (!p.isSpectator()) players.add(p);
        if (players.isEmpty()) {
            finish(server, Outcome.ABORT);
            return;
        }

        origins.clear();
        participants.clear();
        fallen.clear();
        mercyUsed.clear();
        for (ServerPlayer p : players) participants.add(p.getUUID());

        // ---- where does the fight happen?
        SpawnFinder.Site site = NightmareConfig.teleportToSite ? SpawnFinder.findEventSite(server, level) : null;
        double cx;
        double cy;
        double cz;
        if (site != null) {
            cx = site.x();
            cy = site.y();
            cz = site.z();
            broadcast(server, Component.literal(site.taiga()
                    ? "The nightmare drags you into a dark spruce grove, far from home..."
                    : "The nightmare drags you into a dark clearing, far from home...")
                    .withStyle(ChatFormatting.DARK_PURPLE));
            for (ServerPlayer p : players) {
                origins.put(p.getUUID(), new StateStore.Origin(p));
                p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false));
            }
            persist();
            int i = 0;
            for (ServerPlayer p : players) {
                double angle = Math.PI * 2 * i++ / players.size();
                double px = cx + Math.cos(angle) * 4.0;
                double pz = cz + Math.sin(angle) * 4.0;
                int py = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(px), (int) Math.floor(pz));
                float yaw = (float) Math.toDegrees(Math.atan2(-(cx - px), cz - pz));
                teleport(server, p, px, py, pz, yaw, 0f);
            }
        } else {
            ServerPlayer anchor = players.get(rnd.nextInt(players.size()));
            cx = anchor.getX();
            cy = anchor.getY();
            cz = anchor.getZ();
            broadcast(server, Component.literal("No grove answered the call - the nightmare comes to you.")
                    .withStyle(ChatFormatting.DARK_PURPLE));
        }

        // ---- saviour
        int[] sp = site != null ? null : SpawnFinder.groundNear(level, cx, cz, 3, 6);
        double sx = sp != null ? sp[0] + 0.5 : cx;
        double sy = sp != null ? sp[1] : cy;
        double sz = sp != null ? sp[2] + 0.5 : cz;
        EventMob sv = Spawner.saviour(level, saviourDef, special, sx, sy, sz);
        saviourId = sv != null ? sv.getUUID() : null;
        saviourReported = false;

        // ---- nightmares, each on its own random safe spot
        nightmareIds.clear();
        if (special) {
            List<Creatures.Def> pool = new ArrayList<>(Creatures.NIGHTMARES);
            Collections.shuffle(pool);
            for (int k = 0; k < 10 && k < pool.size(); k++) spawnNightmare(level, pool.get(k), false, players, cx, cz);
            broadcast(server, Component.literal("SPECIAL WAVE: 10 nightmares vs 1 saviour! "
                    + saviourDef.display() + " and all players are empowered.")
                    .withStyle(ChatFormatting.LIGHT_PURPLE).withStyle(ChatFormatting.BOLD));
            title(server, Component.literal("ALL NIGHTMARES").withStyle(ChatFormatting.DARK_RED).withStyle(ChatFormatting.BOLD),
                    Component.literal("10 nightmares vs 1 saviour - you are empowered!").withStyle(ChatFormatting.LIGHT_PURPLE));
        } else {
            spawnNightmare(level, leadDef, true, players, cx, cz);
            int minions = Math.min(2 + players.size(), 7);
            for (int k = 0; k < minions; k++) {
                spawnNightmare(level, Creatures.NIGHTMARES.get(rnd.nextInt(Creatures.NIGHTMARES.size())),
                        false, players, cx, cz);
            }
            broadcast(server, Component.literal(leadDef.display() + ": ").withStyle(ChatFormatting.GOLD)
                    .append(Component.literal(leadDef.lore()).withStyle(ChatFormatting.GRAY)));
            title(server, Component.literal(leadDef.display()).withStyle(ChatFormatting.DARK_RED).withStyle(ChatFormatting.BOLD),
                    Component.literal("leads the nightmares. " + saviourDef.display() + " stands with you.")
                            .withStyle(ChatFormatting.GRAY));
        }

        phase = Phase.ACTIVE;
        fightEnd = server.getTickCount() + NightmareConfig.fightSeconds * 20L;
        nextGlitch = server.getTickCount() + 20L * 20;
        buffPlayers(level);
        playAll(server, ModSounds.HEARTBEAT, 1.2f, 1.0f);
    }

    private static void spawnNightmare(ServerLevel level, Creatures.Def d, boolean boss,
                                       List<ServerPlayer> players, double cx, double cz) {
        int[] g = SpawnFinder.groundNear(level, cx, cz, 18, 32);
        if (g == null) g = SpawnFinder.groundNear(level, cx, cz, 8, 45);
        if (g == null) return;
        ServerPlayer target = players.get(ThreadLocalRandom.current().nextInt(players.size()));
        EventMob m = Spawner.nightmare(level, d, boss, target, g[0] + 0.5, g[1], g[2] + 0.5);
        if (m != null) nightmareIds.add(m.getUUID());
    }

    private static void tickFight(MinecraftServer server) {
        long now = server.getTickCount();
        ServerLevel level = server.overworld();

        if (now % 100 == 0) {
            runCommand(server, "time set " + lockedTime);   // keep it a full-moon midnight
            buffPlayers(level);
        }

        if (NightmareConfig.glitches && now >= nextGlitch) {
            nextGlitch = now + 20L * (25 + ThreadLocalRandom.current().nextInt(35));
            List<ServerPlayer> online = new ArrayList<>();
            for (UUID id : participants) {
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                if (p != null) online.add(p);
            }
            if (!online.isEmpty()) {
                ServerPlayer victim = online.get(ThreadLocalRandom.current().nextInt(online.size()));
                Glitch.fire(server, victim, origins.get(victim.getUUID()));
            }
        }

        if (now % 20 == 0) {
            nightmareIds.removeIf(id -> {
                Entity e = level.getEntity(id);
                return e == null || !e.isAlive();
            });

            if (!saviourReported && saviourId != null) {
                Entity sv = level.getEntity(saviourId);
                if (sv == null || !sv.isAlive()) {
                    saviourReported = true;
                    broadcast(server, Component.literal("The saviour has fallen! Fight on without them!")
                            .withStyle(ChatFormatting.RED));
                }
            }

            Component bar = Component.literal("☠ Nightmares left: " + nightmareIds.size())
                    .withStyle(ChatFormatting.DARK_RED);
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                p.connection.send(new ClientboundSetActionBarTextPacket(bar));
            }

            if (nightmareIds.isEmpty()) {
                finish(server, Outcome.VICTORY);
            } else if (now >= fightEnd) {
                finish(server, Outcome.RETREAT);
            }
        }
    }

    private static void buffPlayers(ServerLevel level) {
        for (ServerPlayer p : level.players()) {
            p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 400, 0, false, false));
            if (special) {
                p.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 240, 1));
                p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 240, 0));
                p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 240, 0));
                p.addEffect(new MobEffectInstance(MobEffects.SPEED, 240, 0));
                p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 240, 1));
            }
        }
    }

    private static void finish(MinecraftServer server, Outcome outcome) {
        ServerLevel level = server.overworld();
        boolean wasNight = blocksSleep();

        // remove every event creature (nightmares, saviour, summoned shades)
        List<Entity> remove = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (e.getTags().contains(Spawner.TAG)) remove.add(e);
        }
        for (Entity e : remove) e.discard();
        nightmareIds.clear();
        saviourId = null;

        if (wasNight && outcome != Outcome.ABORT) {
            long dawn = (lockedTime / 24000L + 1) * 24000L;
            runCommand(server, "time set " + dawn);
            playAll(server, ModSounds.NIGHTMARE_DAWN, 1.0f, 1.0f);
        }

        if (outcome == Outcome.VICTORY) {
            title(server, Component.literal("DAWN BREAKS").withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.BOLD),
                    Component.literal("The nightmares are gone.").withStyle(ChatFormatting.YELLOW));
            for (UUID id : participants) {
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                if (p == null || fallen.contains(id)) continue;
                p.giveExperienceLevels(special ? 10 : 5);
                ItemStack reward = new ItemStack(special ? Items.TOTEM_OF_UNDYING : Items.DIAMOND, special ? 1 : 2);
                if (!p.getInventory().add(reward)) p.drop(reward, false);
            }
        } else if (outcome == Outcome.RETREAT) {
            title(server, Component.literal("The nightmares fade...").withStyle(ChatFormatting.GRAY),
                    Component.literal("...but they will be back.").withStyle(ChatFormatting.DARK_GRAY));
        } else {
            broadcast(server, Component.literal("Nightmare night was cancelled.").withStyle(ChatFormatting.GRAY));
        }

        // ---- send everybody home (offline players are sent home when they join)
        for (Map.Entry<UUID, StateStore.Origin> en : origins.entrySet()) {
            if (!fallen.contains(en.getKey())) pending.put(en.getKey(), en.getValue());
        }
        origins.clear();
        participants.clear();
        persist();
        Glitch.later(server, outcome == Outcome.ABORT ? 10 : 100, () -> returnPending(server));

        phase = Phase.IDLE;
        wheel = null;
        votes.clear();
    }

    private static void returnPending(MinecraftServer server) {
        List<UUID> done = new ArrayList<>();
        for (Map.Entry<UUID, StateStore.Origin> en : pending.entrySet()) {
            ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
            if (p == null) continue;
            StateStore.Origin o = en.getValue();
            teleport(server, p, o.x, o.y, o.z, o.yaw, o.pitch);
            p.sendSystemMessage(Component.literal("You are back where you started. The grove is silent.")
                    .withStyle(ChatFormatting.GRAY));
            done.add(en.getKey());
        }
        for (UUID id : done) pending.remove(id);
        persist();
    }

    private static void persist() {
        Map<UUID, StateStore.Origin> all = new HashMap<>(pending);
        all.putAll(origins);
        StateStore.save(all);
    }

    // ------------------------------------------------------------------ helpers
    private static void teleport(MinecraftServer server, ServerPlayer p, double x, double y, double z,
                                 float yaw, float pitch) {
        runCommand(server, String.format(Locale.ROOT, "execute in minecraft:overworld run tp %s %.3f %.3f %.3f %.1f %.1f",
                p.getUUID(), x, y, z, yaw, pitch));
    }

    private static MutableComponent button(String label, ChatFormatting color, String command, String hover) {
        return Component.literal(label).withStyle(style -> style
                .withColor(color)
                .withBold(true)
                .withClickEvent(new ClickEvent.RunCommand(command))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal(hover))));
    }

    static void broadcast(MinecraftServer server, Component message) {
        server.getPlayerList().broadcastSystemMessage(message, false);
    }

    private static void title(MinecraftServer server, Component title, Component sub) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
            p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
            p.connection.send(new ClientboundSetTitleTextPacket(title));
        }
    }

    private static void playAll(MinecraftServer server, SoundEvent sound, float vol, float pitch) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.level().playSound(null, p.blockPosition(), sound, SoundSource.MASTER, vol, pitch);
        }
    }

    static void runCommand(MinecraftServer server, String command) {
        server.getCommands().performPrefixedCommand(
                server.createCommandSourceStack().withSuppressedOutput(), command);
    }
}
