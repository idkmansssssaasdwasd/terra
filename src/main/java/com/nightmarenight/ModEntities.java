package com.nightmarenight;

import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** One custom EntityType per creature. These mobs exist only for Nightmare Night. */
public final class ModEntities {
    private ModEntities() {}

    public static final Map<String, EntityType<? extends EventMob>> TYPES = new LinkedHashMap<>();

    private static AttributeSupplier.Builder attributes(Creatures.Def d) {
        boolean saviour = d.kind() == Creatures.Kind.SAVIOUR;
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, d.health())
                .add(Attributes.ATTACK_DAMAGE, d.damage())
                .add(Attributes.ATTACK_KNOCKBACK, 0.6)
                .add(Attributes.MOVEMENT_SPEED, d.speed())
                .add(Attributes.FLYING_SPEED, d.speed() * 1.6)
                .add(Attributes.FOLLOW_RANGE, 96.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, saviour ? 0.6 : 0.3);
    }

    public static void register() {
        for (Creatures.Def d : Creatures.ALL) {
            ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE,
                    Identifier.fromNamespaceAndPath(NightmareNightMod.MOD_ID, d.id()));

            EntityType<? extends EventMob> type;
            if (d.kind() == Creatures.Kind.SAVIOUR) {
                type = EntityType.Builder.<SaviourMob>of(SaviourMob::new, MobCategory.CREATURE)
                        .sized(d.width(), d.height()).clientTrackingRange(10).build(key);
            } else {
                type = EntityType.Builder.<NightmareMob>of(NightmareMob::new, MobCategory.MONSTER)
                        .sized(d.width(), d.height()).clientTrackingRange(10).build(key);
            }
            Registry.register(BuiltInRegistries.ENTITY_TYPE, key, type);
            FabricDefaultAttributeRegistry.register(type, attributes(d));
            Creatures.bind(type, d);
            TYPES.put(d.id(), type);
        }
    }
}
