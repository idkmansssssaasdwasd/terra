package com.nightmarenight;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class NightmareNightMod implements ModInitializer {
    public static final String MOD_ID = "nightmarenight";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        NightmareConfig.load();
        ModSounds.register();
        ModEntities.register();

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                NightmareCommands.register(dispatcher));

        ServerTickEvents.END_SERVER_TICK.register(NightmareManager::tick);
        ServerLifecycleEvents.SERVER_STARTED.register(NightmareManager::recover);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                NightmareManager.onJoin(server, handler.getPlayer()));

        // One "mercy" per player: the first killing blow during an event is refused.
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) ->
                !(entity instanceof ServerPlayer sp) || NightmareManager.allowDeath(sp));

        // Nightmare night is unskippable: nobody can sleep while it is running.
        EntitySleepEvents.ALLOW_SLEEPING.register((player, sleepingPos) -> {
            if (NightmareManager.blocksSleep()) {
                return new Player.BedSleepingProblem(
                        Component.literal("Nightmare night is unskippable - you cannot sleep.")
                                .withStyle(ChatFormatting.DARK_RED));
            }
            return null;
        });

        LOGGER.info("Nightmare Night loaded with {} creatures.", Creatures.ALL.size());
    }
}
