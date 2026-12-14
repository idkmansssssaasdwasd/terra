package com.nightmarenight;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** Fourth-wall breaks: the nightmare talks to the real player, not the character. Also a tiny task scheduler. */
public final class Glitch {
    private Glitch() {}

    private record Task(long at, Runnable run) {}

    private static final List<Task> TASKS = new ArrayList<>();

    public static void later(MinecraftServer server, int ticks, Runnable run) {
        TASKS.add(new Task(server.getTickCount() + ticks, run));
    }

    public static void tick(MinecraftServer server) {
        if (TASKS.isEmpty()) return;
        long now = server.getTickCount();
        List<Task> due = new ArrayList<>();
        for (Task t : TASKS) if (t.at() <= now) due.add(t);
        TASKS.removeAll(due);
        for (Task t : due) t.run().run();
    }

    private static void whisper(ServerPlayer p, String text) {
        p.sendSystemMessage(Component.literal("<???> ").withStyle(ChatFormatting.DARK_GRAY)
                .append(Component.literal(text).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)));
    }

    /** One random glitch aimed at one player. */
    public static void fire(MinecraftServer server, ServerPlayer p, StateStore.Origin home) {
        String name = p.getName().getString();
        switch (ThreadLocalRandom.current().nextInt(9)) {
            case 0 -> {
                if (home != null) {
                    whisper(p, name + "... I can see your bed at " + Math.round(home.x) + ", "
                            + Math.round(home.y) + ", " + Math.round(home.z) + ".");
                } else {
                    whisper(p, name + "... I know where you sleep.");
                }
                p.level().playSound(null, p.blockPosition(), ModSounds.WHISPER, SoundSource.AMBIENT, 1.5f, 1.0f);
            }
            case 1 -> {
                Component left = Component.translatable("multiplayer.player.left", p.getDisplayName())
                        .withStyle(ChatFormatting.YELLOW);
                Component joined = Component.translatable("multiplayer.player.joined", p.getDisplayName())
                        .withStyle(ChatFormatting.YELLOW);
                server.getPlayerList().broadcastSystemMessage(left, false);
                later(server, 60, () -> server.getPlayerList().broadcastSystemMessage(joined, false));
            }
            case 2 -> {
                p.connection.send(new ClientboundSetTitlesAnimationPacket(2, 24, 8));
                p.connection.send(new ClientboundSetSubtitleTextPacket(
                        Component.literal(name).withStyle(ChatFormatting.DARK_RED)));
                p.connection.send(new ClientboundSetTitleTextPacket(
                        Component.literal("#########").withStyle(ChatFormatting.OBFUSCATED, ChatFormatting.RED)));
                p.level().playSound(null, p.blockPosition(), ModSounds.GLITCH, SoundSource.MASTER, 1.0f, 1.0f);
            }
            case 3 -> {
                String time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
                whisper(p, "It is " + time + " where you are. Why are you still awake, " + name + "?");
            }
            case 4 -> p.sendSystemMessage(Component.literal(
                    "[Server] Exception in server tick loop: java.lang.NullPointerException: "
                            + "Cannot invoke \"Player.wake()\" because \"" + name + "\" is null")
                    .withStyle(ChatFormatting.RED));
            case 5 -> server.getPlayerList().broadcastSystemMessage(Component.translatable(
                    "chat.type.advancement.challenge", p.getDisplayName(),
                    Component.literal("[Don't Look Behind You]").withStyle(ChatFormatting.DARK_PURPLE)), false);
            case 6 -> {
                for (int i = 0; i < 4; i++) {
                    final int n = i;
                    later(server, i * 5, () -> p.connection.send(new ClientboundSetActionBarTextPacket(
                            Component.literal(n % 2 == 0 ? "I S E E  Y O U" : "§k#############")
                                    .withStyle(ChatFormatting.DARK_RED))));
                }
                p.level().playSound(null, p.blockPosition(), ModSounds.GLITCH, SoundSource.MASTER, 1.0f, 0.7f);
            }
            case 7 -> {
                Vec3 behind = p.position().subtract(p.getLookAngle().multiply(3, 0, 3));
                p.level().playSound(null, BlockPos.containing(behind.x, behind.y, behind.z),
                        ModSounds.WHISPER, SoundSource.AMBIENT, 2.0f, 0.8f);
                p.sendSystemMessage(Component.literal("Did you hear that?").withStyle(ChatFormatting.DARK_GRAY));
            }
            default -> whisper(p, "There are " + server.getPlayerCount()
                    + " of you and I only need one. I am not in the world, " + name
                    + ". I am in the server.");
        }
    }
}
