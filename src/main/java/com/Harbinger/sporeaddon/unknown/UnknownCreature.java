package com.Harbinger.sporeaddon.unknown;

import com.Harbinger.Spore.Sentities.AI.CustomMeleeAttackGoal;
import com.Harbinger.Spore.Sentities.BaseEntities.Infected;
import com.Harbinger.Spore.core.Ssounds;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.List;

/** Pieces of flesh of a mob nobody can recognise, put together wrong. Its size and strength come from the victim. */
public class UnknownCreature extends Infected {
    /** Number of bodies the client has, see UnknownCreatureModel. */
    public static final int SHAPES = 6;
    private static final EntityDataAccessor<Integer> SHAPE = SynchedEntityData.defineId(UnknownCreature.class, EntityDataSerializers.INT);
    private static final List<String> DROPS = List.of("spore:mutated_fiber|80|1|4", "spore:mutated_heart|10|1|1", "spore:spine_fragment|15|1|2");

    public UnknownCreature(EntityType<? extends UnknownCreature> type, Level level) {
        super(type, level);
        xpReward = 10;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 30)
                .add(Attributes.MOVEMENT_SPEED, 0.23)
                .add(Attributes.ATTACK_DAMAGE, 6)
                .add(Attributes.ARMOR, 2)
                .add(Attributes.FOLLOW_RANGE, 32)
                .add(Attributes.ATTACK_KNOCKBACK, 0.5);
    }

    public int shape() { return entityData.get(SHAPE); }

    public void setShape(int shape) { entityData.set(SHAPE, Math.floorMod(shape, SHAPES)); }

    /** A bigger and stronger victim leaves a bigger and stronger creature, within limits. */
    void formFrom(Mob victim) {
        double volume = victim.getBbWidth() * victim.getBbWidth() * victim.getBbHeight();
        double own = getType().getWidth() * getType().getWidth() * getType().getHeight();
        setBase(Attributes.SCALE, Mth.clamp(Math.cbrt(volume / own), 0.6, 1.8));
        setBase(Attributes.MAX_HEALTH, Mth.clamp(10 + victim.getMaxHealth() * 0.8, 15, 90));
        double damage = victim.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE) ? victim.getAttributeValue(Attributes.ATTACK_DAMAGE) : 0;
        setBase(Attributes.ATTACK_DAMAGE, Mth.clamp(damage, 4, 12));
        setHealth(getMaxHealth());
        String id = victim.getEncodeId();
        // Lets a cure give the original mob back
        if (id != null) setOrigin(id);
    }

    private void setBase(net.minecraft.core.Holder<Attribute> attribute, double value) { getAttribute(attribute).setBaseValue(value); }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new CustomMeleeAttackGoal(this, 1.4, true) {
            @Override
            protected double getAttackReachSqr(LivingEntity target) {
                double reach = 1 + mob.getBbWidth() / 2 + target.getBbWidth() / 2;
                return reach * reach;
            }
        });
        goalSelector.addGoal(5, new RandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        // Players before everything else
        targetSelector.addGoal(0, new NearestAttackableTargetGoal<>(this, Player.class, true));
        super.registerGoals();
    }

    @Override
    @Nullable
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, @Nullable SpawnGroupData data) {
        setShape(random.nextInt(SHAPES));
        return super.finalizeSpawn(level, difficulty, reason, data);
    }

    @Override
    public List<? extends String> getDropList() { return DROPS; }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SHAPE, 0);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("shape", shape());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setShape(tag.getInt("shape"));
    }

    @Override
    protected SoundEvent getAmbientSound() { return Ssounds.INF_GROWL.value(); }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return Ssounds.INF_DAMAGE.value(); }

    @Override
    protected SoundEvent getDeathSound() { return Ssounds.INF_DAMAGE.value(); }

    /** Every body has a voice of its own, and all of them are too low. */
    @Override
    public float getVoicePitch() { return 0.45F + shape() * 0.07F + random.nextFloat() * 0.06F; }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.SLIME_SQUISH_SMALL, 0.4F, 0.6F); }
}
