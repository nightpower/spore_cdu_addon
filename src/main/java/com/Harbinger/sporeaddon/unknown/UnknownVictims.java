package com.Harbinger.sporeaddon.unknown;

import com.Harbinger.Spore.ExtremelySusThings.CustomJsonReader.SporeMobConversionData;
import com.Harbinger.Spore.Sentities.Organoids.Mound;
import com.Harbinger.Spore.core.SConfig;
import com.Harbinger.Spore.core.Sblocks;
import com.Harbinger.Spore.core.Seffects;
import com.Harbinger.sporeaddon.AddonEntities;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.util.SporeMobs;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

import javax.annotation.Nullable;
import java.util.Set;

/** Spore turns only the mobs it knows. Victims from other mods rise as something that cannot be recognised any more. */
public final class UnknownVictims {
    public static final TagKey<EntityType<?>> NEVER =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "never_becomes_unknown"));
    private static final Set<String> KNOWN_NAMESPACES = Set.of("minecraft", "spore", SporeAddon.MODID);
    private static final Set<String> SUMMON_INTERFACES = Set.of("IMagicSummon", "ISummon");
    private static final double LIMIT_RANGE = 48;

    /** Creatures called by a spell of Iron's Spells or Ars Nouveau, otherwise every spell would feed the infection. */
    private static final ClassValue<Boolean> SUMMON = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            if (SUMMON_INTERFACES.contains(type.getSimpleName())) return true;
            for (Class<?> parent : type.getInterfaces()) if (get(parent)) return true;
            return type.getSuperclass() != null && get(type.getSuperclass());
        }
    };

    private UnknownVictims() {}

    /** After Spore, which removes a victim that it converts itself, and after mods that save a mob from death. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Mob victim) || victim.isRemoved() || !(victim.level() instanceof ServerLevel level)) return;
        Entity killer = event.getSource().getEntity();
        // Without a killer it is the infection in its blood that finished it
        boolean infected = killer == null ? victim.hasEffect(Seffects.MYCELIUM) : SporeMobs.isSpore(killer);
        if (infected && canRise(victim) && level.random.nextDouble() < UnknownConfig.MUTATE_CHANCE.get()) {
            rise(level, victim, level.random.nextDouble() < chunkChance(level, victim));
        }
    }

    public static boolean canRise(Mob victim) {
        EntityType<?> type = victim.getType();
        return !KNOWN_NAMESPACES.contains(BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace())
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

    /** Puts a creature or a chunk of flesh in the place of the victim. Null when it stays dead. */
    @Nullable
    public static Mob rise(ServerLevel level, Mob victim, boolean chunk) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) return null;
        if (chunk && nestIsNear(level, victim)) chunk = false;
        if (!chunk && level.getEntitiesOfClass(UnknownCreature.class, victim.getBoundingBox().inflate(LIMIT_RANGE)).size() >= UnknownConfig.MUTANT_LIMIT.get()) return null;

        Mob risen = chunk ? AddonEntities.FLESH_CHUNK.get().create(level) : AddonEntities.UNKNOWN_CREATURE.get().create(level);
        if (risen == null) return null;
        risen.moveTo(victim.getX(), victim.getY(), victim.getZ(), victim.getYRot(), 0);
        EventHooks.finalizeMobSpawn(risen, level, level.getCurrentDifficultyAt(victim.blockPosition()), MobSpawnType.CONVERSION, null);
        risen.setCustomName(victim.getCustomName());
        if (risen instanceof UnknownCreature creature) creature.formFrom(victim);
        // Protective blocks and the first days without infection can refuse it, then the victim just dies
        if (!level.addFreshEntity(risen)) return null;

        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Sblocks.BIOMASS_BLOCK.get().defaultBlockState()),
                victim.getX(), victim.getY(0.5), victim.getZ(), 60, victim.getBbWidth() / 2, victim.getBbHeight() / 3, victim.getBbWidth() / 2, 0.1);
        level.playSound(null, victim.blockPosition(), SoundEvents.ZOMBIE_VILLAGER_CONVERTED, SoundSource.HOSTILE, 1, 0.5F);
        level.playSound(null, victim.blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.HOSTILE, 1.5F, 0.5F);
        victim.discard();
        return risen;
    }

    private static boolean nestIsNear(ServerLevel level, Mob victim) {
        return !level.getEntitiesOfClass(Mob.class, victim.getBoundingBox().inflate(UnknownConfig.CHUNK_SPACING.get()),
                mob -> mob.isAlive() && (mob instanceof Mound || mob instanceof FleshChunk)).isEmpty();
    }
}
