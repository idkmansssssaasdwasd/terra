package com.nightmarenight;

/** Reusable ability mechanics. Each creature gets three of these with its own name and numbers. */
public enum Effect {
    // single target (min..max distance to the current target)
    LEAP_STRIKE(Trigger.TARGET, 4, 12),
    DASH(Trigger.TARGET, 5, 20),
    SOUL_BOLT(Trigger.TARGET, 3, 22),
    SHADOW_STEP(Trigger.TARGET, 4, 20),
    LIFE_DRAIN(Trigger.TARGET, 0, 10),
    CHAIN_PULL(Trigger.TARGET, 5, 20),
    LIGHTNING(Trigger.TARGET, 0, 24),
    IGNITE(Trigger.TARGET, 0, 18),
    VENOM(Trigger.TARGET, 0, 14),
    CURSE(Trigger.TARGET, 0, 14),
    FREEZE_TOUCH(Trigger.TARGET, 0, 6),
    SUMMON_SHADES(Trigger.TARGET, 0, 30),
    // area around the caster (max = radius, needs a foe inside)
    LEVITATE_LIFT(Trigger.AOE_FOES, 0, 8),
    FEAR_HOWL(Trigger.AOE_FOES, 0, 10),
    BLIND_PULSE(Trigger.AOE_FOES, 0, 12),
    SHOCKWAVE(Trigger.AOE_FOES, 0, 5),
    SPIN_SLASH(Trigger.AOE_FOES, 0, 4),
    SMITE(Trigger.AOE_FOES, 0, 9),
    // self
    ENRAGE(Trigger.SELF_LOW, 0, 0),
    HARDEN(Trigger.SELF_LOW, 0, 0),
    VANISH(Trigger.SELF_COMBAT, 0, 0),
    // support (saviours)
    HEAL_PULSE(Trigger.ALLY_HURT, 0, 14),
    RESCUE(Trigger.RESCUE, 8, 60),
    WARD(Trigger.ALLY_BUFF, 0, 14),
    BATTLE_CRY(Trigger.ALLY_BUFF, 0, 16),
    CLEANSE(Trigger.ALLY_BUFF, 0, 14);

    public enum Trigger { TARGET, AOE_FOES, SELF_LOW, SELF_COMBAT, ALLY_HURT, ALLY_BUFF, RESCUE }

    public final Trigger trigger;
    public final double min;
    public final double max;

    Effect(Trigger trigger, double min, double max) {
        this.trigger = trigger;
        this.min = min;
        this.max = max;
    }
}
