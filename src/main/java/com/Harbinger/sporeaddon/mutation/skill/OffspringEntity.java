package com.Harbinger.sporeaddon.mutation.skill;

import com.Harbinger.Spore.core.Sblocks;
import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.Mutations;
import com.Harbinger.sporeaddon.util.SporeMobs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.Optional;
import java.util.UUID;

/** A piece of its owner that crawls after them and bites whatever they fight. Falls apart after a while. */
public class OffspringEntity extends PathfinderMob implements OwnableEntity {
    private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.defineId(OffspringEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final double GUARD_RANGE = 10, LOST = 20;
    /** How long a hit by or on the owner counts. */
    private static final int GRUDGE = 100;

    /** The player who tore it off, as long as they are around. */
    @Nullable
    private ServerPlayer owner;
    private int left = 1200;

    public OffspringEntity(EntityType<? extends OffspringEntity> type, Level level) {
        super(type, level);
        xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 16)
                .add(Attributes.MOVEMENT_SPEED, 0.34)
                .add(Attributes.ATTACK_DAMAGE, 4)
                .add(Attributes.STEP_HEIGHT, 1)
                .add(Attributes.FOLLOW_RANGE, 24);
    }

    void born(ServerPlayer player, int level) {
        owner = player;
        entityData.set(OWNER, Optional.of(player.getUUID()));
        left = SkillConfig.OFFSPRING_TIME.get();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(SkillConfig.grow(SkillConfig.OFFSPRING_HEALTH, SkillConfig.OFFSPRING_HEALTH_PER_LEVEL, level));
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(SkillConfig.grow(SkillConfig.OFFSPRING_DAMAGE, SkillConfig.OFFSPRING_DAMAGE_PER_LEVEL, level));
        setHealth(getMaxHealth());
    }

    @Override
    @Nullable
    public UUID getOwnerUUID() { return entityData.get(OWNER).orElse(null); }

    @Override
    @Nullable
    public LivingEntity getOwner() {
        UUID id = getOwnerUUID();
        if (id == null) return null;
        return owner != null && !owner.isRemoved() && owner.level() == level() ? owner : level().getPlayerByUUID(id);
    }

    public boolean isOwnedBy(Player player) { return player.getUUID().equals(getOwnerUUID()); }

    /** Ticks until it falls apart. */
    public int timeLeft() { return left; }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new FollowGoal(true));
        goalSelector.addGoal(2, new LeapAtTargetGoal(this, 0.35F));
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.25, true));
        goalSelector.addGoal(4, new FollowGoal(false));
        goalSelector.addGoal(5, new RandomLookAroundGoal(this));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        LivingEntity master = getOwner();
        boolean kept = master instanceof ServerPlayer player && player.isAlive() && !player.isSpectator() && Mutations.has(player, Mutation.OFFSPRING);
        if (--left <= 0 || !kept) {
            fallApart();
            return;
        }
        if (tickCount % 10 == 0) setTarget(pickTarget(master));
    }

    @Nullable
    private LivingEntity pickTarget(LivingEntity master) {
        LivingEntity hit = master.getLastHurtMob();
        if (hit != null && master.tickCount - master.getLastHurtMobTimestamp() < GRUDGE && mayFight(hit)) return hit;
        LivingEntity enemy = master.getLastHurtByMob();
        if (enemy != null && master.tickCount - master.getLastHurtByMobTimestamp() < GRUDGE && mayFight(enemy)) return enemy;
        LivingEntity own = getLastHurtByMob();
        if (own != null && mayFight(own)) return own;
        LivingEntity now = getTarget();
        if (now != null && mayFight(now) && now.distanceToSqr(master) < LOST * LOST) return now;
        return level().getEntitiesOfClass(Mob.class, master.getBoundingBox().inflate(GUARD_RANGE, 5, GUARD_RANGE),
                        mob -> isDanger(mob, master) && mayFight(mob) && getSensing().hasLineOfSight(mob))
                .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
    }

    /** What it attacks without being told. Creepers would only blow up next to the owner. */
    static boolean isDanger(Mob mob, LivingEntity master) {
        if (mob.getTarget() == master) return true;
        if (mob instanceof Creeper || mob instanceof NeutralMob neutral && !neutral.isAngry()) return false;
        return mob instanceof Enemy || SporeMobs.isSpore(mob);
    }

    private boolean mayFight(LivingEntity target) {
        return target != this && target instanceof Mob && target.isAlive() && target.level() == level() && !target.isInvulnerable() && !Mandara.isFlowered(target)
                && !(target instanceof OwnableEntity pet && pet.getOwnerUUID() != null);
    }

    @Override
    public boolean canAttack(LivingEntity target) { return mayFight(target) && super.canAttack(target); }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // A sweep of the owner goes past it
        if (source.getEntity() instanceof Player player && isOwnedBy(player) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        return super.hurt(source, amount);
    }

    private void fallApart() {
        if (level() instanceof ServerLevel level) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Sblocks.BIOMASS_BLOCK.get().defaultBlockState()),
                    getX(), getY(0.5), getZ(), 20, 0.25, 0.15, 0.25, 0.05);
        }
        playSound(SoundEvents.SLIME_BLOCK_BREAK, 0.8F, 0.6F);
        discard();
    }

    /** The infection has nothing to gain from flesh that is its own. */
    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return !BuiltInRegistries.MOB_EFFECT.getKey(effect.getEffect().value()).getNamespace().equals("spore") && super.canBeAffected(effect);
    }

    @Override
    protected boolean shouldDropLoot() { return false; }

    @Override
    public boolean shouldDropExperience() { return false; }

    @Override
    public boolean removeWhenFarAway(double distance) { return false; }

    @Override
    public boolean canBeLeashed() { return false; }

    @Override
    protected SoundEvent getAmbientSound() { return SoundEvents.SLIME_SQUISH_SMALL; }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SLIME_HURT_SMALL; }

    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.SLIME_DEATH_SMALL; }

    @Override
    public float getVoicePitch() { return 0.55F + random.nextFloat() * 0.1F; }

    @Override
    protected float getSoundVolume() { return 0.5F; }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.SLIME_SQUISH_SMALL, 0.15F, 0.6F); }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(OWNER, Optional.empty());
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (getOwnerUUID() != null) tag.putUUID("owner", getOwnerUUID());
        tag.putInt("left", left);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(OWNER, tag.hasUUID("owner") ? Optional.of(tag.getUUID("owner")) : Optional.empty());
        left = tag.getInt("left");
    }

    /** Back to the owner: at any time when it got lost, otherwise only without a target. */
    private class FollowGoal extends Goal {
        private final boolean lost;
        private int nextPath;

        FollowGoal(boolean lost) {
            this.lost = lost;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        private double distance() {
            Entity master = getOwner();
            return master == null ? 0 : distanceTo(master);
        }

        @Override
        public boolean canUse() { return lost ? distance() > LOST : getTarget() == null && distance() > 5; }

        @Override
        public boolean canContinueToUse() { return lost ? distance() > 8 : getTarget() == null && distance() > 2.5; }

        @Override
        public void start() { nextPath = 0; }

        @Override
        public void stop() { getNavigation().stop(); }

        @Override
        public void tick() {
            Entity master = getOwner();
            if (master == null || --nextPath > 0) return;
            nextPath = adjustedTickDelay(10);
            getLookControl().setLookAt(master);
            if (distance() > LOST && jumpTo(master)) return;
            getNavigation().moveTo(master, 1.2);
        }

        private boolean jumpTo(Entity master) {
            if (!master.onGround()) return false;
            for (int i = 0; i < 10; i++) {
                double x = master.getX() + random.nextInt(-3, 4), z = master.getZ() + random.nextInt(-3, 4);
                BlockPos below = BlockPos.containing(x, master.getY() - 0.5, z);
                if (!level().getBlockState(below).isFaceSturdy(level(), below, net.minecraft.core.Direction.UP)
                        || !level().noCollision(OffspringEntity.this, getBoundingBox().move(x - getX(), master.getY() - getY(), z - getZ()))) continue;
                moveTo(x, master.getY(), z, getYRot(), getXRot());
                getNavigation().stop();
                setTarget(null);
                return true;
            }
            return false;
        }
    }
}
