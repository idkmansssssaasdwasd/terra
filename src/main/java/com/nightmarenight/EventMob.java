package com.nightmarenight;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.Level;

/** Shared brain for every nightmare and saviour: 3 abilities on cooldowns + custom voice. */
public abstract class EventMob extends PathfinderMob {
    private final int[] cooldowns = new int[3];
    private int castGap = 0;
    private boolean boss = false;

    protected EventMob(EntityType<? extends EventMob> type, Level level) {
        super(type, level);
        Creatures.Def d = Creatures.of(type);
        if (d != null && d.flying()) {
            this.moveControl = new FlyingMoveControl(this, 20, true);
            this.setNoGravity(true);
        }
        for (int i = 0; i < 3; i++) cooldowns[i] = 60 + this.random.nextInt(80);
        this.setPersistenceRequired();
    }

    public Creatures.Def def() {
        return Creatures.of(this.getType());
    }

    public boolean isBoss() { return boss; }
    public void setBoss(boolean boss) { this.boss = boss; }

    @Override
    protected PathNavigation createNavigation(Level level) {
        Creatures.Def d = Creatures.of(this.getType());
        if (d != null && d.flying()) {
            return new FlyingPathNavigation(this, level);
        }
        return super.createNavigation(level);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel serverLevel) || !this.isAlive()) return;
        if (this.tickCount % 10 != 0) return;

        for (int i = 0; i < 3; i++) if (cooldowns[i] > 0) cooldowns[i] -= 10;
        if (castGap > 0) {
            castGap -= 10;
            return;
        }
        Creatures.Def d = def();
        if (d == null) return;
        for (int i = 0; i < 3; i++) {
            if (cooldowns[i] > 0) continue;
            Creatures.Ab ab = d.abilities()[i];
            if (Abilities.tryCast(this, serverLevel, ab)) {
                cooldowns[i] = ab.cooldown() * 20;
                castGap = 30;
                break;
            }
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        Creatures.Def d = def();
        return d == null ? null : ModSounds.voice(d.id()).ambient();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        Creatures.Def d = def();
        return d == null ? null : ModSounds.voice(d.id()).hurt();
    }

    @Override
    protected SoundEvent getDeathSound() {
        Creatures.Def d = def();
        return d == null ? null : ModSounds.voice(d.id()).death();
    }
}
