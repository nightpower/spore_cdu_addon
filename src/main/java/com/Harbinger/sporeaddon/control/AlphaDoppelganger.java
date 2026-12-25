package com.Harbinger.sporeaddon.control;

import com.Harbinger.sporeaddon.AddonConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;

/** Born when a player's overload reaches 100%. Hunts them for a few minutes, then takes root and becomes a nest. */
public class AlphaDoppelganger extends PlayerCopyMob {
    private static final EntityDataAccessor<Boolean> ROOTED =
            SynchedEntityData.defineId(AlphaDoppelganger.class, EntityDataSerializers.BOOLEAN);
    private static final int SECOND = 20;
    private static final int CATCH_UP_COOLDOWN = 5 * SECOND;
    private static final double CATCH_UP_MIN = 10, CATCH_UP_MAX = 18;

    private final ServerBossEvent bossBar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
    private final ChunkHold chunkHold = new ChunkHold(this);
    private int huntTicks;
    private int rootTicks;
    /** 0 to 1, how far the player's mutations were developed. The nest inherits it. */
    private float power;

    private int catchUpCooldown;
    private int stuckTicks;
    private double closest = Double.MAX_VALUE;

    public AlphaDoppelganger(EntityType<? extends AlphaDoppelganger> type, Level level) {
        super(type, level);
        xpReward = 100;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 250)
                .add(Attributes.ATTACK_DAMAGE, 8)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.FOLLOW_RANGE, 48)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                .add(Attributes.STEP_HEIGHT, 1);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new PursuitGoal(this));
    }

    void setPower(float value) {
        power = Mth.clamp(value, 0, 1);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(
                Mth.lerp(power, AddonConfig.DOPPELGANGER_HEALTH_MIN.get(), AddonConfig.DOPPELGANGER_HEALTH_MAX.get()));
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(
                Mth.lerp(power, AddonConfig.DOPPELGANGER_DAMAGE_MIN.get(), AddonConfig.DOPPELGANGER_DAMAGE_MAX.get()));
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(AddonConfig.DOPPELGANGER_SPEED.get());
        setHealth(getMaxHealth());
    }

    public float power() { return power; }

    void holdChunk() { chunkHold.update(); }

    public boolean isRooted() { return entityData.get(ROOTED); }

    @Override
    protected boolean isImmobile() { return super.isImmobile() || isRooted(); }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level) || !isAlive()) return;
        holdChunk();
        if (tickCount % 5 == 0) updateBossBar();
        if (isRooted()) {
            tickRooted(level);
            return;
        }
        ServerPlayer owner = owner();
        // Nobody loses a base while they are offline: the hunt waits for them
        if (owner == null) return;
        if (++huntTicks >= AddonConfig.HUNT_SECONDS.get() * SECOND) root();
        else if (owner.isAlive()) keepUp(level, owner);
    }

    private void updateBossBar() {
        bossBar.setName(isRooted() ? Component.translatable("bossbar.sporeaddon.doppelganger.rooted", getDisplayName()) : getDisplayName());
        bossBar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
    }

    /** Distance, dimensions and walls it may not break do not save the player. */
    private void keepUp(ServerLevel level, ServerPlayer owner) {
        if (catchUpCooldown > 0) {
            catchUpCooldown--;
            return;
        }
        boolean away = owner.level() != level;
        double distance = away ? Double.MAX_VALUE : distanceTo(owner);
        boolean fighting = !away && isWithinMeleeAttackRange(owner) && getSensing().hasLineOfSight(owner);
        if (distance < closest - 0.5 || fighting) {
            closest = distance;
            stuckTicks = 0;
        } else {
            stuckTicks++;
        }
        boolean stuck = stuckTicks >= AddonConfig.STUCK_SECONDS.get() * SECOND;
        if (away || stuck || distance > AddonConfig.CATCH_UP_DISTANCE.get()) catchUp(owner, stuck);
    }

    /** Appears near the player. After a change of dimension this instance is gone and a copy goes on with the hunt. */
    private void catchUp(ServerPlayer owner, boolean close) {
        catchUpCooldown = CATCH_UP_COOLDOWN;
        stuckTicks = 0;
        closest = Double.MAX_VALUE;
        ServerLevel target = owner.serverLevel();
        Vec3 spot = close ? null : SpawnSpots.near(target, getType(), owner.position(), CATCH_UP_MIN, CATCH_UP_MAX, 8);
        if (spot == null) spot = SpawnSpots.near(target, getType(), owner.position(), 1.5, 5, 4);
        if (spot == null) spot = owner.position();
        getNavigation().stop();
        playSound(SoundEvents.CHORUS_FRUIT_TELEPORT, 1, 0.5F);
        if (target == level()) {
            teleportTo(spot.x, spot.y, spot.z);
        } else {
            chunkHold.release();
            changeDimension(new DimensionTransition(target, spot, Vec3.ZERO, getYRot(), getXRot(), DimensionTransition.DO_NOTHING));
        }
    }

    /** Stops the hunt: from here it grows into a nest, unless it is killed first or nests are not allowed. */
    public void root() {
        if (isRooted() || !(level() instanceof ServerLevel level)) return;
        if (!AddonConfig.NEST_ENABLED.get()
                || ControlData.get(level.getServer()).nestCount() >= AddonConfig.NEST_LIMIT.get()) {
            wither();
            return;
        }
        entityData.set(ROOTED, true);
        rootTicks = 0;
        getNavigation().stop();
        playSound(SoundEvents.WARDEN_DIG, 3, 0.7F);
        LossOfControl.announce(level, position(), Component.translatable("message.sporeaddon.doppelganger.rooted",
                getDisplayName(), getBlockX(), getBlockY(), getBlockZ(), AddonConfig.ROOT_SECONDS.get()).withStyle(ChatFormatting.DARK_RED));
    }

    private void tickRooted(ServerLevel level) {
        if (++rootTicks >= AddonConfig.ROOT_SECONDS.get() * SECOND) {
            SuperNestHeart.grow(level, blockPosition(), power);
            discard();
            return;
        }
        BlockState ground = level.getBlockState(getOnPos());
        if (rootTicks % 5 == 0 && !ground.isAir()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), getX(), getY() + 0.1, getZ(), 12, 0.8, 0.1, 0.8, 0.1);
        }
        if (rootTicks % 40 == 0) playSound(SoundEvents.WARDEN_HEARTBEAT, 2, 0.6F);
    }

    /** Disappears without a nest. */
    public void wither() {
        if (level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.SQUID_INK, getX(), getY(0.5), getZ(), 60, 0.4, 0.8, 0.4, 0.05);
        }
        discard();
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel level && dead) {
            LossOfControl.announce(level, position(), Component.translatable("message.sporeaddon.doppelganger.killed", getDisplayName())
                    .withStyle(ChatFormatting.GREEN));
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && level() instanceof ServerLevel level) {
            chunkHold.release();
            ControlData.get(level.getServer()).removeHunt(getUUID());
        }
        super.remove(reason);
    }

    /** Climbs like a spider when the player is above it. */
    @Override
    public boolean onClimbable() {
        if (super.onClimbable()) return true;
        if (level().isClientSide || !horizontalCollision || isRooted()) return false;
        ServerPlayer owner = owner();
        return owner != null && owner.level() == level() && owner.getY() > getY() + 1;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return super.isInvulnerableTo(source) || source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_DROWNING)
                || source.is(DamageTypes.IN_WALL);
    }

    @Override
    public boolean isPushable() { return !isRooted() && super.isPushable(); }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        updateBossBar();
        bossBar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossBar.removePlayer(player);
    }

    @Override
    protected SoundEvent getAmbientSound() { return SoundEvents.ZOMBIE_VILLAGER_AMBIENT; }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.PLAYER_HURT; }

    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.ZOMBIE_VILLAGER_DEATH; }

    @Override
    public float getVoicePitch() { return 0.6F; }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ROOTED, false);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("hunt_ticks", huntTicks);
        tag.putInt("root_ticks", rootTicks);
        tag.putBoolean("rooted", isRooted());
        tag.putFloat("power", power);
        chunkHold.save(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        huntTicks = tag.getInt("hunt_ticks");
        rootTicks = tag.getInt("root_ticks");
        entityData.set(ROOTED, tag.getBoolean("rooted"));
        power = tag.getFloat("power");
        chunkHold.load(tag);
    }

    public int huntTicks() { return huntTicks; }
}
