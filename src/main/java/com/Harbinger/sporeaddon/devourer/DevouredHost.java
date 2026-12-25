package com.Harbinger.sporeaddon.devourer;

import com.Harbinger.Spore.core.Seffects;
import com.Harbinger.sporeaddon.control.PlayerCopyMob;
import com.Harbinger.sporeaddon.mutation.Cleaver;
import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.MutationConfig;
import com.Harbinger.sporeaddon.mutation.MutationEvents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/** A player whom the hunger has taken: roams with their mutations, effects and gear, and returns every item when killed. */
public class DevouredHost extends PlayerCopyMob {
    private final List<ItemStack> belongings = new ArrayList<>();

    public DevouredHost(EntityType<? extends DevouredHost> type, Level level) {
        super(type, level);
        xpReward = 50;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 80)
                .add(Attributes.ATTACK_DAMAGE, 6)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 32)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4)
                .add(Attributes.STEP_HEIGHT, 1);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LeapAtTargetGoal(this, 0.45F) {
            @Override
            public boolean canUse() { return (level(Mutation.SINEWS) > 0 || level(Mutation.SPORE_DASH) > 0) && super.canUse(); }
        });
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    private int level(Mutation mutation) { return mutations().getOrDefault(mutation.id, 0); }

    /** Copies the living player. Their items come later through {@link #keep}, what is worn here is only for show. */
    void takeOver(ServerPlayer player) {
        copyFrom(player, 0);
        setCustomName(Component.translatable("entity.sporeaddon.devoured_host.of", player.getGameProfile().getName()));
        double damage = DevourerConfig.HOST_DAMAGE.get();
        if (player.getMainHandItem().isEmpty()) {
            if (level(Mutation.CLEAVER_ARM) > 0) damage = Math.max(damage, Cleaver.damage(level(Mutation.CLEAVER_ARM), 1));
            else if (level(Mutation.CLAWS) > 0) damage = Math.max(damage, 1 + MutationEvents.clawsBonus(level(Mutation.CLAWS), 1));
        }
        double fury = Math.min(Devourer.storedBonus(player), DevourerConfig.HOST_MAX_FURY.get());
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(damage * (1 + fury));
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(player.getMaxHealth() * DevourerConfig.HOST_HEALTH.get());
        getAttribute(Attributes.ARMOR).setBaseValue(level(Mutation.CHITIN) * MutationConfig.CHITIN_ARMOR.get());
        if (level(Mutation.SINEWS) > 0) {
            getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(getAttributeBaseValue(Attributes.MOVEMENT_SPEED) * (1 + MutationConfig.SINEWS_SPEED.get()));
        }
        for (MobEffectInstance effect : player.getActiveEffects()) addEffect(new MobEffectInstance(effect));
        setHealth(getMaxHealth());
        setPersistenceRequired();
    }

    void keep(ItemStack stack) { if (!stack.isEmpty()) belongings.add(stack.copy()); }

    public List<ItemStack> belongings() { return List.copyOf(belongings); }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && isAlive() && tickCount % 20 == 0 && level(Mutation.REGENERATION) > 0) {
            heal(MutationConfig.REGENERATION_PER_SECOND.get().floatValue());
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (!super.doHurtTarget(target)) return false;
        if (target instanceof LivingEntity victim && level(Mutation.ACID_GLANDS) > 0) {
            victim.addEffect(new MobEffectInstance(Seffects.CORROSION, MutationConfig.ACID_DURATION.get(), MutationConfig.ACID_AMPLIFIER.get()), this);
        }
        if (level(Mutation.VAMPIRIC_TENDRILS) > 0) heal(MutationConfig.VAMPIRIC_CAP.get().floatValue());
        return true;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.IS_FALL) && level(Mutation.WINGS) > 0) return false;
        if (!super.hurt(source, amount)) return false;
        if (level(Mutation.SPINES) > 0 && source.isDirect() && !source.is(DamageTypeTags.AVOIDS_GUARDIAN_THORNS)
                && source.getEntity() instanceof LivingEntity attacker && attacker != this) {
            attacker.hurt(damageSources().thorns(this), MutationConfig.SPINES_DAMAGE.get().floatValue());
        }
        return true;
    }

    @Override
    public boolean onClimbable() { return super.onClimbable() || horizontalCollision && level(Mutation.CLIMBING) > 0; }

    /** Belongs to a player, so it must not vanish with the monsters. */
    @Override
    protected boolean shouldDespawnInPeaceful() { return false; }

    /** Not part of the loot, so that it does not depend on doMobLoot. */
    @Override
    protected void dropEquipment() {
        super.dropEquipment();
        for (ItemStack stack : belongings) spawnAtLocation(stack);
        belongings.clear();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        ListTag list = new ListTag();
        for (ItemStack stack : belongings) list.add(stack.save(registryAccess()));
        tag.put("belongings", list);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        belongings.clear();
        for (Tag entry : tag.getList("belongings", Tag.TAG_COMPOUND)) ItemStack.parse(registryAccess(), entry).ifPresent(belongings::add);
    }
}
