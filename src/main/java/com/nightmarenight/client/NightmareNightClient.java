package com.nightmarenight.client;

import com.nightmarenight.Creatures;
import com.nightmarenight.EventMob;
import com.nightmarenight.ModEntities;
import com.nightmarenight.NightmareNightMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;

public class NightmareNightClient implements ClientModInitializer {
    public static ModelLayerLocation layer(String id) {
        return new ModelLayerLocation(Identifier.fromNamespaceAndPath(NightmareNightMod.MOD_ID, id), "main");
    }

    @Override
    public void onInitializeClient() {
        for (Creatures.Def d : Creatures.ALL) {
            EntityModelLayerRegistry.registerModelLayer(layer(d.id()), () -> SpecModel.layer(d.id()));
            EntityType<? extends EventMob> type = ModEntities.TYPES.get(d.id());
            EntityRenderers.register(type, (EntityRendererProvider<EventMob>) ctx -> new CreatureRenderer(ctx, d));
        }
    }
}
