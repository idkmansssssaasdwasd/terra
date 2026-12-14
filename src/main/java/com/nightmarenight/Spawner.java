package com.nightmarenight;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Creates configured nightmares and saviours in the world. */
final class Spawner {
    static final String TAG = "nightmare_night";

    private Spawner() {}

    private static void mult(EventMob mob, Holder<Attribute> attr, double factor) {
        AttributeInstance inst = mob.getAttribute(attr);
        if (inst != null) inst.setBaseValue(inst.getBaseValue() * factor);
    }

    private static EventMob create(ServerLevel level, Creatures.Def d, double x, double y, double z) {
        EntityType<? extends EventMob> type = ModEntities.TYPES.get(d.id());
        EventMob mob = type.create(level, EntitySpawnReason.EVENT);
        if (mob == null) return null;
        mob.setPos(x, y, z);
        mob.addTag(TAG);
        mob.setPersistenceRequired();
        return mob;
    }

    static EventMob nightmare(ServerLevel level, Creatures.Def d, boolean boss, ServerPlayer target,
                              double x, double y, double z) {
        EventMob mob = create(level, d, x, y, z);
        if (mob == null) return null;

        mob.setCustomName(Component.literal((boss ? "☠ " : "") + d.display())
                .withStyle(boss ? ChatFormatting.GOLD : ChatFormatting.DARK_RED));
        mob.setCustomNameVisible(true);

        mult(mob, Attributes.MAX_HEALTH, boss ? 3.0 : 1.4);
        if (boss) {
            mult(mob, Attributes.SCALE, 1.25);
            mob.setBoss(true);
            mob.setGlowingTag(true);
        }
        mob.setHealth(mob.getMaxHealth());

        level.addFreshEntity(mob);
        if (target != null) mob.setTarget(target);
        return mob;
    }

    static EventMob saviour(ServerLevel level, Creatures.Def d, boolean special, double x, double y, double z) {
        EventMob mob = create(level, d, x, y, z);
        if (mob == null) return null;

        mob.setCustomName(Component.literal("✦ " + d.display() + " ✦").withStyle(ChatFormatting.AQUA));
        mob.setCustomNameVisible(true);
        mob.setGlowingTag(true);

        mult(mob, Attributes.MAX_HEALTH, special ? 3.5 : 1.0);
        mult(mob, Attributes.ATTACK_DAMAGE, special ? 2.2 : 1.0);
        mult(mob, Attributes.MOVEMENT_SPEED, special ? 1.25 : 1.0);
        if (special) mult(mob, Attributes.SCALE, 1.4);
        mob.setHealth(mob.getMaxHealth());

        int ticks = 20 * 60 * 10;
        mob.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, ticks, special ? 3 : 1));
        mob.addEffect(new MobEffectInstance(MobEffects.REGENERATION, ticks, special ? 2 : 0));
        if (special) mob.addEffect(new MobEffectInstance(MobEffects.STRENGTH, ticks, 2));

        level.addFreshEntity(mob);
        return mob;
    }
}
