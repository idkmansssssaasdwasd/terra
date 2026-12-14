package com.nightmarenight;

import java.util.EnumSet;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Friendly event creature: hunts nightmares and stays close to the players. */
public class SaviourMob extends EventMob {
    public SaviourMob(EntityType<? extends SaviourMob> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        Creatures.Def d = Creatures.of(this.getType());
        boolean flying = d != null && d.flying();
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.2, true));
        this.goalSelector.addGoal(3, new FollowPlayersGoal(this, 1.1, 10.0));
        if (flying) {
            this.goalSelector.addGoal(5, new WaterAvoidingRandomFlyingGoal(this, 1.0));
        } else {
            this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        }
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0f));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, NightmareMob.class, false));
    }

    /** Walks back toward the nearest player whenever it drifts too far away. */
    private static final class FollowPlayersGoal extends Goal {
        private final PathfinderMob mob;
        private final double speed;
        private final double far;
        private Player target;

        FollowPlayersGoal(PathfinderMob mob, double speed, double far) {
            this.mob = mob;
            this.speed = speed;
            this.far = far;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (mob.getTarget() != null) return false;
            target = mob.level().getNearestPlayer(mob, 96.0);
            return target != null && mob.distanceTo(target) > far;
        }

        @Override
        public boolean canContinueToUse() {
            return target != null && target.isAlive() && mob.getTarget() == null
                    && mob.distanceTo(target) > far * 0.5;
        }

        @Override
        public void start() {
            mob.getNavigation().moveTo(target, speed);
        }

        @Override
        public void tick() {
            if (mob.tickCount % 20 == 0) mob.getNavigation().moveTo(target, speed);
        }

        @Override
        public void stop() {
            mob.getNavigation().stop();
            target = null;
        }
    }
}
