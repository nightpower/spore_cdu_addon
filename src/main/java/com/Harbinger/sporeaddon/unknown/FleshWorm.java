package com.Harbinger.sporeaddon.unknown;

import com.Harbinger.Spore.Sentities.BaseEntities.Infected;
import com.Harbinger.sporeaddon.util.SporeMobs;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.EnumSet;
import java.util.List;

/** Crawls out of a dead mob and hunts everything alive with a long tentacle that shoots out of its maw. */
public class FleshWorm extends Infected {
    /** A strike in ticks: the maw opens, the tentacle flies out, hits, stays for a moment and goes back. */
    public static final int OPEN = 10, HIT = 14, HOLD = 18, END = 28;
    private static final double TENTACLE_RADIUS = 0.35;
    /** Ticks of turning that the client remembers, so that the body follows the head. */
    private static final int TRAIL = 24;

    /** Where the tentacle goes, from the position of the worm. */
    private static final EntityDataAccessor<Vector3f> AIM = SynchedEntityData.defineId(FleshWorm.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Boolean> STRIKING = SynchedEntityData.defineId(FleshWorm.class, EntityDataSerializers.BOOLEAN);
    private static final List<String> DROPS = List.of("spore:mutated_fiber|70|1|3", "spore:mutated_heart|5|1|1");

    private final float[] trail = new float[TRAIL];
    private int strikeTicks;

    public FleshWorm(EntityType<? extends FleshWorm> type, Level level) {
        super(type, level);
        xpReward = 8;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 24)
                .add(Attributes.MOVEMENT_SPEED, 0.24)
                .add(Attributes.ATTACK_DAMAGE, 5)
                .add(Attributes.ARMOR, 2)
                .add(Attributes.FOLLOW_RANGE, 24)
                .add(Attributes.STEP_HEIGHT, 1.1)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new StrikeGoal());
        goalSelector.addGoal(5, new RandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        // Everything alive that is not infected yet, whatever Spore's own lists say
        targetSelector.addGoal(0, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 5, true, false, FleshWorm::isPrey));
        super.registerGoals();
    }

    public static boolean isPrey(LivingEntity entity) {
        return (entity instanceof Player || entity instanceof Mob) && !SporeMobs.isSpore(entity);
    }

    public Vec3 mouth() { return position().add(throat(yBodyRot)); }

    /** The root of the tentacle deep in the throat of the model, from the position of the worm. */
    public Vec3 throat(float bodyYaw) {
        return Vec3.directionFromRotation(0, bodyYaw).scale(0.3 * getScale()).add(0, 0.47 * getScale(), 0);
    }

    public Vec3 aim() { return new Vec3(entityData.get(AIM)); }

    /** 0 when there is no strike. */
    public float strikeTime(float partialTick) { return strikeTicks == 0 ? 0 : strikeTicks + partialTick; }

    /** How far the tentacle is out, from 0 to 1. */
    public static float reachOut(float time) {
        if (time <= OPEN || time >= END) return 0;
        if (time < HIT) return (time - OPEN) / (HIT - OPEN);
        return time < HOLD ? 1 : 1 - (time - HOLD) / (END - HOLD);
    }

    /** Degrees the body lags behind, for a segment that passed here this many ticks later. */
    public float turnedSince(int ticks) { return Mth.wrapDegrees(trail[Math.min(ticks, TRAIL - 1)] - yBodyRot); }

    public boolean isStriking() { return entityData.get(STRIKING); }

    /** Aims at where the target is now. It has a moment to step aside. */
    public void strike(LivingEntity target) {
        Vec3 way = target.getBoundingBox().getCenter().subtract(mouth());
        double reach = UnknownConfig.WORM_REACH.get();
        // Goes through the target up to the full length
        Vec3 end = mouth().add(way.normalize().scale(Math.min(reach, way.length() + 1)));
        entityData.set(AIM, end.subtract(position()).toVector3f());
        entityData.set(STRIKING, true);
        strikeTicks = 0;
        playSound(SoundEvents.SLIME_SQUISH, 1, 0.5F);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            System.arraycopy(trail, 0, trail, 1, TRAIL - 1);
            trail[0] = yBodyRot;
            if (tickCount < 2) java.util.Arrays.fill(trail, yBodyRot);
        }
        if (!isStriking() || !isAlive()) {
            strikeTicks = 0;
            return;
        }
        strikeTicks++;
        if (!(level() instanceof ServerLevel level)) return;
        if (strikeTicks == OPEN) playSound(SoundEvents.FROG_TONGUE, 1.5F, 0.5F);
        if (strikeTicks == HIT) hitAlong(level, mouth(), position().add(aim()));
        if (strikeTicks >= END) entityData.set(STRIKING, false);
    }

    private void hitAlong(ServerLevel level, Vec3 from, Vec3 to) {
        HitResult wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        Vec3 end = wall.getLocation();
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(1), prey -> prey != this && prey.isAlive() && isPrey(prey))) {
            AABB body = victim.getBoundingBox().inflate(TENTACLE_RADIUS);
            // The infection gets into the wound in Spore's own doHurtTarget
            if ((body.contains(from) || body.clip(from, end).isPresent()) && doHurtTarget(victim)) {
                Vec3 pull = from.subtract(victim.position()).normalize().scale(0.5);
                victim.push(pull.x, 0.15, pull.z);
                victim.hurtMarked = true;
            }
        }
    }

    /** Comes close enough for the tentacle and strikes, but does not walk into its prey. */
    private class StrikeGoal extends Goal {
        private int pathDelay, cooldown;

        StrikeGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }

        @Override
        public boolean canUse() { return getTarget() != null && getTarget().isAlive(); }

        @Override
        public boolean requiresUpdateEveryTick() { return true; }

        @Override
        public void stop() { getNavigation().stop(); }

        @Override
        public void tick() {
            LivingEntity target = getTarget();
            if (target == null) return;
            if (isStriking()) {
                getNavigation().stop();
                return;
            }
            getLookControl().setLookAt(target, 30, 30);
            cooldown--;
            double distance = mouth().distanceTo(target.getBoundingBox().getCenter());
            boolean inReach = distance < UnknownConfig.WORM_REACH.get() * 0.8 && hasLineOfSight(target);
            if (inReach) {
                getNavigation().stop();
                // The maw is in front, so the whole body has to turn
                double dx = target.getX() - getX(), dz = target.getZ() - getZ();
                float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90;
                setYRot(Mth.approachDegrees(getYRot(), yaw, 15));
                setYBodyRot(getYRot());
                if (cooldown <= 0 && Mth.degreesDifferenceAbs(getYRot(), yaw) < 20) {
                    strike(target);
                    cooldown = UnknownConfig.WORM_COOLDOWN.get();
                }
            } else if (--pathDelay <= 0) {
                pathDelay = 10;
                getNavigation().moveTo(target, 1.3);
            }
        }
    }

    /** The tentacle reaches far out of the body. */
    @Override
    public AABB getBoundingBoxForCulling() { return super.getBoundingBoxForCulling().inflate(isStriking() ? 10 : 3); }

    @Override
    public List<? extends String> getDropList() { return DROPS; }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(AIM, new Vector3f());
        builder.define(STRIKING, false);
    }

    @Override
    protected SoundEvent getAmbientSound() { return SoundEvents.SILVERFISH_AMBIENT; }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SILVERFISH_HURT; }

    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.SILVERFISH_DEATH; }

    @Override
    public float getVoicePitch() { return 0.4F + random.nextFloat() * 0.1F; }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.SLIME_SQUISH_SMALL, 0.3F, 0.5F); }
}
