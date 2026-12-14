package com.nightmarenight.client;

import com.nightmarenight.Creatures;
import com.nightmarenight.EventMob;
import com.nightmarenight.NightmareNightMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

public class CreatureRenderer extends MobRenderer<EventMob, CreatureRenderState, CreatureModel> {
    private final Identifier texture;

    public CreatureRenderer(EntityRendererProvider.Context context, Creatures.Def def) {
        super(context, new CreatureModel(context.bakeLayer(NightmareNightClient.layer(def.id()))), def.width() * 0.5f);
        this.texture = Identifier.fromNamespaceAndPath(NightmareNightMod.MOD_ID, "textures/entity/" + def.id() + ".png");
    }

    @Override
    public CreatureRenderState createRenderState() {
        return new CreatureRenderState();
    }

    @Override
    public Identifier getTextureLocation(CreatureRenderState state) {
        return texture;
    }
}
