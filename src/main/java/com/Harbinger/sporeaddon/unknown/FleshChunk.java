package com.Harbinger.sporeaddon.unknown;

import com.Harbinger.Spore.Sentities.BaseEntities.UtilityEntity;
import com.Harbinger.Spore.core.Sblocks;
import com.Harbinger.sporeaddon.control.NestBuilder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** A lump of flesh that lies still, beats and becomes one of Spore's nests unless somebody kills it in time. */
public class FleshChunk extends UtilityEntity implements Enemy {
    private static final int SECOND = 20;
    /** How grown it is, from 0 to 1. */
    private static final EntityDataAccessor<Float> GROWTH = SynchedEntityData.defineId(FleshChunk.class, EntityDataSerializers.FLOAT);
    private static final List<String> DROPS = List.of("spore:mutated_fiber|100|2|5", "spore:mutated_heart|25|1|1");

    public FleshChunk(EntityType<? extends FleshChunk> type, Level level) {
        super(type, level);
        xpReward = 15;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 40)
                .add(Attributes.MOVEMENT_SPEED, 0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    public float growth() { return entityData.get(GROWTH); }

    public void setGrowth(float growth) { entityData.set(GROWTH, Mth.clamp(growth, 0, 1)); }

    @Override
    protected void registerGoals() {}

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel level) || !isAlive() || tickCount % SECOND != 0) return;
        setGrowth(growth() + 1F / UnknownConfig.CHUNK_GROWTH_SECONDS.get());
        heal(0.25F);
        // Beats faster and louder towards the end
        if (tickCount % (growth() > 0.75F ? SECOND : 3 * SECOND) == 0) {
            playSound(SoundEvents.WARDEN_HEARTBEAT, 0.6F + growth(), 0.8F);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Sblocks.BIOMASS_BLOCK.get().defaultBlockState()),
                    getX(), getY(0.6), getZ(), 6, 0.3, 0.2, 0.3, 0);
        }
        if (growth() >= 1 && onGround()) becomeNest(level);
    }

    private void becomeNest(ServerLevel level) {
        if (NestBuilder.plantMound(level, this, position(), 1, null) == null) return;
        playSound(SoundEvents.SLIME_BLOCK_BREAK, 2, 0.5F);
        discard();
    }

    @Override
    public List<? extends String> getDropList() { return DROPS; }

    @Override
    public void push(double x, double y, double z) {}

    @Override
    public boolean isPushable() { return false; }

    @Override
    protected void doPush(net.minecraft.world.entity.Entity entity) {}

    @Override
    public void travel(Vec3 input) { super.travel(Vec3.ZERO); }

    @Override
    public boolean removeWhenFarAway(double distance) { return false; }

    @Override
    public boolean isInvulnerableTo(DamageSource source) { return super.isInvulnerableTo(source) || source.is(DamageTypes.IN_WALL); }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SLIME_HURT; }

    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.SLIME_DEATH; }

    @Override
    public float getVoicePitch() { return 0.5F; }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(GROWTH, 0F);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("growth", growth());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setGrowth(tag.getFloat("growth"));
    }
}
