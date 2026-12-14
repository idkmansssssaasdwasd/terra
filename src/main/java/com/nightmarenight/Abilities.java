package com.nightmarenight;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** The mechanics behind every ability. All creatures share these building blocks. */
public final class Abilities {
    private Abilities() {}

    private static final List<Holder<MobEffect>> HARMFUL = List.of(
            MobEffects.POISON, MobEffects.WITHER, MobEffects.NAUSEA, MobEffects.BLINDNESS,
            MobEffects.DARKNESS, MobEffects.SLOWNESS, MobEffects.WEAKNESS,
            MobEffects.LEVITATION, MobEffects.HUNGER);

    // ------------------------------------------------------------------ entry point
    public static boolean tryCast(EventMob m, ServerLevel level, Creatures.Ab ab) {
        Effect e = ab.effect();
        double power = ab.power() * (m.isBoss() ? 1.3 : 1.0);
        LivingEntity target = m.getTarget();
        boolean hasTarget = target != null && target.isAlive();

        switch (e.trigger) {
            case TARGET -> {
                if (!hasTarget) return false;
                double dist = m.distanceTo(target);
                if (dist < e.min || dist > e.max) return false;
            }
            case AOE_FOES -> {
                if (foes(m, level, e.max).isEmpty()) return false;
            }
            case SELF_LOW -> {
                if (!hasTarget || m.getHealth() > m.getMaxHealth() * 0.6f) return false;
            }
            case SELF_COMBAT, ALLY_BUFF -> {
                if (!hasTarget) return false;
                if (e.trigger == Effect.Trigger.ALLY_BUFF && allies(m, level, e.max).isEmpty()) return false;
            }
            case ALLY_HURT -> {
                boolean any = false;
                for (LivingEntity a : allies(m, level, e.max)) {
                    if (a.getHealth() < a.getMaxHealth() * 0.75f) { any = true; break; }
                }
                if (!any) return false;
            }
            case RESCUE -> {
                if (rescueTarget(m, level) == null) return false;
            }
        }

        announce(m, level, ab);
        apply(e, m, level, target, power);
        return true;
    }

    // ------------------------------------------------------------------ the effects
    private static void apply(Effect e, EventMob m, ServerLevel level, LivingEntity target, double power) {
        switch (e) {
            case LEAP_STRIKE -> {
                Vec3 d = flat(m, target);
                m.setDeltaMovement(m.getDeltaMovement().add(d.x * power, 0.55, d.z * power));
            }
            case DASH -> {
                Vec3 d = (m.def() != null && m.def().flying()) ? full(m, target) : flat(m, target);
                m.setDeltaMovement(m.getDeltaMovement().add(d.x * power, 0.15 + d.y * power * 0.5, d.z * power));
            }
            case SOUL_BOLT -> {
                line(level, m.getEyePosition(), target.getEyePosition(), ParticleTypes.SOUL_FIRE_FLAME);
                hurt(level, m, target, power);
            }
            case SHADOW_STEP -> {
                puff(level, m, ParticleTypes.LARGE_SMOKE);
                Vec3 look = target.getLookAngle();
                m.setPos(target.getX() - look.x * 2.0, target.getY(), target.getZ() - look.z * 2.0);
                m.getNavigation().stop();
                m.setDeltaMovement(Vec3.ZERO);
                puff(level, m, ParticleTypes.LARGE_SMOKE);
            }
            case LIFE_DRAIN -> {
                hurt(level, m, target, power);
                m.heal((float) (power * 0.8));
                line(level, target.getEyePosition(), m.getEyePosition(), ParticleTypes.HEART);
            }
            case CHAIN_PULL -> {
                kb(target, m.getX() - target.getX(), m.getZ() - target.getZ(), 1.4, 0.3);
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20, 1));
                line(level, m.getEyePosition(), target.getEyePosition(), ParticleTypes.SMOKE);
            }
            case LIGHTNING -> strike(level, target);
            case IGNITE -> {
                target.setRemainingFireTicks(120);
                hurt(level, m, target, power);
                puff(level, target, ParticleTypes.FLAME);
            }
            case VENOM -> target.addEffect(new MobEffectInstance(MobEffects.POISON, 140, 1));
            case CURSE -> {
                target.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 0));
                target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 140, 1));
                puff(level, target, ParticleTypes.SOUL_FIRE_FLAME);
            }
            case FREEZE_TOUCH -> {
                target.setTicksFrozen(240);
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 2));
                hurt(level, m, target, power);
                puff(level, target, ParticleTypes.SNOWFLAKE);
            }
            case SUMMON_SHADES -> summonShades(level, m, target, (int) Math.max(1, Math.round(power)));
            case LEVITATE_LIFT -> {
                for (LivingEntity f : foes(m, level, e.max)) {
                    f.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 25, 1));
                }
            }
            case FEAR_HOWL -> {
                for (LivingEntity f : foes(m, level, e.max)) {
                    f.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 120, 0));
                    f.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1));
                    kb(f, f.getX() - m.getX(), f.getZ() - m.getZ(), 0.9, 0.25);
                }
                puff(level, m, ParticleTypes.POOF);
            }
            case BLIND_PULSE -> {
                for (LivingEntity f : foes(m, level, e.max)) {
                    f.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 140, 0));
                    f.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 50, 0));
                }
                puff(level, m, ParticleTypes.LARGE_SMOKE);
            }
            case SHOCKWAVE -> {
                for (LivingEntity f : foes(m, level, e.max + 1)) {
                    hurt(level, m, f, power);
                    kb(f, f.getX() - m.getX(), f.getZ() - m.getZ(), 1.2, 0.5);
                }
                puff(level, m, ParticleTypes.EXPLOSION);
            }
            case SPIN_SLASH -> {
                for (LivingEntity f : foes(m, level, e.max)) {
                    hurt(level, m, f, power);
                    kb(f, f.getX() - m.getX(), f.getZ() - m.getZ(), 0.5, 0.15);
                }
                puff(level, m, ParticleTypes.SWEEP_ATTACK);
            }
            case SMITE -> {
                for (LivingEntity f : foes(m, level, e.max)) {
                    hurt(level, m, f, power);
                    f.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0));
                    f.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1));
                    puff(level, f, ParticleTypes.END_ROD);
                }
            }
            case ENRAGE -> {
                m.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 160, 1));
                m.addEffect(new MobEffectInstance(MobEffects.SPEED, 160, 1));
                m.heal(m.getMaxHealth() * 0.1f);
                puff(level, m, ParticleTypes.FLAME);
            }
            case HARDEN -> {
                m.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 160, 2));
                m.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 160, 3));
                puff(level, m, ParticleTypes.END_ROD);
            }
            case VANISH -> {
                m.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 80, 0));
                m.addEffect(new MobEffectInstance(MobEffects.SPEED, 80, 2));
                puff(level, m, ParticleTypes.SMOKE);
            }
            case HEAL_PULSE -> {
                for (LivingEntity a : allies(m, level, e.max)) {
                    a.heal((float) power);
                    a.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0));
                    puff(level, a, ParticleTypes.HEART);
                }
            }
            case WARD -> {
                for (LivingEntity a : allies(m, level, e.max)) {
                    a.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 300, 1));
                    a.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 200, 0));
                    puff(level, a, ParticleTypes.END_ROD);
                }
            }
            case BATTLE_CRY -> {
                for (LivingEntity a : allies(m, level, e.max)) {
                    a.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 200, 0));
                    a.addEffect(new MobEffectInstance(MobEffects.SPEED, 200, 0));
                }
                puff(level, m, ParticleTypes.END_ROD);
            }
            case CLEANSE -> {
                for (LivingEntity a : allies(m, level, e.max)) {
                    for (Holder<MobEffect> bad : HARMFUL) a.removeEffect(bad);
                    a.setTicksFrozen(0);
                    a.setRemainingFireTicks(0);
                    a.heal(2.0f);
                    puff(level, a, ParticleTypes.END_ROD);
                }
            }
            case RESCUE -> {
                ServerPlayer p = rescueTarget(m, level);
                if (p != null) {
                    puff(level, m, ParticleTypes.END_ROD);
                    m.setPos(p.getX() + 1.5, p.getY(), p.getZ() + 1.5);
                    m.getNavigation().stop();
                    p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 100, 2));
                    p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
                    puff(level, m, ParticleTypes.END_ROD);
                }
            }
        }
    }

    // ------------------------------------------------------------------ targeting helpers
    private static boolean isSaviour(EventMob m) {
        return m.def() != null && m.def().kind() == Creatures.Kind.SAVIOUR;
    }

    /** Things this creature wants to hurt. */
    static List<LivingEntity> foes(EventMob m, ServerLevel level, double radius) {
        List<LivingEntity> out = new ArrayList<>();
        if (isSaviour(m)) {
            for (NightmareMob n : level.getEntitiesOfClass(NightmareMob.class, m.getBoundingBox().inflate(radius))) {
                if (n.isAlive() && n.distanceTo(m) <= radius) out.add(n);
            }
        } else {
            for (ServerPlayer p : level.players()) {
                if (p.isAlive() && !p.isSpectator() && p.distanceTo(m) <= radius) out.add(p);
            }
            for (SaviourMob s : level.getEntitiesOfClass(SaviourMob.class, m.getBoundingBox().inflate(radius))) {
                if (s.isAlive() && s.distanceTo(m) <= radius) out.add(s);
            }
        }
        return out;
    }

    /** Things this creature wants to help (always includes itself). */
    static List<LivingEntity> allies(EventMob m, ServerLevel level, double radius) {
        List<LivingEntity> out = new ArrayList<>();
        out.add(m);
        if (isSaviour(m)) {
            for (ServerPlayer p : level.players()) {
                if (p.isAlive() && !p.isSpectator() && p.distanceTo(m) <= radius) out.add(p);
            }
            for (SaviourMob s : level.getEntitiesOfClass(SaviourMob.class, m.getBoundingBox().inflate(radius))) {
                if (s != m && s.isAlive()) out.add(s);
            }
        } else {
            for (NightmareMob n : level.getEntitiesOfClass(NightmareMob.class, m.getBoundingBox().inflate(radius))) {
                if (n != m && n.isAlive()) out.add(n);
            }
        }
        return out;
    }

    private static ServerPlayer rescueTarget(EventMob m, ServerLevel level) {
        ServerPlayer best = null;
        float bestRatio = 0.55f;
        for (ServerPlayer p : level.players()) {
            if (!p.isAlive() || p.isSpectator()) continue;
            double d = p.distanceTo(m);
            if (d < Effect.RESCUE.min || d > Effect.RESCUE.max) continue;
            float ratio = p.getHealth() / p.getMaxHealth();
            if (ratio < bestRatio) {
                bestRatio = ratio;
                best = p;
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ small utilities
    private static Vec3 flat(Entity from, Entity to) {
        Vec3 d = to.position().subtract(from.position());
        Vec3 f = new Vec3(d.x, 0, d.z);
        return f.lengthSqr() < 1.0E-6 ? Vec3.ZERO : f.normalize();
    }

    private static Vec3 full(Entity from, Entity to) {
        Vec3 d = to.position().add(0, to.getBbHeight() * 0.5, 0).subtract(from.position());
        return d.lengthSqr() < 1.0E-6 ? Vec3.ZERO : d.normalize();
    }

    /** Knockback that is also pushed to the client so players actually feel it. */
    private static void kb(LivingEntity e, double dx, double dz, double strength, double up) {
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 1.0E-4) { dx = 0; dz = 1; len = 1; }
        e.setDeltaMovement(e.getDeltaMovement().add(dx / len * strength, up, dz / len * strength));
        if (e instanceof ServerPlayer sp) sp.connection.send(new ClientboundSetEntityMotionPacket(sp));
    }

    private static void hurt(ServerLevel level, EventMob src, LivingEntity victim, double amount) {
        victim.hurtServer(level, level.damageSources().mobAttack(src), (float) amount);
    }

    private static void strike(ServerLevel level, LivingEntity at) {
        Entity bolt = EntityType.LIGHTNING_BOLT.create(level, EntitySpawnReason.EVENT);
        if (bolt != null) {
            bolt.setPos(at.getX(), at.getY(), at.getZ());
            level.addFreshEntity(bolt);
        }
    }

    private static void summonShades(ServerLevel level, EventMob m, LivingEntity target, int count) {
        int alive = 0;
        for (NightmareMob n : level.getEntitiesOfClass(NightmareMob.class, m.getBoundingBox().inflate(40))) {
            if (n.def() != null && n.def().kind() == Creatures.Kind.MINION) alive++;
        }
        for (int i = 0; i < count && alive < 8; i++, alive++) {
            EventMob shade = ModEntities.TYPES.get("shade").create(level, EntitySpawnReason.EVENT);
            if (shade == null) continue;
            double a = Math.random() * Math.PI * 2;
            shade.setPos(m.getX() + Math.cos(a) * 2.5, m.getY(), m.getZ() + Math.sin(a) * 2.5);
            shade.addTag(Spawner.TAG);
            level.addFreshEntity(shade);
            if (target != null) shade.setTarget(target);
        }
        puff(level, m, ParticleTypes.SOUL_FIRE_FLAME);
    }

    private static void line(ServerLevel level, Vec3 from, Vec3 to, ParticleOptions particle) {
        int steps = Math.max(2, (int) (from.distanceTo(to) * 2));
        for (int i = 0; i <= steps; i++) {
            Vec3 p = from.lerp(to, i / (double) steps);
            level.sendParticles(particle, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
    }

    private static void puff(ServerLevel level, Entity e, ParticleOptions particle) {
        level.sendParticles(particle, e.getX(), e.getY() + e.getBbHeight() * 0.5, e.getZ(),
                12, e.getBbWidth() * 0.4, e.getBbHeight() * 0.3, e.getBbWidth() * 0.4, 0.02);
    }

    private static void announce(EventMob m, ServerLevel level, Creatures.Ab ab) {
        Creatures.Def d = m.def();
        if (d == null) return;
        SoundSource src = d.kind() == Creatures.Kind.SAVIOUR ? SoundSource.NEUTRAL : SoundSource.HOSTILE;
        level.playSound(null, m.blockPosition(), ModSounds.voice(d.id()).cast(), src, 1.5f, 1.0f);
        if (d.kind() == Creatures.Kind.MINION) return;
        Component msg = Component.literal(d.display() + " - " + ab.name() + "!")
                .withStyle(d.kind() == Creatures.Kind.SAVIOUR ? ChatFormatting.AQUA : ChatFormatting.RED);
        for (ServerPlayer p : level.players()) {
            if (p.distanceTo(m) <= 40) p.connection.send(new ClientboundSetActionBarTextPacket(msg));
        }
    }
}
