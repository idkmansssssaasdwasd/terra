package com.nightmarenight;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.permissions.Permissions;

public final class NightmareCommands {
    private NightmareCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        // Everyone can vote (also what the chat buttons run).
        dispatcher.register(Commands.literal("nightmareAccept").executes(ctx -> {
            NightmareManager.castVote(ctx.getSource().getServer(), ctx.getSource().getPlayerOrException(), true);
            return 1;
        }));
        dispatcher.register(Commands.literal("nightmareIgnore").executes(ctx -> {
            NightmareManager.castVote(ctx.getSource().getServer(), ctx.getSource().getPlayerOrException(), false);
            return 1;
        }));

        // Admin / test commands.
        dispatcher.register(Commands.literal("nightmare")
                .requires(src -> src.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER))
                .then(Commands.literal("vote").executes(ctx -> {
                    boolean ok = NightmareManager.startVote(ctx.getSource().getServer());
                    return reply(ctx.getSource(), ok, "Vote started.", "A nightmare event is already running.");
                }))
                .then(Commands.literal("start").executes(ctx -> {
                    boolean ok = NightmareManager.forceNight(ctx.getSource().getServer(), false);
                    return reply(ctx.getSource(), ok, "Nightmare night started (normal wave).", "An event is already running.");
                }))
                .then(Commands.literal("special").executes(ctx -> {
                    boolean ok = NightmareManager.forceNight(ctx.getSource().getServer(), true);
                    return reply(ctx.getSource(), ok, "Nightmare night started (SPECIAL wave).", "An event is already running.");
                }))
                .then(Commands.literal("stop").executes(ctx -> {
                    boolean ok = NightmareManager.abort(ctx.getSource().getServer());
                    return reply(ctx.getSource(), ok, "Nightmare night stopped.", "Nothing is running.");
                }))
                .then(Commands.literal("status").executes(ctx -> {
                    String msg = "Phase: " + NightmareManager.status()
                            + " | random nights: " + (NightmareConfig.randomEnabled ? "ON" : "OFF")
                            + " | chance per dusk: " + Math.round(NightmareConfig.nightChance * 100) + "%"
                            + " | special wave chance: " + Math.round(NightmareConfig.specialChance * 100) + "%"
                            + " | grove teleport: " + (NightmareConfig.teleportToSite ? "ON" : "OFF");
                    ctx.getSource().sendSuccess(() -> Component.literal(msg), false);
                    return 1;
                }))
                .then(Commands.literal("random")
                        .then(Commands.argument("on", BoolArgumentType.bool()).executes(ctx -> {
                            NightmareConfig.randomEnabled = BoolArgumentType.getBool(ctx, "on");
                            NightmareConfig.save();
                            return reply(ctx.getSource(), true, "Random nightmare nights: "
                                    + (NightmareConfig.randomEnabled ? "ON" : "OFF"), "");
                        })))
                .then(Commands.literal("chance")
                        .then(Commands.argument("percent", IntegerArgumentType.integer(0, 100)).executes(ctx -> {
                            NightmareConfig.nightChance = IntegerArgumentType.getInteger(ctx, "percent") / 100.0;
                            NightmareConfig.save();
                            return reply(ctx.getSource(), true, "Chance per dusk: "
                                    + Math.round(NightmareConfig.nightChance * 100) + "%", "");
                        })))
                .then(Commands.literal("specialchance")
                        .then(Commands.argument("percent", IntegerArgumentType.integer(0, 100)).executes(ctx -> {
                            NightmareConfig.specialChance = IntegerArgumentType.getInteger(ctx, "percent") / 100.0;
                            NightmareConfig.save();
                            return reply(ctx.getSource(), true, "Special wave chance: "
                                    + Math.round(NightmareConfig.specialChance * 100) + "%", "");
                        })))
                .then(Commands.literal("teleport")
                        .then(Commands.argument("on", BoolArgumentType.bool()).executes(ctx -> {
                            NightmareConfig.teleportToSite = BoolArgumentType.getBool(ctx, "on");
                            NightmareConfig.save();
                            return reply(ctx.getSource(), true, "Teleport to the saviour's grove: "
                                    + (NightmareConfig.teleportToSite ? "ON" : "OFF"), "");
                        })))
                .then(Commands.literal("site").executes(ctx -> {
                    ServerLevel level = ctx.getSource().getServer().overworld();
                    SpawnFinder.Site s = SpawnFinder.findEventSite(ctx.getSource().getServer(), level);
                    if (s == null) {
                        ctx.getSource().sendFailure(Component.literal("No safe site found right now."));
                        return 0;
                    }
                    String msg = "Found a " + (s.taiga() ? "taiga" : "non-taiga") + " site at "
                            + Math.round(s.x()) + " " + Math.round(s.y()) + " " + Math.round(s.z());
                    ctx.getSource().sendSuccess(() -> Component.literal(msg), false);
                    return 1;
                })));
    }

    private static int reply(CommandSourceStack src, boolean ok, String yes, String no) {
        if (ok) {
            src.sendSuccess(() -> Component.literal(yes), true);
            return 1;
        }
        src.sendFailure(Component.literal(no));
        return 0;
    }
}
