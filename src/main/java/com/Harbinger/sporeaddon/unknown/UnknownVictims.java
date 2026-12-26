package com.Harbinger.sporeaddon.unknown;

import com.Harbinger.Spore.ExtremelySusThings.CustomJsonReader.SporeMobConversionData;
import com.Harbinger.Spore.Sentities.BaseEntities.Infected;
import com.Harbinger.Spore.Sentities.Organoids.Mound;
import com.Harbinger.Spore.core.SConfig;
import com.Harbinger.Spore.core.Sblocks;
import com.Harbinger.Spore.core.Seffects;
import com.Harbinger.sporeaddon.AddonEntities;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.util.SporeMobs;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

import javax.annotation.Nullable;
import java.util.Set;

/** Spore turns only the mobs it knows. Others rise as a worm, and those from other mods also as something that cannot be recognised any more. */
public final class UnknownVictims {
    public static final TagKey<EntityType<?>> NEVER =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "never_becomes_unknown"));
    private static final Set<String> INFECTED_NAMESPACES = Set.of("spore", SporeAddon.MODID);
    private static final Set<String> SUMMON_INTERFACES = Set.of("IMagicSummon", "ISummon");
    private static final double LIMIT_RANGE = 48;
    /** A victim this big leaves something of the normal size. */
    private static final double HUMAN_VOLUME = 0.9 * 0.9 * 1.7;

    /** Creatures called by a spell of Iron's Spells or Ars Nouveau, otherwise every spell would feed the infection. */
    private static final ClassValue<Boolean> SUMMON = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            if (SUMMON_INTERFACES.contains(type.getSimpleName())) return true;
            for (Class<?> parent : type.getInterfaces()) if (get(parent)) return true;
            return type.getSuperclass() != null && get(type.getSuperclass());
        }
    };

    public enum Form { CREATURE, WORM, CHUNK }

    private UnknownVictims() {}

    /** After Spore, which removes a victim that it converts itself, and after mods that save a mob from death. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        feedWorm(event);
        if (!(event.getEntity() instanceof Mob victim) || victim.isRemoved() || !(victim.level() instanceof ServerLevel level)) return;
        Entity killer = event.getSource().getEntity();
        // Without a killer it is the infection in its blood that finished it
        boolean infected = killer == null ? victim.hasEffect(Seffects.MYCELIUM) : SporeMobs.isSpore(killer);
        if (!infected || !canRise(victim) || level.random.nextDouble() >= UnknownConfig.MUTATE_CHANCE.get()) return;
        Form form = pickForm(level, victim);
        if (form != null) rise(level, victim, form);
    }

    /** Also when Spore converted the victim, or when it died later of the infection from a bite. */
    private static void feedWorm(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || !FleshWorm.isPrey(victim)) return;
        Entity killer = event.getSource().getEntity() != null ? event.getSource().getEntity() : victim.getKillCredit();
        if (killer instanceof FleshWorm worm) worm.feed();
    }

    /** Null when the victim stays dead. */
    @Nullable
    private static Form pickForm(ServerLevel level, Mob victim) {
        boolean vanilla = BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()).getNamespace().equals("minecraft");
        if (!vanilla && level.random.nextDouble() < chunkChance(level, victim)) return Form.CHUNK;
        double wormChance = (vanilla ? UnknownConfig.VANILLA_WORM_CHANCE : UnknownConfig.WORM_CHANCE).get();
        // Worms cannot swim
        if (!victim.isInWater() && level.random.nextDouble() < wormChance) return Form.WORM;
        return vanilla ? null : Form.CREATURE;
    }

    public static boolean canRise(Mob victim) {
        EntityType<?> type = victim.getType();
        return !INFECTED_NAMESPACES.contains(BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace())
                && !type.is(NEVER) && !SUMMON.get(victim.getClass()) && !sporeConverts(type);
    }

    private static boolean sporeConverts(EntityType<?> type) {
        if (SporeMobConversionData.getResult(type) != null) return true;
        String prefix = BuiltInRegistries.ENTITY_TYPE.getKey(type) + "|";
        return SConfig.SERVER.inf_human_conv.get().stream().anyMatch(entry -> entry.startsWith(prefix));
    }

    /** Tiny for a lone victim, higher the more Spore mobs are around it. */
    public static double chunkChance(ServerLevel level, LivingEntity victim) {
        AABB area = victim.getBoundingBox().inflate(UnknownConfig.CROWD_RADIUS.get());
        return chunkChance(level.getEntitiesOfClass(LivingEntity.class, area, mob -> mob != victim && mob.isAlive() && SporeMobs.isSpore(mob)).size());
    }

    public static double chunkChance(int crowd) {
        int extra = crowd - UnknownConfig.CROWD_SIZE.get();
        if (extra < 0) return UnknownConfig.CHUNK_CHANCE.get();
        return Math.max(UnknownConfig.CHUNK_CHANCE.get(),
                Math.min(UnknownConfig.CROWD_MAX_CHANCE.get(), UnknownConfig.CROWD_CHANCE.get() + extra * UnknownConfig.CROWD_BONUS.get()));
    }

    /** Puts something new in the place of the victim. Null when it stays dead. */
    @Nullable
    public static Mob rise(ServerLevel level, Mob victim, Form form) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) return null;
        if (form == Form.CHUNK && nestIsNear(level, victim)) form = Form.CREATURE;
        if (form != Form.CHUNK && level.getEntitiesOfClass(Mob.class, victim.getBoundingBox().inflate(LIMIT_RANGE),
                mob -> mob instanceof UnknownCreature || mob instanceof FleshWorm).size() >= UnknownConfig.MUTANT_LIMIT.get()) return null;

        Mob risen = (switch (form) {
            case CREATURE -> AddonEntities.UNKNOWN_CREATURE;
            case WORM -> AddonEntities.FLESH_WORM;
            case CHUNK -> AddonEntities.FLESH_CHUNK;
        }).get().create(level);
        if (risen == null) return null;
        risen.moveTo(victim.getX(), victim.getY(), victim.getZ(), victim.getYRot(), 0);
        EventHooks.finalizeMobSpawn(risen, level, level.getCurrentDifficultyAt(victim.blockPosition()), MobSpawnType.CONVERSION, null);
        risen.setCustomName(victim.getCustomName());
        if (form == Form.CREATURE) inherit(risen, victim, 0.8, 15, 90, 4, 12);
        if (form == Form.WORM) inherit(risen, victim, 0.6, 14, 60, 3, 10);
        // Protective blocks and the first days without infection can refuse it, then the victim just dies
        if (!level.addFreshEntity(risen)) return null;

        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Sblocks.BIOMASS_BLOCK.get().defaultBlockState()),
                victim.getX(), victim.getY(0.5), victim.getZ(), 60, victim.getBbWidth() / 2, victim.getBbHeight() / 3, victim.getBbWidth() / 2, 0.1);
        level.playSound(null, victim.blockPosition(), SoundEvents.ZOMBIE_VILLAGER_CONVERTED, SoundSource.HOSTILE, 1, 0.5F);
        level.playSound(null, victim.blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.HOSTILE, 1.5F, 0.5F);
        victim.discard();
        return risen;
    }

    /** A bigger and stronger victim leaves something bigger and stronger, within limits. */
    private static void inherit(Mob risen, Mob victim, double healthPart, double minHealth, double maxHealth, double minDamage, double maxDamage) {
        double volume = victim.getBbWidth() * victim.getBbWidth() * victim.getBbHeight();
        setBase(risen, Attributes.SCALE, Mth.clamp(Math.cbrt(volume / HUMAN_VOLUME), 0.6, 1.8));
        setBase(risen, Attributes.MAX_HEALTH, Mth.clamp(10 + victim.getMaxHealth() * healthPart, minHealth, maxHealth));
        double damage = victim.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE) ? victim.getAttributeValue(Attributes.ATTACK_DAMAGE) : 0;
        setBase(risen, Attributes.ATTACK_DAMAGE, Mth.clamp(damage, minDamage, maxDamage));
        risen.setHealth(risen.getMaxHealth());
        String id = victim.getEncodeId();
        // Lets a cure give the original mob back
        if (id != null && risen instanceof Infected infected) infected.setOrigin(id);
    }

    private static void setBase(Mob mob, Holder<Attribute> attribute, double value) { mob.getAttribute(attribute).setBaseValue(value); }

    private static boolean nestIsNear(ServerLevel level, Mob victim) {
        return !level.getEntitiesOfClass(Mob.class, victim.getBoundingBox().inflate(UnknownConfig.CHUNK_SPACING.get()),
                mob -> mob.isAlive() && (mob instanceof Mound || mob instanceof FleshChunk)).isEmpty();
    }
}
